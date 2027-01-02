package com.m57.hermescontrol.ui.home

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Fork (homie): the three configurable Orbit bottom-bar slots (1–3). Slot 4 is always the fixed
 * Apps drawer. Ids are stable app ids; the defaults match the original fixed Orbit bar.
 */
internal const val ORBIT_NAV_SLOT_COUNT = 3
internal const val ORBIT_NAV_AGENTS_ID = "agents"
internal const val ORBIT_NAV_APPS_ID = "apps"

internal val ORBIT_NAV_DEFAULT_IDS: List<String> =
    listOf(ORBIT_NAV_AGENTS_ID, "activity", "inbox")

/** Every app the picker can offer, including the active-profile pages when a data scope exists. */
internal val ORBIT_NAV_KNOWN_IDS: Set<String> =
    setOf(
        ORBIT_NAV_AGENTS_ID,
        "activity",
        "inbox",
        "screen_chat",
        "screen_history",
        "screen_cron",
        "screen_tickets",
        "screen_kanban",
        "screen_connections",
        "screen_settings",
        "home_apps_profile_settings",
        "screen_memory",
        "screen_projects",
        "screen_skills",
        "screen_analytics",
    )

internal interface OrbitNavPersistence {
    /** null = never configured, the defaults apply. */
    fun load(): Map<Int, String>?

    /** Persists one slot; a missing slot falls back to its default on the next load. */
    fun save(
        slot: Int,
        id: String,
    )
}

private class SharedPreferencesOrbitNav(
    context: Context,
) : OrbitNavPersistence {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun load(): Map<Int, String>? {
        val stored =
            (1..ORBIT_NAV_SLOT_COUNT)
                .mapNotNull { slot ->
                    val key = slotKey(slot)
                    if (prefs.contains(key)) {
                        prefs.getString(key, null)?.let { slot to it }
                    } else {
                        null
                    }
                }.toMap()
        return stored.ifEmpty { null }
    }

    override fun save(
        slot: Int,
        id: String,
    ) {
        prefs.edit().putString(slotKey(slot), id).apply()
    }

    private fun slotKey(slot: Int) = "orbit_nav_slot$slot"

    private companion object {
        const val PREFS_NAME = "homie_orbit_nav"
    }
}

/**
 * Resolves stored slot ids to a full three-slot configuration. Unknown ids, blanks and duplicates
 * fall back to the slot's default instead of crashing; never writes anything back.
 */
internal fun resolveOrbitNavSlots(
    stored: Map<Int, String>?,
    knownIds: Set<String> = ORBIT_NAV_KNOWN_IDS,
): List<String> {
    val used = mutableSetOf<String>()
    return ORBIT_NAV_DEFAULT_IDS.mapIndexed { index, defaultId ->
        val slot = index + 1
        val candidate = stored?.get(slot)?.takeIf { it in knownIds && it !in used }
        val fallback =
            defaultId.takeIf { it !in used }
                ?: ORBIT_NAV_DEFAULT_IDS.firstOrNull { it !in used }
                ?: defaultId
        val chosen = candidate ?: fallback
        used += chosen
        chosen
    }
}

/** Fork (homie): process-wide slot configuration; [init] runs in HermesControlApp. */
internal object OrbitNavStore {
    private var persistence: OrbitNavPersistence? = null
    private val _slots = MutableStateFlow(ORBIT_NAV_DEFAULT_IDS)
    val slots: StateFlow<List<String>> = _slots.asStateFlow()

    fun init(context: Context) {
        attach(SharedPreferencesOrbitNav(context))
    }

    internal fun attach(
        store: OrbitNavPersistence,
        knownIds: Set<String> = ORBIT_NAV_KNOWN_IDS,
    ) {
        persistence = store
        // Only reads; a fresh install keeps null in prefs until the user picks an app.
        _slots.value = resolveOrbitNavSlots(store.load(), knownIds)
    }

    /** Assigns an app to slot 1–3; refuses ids already used by another slot. */
    internal fun assign(
        slot: Int,
        id: String,
    ): Boolean {
        if (slot !in 1..ORBIT_NAV_SLOT_COUNT) return false
        if (id !in ORBIT_NAV_KNOWN_IDS) return false
        val current = _slots.value
        val index = slot - 1
        if (id == current[index]) return true
        if (current.withIndex().any { (other, value) -> other != index && value == id }) return false
        val next = current.toMutableList().apply { set(index, id) }
        _slots.value = next
        persistence?.save(slot, id)
        return true
    }
}
