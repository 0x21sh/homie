package com.m57.hermescontrol.ui.inbox

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.model.SessionLiveStatus
import com.m57.hermescontrol.theme.LocalSpacing
import com.m57.hermescontrol.ui.common.Card
import com.m57.hermescontrol.ui.common.CountSectionHeader
import com.m57.hermescontrol.ui.common.EmptyState
import com.m57.hermescontrol.ui.common.ErrorState
import com.m57.hermescontrol.ui.common.RunningBar
import com.m57.hermescontrol.ui.common.SkeletonListState
import com.m57.hermescontrol.ui.common.StatusBadgeType
import com.m57.hermescontrol.ui.common.StatusIconPill
import com.m57.hermescontrol.ui.common.defaultIcon
import com.m57.hermescontrol.ui.common.listContentPadding
import com.m57.hermescontrol.ui.common.listItemSpacing

@Composable
internal fun AgentsMonitorContent(
    activeAgents: List<ActiveAgentItem>,
    processes: List<AgentProcessEntry>,
    agentsSupported: Boolean,
    isLoading: Boolean,
    errorMessage: String?,
    onRetry: () -> Unit,
    onOpenSession: (String) -> Unit,
    modifier: Modifier = Modifier,
    disconnected: Boolean = false,
) {
    val hasAny = activeAgents.isNotEmpty() || processes.isNotEmpty()

    when {
        disconnected && !hasAny -> {
            InboxDisconnectedState(onRetry)
        }

        isLoading && !hasAny -> {
            SkeletonListState()
        }

        errorMessage != null && !hasAny -> {
            ErrorState(
                message = errorMessage,
                onRetry = onRetry,
            )
        }

        !hasAny -> {
            EmptyState(
                icon = Icons.Filled.Memory,
                title = stringResource(R.string.inbox_agents_empty_title),
                subtitle =
                    if (agentsSupported) {
                        stringResource(R.string.inbox_agents_empty_desc)
                    } else {
                        stringResource(R.string.inbox_agents_unsupported_desc)
                    },
            )
        }

        else -> {
            LazyColumn(
                modifier = modifier.fillMaxSize().testTag("agents_monitor_list"),
                contentPadding = listContentPadding,
                verticalArrangement = listItemSpacing,
            ) {
                if (activeAgents.isNotEmpty()) {
                    item(key = "section_active_agents") {
                        CountSectionHeader(stringResource(R.string.inbox_agents_section_sessions), activeAgents.size)
                    }
                    items(activeAgents, key = { "agent_${it.sessionId}" }) { agent ->
                        ActiveAgentCard(
                            agent = agent,
                            onClick = { onOpenSession(agent.sessionId) },
                        )
                    }
                }

                if (processes.isNotEmpty()) {
                    item(key = "section_bg_processes") {
                        CountSectionHeader(stringResource(R.string.inbox_agents_section_processes), processes.size)
                    }
                    items(
                        processes,
                        key = { "proc_${it.ownerSessionId}_${it.processId}" },
                    ) { process ->
                        BackgroundProcessCard(
                            process = process,
                            onClick =
                                process.ownerSessionId.takeIf { it.isNotBlank() }?.let { owner ->
                                    { onOpenSession(owner) }
                                },
                        )
                    }
                }
            }
        }
    }
}

/** Status of a session as icon plus text. */
@Composable
internal fun SessionStatusPill(status: SessionLiveStatus) {
    val (label, type) = sessionStatusLabelAndType(status)
    val icon =
        when (status) {
            SessionLiveStatus.WAITING, SessionLiveStatus.WAITING_CLARIFY -> Icons.Filled.Schedule
            else -> type.defaultIcon
        }
    StatusIconPill(text = label, status = type, icon = icon)
}

/** Above this font scale a pill next to the title leaves no room for the title. */
private const val LARGE_TEXT_FONT_SCALE = 1.3f

@Composable
internal fun isLargeText(): Boolean = LocalDensity.current.fontScale > LARGE_TEXT_FONT_SCALE

/** Title with its status pill at the end; with large text the pill moves below the title. */
@Composable
private fun TitleWithPill(
    title: @Composable (Modifier) -> Unit,
    pill: @Composable () -> Unit,
) {
    val spacing = LocalSpacing.current
    if (isLargeText()) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            title(Modifier.fillMaxWidth())
            pill()
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            title(Modifier.weight(1f))
            pill()
        }
    }
}

@Composable
private fun IconMeta(
    icon: ImageVector,
    text: String,
    color: Color,
    iconTint: Color = color,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = iconTint)
        Text(text = text, style = MaterialTheme.typography.bodySmall, color = color)
    }
}

@Composable
private fun ActiveAgentCard(
    agent: ActiveAgentItem,
    onClick: () -> Unit,
) {
    val spacing = LocalSpacing.current
    val waiting = agent.status.isWaiting
    val metaColor = inboxMetaColor(waiting)
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().testTag("active_agent_${agent.sessionId}"),
        colors = inboxCardColors(raised = waiting),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            TitleWithPill(
                title = { titleModifier ->
                    Text(
                        text = agent.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = titleModifier,
                    )
                },
                pill = { SessionStatusPill(agent.status) },
            )
            if (agent.status == SessionLiveStatus.WORKING) RunningBar()
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(spacing.md),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (agent.subagents > 0) {
                    IconMeta(
                        icon = Icons.Filled.Groups,
                        text =
                            pluralStringResource(
                                R.plurals.inbox_agents_subagent_count,
                                agent.subagents,
                                agent.subagents,
                            ),
                        color = metaColor,
                        iconTint = MaterialTheme.colorScheme.primary,
                    )
                }
                if (agent.backgroundProcesses > 0) {
                    IconMeta(
                        icon = Icons.Filled.Terminal,
                        text =
                            pluralStringResource(
                                R.plurals.inbox_agents_process_count,
                                agent.backgroundProcesses,
                                agent.backgroundProcesses,
                            ),
                        color = metaColor,
                    )
                }
                if (agent.subagents == 0 && agent.backgroundProcesses == 0) {
                    Text(
                        text = agent.source?.takeIf { it.isNotBlank() } ?: agent.sessionId,
                        style = MaterialTheme.typography.bodySmall,
                        color = metaColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** Known gateway words get a translated label, anything else is shown as reported. */
@Composable
private fun processStatusLabelAndType(status: String): Pair<String, StatusBadgeType> =
    when (status.trim().lowercase()) {
        "", "running", "active" -> stringResource(R.string.cron_status_running) to StatusBadgeType.INFO
        "completed", "done", "exited" -> stringResource(R.string.inbox_status_finished) to StatusBadgeType.SUCCESS
        "failed", "error", "killed" -> stringResource(R.string.inbox_status_failed) to StatusBadgeType.ERROR
        else -> status to StatusBadgeType.WARNING
    }

@Composable
private fun BackgroundProcessCard(
    process: AgentProcessEntry,
    onClick: (() -> Unit)?,
) {
    val modifier = Modifier.fillMaxWidth().testTag("agent_process_${process.processId}")
    if (onClick != null) {
        Card(onClick = onClick, modifier = modifier) { BackgroundProcessBody(process) }
    } else {
        Card(modifier = modifier) { BackgroundProcessBody(process) }
    }
}

@Composable
private fun BackgroundProcessBody(process: AgentProcessEntry) {
    val spacing = LocalSpacing.current
    val metaColor = inboxMetaColor(raised = false)
    val (statusLabel, statusType) = processStatusLabelAndType(process.status)
    Column(
        modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        TitleWithPill(
            title = { titleModifier ->
                Row(
                    modifier = titleModifier,
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Terminal,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = metaColor,
                    )
                    Text(
                        text = process.command.ifBlank { stringResource(R.string.inbox_agents_unknown_command) },
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            },
            pill = { StatusIconPill(text = statusLabel, status = statusType) },
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Text(
                text = process.ownerTitle,
                style = MaterialTheme.typography.bodySmall,
                color = metaColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconMeta(Icons.Filled.Schedule, formatUptimeSeconds(process.uptimeSeconds), metaColor)
        }
    }
}

@Composable
internal fun sessionStatusLabelAndType(status: SessionLiveStatus): Pair<String, StatusBadgeType> =
    when (status) {
        SessionLiveStatus.WAITING_APPROVAL -> {
            stringResource(R.string.sessions_live_status_approval) to StatusBadgeType.WARNING
        }

        SessionLiveStatus.WAITING_CLARIFY -> {
            stringResource(R.string.sessions_live_status_clarify) to StatusBadgeType.WARNING
        }

        SessionLiveStatus.WAITING -> {
            stringResource(R.string.inbox_status_waiting) to StatusBadgeType.WARNING
        }

        SessionLiveStatus.WORKING -> {
            stringResource(R.string.sessions_live_status_running) to StatusBadgeType.INFO
        }

        SessionLiveStatus.DONE -> {
            stringResource(R.string.inbox_status_finished) to StatusBadgeType.SUCCESS
        }

        SessionLiveStatus.FAILED -> {
            stringResource(R.string.inbox_status_failed) to StatusBadgeType.ERROR
        }
    }

internal fun formatUptimeSeconds(uptimeSeconds: Long): String {
    val safe = uptimeSeconds.coerceAtLeast(0L)
    return when {
        safe < 60L -> "${safe}s"
        safe < 3600L -> "${safe / 60L}m ${safe % 60L}s"
        else -> "${safe / 3600L}h ${(safe % 3600L) / 60L}m"
    }
}
