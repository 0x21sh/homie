package com.m57.hermescontrol.ui.tickets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.SharedTicketsProjectSelection
import com.m57.hermescontrol.data.local.TicketsProjectSelection
import com.m57.hermescontrol.data.model.TicketsCheckResponse
import com.m57.hermescontrol.data.model.TicketsOverviewResponse
import com.m57.hermescontrol.data.model.TicketsProject
import com.m57.hermescontrol.data.remote.NetworkResult
import com.m57.hermescontrol.data.repository.LEGACY_TICKETS_PROJECT
import com.m57.hermescontrol.data.repository.TicketsRepository
import com.m57.hermescontrol.data.repository.TicketsRepositoryImpl
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TicketsUiState(
    val projects: List<TicketsProject> = emptyList(),
    val selectedProject: TicketsProject? = null,
    val projectsLoaded: Boolean = false,
    val legacyPlugin: Boolean = false,
    val overview: TicketsOverviewResponse? = null,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val failure: TicketsFailure? = null,
    val staleAt: Long? = null,
    val filter: TicketsFilter = TicketsFilter.ALL,
    val setup: TicketsSetupState = TicketsSetupState(),
    val check: TicketsCheckResponse? = null,
    val checkLoading: Boolean = false,
    val checkFailure: TicketsFailure? = null,
)

class TicketsViewModel(
    private val repository: TicketsRepository = TicketsRepositoryImpl(),
    private val projectSelection: TicketsProjectSelection = SharedTicketsProjectSelection,
    private val connectionProfileId: () -> String = {
        runCatching { AuthManager.currentDataScope()?.connectionProfileId }.getOrNull()
            ?: AuthManager.DEFAULT_PROFILE_ID
    },
    private val nowMillis: () -> Long = { System.currentTimeMillis() },
) : ViewModel() {
    private val _uiState = MutableStateFlow(TicketsUiState())
    val uiState: StateFlow<TicketsUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var lastSuccessAt: Long? = null

    fun setFilter(filter: TicketsFilter) {
        _uiState.update { it.copy(filter = filter) }
    }

    /** Loads the setup checklist: plugin/helper versions and the helper's prerequisite checks. */
    fun loadChecklist() {
        if (_uiState.value.checkLoading) return
        _uiState.update { it.copy(checkLoading = true, checkFailure = null, check = null) }
        viewModelScope.launch {
            when (val result = repository.getCheck()) {
                is NetworkResult.Success -> {
                    _uiState.update {
                        it.copy(
                            check = result.data,
                            checkLoading = false,
                            checkFailure = null,
                        )
                    }
                }

                is NetworkResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            checkLoading = false,
                            checkFailure = classifyTicketsError(result.error),
                        )
                    }
                }
            }
        }
    }

    fun selectProject(key: String) {
        val current = _uiState.value
        val project = current.projects.firstOrNull { it.usable && it.key == key } ?: return
        if (project.key == current.selectedProject?.key) return
        projectSelection.select(connectionProfileId(), project.key)
        loadJob?.cancel()
        _uiState.update {
            it.copy(
                selectedProject = project,
                overview = null,
                isLoading = true,
                isRefreshing = false,
                failure = null,
                staleAt = null,
            )
        }
        loadJob = viewModelScope.launch { loadOverview(project.key) }
    }

    /** [isPull] replaces a running poll; background polls skip while one request is in flight. */
    fun refresh(isPull: Boolean = false) {
        if (isPull) {
            loadJob?.cancel()
        } else if (loadJob?.isActive == true) {
            return
        }
        val hasOverview = _uiState.value.overview != null
        _uiState.update { state ->
            when {
                isPull -> state.copy(isLoading = !hasOverview, isRefreshing = true)
                hasOverview -> state
                else -> state.copy(isLoading = true)
            }
        }
        loadJob =
            viewModelScope.launch {
                val state = _uiState.value
                val loadProjects = isPull || !state.projectsLoaded || state.selectedProject == null
                val selected =
                    if (loadProjects) {
                        loadProjects() ?: return@launch
                    } else {
                        state.selectedProject
                    }
                loadOverview(selected.key)
            }
    }

    /** Loads the project list, applies the remembered choice and returns the selected project. */
    private suspend fun loadProjects(): TicketsProject? =
        when (val result = repository.getProjects()) {
            is NetworkResult.Success -> {
                val projects = result.data.projects
                val usable = projects.filter { it.usable && it.key.isNotBlank() }
                val currentKey = _uiState.value.selectedProject?.key
                val savedKey = projectSelection.selected(connectionProfileId())
                val chosen =
                    usable.firstOrNull { it.key == currentKey }
                        ?: usable.firstOrNull { it.key == savedKey }
                        ?: usable.firstOrNull()
                _uiState.update {
                    if (chosen == null) {
                        it.copy(
                            projects = projects,
                            selectedProject = null,
                            projectsLoaded = true,
                            legacyPlugin = false,
                            overview = null,
                            isLoading = false,
                            isRefreshing = false,
                            failure = null,
                            staleAt = null,
                            setup = evaluateTicketsSetup(result.data),
                        )
                    } else {
                        it.copy(
                            projects = projects,
                            selectedProject = chosen,
                            projectsLoaded = true,
                            legacyPlugin = false,
                            setup = evaluateTicketsSetup(result.data),
                        )
                    }
                }
                chosen
            }

            is NetworkResult.Failure -> {
                if (isProjectsRouteUnsupported(result.error)) {
                    val legacy =
                        TicketsProject(
                            key = LEGACY_TICKETS_PROJECT,
                            name = LEGACY_TICKETS_PROJECT,
                            usable = true,
                            allowed = true,
                            canStart = true,
                        )
                    _uiState.update {
                        it.copy(
                            projects = listOf(legacy),
                            selectedProject = legacy,
                            projectsLoaded = true,
                            legacyPlugin = true,
                            setup = evaluateTicketsSetup(legacyPlugin = true),
                        )
                    }
                    legacy
                } else {
                    val failure = classifyTicketsError(result.error)
                    _uiState.update {
                        it.copy(
                            projects = emptyList(),
                            selectedProject = null,
                            projectsLoaded = true,
                            legacyPlugin = false,
                            overview = null,
                            isLoading = false,
                            isRefreshing = false,
                            failure = failure,
                            staleAt = null,
                            setup = evaluateTicketsSetup(pluginMissing = failure is TicketsFailure.PluginMissing),
                        )
                    }
                    null
                }
            }
        }

    private suspend fun loadOverview(project: String) {
        when (val result = repository.getOverview(project)) {
            is NetworkResult.Success -> {
                lastSuccessAt = nowMillis()
                _uiState.update {
                    it.copy(
                        overview = result.data,
                        isLoading = false,
                        isRefreshing = false,
                        failure = null,
                        staleAt = null,
                    )
                }
            }

            is NetworkResult.Failure -> {
                val failure = classifyTicketsError(result.error)
                val current = _uiState.value
                if (failure is TicketsFailure.DevUnreachable && current.overview != null) {
                    val staleAt =
                        parseTicketInstantMillis(current.overview.generatedAt)
                            ?: lastSuccessAt
                            ?: nowMillis()
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            failure = failure,
                            staleAt = staleAt,
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            overview = null,
                            isLoading = false,
                            isRefreshing = false,
                            failure = failure,
                            staleAt = null,
                            setup =
                                if (failure is TicketsFailure.PluginMissing) {
                                    evaluateTicketsSetup(pluginMissing = true)
                                } else {
                                    it.setup
                                },
                        )
                    }
                }
            }
        }
    }
}
