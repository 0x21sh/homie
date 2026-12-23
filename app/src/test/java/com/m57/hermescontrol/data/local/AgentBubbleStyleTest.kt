package com.m57.hermescontrol.data.local

import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AgentBubbleStyleTest {
    @Before
    fun setUp() = AgentBubbleStyle.resetForTest()

    @After
    fun tearDown() = AgentBubbleStyle.resetForTest()

    @Test
    fun offByDefault() {
        assertFalse(AgentBubbleStyle.isEnabled())
        assertFalse(AgentBubbleStyle.current.value)
    }

    @Test
    fun setIsGlobal() {
        AgentBubbleStyle.set(true)
        assertTrue(AgentBubbleStyle.current.value)
        AgentBubbleStyle.set(false)
        assertFalse(AgentBubbleStyle.isEnabled())
    }

    @Test
    fun migrationKeepsLegacyActivation() {
        assertTrue(AgentBubbleStyle.resolve(mapOf("conn|cody" to true)))
        assertFalse(AgentBubbleStyle.resolve(emptyMap<String, Any>()))
        assertFalse(AgentBubbleStyle.resolve(mapOf(AgentBubbleStyle.GLOBAL_KEY to false)))
        assertTrue(AgentBubbleStyle.resolve(mapOf(AgentBubbleStyle.GLOBAL_KEY to true)))
    }
}
