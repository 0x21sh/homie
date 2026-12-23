package com.m57.hermescontrol.voice.live

/**
 * The part of a Live Voice call's user speech that never became a chat turn, ready to be filed
 * into the bot chat when the call ends. Words already covered by a delegation stay out so the
 * chat never gets a duplicate prompt, and stop/hang-up commands are not chat content.
 */
object VoiceLiveFinalTranscript {
    fun unhandledUserWords(
        transcript: List<LiveTranscriptFragment>,
        delegatedThrough: LiveTranscriptFragment?,
    ): String {
        val start = delegatedThrough?.let { transcript.lastIndexOf(it) + 1 } ?: 0
        val userTurns = mutableListOf<String>()
        var current: StringBuilder? = null
        for (fragment in transcript.subList(start.coerceAtLeast(0), transcript.size)) {
            if (fragment.speaker == LiveSpeaker.USER) {
                current = (current ?: StringBuilder().also { userTurns.add("") }).append(fragment.text)
                userTurns[userTurns.lastIndex] = current.toString()
            } else {
                current = null
            }
        }
        return userTurns
            .map { it.replace(WHITESPACE, " ").trim() }
            .filter { it.isNotEmpty() && !LiveVoicePromptBuilder.isStopPhrase(it) }
            .joinToString(" ")
    }

    private val WHITESPACE = Regex("\\s+")
}
