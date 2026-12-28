package com.nocturne.music.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/**
 * App-wide visual theme selected in Settings -> Appearance -> Theme.
 *
 * [AMOLED] keeps the pure-black surfaces introduced for OLED panels.
 * [ORIGINAL] restores the classic dark charcoal surfaces (dark gray canvas, cards, controls and
 * borders) that the app used before the AMOLED conversion.
 */
enum class AppThemeMode(
    val label: String,
    val subtitle: String,
) {
    AMOLED(
        label = "AMOLED",
        subtitle = "Pure black surfaces for OLED screens",
    ),
    ORIGINAL(
        label = "Original",
        subtitle = "Classic dark charcoal surfaces",
    ),
    PAPER(
        label = "Paper",
        subtitle = "Light editorial surfaces for Listen Now, New, Radio, Library and Search",
    ),
    ;

    companion object {
        fun fromStorage(value: String?): AppThemeMode =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: AMOLED
    }
}

/**
 * Snapshot-backed palette shared by every composable, draw lambda and modifier through plain
 * color getters. Reading a getter subscribes the reader to [theme], so switching theme
 * immediately recomposes/redraws every surface without recreating the activity or losing
 * navigation state.
 *
 * The AMOLED column matches the exact colors used before the theme switch existed, so the
 * default look is unchanged.
 */
object NocturneThemeColors {

    var theme by mutableStateOf(AppThemeMode.AMOLED)

    val isOriginal: Boolean
        get() = theme == AppThemeMode.ORIGINAL

    /**
     * Paper is the light editorial theme. Legacy surfaces keep their dark tokens so every
     * existing screen stays readable; the editorial surfaces read [isPaper] through
     * EditorialColors and switch to their light palette.
     */
    val isPaper: Boolean
        get() = theme == AppThemeMode.PAPER

    private fun pick(amoled: Long, original: Long): Color =
        Color(if (theme == AppThemeMode.ORIGINAL) original else amoled)

    /** Root screen / scaffold canvas. */
    val canvas: Color get() = pick(0xFF000000, 0xFF121212)

    /** Lowest elevated surface (was `#0A0A0A`). */
    val surfaceLow: Color get() = pick(0xFF0A0A0A, 0xFF1A1A1A)

    /** Standard cards, pills and elevated controls (was `#141414`). */
    val surface: Color get() = pick(0xFF141414, 0xFF1E1E1E)

    /** Selected chips, nested cards and stronger elevation (was `#1A1A1A`). */
    val surfaceElevated: Color get() = pick(0xFF1A1A1A, 0xFF242424)

    /** Bottom dock / artwork placeholder surface (was `#121212`). */
    val navSurface: Color get() = pick(0xFF121212, 0xFF1A1A1A)

    /** Settings card surface (was `#101012`). */
    val settingsSurface: Color get() = pick(0xFF101012, 0xFF1E1E1E)

    /** Settings icon badge surface (was `#1A1A1D`). */
    val settingsIconSurface: Color get() = pick(0xFF1A1A1D, 0xFF28282C)

    /** Hairline borders and inactive tracks (was `#262626`). */
    val border: Color get() = pick(0xFF262626, 0xFF333333)

    /** Stronger borders / dividers (was `#333333`). */
    val borderAlt: Color get() = pick(0xFF333333, 0xFF404040)

    // Material theme tokens (dark scheme).
    val surface0: Color get() = pick(0xFF000000, 0xFF121212)
    val surface1: Color get() = pick(0xFF000000, 0xFF1A1A1A)
    val surface2: Color get() = pick(0xFF0A0A0A, 0xFF1E1E1E)
    val surface3: Color get() = pick(0xFF141414, 0xFF242424)
    val borderDark: Color get() = pick(0xFF262626, 0xFF333333)
    val borderDarkAlt: Color get() = pick(0xFF333333, 0xFF404040)
    val playerGradientTop: Color get() = pick(0xFF000000, 0xFF121212)
    val playerGradientBottom: Color get() = pick(0xFF000000, 0xFF121212)
}
