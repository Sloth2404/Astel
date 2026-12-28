package com.nocturne.music.features.player

/**
 * One album-cover slot shown by the interactive cover carousel (current track or a queue
 * neighbour preview).
 */
internal data class ArtworkCarouselSlot(
    val artworkUri: String?,
    val title: String,
    val trackId: String? = null,
    /** Index in the current playback queue (used to build a cover query only for visible neighbours). */
    val queueIndex: Int? = null,
    /** Per-track query used to resolve a validated square album cover for this preview slot. */
    val albumArtworkQuery: com.nocturne.music.core.artwork.AlbumArtworkRepository.Query? = null,
)

internal data class ArtworkCarouselNeighbors(
    val previous: ArtworkCarouselSlot? = null,
    val next: ArtworkCarouselSlot? = null,
)

internal object ArtworkCarouselSpec {
    /**
     * Visual gap between the centred cover and its adjacent preview covers, in dp.
     * Exact YouTube Music spacing: 68 px measured between the two artwork cards in a YouTube
     * Music Now Playing capture on this device's 705 px-wide (411 dp) screen = 39.7 dp -> 40 dp.
     */
    const val GAP_DP = 40f

    /** Time for the dragged cover + preview to settle into the neighbour slot after commit. */
    const val COMMIT_DURATION_MS = 300

    /** Time for an aborted swipe to spring/settle back to the current cover. */
    const val CANCEL_DURATION_MS = 240

    /** Artwork decode tier requested ahead of time for the off-screen neighbour previews. */
    const val PREVIEW_TARGET_PX = 544

    /**
     * Distance before a full page offset over which the outgoing live cover fades, hiding the tiny
     * edge sliver while keeping the cover fully visible for the whole drag.
     */
    const val EXIT_FADE_DP = 24f

    /**
     * Safety timeout for the real track swap to arrive after the commit slide has settled. The
     * target preview stays centred during this window so the live card can take over seamlessly.
     */
    const val COMMIT_HANDOFF_TIMEOUT_MS = 900L

}

/**
 * Left edge (px) of a neighbour preview card for [direction] (-1 = previous on the left,
 * +1 = next on the right) in the full-width carousel layer. The live cover occupies
 * `[paddingStartPx, paddingStartPx + cardWidthPx]`; both neighbours sit exactly [gapPx] away from
 * it so the previous and next gutters are identically sized (YouTube Music behaviour).
 */
internal fun artworkCarouselPreviewLeftPx(
    paddingStartPx: Float,
    cardWidthPx: Float,
    gapPx: Float,
    direction: Int,
): Float {
    val stepPx = cardWidthPx.coerceAtLeast(0f) + gapPx.coerceAtLeast(0f)
    return paddingStartPx + (if (direction < 0) -stepPx else stepPx)
}

/**
 * Normalised progress (0..1) of a release-anchored carousel slide that started at [startNs] and is
 * evaluated at a display frame timestamp ([frameTimeNanos], same timebase as `System.nanoTime()`).
 *
 * Anchoring the clock at the moment the finger lifts means the first VSYNC after release already
 * advances the cover by the real elapsed time - there is no animation start-time delay (which used
 * to freeze the cover for one frame right after release and read as a small hitch on 120 Hz).
 */
internal fun carouselSlideProgress(
    startNs: Long,
    frameTimeNanos: Long,
    durationMs: Int,
): Float {
    if (durationMs <= 0) return 1f
    val elapsedNs = (frameTimeNanos - startNs).coerceAtLeast(0L)
    return (elapsedNs / (durationMs * 1_000_000f)).coerceIn(0f, 1f)
}

/**
 * Offset (px) of an outgoing cover during a committed swipe slide.
 *
 * A cubic Hermite blend from the actual finger fling velocity ([flingVelocityPxPerSec]) to rest at
 * [targetPx]: the cover keeps the speed the finger had at release and decelerates smoothly to the
 * neighbour slot, instead of snapping to an arbitrary curve velocity. The velocity term is clamped
 * (k in 0..2) so the curve stays monotonic and never overshoots; with no fling velocity it
 * degrades to a smooth ease-in-out.
 */
internal fun carouselCommitOffsetPx(
    fromPx: Float,
    targetPx: Float,
    flingVelocityPxPerSec: Float,
    progress: Float,
): Float {
    val u = progress.coerceIn(0f, 1f)
    val delta = targetPx - fromPx
    if (delta == 0f || !delta.isFinite() || !fromPx.isFinite()) return targetPx
    val durationSec = ArtworkCarouselSpec.COMMIT_DURATION_MS / 1000f
    val rawK = if (flingVelocityPxPerSec.isFinite() && flingVelocityPxPerSec * delta > 0f) {
        flingVelocityPxPerSec * durationSec / delta
    } else 0f
    val k = rawK.coerceIn(0f, 2f)
    val u2 = u * u
    val u3 = u2 * u
    val smooth = 3f * u2 - 2f * u3
    val flingShape = u3 - 2f * u2 + u
    return fromPx + delta * (smooth + k * flingShape)
}

/**
 * Matches the live player track against a carousel preview slot. Prefers the stable [trackId] so
 * two tracks sharing the same album artwork are still distinguished; falls back to artwork/title
 * when either id is unavailable.
 */
/**
 * Whether a Previous-button press will move to the previous queue entry (and therefore can use
 * the rightward cover slide) rather than restarting the current track past 3 seconds. Mirrors
 * PlaybackController.skipToPrevious's button policy.
 */
internal fun shouldAnimatePreviousButtonSkip(positionMs: Long, isEngineCrossfading: Boolean): Boolean =
    !isEngineCrossfading && positionMs <= 3_000L && positionMs >= 0L

internal fun artworkCarouselSlotMatches(
    slot: ArtworkCarouselSlot,
    trackId: String?,
    artworkUri: String?,
    title: String,
): Boolean {
    if (!slot.trackId.isNullOrBlank() && !trackId.isNullOrBlank()) {
        return slot.trackId == trackId
    }
    // Metadata titles are copied verbatim from the queue item; artwork URIs may legitimately be
    // rewritten to a downloaded/local file variant by the playback resolver, so title is the
    // stable fallback when track ids are unavailable.
    if (slot.title.isNotBlank() && title.isNotBlank()) {
        return slot.title == title
    }
    return slot.artworkUri == artworkUri
}

/**
 * True when the committed swipe/button slide may hand the centre back to the live artwork card:
 * either the live track already matches the previewed [slot], or the outgoing track has been
 * replaced by a different live track (even if queue order/radio changed under the slide). The
 * second condition prevents a stale outgoing/frozen cover from lingering when the real next track
 * differs from the captured neighbour.
 */
internal fun artworkCarouselHandoffReady(
    slot: ArtworkCarouselSlot,
    trackId: String?,
    artworkUri: String?,
    title: String,
    outgoingTrackId: String?,
): Boolean {
    if (!outgoingTrackId.isNullOrBlank() && !trackId.isNullOrBlank() && trackId != outgoingTrackId) {
        return true
    }
    return artworkCarouselSlotMatches(slot, trackId, artworkUri, title)
}

/**
 * Resolves the queue neighbours of [currentIndex] in playback order for the swipe carousel.
 *
 * Wrapping mirrors Media3's playlist navigation: the previous entry at the start and the next
 * entry at the end only wrap around when repeat-all is active. Repeat-one is represented as
 * `repeatAll = false` here because manual skips still step to the adjacent queue entry.
 */
internal fun resolveArtworkCarouselNeighbors(
    items: List<ArtworkCarouselSlot>,
    currentIndex: Int,
    repeatAll: Boolean,
): ArtworkCarouselNeighbors {
    if (items.isEmpty() || currentIndex !in items.indices) {
        return ArtworkCarouselNeighbors()
    }
    val previousIndex = when {
        currentIndex > 0 -> currentIndex - 1
        repeatAll && items.size > 1 -> items.lastIndex
        else -> -1
    }
    val nextIndex = when {
        currentIndex < items.lastIndex -> currentIndex + 1
        repeatAll && items.size > 1 -> 0
        else -> -1
    }
    return ArtworkCarouselNeighbors(
        previous = items.getOrNull(previousIndex),
        next = items.getOrNull(nextIndex),
    )
}

/**
 * Clamps the carousel's horizontal drag offset to [-stepPx, +stepPx] and blocks dragging toward a
 * side that has no queued neighbour (e.g. the end of the queue with repeat off).
 */
internal fun clampArtworkCarouselOffsetPx(
    desiredOffsetPx: Float,
    stepPx: Float,
    hasPrevious: Boolean,
    hasNext: Boolean,
): Float {
    if (!desiredOffsetPx.isFinite() || stepPx <= 0f) return 0f
    return when {
        desiredOffsetPx < 0f -> if (hasNext) desiredOffsetPx.coerceAtLeast(-stepPx) else 0f
        desiredOffsetPx > 0f -> if (hasPrevious) desiredOffsetPx.coerceAtMost(stepPx) else 0f
        else -> 0f
    }
}

/**
 * Fades the live current-cover card out over the final [fadeDistancePx] before it reaches a full
 * page offset, hiding the tiny margin sliver that would otherwise remain visible at the screen
 * edge while the neighbour preview settles into the centre.
 */
internal fun currentArtworkExitAlpha(
    offsetPx: Float,
    stepPx: Float,
    fadeDistancePx: Float,
): Float {
    if (!offsetPx.isFinite() || stepPx <= 0f) return 1f
    val magnitude = kotlin.math.abs(offsetPx).coerceIn(0f, stepPx)
    val fade = fadeDistancePx.coerceAtLeast(0f).coerceAtMost(stepPx)
    if (fade <= 0f) return if (magnitude >= stepPx) 0f else 1f
    val fadeStart = stepPx - fade
    if (magnitude <= fadeStart) return 1f
    return ((stepPx - magnitude) / (stepPx - fadeStart)).coerceIn(0f, 1f)
}
