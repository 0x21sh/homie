package com.m57.hermescontrol.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.VisibleForTesting
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/**
 * Fork (homie): device-local "bubble chat" switch, one per connection + server profile.
 *
 * When on, agent replies get their own bubble like the user's messages. Off by default, so
 * the chat keeps the upstream full-bleed look until the user turns it on for a bot.
 */
object AgentBubbleStyle {
    private const val FILE_NAME = "homie_agent_bubbles"

    private var prefs: SharedPreferences? = null
    private val _enabled = MutableStateFlow<Set<String>>(emptySet())

    /** Keys (see [AgentDisplayName.key]) of the bots with bubble chat turned on. */
    val enabled: StateFlow<Set<String>> = _enabled.asStateFlow()

    /** Bubble chat state for the active connection and profile. */
    val current: StateFlow<Boolean> by lazy {
        combine(AuthManager.dataScopeFlow, _enabled) { scope, keys ->
            AgentDisplayName.key(scope?.connectionProfileId, scope?.activeProfileId) in keys
        }.stateIn(CoroutineScope(Dispatchers.Default), SharingStarted.Eagerly, false)
    }

    fun init(context: Context) {
        val p = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
        prefs = p
        _enabled.value = p.all.filterValues { it == true }.keys
    }

    fun isEnabled(
        connectionProfileId: String?,
        profileName: String?,
    ): Boolean = AgentDisplayName.key(connectionProfileId, profileName) in _enabled.value

    fun set(
        connectionProfileId: String?,
        profileName: String?,
        on: Boolean,
    ) {
        val k = AgentDisplayName.key(connectionProfileId, profileName)
        _enabled.value = if (on) _enabled.value + k else _enabled.value - k
        prefs?.edit()?.apply { if (on) putBoolean(k, true) else remove(k) }?.apply()
    }

    @VisibleForTesting
    internal fun resetForTest() {
        prefs = null
        _enabled.value = emptySet()
    }
}
