package com.m57.hermescontrol.data.local

import android.content.Context
import com.m57.hermescontrol.profilelock.FakeSharedPreferences
import io.mockk.every
import io.mockk.mockk
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AgentBubbleStyleTest {
    private val prefs = FakeSharedPreferences()
    private val context = mockk<Context> { every { getSharedPreferences(any(), any()) } returns prefs }

    @Before
    fun setUp() = AgentBubbleStyle.resetForTest()

    @After
    fun tearDown() = AgentBubbleStyle.resetForTest()

    private fun store(vararg values: Pair<String, Boolean>) =
        prefs.edit().apply { values.forEach { (k, v) -> putBoolean(k, v) } }.apply()

    private fun restart(): Boolean {
        AgentBubbleStyle.resetForTest()
        AgentBubbleStyle.init(context)
        return AgentBubbleStyle.isEnabled()
    }

    @Test
    fun freshInstallIsOnAndStoresNothing() {
        assertTrue(restart())
        assertTrue(prefs.all.isEmpty())
    }

    @Test
    fun userChoiceSurvivesRestart() {
        restart()
        AgentBubbleStyle.set(false)
        assertFalse(restart())
        AgentBubbleStyle.set(true)
        assertTrue(restart())
    }

    @Test
    fun legacyPerBotValuesFoldIntoTheGlobalSwitch() {
        store("conn|cody" to true, "conn|alfred" to false)
        assertTrue(restart())
        assertEquals(mapOf(AgentBubbleStyle.GLOBAL_KEY to true), prefs.all)
    }

    @Test
    fun legacyOffStaysOff() {
        store("conn|cody" to false)
        assertFalse(restart())
        assertFalse(restart())
    }

    @Test
    fun legacyValuesNeverOverrideAStoredGlobalValue() {
        store(AgentBubbleStyle.GLOBAL_KEY to false, "conn|cody" to true)
        assertFalse(restart())
        assertEquals(mapOf(AgentBubbleStyle.GLOBAL_KEY to false), prefs.all)
    }
}
