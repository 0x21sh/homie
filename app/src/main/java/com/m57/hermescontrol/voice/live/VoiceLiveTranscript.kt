package com.m57.hermescontrol.voice.live

/** How many transcript lines the call sheet keeps visible under the avatar. */
const val DEFAULT_TRANSCRIPT_LINES: Int = 8

/** One line the in-call transcript shows under the avatar, straight from the live session. */
data class VoiceLiveTranscriptLine(
    val speaker: LiveSpeaker,
    val text: String,
    val isProvisional: Boolean = false,
)

/**
 * The lines the call sheet shows beneath the avatar: the latest captions the session delivered
 * plus the vendor's live hypothesis while the user is still speaking. Empty when the transcript
 * toggle is off — the toggle is display-only, the captions keep being collected for the chat.
 */
fun VoiceLiveUiState.transcriptLines(maxLines: Int = DEFAULT_TRANSCRIPT_LINES): List<VoiceLiveTranscriptLine> {
    if (!showTranscript) return emptyList()
    val lines = ArrayDeque<VoiceLiveTranscriptLine>()
    captions.forEach { caption ->
        lines.addLast(
            VoiceLiveTranscriptLine(
                speaker = caption.speaker,
                text = caption.text,
                isProvisional = caption.isProvisional,
            ),
        )
    }
    val hearing = liveHearingText.trim()
    if (hearing.isNotEmpty()) {
        if (lines.lastOrNull()?.isProvisional == true) lines.removeLast()
        lines.addLast(VoiceLiveTranscriptLine(LiveSpeaker.USER, hearing, isProvisional = true))
    }
    return if (lines.size <= maxLines) lines.toList() else lines.takeLast(maxLines)
}
