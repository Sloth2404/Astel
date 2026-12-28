package com.nocturne.music.core.artwork

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtworkGeometryTest {

    @Test
    fun centerCropTransform_landscapeSourceFillsSquareWithoutLetterboxing() {
        // 16:9 source into a 512x512 square: fill by width, overflow top/bottom is centred/clipped.
        val t = ArtworkGeometry.centerCropTransform(1600, 900, 512, 512)

        assertEquals(512f / 900f, t.scale, 0.0001f)
        assertEquals(512f, t.scaledHeight, 0.01f)
        assertTrue("scaled width must cover the square", t.scaledWidth >= 512f)
        assertEquals(0f, t.translateY, 0.01f)
        assertTrue("horizontal overflow must be split evenly", t.translateX < 0f)
        assertEquals((512f - t.scaledWidth) / 2f, t.translateX, 0.01f)
    }

    @Test
    fun centerCropTransform_portraitSourceFillsSquareWithoutPillarboxing() {
        // 2:3 portrait source into a 512x512 square: fill by height, overflow left/right is cropped.
        val t = ArtworkGeometry.centerCropTransform(600, 900, 512, 512)

        assertEquals(512f / 600f, t.scale, 0.0001f)
        assertEquals(512f, t.scaledWidth, 0.01f)
        assertTrue("scaled height must cover the square", t.scaledHeight >= 512f)
        assertEquals(0f, t.translateX, 0.01f)
        assertTrue("vertical overflow must be split evenly", t.translateY < 0f)
        assertEquals((512f - t.scaledHeight) / 2f, t.translateY, 0.01f)
    }

    @Test
    fun centerCropTransform_squareSourceMapsExactlyWithNoCropOrPadding() {
        val t = ArtworkGeometry.centerCropTransform(480, 480, 512, 512)

        assertEquals(512f / 480f, t.scale, 0.0001f)
        assertEquals(512f, t.scaledWidth, 0.01f)
        assertEquals(512f, t.scaledHeight, 0.01f)
        assertEquals(0f, t.translateX, 0.001f)
        assertEquals(0f, t.translateY, 0.001f)
    }

    @Test
    fun centerCropTransform_usesCoverScaleNotFitScaleForAllWidgetAspects() {
        // The old FIT_CENTER/FIT_CONTAIN behaviour used min(); CENTER_CROP must use max().
        val sourceW = 640
        val sourceH = 360
        for ((w, h) in listOf(480 to 480, 640 to 320, 360 to 640, 540 to 540, 205 to 260)) {
            val t = ArtworkGeometry.centerCropTransform(sourceW, sourceH, w, h)
            val coverScale = maxOf(w / sourceW.toFloat(), h / sourceH.toFloat())
            val fitScale = minOf(w / sourceW.toFloat(), h / sourceH.toFloat())

            assertEquals("aspect $w x $h must use cover scale", coverScale, t.scale, 0.0001f)
            assertTrue("cover scale must never be smaller than fit scale", t.scale >= fitScale)
            assertTrue("scaled width must cover target width", t.scaledWidth >= w - 0.01f)
            assertTrue("scaled height must cover target height", t.scaledHeight >= h - 0.01f)
            // Centred: equal excess on both sides of each overflowing axis.
            assertTrue(t.translateX <= 0.001f && t.translateY <= 0.001f)
            assertEquals((w - t.scaledWidth) / 2f, t.translateX, 0.001f)
            assertEquals((h - t.scaledHeight) / 2f, t.translateY, 0.001f)
        }
    }

    @Test
    fun centerCropTransform_degenerateDimensionsDoNotCrash() {
        val t = ArtworkGeometry.centerCropTransform(0, 0, 0, 0)
        assertEquals(1f, t.scale, 0.0001f)
        assertEquals(1f, t.scaledWidth, 0.0001f)
        assertEquals(1f, t.scaledHeight, 0.0001f)
    }
}
