package com.nocturne.music.features.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for the YouTube Music-style double-tap-to-seek gesture on the full-screen album
 * cover: left half rewinds 10 seconds, right half skips forward 10 seconds, clamped to the track.
 */
class ArtworkDoubleTapSeekTest {

    // ── Seek target math ─────────────────────────────────────────────────────

    @Test
    fun leftHalfRewindsTenSeconds() {
        assertEquals(20_000L, computeArtworkDoubleTapSeekTarget(30_000L, 180_000L, forward = false))
        assertEquals(0L, computeArtworkDoubleTapSeekTarget(10_000L, 180_000L, forward = false))
    }

    @Test
    fun leftHalfClampsAtTrackStart() {
        assertEquals(0L, computeArtworkDoubleTapSeekTarget(9_999L, 180_000L, forward = false))
        assertEquals(0L, computeArtworkDoubleTapSeekTarget(0L, 180_000L, forward = false))
        assertEquals(0L, computeArtworkDoubleTapSeekTarget(3_000L, 180_000L, forward = false))
    }

    @Test
    fun rightHalfSkipsForwardTenSeconds() {
        assertEquals(40_000L, computeArtworkDoubleTapSeekTarget(30_000L, 180_000L, forward = true))
        assertEquals(180_000L, computeArtworkDoubleTapSeekTarget(170_000L, 180_000L, forward = true))
    }

    @Test
    fun rightHalfClampsAtTrackDuration() {
        assertEquals(180_000L, computeArtworkDoubleTapSeekTarget(175_000L, 180_000L, forward = true))
        assertEquals(180_000L, computeArtworkDoubleTapSeekTarget(180_000L, 180_000L, forward = true))
    }

    @Test
    fun unknownDurationStillSkipsForwardButClampsAtZeroForRewind() {
        assertEquals(40_000L, computeArtworkDoubleTapSeekTarget(30_000L, 0L, forward = true))
        assertEquals(0L, computeArtworkDoubleTapSeekTarget(4_000L, 0L, forward = false))
        // A negative duration is treated the same as unknown.
        assertEquals(15_000L, computeArtworkDoubleTapSeekTarget(5_000L, -1L, forward = true))
    }

    @Test
    fun negativePositionIsTreatedAsTrackStart() {
        assertEquals(10_000L, computeArtworkDoubleTapSeekTarget(-5_000L, 180_000L, forward = true))
        assertEquals(0L, computeArtworkDoubleTapSeekTarget(-5_000L, 180_000L, forward = false))
    }

    @Test
    fun shortTrackNeverExceedsItsDuration() {
        assertEquals(8_000L, computeArtworkDoubleTapSeekTarget(5_000L, 8_000L, forward = true))
        assertEquals(0L, computeArtworkDoubleTapSeekTarget(5_000L, 8_000L, forward = false))
    }

    @Test
    fun defaultStepIsTenSeconds() {
        assertEquals(10_000L, ARTWORK_DOUBLE_TAP_SEEK_STEP_MS)
        assertEquals(
            10_000L,
            computeArtworkDoubleTapSeekTarget(0L, 60_000L, forward = true, stepMs = ARTWORK_DOUBLE_TAP_SEEK_STEP_MS)
        )
    }

    // ── Half detection ───────────────────────────────────────────────────────

    @Test
    fun leftHalfOfArtworkRewindsRightHalfForwards() {
        val width = 400f
        assertFalse(isArtworkDoubleTapForward(0f, width))
        assertFalse(isArtworkDoubleTapForward(199.9f, width))
        assertTrue(isArtworkDoubleTapForward(200f, width))
        assertTrue(isArtworkDoubleTapForward(399.9f, width))
        assertTrue(isArtworkDoubleTapForward(400f, width))
    }

    @Test
    fun zeroOrNegativeWidthFallsBackToRewind() {
        assertFalse(isArtworkDoubleTapForward(10f, 0f))
        assertFalse(isArtworkDoubleTapForward(10f, -5f))
    }

    // ── Gesture gating ───────────────────────────────────────────────────────

    @Test
    fun gestureEnabledOnVisibleAlbumCover() {
        assertTrue(
            isArtworkDoubleTapSeekEnabled(
                isCanvasMode = false,
                isLyricsOpen = false,
                artworkBoxAlpha = 1f,
                isKineticHeroMorphActive = false,
                isTimelineBackdropMorphActive = false,
            )
        )
    }

    @Test
    fun gestureDisabledInCanvasModeOrWhenLyricsOpenOrCoverHidden() {
        // Canvas mode keeps its plain single-tap controls toggle.
        assertFalse(
            isArtworkDoubleTapSeekEnabled(
                isCanvasMode = true,
                isLyricsOpen = false,
                artworkBoxAlpha = 1f,
                isKineticHeroMorphActive = false,
                isTimelineBackdropMorphActive = false,
            )
        )
        assertFalse(
            isArtworkDoubleTapSeekEnabled(
                isCanvasMode = false,
                isLyricsOpen = true,
                artworkBoxAlpha = 1f,
                isKineticHeroMorphActive = false,
                isTimelineBackdropMorphActive = false,
            )
        )
        assertFalse(
            isArtworkDoubleTapSeekEnabled(
                isCanvasMode = false,
                isLyricsOpen = false,
                artworkBoxAlpha = 0.5f,
                isKineticHeroMorphActive = false,
                isTimelineBackdropMorphActive = false,
            )
        )
        assertFalse(
            isArtworkDoubleTapSeekEnabled(
                isCanvasMode = false,
                isLyricsOpen = false,
                artworkBoxAlpha = 1f,
                isKineticHeroMorphActive = true,
                isTimelineBackdropMorphActive = false,
            )
        )
        assertFalse(
            isArtworkDoubleTapSeekEnabled(
                isCanvasMode = false,
                isLyricsOpen = false,
                artworkBoxAlpha = 1f,
                isKineticHeroMorphActive = false,
                isTimelineBackdropMorphActive = true,
            )
        )
    }
}
