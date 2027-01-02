package com.m57.hermescontrol.ui.activity

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.ui.common.rememberHapticClick
import com.m57.hermescontrol.ui.orbit.OrbitGroup
import com.m57.hermescontrol.ui.orbit.OrbitPrimaryAction
import com.m57.hermescontrol.ui.orbit.OrbitSecondaryAction
import com.m57.hermescontrol.ui.orbit.OrbitSectionHead
import com.m57.hermescontrol.ui.orbit.OrbitTag
import com.m57.hermescontrol.ui.common.ExpressiveCircularProgressIndicator as CircularProgressIndicator

/**
 * Fork (homie): Orbit activity list (`activity` route in `docs/design/orbit/Homie-Orbit.html`):
 * "Wartet auf dich" approval cards with deny / allow capsules, a "Läuft" group with working
 * indicators and "Heute erledigt" rows. Same models, callbacks and test tags as `ActivityList`.
 */
@Composable
internal fun OrbitActivityList(
    approvals: List<ActivityApproval>,
    runs: List<ActivityRun>,
    done: List<ActivityDone>,
    nowSeconds: Double,
    busyKey: String?,
    onAllow: (ActivityApproval) -> Unit,
    onDeny: (ActivityApproval) -> Unit,
    onDetails: (ActivityApproval) -> Unit,
    onOpenRun: (ActivityRun) -> Unit,
    onOpenDone: (ActivityDone) -> Unit,
    tasks: List<ActivityTask> = emptyList(),
    busyTaskKey: String? = null,
    onToggleTaskPause: (ActivityTask) -> Unit = {},
) {
    val doneGroups = remember(done) { groupActivityDone(done) }
    val watchedTasks =
        remember(tasks) { tasks.filter { it.kind == ActivityTaskKind.WATCH }.sortedBy { it.nextCheck?.toInstant() } }
    val upcomingTasks =
        remember(tasks) { tasks.filter { it.kind == ActivityTaskKind.ROUTINE }.sortedBy { it.nextCheck?.toInstant() } }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (approvals.isNotEmpty()) {
            item(key = "waiting-header") {
                OrbitSectionHead(
                    title = stringResource(R.string.activity_section_waiting),
                    modifier = Modifier.testTag("activity_section_waiting"),
                )
            }
            items(
                items = approvals,
                key = { approval ->
                    "approval-${approval.profileName}-${approval.sessionId}-${approval.requestId ?: "wait"}"
                },
            ) { approval ->
                OrbitApprovalCard(
                    approval = approval,
                    nowSeconds = nowSeconds,
                    busy = busyKey != null,
                    onAllow = { onAllow(approval) },
                    onDeny = { onDeny(approval) },
                    onDetails = { onDetails(approval) },
                )
            }
        }
        if (runs.isNotEmpty()) {
            item(key = "running-header") {
                OrbitSectionHead(
                    title = stringResource(R.string.activity_section_running),
                    modifier = Modifier.testTag("activity_section_running"),
                )
            }
            item(key = "running-card") {
                OrbitGroup {
                    runs.forEach { run ->
                        OrbitRunRow(run = run, nowSeconds = nowSeconds, onClick = { onOpenRun(run) })
                    }
                }
            }
        }
        if (watchedTasks.isNotEmpty()) {
            item(key = "watched-header") {
                OrbitSectionHead(
                    title = stringResource(R.string.activity_section_watched),
                    modifier = Modifier.testTag("activity_section_watched"),
                )
            }
            items(items = watchedTasks, key = { task -> "watch-${task.key}" }) { task ->
                OrbitTaskCard(
                    task = task,
                    nowSeconds = nowSeconds,
                    busy = busyTaskKey == task.key,
                    onTogglePause = { onToggleTaskPause(task) },
                )
            }
        }
        if (upcomingTasks.isNotEmpty()) {
            item(key = "upcoming-header") {
                OrbitSectionHead(
                    title = stringResource(R.string.activity_section_upcoming),
                    modifier = Modifier.testTag("activity_section_upcoming"),
                )
            }
            items(items = upcomingTasks, key = { task -> "routine-${task.key}" }) { task ->
                OrbitTaskCard(
                    task = task,
                    nowSeconds = nowSeconds,
                    busy = busyTaskKey == task.key,
                    onTogglePause = { onToggleTaskPause(task) },
                )
            }
        }
        if (done.isNotEmpty()) {
            item(key = "done-header") {
                OrbitSectionHead(
                    title = stringResource(R.string.activity_section_done),
                    modifier = Modifier.testTag("activity_section_done"),
                )
            }
            val grouped = doneGroups.size > 1
            doneGroups.forEach { group ->
                if (grouped) {
                    item(key = "done-group-${group.profileName}") {
                        Text(
                            text = group.profileTitle,
                            modifier = Modifier.padding(start = 4.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                item(key = "done-card-${group.profileName}") {
                    OrbitGroup {
                        group.items.forEach { item ->
                            OrbitDoneRow(item = item, onClick = { onOpenDone(item) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OrbitApprovalCard(
    approval: ActivityApproval,
    nowSeconds: Double,
    busy: Boolean,
    onAllow: () -> Unit,
    onDeny: () -> Unit,
    onDetails: () -> Unit,
) {
    val key = approval.requestId ?: approval.sessionId
    val title = approval.title ?: stringResource(R.string.activity_fallback_approval)
    val since = formatActivityAge(approval.since, nowSeconds)
    val sinceLabel = since?.let { stringResource(R.string.activity_since, it) }
    val meta = listOfNotNull(approval.profileTitle, sinceLabel).joinToString(" · ")
    OrbitGroup(modifier = Modifier.testTag("activity_approval_$key")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = approval.profileTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (meta.isNotEmpty()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            OrbitTag(stringResource(R.string.activity_approval_tag))
        }
        Text(
            text = title,
            modifier = Modifier.padding(top = 12.dp),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        if (!approval.detail.isNullOrBlank()) {
            Text(
                text = approval.detail,
                modifier = Modifier.padding(top = 5.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (approval.requestId != null) {
                OrbitSecondaryAction(
                    text = stringResource(R.string.activity_action_deny),
                    onClick = onDeny,
                    enabled = !busy,
                    modifier = Modifier.weight(1f).testTag("activity_deny_$key"),
                )
                OrbitPrimaryAction(
                    text = stringResource(R.string.activity_action_allow),
                    onClick = onAllow,
                    enabled = !busy,
                    modifier = Modifier.weight(1f).testTag("activity_allow_$key"),
                )
            }
        }
        Text(
            text = stringResource(R.string.activity_action_details),
            modifier =
                Modifier
                    .padding(top = 6.dp)
                    .clickable(role = Role.Button, onClick = onDetails)
                    .testTag("activity_details_$key")
                    .padding(vertical = 8.dp),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun OrbitRunRow(
    run: ActivityRun,
    nowSeconds: Double,
    onClick: () -> Unit,
) {
    val elapsed = formatActivityElapsed(run.since, nowSeconds)
    val sinceLabel = elapsed?.let { stringResource(R.string.activity_since, it) }
    val subtitle = listOfNotNull(run.profileTitle, sinceLabel, run.description).joinToString(" · ")
    com.m57.hermescontrol.ui.orbit.OrbitRow(
        title = run.title ?: stringResource(R.string.activity_fallback_run),
        subtitle = subtitle.ifEmpty { null },
        modifier = Modifier.testTag("activity_run_${run.sessionId}"),
        onClick = onClick,
        leading = {
            Box(modifier = Modifier.size(26.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        },
        divider = false,
    )
}

@Composable
private fun OrbitTaskCard(
    task: ActivityTask,
    nowSeconds: Double,
    busy: Boolean,
    onTogglePause: () -> Unit,
) {
    val haptic = rememberHapticClick()
    var expanded by rememberSaveable(task.key) { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    val kindLabel = activityTaskKindTag(task.kind)
    val nextLabel = activityNextCheckLabel(task, nowSeconds)
    val outcomeLabel = activityOutcomeLabel(task, nowSeconds)
    val outcomeColor = if (task.lastOutcome.isFailure()) scheme.error else scheme.onSurfaceVariant
    OrbitGroup(modifier = Modifier.testTag("activity_task_${task.key}")) {
        Column(Modifier.padding(15.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector =
                        if (task.kind == ActivityTaskKind.WATCH) {
                            Icons.Filled.Visibility
                        } else {
                            Icons.Filled.Schedule
                        },
                    contentDescription = null,
                    tint = if (task.lastOutcome.isFailure()) scheme.error else scheme.primary,
                    modifier = Modifier.size(21.dp),
                )
                Column(Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = task.title,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.titleSmall,
                            color = scheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        OrbitTag(kindLabel)
                    }
                    Text(
                        text = listOf(task.profileTitle, nextLabel).joinToString(" · "),
                        modifier = Modifier.padding(top = 4.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = outcomeLabel,
                        modifier = Modifier.padding(top = 2.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = outcomeColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text =
                        stringResource(
                            if (expanded) R.string.activity_action_hide_details else R.string.activity_action_details,
                        ),
                    modifier =
                        Modifier
                            .heightIn(min = 48.dp)
                            .clickable(role = Role.Button) { expanded = !expanded }
                            .testTag("activity_task_toggle_${task.key}")
                            .padding(vertical = 8.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.primary,
                )
                if (task.canPause || task.canResume) {
                    OrbitSecondaryAction(
                        text =
                            stringResource(
                                if (task.canResume) R.string.activity_action_resume else R.string.activity_action_pause,
                            ),
                        onClick = {
                            haptic()
                            onTogglePause()
                        },
                        enabled = !busy,
                        modifier = Modifier.weight(1f).testTag("activity_task_pause_${task.key}"),
                    )
                }
            }
            if (expanded) {
                activityTaskDetailLines(task).forEach { line ->
                    Text(
                        text = line,
                        modifier = Modifier.padding(top = 4.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun OrbitDoneRow(
    item: ActivityDone,
    onClick: () -> Unit,
) {
    val time = formatActivityClock(item.completedAt)
    val subtitle = listOfNotNull(time, item.description).joinToString(" · ")
    com.m57.hermescontrol.ui.orbit.OrbitRow(
        title = item.title ?: stringResource(R.string.activity_fallback_run),
        subtitle = subtitle.ifEmpty { null },
        modifier = Modifier.testTag("activity_done_${item.sessionId}"),
        icon = Icons.Filled.Check,
        onClick = onClick,
        divider = false,
    )
}
