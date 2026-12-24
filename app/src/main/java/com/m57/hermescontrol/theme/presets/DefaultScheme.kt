package com.m57.hermescontrol.theme.presets

import androidx.compose.ui.graphics.Color
import com.m57.hermescontrol.theme.DarkCanvasBase
import com.m57.hermescontrol.theme.DarkCanvasHigh
import com.m57.hermescontrol.theme.DarkCanvasHighest
import com.m57.hermescontrol.theme.DarkCanvasLow
import com.m57.hermescontrol.theme.DarkCanvasLowest
import com.m57.hermescontrol.theme.HermesStatusColors
import com.m57.hermescontrol.theme.PaletteColors
import com.m57.hermescontrol.theme.buildTheme

// ---------------------------------------------------------------------
// Slate Dark — named swatches
// ---------------------------------------------------------------------

private val SlateDarkBg0 = DarkCanvasLowest
private val SlateDarkBg1 = DarkCanvasBase
private val SlateDarkBg2 = DarkCanvasLow
private val SlateDarkBg3 = DarkCanvasHigh
private val SlateDarkBg4 = DarkCanvasHighest
private val SlateDarkFg1 = Color(0xFFDEE3E5)
private val SlateDarkFg2 = Color(0xFFCEE7EC)
private val SlateDarkFg3 = Color(0xFFBEC8CA)
private val SlateGray = Color(0xFF889294) // same neutral gray in both modes

// "Bright" accents — high-visibility variants against dark surfaces.
private val SlateBrightTeal = Color(0xFF80D5D2)
private val SlateBrightBlue = Color(0xFF8AB4F8) // design variant C primary (= HomeAccent)
private val SlateBrightCyan = Color(0xFFB2CBD0)
private val SlateBrightGreen = Color(0xFF81D692)
private val SlateBrightYellow = Color(0xFFECC248)
private val SlateBrightRed = Color(0xFFFFB4AB)
private val SlateBrightInfo = Color(0xFF8ECEFF)
private val SlateDarkBlueContainer = Color(0xFF1E2D44) // = HomeBubbleUser (design variant C)

// ---------------------------------------------------------------------
// Slate Light — named swatches
// ---------------------------------------------------------------------

private val SlateLightBg0 = Color(0xFFF5FAFC)
private val SlateLightBg1 = Color(0xFFEFF4F6)
private val SlateLightBg2 = Color(0xFFE9EEF0)
private val SlateLightBg3 = Color(0xFFE3E8EA)
private val SlateLightBg4 = Color(0xFFDEE3E5)
private val SlateLightFg1 = Color(0xFF171C1E)
private val SlateLightFg2 = Color(0xFF051F23)
private val SlateLightFg3 = Color(0xFF3F484A)

// "Faded" accents — muted variants for light background contrast.
private val SlateFadedTeal = Color(0xFF006A68)
private val SlateFadedBlue = Color(0xFF1A73E8) // = HomeLightAccent (design variant C)
private val SlateFadedCyan = Color(0xFF4A6367)
private val SlateFadedGreen = Color(0xFF126D2B)
private val SlateFadedYellow = Color(0xFF725C00)
private val SlateFadedRed = Color(0xFFBA1A1A)
private val SlateFadedInfo = Color(0xFF006393)
private val SlateLightBlueContainer = Color(0xFFD2E3FC)
private val SlateLightOnBlueContainer = Color(0xFF0E1D2A)
private val SlateLightTealContainer = Color(0xFFCCE8E6)
private val SlateLightOutline = Color(0xFF6F797B) // 4.3:1 on Bg0; #889294 was only 3.0:1

/** Default theme (Slate): the home blue is primary, teal is the tertiary accent. */
val DefaultTheme =
    buildTheme(
        dark =
            PaletteColors(
                primary = SlateBrightBlue,
                onPrimary = SlateDarkBg0,
                primaryContainer = SlateDarkBlueContainer,
                onPrimaryContainer = SlateDarkFg1,
                secondary = SlateBrightCyan,
                onSecondary = SlateDarkBg0,
                secondaryContainer = SlateDarkBg3,
                onSecondaryContainer = SlateDarkFg2,
                tertiary = SlateBrightTeal,
                onTertiary = SlateDarkBg0,
                tertiaryContainer = SlateDarkBg4,
                onTertiaryContainer = SlateDarkFg1,
                background = SlateDarkBg1,
                onBackground = SlateDarkFg1,
                surface = SlateDarkBg1,
                onSurface = SlateDarkFg1,
                surfaceVariant = SlateDarkBg2,
                onSurfaceVariant = SlateDarkFg3,
                surfaceDim = SlateDarkBg1,
                surfaceBright = SlateDarkBg4,
                primaryFixed = SlateBrightBlue,
                primaryFixedDim = SlateBrightBlue,
                onPrimaryFixed = SlateDarkBg0,
                onPrimaryFixedVariant = SlateDarkBg0,
                secondaryFixed = SlateBrightCyan,
                secondaryFixedDim = SlateBrightCyan,
                onSecondaryFixed = SlateDarkBg0,
                onSecondaryFixedVariant = SlateDarkBg0,
                tertiaryFixed = SlateBrightTeal,
                tertiaryFixedDim = SlateBrightTeal,
                onTertiaryFixed = SlateDarkBg0,
                onTertiaryFixedVariant = SlateDarkBg0,
                surfaceContainerLowest = SlateDarkBg1,
                surfaceContainerLow = SlateDarkBg1,
                surfaceContainer = SlateDarkBg2,
                surfaceContainerHigh = SlateDarkBg3,
                surfaceContainerHighest = SlateDarkBg4,
                inverseSurface = SlateDarkFg1,
                inverseOnSurface = SlateDarkBg0,
                inversePrimary = SlateFadedBlue,
                outline = SlateGray,
                outlineVariant = SlateDarkBg3,
                scrim = SlateDarkBg0,
                status =
                    HermesStatusColors(
                        success = SlateBrightGreen,
                        successContainer = SlateDarkBg3,
                        onSuccess = SlateDarkBg0,
                        warning = SlateBrightYellow,
                        warningContainer = SlateDarkBg3,
                        onWarning = SlateDarkBg0,
                        error = SlateBrightRed,
                        errorContainer = SlateDarkBg3,
                        onError = SlateDarkBg0,
                        onErrorContainer = SlateBrightRed,
                        info = SlateBrightInfo,
                        infoContainer = SlateDarkBg3,
                        onInfo = SlateDarkBg0,
                    ),
            ),
        light =
            PaletteColors(
                primary = SlateFadedBlue,
                onPrimary = Color(0xFFFFFFFF), // 4.6:1 on the variant C light primary
                primaryContainer = SlateLightBlueContainer,
                onPrimaryContainer = SlateLightOnBlueContainer,
                secondary = SlateFadedCyan,
                onSecondary = SlateLightBg0,
                secondaryContainer = SlateLightBg3,
                onSecondaryContainer = SlateLightFg2,
                tertiary = SlateFadedTeal,
                onTertiary = SlateLightBg0,
                tertiaryContainer = SlateLightTealContainer,
                onTertiaryContainer = SlateLightFg1,
                background = SlateLightBg0,
                onBackground = SlateLightFg1,
                surface = SlateLightBg0,
                onSurface = SlateLightFg1,
                surfaceVariant = SlateLightBg1,
                onSurfaceVariant = SlateLightFg3,
                surfaceDim = SlateLightBg4,
                surfaceBright = SlateLightBg0,
                primaryFixed = SlateBrightBlue,
                primaryFixedDim = SlateBrightBlue,
                onPrimaryFixed = SlateDarkBg0,
                onPrimaryFixedVariant = SlateDarkBg0,
                secondaryFixed = SlateBrightCyan,
                secondaryFixedDim = SlateBrightCyan,
                onSecondaryFixed = SlateDarkBg0,
                onSecondaryFixedVariant = SlateDarkBg0,
                tertiaryFixed = SlateBrightTeal,
                tertiaryFixedDim = SlateBrightTeal,
                onTertiaryFixed = SlateDarkBg0,
                onTertiaryFixedVariant = SlateDarkBg0,
                surfaceContainerLowest = SlateLightBg0,
                surfaceContainerLow = SlateLightBg1,
                surfaceContainer = SlateLightBg2,
                surfaceContainerHigh = SlateLightBg3,
                surfaceContainerHighest = SlateLightBg4,
                inverseSurface = SlateLightFg1,
                inverseOnSurface = SlateLightBg0,
                inversePrimary = SlateBrightBlue,
                outline = SlateLightOutline,
                outlineVariant = SlateLightBg3,
                scrim = SlateLightBg0,
                status =
                    HermesStatusColors(
                        success = SlateFadedGreen,
                        successContainer = SlateLightBg3,
                        onSuccess = SlateLightBg0,
                        warning = SlateFadedYellow,
                        warningContainer = SlateLightBg3,
                        onWarning = SlateLightBg0,
                        error = SlateFadedRed,
                        errorContainer = SlateLightBg3,
                        onError = SlateLightBg0,
                        onErrorContainer = SlateFadedRed,
                        info = SlateFadedInfo,
                        infoContainer = SlateLightBg3,
                        onInfo = SlateLightBg0,
                    ),
            ),
    )
