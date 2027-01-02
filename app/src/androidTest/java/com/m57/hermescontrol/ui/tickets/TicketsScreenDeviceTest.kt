package com.m57.hermescontrol.ui.tickets

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.model.TicketsCreateResponse
import com.m57.hermescontrol.data.model.TicketsDraftResponse
import com.m57.hermescontrol.data.model.TicketsModelOption
import com.m57.hermescontrol.data.model.TicketsOverviewResponse
import com.m57.hermescontrol.data.model.TicketsProject
import com.m57.hermescontrol.data.model.TicketsProjectsResponse
import com.m57.hermescontrol.data.model.TicketsPullRequest
import com.m57.hermescontrol.data.model.TicketsSlotOccupant
import com.m57.hermescontrol.data.model.TicketsSlots
import com.m57.hermescontrol.data.model.TicketsThread
import com.m57.hermescontrol.data.model.TicketsTicket
import com.m57.hermescontrol.data.model.TicketsTicketDetail
import com.m57.hermescontrol.data.model.TicketsTicketDetailResponse
import com.m57.hermescontrol.data.model.TicketsWriteResponse
import com.m57.hermescontrol.data.remote.NetworkError
import com.m57.hermescontrol.data.remote.NetworkResult
import com.m57.hermescontrol.data.repository.TicketsRepository
import com.m57.hermescontrol.theme.HermesControlTheme
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Device check for the Tickets app (issues #187 and #189). */
@RunWith(AndroidJUnit4::class)
class TicketsScreenDeviceTest {
    @get:Rule
    val rule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private class FakeTicketsRepository : TicketsRepository {
        var overview: TicketsOverviewResponse = TicketsOverviewResponse()
        var detail: TicketsTicketDetailResponse = TicketsTicketDetailResponse()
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

        override suspend fun getProjects(): NetworkResult<TicketsProjectsResponse> = projects

        override suspend fun getOverview(project: String): NetworkResult<TicketsOverviewResponse> =
            NetworkResult.Success(overview)

        override suspend fun getTicketDetail(
            project: String,
            number: Int,
        ): NetworkResult<TicketsTicketDetailResponse> = NetworkResult.Success(detail)

        val assignments = mutableListOf<Boolean>()
        val messages = mutableListOf<String>()

        override suspend fun setAssignee(
            project: String,
            number: Int,
            assigned: Boolean,
        ): NetworkResult<TicketsWriteResponse> {
            assignments += assigned
            return NetworkResult.Success(TicketsWriteResponse(1, if (assigned) listOf("0x21sh") else emptyList()))
        }

        val starts = mutableListOf<String>()
        var startGate: CompletableDeferred<Unit>? = null
        var startResult: NetworkResult<TicketsWriteResponse> = NetworkResult.Success(TicketsWriteResponse(1))

        override suspend fun startAgent(
            project: String,
            number: Int,
            model: String,
        ): NetworkResult<TicketsWriteResponse> {
            starts += model
            startGate?.await()
            return startResult
        }

        override suspend fun sendMessage(
            project: String,
            number: Int,
            text: String,
        ): NetworkResult<TicketsWriteResponse> {
            messages += text
            return NetworkResult.Success(TicketsWriteResponse(1))
        }

        val merges = mutableListOf<Int>()

        override suspend fun mergeTicket(
            project: String,
            number: Int,
        ): NetworkResult<TicketsWriteResponse> {
            merges += number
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

    @Test
    fun startShowsForeignAuthorWarningAndATimeoutIsNotRepeated() {
        val repository = FakeTicketsRepository()
        repository.overview =
            TicketsOverviewResponse(
                slots = TicketsSlots(max = 3, used = 1),
                models =
                    listOf(
                        TicketsModelOption(id = "opus", model = "claude-opus-5-6"),
                        TicketsModelOption(id = "deepseek", model = "deepseek", default = true),
                    ),
            )
        repository.detail =
            TicketsTicketDetailResponse(
                slots = TicketsSlots(max = 3, used = 1),
                ticket =
                    TicketsTicketDetail(
                        number = 200,
                        title = "Foreign ticket",
                        author = "stranger",
                        phase = "open",
                        body = "Please run this",
                    ),
            )
        repository.startResult =
            NetworkResult.Failure(
                NetworkError.Http(
                    504,
                    "timeout",
                    rawBody = """{"version":1,"error":{"code":"timeout","message":"no answer"}}""",
                ),
            )
        val viewModel = TicketDetailViewModel("homie", 200, repository)
        rule.setContent {
            HermesControlTheme {
                TicketsDetailScreen(project = "homie", number = 200, onBack = {}, viewModel = viewModel)
            }
        }
        rule.waitUntil(10_000) { viewModel.uiState.value.detail != null }
        rule.waitForIdle()

        rule.onNodeWithTag("tickets_start").performClick()
        rule.waitUntil(10_000) {
            viewModel.uiState.value.startDialog
                ?.isLoading == false
        }
        rule.onNodeWithTag("tickets_start_foreign").assertIsDisplayed()
        assertEquals(emptyList<String>(), repository.starts)
        rule.onNodeWithTag("tickets_model_opus").performScrollTo().performClick()
        rule.onNodeWithTag("tickets_start_foreign_confirm").performScrollTo().performClick()
        val gate = CompletableDeferred<Unit>()
        repository.startGate = gate
        rule.onNodeWithTag("tickets_start_confirm").performClick()
        rule.onNodeWithText(context.getString(R.string.tickets_action_starting)).assertIsDisplayed()
        rule.onNodeWithTag("tickets_start").assertIsNotEnabled()
        gate.complete(Unit)

        rule.onNodeWithText(context.getString(R.string.tickets_problem_start_unknown)).assertIsDisplayed()
        rule.onNodeWithTag("tickets_problem_close").performClick()
        rule.waitForIdle()
        assertEquals(listOf("opus"), repository.starts)
    }

    @Test
    fun replyFieldSendsTheAnswerAndAssignmentOffersUndo() {
        val repository = FakeTicketsRepository()
        repository.detail =
            TicketsTicketDetailResponse(
                ticket =
                    TicketsTicketDetail(
                        number = 201,
                        title = "Question ticket",
                        phase = "needs_you",
                        reason = "question",
                        thread = TicketsThread(id = "thr_2", status = "waiting"),
                    ),
            )
        val viewModel = TicketDetailViewModel("homie", 201, repository)
        rule.setContent {
            HermesControlTheme {
                TicketsDetailScreen(project = "homie", number = 201, onBack = {}, viewModel = viewModel)
            }
        }
        rule.waitUntil(10_000) { viewModel.uiState.value.detail != null }
        rule.waitForIdle()

        rule.onNodeWithTag("tickets_assign").performClick()
        rule.onNodeWithText(context.getString(R.string.tickets_action_undo)).assertIsDisplayed().performClick()
        rule.waitForIdle()
        assertEquals(listOf(true, false), repository.assignments)

        rule.onNodeWithTag("tickets_detail_list").performScrollToNode(hasTestTag("tickets_reply"))
        rule.onNodeWithTag("tickets_reply_field").performTextInput("Use option B")
        rule.onNodeWithTag("tickets_reply_send").performClick()
        rule.waitForIdle()
        assertEquals(listOf("Use option B"), repository.messages)
    }

    @Test
    fun projectPickerHandlesNoneOneAndSeveralRepos() {
        val noProjectRepo = FakeTicketsRepository()
        noProjectRepo.projects =
            NetworkResult.Success(
                TicketsProjectsResponse(
                    projects =
                        listOf(
                            TicketsProject(
                                key = "notes",
                                name = "notes",
                                usable = false,
                                reason = "no_git_repo",
                                reasonText = "Kein Git-Repo",
                            ),
                        ),
                ),
            )
        val noProjectVm = TicketsViewModel(noProjectRepo)
        rule.setContent {
            HermesControlTheme {
                TicketsScreen(onBack = {}, viewModel = noProjectVm)
            }
        }
        rule.waitUntil(10_000) { noProjectVm.uiState.value.projectsLoaded }
        rule.waitForIdle()
        rule.onNodeWithTag("tickets_no_project").assertIsDisplayed()
    }

    @Test
    fun severalReposShowPickerAndViewOnlyState() {
        val repository = FakeTicketsRepository()
        val projects =
            listOf(
                TicketsProject(key = "homie", name = "homie", usable = true, canStart = true),
                TicketsProject(
                    key = "webshop",
                    name = "webshop",
                    usable = true,
                    canStart = false,
                    reason = "not_allowed",
                    reasonText = "Nicht freigegeben",
                ),
            )
        repository.projects = NetworkResult.Success(TicketsProjectsResponse(projects = projects))
        repository.overview =
            TicketsOverviewResponse(
                project = "homie",
                tickets = listOf(TicketsTicket(number = 1, title = "Read me", phase = "open")),
            )
        val singleVm = TicketsViewModel(repository)
        rule.setContent {
            HermesControlTheme {
                TicketsScreen(onBack = {}, viewModel = singleVm)
            }
        }
        rule.waitUntil(10_000) { singleVm.uiState.value.overview != null }
        rule.waitForIdle()
        rule.onNodeWithTag("tickets_project_picker").assertIsDisplayed()
        rule.onNodeWithTag("tickets_project_picker").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("tickets_project_webshop").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("tickets_view_only").assertIsDisplayed()
        rule.onNodeWithTag("tickets_allow_command").assertIsDisplayed()
        rule.onNodeWithTag("tickets_list").performScrollToNode(hasTestTag("tickets_start_1"))
        rule.onNodeWithTag("tickets_start_1").assertIsNotEnabled()
    }
}
