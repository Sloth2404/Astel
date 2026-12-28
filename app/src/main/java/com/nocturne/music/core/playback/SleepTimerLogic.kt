package com.nocturne.music.core.playback

import java.util.Locale

/** Internal mode of the playback sleep timer. */
internal enum class SleepTimerMode {
    OFF,
    COUNTDOWN,
    END_OF_TRACK,
}

/**
 * Delay until the next countdown tick. Ticks are capped at 500 ms so the remaining-time UI stays
 * smooth without keeping the device busy, and clamp to the exact remaining time near expiry.
 */
internal fun sleepTimerNextTickDelayMs(remainingMs: Long): Long =
    remainingMs.coerceIn(50L, 500L)

/** Countdown text rounded up to the next whole second, e.g. `14:59`, `1:00:00`. */
internal fun formatSleepTimerRemaining(remainingMs: Long): String {
    val totalSeconds = (remainingMs.coerceAtLeast(0L) + 999L) / 1000L
    val hours = totalSeconds / 3600L
    val minutesPart = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutesPart, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutesPart, seconds)
    }
}

/** Human-readable preset duration used for confirmation messages (e.g. `15 min`, `1 hour`). */
internal fun formatSleepTimerDuration(durationMs: Long): String {
    val totalMinutes = (durationMs.coerceAtLeast(0L) + 59_999L) / 60_000L
    return when {
        totalMinutes >= 60L && totalMinutes % 60L == 0L -> {
            val hours = totalMinutes / 60L
            if (hours == 1L) "1 hour" else "$hours hours"
        }
        else -> "$totalMinutes min"
    }
}

/** True when an automatic (or repeat) track boundary should trigger the end-of-track timer. */
internal fun isNaturalTrackEndTransition(reason: Int?): Boolean =
    reason == androidx.media3.common.Player.MEDIA_ITEM_TRANSITION_REASON_AUTO ||
        reason == androidx.media3.common.Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT
