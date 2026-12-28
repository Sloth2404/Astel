package com.nocturne.music.core.components.editorial

import org.junit.Assert.assertEquals
import org.junit.Test

class EditorialFormattingTest {

    @Test
    fun `duration formats minutes and hours`() {
        assertEquals("", formatEditorialDuration(0))
        assertEquals("", formatEditorialDuration(-5))
        assertEquals("0:07", formatEditorialDuration(7))
        assertEquals("3:59", formatEditorialDuration(239))
        assertEquals("1:02:03", formatEditorialDuration(3723))
    }

    @Test
    fun `artwork urls are trimmed and blank values become empty`() {
        assertEquals("", editorialArtworkUrl(null))
        assertEquals("", editorialArtworkUrl("   "))
        assertEquals("https://example.com/a.jpg", editorialArtworkUrl("  https://example.com/a.jpg  "))
    }
}
