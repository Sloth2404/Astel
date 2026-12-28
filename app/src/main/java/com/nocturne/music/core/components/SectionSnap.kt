package com.nocturne.music.core.components

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.DecayAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.calculateTargetValue
import androidx.compose.animation.core.spring
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.TargetedFlingBehavior
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.sign
import kotlin.math.sqrt

/**
 * Smart vertical section scroll snapping for lazily stacked section screens.
 *
 * A section is a vertically stacked content block. When the user finishes a vertical fling, the
 * list settles at the start of a section boundary instead of resting halfway between two blocks:
 *  - a flick settles at the beginning of the next section (or the previous one when scrolling up),
 *  - quick flicks can skip multiple sections naturally, following the natural decay landing point,
 *  - slow drags released with little velocity settle at the closest section boundary,
 *  - sections taller than the viewport stay freely scrollable: a fling that would naturally land
 *    deep inside a tall section is left to decay naturally (no trapping), while landings near a
 *    section edge still settle onto that boundary.
 *
 * Snapping is applied only to the vertical [LazyListState] of a [LazyColumn]. Horizontal rows,
 * pagers and nested scroll containers inside a section keep their own physics untouched.
 */

fun interface SectionStartSelector {
    fun isSectionStart(index: Int, key: Any?): Boolean

    companion object {
        /** Every lazy item starts a section. */
        val AllItems: SectionStartSelector = SectionStartSelector { _, _ -> true }

        fun keys(vararg keys: String): SectionStartSelector {
            val set = keys.toSet()
            return SectionStartSelector { _, key -> key in set }
        }

        fun keyPrefixes(vararg prefixes: String): SectionStartSelector {
            val list = prefixes.toList()
            return SectionStartSelector { _, key -> key is String && list.any { key.startsWith(it) } }
        }
    }
}

@Immutable
internal data class SectionSnapConfig(
    val minFlingVelocityPx: Float,
    val tallSectionFraction: Float = 0.85f,
    val tallEdgeSnapZonePx: Float,
    val boundaryEpsilonPx: Float = 0.5f,
    val brakeFactor: Float = 1.5f,
    /** Let natural decay finish when it would stop within this fraction of the target distance. */
    val decayFinishGapFraction: Float = 0.2f,
) {
    companion object {
        fun fromDensity(density: Density): SectionSnapConfig = with(density) {
            SectionSnapConfig(
                minFlingVelocityPx = 400.dp.toPx(),
                tallEdgeSnapZonePx = 44.dp.toPx(),
                boundaryEpsilonPx = 0.5f,
            )
        }
    }
}

/**
 * A section start boundary expressed in the scroll-offset coordinate space of the list viewport:
 * [start] is the signed distance (px) from the current rest line to the section start
 * (positive = below/ahead, needs a forward scroll to reach; negative = above/behind).
 * [height] is the distance from this section start to the next section start (including item
 * spacing), or [Float.POSITIVE_INFINITY] when the extent is not known yet.
 */
internal data class SectionSnapBoundary(
    val index: Int,
    val start: Float,
    val height: Float,
)

internal sealed interface SectionSnapDecision {
    /** Leave the fling to natural decay (free scrolling inside a tall section). */
    data object Free : SectionSnapDecision

    /** Settle at the section start at [targetStart] (signed px from current rest line). */
    data class Snap(val targetIndex: Int, val targetStart: Float) : SectionSnapDecision
}

internal sealed interface FlingAction {
    /** Keep running the natural decay. */
    data object Continue : FlingAction

    /** The list is already aligned on the chosen boundary; stop where it is. */
    data object StopAtRest : FlingAction

    /** Settle on the boundary at [targetDistance] (signed px from the current rest line). */
    data class SnapNow(val targetIndex: Int, val targetDistance: Float) : FlingAction
}

internal object SectionSnapPlanner {
    private const val EPS = 0.5f

    /**
     * Decides what the fling should do next given the geometry around the current position and
     * the remaining natural decay from the current velocity.
     */
    fun nextAction(
        boundaries: List<SectionSnapBoundary>,
        velocity: Float,
        remainingDecay: Float,
        viewportStart: Float,
        viewportEnd: Float,
        viewportHeightPx: Float,
        config: SectionSnapConfig,
        omega: Float,
    ): FlingAction {
        // Plan only once the natural landing point is inside the laid-out viewport so that the
        // geometry around the landing point is measured rather than estimated.
        if (remainingDecay < viewportStart - 0.5f || remainingDecay > viewportEnd + 0.5f) {
            return FlingAction.Continue
        }
        val decision = plan(
            boundaries = boundaries,
            velocity = velocity,
            landingDistance = remainingDecay,
            viewportHeightPx = viewportHeightPx,
            config = config,
        )
        if (decision !is SectionSnapDecision.Snap) return FlingAction.Continue

        val targetDistance = decision.targetStart
        if (abs(targetDistance) <= config.boundaryEpsilonPx) {
            return if (abs(velocity) <= config.minFlingVelocityPx) {
                FlingAction.StopAtRest
            } else {
                FlingAction.Continue
            }
        }

        val sameDirection = velocity == 0f || sign(targetDistance) == sign(velocity)
        if (!sameDirection) {
            // Low-velocity release where the closest boundary lies opposite to the release
            // direction: the snap spring pulls the list back directly.
            return FlingAction.SnapNow(decision.targetIndex, targetDistance)
        }

        val absRemaining = abs(remainingDecay)
        val absTarget = abs(targetDistance)
        if (absRemaining <= absTarget + 0.5f) {
            val gap = absTarget - absRemaining
            if (gap <= config.decayFinishGapFraction * absTarget) {
                // Natural decay stops close enough to the boundary: let it finish naturally and
                // settle the small residual after it comes to rest.
                return FlingAction.Continue
            }
            // Natural decay cannot reach the boundary on its own: start the snap spring now,
            // continuing smoothly from the current decay velocity.
            return FlingAction.SnapNow(decision.targetIndex, targetDistance)
        }

        // The decay will pass the boundary: hand off once the remaining distance is small enough
        // for the critically damped spring to settle without overshooting.
        val brakeDistance = config.brakeFactor * abs(velocity) / omega
        if (absTarget <= brakeDistance) {
            return FlingAction.SnapNow(decision.targetIndex, targetDistance)
        }
        return FlingAction.Continue
    }

    /**
     * Chooses the section boundary a fling should settle on.
     *
     * @param boundaries tracked section starts, sorted ascending by [SectionSnapBoundary.start].
     * @param velocity fling velocity in px/s (positive = scrolling forward/down the list).
     * @param landingDistance signed distance (px) from the current rest line to where the natural
     *   decay would stop (i.e. the remaining decay distance from the current velocity).
     */
    fun plan(
        boundaries: List<SectionSnapBoundary>,
        velocity: Float,
        landingDistance: Float,
        viewportHeightPx: Float,
        config: SectionSnapConfig,
    ): SectionSnapDecision {
        if (boundaries.isEmpty() || viewportHeightPx <= 0f || landingDistance.isNaN()) {
            return SectionSnapDecision.Free
        }
        val tallThreshold = config.tallSectionFraction * viewportHeightPx
        val absVelocity = abs(velocity)
        val highVelocity = absVelocity >= config.minFlingVelocityPx
        val dir = when {
            velocity > 0f -> 1
            velocity < 0f -> -1
            else -> 0
        }

        // The closest boundary strictly in the direction of travel from the current rest line.
        // A directional fling must advance at least to this boundary, which guarantees an upward
        // swipe settles on the next section start and a downward swipe on the previous one, while
        // still allowing landings further ahead to settle on the boundary nearest to them.
        val directionalLimit: Float? = when (dir) {
            1 -> boundaries.firstOrNull { it.start > config.boundaryEpsilonPx }?.start
            -1 -> boundaries.lastOrNull { it.start < -config.boundaryEpsilonPx }?.start
            else -> null
        }
        fun allowedInDirection(start: Float): Boolean = when (dir) {
            1 -> directionalLimit != null && start >= directionalLimit - EPS
            -1 -> directionalLimit != null && start <= directionalLimit + EPS
            else -> true
        }

        // Locate the section containing the natural landing point.
        var landingSection = -1
        for (i in boundaries.indices) {
            if (boundaries[i].start <= landingDistance + EPS) landingSection = i else break
        }

        if (landingSection < 0) {
            // The landing point sits before every known boundary: the containing section's start
            // is off-screen / unknown, so treat it as a tall free-scroll region and only catch the
            // landing when it is near the next known section start.
            val next = boundaries.firstOrNull { it.start > landingDistance } ?: return SectionSnapDecision.Free
            if (next.start - landingDistance > config.tallEdgeSnapZonePx) return SectionSnapDecision.Free
            if (highVelocity && !allowedInDirection(next.start)) return SectionSnapDecision.Free
            return settle(next)
        }

        val section = boundaries[landingSection]
        val isTall = section.height > tallThreshold
        if (isTall) {
            val edgeCandidates = ArrayList<SectionSnapBoundary>(2)
            if (landingDistance - section.start <= config.tallEdgeSnapZonePx) {
                edgeCandidates.add(section)
            }
            if (section.height.isFinite()) {
                val next = boundaries.getOrNull(landingSection + 1)
                if (next != null && next.start > section.start &&
                    next.start - landingDistance <= config.tallEdgeSnapZonePx
                ) {
                    edgeCandidates.add(next)
                }
            }
            if (edgeCandidates.isEmpty()) return SectionSnapDecision.Free
            val candidates = if (highVelocity) {
                edgeCandidates.filter { allowedInDirection(it.start) }
            } else {
                edgeCandidates
            }
            if (candidates.isEmpty()) return SectionSnapDecision.Free
            return settle(nearest(candidates, landingDistance, dir))
        }

        // Short section: it fits comfortably in the viewport, so snapping to a boundary is safe.
        if (highVelocity) {
            // High-velocity fling: settle at the boundary in the direction of travel that is
            // closest to the natural landing point. Quick flicks can skip several sections.
            val candidates = boundaries.filter { allowedInDirection(it.start) }
            if (candidates.isEmpty()) return SectionSnapDecision.Free
            return settle(nearest(candidates, landingDistance, dir))
        }

        // Low-velocity release: settle at the closest boundary (ties favour the drag direction).
        val chosen = nearest(boundaries, landingDistance, dir)
        return SectionSnapDecision.Snap(targetIndex = chosen.index, targetStart = chosen.start)
    }

    private fun settle(boundary: SectionSnapBoundary): SectionSnapDecision =
        SectionSnapDecision.Snap(targetIndex = boundary.index, targetStart = boundary.start)

    private fun nearest(
        candidates: List<SectionSnapBoundary>,
        landingDistance: Float,
        dir: Int,
    ): SectionSnapBoundary {
        var best = candidates[0]
        var bestScore = abs(best.start - landingDistance)
        for (i in 1 until candidates.size) {
            val candidate = candidates[i]
            val score = abs(candidate.start - landingDistance)
            if (score < bestScore - EPS) {
                best = candidate
                bestScore = score
            } else if (abs(score - bestScore) <= EPS) {
                // Tie: bias toward the direction of travel, otherwise stay closest to rest.
                best = when {
                    dir > 0 && candidate.start > best.start -> candidate
                    dir < 0 && candidate.start < best.start -> candidate
                    dir == 0 && abs(candidate.start) < abs(best.start) -> candidate
                    else -> best
                }
                bestScore = abs(best.start - landingDistance)
            }
        }
        return best
    }
}

/**
 * Remembers a [TargetedFlingBehavior] that performs smart vertical section snapping on
 * [listState]. Pass it as the `flingBehavior` of a [androidx.compose.foundation.lazy.LazyColumn].
 *
 * @param sectionStarts selects which lazy items begin a section. Item 0 is always treated as a
 *   section start so the top of the list is a valid snap point.
 */
@Composable
fun rememberSectionSnapFlingBehavior(
    listState: LazyListState,
    sectionStarts: SectionStartSelector = SectionStartSelector.AllItems,
): TargetedFlingBehavior {
    val density = LocalDensity.current
    val config = remember(density) { SectionSnapConfig.fromDensity(density) }
    val decaySpec = rememberSplineBasedDecay<Float>()
    val tracker = remember(listState, sectionStarts) {
        SectionBoundaryTracker(
            selector = sectionStarts,
            allItems = sectionStarts === SectionStartSelector.AllItems,
        )
    }
    // Keep boundary positions tracked while the user drags, scrolls programmatically or stays idle
    // so that the fling planner has accurate geometry even for boundaries scrolled off-screen.
    LaunchedEffect(listState, tracker) {
        snapshotFlow { listState.layoutInfo }.collect { info ->
            tracker.sync(info)
        }
    }
    return remember(listState, tracker, config, decaySpec) {
        SectionSnapFlingBehavior(
            listState = listState,
            decaySpec = decaySpec,
            snapSpec = spring(stiffness = Spring.StiffnessMediumLow),
            config = config,
            tracker = tracker,
        )
    }
}

/**
 * Tracks positions of section-start boundaries relative to the current scroll position.
 * Positions are kept up to date across layout changes by shifting tracked entries by the scroll
 * delta derived from items visible in both the previous and the current layout pass.
 */
internal class SectionBoundaryTracker(
    private val selector: SectionStartSelector,
    private val allItems: Boolean,
) {
    private class Entry(
        val index: Int,
        val key: Any?,
        var start: Float,
        var size: Float,
    )

    private data class VisibleRef(val index: Int, val key: Any?, val offset: Float)

    private val entries = HashMap<Int, Entry>()
    private var lastVisible: List<VisibleRef> = emptyList()
    private var lastSpacing = 0f
    private var lastTotalCount = 0

    fun sync(layoutInfo: LazyListLayoutInfo) {
        val visible = layoutInfo.visibleItemsInfo
        lastSpacing = layoutInfo.mainAxisItemSpacing.toFloat()
        lastTotalCount = layoutInfo.totalItemsCount
        if (visible.isEmpty()) {
            entries.clear()
            lastVisible = emptyList()
            return
        }

        // Derive the scroll delta since the previous sync from a common visible item.
        var delta: Float? = null
        val prev = lastVisible
        var i = 0
        var j = 0
        while (i < prev.size && j < visible.size) {
            val p = prev[i]
            val c = visible[j]
            if (p.index == c.index) {
                if (p.key == c.key) {
                    delta = p.offset - c.offset.toFloat()
                    break
                }
                i++
                j++
            } else if (p.index < c.index) {
                i++
            } else {
                j++
            }
        }

        if (delta == null) {
            entries.clear()
        } else if (delta != 0f) {
            for (entry in entries.values) {
                entry.start -= delta
            }
        }

        // Refresh tracked boundaries with exact values from the visible items.
        for (c in visible) {
            val isBoundary = c.index == 0 || selector.isSectionStart(c.index, c.key)
            if (!isBoundary) {
                entries.remove(c.index)
                continue
            }
            val existing = entries[c.index]
            if (existing != null && existing.key == c.key) {
                existing.start = c.offset.toFloat()
                existing.size = c.size.toFloat()
            } else {
                entries[c.index] = Entry(c.index, c.key, c.offset.toFloat(), c.size.toFloat())
            }
        }

        // Drop boundaries that are too far away to influence the next fling.
        val viewportStart = layoutInfo.viewportStartOffset.toFloat()
        val viewportEnd = layoutInfo.viewportEndOffset.toFloat()
        val viewportHeight = layoutInfo.viewportSize.height.toFloat()
        val pruneBehind = viewportStart - viewportHeight * 3f
        val pruneAhead = viewportEnd + viewportHeight * 2f
        if (entries.isNotEmpty()) {
            val iterator = entries.values.iterator()
            while (iterator.hasNext()) {
                val start = iterator.next().start
                if (start < pruneBehind || start > pruneAhead) iterator.remove()
            }
        }

        lastVisible = visible.map { VisibleRef(it.index, it.key, it.offset.toFloat()) }
    }

    fun startForIndex(index: Int): Float? = entries[index]?.start

    /** Builds the sorted boundary list with section heights for the snap planner. */
    fun boundaries(): List<SectionSnapBoundary> {
        if (entries.isEmpty()) return emptyList()
        val sorted = entries.values.sortedBy { it.start }
        val result = ArrayList<SectionSnapBoundary>(sorted.size)
        for (i in sorted.indices) {
            val e = sorted[i]
            val next = sorted.getOrNull(i + 1)
            val height = when {
                allItems && e.size > 0f -> {
                    if (e.index == lastTotalCount - 1) e.size else e.size + lastSpacing
                }
                next != null && next.index > e.index && next.start > e.start -> next.start - e.start
                e.index == lastTotalCount - 1 && e.size > 0f -> e.size
                else -> Float.POSITIVE_INFINITY
            }
            result.add(SectionSnapBoundary(e.index, e.start, height))
        }
        return result
    }
}

private class SectionSnapFlingBehavior(
    private val listState: LazyListState,
    private val decaySpec: DecayAnimationSpec<Float>,
    private val snapSpec: androidx.compose.animation.core.AnimationSpec<Float>,
    private val config: SectionSnapConfig,
    private val tracker: SectionBoundaryTracker,
) : TargetedFlingBehavior {

    private val omega: Float
        get() = sqrt(Spring.StiffnessMediumLow)

    override suspend fun ScrollScope.performFling(
        initialVelocity: Float,
        onRemainingDistanceUpdated: (Float) -> Unit,
    ): Float {
        if (initialVelocity == 0f || !initialVelocity.isFinite()) return 0f
        return performSnapFling(initialVelocity)
    }

    private suspend fun ScrollScope.performSnapFling(initialVelocity: Float): Float {
        val initialLayout = listState.layoutInfo
        if (initialLayout.visibleItemsInfo.isEmpty() || initialLayout.reverseLayout) {
            return runPlainDecay(initialVelocity)
        }
        tracker.sync(initialLayout)

        var handoffTargetIndex = -1
        var handoffVelocity = initialVelocity
        var handoffFallbackDistance = 0f

        // Fast path: the natural landing point is already inside the viewport, so the target can
        // be planned immediately (covers low-velocity releases and gentle flicks).
        val initialRemaining = decaySpec.calculateTargetValue(
            initialValue = 0f,
            initialVelocity = initialVelocity,
        )
        when (val action = evaluate(initialVelocity, initialRemaining)) {
            FlingAction.StopAtRest -> return 0f
            is FlingAction.SnapNow -> {
                handoffTargetIndex = action.targetIndex
                handoffFallbackDistance = action.targetDistance
            }
            FlingAction.Continue -> Unit
        }

        var decayHitBound = false
        var finishedAtRest = false

        if (handoffTargetIndex < 0) {
            val decayState = AnimationState(initialValue = 0f, initialVelocity = initialVelocity)
            var lastValue = 0f
            decayState.animateDecay(decaySpec, sequentialAnimation = decayState.velocity != 0f) {
                val delta = value - lastValue
                lastValue = value
                if (delta == 0f) return@animateDecay
                val consumed = scrollBy(delta)
                if (abs(delta - consumed) > 0.5f) {
                    decayHitBound = true
                    cancelAnimation()
                    return@animateDecay
                }
                val remaining = decaySpec.calculateTargetValue(
                    initialValue = 0f,
                    initialVelocity = velocity,
                )
                when (val action = evaluate(velocity, remaining)) {
                    FlingAction.Continue -> Unit
                    FlingAction.StopAtRest -> {
                        finishedAtRest = true
                        cancelAnimation()
                    }
                    is FlingAction.SnapNow -> {
                        handoffTargetIndex = action.targetIndex
                        handoffFallbackDistance = action.targetDistance
                        handoffVelocity = velocity
                        cancelAnimation()
                    }
                }
            }
            if (decayHitBound) {
                // Let remaining momentum flow into the elastic overscroll effect.
                return decayState.velocity
            }
        }

        if (finishedAtRest) return 0f
        if (handoffTargetIndex < 0) {
            // The natural decay came to rest. Give the planner a final chance to settle a small
            // residual gap to the boundary (or leave the list resting inside a tall section).
            tracker.sync(listState.layoutInfo)
            when (val restAction = evaluate(velocity = 0f, remainingDecay = 0f)) {
                FlingAction.StopAtRest, FlingAction.Continue -> return 0f
                is FlingAction.SnapNow -> {
                    handoffTargetIndex = restAction.targetIndex
                    handoffFallbackDistance = restAction.targetDistance
                    handoffVelocity = 0f
                }
            }
        }

        // Settle onto the target boundary with a critically damped snap spring that continues from
        // the velocity reached at the end of the decay.
        tracker.sync(listState.layoutInfo)
        val targetDistance = tracker.startForIndex(handoffTargetIndex) ?: handoffFallbackDistance
        return runSnapSpring(handoffVelocity, targetDistance)
    }

    private fun evaluate(velocity: Float, remainingDecay: Float): FlingAction {
        val layoutInfo = listState.layoutInfo
        if (layoutInfo.visibleItemsInfo.isEmpty() || layoutInfo.reverseLayout) {
            return FlingAction.Continue
        }
        tracker.sync(layoutInfo)
        val viewportHeight = layoutInfo.viewportSize.height.toFloat()
        if (viewportHeight <= 0f) return FlingAction.Continue
        return SectionSnapPlanner.nextAction(
            boundaries = tracker.boundaries(),
            velocity = velocity,
            remainingDecay = remainingDecay,
            viewportStart = layoutInfo.viewportStartOffset.toFloat(),
            viewportEnd = layoutInfo.viewportEndOffset.toFloat(),
            viewportHeightPx = viewportHeight,
            config = config,
            omega = omega,
        )
    }

    private suspend fun ScrollScope.runSnapSpring(
        initialVelocity: Float,
        targetDistance: Float,
    ): Float {
        if (abs(targetDistance) <= 0.5f && abs(initialVelocity) <= 50f) return 0f
        val state = AnimationState(initialValue = 0f, initialVelocity = initialVelocity)
        var consumedTotal = 0f
        var cancelled = false
        state.animateTo(
            targetValue = targetDistance,
            animationSpec = snapSpec,
            sequentialAnimation = initialVelocity != 0f,
        ) {
            val delta = value - consumedTotal
            val consumed = scrollBy(delta)
            consumedTotal += consumed
            if (abs(delta - consumed) > 0.5f) {
                cancelled = true
                cancelAnimation()
            }
        }
        val remaining = targetDistance - consumedTotal
        return if (cancelled || abs(remaining) > 0.5f) state.velocity else 0f
    }

    private suspend fun ScrollScope.runPlainDecay(initialVelocity: Float): Float {
        val state = AnimationState(initialValue = 0f, initialVelocity = initialVelocity)
        var lastValue = 0f
        var hitBound = false
        state.animateDecay(decaySpec, sequentialAnimation = state.velocity != 0f) {
            val delta = value - lastValue
            lastValue = value
            if (delta == 0f) return@animateDecay
            val consumed = scrollBy(delta)
            if (abs(delta - consumed) > 0.5f) {
                hitBound = true
                cancelAnimation()
            }
        }
        return if (hitBound) state.velocity else 0f
    }
}
