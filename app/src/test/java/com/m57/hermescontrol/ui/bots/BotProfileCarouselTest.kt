package com.m57.hermescontrol.ui.bots

import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.model.ProfileInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BotProfileCarouselTest {
    private val state =
        BotsUiState(
            profiles = listOf("a", "b", "main", "c", "hidden").map { ProfileInfo(it, is_default = it == "main") },
            pinnedProfiles = setOf("c"),
            hiddenProfiles = setOf("hidden"),
        )

    @Test
    fun `page order stays the same whichever bot is active`() {
        val expected = listOf("main", "c", "a", "b")
        for (active in expected) {
            assertEquals(expected, state.copy(activeProfileName = active).carouselProfiles(active).map { it.name })
        }
    }

    @Test
    fun `a hidden bot is only a page while it is active`() {
        assertEquals(
            listOf("main", "c", "a", "b", "hidden"),
            state.carouselProfiles("hidden").map { it.name },
        )
    }

    @Test
    fun `avatars stay close but never overlap during a swipe`() {
        for (step in -40..30) {
            val left = step / 10f
            val right = left + 1f
            val gap =
                carouselOffset(right) - carouselOffset(left) -
                    (carouselDiameter(left) + carouselDiameter(right)) / 2f
            assertTrue("gap $gap at $left", gap in 2f..8f)
        }
    }

    @Test
    fun `a switch only covers its own two scopes`() {
        val from = DataScope("gateway", "https://gateway.example", "a")
        val switch = BotCarouselSwitch(from, "b")

        assertTrue(switch.covers(from))
        assertTrue(switch.covers(from.copy(activeProfileId = "b")))
        assertFalse(switch.covers(from.copy(activeProfileId = "c")))
        assertFalse(switch.covers(from.copy(activeProfileId = "b", baseUrl = "https://other.example")))
        assertFalse(switch.covers(from.copy(activeProfileId = "b", inMemoryAuthGeneration = 1)))
    }
}
