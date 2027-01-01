package com.m57.hermescontrol.data.session

import android.content.Context
import android.content.SharedPreferences
import com.m57.hermescontrol.data.local.DataScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** This device's read-through row, independent of the shared session watermark. */
internal object ChatReadCursorStore {
    private const val PREFS_NAME = "chat_read_cursor"
    private const val CAUGHT_UP_PREFIX = "caughtUp:"

    private val _caughtUp = MutableStateFlow<Map<String, Double>>(emptyMap())
    val caughtUp = _caughtUp.asStateFlow()

    private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        val loaded = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = loaded
        // The shared row stays unread until an explicit action, so this has to survive a restart.
        _caughtUp.value =
            loaded.all
                .mapNotNull { (key, value) ->
                    val readAt = (value as? String)?.toDoubleOrNull()
                    if (readAt == null || !key.startsWith(CAUGHT_UP_PREFIX)) {
                        null
                    } else {
                        key.removePrefix(CAUGHT_UP_PREFIX) to readAt
                    }
                }.toMap()
    }

    fun cursor(
        scope: DataScope,
        sessionId: String,
    ): Long? = prefs?.getLong(scope.persistentKey(sessionId), -1)?.takeIf { it >= 0 }

    fun save(
        scope: DataScope,
        sessionId: String,
        row: Long,
    ) {
        prefs?.edit()?.putLong(scope.persistentKey(sessionId), row)?.apply()
    }

    fun setCaughtUp(
        scope: DataScope,
        sessionId: String,
        readAt: Double,
    ) {
        val key = scope.persistentKey(sessionId)
        prefs?.edit()?.putString(CAUGHT_UP_PREFIX + key, readAt.toString())?.apply()
        _caughtUp.update { it + (key to readAt) }
    }

    fun remove(
        scope: DataScope,
        sessionId: String,
    ) {
        val key = scope.persistentKey(sessionId)
        prefs
            ?.edit()
            ?.remove(key)
            ?.remove(CAUGHT_UP_PREFIX + key)
            ?.apply()
        _caughtUp.update { it - key }
    }

    fun clear() {
        prefs?.edit()?.clear()?.apply()
        _caughtUp.value = emptyMap()
    }
}
