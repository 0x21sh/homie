package com.m57.hermescontrol.ui.home

/**
 * Fork (homie): order of "Apps entdecken". One continuous list without section titles or a
 * "More" divider: the pinned destinations first (inbox + group chats, then model / local
 * models / providers, then settings), then every remaining destination in registry order.
 * Pinned keys that are absent are skipped and nothing in [tiles] is dropped.
 */
internal fun <T, K> homeAppsOrder(
    tiles: List<T>,
    pinnedKeys: List<K>,
    keyOf: (T) -> K,
): List<T> {
    val byKey = tiles.associateBy(keyOf)
    val pinned = pinnedKeys.mapNotNull { byKey[it] }
    val pinnedSet = pinned.map(keyOf).toSet()
    return pinned + tiles.filterNot { keyOf(it) in pinnedSet }
}

/** Tiles per row: up to three entries share one row of three, more than three go in rows of two. */
internal fun homeAppsColumns(count: Int): Int = if (count <= HOME_APPS_SMALL_LIMIT) HOME_APPS_SMALL_LIMIT else 2

private const val HOME_APPS_SMALL_LIMIT = 3
