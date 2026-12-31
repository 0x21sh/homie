package com.m57.hermescontrol.ui.activity

import com.m57.hermescontrol.data.model.ActiveSessionItem
import com.m57.hermescontrol.data.model.ActiveSessionsResponse
import com.m57.hermescontrol.data.model.SessionInfo
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ActivityFeedTest {
    private val dayStart = 1_797_000_000.0
    private val now = dayStart + 5_000.0
    private val work = ActivityProfile("work", "Alfred")
    private val personal = ActivityProfile("personal", "Jenny")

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
}
