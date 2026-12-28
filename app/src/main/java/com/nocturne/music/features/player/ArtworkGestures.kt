package com.nocturne.music.features.player

import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.util.VelocityTracker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs

/**
 * Unified, conflict-free gesture detector for the full-screen album cover.
 *
 * Recognised gestures:
 *  - single tap          -> [onSingleTap] (after the double-tap window expires)
 *  - double tap          -> [onDoubleTapSeek] with the tap's horizontal fraction (0..1)
 *  - horizontal swipe    -> [onSwipe] once per completed gesture (left = next, right = previous)
 *  - vertical drags      -> ignored and left unconsumed so the root player drag-to-collapse
 *                           gesture keeps working
 *
 * Conflict rules:
 *  - A swipe requires crossing touch slop horizontally, so it can never be mistaken for a tap
 *    and is never paired with the double-tap timeout (with a pending tap, the second gesture is
 *    evaluated once and routed to exactly one callback).
 *  - A double-tap requires both touches to stay inside touch slop and within the platform
 *    double-tap timeout/min-time, so it can never trigger a swipe.
 *  - Only the pointer that went down on the artwork is tracked; the move stream is consumed only
 *    after the gesture is clearly horizontal.
 */
internal suspend fun PointerInputScope.detectArtworkGestures(
    onSingleTap: () -> Unit,
    onDoubleTapSeek: (tapXFraction: Float) -> Unit,
    onSwipe: (ArtworkSwipeDirection, flingVelocityXPxPerSec: Float) -> Unit,
    onSwipeDrag: (dragFraction: Float) -> Unit = {},
    onSwipeCancelled: () -> Unit = {},
) {
    val touchSlop = viewConfiguration.touchSlop
    val doubleTapTimeoutMs = viewConfiguration.doubleTapTimeoutMillis
    val doubleTapMinTimeMs = viewConfiguration.doubleTapMinTimeMillis
    val longPressTimeoutMs = viewConfiguration.longPressTimeoutMillis
    val doubleTapSlop = touchSlop * 2f
    val density = this.density
    val widthProvider: () -> Float = { size.width.toFloat() }

    var pendingTap: PendingArtworkTap? = null

    while (true) {
        val down: PointerInputChange? = if (pendingTap != null) {
            withTimeoutOrNull(doubleTapTimeoutMs) {
                awaitPointerEventScope { awaitFirstDown(requireUnconsumed = false) }
            }
        } else {
            awaitPointerEventScope { awaitFirstDown(requireUnconsumed = false) }
        }

        if (down == null) {
            // Double-tap window elapsed without a second touch: deliver the pending single tap.
            pendingTap = null
            onSingleTap()
            continue
        }

        val firstTap = pendingTap
        if (firstTap != null) {
            val withinSlop = (down.position - firstTap.position).getDistance() <= doubleTapSlop
            val afterMinTime = down.uptimeMillis - firstTap.upTimeMs >= doubleTapMinTimeMs
            if (withinSlop && afterMinTime) {
                val outcome = try {
                    awaitPointerEventScope {
                        awaitArtworkGestureOutcome(
                            down = down,
                            touchSlop = touchSlop,
                            longPressTimeoutMs = longPressTimeoutMs,
                            density = density,
                            widthProvider = widthProvider,
                            onHorizontalDrag = onSwipeDrag,
                            onHorizontalDragCancelled = onSwipeCancelled,
                        )
                    }
                } catch (cancelled: CancellationException) {
                    // A cancelled pointer stream (system edge gesture, parent takeover, node
                    // disposal) must still release an in-progress horizontal drag, otherwise the
                    // carousel would remain frozen mid-offset with no release event coming.
                    onSwipeCancelled()
                    throw cancelled
                }
                pendingTap = null
                when (outcome) {
                    is ArtworkGestureOutcome.Tap -> {
                        val width = widthProvider()
                        if (width > 0f) {
                            onDoubleTapSeek((outcome.position.x / width).coerceIn(0f, 1f))
                        }
                    }
                    is ArtworkGestureOutcome.Swipe -> onSwipe(outcome.direction, outcome.velocityXPxPerSec)
                    ArtworkGestureOutcome.None -> Unit
                }
                continue
            }
            // Second touch arrived too late / too far from the first: the first touch was a
            // single tap; evaluate the new gesture on its own below.
            pendingTap = null
            onSingleTap()
        }

        val outcome = try {
            awaitPointerEventScope {
                awaitArtworkGestureOutcome(
                    down = down,
                    touchSlop = touchSlop,
                    longPressTimeoutMs = longPressTimeoutMs,
                    density = density,
                    widthProvider = widthProvider,
                    onHorizontalDrag = onSwipeDrag,
                    onHorizontalDragCancelled = onSwipeCancelled,
                )
            }
        } catch (cancelled: CancellationException) {
            onSwipeCancelled()
            throw cancelled
        }
        when (outcome) {
            is ArtworkGestureOutcome.Tap -> pendingTap = PendingArtworkTap(outcome.upTimeMs, outcome.position)
            is ArtworkGestureOutcome.Swipe -> {
                pendingTap = null
                onSwipe(outcome.direction, outcome.velocityXPxPerSec)
            }
            ArtworkGestureOutcome.None -> pendingTap = null
        }
    }
}

private data class PendingArtworkTap(val upTimeMs: Long, val position: Offset)

private sealed interface ArtworkGestureOutcome {
    data class Tap(val upTimeMs: Long, val position: Offset) : ArtworkGestureOutcome
    data class Swipe(
        val direction: ArtworkSwipeDirection,
        /** Horizontal fling velocity at release in px/s (signed, same axis as the drag). */
        val velocityXPxPerSec: Float,
    ) : ArtworkGestureOutcome
    data object None : ArtworkGestureOutcome
}

private suspend fun AwaitPointerEventScope.awaitArtworkGestureOutcome(
    down: PointerInputChange,
    touchSlop: Float,
    longPressTimeoutMs: Long,
    density: Float,
    widthProvider: () -> Float,
    onHorizontalDrag: (dragFraction: Float) -> Unit = {},
    onHorizontalDragCancelled: () -> Unit = {},
): ArtworkGestureOutcome {
    val pointerId = down.id
    val startPosition = down.position
    val downTimeMs = down.uptimeMillis
    val velocityTracker = VelocityTracker()
    velocityTracker.resetTracking()
    velocityTracker.addPosition(downTimeMs, startPosition)

    var horizontallyClaimed = false
    var lastPosition = startPosition
    val horizontalClaimSlop = touchSlop * 1.1f

    fun resolveSwipe(endPosition: Offset): ArtworkGestureOutcome {
        val velocity = velocityTracker.calculateVelocity()
        val direction = resolveArtworkSwipe(
            totalDxPx = endPosition.x - startPosition.x,
            totalDyPx = endPosition.y - startPosition.y,
            velocityXPxPerSec = velocity.x,
            velocityYPxPerSec = velocity.y,
            artworkWidthPx = widthProvider(),
            density = density,
        )
        if (direction == null) {
            onHorizontalDragCancelled()
            return ArtworkGestureOutcome.None
        }
        return ArtworkGestureOutcome.Swipe(direction, velocity.x)
    }

    var horizontalDragOriginX = 0f

    while (true) {
        val event = awaitPointerEvent()
        val change = event.changes.firstOrNull { it.id == pointerId }
        if (change == null) {
            return if (horizontallyClaimed) resolveSwipe(lastPosition) else ArtworkGestureOutcome.None
        }

        val position = change.position
        velocityTracker.addPosition(change.uptimeMillis, position)

        if (!change.pressed) {
            lastPosition = position
            val durationMs = change.uptimeMillis - downTimeMs
            val totalTravel = (position - startPosition).getDistance()

            if (horizontallyClaimed) {
                if (!change.isConsumed) change.consume()
                return resolveSwipe(position)
            }
            // Another gesture (e.g. the root vertical drag-to-collapse) owns this pointer.
            if (change.isConsumed) return ArtworkGestureOutcome.None

            if (durationMs > longPressTimeoutMs) {
                // Long press without movement: never treat as a tap or a swipe.
                return ArtworkGestureOutcome.None
            }
            if (totalTravel <= touchSlop) {
                change.consume()
                return ArtworkGestureOutcome.Tap(change.uptimeMillis, position)
            }
            return resolveSwipe(position)
        }

        // Pointer is still down.
        if (change.isConsumed) {
            // Claimed by a parent/system gesture (e.g. vertical drag-to-collapse or a system
            // gesture). If we already claimed the horizontal drag, release the carousel before
            // abandoning the pointer stream; returning without this left the cover frozen at its
            // last drag offset.
            if (horizontallyClaimed) onHorizontalDragCancelled()
            return ArtworkGestureOutcome.None
        }

        lastPosition = position
        val dx = position.x - startPosition.x
        val dy = position.y - startPosition.y

        if (!horizontallyClaimed && abs(dx) > horizontalClaimSlop && abs(dx) >= abs(dy) * 1.2f) {
            horizontallyClaimed = true
            // Start 1:1 tracking from the claim point instead of reporting the full distance
            // including the ~10 dp touch slop, which made the cover jump on drag start.
            horizontalDragOriginX = position.x
        }
        if (horizontallyClaimed) {
            // Claim the gesture once it is clearly horizontal so no parent gesture competes with it,
            // and stream the live offset to the interactive cover carousel preview.
            change.consume()
            val width = widthProvider()
            if (width > 0f) {
                val dragDx = position.x - horizontalDragOriginX
                onHorizontalDrag((dragDx / width).coerceIn(-1.5f, 1.5f))
            }
        }
    }
}
