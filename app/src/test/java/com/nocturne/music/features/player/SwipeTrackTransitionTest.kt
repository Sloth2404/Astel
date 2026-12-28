package com.nocturne.music.features.player

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * YouTube Music-style swipe transition math and state machine:
 * next track slides current artwork left / reveals next from right, previous track slides
 * current artwork right / reveals previous from left, always purely horizontal at constant size.
 */
class SwipeTrackTransitionTest {

    @Test
    fun nextSwipeSlidesOutgoingLeftAndIncomingFromRight() {
        val width = 1080f
        // Start: outgoing centered, incoming fully off-screen to the right.
        assertEquals(0f, artworkSwipeOutgoingTranslationPx(1, 0f, width), 0.001f)
        assertEquals(width, artworkSwipeIncomingTranslationPx(1, 0f, width), 0.001f)
        // Midpoint: outgoing halfway off to the left, incoming halfway in from the right.
        assertEquals(-width * 0.5f, artworkSwipeOutgoingTranslationPx(1, 0.5f, width), 0.001f)
        assertEquals(width * 0.5f, artworkSwipeIncomingTranslationPx(1, 0.5f, width), 0.001f)
        // End: outgoing fully off-screen left, incoming exactly centered.
        assertEquals(-width, artworkSwipeOutgoingTranslationPx(1, 1f, width), 0.001f)
        assertEquals(0f, artworkSwipeIncomingTranslationPx(1, 1f, width), 0.001f)
    }

    @Test
    fun previousSwipeSlidesOutgoingRightAndIncomingFromLeft() {
        val width = 800f
        assertEquals(0f, artworkSwipeOutgoingTranslationPx(-1, 0f, width), 0.001f)
        assertEquals(-width, artworkSwipeIncomingTranslationPx(-1, 0f, width), 0.001f)
        assertEquals(width * 0.5f, artworkSwipeOutgoingTranslationPx(-1, 0.5f, width), 0.001f)
        assertEquals(-width * 0.5f, artworkSwipeIncomingTranslationPx(-1, 0.5f, width), 0.001f)
        assertEquals(width, artworkSwipeOutgoingTranslationPx(-1, 1f, width), 0.001f)
        assertEquals(0f, artworkSwipeIncomingTranslationPx(-1, 1f, width), 0.001f)
    }

    @Test
    fun translationsArePurelyHorizontalAndNeverScaleOrOvershoot() {
        val width = 500f
        // Outgoing and incoming always move in opposite directions and never exceed card width.
        for (direction in listOf(1, -1)) {
            var previousOut = Float.NaN
            var previousIn = Float.NaN
            for (step in 0..20) {
                val p = step / 20f
                val out = artworkSwipeOutgoingTranslationPx(direction, p, width)
                val incoming = artworkSwipeIncomingTranslationPx(direction, p, width)
                assertTrue(kotlin.math.abs(out) <= width + 0.001f)
                assertTrue(kotlin.math.abs(incoming) <= width + 0.001f)
                // |out| grows monotonically, |incoming| shrinks monotonically.
                if (!previousOut.isNaN()) assertTrue(kotlin.math.abs(out) >= kotlin.math.abs(previousOut) - 0.001f)
                if (!previousIn.isNaN()) assertTrue(kotlin.math.abs(incoming) <= kotlin.math.abs(previousIn) + 0.001f)
                // Once the outgoing cover crosses the centre, the incoming cover is on the other side.
                if (p > 0f && p < 1f) {
                    assertTrue("out=$out incoming=$incoming", out * incoming <= 0f)
                }
                previousOut = out
                previousIn = incoming
            }
        }
    }

    @Test
    fun progressIsClampedAndDegenerateWidthsAreSafe() {
        assertEquals(-100f, artworkSwipeOutgoingTranslationPx(1, 2.5f, 100f), 0.001f)
        assertEquals(0f, artworkSwipeOutgoingTranslationPx(1, -3f, 100f), 0.001f)
        assertEquals(0f, artworkSwipeIncomingTranslationPx(1, 1.8f, 100f), 0.001f)
        assertEquals(100f, artworkSwipeIncomingTranslationPx(1, -0.4f, 100f), 0.001f)
        assertEquals(-0f, artworkSwipeOutgoingTranslationPx(1, 0.5f, 0f), 0.0001f)
        assertEquals(0f, artworkSwipeIncomingTranslationPx(-1, 0.5f, 0f), 0.001f)
        assertEquals(0f, artworkSwipeOutgoingTranslationPx(1, 0.5f, -200f), 0.001f)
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
    fun metadataSlideDirectionIsOnlyRecentAfterASwipeCommit() {
        val state = SwipeTrackTransitionState()
        assertEquals(0, state.metaSwipeDirectionIfRecent(1_000L))
        state.markMetaSwipe(1, 1_000L)
        assertEquals(1, state.metaSwipeDirectionIfRecent(1_000L))
        assertEquals(1, state.metaSwipeDirectionIfRecent(1_450L))
        assertEquals(1, state.metaSwipeDirectionIfRecent(1_000L + SwipeTrackTransitionState.META_SWIPE_WINDOW_MS))
        // Expired: normal (vertical) metadata transition resumes.
        assertEquals(0, state.metaSwipeDirectionIfRecent(1_001L + SwipeTrackTransitionState.META_SWIPE_WINDOW_MS))
        // Previous swipe direction.
        state.markMetaSwipe(-1, 5_000L)
        assertEquals(-1, state.metaSwipeDirectionIfRecent(5_100L))
        assertEquals(0, state.metaSwipeDirectionIfRecent(4_900L))
    }

    @Test
    fun transitionDurationMatchesYouTubeMusicStyleWindow() {
        assertEquals(300, SwipeTrackTransitionState.DURATION_MS)
        assertTrue(SwipeTrackTransitionState.DURATION_MS in 250..350)
        assertTrue(SwipeTrackTransitionState.META_SWIPE_WINDOW_MS >= SwipeTrackTransitionState.DURATION_MS)
    }

    @Test
    fun prepareSnapshotsOutgoingTrackWithoutSuspendingSoSkipCanStartOnSlideStart() {
        val state = SwipeTrackTransitionState()
        state.markMetaSwipe(1, 10_000L)
        state.prepare(1, "https://example.com/current.jpg", "Current", "Artist", "track-1")
        assertTrue(state.active)
        assertEquals(1, state.direction)
        assertEquals("https://example.com/current.jpg", state.outgoingArtworkUri)
        assertEquals("Current", state.outgoingTitle)
        assertEquals("Artist", state.outgoingArtist)
        assertEquals("track-1", state.outgoingTrackKey)
        assertEquals(1, state.metaSwipeDirectionIfRecent(10_000L))
        state.finish()
        assertFalse(state.active)
    }
}
