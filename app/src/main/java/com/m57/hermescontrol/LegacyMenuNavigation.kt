package com.m57.hermescontrol

import androidx.navigation3.runtime.NavKey

/**
 * Fork (homie): the top-bar arrow on legacy pages (Inbox, Models, Kanban, Files, …) leads to the
 * home screen instead of opening the classic navigation drawer. The chat keeps the drawer,
 * which stays reachable from home like before.
 */
internal fun usesDrawerMenu(key: NavKey): Boolean = key == ChatScreen

internal fun menuActionFor(
    key: NavKey,
    openDrawer: () -> Unit,
    goHome: () -> Unit = { NavigationController.navigateTo(BotHomeScreen) },
): () -> Unit = if (usesDrawerMenu(key)) openDrawer else goHome
