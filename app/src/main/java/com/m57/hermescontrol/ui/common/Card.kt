package com.m57.hermescontrol.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * Drop-in for the Material `Card` with the defaults of design variant C: `surfaceContainer`, 18dp
 * radius, 1dp `outlineVariant` contour and no shadow. Pass [colors] only when the colour carries a
 * meaning (active, error, warning).
 */
@Composable
fun Card(
    modifier: Modifier = Modifier,
    shape: Shape = TonalDefaults.CardShape,
    colors: CardColors = tonalCardColors(),
    border: BorderStroke? = tonalCardBorder(),
    content: @Composable ColumnScope.() -> Unit,
) {
    androidx.compose.material3.Card(
        modifier = modifier,
        shape = shape,
        colors = colors,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = border,
        content = content,
    )
}

/** Clickable variant of [Card]. */
@Composable
fun Card(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = TonalDefaults.CardShape,
    colors: CardColors = tonalCardColors(),
    border: BorderStroke? = tonalCardBorder(),
    content: @Composable ColumnScope.() -> Unit,
) {
    androidx.compose.material3.Card(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = shape,
        colors = colors,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = border,
        content = content,
    )
}

@Composable
private fun tonalCardColors(): CardColors =
    CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
    )

@Composable
private fun tonalCardBorder(): BorderStroke =
    BorderStroke(TonalDefaults.Hairline, MaterialTheme.colorScheme.outlineVariant)
