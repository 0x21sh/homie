package com.m57.hermescontrol.ui.tickets

import com.m57.hermescontrol.data.model.TicketsCreateResponse
import com.m57.hermescontrol.data.model.TicketsDraftResponse
import com.m57.hermescontrol.data.model.TicketsOverviewResponse
import com.m57.hermescontrol.data.model.TicketsTicketDetailResponse
import com.m57.hermescontrol.data.model.TicketsWriteResponse
import com.m57.hermescontrol.data.remote.NetworkError
import com.m57.hermescontrol.data.remote.NetworkResult
import com.m57.hermescontrol.data.repository.TicketsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TicketsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val devUnreachable =
        NetworkError.Http(
            503,
            "unavailable",
            rawBody = """{"version":1,"error":{"code":"dev_unreachable","message":"ssh failed"}}""",
        )

    private class FakeRepository : TicketsRepository {
        var overview: NetworkResult<TicketsOverviewResponse> =
            NetworkResult.Success(TicketsOverviewResponse())
        var detail: NetworkResult<TicketsTicketDetailResponse> =
            NetworkResult.Success(TicketsTicketDetailResponse())
        var overviewCalls = 0
        var detailCalls = 0

        override suspend fun getOverview(project: String): NetworkResult<TicketsOverviewResponse> {
            overviewCalls++
            return overview
        }

        override suspend fun getTicketDetail(
            project: String,
            number: Int,
        ): NetworkResult<TicketsTicketDetailResponse> {
            detailCalls++
            return detail
        }

        override suspend fun setAssignee(
            project: String,
            number: Int,
            assigned: Boolean,
        ): NetworkResult<TicketsWriteResponse> = error("not used")

        override suspend fun startAgent(
            project: String,
            number: Int,
            model: String,
        ): NetworkResult<TicketsWriteResponse> = error("not used")

        override suspend fun sendMessage(
            project: String,
            number: Int,
            text: String,
        ): NetworkResult<TicketsWriteResponse> = error("not used")

        override suspend fun draftTicket(
            project: String,
            text: String,
        ): NetworkResult<TicketsDraftResponse> = error("not used")

        override suspend fun createTicket(
            project: String,
            title: String,
            body: String,
            labels: List<String>,
        ): NetworkResult<TicketsCreateResponse> = error("not used")
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `dev unreachable keeps the last overview and its timestamp`() {
        val repository = FakeRepository()
        val generatedAt = "2027-01-01T21:08:13Z"
        repository.overview =
            NetworkResult.Success(
                TicketsOverviewResponse(generatedAt = generatedAt, tickets = emptyList()),
            )
        var now = 10_000L
        val viewModel = TicketsViewModel(repository) { now }
        viewModel.refresh()
        dispatcher.scheduler.advanceUntilIdle()
        assertNotNull(viewModel.uiState.value.overview)

        repository.overview = NetworkResult.Failure(devUnreachable)
        now = 99_000L
        viewModel.refresh()
        dispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(TicketsFailure.DevUnreachable, state.failure)
        assertNotNull(state.overview)
        assertEquals(parseTicketInstantMillis(generatedAt), state.staleAt)

        repository.overview = NetworkResult.Success(TicketsOverviewResponse(generatedAt = generatedAt))
        viewModel.refresh()
        dispatcher.scheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.failure)
        assertNull(viewModel.uiState.value.staleAt)
    }

    @Test
    fun `dev unreachable without a previous state and plugin missing show their own failures`() {
        val repository = FakeRepository()
        repository.overview = NetworkResult.Failure(devUnreachable)
        val viewModel = TicketsViewModel(repository)
        viewModel.refresh()
        dispatcher.scheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.overview)
        assertEquals(TicketsFailure.DevUnreachable, viewModel.uiState.value.failure)

        repository.overview = NetworkResult.Failure(NetworkError.Http(404, "Not Found"))
        viewModel.refresh(isPull = true)
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(TicketsFailure.PluginMissing, viewModel.uiState.value.failure)
        assertTrue(!viewModel.uiState.value.isLoading && !viewModel.uiState.value.isRefreshing)
    }

    @Test
    fun `pull refresh replaces an in-flight poll and clears its flags`() {
        val repository = FakeRepository()
        val viewModel = TicketsViewModel(repository)
        viewModel.refresh()
        viewModel.refresh(isPull = true)
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(1, repository.overviewCalls)
        assertNull(viewModel.uiState.value.failure)
        assertTrue(!viewModel.uiState.value.isLoading && !viewModel.uiState.value.isRefreshing)
    }

    @Test
    fun `detail keeps its last state on dev unreachable and clears it on other failures`() {
        val repository = FakeRepository()
        val generatedAt = "2027-01-01T21:08:13Z"
        repository.detail =
            NetworkResult.Success(
                TicketsTicketDetailResponse(generatedAt = generatedAt),
            )
        val viewModel = TicketDetailViewModel("homie", 169, repository) { 5_000L }
        viewModel.refresh()
        dispatcher.scheduler.advanceUntilIdle()
        assertNotNull(viewModel.uiState.value.detail)

        repository.detail = NetworkResult.Failure(devUnreachable)
        viewModel.refresh()
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(TicketsFailure.DevUnreachable, viewModel.uiState.value.failure)
        assertNotNull(viewModel.uiState.value.detail)
        assertEquals(parseTicketInstantMillis(generatedAt), viewModel.uiState.value.staleAt)

        repository.detail = NetworkResult.Failure(NetworkError.Http(404, "Not Found"))
        viewModel.refresh()
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(TicketsFailure.PluginMissing, viewModel.uiState.value.failure)
        assertNull(viewModel.uiState.value.detail)
        assertEquals(3, repository.detailCalls)
    }
}
