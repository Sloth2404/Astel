package com.nocturne.music.core.artwork

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ArtworkCrossfadeStateTest {

    private data class Art(val id: String, val rev: Int = 1)

    private val identity: (Art) -> String = { it.id }

    @Test
    fun initialArtworkSnapsInWithoutAwaitingACrossfade() {
        val decision = resolveArtworkCrossfade(
            current = ArtworkCrossfadeLayers(),
            next = Art("a"),
            identityOf = identity,
        )
        assertEquals(ArtworkCrossfadeLayers(shown = Art("a"), incoming = null), decision.layers)
        assertEquals(ArtworkFadeDirective.SNAP_VISIBLE, decision.fadeDirective)
    }

    @Test
    fun loadingNextTrackRetainsThePreviousArtwork() {
        val current = ArtworkCrossfadeLayers(shown = Art("a"))
        val decision = resolveArtworkCrossfade(current, next = null, identityOf = identity)
        assertEquals(current, decision.layers)
        assertEquals(ArtworkFadeDirective.NONE, decision.fadeDirective)
    }

    @Test
    fun distinctNextArtworkCrossfadesOverRetainedPreviousArtwork() {
        val decision = resolveArtworkCrossfade(
            current = ArtworkCrossfadeLayers(shown = Art("a")),
            next = Art("b"),
            identityOf = identity,
        )
        assertEquals(ArtworkCrossfadeLayers(shown = Art("a"), incoming = Art("b")), decision.layers)
        assertEquals(ArtworkFadeDirective.START_INCOMING_FROM_ZERO, decision.fadeDirective)
    }

    @Test
    fun carouselHandoffSnapReplacesImmediatelyWithNoCrossfade() {
        val decision = resolveArtworkCrossfade(
            current = ArtworkCrossfadeLayers(shown = Art("a"), incoming = Art("b")),
            next = Art("c"),
            identityOf = identity,
            snap = true,
        )
        assertEquals(ArtworkCrossfadeLayers(shown = Art("c"), incoming = null), decision.layers)
        assertEquals(ArtworkFadeDirective.SNAP_VISIBLE, decision.fadeDirective)
    }

    @Test
    fun unavailableTrackClearsLayersSoPlaceholderCanBeShown() {
        val decision = resolveArtworkCrossfade(
            current = ArtworkCrossfadeLayers(shown = Art("a"), incoming = Art("b")),
            next = Art("c"),
            identityOf = identity,
            unavailable = true,
        )
        assertEquals(ArtworkCrossfadeLayers<Art>(), decision.layers)
        assertEquals(ArtworkFadeDirective.SNAP_VISIBLE, decision.fadeDirective)
    }

    @Test
    fun sharperSameIdentityDecodeReplacesShownSilently() {
        val decision = resolveArtworkCrossfade(
            current = ArtworkCrossfadeLayers(shown = Art("a", rev = 1)),
            next = Art("a", rev = 2),
            identityOf = identity,
        )
        assertEquals(ArtworkCrossfadeLayers(shown = Art("a", rev = 2), incoming = null), decision.layers)
        assertEquals(ArtworkFadeDirective.NONE, decision.fadeDirective)
    }

    @Test
    fun sharperDecodeOfIncomingUpdatesBitmapWithoutRestartingTheFade() {
        val decision = resolveArtworkCrossfade(
            current = ArtworkCrossfadeLayers(shown = Art("a"), incoming = Art("b", rev = 1)),
            next = Art("b", rev = 2),
            identityOf = identity,
        )
        assertEquals(
            ArtworkCrossfadeLayers(shown = Art("a"), incoming = Art("b", rev = 2)),
            decision.layers,
        )
        assertEquals(ArtworkFadeDirective.KEEP_RUNNING, decision.fadeDirective)
    }

    @Test
    fun returningToShownIdentityCancelsInFlightCrossfadeToAnotherTrack() {
        val decision = resolveArtworkCrossfade(
            current = ArtworkCrossfadeLayers(shown = Art("a"), incoming = Art("b")),
            next = Art("a", rev = 2),
            identityOf = identity,
        )
        assertEquals(ArtworkCrossfadeLayers(shown = Art("a", rev = 2), incoming = null), decision.layers)
        assertEquals(ArtworkFadeDirective.SNAP_VISIBLE, decision.fadeDirective)
    }

    @Test
    fun rapidSwitchMidFadePromotesTheMoreVisibleLayerAsNewBase() {
        val shown = Art("a")
        val incoming = Art("b")

        val early = resolveArtworkCrossfade(
            current = ArtworkCrossfadeLayers(shown = shown, incoming = incoming),
            next = Art("c"),
            identityOf = identity,
            incomingProgress = 0.25f,
        )
        assertEquals(ArtworkCrossfadeLayers(shown = shown, incoming = Art("c")), early.layers)
        assertEquals(ArtworkFadeDirective.START_INCOMING_FROM_ZERO, early.fadeDirective)

        val late = resolveArtworkCrossfade(
            current = ArtworkCrossfadeLayers(shown = shown, incoming = incoming),
            next = Art("c"),
            identityOf = identity,
            incomingProgress = 0.75f,
        )
        assertEquals(ArtworkCrossfadeLayers(shown = incoming, incoming = Art("c")), late.layers)
        assertEquals(ArtworkFadeDirective.START_INCOMING_FROM_ZERO, late.fadeDirective)
    }

    @Test
    fun unavailableClearsAnyIncomingLayerEvenWhenNextIsNull() {
        val decision = resolveArtworkCrossfade(
            current = ArtworkCrossfadeLayers(shown = Art("a"), incoming = Art("b")),
            next = null,
            identityOf = identity,
            unavailable = true,
        )
        assertNull(decision.layers.shown)
        assertNull(decision.layers.incoming)
    }
}
