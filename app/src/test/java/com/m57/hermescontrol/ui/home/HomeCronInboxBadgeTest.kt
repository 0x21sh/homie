package com.m57.hermescontrol.ui.home

import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.data.ws.CronInboxBadgeState
import com.m57.hermescontrol.data.ws.CronInboxProfile
import com.m57.hermescontrol.data.ws.HomeCronInboxState
import com.m57.hermescontrol.ui.inbox.inboxProfileOrder
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeCronInboxBadgeTest {
    private val owner = DataScope("local", "https://hermes.example", "default")
    private val state =
        HomeCronInboxState(
            owner,
            listOf(
                CronInboxProfile("default", "Default", unreadCount = 5),
                CronInboxProfile("alfred", "Alfred", unreadCount = 2),
                CronInboxProfile("licht", "Licht", unreadCount = 1),
            ),
        )

    @Test
    fun includesUnreadFromEveryOtherProfileWithoutCountingActiveProfileTwice() {
        assertEquals(3, state.otherProfilesUnread(owner, "default"))
        assertEquals(6, state.otherProfilesUnread(owner, "alfred"))
    }

    @Test
    fun doesNotExposeUnreadFromAnotherConnectionOrLogin() {
        assertEquals(0, state.otherProfilesUnread(owner.copy(connectionProfileId = "other"), "default"))
        assertEquals(0, state.otherProfilesUnread(owner.copy(inMemoryAuthGeneration = 3), "default"))
    }

    private val roster = listOf(ProfileInfo("default", is_default = true), ProfileInfo("alfred"), ProfileInfo("cody"))

    @Test
    fun homeInboxDotUsesTheLiveCountForTheActiveProfileOnly() {
        val scope = owner.copy(activeProfileId = "alfred")
        val live = CronInboxBadgeState(scope, supported = true, unreadCount = 1)

        assertEquals(mapOf("default" to 5, "alfred" to 1), homeInboxUnread(roster, scope, state, live))
        // Read in the inbox: the dot goes at once although the polled snapshot still says 2.
        assertEquals(mapOf("default" to 5), homeInboxUnread(roster, scope, state, live.copy(unreadCount = 0)))
        // Right after a profile switch the live count is not loaded yet.
        assertEquals(
            mapOf("default" to 5, "alfred" to 2),
            homeInboxUnread(roster, scope, state, CronInboxBadgeState(scope)),
        )
    }

    @Test
    fun homeInboxDotStaysOffForAnotherConnection() {
        val foreign = owner.copy(connectionProfileId = "other")
        assertEquals(emptyMap<String, Int>(), homeInboxUnread(roster, foreign, state, CronInboxBadgeState()))
        assertEquals(emptyMap<String, Int>(), homeInboxUnread(roster, null, state, CronInboxBadgeState()))
    }

    @Test
    fun overviewListsTheDefaultProfileFirstAndTheRestByTitle() {
        val profiles =
            listOf(
                ProfileInfo("cody", display_name = "Zoe"),
                ProfileInfo("alfred"),
                ProfileInfo("default", is_default = true),
            )
        assertEquals(listOf("default", "alfred", "cody"), inboxProfileOrder(profiles).map { it.name })
    }
}
