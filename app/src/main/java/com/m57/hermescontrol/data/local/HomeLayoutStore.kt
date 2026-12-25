package com.m57.hermescontrol.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.VisibleForTesting
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Fork (homie): how the home screen arranges the bots. Stored by name, so entries must not be renamed. */
enum class HomeLayout {
    /** The default bot large in the center, the other bots as a list below. */
    NORMAL,

    /** No large picture: the default bot is the first row of one list with all bots. */
    MINIMAL,
}

/** Fork (homie): device-wide home screen layout, chosen under Appearance. */
object HomeLayoutStore {
    private const val FILE_NAME = "homie_home_layout"
    internal const val KEY = "home_layout"
    internal val DEFAULT = HomeLayout.NORMAL

    private var prefs: SharedPreferences? = null
    private val _layout = MutableStateFlow(DEFAULT)

    val layout: StateFlow<HomeLayout> = _layout.asStateFlow()

    fun init(context: Context) {
        val p = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
        prefs = p
        val stored = p.getString(KEY, null)
        _layout.value = HomeLayout.entries.firstOrNull { it.name == stored } ?: DEFAULT
    }

    fun setLayout(layout: HomeLayout) {
        _layout.value = layout
        prefs?.edit()?.putString(KEY, layout.name)?.apply()
    }

    @VisibleForTesting
    internal fun resetForTest() {
        prefs = null
        _layout.value = DEFAULT
    }
}
