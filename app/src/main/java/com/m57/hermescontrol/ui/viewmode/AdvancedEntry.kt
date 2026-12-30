package com.m57.hermescontrol.ui.viewmode

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.ui.common.TonalDefaults
import kotlin.math.ceil

private val OutlineInset = 3.dp

/**
 * Fork (homie): true inside an [AdvancedCollapsible] while the advanced view is on. Row primitives
 * read it to outline themselves, so the marking follows the visibility rule without a second list.
 */
internal val LocalAdvancedEntries = compositionLocalOf { false }

/** Thin stroke in the container color of an enabled filled button. */
@Composable
internal fun advancedEntryStroke(): BorderStroke =
    BorderStroke(TonalDefaults.Hairline, ButtonDefaults.buttonColors().containerColor)

/**
 * Outline around a full row inside a card. It is only drawn: no fill, no layout change. The small
 * inset keeps it clear of the card's rounded corners and of the hairlines between rows.
 */
@Composable
internal fun Modifier.advancedEntryOutline(marked: Boolean): Modifier {
    if (!marked) return this
    val stroke = advancedEntryStroke()
    val radius = TonalDefaults.CardRadius
    return drawWithContent {
        drawContent()
        // Whole pixels, otherwise the thin line is smeared over two rows.
        val width = ceil(stroke.width.toPx())
        val offset = OutlineInset.roundToPx() + width / 2
        drawRoundRect(
            brush = stroke.brush,
            topLeft = Offset(offset, offset),
            size = Size(size.width - 2 * offset, size.height - 2 * offset),
            cornerRadius = CornerRadius((radius - OutlineInset).toPx() - width / 2),
            style = Stroke(width),
        )
    }
}

/** A menu row that belongs to the advanced view; outlined only while that view is on. */
@Composable
internal fun AdvancedEntry(
    marked: Boolean = true,
    content: @Composable () -> Unit,
) {
    if (!marked) {
        content()
        return
    }
    Box(Modifier.fillMaxWidth().advancedEntryOutline(isAdvancedView())) { content() }
}
