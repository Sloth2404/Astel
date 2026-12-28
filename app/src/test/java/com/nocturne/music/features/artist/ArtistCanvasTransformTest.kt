package com.nocturne.music.features.artist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ArtistCanvasTransformTest {

    @Test
    fun squareMotionArtworkFillsSquareCoverWithoutCropOrZoom() {
        assertEquals(1f to 1f, computeArtistCanvasTransformScale(900f, 900f, 1f, fitContent = false))
        assertEquals(1f to 1f, computeArtistCanvasTransformScale(900f, 900f, 1f, fitContent = true))
    }

    @Test
    fun portraitCanvasIsNeverCenterCroppedWhenFitContentIsEnabled() {
        // 3:4 portrait canvas (2048x2732) rendered in a square cover card.
        val cropped = computeArtistCanvasTransformScale(900f, 900f, 2048f / 2732f, fitContent = false)!!
        assertEquals(1f, cropped.first, 0.0001f)
        assertEquals(1.3333f, cropped.second, 0.001f)

        val fit = computeArtistCanvasTransformScale(900f, 900f, 2048f / 2732f, fitContent = true)!!
        assertEquals(0.75f, fit.first, 0.001f)
        assertEquals(1f, fit.second, 0.0001f)
    }

    @Test
    fun wideCanvasLetterboxesInsteadOfCroppingInFitMode() {
        val aspect169 = 16f / 9f
        val fit = computeArtistCanvasTransformScale(1000f, 400f, aspect169, fitContent = true)!!
        // View is wider than 16:9 here, so fit scales X down slightly and leaves Y unchanged.
        assertEquals(aspect169 / 2.5f, fit.first, 0.0001f)
        assertEquals(1f, fit.second, 0.0001f)

        val squareFit = computeArtistCanvasTransformScale(900f, 900f, aspect169, fitContent = true)!!
        assertEquals(1f, squareFit.first, 0.0001f)
        assertEquals(1f / aspect169, squareFit.second, 0.0001f)

        // Artist profile backdrops keep their historical center-crop fill.
        val crop = computeArtistCanvasTransformScale(900f, 900f, aspect169, fitContent = false)!!
        assertEquals(aspect169, crop.first, 0.0001f)
        assertEquals(1f, crop.second, 0.0001f)
    }

    @Test
    fun invalidCanvasOrViewDimensionsAreSafe() {
        assertNull(computeArtistCanvasTransformScale(0f, 900f, 1f, fitContent = true))
        assertNull(computeArtistCanvasTransformScale(900f, 0f, 1f, fitContent = false))
        assertNull(computeArtistCanvasTransformScale(900f, 900f, 0f, fitContent = true))
        assertNull(computeArtistCanvasTransformScale(900f, 900f, Float.NaN, fitContent = false))
    }
}
