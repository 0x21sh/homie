package com.m57.hermescontrol.ui.model

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.model.ConfigUpdateRequest
import com.m57.hermescontrol.data.model.ModelCapabilities
import com.m57.hermescontrol.data.model.ModelRoute
import com.m57.hermescontrol.data.model.profileReasoningChoicesFor
import com.m57.hermescontrol.data.model.resolveProfileReasoning
import com.m57.hermescontrol.data.remote.ApiClient
import com.m57.hermescontrol.data.remote.NetworkResult
import com.m57.hermescontrol.data.remote.safeApiCall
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

/** Fork (homie): which slot the model picker fills; [replacing] null appends. */
data class BackupPick(
    val replacing: BackupModel? = null,
)

data class BackupModelsUiState(
    /** Null until the bot's config was read; editing is only possible afterwards. */
    val models: List<BackupModel>? = null,
    val loadFailed: Boolean = false,
    val busy: Boolean = false,
    val pick: BackupPick? = null,
    @param:StringRes val message: Int? = null,
    /** Model named by [message], if it has a placeholder. */
    val messageArg: String = "",
)

class BackupModelsViewModel(
    private val currentScope: () -> DataScope? = { AuthManager.currentDataScope() },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val readConfig: suspend (String) -> NetworkResult<Map<String, JsonElement>> = { profile ->
        safeApiCall { ApiClient.hermesApi.getSavedConfig(profile) }
    },
    private val writeConfig: suspend (ConfigUpdateRequest) -> NetworkResult<Unit> = { body ->
        safeApiCall { ApiClient.hermesApi.updateConfig(body) }
    },
    private val saveReasoning: (DataScope, ModelRoute, String?) -> Unit = { owner, route, effort ->
        AuthManager.saveProfileModelReasoning(owner, route, effort)
    },
) : ViewModel() {
    private val _uiState = MutableStateFlow(BackupModelsUiState())
    val uiState: StateFlow<BackupModelsUiState> = _uiState.asStateFlow()
    private var scope: DataScope? = null
    private var job: Job? = null

    fun load() {
        val requested = currentScope()
        if (requested != scope) {
            job?.cancel()
            scope = requested
            _uiState.value = BackupModelsUiState()
        } else if (_uiState.value.busy) {
            return
        }
        if (requested == null) return
        job?.cancel()
        _uiState.update { it.copy(loadFailed = false) }
        job =
            viewModelScope.launch {
                val result = withContext(ioDispatcher) { readConfig(requested.activeProfileId) }
                if (currentScope() != requested) return@launch
                _uiState.update {
                    when (result) {
                        is NetworkResult.Success -> it.copy(models = parseBackupModels(result.data))
                        is NetworkResult.Failure -> it.copy(loadFailed = true)
                    }
                }
            }
    }

    fun openPicker(replacing: BackupModel? = null) = _uiState.update { it.copy(pick = BackupPick(replacing)) }

    fun closePicker() = _uiState.update { it.copy(pick = null) }

    fun clearMessage() = _uiState.update { it.copy(message = null) }

    /** The picker's choice for the open slot; rejected choices leave the list untouched. */
    fun choose(
        provider: String,
        model: String,
        mainProvider: String,
        mainModel: String,
        reasoning: String? = null,
        capabilities: ModelCapabilities? = null,
    ) {
        val pick = _uiState.value.pick ?: return
        closePicker()
        val replacing = pick.replacing
        // Fork (homie): the chosen level lives locally on the route, not in `fallback_providers`.
        val effort =
            reasoning?.let { resolveProfileReasoning(it, profileReasoningChoicesFor(capabilities)).effort }
        // Picking what is already there is not a change and keeps its extra fields.
        if (replacing?.sameRoute(provider, model) == true) {
            if (effort != null) storeReasoning(provider, model, effort)
            return
        }
        save(
            change = { chain ->
                val rejection = backupRejection(chain, provider, model, mainProvider, mainModel, replacing)
                if (rejection != null) {
                    _uiState.update { it.copy(message = rejection.message()) }
                    null
                } else {
                    val entry = BackupModel(provider.trim(), model.trim())
                    if (replacing == null) {
                        chain + entry
                    } else {
                        chain.map { if (it.sameEntry(replacing)) entry else it }
                    }
                }
            },
            onSaved = { if (effort != null) storeReasoning(provider, model, effort) },
        )
    }

    fun move(
        target: BackupModel,
        delta: Int,
    ) = save(change = { moveBackup(it, target, delta) })

    fun remove(
        target: BackupModel,
        mainProvider: String = "",
        mainModel: String = "",
    ) = save(
        change = { chain -> chain.filterNot { it.sameEntry(target) } },
        onSaved = {
            // A route that is still the main model keeps its level.
            if (!target.sameRoute(mainProvider, mainModel)) storeReasoning(target.provider, target.model, null)
        },
    )

    /** Remembers [effort] for the profile and route; null clears it. */
    private fun storeReasoning(
        provider: String,
        model: String,
        effort: String?,
    ) {
        val requested = scope ?: return
        if (currentScope() != requested) return
        saveReasoning(requested, ModelRoute(model.trim(), provider.trim()), effort)
    }

    /** The main model changed to [provider]/[model]: it must not stay its own backup. */
    fun dropMain(
        provider: String,
        model: String,
    ) = save(change = { chain ->
        // An entry with its own endpoint is a different route and stays.
        val kept = chain.filterNot { it.sameRoute(provider, model) && it.raw["base_url"] == null }
        if (kept.size != chain.size) {
            _uiState.update { it.copy(message = R.string.model_backup_dropped_main, messageArg = model) }
        }
        kept
    })

    /**
     * Applies [change] to a fresh read of the chain and writes the result, so an edit made elsewhere
     * meanwhile is not overwritten with the list on screen.
     */
    private fun save(
        change: (List<BackupModel>) -> List<BackupModel>?,
        onSaved: () -> Unit = {},
    ) {
        val requested = scope ?: return
        if (_uiState.value.busy || currentScope() != requested) return
        job?.cancel()
        _uiState.update { it.copy(busy = true) }
        job =
            viewModelScope.launch {
                val read = withContext(ioDispatcher) { readConfig(requested.activeProfileId) }
                if (currentScope() != requested) return@launch
                if (read !is NetworkResult.Success) {
                    finishSave(null, R.string.model_backup_save_failed)
                    return@launch
                }
                val before = parseBackupModels(read.data)
                val after = change(before)
                if (after == null || after == before) {
                    finishSave(before, null)
                    return@launch
                }
                val written =
                    withContext(ioDispatcher) {
                        writeConfig(
                            ConfigUpdateRequest(
                                config = backupConfigPatch(read.data, after),
                                profile = requested.activeProfileId,
                            ),
                        )
                    }
                if (currentScope() != requested) return@launch
                if (written is NetworkResult.Success) {
                    onSaved()
                    finishSave(after, null)
                } else {
                    finishSave(before, R.string.model_backup_save_failed)
                }
            }
    }

    private fun finishSave(
        models: List<BackupModel>?,
        @StringRes message: Int?,
    ) = _uiState.update {
        it.copy(models = models ?: it.models, busy = false, message = message ?: it.message)
    }

    private fun BackupRejection.message(): Int =
        when (this) {
            BackupRejection.INCOMPLETE -> R.string.model_backup_incomplete
            BackupRejection.DUPLICATE -> R.string.model_backup_duplicate
            BackupRejection.SAME_AS_MAIN -> R.string.model_backup_same_as_main
        }
}
