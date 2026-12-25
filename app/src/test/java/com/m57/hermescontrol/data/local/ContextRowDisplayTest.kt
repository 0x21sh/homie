package com.m57.hermescontrol.data.local

import android.content.Context
import com.m57.hermescontrol.profilelock.FakeSharedPreferences
import io.mockk.every
import io.mockk.mockk
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ContextRowDisplayTest {
    private val prefs = FakeSharedPreferences()
    private val legacy = FakeSharedPreferences()
    private val context =
        mockk<Context> {
            every { getSharedPreferences("homie_context_row_display", any()) } returns prefs
            every { getSharedPreferences("homie_tool_output_display", any()) } returns legacy
        }

    @Before
    fun setUp() = ContextRowDisplay.resetForTest()

    @After
    fun tearDown() = ContextRowDisplay.resetForTest()

    private fun restart(): Boolean {
        ContextRowDisplay.resetForTest()
        ContextRowDisplay.init(context)
        return ContextRowDisplay.visible.value
    }

    private fun storeLegacySuppressed(on: Boolean) = legacy.edit().putBoolean("suppress_tool_output", on).apply()

    @Test
    fun freshInstallIsOffAndStoresNothing() {
        assertFalse(restart())
        assertTrue(prefs.all.isEmpty())
    }

    @Test
    fun userChoiceSurvivesRestart() {
        restart()
        ContextRowDisplay.setVisible(true)
        assertTrue(restart())
        ContextRowDisplay.setVisible(false)
        assertFalse(restart())
    }

    @Test
    fun legacyChoiceIsInvertedAndKept() {
        storeLegacySuppressed(false)
        assertTrue(restart())
        assertTrue(legacy.all.isEmpty())
        assertTrue(restart())
    }

    @Test
    fun legacySuppressedStaysHidden() {
        storeLegacySuppressed(true)
        assertFalse(restart())
        assertFalse(restart())
    }

    @Test
    fun legacyValueNeverOverridesAStoredValue() {
        prefs.edit().putBoolean(ContextRowDisplay.KEY, true).apply()
        storeLegacySuppressed(true)
        assertTrue(restart())
    }
}
