package com.nocturne.music.core.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Geometry/timing invariants for the seekbar buffering sweep. */
class SeekbarBufferingIndicatorTest {

    private val startX = 20f
    private val endX = 620f
    private val bandWidth = 100f

    @Test
    fun sweepStartsFullyOutsideLeftAndEndsFullyOutsideRight() {
        // At phase 0 the band's right edge is exactly at the track start.
        val leftAtStart = seekbarBufferingBandLeft(0f, startX, endX, bandWidth)
        assertEquals(startX - bandWidth, leftAtStart, 0.001f)
        assertTrue(leftAtStart + bandWidth <= startX + 0.001f)

        // At phase 1 the band's left edge is exactly at the track end.
        val leftAtEnd = seekbarBufferingBandLeft(1f, startX, endX, bandWidth)
        assertEquals(endX, leftAtEnd, 0.001f)
        assertTrue(leftAtEnd >= endX - 0.001f)
    }

    @Test
    fun sweepIsCenteredAtMidPhaseAndMonotonicAcrossTheTrack() {
        val leftAtMid = seekbarBufferingBandLeft(0.5f, startX, endX, bandWidth)
        val trackCenter = (startX + endX) * 0.5f
        val bandCenter = leftAtMid + bandWidth * 0.5f
        assertEquals(trackCenter, bandCenter, 0.001f)

        var previous = Float.NEGATIVE_INFINITY
        for (step in 0..40) {
            val left = seekbarBufferingBandLeft(step / 40f, startX, endX, bandWidth)
            assertTrue("left=$left previous=$previous", left >= previous - 0.001f)
            previous = left
        }
    }

    @Test
    fun sweepPhaseIsClampedAndDegenerateWidthsAreSafe() {
        val before = seekbarBufferingBandLeft(-2f, startX, endX, bandWidth)
        val after = seekbarBufferingBandLeft(3f, startX, endX, bandWidth)
        assertEquals(startX - bandWidth, before, 0.001f)
        assertEquals(endX, after, 0.001f)

        // Zero-width track still returns the start corner without NaN/overflow.
        val degenerate = seekbarBufferingBandLeft(0.5f, 50f, 50f, 0f)
        assertEquals(50f, degenerate, 0.001f)
    }

    @Test
    fun bufferingTimingConstantsAreSensible() {
        assertEquals(1_150, SEEKBAR_BUFFER_SWEEP_MS)
        assertTrue(SEEKBAR_BUFFER_SWEEP_MS in 700..2_000)
        assertTrue(SEEKBAR_BUFFER_REDUCED_PHASE in 0.01f..0.99f)
    }
}
