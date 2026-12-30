package com.m57.hermescontrol.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance

/** Color picked in the bot profile; the user's own chat bubbles use it as their background. Null = theme default. */
val LocalBotBubbleColor = compositionLocalOf<Color?> { null }

private const val ERROR_FILL_ALPHA = 0.16f

// Use a darker content role on the tinted light error container for small text.
private const val ERROR_FILL_ALPHA_LIGHT = 0.12f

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

private val HomeDarkScheme =
    darkColorScheme(
        primary = HomeAccent,
        onPrimary = HomeOnAccent,
        primaryContainer = HomeBubbleUser,
        onPrimaryContainer = HomeOnBubbleUser,
        inversePrimary = HomeLightAccent,
        secondary = HomeSecondary,
        onSecondary = HomeCanvas,
        secondaryContainer = HomeBubbleUser,
        onSecondaryContainer = HomeOnBubbleUser,
        tertiary = HomeTertiary,
        onTertiary = HomeOnTertiary,
        tertiaryContainer = HomeBubble,
        onTertiaryContainer = HomeInk,
        background = HomeCanvas,
        onBackground = HomeInk,
        surface = HomeCanvas,
        onSurface = HomeInk,
        surfaceVariant = HomeChip,
        onSurfaceVariant = HomeMuted,
        surfaceTint = HomeAccent,
        inverseSurface = HomeInk,
        inverseOnSurface = HomeCanvas,
        error = HomeError,
        onError = HomeOnError,
        errorContainer = HomeError.copy(alpha = ERROR_FILL_ALPHA).compositeOver(HomeField),
        onErrorContainer = HomeError,
        outline = HomeOutline,
        outlineVariant = HomeHairline,
        scrim = Color.Black,
        surfaceBright = HomeChip,
        surfaceContainer = HomeField,
        surfaceContainerHigh = HomeBubble,
        surfaceContainerHighest = HomeHighest,
        surfaceContainerLow = HomeCanvas,
        surfaceContainerLowest = HomeCanvas,
        surfaceDim = HomeCanvas,
        primaryFixed = HomeAccent,
        primaryFixedDim = HomeAccent,
        onPrimaryFixed = HomeOnTertiary,
        onPrimaryFixedVariant = HomeOnTertiary,
        secondaryFixed = HomeSecondary,
        secondaryFixedDim = HomeSecondary,
        onSecondaryFixed = HomeOnTertiary,
        onSecondaryFixedVariant = HomeOnTertiary,
        tertiaryFixed = HomeTertiary,
        tertiaryFixedDim = HomeTertiary,
        onTertiaryFixed = HomeOnTertiary,
        onTertiaryFixedVariant = HomeOnTertiary,
    )

private val HomeLightScheme =
    lightColorScheme(
        primary = HomeLightAccent,
        onPrimary = HomeLightOnAccent,
        primaryContainer = HomeLightBubbleUser,
        onPrimaryContainer = HomeLightOnBubbleUser,
        inversePrimary = HomeAccent,
        secondary = HomeLightSecondary,
        onSecondary = HomeLightOnAccent,
        secondaryContainer = HomeLightBubbleUser,
        onSecondaryContainer = HomeLightOnBubbleUser,
        tertiary = HomeLightTertiary,
        onTertiary = HomeLightOnTertiary,
        tertiaryContainer = HomeLightBubble,
        onTertiaryContainer = HomeLightInk,
        background = HomeLightCanvas,
        onBackground = HomeLightInk,
        surface = HomeLightCanvas,
        onSurface = HomeLightInk,
        surfaceVariant = HomeLightField,
        onSurfaceVariant = HomeLightMuted,
        surfaceTint = HomeLightAccent,
        inverseSurface = HomeLightInk,
        inverseOnSurface = HomeLightCanvas,
        error = HomeLightError,
        onError = HomeLightOnError,
        errorContainer = HomeLightError.copy(alpha = ERROR_FILL_ALPHA_LIGHT).compositeOver(HomeLightField),
        onErrorContainer = HomeLightOnErrorContainer,
        outline = HomeLightOutline,
        outlineVariant = HomeLightHairline,
        scrim = Color.Black,
        surfaceBright = HomeLightCanvas,
        surfaceContainer = HomeLightField,
        surfaceContainerHigh = HomeLightBubble,
        surfaceContainerHighest = HomeLightHighest,
        surfaceContainerLow = HomeLightCanvas,
        surfaceContainerLowest = HomeLightCanvas,
        surfaceDim = HomeLightHighest,
        primaryFixed = HomeAccent,
        primaryFixedDim = HomeAccent,
        onPrimaryFixed = HomeOnTertiary,
        onPrimaryFixedVariant = HomeOnTertiary,
        secondaryFixed = HomeSecondary,
        secondaryFixedDim = HomeSecondary,
        onSecondaryFixed = HomeOnTertiary,
        onSecondaryFixedVariant = HomeOnTertiary,
        tertiaryFixed = HomeTertiary,
        tertiaryFixedDim = HomeTertiary,
        onTertiaryFixed = HomeOnTertiary,
        onTertiaryFixedVariant = HomeOnTertiary,
    )

// Fork (homie): bot chats list redesign — card surface of an unread chat row.
private val ColorScheme.isLightHomeSurface: Boolean
    get() = background.luminance() >= 0.5f

val ColorScheme.unreadChatCard: Color
    get() = if (isLightHomeSurface) HomeLightUnreadChatCard else HomeUnreadChatCard

/** Grok × Gemini: the default home palette, independent of the selected light/dark mode. */
internal fun homeColorScheme(dark: Boolean): ColorScheme = if (dark) HomeDarkScheme else HomeLightScheme

/** Keep the informational accent distinct from a successful operation. */
internal fun homeStatusColors(dark: Boolean): HermesStatusColors {
    val scheme = homeColorScheme(dark)
    val success = if (dark) HomeSuccess else HomeLightSuccess
    return HermesStatusColors(
        success = success,
        successContainer = success.copy(alpha = if (dark) 0.14f else 0.10f).compositeOver(scheme.surfaceContainer),
        onSuccess = if (dark) HomeCanvas else accentOnColor(success),
        warning = if (dark) HomeWarning else HomeLightWarning,
        warningContainer = if (dark) HomeWarningContainer else HomeLightWarningContainer,
        onWarning = if (dark) HomeOnWarning else HomeLightOnWarning,
        error = scheme.error,
        errorContainer = scheme.errorContainer,
        onError = scheme.onError,
        onErrorContainer = scheme.onErrorContainer,
        info = scheme.primary,
        infoContainer = scheme.primaryContainer,
        onInfo = scheme.onPrimary,
    )
}
