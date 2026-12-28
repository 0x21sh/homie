package com.m57.hermescontrol.ui.bots.group

import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.ws.HostedDriverStatus
import com.m57.hermescontrol.data.ws.HostedMemberActivity
import com.m57.hermescontrol.data.ws.HostedRoom
import com.m57.hermescontrol.data.ws.HostedRoomMember
import com.m57.hermescontrol.data.ws.HostedRoomSnapshot
import com.m57.hermescontrol.data.ws.PeerRouteStatus
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HostedPeerStatusTest {
    private val json = Json { ignoreUnknownKeys = true }

    private fun member(
        id: String,
        kind: String = "peer",
    ) = HostedRoomMember(memberId = id, target = buildJsonObject { put("kind", kind) })

    private fun route(
        status: String?,
        reason: String? = null,
        queued: Int? = null,
    ) = PeerRouteStatus(memberId = "a", status = status, reason = reason, queued = queued)

    @Test
    fun `decode a saved machine route with all fields and a RoomLink route with none of the optional ones`() {
        val status =
            json.decodeFromString<HostedDriverStatus>(
                """{"peer_routes":[
                  {"room_id":"r","member_id":"a","status":"offline","reason":"unreachable",
                   "connection_id":"c1","since":1700000000.5,"queued":2,"later_field":true},
                  {"room_id":"r","member_id":"b","status":"needs_reauthorization"}
                ]}""",
            )
        val (saved, link) = status.peerRoutes!!
        assertEquals("offline", saved.status)
        assertEquals("unreachable", saved.reason)
        assertEquals("c1", saved.connectionId)
        assertEquals(1700000000.5, saved.since!!, 0.0)
        assertEquals(2, saved.queued)
        assertEquals("needs_reauthorization", link.status)
        assertNull(link.reason)
        assertNull(link.queued)
    }

    @Test
    fun `older gateways without peer routes mark nobody`() {
        listOf("{}", """{"peer_routes":null}""", """{"peer_routes":[]}""", """{"peer_routes":[{}]}""").forEach {
            val routes = json.decodeFromString<HostedDriverStatus>(it).peerRoutes
            assertTrue(it, hostedPeerStatuses(listOf(member("a")), routes).isEmpty())
        }
    }

    @Test
    fun `ready and unknown states stay unmarked`() {
        listOf("ready", "something_new", null).forEach {
            assertTrue("$it", hostedPeerStatuses(listOf(member("a")), listOf(route(it))).isEmpty())
        }
    }

    @Test
    fun `only the peer member of the route is marked`() {
        val routes = listOf(route("offline", queued = 2))
        val marked = hostedPeerStatuses(listOf(member("a"), member("b")), routes).single()
        assertEquals("a", marked.member.memberId)
        assertEquals(R.string.hosted_peer_offline, marked.label)
        assertEquals(2, marked.queued)
        assertTrue(hostedPeerStatuses(listOf(member("a", kind = "local")), routes).isEmpty())
    }

    @Test
    fun `a turn waiting for an offline peer is not shown as thinking`() {
        val room = HostedRoom("r", "Room", members = listOf(member("a"), member("b")))
        val offline = hostedPeerStatuses(room.members, listOf(route("offline")))

        fun state(vararg activity: HostedMemberActivity) =
            HostedRoomsState(
                snapshot =
                    HostedRoomSnapshot(
                        room,
                        HostedDriverStatus(
                            running = true,
                            counts = mapOf("queued" to 1),
                            memberActivity = activity.toList(),
                        ),
                    ),
            )

        val waiting = state(HostedMemberActivity("a", "queued"))
        assertEquals("a", waiting.activeSpeaker())
        assertNull(waiting.thinkingSpeaker(offline))
        assertEquals("a", waiting.thinkingSpeaker(emptyList()))
        assertNull(state().thinkingSpeaker(offline))
        val both = state(HostedMemberActivity("a", "queued"), HostedMemberActivity("b", "queued"))
        assertEquals("b", both.thinkingSpeaker(offline))
        assertEquals("a", state(HostedMemberActivity("a", "running")).thinkingSpeaker(offline))
    }

    @Test
    fun `reasons become words and unknown codes never show raw`() {
        fun hint(
            status: String,
            reason: String?,
        ) = hostedPeerStatuses(listOf(member("a")), listOf(route(status, reason))).single().hint

        assertNull(hint("offline", "unreachable"))
        assertEquals(R.string.hosted_peer_reason_asleep, hint("offline", "asleep"))
        assertEquals(R.string.hosted_peer_reason_sign_in, hint("needs_attention", "sign_in_required"))
        assertEquals(R.string.hosted_peer_reason_check, hint("needs_attention", "brand_new_code"))
        assertNull(hint("needs_attention", null))
        assertNull(hint("connecting", "unreachable"))
    }
}
