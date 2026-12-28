package com.m57.hermescontrol.ui.projects

import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.model.ProjectInfo
import com.m57.hermescontrol.data.model.ProjectsListResponse
import com.m57.hermescontrol.data.ws.ProjectsRepository
import com.m57.hermescontrol.data.ws.ProjectsResult
import com.m57.hermescontrol.data.ws.WsEvent
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProjectsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val repo = mockk<ProjectsRepository>()
    private val app = ProjectInfo(id = "p_1", name = "App")
    private val old = ProjectInfo(id = "p_2", name = "Old", archived = true)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        coEvery { repo.list() } returns ProjectsResult.Ok(ProjectsListResponse(listOf(app, old), activeId = null))
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() =
        ProjectsViewModel(
            repository = repo,
            scopes = MutableStateFlow<DataScope?>(null),
            events = emptyFlow<WsEvent>(),
        )

    @Test
    fun archivedProjectsAreLeftOut() =
        runTest(dispatcher) {
            val vm = viewModel()
            advanceUntilIdle()
            assertEquals(listOf(app), vm.uiState.value.projects)
        }

    @Test
    fun selectingSetsAndClearsTheActiveProject() =
        runTest(dispatcher) {
            coEvery { repo.setActive("p_1") } returns ProjectsResult.Ok("p_1")
            coEvery { repo.setActive(null) } returns ProjectsResult.Ok(null)
            val vm = viewModel()
            advanceUntilIdle()

            vm.select(app)
            advanceUntilIdle()
            assertEquals("p_1", vm.uiState.value.activeId)

            vm.select(app)
            advanceUntilIdle()
            assertNull(vm.uiState.value.activeId)
            coVerify(exactly = 1) { repo.setActive(null) }
        }

    @Test
    fun failedSelectionKeepsThePreviousOne() =
        runTest(dispatcher) {
            coEvery { repo.setActive("p_1") } returns ProjectsResult.Failed("nope")
            val vm = viewModel()
            advanceUntilIdle()

            vm.select(app)
            advanceUntilIdle()

            assertNull(vm.uiState.value.activeId)
            assertEquals("nope", vm.uiState.value.toastMessage)
        }
}
