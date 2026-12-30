package com.m57.hermescontrol.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** Fork (homie): the Classic design keeps main's tokens next to the new Grok × Gemini ones. */
class ClassicDesignTest {
    @Test
    fun classicSchemeUsesMainPaletteInBothModes() {
        val dark = classicColorScheme(dark = true)
        assertEquals(Color(0xFF121318), dark.background)
        assertEquals(Color(0xFF8AB4F8), dark.primary)
        assertEquals(Color(0xFF1B1C22), dark.surfaceContainer)

        val light = classicColorScheme(dark = false)
        assertEquals(Color(0xFFF3F5F8), light.background)
        assertEquals(Color(0xFF1669D5), light.primary)
        assertEquals(Color(0xFFFFFFFF), light.surfaceContainer)
        assertNotEquals(homeColorScheme(true), dark)
        assertNotEquals(homeColorScheme(false), light)
    }

    @Test
    fun classicStatusColorsKeepTheSingleClassicAccent() {
        val dark = classicStatusColors(dark = true)
        assertEquals(Color(0xFF8AB4F8), dark.success)
        assertEquals(Color(0xFF8AB4F8), dark.info)
        assertEquals(Color(0xFFECC248), dark.warning)
        assertEquals(Color(0xFFF28B82), dark.error)
    }

    @Test
    fun classicTypographyAndShapesKeepMainScale() {
        val typography = classicTypographyFor(ManropeFontFamily)
        assertEquals(16f, typography.bodyLarge.fontSize.value)
        assertEquals(FontWeight.SemiBold, typography.titleLarge.fontWeight)
        assertEquals(
            Shapes(
                extraSmall = RoundedCornerShape(12.dp),
                small = RoundedCornerShape(8.dp),
                medium = RoundedCornerShape(12.dp),
                large = RoundedCornerShape(16.dp),
                extraLarge = RoundedCornerShape(28.dp),
            ),
            ClassicShapes,
        )
        assertNotEquals(HermesShapes, ClassicShapes)
    }

    @Test
    fun classicIsSelectableButNotDefault() {
        assertEquals(AppDesign.GROK_GEMINI, AppDesign.DEFAULT)
        assertEquals("classic", AppDesign.CLASSIC.id)
        assertEquals(AppDesign.CLASSIC, AppDesign.fromId("classic"))
    }
}
