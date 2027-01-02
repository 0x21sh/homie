package com.m57.hermescontrol.ui.tickets

import com.m57.hermescontrol.data.model.TicketsOverviewResponse
import com.m57.hermescontrol.data.model.TicketsProjectsResponse
import com.m57.hermescontrol.data.model.TicketsPullRequest
import com.m57.hermescontrol.data.model.TicketsSlots
import com.m57.hermescontrol.data.model.TicketsTicket
import com.m57.hermescontrol.data.model.TicketsTicketDetail
import com.m57.hermescontrol.data.model.isForeignAuthor
import com.m57.hermescontrol.data.remote.NetworkError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TicketsLogicTest {
    private fun ticket(
        number: Int,
        phase: String,
        reason: String? = null,
        assignees: List<String> = emptyList(),
        updatedAt: String = "2027-01-01T20:00:00Z",
    ) = TicketsTicket(
        number = number,
        title = "Ticket $number",
        phase = phase,
        reason = reason,
        assignees = assignees,
        updatedAt = updatedAt,
    )

    @Test
    fun `unknown phases land in the unknown group instead of crashing`() {
        val groups =
            groupTickets(
                listOf(
                    ticket(1, "needs_you", "question"),
                    ticket(2, "future_phase", "weird_reason"),
                    ticket(3, "OPEN"),
                ),
                TicketsFilter.ALL,
                viewer = "0x21sh",
            )
        assertEquals(
            listOf(TicketsPhase.NEEDS_YOU, TicketsPhase.OPEN, TicketsPhase.UNKNOWN),
            groups.map { it.phase },
        )
        assertEquals(listOf(2), groups.last().tickets.map { it.number })
        assertEquals(TicketsReason.UNKNOWN, TicketsReason.fromWire("weird_reason"))
        assertEquals(TicketsCiStatus.UNKNOWN, TicketsCiStatus.fromWire("something_new"))
    }

    @Test
    fun `mine filter uses the server viewer name case-insensitively`() {
        val tickets =
            listOf(
                ticket(1, "open", assignees = listOf("0X21SH")),
                ticket(2, "open", assignees = listOf("someone-else")),
                ticket(3, "open"),
            )
        val mine = groupTickets(tickets, TicketsFilter.MINE, viewer = "0x21sh").single().tickets
        assertEquals(listOf(1), mine.map { it.number })
        assertEquals(
            listOf(1, 2, 3),
            groupTickets(tickets, TicketsFilter.ALL, viewer = "0x21sh").single().tickets.map { it.number },
        )
        assertTrue(groupTickets(tickets, TicketsFilter.MINE, viewer = null).isEmpty())
    }

    @Test
    fun `author trust and not allowed block come from the server`() {
        assertFalse(isForeignAuthor(true))
        assertTrue(isForeignAuthor(false))
        assertTrue(isForeignAuthor(null))
        assertEquals(
            TicketsStartBlock.NOT_ALLOWED,
            ticketsStartBlock("open", hasThread = false, t3Available = true, slots = null, projectCanStart = false),
        )
        assertNull(
            ticketsStartBlock(
                "open",
                hasThread = false,
                t3Available = true,
                slots = TicketsSlots(max = 3, used = 0),
                projectCanStart = true,
            ),
        )
    }

    @Test
    fun `only a plain 404 on projects is treated as an old plugin`() {
        assertTrue(isProjectsRouteUnsupported(NetworkError.Http(404, "Not Found")))
        assertFalse(
            isProjectsRouteUnsupported(
                NetworkError.Http(
                    404,
                    "Not Found",
                    rawBody = """{"version":1,"error":{"code":"not_found","message":"x"}}""",
                ),
            ),
        )
        assertFalse(isProjectsRouteUnsupported(NetworkError.Http(503, "unavailable")))
    }

    @Test
    fun `merge target needs one open non-draft pull request with green or no checks and an open ticket`() {
        fun detail(
            phase: String = "pr_open",
            vararg prs: TicketsPullRequest,
        ) = TicketsTicketDetail(phase = phase, pullRequests = prs.toList())
        val ready = TicketsPullRequest(number = 12, draft = false, ci = "passed")
        assertEquals(12, ticketsMergeTarget(detail(prs = arrayOf(ready))))
        // A pull request without any checks reports "none" and counts as green.
        assertEquals(12, ticketsMergeTarget(detail(prs = arrayOf(ready.copy(ci = "none")))))

        assertNull(ticketsMergeTarget(detail(phase = "done", prs = arrayOf(ready))))
        assertNull(ticketsMergeTarget(detail()))
        assertNull(ticketsMergeTarget(detail(prs = arrayOf(ready, ready.copy(number = 13)))))
        assertNull(ticketsMergeTarget(detail(prs = arrayOf(ready.copy(draft = true)))))
        for (ci in listOf("running", "failed", null, "something_new")) {
            assertNull(ticketsMergeTarget(detail(prs = arrayOf(ready.copy(ci = ci)))))
        }
        assertNull(ticketsMergeTarget(detail(prs = arrayOf(ready.copy(number = 0)))))
    }

    @Test
    fun `done group keeps the ten newest tickets by update time`() {
        val done =
            (1..12).map { number ->
                ticket(
                    number = number,
                    phase = "done",
                    updatedAt = "2027-01-01T20:%02d:00Z".format(number),
                )
            }
        val group = groupTickets(done, TicketsFilter.ALL, viewer = "0x21sh").single()
        assertEquals(10, group.tickets.size)
        assertEquals(12, group.totalCount)
        assertEquals((12 downTo 3).toList(), group.tickets.map { it.number })
    }

    @Test
    fun `slots can be over capacity and are unknown when t3 is off`() {
        val over =
            ticketsSlotsState(TicketsOverviewResponse(t3Available = true, slots = TicketsSlots(max = 3, used = 4)))
        assertEquals(TicketsSlotsState.Known(used = 4, max = 3), over)

        val t3Off =
            ticketsSlotsState(
                TicketsOverviewResponse(t3Available = false, slots = TicketsSlots(max = 3, used = null)),
            )
        assertEquals(TicketsSlotsState.Unknown, t3Off)

        val missingUsed =
            ticketsSlotsState(TicketsOverviewResponse(t3Available = true, slots = TicketsSlots(max = 3, used = null)))
        assertEquals(TicketsSlotsState.Unknown, missingUsed)
    }

    @Test
    fun `start is locked without write permission from the helper`() {
        val slots = TicketsSlots(max = 3, used = 0)
        for (permission in listOf("READ", "TRIAGE")) {
            assertEquals(
                TicketsStartBlock.NO_WRITE_PERMISSION,
                ticketsStartBlock(
                    "open",
                    hasThread = false,
                    t3Available = true,
                    slots = slots,
                    permission = permission,
                ),
            )
        }
        for (permission in listOf("WRITE", "MAINTAIN", "ADMIN", null, "")) {
            assertNull(
                ticketsStartBlock(
                    "open",
                    hasThread = false,
                    t3Available = true,
                    slots = slots,
                    permission = permission,
                ),
            )
        }
    }

    @Test
    fun `404 without the plugin envelope is plugin missing`() {
        assertEquals(
            TicketsFailure.PluginMissing,
            classifyTicketsError(NetworkError.Http(404, "Not Found")),
        )
        assertEquals(
            TicketsFailure.PluginMissing,
            classifyTicketsError(NetworkError.Http(404, "Not Found", rawBody = "<html>404</html>")),
        )
        assertEquals(
            TicketsFailure.PluginMissing,
            classifyTicketsError(
                NetworkError.Http(404, "Not Found", rawBody = """{"version":2,"error":{"code":"not_found"}}"""),
            ),
        )
    }

    @Test
    fun `structured error codes are classified and unknown codes fall back to general`() {
        assertEquals(
            TicketsFailure.DevUnreachable,
            classifyTicketsError(
                NetworkError.Http(
                    503,
                    "unavailable",
                    rawBody = """{"version":1,"error":{"code":"dev_unreachable","message":"ssh failed"}}""",
                ),
            ),
        )
        assertEquals(
            TicketsFailure.Server("not_found", "Ticket 999"),
            classifyTicketsError(
                NetworkError.Http(
                    404,
                    "Not Found",
                    rawBody = """{"version":1,"error":{"code":"not_found","message":"Ticket 999"}}""",
                ),
            ),
        )
        assertEquals(
            TicketsFailure.Server("timeout", null),
            classifyTicketsError(
                NetworkError.Http(
                    504,
                    "timeout",
                    rawBody = """{"version":1,"error":{"code":"timeout","message":""}}""",
                ),
            ),
        )
        assertEquals(
            TicketsFailure.General(null),
            classifyTicketsError(
                NetworkError.Http(
                    500,
                    "boom",
                    rawBody = """{"version":1,"error":{"code":"brand_new_code","message":"do not leak"}}""",
                ),
            ),
        )
        val connection =
            classifyTicketsError(NetworkError.Connection("offline", java.io.IOException("offline")))
        assertTrue(connection is TicketsFailure.General)
    }

    @Test
    fun `generatedAt parses to milliseconds and invalid timestamps fall back safely`() {
        assertEquals(1_798_837_693_000L, parseTicketInstantMillis("2027-01-01T21:08:13Z"))
        assertNull(parseTicketInstantMillis(null))
        assertNull(parseTicketInstantMillis("not-a-timestamp"))
        assertEquals(2, ticketProgressStep(TicketsPhase.PR_OPEN, TicketsReason.NONE))
        assertNull(ticketProgressStep(TicketsPhase.UNKNOWN, TicketsReason.NONE))
    }

    @Test
    fun `version comparison and setup issues detect missing restart and outdated parts`() {
        assertEquals(-1, compareTicketVersions("1.2.0", "1.3.0"))
        assertEquals(0, compareTicketVersions("v1.4", "1.4.0"))
        assertEquals(1, compareTicketVersions("1.4.1", "1.4.0"))
        assertNull(compareTicketVersions("dev", "1.4.0"))

        val clean =
            evaluateTicketsSetup(
                TicketsProjectsResponse(
                    runningVersion = "1.4.0",
                    installedVersion = "1.4.0",
                    helperVersion = "0.4.0",
                    requiredHelperVersion = "0.4.0",
                ),
            )
        assertFalse(clean.needsAttention)

        val restart =
            evaluateTicketsSetup(
                TicketsProjectsResponse(
                    runningVersion = "1.3.0",
                    installedVersion = "1.4.0",
                    helperVersion = "0.4.0",
                    requiredHelperVersion = "0.4.0",
                ),
            )
        assertTrue(TicketsSetupIssue.RESTART_NEEDED in restart.issues)
        assertEquals(TicketsSetupIssue.RESTART_NEEDED, primaryTicketsSetupIssue(restart))
        assertEquals("1.3.0", restart.runningVersion)
        assertEquals("1.4.0", restart.installedVersion)

        val outdated =
            evaluateTicketsSetup(
                TicketsProjectsResponse(
                    runningVersion = "1.3.0",
                    installedVersion = "1.3.0",
                    helperVersion = "0.3.0",
                    requiredHelperVersion = "0.4.0",
                ),
            )
        assertTrue(TicketsSetupIssue.PLUGIN_OUTDATED in outdated.issues)
        assertTrue(TicketsSetupIssue.HELPER_OUTDATED in outdated.issues)

        val defaultHelper =
            evaluateTicketsSetup(
                TicketsProjectsResponse(
                    runningVersion = "1.4.0",
                    installedVersion = "1.4.0",
                    helperVersion = "0.3.0",
                ),
            )
        assertTrue(TicketsSetupIssue.HELPER_OUTDATED in defaultHelper.issues)
        assertEquals(TicketsSetupIssue.PLUGIN_OUTDATED, primaryTicketsSetupIssue(outdated))

        val old = evaluateTicketsSetup(legacyPlugin = true)
        assertEquals(setOf(TicketsSetupIssue.OLD_PLUGIN), old.issues)
        val missing = evaluateTicketsSetup(pluginMissing = true)
        assertEquals(setOf(TicketsSetupIssue.MISSING_PLUGIN), missing.issues)
    }
}
