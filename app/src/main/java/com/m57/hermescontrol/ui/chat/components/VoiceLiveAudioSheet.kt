package com.m57.hermescontrol.ui.chat.components

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.applock.ModalBottomSheet
import com.m57.hermescontrol.data.model.VoiceLiveMode
import com.m57.hermescontrol.theme.HermesControlTheme
import com.m57.hermescontrol.ui.common.ExpressiveSwitch
import com.m57.hermescontrol.ui.common.TonalCard
import com.m57.hermescontrol.ui.common.TonalFilterChip
import com.m57.hermescontrol.ui.common.TonalSectionLabel
import com.m57.hermescontrol.voice.live.VoiceLivePhase
import com.m57.hermescontrol.voice.live.VoiceLiveUiState
import com.m57.hermescontrol.voice.live.VoiceLiveVoices

/**
 * In-call "Sprachausgabe" sheet: the provider voices the active live engine accepts (picked for
 * this call only) and the transcript toggle. The voice section is hidden with one quiet line when
 * the running engine takes no voice choice (`gpt-live`, `elevenlabs-live`).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VoiceLiveAudioSheet(
    state: VoiceLiveUiState,
    onSelectVoice: (String) -> Unit,
    onToggleTranscript: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState =
        rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        )
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        VoiceLiveAudioSheetContent(
            state = state,
            onSelectVoice = onSelectVoice,
            onToggleTranscript = onToggleTranscript,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VoiceLiveAudioSheetContent(
    state: VoiceLiveUiState,
    onSelectVoice: (String) -> Unit,
    onToggleTranscript: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val voices = VoiceLiveVoices.forEngine(state.engine)
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp)
                .testTag("voice_live_audio_sheet"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.padding(horizontal = 4.dp)) {
            Text(
                text = stringResource(R.string.voice_live_audio_settings),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.voice_live_audio_settings_for_call),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (voices.isEmpty()) {
            // One quiet line instead of a voice list: this engine's route takes no voice choice.
            Text(
                text = stringResource(R.string.voice_live_voice_unavailable),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                modifier = Modifier.padding(horizontal = 4.dp).testTag("voice_live_voice_unavailable"),
            )
        } else {
            Column {
                TonalSectionLabel(text = stringResource(R.string.voice_live_voice_section))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    voices.forEach { voice ->
                        TonalFilterChip(
                            label = VoiceLiveVoices.label(voice),
                            selected = voice == state.voice,
                            onClick = { if (voice != state.voice) onSelectVoice(voice) },
                            modifier = Modifier.testTag("voice_live_voice_$voice"),
                        )
                    }
                }
            }
        }

        TonalCard {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = state.showTranscript,
                            role = Role.Switch,
                            onValueChange = onToggleTranscript,
                        ).padding(horizontal = 16.dp, vertical = 12.dp)
                        .testTag("voice_live_transcript_row"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.voice_live_transcript),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.voice_live_transcript_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(12.dp))
                ExpressiveSwitch(
                    checked = state.showTranscript,
                    onCheckedChange = null,
                    modifier = Modifier.testTag("voice_live_transcript_switch"),
                )
            }
        }
    }
}

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun VoiceLiveAudioSheetPreview() {
    HermesControlTheme {
        VoiceLiveAudioSheetContent(
            state =
                VoiceLiveUiState(
                    phase = VoiceLivePhase.LISTENING,
                    engine = VoiceLiveMode.GEMINI_LIVE,
                    voice = "Kore",
                ),
            onSelectVoice = {},
            onToggleTranscript = {},
            modifier = Modifier.padding(top = 16.dp),
        )
    }
}

@Preview(name = "NoVoiceChoice", showBackground = true)
@Composable
private fun VoiceLiveAudioSheetNoVoicePreview() {
    HermesControlTheme {
        VoiceLiveAudioSheetContent(
            state =
                VoiceLiveUiState(
                    phase = VoiceLivePhase.LISTENING,
                    engine = VoiceLiveMode.GPT_LIVE,
                    voice = "alloy",
                ),
            onSelectVoice = {},
            onToggleTranscript = {},
            modifier = Modifier.padding(top = 16.dp),
        )
    }
}
