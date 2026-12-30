package com.m57.hermescontrol.ui.kanban.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.applock.DropdownMenu
import com.m57.hermescontrol.data.model.KanbanBoard
import com.m57.hermescontrol.theme.AppDesign
import com.m57.hermescontrol.theme.LocalAppDesign
import com.m57.hermescontrol.theme.LocalHermesStatusColors
import com.m57.hermescontrol.theme.Spacing
import com.m57.hermescontrol.ui.common.TonalDefaults
import com.m57.hermescontrol.ui.common.rememberHapticClick
import com.m57.hermescontrol.ui.kanban.KanbanStreamState
import com.m57.hermescontrol.ui.common.HapticDropdownMenuItem as DropdownMenuItem
import com.m57.hermescontrol.ui.common.HapticFilterChip as FilterChip

/** A board column as shown by the chips; [count] is null while the server has not delivered it. */
data class KanbanStatusTab(
    val status: String,
    val count: Int?,
)

private val ALWAYS_SHOWN = setOf("triage", "todo", "ready", "running", "blocked", "done", "archived")
private val STATUS_ORDER =
    listOf("triage", "todo", "scheduled", "ready", "running", "blocked", "review", "done", "archived")

/**
 * The seven everyday statuses are always there. `scheduled`, `review` and columns unknown to the app only
 * appear while they hold tasks, so no task can become unreachable.
 */
internal fun kanbanStatusTabs(
    counts: Map<String, Int>,
    archiveLoaded: Boolean,
): List<KanbanStatusTab> {
    val known = STATUS_ORDER.filter { it in ALWAYS_SHOWN || (counts[it] ?: 0) > 0 }
    val unknown = counts.keys.filter { it !in STATUS_ORDER && (counts[it] ?: 0) > 0 }.sorted()
    return (known.dropLast(1) + unknown + known.last()).map { status ->
        val count = counts[status] ?: 0
        KanbanStatusTab(status, if (status == "archived" && !archiveLoaded) null else count)
    }
}

@Composable
internal fun KanbanBoardPicker(
    boards: List<KanbanBoard>,
    selected: KanbanBoard?,
    onSelect: (KanbanBoard) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val name = selected?.displayName.orEmpty()
    val description = stringResource(R.string.kanban_choose_board, name)
    val haptic = rememberHapticClick()
    Box(modifier) {
        Surface(
            onClick = {
                haptic()
                expanded = true
            },
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
            modifier =
                Modifier
                    .testTag("kanban_board_picker")
                    .semantics {
                        role = Role.DropdownList
                        contentDescription = description
                    },
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.heightIn(min = 40.dp).padding(start = Spacing.md, end = Spacing.sm),
            ) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false).clearAndSetSemantics {},
                )
                Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            boards.forEach { board ->
                val isSelected = board.id == selected?.id
                DropdownMenuItem(
                    text = { Text(board.displayName) },
                    leadingIcon = {
                        if (isSelected) {
                            Icon(Icons.Filled.Check, contentDescription = null)
                        } else {
                            Box(Modifier.size(24.dp))
                        }
                    },
                    modifier = Modifier.semantics { this.selected = isSelected },
                    onClick = {
                        expanded = false
                        if (!isSelected) onSelect(board)
                    },
                )
            }
        }
    }
}

@Composable
internal fun KanbanLiveIndicator(
    streamState: KanbanStreamState,
    modifier: Modifier = Modifier,
) {
    val color =
        when (streamState) {
            KanbanStreamState.LIVE -> LocalHermesStatusColors.current.success
            KanbanStreamState.UNAVAILABLE -> MaterialTheme.colorScheme.outline
            else -> LocalHermesStatusColors.current.warning
        }
    val label =
        when (streamState) {
            KanbanStreamState.LIVE -> R.string.kanban_live
            KanbanStreamState.CONNECTING -> R.string.kanban_connecting
            KanbanStreamState.RECONNECTING -> R.string.kanban_reconnecting
            KanbanStreamState.UNAVAILABLE -> R.string.kanban_updates_manual
        }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier,
    ) {
        Box(Modifier.size(8.dp).background(color, CircleShape))
        Text(
            text = stringResource(label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Single scrolling row of status chips; the selected chip is always scrolled into view. */
@Composable
internal fun KanbanStatusChips(
    tabs: List<KanbanStatusTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(selectedIndex, tabs.size) {
        val info = listState.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.index == selectedIndex }
        val width = info.viewportEndOffset - info.viewportStartOffset
        val itemWidth = item?.size ?: info.visibleItemsInfo.maxOfOrNull { it.size } ?: 0
        listState.animateScrollToItem(selectedIndex, -((width - itemWidth) / 2).coerceAtLeast(0))
    }
    LazyRow(
        state = listState,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        contentPadding = PaddingValues(horizontal = Spacing.lg),
        modifier = modifier.fillMaxWidth().selectableGroup().testTag("kanban_status_chips"),
    ) {
        itemsIndexed(tabs, key = { _, tab -> tab.status }) { index, tab ->
            val isSelected = index == selectedIndex
            val label = kanbanColumnLabel(tab.status)
            val description =
                tab.count?.let { pluralStringResource(R.plurals.kanban_chip_description, it, label, it) } ?: label
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(index) },
                shape = MaterialTheme.shapes.medium,
                label = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.heightIn(min = 40.dp).clearAndSetSemantics {},
                    ) {
                        Text(label, maxLines = 1)
                        tab.count?.let { KanbanCountBadge(it, isSelected) }
                    }
                },
                leadingIcon = {
                    Icon(kanbanStatusIcon(tab.status), contentDescription = null, Modifier.size(18.dp))
                },
                colors =
                    FilterChipDefaults.filterChipColors(
                        labelColor = MaterialTheme.colorScheme.onSurface,
                        iconColor = MaterialTheme.colorScheme.onSurface,
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                modifier =
                    Modifier
                        .semantics {
                            role = Role.Tab
                            contentDescription = description
                        }.testTag("kanban_chip_${tab.status}"),
            )
        }
    }
}

/**
 * Grok × Gemini quick-filter row above the status tabs: "Alle (N)", the "Hoch" priority toggle,
 * the filter sheet and "+ Aufgabe". Every chip is a real state, no mockup-only label.
 */
@Composable
internal fun KanbanQuickFilterChips(
    totalCount: Int,
    highPriorityOnly: Boolean,
    sheetFiltersActive: Boolean,
    anyFilterActive: Boolean,
    canCreate: Boolean,
    onShowAll: () -> Unit,
    onToggleHighPriority: () -> Unit,
    onOpenFilters: () -> Unit,
    onNewTask: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        contentPadding = PaddingValues(horizontal = Spacing.lg),
        modifier = modifier.fillMaxWidth().testTag("kanban_quick_filters"),
    ) {
        item {
            KanbanQuickChip(
                label = stringResource(R.string.kanban_filter_all, totalCount),
                selected = !anyFilterActive,
                onClick = onShowAll,
                modifier = Modifier.testTag("kanban_quick_all"),
            )
        }
        item {
            KanbanQuickChip(
                label = stringResource(R.string.kanban_prio_high),
                selected = highPriorityOnly,
                onClick = onToggleHighPriority,
                modifier = Modifier.testTag("kanban_quick_high"),
            )
        }
        item {
            KanbanQuickChip(
                label = stringResource(R.string.kanban_filters_quick),
                selected = sheetFiltersActive,
                onClick = onOpenFilters,
                leading = { Icon(Icons.Filled.Tune, contentDescription = null, Modifier.size(18.dp)) },
                modifier = Modifier.testTag("kanban_quick_filter_open"),
            )
        }
        item {
            KanbanQuickChip(
                label = "+ ${stringResource(R.string.kanban_new_task)}",
                selected = false,
                enabled = canCreate,
                onClick = onNewTask,
                modifier = Modifier.testTag("kanban_add_task"),
            )
        }
    }
}

@Composable
private fun KanbanQuickChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    if (LocalAppDesign.current == AppDesign.ORBIT) {
        // Orbit `.chips`: 44dp tall, 14dp corners, soft accent fill with a check when selected.
        Row(
            modifier =
                modifier
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (selected) scheme.primaryContainer else Color.Transparent)
                    .then(
                        if (selected) {
                            Modifier
                        } else {
                            Modifier.border(1.dp, scheme.outlineVariant, RoundedCornerShape(14.dp))
                        },
                    ).clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                    .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(16.dp),
                )
            }
            leading?.invoke()
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = if (selected) scheme.primary else scheme.onSurface,
                maxLines = 1,
            )
        }
        return
    }
    FilterChip(
        selected = selected,
        onClick = onClick,
        enabled = enabled,
        shape = TonalDefaults.ChipShape,
        label = { Text(label, maxLines = 1) },
        leadingIcon = leading,
        colors =
            FilterChipDefaults.filterChipColors(
                labelColor = scheme.onSurface,
                iconColor = scheme.onSurface,
                selectedContainerColor = scheme.primaryContainer,
                selectedLabelColor = scheme.onPrimaryContainer,
                selectedLeadingIconColor = scheme.onPrimaryContainer,
            ),
        modifier = modifier,
    )
}

@Composable
private fun KanbanCountBadge(
    count: Int,
    selected: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                .background(if (selected) scheme.primary else scheme.surfaceContainerHighest, CircleShape)
                .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) readableOn(scheme.primary, scheme.onPrimary, scheme.surface) else scheme.onSurface,
        )
    }
}
