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

/** Dark home palette. Light mode keeps the resolved light colors. */
fun ColorScheme.homeBot(canvas: Color = HomeCanvas): ColorScheme {
    if (background.luminance() >= 0.5f) return this
    return copy(
        background = canvas,
        surface = canvas,
        surfaceDim = canvas,
        surfaceBright = HomeChip,
        surfaceContainerLowest = canvas,
        surfaceContainerLow = canvas,
        surfaceContainer = HomeField,
        surfaceContainerHigh = HomeBubble,
        surfaceContainerHighest = HomeBubble,
        surfaceVariant = HomeChip,
        onBackground = HomeInk,
        onSurface = HomeInk,
        onSurfaceVariant = HomeMuted,
        outline = HomeHairline,
        outlineVariant = HomeHairline,
        primary = HomeAccent,
        onPrimary = HomeCanvas,
        primaryContainer = HomeBubbleUser,
        onPrimaryContainer = HomeInk,
        secondary = HomeSecondary,
        onSecondary = HomeCanvas,
        inverseSurface = HomeInk,
        inverseOnSurface = HomeCanvas,
    )
}
