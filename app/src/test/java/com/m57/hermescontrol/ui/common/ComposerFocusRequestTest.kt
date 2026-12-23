package com.m57.hermescontrol.ui.common

import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ComposerFocusRequestTest {
    @After
    fun tearDown() = ComposerFocusRequest.clear()

    @Test
    fun `request is consumed exactly once so later chats do not pop the keyboard`() {
        ComposerFocusRequest.request()

        assertTrue(ComposerFocusRequest.consume())
        assertFalse(ComposerFocusRequest.consume())
        assertFalse(ComposerFocusRequest.pending)
    }

    @Test
    fun `nothing to consume without a request`() {
        assertFalse(ComposerFocusRequest.consume())
    }
}
