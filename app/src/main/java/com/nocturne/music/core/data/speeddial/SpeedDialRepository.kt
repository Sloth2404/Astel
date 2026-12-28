package com.nocturne.music.core.data.speeddial

import com.nocturne.music.core.data.local.HistoryDao
import com.nocturne.music.core.data.local.HistoryEntity
import com.nocturne.music.core.data.local.SpeedDialDao
import com.nocturne.music.core.data.local.SpeedDialEntity
import com.nocturne.music.core.data.local.toEntity
import com.nocturne.music.core.utils.NocturneLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Local, reactive store for Speed dial.
 *
 * Persistence is the Room `speed_dial` table (pin state + play statistics). The existing
 * playback `history` table is merged in as a read-only fallback so users upgrading from an
 * older build immediately see their recent/frequent listening items without a rescan.
 */
@Singleton
class SpeedDialRepository @Inject constructor(
    private val speedDialDao: SpeedDialDao,
    private val historyDao: HistoryDao
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutateMutex = Mutex()

    private val storedFlow = speedDialDao.observeAll().catch { emit(emptyList()) }
    private val historyFlow = historyDao.getRecentHistory(100).catch { emit(emptyList()) }

    /** Ranked Speed dial tiles (max 27), kept current from the database. */
    val entries: StateFlow<List<SpeedDialEntry>> =
        combine(storedFlow, historyFlow) { stored, history ->
            SpeedDialRanking.arrange(mergeWithHistory(stored.map { it.toDomain() }, history)).tiles
        }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    /** Records the start of a track play (increments play count, refreshes recency). */
    fun recordTrackPlay(videoId: String, title: String, artworkUrl: String) {
        val id = videoId.trim()
        val cleanTitle = title.trim()
        if (id.isBlank() || cleanTitle.isBlank()) return
        scope.launch {
            try {
                mutateMutex.withLock {
                    val now = System.currentTimeMillis()
                    val existing = speedDialDao.getById(id)?.toDomain()
                    val base = existing ?: SpeedDialEntry(
                        id = id,
                        title = cleanTitle,
                        artworkUrl = artworkUrl.trim(),
                        type = SpeedDialType.TRACK
                    )
                    speedDialDao.upsert(
                        base.copy(
                            title = base.title.ifBlank { cleanTitle },
                            artworkUrl = base.artworkUrl.ifBlank { artworkUrl.trim() },
                            playCount = base.playCount.coerceAtLeast(0) + 1,
                            lastPlayedAt = maxOf(now, base.lastPlayedAt)
                        ).toEntity()
                    )
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                NocturneLog.w("SpeedDialRepository", "Failed to record track play", e)
            }
        }
    }

    /** Records the start of an album / playlist / artist / radio session from a container. */
    fun recordContainerPlay(id: String, title: String, artworkUrl: String, type: SpeedDialType) {
        val cleanId = id.trim()
        if (cleanId.isBlank() || type == SpeedDialType.TRACK) return
        scope.launch {
            try {
                mutateMutex.withLock {
                    val now = System.currentTimeMillis()
                    val existing = speedDialDao.getById(cleanId)?.toDomain()
                    val base = existing ?: SpeedDialEntry(
                        id = cleanId,
                        title = title.trim(),
                        artworkUrl = artworkUrl.trim(),
                        type = type
                    )
                    speedDialDao.upsert(
                        base.copy(
                            title = title.trim().ifBlank { base.title },
                            artworkUrl = artworkUrl.trim().ifBlank { base.artworkUrl },
                            type = type,
                            playCount = base.playCount.coerceAtLeast(0) + 1,
                            lastPlayedAt = maxOf(now, base.lastPlayedAt)
                        ).toEntity()
                    )
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                NocturneLog.w("SpeedDialRepository", "Failed to record container play", e)
            }
        }
    }

    /**
     * Toggles the pin state of [entry]. Pinning is refused when [SpeedDialRanking.MAX_PINNED]
     * other entries are already pinned, returning [SpeedDialPinResult.LimitReached] so the UI can
     * explain the limit instead of silently dropping an older pin.
     */
    suspend fun togglePin(entry: SpeedDialEntry): SpeedDialPinResult = mutateMutex.withLock {
        val id = entry.id.trim()
        if (id.isBlank()) return@withLock SpeedDialPinResult.Unpinned(entry)
        val now = System.currentTimeMillis()
        val existing = speedDialDao.getById(id)?.toDomain()
        val current = existing ?: entry.copy(id = id)

        if (current.isPinned) {
            val updated = current.copy(isPinned = false, pinnedAt = 0L)
            speedDialDao.upsert(updated.toEntity())
            return@withLock SpeedDialPinResult.Unpinned(updated)
        }

        val all = speedDialDao.getAll()
        val pinnedCount = all.count { it.isPinned }
        if (pinnedCount >= SpeedDialRanking.MAX_PINNED) {
            return@withLock SpeedDialPinResult.LimitReached(SpeedDialRanking.MAX_PINNED)
        }

        val newestPin = all.maxOfOrNull { it.pinnedAt } ?: 0L
        val merged = current.copy(
            title = current.title.ifBlank { entry.title },
            artworkUrl = current.artworkUrl.ifBlank { entry.artworkUrl },
            isPinned = true,
            // Strictly increasing so "most recently pinned first" is stable even within one ms.
            pinnedAt = maxOf(now, newestPin + 1L),
            playCount = maxOf(current.playCount, entry.playCount),
            lastPlayedAt = maxOf(current.lastPlayedAt, entry.lastPlayedAt)
        )
        speedDialDao.upsert(merged.toEntity())
        SpeedDialPinResult.Pinned(merged)
    }

    internal fun mergeWithHistory(
        stored: List<SpeedDialEntry>,
        history: List<HistoryEntity>
    ): List<SpeedDialEntry> {
        if (history.isEmpty()) return stored
        val merged = LinkedHashMap<String, SpeedDialEntry>(stored.size + history.size)
        for (entry in stored) {
            val id = entry.id.trim()
            if (id.isNotBlank()) merged[id] = entry
        }
        for (item in history) {
            val id = item.videoId.trim()
            if (id.isBlank()) continue
            val existing = merged[id]
            if (existing == null) {
                if (item.title.isBlank()) continue
                merged[id] = SpeedDialEntry(
                    id = id,
                    title = item.title,
                    artworkUrl = item.thumbnailUrl,
                    type = SpeedDialType.TRACK,
                    isPinned = false,
                    pinnedAt = 0L,
                    playCount = item.playCount.coerceAtLeast(1),
                    lastPlayedAt = item.timestampMs
                )
            } else {
                merged[id] = existing.copy(
                    playCount = maxOf(existing.playCount, item.playCount),
                    lastPlayedAt = maxOf(existing.lastPlayedAt, item.timestampMs)
                )
            }
        }
        return merged.values.toList()
    }
}
