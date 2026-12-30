package com.m57.hermescontrol.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.theme.onSurfaceSubtle
import com.m57.hermescontrol.ui.viewmode.advancedEntryOutline
import com.m57.hermescontrol.ui.common.ExpressiveSwitch as Switch

/**
 * Fork (homie): the GrokBot-style grouped card used by the settings sheet and the bot profile.
 * One rounded surface per group, rows separated by inset hairlines — a single place for radius,
 * divider, padding and toggle style so every settings surface reads the same.
 */
object GroupedCardDefaults {
    val Radius: androidx.compose.ui.unit.Dp
        @Composable get() = TonalDefaults.CardRadius
    val Shape: androidx.compose.ui.graphics.Shape
        @Composable get() = TonalDefaults.CardShape
    val RowMinHeight = 56.dp
    val HorizontalPadding = 16.dp
    val IconSlot = 22.dp
    val IconGap = 16.dp
    val GroupSpacing = TonalDefaults.GroupSpacing
    const val DISABLED_ALPHA = 0.38f
}

/** A group label above a [GroupedCard] (e.g. „Allgemein"). */
@Composable
fun GroupedCardLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    TonalSectionLabel(text = text, modifier = modifier)
}

/**
 * Rounded container for grouped rows. Each composable in [rows] is one row; dividers are drawn
 * between them (inset past the icon slot when [insetDividers] is true).
 */
@Composable
fun GroupedCard(
    modifier: Modifier = Modifier,
    insetDividers: Boolean = true,
    rows: List<@Composable () -> Unit>,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = GroupedCardDefaults.Shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(TonalDefaults.Hairline, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.fillMaxWidth()) {
            rows.forEachIndexed { index, row ->
                if (index > 0) {
                    val start =
                        if (insetDividers) {
                            GroupedCardDefaults.HorizontalPadding + GroupedCardDefaults.IconSlot +
                                GroupedCardDefaults.IconGap
                        } else {
                            GroupedCardDefaults.HorizontalPadding
                        }
                    HorizontalDivider(
                        modifier = Modifier.padding(start = start),
                        thickness = TonalDefaults.Hairline,
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                }
                row()
            }
        }
    }
}

@Composable
private fun GroupedRowLayout(
    modifier: Modifier,
    icon: ImageVector?,
    title: String,
    subtitle: String?,
    danger: Boolean,
    enabled: Boolean = true,
    trailing: @Composable () -> Unit,
) {
    val titleColor = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Row(
        modifier =
            modifier
                .alpha(if (enabled) 1f else GroupedCardDefaults.DISABLED_ALPHA)
                .fillMaxWidth()
                .heightIn(min = GroupedCardDefaults.RowMinHeight)
                .padding(horizontal = GroupedCardDefaults.HorizontalPadding, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.size(GroupedCardDefaults.IconSlot),
                tint = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(GroupedCardDefaults.IconGap))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        trailing()
    }
}

/** Navigation row: icon, title, optional subtitle, optional trailing value and a chevron. */
@Composable
fun GroupedRow(
    title: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    subtitle: String? = null,
    value: String? = null,
    danger: Boolean = false,
    showChevron: Boolean = true,
    trailing: @Composable () -> Unit = {},
    enabled: Boolean = true,
    marked: Boolean = false,
) {
    GroupedRowLayout(
        modifier =
            (
                if (onClick != null) {
                    modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                } else {
                    modifier
                }
            ).then(if (marked) Modifier.advancedEntryOutline(marked) else Modifier),
        icon = icon,
        title = title,
        subtitle = subtitle,
        danger = danger,
        enabled = enabled,
    ) {
        if (value != null) {
            Text(
                text = value,
                modifier = Modifier.padding(start = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        trailing()
        if (showChevron && onClick != null) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                modifier = Modifier.padding(start = 4.dp),
                tint = MaterialTheme.colorScheme.onSurfaceSubtle,
            )
        }
    }
}

/** Full-row toggle with the app's expressive switch; the whole row is the touch target. */
@Composable
fun GroupedSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    subtitle: String? = null,
    enabled: Boolean = true,
) {
    GroupedRowLayout(
        modifier =
            modifier.toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            ),
        icon = icon,
        title = title,
        subtitle = subtitle,
        danger = false,
    ) {
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

/** Round, filled icon button used for sheet chrome (× close, back, share, more). */
@Composable
fun GroupedCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface,
) {
    Box(
        modifier =
            modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .clickable(role = Role.Button, onClickLabel = contentDescription, onClick = onClick)
                .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint)
    }
}
