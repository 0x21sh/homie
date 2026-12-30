package com.m57.hermescontrol.ui.kanban.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.model.KanbanTask
import com.m57.hermescontrol.theme.AppDesign
import com.m57.hermescontrol.theme.LocalAppDesign
import com.m57.hermescontrol.theme.LocalHermesStatusColors
import com.m57.hermescontrol.theme.Spacing
import com.m57.hermescontrol.ui.common.Card
import com.m57.hermescontrol.ui.common.ExpressiveButton
import com.m57.hermescontrol.ui.common.ExpressiveLinearProgressIndicator
import com.m57.hermescontrol.ui.common.ExpressiveOutlinedButton
import com.m57.hermescontrol.ui.common.TonalDefaults
import com.m57.hermescontrol.ui.kanban.KanbanArcState
import com.m57.hermescontrol.ui.kanban.KanbanRuntimeHelper
import com.m57.hermescontrol.ui.kanban.KanbanTaskAction

/** One task on the board. Tap opens it, long press starts the multi-selection. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KanbanTaskCard(
    task: KanbanTask,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onAction: (KanbanTaskAction) -> Unit,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    selectionMode: Boolean = false,
    isBusy: Boolean = false,
    defaultAssignee: String? = null,
    nowSeconds: Long = System.currentTimeMillis() / 1000L,
) {
    val scheme = MaterialTheme.colorScheme
    val statusColors = LocalHermesStatusColors.current
    // Grok × Gemini board: task cards sit one surface step above the canvas (surface-2 = Karte 2).
    // Orbit (`.boardtask`): flat surface card, 16dp corners, no contour unless selected.
    val orbit = LocalAppDesign.current == AppDesign.ORBIT
    val classic = LocalAppDesign.current == AppDesign.CLASSIC
    val container =
        when {
            isSelected -> scheme.primaryContainer
            orbit || classic -> scheme.surfaceContainer
            else -> scheme.surfaceContainerHigh
        }
    val content = if (isSelected) scheme.onPrimaryContainer else scheme.onSurface
    val muted = if (isSelected) scheme.onPrimaryContainer else scheme.onSurfaceVariant
    val errorText = readableOn(container, statusColors.error, scheme.error, content)
    val warningText = readableOn(container, statusColors.warning, content)
    val status = task.status.lowercase()
    val arcState = KanbanRuntimeHelper.arcState(task, defaultAssignee, nowSeconds)
    val shape = if (classic) TonalDefaults.CardShape else RoundedCornerShape(if (orbit) 16.dp else 14.dp)
    val border =
        when {
            isSelected -> BorderStroke(TonalDefaults.Hairline, scheme.primary)
            orbit || classic -> null
            else -> BorderStroke(TonalDefaults.Hairline, scheme.outlineVariant)
        }

    Card(
        colors = CardDefaults.cardColors(containerColor = container, contentColor = content),
        shape = shape,
        border = border,
        modifier =
            modifier
                .fillMaxWidth()
                .clip(shape)
                .semantics { if (selectionMode) selected = isSelected }
                .combinedClickable(
                    onClickLabel =
                        stringResource(if (selectionMode) R.string.kanban_select_task else R.string.kanban_open_task),
                    onLongClickLabel = stringResource(R.string.kanban_select_task),
                    onLongClick = onLongClick,
                    onClick = onClick,
                ).testTag("kanban_card_${task.id}"),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                KanbanStatusPill(task.status)
                if (isSelected) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = content)
                } else {
                    KanbanPriority(task.priority ?: 0, muted = muted, high = warningText)
                }
            }

            Text(
                text = task.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )

            val description = if (status == "done") task.latestSummary ?: task.body else task.body
            if (!description.isNullOrBlank()) {
                Text(
                    text = description.trim(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (status == "running" && arcState != KanbanArcState.STALE) {
                val label = stringResource(R.string.kanban_running_progress)
                ExpressiveLinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
                    color = statusColors.success,
                )
            }
            if (arcState == KanbanArcState.STALE) {
                KanbanNoteRow(stringResource(R.string.kanban_runtime_stale_badge), warningText)
            }
            if (KanbanRuntimeHelper.isWontRun(task, defaultAssignee)) {
                KanbanNoteRow(stringResource(R.string.kanban_runtime_wont_run_badge), errorText)
            }
            // The server closes a blocked run with the reason as its summary.
            val reason = task.latestSummary
            if (status == "blocked" && !reason.isNullOrBlank()) {
                KanbanNoteRow(
                    text = reason.trim(),
                    color = errorText,
                    description = stringResource(R.string.kanban_blocked_reason, reason.trim()),
                    maxLines = 3,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                modifier = Modifier.fillMaxWidth(),
            ) {
                val assignee =
                    task.assignee?.takeIf { it.isNotBlank() }
                        ?: defaultAssignee
                            ?.takeIf { it.isNotBlank() && arcState == KanbanArcState.QUEUED }
                            ?.let { stringResource(R.string.kanban_assignee_default_suffix, it) }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    if (assignee != null) {
                        Icon(Icons.Filled.Person, contentDescription = null, Modifier.size(16.dp), tint = muted)
                    }
                    Text(
                        text = assignee ?: stringResource(R.string.kanban_not_assigned),
                        style = MaterialTheme.typography.labelMedium,
                        color = muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val time =
                    if (status == "running") {
                        KanbanRuntimeHelper
                            .formatElapsed(task.currentRunStartedAt ?: task.startedAt, nowSeconds)
                            ?.let { stringResource(R.string.kanban_running_since, it) }
                    } else {
                        task.createdAt?.let { kanbanAgeLabel(it, nowSeconds) }
                    }
                time?.let {
                    Text(it, style = MaterialTheme.typography.labelMedium, color = muted, maxLines = 1)
                }
            }

            KanbanCounters(task, muted, errorText)

            if (!selectionMode) KanbanQuickActions(status, enabled = !isBusy, onAction = onAction)
        }
    }
}

@Composable
private fun KanbanPriority(
    priority: Int,
    muted: Color,
    high: Color,
) {
    val isHigh = priority >= 2
    val label = kanbanPriorityLabel(priority)
    val description = stringResource(R.string.kanban_prio_description, label)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.clearAndSetSemantics { contentDescription = description },
    ) {
        if (isHigh) {
            Icon(Icons.Filled.ArrowUpward, contentDescription = null, Modifier.size(14.dp), tint = high)
        }
        Text(label, style = MaterialTheme.typography.labelMedium, color = if (isHigh) high else muted, maxLines = 1)
    }
}

/** Warning icon plus text, so the message never depends on the colour alone. */
@Composable
internal fun KanbanNoteRow(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    description: String = text,
    maxLines: Int = Int.MAX_VALUE,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier.clearAndSetSemantics { contentDescription = description },
    ) {
        Icon(Icons.Filled.Warning, contentDescription = null, Modifier.padding(top = 2.dp).size(16.dp), tint = color)
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = color,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KanbanCounters(
    task: KanbanTask,
    muted: Color,
    error: Color,
) {
    val progress = task.progress?.takeIf { it.total > 0 }
    val links = task.linkCounts?.let { it.parents + it.children } ?: 0
    val warnings = task.warnings?.count ?: 0
    if (progress == null && task.commentCount == 0 && links == 0 && warnings == 0) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
        progress?.let {
            KanbanCounter(
                Icons.Filled.TaskAlt,
                "${it.done}/${it.total}",
                stringResource(R.string.kanban_subtasks_done, it.done, it.total),
                muted,
            )
        }
        if (task.commentCount > 0) {
            KanbanCounter(
                Icons.Filled.ChatBubbleOutline,
                task.commentCount.toString(),
                pluralStringResource(R.plurals.kanban_comment_count, task.commentCount, task.commentCount),
                muted,
            )
        }
        if (links > 0) {
            KanbanCounter(
                Icons.Filled.Hub,
                links.toString(),
                pluralStringResource(R.plurals.kanban_link_count, links, links),
                muted,
            )
        }
        if (warnings > 0) {
            KanbanCounter(
                Icons.Filled.Warning,
                warnings.toString(),
                pluralStringResource(R.plurals.kanban_warning_count, warnings, warnings),
                error,
            )
        }
    }
}

@Composable
private fun KanbanCounter(
    icon: ImageVector,
    text: String,
    description: String,
    color: Color,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.clearAndSetSemantics { contentDescription = description },
    ) {
        Icon(icon, contentDescription = null, Modifier.size(14.dp), tint = color)
        Text(text, style = MaterialTheme.typography.labelMedium, color = color)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KanbanQuickActions(
    status: String,
    enabled: Boolean,
    onAction: (KanbanTaskAction) -> Unit,
) {
    val touch = Modifier.heightIn(min = 48.dp)
    when (status) {
        "triage" -> {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                ExpressiveButton(
                    onClick = { onAction(KanbanTaskAction.TODO) },
                    enabled = enabled,
                    modifier = touch,
                ) { Text(stringResource(R.string.kanban_quick_accept)) }
                ExpressiveOutlinedButton(
                    onClick = { onAction(KanbanTaskAction.ARCHIVE) },
                    enabled = enabled,
                    modifier = touch,
                ) { Text(stringResource(R.string.kanban_quick_discard)) }
            }
        }

        "todo" -> {
            ExpressiveOutlinedButton(
                onClick = { onAction(KanbanTaskAction.READY) },
                enabled = enabled,
                modifier = touch,
            ) { Text(stringResource(R.string.kanban_quick_release)) }
        }

        "blocked" -> {
            ExpressiveOutlinedButton(
                onClick = { onAction(KanbanTaskAction.UNBLOCK) },
                enabled = enabled,
                modifier = touch,
            ) { Text(stringResource(R.string.kanban_quick_unblock)) }
        }
    }
}
