package com.m57.hermescontrol.voice.live

import org.junit.Assert.assertEquals
import org.junit.Test

class VoiceLiveFinalTranscriptTest {
    @Test
    fun `keeps user words not covered by a delegation and ignores assistant speech`() {
        val first = LiveTranscriptFragment(LiveSpeaker.USER, "Check Lisbon", 0L, 100L)
        val delegated = LiveTranscriptFragment(LiveSpeaker.USER, "and Rome", 200L, 300L)
        val transcript =
            listOf(
                first,
                LiveTranscriptFragment(LiveSpeaker.ASSISTANT, "It is sunny.", 400L, 500L),
                delegated,
                LiveTranscriptFragment(LiveSpeaker.ASSISTANT, "Rome is warm.", 600L, 700L),
                LiveTranscriptFragment(LiveSpeaker.USER, "save that", 800L, 900L),
            )

        assertEquals("save that", VoiceLiveFinalTranscript.unhandledUserWords(transcript, delegated))
    }

    @Test
    fun `without a delegation files all spoken user words`() {
        val transcript =
            listOf(
                LiveTranscriptFragment(LiveSpeaker.USER, "Check", 0L, 100L),
                LiveTranscriptFragment(LiveSpeaker.USER, " Paris", 200L, 300L),
                LiveTranscriptFragment(LiveSpeaker.ASSISTANT, "Sure.", 400L, 500L),
            )

        assertEquals("Check Paris", VoiceLiveFinalTranscript.unhandledUserWords(transcript, null))
    }

    @Test
    fun `files every user turn of a multi-exchange call, not only the last one`() {
        val transcript =
            listOf(
                LiveTranscriptFragment(LiveSpeaker.USER, "How is Lisbon?", 0L, 100L),
                LiveTranscriptFragment(LiveSpeaker.ASSISTANT, "Sunny.", 200L, 300L),
                LiveTranscriptFragment(LiveSpeaker.USER, "And Rome?", 400L, 500L),
                LiveTranscriptFragment(LiveSpeaker.ASSISTANT, "Warm.", 600L, 700L),
                LiveTranscriptFragment(LiveSpeaker.USER, "Goodbye", 800L, 900L),
            )

        assertEquals("How is Lisbon? And Rome?", VoiceLiveFinalTranscript.unhandledUserWords(transcript, null))
    }

    @Test
    fun `empty speech, assistant-only calls and stop phrases produce no message`() {
        assertEquals("", VoiceLiveFinalTranscript.unhandledUserWords(emptyList(), null))
        assertEquals(
            "",
            VoiceLiveFinalTranscript.unhandledUserWords(
                listOf(LiveTranscriptFragment(LiveSpeaker.ASSISTANT, "Hello", 0L, 100L)),
                null,
            ),
        )
        assertEquals(
            "",
            VoiceLiveFinalTranscript.unhandledUserWords(
                listOf(LiveTranscriptFragment(LiveSpeaker.USER, "Goodbye", 0L, 100L)),
                null,
            ),
        )
    }
}
