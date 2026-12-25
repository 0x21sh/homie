package com.m57.hermescontrol.ui.common

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.m57.hermescontrol.theme.HermesStatusColors
import com.m57.hermescontrol.theme.ThemeRegistry
import com.m57.hermescontrol.theme.homeBot
import com.m57.hermescontrol.theme.luminanceContrast
import com.m57.hermescontrol.theme.withShellAccent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every preset, dark and light, with and without the bot shell: status and small print reach 4.5:1. */
class StatusComponentsTest {
    private fun themes(): List<Triple<String, ColorScheme, HermesStatusColors>> =
        ThemeRegistry.flatMap { def ->
            listOf(true, false).flatMap { dark ->
                val scheme = def.palette.schemeFor(dark) ?: return@flatMap emptyList()
                val status = def.palette.statusFor(dark) ?: return@flatMap emptyList()
                val name = "${def.preset}/${if (dark) "dark" else "light"}"
                val shell = scheme.homeBot()
                listOf(
                    Triple(name, scheme, status),
                    Triple("$name shell", shell, status.withShellAccent(shell)),
                )
            }
        }

    private fun ratio(
        a: Color,
        b: Color,
    ): Float = luminanceContrast(a.luminance(), b.luminance())

    private fun assertReadable(checks: List<Triple<String, Color, Color>>) {
        val failures =
            checks
                .filter { ratio(it.second, it.third) < 4.5f }
                .map { "${it.first}=${"%.2f".format(ratio(it.second, it.third))}" }
        assertTrue(failures.joinToString("\n"), checks.isNotEmpty() && failures.isEmpty())
    }

    @Test
    fun everyStatusPillIsReadableInEveryTheme() {
        assertReadable(
            themes().flatMap { (name, scheme, status) ->
                StatusBadgeType.entries.map { type ->
                    val (fill, text) = type.iconPillColors(status, scheme)
                    Triple("$name $type", text, fill)
                }
            },
        )
    }

    @Test
    fun smallPrintCountersAndChipsAreReadableInEveryTheme() {
        assertReadable(
            themes().flatMap { (name, scheme, _) ->
                val base = scheme.surfaceContainer
                val raised = scheme.surfaceContainerHigh
                val ink = scheme.onSurface
                listOf(
                    Triple("$name meta", scheme.onSurfaceVariant.readableOn(base, ink), base),
                    Triple("$name raised meta", scheme.onSurfaceVariant.readableOn(raised, ink), raised),
                    Triple("$name action", scheme.primary.readableOn(raised, ink), raised),
                    Triple("$name title", ink, raised),
                    Triple("$name counter", ink, scheme.surfaceContainerHighest),
                    Triple("$name tab counter", scheme.onPrimary, scheme.primary),
                    Triple("$name unread badge", scheme.onError, scheme.error),
                    Triple("$name selected chip", scheme.onPrimaryContainer, scheme.primaryContainer),
                )
            },
        )
    }

    @Test
    fun aReadableColourStaysUntouched() {
        assertEquals(Color.White, Color.White.readableOn(Color.Black, Color.Red))
    }

    @Test
    fun countersStopAt99() {
        assertEquals("99", badgeCount(99))
        assertEquals("99+", badgeCount(100))
    }
}
