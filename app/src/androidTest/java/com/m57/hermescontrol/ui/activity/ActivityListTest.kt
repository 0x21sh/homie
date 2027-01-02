package com.m57.hermescontrol.ui.activity

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.m57.hermescontrol.theme.HermesControlTheme
import com.m57.hermescontrol.ui.cron.CronJobDisplayState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** An answered approval disappears from the list and its finished run shows under “Done today”. */
class ActivityListTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun allowRemovesTheCardAndShowsTheFinishedRun() {
        var feed by
            mutableStateOf(
                ActivityFeed(
                    approvals =
                        listOf(
                            ActivityApproval(
                                profileName = "work",
                                profileTitle = "Alfred",
                                sessionId = "s-1",
                                runtimeSessionId = "rt-1",
                                requestId = "req-1",
                                title = "Send email",
                                detail = "Tax papers",
                                since = 100.0,
                            ),
                        ),
                    done = emptyList(),
                    loaded = true,
                ),
            )
        val allowed = mutableListOf<String>()
        compose.setContent {
            HermesControlTheme {
                ActivityList(
                    approvals = feed.approvals,
                    runs = feed.runs,
                    done = feed.done,
                    nowSeconds = 200.0,
                    busyKey = null,
                    onAllow = { approval ->
                        allowed += approval.requestId.orEmpty()
                        feed =
                            feed.copy(
                                approvals = emptyList(),
                                done =
                                    listOf(
                                        ActivityDone(
                                            profileName = "work",
                                            profileTitle = "Alfred",
                                            sessionId = "s-1",
                                            title = "Send email",
                                            description = "Sent",
                                            completedAt = 190.0,
                                            source = "cron",
                                        ),
                                    ),
                            )
                    },
                    onDeny = {},
                    onDetails = {},
                    onOpenRun = {},
                    onOpenDone = {},
                )
            }
        }
        compose.onNodeWithTag("activity_approval_req-1").assertIsDisplayed()
        compose.onNodeWithTag("activity_allow_req-1").performClick()
        compose.runOnIdle { assertEquals(listOf("req-1"), allowed) }
        compose.onNodeWithTag("activity_approval_req-1").assertDoesNotExist()
        compose.onNodeWithTag("activity_done_s-1").assertIsDisplayed()
        compose.onNodeWithText("Done today").assertIsDisplayed()
    }

    @Test
    fun denyKeepsTheCardGoneAndReportsTheRequest() {
        var feed by
            mutableStateOf(
                ActivityFeed(
                    approvals =
                        listOf(
                            ActivityApproval(
                                profileName = "work",
                                profileTitle = "Alfred",
                                sessionId = "s-2",
                                runtimeSessionId = "rt-2",
                                requestId = "req-2",
                                title = "Delete folder",
                                detail = null,
                                since = 100.0,
                            ),
                        ),
                    loaded = true,
                ),
            )
        val denied = mutableListOf<String>()
        compose.setContent {
            HermesControlTheme {
                ActivityList(
                    approvals = feed.approvals,
                    runs = feed.runs,
                    done = feed.done,
                    nowSeconds = 200.0,
                    busyKey = null,
                    onAllow = {},
                    onDeny = { approval ->
                        denied += approval.requestId.orEmpty()
                        feed = feed.copy(approvals = emptyList())
                    },
                    onDetails = {},
                    onOpenRun = {},
                    onOpenDone = {},
                )
            }
        }
        compose.onNodeWithTag("activity_deny_req-2").performClick()
        compose.runOnIdle { assertEquals(listOf("req-2"), denied) }
        compose.onNodeWithTag("activity_approval_req-2").assertDoesNotExist()
    }

    @Test
    fun taskCardExpandsDetailsAndPausesWatch() {
        val task =
            ActivityTask(
                profileName = "work",
                profileTitle = "Alfred",
                jobId = "watch-1",
                title = "Price watch",
                kind = ActivityTaskKind.WATCH,
                scheduleText = "every 15m",
                state = CronJobDisplayState.ACTIVE,
                nextCheck = null,
                lastRunAt = null,
                lastOutcome = ActivityTaskOutcome.NO_CHANGE,
                lastOutcomeAt = null,
                lastOutcomeDetail = null,
                monitorSource = "https://example.test/price",
                lastError = null,
                deliveryError = null,
                fireError = null,
                prompt = null,
                timezone = null,
                graceMinutes = null,
                catchUp = null,
            )
        val toggled = mutableListOf<String>()
        compose.setContent {
            HermesControlTheme {
                ActivityList(
                    approvals = emptyList(),
                    runs = emptyList(),
                    done = emptyList(),
                    nowSeconds = 200.0,
                    busyKey = null,
                    onAllow = {},
                    onDeny = {},
                    onDetails = {},
                    onOpenRun = {},
                    onOpenDone = {},
                    tasks = listOf(task),
                    onToggleTaskPause = { toggled += it.jobId },
                )
            }
        }
        compose.onNodeWithTag("activity_section_watched").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("https://example.test/price", substring = true).assertDoesNotExist()
        compose.onNodeWithTag("activity_task_toggle_work:watch-1").performScrollTo().performClick()
        compose.waitUntil(5_000) {
            compose
                .onAllNodesWithText("https://example.test/price", substring = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        compose
            .onNodeWithText("https://example.test/price", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        compose.onNodeWithTag("activity_task_pause_work:watch-1").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(listOf("watch-1"), toggled) }
    }
}
