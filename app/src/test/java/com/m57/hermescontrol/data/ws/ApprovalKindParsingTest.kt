package com.m57.hermescontrol.data.ws

import com.m57.hermescontrol.notification.requestNoticeFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ApprovalKindParsingTest {
    private fun live(payload: Map<String, Any?>) =
        EventParser.parseParams(mapOf("type" to "approval.request", "payload" to payload))

    @Test
    fun absentKindIsCommand() {
        val event = live(mapOf("command" to "ls")) as WsEvent.ApprovalRequest
        assertEquals(ApprovalKind.COMMAND, event.kind)
    }

    @Test
    fun canonicalApprovalWrapperKindParsesAsCommand() {
        // Hermes 1.0 session authority PendingControls.register tags approval.request with kind="approval" (#2012).
        val event =
            live(
                mapOf(
                    "kind" to "approval",
                    "prompt_id" to "5cff4dfaaaf04772aafdf784bde07bd3",
                    "execution_generation" to 2,
                    "command" to "rm -rf /tmp/test",
                    "description" to "delete in root path",
                    "choices" to listOf("once", "deny", "session", "always"),
                ),
            ) as WsEvent.ApprovalRequest
        assertEquals(ApprovalKind.COMMAND, event.kind)
        assertEquals("5cff4dfaaaf04772aafdf784bde07bd3", event.requestId)
        assertEquals("rm -rf /tmp/test", event.command)
        assertEquals("delete in root path", event.description)
        assertEquals(listOf("once", "deny", "session", "always"), event.choices)

        val settled =
            EventParser.parseParams(
                mapOf(
                    "type" to "approval.settled",
                    "session_id" to "local-abc",
                    "payload" to mapOf("prompt_id" to "5cff4dfaaaf04772aafdf784bde07bd3", "execution_generation" to 2),
                ),
            ) as WsEvent.ServerRequestCancelled
        assertEquals("5cff4dfaaaf04772aafdf784bde07bd3", settled.id)
        assertEquals("approval", settled.method)
        assertEquals("settled", settled.reason)
        assertEquals("local-abc", settled.sessionId)
    }

    @Test
    fun folderAndSiteKindsKeepTheirFields() {
        val folder =
            live(
                mapOf("kind" to "access", "path" to "/data", "access" to "read_write", "risk" to "Writes files"),
            ) as WsEvent.ApprovalRequest
        assertEquals(ApprovalKind.ACCESS, folder.kind)
        assertEquals("/data", folder.path)
        assertEquals("read_write", folder.access)
        assertEquals("Writes files", folder.risk)
        val site = live(mapOf("kind" to "network", "host" to "a.com", "label" to "A")) as WsEvent.ApprovalRequest
        assertEquals(ApprovalKind.NETWORK, site.kind)
        assertEquals("a.com", site.host)
        assertEquals("A", site.label)
    }

    @Test
    fun malformedOrUnknownKindIsRefused() {
        assertTrue(live(mapOf("kind" to "access", "path" to " ")) is WsEvent.Unknown)
        assertTrue(live(mapOf("kind" to "network")) is WsEvent.Unknown)
        assertTrue(live(mapOf("kind" to "teleport", "command" to "ls")) is WsEvent.Unknown)
    }

    @Test
    fun serverRequestNoticeTitlesAndRefusal() {
        val ok =
            requestNoticeFor(
                WsEvent.ServerRequest("srq-1", "approval", mapOf("kind" to "network", "host" to "a.com")),
                "default",
            )
        assertNotNull(ok)
        assertEquals(ApprovalKind.NETWORK, ok!!.approvalKind)
        assertEquals("a.com", ok.preview)
        assertNull(
            requestNoticeFor(WsEvent.ServerRequest("srq-2", "approval", mapOf("kind" to "access")), "default"),
        )
    }

    @Test
    fun malformedApprovalServerRequestIsDetectedForTheBackgroundService() {
        fun req(params: Map<String, Any?>) = WsEvent.ServerRequest("srq-1", "approval", params)
        assertTrue(isMalformedApprovalRequest(req(mapOf("kind" to "access"))))
        assertTrue(isMalformedApprovalRequest(req(mapOf("kind" to "network", "host" to ""))))
        assertEquals(false, isMalformedApprovalRequest(req(mapOf("command" to "ls"))))
        assertEquals(false, isMalformedApprovalRequest(WsEvent.ServerRequest("c", "clarify")))
    }

    @Test
    fun pausedFlagParsedFromMessageComplete() {
        val paused =
            EventParser.parseParams(
                mapOf("type" to "message.complete", "payload" to mapOf("text" to "x", "paused" to true)),
            ) as WsEvent.MessageComplete
        assertTrue(paused.paused)
        val normal =
            EventParser.parseParams(
                mapOf("type" to "message.complete", "payload" to mapOf("text" to "x")),
            ) as WsEvent.MessageComplete
        assertEquals(false, normal.paused)
    }

    @Test
    fun scheduleAndScheduleEditKindsParseJobsAndAreNotSandbox() {
        val scheduled =
            live(
                mapOf(
                    "kind" to "schedule",
                    "description" to "Create 2 scheduled jobs",
                    "jobs" to
                        listOf(
                            mapOf("index" to 1, "name" to "Backup", "summary" to "daily 02:00"),
                            mapOf("index" to 2, "name" to "Digest", "summary" to "weekdays 09:00"),
                            mapOf("name" to "Missing index"),
                            mapOf("index" to 1.5, "name" to "Non-integer"),
                        ),
                ),
            ) as WsEvent.ApprovalRequest
        assertEquals(ApprovalKind.SCHEDULE, scheduled.kind)
        assertFalse(scheduled.kind.isSandbox)
        assertEquals(
            listOf(
                ApprovalJob(index = 1, name = "Backup", summary = "daily 02:00"),
                ApprovalJob(index = 2, name = "Digest", summary = "weekdays 09:00"),
            ),
            scheduled.jobs,
        )

        val edit =
            live(
                mapOf("kind" to "schedule_edit", "description" to "Change Backup to 03:00"),
            ) as WsEvent.ApprovalRequest
        assertEquals(ApprovalKind.SCHEDULE_EDIT, edit.kind)
        assertFalse(edit.kind.isSandbox)
        assertNull(edit.jobs)
        assertTrue(ApprovalKind.ACCESS.isSandbox)
        assertTrue(ApprovalKind.NETWORK.isSandbox)
    }

    @Test
    fun scheduleServerRequestsAreValidAndProduceNotices() {
        val reqSchedule =
            WsEvent.ServerRequest(
                "srq-s1",
                "approval",
                mapOf("kind" to "schedule", "description" to "Create job"),
            )
        val reqEdit =
            WsEvent.ServerRequest(
                "srq-s2",
                "approval",
                mapOf("kind" to "schedule_edit", "description" to "Edit job"),
            )
        assertFalse(isMalformedApprovalRequest(reqSchedule))
        assertFalse(isMalformedApprovalRequest(reqEdit))

        val noticeSchedule = requestNoticeFor(reqSchedule, "default")
        val noticeEdit = requestNoticeFor(reqEdit, "default")
        assertNotNull(noticeSchedule)
        assertNotNull(noticeEdit)
        assertEquals(ApprovalKind.SCHEDULE, noticeSchedule!!.approvalKind)
        assertEquals(ApprovalKind.SCHEDULE_EDIT, noticeEdit!!.approvalKind)
    }

    @Test
    fun canonicalPromptNamesItsCardInApprovalKind() {
        // gateway/session_pending_controls.py: kind stays "approval", the card is in approval_kind.
        val event =
            live(
                mapOf(
                    "kind" to "approval",
                    "approval_kind" to "schedule",
                    "prompt_id" to "p-1",
                    "optional" to true,
                    "jobs" to listOf(mapOf("index" to 1.0, "name" to "Backup", "summary" to "daily 02:00")),
                ),
            ) as WsEvent.ApprovalRequest
        assertEquals(ApprovalKind.SCHEDULE, event.kind)
        assertEquals(listOf(ApprovalJob(1, "Backup", "daily 02:00")), event.jobs)
        assertTrue(event.optional)
        val notice = requestNoticeFor(event, "default")!!
        assertEquals(ApprovalKind.SCHEDULE, notice.approvalKind)
        assertEquals(listOf(1), notice.jobIndices)
    }

    @Test
    fun canonicalPromptStaysAnswerableForUnknownOrTargetlessKinds() {
        // A newer card kind, or a folder/site card without its target, must not hide the prompt.
        for (approvalKind in listOf("teleport", "access", "network", 7)) {
            val event =
                live(mapOf("kind" to "approval", "approval_kind" to approvalKind, "prompt_id" to "p-1"))
            assertEquals(ApprovalKind.COMMAND, (event as WsEvent.ApprovalRequest).kind)
        }
    }

    @Test
    fun spendKindParsesInBothWireShapes() {
        // Server preview main 4a08fca7cf: a paid action asks in approval_kind "spend".
        val legacy =
            live(mapOf("kind" to "spend", "description" to "Buy 100 credits")) as WsEvent.ApprovalRequest
        assertEquals(ApprovalKind.SPEND, legacy.kind)
        assertFalse(legacy.kind.isSandbox)

        val canonical =
            live(
                mapOf(
                    "kind" to "approval",
                    "approval_kind" to "spend",
                    "prompt_id" to "p-spend",
                    "description" to "Buy 100 credits",
                ),
            ) as WsEvent.ApprovalRequest
        assertEquals(ApprovalKind.SPEND, canonical.kind)
        assertEquals(ApprovalKind.SPEND, requestNoticeFor(canonical, "default")!!.approvalKind)

        val request =
            WsEvent.ServerRequest(
                "srq-spend",
                "approval",
                mapOf("kind" to "approval", "approval_kind" to "spend", "description" to "Buy 100 credits"),
            )
        assertFalse(isMalformedApprovalRequest(request))
        assertEquals(ApprovalKind.SPEND, requestNoticeFor(request, "default")!!.approvalKind)
    }

    @Test
    fun fileDiffNeedsPathAndDiff() {
        val diff = mapOf("path" to "/etc/hosts", "diff" to "@@ -1 +1 @@\n-a\n+b", "partial" to true)
        val event = live(mapOf("kind" to "approval", "file_diff" to diff)) as WsEvent.ApprovalRequest
        assertEquals(ApprovalFileDiff("/etc/hosts", "@@ -1 +1 @@\n-a\n+b", partial = true), event.fileDiff)

        for (broken in listOf(mapOf("path" to "/etc/hosts"), mapOf("diff" to "+b"), "diff", null)) {
            val without = live(mapOf("command" to "write", "file_diff" to broken)) as WsEvent.ApprovalRequest
            assertNull(without.fileDiff)
        }
    }
}
