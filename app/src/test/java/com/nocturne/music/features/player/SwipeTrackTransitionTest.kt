package com.nocturne.music.features.player

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Apple Music-style swipe transition state machine:
 *  - swipe commits mark metadata for a subtle fade/glide first, while transport buttons keep the
 *    horizontal slide marker;
 *  - swipe artwork is a stationary crossfade (no translation helpers remain) that starts after a
 *    short metadata lead-in and retains the previous cover until the next bitmap is ready;
 *  - rapid consecutive swipes re-arm retention for the new target and never leak retention onto an
 *    unrelated later track.
 */
class SwipeTrackTransitionTest {

    private fun markSwipe(
        state: SwipeTrackTransitionState,
        direction: Int,
        nowMs: Long,
        outgoingKey: String = "track-a",
    ) {
        state.prepare(
            direction = direction,
            outgoingArtworkUri = "https://example.com/$outgoingKey.jpg",
            outgoingTitle = "Outgoing",
            outgoingArtist = "Artist",
            outgoingTrackKey = outgoingKey,
        )
        state.markSwipeCrossfade(direction, nowMs)
    }

    @Test
    fun transitionStateTracksDirectionSnapshotsAndProgress() = runBlocking {
        val state = SwipeTrackTransitionState()
        assertFalse(state.active)
        assertEquals(1f, state.progress.value, 0.001f)

        state.begin(
            direction = 1,
            outgoingArtworkUri = "https://example.com/current.jpg",
            outgoingTitle = "Rhinestone Eyes",
            outgoingArtist = "Gorillaz",
            outgoingTrackKey = "track-1",
        )
        assertTrue(state.active)
        assertEquals(1, state.direction)
        assertEquals("https://example.com/current.jpg", state.outgoingArtworkUri)
        assertEquals("Rhinestone Eyes", state.outgoingTitle)
        assertEquals("Gorillaz", state.outgoingArtist)
        assertEquals("track-1", state.outgoingTrackKey)
        assertEquals(0f, state.progress.value, 0.001f)

        state.progress.snapTo(0.5f)
        assertEquals(0.5f, state.progress.value, 0.001f)
        state.finish()
        assertFalse(state.active)

        // A second swipe in the other direction restarts from 0 and overrides the snapshots.
        state.begin(-1, "https://example.com/prev.jpg", "Previous Song", "Artist", "track-0")
        assertTrue(state.active)
        assertEquals(-1, state.direction)
        assertEquals("https://example.com/prev.jpg", state.outgoingArtworkUri)
        assertEquals(0f, state.progress.value, 0.001f)
        state.finish()
    }

    @Test
    fun prepareSnapshotsOutgoingTrackWithoutSuspendingSoSkipCanStartOnTransitionStart() {
        val state = SwipeTrackTransitionState()
        state.markMetaSwipe(1, 10_000L)
        state.prepare(1, "https://example.com/current.jpg", "Current", "Artist", "track-1")
        assertTrue(state.active)
        assertEquals(1, state.direction)
        assertEquals("https://example.com/current.jpg", state.outgoingArtworkUri)
        assertEquals("Current", state.outgoingTitle)
        assertEquals("Artist", state.outgoingArtist)
        assertEquals("track-1", state.outgoingTrackKey)
        assertEquals(
            SwipeMetaTransition(SwipeMetaMotion.SLIDE, 1),
            state.metaTransitionIfRecent(10_000L),
        )
        state.finish()
        assertFalse(state.active)
    }

    @Test
    fun swipeCommitMarksFadeMetadataMotionAndButtonMarksSlideMotion() {
        val state = SwipeTrackTransitionState()
        assertEquals(SwipeMetaTransition.None, state.metaTransitionIfRecent(1_000L))

        markSwipe(state, direction = 1, nowMs = 1_000L)
        assertEquals(
            SwipeMetaTransition(SwipeMetaMotion.FADE, 1),
            state.metaTransitionIfRecent(1_000L),
        )
        assertEquals(
            SwipeMetaTransition(SwipeMetaMotion.FADE, 1),
            state.metaTransitionIfRecent(1_450L),
        )
        assertEquals(
            SwipeMetaTransition(SwipeMetaMotion.FADE, 1),
            state.metaTransitionIfRecent(1_000L + SwipeTrackTransitionState.META_SWIPE_WINDOW_MS),
        )
        // Expired: normal vertical metadata transition resumes.
        assertEquals(
            SwipeMetaTransition.None,
            state.metaTransitionIfRecent(1_001L + SwipeTrackTransitionState.META_SWIPE_WINDOW_MS),
        )
        // Clock moving backwards is treated as expired rather than negative animation time.
        assertEquals(SwipeMetaTransition.None, state.metaTransitionIfRecent(999L))

        // Previous-direction swipe fade.
        markSwipe(state, direction = -1, nowMs = 5_000L)
        assertEquals(
            SwipeMetaTransition(SwipeMetaMotion.FADE, -1),
            state.metaTransitionIfRecent(5_100L),
        )
        assertEquals(SwipeMetaTransition.None, state.metaTransitionIfRecent(4_900L))

        // Transport-button path keeps the horizontal slide marker instead of the swipe fade.
        state.markMetaSwipe(-1, 8_000L)
        assertEquals(
            SwipeMetaTransition(SwipeMetaMotion.SLIDE, -1),
            state.metaTransitionIfRecent(8_100L),
        )
        state.markMetaSwipe(1, 9_000L)
        assertEquals(
            SwipeMetaTransition(SwipeMetaMotion.SLIDE, 1),
            state.metaTransitionIfRecent(9_100L),
        )
        assertEquals(
            SwipeMetaTransition.None,
            state.metaTransitionIfRecent(9_001L + SwipeTrackTransitionState.META_SWIPE_WINDOW_MS),
        )
    }

    @Test
    fun metadataLeadsArtworkAndTransitionsStayWithinPremiumTimingWindows() {
        // Transport-button slide behavior is unchanged at 300 ms.
        assertEquals(300, SwipeTrackTransitionState.SLIDE_DURATION_MS)
        assertEquals(
            SwipeTrackTransitionState.SLIDE_DURATION_MS,
            SwipeTrackTransitionState.DURATION_MS,
        )

        // Swipe metadata starts immediately and finishes before the artwork crossfade settles.
        assertTrue(SwipeTrackTransitionState.META_FADE_OUT_MS > 0)
        assertTrue(SwipeTrackTransitionState.META_FADE_IN_DELAY_MS > 0)
        assertTrue(SwipeTrackTransitionState.META_FADE_IN_MS > 0)
        assertTrue(
            SwipeTrackTransitionState.META_FADE_OUT_MS <
                SwipeTrackTransitionState.META_FADE_IN_DELAY_MS +
                SwipeTrackTransitionState.META_FADE_IN_MS
        )
        val metadataEndMs =
            SwipeTrackTransitionState.META_FADE_IN_DELAY_MS + SwipeTrackTransitionState.META_FADE_IN_MS

        // Artwork crossfade starts after the metadata transition has begun, never before it.
        assertTrue(SwipeTrackTransitionState.SWIPE_ARTWORK_START_DELAY_MS > 0L)
        assertTrue(
            SwipeTrackTransitionState.SWIPE_ARTWORK_START_DELAY_MS < metadataEndMs
        )
        assertTrue(SwipeTrackTransitionState.SWIPE_ARTWORK_FADE_MS in 220..320)
        assertEquals(
            (SwipeTrackTransitionState.SWIPE_ARTWORK_START_DELAY_MS.toInt() +
                SwipeTrackTransitionState.SWIPE_ARTWORK_FADE_MS),
            SwipeTrackTransitionState.SWIPE_DURATION_MS,
        )
        assertTrue(metadataEndMs < SwipeTrackTransitionState.SWIPE_DURATION_MS)

        // Metadata marker window comfortably covers the full swipe transition.
        assertTrue(
            SwipeTrackTransitionState.META_SWIPE_WINDOW_MS >=
                SwipeTrackTransitionState.SWIPE_DURATION_MS
        )
        // Subtle drift only; never an oversized slide.
        assertTrue(SwipeTrackTransitionState.META_FADE_DRIFT_FRACTION in 0.05f..0.30f)
    }

    @Test
    fun artworkStartDelayCountsDownFromMetadataLeadInAndFloorsAtZero() {
        val state = SwipeTrackTransitionState()
        // Unarmed state: no delay requested (non-swipe crossfades start immediately).
        assertEquals(0L, state.swipeArtworkStartDelayRemainingMs(1_000L))

        markSwipe(state, direction = 1, nowMs = 10_000L)
        assertEquals(
            SwipeTrackTransitionState.SWIPE_ARTWORK_START_DELAY_MS,
            state.swipeArtworkStartDelayRemainingMs(10_000L),
        )
        assertEquals(
            SwipeTrackTransitionState.SWIPE_ARTWORK_START_DELAY_MS - 40L,
            state.swipeArtworkStartDelayRemainingMs(10_040L),
        )
        assertEquals(0L, state.swipeArtworkStartDelayRemainingMs(10_110L))
        assertEquals(0L, state.swipeArtworkStartDelayRemainingMs(11_000L))
        // Clock skew never produces a negative delay.
        assertEquals(
            SwipeTrackTransitionState.SWIPE_ARTWORK_START_DELAY_MS,
            state.swipeArtworkStartDelayRemainingMs(9_900L),
        )
    }

    @Test
    fun observedMetadataFadeStartAnchorsArtworkLeadInAndResetsPerSwipe() {
        val state = SwipeTrackTransitionState()
        markSwipe(state, direction = 1, nowMs = 10_000L, outgoingKey = "track-a")
        // Before the metadata transition is observed the swipe frame is the fallback anchor.
        assertEquals(
            SwipeTrackTransitionState.SWIPE_ARTWORK_START_DELAY_MS - 30L,
            state.swipeArtworkStartDelayRemainingMs(10_030L),
        )
        // Metadata transition begins at 10_100: artwork lead-in runs from that frame.
        state.noteSwipeMetaFadeStarted(10_100L)
        assertEquals(
            SwipeTrackTransitionState.SWIPE_ARTWORK_START_DELAY_MS,
            state.swipeArtworkStartDelayRemainingMs(10_100L),
        )
        // A second AnimatedContent (artist) reporting the same transition must not move anchor.
        state.noteSwipeMetaFadeStarted(10_150L)
        assertEquals(
            SwipeTrackTransitionState.SWIPE_ARTWORK_START_DELAY_MS - 50L,
            state.swipeArtworkStartDelayRemainingMs(10_150L),
        )
        assertEquals(0L, state.swipeArtworkStartDelayRemainingMs(10_100L + 200L))

        // A new swipe resets the observed metadata start and re-arms the lead-in.
        markSwipe(state, direction = -1, nowMs = 11_000L, outgoingKey = "track-b")
        assertEquals(
            SwipeTrackTransitionState.SWIPE_ARTWORK_START_DELAY_MS,
            state.swipeArtworkStartDelayRemainingMs(11_000L),
        )
        state.noteSwipeMetaFadeStarted(11_040L)
        assertEquals(
            SwipeTrackTransitionState.SWIPE_ARTWORK_START_DELAY_MS - 20L,
            state.swipeArtworkStartDelayRemainingMs(11_060L),
        )

        // Transport-button slide markers ignore the swipe metadata fade note.
        val button = SwipeTrackTransitionState()
        button.markMetaSwipe(1, 20_000L)
        button.noteSwipeMetaFadeStarted(20_050L)
        assertEquals(0L, button.swipeArtworkStartDelayRemainingMs(20_060L))
    }

    @Test
    fun swipeRetentionHoldsOutgoingArtworkUntilIncomingTrackIsPinnedAndConsumed() {
        val state = SwipeTrackTransitionState()
        assertFalse(state.shouldRetainArtwork(1_000L, "track-b"))

        markSwipe(state, direction = 1, nowMs = 1_000L, outgoingKey = "track-a")
        // Before PlaybackState reflects the skip, the outgoing key holds already-drawn layers.
        assertTrue(state.shouldRetainArtwork(1_000L, "track-a"))
        // The first new track key pins retention and anchors the metadata lead-in at that frame.
        assertTrue(state.shouldRetainArtwork(1_050L, "track-b"))
        assertEquals(
            SwipeTrackTransitionState.SWIPE_ARTWORK_START_DELAY_MS,
            state.swipeArtworkStartDelayRemainingMs(1_050L),
        )
        assertEquals(
            SwipeTrackTransitionState.SWIPE_ARTWORK_START_DELAY_MS - 30L,
            state.swipeArtworkStartDelayRemainingMs(1_080L),
        )
        // A third, unexpected track never inherits retention.
        assertFalse(state.shouldRetainArtwork(1_100L, "track-c"))
        // The mismatch disarmed retention entirely.
        assertFalse(state.shouldRetainArtwork(1_101L, "track-b"))
    }

    @Test
    fun consumeIgnoresOutgoingTrackAndDisarmsOnceIncomingLayersAreCommitted() {
        val state = SwipeTrackTransitionState()
        markSwipe(state, direction = -1, nowMs = 2_000L, outgoingKey = "track-b")
        assertTrue(state.shouldRetainArtwork(2_000L, "track-b"))

        // An early effect pass for the outgoing track must not disarm the swipe before it lands.
        state.consumeArtworkRetention("track-b")
        assertTrue(state.shouldRetainArtwork(2_016L, "track-a"))

        // Committing the incoming track's crossfade layers disarms retention.
        state.consumeArtworkRetention("track-a")
        assertFalse(state.shouldRetainArtwork(2_020L, "track-a"))
        assertFalse(state.shouldRetainArtwork(2_020L, "track-b"))
        // Delay math still references the pinned incoming frame even after retention is consumed.
        assertEquals(
            SwipeTrackTransitionState.SWIPE_ARTWORK_START_DELAY_MS - 4L,
            state.swipeArtworkStartDelayRemainingMs(2_020L),
        )
    }

    @Test
    fun rapidConsecutiveSwipesRearmRetentionForEachNewTarget() {
        val state = SwipeTrackTransitionState()
        // Swipe 1: A -> B, B artwork resolves and consumes retention.
        markSwipe(state, direction = 1, nowMs = 1_000L, outgoingKey = "track-a")
        assertTrue(state.shouldRetainArtwork(1_010L, "track-b"))
        state.consumeArtworkRetention("track-b")
        assertFalse(state.shouldRetainArtwork(1_050L, "track-b"))

        // Swipe 2 mid-transition: B -> C re-arms retention with a fresh delay and clears the pin.
        markSwipe(state, direction = 1, nowMs = 1_200L, outgoingKey = "track-b")
        assertTrue(state.shouldRetainArtwork(1_200L, "track-b"))
        assertEquals(
            SwipeTrackTransitionState.SWIPE_ARTWORK_START_DELAY_MS,
            state.swipeArtworkStartDelayRemainingMs(1_200L),
        )
        assertTrue(state.shouldRetainArtwork(1_216L, "track-c"))
        // Stale track B no longer matches the pinned incoming track C once C is pinned.
        state.consumeArtworkRetention("track-c")
        assertFalse(state.shouldRetainArtwork(1_230L, "track-c"))

        // Swipe 3: C -> D with direction reversal works identically.
        markSwipe(state, direction = -1, nowMs = 1_300L, outgoingKey = "track-c")
        assertTrue(state.shouldRetainArtwork(1_316L, "track-d"))
        assertEquals(
            SwipeMetaTransition(SwipeMetaMotion.FADE, -1),
            state.metaTransitionIfRecent(1_350L),
        )
        state.consumeArtworkRetention("track-d")
        assertFalse(state.shouldRetainArtwork(1_350L, "track-d"))
    }

    @Test
    fun retentionExpiresForStuckArtworkAndFinishDoesNotDisarmPendingRetention() {
        val state = SwipeTrackTransitionState()
        markSwipe(state, direction = 1, nowMs = 5_000L, outgoingKey = "track-a")
        assertTrue(state.shouldRetainArtwork(5_000L, "track-a"))
        assertTrue(state.shouldRetainArtwork(5_100L, "track-b")) // pinned at 5_100

        // Visual transition finishing (progress done) must not drop retention while art loads.
        state.finish()
        assertTrue(state.shouldRetainArtwork(5_500L, "track-b"))
        assertTrue(
            state.shouldRetainArtwork(
                5_100L + SwipeTrackTransitionState.SWIPE_ARTWORK_RETENTION_MS,
                "track-b",
            )
        )
        // Past the safety window retention is dropped for a permanently unresolved cover.
        assertFalse(
            state.shouldRetainArtwork(
                5_101L + SwipeTrackTransitionState.SWIPE_ARTWORK_RETENTION_MS,
                "track-b",
            )
        )
        assertFalse(state.shouldRetainArtwork(5_102L, "track-b"))
    }

    @Test
    fun buttonMarkerAndExplicitClearDropArmedSwipeRetention() {
        val state = SwipeTrackTransitionState()
        markSwipe(state, direction = 1, nowMs = 3_000L, outgoingKey = "track-a")
        assertTrue(state.shouldRetainArtwork(3_010L, "track-b"))

        // Transport-button track change must never retain the previous cover.
        state.markMetaSwipe(1, 3_100L)
        assertFalse(state.shouldRetainArtwork(3_110L, "track-b"))
        assertEquals(
            SwipeMetaTransition(SwipeMetaMotion.SLIDE, 1),
            state.metaTransitionIfRecent(3_110L),
        )

        markSwipe(state, direction = -1, nowMs = 4_000L, outgoingKey = "track-a")
        assertTrue(state.shouldRetainArtwork(4_010L, "track-b"))
        state.clearSwipeArtworkRetention()
        assertFalse(state.shouldRetainArtwork(4_020L, "track-b"))
        // Metadata marker survives clearing artwork retention.
        assertEquals(
            SwipeMetaTransition(SwipeMetaMotion.FADE, -1),
            state.metaTransitionIfRecent(4_050L),
        )
    }
}
