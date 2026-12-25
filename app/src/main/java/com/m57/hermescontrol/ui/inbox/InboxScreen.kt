package com.m57.hermescontrol.ui.inbox

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.MarkEmailUnread
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.model.SessionLiveStatus
import com.m57.hermescontrol.data.ws.HermesWsClient
import com.m57.hermescontrol.data.ws.contract.InboxItem
import com.m57.hermescontrol.theme.HermesControlTheme
import com.m57.hermescontrol.theme.LocalHermesStatusColors
import com.m57.hermescontrol.theme.LocalSpacing
import com.m57.hermescontrol.theme.ThemePreference
import com.m57.hermescontrol.ui.common.Card
import com.m57.hermescontrol.ui.common.CountBadge
import com.m57.hermescontrol.ui.common.CountFilterChip
import com.m57.hermescontrol.ui.common.CountSectionHeader
import com.m57.hermescontrol.ui.common.EmptyState
import com.m57.hermescontrol.ui.common.ErrorState
import com.m57.hermescontrol.ui.common.HermesIconButton
import com.m57.hermescontrol.ui.common.HermesScaffold
import com.m57.hermescontrol.ui.common.NavIcon
import com.m57.hermescontrol.ui.common.RunningBar
import com.m57.hermescontrol.ui.common.SkeletonListState
import com.m57.hermescontrol.ui.common.StatusBadgeType
import com.m57.hermescontrol.ui.common.StatusIconPill
import com.m57.hermescontrol.ui.common.ToastEffect
import com.m57.hermescontrol.ui.common.isOffline
import com.m57.hermescontrol.ui.common.listContentPadding
import com.m57.hermescontrol.ui.common.listItemSpacing
import com.m57.hermescontrol.ui.common.readableOn
import com.m57.hermescontrol.ui.common.startAccent
import com.m57.hermescontrol.ui.common.ExpressiveOutlinedButton as OutlinedButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InboxScreen(
    onOpenDrawer: () -> Unit,
    viewModel: InboxViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val dataScope by AuthManager.dataScopeFlow.collectAsStateWithLifecycle()
    val connectionStatus by HermesWsClient.connectionStatus.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.startObserving()
    }

    LaunchedEffect(dataScope) {
        viewModel.clearScopeOwnedState()
        if (dataScope != null) {
            viewModel.refresh()
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (AuthManager.currentDataScope() != null) {
            viewModel.refresh(silent = true)
        }
    }

    ToastEffect(
        toastMessage = state.feedbackMessage,
        onClearToast = viewModel::clearFeedback,
    )

    InboxScreenScaffold(
        state = state,
        onOpenDrawer = onOpenDrawer,
        onRefresh = {
            // No-op unless the connection is really down; otherwise "Retry" could only fail again.
            if (connectionStatus.isOffline()) HermesWsClient.connect()
            viewModel.refresh()
        },
        onSelectTab = { viewModel.selectTab(it) },
        onSelectFilter = { viewModel.selectFilter(it) },
        onOpenSession = { sessionId, readOnly ->
            NavigationController.openChatSession(sessionId, readOnly = readOnly)
        },
        onOpenCronItem = { item ->
            if (item.unread && !item.running) {
                viewModel.markCronItemRead(item.sessionId, read = true)
            }
            NavigationController.openChatSession(item.sessionId, readOnly = item.running)
        },
        onToggleCronRead = { item ->
            viewModel.markCronItemRead(item.sessionId, read = item.unread)
        },
        onDismissAttention = { sessionId ->
            viewModel.dismissAttention(sessionId)
        },
        disconnected = connectionStatus.isOffline(),
        agentStrip = { InboxAgentStrip(dataScope) },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun InboxScreenScaffold(
    state: InboxUiState,
    onOpenDrawer: () -> Unit,
    onRefresh: () -> Unit,
    onSelectTab: (TriageTab) -> Unit,
    onSelectFilter: (InboxFilter) -> Unit,
    onOpenSession: (sessionId: String, readOnly: Boolean) -> Unit,
    onOpenCronItem: (InboxItem) -> Unit,
    onToggleCronRead: (InboxItem) -> Unit,
    onDismissAttention: (String) -> Unit,
    nowEpochSeconds: Long = System.currentTimeMillis() / 1000L,
    disconnected: Boolean = false,
    agentStrip: @Composable () -> Unit = {},
) {
    HermesScaffold(
        title = { Text(stringResource(R.string.screen_inbox)) },
        navigationIcon = NavIcon.Menu(onOpenDrawer),
        isRefreshing = state.isRefreshing,
        onRefresh = onRefresh,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            agentStrip()
            TriageTabs(
                activeTab = state.activeTab,
                inboxCount = state.inboxBadgeCount,
                agentsCount = state.agentsTotalCount,
                onSelectTab = onSelectTab,
            )

            when (state.activeTab) {
                TriageTab.INBOX -> {
                    UnifiedInboxContent(
                        state = state,
                        onSelectFilter = onSelectFilter,
                        onRetry = onRefresh,
                        onOpenSession = { sessionId -> onOpenSession(sessionId, false) },
                        onOpenCronItem = onOpenCronItem,
                        onToggleCronRead = onToggleCronRead,
                        onDismissAttention = onDismissAttention,
                        nowEpochSeconds = nowEpochSeconds,
                        disconnected = disconnected,
                    )
                }

                TriageTab.AGENTS -> {
                    AgentsMonitorContent(
                        activeAgents = state.activeAgents,
                        processes = state.backgroundProcesses,
                        agentsSupported = state.agentsSupported,
                        isLoading = state.agentsLoading,
                        errorMessage = state.agentsErrorMessage,
                        onRetry = onRefresh,
                        onOpenSession = { sessionId -> onOpenSession(sessionId, false) },
                        disconnected = disconnected,
                    )
                }
            }
        }
    }
}

/** Everything the inbox tab holds that is new or open: requests, finished runs and unread cron results. */
internal val InboxUiState.inboxBadgeCount: Int
    get() = actionItems.size + finishedItems.size + if (cronInboxSupported) cronUnreadCount else 0

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TriageTabs(
    activeTab: TriageTab,
    inboxCount: Int,
    agentsCount: Int,
    onSelectTab: (TriageTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    PrimaryTabRow(
        selectedTabIndex = activeTab.ordinal,
        modifier = modifier.fillMaxWidth().testTag("triage_tabs"),
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        TriageTabItem(
            selected = activeTab == TriageTab.INBOX,
            onClick = { onSelectTab(TriageTab.INBOX) },
            label = stringResource(R.string.inbox_tab_inbox),
            icon = Icons.Filled.Inbox,
            count = inboxCount,
            modifier = Modifier.testTag("triage_tab_inbox"),
        )
        TriageTabItem(
            selected = activeTab == TriageTab.AGENTS,
            onClick = { onSelectTab(TriageTab.AGENTS) },
            label = stringResource(R.string.inbox_tab_agents),
            icon = Icons.Filled.Memory,
            count = agentsCount,
            modifier = Modifier.testTag("triage_tab_agents"),
        )
    }
}

/** Icon, label and counter in one line, 56dp high. */
@Composable
private fun TriageTabItem(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    icon: ImageVector,
    count: Int,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Tab(
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        selectedContentColor = scheme.primary,
        unselectedContentColor = scheme.onSurfaceVariant,
    ) {
        Row(
            modifier = Modifier.heightIn(min = 56.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // Large text needs the width for the label.
            if (!isLargeText()) Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            CountBadge(count, containerColor = scheme.primary, contentColor = scheme.onPrimary)
        }
    }
}

@Composable
internal fun UnifiedInboxContent(
    state: InboxUiState,
    onSelectFilter: (InboxFilter) -> Unit,
    onRetry: () -> Unit,
    onOpenSession: (String) -> Unit,
    onOpenCronItem: (InboxItem) -> Unit,
    onToggleCronRead: (InboxItem) -> Unit,
    onDismissAttention: (String) -> Unit,
    modifier: Modifier = Modifier,
    nowEpochSeconds: Long = System.currentTimeMillis() / 1000L,
    disconnected: Boolean = false,
) {
    // Without cron support the cron chip is gone, so a remembered cron filter must not hide the rest.
    val filter =
        state.activeFilter.takeIf { state.cronInboxSupported || it != InboxFilter.CRON } ?: InboxFilter.ALL
    val showAction = filter == InboxFilter.ALL || filter == InboxFilter.ACTION
    val showFinished = filter == InboxFilter.ALL || filter == InboxFilter.FINISHED
    val showCron =
        state.cronInboxSupported &&
            (filter == InboxFilter.ALL || filter == InboxFilter.CRON)

    val visibleAction = if (showAction) state.actionItems else emptyList()
    val visibleFinished = if (showFinished) state.finishedItems else emptyList()
    val visibleCron = if (showCron) state.cronItems else emptyList()
    val hasAnyVisible = visibleAction.isNotEmpty() || visibleFinished.isNotEmpty() || visibleCron.isNotEmpty()
    val hasAnyData = state.attentionItems.isNotEmpty() || state.cronItems.isNotEmpty()

    Column(modifier = modifier.fillMaxSize()) {
        InboxFilterRow(
            activeFilter = filter,
            cronSupported = state.cronInboxSupported,
            onSelectFilter = onSelectFilter,
            actionCount = state.actionItems.size,
            cronCount = state.cronUnreadCount,
            finishedCount = state.finishedItems.size,
        )

        when {
            // Before loading: without a connection the requests only wait for their timeout.
            disconnected && !hasAnyData -> {
                InboxDisconnectedState(onRetry)
            }

            state.isLoading && !hasAnyData -> {
                SkeletonListState()
            }

            state.errorMessage != null && !hasAnyData -> {
                ErrorState(
                    message = state.errorMessage,
                    onRetry = onRetry,
                )
            }

            !hasAnyVisible -> {
                EmptyState(
                    icon = Icons.Filled.Inbox,
                    title = stringResource(R.string.inbox_empty_title),
                    subtitle = stringResource(R.string.inbox_empty_desc),
                )
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().testTag("unified_inbox_list"),
                    contentPadding = listContentPadding,
                    verticalArrangement = listItemSpacing,
                ) {
                    if (visibleAction.isNotEmpty()) {
                        item(key = "section_action") {
                            CountSectionHeader(stringResource(R.string.inbox_section_needs_action), visibleAction.size)
                        }
                        items(visibleAction, key = { "action_${it.sessionId}" }) { item ->
                            AttentionSessionCard(
                                item = item,
                                canDismiss = false,
                                onOpen = { onOpenSession(item.sessionId) },
                                onDismiss = {},
                            )
                        }
                    }

                    if (visibleFinished.isNotEmpty()) {
                        item(key = "section_finished") {
                            CountSectionHeader(stringResource(R.string.inbox_section_finished), visibleFinished.size)
                        }
                        items(visibleFinished, key = { "finished_${it.sessionId}" }) { item ->
                            AttentionSessionCard(
                                item = item,
                                canDismiss = true,
                                onOpen = { onOpenSession(item.sessionId) },
                                onDismiss = { onDismissAttention(item.sessionId) },
                            )
                        }
                    }

                    if (visibleCron.isNotEmpty()) {
                        item(key = "section_cron") {
                            CountSectionHeader(stringResource(R.string.inbox_section_cron), visibleCron.size)
                        }
                        items(visibleCron, key = { "cron_${it.sessionId}" }) { item ->
                            CronInboxItemCard(
                                item = item,
                                isTogglingRead = item.sessionId in state.pendingReadIds,
                                nowEpochSeconds = nowEpochSeconds,
                                onOpen = { onOpenCronItem(item) },
                                onToggleRead = { onToggleCronRead(item) },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Nothing loaded and no gateway connection: say so instead of showing a raw transport error. */
@Composable
internal fun InboxDisconnectedState(onRetry: () -> Unit) {
    EmptyState(
        icon = Icons.Filled.CloudOff,
        title = stringResource(R.string.inbox_disconnected_title),
        subtitle = stringResource(R.string.cron_inbox_disconnected),
        actionLabel = stringResource(R.string.action_retry),
        onAction = onRetry,
        modifier = Modifier.testTag("inbox_disconnected"),
    )
}

@Composable
internal fun InboxFilterRow(
    activeFilter: InboxFilter,
    cronSupported: Boolean,
    onSelectFilter: (InboxFilter) -> Unit,
    actionCount: Int = 0,
    cronCount: Int = 0,
    finishedCount: Int = 0,
) {
    val spacing = LocalSpacing.current
    val filters =
        listOfNotNull(
            Triple(InboxFilter.ALL, R.string.inbox_filter_all, 0),
            Triple(InboxFilter.ACTION, R.string.inbox_filter_action, actionCount),
            Triple(InboxFilter.CRON, R.string.inbox_filter_cron, cronCount).takeIf { cronSupported },
            Triple(InboxFilter.FINISHED, R.string.inbox_filter_finished, finishedCount),
        )
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = spacing.md, vertical = spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        filters.forEach { (filter, label, count) ->
            CountFilterChip(
                label = stringResource(label),
                selected = activeFilter == filter,
                onClick = { onSelectFilter(filter) },
                count = count,
                modifier = Modifier.testTag("inbox_filter_${filter.name.lowercase()}"),
            )
        }
    }
}

/** Card fill of the inbox: raised for anything that still wants attention. */
@Composable
internal fun inboxCardColor(raised: Boolean): Color =
    with(MaterialTheme.colorScheme) { if (raised) surfaceContainerHigh else surfaceContainer }

/** Titles stay onSurface: the bot shell maps the plain card fill to a muted content colour. */
@Composable
internal fun inboxCardColors(raised: Boolean): CardColors =
    CardDefaults.cardColors(
        containerColor = inboxCardColor(raised),
        contentColor = MaterialTheme.colorScheme.onSurface,
    )

/** Small print on an inbox card, readable on the raised fill too. */
@Composable
internal fun inboxMetaColor(raised: Boolean): Color =
    with(MaterialTheme.colorScheme) { onSurfaceVariant.readableOn(inboxCardColor(raised), onSurface) }

@Composable
private fun AttentionSessionCard(
    item: AttentionSessionItem,
    canDismiss: Boolean,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
) {
    val spacing = LocalSpacing.current
    val waiting = item.status.isWaiting
    val accent = LocalHermesStatusColors.current.warning
    Card(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth().testTag("inbox_attention_${item.sessionId}"),
        colors = inboxCardColors(raised = waiting),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .then(if (waiting) Modifier.startAccent(accent) else Modifier)
                    .padding(start = spacing.lg, end = if (canDismiss) 4.dp else spacing.lg)
                    .padding(vertical = if (canDismiss) spacing.sm else spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (waiting) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                FlowRow(
                    itemVerticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    SessionStatusPill(item.status)
                    item.source?.takeIf { it.isNotBlank() }?.let { source ->
                        Text(
                            text = source,
                            style = MaterialTheme.typography.bodySmall,
                            color = inboxMetaColor(waiting),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (canDismiss) {
                HermesIconButton(
                    imageVector = Icons.Filled.Close,
                    label = stringResource(R.string.inbox_action_dismiss),
                    onClick = onDismiss,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(48.dp).testTag("inbox_dismiss_${item.sessionId}"),
                )
            }
        }
    }
}

@Composable
internal fun CronInboxItemCard(
    item: InboxItem,
    isTogglingRead: Boolean,
    nowEpochSeconds: Long,
    onOpen: () -> Unit,
    onToggleRead: () -> Unit,
) {
    val spacing = LocalSpacing.current
    val unreadCd = stringResource(R.string.cron_inbox_unread_cd)
    val metaColor = inboxMetaColor(item.unread)
    // Next to the title there is no room for the time once the text is large.
    val largeText = isLargeText()
    val time = @Composable {
        Text(
            text = formatInboxRelativeTime(item.deliveredAt, nowEpochSeconds),
            style = MaterialTheme.typography.bodySmall,
            color = metaColor,
            maxLines = 1,
        )
    }
    Card(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth().testTag("cron_inbox_item_${item.sessionId}"),
        colors = inboxCardColors(raised = item.unread),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                if (item.unread) {
                    Box(
                        modifier =
                            Modifier
                                .size(8.dp)
                                .background(color = MaterialTheme.colorScheme.primary, shape = CircleShape)
                                .semantics { contentDescription = unreadCd },
                    )
                }
                Text(
                    text = item.jobName.ifBlank { item.jobId },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (item.unread) FontWeight.Bold else FontWeight.Medium,
                    maxLines = if (largeText) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (!largeText) time()
            }
            if (largeText) time()

            // A run in progress may already have text; without any, the progress bar says enough.
            val preview = item.preview.trim()
            if (preview.isNotEmpty() || !item.running) {
                Text(
                    text = preview.ifEmpty { stringResource(R.string.cron_inbox_no_preview) },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (item.unread) MaterialTheme.colorScheme.onSurface else metaColor,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (item.running) {
                RunningBar()
                FlowRow(
                    itemVerticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    StatusIconPill(stringResource(R.string.cron_status_running), StatusBadgeType.INFO)
                    Text(
                        text = stringResource(R.string.inbox_running_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = metaColor,
                    )
                }
            } else {
                CronReadButton(
                    item = item,
                    enabled = !isTogglingRead,
                    onClick = onToggleRead,
                    modifier = Modifier.align(Alignment.End),
                )
            }
        }
    }
}

/** Short visible label, full action ("Mark read") for TalkBack. */
@Composable
private fun CronReadButton(
    item: InboxItem,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val action =
        stringResource(
            if (item.unread) R.string.cron_inbox_action_mark_read else R.string.cron_inbox_action_mark_unread,
        )
    val primary = MaterialTheme.colorScheme.primary
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier =
            modifier
                .testTag("cron_inbox_toggle_${item.sessionId}")
                .semantics { contentDescription = action },
        colors =
            ButtonDefaults.outlinedButtonColors(
                contentColor = primary.readableOn(inboxCardColor(item.unread), MaterialTheme.colorScheme.onSurface),
            ),
        contentPadding = PaddingValues(horizontal = 14.dp),
    ) {
        Icon(
            imageVector = if (item.unread) Icons.Filled.MarkEmailRead else Icons.Filled.MarkEmailUnread,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = stringResource(if (item.unread) R.string.inbox_read_short else R.string.cron_inbox_unread_cd),
            modifier = Modifier.padding(start = 6.dp).clearAndSetSemantics {},
        )
    }
}

@Composable
internal fun formatInboxRelativeTime(
    deliveredAtEpochSeconds: Double,
    nowEpochSeconds: Long = System.currentTimeMillis() / 1000L,
): String {
    if (deliveredAtEpochSeconds <= 0.0) return ""
    val delta = (nowEpochSeconds - deliveredAtEpochSeconds.toLong()).coerceAtLeast(0L)
    return when {
        delta < 60L -> stringResource(R.string.cron_inbox_just_now)
        delta < 3600L -> stringResource(R.string.cron_inbox_minutes_ago, (delta / 60L).toInt())
        delta < 86400L -> stringResource(R.string.cron_inbox_hours_ago, (delta / 3600L).toInt())
        else -> stringResource(R.string.cron_inbox_days_ago, (delta / 86400L).toInt())
    }
}

private val previewNow = 1_760_000_000L

private val previewInboxState =
    InboxUiState(
        activeTab = TriageTab.INBOX,
        cronInboxSupported = true,
        cronUnreadCount = 1,
        attentionItems =
            listOf(
                AttentionSessionItem(
                    sessionId = "sess-deploy",
                    title = "Deploy staging gateway",
                    status = SessionLiveStatus.WAITING_APPROVAL,
                    source = "chat",
                    lastActive = previewNow - 45.0,
                ),
                AttentionSessionItem(
                    sessionId = "sess-plan",
                    title = "Refactor auth middleware",
                    status = SessionLiveStatus.WAITING_CLARIFY,
                    source = "chat",
                    lastActive = previewNow - 240.0,
                ),
                AttentionSessionItem(
                    sessionId = "sess-tests",
                    title = "Nightly test sweep",
                    status = SessionLiveStatus.DONE,
                    source = "chat",
                    lastActive = previewNow - 900.0,
                ),
            ),
        cronItems =
            listOf(
                InboxItem(
                    sessionId = "cron-morning",
                    jobId = "job-1",
                    jobName = "Morning Brief",
                    deliveredAt = previewNow - 180.0,
                    preview = "3 open PRs, CI green on main, and 2 calendar events today.",
                    unread = true,
                    running = false,
                ),
                InboxItem(
                    sessionId = "cron-backup",
                    jobId = "job-2",
                    jobName = "Nightly Backup",
                    deliveredAt = previewNow - 7200.0,
                    preview = "Snapshot completed cleanly in 14s.",
                    unread = false,
                    running = false,
                ),
            ),
        activeAgents =
            listOf(
                ActiveAgentItem(
                    sessionId = "sess-deploy",
                    title = "Deploy staging gateway",
                    status = SessionLiveStatus.WAITING_APPROVAL,
                    source = "chat",
                    subagents = 2,
                    backgroundProcesses = 1,
                ),
                ActiveAgentItem(
                    sessionId = "sess-index",
                    title = "Codebase audit",
                    status = SessionLiveStatus.WORKING,
                    source = "chat",
                    subagents = 3,
                    backgroundProcesses = 0,
                ),
            ),
        backgroundProcesses =
            listOf(
                AgentProcessEntry(
                    ownerSessionId = "sess-deploy",
                    ownerTitle = "Deploy staging gateway",
                    processId = "proc-1",
                    command = "./gradlew assembleRelease --no-daemon",
                    status = "running",
                    uptimeSeconds = 142L,
                ),
                AgentProcessEntry(
                    ownerSessionId = "sess-index",
                    ownerTitle = "Codebase audit",
                    processId = "proc-2",
                    command = "pytest tests/gateway -q",
                    status = "running",
                    uptimeSeconds = 38L,
                ),
            ),
    )

@Preview(name = "Unified Inbox Light", showBackground = true, widthDp = 390, heightDp = 780)
@Composable
private fun UnifiedInboxLightPreview() {
    HermesControlTheme(themePreference = ThemePreference.LIGHT) {
        Surface {
            InboxScreenScaffold(
                state = previewInboxState,
                onOpenDrawer = {},
                onRefresh = {},
                onSelectTab = {},
                onSelectFilter = {},
                onOpenSession = { _, _ -> },
                onOpenCronItem = {},
                onToggleCronRead = {},
                onDismissAttention = {},
                nowEpochSeconds = previewNow,
            )
        }
    }
}

@Preview(name = "Unified Inbox Dark", showBackground = true, widthDp = 390, heightDp = 780)
@Composable
private fun UnifiedInboxDarkPreview() {
    HermesControlTheme(themePreference = ThemePreference.DARK) {
        Surface {
            InboxScreenScaffold(
                state = previewInboxState,
                onOpenDrawer = {},
                onRefresh = {},
                onSelectTab = {},
                onSelectFilter = {},
                onOpenSession = { _, _ -> },
                onOpenCronItem = {},
                onToggleCronRead = {},
                onDismissAttention = {},
                nowEpochSeconds = previewNow,
            )
        }
    }
}

@Preview(name = "Agents Monitor Dark", showBackground = true, widthDp = 390, heightDp = 780)
@Composable
private fun AgentsMonitorDarkPreview() {
    HermesControlTheme(themePreference = ThemePreference.DARK) {
        Surface {
            InboxScreenScaffold(
                state = previewInboxState.copy(activeTab = TriageTab.AGENTS),
                onOpenDrawer = {},
                onRefresh = {},
                onSelectTab = {},
                onSelectFilter = {},
                onOpenSession = { _, _ -> },
                onOpenCronItem = {},
                onToggleCronRead = {},
                onDismissAttention = {},
                nowEpochSeconds = previewNow,
            )
        }
    }
}

@Preview(name = "Unified Inbox Narrow FontScale", showBackground = true, widthDp = 320, fontScale = 1.5f)
@Composable
private fun UnifiedInboxNarrowPreview() {
    HermesControlTheme(themePreference = ThemePreference.LIGHT) {
        Surface {
            InboxScreenScaffold(
                state = previewInboxState,
                onOpenDrawer = {},
                onRefresh = {},
                onSelectTab = {},
                onSelectFilter = {},
                onOpenSession = { _, _ -> },
                onOpenCronItem = {},
                onToggleCronRead = {},
                onDismissAttention = {},
                nowEpochSeconds = previewNow,
            )
        }
    }
}
