package com.nocturne.music.core.data.speeddial

import com.nocturne.music.core.playback.QueueContext
import com.nocturne.music.core.playback.QueueSourceType
import kotlin.math.ln

/**
 * The ordered Speed dial layout: pinned entries first (most recently pinned first), then
 * recent/frequent listening entries, sliced into [SpeedDialRanking.PAGE_COUNT] pages.
 */
data class SpeedDialArrangement(
    val pinned: List<SpeedDialEntry>,
    val recent: List<SpeedDialEntry>,
    val tiles: List<SpeedDialEntry>,
    val pages: List<List<SpeedDialEntry>>
)

/**
 * Pure Speed dial selection and paging logic.
 *
 * Selection rules:
 *  - pinned entries are capped at [MAX_PINNED] and sorted by most recent pin first;
 *  - remaining slots (up to [MAX_TILES]) are filled with deduplicated listening entries ranked
 *    by a blend of play count (frequency) and recency;
 *  - the result is sliced into [PAGE_COUNT] pages of [PAGE_SIZE] tiles (a 3×3 grid each).
 */
object SpeedDialRanking {
    const val MAX_PINNED = 6
    const val PAGE_COUNT = 3
    const val PAGE_SIZE = 9
    const val MAX_TILES = PAGE_COUNT * PAGE_SIZE

    private const val FREQUENCY_WEIGHT = 1.5
    private const val RECENCY_WEIGHT = 2.0
    private const val DAY_MS = 86_400_000.0

    /**
     * Deterministic listening score: frequency grows logarithmically with play count, recency
     * decays hyperbolically with age (fresh plays are worth up to [RECENCY_WEIGHT]).
     */
    fun score(entry: SpeedDialEntry, nowMs: Long): Double {
        val plays = entry.playCount.coerceAtLeast(0)
        val frequency = FREQUENCY_WEIGHT * ln(1.0 + plays)
        val recency = if (entry.lastPlayedAt <= 0L) {
            0.0
        } else {
            val ageDays = (nowMs - entry.lastPlayedAt).coerceAtLeast(0L) / DAY_MS
            RECENCY_WEIGHT / (1.0 + ageDays)
        }
        return frequency + recency
    }

    /** Merges duplicate ids, preferring pinned state and keeping the highest play statistics. */
    fun dedupe(entries: List<SpeedDialEntry>): List<SpeedDialEntry> {
        val merged = LinkedHashMap<String, SpeedDialEntry>()
        for (entry in entries) {
            val id = entry.id.trim()
            if (id.isBlank()) continue
            val clean = if (id == entry.id) entry else entry.copy(id = id)
            val existing = merged[id]
            merged[id] = if (existing == null) clean else {
                existing.copy(
                    title = existing.title.ifBlank { clean.title },
                    artworkUrl = existing.artworkUrl.ifBlank { clean.artworkUrl },
                    isPinned = existing.isPinned || clean.isPinned,
                    pinnedAt = maxOf(
                        if (existing.isPinned) existing.pinnedAt else 0L,
                        if (clean.isPinned) clean.pinnedAt else 0L
                    ),
                    playCount = maxOf(existing.playCount, clean.playCount),
                    lastPlayedAt = maxOf(existing.lastPlayedAt, clean.lastPlayedAt)
                )
            }
        }
        return merged.values.toList()
    }

    fun arrange(
        entries: List<SpeedDialEntry>,
        nowMs: Long = System.currentTimeMillis()
    ): SpeedDialArrangement {
        val deduped = dedupe(entries)

        // Pinned: newest pin first, hard-capped at MAX_PINNED. Any extra pinned rows (which the
        // repository never creates) are dropped rather than allowed to overflow the cap.
        val pinned = deduped
            .filter { it.isPinned }
            .sortedWith(
                compareByDescending<SpeedDialEntry> { it.pinnedAt }
                    .thenByDescending { it.lastPlayedAt }
                    .thenBy { it.id }
            )
            .take(MAX_PINNED)

        val pinnedIds = pinned.mapTo(HashSet()) { it.id }
        val recent = deduped
            .asSequence()
            .filter { !it.isPinned && it.id !in pinnedIds }
            .sortedWith(
                compareByDescending<SpeedDialEntry> { score(it, nowMs) }
                    .thenByDescending { it.lastPlayedAt }
                    .thenByDescending { it.playCount }
                    .thenBy { it.id }
            )
            .take((MAX_TILES - pinned.size).coerceAtLeast(0))
            .toList()

        val tiles = pinned + recent
        return SpeedDialArrangement(
            pinned = pinned,
            recent = recent,
            tiles = tiles,
            pages = pages(tiles)
        )
    }

    /** Splits tiles into exactly [PAGE_COUNT] pages of at most [PAGE_SIZE] entries. */
    fun pages(tiles: List<SpeedDialEntry>): List<List<SpeedDialEntry>> {
        val limited = tiles.take(MAX_TILES)
        return List(PAGE_COUNT) { page ->
            limited.drop(page * PAGE_SIZE).take(PAGE_SIZE)
        }
    }

    /**
     * True when a tile should render its active white border:
     *  - a track tile matching the currently playing track, or
     *  - a container tile matching the source of the active playback queue.
     */
    fun isHighlighted(
        entry: SpeedDialEntry,
        currentTrackId: String?,
        activeContext: QueueContext?
    ): Boolean {
        if (entry.type == SpeedDialType.TRACK) {
            return !currentTrackId.isNullOrBlank() && entry.id == currentTrackId
        }
        val context = activeContext ?: return false
        val sourceId = context.sourceId ?: return false
        if (sourceId != entry.id) return false
        return when (entry.type) {
            SpeedDialType.ALBUM -> context.sourceType == QueueSourceType.ALBUM
            SpeedDialType.ARTIST -> context.sourceType == QueueSourceType.ARTIST
            SpeedDialType.PLAYLIST ->
                context.sourceType == QueueSourceType.REMOTE_PLAYLIST ||
                    context.sourceType == QueueSourceType.PLAYLIST
            SpeedDialType.RADIO ->
                context.sourceType == QueueSourceType.REMOTE_PLAYLIST ||
                    context.sourceType == QueueSourceType.PLAYLIST
            SpeedDialType.TRACK -> false
        }
    }
}
