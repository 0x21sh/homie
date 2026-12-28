package com.m57.hermescontrol.ui.home

import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.model.SessionInfo
import com.m57.hermescontrol.data.model.SessionListResponse
import com.m57.hermescontrol.data.model.SessionMutationSnapshot
import com.m57.hermescontrol.data.model.SessionRenameRequest
import com.m57.hermescontrol.data.remote.HermesApiService
import com.m57.hermescontrol.data.session.SessionReadMarker
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.util.concurrent.CopyOnWriteArrayList

class HomeMarkAllReadTest {
    private val api = mockk<HermesApiService>()
    private val scope = DataScope("c", "http://host", "active")
    private val writes = CopyOnWriteArrayList<Pair<String, SessionRenameRequest>>()

    private fun TestScope.marker() =
        SessionReadMarker(
            api = { api },
            profileId = { "active" },
            nowSeconds = { 2_000.0 },
            scope = backgroundScope,
            logFailure = { _, _ -> },
        )

    private fun unread(id: String) = SessionInfo(id = id, last_active = 1_000.0, last_read_at = 500.0, unread = true)

    private fun conflict() = Response.error<Unit>(409, "".toResponseBody(null))

    private fun serve(
        sessions: List<SessionInfo>,
        patch: (id: String) -> Response<Unit> = { Response.success(Unit) },
    ) {
        coEvery {
            api.getSessions(any(), any(), any(), any(), any(), any(), scope, "neko")
        } answers {
            val offset = arg<Int>(1)
            Response.success(SessionListResponse(sessions.drop(offset).take(arg(0)), total = sessions.size))
        }
        // The backend knows these sessions only under their owner; elsewhere it answers revision 0.
        coEvery { api.getSessionMutationSnapshot(any(), any(), scope) } answers {
            val owned = arg<String?>(1) == "neko"
            Response.success(
                SessionMutationSnapshot(arg(0), owned, runtimeRevision = JsonPrimitive(if (owned) 7 else 0)),
            )
        }
        coEvery { api.setSessionRead(any(), any(), scope) } answers {
            writes += arg<String>(0) to arg(1)
            patch(arg(0))
        }
    }

    @Test
    fun `marks every unread chat of the bot across pages and nothing else`() =
        runTest {
            val read = (1..150).map { SessionInfo(id = "r$it", last_active = 1_000.0, unread = false) }
            val skipped =
                listOf(
                    unread("hidden").copy(hidden = true),
                    unread("archived").copy(archived = true),
                    unread("cron").copy(source = "cron"),
                    unread("oneshot").copy(source = "oneshot"),
                    unread("kanban").copy(source = "kanban"),
                )
            serve(listOf(unread("new")) + skipped + read + unread("old"))
            val marker = marker()

            assertTrue(markAllUnreadChatsRead(api, marker, "neko", null) { scope })

            assertEquals(setOf("new", "old"), writes.map { it.first }.toSet())
            assertEquals(2, writes.size)
            // Not the active profile: body and fence both have to name the owner.
            assertTrue(writes.all { (_, body) -> body.profile == "neko" && body.unread == false })
            assertTrue(writes.all { (_, body) -> body.expectedRevision == 7 })
            assertEquals(mapOf("new" to 2_000.0, "old" to 2_000.0), marker.localReads.value)
        }

    @Test
    fun `one failing chat does not stop the rest and stays counted`() =
        runTest {
            val chats = listOf(unread("a"), unread("b"), unread("c"))
            serve(chats) { id -> if (id == "b") conflict() else Response.success(Unit) }
            val marker = marker()

            assertFalse(markAllUnreadChatsRead(api, marker, "neko", null) { scope })

            assertEquals(setOf("a", "c"), marker.localReads.value.keys)
            assertEquals(1, countSharedUnread(chats, marker.localReads.value))
        }

    @Test
    fun `a write that loses a race is repeated once`() =
        runTest {
            serve(listOf(unread("a"))) { if (writes.size == 1) conflict() else Response.success(Unit) }
            assertTrue(markAllUnreadChatsRead(api, marker(), "neko", null) { scope })
            assertEquals(2, writes.size)
        }

    @Test
    fun `nothing is written once the connection has changed`() =
        runTest {
            serve(listOf(unread("a")))
            var reads = 0
            val marker = marker()
            assertFalse(markAllUnreadChatsRead(api, marker, "neko", null) { scope.takeIf { reads++ == 0 } })
            coVerify(exactly = 0) { api.setSessionRead(any(), any(), any()) }
            assertTrue(marker.localReads.value.isEmpty())
        }
}
