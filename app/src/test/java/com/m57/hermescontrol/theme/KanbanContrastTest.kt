package com.m57.hermescontrol.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.compositeOver
import com.m57.hermescontrol.ui.kanban.components.contrastRatio
import com.m57.hermescontrol.ui.kanban.components.kanbanPillColors
import com.m57.hermescontrol.ui.kanban.components.readableOn
import org.junit.Assert.assertTrue
import org.junit.Test

/** Board text needs WCAG AA (4.5:1) in every preset, light and dark. */
class KanbanContrastTest {
    private fun eachTheme(check: (String, ColorScheme, HermesStatusColors) -> Unit) {
        ThemeRegistry.forEach { def ->
            listOf(true, false).forEach { dark ->
                val scheme = def.palette.schemeFor(dark)
                val status = def.palette.statusFor(dark)
                if (scheme != null && status != null) {
                    check("${def.preset}/${if (dark) "dark" else "light"}", scheme, status)
                }
            }
        }
    }

    @Test
    fun pillsAndCardTextAreReadable() {
        val failures = mutableListOf<String>()
        eachTheme { name, scheme, status ->
            listOf("triage", "todo", "ready", "running", "blocked", "review", "done", "archived").forEach {
                val (fill, text) =
                    kanbanPillColors(it, status, scheme.surfaceContainerHighest, scheme.onSurface, scheme.surface)
                val ratio = contrastRatio(text, fill.compositeOver(scheme.surfaceContainer))
                if (ratio < 4.5f) failures += "$name pill $it $ratio"
            }
            val card = scheme.surfaceContainer
            val pairs =
                mapOf(
                    "title" to (scheme.onSurface to card),
                    "body" to (scheme.onSurfaceVariant to card),
                    "error" to (readableOn(card, status.error, scheme.error, scheme.onSurface) to card),
                    "warning" to (readableOn(card, status.warning, scheme.onSurface) to card),
                    "selected" to (scheme.onPrimaryContainer to scheme.primaryContainer),
                    "archive button" to (scheme.onErrorContainer to scheme.errorContainer),
                    "badge" to (scheme.onSurface to scheme.surfaceContainerHighest),
                    "badge selected" to
                        (readableOn(scheme.primary, scheme.onPrimary, scheme.surface) to scheme.primary),
                )
            pairs.forEach { (what, colors) ->
                val ratio = contrastRatio(colors.first, colors.second)
                if (ratio < 4.5f) failures += "$name $what $ratio"
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }
}
