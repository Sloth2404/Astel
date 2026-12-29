package com.nocturne.music.features.home

import androidx.compose.runtime.Immutable
import com.nocturne.music.core.components.editorial.formatEditorialDuration
import com.nocturne.music.core.data.HistoryItem
import com.nocturne.music.core.data.speeddial.SpeedDialEntry
import com.nocturne.music.core.data.speeddial.SpeedDialType
import com.nocturne.music.core.utils.TrackNormalizer
import com.nocturne.music.features.home.domain.model.HomeShelf
import com.nocturne.music.features.home.domain.model.HomeTrack

/** Time-of-day buckets used by the Home greeting. */
enum class HomeGreetingPeriod { MORNING, AFTERNOON, EVENING, NIGHT }

@Immutable
data class HomeGreeting(
    val title: String,
    val subtitle: String,
    val period: HomeGreetingPeriod,
)

@Immutable
data class HomeHotPicks(
    val subtitle: String,
    val tracks: List<HomeTrack>,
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

fun homeGreetingPeriod(hourOfDay: Int): HomeGreetingPeriod =
    when (hourOfDay.mod(24)) {
        in 5..11 -> HomeGreetingPeriod.MORNING
        in 12..16 -> HomeGreetingPeriod.AFTERNOON
        in 17..21 -> HomeGreetingPeriod.EVENING
        else -> HomeGreetingPeriod.NIGHT
    }

/** Builds the compact personalised heading from the local hour and optional account name. */
fun buildHomeGreeting(hourOfDay: Int, displayName: String?): HomeGreeting {
    val period = homeGreetingPeriod(hourOfDay)
    val salutation = when (period) {
        HomeGreetingPeriod.MORNING -> "Good morning"
        HomeGreetingPeriod.AFTERNOON -> "Good afternoon"
        HomeGreetingPeriod.EVENING -> "Good evening"
        HomeGreetingPeriod.NIGHT -> "Good night"
    }
    val firstName = displayName
        ?.trim()
        ?.substringBefore(" ")
        ?.takeIf { it.isNotBlank() && !it.contains("@") && it.length <= 18 }
    val subtitle = when (period) {
        HomeGreetingPeriod.MORNING -> "Fresh picks to start your day"
        HomeGreetingPeriod.AFTERNOON -> "Your soundtrack for the afternoon"
        HomeGreetingPeriod.EVENING -> "Unwind with picks made for you"
        HomeGreetingPeriod.NIGHT -> "Late-night listening, picked for you"
    }
    return HomeGreeting(
        title = if (firstName != null) "$salutation, $firstName" else salutation,
        subtitle = subtitle,
        period = period,
    )
}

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
 *  - Hot Picks come from the discovery shelf (quick picks, then curated/remote fallbacks);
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
        val hotPicks = composeHotPicks(shelves)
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

    private fun composeHotPicks(shelves: List<HomeShelf>): HomeHotPicks? {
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
        return HomeHotPicks(
            // Feed subtitles sometimes append the seed artist after " · "; keep the clean lead-in.
            subtitle = source.subtitle.substringBefore(" · ").trim()
                .ifBlank { "Fresh picks tuned to your listening" },
            tracks = picks,
        )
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
