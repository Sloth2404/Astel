package com.nocturne.music.features.artist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtistHeroScrollTransformTest {

    @Test
    fun scrollProgressIsNormalizedAcrossHeaderCollapseAndRestoresAtTop() {
        val collapse = 900f
        assertEquals(0f, artistHeroScrollProgress(0f, collapse), 0.0001f)
        assertEquals(0.5f, artistHeroScrollProgress(450f, collapse), 0.0001f)
        assertEquals(1f, artistHeroScrollProgress(900f, collapse), 0.0001f)
        // Overscroll / post-collapse offsets clamp; scrolling back up follows the same curve.
        assertEquals(1f, artistHeroScrollProgress(1400f, collapse), 0.0001f)
        assertEquals(0.25f, artistHeroScrollProgress(225f, collapse), 0.0001f)
        assertEquals(0f, artistHeroScrollProgress(-40f, collapse), 0.0001f)
    }

    @Test
    fun scrollProgressIsSafeForInvalidDistances() {
        assertEquals(0f, artistHeroScrollProgress(0f, 0f), 0.0001f)
        assertEquals(1f, artistHeroScrollProgress(10f, 0f), 0.0001f)
        assertEquals(0f, artistHeroScrollProgress(Float.NaN, 900f), 0.0001f)
        assertEquals(0f, artistHeroScrollProgress(450f, Float.NaN), 0.0001f)
    }

    @Test
    fun blurAlphaAndScaleUseScrollDerivedProgress() {
        val top = 0f
        val half = 0.5f
        val collapsed = 1f

        assertEquals(0f, artistHeroBlurRadiusDp(top), 0.0001f)
        assertEquals(ARTIST_HERO_MAX_BLUR_DP / 2f, artistHeroBlurRadiusDp(half), 0.0001f)
        assertEquals(ARTIST_HERO_MAX_BLUR_DP, artistHeroBlurRadiusDp(collapsed), 0.0001f)

        assertEquals(1f, artistHeroForegroundAlpha(top), 0.0001f)
        assertEquals(0.5f, artistHeroForegroundAlpha(half), 0.0001f)
        assertEquals(0f, artistHeroForegroundAlpha(collapsed), 0.0001f)

        assertEquals(1f, artistHeroBackgroundScale(top), 0.0001f)
        assertEquals((1f + ARTIST_HERO_MAX_BACKGROUND_SCALE) / 2f, artistHeroBackgroundScale(half), 0.0001f)
        assertEquals(ARTIST_HERO_MAX_BACKGROUND_SCALE, artistHeroBackgroundScale(collapsed), 0.0001f)
    }

    @Test
    fun transformValuesClampOutOfRangeAndAreMonotonic() {
        var previousBlur = -1f
        var previousAlpha = 2f
        var previousScale = 0f
        for (step in 0..20) {
            val progress = step / 20f
            val blur = artistHeroBlurRadiusDp(progress)
            val alpha = artistHeroForegroundAlpha(progress)
            val scale = artistHeroBackgroundScale(progress)
            assertTrue("blur must increase", blur >= previousBlur)
            assertTrue("foreground must fade", alpha <= previousAlpha)
            assertTrue("background must scale up", scale >= previousScale)
            previousBlur = blur
            previousAlpha = alpha
            previousScale = scale
        }

        assertEquals(ARTIST_HERO_MAX_BLUR_DP, artistHeroBlurRadiusDp(4f), 0.0001f)
        assertEquals(0f, artistHeroForegroundAlpha(4f), 0.0001f)
        assertEquals(ARTIST_HERO_MAX_BACKGROUND_SCALE, artistHeroBackgroundScale(4f), 0.0001f)
        assertEquals(0f, artistHeroBlurRadiusDp(-2f), 0.0001f)
        assertEquals(1f, artistHeroForegroundAlpha(Float.NaN), 0.0001f)
        assertEquals(1f, artistHeroBackgroundScale(Float.NaN), 0.0001f)
    }

    @Test
    fun softwareBlurFallbackAlphaMatchesProgressAndClamps() {
        assertEquals(0f, artistHeroSoftwareBlurAlpha(0f), 0.0001f)
        assertEquals(0.5f, artistHeroSoftwareBlurAlpha(0.5f), 0.0001f)
        assertEquals(1f, artistHeroSoftwareBlurAlpha(1f), 0.0001f)
        assertEquals(1f, artistHeroSoftwareBlurAlpha(3f), 0.0001f)
        assertEquals(0f, artistHeroSoftwareBlurAlpha(-1f), 0.0001f)
        assertEquals(0f, artistHeroSoftwareBlurAlpha(Float.NaN), 0.0001f)
    }
}
