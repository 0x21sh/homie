package com.m57.hermescontrol.ui.chat.components

import com.m57.hermescontrol.ui.chat.ChatMessage
import com.m57.hermescontrol.ui.chat.MessageRole
import org.junit.Assert.assertEquals
import org.junit.Test

class ChatUnreadResumeTest {
    @Test
    fun `jumping over an unread reply leaves the cursor before the gap`() {
        val replies = listOf(reply("first", 12), reply("second", 17), reply("third", 18))

        assertEquals(12L, readThroughVisibleReplies(replies, 10, setOf("first", "third")))
        assertEquals(18L, readThroughVisibleReplies(replies, 12, setOf("second", "third")))
    }

    @Test
    fun `a live reply blocks advancement until its stable row is known`() {
        val live = reply("live", null)
        val later = reply("later", 17)
        val seen = setOf("live", "later")

        assertEquals(10L, readThroughVisibleReplies(listOf(live, later), 10, seen))
        assertEquals(17L, readThroughVisibleReplies(listOf(live.copy(serverRowId = 12), later), 10, seen))
    }

    @Test
    fun `a cached transcript waits for server history before deciding there is nothing unread`() {
        assertEquals(OpeningStep.WAIT, openingStep(false, true, historySettled = false, canLoadOlder = true))
        assertEquals(OpeningStep.RESOLVE, openingStep(true, true, historySettled = false, canLoadOlder = true))
        assertEquals(OpeningStep.RESOLVE, openingStep(false, true, historySettled = true, canLoadOlder = true))
    }

    @Test
    fun `a boundary above the loaded page is paged for within a bound`() {
        assertEquals(OpeningStep.LOAD_OLDER, openingStep(true, false, historySettled = true, canLoadOlder = true))
        assertEquals(OpeningStep.RESOLVE, openingStep(true, false, historySettled = true, canLoadOlder = false))
    }

    private fun reply(
        id: String,
        row: Long?,
    ): ChatMessage = ChatMessage(id = id, role = MessageRole.ASSISTANT, content = "Reply", serverRowId = row)
}
