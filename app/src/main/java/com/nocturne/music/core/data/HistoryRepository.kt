package com.nocturne.music.core.data

import com.nocturne.music.core.data.local.HistoryDao
import com.nocturne.music.core.data.local.HistoryEntity
import com.nocturne.music.core.music.SearchResult
import com.nocturne.music.core.utils.TrackNormalizer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

const val HISTORY_SOURCE_MANUAL = "manual"
const val HISTORY_SOURCE_AUTO = "auto"

/**
 * Resolves the persisted `lastSource` for an incoming play.
 *
 * An automatic continuation (queue auto-advance, radio, automix) must never erase the fact that
 * the song was previously started manually by the user: manual entries stay visible in Home's
 * Recently Played. Conversely, an automatically-only song remains `auto` until the user starts
 * it explicitly. Non-auto legacy sources (`home`, `search`, ...) were always manual contexts and
 * therefore count as manual as well.
 */
internal fun resolveHistoryOrigin(previousSource: String?, incomingSource: String): String {
    val incoming = incomingSource.trim().lowercase().ifBlank { HISTORY_SOURCE_MANUAL }
    if (incoming == HISTORY_SOURCE_AUTO && !previousSource.isNullOrBlank() &&
        !previousSource.equals(HISTORY_SOURCE_AUTO, ignoreCase = true)
    ) {
        return previousSource
    }
    return incoming
}

data class HistoryItem(
    val result: SearchResult,
    val timestamp: String,
    val timestampMs: Long,
    val source: String = "home",
    val playCount: Int = 1
) {
    /** True when this song was started by an explicit user action, not by auto-advance/radio. */
    val isManualPlay: Boolean
        get() = !source.equals(HISTORY_SOURCE_AUTO, ignoreCase = true)
}

@Singleton
class HistoryRepository @Inject constructor(
    private val historyDao: HistoryDao
) {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    init {
        scope.launch {
            sanitizeHistoryDuplicates()
        }
    }

    // Convert Room flow to HistoryItem flow for existing UI compatibility
    val history: StateFlow<List<HistoryItem>> = historyDao.getRecentHistory(100)
        .map { entities -> 
            entities.map { HistoryItem(it.toSearchResult(), it.timestampStr, it.timestampMs, it.lastSource, it.playCount) }
        }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    private val _recentSearches = MutableStateFlow<List<String>>(emptyList())
    val recentSearches: StateFlow<List<String>> = _recentSearches.asStateFlow()

    val totalPlayedCount: StateFlow<Int> = historyDao.getTotalPlayedCount()
        .map { it ?: 0 }
        .stateIn(scope, SharingStarted.Eagerly, 0)

    fun addTrack(result: SearchResult, source: String = "home") {
        scope.launch {
            try {
                val now = System.currentTimeMillis()
                val timestamp = SimpleDateFormat("MMM dd, hh:mm a", Locale.getDefault()).format(Date(now))
                val previous = historyDao.getTrackById(result.videoId) ?: run {
                    val key = TrackNormalizer.createTrackKey(result.title, result.uploader)
                    historyDao.getAllHistory().firstOrNull {
                        TrackNormalizer.createTrackKey(it.title, it.uploader) == key
                    }
                }
                val count = (previous?.playCount ?: 0) + 1
                val origin = resolveHistoryOrigin(previous?.lastSource, source)
                // An automatic continuation of a manually played song keeps that song's manual
                // play timestamp, so it cannot jump to the top of Recently Played without a new
                // explicit user play. Auto-only songs still refresh normally for full history.
                val keepManualTimestamp = source.equals(HISTORY_SOURCE_AUTO, ignoreCase = true) &&
                    previous != null &&
                    !previous.lastSource.equals(HISTORY_SOURCE_AUTO, ignoreCase = true)
                val recordedAtMs = if (keepManualTimestamp) previous?.timestampMs ?: now else now
                val recordedAtText = if (keepManualTimestamp) previous?.timestampStr ?: timestamp else timestamp
                historyDao.recordPlay(
                    HistoryEntity.fromSearchResult(result, recordedAtMs, recordedAtText, count, origin),
                    previous?.videoId
                )
            } catch (e: android.database.sqlite.SQLiteException) {
                com.nocturne.music.core.utils.NocturneLog.w("HistoryRepository", "Could not save playback history", e)
            }
        }
    }

    private suspend fun sanitizeHistoryDuplicates() {
        try {
            val all = historyDao.getAllHistory()
            if (all.size <= 1) return

            val grouped = all.groupBy { TrackNormalizer.createTrackKey(it.title, it.uploader) }
            for ((_, tracks) in grouped) {
                if (tracks.size > 1) {
                    val sorted = tracks.sortedByDescending { it.timestampMs }
                    val winner = sorted.first()
                    val duplicates = sorted.drop(1)
                    val combinedPlayCount = tracks.sumOf { it.playCount }

                    for (dup in duplicates) {
                        historyDao.deleteTrack(dup.videoId)
                    }

                    if (winner.playCount != combinedPlayCount) {
                        historyDao.insertOrUpdate(winner.copy(playCount = combinedPlayCount))
                    }
                }
            }
        } catch (e: Exception) {
            com.nocturne.music.core.utils.NocturneLog.w("HistoryRepository", "Failed to sanitize history duplicates", e)
        }
    }

    fun removeTrack(videoId: String) {
        scope.launch {
            historyDao.deleteTrack(videoId)
        }
    }

    suspend fun getTopArtists(limit: Int = 5): List<String> {
        val all = historyDao.getAllHistory()
        if (all.isEmpty()) return emptyList()

        // Group by normalized artist name to aggregate play counts across spelling/Topic variations
        val artistGroups = all.groupBy { TrackNormalizer.normalizeArtist(it.uploader) }
            .filterKeys { it.isNotBlank() }

        return artistGroups.entries
            .map { entry ->
                val totalPlays = entry.value.sumOf { it.playCount }
                val canonicalName = entry.value
                    .map { it.uploader.replace(Regex("""(?i)\s*-\s*topic\b"""), "").trim() }
                    .firstOrNull { it.isNotBlank() } ?: entry.key
                canonicalName to totalPlays
            }
            .sortedByDescending { it.second }
            .map { it.first }
            .distinct()
            .take(limit)
    }

    fun addSearchQuery(query: String) {
        val current = _recentSearches.value.toMutableList()
        current.remove(query)
        current.add(0, query)
        if (current.size > 10) {
            current.removeAt(current.size - 1)
        }
        _recentSearches.value = current
    }

    fun removeSearchQuery(query: String) {
        val current = _recentSearches.value.toMutableList()
        current.remove(query)
        _recentSearches.value = current
    }

    fun clearRecentSearches() {
        _recentSearches.value = emptyList()
    }

    fun clearHistory() {
        scope.launch {
            historyDao.clearHistory()
        }
    }
}
