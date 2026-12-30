package com.m57.hermescontrol.ui.chat.orbit

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BluetoothAudio
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.theme.OrbitColors
import com.m57.hermescontrol.theme.rememberAnimationsEnabled
import com.m57.hermescontrol.ui.chat.components.VoiceLiveAudioSheet
import com.m57.hermescontrol.ui.chat.components.formatElapsedCallTime
import com.m57.hermescontrol.ui.chat.components.nextAudioRoute
import com.m57.hermescontrol.ui.common.HermesTooltip
import com.m57.hermescontrol.voice.audio.CallAudioRoute
import com.m57.hermescontrol.voice.live.VoiceLivePhase
import com.m57.hermescontrol.voice.live.VoiceLiveUiState
import com.m57.hermescontrol.voice.live.transcriptLines
import com.m57.hermescontrol.ui.common.HapticFilledIconButton as FilledIconButton
import com.m57.hermescontrol.ui.common.HapticFilledTonalIconButton as FilledTonalIconButton

/**
 * Fork (homie): Orbit live call from `docs/design/orbit/Homie-Orbit.html` (`live` / `audio`).
 * Same [VoiceLiveUiState] and callbacks as `VoiceLiveSheet`, different structure: top bar with
 * collapse chevron, "Live" title, keep-screen-on sun and audio settings; bot name plus status
 * ("Hört zu · 02:14" / "Stummgeschaltet"); the 11-ring orb around the bot avatar; the latest
 * transcript line in quotes; route · voice line; three round actions (route, mute, hang up).
 */
@Composable
internal fun OrbitLiveCall(
    state: VoiceLiveUiState,
    botName: String,
    avatar: @Composable (Dp) -> Unit,
    onCollapse: () -> Unit,
    onToggleMute: () -> Unit,
    onSelectAudioRoute: (CallAudioRoute) -> Unit,
    onToggleKeepScreenOn: () -> Unit,
    onHangUp: () -> Unit,
    modifier: Modifier = Modifier,
    onSelectVoice: (String) -> Unit = {},
    onToggleTranscript: (Boolean) -> Unit = {},
) {
    var showAudioSheet by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme

    val phaseText =
        when (state.phase) {
            VoiceLivePhase.CONNECTING -> stringResource(R.string.voice_live_phase_connecting)
            VoiceLivePhase.LISTENING -> stringResource(R.string.voice_live_phase_listening)
            VoiceLivePhase.THINKING -> stringResource(R.string.voice_live_phase_thinking)
            VoiceLivePhase.SPEAKING -> stringResource(R.string.voice_live_phase_speaking)
            VoiceLivePhase.ERROR -> state.errorMessage ?: stringResource(R.string.voice_live_phase_error)
            VoiceLivePhase.IDLE -> ""
        }
    val statusText =
        if (state.isMuted) {
            stringResource(R.string.orbit_live_muted)
        } else {
            val time = formatElapsedCallTime(state.elapsedSeconds)
            stringResource(
                R.string.orbit_live_status,
                phaseText.ifBlank { stringResource(R.string.orbit_live_title) },
                time,
            )
        }
    val routeLabel =
        when (state.audioRoute) {
            CallAudioRoute.EARPIECE -> stringResource(R.string.orbit_route_earpiece)
            CallAudioRoute.SPEAKER -> stringResource(R.string.orbit_route_speaker)
            CallAudioRoute.BLUETOOTH -> stringResource(R.string.orbit_route_bluetooth)
        }
    val audioLine =
        if (state.voice.isBlank()) {
            routeLabel
        } else {
            stringResource(R.string.orbit_live_status, routeLabel, state.voice)
        }
    val lines = state.transcriptLines()
    val latestLine = lines.lastOrNull()?.text

    Surface(
        modifier = modifier.fillMaxSize().testTag("voice_live_sheet"),
        color = scheme.surface,
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(scheme.primary.copy(alpha = 0.16f), scheme.surface.copy(alpha = 0f)),
                        ),
                    ),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Top bar: collapse, title, keep-screen-on, audio settings
                Row(
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val collapseDesc = stringResource(R.string.voice_live_collapse)
                    HermesTooltip(collapseDesc) {
                        FilledTonalIconButton(
                            onClick = onCollapse,
                            modifier = Modifier.testTag("voice_live_collapse_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = collapseDesc,
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.orbit_live_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = scheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )

                    val keepAwakeDesc = stringResource(R.string.voice_live_keep_screen_on)
                    val keepAwakeState =
                        stringResource(
                            if (state.keepScreenOn) {
                                R.string.voice_live_keep_screen_state_on
                            } else {
                                R.string.voice_live_keep_screen_state_off
                            },
                        )
                    HermesTooltip(keepAwakeDesc) {
                        FilledTonalIconButton(
                            onClick = onToggleKeepScreenOn,
                            colors =
                                if (state.keepScreenOn) {
                                    IconButtonDefaults.filledTonalIconButtonColors(
                                        containerColor = scheme.primaryContainer,
                                        contentColor = scheme.primary,
                                    )
                                } else {
                                    IconButtonDefaults.filledTonalIconButtonColors()
                                },
                            modifier =
                                Modifier
                                    .semantics {
                                        contentDescription = keepAwakeDesc
                                        stateDescription = keepAwakeState
                                    }.testTag("voice_live_keep_screen_button"),
                        ) {
                            Icon(imageVector = Icons.Outlined.LightMode, contentDescription = null)
                        }
                    }

                    val audioSettingsDesc = stringResource(R.string.voice_live_audio_settings)
                    HermesTooltip(audioSettingsDesc) {
                        FilledTonalIconButton(
                            onClick = { showAudioSheet = true },
                            modifier = Modifier.testTag("voice_live_audio_settings_button"),
                        ) {
                            Icon(imageVector = Icons.Default.Tune, contentDescription = audioSettingsDesc)
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceEvenly,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = botName,
                            style = MaterialTheme.typography.headlineLarge,
                            color = scheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = statusText,
                            modifier = Modifier.padding(top = 4.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color =
                                if (state.phase == VoiceLivePhase.ERROR) {
                                    scheme.error
                                } else {
                                    scheme.onSurfaceVariant
                                },
                            textAlign = TextAlign.Center,
                        )
                    }

                    OrbitCallOrb(state = state, avatar = avatar)

                    if (state.showTranscript) {
                        Box(
                            modifier = Modifier.fillMaxWidth().height(64.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            val quote =
                                latestLine?.takeIf { it.isNotBlank() }?.let {
                                    stringResource(R.string.orbit_live_transcript_quote, it)
                                }
                            if (quote != null) {
                                Text(
                                    text = quote,
                                    modifier = Modifier.fillMaxWidth().testTag("voice_live_transcript"),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = scheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    state.errorMessage?.takeIf { state.phase != VoiceLivePhase.ERROR }?.let { notice ->
                        Text(
                            text = notice,
                            modifier = Modifier.padding(top = 4.dp).testTag("voice_live_notice"),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.error,
                            textAlign = TextAlign.Center,
                        )
                    }
                    state.authFallbackNotice?.let { notice ->
                        Text(
                            text = notice,
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = audioLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val routeIcon =
                                when (state.audioRoute) {
                                    CallAudioRoute.SPEAKER -> Icons.AutoMirrored.Filled.VolumeUp
                                    CallAudioRoute.BLUETOOTH -> Icons.Default.BluetoothAudio
                                    CallAudioRoute.EARPIECE -> Icons.Default.PhoneInTalk
                                }
                            val routeDesc = stringResource(R.string.voice_live_audio_route, routeLabel)
                            HermesTooltip(routeDesc) {
                                FilledTonalIconButton(
                                    onClick = {
                                        onSelectAudioRoute(nextAudioRoute(state.audioRoute, state.availableRoutes))
                                    },
                                    modifier =
                                        Modifier
                                            .weight(1f)
                                            .height(62.dp)
                                            .semantics { contentDescription = routeDesc }
                                            .testTag("voice_live_route_button"),
                                ) {
                                    Icon(imageVector = routeIcon, contentDescription = null)
                                }
                            }

                            val muteDesc =
                                stringResource(
                                    if (state.isMuted) R.string.voice_live_unmute else R.string.voice_live_mute,
                                )
                            HermesTooltip(muteDesc) {
                                FilledTonalIconButton(
                                    onClick = onToggleMute,
                                    colors =
                                        if (state.isMuted) {
                                            IconButtonDefaults.filledTonalIconButtonColors(
                                                containerColor = scheme.primary,
                                                contentColor = scheme.onPrimary,
                                            )
                                        } else {
                                            IconButtonDefaults.filledTonalIconButtonColors()
                                        },
                                    modifier =
                                        Modifier
                                            .weight(1f)
                                            .height(62.dp)
                                            .semantics { contentDescription = muteDesc }
                                            .testTag("voice_live_mute_button"),
                                ) {
                                    Icon(
                                        imageVector = if (state.isMuted) Icons.Default.MicOff else Icons.Default.Mic,
                                        contentDescription = null,
                                    )
                                }
                            }

                            val hangUpDesc = stringResource(R.string.voice_live_hang_up)
                            HermesTooltip(hangUpDesc) {
                                FilledIconButton(
                                    onClick = onHangUp,
                                    shape = CircleShape,
                                    colors =
                                        IconButtonDefaults.filledIconButtonColors(
                                            containerColor = OrbitColors.LiveHang,
                                            contentColor = OrbitColors.LiveHangOn,
                                        ),
                                    modifier =
                                        Modifier
                                            .weight(1f)
                                            .height(62.dp)
                                            .semantics { contentDescription = hangUpDesc }
                                            .testTag("voice_live_hangup_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CallEnd,
                                        contentDescription = null,
                                        modifier = Modifier.size(26.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showAudioSheet) {
            VoiceLiveAudioSheet(
                state = state,
                onSelectVoice = onSelectVoice,
                onToggleTranscript = onToggleTranscript,
                onDismiss = { showAudioSheet = false },
            )
        }
    }
}

/** `.orb`: 11 hairline accent rings around the bot avatar, each turning at its own speed. */
@Composable
private fun OrbitCallOrb(
    state: VoiceLiveUiState,
    avatar: @Composable (Dp) -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    val moving = rememberAnimationsEnabled() && !state.isMuted && state.phase != VoiceLivePhase.IDLE
    BoxWithConstraints(
        modifier = Modifier.size(254.dp),
        contentAlignment = Alignment.Center,
    ) {
        val orbSize: Dp = if (maxWidth < 254.dp) maxWidth else 254.dp
        val transition = rememberInfiniteTransition(label = "orbit_call_orb")
        val turn by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec =
                infiniteRepeatable(tween(durationMillis = 10_000, easing = LinearEasing), RepeatMode.Restart),
            label = "orbit_call_turn",
        )
        val rings = 11
        for (index in 0 until rings) {
            val insetPercent = 3f + index * 1.35f
            val inset: Dp = orbSize * (insetPercent / 100f)
            val opacity = (0.17f + index * 0.06f).coerceAtMost(0.85f)
            val phase = if (index % 2 == 0) turn else -turn
            val speedFactor = 1f + index * 0.06f
            Box(
                modifier =
                    Modifier
                        .size(orbSize - inset * 2)
                        .graphicsLayer { rotationZ = if (moving) phase * speedFactor else 0f }
                        .border(
                            width = 1.dp,
                            color = accent.copy(alpha = opacity),
                            shape =
                                RoundedCornerShape(
                                    topStart = 43.dp,
                                    topEnd = 57.dp,
                                    bottomEnd = 52.dp,
                                    bottomStart = 48.dp,
                                ),
                        ),
            )
        }
        Box(
            modifier =
                Modifier
                    .size(105.dp)
                    .clip(CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            avatar(105.dp)
        }
    }
}
