package com.m57.hermescontrol.ui.chat.components

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.VisibleForTesting
import com.m57.hermescontrol.ui.chat.ChatMessage
import com.m57.hermescontrol.ui.chat.DisplayKind
import com.m57.hermescontrol.ui.chat.MessageRole
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject

/**
 * Fork (homie): one finished live call, shown in the transcript as a centred
 * `Sprachchat · MM:SS` chip at the point in time the call ended ([endedAtMillis]).
 * Placement by time instead of by message id survives the WS → REST id swap after a reload.
 *
 * [bannerDismissed] is set when the user answered the "Weiter, wo ihr aufgehört habt" banner
 * with "Neu starten" / "Fortsetzen", so the banner stays gone while the call chip remains.
 */
data class VoiceCallEntry(
    val id: String,
    val sessionKey: String,
    val endedAtMillis: Long,
    val durationSeconds: Long,
    val bannerDismissed: Boolean = false,
)

/** How long after a call the chat offers to continue it. */
internal const val VOICE_CALL_RESUME_WINDOW_MILLIS: Long = 30 * 60 * 1000L

/**
 * App log of finished live calls. The gateway has no record type for them, so the entries are
 * stored in a small SharedPreferences file — enough to survive an app restart for the
 * "call just ended" context in the chat and the 30-minute resume banner.
 */
object VoiceCallLog {
    private const val FILE_NAME = "homie_voice_call_log"
    private const val KEY_ENTRIES = "entries"
    private const val MAX_ENTRIES = 50
    private const val MAX_AGE_MILLIS = 24 * 60 * 60 * 1000L

    private var prefs: SharedPreferences? = null
    private val _entries = MutableStateFlow<List<VoiceCallEntry>>(emptyList())
    val entries: StateFlow<List<VoiceCallEntry>> = _entries.asStateFlow()

    fun init(context: Context) {
        val p = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
        prefs = p
        _entries.value = pruneEntries(loadEntries(p), System.currentTimeMillis())
    }

    fun record(
        sessionKey: String,
        durationSeconds: Long,
        endedAtMillis: Long = System.currentTimeMillis(),
    ) {
        if (durationSeconds <= 0L) return
        _entries.update { current ->
            pruneEntries(
                current +
                    VoiceCallEntry(
                        id = "voice-call-${System.nanoTime()}",
                        sessionKey = sessionKey,
                        endedAtMillis = endedAtMillis,
                        durationSeconds = durationSeconds,
                    ),
                endedAtMillis,
            ).takeLast(MAX_ENTRIES)
        }
        persist()
    }

    /** Answers the resume banner for [sessionKey] without removing the call chip. */
    fun dismissResumeBanner(sessionKey: String) {
        _entries.update { current ->
            current.map { entry ->
                if (entry.sessionKey == sessionKey && !entry.bannerDismissed) {
                    entry.copy(bannerDismissed = true)
                } else {
                    entry
                }
            }
        }
        persist()
    }

    @VisibleForTesting
    internal fun resetForTest() {
        prefs = null
        _entries.value = emptyList()
    }

    private fun pruneEntries(
        entries: List<VoiceCallEntry>,
        nowMillis: Long,
    ): List<VoiceCallEntry> = entries.filter { nowMillis - it.endedAtMillis <= MAX_AGE_MILLIS }

    private fun loadEntries(prefs: SharedPreferences): List<VoiceCallEntry> {
        val raw = prefs.getString(KEY_ENTRIES, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                VoiceCallEntry(
                    id = item.optString("id"),
                    sessionKey = item.optString("sessionKey"),
                    endedAtMillis = item.optLong("endedAtMillis"),
                    durationSeconds = item.optLong("durationSeconds"),
                    bannerDismissed = item.optBoolean("bannerDismissed", false),
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun persist() {
        val p = prefs ?: return
        val array = JSONArray()
        _entries.value.forEach { entry ->
            array.put(
                JSONObject().apply {
                    put("id", entry.id)
                    put("sessionKey", entry.sessionKey)
                    put("endedAtMillis", entry.endedAtMillis)
                    put("durationSeconds", entry.durationSeconds)
                    put("bannerDismissed", entry.bannerDismissed)
                },
            )
        }
        p.edit().putString(KEY_ENTRIES, array.toString()).apply()
    }
}

/**
 * The call the chat should offer to continue: the most recent call of [sessionKey] that ended
 * within [windowMillis], unless the user already answered its banner.
 */
internal fun resumeBannerEntry(
    entries: List<VoiceCallEntry>,
    sessionKey: String,
    nowMillis: Long,
    windowMillis: Long = VOICE_CALL_RESUME_WINDOW_MILLIS,
): VoiceCallEntry? =
    entries
        .asSequence()
        .filter { it.sessionKey == sessionKey && !it.bannerDismissed }
        .filter { entry ->
            val age = nowMillis - entry.endedAtMillis
            age in 0L..windowMillis
        }.maxByOrNull { it.endedAtMillis }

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
