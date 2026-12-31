package com.m57.hermescontrol.theme

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadingTypographyTest {
    private val ui = orbitTypography(InterFontFamily)

    @Test
    fun `chat body styles use the reading family at 15_5sp with 24sp line height and weight 400`() {
        val reading = readingTypography(ui, LiterataFontFamily, readingSizeForDesign(AppDesign.ORBIT))
        listOf(reading.bodyLarge, reading.bodyMedium).forEach { style ->
            assertEquals(LiterataFontFamily, style.fontFamily)
            assertEquals(15.5.sp, style.fontSize)
            assertEquals(24.sp, style.lineHeight)
            assertEquals(FontWeight.Normal, style.fontWeight)
        }
    }

    @Test
    fun `dates labels and titles keep the ui family`() {
        val reading = readingTypography(ui, LiterataFontFamily, readingSizeForDesign(AppDesign.ORBIT))
        assertEquals(InterFontFamily, reading.bodySmall.fontFamily)
        assertEquals(InterFontFamily, reading.labelSmall.fontFamily)
        assertEquals(InterFontFamily, reading.titleMedium.fontFamily)
    }

    @Test
    fun `default font is nunito, every pick applies to ui and reading`() {
        assertEquals(AppFont.NUNITO, AppFont.DEFAULT)
        assertEquals(InterFontFamily, AppFont.INTER.readingFamily)
        assertEquals(InterFontFamily, AppFont.STANDARD.family)
        assertEquals(InterFontFamily, AppFont.STANDARD.readingFamily)
        assertEquals(FontFamily.SansSerif, AppFont.SANS_SERIF.readingFamily)
        assertEquals(FontFamily.Monospace, AppFont.MONOSPACE.readingFamily)
    }

    @Test
    fun `no light weights in the type scale and emphasis is medium`() {
        assertEquals(FontWeight.Medium, ReadingEmphasisWeight)
        val styles =
            with(ui) {
                listOf(
                    displayLarge,
                    displayMedium,
                    displaySmall,
                    headlineLarge,
                    headlineMedium,
                    headlineSmall,
                    titleLarge,
                    titleMedium,
                    titleSmall,
                    bodyLarge,
                    bodyMedium,
                    bodySmall,
                    labelLarge,
                    labelMedium,
                    labelSmall,
                )
            }
        styles.forEach { assertTrue((it.fontWeight ?: FontWeight.Normal) >= FontWeight.Normal) }
    }
}
