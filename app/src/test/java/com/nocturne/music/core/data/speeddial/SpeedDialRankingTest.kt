package com.nocturne.music.core.data.speeddial

import com.nocturne.music.core.playback.QueueContext
import com.nocturne.music.core.playback.QueueSourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for the pure Speed dial logic: ranking (pinned cap + recency/frequency blend),
 * deduplication, 3×3 page slicing, type classification and active-tile matching.
 */
class SpeedDialRankingTest {

    private val dayMs = 86_400_000L
    private val now = 1_800_000_000_000L

    private fun entry(
        id: String,
        type: SpeedDialType = SpeedDialType.TRACK,
        pinned: Boolean = false,
        pinnedAt: Long = 0L,
        playCount: Int = 0,
        lastPlayedAt: Long = 0L
    ) = SpeedDialEntry(
        id = id,
        title = "Title $id",
        artworkUrl = "https://example.test/$id.jpg",
        type = type,
        isPinned = pinned,
        pinnedAt = pinnedAt,
        playCount = playCount,
        lastPlayedAt = lastPlayedAt
    )

    @Test
    fun constants_matchSpec() {
        assertEquals(6, SpeedDialRanking.MAX_PINNED)
        assertEquals(27, SpeedDialRanking.MAX_TILES)
        assertEquals(9, SpeedDialRanking.PAGE_SIZE)
        assertEquals(3, SpeedDialRanking.PAGE_COUNT)
    }

    @Test
    fun pinnedSortedMostRecentlyPinnedFirst_thenRankedListening() {
        val entries = listOf(
            entry("old-pin", pinned = true, pinnedAt = 100L),
            entry("mid-pin", pinned = true, pinnedAt = 200L),
            entry("new-pin", pinned = true, pinnedAt = 300L),
            entry("recent-1", playCount = 1, lastPlayedAt = now - dayMs),
            entry("frequent-1", playCount = 40, lastPlayedAt = now - 10 * dayMs),
            entry("stale-1", playCount = 1, lastPlayedAt = now - 30 * dayMs)
        )
        val arranged = SpeedDialRanking.arrange(entries, now)
        assertEquals(listOf("new-pin", "mid-pin", "old-pin"), arranged.pinned.map { it.id })
        // Blend of frequency and recency: the 40-play item still outranks a single recent play,
        // and a single recent play outranks the same single play from a month ago.
        assertEquals(listOf("frequent-1", "recent-1", "stale-1"), arranged.recent.map { it.id })
        assertEquals(
            listOf("new-pin", "mid-pin", "old-pin", "frequent-1", "recent-1", "stale-1"),
            arranged.tiles.map { it.id }
        )
    }

    @Test
    fun pinsCappedAtSix_defensivelyDropsOldestExtras() {
        val entries = (1..9).map { i ->
            entry("pin-$i", pinned = true, pinnedAt = i.toLong() * 100L)
        }
        val arranged = SpeedDialRanking.arrange(entries, now)
        assertEquals(6, arranged.pinned.size)
        assertEquals(listOf("pin-9", "pin-8", "pin-7", "pin-6", "pin-5", "pin-4"), arranged.pinned.map { it.id })
        // Extras are not re-added as recent items.
        assertTrue(arranged.recent.isEmpty())
    }

    @Test
    fun dedupeKeepsPinnedStateAndHighestStats() {
        val duplicate = listOf(
            entry("a", pinned = false, playCount = 2, lastPlayedAt = 50L),
            entry("a", pinned = true, pinnedAt = 999L, playCount = 7, lastPlayedAt = 400L),
            entry("a", pinned = false, playCount = 1, lastPlayedAt = 500L)
        )
        val result = SpeedDialRanking.dedupe(duplicate)
        assertEquals(1, result.size)
        val merged = result.single()
        assertTrue(merged.isPinned)
        assertEquals(999L, merged.pinnedAt)
        assertEquals(7, merged.playCount)
        assertEquals(500L, merged.lastPlayedAt)
    }

    @Test
    fun dedupeTrimsWhitespaceIds_andDropsBlankIds() {
        val result = SpeedDialRanking.dedupe(
            listOf(entry(" a "), entry("a"), entry(""), entry("   "))
        )
        assertEquals(listOf("a"), result.map { it.id })
    }

    @Test
    fun frequencyAndRecency_blendCorrectly() {
        val recentLow = entry("recent", playCount = 1, lastPlayedAt = now)
        val staleLow = entry("stale", playCount = 1, lastPlayedAt = now - 30 * dayMs)
        assertTrue(
            "At equal play count the fresher item must rank higher",
            SpeedDialRanking.score(recentLow, now) > SpeedDialRanking.score(staleLow, now)
        )
        val freshPopular = entry("fresh-popular", playCount = 8, lastPlayedAt = now)
        assertTrue(
            "At equal recency the more-played item must rank higher",
            SpeedDialRanking.score(freshPopular, now) > SpeedDialRanking.score(recentLow, now)
        )
        val sameAgeLow = entry("low", playCount = 1, lastPlayedAt = now - 5 * dayMs)
        val sameAgeHigh = entry("high", playCount = 20, lastPlayedAt = now - 5 * dayMs)
        assertTrue(SpeedDialRanking.score(sameAgeHigh, now) > SpeedDialRanking.score(sameAgeLow, now))
    }

    @Test
    fun futureTimestamps_doNotInflateRecency() {
        val future = entry("f", playCount = 0, lastPlayedAt = now + 30 * dayMs)
        val present = entry("p", playCount = 0, lastPlayedAt = now)
        assertEquals(SpeedDialRanking.score(present, now), SpeedDialRanking.score(future, now), 1e-9)
    }

    @Test
    fun fillsUpTo27Tiles_andSlicesIntoThreePagesOfNine() {
        val entries = (1..35).map { i ->
            entry("t$i", playCount = i, lastPlayedAt = now - i * 1000L)
        }
        val arranged = SpeedDialRanking.arrange(entries, now)
        assertEquals(27, arranged.tiles.size)
        assertEquals(3, arranged.pages.size)
        assertTrue(arranged.pages.all { it.size == 9 })
        assertEquals(arranged.tiles, arranged.pages.flatten())
    }

    @Test
    fun fewerThanNineItems_fillOnlyAvailableSlots_remainingPagesEmpty() {
        val entries = listOf(entry("a", pinned = true, pinnedAt = 2L), entry("b", pinned = true, pinnedAt = 1L))
        val arranged = SpeedDialRanking.arrange(entries, now)
        assertEquals(3, arranged.pages.size)
        assertEquals(listOf("a", "b"), arranged.pages[0].map { it.id })
        assertTrue(arranged.pages[1].isEmpty())
        assertTrue(arranged.pages[2].isEmpty())
    }

    @Test
    fun pinnedFirst_fillsRemainingSlotsWithDedupedListening() {
        val entries = listOf(
            entry("p1", pinned = true, pinnedAt = 10L),
            entry("p2", pinned = true, pinnedAt = 20L),
            entry("a", playCount = 5, lastPlayedAt = now),
            entry("a", playCount = 5, lastPlayedAt = now)
        ) + (1..30).map { entry("x$it", playCount = 1, lastPlayedAt = now - it * 1000L) }
        val arranged = SpeedDialRanking.arrange(entries, now)
        assertEquals(27, arranged.tiles.size)
        assertEquals(listOf("p2", "p1"), arranged.tiles.take(2).map { it.id })
        assertEquals(listOf("p2", "p1", "a"), arranged.tiles.take(3).map { it.id })
        assertEquals(27, arranged.tiles.map { it.id }.toSet().size)
    }

    @Test
    fun readingTypes_areClassifiedFromRawTypeAndId() {
        assertEquals(SpeedDialType.ALBUM, SpeedDialMappings.typeFor("album", "MPREb_123"))
        assertEquals(SpeedDialType.ALBUM, SpeedDialMappings.typeFor("single", "OLAK5uy_abc"))
        assertEquals(SpeedDialType.ALBUM, SpeedDialMappings.typeFor(null, "MPREb_x"))
        assertEquals(SpeedDialType.ARTIST, SpeedDialMappings.typeFor("artist", "UC123"))
        assertEquals(SpeedDialType.ARTIST, SpeedDialMappings.typeFor(null, "UCabc"))
        assertEquals(SpeedDialType.PLAYLIST, SpeedDialMappings.typeFor("playlist", "VLPL123"))
        assertEquals(SpeedDialType.PLAYLIST, SpeedDialMappings.typeFor("chart", "PLxyz"))
        assertEquals(SpeedDialType.PLAYLIST, SpeedDialMappings.typeFor("playlist", "RDCLAK5uy"))
        assertEquals(SpeedDialType.RADIO, SpeedDialMappings.typeFor("radio", "anything"))
        assertEquals(SpeedDialType.RADIO, SpeedDialMappings.typeFor("mix", "RDAMVMabc"))
        assertEquals(SpeedDialType.RADIO, SpeedDialMappings.typeFor(null, "RDATxyz"))
        assertEquals(SpeedDialType.TRACK, SpeedDialMappings.typeFor("song", "dQw4w9WgXcQ"))
        assertEquals(SpeedDialType.TRACK, SpeedDialMappings.typeFor("video", "abc"))
    }

    @Test
    fun onlyContainersShowChevron() {
        assertFalse(SpeedDialType.TRACK.showsChevron)
        assertTrue(SpeedDialType.ALBUM.showsChevron)
        assertTrue(SpeedDialType.PLAYLIST.showsChevron)
        assertTrue(SpeedDialType.ARTIST.showsChevron)
        assertTrue(SpeedDialType.RADIO.showsChevron)
    }

    @Test
    fun highlight_trackMatchesNowPlaying() {
        val track = entry("track-1", type = SpeedDialType.TRACK)
        assertTrue(SpeedDialRanking.isHighlighted(track, "track-1", null))
        assertFalse(SpeedDialRanking.isHighlighted(track, "track-2", null))
        assertFalse(SpeedDialRanking.isHighlighted(track, null, null))
    }

    @Test
    fun highlight_containerMatchesActiveQueueSource() {
        val album = entry("MPRE1", type = SpeedDialType.ALBUM)
        val artist = entry("UC1", type = SpeedDialType.ARTIST)
        val playlist = entry("VL1", type = SpeedDialType.PLAYLIST)
        val radio = entry("RDAMVM1", type = SpeedDialType.RADIO)

        val albumCtx = QueueContext(
            sourceType = QueueSourceType.ALBUM,
            sourceId = "MPRE1",
            orderedMediaIds = listOf("t1", "t2")
        )
        assertTrue(SpeedDialRanking.isHighlighted(album, "other-track", albumCtx))
        assertFalse(SpeedDialRanking.isHighlighted(artist, "other-track", albumCtx))
        assertFalse(SpeedDialRanking.isHighlighted(album, "other-track", null))

        val artistCtx = QueueContext(QueueSourceType.ARTIST, "UC1", listOf("t1"))
        assertTrue(SpeedDialRanking.isHighlighted(artist, null, artistCtx))
        assertFalse(SpeedDialRanking.isHighlighted(artist, null, albumCtx))

        val playlistCtx = QueueContext(QueueSourceType.REMOTE_PLAYLIST, "VL1", listOf("t1"))
        assertTrue(SpeedDialRanking.isHighlighted(playlist, null, playlistCtx))
        assertFalse(SpeedDialRanking.isHighlighted(radio, null, playlistCtx))

        val radioCtx = QueueContext(QueueSourceType.REMOTE_PLAYLIST, "RDAMVM1", listOf("t1"))
        assertTrue(SpeedDialRanking.isHighlighted(radio, null, radioCtx))
    }

    @Test
    fun pinResultMessages_areUserFacing() {
        assertTrue(SpeedDialPinResult.Pinned(entry("a")).message.contains("Pinned"))
        assertTrue(SpeedDialPinResult.Unpinned(entry("a")).message.contains("Removed"))
        val limit = SpeedDialPinResult.LimitReached(6).message
        assertTrue(limit.contains("6"))
        assertTrue(limit.contains("Unpin", ignoreCase = true))
    }
}
