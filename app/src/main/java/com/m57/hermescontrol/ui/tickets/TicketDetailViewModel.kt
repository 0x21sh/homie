package com.m57.hermescontrol.ui.tickets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m57.hermescontrol.data.model.TICKETS_MAX_MESSAGE_LENGTH
import com.m57.hermescontrol.data.model.TICKETS_MAX_TITLE_LENGTH
import com.m57.hermescontrol.data.model.TicketsModelOption
import com.m57.hermescontrol.data.model.TicketsOverviewResponse
import com.m57.hermescontrol.data.model.TicketsTicketDetail
import com.m57.hermescontrol.data.model.TicketsTicketDetailResponse
import com.m57.hermescontrol.data.model.TicketsWriteResponse
import com.m57.hermescontrol.data.remote.NetworkResult
import com.m57.hermescontrol.data.repository.TicketsRepository
import com.m57.hermescontrol.data.repository.TicketsRepositoryImpl
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TicketDetailUiState(
    val detail: TicketsTicketDetailResponse? = null,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val failure: TicketsFailure? = null,
    val staleAt: Long? = null,
    /** The write in flight; every other write is ignored until it ends. */
    val writing: TicketsAction? = null,
    val draft: String = "",
    val startDialog: TicketsStartDialog? = null,
    val mergeDialog: Int? = null,
    val notice: TicketsNotice? = null,
    val problem: TicketsWriteProblem? = null,
    val edit: TicketEditState? = null,
)

/** The editor form, prefilled from the loaded detail and kept while a save is in flight. */
data class TicketEditState(
    val title: String = "",
    val body: String = "",
    val labelsInput: String = "",
    val isSaving: Boolean = false,
    val problem: TicketsWriteProblem? = null,
) {
    val parsedLabels: List<String> get() = parseTicketLabels(labelsInput)

    val outcomeUnknown: Boolean get() = problem?.outcomeUnknown == true

    val canSave: Boolean get() = !isSaving && !outcomeUnknown && title.isNotBlank() && body.isNotBlank()
}

/** What the start confirmation shows, loaded when it opens and not changed by later polls. */
data class TicketsStartDialog(
    val isLoading: Boolean = true,
    val ticket: TicketsTicketDetail? = null,
    val models: List<TicketsModelOption> = emptyList(),
    val model: String? = null,
    val block: TicketsStartBlock? = null,
    val failure: TicketsFailure? = null,
    val foreignConfirmed: Boolean = false,
) {
    val foreignAuthor: Boolean get() = ticket?.let(::isForeignAuthor) == true

    val canConfirm: Boolean
        get() = !isLoading && ticket != null && model != null && block == null && (!foreignAuthor || foreignConfirmed)
}

/** A successful write, shown once. */
data class TicketsNotice(
    val id: Long,
    val action: TicketsAction,
    val assigned: Boolean = false,
    val canUndo: Boolean = false,
)

class TicketDetailViewModel(
    private val project: String,
    private val number: Int,
    private val repository: TicketsRepository = TicketsRepositoryImpl(),
    private val nowMillis: () -> Long = { System.currentTimeMillis() },
) : ViewModel() {
    private val _uiState = MutableStateFlow(TicketDetailUiState())
    val uiState: StateFlow<TicketDetailUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var lastSuccessAt: Long? = null
    private var dialogJob: Job? = null
    private var noticeId = 0L

    fun refresh(isPull: Boolean = false) {
        if (isPull) {
            loadJob?.cancel()
        } else if (loadJob?.isActive == true) {
            return
        }
        val hasDetail = _uiState.value.detail != null
        _uiState.update { state ->
            when {
                isPull -> state.copy(isLoading = !hasDetail, isRefreshing = true)
                hasDetail -> state
                else -> state.copy(isLoading = true)
            }
        }
        loadJob =
            viewModelScope.launch {
                when (val result = repository.getTicketDetail(project, number)) {
                    is NetworkResult.Success -> {
                        lastSuccessAt = nowMillis()
                        _uiState.update {
                            it.copy(
                                detail = result.data,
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
                        if (failure is TicketsFailure.DevUnreachable && current.detail != null) {
                            val staleAt =
                                parseTicketInstantMillis(current.detail.generatedAt)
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
                                    detail = null,
                                    isLoading = false,
                                    isRefreshing = false,
                                    failure = failure,
                                    staleAt = null,
                                )
                            }
                        }
                    }
                }
            }
    }

    fun setDraft(text: String) {
        _uiState.update { it.copy(draft = text.take(TICKETS_MAX_MESSAGE_LENGTH)) }
    }

    fun openEditor() {
        val state = _uiState.value
        if (state.writing != null || state.edit != null) return
        val ticket = state.detail?.ticket ?: return
        _uiState.update {
            it.copy(
                edit =
                    TicketEditState(
                        title = ticket.title,
                        body = ticket.body,
                        labelsInput = ticket.labels.joinToString(", "),
                    ),
            )
        }
    }

    fun closeEditor() {
        _uiState.update { state ->
            val edit = state.edit ?: return@update state
            if (edit.isSaving) state else state.copy(edit = null)
        }
    }

    fun setEditTitle(value: String) {
        _uiState.update { state ->
            val edit = state.edit ?: return@update state
            state.copy(
                edit =
                    edit.copy(
                        title = value.replace('\n', ' ').replace('\r', ' ').take(TICKETS_MAX_TITLE_LENGTH),
                        problem = edit.problem?.takeIf { it.outcomeUnknown },
                    ),
            )
        }
    }

    fun setEditBody(value: String) {
        _uiState.update { state ->
            val edit = state.edit ?: return@update state
            state.copy(
                edit =
                    edit.copy(
                        body = value.take(TICKETS_MAX_MESSAGE_LENGTH),
                        problem = edit.problem?.takeIf { it.outcomeUnknown },
                    ),
            )
        }
    }

    fun setEditLabels(value: String) {
        _uiState.update { state ->
            val edit = state.edit ?: return@update state
            state.copy(
                edit =
                    edit.copy(
                        labelsInput = value.take(500),
                        problem = edit.problem?.takeIf { it.outcomeUnknown },
                    ),
            )
        }
    }

    fun saveEdit() {
        val state = _uiState.value
        val edit = state.edit ?: return
        if (state.writing != null || !edit.canSave) return
        val title = edit.title.trim()
        _uiState.update {
            it.copy(
                writing = TicketsAction.EDIT,
                notice = null,
                problem = null,
                edit = edit.copy(isSaving = true, problem = null),
            )
        }
        viewModelScope.launch {
            when (val result = repository.editTicket(project, number, title, edit.body, edit.parsedLabels)) {
                is NetworkResult.Success -> {
                    // A poll that started before the write would show the old state.
                    loadJob?.cancel()
                    loadJob = null
                    refresh()
                    awaitReload()
                    val notice = nextNotice(TicketsAction.EDIT)
                    _uiState.update { current ->
                        current.copy(
                            writing = current.writing.takeUnless { it == TicketsAction.EDIT },
                            edit = null,
                            notice = notice,
                        )
                    }
                }

                is NetworkResult.Failure -> {
                    val problem = classifyTicketsWrite(TicketsAction.EDIT, result.error)
                    _uiState.update { current ->
                        current.copy(
                            writing = current.writing.takeUnless { it == TicketsAction.EDIT },
                            edit = current.edit?.copy(isSaving = false, problem = problem),
                        )
                    }
                    loadJob?.cancel()
                    loadJob = null
                    refresh()
                }
            }
        }
    }

    fun setAssignee(
        assigned: Boolean,
        canUndo: Boolean = true,
    ) {
        write(TicketsAction.ASSIGN, { repository.setAssignee(project, number, assigned) }) { state, response ->
            val detail = state.detail
            val ticket = detail?.ticket
            val updated =
                if (ticket != null && response.assignees != null) {
                    detail.copy(ticket = ticket.copy(assignees = response.assignees))
                } else {
                    detail
                }
            state.copy(detail = updated, notice = nextNotice(TicketsAction.ASSIGN, assigned, canUndo))
        }
    }

    fun openStartDialog() {
        if (_uiState.value.writing != null) return
        dialogJob?.cancel()
        _uiState.update { it.copy(startDialog = TicketsStartDialog()) }
        dialogJob =
            viewModelScope.launch {
                // Fresh on purpose: the agent reads the ticket as it is now. Models only come with the overview.
                val overview = async { repository.getOverview(project) }
                val detail = repository.getTicketDetail(project, number)
                val dialog = startDialogFor(overview.await(), detail)
                _uiState.update { if (it.startDialog == null) it else it.copy(startDialog = dialog) }
            }
    }

    private fun startDialogFor(
        overview: NetworkResult<TicketsOverviewResponse>,
        detail: NetworkResult<TicketsTicketDetailResponse>,
    ): TicketsStartDialog {
        fun failed(failure: TicketsFailure) = TicketsStartDialog(isLoading = false, failure = failure)

        val list =
            when (overview) {
                is NetworkResult.Success -> overview.data
                is NetworkResult.Failure -> return failed(classifyTicketsError(overview.error))
            }
        val data =
            when (detail) {
                is NetworkResult.Success -> detail.data
                is NetworkResult.Failure -> return failed(classifyTicketsError(detail.error))
            }
        val ticket = data.ticket ?: return failed(TicketsFailure.General(null))
        val models = list.models.filter { it.id.isNotBlank() }
        return TicketsStartDialog(
            isLoading = false,
            ticket = ticket,
            models = models,
            model = (models.firstOrNull { it.default } ?: models.firstOrNull())?.id,
            block =
                ticketsStartBlock(
                    ticket.phase,
                    ticket.thread != null,
                    data.t3Available,
                    data.slots,
                    data.repository?.permission,
                    projectCanStart = (data.repository ?: list.repository)?.canStart != false,
                ),
        )
    }

    fun selectModel(id: String) {
        _uiState.update { state -> state.copy(startDialog = state.startDialog?.copy(model = id)) }
    }

    fun setForeignConfirmed(confirmed: Boolean) {
        _uiState.update { state ->
            state.copy(startDialog = state.startDialog?.copy(foreignConfirmed = confirmed))
        }
    }

    fun dismissStartDialog() {
        dialogJob?.cancel()
        _uiState.update { it.copy(startDialog = null) }
    }

    fun confirmStart() {
        val dialog = _uiState.value.startDialog?.takeIf { it.canConfirm } ?: return
        val model = dialog.model ?: return
        val ticket = dialog.ticket ?: return
        _uiState.update { it.copy(startDialog = null) }
        write(
            TicketsAction.START,
            {
                repository.startAgent(
                    project = project,
                    number = number,
                    model = model,
                    expectedUpdatedAt = ticket.updatedAt.takeIf { it.isNotBlank() },
                    foreignConfirmed = dialog.foreignConfirmed,
                )
            },
        ) { state, _ ->
            state.copy(notice = nextNotice(TicketsAction.START))
        }
    }

    fun sendMessage() {
        val text = _uiState.value.draft
        if (text.isBlank()) return
        write(TicketsAction.SEND, { repository.sendMessage(project, number, text) }) { state, _ ->
            // Keep whatever was typed while the message was on its way.
            val draft = if (state.draft == text) "" else state.draft
            state.copy(draft = draft, notice = nextNotice(TicketsAction.SEND))
        }
    }

    fun openMergeDialog(prNumber: Int) {
        if (_uiState.value.writing != null) return
        _uiState.update { it.copy(mergeDialog = prNumber) }
    }

    fun dismissMergeDialog() {
        _uiState.update { it.copy(mergeDialog = null) }
    }

    fun confirmMerge() {
        _uiState.value.mergeDialog ?: return
        _uiState.update { it.copy(mergeDialog = null) }
        write(TicketsAction.MERGE, { repository.mergeTicket(project, number) }) { state, _ ->
            state.copy(notice = nextNotice(TicketsAction.MERGE))
        }
    }

    fun consumeNotice() {
        _uiState.update { it.copy(notice = null) }
    }

    fun dismissProblem() {
        _uiState.update { it.copy(problem = null) }
    }

    private fun nextNotice(
        action: TicketsAction,
        assigned: Boolean = false,
        canUndo: Boolean = false,
    ) = TicketsNotice(++noticeId, action, assigned, canUndo)

    /** Sends [call] once. Whatever the answer, the ticket is reloaded afterwards. */
    private fun write(
        action: TicketsAction,
        call: suspend () -> NetworkResult<TicketsWriteResponse>,
        onSuccess: (TicketDetailUiState, TicketsWriteResponse) -> TicketDetailUiState,
    ) {
        if (_uiState.value.writing != null) return
        _uiState.update { it.copy(writing = action, notice = null, problem = null) }
        viewModelScope.launch {
            val result = call()
            // A start or merge stays locked until the reload shows its result, or the button would be
            // free again before the ticket reflects the write.
            val locked = action.takeIf { it == TicketsAction.START || it == TicketsAction.MERGE }
            _uiState.update { state ->
                val done = state.copy(writing = locked)
                when (result) {
                    is NetworkResult.Success -> onSuccess(done, result.data)
                    is NetworkResult.Failure -> done.copy(problem = classifyTicketsWrite(action, result.error))
                }
            }
            // A poll that started before the write would show the old state.
            loadJob?.cancel()
            loadJob = null
            refresh()
            if (locked != null) {
                awaitReload()
                _uiState.update { it.copy(writing = null) }
            }
        }
    }

    /** Also covers a pull to refresh which replaced the reload after a write. */
    private suspend fun awaitReload() {
        do {
            val job = loadJob
            job?.join()
        } while (job !== loadJob)
    }
}
