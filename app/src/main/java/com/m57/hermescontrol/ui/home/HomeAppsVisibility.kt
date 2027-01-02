package com.m57.hermescontrol.ui.home

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Fork (homie): which apps of the home apps sheet stay visible, in the simple and the advanced view
 * alike; everything else folds into the collapsed group below them. Ids are the resource entry names
 * of the tile labels (stable across builds, `screen_kanban`, `screen_settings` …).
 */
internal val HOME_APPS_DEFAULT_VISIBLE: List<String> =
    listOf(
        "orbit_tab_agents",
        "screen_settings",
        "home_apps_profile_settings",
        "screen_activity",
        "screen_kanban",
    )

/** Tiles that no longer exist; a saved choice may still name them. Group chats live on the home screen. */
private val RETIRED_HOME_APPS =
    setOf(
        "group_list_title",
        "screen_achievements",
        "screen_billing",
        "screen_capabilities",
        "screen_channels",
        "screen_config",
        "screen_files",
        "screen_keys",
        "screen_local_models",
        "screen_logs",
        "screen_pairing",
        "screen_providers",
        "screen_system",
    )

/** Visible tiles (in [tiles] order) and the folded rest. */
internal data class HomeAppsSplit<T>(
    val visible: List<T>,
    val folded: List<T>,
)

internal fun <T> splitHomeApps(
    tiles: List<T>,
    visibleIds: Set<String>,
    idOf: (T) -> String,
): HomeAppsSplit<T> {
    val (visible, folded) = tiles.partition { idOf(it) in visibleIds }
    return HomeAppsSplit(visible, folded)
}

/** Toggles [id]; null when that would hide the last visible app, so the sheet never ends up empty. */
internal fun toggledHomeApp(
    current: Set<String>,
    id: String,
    available: Collection<String>,
): Set<String>? {
    val next = if (id in current) current - id else current + id
    return next.takeIf { set -> set.any { it in available } }
}

internal interface HomeAppsVisibilityPersistence {
    /** null = never configured, the defaults apply. */
    fun load(): Set<String>?

    fun save(ids: Set<String>)
}

private class SharedPreferencesHomeAppsVisibility(
    context: Context,
) : HomeAppsVisibilityPersistence {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun load(): Set<String>? = prefs.getString(KEY_VISIBLE, null)?.let(::decodeHomeAppIds)

    override fun save(ids: Set<String>) {
        prefs.edit().putString(KEY_VISIBLE, ids.joinToString(",")).apply()
    }

    private companion object {
        const val PREFS_NAME = "homie_home_apps"
        const val KEY_VISIBLE = "visible_apps"
    }
}

internal fun decodeHomeAppIds(raw: String): Set<String> =
    raw
        .split(',')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .toCollection(LinkedHashSet())

/** Fork (homie): process-wide selection of the visible home apps; [init] runs in HermesControlApp. */
object HomeAppsVisibilityStore {
    private var persistence: HomeAppsVisibilityPersistence? = null
    private val _visible = MutableStateFlow<Set<String>>(LinkedHashSet(HOME_APPS_DEFAULT_VISIBLE))
    val visible: StateFlow<Set<String>> = _visible.asStateFlow()

    fun init(context: Context) {
        attach(SharedPreferencesHomeAppsVisibility(context))
    }

    internal fun attach(store: HomeAppsVisibilityPersistence) {
        persistence = store
        // Only retired apps chosen: fall back to the defaults instead of showing an empty sheet.
        _visible.value =
            store.load()?.minus(RETIRED_HOME_APPS)?.ifEmpty { null } ?: LinkedHashSet(HOME_APPS_DEFAULT_VISIBLE)
    }

    /** Returns false when the toggle was refused (last visible app). */
    internal fun toggle(
        id: String,
        available: Collection<String>,
    ): Boolean {
        val next = toggledHomeApp(_visible.value, id, available) ?: return false
        _visible.value = next
        persistence?.save(next)
        return true
    }
}
