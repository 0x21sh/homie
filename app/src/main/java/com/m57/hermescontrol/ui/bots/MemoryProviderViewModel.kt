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
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

data class MemoryProviderUiState(
    val loading: Boolean = true,
    val loadFailed: Boolean = false,
    /** Saved `memory.provider`; null when unset, empty string = built-in memory. */
    val provider: String? = null,
    val options: List<String> = emptyList(),
    val busy: Boolean = false,
    @param:StringRes val message: Int? = null,
    val picker: Boolean = false,
) {
    val isBuiltin: Boolean get() = provider.isNullOrEmpty()
}

/** Fork (homie): per-profile memory provider selection, stored in the profile config. */
class MemoryProviderViewModel(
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
) : ViewModel() {
    private val _uiState = MutableStateFlow(MemoryProviderUiState())
    val uiState: StateFlow<MemoryProviderUiState> = _uiState.asStateFlow()
    private var scope: DataScope? = null
    private var job: Job? = null
    private var savedConfig: Map<String, JsonElement> = emptyMap()

    fun load() {
        val requested = currentScope() ?: return
        if (requested != scope) {
            job?.cancel()
            scope = requested
            _uiState.value = MemoryProviderUiState()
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
                val options = schemaSelectOptions(schemaData, MEMORY_PROVIDER_KEY)
                if (configData == null || options == null) {
                    _uiState.update { it.copy(loading = false, loadFailed = true) }
                    return@launch
                }
                savedConfig = configData
                _uiState.update {
                    it
                        .copy(
                            loading = false,
                            loadFailed = false,
                            options = options,
                        ).withSavedProvider()
                }
            }
    }

    fun openPicker() {
        val state = _uiState.value
        if (state.loading || state.loadFailed || state.busy || state.options.isEmpty()) return
        _uiState.update { it.copy(picker = true) }
    }

    fun closePicker() = _uiState.update { it.copy(picker = false) }

    fun clearMessage() = _uiState.update { it.copy(message = null) }

    /** Writes the picked value into the profile's config; a failed write keeps the old value. */
    fun choose(value: String) {
        val requested = scope ?: return
        closePicker()
        val state = _uiState.value
        if (state.busy || state.loading || state.loadFailed || currentScope() != requested) return
        if (value == (state.provider ?: "") || value !in state.options) return
        _uiState.update { it.copy(busy = true) }
        viewModelScope.launch {
            val written =
                withContext(ioDispatcher) {
                    writeConfig(
                        ConfigUpdateRequest(
                            config = emptyMap<String, JsonElement>().withSpeechSetting(MEMORY_PROVIDER_PATH, value),
                            profile = requested.activeProfileId,
                        ),
                    )
                }
            if (currentScope() != requested) return@launch
            if (written is NetworkResult.Success) {
                savedConfig = savedConfig.withSpeechSetting(MEMORY_PROVIDER_PATH, value)
                _uiState.update { it.copy(busy = false).withSavedProvider() }
            } else {
                _uiState.update { it.copy(busy = false, message = R.string.homie_memory_save_failed) }
            }
        }
    }

    private fun MemoryProviderUiState.withSavedProvider(): MemoryProviderUiState {
        val memory = savedConfig["memory"] as? JsonObject
        val provider = ((memory?.get("provider") as? JsonPrimitive)?.takeIf { it.isString })?.content
        return copy(provider = provider)
    }

    private companion object {
        const val MEMORY_PROVIDER_KEY = "memory.provider"
        val MEMORY_PROVIDER_PATH = listOf("memory", "provider")
    }
}
