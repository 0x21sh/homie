package com.m57.hermescontrol.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

/** Timestamps, chevrons and metadata (design token `onSurfaceSubtle`, not a M3 role). */
val ColorScheme.onSurfaceSubtle: Color
    get() = if (background.luminance() >= 0.5f) HomeLightSubtle else HomeSubtle

private val ColorScheme.isLightTheme: Boolean
    get() = background.luminance() >= 0.5f

/** True when the user's global accent replaced the design's own one; the blue-tinted tokens then follow it. */
private val ColorScheme.hasCustomAccent: Boolean
    get() {
        val dark = !isLightTheme
        return primary != classicColorScheme(dark).primary && primary != orbitColorScheme(dark).primary
    }

// Fork (homie): model sheet tokens, dark/light pair resolved from the current scheme.
val ColorScheme.modelSheetField: Color
    get() = if (isLightTheme) HomeLightSheetField else HomeSheetField

val ColorScheme.modelSheetInset: Color
    get() = if (isLightTheme) HomeLightSheetInset else HomeSheetInset

val ColorScheme.modelSheetStop: Color
    get() = if (isLightTheme) HomeLightSheetStop else HomeSheetStop

val ColorScheme.modelSheetActiveCard: Color
    get() =
        when {
            hasCustomAccent -> primaryContainer
            isLightTheme -> HomeLightSheetActiveCard
            else -> HomeSheetActiveCard
        }

/** Text and icon accent on the active provider card: primary in dark, deep accent blue in light (4.5:1). */
val ColorScheme.modelSheetActiveInk: Color
    get() =
        when {
            hasCustomAccent -> onPrimaryContainer
            isLightTheme -> modelAccentDeep
            else -> primary
        }

val ColorScheme.modelAccentDeep: Color
    get() =
        when {
            hasCustomAccent -> lerp(primary, Color.Black, ACCENT_DEEP_SHADE)
            isLightTheme -> HomeLightAccentDeep
            else -> HomeAccentDeep
        }

// Fork (homie): bot chats list redesign — card surface of an unread chat row.
val ColorScheme.unreadChatCard: Color
    get() =
        when {
            hasCustomAccent -> primaryContainer
            isLightTheme -> HomeLightUnreadChatCard
            else -> HomeUnreadChatCard
        }
