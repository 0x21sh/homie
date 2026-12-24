package com.m57.hermescontrol.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeBotAccentTest {
    private val accent = accentColor(0xE91E63)

    @Test
    fun shellKeepsCustomAccentWhenActive() {
        val dark = darkColorScheme(primary = accent, background = HomeCanvas).homeBot(keepPrimary = true)
        val light = lightColorScheme(primary = accent).homeBot(keepPrimary = true)
        assertEquals(accent, dark.primary)
        assertEquals(accent, light.primary)
        assertEquals(HomeCanvas, dark.background)
    }

    @Test
    fun shellUsesHomeAccentWithoutCustomAccent() {
        assertEquals(HomeAccent, darkColorScheme(primary = accent, background = HomeCanvas).homeBot().primary)
        assertEquals(HomeLightAccent, lightColorScheme(primary = accent).homeBot().primary)
    }
}
