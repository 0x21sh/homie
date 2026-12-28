package com.m57.hermescontrol.ui.kanban.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.model.KanbanDetailEvent
import com.m57.hermescontrol.data.model.KanbanTask
import com.m57.hermescontrol.theme.LocalHermesStatusColors
import com.m57.hermescontrol.theme.Spacing
import com.m57.hermescontrol.ui.common.ActionSheet
import com.m57.hermescontrol.ui.common.ExpressiveButton
import com.m57.hermescontrol.ui.common.ExpressiveChoiceRow
import com.m57.hermescontrol.ui.common.ExpressiveCircularProgressIndicator
import com.m57.hermescontrol.ui.common.ExpressiveTextButton
import com.m57.hermescontrol.ui.kanban.KanbanEventFormatter
import com.m57.hermescontrol.ui.kanban.KanbanTaskAction
import com.m57.hermescontrol.ui.kanban.KanbanTaskSheetState
import com.m57.hermescontrol.ui.kanban.kanbanActionsForStatus
import com.m57.hermescontrol.ui.kanban.localizedKanbanEventLabel

private const val MAX_HISTORY = 8
private const val MAX_BODY_LINES = 8

/** Task details on the board: status, assignee, history and the two closing actions. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun KanbanTaskSheet(
    task: KanbanTask,
    sheet: KanbanTaskSheetState,
    profiles: List<String>,
    isBusy: Boolean,
    nowSeconds: Long,
    onAction: (KanbanTaskAction) -> Unit,
    onAssign: (String?) -> Unit,
    onOpenDetails: () -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val statusColors = LocalHermesStatusColors.current
    val status = task.status.lowercase()
    val actions = kanbanActionsForStatus(status)

    ActionSheet(onDismiss = onDismiss, modifier = Modifier.testTag("kanban_task_sheet")) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg),
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                KanbanStatusPill(status)
                Text(
                    text = task.id,
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.kanban_prio_description, kanbanPriorityLabel(task.priority ?: 0)),
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                )
            }
            Text(
                text = task.title,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            val body = sheet.detail?.task?.body ?: task.body
            if (!body.isNullOrBlank()) {
                Text(
                    text = body.trim(),
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = MAX_BODY_LINES,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val reason = task.latestSummary
            if (status == "blocked" && !reason.isNullOrBlank()) {
                KanbanNoteRow(
                    text = reason.trim(),
                    color =
                        readableOn(
                            scheme.surfaceContainerLow,
                            statusColors.error,
                            scheme.error,
                            scheme.onSurface,
                        ),
                    description = stringResource(R.string.kanban_blocked_reason, reason.trim()),
                )
            }

            Column {
                KanbanSheetLabel(stringResource(R.string.kanban_sheet_status))
                val statuses =
                    remember(status) { kanbanStatusTabs(mapOf(status to 1), archiveLoaded = true).map { it.status } }
                ExpressiveChoiceRow(
                    options = statuses.map { kanbanColumnLabel(it) },
                    selectedIndex = statuses.indexOf(status),
                    onSelect = { index ->
                        actions.firstOrNull { it.targetStatus == statuses[index] }?.let(onAction)
                    },
                    enabled = !isBusy,
                    icons = statuses.map { kanbanStatusIcon(it) },
                    // `running` is set by the dispatcher only, so it is never a manual target.
                    isOptionEnabled = { index ->
                        statuses[index] == status || actions.any { it.targetStatus == statuses[index] }
                    },
                    revealSelected = true,
                    modifier = Modifier.testTag("kanban_sheet_status"),
                )
            }

            Column {
                KanbanSheetLabel(stringResource(R.string.kanban_sheet_assignee))
                val current = task.assignee?.takeIf { it.isNotBlank() }
                val people = remember(profiles, current) { (profiles + listOfNotNull(current)).distinct() }
                val isRunning = status == "running"
                ExpressiveChoiceRow(
                    options = people + stringResource(R.string.kanban_assign_nobody),
                    selectedIndex = current?.let { people.indexOf(it) } ?: people.size,
                    onSelect = { onAssign(people.getOrNull(it)) },
                    enabled = !isBusy && !isRunning,
                    revealSelected = true,
                    modifier = Modifier.testTag("kanban_sheet_assignee"),
                )
                if (isRunning) {
                    Text(
                        text = stringResource(R.string.kanban_assign_running_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = Spacing.sm),
                    )
                }
            }

            Column {
                KanbanSheetLabel(stringResource(R.string.kanban_sheet_history))
                val events = sheet.detail?.events
                when {
                    events != null -> {
                        KanbanTimeline(events, nowSeconds)
                    }

                    sheet.errorMessage != null -> {
                        Text(
                            text = stringResource(R.string.kanban_sheet_history_failed, sheet.errorMessage),
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                        )
                    }

                    else -> {
                        ExpressiveCircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                    }
                }
                ExpressiveTextButton(onClick = onOpenDetails, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.kanban_sheet_details))
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (KanbanTaskAction.ARCHIVE in actions) {
                    ExpressiveButton(
                        onClick = { onAction(KanbanTaskAction.ARCHIVE) },
                        enabled = !isBusy,
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = scheme.errorContainer,
                                contentColor = scheme.onErrorContainer,
                            ),
                        modifier = kanbanPairedButtonWidth().heightIn(min = 48.dp).testTag("kanban_sheet_archive"),
                    ) { Text(stringResource(R.string.kanban_action_archive), maxLines = 1) }
                }
                if (KanbanTaskAction.COMPLETE in actions) {
                    ExpressiveButton(
                        onClick = { onAction(KanbanTaskAction.COMPLETE) },
                        enabled = !isBusy,
                        modifier = kanbanPairedButtonWidth().heightIn(min = 48.dp).testTag("kanban_sheet_complete"),
                    ) { Text(stringResource(R.string.kanban_action_complete), maxLines = 1) }
                }
            }
        }
    }
}

@Composable
private fun KanbanTimeline(
    events: List<KanbanDetailEvent>,
    nowSeconds: Long,
) {
    if (events.isEmpty()) {
        Text(
            text = stringResource(R.string.kanban_no_activity),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    val latest = remember(events) { events.sortedByDescending { it.id }.take(MAX_HISTORY) }
    val line = MaterialTheme.colorScheme.outlineVariant
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
        modifier =
            Modifier.drawBehind {
                val x = 5.dp.toPx()
                drawLine(line, Offset(x, 6.dp.toPx()), Offset(x, size.height), strokeWidth = 2.dp.toPx())
            },
    ) {
        latest.forEach { event ->
            val formatted = remember(event) { KanbanEventFormatter.format(event) }
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                modifier = Modifier.semantics(mergeDescendants = true) {},
            ) {
                Box(
                    Modifier
                        .padding(top = 5.dp)
                        .size(10.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape),
                )
                Column(Modifier.weight(1f)) {
                    Text(localizedKanbanEventLabel(formatted), style = MaterialTheme.typography.bodyMedium)
                    formatted.detail?.takeIf { it.isNotBlank() }?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = kanbanAgeLabel(event.createdAt, nowSeconds),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
