package com.m57.hermescontrol.ui.home

/**
 * Fork (homie): row layout of "Apps entdecken". No section titles: pinned rows on top
 * (inbox + group chats, then model / local models / providers, then settings), a "More"
 * divider, and every remaining destination in rows of three, in registry order.
 */
internal data class HomeAppsLayout<T>(
    val pinnedRows: List<List<T>>,
    val more: List<T>,
)

internal const val HOME_APPS_MORE_COLUMNS = 3

/**
 * Splits [tiles] (already filtered by profile lock) into the pinned rows described by
 * [pinnedKeys] and the rest. Pinned keys that are absent are skipped, an empty pinned row
 * disappears, and nothing in [tiles] is dropped.
 */
internal fun <T, K> homeAppsLayout(
    tiles: List<T>,
    pinnedKeys: List<List<K>>,
    keyOf: (T) -> K,
): HomeAppsLayout<T> {
    val byKey = tiles.associateBy(keyOf)
    val rows = pinnedKeys.map { row -> row.mapNotNull { byKey[it] } }.filter { it.isNotEmpty() }
    val pinned = rows.flatten().map(keyOf).toSet()
    return HomeAppsLayout(rows, tiles.filterNot { keyOf(it) in pinned })
}
