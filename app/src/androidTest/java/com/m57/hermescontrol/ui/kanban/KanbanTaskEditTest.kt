package com.m57.hermescontrol.ui.kanban

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.MediumTest
import androidx.test.platform.app.InstrumentationRegistry
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.model.KanbanBoardResponse
import com.m57.hermescontrol.data.model.KanbanProfilesResponse
import com.m57.hermescontrol.data.model.KanbanTaskDetailResponse
import com.m57.hermescontrol.data.model.KanbanTaskFull
import com.m57.hermescontrol.data.model.TaskLinkResponse
import com.m57.hermescontrol.data.model.TaskLinks
import com.m57.hermescontrol.data.model.UpdateTaskBody
import com.m57.hermescontrol.data.model.UpdateTaskResponse
import com.m57.hermescontrol.data.model.WorkerLog
import com.m57.hermescontrol.data.remote.NetworkResult
import com.m57.hermescontrol.data.repository.KanbanRepository
import com.m57.hermescontrol.data.ws.KanbanEventsClient
import com.m57.hermescontrol.theme.HermesControlTheme
import io.mockk.coEvery
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Ticket detail: inline editors for title, priority, workspace/skills/goal mode and parent removal. */
@RunWith(AndroidJUnit4::class)
@MediumTest
class KanbanTaskEditTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun text(id: Int) = context.getString(id)

    private var task =
        KanbanTaskFull(
            id = "t_1",
            title = "Alter Titel",
            status = "todo",
            priority = 1,
            workspaceKind = "scratch",
            skills = listOf("git"),
            goalMode = false,
        )
    private var links = TaskLinks(parents = listOf("t_parent"))
    private var lastUpdate: UpdateTaskBody? = null
    private var unlinkedParent: String? = null
    private lateinit var viewModel: KanbanTaskViewModel

    private fun open() {
        val repository = mockk<KanbanRepository>(relaxed = true)
        coEvery { repository.getBoard(any(), any(), any(), any(), any()) } returns
            NetworkResult.Success(KanbanBoardResponse(authorizedLatestEventId = 42L))
        coEvery { repository.getProfiles() } returns NetworkResult.Success(KanbanProfilesResponse(emptyList()))
        coEvery { repository.getTask("t_1", "dev", any(), any()) } answers {
            NetworkResult.Success(KanbanTaskDetailResponse(task = task, links = links))
        }
        coEvery { repository.getTaskLog("t_1", "dev", any()) } returns NetworkResult.Success(WorkerLog(taskId = "t_1"))
        coEvery { repository.updateTask("t_1", "dev", any()) } answers {
            val body = thirdArg<UpdateTaskBody>()
            lastUpdate = body
            if (body.title != null) task = task.copy(title = body.title)
            if (body.priority != null) task = task.copy(priority = body.priority)
            NetworkResult.Success(UpdateTaskResponse(task = null))
        }
        coEvery { repository.deleteTaskLink("dev", "t_parent", "t_1") } answers {
            unlinkedParent = "t_parent"
            links = links.copy(parents = links.parents - "t_parent")
            NetworkResult.Success(TaskLinkResponse(ok = true))
        }
        viewModel =
            KanbanTaskViewModel(
                repository = repository,
                eventsClientProvider = { mockk<KanbanEventsClient>(relaxed = true) },
                enableFallbackPolling = false,
            )
        rule.setContent {
            HermesControlTheme {
                KanbanTaskScreen(boardSlug = "dev", taskId = "t_1", onBack = {}, viewModel = viewModel)
            }
        }
        rule.waitUntil(WAIT_MS) { viewModel.uiState.value.detail != null }
        rule.waitForIdle()
    }

    @Test
    fun testEditTitleChangesHeader() {
        open()
        rule.onNodeWithTag("kanban_title_edit_button").performClick()
        rule.onNodeWithTag("kanban_title_field").performTextReplacement("   ")
        rule.onNodeWithTag("kanban_title_save").assertIsNotEnabled()
        rule.onNodeWithTag("kanban_title_field").performTextReplacement("Neuer Titel")
        rule.onNodeWithTag("kanban_title_save").performClick()
        rule.waitUntil(WAIT_MS) {
            viewModel.uiState.value.detail
                ?.task
                ?.title == "Neuer Titel"
        }
        rule.waitForIdle()

        assertEquals("Neuer Titel", lastUpdate?.title)
        rule.onNodeWithText("Neuer Titel").assertIsDisplayed()
    }

    @Test
    fun testPriorityChipsSavePriority() {
        open()
        rule.onNodeWithTag("kanban_detail_priority").assertIsDisplayed()
        rule.onNodeWithText(text(R.string.kanban_priority_urgent)).performClick()
        rule.waitUntil(WAIT_MS) { lastUpdate?.priority == 3 }
        rule.waitForIdle()

        assertEquals(
            3,
            viewModel.uiState.value.detail
                ?.task
                ?.priority,
        )
    }

    @Test
    fun testOptionsSectionEditsWorkspaceSkillsGoalMode() {
        open()
        rule.onNodeWithTag("kanban_task_overview_list").performScrollToNode(hasTestTag("kanban_detail_advanced_toggle"))
        rule.onNodeWithTag("kanban_detail_advanced_toggle").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("kanban_detail_workspace_kind_dir").performClick()
        rule.onNodeWithTag("kanban_detail_workspace_path").performTextInput("/srv/work")
        rule.onNodeWithTag("kanban_detail_skills").performTextReplacement("git, tests")
        rule.onNodeWithTag("kanban_detail_goal_mode").performSemanticsAction(SemanticsActions.OnClick)
        rule.onNodeWithTag("kanban_detail_goal_mode").assertIsOn()
        rule.onNodeWithTag("kanban_task_overview_list").performScrollToNode(hasTestTag("kanban_detail_options_save"))
        rule.onNodeWithTag("kanban_detail_options_save").performClick()
        rule.waitUntil(WAIT_MS) { lastUpdate?.workspaceKind != null }
        rule.waitForIdle()

        val patch = lastUpdate!!
        assertEquals("dir", patch.workspaceKind)
        assertEquals("/srv/work", patch.workspacePath)
        assertEquals(listOf("git", "tests"), patch.skills)
        assertEquals(true, patch.goalMode)
    }

    @Test
    fun testParentChipCanBeRemovedAfterConfirmation() {
        open()
        rule
            .onNodeWithTag("kanban_task_overview_list")
            .performScrollToNode(hasTestTag("kanban_remove_parent_t_parent"))
        rule.onNodeWithTag("kanban_remove_parent_t_parent").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        assertNotNull(rule.onNodeWithText(text(R.string.kanban_remove_parent_title)).fetchSemanticsNode())
        rule.onNodeWithTag("kanban_remove_parent_confirm_button").performClick()
        rule.waitUntil(WAIT_MS) { unlinkedParent != null }
        rule.waitUntil(WAIT_MS) {
            viewModel.uiState.value.detail
                ?.links
                ?.parents
                ?.isEmpty() == true
        }
        rule.waitForIdle()

        assertEquals("t_parent", unlinkedParent)
        rule.onNodeWithTag("kanban_remove_parent_t_parent").assertDoesNotExist()
        assertNull(
            viewModel.uiState.value.toastMessage
                ?.takeIf { it.contains("Failed") },
        )
    }

    @Test
    fun testTitleDialogKeepsOldTitleWhenCancelled() {
        open()
        rule.onNodeWithTag("kanban_title_edit_button").performClick()
        rule.onNodeWithTag("kanban_title_field").performTextClearance()
        rule.onNodeWithTag("kanban_title_field").performTextInput("Verworfen")
        rule.onNodeWithTag("kanban_title_cancel").performClick()
        rule.waitForIdle()

        assertNull(lastUpdate)
        assertEquals(
            "Alter Titel",
            viewModel.uiState.value.detail
                ?.task
                ?.title,
        )
    }

    private companion object {
        const val WAIT_MS = 8_000L
    }
}
