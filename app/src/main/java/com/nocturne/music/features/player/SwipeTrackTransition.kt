package com.nocturne.music.features.player

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Shared state for the YouTube Music-style horizontal track-change transition triggered by
 * swiping the album cover.
 *
 * Direction convention: `+1` = next track (artwork slides out to the left, incoming art enters
 * from the right), `-1` = previous track (artwork slides out to the right, incoming art enters
 * from the left). The transition only translates artwork and track metadata horizontally — it
 * never scales, rotates, crops or blurs anything, and playback controls are never moved.
 */
@Stable
internal class SwipeTrackTransitionState {
    var active by mutableStateOf(false)
        private set

    /** +1 = next/leftward swipe, -1 = previous/rightward swipe. */
    var direction by mutableIntStateOf(0)
        private set

    var outgoingArtworkUri by mutableStateOf<String?>(null)
        private set
    var outgoingTitle by mutableStateOf("")
        private set
    var outgoingArtist by mutableStateOf("")
        private set
    var outgoingTrackKey by mutableStateOf("")
        private set

    /** 0 = transition start, 1 = incoming artwork fully settled. */
    val progress = Animatable(1f)

    // Plain (non-snapshot) marker consumed by the title/artist AnimatedContent transitionSpec.
    // It is written right before the skip request and read when the new metadata arrives so the
    // metadata slides horizontally in lockstep with the artwork.
    private var metaSwipeDirection: Int = 0
    private var metaSwipeStartedAtMs: Long = 0L

    fun prepare(
        direction: Int,
        outgoingArtworkUri: String?,
        outgoingTitle: String,
        outgoingArtist: String,
        outgoingTrackKey: String,
    ) {
        this.direction = if (direction < 0) -1 else 1
        this.outgoingArtworkUri = outgoingArtworkUri
        this.outgoingTitle = outgoingTitle
        this.outgoingArtist = outgoingArtist
        this.outgoingTrackKey = outgoingTrackKey
        active = true
    }

    suspend fun begin(
        direction: Int,
        outgoingArtworkUri: String?,
        outgoingTitle: String,
        outgoingArtist: String,
        outgoingTrackKey: String,
    ) {
        progress.snapTo(0f)
        prepare(direction, outgoingArtworkUri, outgoingTitle, outgoingArtist, outgoingTrackKey)
    }

    fun finish() {
        active = false
    }

    fun markMetaSwipe(direction: Int, nowMs: Long) {
        metaSwipeDirection = if (direction < 0) -1 else 1
        metaSwipeStartedAtMs = nowMs
    }

    /** Returns the pending horizontal slide direction when new metadata arrives shortly after a swipe. */
    fun metaSwipeDirectionIfRecent(nowMs: Long): Int {
        val dir = metaSwipeDirection
        if (dir == 0) return 0
        val elapsed = nowMs - metaSwipeStartedAtMs
        return if (elapsed in 0L..META_SWIPE_WINDOW_MS) dir else 0
    }

    companion object {
        /** Artwork slide duration (ms); YouTube Music-style, within the requested 250-350 ms. */
        const val DURATION_MS = 300

        /** Window (ms) after a swipe commit in which metadata changes animate horizontally. */
        const val META_SWIPE_WINDOW_MS = 900L
    }
}

/**
 * Horizontal placement of the outgoing (current) artwork during a swipe transition.
 * `direction = +1` (next) moves it left; `direction = -1` (previous) moves it right.
 */
internal fun artworkSwipeOutgoingTranslationPx(direction: Int, progress: Float, widthPx: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    val sign = if (direction < 0) -1 else 1
    return -sign * widthPx.coerceAtLeast(0f) * p
}

/**
 * Horizontal placement of the incoming artwork during a swipe transition.
 * `direction = +1` (next) enters from the right; `direction = -1` (previous) enters from the left.
 */
internal fun artworkSwipeIncomingTranslationPx(direction: Int, progress: Float, widthPx: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    val sign = if (direction < 0) -1 else 1
    return sign * widthPx.coerceAtLeast(0f) * (1f - p)
}
