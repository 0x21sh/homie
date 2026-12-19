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
        assertFalse(AgentBubbleStyle.isEnabled("conn", "cody"))
    }

    @Test
    fun switchIsPerBot() {
        AgentBubbleStyle.set("conn", "cody", true)

        assertTrue(AgentBubbleStyle.isEnabled("conn", "cody"))
        assertFalse(AgentBubbleStyle.isEnabled("conn", "alfred"))
        assertFalse(AgentBubbleStyle.isEnabled("other", "cody"))
    }

    @Test
    fun turningOffRemovesIt() {
        AgentBubbleStyle.set("conn", "cody", true)
        AgentBubbleStyle.set("conn", "cody", false)

        assertFalse(AgentBubbleStyle.isEnabled("conn", "cody"))
    }

    @Test
    fun blankProfileMeansDefault() {
        AgentBubbleStyle.set(null, null, true)

        assertTrue(AgentBubbleStyle.isEnabled("", AuthManager.DEFAULT_PROFILE_ID))
    }
}
