package com.m57.hermescontrol.ui.home

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeAppsLayoutTest {
    private val pinned = listOf(listOf("inbox", "groups"), listOf("model", "local", "providers"), listOf("settings"))

    @Test
    fun `pinned rows follow the spec and the rest keeps registry order`() {
        val tiles = listOf("inbox", "kanban", "model", "local", "keys", "providers", "groups", "logs", "settings")
        val layout = homeAppsLayout(tiles, pinned) { it }
        assertEquals(
            listOf(listOf("inbox", "groups"), listOf("model", "local", "providers"), listOf("settings")),
            layout.pinnedRows,
        )
        assertEquals(listOf("kanban", "keys", "logs"), layout.more)
    }

    @Test
    fun `missing pinned destinations are skipped and nothing is lost`() {
        // Locked profile: no group chats, no server config.
        val tiles = listOf("chat", "history", "inbox", "settings")
        val layout = homeAppsLayout(tiles, pinned) { it }
        assertEquals(listOf(listOf("inbox"), listOf("settings")), layout.pinnedRows)
        assertEquals(listOf("chat", "history"), layout.more)
        assertEquals(tiles.toSet(), (layout.pinnedRows.flatten() + layout.more).toSet())
    }
}
