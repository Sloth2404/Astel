package com.nocturne.music.core.data.repository

import com.nocturne.music.core.utils.NocturneLog
import com.nocturne.music.core.data.canvas.SpotifyCanvas
import com.nocturne.music.core.data.local.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.nocturne.music.core.music.MusicService
import com.nocturne.music.core.music.SearchResult
import com.nocturne.music.core.sources.TrackMatcher
import com.nocturne.music.core.workers.SpotifySyncWorker
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

@Singleton
class SpotifyRepository @Inject constructor(
    private val playlistDao: PlaylistDao,
    @dagger.hilt.android.qualifiers.ApplicationContext private val context: android.content.Context,
    private val userPreferencesManager: UserPreferencesManager,
    private val musicService: javax.inject.Provider<com.nocturne.music.core.music.MusicService>
) {

    companion object {
        private const val SONGS_SEARCH_FILTER = "EgWKAQIIAWoKEAkQBRAKEAMQBA=="

        internal fun isSpotifyCanvasUrl(url: String?): Boolean {
            if (url.isNullOrBlank()) return false
            return url.contains("scdn.co", ignoreCase = true) ||
                url.contains("spotify", ignoreCase = true)
        }

        internal fun shouldLoadSpotifyCanvas(
            showCanvas: Boolean,
            prioritizeSpotifyCanvas: Boolean,
            spdcToken: String,
            canvasOverCellular: Boolean,
            meteredConnection: Boolean?
        ): Boolean {
            if (!showCanvas || !prioritizeSpotifyCanvas || spdcToken.isBlank()) return false
            return canvasOverCellular || meteredConnection != true
        }

        internal fun filterEffectiveCanvasUrl(
            url: String?,
            showCanvas: Boolean,
            prioritizeSpotifyCanvas: Boolean
        ): String? {
            if (url.isNullOrBlank() || !showCanvas || !prioritizeSpotifyCanvas) return null
            if (!isSpotifyCanvasUrl(url)) return null
            return url
        }

        private val playableId = Regex("[A-Za-z0-9_-]{11}")
        private val decoration = Regex(
            """(?i)[(\[]\s*(?:official\s+)?(?:music\s+video|video|audio|lyrics?|lyric\s+video|visualizer|lyrical|full\s+song|hd|4k|hq|from\s+[^)\]]+)\s*[)\]]"""
        )
        private val featuring = Regex("""(?i)[(\[]\s*(?:featuring|feat\.?|ft\.?|with)\s+([^)\]]+)[)\]]""")
        private val remasterTag = Regex("""(?i)(?:[(\[]\s*(?:\d{4}\s*)?remaster(?:ed)?(?:\s*\d{4})?\s*[)\]]|\s*[-–—]\s*(?:\d{4}\s*)?remaster(?:ed)?(?:\s*\d{4})?)""")
        private val separators = Regex("""(?i)\s*[,;&•|/]\s*|\s+(?:feat\.?|ft\.?|featuring|with|x)\s+""")
        private val topic = Regex("""(?i)\s*-\s*topic$""")
        private val vevo = Regex("""(?i)vevo$""")
        private val punctuation = Regex("""[^\p{L}\p{N}\p{M}]+""")
        private val cjkRegex = Regex("""[\p{IsHan}\p{IsHiragana}\p{IsKatakana}\p{IsHangul}]""")
        private val cyrillicRegex = Regex("""\p{IsCyrillic}""")

        private fun key(text: String) = java.text.Normalizer.normalize(text.replace('_', ' '), java.text.Normalizer.Form.NFC)
            .lowercase().replace(punctuation, " ").replace(Regex("\\s+"), " ").trim()

        private fun cleanTitleForMatch(title: String, artist: String): String {
            val noUnderscore = title.replace('_', ' ')
            val stripped = noUnderscore
                .replace(featuring, " ")
                .replace(decoration, " ")
                .replace(remasterTag, " ")
            return TrackMatcher.cleanTitle(stripped, artist.replace('_', ' '))
        }

        private fun credits(names: String, title: String): Set<String> {
            val cleanTitle = title.replace('_', ' ')
            val extra = featuring.findAll(cleanTitle).map { it.groupValues[1] }
            return (sequenceOf(names.replace('_', ' ').replace(topic, "").replace(vevo, "")) + extra)
                .flatMap { separators.splitToSequence(it) }
                .map(::key)
                .filter { it.isNotBlank() && it != "unknown artist" && it != "various artists" }
                .toSet()
        }

        private fun sameArtistToken(a: String, b: String): Boolean {
            if (a == b) return true
            val aCompact = a.replace(" ", "")
            val bCompact = b.replace(" ", "")
            return aCompact.isNotEmpty() && aCompact == bCompact
        }

        private fun symmetricTokenOverlap(aKey: String, bKey: String): Double {
            val aTokens = aKey.split(' ').filter { it.isNotBlank() }.toSet()
            val bTokens = bKey.split(' ').filter { it.isNotBlank() }.toSet()
            if (aTokens.size < 2 || bTokens.size < 2) return 0.0
            val overlap = aTokens.intersect(bTokens).size
            val maxSize = maxOf(aTokens.size, bTokens.size)
            return overlap.toDouble() / maxSize.toDouble()
        }

        /**
         * Scores and selects the best playable YouTube/catalog match for a scraped Spotify track using
         * code (ISRC), adaptive title normalization (including `_`, `(From ...)`, `Artist - Title`),
         * artist overlap, and duration/time matching while keeping strict altered-version isolation.
         */
        internal fun selectBestYouTubeMatch(track: ScrapedTrack, results: List<SearchResult>): SearchResult? {
            if (track.unavailable) return null
            val rawTargetTitle = key(track.title.replace(featuring, "").replace(decoration, "").replace(remasterTag, ""))
            val cleanTargetTitleStr = cleanTitleForMatch(track.title, track.artist)
            val cleanTargetTitle = key(cleanTargetTitleStr)
            if (rawTargetTitle.isBlank() && cleanTargetTitle.isBlank()) return null

            val targetArtists = credits(track.allArtists.ifBlank { track.artist }, track.title)
            if (targetArtists.isEmpty()) return null

            val targetAltered = TrackMatcher.extractAlteredVersions(track.title.replace('_', ' '))
            val targetHasCjk = cjkRegex.containsMatchIn(track.title) || cjkRegex.containsMatchIn(track.artist)
            val targetHasCyrillic = cyrillicRegex.containsMatchIn(track.title) || cyrillicRegex.containsMatchIn(track.artist)
            val targetTitleWords = (rawTargetTitle.split(' ') + cleanTargetTitle.split(' ')).filter { it.isNotBlank() }.toSet()

            data class ScoredCandidate(
                val result: SearchResult,
                val score: Int,
                val isSong: Boolean,
                val durationDiff: Int,
            )

            val eligible = results.mapNotNull { candidate ->
                if (candidate.type !in setOf("song", "video") || !playableId.matches(candidate.videoId)) return@mapNotNull null
                if (TrackMatcher.isPreviewSnippet(candidate.title) || TrackMatcher.isPreviewSnippet(candidate.videoId)) return@mapNotNull null

                val hasBothIsrc = !track.isrc.isNullOrBlank() && !candidate.isrc.isNullOrBlank()
                val sameIsrc = hasBothIsrc && track.isrc.equals(candidate.isrc, ignoreCase = true)
                if (hasBothIsrc && !sameIsrc) return@mapNotNull null

                if (track.language != null && candidate.recordingLanguage != null &&
                    !track.language.substringBefore('-').equals(candidate.recordingLanguage.substringBefore('-'), true)
                ) {
                    return@mapNotNull null
                }

                val candHasCjk = cjkRegex.containsMatchIn(candidate.title) || cjkRegex.containsMatchIn(candidate.uploader)
                if (targetHasCjk != candHasCjk) return@mapNotNull null
                val candHasCyrillic = cyrillicRegex.containsMatchIn(candidate.title) || cyrillicRegex.containsMatchIn(candidate.uploader)
                if (targetHasCyrillic != candHasCyrillic) return@mapNotNull null

                val candAltered = TrackMatcher.extractAlteredVersions(candidate.title.replace('_', ' '))
                if (!sameIsrc && candAltered != targetAltered) return@mapNotNull null

                val rawCandTitle = key(candidate.title.replace(featuring, "").replace(decoration, "").replace(remasterTag, ""))
                val cleanCandTitle = key(cleanTitleForMatch(candidate.title, candidate.uploader))
                val cleanCandWithTargetArtist = key(cleanTitleForMatch(candidate.title, track.artist))
                if (rawCandTitle.isBlank() && cleanCandTitle.isBlank()) return@mapNotNull null

                val targetKeys = setOf(rawTargetTitle, cleanTargetTitle).filter { it.isNotBlank() }
                val candKeys = setOf(rawCandTitle, cleanCandTitle, cleanCandWithTargetArtist).filter { it.isNotBlank() }
                val exactRawMatch = rawTargetTitle.isNotBlank() && rawTargetTitle == rawCandTitle
                val exactCleanMatch = targetKeys.any { it in candKeys }
                val overlapScore = if (exactCleanMatch) 1.0 else {
                    targetKeys.maxOfOrNull { tk -> candKeys.maxOfOrNull { ck -> symmetricTokenOverlap(tk, ck) } ?: 0.0 } ?: 0.0
                }
                val titleScore = when {
                    exactRawMatch -> 500
                    exactCleanMatch -> 440
                    overlapScore >= 0.80 -> 300
                    else -> return@mapNotNull null
                }

                val candArtists = credits(candidate.uploader, candidate.title)
                val overlapCount = targetArtists.count { tw -> candArtists.any { ca -> sameArtistToken(tw, ca) } }
                val candTitleKey = key(candidate.title)
                val artistInCandTitle = targetArtists.any { tw ->
                    tw.length >= 3 && tw !in targetTitleWords && candTitleKey.contains(tw)
                }
                val isDistributor = TrackMatcher.isDistributorLabel(candidate.uploader) ||
                    candidate.uploader.isBlank() ||
                    candidate.uploader.equals("Various Artists", ignoreCase = true)
                val titleLooksDelimited = candidate.title.contains("-") || candidate.title.contains("|") || candidate.title.contains("•")
                val hasArtistEvidence = overlapCount > 0 || (artistInCandTitle && (isDistributor || titleLooksDelimited))
                if (!hasArtistEvidence) return@mapNotNull null

                val isVideo = candidate.type == "video"
                val timed = track.durationSec > 0 && candidate.durationSeconds > 0
                if (candidate.durationSeconds in 1..TrackMatcher.MIN_FULL_TRACK_SEC &&
                    (track.durationSec == 0 || track.durationSec > TrackMatcher.MIN_FULL_TRACK_SEC)
                ) {
                    return@mapNotNull null
                }
                val diff = if (timed) kotlin.math.abs(track.durationSec - candidate.durationSeconds) else Int.MAX_VALUE
                val maxAllowedDiff = when {
                    sameIsrc -> 30
                    isVideo -> 45
                    else -> 15
                }
                if (timed && diff > maxAllowedDiff) return@mapNotNull null
                // Require strong title + direct artist overlap when candidate lacks duration (e.g. topMatch card)
                if (!timed && !sameIsrc && !(exactCleanMatch && overlapCount > 0)) return@mapNotNull null

                val durationScore = when {
                    !timed -> 0
                    diff == 0 -> 320
                    diff <= 3 -> 300 - diff * 20
                    diff <= 8 -> 200 - (diff - 3) * 15
                    diff <= 15 -> 100 - (diff - 8) * 8
                    else -> 30
                }
                val artistScore = (overlapCount * 150) +
                    (if (candArtists.isNotEmpty() && candArtists == targetArtists) 120 else 0) +
                    (if (overlapCount == 0 && artistInCandTitle) 100 else 0)

                val isrcBonus = if (sameIsrc) 2000 else 0
                val typeBonus = if (!isVideo) 180 else 0
                val topicBonus = if (candidate.uploader.endsWith(" - Topic", ignoreCase = true)) 30 else 0

                val targetAlbum = key(track.album)
                val candAlbum = key(candidate.albumName.orEmpty())
                val albumBonus = when {
                    targetAlbum.isBlank() || candAlbum.isBlank() -> 0
                    targetAlbum == candAlbum -> 100
                    targetAlbum.length >= 4 && candAlbum.length >= 4 &&
                        (targetAlbum.contains(candAlbum) || candAlbum.contains(targetAlbum)) -> 40
                    else -> 0
                }
                val explicitBonus = when {
                    track.isExplicit == null || candidate.isExplicit == null -> 0
                    track.isExplicit == candidate.isExplicit -> 40
                    else -> -25
                }
                val langBonus = if (track.language != null && candidate.recordingLanguage != null) 25 else 0
                val remasterBonus = if (remasterTag.containsMatchIn(track.title) == remasterTag.containsMatchIn(candidate.title)) 20 else 0

                val total = isrcBonus + titleScore + artistScore + durationScore + typeBonus +
                    topicBonus + albumBonus + explicitBonus + langBonus + remasterBonus
                ScoredCandidate(candidate, total, !isVideo, diff)
            }

            return eligible
                .sortedWith(
                    compareByDescending<ScoredCandidate> { it.score }
                        .thenByDescending { it.isSong }
                        .thenBy { it.durationDiff }
                        .thenByDescending { it.result.views }
                        .thenBy { it.result.videoId }
                )
                .firstOrNull()
                ?.result
        }

        internal suspend fun matchTrack(service: MusicService, track: ScrapedTrack): SearchResult? {
            if (track.unavailable || track.title.isBlank() || (track.artist.isBlank() && track.allArtists.isBlank())) return null
            val cleanTitle = cleanTitleForMatch(track.title, track.artist).ifBlank { track.title.replace('_', ' ').trim() }
            val allArtistTokens = track.allArtists.ifBlank { track.artist }
                .replace('_', ' ')
                .split(separators)
                .map { it.trim() }
                .filter { it.isNotBlank() && !TrackMatcher.isDistributorLabel(it) }
                .distinct()
            val primaryArtist = TrackMatcher.primaryArtist(track.artist.ifBlank { track.allArtists })
                .ifBlank { allArtistTokens.firstOrNull().orEmpty() }
            val secondaryArtist = allArtistTokens.getOrNull(1)

            val queryPlan = buildList {
                if (!track.isrc.isNullOrBlank()) {
                    add("\"${track.isrc.trim()}\"" to null)
                }
                if (primaryArtist.isNotBlank()) {
                    add("$cleanTitle $primaryArtist".trim() to SONGS_SEARCH_FILTER)
                    add("$cleanTitle $primaryArtist".trim() to null)
                }
                if (!secondaryArtist.isNullOrBlank() && !secondaryArtist.equals(primaryArtist, ignoreCase = true)) {
                    add("$cleanTitle $secondaryArtist".trim() to SONGS_SEARCH_FILTER)
                }
                if (cleanTitle.isNotBlank()) {
                    add(cleanTitle to SONGS_SEARCH_FILTER)
                    add(cleanTitle to null)
                }
            }.distinct()

            val pool = mutableListOf<SearchResult>()
            for ((query, filter) in queryPlan) {
                val response = service.searchYouTubeMusic(query, null, filter)
                if (response.unavailable) throw IOException("Music catalog unavailable. Try syncing later.")
                response.topMatch?.let(pool::add)
                pool.addAll(response.results)
                selectBestYouTubeMatch(track, pool)?.let { return it }
            }
            return null
        }
    }

    private fun cleanTitle(raw: String): String {
        return raw
            .replace(Regex("(?i)\\s*[\\[(](official\\s*(music\\s*)?video|video|audio|visualizer|lyric\\s*video|remaster(ed)?)[^\\])]*[\\])]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    /**
     * Retrieves the official Spotify Canvas video loop for the active playing track.
     * Requires a user-configured sp_dc session token and the Prioritize Video Canvas option.
     */
    suspend fun getCanvasUrl(title: String, artist: String, album: String = ""): String? = withContext(Dispatchers.IO) {
        val spdc = userPreferencesManager.spotifySpdcToken
        if (!shouldLoadSpotifyCanvas(
                showCanvas = userPreferencesManager.showCanvas,
                prioritizeSpotifyCanvas = userPreferencesManager.prioritizeSpotifyCanvas,
                spdcToken = spdc,
                canvasOverCellular = userPreferencesManager.canvasOverCellular,
                meteredConnection = userPreferencesManager.meteredConnection
            )
        ) {
            return@withContext null
        }
        val spotifyUrl = SpotifyCanvas.search(title, artist, spdc, album)
        filterEffectiveCanvasUrl(
            url = spotifyUrl,
            showCanvas = userPreferencesManager.showCanvas,
            prioritizeSpotifyCanvas = userPreferencesManager.prioritizeSpotifyCanvas
        )
    }

    /**
     * Scrapes a Spotify track URL ([SpotifyEntityType.TRACK]) and resolves it to a playable
     * YouTube track without creating a standalone playlist in the local database, so the UI can
     * ask which playlist the user wants to place it in.
     */
    suspend fun resolveSingleSpotifyTrack(target: SpotifyTarget): com.nocturne.music.core.music.SearchResult =
        withContext(Dispatchers.IO) {
            val scraped = SpotifyScraper.scrape(target)
            val track = scraped.tracks.firstOrNull()
                ?: throw IllegalStateException("Could not load metadata for this Spotify track.")

            check(target.type == SpotifyEntityType.TRACK && !track.unavailable) { "Spotify track unavailable." }
            val matched = matchTrack(musicService.get(), track)
                ?: error("No verified recording for '${track.title}' by ${track.artist}.")

            matched.copy(
                title = matched.title.ifBlank { track.title },
                uploader = track.allArtists.ifBlank { matched.uploader.ifBlank { track.artist } },
                thumbnailUrl = matched.thumbnailUrl.ifBlank { track.coverArtUrl.orEmpty() },
                albumName = matched.albumName ?: track.album.takeIf { it.isNotBlank() },
                durationSeconds = matched.durationSeconds.takeIf { it > 0 } ?: track.durationSec,
                recordingLanguage = track.language ?: matched.recordingLanguage
            )
        }

    private val importMutex = Mutex()

    suspend fun importSpotify(urlOrId: String): ScrapedSpotifyResult = withContext(Dispatchers.IO) {
        val raw = urlOrId.trim()
        val target = SpotifyScraper.resolveTarget(raw)
            ?: raw.takeIf { it.matches(Regex("[a-zA-Z0-9]{22}")) }
                ?.let { SpotifyTarget(SpotifyEntityType.PLAYLIST, it, "https://open.spotify.com/playlist/$it") }
            ?: error("Invalid Spotify playlist or album link.")
        require(target.type != SpotifyEntityType.TRACK) { "Choose a playlist for this track." }
        val tag = if (target.type == SpotifyEntityType.ALBUM) "spotify:album:${target.id}" else target.id
        val name = "spotify-import-$tag"
        val work = WorkManager.getInstance(context)
        importMutex.withLock {
            check(work.getWorkInfosForUniqueWork(name).get(10, TimeUnit.SECONDS).none { !it.state.isFinished }) {
                "This playlist is already syncing."
            }
            val existing = playlistDao.getPlaylistBySpotifyId(tag)
            val scraped = SpotifyScraper.scrape(target)
            val localId = if (existing == null) {
                val title = PlaylistRepository.resolveUniquePlaylistName(playlistDao, scraped.title, "Spotify")
                playlistDao.insertPlaylist(PlaylistEntity(name = title, spotifyPlaylistId = tag, coverArtUrl = scraped.coverArtUrl))
            } else {
                check(playlistDao.getPlaylistByIdSync(existing.id)?.spotifyPlaylistId == tag) {
                    "Playlist removed while refreshing."
                }
                existing.id
            }
            val file = File.createTempFile("spotify_${localId}_", ".json", context.noBackupFilesDir)
            try {
                file.writeText(Json.encodeToString(scraped.tracks))
                val request = OneTimeWorkRequestBuilder<SpotifySyncWorker>()
                    .setBackoffCriteria(androidx.work.BackoffPolicy.LINEAR, 10, TimeUnit.SECONDS)
                    .setInputData(workDataOf("playlistId" to localId, "source" to tag, "file" to file.name,
                        "verifiedEnd" to scraped.verifiedEnd))
                    .build()
                work.enqueueUniqueWork(name, ExistingWorkPolicy.KEEP, request).result.get(10, TimeUnit.SECONDS)
            } catch (e: Exception) {
                // An enqueue timeout can still commit. Leave that input available to the worker.
                if (e !is java.util.concurrent.TimeoutException) file.delete()
                throw e
            }
            scraped
        }
    }

    /**
     * Backward-compatible helper for existing callers.
     */
    suspend fun importPlaylistViaEmbed(playlistId: String) {
        importSpotify(playlistId)
    }
}
