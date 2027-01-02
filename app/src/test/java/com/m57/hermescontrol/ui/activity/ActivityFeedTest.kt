package com.m57.hermescontrol.ui.activity

import com.m57.hermescontrol.data.model.ActiveSessionItem
import com.m57.hermescontrol.data.model.ActiveSessionsResponse
import com.m57.hermescontrol.data.model.CronJob
import com.m57.hermescontrol.data.model.CronJobFireError
import com.m57.hermescontrol.data.model.SessionInfo
import com.m57.hermescontrol.ui.cron.CronJobDisplayState
import com.m57.hermescontrol.widget.statusSample
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ActivityFeedTest {
    private val dayStart = 1_797_000_000.0
    private val now = dayStart + 5_000.0
    private val work = ActivityProfile("work", "Alfred")
    private val personal = ActivityProfile("personal", "Jenny")

    // #175 Waiting placeholders and partial profile reads must never become exact counts.
    @Test
    fun `widget distinguishes unavailable approvals and partial profiles from zero`() =
        runBlocking {
            suspend fun sample(
                profiles: List<ActivityProfile>,
                rows: List<PendingApprovalRow>?,
            ) = loadActivityFeed(
                profiles = profiles,
                nowSeconds = now,
                dayStart = dayStart,
                activeSessions = { profile ->
                    if (profile == work.name) {
                        ActiveSessionsResponse(listOf(active("rt", "s", "waiting")))
                    } else {
                        null
                    }
                },
                pendingApprovals = { _, _ -> rows },
                recentSessions = { emptyList() },
            ).statusSample(1000L)

            val unknown = sample(listOf(work), null)
            assertNull(unknown.pending)
            assertEquals(0, unknown.running)
            val rows = listOf("a", "a", "b").map { PendingApprovalRow(it, "private", "command") }
            val complete = sample(listOf(work), rows)
            assertEquals(2, complete.pending)
            assertFalse(complete.stale(1000L + 1_799_999L))
            assertTrue(complete.stale(1000L + 1_800_000L))
            assertTrue(complete.stale(999L))
            val partial = sample(listOf(work, personal), rows)
            assertNull(partial.pending)
            assertNull(partial.running)
        }

    private fun active(
        runtimeId: String,
        storedId: String,
        status: String,
        title: String? = null,
        lastActive: Double? = null,
    ) = ActiveSessionItem(
        id = runtimeId,
        sessionKey = storedId,
        status = status,
        title = title,
        lastActive = lastActive,
    )

    @Test
    fun `builds waiting, running and done sections from the server building blocks`() =
        runBlocking {
            val activeByProfile =
                mapOf(
                    "work" to
                        ActiveSessionsResponse(
                            listOf(
                                active(
                                    "rt-wait",
                                    "s-wait",
                                    "waiting",
                                    title = "Mail to Felix",
                                    lastActive =
                                        dayStart + 60,
                                ),
                                active(
                                    "rt-run",
                                    "s-run",
                                    "working",
                                    title = "Check calendar",
                                    lastActive =
                                        dayStart + 120,
                                ),
                            ),
                        ),
                )
            val recentByProfile =
                mapOf(
                    "work" to
                        listOf(
                            SessionInfo(
                                id = "s-wait",
                                title = "Mail to Felix",
                                last_active = dayStart + 60,
                                last_activity_description = "Tax papers",
                            ),
                            SessionInfo(
                                id = "s-run",
                                title = "Check calendar",
                                last_active = dayStart + 120,
                            ),
                            SessionInfo(
                                id = "s-done",
                                title = "Balance read",
                                last_active = dayStart + 10,
                                source = "cron",
                                last_activity_description = "Result in chat",
                            ),
                            SessionInfo(
                                id = "s-yesterday",
                                title = "Old run",
                                last_active = dayStart - 60,
                            ),
                        ),
                    "personal" to
                        listOf(
                            SessionInfo(
                                id = "s-done-2",
                                display_name = "Moodboard",
                                last_active = dayStart + 30,
                                source = "oneshot",
                            ),
                        ),
                )
            val feed =
                loadActivityFeed(
                    profiles = listOf(work, personal),
                    nowSeconds = now,
                    dayStart = dayStart,
                    activeSessions = { profile -> activeByProfile[profile] },
                    pendingApprovals = { profile, runtimeId ->
                        if (profile == "work" && runtimeId == "rt-wait") {
                            listOf(PendingApprovalRow(requestId = "req-1", title = "Send email", command = "send_mail"))
                        } else {
                            emptyList()
                        }
                    },
                    recentSessions = { profile -> recentByProfile[profile] },
                )

            assertTrue(feed.loaded)
            assertFalse(feed.failed)
            assertEquals(1, feed.approvals.size)
            assertEquals("req-1", feed.approvals.single().requestId)
            assertEquals("Send email", feed.approvals.single().title)
            assertEquals("Mail to Felix", feed.approvals.single().detail)
            assertEquals("Alfred", feed.approvals.single().profileTitle)

            assertEquals(1, feed.runs.size)
            assertEquals("s-run", feed.runs.single().sessionId)
            assertEquals("Check calendar", feed.runs.single().title)

            // Waiting and running sessions are not "done" while live; yesterday is not today.
            assertEquals(listOf("s-done-2", "s-done"), feed.done.map { it.sessionId })
            assertEquals("cron", feed.done.last().source)
        }

    @Test
    fun `waiting session without pending approval keeps its title and has no request id`() =
        runBlocking {
            val feed =
                loadActivityFeed(
                    profiles = listOf(work),
                    nowSeconds = now,
                    dayStart = dayStart,
                    activeSessions = { profile ->
                        if (profile == "work") {
                            ActiveSessionsResponse(listOf(active("rt-1", "s-1", "waiting", title = "Clarify me")))
                        } else {
                            null
                        }
                    },
                    pendingApprovals = { _, _ -> emptyList() },
                    recentSessions = { emptyList() },
                )
            val item = feed.approvals.single()
            assertNull(item.requestId)
            assertEquals("Clarify me", item.title)
            assertEquals("rt-1", item.runtimeSessionId)
        }

    @Test
    fun `reports not reachable only when every profile read fails`() =
        runBlocking {
            val failed =
                loadActivityFeed(
                    profiles = listOf(work, personal),
                    nowSeconds = now,
                    dayStart = dayStart,
                    activeSessions = { null },
                    pendingApprovals = { _, _ -> null },
                    recentSessions = { null },
                )
            assertTrue(failed.loaded)
            assertTrue(failed.failed)
            assertTrue(failed.isEmpty)

            val partial =
                loadActivityFeed(
                    profiles = listOf(work, personal),
                    nowSeconds = now,
                    dayStart = dayStart,
                    activeSessions = { profile -> if (profile == "work") ActiveSessionsResponse() else null },
                    pendingApprovals = { _, _ -> null },
                    recentSessions = { null },
                )
            assertFalse(partial.failed)
        }

    @Test
    fun `parses canonical and legacy pending approval rows`() {
        val json =
            Json.parseToJsonElement(
                """
                {
                  "approvals": [
                    {"request_id": "req-1", "description": "Send email", "command": "send_mail"},
                    {"prompt_id": "prompt-2", "label": "Open folder", "command": "ls"}
                  ]
                }
                """.trimIndent(),
            ) as JsonObject
        val rows = parsePendingApprovalRows(json)
        assertEquals(2, rows?.size)
        assertEquals("req-1", rows!![0].requestId)
        assertEquals("Send email", rows[0].title)
        assertEquals("send_mail", rows[0].command)
        assertEquals("prompt-2", rows[1].requestId)
        assertEquals("Open folder", rows[1].title)
        assertNull(parsePendingApprovalRows(Json.parseToJsonElement("{}")))
    }

    @Test
    fun `recognises resolved and already resolved approval responses`() {
        assertTrue(isApprovalAnswered(Json.parseToJsonElement("""{"status":"resolved","prompt_id":"p"}""")))
        assertTrue(isApprovalAnswered(Json.parseToJsonElement("""{"status":"already_resolved"}""")))
        assertTrue(isApprovalAnswered(Json.parseToJsonElement("""{"resolved":1}""")))
        assertFalse(isApprovalAnswered(Json.parseToJsonElement("""{"resolved":0}""")))
        assertFalse(isApprovalAnswered(null))
    }

    @Test
    fun `groups done runs by bot newest first and formats times`() {
        val done =
            listOf(
                ActivityDone("work", "Alfred", "a", "A", null, dayStart + 10, "cron"),
                ActivityDone("personal", "Jenny", "b", "B", null, dayStart + 40, null),
                ActivityDone("work", "Alfred", "c", "C", null, dayStart + 30, null),
            )
        val groups = groupActivityDone(done)
        assertEquals(listOf("personal", "work"), groups.map { it.profileName })
        assertEquals(listOf("c", "a"), groups[1].items.map { it.sessionId })

        assertEquals("1:12", formatActivityElapsed(dayStart, dayStart + 72.0))
        assertEquals("1:02:05", formatActivityElapsed(dayStart, dayStart + 3_725.0))
        assertEquals("3 min", formatActivityAge(dayStart, dayStart + 180.0))
        assertNull(formatActivityElapsed(null, now))
    }

    @Test
    fun `maps monitor jobs to watched tasks and scheduled jobs to upcoming routines`() =
        runBlocking {
            val jobs =
                listOf(
                    CronJob(
                        id = "watch-1",
                        name = "Price watch",
                        schedule = null,
                        schedule_display = "every 15m",
                        state = "scheduled",
                        monitor_url = "https://example.test/price",
                        next_run_at = "2026-01-02T09:15:00+01:00",
                        last_run_at = "2026-01-02T09:00:00+01:00",
                        last_run_status = "no_change",
                        timezone = "Europe/Berlin",
                        prompt = "Tell me when the price drops",
                    ),
                    CronJob(
                        id = "routine-1",
                        name = "Morning mail",
                        schedule_display = "0 9 * * *",
                        state = "paused",
                        last_run_status = "ok",
                        last_run_at = "2026-01-02T08:00:00+01:00",
                    ),
                    CronJob(
                        id = "routine-2",
                        name = "Broken report",
                        state = "error",
                        last_run_status = "failed",
                        last_error = "boom",
                        last_run_at = "2026-01-02T08:30:00+01:00",
                    ),
                    CronJob(
                        id = "watch-missed",
                        name = "Gateway watch",
                        state = "scheduled",
                        monitor_script = "watch.sh",
                        last_fire_error = CronJobFireError(at = "2026-01-02T08:45:00+01:00", detail = "gateway down"),
                    ),
                )
            val feed =
                loadActivityFeed(
                    profiles = listOf(work),
                    nowSeconds = now,
                    dayStart = dayStart,
                    activeSessions = { null },
                    pendingApprovals = { _, _ -> null },
                    recentSessions = { null },
                    cronJobs = { profile -> if (profile == "work") jobs else null },
                )

            assertTrue(feed.loaded)
            assertFalse(feed.failed)
            assertFalse(feed.isEmpty)
            assertEquals(4, feed.tasks.size)

            val watch = feed.tasks.first { it.jobId == "watch-1" }
            assertEquals(ActivityTaskKind.WATCH, watch.kind)
            assertEquals("Alfred", watch.profileTitle)
            assertEquals("https://example.test/price", watch.monitorSource)
            assertEquals(ActivityTaskOutcome.NO_CHANGE, watch.lastOutcome)
            assertNotNull(watch.nextCheck)
            assertEquals("Europe/Berlin", watch.timezone)

            val routine = feed.tasks.first { it.jobId == "routine-1" }
            assertEquals(ActivityTaskKind.ROUTINE, routine.kind)
            assertEquals(CronJobDisplayState.PAUSED, routine.state)
            assertTrue(routine.isPaused)
            assertTrue(routine.canResume)
            assertFalse(routine.canPause)
            assertEquals(ActivityTaskOutcome.OK, routine.lastOutcome)

            val broken = feed.tasks.first { it.jobId == "routine-2" }
            assertEquals(ActivityTaskOutcome.FAILED, broken.lastOutcome)
            assertEquals("boom", broken.lastOutcomeDetail)
            assertTrue(broken.lastOutcome.isFailure())

            val missed = feed.tasks.first { it.jobId == "watch-missed" }
            assertEquals(ActivityTaskKind.WATCH, missed.kind)
            assertEquals(ActivityTaskOutcome.MISSED, missed.lastOutcome)
            assertEquals("gateway down", missed.lastOutcomeDetail)
            assertNotNull(missed.lastOutcomeAt)
        }

    @Test
    fun `a cron-only read still counts as reachable`() =
        runBlocking {
            val feed =
                loadActivityFeed(
                    profiles = listOf(work),
                    nowSeconds = now,
                    dayStart = dayStart,
                    activeSessions = { null },
                    pendingApprovals = { _, _ -> null },
                    recentSessions = { null },
                    cronJobs = { emptyList() },
                )
            assertTrue(feed.loaded)
            assertFalse(feed.failed)
            assertTrue(feed.isEmpty)
        }

    @Test
    fun `pausing and resuming a task flips its state and formats spans`() {
        val task =
            ActivityTask(
                profileName = "work",
                profileTitle = "Alfred",
                jobId = "job",
                title = "Watch",
                kind = ActivityTaskKind.WATCH,
                scheduleText = "every 5m",
                state = CronJobDisplayState.ACTIVE,
                nextCheck = null,
                lastRunAt = null,
                lastOutcome = ActivityTaskOutcome.NEVER,
                lastOutcomeAt = null,
                lastOutcomeDetail = null,
                monitorSource = "watch.sh",
                lastError = null,
                deliveryError = null,
                fireError = null,
                prompt = null,
                timezone = null,
                graceMinutes = null,
                catchUp = null,
            )
        assertTrue(task.canPause)
        val paused = task.withPaused(true)
        assertTrue(paused.isPaused)
        assertTrue(paused.canResume)
        assertFalse(task.withPaused(false).isPaused)
        assertEquals("45s", formatActivitySpan(45))
        assertEquals("5 min", formatActivitySpan(300))
        assertEquals("2 h", formatActivitySpan(7_200))
        assertEquals("2 d", formatActivitySpan(-172_800))
    }
}
