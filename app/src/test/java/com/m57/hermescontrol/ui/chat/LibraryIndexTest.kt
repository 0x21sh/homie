package com.m57.hermescontrol.ui.chat

import com.m57.hermescontrol.data.model.Attachment
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryIndexTest {
    private val message =
        ChatMessage(
            role = MessageRole.ASSISTANT,
            content = "```html\n<html><body>private body</body></html>\n```",
            attachments =
                listOf(
                    Attachment("https://host/file?token=secret", "REPORT.PDF", "application/octet-stream"),
                ),
            serverRowId = 12L,
        )

    @Test
    fun `#174 index retains separate file and artifact without credentials or body`() {
        val refs = message.libraryItems("one").map { it.ref }
        assertEquals(2, refs.size)
        assertTrue(refs.first().pdf)
        val serialized = Json.encodeToString(refs)
        assertFalse(serialized.contains("secret"))
        assertFalse(serialized.contains("private body"))
        assertTrue(message.copy(serverRowId = null).libraryItems("one").isEmpty())
        assertTrue(message.copy(isStreaming = true).libraryItems("one").isEmpty())
    }

    @Test
    fun `#174 refreshing a row replaces metadata without collapsing same names across chats`() {
        val old = message.libraryItems("one").map { it.ref }
        val other = message.libraryItems("two").map { it.ref }
        val updated = old.first().copy(name = "new.pdf")
        val merged = mergeLibrary(old + other, listOf(updated) + old.drop(1))
        assertEquals(4, merged.size)
        assertTrue(updated in merged)
        assertFalse(old.first() in merged)
        assertTrue(merged.containsAll(other))
    }
}
