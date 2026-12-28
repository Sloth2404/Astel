package com.nocturne.music.core.playback

import androidx.media3.common.Player
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SleepTimerLogicTest {

    @Test
    fun remainingTimeIsRoundedUpToWholeSeconds() {
        assertEquals("0:00", formatSleepTimerRemaining(0L))
        assertEquals("0:01", formatSleepTimerRemaining(1L))
        assertEquals("0:01", formatSleepTimerRemaining(999L))
        assertEquals("0:01", formatSleepTimerRemaining(1_000L))
        assertEquals("5:00", formatSleepTimerRemaining(5 * 60_000L))
        assertEquals("14:59", formatSleepTimerRemaining(14 * 60_000L + 58_500L))
        assertEquals("1:00:00", formatSleepTimerRemaining(60 * 60_000L))
        assertEquals("1:01:01", formatSleepTimerRemaining(3_661_000L))
        assertEquals("0:00", formatSleepTimerRemaining(-500L))
    }

    @Test
    fun countdownTickDelayStaysWithinSmoothAndBatteryFriendlyBounds() {
        assertEquals(50L, sleepTimerNextTickDelayMs(0L))
        assertEquals(50L, sleepTimerNextTickDelayMs(25L))
        assertEquals(250L, sleepTimerNextTickDelayMs(250L))
        assertEquals(500L, sleepTimerNextTickDelayMs(500L))
        assertEquals(500L, sleepTimerNextTickDelayMs(10 * 60_000L))
    }

    @Test
    fun durationFormattingProducesReadableConfirmationLabels() {
        assertEquals("1 min", formatSleepTimerDuration(60_000L))
        assertEquals("5 min", formatSleepTimerDuration(5 * 60_000L))
        assertEquals("15 min", formatSleepTimerDuration(15 * 60_000L))
        assertEquals("1 hour", formatSleepTimerDuration(60 * 60_000L))
        assertEquals("2 hours", formatSleepTimerDuration(2 * 60 * 60_000L))
        assertEquals("90 min", formatSleepTimerDuration(90 * 60_000L))
    }

    @Test
    fun onlyNaturalTrackBoundariesTriggerEndOfTrackTimer() {
        assertTrue(isNaturalTrackEndTransition(Player.MEDIA_ITEM_TRANSITION_REASON_AUTO))
        assertTrue(isNaturalTrackEndTransition(Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT))
        assertFalse(isNaturalTrackEndTransition(Player.MEDIA_ITEM_TRANSITION_REASON_SEEK))
        assertFalse(isNaturalTrackEndTransition(Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED))
        assertFalse(isNaturalTrackEndTransition(null))
    }
}
