package com.m57.hermescontrol.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.VisibleForTesting
import com.m57.hermescontrol.data.model.VoiceInputMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Fork (homie): device-wide "collapse keyboard after sending" switch.
 *
 * When on (default), a sent chat message hides the IME and clears the composer focus, so the
 * transcript is back to full height while the reply streams in. This also covers dictation that
 * sends itself: the composer then skips its post-recording focus restore.
 */
object ComposerKeyboardBehavior {
    private const val FILE_NAME = "homie_composer_keyboard"
    internal const val KEY = "collapse_after_send"
    internal const val DEFAULT = true

    private var prefs: SharedPreferences? = null
    private val _collapseAfterSend = MutableStateFlow(DEFAULT)

    val collapseAfterSend: StateFlow<Boolean> = _collapseAfterSend.asStateFlow()

    fun init(context: Context) {
        val p = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
        prefs = p
        _collapseAfterSend.value = p.getBoolean(KEY, DEFAULT)
    }

    fun isCollapseAfterSendEnabled(): Boolean = _collapseAfterSend.value

    fun setCollapseAfterSend(on: Boolean) {
        _collapseAfterSend.value = on
        prefs?.edit()?.putBoolean(KEY, on)?.apply()
    }

    @VisibleForTesting
    internal fun resetForTest() {
        prefs = null
        _collapseAfterSend.value = DEFAULT
    }
}

/** Whether a successful send should hide the keyboard and drop the composer focus. */
internal fun shouldCollapseKeyboardAfterSend(collapseEnabled: Boolean): Boolean = collapseEnabled

/**
 * Same question for a recorded clip. It goes out by itself as a voice message or as dictation with
 * auto-send; otherwise the transcript lands in the composer for review and the keyboard stays.
 */
internal fun shouldCollapseKeyboardAfterVoiceNoteSend(
    collapseEnabled: Boolean,
    voiceInputMode: VoiceInputMode,
    autoSendDictation: Boolean,
): Boolean =
    shouldCollapseKeyboardAfterSend(collapseEnabled) &&
        (voiceInputMode == VoiceInputMode.VOICE_MESSAGE || autoSendDictation)

/**
 * Whether the composer should bring the keyboard back once a recording ends.
 *
 * [keyboardWasUp] is the snapshot taken at recording start. With collapse-after-send on and an
 * armed dictation auto-send (empty draft at start), the transcript is about to be sent, so the
 * keyboard must stay down instead of popping up between recording end and send.
 */
internal fun shouldRestoreKeyboardAfterRecording(
    keyboardWasUp: Boolean,
    collapseEnabled: Boolean,
    autoSendArmed: Boolean,
    draftAtStart: Boolean,
): Boolean = keyboardWasUp && !(collapseEnabled && autoSendArmed && !draftAtStart)
