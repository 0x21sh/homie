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

/** Which projects the list shows; archived projects stay manageable and restorable. */
enum class ProjectsFilter { ACTIVE, ARCHIVED }

/** Values the create/edit sheet submits. [id] is null when creating. */
data class ProjectDraft(
    val id: String? = null,
    val name: String = "",
    val description: String = "",
    val color: String? = null,
    // Create only: the project's first folder. Edit manages folders on the project card.
    val folder: String = "",
)

data class ProjectsUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    /** Every project, archived included; [visibleProjects] filters for the current tab. */
    val projects: List<ProjectInfo> = emptyList(),
    val activeId: String? = null,
    val filter: ProjectsFilter = ProjectsFilter.ACTIVE,
    val query: String = "",
    /** Id of the project an RPC is running for; its actions are disabled until it settles. */
    val busyId: String? = null,
    val isSaving: Boolean = false,
    val editor: ProjectDraft? = null,
    val editorError: String? = null,
    /** Project the add-folder dialog is adding a folder to. */
    val addFolderTarget: ProjectInfo? = null,
    /** Project waiting for the archive/restore confirmation dialog. */
    val archiveTarget: ProjectInfo? = null,
    val deleteTarget: ProjectInfo? = null,
    val selecting: Boolean = false,
    val toastMessage: String? = null,
) {
    val visibleProjects: List<ProjectInfo>
        get() {
            val needle = query.trim()
            return projects
                .filter { it.isArchived == (filter == ProjectsFilter.ARCHIVED) }
                .filter { project ->
                    needle.isEmpty() ||
                        project.name.contains(needle, ignoreCase = true) ||
                        project.folders.any { it.path.contains(needle, ignoreCase = true) }
                }
        }

    val archivedCount: Int get() = projects.count { it.isArchived }
}

/** Manage the bot's projects: list, create, edit, folders, archive/restore, delete, pick active. */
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
                                projects = result.value.projects,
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
        if (_uiState.value.selecting || project.isArchived) return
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

    fun setFilter(filter: ProjectsFilter) = _uiState.update { it.copy(filter = filter) }

    fun setQuery(query: String) = _uiState.update { it.copy(query = query) }

    fun startCreate() =
        _uiState.update {
            it.copy(editor = ProjectDraft(), editorError = null)
        }

    fun startEdit(project: ProjectInfo) =
        _uiState.update {
            it.copy(
                editor =
                    ProjectDraft(
                        id = project.id,
                        name = project.name,
                        description = project.description.orEmpty(),
                        color = project.color,
                    ),
                editorError = null,
            )
        }

    fun dismissEditor() = _uiState.update { it.copy(editor = null, editorError = null) }

    fun save(draft: ProjectDraft) {
        val name = draft.name.trim()
        if (name.isEmpty()) {
            _uiState.update { it.copy(editorError = NAME_REQUIRED) }
            return
        }
        val scope = scopes.value
        _uiState.update { it.copy(isSaving = true, editorError = null) }
        viewModelScope.launch {
            val result =
                if (draft.id == null) {
                    repository.create(
                        name = name,
                        description = draft.description.trim().ifEmpty { null },
                        folder = draft.folder.trim().ifEmpty { null },
                        color = draft.color,
                    )
                } else {
                    repository.update(draft.id, name, draft.description.trim(), draft.color)
                }
            if (scopes.value != scope) return@launch
            when (result) {
                is ProjectsResult.Ok -> {
                    _uiState.update { it.copy(isSaving = false, editor = null) }
                    load()
                }

                // Keep the sheet open with the gateway's reason (duplicate folder, bad name, …).
                is ProjectsResult.Failed -> {
                    _uiState.update { it.copy(isSaving = false, editorError = result.message) }
                }
            }
        }
    }

    fun requestArchive(project: ProjectInfo) = _uiState.update { it.copy(archiveTarget = project) }

    fun dismissArchive() = _uiState.update { it.copy(archiveTarget = null) }

    fun confirmArchive() {
        val target = _uiState.value.archiveTarget ?: return
        _uiState.update { it.copy(archiveTarget = null) }
        mutate(target.id) { repository.setArchived(target.id, archived = !target.isArchived) }
    }

    fun requestDelete(project: ProjectInfo) = _uiState.update { it.copy(deleteTarget = project) }

    fun dismissDelete() = _uiState.update { it.copy(deleteTarget = null) }

    fun confirmDelete() {
        val target = _uiState.value.deleteTarget ?: return
        _uiState.update { it.copy(deleteTarget = null) }
        mutate(target.id) { repository.delete(target.id) }
    }

    fun requestAddFolder(project: ProjectInfo) = _uiState.update { it.copy(addFolderTarget = project) }

    fun dismissAddFolder() = _uiState.update { it.copy(addFolderTarget = null) }

    fun addFolder(
        project: ProjectInfo,
        path: String,
    ) {
        val trimmed = path.trim()
        if (trimmed.isEmpty()) return
        mutate(project.id) { repository.addFolder(project.id, trimmed) }
    }

    fun removeFolder(
        project: ProjectInfo,
        path: String,
    ) = mutate(project.id) { repository.removeFolder(project.id, path) }

    fun setPrimaryFolder(
        project: ProjectInfo,
        path: String,
    ) = mutate(project.id) { repository.setPrimaryFolder(project.id, path) }

    /** Runs one project RPC, shows a failure as toast, then reloads so the list matches the gateway. */
    private fun mutate(
        id: String,
        call: suspend () -> ProjectsResult<Unit>,
    ) {
        if (_uiState.value.busyId != null) return
        val scope = scopes.value
        _uiState.update { it.copy(busyId = id) }
        viewModelScope.launch {
            val result = call()
            if (scopes.value != scope) return@launch
            _uiState.update {
                it.copy(
                    busyId = null,
                    toastMessage = (result as? ProjectsResult.Failed)?.message,
                )
            }
            load()
        }
    }

    override fun clearToast() = _uiState.update { it.copy(toastMessage = null) }

    companion object {
        /** Sentinel the screen maps to a localized "name is required" message. */
        const val NAME_REQUIRED = "name_required"
    }
}
