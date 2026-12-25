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
 * When on, agent replies get their own bubble like the user's messages. Off by default, so
 * the chat keeps the upstream full-bleed look until the user turns it on.
 *
 * Older builds stored one boolean per bot key; on load those are folded into the global
 * switch (on if any bot had it on) and removed.
 */
object AgentBubbleStyle {
    private const val FILE_NAME = "homie_agent_bubbles"
    internal const val GLOBAL_KEY = "__global_enabled"

    private var prefs: SharedPreferences? = null
    private val _current = MutableStateFlow(false)

    /** Global bubble chat state. */
    val current: StateFlow<Boolean> = _current.asStateFlow()

    fun init(context: Context) {
        val p = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
        prefs = p
        _current.value = migrate(p)
    }

    fun isEnabled(): Boolean = _current.value

    fun set(on: Boolean) {
        _current.value = on
        prefs?.edit()?.putBoolean(GLOBAL_KEY, on)?.apply()
    }

    /** Resolves the global value from stored prefs, folding in and clearing legacy per-bot keys. */
    @VisibleForTesting
    internal fun resolve(all: Map<String, *>): Boolean {
        val global = all[GLOBAL_KEY] as? Boolean
        val legacyOn = all.any { (k, v) -> k != GLOBAL_KEY && v == true }
        return (global ?: false) || legacyOn
    }

    private fun migrate(p: SharedPreferences): Boolean {
        val all = p.all
        val value = resolve(all)
        val legacy = all.keys.filter { it != GLOBAL_KEY }
        if (legacy.isNotEmpty() || all[GLOBAL_KEY] != value) {
            p
                .edit()
                .apply {
                    legacy.forEach { remove(it) }
                    putBoolean(GLOBAL_KEY, value)
                }.apply()
        }
        return value
    }

    @VisibleForTesting
    internal fun resetForTest() {
        prefs = null
        _current.value = false
    }
}
