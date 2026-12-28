package com.m57.hermescontrol.ui.chat.components

import com.m57.hermescontrol.ui.chat.ChatMessage
import com.m57.hermescontrol.ui.chat.DisplayKind
import com.m57.hermescontrol.ui.chat.MessageRole
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Fork (homie): one finished live call, shown in the transcript as a centred
 * `Sprachchat · MM:SS` chip at the point in time the call ended ([endedAtMillis]). Placement by time instead of by message id
 * survives the WS → REST id swap after a reload.
 */
data class VoiceCallEntry(
    val id: String,
    val sessionKey: String,
    val endedAtMillis: Long,
    val durationSeconds: Long,
)

/**
 * App-process log of finished live calls. The gateway has no record type for them, so the entries
 * live only as long as the app process — enough for the "call just ended" context in the chat.
 */
object VoiceCallLog {
    private val _entries = MutableStateFlow<List<VoiceCallEntry>>(emptyList())
    val entries: StateFlow<List<VoiceCallEntry>> = _entries.asStateFlow()

    fun record(
        sessionKey: String,
        durationSeconds: Long,
        endedAtMillis: Long = System.currentTimeMillis(),
    ) {
        if (durationSeconds <= 0L) return
        _entries.update {
            it +
                VoiceCallEntry(
                    id = "voice-call-${System.nanoTime()}",
                    sessionKey = sessionKey,
                    endedAtMillis = endedAtMillis,
                    durationSeconds = durationSeconds,
                )
        }
    }
}

/**
 * Inserts each call entry as a synthetic system row before the first message newer than the end
 * of the call, so the chip sits after the call's own turns.
 */
internal fun withVoiceCallEntries(
    messages: List<ChatMessage>,
    entries: List<VoiceCallEntry>,
): List<ChatMessage> {
    if (entries.isEmpty()) return messages
    val pending = entries.sortedBy { it.endedAtMillis }.toMutableList()
    val result = ArrayList<ChatMessage>(messages.size + entries.size)
    messages.forEach { message ->
        while (pending.isNotEmpty() && pending.first().endedAtMillis < message.timestamp) {
            result += pending.removeAt(0).toMessage()
        }
        result += message
    }
    pending.forEach { result += it.toMessage() }
    return result
}

private fun VoiceCallEntry.toMessage(): ChatMessage =
    ChatMessage(
        id = id,
        role = MessageRole.SYSTEM,
        content = formatVoiceCallDuration(durationSeconds),
        timestamp = endedAtMillis,
        displayKind = DisplayKind.VOICE_CALL,
    )
