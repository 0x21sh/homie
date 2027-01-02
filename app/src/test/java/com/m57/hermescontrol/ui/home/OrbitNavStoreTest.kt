package com.m57.hermescontrol.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OrbitNavStoreTest {
    @Test
    fun `fresh install keeps the defaults and writes nothing`() {
        val saved = FakeOrbitNavPersistence(null)
        OrbitNavStore.attach(saved)
        assertEquals(listOf("agents", "activity", "inbox"), OrbitNavStore.slots.value)
        assertNull(saved.stored)
        assertEquals(0, saved.saves)
    }

    @Test
    fun `choosing an app persists the slot and survives a restart`() {
        val saved = FakeOrbitNavPersistence(null)
        OrbitNavStore.attach(saved)
        assertTrue(OrbitNavStore.assign(2, "screen_kanban"))
        assertEquals(listOf("agents", "screen_kanban", "inbox"), OrbitNavStore.slots.value)
        assertEquals(mapOf(2 to "screen_kanban"), saved.stored)
        assertEquals(1, saved.saves)

        OrbitNavStore.attach(FakeOrbitNavPersistence(saved.stored))
        assertEquals(listOf("agents", "screen_kanban", "inbox"), OrbitNavStore.slots.value)
    }

    @Test
    fun `a stored invalid or retired id falls back to that slot's default`() {
        OrbitNavStore.attach(
            FakeOrbitNavPersistence(mapOf(1 to "removed_screen", 2 to "screen_kanban", 3 to "also_gone")),
        )
        assertEquals(listOf("agents", "screen_kanban", "inbox"), OrbitNavStore.slots.value)
    }

    @Test
    fun `stored partial configuration fills the other slots with defaults`() {
        OrbitNavStore.attach(FakeOrbitNavPersistence(mapOf(3 to "screen_chat")))
        assertEquals(listOf("agents", "activity", "screen_chat"), OrbitNavStore.slots.value)
    }

    @Test
    fun `stored duplicates fall back instead of assigning one app twice`() {
        OrbitNavStore.attach(
            FakeOrbitNavPersistence(mapOf(1 to "screen_chat", 2 to "screen_chat", 3 to "screen_kanban")),
        )
        val slots = OrbitNavStore.slots.value
        assertEquals(3, slots.distinct().size)
        assertEquals("screen_chat", slots[0])
        assertEquals("activity", slots[1])
        assertEquals("screen_kanban", slots[2])
    }

    @Test
    fun `assign refuses an app already used by another slot`() {
        val saved = FakeOrbitNavPersistence(null)
        OrbitNavStore.attach(saved)
        assertFalse(OrbitNavStore.assign(2, "agents"))
        assertFalse(OrbitNavStore.assign(0, "screen_chat"))
        assertFalse(OrbitNavStore.assign(4, "screen_chat"))
        assertFalse(OrbitNavStore.assign(2, "removed_screen"))
        assertEquals(listOf("agents", "activity", "inbox"), OrbitNavStore.slots.value)
        assertNull(saved.stored)
    }

    @Test
    fun `all three slots can be reassigned to non-default apps`() {
        val saved = FakeOrbitNavPersistence(null)
        OrbitNavStore.attach(saved)
        assertTrue(OrbitNavStore.assign(1, "screen_chat"))
        assertTrue(OrbitNavStore.assign(2, "screen_kanban"))
        assertTrue(OrbitNavStore.assign(3, "screen_settings"))
        assertEquals(listOf("screen_chat", "screen_kanban", "screen_settings"), OrbitNavStore.slots.value)
        assertEquals(
            mapOf(1 to "screen_chat", 2 to "screen_kanban", 3 to "screen_settings"),
            saved.stored,
        )
    }

    private class FakeOrbitNavPersistence(
        var stored: Map<Int, String>?,
    ) : OrbitNavPersistence {
        var saves = 0

        override fun load(): Map<Int, String>? = stored

        override fun save(
            slot: Int,
            id: String,
        ) {
            saves++
            stored = stored.orEmpty() + (slot to id)
        }
    }
}
