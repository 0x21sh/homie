package com.m57.hermescontrol.ui.inbox

import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.MarkEmailUnread
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.AgentDisplayName
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.ws.ConnectionStatus
import com.m57.hermescontrol.data.ws.HermesWsClient
import com.m57.hermescontrol.data.ws.HomeCronInboxStore
import com.m57.hermescontrol.data.ws.InboxAttentionItem
import com.m57.hermescontrol.data.ws.contract.InboxItem
import com.m57.hermescontrol.theme.LocalSpacing
import com.m57.hermescontrol.ui.bots.connectionOwner
import com.m57.hermescontrol.ui.common.ActionSheet
import com.m57.hermescontrol.ui.common.EmptyState
import com.m57.hermescontrol.ui.common.ErrorState
import com.m57.hermescontrol.ui.common.HermesScaffold
import com.m57.hermescontrol.ui.common.NavIcon
import com.m57.hermescontrol.ui.common.SheetHeader
import com.m57.hermescontrol.ui.common.SheetRow
import com.m57.hermescontrol.ui.common.SkeletonListState
import com.m57.hermescontrol.ui.common.ToastEffect
import com.m57.hermescontrol.ui.common.TonalCard
import com.m57.hermescontrol.ui.common.TonalDivider
import com.m57.hermescontrol.ui.common.TonalFilterChip
import com.m57.hermescontrol.ui.common.TonalSectionLabel
import com.m57.hermescontrol.ui.common.UnreadTimestamp
import com.m57.hermescontrol.ui.common.rememberHapticClick
import com.m57.hermescontrol.ui.cron.CronJobsViewModel
import com.m57.hermescontrol.ui.cron.deleteInboxItemWithUndo
import com.m57.hermescontrol.ui.cron.openInboxAttention
import com.m57.hermescontrol.ui.cron.rememberInboxAttention
import com.m57.hermescontrol.ui.home.formatBotTime
import kotlinx.coroutines.launch

internal enum class InboxMessageFilter { ALL, UNREAD, RUNNING }

/** Filter chips of the inbox messages page; every branch reads a real field of [InboxItem]. */
internal fun filterInboxMessages(
    items: List<InboxItem>,
    filter: InboxMessageFilter,
): List<InboxItem> =
    when (filter) {
        InboxMessageFilter.ALL -> items
        InboxMessageFilter.UNREAD -> items.filter { it.unread }
        InboxMessageFilter.RUNNING -> items.filter { it.running }
    }

/** Fork (homie): every inbox message of the active profile, laid out like the chat list of a bot. */
@Composable
fun InboxMessagesContent(viewModel: CronJobsViewModel = viewModel()) {
    if (com.m57.hermescontrol.theme.LocalAppDesign.current == com.m57.hermescontrol.theme.AppDesign.CLASSIC) {
        ClassicInboxMessagesContent(viewModel = viewModel)
        return
    }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val dataScope by AuthManager.dataScopeFlow.collectAsStateWithLifecycle()
    val wsStatus by HermesWsClient.connectionStatus.collectAsStateWithLifecycle()
    val homeInbox by HomeCronInboxStore.state.collectAsStateWithLifecycle()
    val connected = wsStatus == ConnectionStatus.CONNECTED

    LaunchedEffect(dataScope) { viewModel.clearScopeOwnedState() }
    LaunchedEffect(dataScope, wsStatus) {
        if (dataScope != null && connected) viewModel.loadInbox(silent = false)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (state.inboxSupported && connected) viewModel.loadInbox(silent = true)
    }
    ToastEffect(toastMessage = state.toastMessage, onClearToast = viewModel::clearToast)

    var attentionRefresh by remember { mutableIntStateOf(0) }
    val attention = rememberInboxAttention(dataScope, attentionRefresh)
    val waiting = attention?.items.orEmpty().filter { it.profile.name == dataScope?.activeProfileId }
    var openingAttention by remember { mutableStateOf(false) }
    var menuItemId by remember(dataScope) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val haptic = rememberHapticClick()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val openError = stringResource(R.string.bots_open_profile_failed)
    val deletedMessage = stringResource(R.string.cron_inbox_deleted)
    val undoLabel = stringResource(R.string.cron_inbox_action_undo)

    val profileTitle =
        dataScope?.let { active ->
            homeInbox
                .profilesFor(active.connectionOwner())
                .firstOrNull { it.name == active.activeProfileId }
                ?.title
                ?: AgentDisplayName.resolve(active.connectionProfileId, active.activeProfileId)
        }
    val items = state.inboxItems.filterNot { it.sessionId in state.pendingInboxDeleteIds }
    var filter by rememberSaveable { mutableStateOf(InboxMessageFilter.ALL) }
    val shown = filterInboxMessages(items, filter)
    val error =
        when {
            state.inboxUnavailable -> stringResource(R.string.cron_inbox_unavailable)
            !connected -> stringResource(R.string.cron_inbox_disconnected)
            else -> state.inboxErrorMessage
        }
    val refresh = {
        attentionRefresh++
        viewModel.loadInbox(silent = false)
    }

    HermesScaffold(
        title = {
            Text(
                text = listOfNotNull(stringResource(R.string.cron_inbox_title), profileTitle).joinToString(" · "),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        navigationIcon = NavIcon.Back { NavigationController.goBack() },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        isRefreshing = state.inboxLoading && items.isNotEmpty(),
        onRefresh = refresh,
    ) {
        when {
            items.isEmpty() && waiting.isEmpty() && error != null -> {
                ErrorState(message = error, onRetry = refresh)
            }

            items.isEmpty() && waiting.isEmpty() && (state.inboxLoading || !state.inboxSupported) -> {
                SkeletonListState()
            }

            items.isEmpty() && waiting.isEmpty() -> {
                EmptyState(
                    icon = Icons.Outlined.Inbox,
                    title = stringResource(R.string.inbox_messages_empty_title),
                    subtitle = stringResource(R.string.inbox_messages_empty_desc),
                )
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().testTag("inbox_messages"),
                    contentPadding = PaddingValues(LocalSpacing.current.lg),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item(key = "filters") {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .testTag("inbox_message_filters"),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val filters =
                                listOf(
                                    InboxMessageFilter.ALL to stringResource(R.string.inbox_filter_all),
                                    InboxMessageFilter.UNREAD to stringResource(R.string.inbox_message_filter_unread),
                                    InboxMessageFilter.RUNNING to stringResource(R.string.inbox_message_filter_running),
                                )
                            filters.forEach { (value, label) ->
                                TonalFilterChip(
                                    label = label,
                                    selected = filter == value,
                                    onClick = { filter = value },
                                    modifier = Modifier.testTag("inbox_filter_${value.name.lowercase()}"),
                                )
                            }
                        }
                    }
                    val showWaiting = waiting.isNotEmpty() && filter != InboxMessageFilter.RUNNING
                    if (showWaiting) {
                        item(key = "waiting") {
                            Column {
                                TonalSectionLabel(stringResource(R.string.cron_inbox_attention_title))
                                TonalCard(borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.34f)) {
                                    waiting.forEachIndexed { index, item ->
                                        if (index > 0) TonalDivider()
                                        WaitingRow(
                                            item,
                                            owner = dataScope.takeIf { connected },
                                            enabled = !openingAttention,
                                        ) {
                                            haptic()
                                            openingAttention = true
                                            scope.launch {
                                                try {
                                                    if (openInboxAttention(item, dataScope?.connectionOwner()) ==
                                                        false
                                                    ) {
                                                        Toast.makeText(context, openError, Toast.LENGTH_SHORT).show()
                                                    }
                                                } finally {
                                                    openingAttention = false
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (shown.isNotEmpty()) {
                        item(key = "messages") {
                            TonalCard(modifier = Modifier.testTag("inbox_message_card")) {
                                shown.forEachIndexed { index, item ->
                                    if (index > 0) TonalDivider()
                                    InboxMessageRow(
                                        item = item,
                                        onClick = {
                                            haptic()
                                            viewModel.openInboxItem(item) { sessionId, readOnly ->
                                                NavigationController.openChatSession(sessionId, readOnly = readOnly)
                                            }
                                        },
                                        onLongClick = {
                                            haptic()
                                            menuItemId = item.sessionId
                                        },
                                    )
                                }
                            }
                        }
                    } else if (!showWaiting) {
                        item(key = "filter-empty") {
                            EmptyState(
                                icon = Icons.Outlined.Inbox,
                                title = stringResource(R.string.inbox_message_filter_empty),
                            )
                        }
                    }
                }
            }
        }
    }

    items.firstOrNull { it.sessionId == menuItemId }?.let { item ->
        InboxMessageMenu(
            item = item,
            readPending = item.sessionId in state.pendingInboxReadIds,
            onDismiss = { menuItemId = null },
            onToggleRead = { viewModel.markInboxItemRead(item.sessionId, read = item.unread) },
            onDelete = {
                scope.launch { snackbarHostState.deleteInboxItemWithUndo(viewModel, item, deletedMessage, undoLabel) }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun InboxMessageRow(
    item: InboxItem,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val unreadLabel = stringResource(R.string.bots_status_unread)
    val preview =
        when {
            item.running -> stringResource(R.string.cron_inbox_running_hint)
            else -> item.preview.ifBlank { stringResource(R.string.cron_inbox_no_preview) }
        }
    val haptic = rememberHapticClick()
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        onClick = {
            haptic()
            onClick()
        },
        onLongClick = onLongClick,
        onLongClickLabel = stringResource(R.string.inbox_message_menu),
        modifier = Modifier.testTag("inbox_message_${item.sessionId}"),
        content = { Text(item.jobName.ifBlank { item.jobId }, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = { Text(preview, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        trailingContent = {
            UnreadTimestamp(
                timestamp = formatBotTime(item.deliveredAt),
                unread = item.unread,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { if (item.unread) stateDescription = unreadLabel },
            )
        },
    )
}

/** A chat of this profile that waits for an approval or an answer. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WaitingRow(
    item: InboxAttentionItem,
    owner: DataScope?,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val renewed = rememberInboxClarifyActivity(item, owner)
    val label =
        when {
            item.approvalId != null -> R.string.cron_inbox_attention_approval
            renewed -> R.string.homie_inbox_clarify_activity
            else -> R.string.cron_inbox_attention_waiting
        }
    val haptic = rememberHapticClick()
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        onClick = {
            haptic()
            onClick()
        },
        enabled = enabled,
        content = { Text(stringResource(label, item.profile.title)) },
        supportingContent =
            item.title?.takeIf { it.isNotBlank() }?.let { title ->
                { Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis) }
            },
        leadingContent = { Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null) },
    )
}

@Composable
private fun InboxMessageMenu(
    item: InboxItem,
    readPending: Boolean,
    onDismiss: () -> Unit,
    onToggleRead: () -> Unit,
    onDelete: () -> Unit,
) {
    ActionSheet(onDismiss = onDismiss, modifier = Modifier.testTag("inbox_message_menu")) {
        SheetHeader(title = item.jobName.ifBlank { item.jobId }, onClose = onDismiss)
        SheetRow(
            label =
                stringResource(
                    if (item.unread) R.string.cron_inbox_action_mark_read else R.string.cron_inbox_action_mark_unread,
                ),
            icon = if (item.unread) Icons.Filled.MarkEmailRead else Icons.Filled.MarkEmailUnread,
            enabled = !readPending,
            onClick = {
                onDismiss()
                onToggleRead()
            },
            modifier = Modifier.testTag("inbox_message_toggle_read"),
        )
        TonalDivider()
        SheetRow(
            label = stringResource(R.string.cron_inbox_action_delete),
            icon = Icons.Filled.Delete,
            // The backend refuses to delete a session that is still running.
            supporting = if (item.running) stringResource(R.string.cron_inbox_delete_running) else null,
            enabled = !item.running,
            destructive = true,
            onClick = {
                onDismiss()
                onDelete()
            },
            modifier = Modifier.testTag("inbox_message_delete"),
        )
    }
}
