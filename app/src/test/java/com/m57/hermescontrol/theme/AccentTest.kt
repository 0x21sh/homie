package com.m57.hermescontrol.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.m57.hermescontrol.ui.settings.components.AccentPresets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Fork (homie): roles derived from the global accent (#146). */
class AccentTest {
    private fun contrast(
        a: Color,
        b: Color,
    ) = luminanceContrast(a.luminance(), b.luminance())

    @Test
    fun everyAccentKeepsItsLabelsReadableInBothModes() {
        val accents = AccentPresets + listOf("#8AB4F8", "#000000", "#FFFFFF", "#777777", "#FFFF00")
        for (dark in listOf(true, false)) {
            for (hex in accents) {
                val scheme = colorSchemeForDesign(AppDesign.CLASSIC, dark, hex)
                val name = "$hex dark=$dark"
                assertEquals(name, parseHexColor(hex, Color.Unspecified), scheme.primary)
                assertTrue(name, contrast(scheme.primary, scheme.onPrimary) >= 4.5f)
                assertTrue(name, contrast(scheme.primaryContainer, scheme.onPrimaryContainer) >= 4.5f)
                assertTrue(name, contrast(scheme.inverseSurface, scheme.inversePrimary) >= 4.5f)
                assertTrue(name, contrast(scheme.modelSheetActiveCard, scheme.modelSheetActiveInk) >= 4.5f)
            }
        }
    }

    @Test
    fun derivedRolesAndStatusColoursFollowTheAccent() {
        val scheme = colorSchemeForDesign(AppDesign.CLASSIC, true, "#DC2626")
        val red = Color(0xFFDC2626)
        assertEquals(red, scheme.surfaceTint)
        assertEquals(red, scheme.primaryFixed)
        assertEquals(red, scheme.primaryFixedDim)
        assertEquals(scheme.primaryContainer, scheme.secondaryContainer)
        assertEquals(scheme.primaryContainer, scheme.unreadChatCard)
        assertEquals(red, statusColorsForDesign(AppDesign.CLASSIC, true, scheme).info)
    }

    @Test
    fun withoutAnAccentAndInOrbitTheDesignStaysAsIs() {
        for (dark in listOf(true, false)) {
            assertEquals(classicColorScheme(dark), colorSchemeForDesign(AppDesign.CLASSIC, dark, null))
            assertEquals(classicColorScheme(dark), colorSchemeForDesign(AppDesign.CLASSIC, dark, "nonsense"))
            assertEquals(
                orbitColorScheme(dark).primary,
                colorSchemeForDesign(AppDesign.ORBIT, dark, "#DC2626").primary,
            )
        }
        assertEquals(HomeSheetActiveCard, classicColorScheme(true).modelSheetActiveCard)
        assertEquals(HomeLightAccentDeep, classicColorScheme(false).modelSheetActiveInk)
    }
}
