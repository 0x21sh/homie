package com.m57.hermescontrol.data.repository

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Fork (homie): cross-screen signal that the active profile's voice-live provider changed.
 *
 * The speech-provider screen writes `voice.voice_chat_mode` and emits here; a live chat screen
 * listens and refetches `/api/audio/voice-live/status`, otherwise its cached engine stays stale
 * until the next gateway reconnect.
 */
object VoiceLiveStatusInvalidation {
    private val _events = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val events: SharedFlow<Unit> = _events.asSharedFlow()

    fun notifyChanged() {
        _events.tryEmit(Unit)
    }
}
