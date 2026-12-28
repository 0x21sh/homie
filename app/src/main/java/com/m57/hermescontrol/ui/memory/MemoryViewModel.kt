package com.m57.hermescontrol.ui.memory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.model.LearningGraphResponse
import com.m57.hermescontrol.data.model.LearningNodeRef
import com.m57.hermescontrol.data.model.PendingMemoryItem
import com.m57.hermescontrol.data.model.PendingMemoryReviewBody
import com.m57.hermescontrol.data.remote.ApiClient
import com.m57.hermescontrol.data.remote.HermesApiService
import com.m57.hermescontrol.data.remote.NetworkError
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

enum class MemoryReview { APPROVE, DISCARD }

data class MemoryUiState(
    val isLoading: Boolean = false,
    /** Null until the first successful load. */
    val entries: List<MemoryEntry>? = null,
    val errorMessage: String? = null,
    val toastMessage: String? = null,
    val deletingId: String? = null,
    /** Null until loaded, and on a gateway without the review routes. */
    val pending: List<PendingMemoryItem>? = null,
    val pendingError: String? = null,
    /** How many of the reviewed changes the server no longer had. */
    val pendingGone: Int = 0,
    /** Answered reviews, so that a message repeating the last one is still shown again. */
    val reviewCount: Int = 0,
    val reviewing: Boolean = false,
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

/** Memory of the active bot: read, delete single entries and review pending writes. */
class MemoryViewModel :
    ViewModel(),
    ToastHost {
    private val _uiState = MutableStateFlow(MemoryUiState())
    val uiState: StateFlow<MemoryUiState> = _uiState.asStateFlow()
    private var loadJob: Job? = null
    private var resets = 0

    init {
        // Profile and connection switches are both driven by ProfileSwitchCoordinator.
        viewModelScope.launch { ProfileSwitchCoordinator.switched.collect { reset() } }
        viewModelScope.launch { ProfileSwitchCoordinator.connectionSwitched.collect { reset() } }
    }

    private fun reset() {
        resets++
        loadJob?.cancel()
        _uiState.value = MemoryUiState()
        load()
    }

    private fun activeProfile(): String =
        runCatching { AuthManager.currentDataScope() }.getOrNull()?.activeProfileId
            ?: AuthManager.activeProfileId.value
            ?: AuthManager.DEFAULT_PROFILE_ID

    fun load() {
        _uiState.update { it.copy(pendingError = null, pendingGone = 0) }
        reload()
    }

    /** Loads entries and pending writes, keeping the outcome of a review on screen. */
    private fun reload(): Job {
        loadJob?.cancel()
        val profile = activeProfile()
        val api = ApiClient.hermesApi
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        return viewModelScope
            .launch {
                launch { loadPending(api, profile) }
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
            }.also { loadJob = it }
    }

    private suspend fun loadPending(
        api: HermesApiService,
        profile: String,
    ) {
        val result = safeApiRead { api.getPendingMemory(profile) }
        if (activeProfile() != profile) return
        when (result) {
            is NetworkResult.Success -> {
                _uiState.update { it.copy(pending = result.data.items) }
            }

            is NetworkResult.Failure -> {
                // 404: an older gateway without the route, so there is no section to show.
                if ((result.error as? NetworkError.Http)?.code == 404) {
                    _uiState.update { it.copy(pending = null) }
                } else {
                    _uiState.update { it.copy(pendingError = it.pendingError ?: result.error.message) }
                }
            }
        }
    }

    fun review(
        decision: MemoryReview,
        id: String,
    ) = send(decision, id, PendingMemoryReviewBody(), expected = 1)

    /** Acts on exactly the [ids] that were shown; writes staged since stay pending. */
    fun reviewAll(
        decision: MemoryReview,
        ids: List<String>,
    ) {
        if (ids.isNotEmpty()) send(decision, "all", PendingMemoryReviewBody(ids), expected = ids.size)
    }

    private fun send(
        decision: MemoryReview,
        pathId: String,
        body: PendingMemoryReviewBody,
        expected: Int,
    ) {
        if (_uiState.value.reviewing) return
        val profile = activeProfile()
        val api = ApiClient.hermesApi
        val generation = resets
        _uiState.update { it.copy(reviewing = true, pendingError = null, pendingGone = 0) }
        viewModelScope.launch {
            val result =
                safeApiCall {
                    when (decision) {
                        MemoryReview.APPROVE -> api.approvePendingMemory(pathId, body, profile)
                        MemoryReview.DISCARD -> api.discardPendingMemory(pathId, body, profile)
                    }
                }
            if (resets != generation || activeProfile() != profile) return@launch
            when (result) {
                is NetworkResult.Success -> {
                    val data = result.data
                    // A 200 can still carry refusals, e.g. for a stale record, which stays pending.
                    val refused = data.failed.map { "${it.id}: ${it.error}" } + data.warnings
                    val gone = expected - data.applied - data.discarded - data.failed.size
                    _uiState.update {
                        it.copy(
                            pendingError = refused.joinToString("\n").ifEmpty { null },
                            pendingGone = gone.coerceAtLeast(0),
                            reviewCount = it.reviewCount + 1,
                        )
                    }
                }

                is NetworkResult.Failure -> {
                    _uiState.update {
                        it.copy(pendingError = result.error.message, reviewCount = it.reviewCount + 1)
                    }
                }
            }
            // Buttons stay off until the list reflects this review.
            reload().join()
            _uiState.update { it.copy(reviewing = false) }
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
