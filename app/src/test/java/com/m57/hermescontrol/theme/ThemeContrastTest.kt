package com.m57.hermescontrol.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * WCAG floor for the app theme in both modes: text 4.5:1, non-text UI (outline, status marks, accent on
 * canvas) 3:1.
 */
class ThemeContrastTest {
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
            )
        return checks.filter { it.second < it.third }.map { "$name ${it.first}=${"%.2f".format(it.second)}" }
    }

    @Test
    fun themeMeetsTheContrastFloor() {
        val failures = modes.flatMap { (name, dark) -> violations(name, homeColorScheme(dark)) }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun statusMarksStayVisibleOnTheirCanvas() {
        val failures =
            modes.flatMap { (name, dark) ->
                val status = homeStatusColors(dark)
                listOf(
                    "success" to status.success,
                    "warning" to status.warning,
                    "error" to status.error,
                    "info" to status.info,
                ).filter { ratio(it.second, homeColorScheme(dark).surface) < 3f }
                    .map { "$name ${it.first}" }
            }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun primaryIsTheHomeBlueAndTealIsTertiary() {
        val dark = homeColorScheme(true)
        val light = homeColorScheme(false)
        assertTrue(dark.primary == HomeAccent && light.primary == HomeLightAccent)
        assertTrue(dark.background == HomeCanvas && light.background == HomeLightCanvas)
        assertTrue(dark.tertiary != dark.primary && light.tertiary != light.primary)
    }

    @Test
    fun activeProviderCardMeetsContrastInBothDesignsAndModes() {
        val schemes = listOf("grok" to ::homeColorScheme, "orbit" to ::orbitColorScheme)
        val failures =
            modes.flatMap { (name, dark) ->
                schemes.flatMap { (design, factory) ->
                    val scheme = factory(dark)
                    val card = scheme.modelSheetActiveCard
                    val ink = scheme.modelSheetActiveInk
                    listOf(
                        Triple("activeInk/activeCard", ratio(ink, card), 4.5f),
                        Triple("activeInk/primaryContainer", ratio(ink, scheme.primaryContainer), 4.5f),
                        Triple("activeOutline/sheetSurface", ratio(scheme.primary, scheme.surfaceVariant), 3f),
                    ).filter { it.second < it.third }
                        .map { "$name/$design ${it.first}=${"%.2f".format(it.second)}" }
                }
            }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }
}
