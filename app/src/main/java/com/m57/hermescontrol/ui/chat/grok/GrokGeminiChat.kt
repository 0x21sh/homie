package com.m57.hermescontrol.ui.chat.grok

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.ui.chat.components.VoiceWaveform
import com.m57.hermescontrol.ui.common.HermesIconButton
import com.m57.hermescontrol.ui.common.HermesTooltip
import com.m57.hermescontrol.voice.live.LiveSpeaker
import com.m57.hermescontrol.voice.live.VoiceLivePhase
import com.m57.hermescontrol.voice.live.VoiceLiveTranscriptLine
import com.m57.hermescontrol.voice.live.VoiceLiveUiState
import com.m57.hermescontrol.voice.live.VoiceLiveVoices
import com.m57.hermescontrol.voice.live.transcriptLines
import com.m57.hermescontrol.ui.common.HapticFilledIconButton as FilledIconButton

/**
 * Fork (homie): the Grok × Gemini chat chrome — the centred bot/model header pill, the composer
 * island frame and the floating live-voice dock (transcript card, voice choice, glow).
 *
 * Every value arrives through a small state holder and every action through a callback, so a
 * second layout (Orbit) can replace the chrome without touching [com.m57.hermescontrol.ui.chat.ChatScreen]'s
 * data flow or its view model wiring.
 */

internal val GrokComposerIslandShape = RoundedCornerShape(26.dp)

/**
 * Floating composer island: surface-1 fill, strong contour, 26dp radius and a restrained shadow,
 * so the input reads as one floating pill above the transcript.
 */
@Composable
internal fun GrokComposerIsland(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = GrokComposerIslandShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.34f)),
        shadowElevation = 2.dp,
    ) {
        content()
    }
}

/**
 * Centred header pill content: avatar, bot name (opens the bot) and the model chevron chip
 * (opens the model picker for this chat). [name] is a slot, because the caller owns the title
 * widget with its own click/long-click and test tag.
 */
@Composable
internal fun GrokChatHeaderPill(
    modelLabel: String,
    onModelTap: () -> Unit,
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
        if (modelLabel.isNotBlank()) {
            GrokHeaderModelChip(modelLabel = modelLabel, onClick = onModelTap)
        }
    }
}

@Composable
private fun GrokHeaderModelChip(
    modelLabel: String,
    onClick: () -> Unit,
) {
    val description = stringResource(R.string.chat_header_model_pill_desc, modelLabel)
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier =
            Modifier
                .minimumInteractiveComponentSize()
                .widthIn(max = 118.dp)
                .testTag("chat_header_model_pill")
                .semantics { contentDescription = description },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = modelLabel,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Icon(
                imageVector = Icons.Filled.KeyboardArrowDown,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

/** Speaker prefixes of the copyable live dialog. */
internal fun formatLiveTranscript(
    lines: List<VoiceLiveTranscriptLine>,
    youLabel: String,
    assistantLabel: String,
): String =
    lines.joinToString("\n") { line ->
        val prefix = if (line.speaker == LiveSpeaker.ASSISTANT) assistantLabel else youLabel
        "$prefix: ${line.text}"
    }

/** The next voice the running engine supports, or null when it offers no choice. */
internal fun nextLiveVoice(
    current: String,
    voices: List<String>,
): String? {
    if (voices.size < 2) return null
    val index = voices.indexOf(current)
    return voices[(index + 1) % voices.size]
}

/**
 * Floating live-call dock of the chat: the running, copyable plain-text dialog above a compact
 * pill with waveform, voice choice, mute and hang-up, backed by a subtle neural glow. Tapping the
 * waveform area opens the full call sheet.
 */
@Composable
internal fun GrokLiveVoiceDock(
    state: VoiceLiveUiState,
    onExpand: () -> Unit,
    onToggleMute: () -> Unit,
    onHangUp: () -> Unit,
    onSelectVoice: (String) -> Unit,
    onCopyTranscript: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lines = state.transcriptLines()
    val youLabel = stringResource(R.string.chat_live_speaker_you)
    val assistantLabel = stringResource(R.string.chat_live_speaker_assistant)
    val voices = VoiceLiveVoices.forEngine(state.engine)
    Column(
        modifier = modifier.fillMaxWidth().testTag("grok_live_voice_dock"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (lines.isNotEmpty()) {
            GrokLiveTranscriptCard(
                lines = lines,
                onCopy = { onCopyTranscript(formatLiveTranscript(lines, youLabel, assistantLabel)) },
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            Spacer(Modifier.height(8.dp))
        }
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            // Neural glow: a quiet accent aura strictly behind the active call pill.
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(96.dp)
                        .background(
                            Brush.radialGradient(
                                colors =
                                    listOf(
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                                        Color.Transparent,
                                    ),
                            ),
                        ),
            )
            GrokLiveVoicePill(
                state = state,
                voices = voices,
                onExpand = onExpand,
                onToggleMute = onToggleMute,
                onHangUp = onHangUp,
                onSelectVoice = onSelectVoice,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        }
    }
}

@Composable
private fun GrokLiveTranscriptCard(
    lines: List<VoiceLiveTranscriptLine>,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth().testTag("grok_live_transcript_card"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 6.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                lines.takeLast(MAX_TRANSCRIPT_PEEK_LINES).forEach { line ->
                    val isAssistant = line.speaker == LiveSpeaker.ASSISTANT
                    Text(
                        text = line.text,
                        style =
                            if (isAssistant) {
                                MaterialTheme.typography.bodyLarge
                            } else {
                                MaterialTheme.typography.bodyMedium
                            },
                        color =
                            if (isAssistant) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier =
                            Modifier.testTag(
                                if (isAssistant) "grok_live_line_assistant" else "grok_live_line_user",
                            ),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                val copyLabel = stringResource(R.string.chat_live_copy_transcript)
                Box(
                    modifier =
                        Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(role = Role.Button, onClick = onCopy)
                            .semantics { contentDescription = copyLabel }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("grok_live_copy_transcript"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = copyLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun GrokLiveVoicePill(
    state: VoiceLiveUiState,
    voices: List<String>,
    onExpand: () -> Unit,
    onToggleMute: () -> Unit,
    onHangUp: () -> Unit,
    onSelectVoice: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val level =
        when {
            state.phase == VoiceLivePhase.SPEAKING -> state.assistantLevel
            state.isMuted -> 0f
            else -> state.micLevel
        }
    val statusLabel =
        stringResource(if (state.isMuted) R.string.chat_live_muted else R.string.chat_live_listening)
    val callLabel = stringResource(R.string.voice_live_pill_label, statusLabel)
    Surface(
        modifier = modifier.testTag("voice_live_floating_pill"),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)),
        shadowElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier =
                    Modifier
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onExpand)
                        .semantics { contentDescription = callLabel }
                        .padding(vertical = 8.dp, horizontal = 4.dp)
                        .testTag("voice_live_pill_expand"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VoiceWaveform(
                    level = level,
                    active = state.phase != VoiceLivePhase.CONNECTING,
                    modifier = Modifier.size(width = 56.dp, height = 20.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            nextLiveVoice(state.voice, voices)?.let { next ->
                Spacer(Modifier.width(4.dp))
                val voiceLabel = VoiceLiveVoices.label(state.voice)
                val networkDesc = stringResource(R.string.chat_live_voice_switch, voiceLabel)
                Surface(
                    onClick = { onSelectVoice(next) },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier =
                        Modifier
                            .widthIn(max = 96.dp)
                            .testTag("grok_live_voice_choice")
                            .semantics { contentDescription = networkDesc },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = voiceLabel,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
            HermesIconButton(
                imageVector = if (state.isMuted) Icons.Default.MicOff else Icons.Default.Mic,
                label = stringResource(if (state.isMuted) R.string.voice_live_unmute else R.string.voice_live_mute),
                onClick = onToggleMute,
                tint =
                    if (state.isMuted) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                modifier = Modifier.size(48.dp).testTag("voice_live_pill_mute"),
            )
            val hangUpDesc = stringResource(R.string.voice_live_hang_up)
            HermesTooltip(hangUpDesc) {
                FilledIconButton(
                    onClick = onHangUp,
                    colors =
                        IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                        ),
                    modifier = Modifier.size(48.dp).testTag("voice_live_pill_hangup"),
                ) {
                    Icon(
                        imageVector = Icons.Default.CallEnd,
                        contentDescription = hangUpDesc,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

private const val MAX_TRANSCRIPT_PEEK_LINES = 3
