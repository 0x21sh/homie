package com.m57.hermescontrol.voice.live

import com.m57.hermescontrol.data.model.VoiceLiveMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceLiveTranscriptTest {
    private fun caption(
        id: String,
        speaker: LiveSpeaker,
        text: String,
    ) = VoiceLiveCaption(id = id, speaker = speaker, text = text)

    @Test
    fun `toggle off hides every line while the captions stay collected`() {
        val state =
            VoiceLiveUiState(
                phase = VoiceLivePhase.LISTENING,
                showTranscript = false,
                captions = listOf(caption("1", LiveSpeaker.ASSISTANT, "Hallo")),
                liveHearingText = "Ich höre",
            )

        assertTrue(state.transcriptLines().isEmpty())
        assertEquals(1, state.captions.size)
    }

    @Test
    fun `live hearing follows the settled lines and replaces an earlier provisional line`() {
        val state =
            VoiceLiveUiState(
                phase = VoiceLivePhase.LISTENING,
                captions = listOf(caption("1", LiveSpeaker.ASSISTANT, "Hallo"), caption("2", LiveSpeaker.USER, "Hi")),
                liveHearingText = "und noch",
            )

        val lines = state.transcriptLines()

        assertEquals(listOf("Hallo", "Hi", "und noch"), lines.map { it.text })
        assertTrue(lines.last().isProvisional)
    }

    @Test
    fun `transcript keeps only the newest lines when the call ran long`() {
        val captions = (1..12).map { caption(it.toString(), LiveSpeaker.ASSISTANT, "Zeile $it") }
        val state = VoiceLiveUiState(phase = VoiceLivePhase.LISTENING, captions = captions)

        val lines = state.transcriptLines(maxLines = 5)

        assertEquals(listOf("Zeile 8", "Zeile 9", "Zeile 10", "Zeile 11", "Zeile 12"), lines.map { it.text })
    }

    @Test
    fun `voice lists follow the live route and engines without a voice choice stay empty`() {
        assertEquals(30, VoiceLiveVoices.GEMINI_LIVE.size)
        assertTrue("Kore" in VoiceLiveVoices.GEMINI_LIVE)
        assertEquals(listOf("eve", "ara", "rex", "sal", "leo"), VoiceLiveVoices.forEngine(VoiceLiveMode.GROK_LIVE))
        assertTrue(VoiceLiveVoices.forEngine(VoiceLiveMode.GPT_LIVE).isEmpty())
        assertTrue(VoiceLiveVoices.forEngine(VoiceLiveMode.ELEVENLABS_LIVE).isEmpty())
        assertTrue(VoiceLiveVoices.forEngine(null).isEmpty())
        assertEquals("Eve", VoiceLiveVoices.label("eve"))
    }
}
