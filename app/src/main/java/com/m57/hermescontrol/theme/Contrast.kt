package com.m57.hermescontrol.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

internal fun luminanceContrast(
    a: Float,
    b: Float,
): Float = (maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f)

/** Black or white, whichever reads better on [fill]. */
internal fun accentOnColor(fill: Color): Color {
    val luminance = fill.luminance()
    return if (luminanceContrast(luminance, 0f) >= luminanceContrast(luminance, 1f)) Color.Black else Color.White
}
