package com.m57.hermescontrol.ui.tickets

import com.m57.hermescontrol.data.local.TicketsProjectSelection
import com.m57.hermescontrol.data.model.TicketsCheckItem
import com.m57.hermescontrol.data.model.TicketsCheckResponse
import com.m57.hermescontrol.data.model.TicketsCreateResponse
import com.m57.hermescontrol.data.model.TicketsDraftResponse
import com.m57.hermescontrol.data.model.TicketsOverviewResponse
import com.m57.hermescontrol.data.model.TicketsProject
import com.m57.hermescontrol.data.model.TicketsProjectsResponse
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
        var projects: NetworkResult<TicketsProjectsResponse> =
            NetworkResult.Success(
                TicketsProjectsResponse(
                    projects =
                        listOf(
                            TicketsProject(
                                key = "homie",
                                name = "homie",
                                usable = true,
                                allowed = true,
                                canStart = true,
                            ),
                        ),
                ),
            )
        var overviews = mutableMapOf<String, NetworkResult<TicketsOverviewResponse>>()
        var overview: NetworkResult<TicketsOverviewResponse> =
            NetworkResult.Success(TicketsOverviewResponse())
        var projectsCalls = 0
        var check: NetworkResult<TicketsCheckResponse> =
            NetworkResult.Success(
                TicketsCheckResponse(
                    ok = true,
                    checks = listOf(TicketsCheckItem(name = "helper", ok = true, message = "ok")),
                ),
            )
        var checkCalls = 0
        var detail: NetworkResult<TicketsTicketDetailResponse> =
            NetworkResult.Success(TicketsTicketDetailResponse())
        var overviewCalls = 0
        var detailCalls = 0

        override suspend fun getProjects(): NetworkResult<TicketsProjectsResponse> {
            projectsCalls++
            return projects
        }

        override suspend fun getCheck(): NetworkResult<TicketsCheckResponse> {
            checkCalls++
            return check
        }

        override suspend fun getOverview(project: String): NetworkResult<TicketsOverviewResponse> {
            overviewCalls++
            return overviews[project] ?: overview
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

        override suspend fun mergeTicket(
            project: String,
            number: Int,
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

    private class MemorySelection : TicketsProjectSelection {
        val values = mutableMapOf<String, String>()

        override fun selected(connectionProfileId: String): String? = values[connectionProfileId]

        override fun select(
            connectionProfileId: String,
            projectKey: String,
        ) {
            values[connectionProfileId] = projectKey
        }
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

    @Test
    fun `old plugin without projects falls back to homie and recommends an update`() {
        val repository = FakeRepository()
        repository.projects = NetworkResult.Failure(NetworkError.Http(404, "Not Found"))
        val viewModel = TicketsViewModel(repository, MemorySelection(), connectionProfileId = { "conn" })
        viewModel.refresh()
        dispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("homie", state.selectedProject?.key)
        assertTrue(state.legacyPlugin)
        assertNotNull(state.overview)
        assertEquals(1, repository.projectsCalls)
    }

    @Test
    fun `project picker remembers the choice per connection profile and falls back to the first usable`() {
        val repository = FakeRepository()
        val projects =
            listOf(
                TicketsProject(key = "homie", name = "homie", usable = true, allowed = true, canStart = true),
                TicketsProject(key = "webshop", name = "webshop", usable = true, allowed = true, canStart = true),
                TicketsProject(key = "notes", name = "notes", usable = true, allowed = true, canStart = true),
            )
        repository.projects = NetworkResult.Success(TicketsProjectsResponse(projects = projects))
        repository.overviews =
            mutableMapOf(
                "homie" to NetworkResult.Success(TicketsOverviewResponse(project = "homie")),
                "webshop" to NetworkResult.Success(TicketsOverviewResponse(project = "webshop")),
                "notes" to NetworkResult.Success(TicketsOverviewResponse(project = "notes")),
            )
        val selection = MemorySelection()
        val viewModel = TicketsViewModel(repository, selection, connectionProfileId = { "conn-a" })
        viewModel.refresh()
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(
            "homie",
            viewModel.uiState.value.selectedProject
                ?.key,
        )

        viewModel.selectProject("webshop")
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(
            "webshop",
            viewModel.uiState.value.selectedProject
                ?.key,
        )
        assertEquals("webshop", selection.selected("conn-a"))
        assertEquals(
            "webshop",
            viewModel.uiState.value.overview
                ?.project,
        )

        // A new connection profile starts at the first usable project, not conn-a's choice.
        val other = TicketsViewModel(repository, selection, connectionProfileId = { "conn-b" })
        other.refresh()
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(
            "homie",
            other.uiState.value.selectedProject
                ?.key,
        )

        // The remembered project disappeared: fall back to the first usable one.
        repository.projects =
            NetworkResult.Success(TicketsProjectsResponse(projects = projects.filter { it.key != "webshop" }))
        val again = TicketsViewModel(repository, selection, connectionProfileId = { "conn-a" })
        again.refresh()
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(
            "homie",
            again.uiState.value.selectedProject
                ?.key,
        )
    }

    @Test
    fun `no usable project is a terminal state with the next step`() {
        val repository = FakeRepository()
        repository.projects =
            NetworkResult.Success(
                TicketsProjectsResponse(
                    projects =
                        listOf(
                            TicketsProject(
                                key = "notes",
                                name = "notes",
                                usable = false,
                                canStart = false,
                                reason = "no_git_repo",
                                reasonText = "Kein Git-Repo",
                            ),
                        ),
                ),
            )
        val viewModel = TicketsViewModel(repository, MemorySelection(), connectionProfileId = { "conn" })
        viewModel.refresh()
        dispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.projectsLoaded)
        assertNull(state.selectedProject)
        assertNull(state.overview)
        assertNull(state.failure)
        assertEquals(0, repository.overviewCalls)
    }

    @Test
    fun `background poll refreshes the overview without reloading projects`() {
        val repository = FakeRepository()
        val viewModel = TicketsViewModel(repository, MemorySelection(), connectionProfileId = { "conn" })
        viewModel.refresh()
        dispatcher.scheduler.advanceUntilIdle()
        viewModel.refresh()
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(1, repository.projectsCalls)
        assertEquals(2, repository.overviewCalls)

        viewModel.refresh(isPull = true)
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(2, repository.projectsCalls)
    }

    @Test
    fun `missing restart is detected from versions and checklist loads checks`() {
        val repository = FakeRepository()
        repository.projects =
            NetworkResult.Success(
                TicketsProjectsResponse(
                    runningVersion = "1.3.0",
                    installedVersion = "1.4.0",
                    helperVersion = "0.3.0",
                    requiredHelperVersion = "0.3.0",
                    projects =
                        listOf(
                            TicketsProject(
                                key = "homie",
                                name = "homie",
                                usable = true,
                                allowed = true,
                                canStart = true,
                            ),
                        ),
                ),
            )
        val viewModel = TicketsViewModel(repository, MemorySelection(), connectionProfileId = { "conn" })
        viewModel.refresh()
        dispatcher.scheduler.advanceUntilIdle()
        val setup = viewModel.uiState.value.setup
        assertTrue(TicketsSetupIssue.RESTART_NEEDED in setup.issues)
        assertEquals("1.3.0", setup.runningVersion)
        assertEquals("1.4.0", setup.installedVersion)

        repository.check =
            NetworkResult.Success(
                TicketsCheckResponse(
                    ok = false,
                    checks =
                        listOf(
                            TicketsCheckItem(
                                name = "gh",
                                ok = false,
                                message = "not logged in",
                                nextStep = "gh auth login",
                            ),
                        ),
                ),
            )
        viewModel.loadChecklist()
        dispatcher.scheduler.advanceUntilIdle()
        val state = viewModel.uiState.value
        assertEquals(1, repository.checkCalls)
        assertTrue(!state.checkLoading)
        assertEquals(
            "gh auth login",
            state.check
                ?.checks
                ?.single()
                ?.nextStep,
        )
    }
}
