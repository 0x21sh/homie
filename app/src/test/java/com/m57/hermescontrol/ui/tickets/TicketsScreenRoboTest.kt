package com.m57.hermescontrol.ui.tickets

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.model.TicketsCheckItem
import com.m57.hermescontrol.data.model.TicketsCheckResponse
import com.m57.hermescontrol.data.model.TicketsCreateResponse
import com.m57.hermescontrol.data.model.TicketsDraftResponse
import com.m57.hermescontrol.data.model.TicketsMessage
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class, qualifiers = "de-w411dp-h891dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TicketsScreenRoboTest {
    @get:Rule
    val rule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private class FakeTicketsRepository : TicketsRepository {
        var checkProvider: () -> NetworkResult<TicketsCheckResponse> = {
            NetworkResult.Success(TicketsCheckResponse(ok = true))
        }
        var overviewProvider: () -> NetworkResult<TicketsOverviewResponse> = {
            NetworkResult.Success(TicketsOverviewResponse())
        }
        var detailProvider: () -> NetworkResult<TicketsTicketDetailResponse> = {
            NetworkResult.Success(TicketsTicketDetailResponse())
        }

        var projectsProvider: () -> NetworkResult<TicketsProjectsResponse> = {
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
        }

        val merges = mutableListOf<Int>()

        override suspend fun getProjects(): NetworkResult<TicketsProjectsResponse> = projectsProvider()

        override suspend fun getCheck(): NetworkResult<TicketsCheckResponse> = checkProvider()

        override suspend fun getOverview(project: String): NetworkResult<TicketsOverviewResponse> = overviewProvider()

        override suspend fun getTicketDetail(
            project: String,
            number: Int,
        ): NetworkResult<TicketsTicketDetailResponse> = detailProvider()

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

    private fun showList(
        overview: TicketsOverviewResponse,
        repository: FakeTicketsRepository = FakeTicketsRepository(),
        projects: List<TicketsProject>? = null,
    ): TicketsViewModel {
        repository.overviewProvider = { NetworkResult.Success(overview) }
        if (projects != null) {
            repository.projectsProvider = { NetworkResult.Success(TicketsProjectsResponse(projects = projects)) }
        }
        val viewModel = TicketsViewModel(repository)
        rule.setContent {
            HermesControlTheme {
                TicketsScreen(onBack = {}, viewModel = viewModel)
            }
        }
        rule.waitUntil(5_000) { viewModel.uiState.value.overview != null }
        rule.waitForIdle()
        return viewModel
    }

    @Test
    fun newTicketEntryPointIsAlwaysInTheTopBar() {
        showList(TicketsOverviewResponse(project = "homie"))
        rule.onNodeWithTag("tickets_new_ticket").assertIsDisplayed()
    }

    @Test
    fun overCapacitySlotsAndUnknownPhaseReasonRenderWithoutCrash() {
        showList(
            TicketsOverviewResponse(
                project = "homie",
                generatedAt = "2027-01-01T21:08:13Z",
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
                        ),
                        TicketsTicket(
                            number = 172,
                            title = "Unknown phase ticket",
                            phase = "future_phase",
                            reason = "weird_reason",
                        ),
                    ),
            ),
        )

        rule.onNodeWithText(context.getString(R.string.tickets_slots_count, 4, 3)).assertIsDisplayed()
        rule.onNodeWithTag("tickets_slots_card").performClick()
        rule.onNodeWithText("homie#169").assertIsDisplayed()
        rule.onNodeWithTag("tickets_slots_dialog_close").performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("tickets_list").performScrollToNode(hasText("Resume at first unread"))
        rule.onAllNodesWithText(context.getString(R.string.tickets_reason_unknown)).onFirst().assertIsDisplayed()
        rule.onNodeWithTag("tickets_list").performScrollToNode(hasText("Unknown phase ticket"))
        rule.onNodeWithText("Unknown phase ticket").assertIsDisplayed()
    }

    @Test
    fun mineFilterShowsOnlyMyTickets() {
        showList(
            TicketsOverviewResponse(
                project = "homie",
                t3Available = true,
                viewer = "0x21sh",
                slots = TicketsSlots(max = 3, used = 0),
                tickets =
                    listOf(
                        TicketsTicket(
                            number = 169,
                            title = "My ticket",
                            phase = "open",
                            assignees = listOf("0x21sh"),
                        ),
                        TicketsTicket(
                            number = 170,
                            title = "Other ticket",
                            phase = "open",
                        ),
                    ),
            ),
        )
        rule.onNodeWithTag("tickets_list").performScrollToNode(hasText("Other ticket"))
        rule.onNodeWithText("Other ticket").assertIsDisplayed()

        rule.onNodeWithTag("tickets_list").performScrollToNode(hasTestTag("tickets_filter_mine"))
        rule.onNodeWithTag("tickets_filter_mine").performClick()
        rule.waitForIdle()

        rule.onNodeWithText("Other ticket").assertDoesNotExist()
        rule.onNodeWithTag("tickets_list").performScrollToNode(hasText("My ticket"))
        rule.onNodeWithText("My ticket").assertIsDisplayed()
    }

    @Test
    fun pluginMissingIsShownAsItsOwnState() {
        val repository = FakeTicketsRepository()
        repository.overviewProvider = { NetworkResult.Failure(NetworkError.Http(404, "Not Found")) }
        val viewModel = TicketsViewModel(repository)
        rule.setContent {
            HermesControlTheme {
                TicketsScreen(onBack = {}, viewModel = viewModel)
            }
        }
        rule.waitUntil(5_000) { viewModel.uiState.value.failure != null }
        rule.waitForIdle()

        rule.onNodeWithTag("tickets_plugin_missing").assertIsDisplayed()
        rule.onNodeWithText(context.getString(R.string.tickets_plugin_missing_title)).assertIsDisplayed()
    }

    @Test
    fun t3OffKeepsTicketsButMarksAgentStatusUnknown() {
        showList(
            TicketsOverviewResponse(
                project = "homie",
                t3Available = false,
                slots = TicketsSlots(max = 3, used = null),
                tickets =
                    listOf(
                        TicketsTicket(
                            number = 169,
                            title = "Visible without T3",
                            phase = "unknown",
                            thread = TicketsThread(id = "thr_1", status = null, model = null, link = null),
                        ),
                    ),
            ),
        )
        rule.onNodeWithText(context.getString(R.string.tickets_t3_off)).assertIsDisplayed()
        rule.onNodeWithText("Visible without T3").assertIsDisplayed()
    }

    @Test
    fun doneGroupStartsCollapsedAndExpandsOnTap() {
        showList(
            TicketsOverviewResponse(
                project = "homie",
                t3Available = true,
                slots = TicketsSlots(max = 3, used = 0),
                tickets =
                    listOf(
                        TicketsTicket(
                            number = 150,
                            title = "Old done ticket",
                            phase = "done",
                            updatedAt = "2027-01-01T10:00:00Z",
                        ),
                    ),
            ),
        )
        rule.onNodeWithText("Old done ticket").assertDoesNotExist()
        rule.onNodeWithText(context.getString(R.string.tickets_phase_done)).performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Old done ticket").assertIsDisplayed()
    }

    @Test
    fun devUnreachableKeepsLastStateAndShowsItsTime() {
        val generatedAt = "2027-01-01T21:08:13Z"
        val repository = FakeTicketsRepository()
        var fail = false
        repository.overviewProvider = {
            if (fail) {
                NetworkResult.Failure(
                    NetworkError.Http(
                        503,
                        "unavailable",
                        rawBody = """{"version":1,"error":{"code":"dev_unreachable","message":"ssh failed"}}""",
                    ),
                )
            } else {
                NetworkResult.Success(
                    TicketsOverviewResponse(
                        project = "homie",
                        generatedAt = generatedAt,
                        t3Available = true,
                        slots = TicketsSlots(max = 3, used = 1),
                        tickets =
                            listOf(
                                TicketsTicket(
                                    number = 169,
                                    title = "Last known ticket",
                                    phase = "pr_open",
                                ),
                            ),
                    ),
                )
            }
        }
        val viewModel = TicketsViewModel(repository)
        rule.setContent {
            HermesControlTheme {
                TicketsScreen(onBack = {}, viewModel = viewModel)
            }
        }
        rule.waitUntil(5_000) { viewModel.uiState.value.overview != null }
        rule.waitForIdle()
        rule.onNodeWithText("Last known ticket").assertIsDisplayed()

        fail = true
        rule.onNodeWithTag("refresh_button").performClick()
        rule.waitUntil(5_000) {
            viewModel.uiState.value.failure is TicketsFailure.DevUnreachable
        }
        rule.waitForIdle()

        val time = formatTicketTime(parseTicketInstantMillis(generatedAt)!!)
        rule.onNodeWithText(context.getString(R.string.tickets_stale_banner, time)).assertIsDisplayed()
        rule.onNodeWithText("Last known ticket").assertIsDisplayed()
    }

    @Test
    fun detailOpensIssuePullRequestAndThreadLinks() {
        val repository = FakeTicketsRepository()
        val opened = mutableListOf<String>()
        repository.detailProvider = {
            NetworkResult.Success(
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
                    messages = listOf(TicketsMessage(role = "assistant", text = "Agent says hi")),
                ),
            )
        }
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
        rule.waitUntil(5_000) { viewModel.uiState.value.detail != null }
        rule.waitForIdle()

        rule.onNodeWithTag("tickets_merge").assertDoesNotExist()
        rule.onNodeWithTag("tickets_open_issue").performClick()
        rule.onNodeWithTag("tickets_detail_list").performScrollToNode(hasTestTag("tickets_open_thread"))
        rule.onNodeWithTag("tickets_open_thread").performClick()
        rule.onNodeWithTag("tickets_detail_list").performScrollToNode(hasTestTag("tickets_open_pr_182"))
        rule.onNodeWithTag("tickets_open_pr_182").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("tickets_detail_list").performScrollToNode(hasText("Detail body text"))
        rule.onNodeWithText("Detail body text").assertIsDisplayed()
        rule.onNodeWithTag("tickets_detail_list").performScrollToNode(hasText("Agent says hi"))
        rule.onNodeWithText("Agent says hi").assertIsDisplayed()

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
    fun detailMergeButtonConfirmsAndMergesAReadyPullRequest() {
        val repository = FakeTicketsRepository()
        repository.detailProvider = {
            NetworkResult.Success(
                TicketsTicketDetailResponse(
                    project = "homie",
                    ticket =
                        TicketsTicketDetail(
                            number = 169,
                            title = "Ready ticket",
                            url = "https://github.com/0x21sh/homie/issues/169",
                            phase = "pr_open",
                            reason = "ready",
                            pullRequests =
                                listOf(
                                    TicketsPullRequest(
                                        number = 182,
                                        url = "https://github.com/0x21sh/homie/pull/182",
                                        draft = false,
                                        ci = "passed",
                                    ),
                                ),
                        ),
                ),
            )
        }
        val viewModel = TicketDetailViewModel("homie", 169, repository)
        rule.setContent {
            HermesControlTheme {
                TicketsDetailScreen(project = "homie", number = 169, onBack = {}, viewModel = viewModel)
            }
        }
        rule.waitUntil(5_000) { viewModel.uiState.value.detail != null }
        rule.waitForIdle()

        rule.onNodeWithTag("tickets_merge").assertIsDisplayed()
        rule.onNodeWithTag("tickets_merge").performClick()
        rule.onNodeWithText(context.getString(R.string.tickets_merge_confirm_title, 182)).assertIsDisplayed()
        assertTrue(repository.merges.isEmpty())
        rule.onNodeWithTag("tickets_merge_cancel").performClick()
        rule.waitForIdle()
        assertTrue(repository.merges.isEmpty())

        rule.onNodeWithTag("tickets_merge").performClick()
        rule.onNodeWithTag("tickets_merge_confirm").performClick()
        rule.waitUntil(5_000) { repository.merges == listOf(169) }
        rule.waitForIdle()
        rule.waitUntil(5_000) { viewModel.uiState.value.writing == null }
    }

    @Test
    fun detailMergeButtonIsHiddenForADraftPullRequest() {
        val repository = FakeTicketsRepository()
        repository.detailProvider = {
            NetworkResult.Success(
                TicketsTicketDetailResponse(
                    project = "homie",
                    ticket =
                        TicketsTicketDetail(
                            number = 169,
                            title = "Not ready",
                            phase = "pr_open",
                            pullRequests =
                                listOf(
                                    TicketsPullRequest(number = 182, draft = true, ci = "passed"),
                                ),
                        ),
                ),
            )
        }
        val viewModel = TicketDetailViewModel("homie", 169, repository)
        rule.setContent {
            HermesControlTheme {
                TicketsDetailScreen(project = "homie", number = 169, onBack = {}, viewModel = viewModel)
            }
        }
        rule.waitUntil(5_000) { viewModel.uiState.value.detail != null }
        rule.waitForIdle()
        rule.onNodeWithTag("tickets_merge").assertDoesNotExist()
    }

    @Test
    fun detailT3OffShowsUnknownAgentStatus() {
        val repository = FakeTicketsRepository()
        repository.detailProvider = {
            NetworkResult.Success(
                TicketsTicketDetailResponse(
                    project = "homie",
                    t3Available = false,
                    ticket =
                        TicketsTicketDetail(
                            number = 169,
                            title = "Detail without T3",
                            phase = "unknown",
                            thread = TicketsThread(id = "thr_1"),
                        ),
                ),
            )
        }
        val viewModel = TicketDetailViewModel("homie", 169, repository)
        rule.setContent {
            HermesControlTheme {
                TicketsDetailScreen(project = "homie", number = 169, onBack = {}, viewModel = viewModel)
            }
        }
        rule.waitUntil(5_000) { viewModel.uiState.value.detail != null }
        rule.waitForIdle()
        rule.onNodeWithTag("tickets_detail_t3_off").assertIsDisplayed()
    }

    @Test
    fun singleProjectShowsItsNameWithoutAPicker() {
        showList(
            overview = TicketsOverviewResponse(project = "homie"),
            projects = listOf(TicketsProject(key = "homie", name = "homie", usable = true, canStart = true)),
        )
        rule.onNodeWithTag("tickets_project_name").assertIsDisplayed()
        rule.onNodeWithTag("tickets_project_picker").assertDoesNotExist()
    }

    @Test
    fun multipleProjectsOpenAPickerAndSwitchProject() {
        val viewModel =
            showList(
                overview = TicketsOverviewResponse(project = "homie"),
                projects =
                    listOf(
                        TicketsProject(
                            key = "homie",
                            name = "homie",
                            repo = "0x21sh/homie",
                            usable = true,
                            canStart = true,
                        ),
                        TicketsProject(
                            key = "webshop",
                            name = "webshop",
                            repo = "0x21sh/webshop",
                            usable = true,
                            canStart = true,
                        ),
                        TicketsProject(
                            key = "notes",
                            name = "notes",
                            usable = false,
                            reason = "no_git_repo",
                            reasonText = "Kein Git-Repo",
                        ),
                    ),
            )
        rule.onNodeWithTag("tickets_project_picker").performClick()
        rule.waitForIdle()
        rule.onNodeWithText(context.getString(R.string.tickets_project_picker_title)).assertIsDisplayed()
        rule.onNodeWithTag("tickets_project_unusable_notes").assertIsNotEnabled()
        rule.onNodeWithTag("tickets_project_webshop").performClick()
        rule.waitForIdle()
        assertEquals(
            "webshop",
            viewModel.uiState.value.selectedProject
                ?.key,
        )
    }

    @Test
    fun nonApprovedProjectShowsViewOnlyAndAllowCommand() {
        showList(
            overview =
                TicketsOverviewResponse(
                    project = "webshop",
                    t3Available = true,
                    slots = TicketsSlots(max = 3, used = 0),
                    repository =
                        com.m57.hermescontrol.data.model.TicketsRepositoryInfo(
                            repo = "0x21sh/webshop",
                            allowed = false,
                            canStart = false,
                            reason = "not_allowed",
                            reasonText = "Nicht freigegeben",
                        ),
                    tickets = listOf(TicketsTicket(number = 1, title = "Read me", phase = "open")),
                ),
            projects =
                listOf(
                    TicketsProject(
                        key = "webshop",
                        name = "webshop",
                        usable = true,
                        allowed = false,
                        canStart = false,
                        reason = "not_allowed",
                        reasonText = "Nicht freigegeben",
                    ),
                ),
        )
        rule.onNodeWithTag("tickets_view_only").assertIsDisplayed()
        rule.onNodeWithText(context.getString(R.string.tickets_view_only)).assertIsDisplayed()
        rule.onNodeWithTag("tickets_allow_command").assertIsDisplayed()
        rule.onNodeWithText("homie-tickets allow webshop", substring = true).assertIsDisplayed()
        rule.onNodeWithTag("tickets_list").performScrollToNode(hasTestTag("tickets_start_1"))
        rule.onNodeWithTag("tickets_start_1").assertIsNotEnabled()
    }

    @Test
    fun noUsableProjectShowsEmptyStateWithNextStep() {
        val repository = FakeTicketsRepository()
        repository.projectsProvider = {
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
        }
        val viewModel = TicketsViewModel(repository)
        rule.setContent {
            HermesControlTheme {
                TicketsScreen(onBack = {}, viewModel = viewModel)
            }
        }
        rule.waitUntil(5_000) { viewModel.uiState.value.projectsLoaded }
        rule.waitForIdle()
        rule.onNodeWithTag("tickets_no_project").assertIsDisplayed()
        rule.onNodeWithText(context.getString(R.string.tickets_no_project_title)).assertIsDisplayed()
        rule.onNodeWithText("notes · Kein Git-Repo").assertIsDisplayed()
    }

    @Test
    fun oldPluginFallsBackToHomieAndShowsUpdateHint() {
        val repository = FakeTicketsRepository()
        repository.projectsProvider = { NetworkResult.Failure(NetworkError.Http(404, "Not Found")) }
        repository.overviewProvider = { NetworkResult.Success(TicketsOverviewResponse(project = "homie")) }
        val viewModel = TicketsViewModel(repository)
        rule.setContent {
            HermesControlTheme {
                TicketsScreen(onBack = {}, viewModel = viewModel)
            }
        }
        rule.waitUntil(5_000) { viewModel.uiState.value.overview != null }
        rule.waitForIdle()
        rule.onNodeWithTag("tickets_project_name").assertIsDisplayed()
        rule.onNodeWithText("homie").assertIsDisplayed()
        rule.onNodeWithTag("tickets_plugin_update_hint").assertIsDisplayed()
    }

    @Test
    fun missingRestartShowsBannerAndChecklistWithVersionsAndNextStep() {
        val repository = FakeTicketsRepository()
        repository.projectsProvider = {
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
        }
        repository.checkProvider = {
            NetworkResult.Success(
                TicketsCheckResponse(
                    ok = false,
                    runningVersion = "1.3.0",
                    installedVersion = "1.4.0",
                    helperVersion = "0.3.0",
                    requiredHelperVersion = "0.3.0",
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
        }
        val viewModel = TicketsViewModel(repository)
        rule.setContent {
            HermesControlTheme {
                TicketsScreen(onBack = {}, viewModel = viewModel)
            }
        }
        rule.waitUntil(5_000) { viewModel.uiState.value.overview != null }
        rule.waitForIdle()
        rule.onNodeWithTag("tickets_setup_banner").assertIsDisplayed()
        rule.onNodeWithText(context.getString(R.string.tickets_setup_banner_restart)).assertIsDisplayed()

        rule.onNodeWithTag("tickets_checklist_button").performClick()
        rule.waitUntil(5_000) { viewModel.uiState.value.check != null }
        rule.waitForIdle()
        rule.onNodeWithText(context.getString(R.string.tickets_checklist_title)).assertIsDisplayed()
        rule.onNodeWithTag("tickets_checklist_issue_restart_needed").assertIsDisplayed()
        rule.onNodeWithTag("tickets_checklist_check_gh").assertIsDisplayed()
        rule.onNodeWithText("gh auth login", substring = true).assertIsDisplayed()
    }
}
