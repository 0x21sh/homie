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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.model.VoiceLiveMode
import com.m57.hermescontrol.theme.HermesControlTheme
import com.m57.hermescontrol.theme.HomeInboxUnread
import com.m57.hermescontrol.theme.rememberAnimationsEnabled
import com.m57.hermescontrol.ui.common.HermesIconButton
import com.m57.hermescontrol.ui.common.HermesTooltip
import com.m57.hermescontrol.voice.live.VoiceLivePhase
import com.m57.hermescontrol.voice.live.VoiceLiveUiState
import kotlin.math.PI
import kotlin.math.sin

/**
 * GrokBot-style live-call pill floating directly below the chat top bar while the call sheet is
 * collapsed: bot avatar, animated waveform, settings (opens the full call sheet), mute and a red
 * hang-up button.
 *
 * The waveform reads its animation phase only inside the draw lambda, so a running call redraws
 * one small canvas per frame without recomposing the pill.
 */
@Composable
fun VoiceLiveFloatingPill(
    state: VoiceLiveUiState,
    onExpand: () -> Unit,
    onToggleMute: () -> Unit,
    onHangUp: () -> Unit,
    modifier: Modifier = Modifier,
    avatar: @Composable () -> Unit = { DefaultCallAvatar() },
) {
    val level =
        when {
            state.phase == VoiceLivePhase.SPEAKING -> state.assistantLevel
            state.isMuted -> 0f
            else -> state.micLevel
        }
    val callLabel = stringResource(R.string.voice_live_pill_label, formatVoiceCallDuration(state.elapsedSeconds))

    Surface(
        modifier =
            modifier
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .testTag("voice_live_floating_pill"),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 6.dp,
    ) {
        Row(
            modifier =
                Modifier
                    .clickable(onClick = onExpand)
                    .semantics { contentDescription = callLabel }
                    .padding(start = 8.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.size(32.dp), contentAlignment = Alignment.Center) { avatar() }
            Spacer(Modifier.width(10.dp))
            VoiceWaveform(
                level = level,
                active = state.phase != VoiceLivePhase.CONNECTING,
                modifier = Modifier.size(width = 72.dp, height = 24.dp),
            )
            Spacer(Modifier.width(8.dp))
            HermesIconButton(
                imageVector = Icons.Outlined.Settings,
                label = stringResource(R.string.voice_live_pill_settings),
                onClick = onExpand,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(38.dp).testTag("voice_live_pill_settings"),
            )
            HermesIconButton(
                imageVector = if (state.isMuted) Icons.Default.MicOff else Icons.Default.Mic,
                label = stringResource(if (state.isMuted) R.string.voice_live_unmute else R.string.voice_live_mute),
                onClick = onToggleMute,
                tint = if (state.isMuted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(38.dp).testTag("voice_live_pill_mute"),
            )
            Spacer(Modifier.width(2.dp))
            val hangUpDesc = stringResource(R.string.voice_live_hang_up)
            HermesTooltip(hangUpDesc) {
                FilledIconButton(
                    onClick = onHangUp,
                    colors =
                        IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                        ),
                    modifier = Modifier.size(38.dp).testTag("voice_live_pill_hangup"),
                ) {
                    Icon(
                        imageVector = Icons.Default.CallEnd,
                        contentDescription = hangUpDesc,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun DefaultCallAvatar() {
    Box(
        modifier =
            Modifier
                .size(32.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
    )
}

/**
 * Orange live waveform: a travelling sine envelope scaled by the current audio [level]. With
 * reduced motion the bars stay at their level-driven height without travelling.
 */
@Composable
internal fun VoiceWaveform(
    level: Float,
    modifier: Modifier = Modifier,
    active: Boolean = true,
    color: Color = HomeInboxUnread,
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
@Preview(name = "Narrow", showBackground = true, widthDp = 320)
@Composable
fun VoiceLiveFloatingPillPreview() {
    HermesControlTheme {
        Column(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
            VoiceLiveFloatingPill(
                state =
                    VoiceLiveUiState(
                        phase = VoiceLivePhase.LISTENING,
                        engine = VoiceLiveMode.GPT_LIVE,
                        elapsedSeconds = 42L,
                        micLevel = 0.5f,
                    ),
                onExpand = {},
                onToggleMute = {},
                onHangUp = {},
            )
            Spacer(Modifier.height(4.dp))
        }
    }
}
