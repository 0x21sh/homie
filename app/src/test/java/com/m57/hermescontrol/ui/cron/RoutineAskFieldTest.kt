package com.m57.hermescontrol.ui.cron

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RoutineAskFieldTest {
    @Test
    fun `enter sends and shift enter stays a newline`() {
        assertTrue(routineAskHandlesEnter(Key.Enter, KeyEventType.KeyDown, shiftPressed = false))
        assertFalse(routineAskHandlesEnter(Key.Enter, KeyEventType.KeyDown, shiftPressed = true))
        assertFalse(routineAskHandlesEnter(Key.Enter, KeyEventType.KeyUp, shiftPressed = false))
        assertFalse(routineAskHandlesEnter(Key.A, KeyEventType.KeyDown, shiftPressed = false))
    }
}
