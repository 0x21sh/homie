package com.m57.hermescontrol.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance

/** Color picked in the bot profile; the user's own chat bubbles use it as their background. Null = theme default. */
val LocalBotBubbleColor = compositionLocalOf<Color?> { null }

/** True when the user's custom accent (Darstellung → Akzentfarbe) is active; the shell then keeps it as primary. */
val LocalCustomAccentActive = compositionLocalOf { false }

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
        colorScheme = MaterialTheme.colorScheme.homeBot(canvas, keepPrimary = LocalCustomAccentActive.current),
    ) {
        CompositionLocalProvider(
            LocalBotBubbleColor provides userBubbleColor,
            LocalIsHomeChat provides isDark,
            LocalHermesStatusColors provides
                LocalHermesStatusColors.current.withShellAccent(MaterialTheme.colorScheme),
            content = content,
        )
    }
}

/** The shell has a single accent: "good" and "info" use it, only warnings and errors keep a colour of their own. */
internal fun HermesStatusColors.withShellAccent(scheme: ColorScheme): HermesStatusColors =
    copy(
        success = scheme.primary,
        successContainer = scheme.primaryContainer,
        onSuccess = scheme.onPrimary,
        info = scheme.primary,
        infoContainer = scheme.primaryContainer,
        onInfo = scheme.onPrimary,
        error = scheme.error,
        errorContainer = scheme.errorContainer,
        onError = scheme.onError,
        onErrorContainer = scheme.onErrorContainer,
    )

private const val ERROR_FILL_ALPHA = 0.16f

// 16% would leave the red text at 4.47:1 on white; 12% clears WCAG AA (4.75:1).
private const val ERROR_FILL_ALPHA_LIGHT = 0.12f

/** Timestamps, chevrons and metadata (design token `onSurfaceSubtle`, not an M3 role). */
val ColorScheme.onSurfaceSubtle: Color
    get() = if (background.luminance() >= 0.5f) HomeLightSubtle else HomeSubtle

/** Bot shell palette (Home, chat, bot settings) for dark and light mode. */
fun ColorScheme.homeBot(
    canvas: Color = HomeCanvas,
    keepPrimary: Boolean = false,
): ColorScheme {
    val shell = if (background.luminance() >= 0.5f) homeBotLight() else homeBotDark(canvas)
    return if (keepPrimary) {
        shell.copy(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
        )
    } else {
        shell
    }
}

private fun ColorScheme.homeBotDark(canvas: Color): ColorScheme =
    copy(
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
        secondaryContainer = HomeBubbleUser,
        onSecondaryContainer = HomeOnBubbleUser,
        tertiaryContainer = HomeBubble,
        onTertiaryContainer = HomeInk,
        error = HomeError,
        errorContainer = HomeError.copy(alpha = ERROR_FILL_ALPHA).compositeOver(HomeField),
        onErrorContainer = HomeError,
        secondary = HomeSecondary,
        onSecondary = HomeCanvas,
        inverseSurface = HomeInk,
        inverseOnSurface = HomeCanvas,
    )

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
        errorContainer = HomeLightError.copy(alpha = ERROR_FILL_ALPHA_LIGHT).compositeOver(HomeLightField),
        onErrorContainer = HomeLightError,
        primary = HomeLightAccent,
        onPrimary = HomeLightOnAccent,
        primaryContainer = HomeLightBubbleUser,
        onPrimaryContainer = HomeLightOnBubbleUser,
        secondaryContainer = HomeLightBubbleUser,
        onSecondaryContainer = HomeLightOnBubbleUser,
        tertiaryContainer = HomeLightBubble,
        onTertiaryContainer = HomeLightInk,
        secondary = HomeLightSecondary,
        onSecondary = HomeLightOnAccent,
        inverseSurface = HomeLightInk,
        inverseOnSurface = HomeLightCanvas,
    )
