package com.m57.hermescontrol.data.ws

import com.m57.hermescontrol.data.model.ActiveSessionItem
import com.m57.hermescontrol.data.model.ActiveSessionsResponse
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InboxAttentionTest {
    @Test
    fun `waiting chats are scoped by bot and the approval lookup uses the runtime id`() =
        runTest {
            val research = CronInboxProfile("research", "Research")
            val support = CronInboxProfile("support", "Support")
            val offline = CronInboxProfile("offline", "Offline")
            val queried = mutableListOf<Pair<String, String>>()
            val snapshot =
                loadInboxAttention(
                    profiles = listOf(research, offline, support),
                    list = { profile ->
                        when (profile) {
                            research.name -> {
                                ActiveSessionsResponse(
                                    listOf(
                                        ActiveSessionItem("r-live", "same-stored-id", "waiting", 30.0, "Report"),
                                        ActiveSessionItem("r-idle", "not-waiting", "working"),
                                    ),
                                )
                            }

                            support.name -> {
                                ActiveSessionsResponse(
                                    listOf(
                                        ActiveSessionItem("s-live", "same-stored-id", "waiting", 20.0),
                                        ActiveSessionItem("bad-runtime", null, "waiting"),
                                    ),
                                )
                            }

                            else -> {
                                null
                            }
                        }
                    },
                    pendingApprovals = { profile, runtime ->
                        queried += profile to runtime
                        if (profile == research.name) listOf("approval-1", "approval-2", "approval-1") else emptyList()
                    },
                )

            assertTrue(snapshot.incomplete)
            assertEquals(setOf("research" to "r-live", "support" to "s-live"), queried.toSet())
            assertEquals(
                listOf(
                    InboxAttentionItem(research, "same-stored-id", "Report", 30.0, "approval-1", "r-live"),
                    InboxAttentionItem(research, "same-stored-id", "Report", 30.0, "approval-2", "r-live"),
                    InboxAttentionItem(support, "same-stored-id", null, 20.0, null, "s-live"),
                ),
                snapshot.items,
            )
        }

    @Test
    fun `malformed pending rows cannot direct navigation to another approval`() {
        val result =
            Json.parseToJsonElement(
                """
                {"approvals":[false,{"request_id":1},{"request_id":""},{"request_id":"first"},{"request_id":"later"}]}
                """.trimIndent(),
            )
        assertEquals(listOf("first", "later"), pendingApprovalIds(result))
        assertNull(pendingApprovalIds(Json.parseToJsonElement("""{"approvals":{"request_id":"not-in-a-list"}}""")))
    }
}
