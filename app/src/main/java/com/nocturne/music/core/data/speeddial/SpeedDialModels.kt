package com.nocturne.music.core.data.speeddial

import com.nocturne.music.core.music.SearchResult
import com.nocturne.music.core.playback.QueueSourceType

/**
 * The five kinds of items that can occupy a Speed dial tile.
 *
 * [showsChevron] is true for every container type (album / playlist / artist / radio) — those
 * tiles navigate to a detail screen — and false for tracks, which start playback in place.
 */
enum class SpeedDialType(val wire: String) {
    TRACK("track"),
    ALBUM("album"),
    PLAYLIST("playlist"),
    ARTIST("artist"),
    RADIO("radio");

    val showsChevron: Boolean get() = this != TRACK
    val isContainer: Boolean get() = this != TRACK

    companion object {
        fun fromWire(value: String?): SpeedDialType =
            entries.firstOrNull { it.wire.equals(value?.trim(), ignoreCase = true) } ?: TRACK
    }
}

/**
 * A single Speed dial candidate / tile.
 *
 * Every entry carries its persisted play statistics so ranking can be recomputed locally as
 * soon as playback starts or the pin state changes.
 */
data class SpeedDialEntry(
    val id: String,
    val title: String,
    val artworkUrl: String,
    val type: SpeedDialType,
    val isPinned: Boolean = false,
    val pinnedAt: Long = 0L,
    val playCount: Int = 0,
    val lastPlayedAt: Long = 0L
)

/** Outcome of a pin/unpin request, including the human-readable confirmation shown in the UI. */
sealed interface SpeedDialPinResult {
    data class Pinned(val entry: SpeedDialEntry) : SpeedDialPinResult
    data class Unpinned(val entry: SpeedDialEntry) : SpeedDialPinResult
    data class LimitReached(val limit: Int = SpeedDialRanking.MAX_PINNED) : SpeedDialPinResult

    val message: String
        get() = when (this) {
            is Pinned -> "Pinned to Speed dial"
            is Unpinned -> "Removed from Speed dial"
            is LimitReached -> "Speed dial is full — you can pin up to $limit items. Unpin one first."
        }
}

/** Mapping helpers between app search results / playback sources and Speed dial entries. */
object SpeedDialMappings {
    private val RADIO_ID_PREFIXES = listOf("RDAMVM", "RDAT", "RDTMAK", "RDMM", "RDEM")

    fun isRadioId(id: String): Boolean {
        val clean = id.trim()
        return RADIO_ID_PREFIXES.any { clean.startsWith(it) }
    }

    fun typeFor(rawType: String?, id: String): SpeedDialType {
        val t = rawType?.trim()?.lowercase().orEmpty()
        val cleanId = id.trim()
        return when {
            t == "radio" || t == "mix" || t == "radio_station" -> SpeedDialType.RADIO
            isRadioId(cleanId) -> SpeedDialType.RADIO
            t in setOf("album", "single", "ep") ||
                cleanId.startsWith("MPRE") || cleanId.startsWith("OLAK") -> SpeedDialType.ALBUM
            t == "artist" || cleanId.startsWith("UC") || cleanId.startsWith("FEmusic_artist") -> SpeedDialType.ARTIST
            t in setOf("playlist", "chart") ||
                cleanId.startsWith("VL") || cleanId.startsWith("PL") ||
                cleanId.startsWith("RDAMPL") || cleanId.startsWith("RDCLAK") -> SpeedDialType.PLAYLIST
            else -> SpeedDialType.TRACK
        }
    }

    /** Container type for a queue source, or null when the source is not a pinnable container. */
    fun typeForQueueSource(sourceType: QueueSourceType, sourceId: String): SpeedDialType? =
        when (sourceType) {
            QueueSourceType.ALBUM -> SpeedDialType.ALBUM
            QueueSourceType.ARTIST -> SpeedDialType.ARTIST
            QueueSourceType.REMOTE_PLAYLIST ->
                if (isRadioId(sourceId)) SpeedDialType.RADIO else SpeedDialType.PLAYLIST
            else -> null
        }

    fun fromSearchResult(result: SearchResult): SpeedDialEntry = SpeedDialEntry(
        id = result.videoId.trim(),
        title = result.title,
        artworkUrl = result.thumbnailUrl,
        type = typeFor(result.type, result.videoId)
    )
}
