package com.nocturne.music.core.data

import com.nocturne.music.core.music.SearchResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryOriginTest {

    @Test
    fun `manual play upgrades an auto-only entry and stays manual afterwards`() {
        assertEquals(HISTORY_SOURCE_MANUAL, resolveHistoryOrigin(HISTORY_SOURCE_AUTO, HISTORY_SOURCE_MANUAL))
        assertEquals(HISTORY_SOURCE_MANUAL, resolveHistoryOrigin(null, HISTORY_SOURCE_MANUAL))
        assertEquals("manual", resolveHistoryOrigin("auto", "manual"))
    }

    @Test
    fun `automatic continuation never downgrades an existing manual entry`() {
        assertEquals(HISTORY_SOURCE_MANUAL, resolveHistoryOrigin(HISTORY_SOURCE_MANUAL, HISTORY_SOURCE_AUTO))
        // Legacy manual contexts remain manual when the song later auto-plays.
        assertEquals("search", resolveHistoryOrigin("search", HISTORY_SOURCE_AUTO))
        assertEquals("home", resolveHistoryOrigin("home", HISTORY_SOURCE_AUTO))
    }

    @Test
    fun `auto-only entries stay auto`() {
        assertEquals(HISTORY_SOURCE_AUTO, resolveHistoryOrigin(null, HISTORY_SOURCE_AUTO))
        assertEquals(HISTORY_SOURCE_AUTO, resolveHistoryOrigin(HISTORY_SOURCE_AUTO, HISTORY_SOURCE_AUTO))
    }

    @Test
    fun `only non-auto history items count as manual plays`() {
        fun item(source: String) = HistoryItem(
            result = SearchResult(videoId = "v1", title = "Song", uploader = "Artist", thumbnailUrl = ""),
            timestamp = "",
            timestampMs = 1L,
            source = source,
        )
        assertTrue(item(HISTORY_SOURCE_MANUAL).isManualPlay)
        assertTrue(item("search").isManualPlay)
        assertTrue(item("home").isManualPlay)
        assertFalse(item(HISTORY_SOURCE_AUTO).isManualPlay)
    }
}
