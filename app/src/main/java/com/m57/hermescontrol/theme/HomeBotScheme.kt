package com.m57.hermescontrol.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/** Color picked in the bot profile; the user's own chat bubbles use it as their background. Null = theme default. */
val LocalBotBubbleColor = compositionLocalOf<Color?> { null }

/** True inside the dark bot-shell chat theme so child composables don't compare raw color hexes. */
val LocalIsHomeChat = compositionLocalOf { false }

/** The bot shell theme. [userBubbleColor] is the color picked in the bot profile, if any. */
@Composable
fun HomeBotTheme(
    canvas: Color = HomeCanvas,
    userBubbleColor: Color? = null,
    content: @Composable () -> Unit,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme.homeBot(canvas),
    ) {
        CompositionLocalProvider(
            LocalBotBubbleColor provides userBubbleColor,
            LocalIsHomeChat provides isDark,
            content = content,
        )
    }
}

/** Timestamps, chevrons and metadata (design token `onSurfaceSubtle`, not an M3 role). */
val ColorScheme.onSurfaceSubtle: Color
    get() = if (background.luminance() >= 0.5f) HomeLightSubtle else HomeSubtle

/** Bot shell palette (Home, chat, bot settings) for dark and light mode. */
fun ColorScheme.homeBot(canvas: Color = HomeCanvas): ColorScheme {
    if (background.luminance() >= 0.5f) return homeBotLight()
    return copy(
        background = canvas,
        surface = canvas,
        surfaceDim = canvas,
        surfaceBright = HomeChip,
        surfaceContainerLowest = canvas,
        surfaceContainerLow = canvas,
        surfaceContainer = HomeField,
        surfaceContainerHigh = HomeBubble,
        surfaceContainerHighest = HomeHighest,
        surfaceVariant = HomeChip,
        onBackground = HomeInk,
        onSurface = HomeInk,
        onSurfaceVariant = HomeMuted,
        outline = HomeOutline,
        outlineVariant = HomeHairline,
        primary = HomeAccent,
        onPrimary = HomeOnAccent,
        primaryContainer = HomeBubbleUser,
        onPrimaryContainer = HomeOnBubbleUser,
        error = HomeError,
        secondary = HomeSecondary,
        onSecondary = HomeCanvas,
        inverseSurface = HomeInk,
        inverseOnSurface = HomeCanvas,
    )
}

private fun ColorScheme.homeBotLight(): ColorScheme =
    copy(
        background = HomeLightCanvas,
        surface = HomeLightCanvas,
        surfaceDim = HomeLightHighest,
        surfaceBright = HomeLightCanvas,
        surfaceContainerLowest = HomeLightCanvas,
        surfaceContainerLow = HomeLightCanvas,
        surfaceContainer = HomeLightField,
        surfaceContainerHigh = HomeLightBubble,
        surfaceContainerHighest = HomeLightHighest,
        surfaceVariant = HomeLightField,
        onBackground = HomeLightInk,
        onSurface = HomeLightInk,
        onSurfaceVariant = HomeLightMuted,
        outline = HomeLightOutline,
        outlineVariant = HomeLightHairline,
        error = HomeLightError,
        primary = HomeLightAccent,
        onPrimary = HomeLightOnAccent,
        primaryContainer = HomeLightBubbleUser,
        onPrimaryContainer = HomeLightOnBubbleUser,
        secondary = HomeLightSecondary,
        onSecondary = HomeLightOnAccent,
        inverseSurface = HomeLightInk,
        inverseOnSurface = HomeLightCanvas,
    )
