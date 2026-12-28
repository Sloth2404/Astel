package com.nocturne.music.core.artwork

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.util.Base64
import android.util.Log
import androidx.core.graphics.drawable.toBitmap
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.size.Scale
import com.nocturne.music.core.data.repository.DownloadRepository
import com.nocturne.music.core.utils.ArtworkUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Session artwork contract shared by Media3, notifications and external media widgets.
 *
 * MediaSession legacy metadata exposes `android.media.metadata.ALBUM_ART_URI` / `ART_URI` /
 * `DISPLAY_ICON_URI` in addition to the artwork bitmap. Third-party system widgets (for example
 * Nothing OS's Media Player widget) may load those URIs directly and draw the result with
 * FIT_CENTER. If the URI points at a raw 4:3 YouTube thumbnail, that produces black letterbox bars
 * and grey/blurred side panels even when the bitmap itself is already square.
 *
 * To make every consumer see the same full-bleed square cover, the session metadata points its
 * artwork URI at this read-only provider, which serves a signed, cached, CENTER_CROP-normalized
 * 512x512 PNG. The original provider URL stays in [EXTRA_ORIGINAL_ARTWORK_URI] so Nocturne's own
 * UI keeps loading full-resolution artwork from the original source.
 */
object SessionArtworkUris {
    private const val AUTHORITY_SUFFIX = ".sessionart"
    private const val PATH_SQUARE = "square"
    private const val PREFS_NAME = "nocturne_session_art"
    private const val KEY_SECRET = "hmac_secret"

    @Volatile
    private var cachedSecret: ByteArray? = null

    fun authority(context: Context): String = context.applicationContext.packageName + AUTHORITY_SUFFIX

    fun sessionUri(context: Context, rawArtwork: String?): Uri? {
        val raw = rawArtwork?.trim().orEmpty()
        if (raw.isEmpty()) return null
        val appContext = context.applicationContext
        val authority = authority(appContext)
        if (raw.startsWith("content://$authority/", ignoreCase = true)) {
            return Uri.parse(raw)
        }
        val encoded = Base64.encodeToString(
            raw.toByteArray(Charsets.UTF_8),
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING,
        )
        return Uri.Builder()
            .scheme("content")
            .authority(authority)
            .appendPath(PATH_SQUARE)
            .appendPath(encoded)
            .appendQueryParameter("sig", signature(appContext, raw))
            .build()
    }

    /** Decodes and authenticates a session artwork URI. Returns null for forged/invalid URIs. */
    internal fun decodeVerified(context: Context, uri: Uri?): String? {
        if (uri == null) return null
        val appContext = context.applicationContext
        if (!uri.scheme.equals("content", ignoreCase = true)) return null
        if (!uri.authority.equals(authority(appContext), ignoreCase = true)) return null
        val segments = uri.pathSegments
        if (segments.size != 2 || segments[0] != PATH_SQUARE) return null
        val providedSignature = uri.getQueryParameter("sig") ?: return null
        val raw = runCatching {
            String(
                Base64.decode(segments[1], Base64.URL_SAFE or Base64.NO_PADDING),
                Charsets.UTF_8,
            )
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: return null
        val expected = signature(appContext, raw)
        if (!MessageDigest.isEqual(
                providedSignature.toByteArray(Charsets.UTF_8),
                expected.toByteArray(Charsets.UTF_8),
            )
        ) {
            return null
        }
        return raw
    }

    private fun signature(context: Context, raw: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secret(context), "HmacSHA256"))
        return mac.doFinal(raw.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }

    private fun secret(context: Context): ByteArray {
        cachedSecret?.let { return it }
        synchronized(this) {
            cachedSecret?.let { return it }
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val stored = prefs.getString(KEY_SECRET, null)
            val bytes = if (!stored.isNullOrBlank()) {
                runCatching { Base64.decode(stored, Base64.NO_WRAP) }.getOrNull()?.takeIf { it.size >= 16 }
            } else {
                null
            } ?: ByteArray(32).also { SecureRandom().nextBytes(it) }.also {
                prefs.edit().putString(KEY_SECRET, Base64.encodeToString(it, Base64.NO_WRAP)).apply()
            }
            cachedSecret = bytes
            return bytes
        }
    }
}

const val EXTRA_ORIGINAL_ARTWORK_URI = "nocturne.originalArtworkUri"

/** Returns the real provider/local artwork URI, never the derived session-provider URI. */
fun MediaMetadata.originalArtworkUriString(): String? =
    extras?.getString(EXTRA_ORIGINAL_ARTWORK_URI)?.takeIf { it.isNotBlank() }
        ?: artworkUri?.toString()?.takeIf { it.isNotBlank() }

fun MediaItem.originalArtworkUriString(): String? =
    mediaMetadata.originalArtworkUriString()

/**
 * Returns metadata whose public artwork URI is a full-bleed square session URI. The original
 * artwork URI is preserved in extras for all Nocturne-side consumers.
 */
fun MediaMetadata.withSessionArtworkUri(context: Context): MediaMetadata {
    val original = artworkUri?.toString()?.takeIf { it.isNotBlank() } ?: return this
    val sessionUri = SessionArtworkUris.sessionUri(context, original) ?: return this
    if (sessionUri.toString() == original) return this
    val mergedExtras = Bundle(extras ?: Bundle.EMPTY).apply {
        putString(EXTRA_ORIGINAL_ARTWORK_URI, original)
    }
    return buildUpon()
        .setArtworkUri(sessionUri)
        .setExtras(mergedExtras)
        .build()
}

/**
 * Exported, read-only provider serving normalized square album artwork for the active media
 * session. URIs are HMAC-signed so external apps can only fetch artwork URIs Nocturne itself
 * published through MediaSession, never arbitrary URLs or local files.
 */
class SessionArtworkContentProvider : ContentProvider() {

    companion object {
        private const val TAG = "SessionArtwork"
        private const val CACHE_DIR_NAME = "session_art"
        private const val MAX_CACHE_BYTES = 30L * 1024L * 1024L
        private const val ARTWORK_SIZE_PX = 512
        private const val LOAD_TIMEOUT_MS = 10_000L
    }

    override fun onCreate(): Boolean = true

    override fun getType(uri: Uri): String? {
        val appContext = context?.applicationContext ?: return null
        return if (SessionArtworkUris.decodeVerified(appContext, uri) != null) "image/png" else null
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? {
        throw UnsupportedOperationException("SessionArtworkContentProvider is read-only")
    }

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int {
        throw UnsupportedOperationException("SessionArtworkContentProvider is read-only")
    }

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int {
        throw UnsupportedOperationException("SessionArtworkContentProvider is read-only")
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (mode != "r") throw SecurityException("SessionArtworkContentProvider only supports read mode")
        val appContext = context?.applicationContext
            ?: throw FileNotFoundException("Provider context unavailable")
        val rawArtwork = SessionArtworkUris.decodeVerified(appContext, uri)
            ?: throw FileNotFoundException("Invalid or unsigned session artwork URI")

        val cacheDir = File(appContext.cacheDir, CACHE_DIR_NAME).apply { mkdirs() }
        val cacheFile = File(cacheDir, "${sha256Hex(rawArtwork)}.png")
        if (cacheFile.isFile && cacheFile.length() > 0L) {
            cacheFile.setLastModified(System.currentTimeMillis())
            return ParcelFileDescriptor.open(cacheFile, ParcelFileDescriptor.MODE_READ_ONLY)
        }

        val bitmap = runBlocking(Dispatchers.IO) {
            withTimeoutOrNull(LOAD_TIMEOUT_MS) { loadSquareArtwork(appContext, rawArtwork) }
        } ?: throw FileNotFoundException("Artwork unavailable")

        writePngAtomically(bitmap, cacheFile)
        evictCacheIfNeeded(cacheDir)
        if (!cacheFile.isFile || cacheFile.length() == 0L) {
            throw FileNotFoundException("Failed to cache session artwork")
        }
        return ParcelFileDescriptor.open(cacheFile, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    private suspend fun loadSquareArtwork(context: Context, rawArtwork: String): Bitmap? {
        val canonical = ArtworkKey.parse(rawArtwork)
        val candidates = buildList {
            canonical?.tierUrl(1024)?.let(::add)
            canonical?.tierUrl(ARTWORK_SIZE_PX)?.let(::add)
            add(ArtworkUtils.getUltraArtworkUrl(rawArtwork) ?: rawArtwork)
            add(rawArtwork)
            DownloadRepository.resolveLocalArtworkFallback(rawArtwork)?.let(::add)
            DownloadRepository.resolveLocalArtworkFallback(canonical?.tierUrl(ARTWORK_SIZE_PX) ?: rawArtwork)?.let(::add)
        }.filter { it.isNotBlank() }.distinct()

        val loader = context.imageLoader
        for (candidate in candidates) {
            val request = ImageRequest.Builder(context)
                .data(Uri.parse(candidate))
                .size(1024, 1024)
                .scale(Scale.FIT)
                .allowHardware(false)
                .crossfade(false)
                .build()
            val result = runCatching { loader.execute(request) }.getOrNull() as? SuccessResult ?: continue
            val drawable = result.drawable
            val bitmap = (drawable as? BitmapDrawable)?.bitmap ?: runCatching { drawable.toBitmap() }.getOrNull() ?: continue
            // Strip baked-in letterbox bars, then CENTER_CROP to a full-bleed 512x512 square.
            return ArtworkBitmapCropper.normalizeSquareArtwork(bitmap, ARTWORK_SIZE_PX)
        }

        // Last resort for local audio files with embedded cover art.
        val local = ArtworkUtils.extractLocalAudioArtworkBitmap(context, rawArtwork, 1024) ?: return null
        return ArtworkBitmapCropper.normalizeSquareArtwork(local, ARTWORK_SIZE_PX)
    }

    private fun writePngAtomically(bitmap: Bitmap, target: File) {
        val tmp = File(target.parentFile, "${target.name}.tmp")
        runCatching {
            FileOutputStream(tmp).use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                    throw IllegalStateException("PNG compression failed")
                }
                out.flush()
            }
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
        }.onFailure { error ->
            Log.w(TAG, "Unable to cache session artwork: ${error.message}")
            tmp.delete()
        }
    }

    private fun evictCacheIfNeeded(dir: File) {
        val files = dir.listFiles()?.filter { it.isFile && !it.name.endsWith(".tmp") } ?: return
        var total = files.sumOf { it.length() }
        if (total <= MAX_CACHE_BYTES) return
        for (file in files.sortedBy { it.lastModified() }) {
            if (total <= MAX_CACHE_BYTES) break
            val len = file.length()
            if (file.delete()) total -= len
        }
    }

    private fun sha256Hex(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
}
