package com.m57.hermescontrol.theme

import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.m57.hermescontrol.ui.common.PillTone
import com.m57.hermescontrol.ui.common.colors
import org.junit.Assert.assertTrue
import org.junit.Test

/** Status pills carry 11sp text, so every tone needs WCAG AA (4.5:1) in both modes. */
class PillContrastTest {
    @Test
    fun everyPillToneIsReadable() {
        val schemes =
            AppDesign.entries.flatMap { design ->
                listOf(false, true).map { dark -> colorSchemeForDesign(design, dark) }
            }
        for (scheme in schemes) {
            for (tone in PillTone.entries) {
                val (fill, text) = tone.colors(scheme)
                val a = fill.compositeOver(scheme.surfaceContainer).luminance() + 0.05f
                val b = text.luminance() + 0.05f
                val ratio = maxOf(a, b) / minOf(a, b)
                assertTrue("$tone has only $ratio:1", ratio >= 4.5f)
            }
        }
    }
}
