package com.m57.hermescontrol.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/** Keep the orange visual mark legible on both bright and dark themes. */
internal fun homeIndicatorColor(background: Color): Color {
    val luminance = background.luminance()
    return when {
        luminanceContrast(HomeInboxUnread.luminance(), luminance) >= 3f -> HomeInboxUnread
        luminanceContrast(HomeIndicatorBurntOrange.luminance(), luminance) >= 3f -> HomeIndicatorBurntOrange
        else -> HomeIndicatorDeepOrange
    }
}
