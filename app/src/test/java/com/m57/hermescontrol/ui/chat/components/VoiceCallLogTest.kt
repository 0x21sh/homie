package com.m57.hermescontrol.ui.chat.components

import com.m57.hermescontrol.ui.chat.ChatMessage
import com.m57.hermescontrol.ui.chat.DisplayKind
import com.m57.hermescontrol.ui.chat.MessageRole
import org.junit.Assert.assertEquals
import org.junit.Test

class VoiceCallLogTest {
    private fun msg(
        id: String,
        ts: Long,
    ) = ChatMessage(id = id, role = MessageRole.USER, content = id, timestamp = ts)

    private fun call(
        id: String,
        endedAt: Long,
        seconds: Long = 6,
    ) = VoiceCallEntry(id = id, sessionKey = "s", endedAtMillis = endedAt, durationSeconds = seconds)

    @Test
    fun callChipSitsAfterTheTurnsOfTheCallAndBeforeLaterMessages() {
        val merged =
            withVoiceCallEntries(
                listOf(msg("a", 100), msg("b", 200), msg("c", 300)),
                listOf(call("late", 250), call("early", 150)),
            )
        assertEquals(listOf("a", "early", "b", "late", "c"), merged.map { it.id })
        val chip = merged[1]
        assertEquals(MessageRole.SYSTEM, chip.role)
        assertEquals(DisplayKind.VOICE_CALL, chip.displayKind)
        assertEquals("00:06", chip.content)
    }

    @Test
    fun callEndingAfterTheLastMessageIsAppended() {
        val merged = withVoiceCallEntries(listOf(msg("a", 100)), listOf(call("x", 500)))
        assertEquals(listOf("a", "x"), merged.map { it.id })
    }

    @Test
    fun durationRollsHoursIntoMinutes() {
        assertEquals("61:05", formatVoiceCallDuration(3665))
    }
}
