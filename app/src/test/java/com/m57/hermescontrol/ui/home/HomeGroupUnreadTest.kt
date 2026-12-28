package com.m57.hermescontrol.ui.home

import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.model.GroupChatSyncFrom
import com.m57.hermescontrol.data.model.GroupChatSyncLogEntry
import com.m57.hermescontrol.data.session.GroupReadMarker
import com.m57.hermescontrol.data.session.groupReadKey
import com.m57.hermescontrol.data.ws.HostedEvent
import com.m57.hermescontrol.data.ws.HostedLogPage
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeGroupUnreadTest {
    private val none = JsonObject(emptyMap())
    private val reads = mutableListOf<Long>()

    /** One event per kind; sequence n is written at second n. */
    private fun log(vararg kinds: String) =
        kinds.mapIndexed { index, kind ->
            HostedEvent("r", index + 1L, "e$index", kind, none, none, createdAt = index + 1.0)
        }

    private suspend fun scan(
        events: List<HostedEvent>,
        readUpTo: Long?,
        previous: RoomUnreadScan? = null,
        trackedSince: Double = 0.0,
        pageSize: Int = 100,
    ) = scanRoomUnread(previous, readUpTo, events.size.toLong(), trackedSince) { since ->
        reads += since
        val page = events.filter { it.seq > since }.take(pageSize)
        val cursor = page.lastOrNull()?.seq ?: since
        HostedLogPage(page, cursor, events.size.toLong(), cursor < events.size)
    }

    @Test
    fun `only messages of bots count, each once, not the bookkeeping around them`() =
        runTest {
            val events =
                log(
                    "room.created",
                    "message.user",
                    "turn.started",
                    "turn.tools",
                    "message.member",
                    "turn.settled",
                    "message.member",
                    "turn.settled",
                )
            assertEquals(2, scan(events, readUpTo = 2).count)
            assertEquals(1, scan(events, readUpTo = 5).count)
            assertEquals(0, scan(events, readUpTo = 7).count)
        }

    @Test
    fun `a read room is not asked again`() =
        runTest {
            assertEquals(0, scan(log("message.member", "message.member"), readUpTo = 2).count)
            assertTrue(reads.isEmpty())
        }

    @Test
    fun `writing into the group reads what came before`() =
        runTest {
            val result = scan(log("message.member", "message.member", "message.user", "message.member"), readUpTo = 0)
            assertEquals(RoomUnreadScan(readThrough = 3, cursor = 4, count = 1), result)
        }

    @Test
    fun `messages from before tracking started stay quiet until something new arrives`() =
        runTest {
            val events = log("message.member", "message.member", "message.member")
            assertEquals(0, scan(events, readUpTo = null, trackedSince = 3.0).count)
            assertEquals(RoomUnreadScan(2, 3, 1), scan(events, readUpTo = null, trackedSince = 2.0))
        }

    @Test
    fun `a long log is counted over all pages and continued, not read twice`() =
        runTest {
            val events = log(*Array(5) { "message.member" })
            val first = scan(events.take(3), readUpTo = 0, pageSize = 2)
            assertEquals(3, first.count)
            assertEquals(5, scan(events, readUpTo = 0, previous = first, pageSize = 2).count)
            assertEquals(listOf(0L, 2L, 3L), reads)
        }

    @Test
    fun `reading the group on this phone resets a finished count`() =
        runTest {
            val events = log("message.member", "message.member", "message.member")
            val counted = scan(events, readUpTo = 0)
            assertEquals(0, scan(events, readUpTo = 3, previous = counted).count)
            assertEquals(1, scan(events, readUpTo = 2, previous = counted).count)
        }

    private fun entry(
        id: String,
        kind: String,
        at: Long,
    ) = GroupChatSyncLogEntry(id = id, from = GroupChatSyncFrom(kind = kind), text = "hi", at = at)

    @Test
    fun `a profile group follows the same rule on its synced log`() {
        val log =
            listOf(
                entry("a", "member", 1_000),
                entry("b", "user", 2_000),
                entry("c", "member", 3_000),
                entry("d", "member", 4_000),
                entry("d", "member", 4_000),
            )
        assertEquals(HomeGroupUnread(2, 4_000), profileGroupUnread(log, readUpTo = null, trackedSince = 0.0))
        assertEquals(1, profileGroupUnread(log, readUpTo = null, trackedSince = 3.0).count)
        assertEquals(1, profileGroupUnread(log, readUpTo = 3_000, trackedSince = 0.0).count)
        assertEquals(0, profileGroupUnread(log, readUpTo = 4_000, trackedSince = 0.0).count)
        assertEquals(HomeGroupUnread(), profileGroupUnread(emptyList(), readUpTo = null, trackedSince = 0.0))
    }

    @Test
    fun `the read position is saved, published at once and never moves back`() {
        val saved = mutableMapOf<String, Long>()
        val marker = GroupReadMarker(mapOf("a" to 5L), 0.0) { key, position -> saved[key] = position }
        marker.markRead("a", 3)
        assertTrue(saved.isEmpty())
        marker.markRead("a", 8)
        marker.markRead("b", 1)
        assertEquals(mapOf("a" to 8L, "b" to 1L), marker.localReads.value)
        assertEquals(marker.localReads.value, saved)
    }

    @Test
    fun `every bot of a connection shares the read position, another server does not`() {
        val scope = DataScope("c", "https://one.invalid", "cody")
        assertEquals(scope.groupReadKey("room_r"), scope.copy(activeProfileId = "alfred").groupReadKey("room_r"))
        val otherServer = scope.copy(baseUrl = "https://two.invalid")
        assertNotEquals(scope.groupReadKey("room_r"), otherServer.groupReadKey("room_r"))
    }
}
