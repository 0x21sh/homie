package com.m57.hermescontrol.ui.chat.orbit

import com.m57.hermescontrol.voice.live.LiveSpeaker
import com.m57.hermescontrol.voice.live.VoiceLiveTranscriptLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Fork (homie): pure helpers of the chat live dock. */
class OrbitLiveVoiceDockLogicTest {
    @Test
    fun nextLiveVoice_cyclesThroughTheEngineVoices() {
        assertEquals("Charon", nextLiveVoice("Kore", listOf("Puck", "Kore", "Charon")))
        assertEquals("Puck", nextLiveVoice("Charon", listOf("Puck", "Kore", "Charon")))
        // A voice the engine does not list starts over at its first entry.
        assertEquals("Puck", nextLiveVoice("Unknown", listOf("Puck", "Kore")))
    }

    @Test
    fun nextLiveVoice_isNullWithoutAChoice() {
        assertNull(nextLiveVoice("eve", listOf("eve")))
        assertNull(nextLiveVoice("", emptyList()))
    }

    @Test
    fun formatLiveTranscript_prefixesEachSpeaker() {
        val lines =
            listOf(
                VoiceLiveTranscriptLine(speaker = LiveSpeaker.USER, text = "Hallo"),
                VoiceLiveTranscriptLine(speaker = LiveSpeaker.ASSISTANT, text = "Hi"),
            )
        assertEquals("Du: Hallo\nBot: Hi", formatLiveTranscript(lines, "Du", "Bot"))
        assertEquals("", formatLiveTranscript(emptyList(), "Du", "Bot"))
    }
}
