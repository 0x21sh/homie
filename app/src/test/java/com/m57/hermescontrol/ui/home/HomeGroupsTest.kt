package com.m57.hermescontrol.ui.home

import com.m57.hermescontrol.GroupChatKey
import com.m57.hermescontrol.HostedRoomsKey
import com.m57.hermescontrol.data.model.BotRosterMeta
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.data.ws.HostedRoom
import com.m57.hermescontrol.ui.bots.BotsUiState
import com.m57.hermescontrol.ui.bots.groupDraft
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeGroupsTest {
    @Test
    fun `groups in milliseconds and rooms in seconds sort on one time line`() {
        val snapshot =
            Json.parseToJsonElement(
                """{"version":3,"rooms":{"name:Tea":{"name":"Tea","members":["a","b"],"updatedAt":2000000}}}""",
            )
        val meta = Json.encodeToJsonElement(BotRosterMeta.serializer(), BotRosterMeta(groups = listOf("Tea")))
        val state =
            BotsUiState(
                profiles =
                    listOf(
                        ProfileInfo(
                            name = "a",
                            is_default = true,
                            ui_meta = mapOf("hermes-bots" to meta, "hermes-bots-groups" to snapshot),
                        ),
                        ProfileInfo(name = "b"),
                    ),
                hostedRooms =
                    listOf(
                        HostedRoom(roomId = "old", name = "Old", updatedAt = 1999.0),
                        HostedRoom(roomId = "new", name = "New", updatedAt = 2001.0),
                        HostedRoom(roomId = "gone", name = "Gone", updatedAt = 3000.0, disbandedAt = 3001.0),
                    ),
            )

        assertEquals(listOf("room_new", "group_Tea", "room_old"), state.homeGroups().map { it.key })
        assertEquals(2, state.homeGroups()[1].memberCount)
    }

    @Test
    fun `every group opens as a chat, a hosted room by id because names can repeat`() {
        assertEquals(HostedRoomsKey(roomId = "r1", asChat = true), HomeGroup("Tea", 2, 0.0, "r1").chatKey())
        assertEquals(GroupChatKey("Tea"), HomeGroup("Tea", 2, 0.0).chatKey())
        assertEquals(null, HomeGroup("Tea", 0, 0.0).chatKey())
    }

    @Test
    fun `a group needs two bots and an unused name`() {
        assertFalse(groupDraft("Team", setOf("a"), emptyList()).isValid)
        assertTrue(groupDraft(" Team ", setOf("a", "b"), listOf("Other")).isValid)
        assertTrue(groupDraft("team", setOf("a", "b"), listOf("Team")).duplicateName)
        assertEquals("a, b", groupDraft(" ", linkedSetOf("a", "b"), emptyList()).name)
    }
}
