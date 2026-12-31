package com.m57.hermescontrol.data.local

import android.content.Context
import com.m57.hermescontrol.theme.AppDesign
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Persistence seam so the store is testable without Android. */
interface AppDesignPersistence {
    fun load(): AppDesign

    fun save(design: AppDesign)
}

class SharedPreferencesAppDesignPersistence(
    context: Context,
) : AppDesignPersistence {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun load(): AppDesign = AppDesign.fromId(prefs.getString(KEY_DESIGN, null))

    override fun save(design: AppDesign) {
        prefs.edit().putString(KEY_DESIGN, design.id).apply()
    }

    private companion object {
        const val PREFS_NAME = "homie_app_design"
        const val KEY_DESIGN = "app_design"
    }
}

/**
 * Fork (homie): process-wide App-Design store. [init] runs in HermesControlApp; Compose reads it through
 * `LocalAppDesign` (theme), so a change repaints the whole app without recreating the activity.
 * Changing the design never clears navigation, chats, profiles, drafts, approvals or voice state.
 */
object AppDesignStore {
    private var persistence: AppDesignPersistence? = null
    private val _design = MutableStateFlow(AppDesign.DEFAULT)
    val design: StateFlow<AppDesign> = _design.asStateFlow()

    fun init(context: Context) {
        attach(SharedPreferencesAppDesignPersistence(context))
    }

    internal fun attach(store: AppDesignPersistence) {
        persistence = store
        _design.value = store.load()
    }

    fun setDesign(design: AppDesign) {
        if (_design.value == design) return
        _design.value = design
        persistence?.save(design)
    }
}
