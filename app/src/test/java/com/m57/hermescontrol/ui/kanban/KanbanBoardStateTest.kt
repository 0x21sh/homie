package com.m57.hermescontrol.ui.kanban

import androidx.lifecycle.viewModelScope
import com.m57.hermescontrol.data.model.BulkTaskResult
import com.m57.hermescontrol.data.model.BulkTasksResponse
import com.m57.hermescontrol.data.model.KanbanBoard
import com.m57.hermescontrol.data.model.KanbanBoardResponse
import com.m57.hermescontrol.data.model.KanbanColumn
import com.m57.hermescontrol.data.model.KanbanTask
import com.m57.hermescontrol.data.model.UpdateTaskBody
import com.m57.hermescontrol.data.model.UpdateTaskResponse
import com.m57.hermescontrol.data.remote.NetworkResult
import com.m57.hermescontrol.data.repository.KanbanRepository
import com.m57.hermescontrol.data.ws.KanbanEventsClient
import com.m57.hermescontrol.ui.kanban.components.kanbanStatusTabs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Undo notices, status chips and reassigning on the mobile board. */
@OptIn(ExperimentalCoroutinesApi::class)
class KanbanBoardStateTest {
    private val dispatcher = StandardTestDispatcher()
    private val repository = mockk<KanbanRepository>(relaxed = true)
    private val created = mutableListOf<KanbanViewModel>()
    private val home = KanbanBoard(id = "home", name = "Home")
    private val other = KanbanBoard(id = "other", name = "Other")

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() {
        created.forEach { it.viewModelScope.cancel() }
        dispatcher.scheduler.advanceUntilIdle()
        Dispatchers.resetMain()
    }

    private fun board(vararg tasks: KanbanTask) =
        KanbanBoardResponse(
            columns = tasks.groupBy { it.status }.map { (name, list) -> KanbanColumn(name = name, tasks = list) },
        )

    private fun TestScope.viewModel(vararg tasks: KanbanTask): KanbanViewModel {
        coEvery { repository.getBoard(any(), any(), any(), any(), any()) } returns
            NetworkResult.Success(board(*tasks))
        val vm =
            KanbanViewModel(
                repository = repository,
                eventsClientProvider = { mockk<KanbanEventsClient>(relaxed = true) },
                endpointProvider = { "http://127.0.0.1:9119" },
            )
        vm.ioDispatcher = dispatcher
        created += vm
        vm.selectBoard(home)
        testScheduler.advanceUntilIdle()
        return vm
    }

    private fun serverMovesTo(status: String) {
        coEvery { repository.updateTask(any(), any(), any()) } returns
            NetworkResult.Success(UpdateTaskResponse(task = KanbanTask(id = "t_1", title = "One", status = status)))
    }

    @Test
    fun `undo puts a moved task back`() =
        runTest(dispatcher) {
            val task = KanbanTask(id = "t_1", title = "One", status = "todo")
            val vm = viewModel(task)
            serverMovesTo("ready")

            vm.moveTask(task, KanbanTaskAction.READY)
            testScheduler.advanceUntilIdle()
            val notice = checkNotNull(vm.uiState.value.notice)
            assertEquals(KanbanNoticeKind.MOVED, notice.kind)
            assertEquals("ready", notice.status)
            assertEquals(listOf(KanbanUndoStep("t_1", "todo")), notice.undo)

            serverMovesTo("todo")
            vm.undoMove(notice)
            testScheduler.advanceUntilIdle()
            coVerify { repository.updateTask("t_1", home.id, UpdateTaskBody(status = "todo")) }
            assertEquals(
                KanbanNoticeKind.REVERTED,
                vm.uiState.value.notice
                    ?.kind,
            )
        }

    @Test
    fun `undo stays on the board the move happened on`() =
        runTest(dispatcher) {
            val task = KanbanTask(id = "t_1", title = "One", status = "todo")
            val vm = viewModel(task)
            serverMovesTo("ready")
            vm.moveTask(task, KanbanTaskAction.READY)
            testScheduler.advanceUntilIdle()
            val notice = checkNotNull(vm.uiState.value.notice)

            vm.selectBoard(other)
            testScheduler.advanceUntilIdle()
            vm.undoMove(notice)
            testScheduler.advanceUntilIdle()
            coVerify { repository.updateTask("t_1", home.id, UpdateTaskBody(status = "todo")) }
        }

    @Test
    fun `no undo when the server cannot restore the old status`() {
        listOf("running", "review", "scheduled", "blocked", "done").forEach {
            assertTrue(it, kanbanUndoSteps(mapOf("a" to it), "ready").isEmpty())
        }
        // One task that cannot go back must not leave the others half undone.
        assertTrue(kanbanUndoSteps(mapOf("a" to "todo", "b" to "running"), "archived").isEmpty())
        assertEquals(2, kanbanUndoSteps(mapOf("a" to "todo", "b" to "triage"), "archived").size)
    }

    @Test
    fun `bulk archive offers undo only when every task succeeded`() =
        runTest(dispatcher) {
            val vm =
                viewModel(
                    KanbanTask(id = "t_1", title = "One", status = "todo"),
                    KanbanTask(id = "t_2", title = "Two", status = "ready"),
                )
            coEvery { repository.bulkTasks(any(), any()) } returns
                NetworkResult.Success(
                    BulkTasksResponse(
                        results = listOf(BulkTaskResult(id = "t_1", ok = true), BulkTaskResult(id = "t_2", ok = true)),
                    ),
                )
            vm.bulkArchive(listOf("t_1", "t_2")) {}
            testScheduler.advanceUntilIdle()
            val notice = checkNotNull(vm.uiState.value.notice)
            assertEquals(2, notice.count)
            assertEquals(setOf("todo", "ready"), notice.undo.map { it.status }.toSet())
        }

    @Test
    fun `a block reason is sent, blank ones are not`() =
        runTest(dispatcher) {
            val task = KanbanTask(id = "t_1", title = "One", status = "ready")
            val vm = viewModel(task)
            serverMovesTo("blocked")
            vm.moveTask(task, KanbanTaskAction.BLOCK, blockReason = " waiting ")
            testScheduler.advanceUntilIdle()
            coVerify {
                repository.updateTask("t_1", home.id, match { it.status == "blocked" && it.blockReason == "waiting" })
            }
        }

    @Test
    fun `clearing the assignee sends an empty name`() =
        runTest(dispatcher) {
            val vm = viewModel(KanbanTask(id = "t_1", title = "One", status = "todo", assignee = "cody"))
            serverMovesTo("todo")
            vm.assignTask("t_1", null)
            testScheduler.advanceUntilIdle()
            coVerify { repository.updateTask("t_1", home.id, UpdateTaskBody(assignee = "")) }
        }

    @Test
    fun `switching boards never shows the old cards`() =
        runTest(dispatcher) {
            val vm = viewModel(KanbanTask(id = "t_1", title = "One", status = "todo"))
            assertEquals(1, vm.uiState.value.tasks.size)
            vm.selectBoard(other)
            assertTrue(
                vm.uiState.value.tasks
                    .isEmpty(),
            )
        }

    @Test
    fun `chips show the seven statuses and extra columns only with tasks`() {
        val everyday = listOf("triage", "todo", "ready", "running", "blocked", "done", "archived")
        assertEquals(everyday, kanbanStatusTabs(emptyMap(), archiveLoaded = false).map { it.status })
        assertNull(kanbanStatusTabs(emptyMap(), archiveLoaded = false).last().count)
        assertEquals(0, kanbanStatusTabs(emptyMap(), archiveLoaded = true).last().count)

        val extra = kanbanStatusTabs(mapOf("review" to 1, "scheduled" to 2, "custom" to 3), archiveLoaded = true)
        assertEquals(
            listOf(
                "triage",
                "todo",
                "scheduled",
                "ready",
                "running",
                "blocked",
                "review",
                "done",
                "custom",
                "archived",
            ),
            extra.map { it.status },
        )
    }
}
