package com.m57.hermescontrol.ui.bots

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Fork (homie): Orbit's portrait switcher wraps around the profile list; a single bot has no
 * neighbour, so the previous/next buttons must stay inert instead of selecting itself.
 */
class OrbitProfileNeighboursTest {
    @Test
    fun wrapsAroundBothEnds() {
        val names = listOf("Atlas", "Nova", "Milo")
        assertEquals("Milo" to "Nova", orbitProfileNeighbours(names, "Atlas"))
        assertEquals("Atlas" to "Milo", orbitProfileNeighbours(names, "Nova"))
        assertEquals("Nova" to "Atlas", orbitProfileNeighbours(names, "Milo"))
    }

    @Test
    fun singleBotOrUnknownActiveNameHasNoNeighbour() {
        assertEquals(null to null, orbitProfileNeighbours(listOf("Atlas"), "Atlas"))
        assertEquals(null to null, orbitProfileNeighbours(listOf("Atlas", "Nova"), "Ghost"))
        assertEquals(null to null, orbitProfileNeighbours(emptyList(), "Atlas"))
    }
}
