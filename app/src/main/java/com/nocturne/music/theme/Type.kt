package com.nocturne.music.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Typography
import com.nocturne.music.R

// Body typeface (used for body, labels, titles, metadata, navigation tabs)
val NocturneSansFontFamily = FontFamily(
    Font(R.font.nocturne_sans, FontWeight.Normal),
    Font(R.font.nocturne_sans, FontWeight.Medium),
    Font(R.font.nocturne_sans, FontWeight.SemiBold),
    Font(R.font.nocturne_sans, FontWeight.Bold),
    Font(R.font.nocturne_sans, FontWeight.Black)
)

// Rounded typeface (used for prominent displays, headlines, player titles, lyrics, card headers)
val NocturneRoundedFontFamily = FontFamily(
    Font(R.font.nocturne_rounded, FontWeight.Normal),
    Font(R.font.nocturne_rounded, FontWeight.Medium),
    Font(R.font.nocturne_rounded, FontWeight.SemiBold),
    Font(R.font.nocturne_rounded, FontWeight.Bold),
    Font(R.font.nocturne_rounded, FontWeight.Black)
)

// Display typeface (used for section, category & tab headings)
val NocturneDisplayFontFamily = FontFamily(
    Font(R.font.nocturne_display_regular, FontWeight.Normal),
    Font(R.font.nocturne_display_medium, FontWeight.Medium),
    Font(R.font.nocturne_display_semibold, FontWeight.SemiBold),
    Font(R.font.nocturne_display_bold, FontWeight.Bold),
    Font(R.font.nocturne_display_heavy, FontWeight.ExtraBold),
    Font(R.font.nocturne_display_heavy, FontWeight.Black)
)

val SectionHeadingFontFamily = NocturneDisplayFontFamily

val DisplayFontFamily = NocturneRoundedFontFamily
val BodyFontFamily = NocturneSansFontFamily

val NocturneTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.Black,
        fontSize = 32.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.Black,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.25).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.sp
    ),
    titleLarge = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.sp
    ),
    titleMedium = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.15.sp
    ),
    titleSmall = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.25.sp
    ),
    bodySmall = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp
    ),
    labelLarge = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    ),
    labelMedium = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp
    ),
    labelSmall = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp
    )
)
