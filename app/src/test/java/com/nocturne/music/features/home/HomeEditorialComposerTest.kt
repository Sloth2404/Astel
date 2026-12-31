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
        thumbnailUrl: String = "https://art.example/$id.jpg",
    ) = HomeTrack(
        videoId = id,
        title = title,
        artist = artist,
        thumbnailUrl = thumbnailUrl,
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
        source: String = "home",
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
        source = source,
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
    fun `hot picks prefers quick picks and removes duplicate keys and collection types`() {
        val shelves = listOf(
            shelf(
                id = "shelf_quick_picks",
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
        assertEquals(listOf("a1", "a3"), picks!!.tracks.map { it.videoId })
    }

    @Test
    fun `hot picks falls back to curated shelves without reusing listen again shelf`() {
        val onlyListenAgain = listOf(
            shelf(id = "shelf_listen_again", tracks = listOf(track("h1"))),
        )
        assertNull(HomeEditorialComposer.compose(onlyListenAgain, emptyList(), emptyList(), emptyList()).hotPicks)

        val withMoodAndRemote = listOf(
            shelf(id = "shelf_listen_again", tracks = listOf(track("h1"))),
            shelf(id = "shelf_remote_0", tracks = listOf(track("r1"), track("r2"))),
        )
        val picks = HomeEditorialComposer.compose(withMoodAndRemote, emptyList(), emptyList(), emptyList()).hotPicks
        assertNotNull(picks)
        assertEquals(listOf("r1", "r2"), picks!!.tracks.map { it.videoId })
    }

    @Test
    fun `recently played only includes songs started manually by the user`() {
        val history = listOf(
            historyItem("manual_new", timestampMs = 300L, source = "manual"),
            historyItem("auto_new", title = "Auto Advanced", timestampMs = 400L, source = "auto"),
            historyItem("manual_old", timestampMs = 100L, source = "search"),
            historyItem("auto_old", title = "Radio Tail", timestampMs = 500L, source = "auto"),
        )
        // Speed dial contains auto-advanced tracks and container sessions; none may leak into
        // Recently Played, which is strictly manual song plays.
        val speedDial = listOf(
            speedDial("manual_new", lastPlayedAt = 900L),
            speedDial("MPREb_album1", title = "Midnight Album", type = SpeedDialType.ALBUM, lastPlayedAt = 800L),
            speedDial("UCartist1", title = "The Weeknd", type = SpeedDialType.ARTIST, lastPlayedAt = 700L),
            speedDial("d1", title = "Only in speed dial", lastPlayedAt = 600L),
        )

        val recent = HomeEditorialComposer.compose(emptyList(), history, speedDial, emptyList()).recentlyPlayed

        assertEquals(listOf("manual_new", "manual_old"), recent.map { it.id })
        val enrichedTrack = recent.first { it.id == "manual_new" }
        assertEquals(300L, enrichedTrack.timestampMs)
        assertEquals("Artist manual_new", enrichedTrack.subtitle)
        assertEquals(SpeedDialType.TRACK, enrichedTrack.type)
        assertNotNull(enrichedTrack.track)
        assertTrue(recent.all { it.type == SpeedDialType.TRACK && it.track != null })
    }

    @Test
    fun `recently played hides entirely when every play was automatic`() {
        val history = listOf(
            historyItem("a1", timestampMs = 200L, source = "auto"),
            historyItem("a2", timestampMs = 300L, source = "auto"),
        )
        val recent = HomeEditorialComposer.compose(emptyList(), history, emptyList(), emptyList()).recentlyPlayed
        assertTrue(recent.isEmpty())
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
    fun `hot picks builds grounded editorial cards from listening data and quick picks`() {
        val shelves = listOf(
            shelf(
                id = "shelf_quick_picks",
                tracks = listOf(
                    track("p1", title = "One", artist = "The Weeknd"),
                    track("p2", title = "Two", artist = "Daft Punk"),
                    track("p3", title = "Three", artist = "Dua Lipa"),
                    track("p4", title = "Four", artist = "The Weeknd & Ariana Grande"),
                    track("p5", title = "Five", artist = "Tame Impala"),
                    track("p6", title = "Six", artist = "Unknown"),
                ),
            ),
            shelf(
                id = "shelf_heavy_rotation",
                tracks = listOf(
                    track("UCweeknd", title = "The Weeknd", type = "artist", browseId = "UCweeknd"),
                    track("UCdua", title = "Dua Lipa", type = "artist", browseId = "UCdua"),
                ),
            ),
        )
        val history = listOf(
            historyItem("h1", artist = "The Weeknd", timestampMs = 200L, playCount = 5),
            historyItem("h2", artist = "Dua Lipa", timestampMs = 100L, playCount = 2),
        )
        val knownArtwork = shelves.flatMap { it.tracks }.map { it.thumbnailUrl }.toSet()

        val picks = HomeEditorialComposer.compose(shelves, history, emptyList(), emptyList()).hotPicks
        assertNotNull(picks)
        picks!!
        assertEquals(listOf("p1", "p2", "p3", "p4", "p5", "p6"), picks.tracks.map { it.videoId })
        assertEquals(4, picks.cards.size)

        val first = picks.cards[0]
        assertEquals(HomeHotPickKind.SIMILAR_ARTISTS, first.kind)
        assertEquals("Featuring The Weeknd", first.eyebrow)
        assertEquals("The Weeknd & Similar Artists", first.title)
        assertEquals("artist:UCweeknd", first.visuals.first().id)
        assertEquals("The Weeknd", first.visuals.first().label)
        assertTrue(first.tracks.any { it.videoId == "p1" })

        val second = picks.cards[1]
        assertEquals(HomeHotPickKind.DISCOVERY, second.kind)
        assertEquals("Because you play Dua Lipa", second.eyebrow)
        assertEquals("New music for you", second.title)
        assertTrue(second.tracks.any { it.videoId == "p3" })

        // Every quick pick is queued on exactly one card, in original quick-pick order.
        val queuedIds = picks.cards.flatMap { card -> card.tracks.map { it.videoId } }
        assertEquals(picks.tracks.map { it.videoId }.sorted(), queuedIds.sorted())
        assertEquals(queuedIds.size, queuedIds.toSet().size)
        picks.cards.forEach { card ->
            assertTrue(card.tracks.isNotEmpty())
            assertEquals(card.tracks.sortedBy { picks.tracks.indexOf(it) }, card.tracks)
            assertTrue(card.visuals.size in 1..3)
            assertEquals(card.visuals.size, card.visuals.map { it.artworkUrl }.toSet().size)
            card.visuals.forEach { visual ->
                assertTrue(visual.artworkUrl in knownArtwork)
                assertTrue(visual.artworkUrl.startsWith("https://"))
            }
        }
        assertEquals(picks.cards.size, picks.cards.map { it.id }.toSet().size)
        // Every card in the carousel uses a different editorial archetype and the graphic
        // fresh-finds cover carries its supporting line.
        assertEquals(4, picks.cards.map { it.kind }.toSet().size)
        assertEquals(HomeHotPickKind.FRESH_FINDS, picks.cards[3].kind)
        assertNotNull(picks.cards[3].description)
        assertNull(picks.cards[0].description)
    }

    @Test
    fun `hot picks cold start never claims personalisation or uses unrelated artist portraits`() {
        val shelves = listOf(
            shelf(
                id = "shelf_quick_picks",
                tracks = listOf(
                    track("c1", title = "One", artist = "Karan Aujla & Mxrci"),
                    track("c2", title = "Two", artist = "Unknown"),
                    track("c3", title = "Three", artist = "Solo Act"),
                    track("c4", title = "Four", artist = "Solo Act"),
                ),
            ),
            shelf(
                id = "shelf_remote_7",
                title = "Top artists",
                tracks = listOf(
                    track("UCalka", title = "Alka Yagnik", type = "artist", browseId = "UCalka"),
                    track("UCkaran", title = "Karan Aujla", type = "artist", browseId = "UCkaran"),
                    track("UCchart", title = "Generic Chart Star", type = "artist", browseId = "UCchart"),
                ),
            ),
        )

        val picks = HomeEditorialComposer.compose(shelves, emptyList(), emptyList(), emptyList()).hotPicks!!
        assertEquals(4, picks.cards.size)

        val first = picks.cards[0]
        assertEquals(HomeHotPickKind.SIMILAR_ARTISTS, first.kind)
        assertEquals("Featuring Karan Aujla", first.eyebrow)
        assertEquals("Karan Aujla & Fresh Finds", first.title)
        assertEquals("artist:UCkaran", first.visuals.first().id)
        assertEquals(listOf("c1"), first.tracks.map { it.videoId })

        val allText = picks.cards.flatMap { listOf(it.eyebrow, it.title) }
        val forbiddenCopy = listOf(
            "Because you play", "Inspired by your rotation", "In your rotation",
            "From your rotation", "For fans of", "Similar Artists", "Related Artists",
        )
        forbiddenCopy.forEach { phrase ->
            assertTrue("Unexpected personalisation copy: $phrase", allText.none { it.contains(phrase) })
        }
        // Generic chart artists are never presented as featured artists or card artwork.
        picks.cards.forEach { card ->
            assertFalse(card.eyebrow.contains("Alka") || card.title.contains("Alka"))
            assertFalse(card.eyebrow.contains("Chart Star") || card.title.contains("Chart Star"))
            assertTrue(card.visuals.none { it.id == "artist:UCalka" || it.id == "artist:UCchart" })
            assertTrue(card.visuals.none { it.artworkUrl == "https://art.example/UCalka.jpg" })
        }
        assertEquals(picks.tracks.map { it.videoId }.sorted(), picks.cards.flatMap { it.tracks }.map { it.videoId }.sorted())
    }

    @Test
    fun `hot picks without artist portraits composes cards from real track artwork only`() {
        val shelves = listOf(
            shelf(
                id = "shelf_quick_picks",
                tracks = listOf(
                    track("a1", title = "Alpha", artist = "Artist A"),
                    track("a2", title = "Beta", artist = "Artist B"),
                    track("a3", title = "Gamma", artist = "Artist C"),
                ),
            ),
        )

        val picks = HomeEditorialComposer.compose(shelves, emptyList(), emptyList(), emptyList()).hotPicks!!
        assertEquals(3, picks.cards.size)
        picks.cards.forEach { card ->
            assertEquals(1, card.visuals.size)
            assertTrue(card.visuals.all { it.id.startsWith("track:") })
            assertFalse(card.title.contains("Similar"))
            assertFalse(card.title.contains("Related"))
            assertFalse(card.eyebrow.startsWith("Because you play"))
            assertFalse(card.eyebrow.startsWith("For fans of"))
            assertTrue(card.visuals.first().artworkUrl.startsWith("https://art.example/"))
        }
        assertEquals(setOf("a1", "a2", "a3"), picks.cards.flatMap { it.tracks }.map { it.videoId }.toSet())
    }

    @Test
    fun `hot picks uses speed dial artist portraits for personal cards and ignores unplayed artists`() {
        val shelves = listOf(
            shelf(
                id = "shelf_quick_picks",
                tracks = (1..4).map { index ->
                    track("s$index", title = "Song $index", artist = "Someone $index")
                },
            ),
        )
        val speedDial = listOf(
            speedDial(
                id = "UCarjit",
                title = "Arijit Singh",
                type = SpeedDialType.ARTIST,
                lastPlayedAt = 1_000L,
                playCount = 4,
                artworkUrl = "https://art.example/arijit.jpg",
            ),
            speedDial(
                id = "UCzero",
                title = "Zero Play Artist",
                type = SpeedDialType.ARTIST,
                lastPlayedAt = 0L,
                playCount = 0,
                artworkUrl = "https://art.example/zero.jpg",
            ),
        )

        val picks = HomeEditorialComposer.compose(shelves, emptyList(), speedDial, emptyList()).hotPicks!!
        assertEquals(4, picks.cards.size)
        assertEquals("Featuring Arijit Singh", picks.cards[0].eyebrow)
        assertEquals("Arijit Singh & Similar Artists", picks.cards[0].title)
        assertEquals("https://art.example/arijit.jpg", picks.cards[0].visuals.first().artworkUrl)
        assertEquals("Because you play Arijit Singh", picks.cards[1].eyebrow)
        assertEquals("New music for you", picks.cards[1].title)
        assertEquals("Fresh tracks picked for you", picks.cards[3].title)
        assertTrue(picks.cards[3].eyebrow.startsWith("For fans of Arijit Singh"))
        picks.cards.forEach { card ->
            assertFalse(card.eyebrow.contains("Zero Play") || card.title.contains("Zero Play"))
        }
    }

    @Test
    fun `hot picks caps cards at four and never duplicates artwork or queued tracks`() {
        val picksTracks = (1..12).map { index ->
            track("q$index", title = "Pick $index", artist = "Artist $index")
        }
        val rotationArtists = (1..6).map { index ->
            track("UC$index", title = "Artist $index", type = "artist", browseId = "UC$index")
        }
        val shelves = listOf(
            shelf(id = "shelf_quick_picks", tracks = picksTracks),
            shelf(id = "shelf_heavy_rotation", tracks = rotationArtists),
        )
        val history = (1..6).map { index ->
            historyItem("h$index", artist = "Artist $index", timestampMs = index.toLong(), playCount = 10 - index)
        }

        val picks = HomeEditorialComposer.compose(shelves, history, emptyList(), emptyList()).hotPicks!!
        assertEquals(12, picks.tracks.size)
        assertEquals(4, picks.cards.size)
        val queued = picks.cards.flatMap { card -> card.tracks.map { it.videoId } }
        assertEquals(12, queued.size)
        assertEquals(picks.tracks.map { it.videoId }.sorted(), queued.sorted())
        assertEquals(queued.size, queued.toSet().size)
        val knownArtwork = (picksTracks + rotationArtists).map { it.thumbnailUrl }.toSet()
        picks.cards.forEach { card ->
            assertEquals(3, card.tracks.size)
            assertTrue(card.visuals.size in 1..3)
            assertEquals(card.visuals.size, card.visuals.map { it.id }.toSet().size)
            assertTrue(card.visuals.all { it.artworkUrl in knownArtwork })
        }
        assertTrue(picks.cards[0].title.endsWith("& Similar Artists"))
        assertEquals("Featuring Artist 1", picks.cards[0].eyebrow)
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
