package com.nocturne.music.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.nocturne.music.core.components.rememberElasticOverscrollFactory

val LocalForceDarkTheme = compositionLocalOf { false }

private val LightColorScheme = lightColorScheme(
    primary = MoltenOrange,
    onPrimary = SurfaceLight0,
    primaryContainer = AccentLight,
    onPrimaryContainer = AccentDark,
    secondary = MoltenOrangeAlt,
    background = SurfaceLight0,
    onBackground = TextPrimaryLight,
    surface = SurfaceLight0,
    onSurface = TextPrimaryLight,
    surfaceVariant = SurfaceLight1,
    onSurfaceVariant = TextSecondaryLight,
    error = ErrorRed,
    onError = SurfaceLight0,
    outline = DividerLight,
    surfaceTint = MoltenOrange
)

private fun buildDarkColorScheme() = darkColorScheme(
    primary = MoltenOrange,
    onPrimary = TextPrimaryDark,
    primaryContainer = AccentDark,
    onPrimaryContainer = AccentLight,
    secondary = MoltenOrangeAlt,
    background = NocturneThemeColors.surface0,
    onBackground = TextPrimaryDark,
    surface = NocturneThemeColors.surface1,
    onSurface = TextPrimaryDark,
    surfaceVariant = NocturneThemeColors.surface2,
    onSurfaceVariant = TextSecondaryDark,
    error = ErrorRed,
    onError = TextPrimaryDark,
    outline = NocturneThemeColors.borderDark,
    surfaceTint = MoltenOrange
)

@Composable
fun NocturneTheme(
    themeMode: AppThemeMode = NocturneThemeColors.theme,
    darkTheme: Boolean = isSystemInDarkTheme(),
    forceDarkTheme: Boolean = LocalForceDarkTheme.current,
    content: @Composable () -> Unit
) {
    // Keep the snapshot-backed palette in sync with the persisted theme choice. Reading
    // [NocturneThemeColors.theme] below subscribes this theme + every token consumer to changes.
    SideEffect {
        if (NocturneThemeColors.theme != themeMode) {
            NocturneThemeColors.theme = themeMode
        }
    }
    val activeTheme = NocturneThemeColors.theme
    val colorScheme = remember(activeTheme) { buildDarkColorScheme() }
    val isDark = true

    val view = LocalView.current
    if (!view.isInEditMode) {
        DisposableEffect(view, isDark, activeTheme) {
            val activity = (view.context as? Activity) ?: generateSequence(view.context) {
                (it as? android.content.ContextWrapper)?.baseContext
            }.firstNotNullOfOrNull { it as? Activity }
            val window = activity?.window
            if (window != null) {
                window.statusBarColor = Color.Transparent.toArgb()
                window.navigationBarColor = Color.Transparent.toArgb()
                val insetsController = WindowCompat.getInsetsController(window, view)
                insetsController.isAppearanceLightStatusBars = !isDark
                insetsController.isAppearanceLightNavigationBars = !isDark
                // Paper switches system bar icon contrast per destination in NocturneApp, where
                // the current route and the active editorial palette are both known.
            }
            onDispose {}
        }
    }

    val overscrollFactory = rememberElasticOverscrollFactory()
    io.github.alexzhirkevich.cupertino.theme.CupertinoTheme(
        colorScheme = io.github.alexzhirkevich.cupertino.theme.darkColorScheme()
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NocturneTypography,
            shapes = NocturneShapes
        ) {
            CompositionLocalProvider(
                LocalOverscrollFactory provides overscrollFactory,
                content = content
            )
        }
    }
}

