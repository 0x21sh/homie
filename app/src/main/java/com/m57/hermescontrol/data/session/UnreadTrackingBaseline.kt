package com.m57.hermescontrol.data.session

import android.content.Context

/**
 * Fork (homie): epoch seconds since which this phone tracks read state for chats the backend never
 * marked read. Written once on first use; chats last active before it stay quiet on Home.
 */
object UnreadTrackingBaseline {
    private const val PREFS = "homie_unread_tracking"
    private const val KEY_SINCE = "since_epoch_seconds"

    fun since(context: Context): Double {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val stored = prefs.getLong(KEY_SINCE, 0L)
        if (stored > 0L) return stored / 1_000.0
        val now = System.currentTimeMillis()
        prefs.edit().putLong(KEY_SINCE, now).apply()
        return now / 1_000.0
    }
}
