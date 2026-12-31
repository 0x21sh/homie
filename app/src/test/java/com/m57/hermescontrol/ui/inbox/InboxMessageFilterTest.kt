package com.m57.hermescontrol.ui.inbox

import com.m57.hermescontrol.data.ws.contract.InboxItem
import org.junit.Assert.assertEquals
import org.junit.Test

class InboxMessageFilterTest {
    private fun item(
        id: String,
        unread: Boolean = false,
        running: Boolean = false,
    ) = InboxItem(
        sessionId = id,
        jobId = "job-$id",
        jobName = "Job $id",
        deliveredAt = 0.0,
        preview = "p",
        unread = unread,
        running = running,
    )

    @Test
    fun filtersReadTheItemState() {
        val items = listOf(item("a", unread = true), item("b", running = true), item("c"))
        assertEquals(items, filterInboxMessages(items, InboxMessageFilter.ALL))
        assertEquals(listOf("a"), filterInboxMessages(items, InboxMessageFilter.UNREAD).map { it.sessionId })
        assertEquals(listOf("b"), filterInboxMessages(items, InboxMessageFilter.RUNNING).map { it.sessionId })
    }
}
