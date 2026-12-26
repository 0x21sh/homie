package com.m57.hermescontrol.ui.memory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.model.LearningGraphResponse
import com.m57.hermescontrol.data.model.LearningNodeRef
import com.m57.hermescontrol.data.remote.ApiClient
import com.m57.hermescontrol.data.remote.NetworkResult
import com.m57.hermescontrol.data.remote.safeApiCall
import com.m57.hermescontrol.data.remote.safeApiRead
import com.m57.hermescontrol.data.session.ProfileSwitchCoordinator
import com.m57.hermescontrol.ui.common.ToastHost
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One stored memory entry. [aboutUser] separates USER.md from MEMORY.md. */
data class MemoryEntry(
    val id: String,
    val text: String,
    val aboutUser: Boolean,
)

data class MemoryUiState(
    val isLoading: Boolean = false,
    /** Null until the first successful load. */
    val entries: List<MemoryEntry>? = null,
    val errorMessage: String? = null,
    val toastMessage: String? = null,
    val deletingId: String? = null,
)

/**
 * The entries of a bot's memory files, taken from the learning graph: its memory node ids are
 * `memory:<source>:<index>:<fingerprint>`, where the index points into the card list.
 */
internal fun memoryEntries(graph: LearningGraphResponse): List<MemoryEntry> =
    graph.nodes
        .filter { it.kind == "memory" }
        .mapNotNull { node ->
            val index =
                node.id
                    .split(':')
                    .getOrNull(2)
                    ?.toIntOrNull() ?: return@mapNotNull null
            val card = graph.memory.getOrNull(index) ?: return@mapNotNull null
            index to MemoryEntry(node.id, card.body, aboutUser = card.source == "profile")
        }.sortedBy { it.first }
        .map { it.second }

/** Memory of the active bot: read, and delete single entries. */
class MemoryViewModel :
    ViewModel(),
    ToastHost {
    private val _uiState = MutableStateFlow(MemoryUiState())
    val uiState: StateFlow<MemoryUiState> = _uiState.asStateFlow()
    private var loadJob: Job? = null

    init {
        // Profile and connection switches are both driven by ProfileSwitchCoordinator.
        viewModelScope.launch { ProfileSwitchCoordinator.switched.collect { reset() } }
        viewModelScope.launch { ProfileSwitchCoordinator.connectionSwitched.collect { reset() } }
    }

    private fun reset() {
        loadJob?.cancel()
        _uiState.value = MemoryUiState()
        load()
    }

    private fun activeProfile(): String =
        runCatching { AuthManager.currentDataScope() }.getOrNull()?.activeProfileId
            ?: AuthManager.activeProfileId.value
            ?: AuthManager.DEFAULT_PROFILE_ID

    fun load() {
        loadJob?.cancel()
        val profile = activeProfile()
        val api = ApiClient.hermesApi
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        loadJob =
            viewModelScope.launch {
                val result = safeApiRead { api.getLearningGraph(profile = profile) }
                if (activeProfile() != profile) return@launch
                when (result) {
                    is NetworkResult.Success -> {
                        _uiState.update { it.copy(isLoading = false, entries = memoryEntries(result.data)) }
                    }

                    is NetworkResult.Failure -> {
                        _uiState.update { it.copy(isLoading = false, errorMessage = result.error.message) }
                    }
                }
            }
    }

    fun delete(entry: MemoryEntry) {
        if (_uiState.value.deletingId != null) return
        val profile = activeProfile()
        val api = ApiClient.hermesApi
        _uiState.update { it.copy(deletingId = entry.id) }
        viewModelScope.launch {
            val result = safeApiCall { api.deleteLearningNode(LearningNodeRef(entry.id), profile) }
            if (activeProfile() != profile) return@launch
            // A 200 with ok=false means the entry changed in the meantime.
            val error =
                when (result) {
                    is NetworkResult.Success -> result.data.message.takeUnless { result.data.ok }
                    is NetworkResult.Failure -> result.error.message
                }
            _uiState.update { it.copy(deletingId = null, toastMessage = error) }
            // Ids carry positions, so every delete needs a fresh list.
            load()
        }
    }

    override fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }
}
