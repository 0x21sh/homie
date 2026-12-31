package com.m57.hermescontrol.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Fork (homie): the Classic app design — the previous main look before the design branches.
 * These values are frozen copies of the palette, type scale and shape scale that main used; do not
 * retune them when the Halo or Orbit tokens change.
 */
private object ClassicColors {
    val DarkCanvasBase = Color(0xFF121318)
    val DarkCanvasLowest = Color(0xFF0D0E13)
    val DarkCanvasLow = Color(0xFF1A1B20)
    val DarkCanvasHigh = Color(0xFF282A2F)
    val DarkCanvasHighest = Color(0xFF33353A)
    val HomeCanvas = DarkCanvasBase
    val HomeInk = Color(0xFFE4E5EC)
    val HomeMuted = Color(0xFF989BA8)
    val HomeBubble = Color(0xFF24262E)
    val HomeHighest = Color(0xFF2E313B)
    val HomeBubbleUser = Color(0xFF1E2D44)
    val HomeOnBubbleUser = Color(0xFFE8F0FE)
    val HomeField = Color(0xFF1B1C22)
    val HomeHairline = Color(0x12FFFFFF)
    val HomeOutline = Color(0xFF889294)
    val HomeAccent = Color(0xFF8AB4F8)
    val HomeOnAccent = Color(0xFF0B2242)
    val HomeError = Color(0xFFF28B82)
    val HomeSecondary = Color(0xFFB2CBD0)
    val HomeLightCanvas = Color(0xFFF3F5F8)
    val HomeLightField = Color(0xFFFFFFFF)
    val HomeLightBubble = Color(0xFFEAEEF4)
    val HomeLightHighest = Color(0xFFDFE5EE)
    val HomeLightInk = Color(0xFF1B1C20)
    val HomeLightMuted = Color(0xFF5C606C)
    val HomeLightAccent = Color(0xFF1669D5)
    val HomeLightBubbleUser = Color(0xFFD2E3FC)
    val HomeLightOnBubbleUser = Color(0xFF0C2C59)
    val HomeLightSecondary = Color(0xFF4A6367)
    val HomeLightOutline = Color(0xFF6F797B)
    val HomeLightOnAccent = Color(0xFFFFFFFF)
    val HomeLightHairline = Color(0x12000000)
    val HomeTertiary = Color(0xFF80D5D2)
    val HomeOnTertiary = DarkCanvasLowest
    val HomeLightTertiary = Color(0xFF006A68)
    val HomeLightOnTertiary = Color(0xFFF5FAFC)
    val HomeOnError = DarkCanvasLowest
    val HomeLightOnError = Color(0xFFF5FAFC)
    val HomeLightError = Color(0xFFC5221F)
    val HomeWarning = Color(0xFFECC248)
    val HomeWarningContainer = DarkCanvasHigh
    val HomeOnWarning = DarkCanvasLowest
    val HomeLightWarning = Color(0xFF725C00)
    val HomeLightWarningContainer = Color(0xFFE3E8EA)
    val HomeLightOnWarning = Color(0xFFF5FAFC)
}

private const val CLASSIC_ERROR_FILL_ALPHA = 0.16f
private const val CLASSIC_ERROR_FILL_ALPHA_LIGHT = 0.12f

private val ClassicDarkScheme =
    darkColorScheme(
        primary = ClassicColors.HomeAccent,
        onPrimary = ClassicColors.HomeOnAccent,
        primaryContainer = ClassicColors.HomeBubbleUser,
        onPrimaryContainer = ClassicColors.HomeOnBubbleUser,
        inversePrimary = ClassicColors.HomeLightAccent,
        secondary = ClassicColors.HomeSecondary,
        onSecondary = ClassicColors.HomeCanvas,
        secondaryContainer = ClassicColors.HomeBubbleUser,
        onSecondaryContainer = ClassicColors.HomeOnBubbleUser,
        tertiary = ClassicColors.HomeTertiary,
        onTertiary = ClassicColors.HomeOnTertiary,
        tertiaryContainer = ClassicColors.HomeBubble,
        onTertiaryContainer = ClassicColors.HomeInk,
        background = ClassicColors.HomeCanvas,
        onBackground = ClassicColors.HomeInk,
        surface = ClassicColors.HomeCanvas,
        onSurface = ClassicColors.HomeInk,
        surfaceVariant = ClassicColors.DarkCanvasLow,
        onSurfaceVariant = ClassicColors.HomeMuted,
        surfaceTint = ClassicColors.HomeAccent,
        inverseSurface = ClassicColors.HomeInk,
        inverseOnSurface = ClassicColors.HomeCanvas,
        error = ClassicColors.HomeError,
        onError = ClassicColors.HomeOnError,
        errorContainer =
            ClassicColors.HomeError
                .copy(alpha = CLASSIC_ERROR_FILL_ALPHA)
                .compositeOver(ClassicColors.HomeField),
        onErrorContainer = ClassicColors.HomeError,
        outline = ClassicColors.HomeOutline,
        outlineVariant = ClassicColors.HomeHairline,
        scrim = Color.Black,
        surfaceBright = ClassicColors.DarkCanvasLow,
        surfaceContainer = ClassicColors.HomeField,
        surfaceContainerHigh = ClassicColors.HomeBubble,
        surfaceContainerHighest = ClassicColors.HomeHighest,
        surfaceContainerLow = ClassicColors.HomeCanvas,
        surfaceContainerLowest = ClassicColors.HomeCanvas,
        surfaceDim = ClassicColors.HomeCanvas,
        primaryFixed = ClassicColors.HomeAccent,
        primaryFixedDim = ClassicColors.HomeAccent,
        onPrimaryFixed = ClassicColors.HomeOnTertiary,
        onPrimaryFixedVariant = ClassicColors.HomeOnTertiary,
        secondaryFixed = ClassicColors.HomeSecondary,
        secondaryFixedDim = ClassicColors.HomeSecondary,
        onSecondaryFixed = ClassicColors.HomeOnTertiary,
        onSecondaryFixedVariant = ClassicColors.HomeOnTertiary,
        tertiaryFixed = ClassicColors.HomeTertiary,
        tertiaryFixedDim = ClassicColors.HomeTertiary,
        onTertiaryFixed = ClassicColors.HomeOnTertiary,
        onTertiaryFixedVariant = ClassicColors.HomeOnTertiary,
    )

private val ClassicLightScheme =
    lightColorScheme(
        primary = ClassicColors.HomeLightAccent,
        onPrimary = ClassicColors.HomeLightOnAccent,
        primaryContainer = ClassicColors.HomeLightBubbleUser,
        onPrimaryContainer = ClassicColors.HomeLightOnBubbleUser,
        inversePrimary = ClassicColors.HomeAccent,
        secondary = ClassicColors.HomeLightSecondary,
        onSecondary = ClassicColors.HomeLightOnAccent,
        secondaryContainer = ClassicColors.HomeLightBubbleUser,
        onSecondaryContainer = ClassicColors.HomeLightOnBubbleUser,
        tertiary = ClassicColors.HomeLightTertiary,
        onTertiary = ClassicColors.HomeLightOnTertiary,
        tertiaryContainer = ClassicColors.HomeLightBubble,
        onTertiaryContainer = ClassicColors.HomeLightInk,
        background = ClassicColors.HomeLightCanvas,
        onBackground = ClassicColors.HomeLightInk,
        surface = ClassicColors.HomeLightCanvas,
        onSurface = ClassicColors.HomeLightInk,
        surfaceVariant = ClassicColors.HomeLightField,
        onSurfaceVariant = ClassicColors.HomeLightMuted,
        surfaceTint = ClassicColors.HomeLightAccent,
        inverseSurface = ClassicColors.HomeLightInk,
        inverseOnSurface = ClassicColors.HomeLightCanvas,
        error = ClassicColors.HomeLightError,
        onError = ClassicColors.HomeLightOnError,
        errorContainer =
            ClassicColors.HomeLightError
                .copy(alpha = CLASSIC_ERROR_FILL_ALPHA_LIGHT)
                .compositeOver(ClassicColors.HomeLightField),
        onErrorContainer = ClassicColors.HomeLightError,
        outline = ClassicColors.HomeLightOutline,
        outlineVariant = ClassicColors.HomeLightHairline,
        scrim = Color.Black,
        surfaceBright = ClassicColors.HomeLightCanvas,
        surfaceContainer = ClassicColors.HomeLightField,
        surfaceContainerHigh = ClassicColors.HomeLightBubble,
        surfaceContainerHighest = ClassicColors.HomeLightHighest,
        surfaceContainerLow = ClassicColors.HomeLightCanvas,
        surfaceContainerLowest = ClassicColors.HomeLightCanvas,
        surfaceDim = ClassicColors.HomeLightHighest,
        primaryFixed = ClassicColors.HomeAccent,
        primaryFixedDim = ClassicColors.HomeAccent,
        onPrimaryFixed = ClassicColors.HomeOnTertiary,
        onPrimaryFixedVariant = ClassicColors.HomeOnTertiary,
        secondaryFixed = ClassicColors.HomeSecondary,
        secondaryFixedDim = ClassicColors.HomeSecondary,
        onSecondaryFixed = ClassicColors.HomeOnTertiary,
        onSecondaryFixedVariant = ClassicColors.HomeOnTertiary,
        tertiaryFixed = ClassicColors.HomeTertiary,
        tertiaryFixedDim = ClassicColors.HomeTertiary,
        onTertiaryFixed = ClassicColors.HomeOnTertiary,
        onTertiaryFixedVariant = ClassicColors.HomeOnTertiary,
    )

internal fun classicColorScheme(dark: Boolean): ColorScheme = if (dark) ClassicDarkScheme else ClassicLightScheme

/** Classic had one accent: success and info used `primary`; only warning and error were distinct. */
internal fun classicStatusColors(dark: Boolean): HermesStatusColors {
    val scheme = classicColorScheme(dark)
    return HermesStatusColors(
        success = scheme.primary,
        successContainer = scheme.primaryContainer,
        onSuccess = scheme.onPrimary,
        warning = if (dark) ClassicColors.HomeWarning else ClassicColors.HomeLightWarning,
        warningContainer =
            if (dark) ClassicColors.HomeWarningContainer else ClassicColors.HomeLightWarningContainer,
        onWarning = if (dark) ClassicColors.HomeOnWarning else ClassicColors.HomeLightOnWarning,
        error = scheme.error,
        errorContainer = scheme.errorContainer,
        onError = scheme.onError,
        onErrorContainer = scheme.onErrorContainer,
        info = scheme.primary,
        infoContainer = scheme.primaryContainer,
        onInfo = scheme.onPrimary,
    )
}

private fun classicStyle(
    family: FontFamily,
    weight: FontWeight,
    size: Int,
    lineHeight: Int,
    letterSpacing: Double,
): TextStyle =
    TextStyle(
        fontFamily = family,
        fontWeight = weight,
        fontSize = size.sp,
        lineHeight = lineHeight.sp,
        letterSpacing = letterSpacing.sp,
    )

/** Classic type hierarchy (main before the design branches): 16 sp body, 22 sp titles, 0.1–0.4 tracking. */
internal fun classicTypographyFor(family: FontFamily): Typography =
    Typography(
        fontFamily = family,
        displayLarge = classicStyle(family, FontWeight.Bold, 44, 52, -0.5),
        displayMedium = classicStyle(family, FontWeight.Bold, 36, 44, -0.25),
        displaySmall = classicStyle(family, FontWeight.SemiBold, 30, 38, 0.0),
        headlineLarge = classicStyle(family, FontWeight.SemiBold, 28, 36, 0.0),
        headlineMedium = classicStyle(family, FontWeight.SemiBold, 28, 36, 0.0),
        headlineSmall = classicStyle(family, FontWeight.SemiBold, 24, 32, 0.0),
        titleLarge = classicStyle(family, FontWeight.SemiBold, 22, 28, 0.1),
        titleMedium = classicStyle(family, FontWeight.Medium, 16, 22, 0.15),
        titleSmall = classicStyle(family, FontWeight.Medium, 14, 20, 0.1),
        bodyLarge = classicStyle(family, FontWeight.Normal, 16, 24, 0.25),
        bodyMedium = classicStyle(family, FontWeight.Normal, 14, 20, 0.2),
        bodySmall = classicStyle(family, FontWeight.Normal, 12, 16, 0.4),
        labelLarge = classicStyle(family, FontWeight.SemiBold, 14, 20, 0.1),
        labelMedium = classicStyle(family, FontWeight.Medium, 12, 16, 0.5),
        labelSmall = classicStyle(family, FontWeight.Medium, 11, 16, 0.5),
    )

/** Classic shape scale from main: 12/8/12/16/28 dp. */
internal val ClassicShapes =
    Shapes(
        extraSmall = RoundedCornerShape(12.dp),
        small = RoundedCornerShape(8.dp),
        medium = RoundedCornerShape(12.dp),
        large = RoundedCornerShape(16.dp),
        extraLarge = RoundedCornerShape(28.dp),
    )
