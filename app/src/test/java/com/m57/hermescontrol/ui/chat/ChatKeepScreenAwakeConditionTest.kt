package com.m57.hermescontrol.ui.chat

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatKeepScreenAwakeConditionTest {
    @Test
    fun `without the setting or an activated live call the screen timeout stays in charge`() {
        assertFalse(
            keepChatScreenOnEnabled(
                keepScreenAwakeSetting = false,
                liveCallActive = false,
                liveCallKeepScreenOn = false,
            ),
        )
        assertFalse(
            keepChatScreenOnEnabled(
                keepScreenAwakeSetting = false,
                liveCallActive = true,
                liveCallKeepScreenOn = false,
            ),
        )
        // A stale flag outside an active call has no effect either.
        assertFalse(
            keepChatScreenOnEnabled(
                keepScreenAwakeSetting = false,
                liveCallActive = false,
                liveCallKeepScreenOn = true,
            ),
        )
    }

    @Test
    fun `an active live call with its toggle on or the chat setting keeps the screen awake`() {
        assertTrue(
            keepChatScreenOnEnabled(
                keepScreenAwakeSetting = false,
                liveCallActive = true,
                liveCallKeepScreenOn = true,
            ),
        )
        assertTrue(
            keepChatScreenOnEnabled(
                keepScreenAwakeSetting = true,
                liveCallActive = false,
                liveCallKeepScreenOn = false,
            ),
        )
    }
}
