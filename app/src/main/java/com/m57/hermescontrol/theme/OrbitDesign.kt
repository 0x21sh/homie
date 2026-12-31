package com.m57.hermescontrol.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Fork (homie): Orbit design tokens, taken from `docs/design/orbit/Homie-Orbit.html` (`#phone` CSS
 * variables). Dark is the default (`--bg #101216`), light is `#phone.light` (`--bg #f7f9fd`).
 *
 * Brand blue: `#a1c7ff` on dark, `#1456ad` on light. The working ring complements the text message;
 * a dot means unread. Every colour role stays here so no composable carries a literal.
 */
object OrbitColors {
    val DarkBg = Color(0xFF101216)
    val DarkSurface = Color(0xFF1A1D23)
    val DarkRaised = Color(0xFF23272F)
    val DarkFg = Color(0xFFF4F6FB)
    val DarkMuted = Color(0xFFAAB1BF)
    val DarkAccent = Color(0xFFA1C7FF)
    val DarkInk = Color(0xFF071E42)
    val DarkSoft = Color(0xFF223657)
    val DarkBorder = Color(0xFF30343B)
    val DarkRed = Color(0xFFFFABA7)
    val DarkOutline = Color(0xFF8795AB)
    val DarkSuccess = Color(0xFF7BD88F)
    val DarkWarning = Color(0xFFF2C14E)

    val LightBg = Color(0xFFF7F9FD)
    val LightSurface = Color(0xFFEBEFF6)
    val LightRaised = Color(0xFFE0E6F0)
    val LightFg = Color(0xFF161922)
    val LightMuted = Color(0xFF525E70)
    val LightAccent = Color(0xFF1456AD)
    val LightInk = Color(0xFFFFFFFF)
    val LightSoft = Color(0xFFD9E8FF)
    val LightBorder = Color(0xFFD9DEE8)
    val LightRed = Color(0xFFB22530)
    val LightOutline = Color(0xFF6B7688)
    val LightSuccess = Color(0xFF1E7A3C)
    val LightWarning = Color(0xFF8A5A00)
    val LightOnErrorContainer = Color(0xFF8C1D26)

    // Orbit live call: the hang-up circle keeps its prototype red in both modes (`.live .hang`).
    val LiveHang = Color(0xFFCC3E48)
    val LiveHangOn = Color(0xFFFFFFFF)
}

/** Shape tokens from the Orbit stylesheet (`--card`, `.sheet`, `.dialog`, `.compose`, `.find`). */
object OrbitShapeTokens {
    val CardCorner = 22.dp
    val HeroCorner = 28.dp
    val DialogCorner = 28.dp
    val SheetTopCorner = 30.dp
    val ComposerCorner = 27.dp
    val FindCorner = 30.dp
    val BubbleCorner = 23.dp
    val BubbleTailCorner = 6.dp
    val PlateCorner = 21.dp
}

/** Size tokens for the Orbit tonal hero card, list rows, controls and navigation (README Android port notes). */
object OrbitSizeTokens {
    val PagePadding = 16.dp
    val HeroHeight = 156.dp
    val RowMinHeight = 67.dp
    val NavHeight = 60.dp
    val AvatarSize = 44.dp
    val ControlHeight = 48.dp
    val FindHeight = 50.dp
    val MiniButtonSize = 44.dp
}

/** Orbit shape hierarchy on the same Material roles, on a 4 dp grid. */
val OrbitShapes =
    Shapes(
        extraSmall = RoundedCornerShape(10.dp),
        small = RoundedCornerShape(14.dp),
        medium = RoundedCornerShape(16.dp),
        large = RoundedCornerShape(OrbitShapeTokens.CardCorner),
        extraLarge = RoundedCornerShape(OrbitShapeTokens.HeroCorner),
    )

private val OrbitDarkScheme =
    darkColorScheme(
        primary = OrbitColors.DarkAccent,
        onPrimary = OrbitColors.DarkInk,
        primaryContainer = OrbitColors.DarkSoft,
        onPrimaryContainer = OrbitColors.DarkAccent,
        inversePrimary = OrbitColors.LightAccent,
        secondary = OrbitColors.DarkAccent,
        onSecondary = OrbitColors.DarkInk,
        secondaryContainer = OrbitColors.DarkSoft,
        onSecondaryContainer = OrbitColors.DarkAccent,
        tertiary = OrbitColors.DarkAccent,
        onTertiary = OrbitColors.DarkInk,
        tertiaryContainer = OrbitColors.DarkRaised,
        onTertiaryContainer = OrbitColors.DarkFg,
        background = OrbitColors.DarkBg,
        onBackground = OrbitColors.DarkFg,
        surface = OrbitColors.DarkBg,
        onSurface = OrbitColors.DarkFg,
        surfaceVariant = OrbitColors.DarkRaised,
        onSurfaceVariant = OrbitColors.DarkMuted,
        surfaceTint = OrbitColors.DarkAccent,
        inverseSurface = OrbitColors.DarkFg,
        inverseOnSurface = OrbitColors.DarkBg,
        error = OrbitColors.DarkRed,
        onError = OrbitColors.DarkInk,
        errorContainer = OrbitColors.DarkRed.copy(alpha = 0.16f).compositeOver(OrbitColors.DarkSurface),
        onErrorContainer = OrbitColors.DarkRed,
        outline = OrbitColors.DarkOutline,
        outlineVariant = OrbitColors.DarkBorder,
        scrim = Color.Black,
        surfaceBright = OrbitColors.DarkRaised,
        surfaceContainer = OrbitColors.DarkSurface,
        surfaceContainerHigh = OrbitColors.DarkRaised,
        surfaceContainerHighest = OrbitColors.DarkRaised,
        surfaceContainerLow = OrbitColors.DarkBg,
        surfaceContainerLowest = OrbitColors.DarkBg,
        surfaceDim = OrbitColors.DarkBg,
        primaryFixed = OrbitColors.DarkAccent,
        primaryFixedDim = OrbitColors.DarkAccent,
        onPrimaryFixed = OrbitColors.DarkInk,
        onPrimaryFixedVariant = OrbitColors.DarkInk,
        secondaryFixed = OrbitColors.DarkAccent,
        secondaryFixedDim = OrbitColors.DarkAccent,
        onSecondaryFixed = OrbitColors.DarkInk,
        onSecondaryFixedVariant = OrbitColors.DarkInk,
        tertiaryFixed = OrbitColors.DarkAccent,
        tertiaryFixedDim = OrbitColors.DarkAccent,
        onTertiaryFixed = OrbitColors.DarkInk,
        onTertiaryFixedVariant = OrbitColors.DarkInk,
    )

private val OrbitLightScheme =
    lightColorScheme(
        primary = OrbitColors.LightAccent,
        onPrimary = OrbitColors.LightInk,
        primaryContainer = OrbitColors.LightSoft,
        onPrimaryContainer = OrbitColors.LightAccent,
        inversePrimary = OrbitColors.DarkAccent,
        secondary = OrbitColors.LightAccent,
        onSecondary = OrbitColors.LightInk,
        secondaryContainer = OrbitColors.LightSoft,
        onSecondaryContainer = OrbitColors.LightAccent,
        tertiary = OrbitColors.LightAccent,
        onTertiary = OrbitColors.LightInk,
        tertiaryContainer = OrbitColors.LightRaised,
        onTertiaryContainer = OrbitColors.LightFg,
        background = OrbitColors.LightBg,
        onBackground = OrbitColors.LightFg,
        surface = OrbitColors.LightBg,
        onSurface = OrbitColors.LightFg,
        surfaceVariant = OrbitColors.LightRaised,
        onSurfaceVariant = OrbitColors.LightMuted,
        surfaceTint = OrbitColors.LightAccent,
        inverseSurface = OrbitColors.LightFg,
        inverseOnSurface = OrbitColors.LightBg,
        error = OrbitColors.LightRed,
        onError = OrbitColors.LightInk,
        errorContainer = OrbitColors.LightRed.copy(alpha = 0.12f).compositeOver(OrbitColors.LightSurface),
        onErrorContainer = OrbitColors.LightOnErrorContainer,
        outline = OrbitColors.LightOutline,
        outlineVariant = OrbitColors.LightBorder,
        scrim = Color.Black,
        surfaceBright = OrbitColors.LightBg,
        surfaceContainer = OrbitColors.LightSurface,
        surfaceContainerHigh = OrbitColors.LightRaised,
        surfaceContainerHighest = OrbitColors.LightRaised,
        surfaceContainerLow = OrbitColors.LightBg,
        surfaceContainerLowest = OrbitColors.LightBg,
        surfaceDim = OrbitColors.LightRaised,
        primaryFixed = OrbitColors.DarkAccent,
        primaryFixedDim = OrbitColors.DarkAccent,
        onPrimaryFixed = OrbitColors.DarkInk,
        onPrimaryFixedVariant = OrbitColors.DarkInk,
        secondaryFixed = OrbitColors.DarkAccent,
        secondaryFixedDim = OrbitColors.DarkAccent,
        onSecondaryFixed = OrbitColors.DarkInk,
        onSecondaryFixedVariant = OrbitColors.DarkInk,
        tertiaryFixed = OrbitColors.DarkAccent,
        tertiaryFixedDim = OrbitColors.DarkAccent,
        onTertiaryFixed = OrbitColors.DarkInk,
        onTertiaryFixedVariant = OrbitColors.DarkInk,
    )

internal fun orbitColorScheme(dark: Boolean): ColorScheme = if (dark) OrbitDarkScheme else OrbitLightScheme

internal fun orbitStatusColors(dark: Boolean): HermesStatusColors {
    val scheme = orbitColorScheme(dark)
    val success = if (dark) OrbitColors.DarkSuccess else OrbitColors.LightSuccess
    return HermesStatusColors(
        success = success,
        successContainer = success.copy(alpha = if (dark) 0.14f else 0.10f).compositeOver(scheme.surfaceContainer),
        onSuccess = if (dark) OrbitColors.DarkBg else accentOnColor(success),
        warning = if (dark) OrbitColors.DarkWarning else OrbitColors.LightWarning,
        warningContainer = OrbitColors.DarkWarning.copy(alpha = 0.16f).compositeOver(scheme.surfaceContainer),
        onWarning = OrbitColors.DarkBg,
        error = scheme.error,
        errorContainer = scheme.errorContainer,
        onError = scheme.onError,
        onErrorContainer = scheme.onErrorContainer,
        info = scheme.primary,
        infoContainer = scheme.primaryContainer,
        onInfo = scheme.onPrimary,
        neutral = scheme.onSurfaceVariant,
    )
}

/** Orbit type roles: sizes, weights and tracking are Orbit's, the family is always the user's app font. */
fun orbitTypography(family: FontFamily): Typography {
    val bold = FontWeight.Bold
    return Typography(
        fontFamily = family,
        displayLarge = orbitStyle(family, bold, 44, 48, -0.5),
        displayMedium = orbitStyle(family, bold, 36, 40, -0.25),
        displaySmall = orbitStyle(family, bold, 30, 36, 0.0),
        headlineLarge = orbitStyle(family, bold, 30, 36, -0.4),
        headlineMedium = orbitStyle(family, bold, 26, 32, -0.3),
        headlineSmall = orbitStyle(family, bold, 24, 30, -0.3),
        titleLarge = orbitStyle(family, bold, 21, 27, -0.2),
        titleMedium = orbitStyle(family, bold, 17, 22, 0.0),
        titleSmall = orbitStyle(family, bold, 14, 19, 0.0),
        bodyLarge = orbitStyle(family, FontWeight.Normal, 16, 25, 0.0),
        bodyMedium = orbitStyle(family, FontWeight.Normal, 15, 22, 0.0),
        bodySmall = orbitStyle(family, FontWeight.Medium, 13, 18, 0.0),
        labelLarge = orbitStyle(family, FontWeight.Medium, 14, 20, 0.0),
        labelMedium = orbitStyle(family, FontWeight.Medium, 13, 17, 0.0),
        labelSmall = orbitStyle(family, FontWeight.Medium, 12, 16, 0.0),
    )
}

private fun orbitStyle(
    family: FontFamily,
    weight: FontWeight,
    size: Int,
    lineHeight: Int,
    tracking: Double,
): TextStyle =
    TextStyle(
        fontFamily = family,
        fontWeight = weight,
        fontSize = size.sp,
        lineHeight = lineHeight.sp,
        letterSpacing = tracking.sp,
    )

/** Orbit hero name: Bold 34 sp, 1.1 line height, in the user's app font (README: scalable sp, never fixed px). */
internal fun orbitHeroTextStyle(family: FontFamily): TextStyle =
    TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.4).sp,
    )

/** Orbit hero name in the current app font, taken from the theme typography. */
val OrbitHeroTextStyle: TextStyle
    @Composable
    get() = orbitHeroTextStyle(MaterialTheme.typography.titleLarge.fontFamily ?: FontFamily.Default)

/** Typography for [design], keeping the user's app font for body text. */
internal fun typographyForDesign(
    design: AppDesign,
    appFont: AppFont,
): Typography = if (design == AppDesign.ORBIT) orbitTypography(appFont.family) else typographyFor(appFont.family)

internal fun shapesForDesign(design: AppDesign): Shapes = if (design == AppDesign.ORBIT) OrbitShapes else HermesShapes
