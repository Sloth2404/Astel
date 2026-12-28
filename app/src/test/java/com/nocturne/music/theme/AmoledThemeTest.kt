package com.nocturne.music.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards the AMOLED (true black) theme tokens: the app background and cards must be pure
 * #000000, elevated surfaces must be neutral near-black (no blue/charcoal tint), and text
 * tokens must stay neutral and readable on black.
 */
class AmoledThemeTest {

    private fun isBlack(color: Color): Boolean =
        color.red == 0f && color.green == 0f && color.blue == 0f

    private fun isNeutral(color: Color): Boolean =
        kotlin.math.abs(color.red - color.green) < 0.002f &&
            kotlin.math.abs(color.green - color.blue) < 0.002f

    @org.junit.Before
    fun forceAmoledTheme() {
        NocturneThemeColors.theme = AppThemeMode.AMOLED
    }

    @org.junit.After
    fun resetTheme() {
        NocturneThemeColors.theme = AppThemeMode.AMOLED
    }

    @Test
    fun backgroundAndCardTokensArePureBlack() {
        assertTrue("Surface0 must be #000000", isBlack(Surface0))
        assertTrue("Surface1 (cards/nav) must be #000000", isBlack(Surface1))
        assertTrue("BackgroundDark must be #000000", isBlack(BackgroundDark))
        assertTrue("PlayerGradientTop must be #000000", isBlack(PlayerGradientTop))
        assertTrue("PlayerGradientBottom must be #000000", isBlack(PlayerGradientBottom))
        assertTrue("ShadowBlack must be #000000", isBlack(ShadowBlack))
    }

    @Test
    fun originalThemeRestoresClassicDarkCharcoalPalette() {
        NocturneThemeColors.theme = AppThemeMode.ORIGINAL
        assertTrue("isOriginal must be true for the Original theme", NocturneThemeColors.isOriginal)

        assertEquals(Color(0xFF121212), NocturneThemeColors.canvas)
        assertEquals(Color(0xFF1A1A1A), NocturneThemeColors.surfaceLow)
        assertEquals(Color(0xFF1E1E1E), NocturneThemeColors.surface)
        assertEquals(Color(0xFF242424), NocturneThemeColors.surfaceElevated)
        assertEquals(Color(0xFF1A1A1A), NocturneThemeColors.navSurface)
        assertEquals(Color(0xFF1E1E1E), NocturneThemeColors.settingsSurface)
        assertEquals(Color(0xFF28282C), NocturneThemeColors.settingsIconSurface)
        assertEquals(Color(0xFF333333), NocturneThemeColors.border)

        // Material / legacy theme tokens follow the active palette dynamically.
        assertEquals(Color(0xFF121212), Surface0)
        assertEquals(Color(0xFF1A1A1A), Surface1)
        assertEquals(Color(0xFF1E1E1E), Surface2)
        assertEquals(Color(0xFF242424), Surface3)
        assertEquals(Color(0xFF333333), BorderDark)
        assertEquals(Color(0xFF121212), PlayerGradientTop)

        // Switching back immediately restores pure AMOLED black.
        NocturneThemeColors.theme = AppThemeMode.AMOLED
        assertTrue(isBlack(Surface0))
        assertTrue(isBlack(Surface1))
        assertTrue(isBlack(NocturneThemeColors.canvas))
    }

    @Test
    fun themeModeStorageParsingIsCaseInsensitiveWithAmoledDefault() {
        assertEquals(AppThemeMode.AMOLED, AppThemeMode.fromStorage(null))
        assertEquals(AppThemeMode.AMOLED, AppThemeMode.fromStorage("unknown"))
        assertEquals(AppThemeMode.AMOLED, AppThemeMode.fromStorage("amoled"))
        assertEquals(AppThemeMode.ORIGINAL, AppThemeMode.fromStorage("original"))
        assertEquals(AppThemeMode.ORIGINAL, AppThemeMode.fromStorage("ORIGINAL"))
    }

    @Test
    fun elevatedSurfaceTokensAreNeutralAndVeryDark() {
        for ((name, color) in listOf(
            "Surface2" to Surface2,
            "Surface3" to Surface3,
            "BackgroundElevatedDark" to BackgroundElevatedDark,
            "BorderDark" to BorderDark,
            "BorderDarkAlt" to BorderDarkAlt,
        )) {
            assertTrue("$name must be neutral black/gray with no blue tint", isNeutral(color))
            assertTrue(
                "$name must stay very dark for AMOLED (red channel <= 0.25, was ${color.red})",
                color.red <= 0.25f
            )
        }
    }

    @Test
    fun darkTextTokensAreNeutralAndReadableOnBlack() {
        assertTrue("TextPrimaryDark must be white", TextPrimaryDark == Color.White)
        for ((name, color) in listOf(
            "TextSecondaryDark" to TextSecondaryDark,
            "TextMutedDark" to TextMutedDark,
            "TextDisabledDark" to TextDisabledDark,
        )) {
            assertTrue("$name must be neutral", isNeutral(color))
        }
        assertTrue("Secondary text must remain clearly readable on black", TextSecondaryDark.red >= 0.65f)
        assertTrue("Muted text must remain visible on black", TextMutedDark.red >= 0.45f)
    }

    @Test
    fun brandAccentsAreUnchangedByAmoledConversion() {
        assertEquals(Color(0xFFAEA69B), MoltenOrange)
        assertEquals(Color(0xFFC2BAAE), MoltenOrangeAlt)
    }
}
