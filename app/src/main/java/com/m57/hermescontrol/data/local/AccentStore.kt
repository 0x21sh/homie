package com.m57.hermescontrol.data.local

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Persistence seam so the store is testable without Android. */
interface AccentPersistence {
    fun load(): String?

    fun save(hex: String?)
}

class SharedPreferencesAccentPersistence(
    context: Context,
) : AccentPersistence {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun load(): String? = prefs.getString(KEY_ACCENT, null)

    override fun save(hex: String?) {
        prefs.edit().putString(KEY_ACCENT, hex).apply()
    }

    private companion object {
        const val PREFS_NAME = "homie_accent"
        const val KEY_ACCENT = "accent_hex"
    }
}

/**
 * Fork (homie): the one app-wide accent colour (#146), per device and independent of any profile.
 * `#RRGGBB`, or null for the design's own accent in light and dark mode. [init] runs in HermesControlApp.
 */
object AccentStore {
    private val HexColor = Regex("#[0-9A-F]{6}")
    private var persistence: AccentPersistence? = null
    private val _accent = MutableStateFlow<String?>(null)
    val accent: StateFlow<String?> = _accent.asStateFlow()

    fun init(context: Context) {
        attach(SharedPreferencesAccentPersistence(context))
    }

    internal fun attach(store: AccentPersistence) {
        persistence = store
        _accent.value = normalize(store.load())
    }

    fun setAccent(hex: String?) {
        val value = normalize(hex)
        // An unreadable code keeps the current accent; only null resets it.
        if (hex != null && value == null) return
        if (_accent.value == value) return
        _accent.value = value
        persistence?.save(value)
    }

    private fun normalize(hex: String?): String? =
        hex?.uppercase(java.util.Locale.ROOT)?.takeIf { HexColor.matches(it) }
}
