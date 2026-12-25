package com.m57.hermescontrol.ui.kanban.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.theme.HermesStatusColors
import com.m57.hermescontrol.theme.LocalHermesStatusColors
import com.m57.hermescontrol.theme.Spacing
import com.m57.hermescontrol.theme.luminanceContrast
import com.m57.hermescontrol.ui.common.TonalDefaults

private const val MIN_TEXT_CONTRAST = 4.5f

internal fun contrastRatio(
    a: Color,
    b: Color,
): Float = luminanceContrast(a.luminance(), b.luminance())

/** First of the given colours readable as text on [background]; otherwise the one with the most contrast. */
internal fun readableOn(
    background: Color,
    preferred: Color,
    second: Color,
    third: Color = second,
): Color {
    val candidates = listOf(preferred, second, third)
    return candidates.firstOrNull { contrastRatio(it, background) >= MIN_TEXT_CONTRAST }
        ?: candidates.maxBy { contrastRatio(it, background) }
}

/** Container and text colour of a status pill. */
internal fun kanbanPillColors(
    status: String,
    colors: HermesStatusColors,
    neutralContainer: Color,
    onSurface: Color,
    surface: Color,
): Pair<Color, Color> {
    val (container, tone) =
        when (status.lowercase()) {
            "triage", "review" -> colors.warningContainer to colors.warning
            "ready" -> colors.infoContainer to colors.info
            "running", "done" -> colors.successContainer to colors.success
            "blocked" -> colors.errorContainer to colors.error
            else -> neutralContainer to onSurface
        }
    return container to readableOn(container, tone, onSurface, surface)
}

internal fun kanbanStatusIcon(status: String): ImageVector =
    when (status.lowercase()) {
        "triage" -> Icons.Filled.Tune
        "todo" -> Icons.Filled.CheckBoxOutlineBlank
        "scheduled" -> Icons.Filled.Schedule
        "ready" -> Icons.Filled.PlayArrow
        "running" -> Icons.Filled.Sync
        "blocked" -> Icons.Filled.Block
        "review" -> Icons.Filled.RateReview
        "done" -> Icons.Filled.Check
        "archived" -> Icons.Filled.Archive
        else -> Icons.Filled.CheckBoxOutlineBlank
    }

@Composable
internal fun KanbanStatusPill(
    status: String,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val (container, content) =
        kanbanPillColors(
            status = status,
            colors = LocalHermesStatusColors.current,
            neutralContainer = scheme.surfaceContainerHighest,
            onSurface = scheme.onSurface,
            surface = scheme.surface,
        )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier =
            modifier
                .background(container, TonalDefaults.ChipShape)
                .heightIn(min = 24.dp)
                .padding(horizontal = Spacing.sm),
    ) {
        Icon(kanbanStatusIcon(status), contentDescription = null, modifier = Modifier.size(14.dp), tint = content)
        Text(
            text = kanbanColumnLabel(status),
            style = MaterialTheme.typography.labelMedium,
            color = content,
            maxLines = 1,
        )
    }
}

@Composable
internal fun kanbanPriorityLabel(priority: Int): String =
    stringResource(
        when {
            priority < 0 -> R.string.kanban_prio_low
            priority == 0 -> R.string.kanban_prio_normal
            priority == 1 -> R.string.kanban_prio_medium
            priority == 2 -> R.string.kanban_prio_high
            else -> R.string.kanban_prio_urgent
        },
    )

/** "5 min ago" style age, shared by the cards and the history. */
@Composable
internal fun kanbanAgeLabel(
    epochSeconds: Long,
    nowSeconds: Long,
): String {
    val delta = (nowSeconds - epochSeconds).coerceAtLeast(0L)
    return when {
        delta < 60L -> stringResource(R.string.cron_inbox_just_now)
        delta < 3_600L -> stringResource(R.string.cron_inbox_minutes_ago, (delta / 60L).toInt())
        delta < 86_400L -> stringResource(R.string.cron_inbox_hours_ago, (delta / 3_600L).toInt())
        else -> stringResource(R.string.cron_inbox_days_ago, (delta / 86_400L).toInt())
    }
}

@Composable
internal fun KanbanSheetLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(bottom = Spacing.sm).semantics { heading() },
    )
}

private const val STACK_FONT_SCALE = 1.3f

/** Two buttons share a row; with large text each gets its own line, so no label is cut off. */
@Composable
internal fun FlowRowScope.kanbanPairedButtonWidth(): Modifier =
    if (LocalDensity.current.fontScale > STACK_FONT_SCALE) Modifier.fillMaxWidth() else Modifier.weight(1f)
