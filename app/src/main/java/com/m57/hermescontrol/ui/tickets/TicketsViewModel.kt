package com.m57.hermescontrol.ui.tickets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m57.hermescontrol.data.model.TicketsOverviewResponse
import com.m57.hermescontrol.data.remote.NetworkResult
import com.m57.hermescontrol.data.repository.TicketsRepository
import com.m57.hermescontrol.data.repository.TicketsRepositoryImpl
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TicketsUiState(
    val overview: TicketsOverviewResponse? = null,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val failure: TicketsFailure? = null,
    val staleAt: Long? = null,
    val filter: TicketsFilter = TicketsFilter.ALL,
)

class TicketsViewModel(
    private val repository: TicketsRepository = TicketsRepositoryImpl(),
    private val nowMillis: () -> Long = { System.currentTimeMillis() },
) : ViewModel() {
    private val _uiState = MutableStateFlow(TicketsUiState())
    val uiState: StateFlow<TicketsUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var lastSuccessAt: Long? = null

    fun setFilter(filter: TicketsFilter) {
        _uiState.update { it.copy(filter = filter) }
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
                when (val result = repository.getOverview()) {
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
                                )
                            }
                        }
                    }
                }
            }
    }
}
