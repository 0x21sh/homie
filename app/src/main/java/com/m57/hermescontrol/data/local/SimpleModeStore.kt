package com.m57.hermescontrol.data.local

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Fork (homie): every app/settings destination the home "Apps entdecken" sheet can show, as the
 * source of truth for Simple Mode filtering. [id] is the persisted, stable identifier; never
 * rename an id, only add new entries. Order follows the sheet: pinned rows, then "More".
 */
enum class SimpleModeApp(
    val id: String,
) {
    INBOX("inbox"),
    GROUP_CHATS("group_chats"),
    MODELS("models"),
    LOCAL_MODELS("local_models"),
    PROVIDERS("providers"),
    SETTINGS("settings"),
    KANBAN("kanban"),
    CAPABILITIES("capabilities"),
    CONFIG("config"),
    PAIRING("pairing"),
    KEYS("keys"),
    CHANNELS("channels"),
    SYSTEM("system"),
    LOGS("logs"),
    BILLING("billing"),
    FILES("files"),
    ACHIEVEMENTS("achievements"),

    // Only offered while the profile lock is active.
    CHAT("chat"),
    HISTORY("history"),
    PROJECTS("projects"),
    ;

    companion object {
        fun fromId(id: String): SimpleModeApp? = entries.firstOrNull { it.id == id }
    }
}

/** Fork (homie): Simple Mode state. Visible apps are kept in [SimpleModeApp] order. */
data class SimpleModeConfig(
    val enabled: Boolean = true,
    val visibleApps: Set<SimpleModeApp> = SIMPLE_MODE_DEFAULT_APPS,
) {
    /** With Simple Mode off every app is visible. */
    fun isAppVisible(app: SimpleModeApp): Boolean = !enabled || app in visibleApps
}

/** Exactly the five apps Simple Mode shows out of the box. */
val SIMPLE_MODE_DEFAULT_APPS: Set<SimpleModeApp> =
    linkedSetOf(
        SimpleModeApp.INBOX,
        SimpleModeApp.GROUP_CHATS,
        SimpleModeApp.KANBAN,
        SimpleModeApp.SETTINGS,
        SimpleModeApp.MODELS,
    )

/** Persistence seam so the store is testable without Android. */
interface SimpleModePersistence {
    fun load(): SimpleModeConfig

    fun save(config: SimpleModeConfig)
}

class SharedPreferencesSimpleModePersistence(
    context: Context,
) : SimpleModePersistence {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun load(): SimpleModeConfig =
        SimpleModeConfig(
            enabled = prefs.getBoolean(KEY_ENABLED, true),
            visibleApps =
                if (prefs.contains(KEY_VISIBLE)) {
                    decodeSimpleModeApps(prefs.getString(KEY_VISIBLE, "").orEmpty())
                } else {
                    SIMPLE_MODE_DEFAULT_APPS
                },
        )

    override fun save(config: SimpleModeConfig) {
        prefs
            .edit()
            .putBoolean(KEY_ENABLED, config.enabled)
            .putString(KEY_VISIBLE, encodeSimpleModeApps(config.visibleApps))
            .apply()
    }

    private companion object {
        const val PREFS_NAME = "homie_simple_mode"
        const val KEY_ENABLED = "simple_mode_enabled"
        const val KEY_VISIBLE = "simple_mode_visible_apps"
    }
}

internal fun encodeSimpleModeApps(apps: Set<SimpleModeApp>): String = apps.joinToString(",") { it.id }

/** Unknown ids (from a newer or older build) are dropped; an empty string is an empty selection. */
internal fun decodeSimpleModeApps(raw: String): Set<SimpleModeApp> =
    raw
        .split(',')
        .mapNotNull { SimpleModeApp.fromId(it.trim()) }
        .sortedBy { it.ordinal }
        .toCollection(LinkedHashSet())

/**
 * Toggles [app] in [current]. Returns null when that would leave Simple Mode without any visible
 * app, so the home sheet can never end up empty.
 */
internal fun withAppVisibility(
    current: Set<SimpleModeApp>,
    app: SimpleModeApp,
    visible: Boolean,
): Set<SimpleModeApp>? {
    val next = if (visible) current + app else current - app
    return next.takeIf { it.isNotEmpty() }
}

/**
 * Fork (homie): process-wide Simple Mode store. [init] runs in HermesControlApp; UI reads
 * [config] and uses [isAppVisibleInSimpleMode]. Before [init] the defaults apply.
 */
object SimpleModeStore {
    private var persistence: SimpleModePersistence? = null
    private val _config = MutableStateFlow(SimpleModeConfig())
    val config: StateFlow<SimpleModeConfig> = _config.asStateFlow()

    fun init(context: Context) {
        attach(SharedPreferencesSimpleModePersistence(context))
    }

    internal fun attach(store: SimpleModePersistence) {
        persistence = store
        _config.value = store.load()
    }

    fun isAppVisibleInSimpleMode(app: SimpleModeApp): Boolean = _config.value.isAppVisible(app)

    fun isAppVisibleInSimpleMode(appId: String): Boolean =
        SimpleModeApp.fromId(appId)?.let(::isAppVisibleInSimpleMode) ?: !_config.value.enabled

    fun setSimpleModeEnabled(enabled: Boolean) = update { it.copy(enabled = enabled) }

    fun setVisibleApps(apps: Collection<SimpleModeApp>) =
        update { it.copy(visibleApps = apps.sortedBy(SimpleModeApp::ordinal).toCollection(LinkedHashSet())) }

    fun resetVisibleApps() = setVisibleApps(SIMPLE_MODE_DEFAULT_APPS)

    /** Shows or hides one app; returns false when it would hide the last visible app. */
    fun setAppVisible(
        app: SimpleModeApp,
        visible: Boolean,
    ): Boolean {
        val next = withAppVisibility(_config.value.visibleApps, app, visible) ?: return false
        setVisibleApps(next)
        return true
    }

    private inline fun update(change: (SimpleModeConfig) -> SimpleModeConfig) {
        val next = change(_config.value)
        _config.value = next
        persistence?.save(next)
    }
}
