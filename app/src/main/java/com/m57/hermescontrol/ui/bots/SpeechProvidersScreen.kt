package com.m57.hermescontrol.ui.bots

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.m57.hermescontrol.R
import com.m57.hermescontrol.applock.AlertDialog
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.ui.common.ErrorState
import com.m57.hermescontrol.ui.common.GroupedCard
import com.m57.hermescontrol.ui.common.GroupedRow
import com.m57.hermescontrol.ui.common.HermesScaffold
import com.m57.hermescontrol.ui.common.LoadingState
import com.m57.hermescontrol.ui.common.NavIcon
import com.m57.hermescontrol.ui.common.ToastEffect
import com.m57.hermescontrol.ui.settings.components.SettingsPageColumn
import com.m57.hermescontrol.ui.common.ExpressiveTextButton as TextButton
import com.m57.hermescontrol.ui.common.HapticRadioButton as RadioButton

/** Fork (homie): TTS, STT and voice-live providers of the active profile, read from its config. */
@Composable
internal fun SpeechProvidersScreen(
    onBack: () -> Unit,
    viewModel: SpeechProvidersViewModel = viewModel { SpeechProvidersViewModel() },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val dataScope by AuthManager.dataScopeFlow.collectAsStateWithLifecycle()
    LaunchedEffect(dataScope?.activeProfileId) { viewModel.load() }
    ToastEffect(
        toastMessage = state.message?.let { stringResource(it) },
        onClearToast = viewModel::clearMessage,
    )
    HermesScaffold(
        title = { Text(stringResource(R.string.homie_speech_providers_title)) },
        navigationIcon = NavIcon.Back(onBack),
        isRefreshing = state.loading && !state.loadFailed,
        onRefresh = { viewModel.load() },
    ) {
        when {
            state.loadFailed -> {
                ErrorState(
                    message = stringResource(R.string.homie_speech_providers_load_failed),
                    onRetry = viewModel::load,
                )
            }

            state.loading -> {
                LoadingState()
            }

            else -> {
                val defaultLabel = stringResource(R.string.homie_speech_provider_default)
                SettingsPageColumn {
                    GroupedCard(
                        rows =
                            buildList {
                                add {
                                    SpeechProviderRow(
                                        title = stringResource(R.string.homie_tts_provider_title),
                                        icon = Icons.Outlined.GraphicEq,
                                        value = state.providers.ttsProvider ?: defaultLabel,
                                        enabled = !state.busy,
                                        setting = SpeechProviderSetting.TTS,
                                        onClick = viewModel::openPicker,
                                    )
                                }
                                add {
                                    SpeechProviderRow(
                                        title = stringResource(R.string.homie_stt_provider_title),
                                        icon = Icons.Outlined.Mic,
                                        value = state.providers.sttProvider ?: defaultLabel,
                                        enabled = !state.busy,
                                        setting = SpeechProviderSetting.STT,
                                        onClick = viewModel::openPicker,
                                    )
                                }
                                if (state.sttModelOptions.isNotEmpty()) {
                                    add {
                                        SpeechProviderRow(
                                            title = stringResource(R.string.homie_stt_model_title),
                                            icon = Icons.Outlined.GraphicEq,
                                            value = state.providers.sttModel ?: defaultLabel,
                                            enabled = !state.busy,
                                            setting = SpeechProviderSetting.STT_MODEL,
                                            onClick = viewModel::openPicker,
                                        )
                                    }
                                }
                                if (state.sttGeminiModeOptions.isNotEmpty()) {
                                    add {
                                        SpeechProviderRow(
                                            title = stringResource(R.string.homie_stt_gemini_mode_title),
                                            icon = Icons.Outlined.Mic,
                                            value = state.providers.sttGeminiMode ?: defaultLabel,
                                            enabled = !state.busy,
                                            setting = SpeechProviderSetting.STT_GEMINI_MODE,
                                            onClick = viewModel::openPicker,
                                        )
                                    }
                                }
                                add {
                                    SpeechProviderRow(
                                        title = stringResource(R.string.homie_voice_live_provider_title),
                                        icon = Icons.Outlined.RecordVoiceOver,
                                        value = state.providers.voiceLiveMode ?: defaultLabel,
                                        enabled = !state.busy,
                                        setting = SpeechProviderSetting.VOICE_LIVE,
                                        onClick = viewModel::openPicker,
                                    )
                                }
                            },
                    )
                }
            }
        }
    }

    state.picker?.let { setting ->
        SpeechProviderPickerDialog(
            setting = setting,
            options = state.options(setting),
            selected = state.providers.selected(setting),
            onSelect = viewModel::choose,
            onDismiss = viewModel::closePicker,
        )
    }
}

@Composable
private fun SpeechProviderRow(
    title: String,
    icon: ImageVector,
    value: String,
    enabled: Boolean,
    setting: SpeechProviderSetting,
    onClick: (SpeechProviderSetting) -> Unit,
) {
    GroupedRow(
        title = title,
        icon = icon,
        value = value,
        enabled = enabled,
        onClick = { onClick(setting) },
        modifier =
            Modifier.testTag(
                when (setting) {
                    SpeechProviderSetting.TTS -> "speech_tts_provider"
                    SpeechProviderSetting.STT -> "speech_stt_provider"
                    SpeechProviderSetting.STT_MODEL -> "speech_stt_model"
                    SpeechProviderSetting.STT_GEMINI_MODE -> "speech_stt_gemini_mode"
                    SpeechProviderSetting.VOICE_LIVE -> "speech_voice_live_provider"
                },
            ),
    )
}

@Composable
private fun SpeechProviderPickerDialog(
    setting: SpeechProviderSetting,
    options: List<String>,
    selected: String?,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val title =
        stringResource(
            when (setting) {
                SpeechProviderSetting.TTS -> R.string.homie_tts_provider_choose
                SpeechProviderSetting.STT -> R.string.homie_stt_provider_choose
                SpeechProviderSetting.STT_MODEL -> R.string.homie_stt_model_choose
                SpeechProviderSetting.STT_GEMINI_MODE -> R.string.homie_stt_gemini_mode_choose
                SpeechProviderSetting.VOICE_LIVE -> R.string.homie_voice_live_provider_choose
            },
        )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .selectableGroup(),
            ) {
                for (option in options) {
                    val isSelected = option == selected
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        trailingContent = { RadioButton(selected = isSelected, onClick = null) },
                        modifier =
                            Modifier.selectable(
                                selected = isSelected,
                                role = Role.RadioButton,
                                onClick = { onSelect(option) },
                            ),
                    ) {
                        Text(
                            text = option,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        },
    )
}
