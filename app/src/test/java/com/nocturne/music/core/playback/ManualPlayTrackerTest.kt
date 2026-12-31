package com.nocturne.music.core.playback

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ManualPlayTrackerTest {

    @Test
    fun `manually marked queue entry is consumed exactly once`() {
        val tracker = ManualPlayTracker()
        tracker.mark("entry-manual")
        assertTrue(tracker.consume("entry-manual"))
        assertFalse(tracker.consume("entry-manual"))
    }

    @Test
    fun `unmarked auto-advanced or radio entries are never manual`() {
        val tracker = ManualPlayTracker()
        tracker.mark("entry-1")
        assertFalse(tracker.consume("entry-2"))
        assertFalse(tracker.consume("radio:auto-tail"))
        assertFalse(tracker.consume(null))
        assertFalse(tracker.consume(""))
        // The originally marked entry is still pending after unrelated transitions.
        assertTrue(tracker.consume("entry-1"))
    }

    @Test
    fun `oldest pending marks are evicted past capacity`() {
        val tracker = ManualPlayTracker(capacity = 3)
        tracker.mark("a")
        tracker.mark("b")
        tracker.mark("c")
        tracker.mark("d")
        assertFalse(tracker.consume("a"))
        assertTrue(tracker.consume("b"))
        assertTrue(tracker.consume("c"))
        assertTrue(tracker.consume("d"))
    }

    @Test
    fun `blank ids are ignored`() {
        val tracker = ManualPlayTracker()
        tracker.mark(null)
        tracker.mark("   ")
        assertFalse(tracker.consume(null))
        assertFalse(tracker.consume("   "))
    }
}
