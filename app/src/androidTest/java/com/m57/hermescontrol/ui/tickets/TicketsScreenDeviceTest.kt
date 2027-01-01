package com.m57.hermescontrol.ui.tickets

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.model.TicketsOverviewResponse
import com.m57.hermescontrol.data.model.TicketsPullRequest
import com.m57.hermescontrol.data.model.TicketsSlotOccupant
import com.m57.hermescontrol.data.model.TicketsSlots
import com.m57.hermescontrol.data.model.TicketsThread
import com.m57.hermescontrol.data.model.TicketsTicket
import com.m57.hermescontrol.data.model.TicketsTicketDetail
import com.m57.hermescontrol.data.model.TicketsTicketDetailResponse
import com.m57.hermescontrol.data.remote.NetworkResult
import com.m57.hermescontrol.data.repository.TicketsRepository
import com.m57.hermescontrol.theme.HermesControlTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Device check for the read-only Tickets app (issue #187). */
@RunWith(AndroidJUnit4::class)
class TicketsScreenDeviceTest {
    @get:Rule
    val rule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private class FakeTicketsRepository : TicketsRepository {
        var overview: TicketsOverviewResponse = TicketsOverviewResponse()
        var detail: TicketsTicketDetailResponse = TicketsTicketDetailResponse()

        override suspend fun getOverview(project: String): NetworkResult<TicketsOverviewResponse> =
            NetworkResult.Success(overview)

        override suspend fun getTicketDetail(
            project: String,
            number: Int,
        ): NetworkResult<TicketsTicketDetailResponse> = NetworkResult.Success(detail)
    }

    @Test
    fun listShowsOverCapacitySlotsAndUnknownValues() {
        val repository = FakeTicketsRepository()
        repository.overview =
            TicketsOverviewResponse(
                project = "homie",
                t3Available = true,
                slots =
                    TicketsSlots(
                        max = 3,
                        used = 4,
                        occupiedBy = listOf(TicketsSlotOccupant(ticket = "homie#169", status = "running")),
                    ),
                tickets =
                    listOf(
                        TicketsTicket(
                            number = 169,
                            title = "Resume at first unread",
                            phase = "pr_open",
                            reason = "something_new",
                            assignees = listOf("0x21sh"),
                        ),
                        TicketsTicket(
                            number = 177,
                            title = "Unknown phase example",
                            phase = "future_phase",
                            reason = "weird_reason",
                        ),
                    ),
            )
        val viewModel = TicketsViewModel(repository)
        rule.setContent {
            HermesControlTheme {
                TicketsScreen(onBack = {}, viewModel = viewModel)
            }
        }
        rule.waitUntil(10_000) { viewModel.uiState.value.overview != null }
        rule.waitForIdle()

        rule.onNodeWithText(context.getString(R.string.tickets_slots_count, 4, 3)).assertIsDisplayed()
        rule.onNodeWithTag("tickets_slots_card").performClick()
        rule.onNodeWithText("homie#169").assertIsDisplayed()
        rule.onNodeWithTag("tickets_slots_dialog_close").performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("tickets_list").performScrollToNode(hasText("Unknown phase example"))
        rule.onNodeWithText("Unknown phase example").assertIsDisplayed()
    }

    @Test
    fun detailShowsIssuePullRequestAndThreadLinks() {
        val repository = FakeTicketsRepository()
        repository.detail =
            TicketsTicketDetailResponse(
                project = "homie",
                t3Available = true,
                ticket =
                    TicketsTicketDetail(
                        number = 169,
                        title = "Detail ticket",
                        url = "https://github.com/0x21sh/homie/issues/169",
                        author = "0x21sh",
                        assignees = listOf("0x21sh"),
                        labels = listOf("ux"),
                        phase = "pr_open",
                        reason = "ci_running",
                        pullRequests =
                            listOf(
                                TicketsPullRequest(
                                    number = 182,
                                    url = "https://github.com/0x21sh/homie/pull/182",
                                    draft = false,
                                    ci = "running",
                                ),
                            ),
                        thread =
                            TicketsThread(
                                id = "thr_1",
                                status = "waiting",
                                model = "opus",
                                link = "https://app.t3.codes/t/1",
                                updatedAt = "2027-01-01T20:30:00Z",
                            ),
                        body = "Detail body text",
                    ),
            )
        val opened = mutableListOf<String>()
        val viewModel = TicketDetailViewModel("homie", 169, repository)
        rule.setContent {
            HermesControlTheme {
                TicketsDetailScreen(
                    project = "homie",
                    number = 169,
                    onBack = {},
                    viewModel = viewModel,
                    openUrl = { opened += it },
                )
            }
        }
        rule.waitUntil(10_000) { viewModel.uiState.value.detail != null }
        rule.waitForIdle()

        rule.onNodeWithTag("tickets_open_issue").performClick()
        rule.onNodeWithTag("tickets_detail_list").performScrollToNode(hasTestTag("tickets_open_thread"))
        rule.onNodeWithTag("tickets_open_thread").performClick()
        rule.onNodeWithTag("tickets_detail_list").performScrollToNode(hasTestTag("tickets_open_pr_182"))
        rule.onNodeWithTag("tickets_open_pr_182").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("tickets_detail_list").performScrollToNode(hasText("Detail body text"))
        rule.onNodeWithText("Detail body text").assertIsDisplayed()

        assertEquals(
            listOf(
                "https://github.com/0x21sh/homie/issues/169",
                "https://app.t3.codes/t/1",
                "https://github.com/0x21sh/homie/pull/182",
            ),
            opened,
        )
    }
}
