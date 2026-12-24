package com.m57.hermescontrol

import androidx.navigation3.runtime.NavKey
import org.junit.Assert.assertEquals
import org.junit.Test

class LegacyMenuNavigationTest {
    private fun target(key: NavKey): String {
        var hit = ""
        menuActionFor(key, openDrawer = { hit = "drawer" }, goHome = { hit = "home" })()
        return hit
    }

    @Test
    fun legacyPagesMenuGoesHome() {
        ScreenRegistry.ALL_SCREENS.map { it.key }.filter { it != ChatScreen }.forEach {
            assertEquals("$it", "home", target(it))
        }
    }

    @Test
    fun chatKeepsDrawer() {
        assertEquals("drawer", target(ChatScreen))
    }
}
