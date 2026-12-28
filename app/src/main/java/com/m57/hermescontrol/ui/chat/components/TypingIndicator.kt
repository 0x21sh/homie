package com.m57.hermescontrol.ui.chat.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.theme.rememberAnimationsEnabled
import com.m57.hermescontrol.ui.chat.fullbleed.AgentMessageBubbleShape
import com.m57.hermescontrol.ui.common.TonalDefaults
import kotlin.math.PI
import kotlin.math.cos

private const val DOT_COUNT = 3
private const val WAVE_MS = 1400
private const val DOT_STAGGER_MS = 180

/** Shown while the assistant has not produced visible content yet. */
@Composable
fun TypingIndicator(modifier: Modifier = Modifier) {
    val description = stringResource(R.string.chat_agent_status_typing)
    AgentWorkBubble(
        text = null,
        modifier = modifier.semantics { contentDescription = description }.testTag("typing_indicator"),
    )
}

/** Compact agent bubble with three calm wave dots and an optional status [text]. */
@Composable
internal fun AgentWorkBubble(
    text: String?,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        shape = AgentMessageBubbleShape,
        color = scheme.surfaceContainer,
        border = BorderStroke(TonalDefaults.Hairline, scheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            WaveDots()
            if (text != null) {
                Text(text = text, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
        }
    }
}

/**
 * Three 6dp dots that swell in opacity and size, 180ms apart, without bouncing. The phase is read
 * only inside the draw lambda, so a running wave never recomposes. Animations off: dots at rest.
 */
@Composable
private fun WaveDots() {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    val phase: State<Float>? =
        if (rememberAnimationsEnabled()) {
            rememberInfiniteTransition(label = "agent_wave").animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(WAVE_MS, easing = LinearEasing), RepeatMode.Restart),
                label = "agent_wave_phase",
            )
        } else {
            null
        }
    Canvas(Modifier.size(width = 28.dp, height = 6.dp)) {
        val radius = size.height / 2f
        val step = (size.width - size.height) / (DOT_COUNT - 1)
        for (i in 0 until DOT_COUNT) {
            val swell = phase?.let { waveSwell(it.value, i) } ?: 1f
            drawCircle(
                color = color,
                radius = radius * (0.7f + 0.3f * swell),
                center = Offset(radius + i * step, radius),
                alpha = 0.4f + 0.6f * swell,
            )
        }
    }
}

/** 0 = resting, 1 = fully swollen; a smooth cosine per dot, delayed by its position. */
internal fun waveSwell(
    phase: Float,
    dot: Int,
): Float {
    val shifted = phase - dot * DOT_STAGGER_MS / WAVE_MS.toFloat()
    return ((1 - cos(2 * PI * shifted)) / 2).toFloat()
}
