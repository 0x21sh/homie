package com.m57.hermescontrol.ui.chat.grok

import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.theme.AppDesign
import com.m57.hermescontrol.theme.OrbitShapeTokens
import com.m57.hermescontrol.ui.chat.formatTimestamp

/**
 * Fork (homie): Orbit chat chrome from `docs/design/orbit/Homie-Orbit.html` — left-aligned bot header
 * with avatar and name (the model picker lives in the composer toolbar, not in this header) and a
 * flat 27dp composer island with a hairline. Data flow and actions stay in `ChatScreen`.
 */
@Composable
internal fun OrbitChatHeader(
    modifier: Modifier = Modifier,
    avatar: @Composable () -> Unit = {},
    trailing: @Composable () -> Unit = {},
    name: @Composable () -> Unit,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        avatar()
        Box(modifier = Modifier.weight(1f, fill = false)) { name() }
        trailing()
    }
}

/** Flat Orbit composer island: 27dp radius, card fill and hairline, no shadow. */
@Composable
internal fun OrbitComposerIsland(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(OrbitShapeTokens.ComposerCorner),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 0.dp,
        content = content,
    )
}

/** Chooses the chat header chrome for [design]; both share the same slots and callbacks. */
@Composable
internal fun ChatHeaderPillForDesign(
    design: AppDesign,
    modifier: Modifier = Modifier,
    avatar: @Composable () -> Unit = {},
    trailing: @Composable () -> Unit = {},
    name: @Composable () -> Unit,
) {
    if (design == AppDesign.ORBIT) {
        OrbitChatHeader(
            modifier = modifier,
            avatar = avatar,
            trailing = trailing,
            name = name,
        )
    } else {
        GrokChatHeaderPill(
            modifier = modifier,
            avatar = avatar,
            trailing = trailing,
            name = name,
        )
    }
}

/** Chooses the composer island frame for [design]. */
@Composable
internal fun ChatComposerIsland(
    design: AppDesign,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    when (design) {
        AppDesign.ORBIT -> {
            OrbitComposerIsland(modifier = modifier, content = content)
        }

        AppDesign.CLASSIC -> {
            // Classic composer card from main: 24dp corners, flat card fill, hairline contour.
            Surface(
                modifier = modifier,
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                content()
            }
        }

        else -> {
            GrokComposerIsland(modifier = modifier, content = content)
        }
    }
}

/**
 * Fork (homie): Orbit message bubbles (`.bubble` / `.mine`): 23dp corners with a single 6dp tail
 * corner — bottom-start on the agent reply, bottom-end on the user's own bubble.
 */
internal val OrbitUserBubbleShape =
    RoundedCornerShape(
        topStart = OrbitShapeTokens.BubbleCorner,
        topEnd = OrbitShapeTokens.BubbleCorner,
        bottomEnd = OrbitShapeTokens.BubbleTailCorner,
        bottomStart = OrbitShapeTokens.BubbleCorner,
    )

internal val OrbitAgentBubbleShape =
    RoundedCornerShape(
        topStart = OrbitShapeTokens.BubbleCorner,
        topEnd = OrbitShapeTokens.BubbleCorner,
        bottomEnd = OrbitShapeTokens.BubbleCorner,
        bottomStart = OrbitShapeTokens.BubbleTailCorner,
    )

/** The chat partner an Orbit reply is attributed to (`.author`: avatar, name, time). */
internal data class OrbitChatAuthor(
    val name: String,
    val avatar: @Composable (Dp) -> Unit,
)

internal val LocalOrbitChatAuthor = compositionLocalOf<OrbitChatAuthor?> { null }

/** `.author` line above an Orbit reply: small avatar, bold name, muted clock. */
@Composable
internal fun OrbitAuthorRow(
    author: OrbitChatAuthor,
    timestamp: Long,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier.fillMaxWidth().padding(bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        author.avatar(26.dp)
        Text(
            text = author.name,
            style = MaterialTheme.typography.titleSmall,
            color = scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Text(
            text = formatTimestamp(timestamp, DateFormat.is24HourFormat(LocalContext.current)),
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant,
        )
    }
}
