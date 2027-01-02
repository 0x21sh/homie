package com.m57.hermescontrol.ui.chat.components

import com.m57.hermescontrol.data.model.VoiceLiveStatusResponse
import com.m57.hermescontrol.voice.audio.CallAudioRoute

/** Pure visibility rule for the dedicated composer Live Call trigger button. */
fun shouldShowLiveCallButton(
    isConnected: Boolean,
    status: VoiceLiveStatusResponse?,
    isRecordingVoice: Boolean,
    isTranscribingVoiceNote: Boolean,
): Boolean {
    if (!isConnected || isRecordingVoice || isTranscribingVoiceNote) return false
    val normalized = status?.normalized() ?: return false
    return normalized.activeLiveEngine != null
}

/** Format elapsed seconds as `MM:SS` (or `H:MM:SS` over an hour). */
fun formatElapsedCallTime(elapsedSeconds: Long): String {
    val safe = maxOf(0L, elapsedSeconds)
    val hours = safe / 3_600L
    val minutes = (safe % 3_600L) / 60L
    val seconds = safe % 60L
    return if (hours > 0L) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}

/** Cycle to the next available [CallAudioRoute]. */
fun nextAudioRoute(
    current: CallAudioRoute,
    available: Set<CallAudioRoute>,
): CallAudioRoute {
    val order = listOf(CallAudioRoute.EARPIECE, CallAudioRoute.SPEAKER, CallAudioRoute.BLUETOOTH)
    val candidates = order.filter { it in available }
    if (candidates.isEmpty()) return current
    val idx = candidates.indexOf(current)
    return candidates[(idx + 1) % candidates.size]
}
