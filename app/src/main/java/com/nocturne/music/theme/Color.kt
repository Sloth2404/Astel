package com.nocturne.music.theme

import androidx.compose.ui.graphics.Color

// ── Brand ─────────────────────────────────────────────────────────────────────
val MoltenOrange    = Color(0xFFAEA69B)
val MoltenOrangeAlt = Color(0xFFC2BAAE) // slightly lighter
val AccentLight     = Color(0xFFF0EBE1) // very light
val AccentDark      = Color(0xFF8A8275) // darker shade

// ── Surface Tokens (Dark — switchable AMOLED / Original theme) ───────────────
val Surface0: Color get() = NocturneThemeColors.surface0  // Deepest background
val Surface1: Color get() = NocturneThemeColors.surface1  // Cards, bottom nav bar
val Surface2: Color get() = NocturneThemeColors.surface2  // Elevated cards, search row bg
val Surface3: Color get() = NocturneThemeColors.surface3  // Highest-elevation surfaces (drawers, sheets)

// ── Surface Tokens (Light) ────────────────────────────────────────────────────
val SurfaceLight0 = Color(0xFFFFFFFF)
val SurfaceLight1 = Color(0xFFF4F4F8)
val SurfaceLight2 = Color(0xFFEAEBF0)
val SurfaceLight3 = Color(0xFFDFE0E8)

// ── Text / Content ────────────────────────────────────────────────────────────
val TextPrimaryDark    = Color(0xFFFFFFFF)
val TextSecondaryDark  = Color(0xFFB3B3B3)
val TextMutedDark      = Color(0xFF808080)
val TextDisabledDark   = Color(0xFF3A3A3A)

val TextPrimaryLight   = Color(0xFF0E0E14)
val TextSecondaryLight = Color(0xFF5C6070)
val TextMutedLight     = Color(0xFF9BA3B0)
val TextDisabledLight  = Color(0xFFCFD0D8)

// ── Borders / Dividers ────────────────────────────────────────────────────────
val BorderDark: Color get() = NocturneThemeColors.borderDark
val BorderDarkAlt: Color get() = NocturneThemeColors.borderDarkAlt
val DividerLight  = Color(0xFFEAEAEE)

// ── Semantic ──────────────────────────────────────────────────────────────────
val SuccessGreen  = Color(0xFF2ECC71)
val ErrorRed      = Color(0xFFFF4D4F)
val LiveIndicator = Color(0xFFFF3B30)
val BackgroundDark: Color get() = Surface0
val BackgroundLight     = SurfaceLight0
val BackgroundElevatedDark: Color get() = Surface3
val BackgroundSecondaryLight = SurfaceLight1

// ── Category Gradient Palette ─────────────────────────────────────────────────
val GradientAStart = Color(0xFF7B5CFA)
val GradientAEnd   = Color(0xFF4A3FE0)
val GradientBStart = Color(0xFFB14FE0)
val GradientBEnd   = Color(0xFF6A3FD8)
val GradientCStart = Color(0xFFFF7A59)
val GradientCEnd   = Color(0xFFFF3D68)
val GradientDStart = Color(0xFF11998E)
val GradientDEnd   = Color(0xFF38EF7D)
val GradientEStart = Color(0xFFFF416C)
val GradientEEnd   = Color(0xFFFF4B2B)
val GradientFStart = Color(0xFF1CB5E0)
val GradientFEnd   = Color(0xFF000046)

// ── Player Dynamic Background (AMOLED pure black) ─────────────────────────────
val PlayerGradientTop: Color get() = NocturneThemeColors.playerGradientTop
val PlayerGradientBottom: Color get() = NocturneThemeColors.playerGradientBottom

// ── Elevation Shadow Colors ────────────────────────────────────────────────────
val ShadowBlack = Color(0xFF000000)
val ShadowBrand = MoltenOrange
