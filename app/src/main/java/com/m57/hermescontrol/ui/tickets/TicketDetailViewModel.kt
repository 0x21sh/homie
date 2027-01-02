package com.m57.hermescontrol.ui.tickets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m57.hermescontrol.data.model.TicketsTicketDetailResponse
import com.m57.hermescontrol.data.remote.NetworkResult
import com.m57.hermescontrol.data.repository.TicketsRepository
import com.m57.hermescontrol.data.repository.TicketsRepositoryImpl
import kotlinx.coroutines.Job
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
}
