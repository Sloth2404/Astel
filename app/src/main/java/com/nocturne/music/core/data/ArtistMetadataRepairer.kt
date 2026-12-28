package com.nocturne.music.core.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.nocturne.music.core.data.local.DownloadDao
import com.nocturne.music.core.data.local.HistoryDao
import com.nocturne.music.core.data.local.PlaylistDao
import com.nocturne.music.core.data.local.SearchHistoryDao
import com.nocturne.music.core.data.local.WeakArtistRow
import com.nocturne.music.core.data.repository.AudioStreamRepository
import com.nocturne.music.core.music.LocalFolderScanner
import com.nocturne.music.core.music.MusicService
import com.nocturne.music.core.utils.NocturneLog
import com.nocturne.music.core.utils.TrackNormalizer
import com.nocturne.music.features.home.data.local.HomeDao
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Resolves authoritative artist names for tracks whose stored/queued metadata is a placeholder or
 * a truncated initials fragment, and persists the repair to every local store so search, library,
 * playlists, history, downloads and the mini/full player stay consistent.
 *
 * Rules:
 *  - Never invents names; only accepts a non-weak artist returned by the metadata source.
 *  - Never overwrites a valid stored artist.
 *  - Runs network/file-tag lookups off the main thread; persistence is exact-match on the weak
 *    value to avoid clobbering rows that were repaired concurrently.
 */
@Singleton
class ArtistMetadataRepairer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val musicService: MusicService,
    private val audioStreamRepository: AudioStreamRepository,
    private val historyDao: HistoryDao,
    private val playlistDao: PlaylistDao,
    private val searchHistoryDao: SearchHistoryDao,
    private val downloadDao: DownloadDao,
    private val homeDao: HomeDao,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inFlight = ConcurrentHashMap<String, Job>()
    private val batchStarted = java.util.concurrent.atomic.AtomicBoolean(false)

    /**
     * Repairs a currently playing/queued track if its artist is weak. [onResolved] is invoked on
     * the main thread with the authoritative, non-weak artist name.
     */
    fun repairAsync(
        videoId: String,
        title: String,
        oldArtist: String,
        mediaUri: String?,
        onResolved: (String) -> Unit,
    ) {
        if (videoId.isBlank() || !TrackNormalizer.isWeakArtistName(oldArtist)) return
        val key = "$videoId|${oldArtist.lowercase()}"
        if (inFlight.containsKey(key)) return
        val job = scope.launch {
            try {
                val resolved = resolveArtist(videoId, title, mediaUri) ?: return@launch
                if (resolved.equals(oldArtist.trim(), ignoreCase = true)) return@launch
                persistRepair(videoId, oldArtist, resolved)
                withContext(Dispatchers.Main.immediate) {
                    onResolved(resolved)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                NocturneLog.d(TAG, "artist repair failed for $videoId: ${e.message}")
            } finally {
                inFlight.remove(key)
            }
        }
        inFlight[key] = job
    }

    /** One bounded background pass over persisted weak rows at startup. */
    fun repairStoredWeakArtistsAsync() {
        if (!batchStarted.compareAndSet(false, true)) return
        if (!isNetworkConnected()) return
        scope.launch {
            try {
                val candidates = LinkedHashMap<String, WeakArtistRow>()
                fun collect(rows: List<WeakArtistRow>, cap: Int) {
                    for (row in rows) {
                        if (candidates.size >= MAX_BATCH_ROWS) return
                        if (row.videoId.isBlank()) continue
                        if (!TrackNormalizer.isWeakArtistName(row.artist)) continue
                        val key = "${row.videoId}|${row.artist.trim().lowercase()}"
                        candidates.putIfAbsent(key, row)
                    }
                }
                runCatching { historyDao.getWeakArtistCandidates(25) }.getOrNull()?.let { collect(it, 25) }
                runCatching { playlistDao.getWeakArtistCandidates(25) }.getOrNull()?.let { collect(it, 25) }
                runCatching { searchHistoryDao.getWeakArtistCandidates(15) }.getOrNull()?.let { collect(it, 15) }
                runCatching { downloadDao.getWeakArtistCandidates(15) }.getOrNull()?.let { collect(it, 15) }
                runCatching { homeDao.getWeakArtistCandidates(15) }.getOrNull()?.let { collect(it, 15) }
                if (candidates.isEmpty()) return@launch
                var repaired = 0
                for ((_, row) in candidates) {
                    if (isNetworkConnected().not()) break
                    if (!isYouTubeId(row.videoId)) continue // local rows repair on playback via embedded tags
                    val resolved = resolveArtist(row.videoId, row.title, null) ?: continue
                    if (resolved.equals(row.artist.trim(), ignoreCase = true)) continue
                    persistRepair(row.videoId, row.artist, resolved)
                    repaired++
                    if (repaired >= MAX_BATCH_ROWS) break
                    delay(40L)
                }
                if (repaired > 0) {
                    NocturneLog.i(TAG, "Repaired weak artist metadata for $repaired stored rows")
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                NocturneLog.d(TAG, "batch artist repair stopped: ${e.message}")
            }
        }
    }

    private suspend fun resolveArtist(videoId: String, title: String, mediaUri: String?): String? {
        if (isYouTubeId(videoId)) {
            val links = runCatching { musicService.getTrackLinks(videoId) }.getOrNull()
            cleanAuthoritativeArtist(links?.artist)?.let { return it }
            val target = runCatching {
                audioStreamRepository.authoritativeTarget(videoId, title, "")
            }.getOrNull()
            cleanAuthoritativeArtist(target?.artist)?.let { return it }
            return null
        }
        if (!mediaUri.isNullOrBlank()) {
            val tags = runCatching {
                LocalFolderScanner.readEmbeddedAudioTags(context, mediaUri, null)
            }.getOrNull()
            cleanAuthoritativeArtist(tags?.artist)?.let { return it }
        }
        return null
    }

    private fun cleanAuthoritativeArtist(raw: String?): String? {
        stripChannelSuffix(raw)?.let { stripped ->
            val cleaned = TrackNormalizer.cleanArtistSubtitle(stripped)
            if (cleaned.isNotBlank() && !TrackNormalizer.isWeakArtistName(cleaned)) return cleaned
        }
        return null
    }

    private fun stripChannelSuffix(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        var stripped = trimmed
            .replace(Regex("""(?i)\s*-\s*topic\b"""), "")
            .replace(Regex("""(?i)vevo$"""), "")
            .trim()
        // "ArtistVEVO" compact channel suffix (only strip when a real name remains).
        if (stripped.length > 4 && stripped.endsWith("VEVO", ignoreCase = true)) {
            stripped = stripped.dropLast(4).trim()
        }
        if (stripped.length < 2) return null
        return stripped
    }

    private suspend fun persistRepair(videoId: String, oldArtist: String, newArtist: String) {
        runCatching { historyDao.repairArtist(videoId, oldArtist, newArtist) }
        runCatching { playlistDao.repairArtist(videoId, oldArtist, newArtist) }
        runCatching { playlistDao.repairSpotifyTrackArtist(videoId, oldArtist, newArtist) }
        runCatching { searchHistoryDao.repairArtist(videoId, oldArtist, newArtist) }
        runCatching { downloadDao.repairArtist(videoId, oldArtist, newArtist) }
        runCatching { homeDao.repairArtist(videoId, oldArtist, newArtist) }
        // Keep the in-memory resolved map in PlaybackController/Repairer consistent for subsequent
        // queue updates; callers update PlaybackState directly via onResolved.
    }

    private fun isYouTubeId(videoId: String): Boolean =
        !AudioStreamRepository.isLocalMediaId(videoId) && YOUTUBE_ID_REGEX.matches(videoId)

    private fun isNetworkConnected(): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val network = cm?.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        private const val TAG = "ArtistRepair"
        private const val MAX_BATCH_ROWS = 40
        private val YOUTUBE_ID_REGEX = Regex("^[A-Za-z0-9_-]{11}$")
    }
}
