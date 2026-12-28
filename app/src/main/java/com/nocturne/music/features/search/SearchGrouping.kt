package com.nocturne.music.features.search

import com.nocturne.music.core.music.SearchFilter
import com.nocturne.music.core.music.SearchResult

internal enum class SearchBrowseKind { SONG_OR_VIDEO, ARTIST, ALBUM, PLAYLIST }

internal fun SearchResult.resolveBrowseKind(): SearchBrowseKind = when {
    (type == "artist" || videoId.startsWith("UC") || videoId.startsWith("FE")) &&
        (videoId.startsWith("UC") || videoId.startsWith("FE")) -> SearchBrowseKind.ARTIST
    (type == "album" || videoId.startsWith("MPRE") || videoId.startsWith("OLAK5uy_")) &&
        (videoId.startsWith("MPRE") || videoId.startsWith("OLAK5uy_")) -> SearchBrowseKind.ALBUM
    (type == "playlist" || type == "chart" || videoId.startsWith("VL") || videoId.startsWith("PL")) &&
        (videoId.startsWith("VL") || videoId.startsWith("PL")) -> SearchBrowseKind.PLAYLIST
    else -> SearchBrowseKind.SONG_OR_VIDEO
}

internal data class SearchSection(val title: String?, val filter: SearchFilter?, val rows: List<SearchResult>)

internal fun searchSections(rows: List<SearchResult>, filter: SearchFilter): List<SearchSection> {
    if (filter != SearchFilter.ALL) return listOf(SearchSection(null, null, rows))
    val audioSongs = rows.filter { it.type == "song" }
    val topSongs = if (audioSongs.size >= 8) {
        audioSongs.take(8)
    } else {
        (audioSongs + rows.filter { it.type == "video" }).distinctBy { it.videoId }.take(8)
    }
    val topSongIds = topSongs.mapTo(HashSet()) { it.videoId }
    return listOf(
        SearchSection("Songs", SearchFilter.SONGS, topSongs),
        SearchSection("Artists", SearchFilter.ARTISTS, rows.filter { it.type == "artist" }.take(6)),
        SearchSection("Albums", SearchFilter.ALBUMS, rows.filter { it.type == "album" }.take(6)),
        SearchSection("Videos", SearchFilter.VIDEOS, rows.filter { it.type == "video" && it.videoId !in topSongIds }.take(6)),
        SearchSection("Playlists", SearchFilter.PLAYLISTS, rows.filter { it.type == "playlist" }.take(6)),
    ).filter { it.rows.isNotEmpty() }
}
