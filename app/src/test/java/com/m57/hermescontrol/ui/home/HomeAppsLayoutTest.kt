package com.m57.hermescontrol.ui.home

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeAppsLayoutTest {
    private val pinned = listOf("inbox", "groups", "model", "local", "providers", "settings")

    @Test
    fun `pinned entries lead and the rest keeps registry order`() {
        val tiles = listOf("inbox", "kanban", "model", "local", "keys", "providers", "groups", "logs", "settings")
        assertEquals(
            listOf("inbox", "groups", "model", "local", "providers", "settings", "kanban", "keys", "logs"),
            homeAppsOrder(tiles, pinned) { it },
        )
    }

    @Test
    fun `missing pinned destinations are skipped and nothing is lost`() {
        // Locked profile: no group chats, no server config.
        val tiles = listOf("chat", "history", "inbox", "settings")
        assertEquals(listOf("inbox", "settings", "chat", "history"), homeAppsOrder(tiles, pinned) { it })
    }

    @Test
    fun `up to three entries stay in one row of three, more go two per row`() {
        assertEquals(3, homeAppsColumns(1))
        assertEquals(3, homeAppsColumns(3))
        assertEquals(2, homeAppsColumns(4))
        assertEquals(2, homeAppsColumns(12))
    }
}
