package com.nocturne.music.features.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Now Playing uses the Apple Music-style five-button transport row: shuffle, previous,
 * play/pause, next and repeat, with the secondary shuffle/repeat controls rendered smaller at
 * the outer edges. The dedicated ±10 s buttons were removed in favour of double-tap seeking on
 * the album cover. These tests lock the responsive sizing shared by PlayerScreen and the morph
 * overlay.
 */
class PlayerControlMetricsTest {

    private fun metrics(w: Float, h: Float) = resolvePlayerControlMetrics(w, h)

    @Test
    fun regularPortraitPhoneUsesLargeControlsThatFitTheDeck() {
        val m = metrics(360f, 800f)
        assertEquals(2, m.tier)
        assertEquals(68f, m.playButtonSizeDp, 0.001f)
        assertEquals(56f, m.skipButtonSizeDp, 0.001f)
        // Only previous, play/pause and next remain: 56 + 68 + 56 = 180dp.
        assertEquals(180f, m.totalRowWidthDp, 0.001f)
        // Portrait deck width = screen width - 2 x 24dp horizontal padding.
        val available = 360f - 48f
        assertTrue(m.totalRowWidthDp <= available)
    }

    @Test
    fun compactPortraitPhoneUsesMediumControls() {
        val m = metrics(320f, 640f)
        assertEquals(1, m.tier)
        assertEquals(56f, m.playButtonSizeDp, 0.001f)
        assertEquals(46f, m.skipButtonSizeDp, 0.001f)
        assertEquals(148f, m.totalRowWidthDp, 0.001f)
        val available = 320f - 48f
        assertTrue(m.totalRowWidthDp <= available)
    }

    @Test
    fun landscapePaneSizingKeepsAllThreeControlsInsideTheRightPane() {
        // Landscape deck width = 55% of screen width - (12dp + 24dp) horizontal padding.
        val large = metrics(720f, 400f)
        assertEquals(2, large.tier)
        assertEquals(180f, large.totalRowWidthDp, 0.001f)
        assertTrue(large.totalRowWidthDp <= 720f * 0.55f - 36f)

        val medium = metrics(600f, 360f)
        assertEquals(1, medium.tier)
        assertEquals(148f, medium.totalRowWidthDp, 0.001f)
        assertTrue(medium.totalRowWidthDp <= 600f * 0.55f - 36f)

        val small = metrics(480f, 320f)
        assertEquals(0, small.tier)
        assertEquals(130f, small.totalRowWidthDp, 0.001f)
        assertTrue(small.totalRowWidthDp <= 480f * 0.55f - 36f + 0.01f)
    }

    @Test
    fun rowFitsAcrossCommonPhoneSizesWithBalancedSpacing() {
        val phones = listOf(
            320f to 568f,
            360f to 640f,
            360f to 800f,
            375f to 667f,
            390f to 844f,
            412f to 915f,
            430f to 932f,
            480f to 320f,
            592f to 360f,
            640f to 360f,
            720f to 400f,
            800f to 360f,
            915f to 412f,
        )
        for ((w, h) in phones) {
            val m = metrics(w, h)
            val available = if (w > h) w * 0.55f - 36f else w - 48f
            assertTrue(
                "Row ${m.totalRowWidthDp}dp does not fit ${available}dp at ${w}x$h",
                m.totalRowWidthDp <= available + 0.01f,
            )
            // Icons always sit inside their buttons and the play button stays the visual anchor.
            assertTrue(m.playIconSizeDp < m.playButtonSizeDp)
            assertTrue(m.skipIconSizeDp < m.skipButtonSizeDp)
            assertTrue(m.skipButtonSizeDp >= 40f)
            assertTrue(m.playButtonSizeDp > m.skipButtonSizeDp)
            // SpaceEvenly leaves equal breathing room on both sides and between the 3 controls.
            val equallyDistributedSlot = (available - m.totalRowWidthDp) / 4f
            assertTrue("Controls must not touch the deck edges at ${w}x$h", equallyDistributedSlot > 8f)
        }
    }

    @Test
    fun fiveControlAppleMusicTransportRowFitsEveryCommonPhoneSize() {
        val phones = listOf(
            320f to 568f,
            360f to 640f,
            360f to 800f,
            375f to 667f,
            390f to 844f,
            412f to 915f,
            430f to 932f,
            480f to 320f,
            592f to 360f,
            640f to 360f,
            720f to 400f,
            800f to 360f,
            915f to 412f,
        )
        for ((w, h) in phones) {
            val m = metrics(w, h)
            val available = if (w > h) w * 0.55f - 36f else w - 48f
            assertTrue(
                "Five-control row ${m.totalTransportRowWidthDp}dp does not fit ${available}dp at ${w}x$h",
                m.totalTransportRowWidthDp <= available + 0.01f,
            )
            // SpaceBetween leaves breathable gaps between the five controls.
            val gap = (available - m.totalTransportRowWidthDp) / 4f
            assertTrue("Transport controls touch at ${w}x$h (gap=${gap}dp)", gap > 4f)
            // Shuffle & repeat glyphs stay smaller than prev/next and the play anchor.
            assertTrue(m.secondaryIconSizeDp < m.skipIconSizeDp)
            assertTrue(m.secondaryButtonSizeDp >= 36f)
            assertTrue(m.secondaryButtonSizeDp < m.playButtonSizeDp)
        }
    }

    @Test
    fun tiersScaleMonotonicallyWithAvailableSpace() {
        val small = metrics(480f, 320f)
        val medium = metrics(600f, 360f)
        val large = metrics(720f, 400f)
        assertTrue(small.tier < medium.tier && medium.tier < large.tier)
        assertTrue(small.playButtonSizeDp < medium.playButtonSizeDp)
        assertTrue(medium.playButtonSizeDp < large.playButtonSizeDp)
        assertTrue(small.totalRowWidthDp < medium.totalRowWidthDp)
        assertTrue(medium.totalRowWidthDp < large.totalRowWidthDp)
    }
}
