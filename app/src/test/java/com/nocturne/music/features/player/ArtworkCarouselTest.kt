package com.nocturne.music.features.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtworkCarouselTest {

    private val items = listOf(
        ArtworkCarouselSlot("https://art/a.jpg", "A"),
        ArtworkCarouselSlot("https://art/b.jpg", "B"),
        ArtworkCarouselSlot("https://art/c.jpg", "C"),
    )

    @Test
    fun middleTrackPreviewsAdjacentQueueCovers() {
        val neighbors = resolveArtworkCarouselNeighbors(items, currentIndex = 1, repeatAll = false)
        assertEquals(items[0], neighbors.previous)
        assertEquals(items[2], neighbors.next)
    }

    @Test
    fun queueEdgesDoNotWrapWithoutRepeatAll() {
        val start = resolveArtworkCarouselNeighbors(items, currentIndex = 0, repeatAll = false)
        assertNull(start.previous)
        assertEquals(items[1], start.next)

        val end = resolveArtworkCarouselNeighbors(items, currentIndex = 2, repeatAll = false)
        assertEquals(items[1], end.previous)
        assertNull(end.next)
    }

    @Test
    fun repeatAllWrapsBothEdges() {
        val start = resolveArtworkCarouselNeighbors(items, currentIndex = 0, repeatAll = true)
        assertEquals(items[2], start.previous)
        assertEquals(items[1], start.next)

        val end = resolveArtworkCarouselNeighbors(items, currentIndex = 2, repeatAll = true)
        assertEquals(items[1], end.previous)
        assertEquals(items[0], end.next)
    }

    @Test
    fun singleItemOrInvalidIndexNeverPreviewsItself() {
        val single = listOf(items[0])
        for (repeatAll in listOf(false, true)) {
            val neighbors = resolveArtworkCarouselNeighbors(single, currentIndex = 0, repeatAll = repeatAll)
            assertNull(neighbors.previous)
            assertNull(neighbors.next)
        }
        assertNull(resolveArtworkCarouselNeighbors(emptyList(), 0, true).next)
        assertNull(resolveArtworkCarouselNeighbors(items, -1, true).next)
        assertNull(resolveArtworkCarouselNeighbors(items, 3, true).next)
    }

    @Test
    fun dragOffsetTracksFingerOneToOneAndClampsAtPageStep() {
        val step = 360f
        assertEquals(-120f, clampArtworkCarouselOffsetPx(-120f, step, hasPrevious = true, hasNext = true), 0.001f)
        assertEquals(120f, clampArtworkCarouselOffsetPx(120f, step, hasPrevious = true, hasNext = true), 0.001f)
        assertEquals(-360f, clampArtworkCarouselOffsetPx(-900f, step, hasPrevious = true, hasNext = true), 0.001f)
        assertEquals(360f, clampArtworkCarouselOffsetPx(900f, step, hasPrevious = true, hasNext = true), 0.001f)
    }

    @Test
    fun dragIsBlockedTowardMissingNeighborsAndDegenerateInputsAreSafe() {
        assertEquals(0f, clampArtworkCarouselOffsetPx(-120f, 360f, hasPrevious = true, hasNext = false), 0.001f)
        assertEquals(0f, clampArtworkCarouselOffsetPx(120f, 360f, hasPrevious = false, hasNext = true), 0.001f)
        assertEquals(0f, clampArtworkCarouselOffsetPx(120f, 0f, hasPrevious = true, hasNext = true), 0.001f)
        assertEquals(0f, clampArtworkCarouselOffsetPx(Float.NaN, 360f, hasPrevious = true, hasNext = true), 0.001f)
        assertEquals(0f, clampArtworkCarouselOffsetPx(Float.POSITIVE_INFINITY, 360f, hasPrevious = true, hasNext = true), 0.001f)
    }

    @Test
    fun carouselSpecUsesVisibleGapAndSmoothCommitTiming() {
        // YouTube Music spacing: exact 40 dp (68 px measured on a 705 px / 411 dp screen).
        assertEquals(40f, ArtworkCarouselSpec.GAP_DP, 0.001f)
        assertTrue(ArtworkCarouselSpec.COMMIT_DURATION_MS in 250..350)
        assertTrue(ArtworkCarouselSpec.CANCEL_DURATION_MS in 180..300)
        assertTrue(ArtworkCarouselSpec.PREVIEW_TARGET_PX >= 512)
        assertTrue(ArtworkCarouselSpec.EXIT_FADE_DP in 12f..48f)
        assertTrue(ArtworkCarouselSpec.COMMIT_HANDOFF_TIMEOUT_MS in 300L..1200L)
    }

    @Test
    fun outgoingLiveCoverStaysFullyVisibleUntilTheVeryEndOfTheSwipe() {
        val step = 360f
        val fade = 24f
        // The live (animated) cover stays opaque through the preview portion of the drag.
        assertEquals(1f, currentArtworkExitAlpha(0f, step, fade), 0.001f)
        assertEquals(1f, currentArtworkExitAlpha(-120f, step, fade), 0.001f)
        assertEquals(1f, currentArtworkExitAlpha(200f, step, fade), 0.001f)
        assertEquals(1f, currentArtworkExitAlpha(-(step - fade), step, fade), 0.001f)
        // It only fades over the final sliver so the neighbour preview can take the centre.
        assertEquals(0.5f, currentArtworkExitAlpha(-(step - fade / 2f), step, fade), 0.001f)
        assertEquals(0f, currentArtworkExitAlpha(-step, step, fade), 0.001f)
        assertEquals(0f, currentArtworkExitAlpha(step, step, fade), 0.001f)
        // Over-drag is clamped to the page step.
        assertEquals(0f, currentArtworkExitAlpha(-900f, step, fade), 0.001f)
        assertEquals(0f, currentArtworkExitAlpha(900f, step, fade), 0.001f)
    }

    @Test
    fun outgoingLiveCoverFadeHandlesMissingFadeAndDegenerateInputs() {
        val step = 360f
        assertEquals(1f, currentArtworkExitAlpha(120f, step, 0f), 0.001f)
        assertEquals(0f, currentArtworkExitAlpha(step, step, 0f), 0.001f)
        assertEquals(1f, currentArtworkExitAlpha(120f, 0f, 24f), 0.001f)
        assertEquals(1f, currentArtworkExitAlpha(Float.NaN, step, 24f), 0.001f)
        assertEquals(1f, currentArtworkExitAlpha(-120f, step, -5f), 0.001f)
    }

    @Test
    fun commitHandoffMatchesNeighbourByTrackIdBeforeArtworkOrTitle() {
        val next = ArtworkCarouselSlot(
            artworkUri = "https://art/shared-album.jpg",
            title = "Parabola",
            trackId = "track-2",
        )
        // Same album cover for every track: the stable track id distinguishes the incoming track.
        assertTrue(artworkCarouselSlotMatches(next, trackId = "track-2", artworkUri = "https://art/shared-album.jpg", title = "Parabola"))
        assertTrue(!artworkCarouselSlotMatches(next, trackId = "track-1", artworkUri = "https://art/shared-album.jpg", title = "Parabola"))
        // Until the new metadata lands the live card still reports the outgoing track.
        assertTrue(!artworkCarouselSlotMatches(next, trackId = "track-1", artworkUri = "https://art/a.jpg", title = "The Grudge"))
    }

    @Test
    fun commitHandoffFallsBackToArtworkAndTitleWhenIdsAreUnavailable() {
        val next = ArtworkCarouselSlot("https://art/b.jpg", "B")
        assertTrue(artworkCarouselSlotMatches(next, trackId = "anything", artworkUri = "https://art/b.jpg", title = "B"))
        assertTrue(!artworkCarouselSlotMatches(next, trackId = "anything", artworkUri = "https://art/a.jpg", title = "A"))
        val withId = ArtworkCarouselSlot("https://art/b.jpg", "B", trackId = "track-b")
        assertTrue(artworkCarouselSlotMatches(withId, trackId = null, artworkUri = "https://art/b.jpg", title = "B"))
        assertTrue(!artworkCarouselSlotMatches(withId, trackId = "", artworkUri = "https://art/a.jpg", title = "A"))
        // The playback resolver may rewrite the artwork URI to a local/downloaded variant while
        // the title still describes the incoming track.
        assertTrue(artworkCarouselSlotMatches(next, trackId = null, artworkUri = "content://local/b.jpg", title = "B"))
        assertTrue(!artworkCarouselSlotMatches(next, trackId = null, artworkUri = "https://art/b.jpg", title = "A"))
    }

    @Test
    fun committedHandoffReleasesFrozenCoverWhenRealNextTrackDiffersFromCapturedPreview() {
        val capturedNext = ArtworkCarouselSlot("https://art/next-preview.jpg", "Captured Next", "track-2")
        // Normal: live track still outgoing -> must wait for the new track.
        assertTrue(
            !artworkCarouselHandoffReady(
                slot = capturedNext,
                trackId = "track-1",
                artworkUri = "https://art/a.jpg",
                title = "Current",
                outgoingTrackId = "track-1",
            )
        )
        // Captured preview landed -> ready.
        assertTrue(
            artworkCarouselHandoffReady(
                slot = capturedNext,
                trackId = "track-2",
                artworkUri = capturedNext.artworkUri,
                title = capturedNext.title,
                outgoingTrackId = "track-1",
            )
        )
        // Queue/radio changed: the live track is a different real track from the captured
        // preview. Release the frozen outgoing cover immediately instead of showing stale art.
        assertTrue(
            artworkCarouselHandoffReady(
                slot = capturedNext,
                trackId = "track-3",
                artworkUri = "https://art/other.jpg",
                title = "Other",
                outgoingTrackId = "track-1",
            )
        )
    }

    @Test
    fun previewSlotsSitSymmetricallyWithExactGapOnBothSides() {
        val paddingStart = 49f
        val cardWidth = 621f
        val gap = 70f
        val previousLeft = artworkCarouselPreviewLeftPx(paddingStart, cardWidth, gap, direction = -1)
        val nextLeft = artworkCarouselPreviewLeftPx(paddingStart, cardWidth, gap, direction = 1)
        // Previous card sits on the left, its right edge exactly `gap` before the live cover.
        assertEquals(paddingStart - cardWidth - gap, previousLeft, 0.001f)
        assertEquals(paddingStart - gap, previousLeft + cardWidth, 0.001f)
        // Next card sits on the right, its left edge exactly `gap` after the live cover.
        assertEquals(paddingStart + cardWidth + gap, nextLeft, 0.001f)
        // Both gutters are identical (previously the layer was shifted by one paddingStart, making
        // the gaps gap - paddingStart and gap + paddingStart).
        val previousGap = paddingStart - (previousLeft + cardWidth)
        val nextGap = nextLeft - (paddingStart + cardWidth)
        assertEquals(gap, previousGap, 0.001f)
        assertEquals(gap, nextGap, 0.001f)
        assertEquals(previousGap, nextGap, 0.001f)
        // Degenerate inputs are safe.
        assertEquals(0f, artworkCarouselPreviewLeftPx(0f, -10f, -5f, direction = -1), 0.001f)
    }

    @Test
    fun releaseAnchoredSlideStartsWithElapsedTimeInsteadOfAFrozenFrame() {
        val start = 1_000_000_000L
        val durationMs = 300
        // Before release / at the release timestamp: nothing has moved yet.
        assertEquals(0f, carouselSlideProgress(start, start, durationMs), 0.0001f)
        assertEquals(0f, carouselSlideProgress(start, start - 5_000_000L, durationMs), 0.0001f)
        // The first VSYNC after release (8.33 ms at 120 Hz) already advances the slide.
        val first120HzFrame = start + 8_333_333L
        assertEquals(0.02778f, carouselSlideProgress(start, first120HzFrame, durationMs), 0.0005f)
        // Halfway / finished / beyond clamp cleanly.
        assertEquals(0.5f, carouselSlideProgress(start, start + 150_000_000L, durationMs), 0.0001f)
        assertEquals(1f, carouselSlideProgress(start, start + 300_000_000L, durationMs), 0.0001f)
        assertEquals(1f, carouselSlideProgress(start, start + 900_000_000L, durationMs), 0.0001f)
        assertEquals(1f, carouselSlideProgress(start, start, 0), 0.0001f)
    }

    @Test
    fun commitSlideMatchesReleaseVelocityDeceleratesAndNeverOvershoots() {
        // Next swipe: start at -200 px, target -1000 px (delta -800), finger fling -3000 px/s.
        val from = -200f
        val target = -1000f
        val fling = -3000f
        val delta = target - from
        assertEquals(from, carouselCommitOffsetPx(from, target, fling, 0f), 0.001f)
        assertEquals(target, carouselCommitOffsetPx(from, target, fling, 1f), 0.001f)
        // Early motion speed matches the finger's release velocity:
        // k = fling * 0.3 / delta = 1.125; at u = 0.01 the eased progress is
        // 3u^2 - 2u^3 + k*(u^3 - 2u^2 + u) = 0.000298 + 1.125 * 0.009802 = 0.011325.
        val early = carouselCommitOffsetPx(from, target, fling, 0.01f)
        val earlySpeed = (early - from) / (0.01f * 0.3f)
        assertEquals(fling, earlySpeed, 120f)

        // Monotonic, bounded, zero velocity at landing for a range of release velocities.
        for (v in listOf(-50_000f, -6000f, -3000f, -500f, 0f, 500f, 6000f, Float.NaN)) {
            var prev = from
            for (i in 0..100) {
                val u = i / 100f
                val p = carouselCommitOffsetPx(from, target, v, u)
                assertTrue("offset $p must not pass the target for v=$v u=$u", p >= target - 0.002f)
                assertTrue("offset $p must not move backwards for v=$v u=$u", p <= prev + 0.002f)
                prev = p
            }
            assertEquals(target, carouselCommitOffsetPx(from, target, v, 1f), 0.001f)
        }
        // Zero release velocity degrades to a gentle smooth ease-in-out (half way at u = 0.5).
        assertEquals(-600f, carouselCommitOffsetPx(from, target, 0f, 0.5f), 0.01f)
        // Huge fling velocity is clamped to the fastest monotonic deceleration (k = 2 -> 2u - u^2).
        assertEquals(-200f + delta * 0.75f, carouselCommitOffsetPx(from, target, -1_000_000f, 0.5f), 0.01f)
        // Degenerate input never produces NaN.
        assertEquals(0f, carouselCommitOffsetPx(0f, 0f, -3000f, 0.4f), 0.001f)
    }

    @Test
    fun previousButtonAnimationFollowsRestartPolicy() {
        // Under 3 seconds (or rapid previous after a restart) the button moves to the previous
        // queue entry, so it shares the rightward cover slide.
        org.junit.Assert.assertTrue(shouldAnimatePreviousButtonSkip(0L, false))
        org.junit.Assert.assertTrue(shouldAnimatePreviousButtonSkip(3_000L, false))
        // Past 3 seconds Previous only restarts the current track: no incoming artwork to slide in.
        org.junit.Assert.assertFalse(shouldAnimatePreviousButtonSkip(3_001L, false))
        org.junit.Assert.assertFalse(shouldAnimatePreviousButtonSkip(60_000L, false))
        // During an audio crossfade the button skip takes the crossfade path.
        org.junit.Assert.assertFalse(shouldAnimatePreviousButtonSkip(1_000L, true))
    }
}
