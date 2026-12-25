package com.m57.hermescontrol.ui.kanban

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.MediumTest
import androidx.test.platform.app.InstrumentationRegistry
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.model.BulkTaskResult
import com.m57.hermescontrol.data.model.BulkTasksBody
import com.m57.hermescontrol.data.model.BulkTasksResponse
import com.m57.hermescontrol.data.model.KanbanBoard
import com.m57.hermescontrol.data.model.KanbanBoardResponse
import com.m57.hermescontrol.data.model.KanbanBoardsResponse
import com.m57.hermescontrol.data.model.KanbanColumn
import com.m57.hermescontrol.data.model.KanbanDetailEvent
import com.m57.hermescontrol.data.model.KanbanProfile
import com.m57.hermescontrol.data.model.KanbanProfilesResponse
import com.m57.hermescontrol.data.model.KanbanProjectsResponse
import com.m57.hermescontrol.data.model.KanbanTask
import com.m57.hermescontrol.data.model.KanbanTaskDetailResponse
import com.m57.hermescontrol.data.model.KanbanTaskFull
import com.m57.hermescontrol.data.model.OrchestrationSettings
import com.m57.hermescontrol.data.model.UpdateTaskBody
import com.m57.hermescontrol.data.model.UpdateTaskResponse
import com.m57.hermescontrol.data.remote.NetworkResult
import com.m57.hermescontrol.data.repository.KanbanRepository
import com.m57.hermescontrol.data.ws.KanbanEventsClient
import com.m57.hermescontrol.theme.HermesControlTheme
import com.m57.hermescontrol.theme.ThemePreference
import io.mockk.coEvery
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The whole board screen against a small stateful fake server. */
@RunWith(AndroidJUnit4::class)
@MediumTest
class KanbanBoardFlowTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val server = FakeKanbanServer()

    private fun text(id: Int) = context.getString(id)

    private fun open(theme: ThemePreference = ThemePreference.DARK) {
        val viewModel =
            KanbanViewModel(
                repository = server.repository,
                eventsClientProvider = { mockk<KanbanEventsClient>(relaxed = true) },
                endpointProvider = { "http://127.0.0.1:9119" },
            )
        rule.setContent {
            HermesControlTheme(themePreference = theme) {
                KanbanScreen(viewModel = viewModel)
            }
        }
        rule.waitUntil(WAIT_MS) {
            viewModel.uiState.value.tasks
                .isNotEmpty()
        }
        rule.waitForIdle()
    }

    private fun showColumn(status: String) {
        rule.onNodeWithTag("kanban_status_chips").performScrollToNode(
            androidx.compose.ui.test
                .hasTestTag("kanban_chip_$status"),
        )
        rule.onNodeWithTag("kanban_chip_$status").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("kanban_page_$status").assertIsDisplayed()
    }

    @Test
    fun chipsAndSwipesStayInSync() {
        open()
        rule.onNodeWithTag("kanban_chip_running").assertIsSelected()
        showColumn("todo")
        rule.onNodeWithTag("kanban_chip_todo").assertIsSelected()
        rule.onNodeWithTag("kanban_pager").performTouchInput { swipeLeft() }
        rule.waitForIdle()
        rule.onNodeWithTag("kanban_chip_ready").assertIsSelected()
    }

    @Test
    fun releaseCanBeUndone() {
        open()
        showColumn("todo")
        rule.onNodeWithText(text(R.string.kanban_quick_release)).performClick()
        rule.waitUntil(WAIT_MS) { server.statusOf("t_todo") == "ready" }
        rule.waitUntil(WAIT_MS) {
            rule.onAllNodesWithText(text(R.string.kanban_undo)).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithText(text(R.string.kanban_undo)).performClick()
        rule.waitUntil(WAIT_MS) { server.statusOf("t_todo") == "todo" }
    }

    @Test
    fun discardingAsksFirst() {
        open()
        showColumn("triage")
        rule.onNodeWithText(text(R.string.kanban_quick_discard)).performClick()
        rule.onNodeWithText(text(R.string.kanban_archive_title)).assertIsDisplayed()
        assertEquals("triage", server.statusOf("t_triage"))
        rule.onNodeWithText(text(R.string.kanban_action_archive)).performClick()
        rule.waitUntil(WAIT_MS) { server.statusOf("t_triage") == "archived" }
    }

    @Test
    fun sheetShowsHistoryAndCompletesWithSummary() {
        open()
        rule.onNodeWithTag("kanban_card_t_run").performClick()
        rule.onNodeWithTag("kanban_task_sheet").assertExists()
        rule.onNodeWithTag("kanban_sheet_complete").performScrollTo().performClick()
        rule.onNode(hasSetTextAction()).performTextInput("Done and checked")
        rule.onAllNodesWithText(text(R.string.kanban_action_complete)).fetchSemanticsNodes().let {
            rule.onAllNodesWithText(text(R.string.kanban_action_complete))[it.lastIndex].performClick()
        }
        rule.waitUntil(WAIT_MS) { server.statusOf("t_run") == "done" }
        assertEquals("Done and checked", server.lastUpdate?.summary ?: server.lastUpdate?.result)
        rule.waitForIdle()
        rule.onNodeWithTag("kanban_task_sheet").assertDoesNotExist()
    }

    @Test
    fun longPressSelectsAndMovesSeveral() {
        open()
        showColumn("todo")
        rule.onNodeWithTag("kanban_card_t_todo").performTouchInput { longClick() }
        rule.onNodeWithTag("kanban_selection_bar").assertIsDisplayed()
        rule.onNodeWithTag("kanban_card_t_todo").assertIsSelected()
        showColumn("triage")
        rule.onNodeWithTag("kanban_card_t_triage").performClick()
        rule
            .onNode(hasText(text(R.string.kanban_action_ready)) and hasAnyAncestorTag("kanban_selection_bar"))
            .performClick()
        rule.waitUntil(WAIT_MS) {
            server.statusOf("t_todo") == "ready" && server.statusOf("t_triage") == "ready"
        }
        rule.waitUntil(WAIT_MS) {
            rule
                .onAllNodes(
                    androidx.compose.ui.test
                        .hasTestTag("kanban_selection_bar"),
                ).fetchSemanticsNodes()
                .isEmpty()
        }
    }

    @Test
    fun undoMessageStaysAboveTheSelectionBar() {
        open()
        showColumn("todo")
        rule.onNodeWithText(text(R.string.kanban_quick_release)).performClick()
        rule.waitUntil(WAIT_MS) {
            rule.onAllNodesWithText(text(R.string.kanban_undo)).fetchSemanticsNodes().isNotEmpty()
        }
        showColumn("triage")
        rule.onNodeWithTag("kanban_card_t_triage").performTouchInput { longClick() }
        rule.waitForIdle()
        val undo = rule.onNodeWithText(text(R.string.kanban_undo)).fetchSemanticsNode().boundsInRoot
        val bar = rule.onNodeWithTag("kanban_selection_bar").fetchSemanticsNode().boundsInRoot
        assertTrue("undo $undo overlaps bar $bar", undo.bottom <= bar.top)
    }

    @Test
    fun searchNarrowsTheColumn() {
        open()
        rule.onNodeWithTag("kanban_search_toggle").performClick()
        rule.onNode(hasSetTextAction()).performTextInput("nothing like this")
        rule.waitForIdle()
        rule.onNodeWithText(text(R.string.kanban_empty_search)).assertIsDisplayed()
        rule.onNodeWithTag("kanban_search_toggle").performClick()
        rule.onNodeWithTag("kanban_card_t_run").assertIsDisplayed()
    }

    @Test
    fun archiveLoadsWhenOpened() {
        open()
        rule.onAllNodesWithText("Old task").assertCountEquals(0)
        showColumn("archived")
        rule.waitUntil(WAIT_MS) { rule.onAllNodesWithText("Old task").fetchSemanticsNodes().isNotEmpty() }
    }

    private fun hasAnyAncestorTag(tag: String) =
        androidx.compose.ui.test
            .hasAnyAncestor(
                androidx.compose.ui.test
                    .hasTestTag(tag),
            )

    private companion object {
        const val WAIT_MS = 8_000L
    }
}

internal class FakeKanbanServer {
    private val now = System.currentTimeMillis() / 1000L

    @Volatile
    private var tasks =
        listOf(
            KanbanTask(
                id = "t_triage",
                title = "Widget für den Startbildschirm",
                body = "Zeigt laufende Aufgaben des gewählten Boards. Größe 2×2 und 4×2.",
                status = "triage",
                createdAt = now - 7_200,
            ),
            KanbanTask(
                id = "t_todo",
                title = "Kanban-Board mobil neu gestalten",
                body = "Einspaltig mit Status-Chips, Wischen zwischen den Spalten und einem Sheet für Details.",
                status = "todo",
                assignee = "cody",
                priority = 2,
                createdAt = now - 3_600,
                commentCount = 2,
            ),
            KanbanTask(
                id = "t_ready",
                title = "Release-Notizen schreiben",
                status = "ready",
                assignee = "alfred",
                priority = 1,
                createdAt =
                    now - 900,
            ),
            KanbanTask(
                id = "t_run",
                title = "Posteingang-Zähler korrigieren",
                body = "Der Zähler bleibt nach dem Lesen stehen.",
                status = "running",
                assignee = "cody",
                priority = 2,
                createdAt = now - 1_800,
                startedAt = now - 720,
                currentRunStartedAt = now - 720,
                lastHeartbeatAt = now - 10,
                workerPid = 42,
            ),
            KanbanTask(
                id = "t_block",
                title = "Push über eigenen Server testen",
                body = "Zustellung bei gesperrtem Gerät prüfen.",
                status = "blocked",
                assignee = "alfred",
                priority = 3,
                createdAt = now - 86_400,
                latestSummary = "Zugang zum Testgerät fehlt",
            ),
            KanbanTask(
                id = "t_done",
                title = "Farbkontrast prüfen",
                status = "done",
                assignee = "cody",
                createdAt =
                    now - 172_800,
                latestSummary = "Alle Presets erreichen 4,5:1.",
            ),
            KanbanTask(id = "t_old", title = "Old task", status = "archived", createdAt = now - 864_000),
        )

    @Volatile
    var lastUpdate: UpdateTaskBody? = null

    fun statusOf(id: String) = tasks.first { it.id == id }.status

    private fun move(
        id: String,
        change: (KanbanTask) -> KanbanTask,
    ): KanbanTask {
        tasks = tasks.map { if (it.id == id) change(it) else it }
        return tasks.first { it.id == id }
    }

    private fun board(archived: Boolean) =
        KanbanBoardResponse(
            columns =
                (COLUMNS + if (archived) listOf("archived") else emptyList()).map { name ->
                    KanbanColumn(name = name, tasks = tasks.filter { it.status == name })
                },
            now = now,
        )

    val repository: KanbanRepository =
        mockk(relaxed = true) {
            coEvery { getBoards(any()) } returns
                NetworkResult.Success(
                    KanbanBoardsResponse(
                        boards =
                            listOf(
                                KanbanBoard(id = "homie", name = "Homie App", isCurrent = true),
                                KanbanBoard(id = "default", name = "Haushalt"),
                            ),
                        current = "homie",
                    ),
                )
            coEvery { getBoard(any(), any(), any(), any(), any()) } answers {
                NetworkResult.Success(board(secondArg()))
            }
            coEvery { getProjects() } returns NetworkResult.Success(KanbanProjectsResponse())
            coEvery { getOrchestration() } returns NetworkResult.Success(OrchestrationSettings())
            coEvery { getProfiles() } returns
                NetworkResult.Success(
                    KanbanProfilesResponse(
                        listOf(KanbanProfile("cody"), KanbanProfile("alfred"), KanbanProfile("licht")),
                    ),
                )
            coEvery { getTask(any(), any(), any(), any()) } answers {
                val task = tasks.first { it.id == firstArg<String>() }
                NetworkResult.Success(
                    KanbanTaskDetailResponse(
                        task = KanbanTaskFull(id = task.id, title = task.title, body = task.body, status = task.status),
                        events =
                            listOf(
                                KanbanDetailEvent(id = 1, kind = "created", createdAt = now - 1_800),
                                KanbanDetailEvent(id = 2, kind = "claimed", createdAt = now - 720),
                                KanbanDetailEvent(id = 3, kind = "commented", createdAt = now - 60),
                            ),
                    ),
                )
            }
            coEvery { updateTask(any(), any(), any()) } answers {
                val body = thirdArg<UpdateTaskBody>()
                lastUpdate = body
                NetworkResult.Success(
                    UpdateTaskResponse(
                        move(firstArg()) {
                            it.copy(
                                status = body.status ?: it.status,
                                assignee =
                                    body.assignee?.ifBlank { null } ?: it.assignee.takeIf { body.assignee == null },
                            )
                        },
                    ),
                )
            }
            coEvery { bulkTasks(any(), any()) } answers {
                val body = secondArg<BulkTasksBody>()
                body.ids.forEach { id ->
                    move(id) { it.copy(status = if (body.archive) "archived" else body.status ?: it.status) }
                }
                NetworkResult.Success(BulkTasksResponse(body.ids.map { BulkTaskResult(it, ok = true) }))
            }
        }

    private companion object {
        val COLUMNS = listOf("triage", "todo", "scheduled", "ready", "running", "blocked", "review", "done")
    }
}
