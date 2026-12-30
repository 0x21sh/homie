package com.m57.hermescontrol.ui.chat.components

import android.content.res.Configuration
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.theme.HermesControlTheme
import com.m57.hermescontrol.theme.rememberAnimationsEnabled
import kotlin.math.PI
import kotlin.math.sin

/**
 * Live waveform shared by the call surfaces (sheet, dock and voice-note strip): a travelling sine
 * envelope scaled by the current audio [level]. With reduced motion the bars stay at their
 * level-driven height without travelling.
 *
 * The waveform reads its animation phase only inside the draw lambda, so a running call redraws
 * one small canvas per frame without recomposing its host.
 */
@Composable
internal fun VoiceWaveform(
    level: Float,
    modifier: Modifier = Modifier,
    active: Boolean = true,
    color: Color = voiceIndicatorColor(),
    bars: Int = 13,
) {
    val animate = rememberAnimationsEnabled() && active
    val smoothLevel by animateFloatAsState(level.coerceIn(0f, 1f), tween(120), label = "wave_level")
    val phase: State<Float> =
        if (animate) {
            rememberInfiniteTransition(label = "wave").animateFloat(
                initialValue = 0f,
                targetValue = (2 * PI).toFloat(),
                animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart),
                label = "wave_phase",
            )
        } else {
            remember { mutableStateOf(0f) }
        }
    Canvas(modifier = modifier) {
        val gap = 2.dp.toPx()
        val barWidth = (size.width - gap * (bars - 1)) / bars
        val p = phase.value
        val amp = 0.18f + smoothLevel * 0.82f
        for (i in 0 until bars) {
            val wave = if (animate) (sin(p + i * 0.7f) + 1f) / 2f else 0.6f
            val h = size.height * (0.16f + amp * (0.35f + 0.65f * wave)).coerceAtMost(1f)
            drawRoundRect(
                color = color,
                topLeft = Offset(x = i * (barWidth + gap), y = (size.height - h) / 2f),
                size = Size(width = barWidth, height = h),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}

/** Call duration as `MM:SS` (hours roll into minutes). */
internal fun formatVoiceCallDuration(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    return "${(safe / 60).toString().padStart(2, '0')}:${(safe % 60).toString().padStart(2, '0')}"
}

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun VoiceWaveformPreview() {
    HermesControlTheme {
        Column(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
            VoiceWaveform(level = 0.5f, modifier = Modifier.size(width = 72.dp, height = 24.dp))
        }
    }
}
