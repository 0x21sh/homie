package com.m57.hermescontrol.ui.home

import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.ws.CronInboxSource
import com.m57.hermescontrol.data.ws.contract.InboxItem
import com.m57.hermescontrol.data.ws.contract.InboxListResult
import com.m57.hermescontrol.data.ws.contract.InboxReadResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList

class HomeInboxMarkAllReadTest {
    private val scope = DataScope("c", "http://host", "default")

    private fun item(
        id: String,
        unread: Boolean,
    ) = InboxItem(
        sessionId = id,
        jobId = "job",
        jobName = "job",
        deliveredAt = 1_000.0,
        preview = "done",
        unread = unread,
        running = false,
    )

    private inner class FakeInbox(
        private val items: Map<String, List<InboxItem>>,
        private val failList: Set<String> = emptySet(),
        private val failRead: Set<String> = emptySet(),
    ) : CronInboxSource {
        val reads = CopyOnWriteArrayList<Pair<String?, String>>()

        override suspend fun list(
            profile: String?,
            limit: Int,
        ): InboxListResult {
            if (profile in failList) throw IllegalStateException("list failed")
            return InboxListResult(items = items[profile].orEmpty(), unreadCount = 0)
        }

        override suspend fun markRead(
            profile: String?,
            sessionId: String,
            read: Boolean,
        ): InboxReadResult {
            if (sessionId in failRead) throw IllegalStateException("read failed")
            reads += profile to sessionId
            return InboxReadResult(sessionId = sessionId, unread = !read)
        }
    }

    @Test
    fun `marks every unread message of every profile and nothing else`() =
        runTest {
            val source =
                FakeInbox(
                    mapOf(
                        "default" to listOf(item("a", unread = true), item("read", unread = false)),
                        "cody" to listOf(item("b", unread = true), item("c", unread = true)),
                    ),
                )

            assertTrue(markAllInboxRead(source, listOf("default", "cody")) { scope })

            assertEquals(
                listOf("default" to "a", "cody" to "b", "cody" to "c"),
                source.reads,
            )
        }

    @Test
    fun `one failing message does not stop the rest and stays counted`() =
        runTest {
            val source =
                FakeInbox(
                    mapOf("cody" to listOf(item("a", true), item("b", true), item("c", true))),
                    failRead = setOf("b"),
                )

            assertFalse(markAllInboxRead(source, listOf("cody")) { scope })

            assertEquals(setOf("a", "c"), source.reads.map { it.second }.toSet())
        }

    @Test
    fun `an unlistable profile does not stop the others`() =
        runTest {
            val source =
                FakeInbox(
                    mapOf("default" to listOf(item("a", true)), "cody" to listOf(item("b", true))),
                    failList = setOf("default"),
                )

            assertFalse(markAllInboxRead(source, listOf("default", "cody")) { scope })

            assertEquals(listOf("cody" to "b"), source.reads)
        }

    @Test
    fun `nothing is written once the connection has changed`() =
        runTest {
            val source = FakeInbox(mapOf("default" to listOf(item("a", true))))
            var scopes = 0

            assertFalse(markAllInboxRead(source, listOf("default")) { if (scopes++ == 0) scope else null })

            assertTrue(source.reads.isEmpty())
        }
}
