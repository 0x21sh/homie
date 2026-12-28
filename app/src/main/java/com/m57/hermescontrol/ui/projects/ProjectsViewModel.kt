package com.m57.hermescontrol.ui.projects

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.model.ProjectInfo
import com.m57.hermescontrol.data.ws.ChangeEvents
import com.m57.hermescontrol.data.ws.HermesWsClient
import com.m57.hermescontrol.data.ws.ProjectsRepository
import com.m57.hermescontrol.data.ws.ProjectsResult
import com.m57.hermescontrol.data.ws.WsEvent
import com.m57.hermescontrol.ui.common.ToastHost
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val BURST_DEBOUNCE_MS = 300L

data class ProjectsUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    /** Archived projects are left out. */
    val projects: List<ProjectInfo> = emptyList(),
    val activeId: String? = null,
    val selecting: Boolean = false,
    val toastMessage: String? = null,
)

/** The bot's projects: look at them and pick the active one. */
class ProjectsViewModel(
    private val repository: ProjectsRepository = ProjectsRepository(),
    private val scopes: StateFlow<DataScope?> = AuthManager.dataScopeFlow,
    events: Flow<WsEvent> = HermesWsClient.events,
) : ViewModel(),
    ToastHost {
    private val _uiState = MutableStateFlow(ProjectsUiState())
    val uiState: StateFlow<ProjectsUiState> = _uiState.asStateFlow()
    private var loadJob: Job? = null

    init {
        viewModelScope.launch {
            // Projects are per profile: a profile/server switch starts from a clean list.
            scopes.collect {
                _uiState.value = ProjectsUiState()
                load()
            }
        }
        viewModelScope.launch {
            events.collect { event ->
                if (event is WsEvent.GatewayReady) {
                    load()
                } else if (event is WsEvent.ChangeEvent && event.type == ChangeEvents.PROJECTS) {
                    load(silent = true)
                }
            }
        }
    }

    fun load(silent: Boolean = false) {
        val scope = scopes.value
        loadJob?.cancel()
        if (!silent) _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        loadJob =
            viewModelScope.launch {
                // A burst of change events collapses into one request.
                if (silent) delay(BURST_DEBOUNCE_MS)
                val result = repository.list()
                if (scopes.value != scope) return@launch
                when (result) {
                    is ProjectsResult.Ok -> {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = null,
                                projects = result.value.projects.filterNot(ProjectInfo::isArchived),
                                activeId = result.value.activeId,
                            )
                        }
                    }

                    // A silent refresh keeps what is on screen.
                    is ProjectsResult.Failed -> {
                        if (!silent) {
                            _uiState.update { it.copy(isLoading = false, errorMessage = result.message) }
                        }
                    }
                }
            }
    }

    /** Makes [project] the active one; selecting the active project again clears the selection. */
    fun select(project: ProjectInfo) {
        if (_uiState.value.selecting) return
        val scope = scopes.value
        val target = project.id.takeUnless { it == _uiState.value.activeId }
        _uiState.update { it.copy(selecting = true) }
        viewModelScope.launch {
            val result = repository.setActive(target)
            if (scopes.value != scope) return@launch
            _uiState.update {
                when (result) {
                    is ProjectsResult.Ok -> it.copy(selecting = false, activeId = result.value)
                    is ProjectsResult.Failed -> it.copy(selecting = false, toastMessage = result.message)
                }
            }
        }
    }

    override fun clearToast() = _uiState.update { it.copy(toastMessage = null) }
}
