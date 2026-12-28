package com.nocturne.music.core.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SectionSnapPlannerTest {

    private val config = SectionSnapConfig(
        minFlingVelocityPx = 1200f,
        tallSectionFraction = 0.85f,
        tallEdgeSnapZonePx = 132f,
        boundaryEpsilonPx = 0.5f,
    )

    private val viewport = 2400f

    private fun boundary(index: Int, start: Float, height: Float = 900f) =
        SectionSnapBoundary(index = index, start = start, height = height)

    private fun assertSnap(
        decision: SectionSnapDecision,
        expectedIndex: Int,
        expectedStart: Float,
    ) {
        assertTrue("Expected Snap but was $decision", decision is SectionSnapDecision.Snap)
        decision as SectionSnapDecision.Snap
        assertEquals(expectedIndex, decision.targetIndex)
        assertEquals(expectedStart, decision.targetStart, 0.01f)
    }

    @Test
    fun upwardFlingSettlesAtNextSectionStart() {
        val boundaries = listOf(
            boundary(0, 0f),
            boundary(1, 900f),
            boundary(2, 1800f),
        )
        // Gentle forward flick: natural landing 100px inside the current short section.
        val decision = SectionSnapPlanner.plan(
            boundaries = boundaries,
            velocity = 1500f,
            landingDistance = 100f,
            viewportHeightPx = viewport,
            config = config,
        )
        assertSnap(decision, expectedIndex = 1, expectedStart = 900f)
    }

    @Test
    fun downwardFlingSettlesAtPreviousSectionStart() {
        // Current position is the start of section 1 (absolute offset 900).
        val boundaries = listOf(
            boundary(0, -900f),
            boundary(1, 0f),
            boundary(2, 900f),
        )
        // Backward flick lands 200px into the previous section.
        val decision = SectionSnapPlanner.plan(
            boundaries = boundaries,
            velocity = -1500f,
            landingDistance = -200f,
            viewportHeightPx = viewport,
            config = config,
        )
        assertSnap(decision, expectedIndex = 0, expectedStart = -900f)
    }

    @Test
    fun downwardFlingFromInsideSectionSettlesAtItsStart() {
        // Current position is 100px inside section 1; boundaries relative to current pos.
        val boundaries = listOf(
            boundary(0, -1000f),
            boundary(1, -100f),
            boundary(2, 800f),
        )
        val decision = SectionSnapPlanner.plan(
            boundaries = boundaries,
            velocity = -2500f,
            landingDistance = -250f,
            viewportHeightPx = viewport,
            config = config,
        )
        assertSnap(decision, expectedIndex = 1, expectedStart = -100f)
    }

    @Test
    fun quickFlickSkipsMultipleSections() {
        val boundaries = listOf(
            boundary(0, 0f),
            boundary(1, 900f),
            boundary(2, 1800f),
            boundary(3, 2700f),
            boundary(4, 3600f),
        )
        // Strong forward flick naturally decays to 2650px: closest boundary is section 3.
        val decision = SectionSnapPlanner.plan(
            boundaries = boundaries,
            velocity = 5200f,
            landingDistance = 2650f,
            viewportHeightPx = viewport,
            config = config,
        )
        assertSnap(decision, expectedIndex = 3, expectedStart = 2700f)
    }

    @Test
    fun highVelocityFlingNeverSnapsBackwardToCurrentSection() {
        val boundaries = listOf(
            boundary(0, 0f),
            boundary(1, 900f),
        )
        // Landing 100px ahead is closer to the current boundary (0) than to the next (900),
        // but an upward swipe must settle at the beginning of the next section.
        val decision = SectionSnapPlanner.plan(
            boundaries = boundaries,
            velocity = 1500f,
            landingDistance = 100f,
            viewportHeightPx = viewport,
            config = config,
        )
        assertSnap(decision, expectedIndex = 1, expectedStart = 900f)
    }

    @Test
    fun highVelocityLandingJustPastBoundarySettlesOnThatBoundary() {
        val boundaries = listOf(
            boundary(0, 0f),
            boundary(1, 900f),
            boundary(2, 1800f),
            boundary(3, 2700f),
        )
        // Natural landing is 10px past the boundary at 900; it must not overshoot into the
        // following section just because the fling is fast.
        val decision = SectionSnapPlanner.plan(
            boundaries = boundaries,
            velocity = 5200f,
            landingDistance = 910f,
            viewportHeightPx = viewport,
            config = config,
        )
        assertSnap(decision, expectedIndex = 1, expectedStart = 900f)
    }

    @Test
    fun highVelocityLandingPastMidpointAdvancesToNextBoundary() {
        val boundaries = listOf(
            boundary(0, 0f),
            boundary(1, 900f),
            boundary(2, 1800f),
            boundary(3, 2700f),
        )
        val decision = SectionSnapPlanner.plan(
            boundaries = boundaries,
            velocity = 5200f,
            landingDistance = 1400f,
            viewportHeightPx = viewport,
            config = config,
        )
        assertSnap(decision, expectedIndex = 2, expectedStart = 1800f)
    }

    @Test
    fun lowVelocityReleaseSettlesAtClosestBoundary() {
        val boundaries = listOf(
            boundary(0, -900f),
            boundary(1, 0f),
            boundary(2, 900f),
        )
        val forward = SectionSnapPlanner.plan(
            boundaries = boundaries,
            velocity = 100f,
            landingDistance = 200f,
            viewportHeightPx = viewport,
            config = config,
        )
        assertSnap(forward, expectedIndex = 1, expectedStart = 0f)

        val closerToNext = SectionSnapPlanner.plan(
            boundaries = boundaries,
            velocity = 100f,
            landingDistance = 600f,
            viewportHeightPx = viewport,
            config = config,
        )
        assertSnap(closerToNext, expectedIndex = 2, expectedStart = 900f)
    }

    @Test
    fun lowVelocityTiePrefersDragDirection() {
        val boundaries = listOf(
            boundary(0, -900f),
            boundary(1, 0f),
            boundary(2, 900f),
        )
        // 450px is equidistant from 0 and 900.
        val forward = SectionSnapPlanner.plan(
            boundaries = boundaries,
            velocity = 200f,
            landingDistance = 450f,
            viewportHeightPx = viewport,
            config = config,
        )
        assertSnap(forward, expectedIndex = 2, expectedStart = 900f)

        val backward = SectionSnapPlanner.plan(
            boundaries = boundaries,
            velocity = -200f,
            landingDistance = 450f,
            viewportHeightPx = viewport,
            config = config,
        )
        assertSnap(backward, expectedIndex = 1, expectedStart = 0f)
    }

    @Test
    fun lowVelocityAtBoundarySnapsToCurrentBoundaryWithoutDrift() {
        val boundaries = listOf(
            boundary(0, -900f),
            boundary(1, 0f),
            boundary(2, 900f),
        )
        // A slow release at a boundary must stay on it instead of drifting a few pixels away.
        val decision = SectionSnapPlanner.plan(
            boundaries = boundaries,
            velocity = 80f,
            landingDistance = 3f,
            viewportHeightPx = viewport,
            config = config,
        )
        assertSnap(decision, expectedIndex = 1, expectedStart = 0f)
    }

    @Test
    fun tallSectionInteriorScrollsFreely() {
        val boundaries = listOf(
            boundary(0, 0f, height = 3000f),
            boundary(1, 3000f),
            boundary(2, 3900f),
        )
        // Natural landing is 1200px into a 3000px tall section, away from both edges.
        val decision = SectionSnapPlanner.plan(
            boundaries = boundaries,
            velocity = 3000f,
            landingDistance = 1200f,
            viewportHeightPx = viewport,
            config = config,
        )
        assertEquals(SectionSnapDecision.Free, decision)
    }

    @Test
    fun tallSectionLandingJustInsideStartSnapsWhenEnteringFromAbove() {
        // Current position is in the previous section; the tall section starts 200px ahead.
        val boundaries = listOf(
            boundary(0, 0f, height = 200f),
            boundary(1, 200f, height = 3000f),
            boundary(2, 3200f),
        )
        // Fling lands 60px inside the tall section: within the edge snap zone.
        val decision = SectionSnapPlanner.plan(
            boundaries = boundaries,
            velocity = 2500f,
            landingDistance = 260f,
            viewportHeightPx = viewport,
            config = config,
        )
        assertSnap(decision, expectedIndex = 1, expectedStart = 200f)
    }

    @Test
    fun tallSectionStartEdgeDoesNotPullBackWhenAlreadyInsideMovingForward() {
        // Current position is the tall section's start; landing 100px inside is within the edge
        // zone, but snapping back to the start would undo the forward swipe.
        val boundaries = listOf(
            boundary(0, 0f, height = 3000f),
            boundary(1, 3000f),
        )
        val decision = SectionSnapPlanner.plan(
            boundaries = boundaries,
            velocity = 2000f,
            landingDistance = 100f,
            viewportHeightPx = viewport,
            config = config,
        )
        assertEquals(SectionSnapDecision.Free, decision)
    }

    @Test
    fun tallSectionEndEdgeSnapsForwardToNextSection() {
        val boundaries = listOf(
            boundary(0, 0f, height = 3000f),
            boundary(1, 3000f),
            boundary(2, 3900f),
        )
        // Landing 80px before the tall section's end snaps to the next section's start.
        val decision = SectionSnapPlanner.plan(
            boundaries = boundaries,
            velocity = 2500f,
            landingDistance = 2920f,
            viewportHeightPx = viewport,
            config = config,
        )
        assertSnap(decision, expectedIndex = 1, expectedStart = 3000f)
    }

    @Test
    fun tallSectionEndEdgeSnapsBackToBoundaryWhenMovingBackward() {
        // Tall section A spans [-3100, -100] relative to the current position (which is inside
        // section B). Moving backward lands 50px inside A, right at the boundary with B.
        val boundaries = listOf(
            boundary(0, -3100f, height = 3000f),
            boundary(1, -100f, height = 900f),
            boundary(2, 800f),
        )
        val decision = SectionSnapPlanner.plan(
            boundaries = boundaries,
            velocity = -1500f,
            landingDistance = -150f,
            viewportHeightPx = viewport,
            config = config,
        )
        assertSnap(decision, expectedIndex = 1, expectedStart = -100f)
    }

    @Test
    fun tallSectionEndEdgeIsNotChosenAgainstFlingDirection() {
        // Current position is inside the tall section (well below its start); landing near its
        // end while actually moving forward is fine, but moving backward inside the tall section
        // near its bottom must not jump forward to the next section.
        val boundaries = listOf(
            boundary(0, -2000f, height = 2200f),
            boundary(1, 80f, height = 900f),
        )
        // Backward landing at -20 (100px from the tall section's end at +80, which lies below
        // the current position and therefore against the fling direction).
        val decision = SectionSnapPlanner.plan(
            boundaries = boundaries,
            velocity = -1500f,
            landingDistance = -20f,
            viewportHeightPx = viewport,
            config = config,
        )
        assertEquals(SectionSnapDecision.Free, decision)
    }

    @Test
    fun unknownLandingSectionOnlyCatchesNearbyBoundary() {
        val boundaries = listOf(
            boundary(1, 500f, height = 900f),
            boundary(2, 1400f, height = 900f),
        )
        val far = SectionSnapPlanner.plan(
            boundaries = boundaries,
            velocity = 1500f,
            landingDistance = 300f,
            viewportHeightPx = viewport,
            config = config,
        )
        assertEquals(SectionSnapDecision.Free, far)

        val near = SectionSnapPlanner.plan(
            boundaries = boundaries,
            velocity = 1500f,
            landingDistance = 430f,
            viewportHeightPx = viewport,
            config = config,
        )
        assertSnap(near, expectedIndex = 1, expectedStart = 500f)
    }

    @Test
    fun unknownLandingSectionIgnoresBoundaryBehindFlingDirection() {
        val boundaries = listOf(
            boundary(1, 500f, height = 900f),
            boundary(2, 1400f, height = 900f),
        )
        // Landing before the first known boundary while moving backward: the nearby boundary is
        // ahead of the fling direction, so it must not pull the list back down.
        val decision = SectionSnapPlanner.plan(
            boundaries = boundaries,
            velocity = -1500f,
            landingDistance = 430f,
            viewportHeightPx = viewport,
            config = config,
        )
        assertEquals(SectionSnapDecision.Free, decision)
    }

    @Test
    fun noDirectionalBoundaryLeavesListToNaturalDecay() {
        val boundaries = listOf(
            boundary(3, 0f, height = 900f),
        )
        val decision = SectionSnapPlanner.plan(
            boundaries = boundaries,
            velocity = 1800f,
            landingDistance = 200f,
            viewportHeightPx = viewport,
            config = config,
        )
        assertEquals(SectionSnapDecision.Free, decision)
    }

    @Test
    fun infiniteSectionHeightIsTreatedAsTall() {
        val boundaries = listOf(
            boundary(0, 0f, height = Float.POSITIVE_INFINITY),
        )
        val interior = SectionSnapPlanner.plan(
            boundaries = boundaries,
            velocity = 2000f,
            landingDistance = 900f,
            viewportHeightPx = viewport,
            config = config,
        )
        assertEquals(SectionSnapDecision.Free, interior)

        // Low-velocity release inside the unknown-height section away from its edge stays free.
        val lowVelocity = SectionSnapPlanner.plan(
            boundaries = boundaries,
            velocity = 100f,
            landingDistance = 300f,
            viewportHeightPx = viewport,
            config = config,
        )
        assertEquals(SectionSnapDecision.Free, lowVelocity)
    }

    @Test
    fun sectionHeightAtTallThresholdIsStillShort() {
        // threshold = 0.85 * 2000 = 1700
        val viewport = 2000f
        val atThreshold = listOf(
            boundary(0, 0f, height = 1700f),
            boundary(1, 1700f, height = 900f),
        )
        val shortDecision = SectionSnapPlanner.plan(
            boundaries = atThreshold,
            velocity = 1500f,
            landingDistance = 800f,
            viewportHeightPx = viewport,
            config = config,
        )
        assertSnap(shortDecision, expectedIndex = 1, expectedStart = 1700f)
    }

    // ---------------------------------------------------------------------------------------
    // nextAction: handoff policy between natural decay and the snap spring
    // ---------------------------------------------------------------------------------------

    private val viewportStart = -174f
    private val viewportEnd = 2226f
    private val omega = 20f

    private fun nextAction(
        boundaries: List<SectionSnapBoundary>,
        velocity: Float,
        remainingDecay: Float,
    ) = SectionSnapPlanner.nextAction(
        boundaries = boundaries,
        velocity = velocity,
        remainingDecay = remainingDecay,
        viewportStart = viewportStart,
        viewportEnd = viewportEnd,
        viewportHeightPx = viewport,
        config = config,
        omega = omega,
    )

    private fun assertSnapNow(
        action: FlingAction,
        expectedIndex: Int,
        expectedDistance: Float,
    ) {
        assertTrue("Expected SnapNow but was $action", action is FlingAction.SnapNow)
        action as FlingAction.SnapNow
        assertEquals(expectedIndex, action.targetIndex)
        assertEquals(expectedDistance, action.targetDistance, 0.01f)
    }

    @Test
    fun actionContinuesWhileLandingIsOutsideViewport() {
        val boundaries = listOf(boundary(0, 0f), boundary(1, 900f))
        val action = nextAction(boundaries, velocity = 3000f, remainingDecay = 3000f)
        assertEquals(FlingAction.Continue, action)
    }

    @Test
    fun actionSnapsImmediatelyWhenDecayCannotReachBoundary() {
        val boundaries = listOf(boundary(0, 0f), boundary(1, 900f), boundary(2, 1800f))
        // Landing 100px into the first section: target boundary is 900px away, gap 800px (large).
        val action = nextAction(boundaries, velocity = 1500f, remainingDecay = 100f)
        assertSnapNow(action, expectedIndex = 1, expectedDistance = 900f)
    }

    @Test
    fun actionLetsDecayFinishWhenItStopsCloseToBoundary() {
        val boundaries = listOf(boundary(0, 0f), boundary(1, 900f), boundary(2, 1800f))
        // Landing at 800px is within 20% of the 900px target: decay finishes naturally.
        val action = nextAction(boundaries, velocity = 4000f, remainingDecay = 800f)
        assertEquals(FlingAction.Continue, action)

        // At rest 100px before the boundary the residual is settled from zero velocity.
        val atRest = listOf(
            boundary(0, -800f),
            boundary(1, 100f),
            boundary(2, 1000f),
        )
        val restAction = nextAction(atRest, velocity = 0f, remainingDecay = 0f)
        assertSnapNow(restAction, expectedIndex = 1, expectedDistance = 100f)
    }

    @Test
    fun actionWaitsUntilDecayIsCloseEnoughToBrake() {
        // Decay passes the target boundary at 200px with 400px of natural decay still left.
        val boundaries = listOf(
            boundary(0, -700f),
            boundary(1, 200f),
            boundary(2, 1100f),
        )
        // 2000px/s -> brake distance 150px < 200px: keep decaying.
        val early = nextAction(boundaries, velocity = 2000f, remainingDecay = 400f)
        assertEquals(FlingAction.Continue, early)

        // 2788px/s -> brake distance ~209px >= 200px: hand off to the snap spring.
        val late = nextAction(boundaries, velocity = 2788f, remainingDecay = 300f)
        assertSnapNow(late, expectedIndex = 1, expectedDistance = 200f)
    }

    @Test
    fun actionSpringsBackWhenLowVelocityClosestBoundaryIsBehind() {
        val boundaries = listOf(
            boundary(0, -200f),
            boundary(1, 700f),
        )
        // Slow forward release landing at +50px: the closest boundary is 250px behind.
        val action = nextAction(boundaries, velocity = 100f, remainingDecay = 50f)
        assertSnapNow(action, expectedIndex = 0, expectedDistance = -200f)
    }

    @Test
    fun actionStopsAtRestWhenAlreadyOnBoundary() {
        val boundaries = listOf(
            boundary(0, -900f),
            boundary(1, 0f),
            boundary(2, 900f),
        )
        val action = nextAction(boundaries, velocity = 80f, remainingDecay = 3f)
        assertEquals(FlingAction.StopAtRest, action)
    }

    @Test
    fun actionAtRestLeavesTallSectionAlone() {
        // Tall section spans [-2000, 2000]; resting at 0 is 2000px from both edges.
        val boundaries = listOf(
            boundary(0, -2000f, height = 4000f),
            boundary(1, 2000f, height = 900f),
        )
        val action = nextAction(boundaries, velocity = 0f, remainingDecay = 0f)
        assertEquals(FlingAction.Continue, action)
    }

    @Test
    fun actionAtRestSnapsToNearbyBoundaryOfUnknownSection() {
        val boundaries = listOf(
            boundary(1, 50f, height = 900f),
        )
        val action = nextAction(boundaries, velocity = 0f, remainingDecay = 0f)
        assertSnapNow(action, expectedIndex = 1, expectedDistance = 50f)
    }

    @Test
    fun emptyBoundariesReturnFree() {
        val decision = SectionSnapPlanner.plan(
            boundaries = emptyList(),
            velocity = 1500f,
            landingDistance = 100f,
            viewportHeightPx = viewport,
            config = config,
        )
        assertEquals(SectionSnapDecision.Free, decision)
    }

    @Test
    fun highVelocityTallThresholdDifferenceChangesDecision() {
        // 1701px section is taller than 0.85 * 2000 -> tall, interior landing is free.
        val viewport = 2000f
        val boundaries = listOf(
            boundary(0, 0f, height = 1701f),
            boundary(1, 1701f, height = 900f),
        )
        val decision = SectionSnapPlanner.plan(
            boundaries = boundaries,
            velocity = 1500f,
            landingDistance = 800f,
            viewportHeightPx = viewport,
            config = config,
        )
        assertEquals(SectionSnapDecision.Free, decision)
    }
}
