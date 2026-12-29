package com.m57.hermescontrol.ui.chat.components

import com.m57.hermescontrol.ui.chat.ChatMessage
import com.m57.hermescontrol.ui.chat.DisplayKind
import com.m57.hermescontrol.ui.chat.MessageRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
        sessionKey: String = "s",
        dismissed: Boolean = false,
    ) = VoiceCallEntry(
        id = id,
        sessionKey = sessionKey,
        endedAtMillis = endedAt,
        durationSeconds = seconds,
        bannerDismissed = dismissed,
    )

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

    @Test
    fun resumeBannerOffersTheLatestCallOfThisChatWithinThirtyMinutes() {
        val now = 10_000_000L
        val entries =
            listOf(
                call("older", now - 20 * 60_000L, sessionKey = "chat-a"),
                call("latest", now - 5 * 60_000L, sessionKey = "chat-a"),
                call("other-chat", now - 60_000L, sessionKey = "chat-b"),
            )
        assertEquals("latest", resumeBannerEntry(entries, "chat-a", now)?.id)
        assertNull(resumeBannerEntry(entries, "chat-c", now))
    }

    @Test
    fun resumeBannerExpiresAfterThirtyMinutes() {
        val now = 10_000_000L
        val entries = listOf(call("at-boundary", now - VOICE_CALL_RESUME_WINDOW_MILLIS))
        assertEquals("at-boundary", resumeBannerEntry(entries, "s", now)?.id)
        assertNull(resumeBannerEntry(entries, "s", now + 1_000L))
    }

    @Test
    fun dismissedBannerIsNotOfferedAgainButTheCallChipStays() {
        val now = 10_000_000L
        val entries = listOf(call("dismissed", now - 60_000L, dismissed = true))
        assertNull(resumeBannerEntry(entries, "s", now))
        assertEquals(listOf("dismissed"), withVoiceCallEntries(emptyList(), entries).map { it.id })
    }
}
