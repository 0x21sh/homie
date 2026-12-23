package com.m57.hermescontrol.data.local

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Fork (homie): the app-wide view mode („Ansicht“ under Einstellungen → Darstellung & Bedienung).
 *
 * [SIMPLE] shows what an end user needs (talk to the bot, look-and-feel settings) and folds every
 * technical menu away; [ADVANCED] shows everything. Independent of [SimpleModeStore], which only
 * filters the apps of „Apps entdecken“ (the eye). [id] is persisted; never rename an id.
 */
enum class AppViewMode(
    val id: String,
) {
    SIMPLE("simple"),
    ADVANCED("advanced"),
    ;

    companion object {
        /** A fresh install and any unknown value start in the simple view. */
        val DEFAULT = SIMPLE

        fun fromId(id: String?): AppViewMode = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

/** Persistence seam so the store is testable without Android. */
interface AppViewModePersistence {
    fun load(): AppViewMode

    fun save(mode: AppViewMode)
}

class SharedPreferencesAppViewModePersistence(
    context: Context,
) : AppViewModePersistence {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun load(): AppViewMode = AppViewMode.fromId(prefs.getString(KEY_MODE, null))

    override fun save(mode: AppViewMode) {
        prefs.edit().putString(KEY_MODE, mode.id).apply()
    }

    private companion object {
        const val PREFS_NAME = "homie_app_view_mode"
        const val KEY_MODE = "app_view_mode"
    }
}

/**
 * Fork (homie): process-wide view-mode store. [init] runs in HermesControlApp; Compose reads it
 * through `LocalAppViewMode` (ui/viewmode), non-Compose code through [isAdvanced].
 */
object AppViewModeStore {
    private var persistence: AppViewModePersistence? = null
    private val _mode = MutableStateFlow(AppViewMode.DEFAULT)
    val mode: StateFlow<AppViewMode> = _mode.asStateFlow()

    fun init(context: Context) {
        attach(SharedPreferencesAppViewModePersistence(context))
    }

    internal fun attach(store: AppViewModePersistence) {
        persistence = store
        _mode.value = store.load()
    }

    fun isAdvanced(): Boolean = _mode.value == AppViewMode.ADVANCED

    fun setMode(mode: AppViewMode) {
        _mode.value = mode
        persistence?.save(mode)
    }

    fun setAdvanced(advanced: Boolean) = setMode(if (advanced) AppViewMode.ADVANCED else AppViewMode.SIMPLE)
}
