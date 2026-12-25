package com.m57.hermescontrol.ui.inbox

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.model.SessionLiveStatus
import com.m57.hermescontrol.data.ws.contract.InboxItem
import com.m57.hermescontrol.theme.HermesControlTheme
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Fork (homie): the drawer inbox after the M3 redesign: filters, card actions, states and the bot strip. */
@RunWith(AndroidJUnit4::class)
class InboxScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val calls = mutableListOf<String>()

    private val full =
        InboxUiState(
            cronUnreadCount = 1,
            attentionItems =
                listOf(
                    AttentionSessionItem("ask", "Push?", SessionLiveStatus.WAITING_APPROVAL, "app"),
                    AttentionSessionItem("ok", "Report", SessionLiveStatus.DONE, "cron"),
                ),
            cronItems =
                listOf(
                    InboxItem("new", "j1", "News", 1.0, "Hello", unread = true, running = false),
                    InboxItem("run", "j2", "Review", 1.0, "", unread = false, running = true),
                ),
        )

    // The running bar animates forever, so the clock must not wait for idle.
    @Before
    fun setUp() {
        rule.mainClock.autoAdvance = false
    }

    private fun show(
        state: InboxUiState,
        disconnected: Boolean = false,
    ) {
        rule.setContent {
            HermesControlTheme {
                InboxScreenScaffold(
                    state = state,
                    onOpenDrawer = {},
                    onRefresh = { calls += "refresh" },
                    onSelectTab = { calls += "tab $it" },
                    onSelectFilter = { calls += "filter $it" },
                    onOpenSession = { id, readOnly -> calls += "open $id $readOnly" },
                    onOpenCronItem = { calls += "cron ${it.sessionId}" },
                    onToggleCronRead = { calls += "read ${it.sessionId}" },
                    onDismissAttention = { calls += "dismiss $it" },
                    disconnected = disconnected,
                )
            }
        }
        rule.mainClock.advanceTimeBy(1_000)
    }

    @Test
    fun everyActionReachesItsOwnCallback() {
        show(full)
        rule.onNodeWithTag("inbox_attention_ask").performClick()
        rule
            .onNodeWithTag("inbox_dismiss_ok")
            .assertHeightIsAtLeast(48.dp)
            .assertWidthIsAtLeast(48.dp)
            .performClick()
        rule.onNodeWithTag("cron_inbox_toggle_new").performClick()
        rule.onNodeWithTag("cron_inbox_item_new").performClick()
        rule.onNodeWithTag("triage_tab_agents").assertHeightIsAtLeast(48.dp).performClick()
        rule.onNodeWithTag("inbox_filter_action").performClick()
        assertEquals(
            listOf("open ask false", "dismiss ok", "read new", "cron new", "tab AGENTS", "filter ACTION"),
            calls,
        )
    }

    @Test
    fun runningCronItemHasNoReadToggle() {
        show(full.copy(activeFilter = InboxFilter.CRON))
        rule.onNodeWithTag("cron_inbox_item_run").assertIsDisplayed()
        rule.onNodeWithTag("cron_inbox_toggle_run").assertDoesNotExist()
        rule.onNodeWithTag("inbox_attention_ask").assertDoesNotExist()
    }

    @Test
    fun withoutCronSupportARememberedCronFilterShowsEverythingElse() {
        show(full.copy(activeFilter = InboxFilter.CRON, cronInboxSupported = false, cronItems = emptyList()))
        rule.onNodeWithTag("inbox_filter_cron").assertDoesNotExist()
        rule.onNodeWithTag("inbox_filter_all").assertIsSelected()
        rule.onNodeWithTag("inbox_attention_ask").assertIsDisplayed()
    }

    @Test
    fun offlineWithoutDataOffersRetryInsteadOfTheRawError() {
        show(InboxUiState(errorMessage = "WebSocket not connected"), disconnected = true)
        rule.onNodeWithTag("inbox_disconnected").assertIsDisplayed()
        rule.onNodeWithText("WebSocket not connected").assertDoesNotExist()
        rule.onNodeWithText(context.getString(R.string.action_retry)).performClick()
        assertEquals(listOf("refresh"), calls)
    }

    @Test
    fun offlineWhileLoadingSaysSoInsteadOfPlaceholders() {
        show(InboxUiState(isLoading = true), disconnected = true)
        rule.onNodeWithTag("inbox_disconnected").assertIsDisplayed()
    }

    @Test
    fun offlineKeepsLoadedItems() {
        show(full, disconnected = true)
        rule.onNodeWithTag("inbox_disconnected").assertDoesNotExist()
        rule.onNodeWithTag("inbox_attention_ask").assertIsDisplayed()
    }

    @Test
    fun processWithoutOwnerIsNotClickable() {
        show(
            InboxUiState(
                activeTab = TriageTab.AGENTS,
                backgroundProcesses =
                    listOf(
                        AgentProcessEntry("s1", "Build", "p1", "make", "running", 5),
                        AgentProcessEntry("", "", "p2", "tail", "failed", 5),
                    ),
            ),
        )
        rule.onNodeWithTag("agent_process_p1").performClick()
        rule.onNodeWithTag("agent_process_p2").assertHasNoClickAction()
        assertEquals(listOf("open s1 false"), calls)
    }

    @Test
    fun lockedBotSaysSoAndNamesItsUnreadCount() {
        rule.setContent {
            HermesControlTheme {
                InboxAgentPill("Cody", selected = false, enabled = false, locked = true, unread = 3, onClick = {}) {}
            }
        }
        rule.mainClock.advanceTimeBy(1_000)
        val name = context.getString(R.string.inbox_agent_pill, "Cody")
        rule
            .onNodeWithContentDescription(
                context.resources.getQuantityString(R.plurals.inbox_agent_pill_unread, 3, name, 3),
            ).assertIsNotEnabled()
            .assertHeightIsAtLeast(48.dp)
            .assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.StateDescription,
                    context.getString(R.string.inbox_agent_locked),
                ),
            )
    }
}
