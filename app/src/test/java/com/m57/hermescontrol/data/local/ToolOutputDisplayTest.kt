package com.m57.hermescontrol.data.local

import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ToolOutputDisplayTest {
    @Before
    fun setUp() = ToolOutputDisplay.resetForTest()

    @After
    fun tearDown() = ToolOutputDisplay.resetForTest()

    @Test
    fun contextRowVisibleByDefault() {
        assertFalse(ToolOutputDisplay.suppressed.value)
        assertTrue(shouldShowContextUsageRow(ToolOutputDisplay.suppressed.value))
    }

    @Test
    fun switchHidesAndRestoresContextRow() {
        ToolOutputDisplay.setSuppressed(true)
        assertFalse(shouldShowContextUsageRow(ToolOutputDisplay.suppressed.value))
        ToolOutputDisplay.setSuppressed(false)
        assertTrue(shouldShowContextUsageRow(ToolOutputDisplay.suppressed.value))
    }
}
