package com.m57.hermescontrol.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.VisibleForTesting
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Fork (homie): device-wide "suppress tool output" switch (off by default).
 *
 * While on, the chat hides the context-window meter row above the composer. Stored per device,
 * not per profile, so it survives app restarts and profile switches.
 */
object ToolOutputDisplay {
    private const val FILE_NAME = "homie_tool_output_display"
    internal const val KEY = "suppress_tool_output"
    internal const val DEFAULT = false

    private var prefs: SharedPreferences? = null
    private val _suppressed = MutableStateFlow(DEFAULT)

    val suppressed: StateFlow<Boolean> = _suppressed.asStateFlow()

    fun init(context: Context) {
        val p = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
        prefs = p
        _suppressed.value = p.getBoolean(KEY, DEFAULT)
    }

    fun setSuppressed(on: Boolean) {
        _suppressed.value = on
        prefs?.edit()?.putBoolean(KEY, on)?.apply()
    }

    @VisibleForTesting
    internal fun resetForTest() {
        prefs = null
        _suppressed.value = DEFAULT
    }
}

/** Whether the chat renders the context-window meter above the composer. */
internal fun shouldShowContextUsageRow(toolOutputSuppressed: Boolean): Boolean = !toolOutputSuppressed
