package com.m57.hermescontrol.ui.cron

import com.m57.hermescontrol.data.ws.InboxAttentionSnapshot
import com.m57.hermescontrol.data.ws.contract.InboxItem
import com.m57.hermescontrol.ui.inbox.InboxFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class CronInboxFilterTest {
    private fun item(
        id: String,
        running: Boolean,
    ) = InboxItem(
        sessionId = id,
        jobId = "j",
        jobName = "job",
        deliveredAt = 0.0,
        preview = "",
        unread = true,
        running = running,
    )

    private val items = listOf(item("done", running = false), item("live", running = true))
    private val attention = InboxAttentionSnapshot(emptyList(), incomplete = true)

    @Test
    fun `each filter selects its slice of deliveries`() {
        assertEquals(listOf("done", "live"), cronInboxItemsFor(items, InboxFilter.ALL).map { it.sessionId })
        assertEquals(listOf("done", "live"), cronInboxItemsFor(items, InboxFilter.CRON).map { it.sessionId })
        assertEquals(listOf("done"), cronInboxItemsFor(items, InboxFilter.FINISHED).map { it.sessionId })
        assertEquals(emptyList<InboxItem>(), cronInboxItemsFor(items, InboxFilter.ACTION))
    }

    @Test
    fun `attention only shows under all and needs action`() {
        assertSame(attention, cronInboxAttentionFor(attention, InboxFilter.ALL))
        assertSame(attention, cronInboxAttentionFor(attention, InboxFilter.ACTION))
        assertNull(cronInboxAttentionFor(attention, InboxFilter.CRON))
        assertNull(cronInboxAttentionFor(attention, InboxFilter.FINISHED))
    }
}
