package com.m57.hermescontrol.voice.live

import com.m57.hermescontrol.data.model.VoiceLiveMode

/**
 * Provider voices for the live engines whose route accepts a per-session voice choice, mirrored
 * from the gateway's live route (`speech/voice/gemini_live.py::GEMINI_LIVE_VOICES`,
 * `speech/voice/grok_live.py::GROK_LIVE_VOICES`). Nothing is invented here: an engine whose
 * session route ignores `voice` (`gpt-live`, `elevenlabs-live`) lists no voices, so the call
 * sheet hides the picker for it.
 */
object VoiceLiveVoices {
    /** `gemini-live`: the voice is locked into the minted ephemeral token's setup. */
    val GEMINI_LIVE: List<String> =
        listOf(
            "Puck",
            "Kore",
            "Charon",
            "Fenrir",
            "Aoede",
            "Leda",
            "Orus",
            "Zephyr",
            "Callirrhoe",
            "Autonoe",
            "Enceladus",
            "Iapetus",
            "Umbriel",
            "Algieba",
            "Despina",
            "Erinome",
            "Algenib",
            "Rasalgethi",
            "Laomedeia",
            "Achernar",
            "Alnilam",
            "Schedar",
            "Gacrux",
            "Pulcherrima",
            "Achird",
            "Zubenelgenubi",
            "Vindemiatrix",
            "Sadachbia",
            "Sadaltager",
            "Sulafat",
        )

    /** `grok-live`: the realtime session's `session.voice`. */
    val GROK_LIVE: List<String> = listOf("eve", "ara", "rex", "sal", "leo")

    fun forEngine(engine: VoiceLiveMode?): List<String> =
        when (engine) {
            VoiceLiveMode.GEMINI_LIVE -> GEMINI_LIVE
            VoiceLiveMode.GROK_LIVE -> GROK_LIVE
            else -> emptyList()
        }

    /** True when the running call can switch to a voice the user picked from [forEngine]. */
    fun supportsVoiceChoice(engine: VoiceLiveMode?): Boolean = forEngine(engine).isNotEmpty()

    /** Label for a voice chip; the wire value stays the provider's own spelling. */
    fun label(voice: String): String = voice.replaceFirstChar { it.uppercase() }
}
