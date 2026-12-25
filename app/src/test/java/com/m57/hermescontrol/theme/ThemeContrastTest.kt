package com.m57.hermescontrol.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * WCAG floor for every preset and for the bot shell palette: text 4.5:1, non-text UI (outline, status
 * marks, accent on canvas) 3:1. A preset that slips below these values ships unreadable rows in one mode.
 */
class ThemeContrastTest {
    private fun ratio(
        a: Color,
        b: Color,
    ): Float = luminanceContrast(a.luminance(), b.luminance())

    private fun schemes(): List<Pair<String, ColorScheme>> =
        ThemeRegistry.flatMap { def ->
            listOf(true, false).mapNotNull { dark ->
                def.palette.schemeFor(dark)?.let { "${def.preset}/${if (dark) "dark" else "light"}" to it }
            }
        }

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
            )
        return checks.filter { it.second < it.third }.map { "$name ${it.first}=${"%.2f".format(it.second)}" }
    }

    @Test
    fun everyPresetMeetsTheContrastFloor() {
        val failures = schemes().flatMap { (name, scheme) -> violations(name, scheme) }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun statusMarksStayVisibleOnTheirCanvas() {
        val failures =
            ThemeRegistry.flatMap { def ->
                listOf(true, false)
                    .mapNotNull { dark ->
                        val scheme = def.palette.schemeFor(dark) ?: return@mapNotNull null
                        val status = def.palette.statusFor(dark) ?: return@mapNotNull null
                        listOf(
                            "success" to status.success,
                            "warning" to status.warning,
                            "error" to status.error,
                            "info" to status.info,
                        ).filter { ratio(it.second, scheme.surface) < 3f }
                            .map { "${def.preset}/${if (dark) "dark" else "light"} ${it.first}" }
                    }.flatten()
            }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun botShellPaletteIsReadableInBothModes() {
        val failures =
            listOf(true, false).flatMap { dark ->
                val base = ThemePreset.DEFAULT.palette().schemeFor(dark)!!
                violations("homeBot/${if (dark) "dark" else "light"}", base.homeBot())
            }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun defaultPrimaryIsTheHomeBlueAndTealIsTertiary() {
        val dark = ThemePreset.DEFAULT.palette().schemeFor(true)!!
        val light = ThemePreset.DEFAULT.palette().schemeFor(false)!!
        assertTrue(dark.primary == HomeAccent && light.primary == HomeLightAccent)
        assertTrue(dark.tertiary != dark.primary && light.tertiary != light.primary)
    }
}
