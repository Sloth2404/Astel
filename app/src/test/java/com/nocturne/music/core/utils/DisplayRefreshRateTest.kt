package com.nocturne.music.core.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Refresh-rate selection used by MainActivity to let Compose animations run at the panel's real
 * refresh rate (120 Hz on a 120 Hz phone).
 */
class DisplayRefreshRateTest {

    private fun mode(id: Int, w: Int, h: Int, hz: Float) = DisplayModeSummary(id, w, h, hz)

    @Test
    fun picksHighestRefreshRateModeAtTheCurrentResolution() {
        val modes = listOf(
            mode(id = 1, w = 1080, h = 2400, hz = 60f),
            mode(id = 2, w = 1080, h = 2400, hz = 120f),
            mode(id = 3, w = 1080, h = 2400, hz = 90f),
        )
        val best = pickHighestRefreshRateMode(modes, currentWidth = 1080, currentHeight = 2400)
        assertEquals(2, best?.id)
        assertEquals(120f, best?.refreshRate ?: 0f, 0.001f)
    }

    @Test
    fun ignoresModesWithADifferentResolutionAndAcceptsSwappedBounds() {
        val modes = listOf(
            mode(id = 1, w = 1080, h = 2400, hz = 60f),
            mode(id = 2, w = 1440, h = 3200, hz = 144f),
            mode(id = 3, w = 2400, h = 1080, hz = 90f),
        )
        // The 144 Hz mode has another resolution and must never be selected.
        val best = pickHighestRefreshRateMode(modes, currentWidth = 1080, currentHeight = 2400)
        assertEquals(3, best?.id)
    }

    @Test
    fun returnsNullWhenNoModeMatchesTheCurrentResolutionOrInputIsEmpty() {
        val modes = listOf(mode(id = 1, w = 720, h = 1600, hz = 90f))
        assertNull(pickHighestRefreshRateMode(modes, currentWidth = 1080, currentHeight = 2400))
        assertNull(pickHighestRefreshRateMode(emptyList(), currentWidth = 1080, currentHeight = 1380))
    }

    @Test
    fun nonFiniteRefreshRatesDoNotWin() {
        val modes = listOf(
            mode(id = 1, w = 1080, h = 2400, hz = Float.NaN),
            mode(id = 2, w = 1080, h = 2400, hz = 60f),
        )
        assertEquals(2, pickHighestRefreshRateMode(modes, 1080, 2400)?.id)
    }
}
