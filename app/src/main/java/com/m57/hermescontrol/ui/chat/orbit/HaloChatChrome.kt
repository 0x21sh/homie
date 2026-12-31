package com.m57.hermescontrol.ui.chat.orbit

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

internal val HaloComposerIslandShape = RoundedCornerShape(26.dp)

/**
 * Floating composer island: surface-1 fill, strong contour, 26dp radius and a restrained shadow,
 * so the input reads as one floating pill above the transcript.
 */
@Composable
internal fun HaloComposerIsland(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = HaloComposerIslandShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.34f)),
        shadowElevation = 2.dp,
    ) {
        content()
    }
}

/**
 * Centred header pill content: avatar, bot name (opens the bot) and the trailing status slots.
 * [name] is a slot, because the caller owns the title widget with its own click/long-click and
 * test tag. The model picker lives in the composer toolbar, never in this header.
 */
@Composable
internal fun HaloChatHeaderPill(
    modifier: Modifier = Modifier,
    avatar: @Composable () -> Unit = {},
    trailing: @Composable () -> Unit = {},
    name: @Composable () -> Unit,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        avatar()
        Box(modifier = Modifier.weight(1f, fill = false)) { name() }
        trailing()
    }
}
