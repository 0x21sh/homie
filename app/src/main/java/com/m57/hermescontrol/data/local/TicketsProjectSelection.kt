package com.m57.hermescontrol.data.local

import android.content.Context
import android.content.SharedPreferences

/** Remembers the last Tickets project per local connection profile. */
interface TicketsProjectSelection {
    fun selected(connectionProfileId: String): String?

    fun select(
        connectionProfileId: String,
        projectKey: String,
    )
}

/**
 * Fork (homie): small device-local preference store. A project key belongs to a connection profile,
 * not to a Hermes profile, and survives switching between them.
 */
object SharedTicketsProjectSelection : TicketsProjectSelection {
    private const val FILE_NAME = "homie_tickets_projects"
    private const val KEY_PREFIX = "selected:"

    private var prefs: SharedPreferences? = null
    private val fallback = mutableMapOf<String, String>()

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
    }

    override fun selected(connectionProfileId: String): String? =
        prefs?.getString(KEY_PREFIX + connectionProfileId, null) ?: fallback[connectionProfileId]

    override fun select(
        connectionProfileId: String,
        projectKey: String,
    ) {
        fallback[connectionProfileId] = projectKey
        prefs?.edit()?.putString(KEY_PREFIX + connectionProfileId, projectKey)?.apply()
    }

    internal fun resetForTest() {
        prefs = null
        fallback.clear()
    }
}
