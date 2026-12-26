package com.m57.hermescontrol.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.VisibleForTesting
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Fork (homie): device-wide "chat preview on the home screen" switch (off by default).
 *
 * While on, each bot row on the home screen shows the first line of its latest chat under the
 * bot name; while off, only the name is shown. A stored choice always wins over the default.
 */
object HomeChatPreviewDisplay {
    private const val FILE_NAME = "homie_home_chat_preview"
    internal const val KEY = "home_chat_preview_visible"
    internal const val DEFAULT = false

    private var prefs: SharedPreferences? = null
    private val _visible = MutableStateFlow(DEFAULT)

    val visible: StateFlow<Boolean> = _visible.asStateFlow()

    fun init(context: Context) {
        val p = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
        prefs = p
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

/** Text under the bot name on the home screen; empty when the preview switch is off. */
internal fun homeRowPreviewText(
    previewEnabled: Boolean,
    sessionPreview: String?,
    description: String,
): String = if (!previewEnabled) "" else sessionPreview?.takeIf { it.isNotBlank() } ?: description
