package com.nocturne.music.features.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure gesture rules for the album-cover gesture surface: intentional horizontal swipes
 * (slow swipes and quick flicks, vertical movements ignored) and accumulating double-tap seeking
 * (10 s -> 20 s -> 30 s ... with clamping and session rules).
 */
class ArtworkGestureLogicTest {

    // ── Swipes ───────────────────────────────────────────────────────────────

    @Test
    fun leftSwipePlaysNextRightSwipePlaysPrevious() {
        // width 400px, density 1 => slow-swipe threshold = max(64, 56) = 64px
        assertEquals(
            ArtworkSwipeDirection.NEXT,
            resolveArtworkSwipe(
                totalDxPx = -120f, totalDyPx = 8f,
                velocityXPxPerSec = -500f, velocityYPxPerSec = 0f,
                artworkWidthPx = 400f, density = 1f,
            ),
        )
        assertEquals(
            ArtworkSwipeDirection.PREVIOUS,
            resolveArtworkSwipe(
                totalDxPx = 120f, totalDyPx = -8f,
                velocityXPxPerSec = 500f, velocityYPxPerSec = 0f,
                artworkWidthPx = 400f, density = 1f,
            ),
        )
    }

    @Test
    fun shortSlowDragDoesNotSkipTracks() {
        assertNull(swipe(totalDx = -40f))
        assertNull(swipe(totalDx = -63.9f))
        // Exactly at the minimum distance (16% of 400px = 64px) is already intentional.
        assertEquals(ArtworkSwipeDirection.NEXT, swipe(totalDx = -64f))
        assertEquals(ArtworkSwipeDirection.PREVIOUS, swipe(totalDx = 64f))
    }

    @Test
    fun quickFlickSkipsWithLessTravelButFallsBackToSlowThresholdWhenSlow() {
        // 30px travel with 900px/s horizontal velocity is a flick even below the 64px slow threshold.
        assertEquals(ArtworkSwipeDirection.NEXT, swipe(totalDx = -30f, velocityX = -900f))
        assertEquals(ArtworkSwipeDirection.PREVIOUS, swipe(totalDx = 30f, velocityX = 900f))
        // Same short distance without enough speed is ignored.
        assertNull(swipe(totalDx = -30f, velocityX = -500f))
        // Too little travel is ignored even for a very fast flick.
        assertNull(swipe(totalDx = -20f, velocityX = -3000f))
    }

    @Test
    fun verticalMovementsAreIgnored() {
        // 150px horizontal but 120px vertical: dx must dominate dy by 1.6x -> rejected.
        assertNull(swipe(totalDx = -150f, totalDy = 120f))
        assertNull(swipe(totalDx = 10f, totalDy = -200f))
        assertNull(swipe(totalDx = 0f, totalDy = 180f, velocityX = 0f, velocityY = 2000f))
        // Same horizontal distance with small vertical drift is accepted.
        assertEquals(ArtworkSwipeDirection.NEXT, swipe(totalDx = -150f, totalDy = 30f))
    }

    @Test
    fun diagonalsAndFastVerticalFlicksDoNotBecomeHorizontalSwipes() {
        // Predominantly horizontal velocity but vertical travel dominates distance.
        assertNull(swipe(totalDx = -100f, totalDy = -90f, velocityX = -1200f, velocityY = -100f))
        // Fast flick in x but an even faster vertical component with too little travel: rejected.
        assertNull(swipe(totalDx = -20f, totalDy = 0f, velocityX = -1200f, velocityY = -2200f))
        // A long horizontal drag stays a valid slow swipe even if the finger ends with vertical velocity.
        assertEquals(
            ArtworkSwipeDirection.NEXT,
            swipe(totalDx = -120f, totalDy = 0f, velocityX = -200f, velocityY = -2200f),
        )
        // Horizontal distance below slow threshold, horizontal velocity dominant + fast -> flick.
        assertEquals(
            ArtworkSwipeDirection.NEXT,
            swipe(totalDx = -40f, totalDy = 0f, velocityX = -1200f, velocityY = -300f),
        )
    }

    @Test
    fun densityScalesThresholdsAndInvalidInputsAreSafe() {
        // density 2.5 => slow threshold = max(64, 140) = 140px
        assertNull(swipe(totalDx = -130f, density = 2.5f))
        assertEquals(ArtworkSwipeDirection.NEXT, swipe(totalDx = -140f, density = 2.5f))
        // Invalid values never throw or fire.
        assertNull(swipe(totalDx = -200f, width = 0f))
        assertNull(swipe(totalDx = -200f, width = -10f))
        assertNull(swipe(totalDx = Float.NaN))
        assertNull(swipe(totalDx = -30f, velocityX = -400f, density = 0f))
        // Non-positive density falls back to 1x so thresholds stay finite and predictable.
        assertEquals(ArtworkSwipeDirection.NEXT, swipe(totalDx = -70f, density = -3f))
        // Non-finite velocity is treated as zero, so a long travel still counts as a slow swipe.
        assertEquals(ArtworkSwipeDirection.NEXT, swipe(totalDx = -100f, velocityX = Float.NaN))
        assertTrue(ArtworkGestureSpec.SWIPE_MIN_DISTANCE_FRACTION in 0.10f..0.25f)
        assertTrue(ArtworkGestureSpec.SWIPE_FLICK_VELOCITY_DP_PER_SEC in 500f..1200f)
    }

    private fun swipe(
        totalDx: Float,
        totalDy: Float = 0f,
        velocityX: Float = 0f,
        velocityY: Float = 0f,
        width: Float = 400f,
        density: Float = 1f,
    ): ArtworkSwipeDirection? = resolveArtworkSwipe(
        totalDxPx = totalDx,
        totalDyPx = totalDy,
        velocityXPxPerSec = velocityX,
        velocityYPxPerSec = velocityY,
        artworkWidthPx = width,
        density = density,
    )

    // ── Double-tap seek accumulation ─────────────────────────────────────────

    @Test
    fun firstDoubleTapSeeksExactlyTenSeconds() {
        val result = accumulateArtworkDoubleTapSeek(
            previous = null,
            direction = ArtworkSeekDirection.FORWARD,
            currentPositionMs = 30_000L,
            durationMs = 180_000L,
            nowMs = 1_000L,
        )
        assertEquals(40_000L, result.targetMs)
        assertEquals(1, result.accumulator.stepCount)
        assertEquals(ArtworkSeekDirection.FORWARD, result.accumulator.direction)
        assertEquals(40_000L, result.accumulator.lastTargetMs)
        assertEquals(1_000L, result.accumulator.lastTapTimeMs)
        assertEquals(10_000L, artworkSeekAccumulatedMs(result.accumulator.stepCount))
    }

    @Test
    fun repeatedDoubleTapsAccumulateEvenBeforePositionFlowCatchesUp() {
        var acc: ArtworkSeekAccumulator? = null
        // Position flow stays at 30s to model lag between rapid double-taps.
        val first = accumulateArtworkDoubleTapSeek(acc, ArtworkSeekDirection.FORWARD, 30_000L, 180_000L, nowMs = 1_000L)
        assertEquals(40_000L, first.targetMs)
        acc = first.accumulator

        val second = accumulateArtworkDoubleTapSeek(acc, ArtworkSeekDirection.FORWARD, 30_000L, 180_000L, nowMs = 1_350L)
        assertEquals(50_000L, second.targetMs)
        assertEquals(2, second.accumulator.stepCount)
        acc = second.accumulator

        val third = accumulateArtworkDoubleTapSeek(acc, ArtworkSeekDirection.FORWARD, 30_000L, 180_000L, nowMs = 1_700L)
        assertEquals(60_000L, third.targetMs)
        assertEquals(3, third.accumulator.stepCount)
        assertEquals(30_000L, artworkSeekAccumulatedMs(third.accumulator.stepCount))

        val fourth = accumulateArtworkDoubleTapSeek(third.accumulator, ArtworkSeekDirection.FORWARD, 30_000L, 180_000L, nowMs = 2_100L)
        assertEquals(70_000L, fourth.targetMs)
        assertEquals(4, fourth.accumulator.stepCount)
        assertEquals(40_000L, artworkSeekAccumulatedMs(fourth.accumulator.stepCount))
    }

    @Test
    fun rewindAccumulatesAndClampsAtTrackStart() {
        var acc: ArtworkSeekAccumulator? = null
        val r1 = accumulateArtworkDoubleTapSeek(acc, ArtworkSeekDirection.REWIND, 25_000L, 180_000L, nowMs = 100L)
        assertEquals(15_000L, r1.targetMs)
        acc = r1.accumulator
        val r2 = accumulateArtworkDoubleTapSeek(acc, ArtworkSeekDirection.REWIND, 25_000L, 180_000L, nowMs = 350L)
        assertEquals(5_000L, r2.targetMs)
        acc = r2.accumulator
        val r3 = accumulateArtworkDoubleTapSeek(acc, ArtworkSeekDirection.REWIND, 25_000L, 180_000L, nowMs = 600L)
        assertEquals(0L, r3.targetMs)
        assertEquals(3, r3.accumulator.stepCount)
        val r4 = accumulateArtworkDoubleTapSeek(r3.accumulator, ArtworkSeekDirection.REWIND, 25_000L, 180_000L, nowMs = 850L)
        assertEquals(0L, r4.targetMs)
        assertEquals(4, r4.accumulator.stepCount)
        assertEquals(40_000L, artworkSeekAccumulatedMs(r4.accumulator.stepCount))
    }

    @Test
    fun forwardAccumulationClampsAtTrackDuration() {
        val r1 = accumulateArtworkDoubleTapSeek(null, ArtworkSeekDirection.FORWARD, 170_000L, 180_000L, nowMs = 100L)
        assertEquals(180_000L, r1.targetMs)
        val r2 = accumulateArtworkDoubleTapSeek(r1.accumulator, ArtworkSeekDirection.FORWARD, 170_000L, 180_000L, nowMs = 300L)
        assertEquals(180_000L, r2.targetMs)
        assertEquals(2, r2.accumulator.stepCount)
        // Unknown duration keeps accumulating forward without an upper clamp.
        val unknown = accumulateArtworkDoubleTapSeek(null, ArtworkSeekDirection.FORWARD, 9_000_000L, 0L, nowMs = 10L)
        assertEquals(9_010_000L, unknown.targetMs)
    }

    @Test
    fun changingDirectionStartsANewAccumulationSession() {
        val forward = accumulateArtworkDoubleTapSeek(null, ArtworkSeekDirection.FORWARD, 30_000L, 180_000L, nowMs = 1_000L)
        assertEquals(40_000L, forward.targetMs)
        // Playback position now reflects the forward seek (40s); a rewind should go back 10s from
        // the current position and count as the first step of a rewind session.
        val rewind = accumulateArtworkDoubleTapSeek(
            previous = forward.accumulator,
            direction = ArtworkSeekDirection.REWIND,
            currentPositionMs = 40_000L,
            durationMs = 180_000L,
            nowMs = 1_200L,
        )
        assertEquals(30_000L, rewind.targetMs)
        assertEquals(1, rewind.accumulator.stepCount)
        assertEquals(10_000L, artworkSeekAccumulatedMs(rewind.accumulator.stepCount))
    }

    @Test
    fun accumulationWindowIsBoundedAndBoundaryIsInclusive() {
        val first = accumulateArtworkDoubleTapSeek(
            null, ArtworkSeekDirection.FORWARD, 30_000L, 180_000L, nowMs = 1_000L,
            windowMs = ArtworkGestureSpec.SEEK_ACCUMULATE_WINDOW_MS,
        )
        // Exactly at the window boundary still accumulates.
        val atBoundary = accumulateArtworkDoubleTapSeek(
            first.accumulator, ArtworkSeekDirection.FORWARD, 45_000L, 180_000L,
            nowMs = 1_000L + ArtworkGestureSpec.SEEK_ACCUMULATE_WINDOW_MS,
        )
        assertEquals(50_000L, atBoundary.targetMs)
        assertEquals(2, atBoundary.accumulator.stepCount)

        // One millisecond past the window starts a fresh session from the actual position.
        val pastWindow = accumulateArtworkDoubleTapSeek(
            first.accumulator, ArtworkSeekDirection.FORWARD, 45_000L, 180_000L,
            nowMs = 1_000L + ArtworkGestureSpec.SEEK_ACCUMULATE_WINDOW_MS + 1L,
        )
        assertEquals(55_000L, pastWindow.targetMs)
        assertEquals(1, pastWindow.accumulator.stepCount)

        // A non-monotonic timestamp is treated as a fresh session too.
        val backwardsClock = accumulateArtworkDoubleTapSeek(
            first.accumulator, ArtworkSeekDirection.FORWARD, 45_000L, 180_000L, nowMs = 500L,
        )
        assertEquals(55_000L, backwardsClock.targetMs)
        assertEquals(1, backwardsClock.accumulator.stepCount)
    }

    @Test
    fun seekDimensionsAndFeedbackConstantsRemainYouTubeMusicStyle() {
        assertEquals(10_000L, ArtworkGestureSpec.SEEK_STEP_MS)
        assertEquals(0L, artworkSeekAccumulatedMs(0))
        assertEquals(10_000L, artworkSeekAccumulatedMs(1))
        assertEquals(30_000L, artworkSeekAccumulatedMs(3))
        assertEquals(0L, artworkSeekAccumulatedMs(-2))
        assertTrue(ArtworkGestureSpec.SEEK_FEEDBACK_VISIBLE_MS in 800L..2_000L)
        assertTrue(ArtworkGestureSpec.SEEK_FEEDBACK_FADE_OUT_MS <= ArtworkGestureSpec.SEEK_FEEDBACK_VISIBLE_MS)
        assertTrue(ArtworkGestureSpec.SEEK_FEEDBACK_FADE_IN_MS <= ArtworkGestureSpec.SEEK_FEEDBACK_FADE_OUT_MS)
    }
}
