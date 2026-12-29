package com.m57.hermescontrol.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.theme.HermesStatusColors
import com.m57.hermescontrol.theme.LocalHermesStatusColors
import com.m57.hermescontrol.theme.LocalSpacing
import com.m57.hermescontrol.theme.luminanceContrast
import com.m57.hermescontrol.ui.common.HapticFilterChip as FilterChip

/*
 * Fork (homie): status building blocks of the M3 redesign, shared by the inbox and the kanban board.
 * Status is always icon plus text, and every text colour is checked against the surface it sits on.
 */

private const val MIN_TEXT_CONTRAST = 4.5f
private const val CONTRAST_STEPS = 10
private const val MAX_BADGE_COUNT = 99

/** This colour, moved towards [ink] only as far as needed to be readable (4.5:1) on [background]. */
internal fun Color.readableOn(
    background: Color,
    ink: Color,
): Color {
    for (step in 0 until CONTRAST_STEPS) {
        val candidate = lerp(this, ink, step / CONTRAST_STEPS.toFloat())
        if (luminanceContrast(candidate.luminance(), background.luminance()) >= MIN_TEXT_CONTRAST) return candidate
    }
    return ink
}

/** Fill and text colour of a [StatusIconPill]; the fill is opaque so contrast does not depend on the card. */
internal fun StatusBadgeType.iconPillColors(
    colors: HermesStatusColors,
    scheme: ColorScheme,
): Pair<Color, Color> {
    val (fill, accent) =
        when (this) {
            StatusBadgeType.SUCCESS -> colors.successContainer to colors.success
            StatusBadgeType.WARNING -> colors.warningContainer to colors.warning
            StatusBadgeType.ERROR -> colors.errorContainer to colors.error
            StatusBadgeType.INFO -> colors.infoContainer to colors.info
            StatusBadgeType.NEUTRAL -> scheme.surfaceContainerHighest to scheme.onSurface
        }
    val opaque = fill.compositeOver(scheme.surfaceContainer)
    return opaque to accent.readableOn(opaque, scheme.onSurface)
}

internal val StatusBadgeType.defaultIcon: ImageVector
    get() =
        when (this) {
            StatusBadgeType.SUCCESS -> Icons.Filled.Check
            StatusBadgeType.WARNING -> Icons.Filled.Warning
            StatusBadgeType.ERROR -> Icons.Filled.Error
            StatusBadgeType.INFO -> Icons.Filled.PlayArrow
            StatusBadgeType.NEUTRAL -> Icons.Filled.Schedule
        }

/** Status as icon plus text on its status container. */
@Composable
fun StatusIconPill(
    text: String,
    status: StatusBadgeType,
    modifier: Modifier = Modifier,
    icon: ImageVector = status.defaultIcon,
) {
    val (fill, content) = status.iconPillColors(LocalHermesStatusColors.current, MaterialTheme.colorScheme)
    Surface(modifier = modifier, shape = TonalDefaults.ChipShape, color = fill, contentColor = content) {
        Row(
            modifier = Modifier.heightIn(min = 24.dp).padding(start = 6.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** "99+" above two digits. */
internal fun badgeCount(count: Int): String = if (count > MAX_BADGE_COUNT) "$MAX_BADGE_COUNT+" else count.toString()

/** Round counter; draws nothing for zero. */
@Composable
fun CountBadge(
    count: Int,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    if (count <= 0) return
    Surface(modifier = modifier, shape = CircleShape, color = containerColor, contentColor = contentColor) {
        Box(
            modifier = Modifier.defaultMinSize(minWidth = 20.dp, minHeight = 20.dp).padding(horizontal = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(badgeCount(count), style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}

/** List section heading with the number of its entries. */
@Composable
fun CountSectionHeader(
    text: String,
    count: Int,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalSpacing.current
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 4.dp, top = spacing.sm, bottom = spacing.xs)
                .semantics(mergeDescendants = true) { heading() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f, fill = false),
        )
        CountBadge(count)
    }
}

/** Filter chip with an optional count ("Cron (2)"); selected = primaryContainer plus check mark. */
@Composable
fun CountFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    count: Int = 0,
) {
    val scheme = MaterialTheme.colorScheme
    FilterChip(
        selected = selected,
        onClick = onClick,
        modifier = modifier.heightIn(min = 40.dp),
        shape = MaterialTheme.shapes.medium,
        label = {
            Text(
                text = if (count > 0) stringResource(R.string.filter_label_with_count, label, count) else label,
                maxLines = 1,
            )
        },
        leadingIcon =
            if (selected) {
                { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
            } else {
                null
            },
        colors =
            FilterChipDefaults.filterChipColors(
                labelColor = scheme.onSurface,
                selectedContainerColor = scheme.primaryContainer,
                selectedLabelColor = scheme.onPrimaryContainer,
                selectedLeadingIconColor = scheme.onPrimaryContainer,
            ),
    )
}

/** Indeterminate bar for something that runs right now. Silent for TalkBack: the status pill says it. */
@Composable
fun RunningBar(modifier: Modifier = Modifier) {
    ExpressiveLinearProgressIndicator(
        modifier = modifier.fillMaxWidth().clearAndSetSemantics {},
        color = LocalHermesStatusColors.current.info,
        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    )
}

/** 3dp accent along the start edge, for cards that need the user. Clip the card, not this modifier. */
fun Modifier.startAccent(color: Color): Modifier =
    drawWithContent {
        drawContent()
        val width = 3.dp.toPx()
        val x = if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f
        drawRect(color, topLeft = Offset(x, 0f), size = Size(width, size.height))
    }
