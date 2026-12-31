package com.nocturne.music.features.home

import androidx.compose.runtime.Immutable
import com.nocturne.music.core.components.editorial.formatEditorialDuration
import com.nocturne.music.core.data.HistoryItem
import com.nocturne.music.core.data.speeddial.SpeedDialEntry
import com.nocturne.music.core.data.speeddial.SpeedDialType
import com.nocturne.music.core.utils.TrackNormalizer
import com.nocturne.music.features.home.domain.model.HomeShelf
import com.nocturne.music.features.home.domain.model.HomeTrack

enum class HomeHotPickKind {
    /** An artist from the listener's rotation paired with similar-artist discovery picks. */
    SIMILAR_ARTISTS,
    /** New music shaped by the listener's listening profile. */
    DISCOVERY,
    /** Related artists and another slice of fresh recommendations. */
    ROTATION,
    /** A fresh-track mix using the next slice of recommendations. */
    FRESH_FINDS,
}

/**
 * One circular artwork element on a Hot Picks editorial card. It is either a real artist portrait
 * from the catalog or real track artwork; [label] is only used for accessibility.
 */
@Immutable
data class HomeHotPickVisual(
    val id: String,
    val label: String,
    val artworkUrl: String,
)

/**
 * A Hot Picks editorial recommendation mix. [eyebrow] and [title] form the two-line hierarchy,
 * [visuals] holds one prominent artwork followed by up to two supporting pieces, and [tracks] are
 * the real playable recommendations queued when the card is opened.
 */
@Immutable
data class HomeHotPickCard(
    val id: String,
    val kind: HomeHotPickKind,
    val eyebrow: String,
    val title: String,
    val visuals: List<HomeHotPickVisual>,
    val tracks: List<HomeTrack>,
)

@Immutable
data class HomeHotPicks(
    val tracks: List<HomeTrack>,
    val cards: List<HomeHotPickCard> = emptyList(),
)

/**
 * One entry in Recently Played. Tracks carry a playable [HomeTrack]; containers (album, playlist,
 * artist, radio) carry their navigation target in [id].
 */
@Immutable
data class HomeRecentItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val artworkUrl: String,
    val type: SpeedDialType,
    val timestampMs: Long,
    val track: HomeTrack? = null,
)

enum class HomeCollectionKind { LIKED_SONGS, PLAYLIST, ARTIST_MIX, SHELF_MIX }

/**
 * A "Made for You" tile. Every tile comes from a real local collection (liked songs, a user or
 * artist playlist) or a cached shelf derived from the listener's own history; nothing is invented.
 */
@Immutable
data class HomeMadeForYouItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val artworkUrl: String,
    val kind: HomeCollectionKind,
    val playlistId: Long? = null,
    val tracks: List<HomeTrack> = emptyList(),
)

@Immutable
data class HomeArtistItem(
    val id: String,
    val name: String,
    val artworkUrl: String,
    /** Resolved YouTube artist browse id when known; null means navigate by [name]. */
    val browseId: String? = null,
)

@Immutable
data class HomeEditorial(
    val hotPicks: HomeHotPicks? = null,
    val recentlyPlayed: List<HomeRecentItem> = emptyList(),
    val madeForYou: List<HomeMadeForYouItem> = emptyList(),
    val favouriteArtists: List<HomeArtistItem> = emptyList(),
    val albumsYouMightLike: List<HomeTrack> = emptyList(),
    val albumsSubtitle: String? = null,
) {
    val hasContent: Boolean
        get() = hotPicks != null ||
            recentlyPlayed.isNotEmpty() ||
            madeForYou.isNotEmpty() ||
            favouriteArtists.isNotEmpty() ||
            albumsYouMightLike.isNotEmpty()
}

/** Lightweight snapshot of a local playlist used to build editorial Home tiles. */
@Immutable
data class HomeCollectionSnapshot(
    val id: Long,
    val name: String,
    val isLikedSongs: Boolean = false,
    val isArtistFavorite: Boolean = false,
    val trackCount: Int = 0,
    val artworkUrl: String = "",
    val lastPlayedTimestamp: Long = 0L,
)

private val HOME_SMALL_ARTWORK_SUFFIX = Regex("""([=-])w(\d+)-h(\d+)""")
private val YT_THUMB_PATH = Regex("""/vi(?:/|_webp/)([A-Za-z0-9_-]{11})/""")

/**
 * Normalises artwork for the editorial Home cards:
 *  - 120px YouTube Music thumbnails (history, speed dial, some playlist covers) become 544px;
 *  - canonical 4:3 `hqdefault` video frames (persisted history rows) become 16:9 `hq720`, so the
 *    square card can center-crop the artwork without YouTube's baked-in letterbox bars.
 * Only known thumbnail hosts are touched; other URLs are returned unchanged.
 */
fun homeHighResArtworkUrl(url: String?): String {
    val trimmed = url?.trim().orEmpty()
    if (trimmed.isBlank()) return ""
    val isThumbnailHost = trimmed.contains("yt3.") ||
        trimmed.contains("googleusercontent") ||
        trimmed.contains("ggpht") ||
        trimmed.contains("ytimg")
    if (!isThumbnailHost) return trimmed
    if (trimmed.contains("ytimg.com") && trimmed.contains("hqdefault")) {
        val videoId = YT_THUMB_PATH.find(trimmed)?.groupValues?.getOrNull(1)
        if (videoId != null) return "https://i.ytimg.com/vi/$videoId/hq720.jpg"
    }
    val match = HOME_SMALL_ARTWORK_SUFFIX.find(trimmed) ?: return trimmed
    val width = match.groupValues[2].toIntOrNull() ?: return trimmed
    val height = match.groupValues[3].toIntOrNull() ?: return trimmed
    if (width >= 400 && height >= 400) return trimmed
    return trimmed.replaceRange(match.range, "${match.value[0]}w544-h544")
}

fun homeSongCountLabel(count: Int): String =
    if (count == 1) "1 song" else "$count songs"

fun homeRecentTypeLabel(type: SpeedDialType): String = when (type) {
    SpeedDialType.TRACK -> "Song"
    SpeedDialType.ALBUM -> "Album"
    SpeedDialType.PLAYLIST -> "Playlist"
    SpeedDialType.ARTIST -> "Artist"
    SpeedDialType.RADIO -> "Radio"
}

/** Formats a millisecond position as m:ss (or h:mm:ss) for the compact Continue Listening card. */
fun formatHomePlaybackClock(positionMs: Long): String {
    val totalSeconds = (positionMs.coerceAtLeast(0L) / 1000L).toInt()
    return formatEditorialDuration(totalSeconds).ifBlank { "0:00" }
}

fun continueListeningProgress(positionMs: Long, durationMs: Long): Float {
    if (durationMs <= 0L) return 0f
    return (positionMs.coerceAtLeast(0L).toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
}

/** Short, factual status line derived only from the active queue and playback position. */
fun continueListeningStatus(
    positionMs: Long,
    durationMs: Long,
    queueSize: Int,
    currentIndex: Int,
): String {
    val remaining = (queueSize - currentIndex - 1).coerceAtLeast(0)
    return when {
        queueSize > 1 && remaining == 1 -> "1 song up next"
        queueSize > 1 && remaining > 1 -> "$remaining songs up next"
        queueSize > 1 && remaining == 0 -> "Last song in queue"
        durationMs > 0L -> "${formatHomePlaybackClock(positionMs)} / ${formatHomePlaybackClock(durationMs)}"
        else -> "Ready to continue"
    }
}

/**
 * Pure composition of the editorial Home sections from existing repositories.
 *
 * The composer performs no I/O and never fabricates statistics:
 *  - Hot Picks come from the discovery shelf (quick picks, then curated/remote fallbacks) and are
 *    shaped into up to four editorial mixes anchored only by grounded artists;
 *  - Recently Played merges the reactive listening history with the speed dial, newest first;
 *  - Made for You only contains real local collections and cached history-driven mix shelves;
 *  - Favourite Artists uses artist entries that can open the existing artist profile;
 *  - Albums You Might Like only contains album-typed items with a real album browse id.
 *
 * All recommendations are de-duplicated by id and normalized track key across Hot Picks and the
 * Made for You discovery mix.
 */
object HomeEditorialComposer {

    private const val MAX_HOT_PICKS = 12
    private const val MAX_RECENT = 12
    private const val MAX_MADE_FOR_YOU = 12
    private const val MAX_ARTISTS = 10
    private const val MAX_ALBUMS = 12

    private val ALBUM_TYPES = setOf("album", "single", "ep")
    private val NON_PLAYABLE_TYPES = setOf(
        "album", "single", "ep", "playlist", "artist", "chart", "radio", "mix"
    )

    fun compose(
        shelves: List<HomeShelf>,
        history: List<HistoryItem>,
        speedDialEntries: List<SpeedDialEntry>,
        playlists: List<HomeCollectionSnapshot>,
    ): HomeEditorial {
        val hotPicks = composeHotPicks(shelves, history, speedDialEntries)
        val pickKeys = hotPicks?.tracks
            ?.mapTo(HashSet()) { TrackNormalizer.createTrackKey(it.title, it.artist) }
            .orEmpty()
        val albums = composeAlbums(shelves)
        return HomeEditorial(
            hotPicks = hotPicks,
            recentlyPlayed = composeRecentlyPlayed(history, speedDialEntries),
            madeForYou = composeMadeForYou(shelves, playlists, pickKeys),
            favouriteArtists = composeFavouriteArtists(shelves, speedDialEntries, history),
            albumsYouMightLike = albums.first,
            albumsSubtitle = albums.second,
        )
    }

    private fun HomeTrack.isPlayable(): Boolean {
        val id = videoId.trim()
        if (id.isBlank() || type in NON_PLAYABLE_TYPES) return false
        if (id.startsWith("MPRE") || id.startsWith("OLAK") || id.startsWith("VL") || id.startsWith("PL")) return false
        return true
    }

    private fun HomeTrack.albumTarget(): String? {
        val browse = browseId?.trim().orEmpty()
        if (browse.startsWith("MPRE") || browse.startsWith("OLAK")) return browse
        val id = videoId.trim()
        if (id.startsWith("MPRE") || id.startsWith("OLAK")) return id
        return null
    }

    private fun HomeTrack.artistTarget(): String? {
        val browse = browseId?.trim().takeUnless { it.isNullOrBlank() }
            ?: videoId.trim().takeIf { it.startsWith("UC") || it.startsWith("FE") }
        return browse?.takeIf {
            it.startsWith("UC") || it.startsWith("FE") || it.startsWith("FEmusic_artist")
        }
    }

    private data class ListenerArtist(
        val key: String,
        val name: String,
        val plays: Int,
        val lastPlayedMs: Long,
    )

    private data class ArtistPortrait(
        val key: String,
        val name: String,
        val artworkUrl: String,
        val browseId: String?,
    ) {
        fun toVisual(): HomeHotPickVisual = HomeHotPickVisual(
            id = "artist:${browseId ?: key}",
            label = name,
            artworkUrl = artworkUrl,
        )
    }

    private data class HotPickAnchor(
        val portrait: ArtistPortrait,
        val personal: Boolean,
        val fromRotation: Boolean,
        val matchedPickIndex: Int?,
    )

    private data class HotPickPlan(
        val kind: HomeHotPickKind,
        val anchor: HotPickAnchor?,
        val reservedPickIndex: Int?,
    )

    private const val MAX_HOT_PICK_CARDS = 4
    private val HOME_TOPIC_SUFFIX = Regex("""(?i)\s*-\s*topic\b""")
    private val ARTIST_CREDIT_SPLIT = Regex(
        """(?i)\s*(?:,|&|;|/|\bfeat\.?\b|\bft\.?\b|\bfeaturing\b)\s*"""
    )
    private val NON_ARTIST_NAMES = setOf(
        "unknown", "unknown artist", "artist", "various artists", "topic", "auto generated",
    )

    private fun cleanArtistName(raw: String): String =
        raw.replace(HOME_TOPIC_SUFFIX, "").trim()

    private fun isUsableArtistName(name: String): Boolean =
        name.isNotBlank() && name.lowercase().trim() !in NON_ARTIST_NAMES

    private fun hotPickArtistKey(name: String): String =
        TrackNormalizer.normalizeArtist(name).ifBlank { name.lowercase().trim() }

    /** Normalized keys for the full credit, its individual collaborators and the primary artist. */
    private fun artistCreditKeys(raw: String): List<String> {
        val keys = LinkedHashSet<String>()
        fun add(value: String) {
            val name = cleanArtistName(value)
            if (!isUsableArtistName(name)) return
            val key = hotPickArtistKey(name)
            if (key.isNotBlank()) keys += key
        }
        add(raw)
        raw.split(ARTIST_CREDIT_SPLIT).forEach { part -> add(part) }
        return keys.toList()
    }

    private fun primaryArtistName(raw: String): String {
        raw.split(ARTIST_CREDIT_SPLIT)
            .map { cleanArtistName(it) }
            .firstOrNull { isUsableArtistName(it) }
            ?.takeIf { it.isNotBlank() }
            ?.let { return it }
        return cleanArtistName(raw).takeIf { isUsableArtistName(it) } ?: "New voices"
    }

    private fun realArtworkUrl(raw: String?): String? {
        val normalized = homeHighResArtworkUrl(raw)
        return normalized.takeIf { it.startsWith("https://") || it.startsWith("http://") }
    }

    private fun artistBrowseId(raw: String?): String? =
        raw?.trim()?.takeIf { it.startsWith("UC") || it.startsWith("FE") }

    private fun composeHotPicks(
        shelves: List<HomeShelf>,
        history: List<HistoryItem>,
        speedDialEntries: List<SpeedDialEntry>,
    ): HomeHotPicks? {
        val quickPicks = shelves.firstOrNull { it.id == "shelf_quick_picks" }
            ?.takeIf { shelf -> shelf.tracks.any { it.isPlayable() } }
        val source = quickPicks ?: run {
            val preferred = shelves.filter { shelf ->
                shelf.id.startsWith("shelf_mood_") ||
                    shelf.id == "shelf_fallback" ||
                    shelf.id.startsWith("shelf_remote_")
            }
            val fallback = shelves.filterNot { shelf ->
                shelf.id in EXCLUDED_PICK_SHELVES
            }
            (preferred + fallback).firstOrNull { shelf -> shelf.tracks.any { it.isPlayable() } }
        } ?: return null

        val seenIds = HashSet<String>()
        val seenKeys = HashSet<String>()
        val picks = source.tracks
            .filter { it.isPlayable() }
            .filter { seenIds.add(it.videoId) }
            .filter { seenKeys.add(TrackNormalizer.createTrackKey(it.title, it.artist)) }
            .take(MAX_HOT_PICKS)
        if (picks.isEmpty()) return null
        val cards = composeHotPickCards(picks, shelves, history, speedDialEntries)
        return HomeHotPicks(tracks = picks, cards = cards)
    }

    private fun buildListenerArtists(
        history: List<HistoryItem>,
        speedDialEntries: List<SpeedDialEntry>,
    ): List<ListenerArtist> {
        val merged = LinkedHashMap<String, ListenerArtist>()
        fun add(rawName: String, plays: Int, lastPlayedMs: Long) {
            val name = cleanArtistName(rawName)
            if (!isUsableArtistName(name)) return
            val key = hotPickArtistKey(name)
            if (key.isBlank()) return
            val existing = merged[key]
            if (existing == null) {
                merged[key] = ListenerArtist(
                    key = key,
                    name = name,
                    plays = plays.coerceAtLeast(0),
                    lastPlayedMs = lastPlayedMs.coerceAtLeast(0L),
                )
            } else {
                merged[key] = existing.copy(
                    plays = existing.plays + plays.coerceAtLeast(0),
                    lastPlayedMs = maxOf(existing.lastPlayedMs, lastPlayedMs),
                )
            }
        }

        history.forEach { item ->
            add(item.result.uploader, item.playCount.coerceAtLeast(1), item.timestampMs)
        }
        speedDialEntries
            .filter { it.type == SpeedDialType.ARTIST && (it.playCount > 0 || it.lastPlayedAt > 0L) }
            .forEach { entry ->
                add(entry.title, entry.playCount.coerceAtLeast(0), entry.lastPlayedAt)
            }
        return merged.values
            .sortedWith(
                compareByDescending<ListenerArtist> { it.plays }
                    .thenByDescending { it.lastPlayedMs }
            )
            .take(12)
    }

    /**
     * Real artist portraits only: the listener's heavy-rotation shelf (artists derived from their
     * listening), artist speed-dial entries and genuine artist-typed catalog shelves. Track covers
     * are never promoted to artist portraits; they are only used as supporting card artwork.
     */
    private fun buildArtistPortraits(
        shelves: List<HomeShelf>,
        speedDialEntries: List<SpeedDialEntry>,
        listenerArtists: List<ListenerArtist>,
    ): List<ArtistPortrait> {
        val pool = LinkedHashMap<String, ArtistPortrait>()
        fun add(rawName: String, rawArtwork: String?, rawBrowseId: String?) {
            val name = cleanArtistName(rawName)
            if (!isUsableArtistName(name)) return
            val artwork = realArtworkUrl(rawArtwork) ?: return
            val key = hotPickArtistKey(name)
            if (key.isBlank()) return
            val existing = pool[key]
            if (existing == null) {
                pool[key] = ArtistPortrait(
                    key = key,
                    name = name,
                    artworkUrl = artwork,
                    browseId = artistBrowseId(rawBrowseId),
                )
            } else if (existing.browseId == null) {
                artistBrowseId(rawBrowseId)?.let { browseId ->
                    pool[key] = existing.copy(browseId = browseId)
                }
            }
        }

        shelves.firstOrNull { it.id == "shelf_heavy_rotation" }
            ?.tracks
            ?.filter { it.type == "artist" }
            ?.forEach { track -> add(track.title, track.thumbnailUrl, track.browseId ?: track.videoId) }
        speedDialEntries
            .filter { it.type == SpeedDialType.ARTIST }
            .forEach { entry -> add(entry.title, entry.artworkUrl, entry.id) }
        shelves.asSequence()
            .filter { it.id != "shelf_heavy_rotation" }
            .flatMap { it.tracks.asSequence() }
            .filter { it.type == "artist" }
            .forEach { track -> add(track.title, track.thumbnailUrl, track.browseId ?: track.videoId) }

        val ordered = ArrayList<ArtistPortrait>(pool.size)
        val seen = HashSet<String>()
        listenerArtists.forEach { artist ->
            pool[artist.key]?.let { portrait ->
                if (seen.add(portrait.key)) ordered += portrait
            }
        }
        pool.values.forEach { portrait ->
            if (seen.add(portrait.key)) ordered += portrait
        }
        return ordered
    }

    /**
     * Turns real discovery picks into a small set of editorial recommendation mixes.
     *
     * Cards only feature artists grounded in the listener's own data (history, speed dial or the
     * heavy-rotation shelf) or artists actually credited on one of the picks. Each pick is queued
     * on exactly one card and is never duplicated across cards; copy only claims personalisation
     * when listening signal exists, otherwise it stays catalog-oriented.
     */
    private fun composeHotPickCards(
        picks: List<HomeTrack>,
        shelves: List<HomeShelf>,
        history: List<HistoryItem>,
        speedDialEntries: List<SpeedDialEntry>,
    ): List<HomeHotPickCard> {
        if (picks.isEmpty()) return emptyList()
        val listenerArtists = buildListenerArtists(history, speedDialEntries)
        val portraits = buildArtistPortraits(shelves, speedDialEntries, listenerArtists)
        val portraitByKey = portraits.associateBy { it.key }
        val listenerKeys = listenerArtists.mapTo(HashSet()) { it.key }
        val rotationTracks = shelves.firstOrNull { it.id == "shelf_heavy_rotation" }
            ?.tracks
            ?.filter { it.type == "artist" }
            .orEmpty()
        val rotationKeys = rotationTracks
            .map { cleanArtistName(it.title) }
            .filter { isUsableArtistName(it) }
            .mapTo(HashSet()) { hotPickArtistKey(it) }
        val rotationPortraits = rotationTracks
            .mapNotNull { portraitByKey[hotPickArtistKey(cleanArtistName(it.title))] }
            .distinctBy { it.key }

        val pickCredits = picks.map { artistCreditKeys(it.artist) }
        fun matchedPickIndex(key: String): Int? =
            pickCredits.indexOfFirst { key in it }.takeIf { it >= 0 }

        // Grounded anchors only: artists from the listener's own rotation or artists actually
        // credited on one of the picks. Generic catalog artists never anchor a recommendation card.
        val anchors = ArrayList<HotPickAnchor>()
        val anchorKeys = HashSet<String>()
        fun addAnchor(portrait: ArtistPortrait, fromRotation: Boolean) {
            if (!anchorKeys.add(portrait.key)) return
            anchors += HotPickAnchor(
                portrait = portrait,
                personal = portrait.key in listenerKeys || portrait.key in rotationKeys,
                fromRotation = fromRotation || portrait.key in rotationKeys,
                matchedPickIndex = matchedPickIndex(portrait.key),
            )
        }
        rotationPortraits.forEach { addAnchor(it, fromRotation = true) }
        listenerArtists.forEach { artist ->
            portraitByKey[artist.key]?.let { addAnchor(it, fromRotation = artist.key in rotationKeys) }
        }
        pickCredits.forEach { credits ->
            if (credits.isEmpty()) return@forEach
            val creditSet = credits.toHashSet()
            portraits.forEach { portrait ->
                if (portrait.key in creditSet) addAnchor(portrait, fromRotation = false)
            }
        }

        val cardCount = minOf(MAX_HOT_PICK_CARDS, picks.size)
        fun kindForIndex(index: Int): HomeHotPickKind = when (index) {
            0 -> HomeHotPickKind.SIMILAR_ARTISTS
            1 -> HomeHotPickKind.DISCOVERY
            2 -> HomeHotPickKind.ROTATION
            else -> HomeHotPickKind.FRESH_FINDS
        }

        val plans = ArrayList<HotPickPlan>(cardCount)
        val claimedReservedPicks = HashSet<Int>()
        anchors.forEach { anchor ->
            if (plans.size >= cardCount) return@forEach
            val matched = anchor.matchedPickIndex
            if (matched != null && !claimedReservedPicks.add(matched)) return@forEach
            plans += HotPickPlan(
                kind = kindForIndex(plans.size),
                anchor = anchor,
                reservedPickIndex = matched,
            )
        }
        while (plans.size < cardCount) {
            plans += HotPickPlan(kind = kindForIndex(plans.size), anchor = null, reservedPickIndex = null)
        }
        if (plans.isEmpty()) return emptyList()

        val baseSize = picks.size / cardCount
        val remainder = picks.size % cardCount
        val sliceSizes = IntArray(cardCount) { baseSize + if (it < remainder) 1 else 0 }
        val sliceIndices = Array(cardCount) { ArrayList<Int>(sliceSizes[it]) }
        val used = BooleanArray(picks.size)
        plans.forEachIndexed { index, plan ->
            plan.reservedPickIndex?.let { pickIndex ->
                sliceIndices[index] += pickIndex
                used[pickIndex] = true
            }
        }
        var cursor = 0
        for (index in 0 until cardCount) {
            while (sliceIndices[index].size < sliceSizes[index]) {
                while (cursor < picks.size && used[cursor]) cursor++
                if (cursor >= picks.size) break
                sliceIndices[index] += cursor
                used[cursor] = true
                cursor++
            }
        }

        val hasListening = listenerArtists.isNotEmpty()
        val hasRotation = rotationKeys.isNotEmpty()
        val topListenerName = listenerArtists.firstOrNull()?.name
        val topRotationName = rotationPortraits.firstOrNull()?.name

        return plans.mapIndexed { index, plan ->
            val slice = sliceIndices[index].sorted().map { picks[it] }
            val anchor = plan.anchor
            val slicePortraits = LinkedHashMap<String, ArtistPortrait>()
            slice.forEach { track ->
                artistCreditKeys(track.artist).forEach { key ->
                    portraitByKey[key]?.let { portrait ->
                        if (portrait.key !in slicePortraits) slicePortraits[portrait.key] = portrait
                    }
                }
            }
            val visuals = buildHotPickVisuals(
                anchor = anchor?.portrait,
                slice = slice,
                slicePortraits = slicePortraits.values.toList(),
            )
            val personalAnchor = anchor?.personal == true
            val heroName = anchor?.portrait?.name
                ?: visuals.firstOrNull { it.id.startsWith("artist:") }?.label
                ?: slice.firstOrNull()?.let { primaryArtistName(it.artist) }
                ?: "New voices"

            val eyebrow: String
            val title: String
            when (plan.kind) {
                HomeHotPickKind.SIMILAR_ARTISTS -> {
                    eyebrow = "Featuring $heroName"
                    title = if (personalAnchor) "$heroName & Similar Artists" else "$heroName & Fresh Finds"
                }
                HomeHotPickKind.DISCOVERY -> when {
                    anchor != null && personalAnchor -> {
                        eyebrow = if (anchor.fromRotation && anchor.portrait.key !in listenerKeys) {
                            "Inspired by your rotation"
                        } else {
                            "Because you play ${anchor.portrait.name}"
                        }
                        title = "New music for you"
                    }
                    anchor == null && hasListening -> {
                        eyebrow = "Because you play ${topListenerName.orEmpty()}"
                        title = "New music for you"
                    }
                    anchor == null && hasRotation -> {
                        eyebrow = "Inspired by your rotation"
                        title = "New music for you"
                    }
                    else -> {
                        eyebrow = "Fresh discovery"
                        title = "Discover new music"
                    }
                }
                HomeHotPickKind.ROTATION -> when {
                    anchor != null && personalAnchor -> {
                        eyebrow = if (anchor.fromRotation) "From your rotation" else "In your rotation"
                        title = "${anchor.portrait.name} & Related Artists"
                    }
                    anchor != null -> {
                        eyebrow = "Worth a listen"
                        title = "${anchor.portrait.name} & More to Explore"
                    }
                    else -> {
                        eyebrow = "Worth a listen"
                        title = "Artists worth exploring"
                    }
                }
                HomeHotPickKind.FRESH_FINDS -> {
                    val fanOf = when {
                        anchor?.personal == true -> anchor.portrait.name
                        anchor == null -> topListenerName ?: topRotationName
                        else -> null
                    }
                    eyebrow = when {
                        fanOf != null -> "For fans of $fanOf"
                        hasRotation -> "Inspired by your rotation"
                        else -> "Fresh finds"
                    }
                    title = if (hasListening || hasRotation) {
                        "Fresh tracks picked for you"
                    } else {
                        "Fresh tracks to explore"
                    }
                }
            }

            HomeHotPickCard(
                id = "hot_pick_${plan.kind.name.lowercase()}_${anchor?.portrait?.key ?: "mix"}_$index",
                kind = plan.kind,
                eyebrow = eyebrow,
                title = title,
                visuals = visuals,
                tracks = slice,
            )
        }
    }

    private fun buildHotPickVisuals(
        anchor: ArtistPortrait?,
        slice: List<HomeTrack>,
        slicePortraits: List<ArtistPortrait>,
    ): List<HomeHotPickVisual> {
        val visuals = ArrayList<HomeHotPickVisual>(3)
        fun add(visual: HomeHotPickVisual) {
            if (visuals.size >= 3) return
            if (visual.artworkUrl.isBlank()) return
            if (visuals.any { it.id == visual.id || it.artworkUrl == visual.artworkUrl }) return
            visuals += visual
        }

        anchor?.let { add(it.toVisual()) }
        slicePortraits.forEach { portrait -> add(portrait.toVisual()) }
        slice.forEach { track ->
            val artwork = realArtworkUrl(track.thumbnailUrl) ?: return@forEach
            val artist = cleanArtistName(track.artist)
            val label = if (isUsableArtistName(artist)) artist else track.title.trim()
            add(
                HomeHotPickVisual(
                    id = "track:${track.videoId}",
                    label = label.ifBlank { "Track artwork" },
                    artworkUrl = artwork,
                )
            )
        }
        return visuals
    }

    private fun composeRecentlyPlayed(
        history: List<HistoryItem>,
        speedDialEntries: List<SpeedDialEntry>,
    ): List<HomeRecentItem> {
        val items = LinkedHashMap<String, HomeRecentItem>()

        history.sortedByDescending { it.timestampMs }.forEach { item ->
            val result = item.result
            val id = result.videoId.trim()
            if (id.isBlank() || result.title.isBlank()) return@forEach
            val title = result.title.trim()
            val artist = result.uploader.trim()
                .takeUnless { it.equals("Unknown", ignoreCase = true) }
                .orEmpty()
            val artwork = homeHighResArtworkUrl(result.thumbnailUrl)
            val existing = items[id]
            items[id] = HomeRecentItem(
                id = id,
                title = title,
                subtitle = artist.ifBlank { "Song" },
                artworkUrl = artwork,
                type = SpeedDialType.TRACK,
                timestampMs = maxOf(existing?.timestampMs ?: 0L, item.timestampMs),
                track = HomeTrack(
                    videoId = id,
                    title = title,
                    artist = artist,
                    thumbnailUrl = artwork,
                    durationSeconds = result.durationSeconds,
                    isOfficial = true,
                    type = result.type.ifBlank { "song" },
                    browseId = null,
                ),
            )
        }

        speedDialEntries.forEach { entry ->
            val id = entry.id.trim()
            if (id.isBlank()) return@forEach
            val existing = items[id]
            when (entry.type) {
                SpeedDialType.TRACK -> {
                    if (existing == null) {
                        val title = entry.title.trim()
                        if (title.isNotBlank()) {
                            items[id] = HomeRecentItem(
                                id = id,
                                title = title,
                                subtitle = "Song",
                                artworkUrl = homeHighResArtworkUrl(entry.artworkUrl),
                                type = SpeedDialType.TRACK,
                                timestampMs = entry.lastPlayedAt,
                                track = HomeTrack(
                                    videoId = id,
                                    title = title,
                                    artist = "",
                                    thumbnailUrl = entry.artworkUrl,
                                    durationSeconds = 0,
                                    isOfficial = true,
                                    type = "song",
                                    browseId = null,
                                ),
                            )
                        }
                    } else {
                        items[id] = existing.copy(timestampMs = maxOf(existing.timestampMs, entry.lastPlayedAt))
                    }
                }
                else -> {
                    val title = entry.title.trim()
                    if (existing == null && title.isNotBlank()) {
                        items[id] = HomeRecentItem(
                            id = id,
                            title = title,
                            subtitle = homeRecentTypeLabel(entry.type),
                            artworkUrl = homeHighResArtworkUrl(entry.artworkUrl),
                            type = entry.type,
                            timestampMs = entry.lastPlayedAt,
                        )
                    } else if (existing != null) {
                        items[id] = existing.copy(timestampMs = maxOf(existing.timestampMs, entry.lastPlayedAt))
                    }
                }
            }
        }

        return items.values
            .sortedWith(compareByDescending<HomeRecentItem> { it.timestampMs }.thenBy { it.title.lowercase() })
            .take(MAX_RECENT)
    }

    private fun composeMadeForYou(
        shelves: List<HomeShelf>,
        playlists: List<HomeCollectionSnapshot>,
        hotPickKeys: Set<String>,
    ): List<HomeMadeForYouItem> {
        val cards = ArrayList<HomeMadeForYouItem>()
        val seenIds = HashSet<String>()

        val liked = playlists.firstOrNull { it.isLikedSongs && it.trackCount > 0 }
        if (liked != null && seenIds.add("liked_songs")) {
            cards += HomeMadeForYouItem(
                id = "liked_songs",
                title = "Liked Songs",
                subtitle = homeSongCountLabel(liked.trackCount),
                artworkUrl = homeHighResArtworkUrl(liked.artworkUrl),
                kind = HomeCollectionKind.LIKED_SONGS,
                playlistId = liked.id,
            )
        }

        fun addShelfMix(
            shelfId: String,
            title: String,
            defaultSubtitle: String,
            excludeKeys: Set<String>,
        ) {
            val shelf = shelves.firstOrNull { it.id == shelfId } ?: return
            val seenTrackIds = HashSet<String>()
            val seenTrackKeys = HashSet<String>()
            val tracks = shelf.tracks
                .filter { it.isPlayable() }
                .filter { seenTrackIds.add(it.videoId) }
                .filter { TrackNormalizer.createTrackKey(it.title, it.artist) !in excludeKeys }
                .filter { seenTrackKeys.add(TrackNormalizer.createTrackKey(it.title, it.artist)) }
            if (tracks.isEmpty()) return
            val id = "mix_$shelfId"
            if (!seenIds.add(id)) return
            cards += HomeMadeForYouItem(
                id = id,
                title = title,
                subtitle = shelf.subtitle.ifBlank { defaultSubtitle },
                artworkUrl = homeHighResArtworkUrl(tracks.first().thumbnailUrl),
                kind = HomeCollectionKind.SHELF_MIX,
                tracks = tracks,
            )
        }

        addShelfMix(
            shelfId = "shelf_listen_again",
            title = "Listen Again",
            defaultSubtitle = "Favourites from your history",
            excludeKeys = emptySet(),
        )
        addShelfMix(
            shelfId = "shelf_made_for_you",
            title = "Made for You",
            defaultSubtitle = "Fresh discoveries picked for you",
            excludeKeys = hotPickKeys,
        )

        playlists.forEach { playlist ->
            if (playlist.isLikedSongs || playlist.trackCount <= 0 || playlist.name.isBlank()) return@forEach
            val id = "playlist_${playlist.id}"
            if (!seenIds.add(id)) return@forEach
            cards += HomeMadeForYouItem(
                id = id,
                title = playlist.name.trim(),
                subtitle = if (playlist.isArtistFavorite) {
                    "Artist mix · ${homeSongCountLabel(playlist.trackCount)}"
                } else {
                    homeSongCountLabel(playlist.trackCount)
                },
                artworkUrl = homeHighResArtworkUrl(playlist.artworkUrl),
                kind = if (playlist.isArtistFavorite) HomeCollectionKind.ARTIST_MIX else HomeCollectionKind.PLAYLIST,
                playlistId = playlist.id,
            )
        }

        return cards.take(MAX_MADE_FOR_YOU)
    }

    private fun composeFavouriteArtists(
        shelves: List<HomeShelf>,
        speedDialEntries: List<SpeedDialEntry>,
        history: List<HistoryItem>,
    ): List<HomeArtistItem> {
        val result = ArrayList<HomeArtistItem>()
        val indexByName = HashMap<String, Int>()

        fun artistKey(name: String): String =
            TrackNormalizer.normalizeArtist(name).lowercase().trim().ifBlank { name.lowercase().trim() }

        fun add(name: String, artworkUrl: String, browseId: String?) {
            val clean = name.trim()
            if (clean.isBlank() || clean.equals("Unknown", ignoreCase = true) || clean.equals("Artist", ignoreCase = true)) {
                return
            }
            val key = artistKey(clean)
            if (key.isBlank()) return
            val safeArtwork = homeHighResArtworkUrl(artworkUrl)
            val existingIndex = indexByName[key]
            if (existingIndex != null) {
                val existing = result[existingIndex]
                val mergedArtwork = existing.artworkUrl.ifBlank { safeArtwork }
                val mergedBrowseId = existing.browseId ?: browseId
                if (mergedArtwork != existing.artworkUrl || mergedBrowseId != existing.browseId) {
                    result[existingIndex] = existing.copy(
                        artworkUrl = mergedArtwork,
                        browseId = mergedBrowseId,
                    )
                }
                return
            }
            indexByName[key] = result.size
            result += HomeArtistItem(
                id = browseId ?: "name:$key",
                name = clean,
                artworkUrl = safeArtwork,
                browseId = browseId,
            )
        }

        speedDialEntries
            .filter { it.type == SpeedDialType.ARTIST && it.id.isNotBlank() }
            .forEach { entry -> add(entry.title, entry.artworkUrl, entry.id.trim()) }

        // Only the listener's own heavy rotation shelf counts as favourite artists. Generic
        // "Top artists" shelves from the remote Home feed are region-wide charts, not the
        // listener's taste, so they must never be relabelled as favourites (especially for a
        // brand-new profile with no history).
        shelves.firstOrNull { it.id == "shelf_heavy_rotation" }
            ?.tracks
            ?.filter { it.type == "artist" }
            ?.forEach { track ->
                track.artistTarget()?.let { target -> add(track.title, track.thumbnailUrl, target) }
            }

        val topicSuffix = Regex("""(?i)\s*-\s*topic\b""")
        history
            .filter { it.result.uploader.isNotBlank() && it.result.title.isNotBlank() }
            .groupBy { artistKey(it.result.uploader) }
            .filterKeys { it.isNotBlank() }
            .mapNotNull { (_, items) ->
                val latest = items.maxByOrNull { it.timestampMs } ?: return@mapNotNull null
                val name = latest.result.uploader.replace(topicSuffix, "").trim()
                val plays = items.sumOf { it.playCount.coerceAtLeast(1) }
                Triple(name, plays, latest)
            }
            .sortedWith(
                compareByDescending<Triple<String, Int, HistoryItem>> { it.second }
                    .thenByDescending { it.third.timestampMs }
            )
            .forEach { (name, _, latest) ->
                add(name, latest.result.thumbnailUrl, browseId = null)
            }

        return result.take(MAX_ARTISTS)
    }

    private fun composeAlbums(shelves: List<HomeShelf>): Pair<List<HomeTrack>, String?> {
        fun collect(source: List<HomeShelf>): List<HomeTrack> {
            val seenTargets = HashSet<String>()
            val seenKeys = HashSet<String>()
            val out = ArrayList<HomeTrack>()
            for (shelf in source) {
                for (track in shelf.tracks) {
                    if (track.type !in ALBUM_TYPES) continue
                    val target = track.albumTarget() ?: continue
                    if (!seenTargets.add(target)) continue
                    if (!seenKeys.add(TrackNormalizer.createTrackKey(track.title, track.artist))) continue
                    out += if (track.browseId == target) track else track.copy(browseId = target)
                    if (out.size >= MAX_ALBUMS) return out
                }
            }
            return out
        }

        val primary = shelves.firstOrNull { it.id == "shelf_recommended_albums" }
        if (primary != null) {
            val albums = collect(listOf(primary))
            if (albums.isNotEmpty()) {
                return albums to primary.subtitle.ifBlank { "Recommended for you" }
            }
        }

        val others = shelves
            .filter { it.id != "shelf_recommended_albums" }
            .sortedBy { shelf ->
                when {
                    shelf.id.startsWith("shelf_remote_") -> 0
                    shelf.id.startsWith("shelf_more_") -> 1
                    else -> 2
                }
            }
        val albums = collect(others)
        return if (albums.isEmpty()) {
            emptyList<HomeTrack>() to null
        } else {
            albums to "New releases and recommendations"
        }
    }

    private val EXCLUDED_PICK_SHELVES = setOf(
        "shelf_listen_again",
        "shelf_user_playlists",
        "shelf_heavy_rotation",
        "shelf_recommended_albums",
        "shelf_made_for_you",
        "shelf_quick_picks",
    )
}
