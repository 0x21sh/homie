package com.m57.hermescontrol.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.VisibleForTesting
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Fork (homie): device-wide "show context row" switch (on by default).
 *
 * While on, the chat shows the context-window meter row above the composer. Stored per device,
 * not per profile, so it survives app restarts and profile switches.
 */
object ContextRowDisplay {
    private const val FILE_NAME = "homie_context_row_display"
    internal const val KEY = "context_row_visible"
    internal const val DEFAULT = true

    // Earlier builds stored the inverted switch "suppress_tool_output" in another file.
    private const val LEGACY_FILE_NAME = "homie_tool_output_display"
    private const val LEGACY_KEY = "suppress_tool_output"

    private var prefs: SharedPreferences? = null
    private val _visible = MutableStateFlow(DEFAULT)

    val visible: StateFlow<Boolean> = _visible.asStateFlow()

    fun init(context: Context) {
        val p = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
        prefs = p
        if (!p.contains(KEY)) {
            val legacy = context.getSharedPreferences(LEGACY_FILE_NAME, Context.MODE_PRIVATE)
            val legacySuppressed = if (legacy.contains(LEGACY_KEY)) legacy.getBoolean(LEGACY_KEY, false) else null
            p.edit().putBoolean(KEY, migratedContextRowVisible(legacySuppressed)).apply()
            legacy.edit().clear().apply()
        }
        _visible.value = p.getBoolean(KEY, DEFAULT)
    }

    fun setVisible(on: Boolean) {
        _visible.value = on
        prefs?.edit()?.putBoolean(KEY, on)?.apply()
    }

    @VisibleForTesting
    internal fun resetForTest() {
        prefs = null
        _visible.value = DEFAULT
    }
}

/** Maps the legacy inverted "suppress_tool_output" value (null = never set) onto the new switch. */
internal fun migratedContextRowVisible(legacySuppressed: Boolean?): Boolean = legacySuppressed != true
