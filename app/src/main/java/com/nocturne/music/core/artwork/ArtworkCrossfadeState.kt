package com.nocturne.music.core.artwork

/**
 * Pure, framework-free state for the large player cover's retained previous artwork + one-shot
 * crossfade to the next ready bitmap.
 *
 * It is deliberately generic over the displayed item type so the retention / transition invariants
 * can be unit-tested on the JVM without Android bitmaps or Compose. The player passes its
 * canonical artwork identity as [ArtworkCrossfadeLayers.identityOf] and draws [shown] underneath
 * [incoming], fading the incoming layer from 0 -> 1 once.
 */
internal data class ArtworkCrossfadeLayers<T>(
    val shown: T? = null,
    val incoming: T? = null,
)

/** What the UI layer should do with its fade animation after a transition decision. */
internal enum class ArtworkFadeDirective {
    /** Leave the current fade animation untouched. */
    NONE,

    /** No crossfade: make the visible layer immediately opaque (initial paint, handoff snap). */
    SNAP_VISIBLE,

    /** Start (or restart) a crossfade for the new [ArtworkCrossfadeLayers.incoming] at alpha 0. */
    START_INCOMING_FROM_ZERO,

    /** A same-identity sharper decode replaced [ArtworkCrossfadeLayers.incoming]; keep fading. */
    KEEP_RUNNING,
}

internal data class ArtworkCrossfadeDecision<T>(
    val layers: ArtworkCrossfadeLayers<T>,
    val fadeDirective: ArtworkFadeDirective,
)

/**
 * Computes the next retained/crossfade layers when [next] becomes available (or `null` while the
 * next track is still resolving).
 *
 * Rules:
 *  - While [next] is null the previous visible artwork stays untouched (never a placeholder gap).
 *  - Only a genuinely [unavailable] track clears the layers (the player then draws its neutral
 *    placeholder).
 *  - A [snap] (carousel handoff, where the preview already showed the incoming cover) or the very
 *    first artwork replaces immediately with no crossfade.
 *  - A sharper decode of the SAME identity replaces [ArtworkCrossfadeLayers.shown] directly, or
 *    updates [ArtworkCrossfadeLayers.incoming] mid-fade without restarting the animation.
 *  - A distinct next identity keeps [ArtworkCrossfadeLayers.shown] on screen and moves the new
 *    bitmap into [ArtworkCrossfadeLayers.incoming] to crossfade over it.
 *  - If a third identity arrives mid-fade, the most-visible layer becomes the new outgoing base
 *    ([incomingProgress] >= 0.5 promotes the incoming layer) so the cover never jumps backwards to
 *    a cover the user can no longer see.
 */
internal fun <T> resolveArtworkCrossfade(
    current: ArtworkCrossfadeLayers<T>,
    next: T?,
    identityOf: (T) -> String,
    unavailable: Boolean = false,
    snap: Boolean = false,
    incomingProgress: Float = 0f,
): ArtworkCrossfadeDecision<T> {
    if (unavailable) {
        return ArtworkCrossfadeDecision(
            layers = ArtworkCrossfadeLayers(shown = null, incoming = null),
            fadeDirective = ArtworkFadeDirective.SNAP_VISIBLE,
        )
    }
    if (next == null) {
        return ArtworkCrossfadeDecision(current, ArtworkFadeDirective.NONE)
    }

    val shown = current.shown
    val incoming = current.incoming
    val nextIdentity = identityOf(next)

    if (snap || shown == null) {
        return ArtworkCrossfadeDecision(
            layers = ArtworkCrossfadeLayers(shown = next, incoming = null),
            fadeDirective = ArtworkFadeDirective.SNAP_VISIBLE,
        )
    }

    if (identityOf(shown) == nextIdentity) {
        // Same artwork identity: silently accept newer/sharper decodes. If a crossfade toward a
        // different identity was running, the user is now back on the shown artwork; cancel it.
        return ArtworkCrossfadeDecision(
            layers = ArtworkCrossfadeLayers(shown = next, incoming = null),
            fadeDirective = if (incoming != null) {
                ArtworkFadeDirective.SNAP_VISIBLE
            } else {
                ArtworkFadeDirective.NONE
            },
        )
    }

    if (incoming != null && identityOf(incoming) == nextIdentity) {
        // A sharper decode of the same incoming identity arrived mid-fade: swap the bitmap but let
        // the running alpha animation continue instead of restarting from 0.
        val updated = if (incoming == next) incoming else next
        return ArtworkCrossfadeDecision(
            layers = ArtworkCrossfadeLayers(shown = shown, incoming = updated),
            fadeDirective = if (updated == incoming) {
                ArtworkFadeDirective.NONE
            } else {
                ArtworkFadeDirective.KEEP_RUNNING
            },
        )
    }

    // A distinct artwork identity arrives. Retain the currently visible cover as the outgoing
    // layer and crossfade the new one over it. If another crossfade was already in progress,
    // promote whichever layer was more visible so the transition never jumps backwards.
    val outgoing = if (incoming != null && incomingProgress >= 0.5f) incoming else shown
    return ArtworkCrossfadeDecision(
        layers = ArtworkCrossfadeLayers(shown = outgoing, incoming = next),
        fadeDirective = ArtworkFadeDirective.START_INCOMING_FROM_ZERO,
    )
}
