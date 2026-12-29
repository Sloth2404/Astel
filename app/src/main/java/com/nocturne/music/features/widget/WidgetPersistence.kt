package com.nocturne.music.features.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import com.nocturne.music.core.playback.PlaybackState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicLong

/**
 * Persists widget playback state and rendered bitmaps to disk
 * so home screen widgets retain track metadata and artwork
 * even when the app process is terminated or the device reboots.
 *
 * State + bitmaps are written by a single serialized IO worker, and every rendered bitmap set is
 * stored under its own generation suffix. Preferences are committed only after all files for that
 * generation exist, so a crash mid-update can never expose a new title with stale artwork (or a
 * new artwork generation with half-written files).
 */
object WidgetPersistence {
    private const val TAG = "WidgetPersistence"
    private const val PREFS_NAME = "nocturne_widget_prefs"

    private const val KEY_TITLE = "last_title"
    private const val KEY_ARTIST = "last_artist"
    private const val KEY_ARTWORK_URI = "last_artwork_uri"
    private const val KEY_MEDIA_ID = "last_media_id"
    private const val KEY_GENERATION = "last_bitmap_generation"
    private const val KEY_GENERATION_URI = "last_bitmap_generation_uri"

    private const val CARD_FILE_NAME = "widget_last_card.png"
    private const val CIRCLE_FILE_NAME = "widget_last_circle.png"

    @Volatile private var cachedCardBitmap: Bitmap? = null
    @Volatile private var cachedCircleBitmap: Bitmap? = null
    private val cachedBucketBitmaps = java.util.concurrent.ConcurrentHashMap<WidgetBlurBucket, Bitmap>()

    /** In-memory latest state so widget rebuilds never have to wait for the disk worker. */
    @Volatile private var memoryState: PersistedState? = null

    /**
     * Generation that [cachedCardBitmap]/[cachedCircleBitmap]/[cachedBucketBitmaps] belong to.
     * 0 means the in-memory cache has not been populated yet in this process.
     */
    @Volatile private var cachedBitmapsGeneration: Long = 0L

    /** Artwork URI that the cached/committed bitmap generation belongs to. */
    @Volatile private var cachedBitmapsArtworkUri: String? = null

    /** Artwork URI whose bitmap generation is currently queued for disk persistence. */
    @Volatile private var queuedArtworkUri: String? = null

    /** Latest bitmap generation requested; obsolete queued generations are skipped on the worker. */
    private val latestRequestedBitmapGeneration = AtomicLong(0L)

    /** Clears process-local caches only; instrumentation tests wipe prefs/files separately. */
    internal fun resetMemoryForTests() {
        cachedCardBitmap = null
        cachedCircleBitmap = null
        cachedBucketBitmaps.clear()
        memoryState = null
        cachedBitmapsGeneration = 0L
        cachedBitmapsArtworkUri = null
        queuedArtworkUri = null
        latestRequestedBitmapGeneration.set(0L)
    }

    private val nextGeneration = AtomicLong(System.currentTimeMillis())
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))

    data class PersistedState(
        val title: String,
        val artist: String,
        val artworkUri: String?,
        val mediaId: String?
    )

    /**
     * Saves the latest valid playback state to disk.
     * Rejects empty/blank state so closing the app never wipes the saved track.
     *
     * When bitmaps are supplied they are persisted as a new atomic generation together with the
     * state. When bitmaps are omitted only metadata is updated (the existing artwork generation
     * is kept), which is the cheap path for play/pause and other non-artwork updates.
     */
    fun saveState(
        context: Context,
        state: PlaybackState,
        cardBitmap: Bitmap? = null,
        circleBitmap: Bitmap? = null,
        bucketBitmaps: Map<WidgetBlurBucket, Bitmap> = emptyMap(),
    ) {
        val title = state.nowPlaying.title?.trim()
        if (title.isNullOrBlank()) return // Do not overwrite with blank placeholder

        val artist = state.nowPlaying.artist?.trim() ?: "Nocturne Music"
        val artworkUri = state.nowPlaying.artworkUri
        val mediaId = state.currentMediaItem?.mediaId ?: state.nowPlaying.mediaId
        val persisted = PersistedState(title, artist, artworkUri, mediaId)
        memoryState = persisted

        val validCard = cardBitmap?.takeIf { !it.isRecycled }
        val validCircle = circleBitmap?.takeIf { !it.isRecycled }
        val validBuckets = bucketBitmaps.filterValues { !it.isRecycled }
        val hasBitmaps = validCard != null || validCircle != null || validBuckets.isNotEmpty()

        val generation = if (hasBitmaps) {
            // Monotonic even if the wall clock moves backwards or two saves share a millisecond.
            nextGeneration.updateAndGet { previous ->
                maxOf(previous + 1L, System.currentTimeMillis())
            }
        } else {
            0L
        }

        if (hasBitmaps) {
            validCard?.let { cachedCardBitmap = it }
            validCircle?.let { cachedCircleBitmap = it }
            validBuckets.forEach { (bucket, bmp) -> cachedBucketBitmaps[bucket] = bmp }
            cachedBitmapsGeneration = generation
            cachedBitmapsArtworkUri = artworkUri
            queuedArtworkUri = artworkUri
            latestRequestedBitmapGeneration.set(generation)
        } else if (queuedArtworkUri != artworkUri) {
            // A metadata-only save for a different/blank artwork URI must not advertise the
            // previous artwork as if it belonged to this state.
            queuedArtworkUri = null
        }

        // applicationContext is safe to retain in the long-lived IO worker.
        val appContext = context.applicationContext
        ioScope.launch {
            try {
                val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                if (hasBitmaps) {
                    // A newer cover render already superseded this generation; drop the stale
                    // write instead of spending IO encoding PNGs nobody will display.
                    if (latestRequestedBitmapGeneration.get() != generation) return@launch
                    validCard?.let { saveBitmapToFile(appContext, it, bitmapFileName(CARD_FILE_NAME, generation)) }
                    validCircle?.let { saveBitmapToFile(appContext, it, bitmapFileName(CIRCLE_FILE_NAME, generation)) }
                    validBuckets.forEach { (bucket, bmp) ->
                        saveBitmapToFile(appContext, bmp, bitmapFileName(bucket.fileName, generation))
                    }
                    if (latestRequestedBitmapGeneration.get() != generation) return@launch
                    // Commit the new state + generation only after every file is in place.
                    prefs.edit()
                        .putString(KEY_TITLE, title)
                        .putString(KEY_ARTIST, artist)
                        .putString(KEY_ARTWORK_URI, artworkUri)
                        .putString(KEY_MEDIA_ID, mediaId)
                        .putLong(KEY_GENERATION, generation)
                        .putString(KEY_GENERATION_URI, artworkUri)
                        .commit()
                    cleanupOldBitmapFiles(appContext, generation)
                    if (cachedBitmapsGeneration == generation) queuedArtworkUri = null
                } else {
                    // Metadata-only update: keep the existing bitmap generation ONLY if it was
                    // rendered for the same artwork URI. A URI change without new bitmaps clears
                    // the generation, preventing old cover files being paired with a new track.
                    val existingGeneration = prefs.getLong(KEY_GENERATION, 0L)
                    val generationUri = prefs.getString(KEY_GENERATION_URI, null)
                    val sameArtwork = existingGeneration > 0L &&
                        !artworkUri.isNullOrBlank() &&
                        generationUri == artworkUri
                    val editor = prefs.edit()
                        .putString(KEY_TITLE, title)
                        .putString(KEY_ARTIST, artist)
                        .putString(KEY_ARTWORK_URI, artworkUri)
                        .putString(KEY_MEDIA_ID, mediaId)
                    if (sameArtwork) {
                        editor.putLong(KEY_GENERATION, existingGeneration)
                            .putString(KEY_GENERATION_URI, artworkUri)
                    } else {
                        editor.putLong(KEY_GENERATION, 0L).remove(KEY_GENERATION_URI)
                    }
                    editor.apply()
                }
            } catch (e: Exception) {
                if (hasBitmaps && cachedBitmapsGeneration == generation) queuedArtworkUri = null
                Log.w(TAG, "Failed to persist widget state/bitmaps: ${e.message}")
            }
        }
    }

    /**
     * Reads the last persisted playback state (in-memory first, then disk).
     */
    fun getPersistedState(context: Context): PersistedState? {
        memoryState?.let { return it }
        return readCommittedState(context)
    }

    /**
     * True when a complete, committed artwork set for [artworkUri] is available on disk.
     * Used to avoid rebuilding a widget with a placeholder while the matching artwork exists.
     */
    fun hasPersistedArtworkFor(context: Context, artworkUri: String?): Boolean {
        if (artworkUri.isNullOrBlank()) return false
        // A render that was just committed to the in-memory cache is already queued for serial
        // disk persistence; avoid scheduling a duplicate encode on the very next widget refresh.
        if (queuedArtworkUri == artworkUri) return true
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val committed = readCommittedState(context) ?: return false
        if (committed.artworkUri != artworkUri) return false
        val generation = prefs.getLong(KEY_GENERATION, 0L)
        if (generation <= 0L) return false
        val generationUri = prefs.getString(KEY_GENERATION_URI, null) ?: return false
        if (generationUri != artworkUri) return false
        val dir = context.filesDir
        val circle = File(dir, bitmapFileName(CIRCLE_FILE_NAME, generation))
        if (!circle.isFile || circle.length() == 0L) return false
        return WidgetBlurBucket.entries.all { bucket ->
            val file = File(dir, bitmapFileName(bucket.fileName, generation))
            file.isFile && file.length() > 0L
        }
    }

    private fun readCommittedState(context: Context): PersistedState? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val title = prefs.getString(KEY_TITLE, null) ?: return null
        val artist = prefs.getString(KEY_ARTIST, null) ?: "Nocturne Music"
        val artworkUri = prefs.getString(KEY_ARTWORK_URI, null)
        val mediaId = prefs.getString(KEY_MEDIA_ID, null)
        return PersistedState(title, artist, artworkUri, mediaId)
    }

    /**
     * Loads a bitmap for the committed generation, but only if the committed state belongs to
     * [expectedArtworkUri]. Passing null skips the URI check (legacy callers).
     */
    private fun decodePersistedBitmap(
        context: Context,
        cached: Bitmap?,
        baseFileName: String,
        expectedArtworkUri: String?,
        onDecoded: (Bitmap) -> Unit,
    ): Bitmap? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val committed = readCommittedState(context) ?: return null
        if (expectedArtworkUri != null && committed.artworkUri != expectedArtworkUri) return null

        val generation = prefs.getLong(KEY_GENERATION, 0L)
        if (expectedArtworkUri != null) {
            if (generation <= 0L) return null
            val generationUri = prefs.getString(KEY_GENERATION_URI, null) ?: return null
            if (generationUri != expectedArtworkUri) return null
        }
        cached?.takeIf {
            !it.isRecycled &&
                cachedBitmapsGeneration == generation &&
                (expectedArtworkUri == null || cachedBitmapsArtworkUri == expectedArtworkUri)
        }?.let { return it }

        val file = File(context.filesDir, bitmapFileName(baseFileName, generation))
        if (!file.exists() || file.length() == 0L) return null
        val decoded = runCatching {
            BitmapFactory.decodeFile(file.absolutePath)
        }.getOrNull() ?: return null

        // Only populate the in-memory cache if it still represents the committed generation
        // (or has not been populated yet in this process). A newer generation queued by
        // saveState() must not be overwritten by a late decode of an older file.
        if (cachedBitmapsGeneration == generation || cachedBitmapsGeneration == 0L) {
            cachedBitmapsGeneration = generation
            cachedBitmapsArtworkUri = committed.artworkUri
            onDecoded(decoded)
        }
        return decoded
    }

    /**
     * Loads the last cached card bitmap from disk.
     */
    fun getPersistedCardBitmap(
        context: Context,
        expectedArtworkUri: String? = null,
    ): Bitmap? = decodePersistedBitmap(
        context = context,
        cached = cachedCardBitmap,
        baseFileName = CARD_FILE_NAME,
        expectedArtworkUri = expectedArtworkUri,
    ) { cachedCardBitmap = it }

    fun getPersistedBucketBitmap(
        context: Context,
        bucket: WidgetBlurBucket,
        expectedArtworkUri: String? = null,
    ): Bitmap? = decodePersistedBitmap(
        context = context,
        cached = cachedBucketBitmaps[bucket],
        baseFileName = bucket.fileName,
        expectedArtworkUri = expectedArtworkUri,
    ) { cachedBucketBitmaps[bucket] = it }

    /**
     * Loads the last cached circular artwork bitmap from disk.
     */
    fun getPersistedCircleBitmap(
        context: Context,
        expectedArtworkUri: String? = null,
    ): Bitmap? = decodePersistedBitmap(
        context = context,
        cached = cachedCircleBitmap,
        baseFileName = CIRCLE_FILE_NAME,
        expectedArtworkUri = expectedArtworkUri,
    ) { cachedCircleBitmap = it }

    internal fun bitmapFileName(baseName: String, generation: Long): String {
        if (generation <= 0L) return baseName
        val dot = baseName.lastIndexOf('.')
        return if (dot > 0) {
            "${baseName.substring(0, dot)}_g$generation${baseName.substring(dot)}"
        } else {
            "${baseName}_g$generation"
        }
    }

    private fun cleanupOldBitmapFiles(context: Context, keepGeneration: Long) {
        val keep = buildSet {
            add(bitmapFileName(CARD_FILE_NAME, keepGeneration))
            add(bitmapFileName(CIRCLE_FILE_NAME, keepGeneration))
            WidgetBlurBucket.entries.forEach { add(bitmapFileName(it.fileName, keepGeneration)) }
        }
        context.filesDir.listFiles()?.forEach { file ->
            if (file.name.startsWith("widget_last_") && file.name !in keep) {
                runCatching { file.delete() }
            }
        }
    }

    private fun saveBitmapToFile(context: Context, bitmap: Bitmap, fileName: String) {
        runCatching {
            val file = File(context.filesDir, fileName)
            val tempFile = File(context.filesDir, "$fileName.tmp")
            FileOutputStream(tempFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                out.flush()
            }
            if (tempFile.exists()) {
                if (file.exists()) file.delete()
                tempFile.renameTo(file)
            }
        }.onFailure { e ->
            Log.w(TAG, "Failed to persist widget bitmap $fileName: ${e.message}")
        }
    }
}
