package com.m57.hermescontrol.ui.bots.group

import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.data.ws.HostedDriverStatus
import com.m57.hermescontrol.data.ws.HostedEvent
import com.m57.hermescontrol.data.ws.HostedMemberActivity
import com.m57.hermescontrol.data.ws.HostedRoom
import com.m57.hermescontrol.data.ws.HostedRoomMember
import com.m57.hermescontrol.data.ws.HostedRoomSnapshot
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HostedGroupChatTest {
    private val member =
        HostedRoomMember(memberId = "default", profile = "default", handle = "hermes", displayName = "0x21")

    private fun event(
        seq: Long,
        kind: String,
    ) = HostedEvent(
        roomId = "r",
        seq = seq,
        eventId = "e$seq",
        kind = kind,
        payload = JsonObject(mapOf("text" to JsonPrimitive("hi"))),
        actor = JsonObject(mapOf("id" to JsonPrimitive("default"), "profile" to JsonPrimitive("default"))),
        createdAt = 1_798_000_000.5,
    )

    @Test
    fun `room bookkeeping stays out of the chat but failures do not`() {
        val kinds =
            listOf("room.created", "message.user", "turn.settled", "message.member", "turn.failed", "turn.tools")
        val shown = kinds.mapIndexed { i, kind -> event(i + 1L, kind) }.chatEvents().map { it.kind }
        assertEquals(listOf("message.user", "message.member", "turn.failed"), shown)
    }

    @Test
    fun `mentions use the handle the gateway routes on, not the profile name`() {
        val bots = hostedChatMembers(listOf(member), listOf(ProfileInfo(name = "default", display_name = "Hoodie")))
        assertEquals("hermes", bots.single().name)
        assertEquals("Hoodie", bots.single().effectiveTitle)
    }

    @Test
    fun `gateway seconds become chat milliseconds`() {
        val message = event(1, "message.member").toChatMessage(listOf(member), emptyList(), "0x21", note = null)
        assertEquals(1_798_000_000_500L, message.timestamp)
        assertEquals("hi", message.text)
    }

    @Test
    fun `stop is offered only while something can be cancelled`() {
        fun state(counts: Map<String, Int>) =
            HostedRoomsState(
                snapshot =
                    HostedRoomSnapshot(
                        room = HostedRoom(roomId = "r", name = "Tea", members = listOf(member)),
                        driverStatus =
                            HostedDriverStatus(
                                running = true,
                                counts = counts,
                                memberActivity = listOf(HostedMemberActivity(memberId = "default", status = "running")),
                            ),
                    ),
            )
        assertEquals("0x21", state(mapOf("running" to 1)).activeSpeaker())
        assertNull(state(mapOf("stopping" to 1)).activeSpeaker())
    }
}
