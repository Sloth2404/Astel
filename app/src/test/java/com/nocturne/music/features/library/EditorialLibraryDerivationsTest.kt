package com.nocturne.music.features.library

import com.nocturne.music.core.data.local.PlaylistEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorialLibraryDerivationsTest {

    @Test
    fun `artists group case-insensitively and skip placeholder names`() {
        val songs = listOf(
            LibrarySong("1", "One", "TOOL", "a", 3L),
            LibrarySong("2", "Two", "tool", "b", 2L),
            LibrarySong("3", "Three", "Unknown", "c", 1L),
            LibrarySong("4", "Four", "A Perfect Circle", "", 0L),
        )

        val artists = buildLibraryArtists(songs)

        assertEquals(2, artists.size)
        assertEquals("TOOL", artists[0].name)
        assertEquals(2, artists[0].songCount)
        assertEquals("A Perfect Circle", artists[1].name)
        assertEquals("", artists[1].artworkUrl)
    }

    @Test
    fun `saved albums are separated from regular playlists`() {
        val playlists = listOf(
            PlaylistEntity(id = 1, name = "Liked Songs", isLikedSongs = true),
            PlaylistEntity(id = 2, name = "Road Trip"),
            PlaylistEntity(id = 3, name = "Lateralus", spotifyPlaylistId = "album:MPREb_abc"),
            PlaylistEntity(id = 4, name = "Imported Mix", spotifyPlaylistId = "yt:PL123"),
        )

        val albums = playlists.savedAlbums()
        val regular = playlists.regularPlaylists()

        assertEquals(listOf("Lateralus"), albums.map { it.name })
        assertEquals(listOf("Liked Songs", "Road Trip", "Imported Mix"), regular.map { it.name })
        assertTrue(regular.none { it.spotifyPlaylistId?.startsWith("album:") == true })
    }

    @Test
    fun `merging liked and downloaded tracks keeps one row and prefers known metadata`() {
        val state = LibraryUiState(
            likedTracks = listOf(
                com.nocturne.music.core.data.local.PlaylistTrackEntity(
                    id = 1,
                    playlistId = 1,
                    videoId = "track-1",
                    title = "Song One",
                    artist = "Artist One",
                    thumbnailUrl = "https://example.com/art.jpg",
                    timestamp = 10L,
                )
            ),
            downloadedTracks = listOf(
                com.nocturne.music.core.data.local.DownloadEntity(
                    videoId = "track-1",
                    title = "Song One",
                    artist = "Unknown",
                    thumbnailUrl = "https://example.com/art.jpg",
                    addedAt = 25L,
                    status = "COMPLETED",
                ),
                com.nocturne.music.core.data.local.DownloadEntity(
                    videoId = "track-2",
                    title = "Song Two",
                    artist = "Artist Two",
                    thumbnailUrl = "",
                    addedAt = 20L,
                    status = "COMPLETED",
                ),
            ),
        )

        val merged = buildLibrarySongs(state)

        assertEquals(listOf("track-1", "track-2"), merged.map { it.videoId })
        val first = merged[0]
        assertEquals("Artist One", first.artist)
        assertEquals(25L, first.addedAt)
        assertTrue(first.isLiked)
        assertTrue(first.isDownloaded)
        assertTrue(merged[1].isDownloaded)
        assertEquals(false, merged[1].isLiked)
    }
}
