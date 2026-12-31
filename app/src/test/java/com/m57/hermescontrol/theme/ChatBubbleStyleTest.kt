package com.m57.hermescontrol.theme

import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatBubbleStyleTest {
    private val schemes =
        AppDesign.entries.flatMap { design ->
            listOf(false, true).map { dark -> colorSchemeForDesign(design, dark) }
        }

    @Test
    fun solidKeepsThePrimaryFillButNeverUsesAnUnreadableForeground() {
        val pink = Color(0xFFEE86AC)
        val scheme = lightColorScheme(primary = pink, onPrimary = Color.White)
        val colors = userBubbleColors(scheme, ChatBubbleStyle.SOLID)
        assertEquals(pink, colors.container)
        assertEquals(Color.Black, colors.content)
        assertReadable("pink", colors)
    }

    @Test
    fun allStylesAreReadableInBothModes() {
        for (scheme in schemes) {
            assertEquals(scheme.primary, userBubbleColors(scheme, ChatBubbleStyle.SOLID).container)
            assertEquals(scheme.surfaceContainerHighest, userBubbleColors(scheme, ChatBubbleStyle.NEUTRAL).container)
            for (style in ChatBubbleStyle.entries) {
                assertReadable("style=$style", userBubbleColors(scheme, style))
            }
        }
    }

    @Test
    fun softKeepsTheAccentWhileNeutralIgnoresIt() {
        for (scheme in schemes) {
            val pink = scheme.copy(primary = Color(0xFFFFBBD6))
            val blue = scheme.copy(primary = Color(0xFF2868BC))
            val soft = userBubbleColors(pink, ChatBubbleStyle.SOFT)
            assertNotEquals(soft.container, pink.primary)
            assertNotEquals(soft.container, pink.surfaceContainerHighest)
            assertNotEquals(soft, userBubbleColors(blue, ChatBubbleStyle.SOFT))
            assertEquals(
                userBubbleColors(pink, ChatBubbleStyle.NEUTRAL),
                userBubbleColors(blue, ChatBubbleStyle.NEUTRAL),
            )
        }
    }

    private fun assertReadable(
        label: String,
        colors: UserBubbleColors,
    ) {
        val a = colors.content.luminance()
        val b = colors.container.luminance()
        val ratio = (maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f)
        assertTrue("$label contrast is $ratio:1", ratio >= 4.5f)
    }
}
