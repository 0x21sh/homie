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
    val sttModelOptions: List<String> = emptyList(),
    val sttGeminiModeOptions: List<String> = emptyList(),
    val voiceOptions: List<String> = emptyList(),
    val busy: Boolean = false,
    @param:StringRes val message: Int? = null,
    val picker: SpeechProviderSetting? = null,
) {
    internal fun options(setting: SpeechProviderSetting): List<String> =
        when (setting) {
            SpeechProviderSetting.TTS -> ttsOptions
            SpeechProviderSetting.STT -> sttOptions
            SpeechProviderSetting.STT_MODEL -> sttModelOptions
            SpeechProviderSetting.STT_GEMINI_MODE -> sttGeminiModeOptions
            SpeechProviderSetting.VOICE_LIVE -> voiceOptions
        }
}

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
    private var savedConfig: Map<String, JsonElement> = emptyMap()
    private var schema: Map<String, JsonElement>? = null

    fun load() {
        val requested = currentScope() ?: return
        if (requested != scope) {
            job?.cancel()
            scope = requested
            _uiState.value = SpeechProvidersUiState()
        }
        if (_uiState.value.busy) return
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
                savedConfig = configData
                this@SpeechProvidersViewModel.schema = schemaData
                _uiState.update {
                    it
                        .copy(
                            loading = false,
                            loadFailed = false,
                            ttsOptions = ttsOptions,
                            sttOptions = sttOptions,
                            voiceOptions = voiceOptions,
                        ).withSavedProviders()
                }
            }
    }

    fun openPicker(setting: SpeechProviderSetting) {
        val state = _uiState.value
        if (state.loading || state.loadFailed || state.busy || state.options(setting).isEmpty()) return
        _uiState.update { it.copy(picker = setting) }
    }

    fun closePicker() = _uiState.update { it.copy(picker = null) }

    fun clearMessage() = _uiState.update { it.copy(message = null) }

    /** Writes the picked value into the profile's config; a failed write keeps the old value. */
    fun choose(value: String) {
        val setting = _uiState.value.picker ?: return
        val requested = scope ?: return
        closePicker()
        val state = _uiState.value
        if (state.busy || state.loading || state.loadFailed || currentScope() != requested) return
        if (value == state.providers.selected(setting) || value !in state.options(setting)) return
        val path = setting.configPath(state.providers.sttProvider) ?: return
        _uiState.update { it.copy(busy = true) }
        viewModelScope.launch {
            val written =
                withContext(ioDispatcher) {
                    writeConfig(
                        ConfigUpdateRequest(
                            config = emptyMap<String, JsonElement>().withSpeechSetting(path, value),
                            profile = requested.activeProfileId,
                        ),
                    )
                }
            if (currentScope() != requested) return@launch
            if (written is NetworkResult.Success) {
                savedConfig = savedConfig.withSpeechSetting(path, value)
                _uiState.update { it.copy(busy = false).withSavedProviders() }
                if (setting == SpeechProviderSetting.VOICE_LIVE) onVoiceLiveConfigChanged()
            } else {
                _uiState.update { it.copy(busy = false, message = R.string.homie_speech_save_failed) }
            }
        }
    }

    private fun SpeechProvidersUiState.withSavedProviders(): SpeechProvidersUiState {
        val providers = parseSpeechProviders(savedConfig)

        fun options(setting: SpeechProviderSetting): List<String> =
            setting
                .configPath(providers.sttProvider)
                ?.joinToString(".")
                ?.let { schemaSelectOptions(schema, it) }
                .orEmpty()

        return copy(
            providers = providers,
            sttModelOptions = options(SpeechProviderSetting.STT_MODEL),
            sttGeminiModeOptions = options(SpeechProviderSetting.STT_GEMINI_MODE),
        )
    }
}
