package com.m57.hermescontrol.ui.inbox

import com.m57.hermescontrol.data.ws.CronInboxProfile
import org.junit.Assert.assertEquals
import org.junit.Test

class AgentScopeProfilesTest {
    private val known = listOf(CronInboxProfile("default", "Thomas"), CronInboxProfile("alfred", "Alfred"))

    @Test
    fun `falls back to the bot list when the home roster cache is empty`() {
        assertEquals(known, agentScopeProfiles(cached = emptyList(), known = known, activeName = "alfred"))
    }

    @Test
    fun `prefers the cached roster because it carries unread counts`() {
        val cached = listOf(CronInboxProfile("default", "Thomas", 3), CronInboxProfile("alfred", "Alfred"))
        assertEquals(cached, agentScopeProfiles(cached = cached, known = known, activeName = "default"))
    }

    @Test
    fun `active profile missing from the roster is prepended so the inbox keeps its label`() {
        val withLicht = known + CronInboxProfile("licht", "Licht")
        val result = agentScopeProfiles(cached = known, known = withLicht, activeName = "licht")
        assertEquals(listOf("licht", "default", "alfred"), result.map { it.name })
        assertEquals("Licht", result.first().title)
    }

    @Test
    fun `unknown active profile falls back to its id as title`() {
        val result = agentScopeProfiles(cached = known, known = known, activeName = "ghost")
        assertEquals(CronInboxProfile("ghost", "ghost"), result.first())
    }
}
