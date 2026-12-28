package com.nocturne.music.features.player

import kotlin.math.abs
import kotlin.math.max

/**
 * Pure gesture model for the full-screen album cover gesture surface:
 *
 *  - single tap        -> toggle immersive artwork (handled by the pointer detector)
 *  - double-tap left   -> rewind 10 s
 *  - double-tap right  -> forward 10 s (repeated double-taps accumulate)
 *  - swipe left        -> next track
 *  - swipe right       -> previous track
 *
 * Keeping the thresholds and arithmetic here (free of Compose / Android dependencies) makes the
 * conflict rules between swipes and double-taps deterministic and unit-testable.
 */
internal enum class ArtworkSeekDirection { REWIND, FORWARD }

internal enum class ArtworkSwipeDirection { NEXT, PREVIOUS }

internal object ArtworkGestureSpec {
    /** Step size for one double-tap seek, in milliseconds. */
    const val SEEK_STEP_MS = 10_000L

    /** Consecutive double-taps within this window keep accumulating (10 s -> 20 s -> 30 s ...). */
    const val SEEK_ACCUMULATE_WINDOW_MS = 1_500L

    /** How long the on-artwork seek feedback stays fully visible after the last double-tap. */
    const val SEEK_FEEDBACK_VISIBLE_MS = 1_500L
    const val SEEK_FEEDBACK_FADE_IN_MS = 120
    const val SEEK_FEEDBACK_FADE_OUT_MS = 260
    const val SEEK_FEEDBACK_RING_MS = 620
    const val SEEK_FEEDBACK_RIPPLE_MS = 520

    /** Minimum horizontal travel for a deliberate slow swipe, as a fraction of artwork width. */
    const val SWIPE_MIN_DISTANCE_FRACTION = 0.16f

    /** ...and never less than this absolute distance (dp). */
    const val SWIPE_MIN_DISTANCE_DP = 56f

    /** A quick flick can commit with less travel when it is fast enough (dp/s and dp). */
    const val SWIPE_FLICK_VELOCITY_DP_PER_SEC = 700f
    const val SWIPE_FLICK_MIN_DISTANCE_DP = 24f

    /** Horizontal travel / velocity must dominate vertical motion by at least this ratio. */
    const val SWIPE_HORIZONTAL_DOMINANCE = 1.6f
}

internal data class ArtworkSeekAccumulator(
    val direction: ArtworkSeekDirection,
    val stepCount: Int,
    val lastTapTimeMs: Long,
    val lastTargetMs: Long,
)

internal data class ArtworkSeekResult(
    val accumulator: ArtworkSeekAccumulator,
    val targetMs: Long,
)

internal data class ArtworkSeekFeedback(
    val direction: ArtworkSeekDirection,
    val accumulatedMs: Long,
    val nonce: Long,
)

/**
 * Resolves a finished horizontal drag on the album artwork into a one-shot track change.
 *
 * Returns [ArtworkSwipeDirection.NEXT] for a leftward swipe (finger moves toward negative x) and
 * [ArtworkSwipeDirection.PREVIOUS] for a rightward swipe, or `null` when the gesture is not an
 * intentional horizontal swipe (too short, mostly vertical, diagonal or below the flick speed).
 */
internal fun resolveArtworkSwipe(
    totalDxPx: Float,
    totalDyPx: Float,
    velocityXPxPerSec: Float,
    velocityYPxPerSec: Float,
    artworkWidthPx: Float,
    density: Float = 1f,
): ArtworkSwipeDirection? {
    if (artworkWidthPx <= 0f) return null
    if (!totalDxPx.isFinite() || !totalDyPx.isFinite()) return null
    val absDx = abs(totalDxPx)
    val absDy = abs(totalDyPx)
    if (absDx <= 0f) return null

    val safeDensity = if (density.isFinite() && density > 0f) density else 1f
    val absVx = if (velocityXPxPerSec.isFinite()) abs(velocityXPxPerSec) else 0f
    val absVy = if (velocityYPxPerSec.isFinite()) abs(velocityYPxPerSec) else 0f

    val minSwipePx = max(
        artworkWidthPx * ArtworkGestureSpec.SWIPE_MIN_DISTANCE_FRACTION,
        ArtworkGestureSpec.SWIPE_MIN_DISTANCE_DP * safeDensity,
    )
    val flickMinPx = ArtworkGestureSpec.SWIPE_FLICK_MIN_DISTANCE_DP * safeDensity
    val flickVelocityPx = ArtworkGestureSpec.SWIPE_FLICK_VELOCITY_DP_PER_SEC * safeDensity

    val dominantDistance = absDx >= absDy * ArtworkGestureSpec.SWIPE_HORIZONTAL_DOMINANCE
    val dominantVelocity = absVx >= absVy * ArtworkGestureSpec.SWIPE_HORIZONTAL_DOMINANCE

    val slowSwipe = dominantDistance && absDx >= minSwipePx
    val quickFlick = dominantVelocity &&
        absDx >= flickMinPx &&
        absDx >= absDy * 1.25f &&
        absVx >= flickVelocityPx

    if (!slowSwipe && !quickFlick) return null
    return if (totalDxPx < 0f) ArtworkSwipeDirection.NEXT else ArtworkSwipeDirection.PREVIOUS
}

/**
 * Accumulates repeated double-taps on the same half of the artwork.
 *
 * Each double-tap adds [stepMs] in the tapped direction. When the previous double-tap happened
 * within [windowMs] in the same direction, the new target is computed from the previous target
 * (so 10 s -> 20 s -> 30 s accumulates reliably even before the player position flow catches up).
 * The result is always clamped to the track bounds by [computeArtworkDoubleTapSeekTarget].
 */
internal fun accumulateArtworkDoubleTapSeek(
    previous: ArtworkSeekAccumulator?,
    direction: ArtworkSeekDirection,
    currentPositionMs: Long,
    durationMs: Long,
    nowMs: Long,
    stepMs: Long = ArtworkGestureSpec.SEEK_STEP_MS,
    windowMs: Long = ArtworkGestureSpec.SEEK_ACCUMULATE_WINDOW_MS,
): ArtworkSeekResult {
    val continues = previous != null &&
        previous.direction == direction &&
        nowMs >= previous.lastTapTimeMs &&
        nowMs - previous.lastTapTimeMs <= windowMs
    val basePositionMs = if (continues) previous!!.lastTargetMs else currentPositionMs
    val targetMs = computeArtworkDoubleTapSeekTarget(
        currentPositionMs = basePositionMs,
        durationMs = durationMs,
        forward = direction == ArtworkSeekDirection.FORWARD,
        stepMs = stepMs,
    )
    val steps = if (continues) previous!!.stepCount + 1 else 1
    return ArtworkSeekResult(
        accumulator = ArtworkSeekAccumulator(
            direction = direction,
            stepCount = steps,
            lastTapTimeMs = nowMs,
            lastTargetMs = targetMs,
        ),
        targetMs = targetMs,
    )
}

/** Total seek amount represented by an accumulated double-tap session, in milliseconds. */
internal fun artworkSeekAccumulatedMs(stepCount: Int, stepMs: Long = ArtworkGestureSpec.SEEK_STEP_MS): Long =
    stepCount.coerceAtLeast(0) * stepMs
