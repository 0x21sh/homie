package com.m57.hermescontrol.ui.chat.components

import org.junit.Assert.assertEquals
import org.junit.Test

class LightStreakProgressTest {
    @Test
    fun streakRunsOutAndBackWithinOneLoopSoTheRestartIsSeamless() {
        assertEquals(0f, lightStreakProgress(0f), 1e-6f)
        assertEquals(1f, lightStreakProgress(0.5f), 1e-6f)
        assertEquals(0f, lightStreakProgress(1f), 1e-6f)
        assertEquals(lightStreakProgress(0.25f), lightStreakProgress(0.75f), 1e-6f)
    }
}
