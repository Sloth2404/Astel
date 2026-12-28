package com.nocturne.music.core.music

import com.nocturne.music.core.utils.TrackNormalizer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DurationAndArtistParsingTest {
    @Test
    fun parseClockDurationHandlesMinutesHoursAndInvalidInput() {
        assertEquals(213, MusicService.parseClockDurationSeconds("3:33"))
        assertEquals(3725, MusicService.parseClockDurationSeconds("1:02:05"))
        assertEquals(null, MusicService.parseClockDurationSeconds("not a time"))
        assertEquals(null, MusicService.parseClockDurationSeconds("3:99"))
        assertEquals(null, MusicService.parseClockDurationSeconds(""))
    }

    @Test
    fun extractRendererDurationReadsLengthTextFixedAndFlexColumns() {
        val lengthItem = JSONObject(
            """{"lengthText":{"runs":[{"text":"4:05"}]}}"""
        )
        assertEquals(245, MusicService.extractRendererDurationSeconds(lengthItem))

        val fixedItem = JSONObject(
            """{"fixedColumns":[{"musicResponsiveListItemFixedColumnRenderer":{"text":{"simpleText":"2:58"}}}]}"""
        )
        assertEquals(178, MusicService.extractRendererDurationSeconds(fixedItem))

        val flexItem = JSONObject(
            """{"flexColumns":[{"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Song"}]}}},{"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Artist"},{"text":" • "},{"text":"3:21"}]}}}]}"""
        )
        assertEquals(201, MusicService.extractRendererDurationSeconds(flexItem))

        assertEquals(0, MusicService.extractRendererDurationSeconds(JSONObject("{}")))
    }

    @Test
    fun realArtistNamesSurviveSanitizerAndPlaceholdersBecomeUnknown() {
        // cleanArtistSubtitle is the shared single source used by SearchViewModel, buildMediaItem and Auto.
        assertEquals("Coldplay", TrackNormalizer.cleanArtistSubtitle("Coldplay"))
        assertEquals("Playboi Carti", TrackNormalizer.cleanArtistSubtitle("Song • Playboi Carti • 120M plays"))
        assertEquals("A. R. Rahman", TrackNormalizer.cleanArtistSubtitle("A. R. Rahman"))
        assertEquals("", TrackNormalizer.cleanArtistSubtitle("Unknown"))
        assertFalse(TrackNormalizer.cleanArtistSubtitle("Coldplay").equals("Unknown", ignoreCase = true))
        assertTrue(MusicService.isGenericReleaseSubtitleToken("Unknown"))
        assertTrue(MusicService.isGenericReleaseSubtitleToken("1.2M views"))
        assertFalse(MusicService.isGenericReleaseSubtitleToken("Coldplay"))
        assertEquals("Coldplay", MusicService.normalizeArtistReleaseUploader("Coldplay", "Some Playlist"))
    }
}
