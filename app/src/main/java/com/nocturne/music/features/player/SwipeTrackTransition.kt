package com.nocturne.music.features.player

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** How track metadata (title + artist) animates for the most recent track change. */
internal enum class SwipeMetaMotion {
    /** No recent track change marker (auto-advance, manual skip): default vertical spring. */
    NONE,

    /** Transport-button slide: metadata slides horizontally in lockstep with the cover slide. */
    SLIDE,

    /** Swipe gesture: metadata fades/glides first, then the artwork crossfades in place. */
    FADE,
}

/** Snapshot of the recent metadata transition marker read by the `AnimatedContent` specs. */
internal data class SwipeMetaTransition(
    val motion: SwipeMetaMotion,
    val direction: Int,
) {
    companion object {
        val None = SwipeMetaTransition(SwipeMetaMotion.NONE, 0)
    }
}

/**
 * Shared state for the Apple Music-style swipe track-change transition.
 *
 * Swipe gesture timeline:
 *  1. On commit ([markSwipeCrossfade]) the title/artist start a subtle fade/glide immediately.
 *  2. After a short metadata lead-in ([SWIPE_ARTWORK_START_DELAY_MS]) the artwork crossfades in
 *     place from the previous cover to the next over [SWIPE_ARTWORK_FADE_MS]. The artwork never
 *     translates, scales or rotates — the outgoing bitmap stays fully opaque underneath while
 *     the incoming bitmap fades in on top.
 *  3. Until the next bitmap is ready the previous artwork stays on screen ([shouldRetainArtwork]);
 *     a newer swipe replaces the pending crossfade and never flashes a wrong track's cover.
 *
 * Transport-button skips keep their horizontal slide ([markMetaSwipe], [SLIDE_DURATION_MS]) and
 * never arm stationary artwork retention.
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
    // Written right before the skip request and read when the new metadata arrives.
    private var metaMotion = SwipeMetaMotion.NONE
    private var metaDirection = 0
    private var metaStartedAtMs = 0L

    // Stationary artwork retention for swipe track changes. Plain fields are sufficient because
    // every transition is accompanied by a PlaybackState change (snapshot-state invalidation).
    private var swipeRetentionArmed = false
    private var swipeStartedAtMs = 0L
    private var retainedIncomingTrackKey: String? = null

    // Frame on which the swipe metadata transition actually started (observed by the title/artist
    // AnimatedContent transitionSpec). The artwork lead-in is measured from this instant so the
    // text visibly transitions first even when the cover card and metadata scopes update on
    // slightly different frames. Zero until observed for the current swipe marker.
    private var metaFadeStartedAtMs = 0L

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

    /**
     * Marks a transport-button slide: metadata slides horizontally with the cover slide and no
     * stationary artwork retention is armed.
     */
    fun markMetaSwipe(direction: Int, nowMs: Long) {
        metaMotion = SwipeMetaMotion.SLIDE
        metaDirection = if (direction < 0) -1 else 1
        metaStartedAtMs = nowMs
        clearSwipeArtworkRetention()
    }

    /**
     * Marks a swipe commit: metadata fades/glides first and the artwork retention is armed so the
     * current cover stays visible until the next track's bitmap is ready to crossfade in place.
     */
    fun markSwipeCrossfade(direction: Int, nowMs: Long) {
        metaMotion = SwipeMetaMotion.FADE
        metaDirection = if (direction < 0) -1 else 1
        metaStartedAtMs = nowMs
        swipeRetentionArmed = true
        swipeStartedAtMs = nowMs
        retainedIncomingTrackKey = null
        metaFadeStartedAtMs = 0L
    }

    /** Cancels any armed swipe artwork retention (non-swipe track change, cleanup). */
    fun clearSwipeArtworkRetention() {
        swipeRetentionArmed = false
        swipeStartedAtMs = 0L
        retainedIncomingTrackKey = null
        metaFadeStartedAtMs = 0L
    }

    /**
     * Records the frame on which the swipe metadata fade transition began. Called from the
     * title/artist `AnimatedContent` transitionSpec; only the first call per swipe marker wins.
     */
    fun noteSwipeMetaFadeStarted(nowMs: Long) {
        if (metaMotion == SwipeMetaMotion.FADE && metaFadeStartedAtMs == 0L) {
            metaFadeStartedAtMs = nowMs
        }
    }

    /**
     * Returns the metadata motion style when new metadata arrives shortly after a track change.
     * Expired markers fall back to [SwipeMetaTransition.None] (default vertical transition).
     */
    fun metaTransitionIfRecent(nowMs: Long): SwipeMetaTransition {
        val motion = metaMotion
        if (motion == SwipeMetaMotion.NONE) return SwipeMetaTransition.None
        val elapsed = nowMs - metaStartedAtMs
        if (elapsed !in 0L..META_SWIPE_WINDOW_MS) return SwipeMetaTransition.None
        return SwipeMetaTransition(motion, metaDirection)
    }

    /**
     * True while the cover card should keep the outgoing bitmap on screen for an active swipe
     * and crossfade to [trackKey]'s artwork once it is ready.
     *
     * The first non-outgoing [trackKey] after a swipe commit is pinned as the retained incoming
     * track. A different track (e.g. an auto-advance while a slow cover never resolved) is never
     * allowed to inherit the stale retention.
     */
    fun shouldRetainArtwork(nowMs: Long, trackKey: String): Boolean {
        if (!swipeRetentionArmed) return false
        val elapsed = nowMs - swipeStartedAtMs
        if (elapsed !in 0L..SWIPE_ARTWORK_RETENTION_MS) {
            clearSwipeArtworkRetention()
            return false
        }
        if (trackKey == outgoingTrackKey) {
            // The skip has not been reflected by PlaybackState yet: hold whatever is already
            // drawn. Do not pin or consume retention for the outgoing track.
            return true
        }
        val pinned = retainedIncomingTrackKey
        if (pinned == null) {
            retainedIncomingTrackKey = trackKey
            // Fallback lead-in anchor for the rare case where no metadata transition is observed.
            swipeStartedAtMs = nowMs
            return true
        }
        if (pinned != trackKey) {
            clearSwipeArtworkRetention()
            return false
        }
        return true
    }

    /**
     * Disarms retention once the cover card has committed its crossfade layers for [trackKey].
     * Ignored while [trackKey] is still the outgoing track so an early effect pass cannot disarm
     * the swipe before the playback skip lands.
     */
    fun consumeArtworkRetention(trackKey: String) {
        if (!swipeRetentionArmed) return
        if (trackKey == outgoingTrackKey) return
        val pinned = retainedIncomingTrackKey
        if (pinned != null && pinned != trackKey) return
        swipeRetentionArmed = false
        retainedIncomingTrackKey = null
    }

    /**
     * Remaining metadata lead-in before the stationary artwork crossfade may begin. Anchored to
     * the observed metadata fade start when available, otherwise to the swipe/pin frame.
     */
    fun swipeArtworkStartDelayRemainingMs(nowMs: Long): Long {
        val anchorMs = if (metaFadeStartedAtMs > 0L) metaFadeStartedAtMs else swipeStartedAtMs
        if (anchorMs <= 0L) return 0L
        val elapsed = nowMs - anchorMs
        return if (elapsed < 0L) SWIPE_ARTWORK_START_DELAY_MS else
            (SWIPE_ARTWORK_START_DELAY_MS - elapsed).coerceAtLeast(0L)
    }

    companion object {
        /** Transport-button slide duration (ms); unchanged YouTube Music-style horizontal slide. */
        const val SLIDE_DURATION_MS = 300

        /** Legacy alias for [SLIDE_DURATION_MS] (button slide metadata/cover duration). */
        const val DURATION_MS = SLIDE_DURATION_MS

        /** Metadata lead-in (ms) after a swipe commit before the artwork crossfade starts. */
        const val SWIPE_ARTWORK_START_DELAY_MS = 110L

        /** Stationary artwork crossfade duration (ms) after the metadata lead-in. */
        const val SWIPE_ARTWORK_FADE_MS = 260

        /** Total swipe transition length (ms): artwork lead-in + artwork crossfade. */
        const val SWIPE_DURATION_MS = 370

        /**
         * Safety window (ms) for the swipe artwork retention. Covers slow networks while ensuring
         * a permanently stuck cover cannot leave retention armed indefinitely.
         */
        const val SWIPE_ARTWORK_RETENTION_MS = 3_000L

        /** Window (ms) after a track change in which new metadata uses the special transition. */
        const val META_SWIPE_WINDOW_MS = 900L

        /** Swipe metadata fade timings (ms): quick outgoing fade, slightly delayed incoming fade. */
        const val META_FADE_OUT_MS = 140
        const val META_FADE_IN_DELAY_MS = 70
        const val META_FADE_IN_MS = 240

        /** Subtle vertical drift as a fraction of text height during the swipe metadata fade. */
        const val META_FADE_DRIFT_FRACTION = 0.18f
    }
}
