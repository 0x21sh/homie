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

internal data class HomeOrbitColors(
    val track: Color,
    val arc: Color,
)

/** A neutral, opaque track stays visible even in the part of the ring without the moving arc. */
internal fun homeOrbitColors(background: Color): HomeOrbitColors {
    val luminance = background.luminance()
    val lightTrackLuminance = HomeOrbitLightTrack.luminance()
    return if (luminance < lightTrackLuminance && luminanceContrast(lightTrackLuminance, luminance) >= 3f) {
        HomeOrbitColors(HomeOrbitLightTrack, HomeOrbitLightArc)
    } else {
        HomeOrbitColors(HomeOrbitDarkTrack, HomeOrbitDarkArc)
    }
}
