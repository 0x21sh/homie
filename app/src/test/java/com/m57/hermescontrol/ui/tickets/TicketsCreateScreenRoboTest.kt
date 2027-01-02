package com.m57.hermescontrol.ui.tickets

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.m57.hermescontrol.data.model.TicketsCreateResponse
import com.m57.hermescontrol.data.model.TicketsDraft
import com.m57.hermescontrol.data.model.TicketsDraftResponse
import com.m57.hermescontrol.data.model.TicketsOverviewResponse
import com.m57.hermescontrol.data.model.TicketsProjectsResponse
import com.m57.hermescontrol.data.model.TicketsTicketDetailResponse
import com.m57.hermescontrol.data.model.TicketsWriteResponse
import com.m57.hermescontrol.data.remote.NetworkResult
import com.m57.hermescontrol.data.repository.TicketsRepository
import com.m57.hermescontrol.theme.HermesControlTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class, qualifiers = "de-w411dp-h891dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TicketsCreateScreenRoboTest {
    @get:Rule
    val rule = createComposeRule()

    private class FakeRepository : TicketsRepository {
        val created = mutableListOf<List<String>>()

        override suspend fun getProjects(): NetworkResult<TicketsProjectsResponse> =
            NetworkResult.Success(TicketsProjectsResponse())

        override suspend fun getOverview(project: String): NetworkResult<TicketsOverviewResponse> =
            NetworkResult.Success(TicketsOverviewResponse())

        override suspend fun getTicketDetail(
            project: String,
            number: Int,
        ): NetworkResult<TicketsTicketDetailResponse> = NetworkResult.Success(TicketsTicketDetailResponse())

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
        ): NetworkResult<TicketsDraftResponse> =
            NetworkResult.Success(
                TicketsDraftResponse(
                    draft = TicketsDraft(title = "Draft title", body = "## Goal\n\nBody", labels = listOf("bug")),
                ),
            )

        override suspend fun createTicket(
            project: String,
            title: String,
            body: String,
            labels: List<String>,
        ): NetworkResult<TicketsCreateResponse> {
            created += listOf(title, body, labels.joinToString(","))
            return NetworkResult.Success(
                TicketsCreateResponse(number = 205, url = "https://github.com/0x21sh/homie/issues/205"),
            )
        }
    }

    @Test
    fun noteToDraftReviewAndCreateFlow() {
        ApplicationProvider.getApplicationContext<Application>()
        val repository = FakeRepository()
        val viewModel = TicketsCreateViewModel("homie", repository)
        var opened: Int? = null
        rule.setContent {
            HermesControlTheme {
                TicketsCreateScreen(
                    onBack = {},
                    onOpenTicket = { opened = it },
                    viewModel = viewModel,
                    openUrlHandler = {},
                )
            }
        }

        rule.onNodeWithTag("tickets_create_note").performTextInput("Bitte Ticket anlegen")
        rule.onNodeWithTag("tickets_create_draft").performClick()
        rule.waitUntil(5_000) { viewModel.uiState.value.stage == TicketsCreateStage.REVIEW }
        rule.waitForIdle()

        rule.onNodeWithTag("tickets_create_title").assertIsDisplayed()
        rule.onNodeWithTag("tickets_create_body").assertIsDisplayed()
        rule.onNodeWithTag("tickets_create_create").performClick()
        rule.waitUntil(5_000) { viewModel.uiState.value.stage == TicketsCreateStage.CREATED }
        rule.waitForIdle()

        rule.onNodeWithTag("tickets_create_created").assertIsDisplayed()
        assertEquals(listOf(listOf("Draft title", "## Goal\n\nBody", "bug")), repository.created)
        rule.onNodeWithTag("tickets_create_open_ticket").performClick()
        assertEquals(205, opened)
    }
}
