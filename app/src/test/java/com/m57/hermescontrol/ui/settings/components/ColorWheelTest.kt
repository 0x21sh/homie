package com.m57.hermescontrol.ui.settings.components

import com.m57.hermescontrol.theme.AccentHsv
import org.junit.Assert.assertEquals
import org.junit.Test

class ColorWheelTest {
    private val radius = 100f

    @Test
    fun `tap position maps to hue and saturation and back`() {
        listOf(0f, 45f, 90f, 180f, 270f, 330f).forEach { hue ->
            val hsv = AccentHsv(hue, 0.6f, 1f)
            val offset = wheelOffsetOf(hsv, radius)
            val picked = wheelColorAt(150f + offset.x, 150f + offset.y, 150f, 150f, radius)
            assertEquals(hue, picked.hue, 0.5f)
            assertEquals(0.6f, picked.saturation, 0.01f)
        }
    }

    @Test
    fun `top of the wheel is hue 90 and the rim is clamped to full saturation`() {
        val picked = wheelColorAt(100f, -50f, 100f, 100f, radius)
        assertEquals(90f, picked.hue, 0.01f)
        assertEquals(1f, picked.saturation, 0f)
    }

    @Test
    fun `centre is unsaturated`() {
        assertEquals(0f, wheelColorAt(100f, 100f, 100f, 100f, radius).saturation, 0f)
    }
}
