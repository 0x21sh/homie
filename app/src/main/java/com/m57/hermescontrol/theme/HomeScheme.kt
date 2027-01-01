package com.m57.hermescontrol.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/** Color picked in the bot profile; the user's own chat bubbles use it as their background. Null = theme default. */
val LocalBotBubbleColor = compositionLocalOf<Color?> { null }

/** Timestamps, chevrons and metadata (design token `onSurfaceSubtle`, not a M3 role). */
val ColorScheme.onSurfaceSubtle: Color
    get() = if (background.luminance() >= 0.5f) HomeLightSubtle else HomeSubtle

private val ColorScheme.isLightTheme: Boolean
    get() = background.luminance() >= 0.5f

// Fork (homie): model sheet tokens, dark/light pair resolved from the current scheme.
val ColorScheme.modelSheetField: Color
    get() = if (isLightTheme) HomeLightSheetField else HomeSheetField

val ColorScheme.modelSheetInset: Color
    get() = if (isLightTheme) HomeLightSheetInset else HomeSheetInset

val ColorScheme.modelSheetStop: Color
    get() = if (isLightTheme) HomeLightSheetStop else HomeSheetStop

val ColorScheme.modelSheetActiveCard: Color
    get() = if (isLightTheme) HomeLightSheetActiveCard else HomeSheetActiveCard

/** Text and icon accent on the active provider card: primary in dark, deep accent blue in light (4.5:1). */
val ColorScheme.modelSheetActiveInk: Color
    get() = if (isLightTheme) modelAccentDeep else primary

val ColorScheme.modelAccentDeep: Color
    get() = if (isLightTheme) HomeLightAccentDeep else HomeAccentDeep

// Fork (homie): bot chats list redesign — card surface of an unread chat row.
val ColorScheme.unreadChatCard: Color
    get() = if (isLightTheme) HomeLightUnreadChatCard else HomeUnreadChatCard
