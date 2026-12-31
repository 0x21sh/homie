package com.m57.hermescontrol.ui.chat.components

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.model.VoiceLiveMode
import com.m57.hermescontrol.data.model.VoiceLiveStatusResponse
import com.m57.hermescontrol.theme.HermesControlTheme
import com.m57.hermescontrol.ui.common.HermesTooltip
import com.m57.hermescontrol.voice.audio.CallAudioRoute
import com.m57.hermescontrol.voice.live.LiveSpeaker
import com.m57.hermescontrol.voice.live.VoiceLivePhase
import com.m57.hermescontrol.voice.live.VoiceLiveTranscriptLine
import com.m57.hermescontrol.voice.live.VoiceLiveUiState
import com.m57.hermescontrol.voice.live.transcriptLines
import com.m57.hermescontrol.ui.common.HapticFilledIconButton as FilledIconButton
import com.m57.hermescontrol.ui.common.HapticFilledTonalIconButton as FilledTonalIconButton

/** Pure visibility rule for the dedicated composer Live Call trigger button. */
fun shouldShowLiveCallButton(
    isConnected: Boolean,
    status: VoiceLiveStatusResponse?,
    isRecordingVoice: Boolean,
    isTranscribingVoiceNote: Boolean,
): Boolean {
    if (!isConnected || isRecordingVoice || isTranscribingVoiceNote) return false
    val normalized = status?.normalized() ?: return false
    return normalized.activeLiveEngine != null
}

/** Format elapsed seconds as `MM:SS` (or `H:MM:SS` over an hour). */
fun formatElapsedCallTime(elapsedSeconds: Long): String {
    val safe = maxOf(0L, elapsedSeconds)
    val hours = safe / 3_600L
    val minutes = (safe % 3_600L) / 60L
    val seconds = safe % 60L
    return if (hours > 0L) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}

/** Cycle to the next available [CallAudioRoute]. */
fun nextAudioRoute(
    current: CallAudioRoute,
    available: Set<CallAudioRoute>,
): CallAudioRoute {
    val order = listOf(CallAudioRoute.EARPIECE, CallAudioRoute.SPEAKER, CallAudioRoute.BLUETOOTH)
    val candidates = order.filter { it in available }
    if (candidates.isEmpty()) return current
    val idx = candidates.indexOf(current)
    return candidates[(idx + 1) % candidates.size]
}

/**
 * Full-screen reactive Live Voice call overlay with engine badge, elapsed timer, collapse-to-chat
 * control, "Sprachausgabe" sheet trigger, central [VoiceLiveOrb], Hermes tool status chip, and
 * bottom call dock. With [VoiceLiveUiState.showTranscript] on, the latest lines the session
 * delivers run under the avatar; the transcript is filed into the bot chat when the call ends.
 */
@Composable
fun VoiceLiveSheet(
    state: VoiceLiveUiState,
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
    val phaseLabel =
        when (state.phase) {
            VoiceLivePhase.CONNECTING -> stringResource(R.string.voice_live_phase_connecting)
            VoiceLivePhase.LISTENING -> stringResource(R.string.voice_live_phase_listening)
            VoiceLivePhase.THINKING -> stringResource(R.string.voice_live_phase_thinking)
            VoiceLivePhase.SPEAKING -> stringResource(R.string.voice_live_phase_speaking)
            VoiceLivePhase.ERROR -> state.errorMessage ?: stringResource(R.string.voice_live_phase_error)
            VoiceLivePhase.IDLE -> ""
        }

    Surface(
        modifier = modifier.fillMaxSize().testTag("voice_live_sheet"),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top bar: engine badge + elapsed timer + collapse button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = state.engineDisplayName,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (state.elapsedSeconds > 0L) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = formatElapsedCallTime(state.elapsedSeconds),
                                style = MaterialTheme.typography.labelMedium,
                                color = voiceIndicatorColor(),
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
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
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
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
                            Icon(
                                imageVector = Icons.Outlined.LightMode,
                                contentDescription = null,
                            )
                        }
                    }

                    Spacer(Modifier.width(8.dp))

                    val audioSettingsDesc = stringResource(R.string.voice_live_audio_settings)
                    HermesTooltip(audioSettingsDesc) {
                        FilledTonalIconButton(
                            onClick = { showAudioSheet = true },
                            modifier = Modifier.testTag("voice_live_audio_settings_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.RecordVoiceOver,
                                contentDescription = audioSettingsDesc,
                            )
                        }
                    }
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
                }
            }

            Spacer(Modifier.height(16.dp))

            // Central reactive orb
            Box(
                modifier = Modifier.padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                VoiceLiveOrb(
                    phase = state.phase,
                    micLevel = state.micLevel,
                    assistantLevel = state.assistantLevel,
                )
            }

            Text(
                text = phaseLabel,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium,
            )

            state.activeToolStatus?.let { toolText ->
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                ) {
                    Text(
                        text = toolText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
            }

            // The snackbar is hidden behind this sheet, so a non-fatal notice shows here too.
            state.errorMessage?.takeIf { state.phase != VoiceLivePhase.ERROR }?.let { notice ->
                Text(
                    text = notice,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp).testTag("voice_live_notice"),
                )
            }

            state.authFallbackNotice?.let { notice ->
                Spacer(Modifier.height(6.dp))
                Text(
                    text = notice,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.height(12.dp))

            val transcriptLines = state.transcriptLines()
            if (transcriptLines.isEmpty()) {
                Spacer(Modifier.weight(1f))
            } else {
                VoiceLiveTranscriptLines(
                    lines = transcriptLines,
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 8.dp),
                )
            }

            // Bottom call dock: Audio Route, Mute, Hang Up
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val routeIcon =
                    when (state.audioRoute) {
                        CallAudioRoute.SPEAKER -> Icons.AutoMirrored.Filled.VolumeUp
                        CallAudioRoute.BLUETOOTH -> Icons.Default.BluetoothAudio
                        CallAudioRoute.EARPIECE -> Icons.Default.PhoneInTalk
                    }
                val routeDesc = stringResource(R.string.voice_live_audio_route, state.audioRoute.badge)
                HermesTooltip(routeDesc) {
                    FilledTonalIconButton(
                        onClick = { onSelectAudioRoute(nextAudioRoute(state.audioRoute, state.availableRoutes)) },
                        modifier =
                            Modifier
                                .size(56.dp)
                                .semantics { contentDescription = routeDesc }
                                .testTag("voice_live_route_button"),
                    ) {
                        Icon(imageVector = routeIcon, contentDescription = null)
                    }
                }

                val muteDesc =
                    stringResource(if (state.isMuted) R.string.voice_live_unmute else R.string.voice_live_mute)
                HermesTooltip(muteDesc) {
                    FilledTonalIconButton(
                        onClick = onToggleMute,
                        colors =
                            if (state.isMuted) {
                                IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            } else {
                                IconButtonDefaults.filledTonalIconButtonColors()
                            },
                        modifier =
                            Modifier
                                .size(56.dp)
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
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError,
                            ),
                        modifier =
                            Modifier
                                .size(64.dp)
                                .semantics { contentDescription = hangUpDesc }
                                .testTag("voice_live_hangup_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.CallEnd,
                            contentDescription = null,
                            modifier = Modifier.size(28.dp),
                        )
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

/** Latest lines the live session delivered, scrolling under the avatar while the toggle is on. */
@Composable
private fun VoiceLiveTranscriptLines(
    lines: List<VoiceLiveTranscriptLine>,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(lines.size) {
        if (lines.isNotEmpty()) listState.animateScrollToItem(lines.lastIndex)
    }
    LazyColumn(
        modifier = modifier.testTag("voice_live_transcript"),
        state = listState,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.Bottom),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        items(lines) { line ->
            Text(
                text = line.text,
                style = MaterialTheme.typography.bodyMedium,
                color =
                    if (line.speaker == LiveSpeaker.ASSISTANT) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                fontStyle = if (line.isProvisional) FontStyle.Italic else FontStyle.Normal,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

private fun previewLiveState() =
    VoiceLiveUiState(
        phase = VoiceLivePhase.SPEAKING,
        engine = VoiceLiveMode.GEMINI_LIVE,
        model = "gemini-3.1-flash-live-preview",
        elapsedSeconds = 84L,
        micLevel = 0.25f,
        assistantLevel = 0.65f,
        activeToolStatus = "Running web_search…",
    )

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "LargeFont", showBackground = true, fontScale = 1.5f)
@Preview(name = "Narrow", showBackground = true, widthDp = 320, heightDp = 640)
@Preview(name = "RTL", showBackground = true, locale = "ar")
@Composable
fun VoiceLiveSheetPreview() {
    HermesControlTheme {
        VoiceLiveSheet(
            state = previewLiveState(),
            onCollapse = {},
            onToggleMute = {},
            onSelectAudioRoute = {},
            onToggleKeepScreenOn = {},
            onHangUp = {},
        )
    }
}
