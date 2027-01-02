package com.m57.hermescontrol.ui.bots

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.model.ConfigUpdateRequest
import com.m57.hermescontrol.data.remote.ApiClient
import com.m57.hermescontrol.data.remote.NetworkResult
import com.m57.hermescontrol.data.remote.safeApiCall
import com.m57.hermescontrol.data.remote.safeApiRead
import com.m57.hermescontrol.data.repository.VoiceLiveStatusInvalidation
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement

data class SpeechProvidersUiState(
    val loading: Boolean = true,
    val loadFailed: Boolean = false,
    val providers: SpeechProviders = SpeechProviders(),
    val ttsOptions: List<String> = emptyList(),
    val sttOptions: List<String> = emptyList(),
    val voiceOptions: List<String> = emptyList(),
    val busy: Boolean = false,
    @param:StringRes val message: Int? = null,
    val picker: SpeechProviderSetting? = null,
)

/** Fork (homie): per-profile TTS, STT and voice-live provider selection, stored in the profile config. */
class SpeechProvidersViewModel(
    private val currentScope: () -> DataScope? = { AuthManager.currentDataScope() },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val readConfig: suspend (String) -> NetworkResult<Map<String, JsonElement>> = { profile ->
        safeApiRead { ApiClient.hermesApi.getSavedConfig(profile) }
    },
    private val readSchema: suspend (String) -> NetworkResult<Map<String, JsonElement>> = { profile ->
        safeApiRead { ApiClient.hermesApi.getConfigSchema(profile) }
    },
    private val writeConfig: suspend (ConfigUpdateRequest) -> NetworkResult<Unit> = { body ->
        safeApiCall { ApiClient.hermesApi.updateConfig(body) }
    },
    private val onVoiceLiveConfigChanged: () -> Unit = {
        VoiceLiveStatusInvalidation.notifyChanged()
    },
) : ViewModel() {
    private val _uiState = MutableStateFlow(SpeechProvidersUiState())
    val uiState: StateFlow<SpeechProvidersUiState> = _uiState.asStateFlow()
    private var scope: DataScope? = null
    private var job: Job? = null

    fun load() {
        val requested = currentScope() ?: return
        if (requested != scope) {
            job?.cancel()
            scope = requested
            _uiState.value = SpeechProvidersUiState()
        }
        job?.cancel()
        _uiState.update { it.copy(loading = true, loadFailed = false) }
        job =
            viewModelScope.launch {
                val config = withContext(ioDispatcher) { readConfig(requested.activeProfileId) }
                val schema = withContext(ioDispatcher) { readSchema(requested.activeProfileId) }
                if (currentScope() != requested) return@launch
                val configData = (config as? NetworkResult.Success)?.data
                val schemaData = (schema as? NetworkResult.Success)?.data
                val ttsOptions =
                    schemaSelectOptions(schemaData, SpeechProviderSetting.TTS.schemaKey)
                val sttOptions = schemaSelectOptions(schemaData, SpeechProviderSetting.STT.schemaKey)
                if (configData == null || ttsOptions == null || sttOptions == null) {
                    _uiState.update { it.copy(loading = false, loadFailed = true) }
                    return@launch
                }
                val voiceOptions =
                    schemaSelectOptions(schemaData, SpeechProviderSetting.VOICE_LIVE.schemaKey)
                        ?: appVoiceLiveOptions()
                _uiState.update {
                    it.copy(
                        loading = false,
                        loadFailed = false,
                        providers = parseSpeechProviders(configData),
                        ttsOptions = ttsOptions,
                        sttOptions = sttOptions,
                        voiceOptions = voiceOptions,
                    )
                }
            }
    }

    fun openPicker(setting: SpeechProviderSetting) {
        val state = _uiState.value
        if (state.loading || state.loadFailed || state.busy) return
        _uiState.update { it.copy(picker = setting) }
    }

    fun closePicker() = _uiState.update { it.copy(picker = null) }

    fun clearMessage() = _uiState.update { it.copy(message = null) }

    /** Writes the picked value into the profile's config; a failed write keeps the old value. */
    fun choose(value: String) {
        val setting = _uiState.value.picker ?: return
        val requested = scope ?: return
        closePicker()
        if (_uiState.value.busy) return
        val before = _uiState.value.providers
        val current =
            when (setting) {
                SpeechProviderSetting.TTS -> before.ttsProvider
                SpeechProviderSetting.STT -> before.sttProvider
                SpeechProviderSetting.VOICE_LIVE -> before.voiceLiveMode
            }
        if (value == current) return
        _uiState.update { it.copy(busy = true) }
        viewModelScope.launch {
            val written =
                withContext(ioDispatcher) {
                    writeConfig(
                        ConfigUpdateRequest(
                            config = setting.patch(value),
                            profile = requested.activeProfileId,
                        ),
                    )
                }
            if (currentScope() != requested) return@launch
            _uiState.update {
                if (written is NetworkResult.Success) {
                    val providers =
                        when (setting) {
                            SpeechProviderSetting.TTS -> before.copy(ttsProvider = value)
                            SpeechProviderSetting.STT -> before.copy(sttProvider = value)
                            SpeechProviderSetting.VOICE_LIVE -> before.copy(voiceLiveMode = value)
                        }
                    it.copy(busy = false, providers = providers)
                } else {
                    it.copy(busy = false, message = R.string.homie_speech_save_failed)
                }
            }
            if (written is NetworkResult.Success && setting == SpeechProviderSetting.VOICE_LIVE) {
                onVoiceLiveConfigChanged()
            }
        }
    }
}
