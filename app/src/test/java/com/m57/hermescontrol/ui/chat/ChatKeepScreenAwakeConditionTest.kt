package com.m57.hermescontrol.ui.chat

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatKeepScreenAwakeConditionTest {
    @Test
    fun `without an activated live call the screen timeout stays in charge`() {
        assertFalse(
            keepChatScreenOnEnabled(
                liveCallActive = false,
                liveCallKeepScreenOn = false,
            ),
        )
        // A stale flag outside an active call has no effect either.
        assertFalse(
            keepChatScreenOnEnabled(
                liveCallActive = false,
                liveCallKeepScreenOn = true,
            ),
        )
    }

    @Test
    fun `an active live call without its toggle keeps the screen timeout in charge`() {
        assertFalse(
            keepChatScreenOnEnabled(
                liveCallActive = true,
                liveCallKeepScreenOn = false,
            ),
        )
    }

    @Test
    fun `an active live call with its toggle on keeps the screen awake`() {
        assertTrue(
            keepChatScreenOnEnabled(
                liveCallActive = true,
                liveCallKeepScreenOn = true,
            ),
        )
    }
}
