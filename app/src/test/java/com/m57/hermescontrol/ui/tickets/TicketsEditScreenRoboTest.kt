package com.m57.hermescontrol.ui.tickets

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.m57.hermescontrol.data.model.TicketsCreateResponse
import com.m57.hermescontrol.data.model.TicketsDraftResponse
import com.m57.hermescontrol.data.model.TicketsOverviewResponse
import com.m57.hermescontrol.data.model.TicketsProjectsResponse
import com.m57.hermescontrol.data.model.TicketsThread
import com.m57.hermescontrol.data.model.TicketsTicketDetail
import com.m57.hermescontrol.data.model.TicketsTicketDetailResponse
import com.m57.hermescontrol.data.model.TicketsWriteResponse
import com.m57.hermescontrol.data.remote.NetworkResult
import com.m57.hermescontrol.data.repository.TicketsRepository
import com.m57.hermescontrol.theme.HermesControlTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class, qualifiers = "de-w411dp-h891dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TicketsEditScreenRoboTest {
    @get:Rule
    val rule = createComposeRule()

    private class FakeRepository : TicketsRepository {
        var ticket =
            TicketsTicketDetail(
                number = 7,
                title = "Old title",
                body = "Old body",
                labels = listOf("bug"),
                phase = "open",
                thread = TicketsThread(id = "thr_1", status = "running"),
            )
        val edits = mutableListOf<List<String>>()
        val messages = mutableListOf<String>()

        override suspend fun getProjects(): NetworkResult<TicketsProjectsResponse> =
            NetworkResult.Success(TicketsProjectsResponse())

        override suspend fun getOverview(project: String): NetworkResult<TicketsOverviewResponse> =
            NetworkResult.Success(TicketsOverviewResponse())

        override suspend fun getTicketDetail(
            project: String,
            number: Int,
        ): NetworkResult<TicketsTicketDetailResponse> =
            NetworkResult.Success(TicketsTicketDetailResponse(project = project, ticket = ticket))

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

        override suspend fun mergeTicket(
            project: String,
            number: Int,
        ): NetworkResult<TicketsWriteResponse> = error("not used")

        override suspend fun sendMessage(
            project: String,
            number: Int,
            text: String,
        ): NetworkResult<TicketsWriteResponse> {
            messages += text
            return NetworkResult.Success(TicketsWriteResponse(1))
        }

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

        override suspend fun editTicket(
            project: String,
            number: Int,
            title: String,
            body: String,
            labels: List<String>,
        ): NetworkResult<TicketsWriteResponse> {
            edits += listOf(title, body, labels.joinToString(","))
            ticket = ticket.copy(title = title, body = body, labels = labels)
            return NetworkResult.Success(TicketsWriteResponse(1))
        }
    }

    @Test
    fun editFormPrefillsSavesReturnsToDetailAndKeepsThreadUntouched() {
        ApplicationProvider.getApplicationContext<Application>()
        val repository = FakeRepository()
        val viewModel = TicketDetailViewModel("homie", 7, repository)
        rule.setContent {
            HermesControlTheme {
                TicketsDetailScreen(project = "homie", number = 7, onBack = {}, viewModel = viewModel)
            }
        }
        rule.waitUntil(5_000) { viewModel.uiState.value.detail != null }
        rule.waitForIdle()

        rule.onNodeWithTag("tickets_edit").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("tickets_edit_title").assertIsDisplayed().assertTextContains("Old title")
        rule.onNodeWithTag("tickets_edit_body").assertIsDisplayed().assertTextContains("Old body")
        rule.onNodeWithTag("tickets_edit_labels").assertIsDisplayed().assertTextContains("bug")
        rule.onNodeWithTag("tickets_edit_agent_hint").assertIsDisplayed()

        rule.onNodeWithTag("tickets_edit_title").performTextReplacement("  New title  ")
        rule.onNodeWithTag("tickets_edit_body").performTextReplacement("New body")
        rule.onNodeWithTag("tickets_edit_labels").performTextReplacement("bug, enhancement, bug")
        rule.onNodeWithTag("tickets_edit_save").performClick()
        rule.waitUntil(5_000) { repository.edits.size == 1 && viewModel.uiState.value.edit == null }
        rule.waitForIdle()

        assertEquals(listOf(listOf("New title", "New body", "bug,enhancement")), repository.edits)
        assertEquals(emptyList<String>(), repository.messages)
        assertEquals(
            TicketsAction.EDIT,
            viewModel.uiState.value.notice
                ?.action,
        )
        rule.onNodeWithText("New title").assertIsDisplayed()
    }

    @Test
    fun editFormBlocksBlankInput() {
        ApplicationProvider.getApplicationContext<Application>()
        val repository = FakeRepository()
        val viewModel = TicketDetailViewModel("homie", 7, repository)
        rule.setContent {
            HermesControlTheme {
                TicketsDetailScreen(project = "homie", number = 7, onBack = {}, viewModel = viewModel)
            }
        }
        rule.waitUntil(5_000) { viewModel.uiState.value.detail != null }
        rule.waitForIdle()

        rule.onNodeWithTag("tickets_edit").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("tickets_edit_title").performTextReplacement("   ")
        rule.onNodeWithTag("tickets_edit_save").assertIsNotEnabled()
        rule.onNodeWithTag("tickets_edit_title").performTextReplacement("New title")
        rule.onNodeWithTag("tickets_edit_body").performTextReplacement("  ")
        rule.onNodeWithTag("tickets_edit_save").assertIsNotEnabled()
        assertFalse(
            viewModel.uiState.value.edit!!
                .canSave,
        )
    }
}
