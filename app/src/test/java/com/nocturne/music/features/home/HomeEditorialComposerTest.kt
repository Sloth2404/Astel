package com.nocturne.music.features.home

import com.nocturne.music.core.data.HistoryItem
import com.nocturne.music.core.data.speeddial.SpeedDialEntry
import com.nocturne.music.core.data.speeddial.SpeedDialType
import com.nocturne.music.core.music.SearchResult
import com.nocturne.music.features.home.domain.model.HomeShelf
import com.nocturne.music.features.home.domain.model.HomeTrack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeEditorialComposerTest {

    private fun track(
        id: String,
        title: String = "Title $id",
        artist: String = "Artist $id",
        type: String = "song",
        browseId: String? = null,
    ) = HomeTrack(
        videoId = id,
        title = title,
        artist = artist,
        thumbnailUrl = "https://art.example/$id.jpg",
        durationSeconds = 180,
        isOfficial = true,
        type = type,
        browseId = browseId,
    )

    private fun shelf(
        id: String,
        title: String = id,
        subtitle: String = "",
        tracks: List<HomeTrack>,
    ) = HomeShelf(id = id, title = title, tracks = tracks, subtitle = subtitle)

    private fun historyItem(
        id: String,
        title: String = "Title $id",
        artist: String = "Artist $id",
        timestampMs: Long,
        playCount: Int = 1,
    ) = HistoryItem(
        result = SearchResult(
            videoId = id,
            title = title,
            uploader = artist,
            thumbnailUrl = "https://art.example/$id.jpg",
            type = "song",
            durationSeconds = 180,
        ),
        timestamp = "",
        timestampMs = timestampMs,
        source = "home",
        playCount = playCount,
    )

    private fun speedDial(
        id: String,
        title: String = "Title $id",
        type: SpeedDialType = SpeedDialType.TRACK,
        lastPlayedAt: Long = 0L,
        playCount: Int = 1,
        artworkUrl: String = "https://art.example/$id.jpg",
    ) = SpeedDialEntry(
        id = id,
        title = title,
        artworkUrl = artworkUrl,
        type = type,
        isPinned = false,
        pinnedAt = 0L,
        playCount = playCount,
        lastPlayedAt = lastPlayedAt,
    )

    @Test
    fun `greeting period covers all 24 hours and greeting is personalised with first name only`() {
        assertEquals(HomeGreetingPeriod.NIGHT, homeGreetingPeriod(0))
        assertEquals(HomeGreetingPeriod.NIGHT, homeGreetingPeriod(4))
        assertEquals(HomeGreetingPeriod.MORNING, homeGreetingPeriod(5))
        assertEquals(HomeGreetingPeriod.MORNING, homeGreetingPeriod(11))
        assertEquals(HomeGreetingPeriod.AFTERNOON, homeGreetingPeriod(12))
        assertEquals(HomeGreetingPeriod.AFTERNOON, homeGreetingPeriod(16))
        assertEquals(HomeGreetingPeriod.EVENING, homeGreetingPeriod(17))
        assertEquals(HomeGreetingPeriod.EVENING, homeGreetingPeriod(21))
        assertEquals(HomeGreetingPeriod.NIGHT, homeGreetingPeriod(22))

        val named = buildHomeGreeting(20, "Alex Rivera")
        assertEquals("Good evening, Alex", named.title)
        assertEquals(HomeGreetingPeriod.EVENING, named.period)

        val plain = buildHomeGreeting(9, null)
        assertEquals("Good morning", plain.title)

        val emailLike = buildHomeGreeting(13, "someone@example.com")
        assertEquals("Good afternoon", emailLike.title)

        val tooLong = buildHomeGreeting(23, "Abcdefghijklmnopqrstuvwxyz")
        assertEquals("Good night", tooLong.title)
        assertTrue(tooLong.subtitle.isNotBlank())
    }

    @Test
    fun `hot picks prefers quick picks and removes duplicate keys and collection types`() {
        val shelves = listOf(
            shelf(
                id = "shelf_quick_picks",
                subtitle = "Fresh evening picks · The Weeknd",
                tracks = listOf(
                    track("a1", title = "Blinding Lights", artist = "The Weeknd"),
                    track("a2", title = "Blinding Lights (Official Video)", artist = "The Weeknd"),
                    track("a3", title = "Levitating", artist = "Dua Lipa"),
                    track("MPREb_album", title = "Album card", type = "album", browseId = "MPREb_album"),
                    track("VLplaylist", title = "Playlist card", type = "playlist"),
                ),
            ),
            shelf(id = "shelf_remote_0", tracks = listOf(track("r1"))),
        )

        val editorial = HomeEditorialComposer.compose(shelves, emptyList(), emptyList(), emptyList())

        val picks = editorial.hotPicks
        assertNotNull(picks)
        assertEquals("Fresh evening picks", picks!!.subtitle)
        assertEquals(listOf("a1", "a3"), picks.tracks.map { it.videoId })
    }

    @Test
    fun `hot picks falls back to curated shelves without reusing listen again shelf`() {
        val onlyListenAgain = listOf(
            shelf(id = "shelf_listen_again", tracks = listOf(track("h1"))),
        )
        assertNull(HomeEditorialComposer.compose(onlyListenAgain, emptyList(), emptyList(), emptyList()).hotPicks)

        val withMoodAndRemote = listOf(
            shelf(id = "shelf_listen_again", tracks = listOf(track("h1"))),
            shelf(id = "shelf_remote_0", subtitle = "Charts", tracks = listOf(track("r1"), track("r2"))),
        )
        val picks = HomeEditorialComposer.compose(withMoodAndRemote, emptyList(), emptyList(), emptyList()).hotPicks
        assertNotNull(picks)
        assertEquals(listOf("r1", "r2"), picks!!.tracks.map { it.videoId })
        assertEquals("Charts", picks.subtitle)
    }

    @Test
    fun `recently played merges reactive history and speed dial in newest first order`() {
        val history = listOf(
            historyItem("h1", timestampMs = 100L),
            historyItem("h2", title = "Second", artist = "Singer", timestampMs = 300L, playCount = 4),
        )
        val speedDial = listOf(
            speedDial("h1", lastPlayedAt = 500L),
            speedDial("MPREb_album1", title = "Midnight Album", type = SpeedDialType.ALBUM, lastPlayedAt = 400L),
            speedDial("UCartist1", title = "The Weeknd", type = SpeedDialType.ARTIST, lastPlayedAt = 200L),
            speedDial("d1", title = "Only in speed dial", lastPlayedAt = 600L),
        )

        val recent = HomeEditorialComposer.compose(emptyList(), history, speedDial, emptyList()).recentlyPlayed

        assertEquals(listOf("d1", "h1", "MPREb_album1", "h2", "UCartist1"), recent.map { it.id })
        val enrichedTrack = recent.first { it.id == "h1" }
        assertEquals(500L, enrichedTrack.timestampMs)
        assertEquals("Artist h1", enrichedTrack.subtitle)
        assertEquals(SpeedDialType.TRACK, enrichedTrack.type)
        assertNotNull(enrichedTrack.track)

        val album = recent.first { it.id == "MPREb_album1" }
        assertEquals("Album", album.subtitle)
        assertEquals(SpeedDialType.ALBUM, album.type)
        assertNull(album.track)
    }

    @Test
    fun `recently played caps at twelve entries`() {
        val history = (1..20).map { historyItem("h$it", timestampMs = it.toLong()) }
        val recent = HomeEditorialComposer.compose(emptyList(), history, emptyList(), emptyList()).recentlyPlayed
        assertEquals(12, recent.size)
        assertEquals("h20", recent.first().id)
    }

    @Test
    fun `made for you only exposes real local collections and genuine mix shelves`() {
        val shelves = listOf(
            shelf(
                id = "shelf_quick_picks",
                tracks = listOf(track("p1", title = "Pick One", artist = "Artist A")),
            ),
            shelf(
                id = "shelf_listen_again",
                subtitle = "Rediscover your favourites",
                tracks = listOf(track("la1", title = "Old Favourite", artist = "Artist B"), track("la2")),
            ),
            shelf(
                id = "shelf_made_for_you",
                subtitle = "More discoveries",
                tracks = listOf(
                    track("p1", title = "Pick One", artist = "Artist A"),
                    track("m1", title = "Fresh Find", artist = "Artist C"),
                ),
            ),
        )
        val playlists = listOf(
            HomeCollectionSnapshot(id = 1, name = "Liked Songs", isLikedSongs = true, trackCount = 7, artworkUrl = "liked.jpg"),
            HomeCollectionSnapshot(id = 2, name = "The Weeknd", isArtistFavorite = true, trackCount = 12, artworkUrl = "artist.jpg"),
            HomeCollectionSnapshot(id = 3, name = "Road Trip", trackCount = 1, artworkUrl = "road.jpg"),
            HomeCollectionSnapshot(id = 4, name = "Empty Playlist", trackCount = 0),
        )

        val madeForYou = HomeEditorialComposer.compose(shelves, emptyList(), emptyList(), playlists).madeForYou

        assertEquals(
            listOf("liked_songs", "mix_shelf_listen_again", "mix_shelf_made_for_you", "playlist_2", "playlist_3"),
            madeForYou.map { it.id },
        )
        val liked = madeForYou.first()
        assertEquals(HomeCollectionKind.LIKED_SONGS, liked.kind)
        assertEquals("7 songs", liked.subtitle)
        assertEquals(1L, liked.playlistId)

        val listenAgain = madeForYou.first { it.id == "mix_shelf_listen_again" }
        assertEquals(HomeCollectionKind.SHELF_MIX, listenAgain.kind)
        assertEquals(listOf("la1", "la2"), listenAgain.tracks.map { it.videoId })

        // The discovery mix is de-duplicated against Hot Picks so a track is never recommended twice.
        val madeForYouMix = madeForYou.first { it.id == "mix_shelf_made_for_you" }
        assertEquals(listOf("m1"), madeForYouMix.tracks.map { it.videoId })

        val artistMix = madeForYou.first { it.id == "playlist_2" }
        assertEquals(HomeCollectionKind.ARTIST_MIX, artistMix.kind)
        assertEquals("Artist mix · 12 songs", artistMix.subtitle)

        val roadTrip = madeForYou.first { it.id == "playlist_3" }
        assertEquals("1 song", roadTrip.subtitle)
    }

    @Test
    fun `made for you hides discovery mix when every track is already in hot picks`() {
        val shelves = listOf(
            shelf(id = "shelf_quick_picks", tracks = listOf(track("p1", title = "Pick One", artist = "Artist A"))),
            shelf(id = "shelf_made_for_you", tracks = listOf(track("p1", title = "Pick One", artist = "Artist A"))),
        )
        val madeForYou = HomeEditorialComposer.compose(shelves, emptyList(), emptyList(), emptyList()).madeForYou
        assertTrue(madeForYou.none { it.id == "mix_shelf_made_for_you" })
    }

    @Test
    fun `made for you is hidden for a new listener with nothing derivable`() {
        val editorial = HomeEditorialComposer.compose(emptyList(), emptyList(), emptyList(), emptyList())
        assertTrue(editorial.madeForYou.isEmpty())
        assertFalse(editorial.hasContent)
    }

    @Test
    fun `favourite artists prefer browsable artists and fall back to top history artists`() {
        val shelves = listOf(
            shelf(
                id = "shelf_heavy_rotation",
                title = "Your Heavy Rotation",
                tracks = listOf(
                    track("UCweeknd", title = "The Weeknd", type = "artist", browseId = "UCweeknd"),
                    track("UCdua", title = "Dua Lipa", type = "artist", browseId = "UCdua"),
                ),
            ),
        )
        val speedDial = listOf(
            speedDial("UCtaylor", title = "Taylor Swift", type = SpeedDialType.ARTIST, artworkUrl = "taylor.jpg"),
            speedDial("UCweeknd", title = "The Weeknd", type = SpeedDialType.ARTIST, artworkUrl = ""),
        )
        val history = listOf(
            historyItem("t1", artist = "The Weeknd - Topic", timestampMs = 300L, playCount = 5),
            historyItem("t2", artist = "Dua Lipa", timestampMs = 400L, playCount = 2),
            historyItem("t3", artist = "New Artist", timestampMs = 200L, playCount = 9),
            historyItem("t4", artist = "Small Artist", timestampMs = 100L, playCount = 1),
        )

        val artists = HomeEditorialComposer.compose(shelves, history, speedDial, emptyList()).favouriteArtists

        assertEquals(listOf("Taylor Swift", "The Weeknd", "Dua Lipa", "New Artist", "Small Artist"), artists.map { it.name })
        assertEquals("UCtaylor", artists[0].browseId)
        assertEquals("UCweeknd", artists[1].browseId)
        assertEquals("https://art.example/UCweeknd.jpg", artists[1].artworkUrl)
        assertEquals("UCdua", artists[2].browseId)
        assertNull(artists[3].browseId)
    }

    @Test
    fun `favourite artists ignore generic remote top artist shelves`() {
        val shelves = listOf(
            shelf(
                id = "shelf_remote_7",
                title = "Top artists",
                tracks = listOf(
                    track("UCchart1", title = "Chart Artist One", type = "artist", browseId = "UCchart1"),
                    track("UCchart2", title = "Chart Artist Two", type = "artist", browseId = "UCchart2"),
                ),
            ),
        )
        val editorial = HomeEditorialComposer.compose(shelves, emptyList(), emptyList(), emptyList())
        assertTrue(editorial.favouriteArtists.isEmpty())
    }

    @Test
    fun `favourite artists cap at ten entries`() {
        val history = (1..15).map {
            historyItem("t$it", artist = "Artist $it", timestampMs = it.toLong(), playCount = it)
        }
        val artists = HomeEditorialComposer.compose(emptyList(), history, emptyList(), emptyList()).favouriteArtists
        assertEquals(10, artists.size)
        assertEquals("Artist 15", artists.first().name)
    }

    @Test
    fun `albums you might like only includes album typed items with real album browse ids`() {
        val shelves = listOf(
            shelf(
                id = "shelf_recommended_albums",
                subtitle = "Full albums matching your taste",
                tracks = listOf(
                    track("MPREb_one", title = "Album One", artist = "Artist A", type = "album", browseId = "MPREb_one"),
                    track("MPREb_one", title = "Album One", artist = "Artist A", type = "album", browseId = "MPREb_one"),
                    track("OLAK5uy_two", title = "Single Two", artist = "Artist B", type = "single", browseId = "OLAK5uy_two"),
                    track("not_an_album", title = "Song", type = "song", browseId = "MPREb_fake"),
                    track("browse_missing", title = "Video", type = "album", browseId = null),
                ),
            ),
        )

        val editorial = HomeEditorialComposer.compose(shelves, emptyList(), emptyList(), emptyList())
        assertEquals(listOf("MPREb_one", "OLAK5uy_two"), editorial.albumsYouMightLike.map { it.browseId })
        assertEquals("Full albums matching your taste", editorial.albumsSubtitle)
    }

    @Test
    fun `albums you might like falls back to remote shelves and hides when none qualify`() {
        val remoteShelves = listOf(
            shelf(
                id = "shelf_remote_2",
                tracks = listOf(
                    track("MPREb_remote", title = "Remote Album", artist = "Artist", type = "album", browseId = "MPREb_remote"),
                    track("s1"),
                ),
            ),
        )
        val fallback = HomeEditorialComposer.compose(remoteShelves, emptyList(), emptyList(), emptyList())
        assertEquals(listOf("MPREb_remote"), fallback.albumsYouMightLike.map { it.browseId })
        assertEquals("New releases and recommendations", fallback.albumsSubtitle)

        val songsOnly = HomeEditorialComposer.compose(
            listOf(shelf(id = "shelf_remote_0", tracks = listOf(track("s1"), track("s2")))),
            emptyList(), emptyList(), emptyList(),
        )
        assertTrue(songsOnly.albumsYouMightLike.isEmpty())
        assertNull(songsOnly.albumsSubtitle)
    }

    @Test
    fun `stored small thumbnails are upgraded for crisp editorial cards`() {
        val tiny = "https://yt3.googleusercontent.com/abc=w120-h120-l90-rj"
        assertEquals(
            "https://yt3.googleusercontent.com/abc=w544-h544-l90-rj",
            homeHighResArtworkUrl(tiny),
        )
        val alreadyLarge = "https://yt3.googleusercontent.com/abc=w544-h544-l90-rj"
        assertEquals(alreadyLarge, homeHighResArtworkUrl(alreadyLarge))
        val unrelated = "https://example.com/photo.jpg?size=w120-h120"
        assertEquals(unrelated, homeHighResArtworkUrl(unrelated))
        assertEquals("", homeHighResArtworkUrl(null))
        assertEquals(
            "https://i.ytimg.com/vi/cw-Jnb6IIEA/hq720.jpg",
            homeHighResArtworkUrl("https://i.ytimg.com/vi/cw-Jnb6IIEA/hqdefault.jpg"),
        )
    }

    @Test
    fun `continue listening helpers derive progress and status from real playback values`() {
        assertEquals(0f, continueListeningProgress(0L, 0L))
        assertEquals(0.5f, continueListeningProgress(90_000L, 180_000L))
        assertEquals(1f, continueListeningProgress(200_000L, 180_000L))
        assertEquals(0f, continueListeningProgress(-5_000L, 180_000L))

        assertEquals("1:30 / 3:00", continueListeningStatus(90_000L, 180_000L, queueSize = 1, currentIndex = 0))
        assertEquals("0:00", formatHomePlaybackClock(-100L))
        assertEquals("3 songs up next", continueListeningStatus(10_000L, 180_000L, queueSize = 6, currentIndex = 2))
        assertEquals("1 song up next", continueListeningStatus(10_000L, 180_000L, queueSize = 2, currentIndex = 0))
        assertEquals("Last song in queue", continueListeningStatus(10_000L, 180_000L, queueSize = 3, currentIndex = 2))
        assertEquals("Ready to continue", continueListeningStatus(0L, 0L, queueSize = 0, currentIndex = -1))
    }
}
