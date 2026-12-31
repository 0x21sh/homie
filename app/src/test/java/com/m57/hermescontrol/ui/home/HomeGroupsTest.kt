package com.m57.hermescontrol.ui.home

import com.m57.hermescontrol.HostedRoomsKey
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.data.ws.HostedRoom
import com.m57.hermescontrol.ui.bots.BotsUiState
import com.m57.hermescontrol.ui.bots.groupDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeGroupsTest {
    @Test
    fun `hosted rooms sort latest first and disbanded ones stay hidden`() {
        val state =
            BotsUiState(
                profiles = listOf(ProfileInfo(name = "a", is_default = true), ProfileInfo(name = "b")),
                hostedRooms =
                    listOf(
                        HostedRoom(
                            roomId = "old",
                            name = "Old",
                            updatedAt = 1999.0,
                            members =
                                listOf(
                                    com.m57.hermescontrol.data.ws
                                        .HostedRoomMember("a"),
                                ),
                        ),
                        HostedRoom(
                            roomId = "new",
                            name = "New",
                            updatedAt = 2001.0,
                            members =
                                listOf(
                                    com.m57.hermescontrol.data.ws
                                        .HostedRoomMember("a"),
                                    com.m57.hermescontrol.data.ws
                                        .HostedRoomMember("b"),
                                ),
                        ),
                        HostedRoom(roomId = "gone", name = "Gone", updatedAt = 3000.0, disbandedAt = 3001.0),
                    ),
            )

        assertEquals(listOf("room_new", "room_old"), state.homeGroups().map { it.key })
        assertEquals(2, state.homeGroups().first().memberCount)
    }

    @Test
    fun `a hosted room opens as a chat by id because names can repeat`() {
        assertEquals(HostedRoomsKey(roomId = "r1", asChat = true), HomeGroup("Tea", 2, 0.0, "r1").chatKey())
    }

    @Test
    fun `a group needs two bots and an unused name`() {
        assertFalse(groupDraft("Team", setOf("a"), emptyList()).isValid)
        assertTrue(groupDraft(" Team ", setOf("a", "b"), listOf("Other")).isValid)
        assertTrue(groupDraft("team", setOf("a", "b"), listOf("Team")).duplicateName)
        assertEquals("a, b", groupDraft(" ", linkedSetOf("a", "b"), emptyList()).name)
    }
}
