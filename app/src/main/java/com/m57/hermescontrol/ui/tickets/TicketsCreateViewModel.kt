package com.m57.hermescontrol.ui.tickets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m57.hermescontrol.data.model.TICKETS_MAX_MESSAGE_LENGTH
import com.m57.hermescontrol.data.model.TICKETS_MAX_TITLE_LENGTH
import com.m57.hermescontrol.data.model.TICKETS_PROJECT
import com.m57.hermescontrol.data.model.TicketsCreateResponse
import com.m57.hermescontrol.data.remote.NetworkResult
import com.m57.hermescontrol.data.repository.TicketsRepository
import com.m57.hermescontrol.data.repository.TicketsRepositoryImpl
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class TicketsCreateStage {
    INPUT,
    DRAFTING,
    REVIEW,
    CREATING,
    CREATED,
}

data class TicketsCreateUiState(
    val note: String = "",
    val stage: TicketsCreateStage = TicketsCreateStage.INPUT,
    val title: String = "",
    val body: String = "",
    val labelsInput: String = "",
    val draftFailure: TicketsFailure? = null,
    val createProblem: TicketsCreateProblem? = null,
    val created: TicketsCreateResponse? = null,
) {
    val isEditing: Boolean get() = stage == TicketsCreateStage.REVIEW && createProblem?.outcomeUnknown != true
    val hasContent: Boolean
        get() = note.isNotBlank() || title.isNotBlank() || body.isNotBlank() || labelsInput.isNotBlank()
    val parsedLabels: List<String>
        get() =
            labelsInput
                .split(',')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
}

class TicketsCreateViewModel(
    private val project: String = TICKETS_PROJECT,
    private val repository: TicketsRepository = TicketsRepositoryImpl(),
) : ViewModel() {
    private val _uiState = MutableStateFlow(TicketsCreateUiState())
    val uiState: StateFlow<TicketsCreateUiState> = _uiState.asStateFlow()

    private var draftJob: Job? = null

    fun setNote(value: String) {
        _uiState.update { it.copy(note = value.take(TICKETS_MAX_MESSAGE_LENGTH), draftFailure = null) }
    }

    fun appendNote(spoken: String) {
        val text = spoken.trim()
        if (text.isEmpty()) return
        _uiState.update { state ->
            val current = state.note
            val combined = if (current.isBlank()) text else current.trimEnd() + " " + text
            state.copy(note = combined.take(TICKETS_MAX_MESSAGE_LENGTH), draftFailure = null)
        }
    }

    fun setTitle(value: String) {
        _uiState.update { state ->
            state.copy(
                title = value.replace('\n', ' ').replace('\r', ' ').take(TICKETS_MAX_TITLE_LENGTH),
                createProblem = state.createProblem?.takeIf { it.outcomeUnknown },
            )
        }
    }

    fun setBody(value: String) {
        _uiState.update { state ->
            state.copy(
                body = value.take(TICKETS_MAX_MESSAGE_LENGTH),
                createProblem = state.createProblem?.takeIf { it.outcomeUnknown },
            )
        }
    }

    fun setLabelsInput(value: String) {
        _uiState.update { state ->
            state.copy(
                labelsInput = value.take(500),
                createProblem = state.createProblem?.takeIf { it.outcomeUnknown },
            )
        }
    }

    fun draft() {
        val state = _uiState.value
        if (state.note.isBlank()) return
        if (state.stage == TicketsCreateStage.DRAFTING || state.stage == TicketsCreateStage.CREATING) return
        draftJob?.cancel()
        _uiState.update {
            it.copy(
                stage = TicketsCreateStage.DRAFTING,
                draftFailure = null,
                createProblem = null,
                created = null,
            )
        }
        draftJob =
            viewModelScope.launch {
                when (val result = repository.draftTicket(project, state.note.trim())) {
                    is NetworkResult.Success -> {
                        val draft = result.data.draft
                        if (draft == null || draft.title.isBlank() || draft.body.isBlank()) {
                            _uiState.update {
                                it.copy(
                                    stage = TicketsCreateStage.INPUT,
                                    draftFailure = TicketsFailure.General(null),
                                )
                            }
                        } else {
                            _uiState.update {
                                it.copy(
                                    stage = TicketsCreateStage.REVIEW,
                                    title =
                                        draft.title
                                            .replace('\n', ' ')
                                            .replace('\r', ' ')
                                            .trim()
                                            .take(TICKETS_MAX_TITLE_LENGTH),
                                    body = draft.body.take(TICKETS_MAX_MESSAGE_LENGTH),
                                    labelsInput = draft.labels.joinToString(", "),
                                    draftFailure = null,
                                    createProblem = null,
                                )
                            }
                        }
                    }

                    is NetworkResult.Failure -> {
                        _uiState.update {
                            it.copy(
                                stage = TicketsCreateStage.INPUT,
                                draftFailure = classifyTicketsError(result.error),
                            )
                        }
                    }
                }
            }
    }

    fun cancelDraft() {
        if (_uiState.value.stage != TicketsCreateStage.DRAFTING) return
        draftJob?.cancel()
        draftJob = null
        _uiState.update { it.copy(stage = TicketsCreateStage.INPUT) }
    }

    fun editNote() {
        if (_uiState.value.stage == TicketsCreateStage.CREATING) return
        _uiState.update { it.copy(stage = TicketsCreateStage.INPUT, draftFailure = null) }
    }

    fun create() {
        val state = _uiState.value
        if (state.stage != TicketsCreateStage.REVIEW) return
        if (state.createProblem?.outcomeUnknown == true) return
        if (state.title.isBlank() || state.body.isBlank()) return
        _uiState.update {
            it.copy(
                stage = TicketsCreateStage.CREATING,
                createProblem = null,
            )
        }
        viewModelScope.launch {
            when (val result = repository.createTicket(project, state.title.trim(), state.body, state.parsedLabels)) {
                is NetworkResult.Success -> {
                    val created = result.data
                    if (created.number > 0) {
                        _uiState.update {
                            it.copy(
                                stage = TicketsCreateStage.CREATED,
                                created = created,
                                createProblem = null,
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                stage = TicketsCreateStage.REVIEW,
                                createProblem = TicketsCreateProblem(outcomeUnknown = true),
                            )
                        }
                    }
                }

                is NetworkResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            stage = TicketsCreateStage.REVIEW,
                            createProblem = classifyTicketsCreate(result.error),
                        )
                    }
                }
            }
        }
    }
}
