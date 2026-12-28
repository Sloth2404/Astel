package com.nocturne.music.core.components

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Unit tests for the rebuilt artwork-colour ambient background: multi-colour palette derivation
 * (3-5 representative colours, secondary/accent hues, luminance caps, grayscale and dark/light
 * artwork handling), cache-key canonicalization, palette persistence and animation gating.
 */
class AmbientArtworkPaletteTest {

    private fun luma(c: Color): Float = ambientLuma(c)

    private fun paletteHues(palette: AmbientPalette): List<Float> = listOf(
        palette.primary, palette.secondary, palette.tertiary, palette.accent,
    ).map { ambientColorToHsl(it).hue }

    private fun countDistinctHueFamilies(hues: List<Float>, minDistance: Float = 35f): Int {
        val centers = ArrayList<Float>()
        for (h in hues) {
            if (centers.all { ambientHueDistance(it, h) >= minDistance }) centers.add(h)
        }
        return centers.size
    }

    @Test
    fun emptyInputReturnsNeutralFallback() {
        assertEquals(AmbientPalette.Fallback, buildAmbientPalette(emptyList()))
        assertTrue(luma(AmbientPalette.Fallback.base) < 0.06f)
        assertTrue(luma(AmbientPalette.Fallback.primary) > luma(AmbientPalette.Fallback.base) * 2f)
        assertNotEquals(AmbientPalette.Fallback.primary, AmbientPalette.Fallback.secondary)
        assertNotEquals(AmbientPalette.Fallback.secondary, AmbientPalette.Fallback.tertiary)
        assertNotEquals(AmbientPalette.Fallback.tertiary, AmbientPalette.Fallback.accent)
    }

    @Test
    fun buildsRichMultiColourPaletteFromArtworkColours() {
        val saved = listOf(
            Color(0xFFE53935), // dominant red
            Color(0xFF1E88E5), // blue
            Color(0xFF43A047), // green
            Color(0xFFFDD835), // yellow accent
        )
        val palette = buildAmbientPalette(saved)

        // Base is near black; the four colour regions are visible, balanced and bounded.
        assertTrue("base must stay near black", luma(palette.base) < 0.085f)
        assertTrue("primary luma ${luma(palette.primary)}", luma(palette.primary) in 0.05f..0.36f)
        assertTrue("secondary luma ${luma(palette.secondary)}", luma(palette.secondary) in 0.04f..0.32f)
        assertTrue("tertiary luma ${luma(palette.tertiary)}", luma(palette.tertiary) in 0.03f..0.30f)
        assertTrue("accent luma ${luma(palette.accent)}", luma(palette.accent) in 0.05f..0.44f)

        // All five stops are distinct: no flat single-colour background.
        val stops = listOf(palette.base, palette.primary, palette.secondary, palette.tertiary, palette.accent)
        assertEquals(5, stops.distinct().size)

        // Chromatic artwork yields saturated colour regions.
        for (stop in stops.drop(1)) {
            assertTrue(
                "stop saturation ${ambientColorToHsl(stop).saturation} should stay chromatic",
                ambientColorToHsl(stop).saturation >= 0.30f,
            )
        }
        // At least three distinct hue families survive (red dominant + blue + green/yellow).
        assertTrue(countDistinctHueFamilies(paletteHues(palette)) >= 3)
        // Dominant red hue is preserved in the primary region.
        val primaryHue = ambientColorToHsl(palette.primary).hue
        assertTrue("primary hue $primaryHue near red", primaryHue <= 15f || primaryHue >= 345f)
        // Every stop remains fully opaque.
        assertTrue(stops.all { it.alpha == 1f })
    }

    @Test
    fun singleColourArtworkStillProducesComplementaryRegions() {
        val blue = Color(0xFF1E88E5)
        val palette = buildAmbientPalette(listOf(blue))
        val dominantHue = ambientColorToHsl(blue).hue
        val primaryHue = ambientColorToHsl(palette.primary).hue
        assertTrue(ambientHueDistance(dominantHue, primaryHue) < 12f)

        val hues = paletteHues(palette)
        // primary + complementary secondary + harmonic tertiary + accent -> at least 3 hue families.
        assertTrue("hues $hues should span at least 3 families", countDistinctHueFamilies(hues) >= 3)
        val secondaryHue = ambientColorToHsl(palette.secondary).hue
        assertTrue(
            "secondary hue $secondaryHue should be complementary to $dominantHue",
            ambientHueDistance(dominantHue, secondaryHue) in 100f..200f,
        )
        assertEquals(5, listOf(palette.base, palette.primary, palette.secondary, palette.tertiary, palette.accent).distinct().size)
    }

    @Test
    fun twoColourArtworkUsesBothColoursAndDerivesSupportingRegions() {
        val palette = buildAmbientPalette(listOf(Color(0xFFFF7043), Color(0xFF26A69A)))
        val hues = paletteHues(palette)
        assertTrue("warm and cool artwork hues should both appear, hues=$hues", countDistinctHueFamilies(hues) >= 3)
        assertTrue(luma(palette.primary) > luma(palette.base) + 0.05f)
        assertTrue(luma(palette.secondary) > luma(palette.base) + 0.04f)
        assertNotEquals(palette.primary, palette.secondary)
    }

    @Test
    fun grayscaleArtworkGetsTonalDepthInsteadOfFlatGrey() {
        val palette = buildAmbientPalette(
            listOf(Color(0xFF808080), Color(0xFF202020), Color(0xFFD0D0D0), Color(0xFF505050)),
        )
        assertTrue(luma(palette.base) < 0.08f)
        val colourStops = listOf(palette.primary, palette.secondary, palette.tertiary, palette.accent)
        // Kept subtle (not vivid rainbow) while retaining warm/cool atmospheric tinting.
        for (stop in colourStops) {
            assertTrue("saturation ${ambientColorToHsl(stop).saturation}", ambientColorToHsl(stop).saturation < 0.28f)
            assertTrue(luma(stop) in 0.05f..0.45f)
        }
        // Distinct tonal regions so the background is not a flat grey block.
        assertEquals(5, (listOf(palette.base) + colourStops).distinct().size)
        val sortedLuma = colourStops.map { luma(it) }.sorted()
        assertTrue("tonal spread ${sortedLuma.last() - sortedLuma.first()}", sortedLuma.last() - sortedLuma.first() > 0.08f)
        assertTrue(countDistinctHueFamilies(paletteHues(palette), minDistance = 25f) >= 2)
    }

    @Test
    fun darkArtworkIsLiftedOutOfFlatBlackness() {
        val palette = buildAmbientPalette(
            listOf(Color(0xFF140A1E), Color(0xFF0B1020), Color(0xFF201020)),
        )
        assertTrue(luma(palette.base) < 0.08f)
        assertTrue("primary should be lifted for dark art", luma(palette.primary) > 0.09f)
        assertTrue(luma(palette.secondary) > luma(palette.base) + 0.04f)
        assertTrue(luma(palette.tertiary) > luma(palette.base) + 0.03f)
        assertTrue(luma(palette.accent) > 0.10f)
        assertTrue(countDistinctHueFamilies(paletteHues(palette)) >= 2)
    }

    @Test
    fun brightAndSaturatedArtworkStaysWithinContrastCaps() {
        val palette = buildAmbientPalette(
            listOf(Color(0xFFFFEB3B), Color(0xFFFFFFFF), Color(0xFFF5F5F5), Color(0xFFFFC107)),
        )
        assertTrue(luma(palette.base) < 0.085f)
        // Luminance caps protect white controls/lyrics even for yellow/white artwork.
        assertTrue(luma(palette.primary) <= 0.37f)
        assertTrue(luma(palette.secondary) <= 0.33f)
        assertTrue(luma(palette.tertiary) <= 0.31f)
        assertTrue(luma(palette.accent) <= 0.45f)
        // Saturation is boosted rather than inheriting washed-out pastels.
        assertTrue(ambientColorToHsl(palette.primary).saturation >= 0.40f)
        assertEquals(5, listOf(palette.base, palette.primary, palette.secondary, palette.tertiary, palette.accent).distinct().size)
    }

    @Test
    fun paletteIsDeterministicAndUsesAtMostFiveColours() {
        val five = listOf(
            Color(0xFFE53935), Color(0xFF1E88E5), Color(0xFF43A047), Color(0xFFFDD835), Color(0xFF8E24AA),
        )
        val first = buildAmbientPalette(five)
        assertEquals(first, buildAmbientPalette(five))
        val extra = five + listOf(Color(0xFF00ACC1), Color(0xFFFF7043))
        assertEquals(first, buildAmbientPalette(extra))
        assertEquals(first, buildAmbientPalette(five.take(5)))
    }

    @Test
    fun hslConversionRoundTripsKnownColours() {
        val colors = listOf(
            Color(0xFFE53935), Color(0xFF1E88E5), Color(0xFF43A047),
            Color(0xFF808080), Color(0xFF000000), Color(0xFFFFFFFF),
        )
        for (color in colors) {
            val hsl = ambientColorToHsl(color)
            assertTrue(hsl.hue in 0f..360f)
            assertTrue(hsl.saturation in 0f..1f)
            assertTrue(hsl.lightness in 0f..1f)
            val back = ambientHslToColor(hsl.hue, hsl.saturation, hsl.lightness)
            assertEquals("r for $color", color.red, back.red, 0.02f)
            assertEquals("g for $color", color.green, back.green, 0.02f)
            assertEquals("b for $color", color.blue, back.blue, 0.02f)
        }
    }

    @Test
    fun hueDistanceWrapsAroundTheColourWheel() {
        assertEquals(10f, ambientHueDistance(355f, 5f), 0.001f)
        assertEquals(10f, ambientHueDistance(5f, 355f), 0.001f)
        assertEquals(180f, ambientHueDistance(0f, 180f), 0.001f)
        assertEquals(0f, ambientHueDistance(42f, 42f), 0.001f)
        assertTrue(abs(ambientHueDistance(0f, 360f)) < 0.001f)
    }

    @Test
    fun atmosphericStopCapsPerceivedBrightness() {
        val yellow = atmosphericStop(55f, 0.95f, 0.62f, maxLuma = 0.30f)
        assertTrue(luma(yellow) <= 0.305f)
        val blue = atmosphericStop(220f, 0.80f, 0.34f, maxLuma = 0.34f)
        assertTrue(luma(blue) <= 0.345f)
        assertTrue(luma(blue) >= 0.06f)
    }

    @Test
    fun cacheKeyCollapsesArtworkResolutionVariants() {
        val small = AmbientPaletteStore.cacheKey("https://lh3.googleusercontent.com/abc123=w544-h544-l90-rj")
        val large = AmbientPaletteStore.cacheKey("https://lh3.googleusercontent.com/abc123=w2048-h2048-l90-rj")
        val padded = AmbientPaletteStore.cacheKey("  https://lh3.googleusercontent.com/abc123=w60-h60-l90-rj  ")
        assertNotNull(small)
        assertEquals(small, large)
        assertEquals(small, padded)

        val ytLow = AmbientPaletteStore.cacheKey("https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg")
        val ytHigh = AmbientPaletteStore.cacheKey("https://i.ytimg.com/vi/dQw4w9WgXcQ/maxresdefault.jpg")
        assertNotNull(ytLow)
        assertEquals(ytLow, ytHigh)

        assertEquals("content://media/external/audio/1", AmbientPaletteStore.cacheKey("content://media/external/audio/1"))
        assertNull(AmbientPaletteStore.cacheKey(null))
        assertNull(AmbientPaletteStore.cacheKey(""))
        assertNull(AmbientPaletteStore.cacheKey("   "))
    }

    @Test
    fun paletteSerializationRoundTripsFiveStops() {
        val palette = buildAmbientPalette(
            listOf(Color(0xFFE53935), Color(0xFF1E88E5), Color(0xFFFDD835), Color(0xFF43A047)),
        )
        val raw = AmbientPaletteStore.serializePalette(palette, timestampMs = 1_735_000_000_000L)
        assertTrue(raw.startsWith("1735000000000|"))
        assertEquals(4, raw.substringAfter('|').count { it == ',' })
        assertEquals(palette, AmbientPaletteStore.deserializePalette(raw))

        assertNull(AmbientPaletteStore.deserializePalette(null))
        assertNull(AmbientPaletteStore.deserializePalette(""))
        assertNull(AmbientPaletteStore.deserializePalette("garbage"))
        assertNull(AmbientPaletteStore.deserializePalette("123|not,an,int,list"))
        // Legacy 4-stop payloads are ignored and re-extracted cleanly.
        assertNull(AmbientPaletteStore.deserializePalette("123|1,2,3,4"))
        assertNull(AmbientPaletteStore.deserializePalette("123|"))
    }

    @Test
    fun argbEncodingMatchesSrgbLayout() {
        assertEquals(0xFFFF0000.toInt(), ambientColorToArgb(Color(0xFFFF0000)))
        assertEquals(0xFF1E88E5.toInt(), ambientColorToArgb(Color(0xFF1E88E5)))
        assertEquals(0x00000000, ambientColorToArgb(Color(0x00000000)))
        assertEquals(0xFFFFFFFF.toInt(), ambientColorToArgb(Color(0xFFFFFFFF)))
    }

    @Test
    fun ambientAnimationIsGatedByPlaybackLifecycleMotionThermalAndCanvas() {
        assertTrue(shouldAnimateAmbientBackground(isAnimating = true, isLifecycleStarted = true, isReducedMotion = false, thermalStatus = 0))
        assertTrue(shouldAnimateAmbientBackground(isAnimating = true, isLifecycleStarted = true, isReducedMotion = false, thermalStatus = 1))

        assertTrue(!shouldAnimateAmbientBackground(isAnimating = false, isLifecycleStarted = true, isReducedMotion = false, thermalStatus = 0))
        assertTrue(!shouldAnimateAmbientBackground(isAnimating = true, isLifecycleStarted = false, isReducedMotion = false, thermalStatus = 0))
        assertTrue(!shouldAnimateAmbientBackground(isAnimating = true, isLifecycleStarted = true, isReducedMotion = true, thermalStatus = 0))
        assertTrue(!shouldAnimateAmbientBackground(isAnimating = true, isLifecycleStarted = true, isReducedMotion = false, thermalStatus = 0, isOccludedByOpaqueCanvas = true))
        for (status in listOf(3, 4, 5, 6)) {
            assertTrue(
                "thermal status $status must freeze ambient drift",
                !shouldAnimateAmbientBackground(isAnimating = true, isLifecycleStarted = true, isReducedMotion = false, thermalStatus = status),
            )
        }
        assertTrue(shouldAnimateAmbientBackground(isAnimating = true, isLifecycleStarted = true, isReducedMotion = false, thermalStatus = 2))
    }

    @Test
    fun ambientFrameIntervalMatchesDisplayRefreshUnlessThermallyPressured() {
        // 0 = advance on every display frame (VSYNC-driven, 120 Hz on a 120 Hz panel).
        assertEquals(0L, ambientFrameIntervalMs(0))
        assertEquals(0L, ambientFrameIntervalMs(1))
        // Thermal pressure still paces the decorative drift down.
        assertEquals(66L, ambientFrameIntervalMs(2))
        assertEquals(66L, ambientFrameIntervalMs(3))
        assertEquals(320, AMBIENT_PALETTE_TRANSITION_MS)
    }
}
