package com.m57.hermescontrol.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.VisibleForTesting
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Fork (homie): device-wide "bubble chat" switch, shared by every connection, profile and bot.
 *
 * When on, agent replies get their own bubble like the user's messages. On by default; turning
 * it off restores the upstream full-bleed look.
 *
 * Older builds stored one boolean per bot key; on load those are folded into the global
 * switch (on if any bot had it on) and removed. An already stored global value always wins, and
 * the default itself is never stored.
 */
object AgentBubbleStyle {
    private const val FILE_NAME = "homie_agent_bubbles"
    internal const val GLOBAL_KEY = "__global_enabled"
    internal const val DEFAULT = true

    private var prefs: SharedPreferences? = null
    private val _current = MutableStateFlow(DEFAULT)

    /** Global bubble chat state. */
    val current: StateFlow<Boolean> = _current.asStateFlow()

    fun init(context: Context) {
        val p = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
        prefs = p
        _current.value = migrate(p) ?: DEFAULT
    }

    fun isEnabled(): Boolean = _current.value

    fun set(on: Boolean) {
        _current.value = on
        prefs?.edit()?.putBoolean(GLOBAL_KEY, on)?.apply()
    }

    /** Folds legacy per-bot keys into the global value and removes them; null = never set. */
    private fun migrate(p: SharedPreferences): Boolean? {
        val all = p.all
        val legacy = all.filterKeys { it != GLOBAL_KEY }
        val legacyOn = if (legacy.isEmpty()) null else legacy.containsValue(true)
        val value = all[GLOBAL_KEY] as? Boolean ?: legacyOn
        if (legacy.isNotEmpty()) {
            p
                .edit()
                .apply {
                    legacy.keys.forEach { remove(it) }
                    value?.let { putBoolean(GLOBAL_KEY, it) }
                }.apply()
        }
        return value
    }

    @VisibleForTesting
    internal fun resetForTest() {
        prefs = null
        _current.value = DEFAULT
    }
}
