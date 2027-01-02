package com.m57.hermescontrol.ui.chat

import com.m57.hermescontrol.data.session.PinnedMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Issue #170: pin previews are compact and identity survives reload/row-id confirmation. */
class PinnedMessagesTest {
    @Test
    fun `preview collapses whitespace and truncates long content`() {
        val message =
            ChatMessage(
                id = "m1",
                role = MessageRole.USER,
                content = "  hello\n\n   world  " + "x".repeat(PIN_PREVIEW_MAX_CHARS + 20),
            )
        val pin = message.toPinnedMessage(now = 42L)

        assertEquals("USER", pin.role)
        assertEquals(42L, pin.pinnedAt)
        assertTrue(pin.preview.startsWith("hello world "))
        assertEquals(PIN_PREVIEW_MAX_CHARS, pin.preview.length)
    }

    @Test
    fun `pin matches live id canonical rest id and gateway row id`() {
        val pin =
            PinnedMessage(
                messageId = "local-live",
                restId = "rest-s1-7",
                rowId = 7,
                preview = "text",
                role = "USER",
                pinnedAt = 1L,
            )
        val byRest =
            ChatMessage(
                id = "rest-s1-7",
                role = MessageRole.USER,
                content = "text",
                restId = "rest-s1-7",
                serverRowId = 7,
            )
        val byRowOnly = ChatMessage(id = "another", role = MessageRole.USER, content = "text", serverRowId = 7)
        val unrelated = ChatMessage(id = "other", role = MessageRole.USER, content = "text", serverRowId = 8)

        assertTrue(pin.matches(ChatMessage(id = "local-live", role = MessageRole.USER, content = "text")))
        assertTrue(pin.matches(byRest))
        assertTrue(pin.matches(byRowOnly))
        assertFalse(pin.matches(unrelated))
    }
}
