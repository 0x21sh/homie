package com.m57.hermescontrol.ui.projects

import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.model.ProjectFolder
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
    private val app =
        ProjectInfo(
            id = "p_1",
            name = "App",
            description = "Main app",
            folders = listOf(ProjectFolder("/code/app", isPrimary = true)),
        )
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
    fun archivedProjectsAreLeftOutOfTheActiveList() =
        runTest(dispatcher) {
            val vm = viewModel()
            advanceUntilIdle()
            assertEquals(
                listOf(app),
                vm.uiState.value.projects
                    .filterNot(ProjectInfo::isArchived),
            )
            assertEquals(listOf(app), vm.uiState.value.visibleProjects)

            vm.setFilter(ProjectsFilter.ARCHIVED)
            assertEquals(listOf(old), vm.uiState.value.visibleProjects)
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

    @Test
    fun archivedProjectCannotBecomeActive() =
        runTest(dispatcher) {
            val vm = viewModel()
            advanceUntilIdle()

            vm.select(old)
            advanceUntilIdle()

            assertNull(vm.uiState.value.activeId)
            coVerify(exactly = 0) { repo.setActive(any()) }
        }

    @Test
    fun createWithoutNameReportsNameRequired() =
        runTest(dispatcher) {
            val vm = viewModel()
            advanceUntilIdle()

            vm.startCreate()
            vm.save(ProjectDraft(name = "  "))
            advanceUntilIdle()

            assertEquals(ProjectsViewModel.NAME_REQUIRED, vm.uiState.value.editorError)
            assertEquals(1, vm.uiState.value.visibleProjects.size)
        }

    @Test
    fun createSendsDraftAndReloads() =
        runTest(dispatcher) {
            coEvery { repo.create("App", "Main app", "/code/app", "hsl(0 68% 58%)") } returns ProjectsResult.Ok(Unit)
            val vm = viewModel()
            advanceUntilIdle()
            coVerify(exactly = 1) { repo.list() }

            vm.startCreate()
            vm.save(
                ProjectDraft(
                    name = " App ",
                    description = " Main app ",
                    folder = " /code/app ",
                    color = "hsl(0 68% 58%)",
                ),
            )
            advanceUntilIdle()

            coVerify(exactly = 1) { repo.create("App", "Main app", "/code/app", "hsl(0 68% 58%)") }
            assertNull(vm.uiState.value.editor)
            coVerify(exactly = 2) { repo.list() }
        }

    @Test
    fun editFailureKeepsSheetOpenWithGatewayMessage() =
        runTest(dispatcher) {
            coEvery { repo.update("p_1", "App", "New", null) } returns ProjectsResult.Failed("bad name")
            val vm = viewModel()
            advanceUntilIdle()

            vm.startEdit(app)
            vm.save(ProjectDraft(id = "p_1", name = "App", description = "New", color = null))
            advanceUntilIdle()

            assertEquals("bad name", vm.uiState.value.editorError)
            assertEquals(
                "p_1",
                vm.uiState.value.editor
                    ?.id,
            )
        }

    @Test
    fun archiveAsksForConfirmationThenRestores() =
        runTest(dispatcher) {
            coEvery { repo.setArchived("p_1", archived = false) } returns ProjectsResult.Ok(Unit)
            val vm = viewModel()
            advanceUntilIdle()
            val archived = app.copy(archived = true)

            vm.requestArchive(archived)
            assertEquals(archived, vm.uiState.value.archiveTarget)
            vm.dismissArchive()
            assertNull(vm.uiState.value.archiveTarget)

            vm.requestArchive(archived)
            vm.confirmArchive()
            advanceUntilIdle()
            coVerify(exactly = 1) { repo.setArchived("p_1", archived = false) }
        }

    @Test
    fun archiveSendsArchivedTrueAndDeleteConfirmsFirst() =
        runTest(dispatcher) {
            coEvery { repo.setArchived("p_1", archived = true) } returns ProjectsResult.Ok(Unit)
            coEvery { repo.delete("p_1") } returns ProjectsResult.Ok(Unit)
            val vm = viewModel()
            advanceUntilIdle()

            vm.requestArchive(app)
            vm.confirmArchive()
            advanceUntilIdle()
            coVerify(exactly = 1) { repo.setArchived("p_1", archived = true) }

            vm.requestDelete(app)
            assertEquals(app, vm.uiState.value.deleteTarget)
            vm.confirmDelete()
            advanceUntilIdle()
            coVerify(exactly = 1) { repo.delete("p_1") }
        }

    @Test
    fun folderMutationsCallRepositoryAndShowFailuresAsToast() =
        runTest(dispatcher) {
            coEvery { repo.addFolder("p_1", "/code/app") } returns
                ProjectsResult.Failed("folder already belongs to project 'x'")
            coEvery { repo.removeFolder("p_1", "/code/old") } returns ProjectsResult.Ok(Unit)
            coEvery { repo.setPrimaryFolder("p_1", "/code/app") } returns ProjectsResult.Ok(Unit)
            val vm = viewModel()
            advanceUntilIdle()

            vm.addFolder(app, " /code/app ")
            advanceUntilIdle()
            assertEquals("folder already belongs to project 'x'", vm.uiState.value.toastMessage)
            vm.clearToast()

            vm.removeFolder(app, "/code/old")
            advanceUntilIdle()
            vm.setPrimaryFolder(app, "/code/app")
            advanceUntilIdle()

            coVerify(exactly = 1) { repo.addFolder("p_1", "/code/app") }
            coVerify(exactly = 1) { repo.removeFolder("p_1", "/code/old") }
            coVerify(exactly = 1) { repo.setPrimaryFolder("p_1", "/code/app") }
        }
}
