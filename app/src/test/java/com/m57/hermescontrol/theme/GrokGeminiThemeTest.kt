package com.m57.hermescontrol.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Check the resolved Material roles, not just individual palette constants. */
class GrokGeminiThemeTest {
    @Test
    fun cardsAndInsetsUseTheNeutralSurfaceLadder() {
        fun surfaces(dark: Boolean) =
            with(homeColorScheme(dark)) {
                listOf(background, surfaceContainer, surfaceContainerHigh, surfaceContainerHighest)
            }
        assertEquals(
            listOf(Color(0xFF0E0F12), Color(0xFF16181D), Color(0xFF1F2229), Color(0xFF2A2E37)),
            surfaces(true),
        )
        assertEquals(
            listOf(Color(0xFFF6F7F9), Color(0xFFFFFFFF), Color(0xFFEEF1F5), Color(0xFFE3E8EF)),
            surfaces(false),
        )
    }

    @Test
    fun successIsDistinctFromInformationAndStatusTextRemainsReadable() {
        for (dark in listOf(false, true)) {
            val status = homeStatusColors(dark)
            assertEquals(if (dark) Color(0xFF7BD88F) else Color(0xFF1E8E3E), status.success)
            assertEquals(homeColorScheme(dark).primary, status.info)
            assertTrue(status.info != status.success)
            assertTrue(luminanceContrast(status.onSuccess.luminance(), status.success.luminance()) >= 4.5f)
        }
    }

    @Test
    fun appFontChoiceSurvivesTheNewScale() {
        for (font in AppFont.entries) {
            val type = typographyFor(font.family)
            assertEquals(font.family, type.titleLarge.fontFamily)
            assertEquals(20.sp, type.titleLarge.fontSize)
            assertEquals(26.sp, type.titleLarge.lineHeight)
            assertEquals(15.sp, type.titleMedium.fontSize)
            assertEquals(12.5.sp, type.bodySmall.fontSize)
            assertEquals(15.5.sp, type.bodyLarge.fontSize)
        }
    }

    @Test
    fun groupedCardsAreLessRoundedThanSheets() {
        assertEquals(RoundedCornerShape(20.dp), HermesShapes.large)
        assertEquals(RoundedCornerShape(28.dp), HermesShapes.extraLarge)
    }
}
