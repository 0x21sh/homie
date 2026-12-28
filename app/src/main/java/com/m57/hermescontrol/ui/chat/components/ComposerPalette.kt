package com.m57.hermescontrol.ui.chat.components

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

/**
 * Resolved colors for the chat composer card and its controls (design variant C): a tonal card with
 * a hairline contour, quiet round controls and one `primary` action. While the agent works the
 * action turns into a neutral stop button ([stop] / [onStop]).
 */
internal data class ComposerPalette(
    val card: Color,
    val cardBorder: Color,
    val text: Color,
    val placeholder: Color,
    val control: Color,
    val onControl: Color,
    val onControlVariant: Color,
    val action: Color,
    val onAction: Color,
    val stop: Color,
    val onStop: Color,
)

internal fun composerPalette(scheme: ColorScheme): ComposerPalette =
    ComposerPalette(
        card = scheme.surfaceContainer,
        cardBorder = scheme.outlineVariant,
        text = scheme.onSurface,
        placeholder = scheme.onSurfaceVariant,
        control = scheme.surfaceContainerHigh,
        onControl = scheme.onSurface,
        onControlVariant = scheme.onSurfaceVariant,
        action = scheme.primary,
        onAction = scheme.onPrimary,
        stop = scheme.surfaceContainerHighest,
        onStop = scheme.onSurface,
    )

@Composable
@ReadOnlyComposable
internal fun composerPalette(): ComposerPalette = composerPalette(MaterialTheme.colorScheme)
