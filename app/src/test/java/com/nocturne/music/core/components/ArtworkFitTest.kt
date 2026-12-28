package com.nocturne.music.core.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Now Playing album artwork must always be fully visible: contained (Fit) inside the artwork
 * area, centered, aspect ratio preserved, never cropped or stretched.
 */
class ArtworkFitTest {

    private fun assertNoCrop(viewW: Float, viewH: Float, srcW: Float, srcH: Float) {
        val fit = computeArtworkContainGeometry(srcW, srcH, viewW, viewH)
        assertTrue("drawWidth ${fit.drawWidth} exceeds view $viewW", fit.drawWidth <= viewW + 0.01f)
        assertTrue("drawHeight ${fit.drawHeight} exceeds view $viewH", fit.drawHeight <= viewH + 0.01f)
        // Whole image stays inside the view bounds.
        assertTrue(fit.offsetX >= -0.01f)
        assertTrue(fit.offsetY >= -0.01f)
        assertTrue(fit.offsetX + fit.drawWidth <= viewW + 0.01f)
        assertTrue(fit.offsetY + fit.drawHeight <= viewH + 0.01f)
        // Original aspect ratio is preserved exactly.
        assertEquals(srcW / srcH, fit.drawWidth / fit.drawHeight, 1e-4f)
    }

    @Test
    fun squareCoverFillsSquareCardExactly() {
        val fit = computeArtworkContainGeometry(1000f, 1000f, 400f, 400f)
        assertEquals(0.4f, fit.scale, 1e-5f)
        assertEquals(400f, fit.drawWidth, 1e-3f)
        assertEquals(400f, fit.drawHeight, 1e-3f)
        assertEquals(0f, fit.offsetX, 1e-3f)
        assertEquals(0f, fit.offsetY, 1e-3f)
    }

    @Test
    fun squareCoverInWideBoxFitsHeightAndCentersHorizontally() {
        // Expanded/immersive landscape area: 1000x400 box with a square cover -> 400x400 centered.
        val fit = computeArtworkContainGeometry(1000f, 1000f, 1000f, 400f)
        assertEquals(0.4f, fit.scale, 1e-5f)
        assertEquals(400f, fit.drawWidth, 1e-3f)
        assertEquals(400f, fit.drawHeight, 1e-3f)
        assertEquals(300f, fit.offsetX, 1e-3f)
        assertEquals(0f, fit.offsetY, 1e-3f)
        assertNoCrop(1000f, 400f, 1000f, 1000f)
    }

    @Test
    fun squareCoverInTallBoxFitsWidthAndCentersVertically() {
        // Immersive portrait artwork area: 400x900 box with a square cover -> 400x400 centered.
        val fit = computeArtworkContainGeometry(1000f, 1000f, 400f, 900f)
        assertEquals(0.4f, fit.scale, 1e-5f)
        assertEquals(400f, fit.drawWidth, 1e-3f)
        assertEquals(400f, fit.drawHeight, 1e-3f)
        assertEquals(0f, fit.offsetX, 1e-3f)
        assertEquals(250f, fit.offsetY, 1e-3f)
        assertNoCrop(400f, 900f, 1000f, 1000f)
    }

    @Test
    fun widescreenCoverInSquareCardFitsWidthWithoutCroppingSides() {
        // 16:9 cover in a square card: width-limited, full cover visible, letterboxed vertically.
        val fit = computeArtworkContainGeometry(1600f, 900f, 400f, 400f)
        assertEquals(0.25f, fit.scale, 1e-5f)
        assertEquals(400f, fit.drawWidth, 1e-3f)
        assertEquals(225f, fit.drawHeight, 1e-3f)
        assertEquals(0f, fit.offsetX, 1e-3f)
        assertEquals(87.5f, fit.offsetY, 1e-3f)
        assertNoCrop(400f, 400f, 1600f, 900f)
    }

    @Test
    fun portraitCoverInSquareCardFitsHeightWithoutCroppingTopOrBottom() {
        val fit = computeArtworkContainGeometry(900f, 1600f, 400f, 400f)
        assertEquals(0.25f, fit.scale, 1e-5f)
        assertEquals(225f, fit.drawWidth, 1e-3f)
        assertEquals(400f, fit.drawHeight, 1e-3f)
        assertEquals(87.5f, fit.offsetX, 1e-3f)
        assertEquals(0f, fit.offsetY, 1e-3f)
        assertNoCrop(400f, 400f, 900f, 1600f)
    }

    @Test
    fun containIsAlwaysNoCropAcrossCommonScreenShapesAndCoverRatios() {
        val views = listOf(320f to 480f, 1080f to 2340f, 2340f to 1080f, 600f to 600f, 900f to 350f)
        val sources = listOf(1f to 1f, 16f to 9f, 9f to 16f, 4f to 3f, 3f to 4f, 2.35f to 1f)
        for ((vw, vh) in views) {
            for ((sw, sh) in sources) {
                assertNoCrop(vw, vh, sw * 1000f, sh * 1000f)
            }
        }
    }

    @Test
    fun extraScaleOnlyZoomsAroundCenterForTransitionEffects() {
        val base = computeArtworkContainGeometry(1000f, 1000f, 400f, 900f)
        val zoomed = computeArtworkContainGeometry(1000f, 1000f, 400f, 900f, extraScale = 1.032f)
        assertEquals(base.scale * 1.032f, zoomed.scale, 1e-5f)
        // Still centered around the same point.
        assertEquals(200f, zoomed.offsetX + zoomed.drawWidth * 0.5f, 1e-3f)
        assertEquals(450f, zoomed.offsetY + zoomed.drawHeight * 0.5f, 1e-3f)
    }

    @Test
    fun horizontalTranslationShiftsTheCenteredResult() {
        val base = computeArtworkContainGeometry(1000f, 1000f, 400f, 400f)
        val shifted = computeArtworkContainGeometry(1000f, 1000f, 400f, 400f, translateX = -24f)
        assertEquals(base.offsetX - 24f, shifted.offsetX, 1e-4f)
        assertEquals(base.offsetY, shifted.offsetY, 1e-4f)
    }

    @Test
    fun degenerateSizesAreSafeAndStayFinite() {
        val fit = computeArtworkContainGeometry(0f, 0f, 0f, 0f)
        assertTrue(fit.scale.isFinite() && fit.scale > 0f)
        assertTrue(fit.drawWidth.isFinite() && fit.drawHeight.isFinite())
        assertTrue(fit.offsetX.isFinite() && fit.offsetY.isFinite())
        val negative = computeArtworkContainGeometry(-500f, -200f, -300f, -100f)
        assertTrue(negative.drawWidth > 0f && negative.drawHeight > 0f)
    }
}
