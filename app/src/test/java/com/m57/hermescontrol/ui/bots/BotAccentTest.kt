package com.m57.hermescontrol.ui.bots

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

class BotAccentTest {
    @Test
    fun missingOrUnreadableColoursFallBackToTheDefault() {
        for (stored in listOf(null, "", "  ", "blue", "#12345", "#GGGGGG")) {
            assertEquals("$stored", "#314B92", botAccentHex(stored))
        }
        assertEquals(Color(0xFF314B92), botAccentColor(null))
    }

    @Test
    fun aStoredColourWins() {
        assertEquals("#FF8800", botAccentHex("#FF8800"))
        assertEquals(Color(0xFFFF8800), botAccentColor("#FF8800"))
    }
}
