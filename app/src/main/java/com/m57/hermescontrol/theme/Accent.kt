package com.m57.hermescontrol.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

// Fork (homie): derives the primary family of the Classic scheme from the user's global accent (#146).

private const val CONTAINER_ALPHA = 0.18f
private const val DARK_TEXT_LIFT = 0.10f
internal const val ACCENT_DEEP_SHADE = 0.34f
private const val TEXT_CONTRAST = 4.5f
private const val CONTRAST_STEP = 0.05f

private val AccentInk = Color(0xFF0B1220)

private fun contrast(
    a: Color,
    b: Color,
): Float = luminanceContrast(a.luminance(), b.luminance())

/** Dark ink or white, whichever contrasts more; plain black for the mid tones where neither reaches 4.5:1. */
internal fun onAccentColor(accent: Color): Color {
    val preferred = if (contrast(accent, AccentInk) >= contrast(accent, Color.White)) AccentInk else Color.White
    return if (contrast(accent, preferred) >= TEXT_CONTRAST) preferred else accentOnColor(accent)
}

/** [color] moved towards [target] until it reads as text on [background]. */
private fun readableOn(
    color: Color,
    background: Color,
    target: Color,
): Color {
    var fraction = 0f
    var result = color
    while (contrast(result, background) < TEXT_CONTRAST && fraction < 1f) {
        fraction = (fraction + CONTRAST_STEP).coerceAtMost(1f)
        result = lerp(color, target, fraction)
    }
    return result
}

/** [accent] null keeps [scheme] exactly as designed. */
internal fun applyAccent(
    scheme: ColorScheme,
    accent: Color?,
    dark: Boolean,
): ColorScheme {
    if (accent == null) return scheme
    val onAccent = onAccentColor(accent)
    val container = accent.copy(alpha = CONTAINER_ALPHA).compositeOver(scheme.background)
    val textTarget = if (dark) Color.White else Color.Black
    val textStart = lerp(accent, textTarget, if (dark) DARK_TEXT_LIFT else ACCENT_DEEP_SHADE)
    val onContainer = readableOn(textStart, container, textTarget)
    val inverseTarget = if (dark) Color.Black else Color.White
    return scheme.copy(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = container,
        onPrimaryContainer = onContainer,
        // Classic uses one blue container for both families.
        secondaryContainer = container,
        onSecondaryContainer = onContainer,
        primaryFixed = accent,
        primaryFixedDim = accent,
        onPrimaryFixed = onAccent,
        onPrimaryFixedVariant = onAccent,
        surfaceTint = accent,
        inversePrimary = readableOn(accent, scheme.inverseSurface, inverseTarget),
    )
}
