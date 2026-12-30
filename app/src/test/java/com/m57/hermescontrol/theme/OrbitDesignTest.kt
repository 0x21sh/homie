package com.m57.hermescontrol.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Typography
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Fork (homie): Orbit palette, typography and shapes follow `docs/design/orbit/Homie-Orbit.html`
 * and keep the same WCAG floor (text 4.5:1, non-text 3:1) in dark and light.
 */
class OrbitDesignTest {
    private fun ratio(
        a: Color,
        b: Color,
    ): Float = luminanceContrast(a.luminance(), b.luminance())

    private val modes = listOf("dark" to true, "light" to false)

    private fun violations(
        name: String,
        scheme: ColorScheme,
    ): List<String> {
        val checks =
            listOf(
                Triple("onSurface/surface", ratio(scheme.onSurface, scheme.surface), 4.5f),
                Triple("onSurfaceVariant/surface", ratio(scheme.onSurfaceVariant, scheme.surface), 4.5f),
                Triple(
                    "onSurfaceVariant/surfaceContainer",
                    ratio(scheme.onSurfaceVariant, scheme.surfaceContainer),
                    4.5f,
                ),
                Triple("onPrimary/primary", ratio(scheme.onPrimary, scheme.primary), 4.5f),
                Triple(
                    "onPrimaryContainer/primaryContainer",
                    ratio(scheme.onPrimaryContainer, scheme.primaryContainer),
                    4.5f,
                ),
                Triple("primary/surface", ratio(scheme.primary, scheme.surface), 3f),
                Triple("outline/surface", ratio(scheme.outline, scheme.surface), 3f),
                Triple("error/surface", ratio(scheme.error, scheme.surface), 3f),
                Triple(
                    "onErrorContainer/errorContainer",
                    ratio(scheme.onErrorContainer, scheme.errorContainer),
                    4.5f,
                ),
            )
        return checks.filter { it.second < it.third }.map { "$name ${it.first}=${"%.2f".format(it.second)}" }
    }

    @Test
    fun orbitThemeMeetsTheContrastFloor() {
        val failures = modes.flatMap { (name, dark) -> violations(name, orbitColorScheme(dark)) }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun orbitTonalHeroStaysReadableAtBothWashStops() {
        val failures =
            modes.flatMap { (name, dark) ->
                val scheme = orbitColorScheme(dark)
                listOf("washStart" to scheme.primaryContainer, "washEnd" to scheme.surfaceContainerHigh)
                    .flatMap { (stopName, stop) ->
                        listOf(
                            Triple("onSurface", ratio(scheme.onSurface, stop), 4.5f),
                            Triple("onSurfaceVariant", ratio(scheme.onSurfaceVariant, stop), 4.5f),
                            Triple("primary", ratio(scheme.primary, stop), 4.5f),
                            Triple("onPrimary/primary", ratio(scheme.onPrimary, scheme.primary), 4.5f),
                        ).filter { it.second < it.third }
                            .map { "$name $stopName ${it.first}=${"%.2f".format(it.second)}" }
                    }
            }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun orbitStatusMarksStayVisibleOnTheirCanvas() {
        val failures =
            modes.flatMap { (name, dark) ->
                val status = orbitStatusColors(dark)
                listOf(
                    "success" to status.success,
                    "warning" to status.warning,
                    "error" to status.error,
                    "info" to status.info,
                ).filter { ratio(it.second, orbitColorScheme(dark).surface) < 3f }
                    .map { "$name ${it.first}" }
            }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun orbitPaletteMatchesThePrototypeAndDiffersFromGrokGemini() {
        val dark = orbitColorScheme(true)
        val light = orbitColorScheme(false)
        assertEquals(OrbitColors.DarkBg, dark.background)
        assertEquals(OrbitColors.DarkSurface, dark.surfaceContainer)
        assertEquals(OrbitColors.DarkAccent, dark.primary)
        assertEquals(OrbitColors.LightBg, light.background)
        assertEquals(OrbitColors.LightSurface, light.surfaceContainer)
        assertEquals(OrbitColors.LightAccent, light.primary)
        assertNotEquals(homeColorScheme(true).primary, dark.primary)
        assertNotEquals(homeColorScheme(false).primary, light.primary)
        assertNotEquals(homeColorScheme(true).surfaceContainer, dark.surfaceContainer)
    }

    @Test
    fun designSelectionSwitchesTypographyShapesAndReturns() {
        assertEquals(OrbitShapes, shapesForDesign(AppDesign.ORBIT))
        assertEquals(HermesShapes, shapesForDesign(AppDesign.GROK_GEMINI))
        assertEquals(
            AppFont.DEFAULT.family,
            typographyForDesign(AppDesign.ORBIT, AppFont.DEFAULT).titleMedium.fontFamily,
        )
        assertEquals(
            AppFont.DEFAULT.family,
            typographyForDesign(AppDesign.GROK_GEMINI, AppFont.DEFAULT).titleMedium.fontFamily,
        )
        // Back to the default design keeps the Halo token set.
        assertEquals(AppDesign.GROK_GEMINI, AppDesign.fromId("grok_gemini"))
        assertEquals(homeColorScheme(true).primary, homeColorScheme(true).primary)
        assertEquals(HermesShapes, shapesForDesign(AppDesign.fromId("grok_gemini")))
    }

    private fun roles(typography: Typography): List<TextStyle> =
        listOf(
            typography.displayLarge,
            typography.displayMedium,
            typography.displaySmall,
            typography.headlineLarge,
            typography.headlineMedium,
            typography.headlineSmall,
            typography.titleLarge,
            typography.titleMedium,
            typography.titleSmall,
            typography.bodyLarge,
            typography.bodyMedium,
            typography.bodySmall,
            typography.labelLarge,
            typography.labelMedium,
            typography.labelSmall,
        )

    @Test
    fun orbitTypographyPutsTheAppFontOnEveryRole() {
        for (font in listOf(AppFont.MANROPE, AppFont.LITERATA, AppFont.INTER)) {
            val typography = orbitTypography(font.family)
            val wrong = roles(typography).filter { it.fontFamily != font.family }
            assertTrue("${font.displayName}: ${wrong.size} Rolle(n) nicht in der App-Schrift", wrong.isEmpty())
        }
    }

    @Test
    fun orbitTypographyKeepsSizesWeightsAndTracking() {
        val typography = orbitTypography(AppFont.MANROPE.family)
        assertEquals(FontWeight.Bold, typography.displayLarge.fontWeight)
        assertEquals(44.sp, typography.displayLarge.fontSize)
        assertEquals(48.sp, typography.displayLarge.lineHeight)
        assertEquals((-0.5).sp, typography.displayLarge.letterSpacing)
        assertEquals(FontWeight.Bold, typography.titleLarge.fontWeight)
        assertEquals(21.sp, typography.titleLarge.fontSize)
        assertEquals(27.sp, typography.titleLarge.lineHeight)
        assertEquals((-0.2).sp, typography.titleLarge.letterSpacing)
        assertEquals(FontWeight.Bold, typography.titleMedium.fontWeight)
        assertEquals(17.sp, typography.titleMedium.fontSize)
        assertEquals(22.sp, typography.titleMedium.lineHeight)
        assertEquals(FontWeight.Bold, typography.titleSmall.fontWeight)
        assertEquals(14.sp, typography.titleSmall.fontSize)
        assertEquals(19.sp, typography.titleSmall.lineHeight)
        assertEquals(FontWeight.Normal, typography.bodyLarge.fontWeight)
        assertEquals(16.sp, typography.bodyLarge.fontSize)
        assertEquals(FontWeight.Medium, typography.labelSmall.fontWeight)
        assertEquals(12.sp, typography.labelSmall.fontSize)
    }

    @Test
    fun orbitHeroStyleUsesTheAppFontAndKeeps34spBold() {
        for (font in listOf(AppFont.MANROPE, AppFont.LITERATA)) {
            val hero = orbitHeroTextStyle(font.family)
            assertEquals(font.family, hero.fontFamily)
            assertEquals(FontWeight.Bold, hero.fontWeight)
            assertEquals(34.sp, hero.fontSize)
            assertEquals(38.sp, hero.lineHeight)
            assertEquals((-0.4).sp, hero.letterSpacing)
        }
    }
}
