package com.m57.hermescontrol.voice.live

import android.util.Log

/**
 * One tag for the whole live-voice path, so `adb logcat -s VoiceLive` shows a call end to end.
 *
 * Lines are structured `key=value` fields: who (`hold`, `open`, `aside`, `recovery`, `join`,
 * `delegate`), the delegation `id`, its `source` (vendor / recovered / aside), the prompt length,
 * the hold duration and the `outcome` with a `reason` when it was not sent.
 */
object VoiceLiveLog {
    const val TAG = "VoiceLive"

    /** `android.util.Log` is not mocked in JVM unit tests: probe once instead of throwing per line. */
    private val available: Boolean by lazy {
        runCatching { Log.isLoggable(TAG, Log.INFO) }.getOrDefault(false)
    }

    fun info(line: String) {
        if (available) Log.i(TAG, line)
    }
}
