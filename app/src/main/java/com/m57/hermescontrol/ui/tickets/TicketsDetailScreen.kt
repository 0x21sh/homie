package com.m57.hermescontrol.ui.tickets

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Merge
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.model.TicketsPullRequest
import com.m57.hermescontrol.data.model.TicketsThread
import com.m57.hermescontrol.data.model.TicketsTicketDetail
import com.m57.hermescontrol.theme.LocalHermesStatusColors
import com.m57.hermescontrol.ui.common.EmptyState
import com.m57.hermescontrol.ui.common.HermesIconButton
import com.m57.hermescontrol.ui.common.HermesScaffold
import com.m57.hermescontrol.ui.common.LoadingState
import com.m57.hermescontrol.ui.common.NavIcon
import com.m57.hermescontrol.ui.common.TonalCard
import com.m57.hermescontrol.ui.common.TonalDefaults

@Composable
fun TicketsDetailScreen(
    project: String,
    number: Int,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    startRequested: Boolean = false,
    // Keyed: without a key every ticket would share the first one's ViewModel, and its actions.
    viewModel: TicketDetailViewModel =
        viewModel(key = "ticket:${AuthManager.currentDataScope()?.inMemoryKey()}:$project:$number") {
            TicketDetailViewModel(project, number)
        },
    openUrl: ((String) -> Unit)? = null,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val open = openUrl ?: defaultOpenUrlHandler()

    LaunchedEffect(lifecycleOwner, viewModel) {
        runTicketsPolling(lifecycleOwner.lifecycle) { viewModel.refresh() }
    }

    var startHandled by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(viewModel) {
        if (startRequested && !startHandled) {
            startHandled = true
            viewModel.openStartDialog()
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    TicketsNoticeEffect(state.notice, snackbarHostState, viewModel)

    val detail = state.detail
    val ticket = detail?.ticket
    val mergeTarget = ticket?.let(::ticketsMergeTarget)
    val projectCanStart = detail?.repository?.canStart != false
    val editing = state.edit != null
    HermesScaffold(
        modifier = modifier,
        title = {
            Text(
                stringResource(
                    if (editing) R.string.tickets_edit_title else R.string.tickets_detail_title,
                    ticket?.number ?: number,
                ),
            )
        },
        navigationIcon = NavIcon.Back(onBack = if (editing) viewModel::closeEditor else onBack),
        onRefresh = { viewModel.refresh(isPull = true) },
        isRefreshing = state.isRefreshing,
        snackbarHost = { SnackbarHost(snackbarHostState, modifier = Modifier.imePadding()) },
        actions = {
            if (!editing) {
                if (ticket != null) {
                    HermesIconButton(
                        imageVector = Icons.Filled.Edit,
                        label = stringResource(R.string.tickets_edit),
                        onClick = viewModel::openEditor,
                        enabled = state.writing == null,
                        modifier = Modifier.testTag("tickets_edit"),
                    )
                }
                if (mergeTarget != null) {
                    HermesIconButton(
                        imageVector = Icons.Filled.Merge,
                        label =
                            stringResource(
                                if (state.writing == TicketsAction.MERGE) {
                                    R.string.tickets_merge_merging
                                } else {
                                    R.string.tickets_merge
                                },
                            ),
                        onClick = { viewModel.openMergeDialog(mergeTarget) },
                        enabled = state.writing == null,
                        modifier = Modifier.testTag("tickets_merge"),
                    )
                }
                if (ticket?.url?.isNotBlank() == true) {
                    HermesIconButton(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        label = stringResource(R.string.tickets_open_issue),
                        onClick = { open(ticket.url) },
                        modifier = Modifier.testTag("tickets_open_issue"),
                    )
                }
            }
        },
    ) {
        val edit = state.edit
        if (edit != null) {
            TicketsEditContent(
                state = edit,
                agentActive = ticketsThreadActive(ticket?.thread),
                onTitle = viewModel::setEditTitle,
                onBody = viewModel::setEditBody,
                onLabels = viewModel::setEditLabels,
                onSave = viewModel::saveEdit,
                onCancel = viewModel::closeEditor,
            )
        } else {
            when {
                detail == null && state.failure != null -> {
                    TicketsFailureContent(
                        failure = state.failure!!,
                        onRetry = { viewModel.refresh() },
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                detail == null -> {
                    LoadingState(modifier = Modifier.fillMaxSize())
                }

                ticket == null -> {
                    EmptyState(
                        title = stringResource(R.string.tickets_empty_title),
                        subtitle = stringResource(R.string.tickets_detail_missing),
                        modifier = Modifier.testTag("tickets_detail_missing"),
                    )
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().imePadding().testTag("tickets_detail_list"),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val staleAt = state.staleAt
                        if (state.failure is TicketsFailure.DevUnreachable && staleAt != null) {
                            item(key = "stale") {
                                TicketsStaleBanner(staleAt = staleAt)
                            }
                        }
                        item(key = "head") {
                            TicketsHeaderCard(
                                ticket = ticket,
                                t3Available = detail.t3Available,
                                open = open,
                            )
                        }
                        item(key = "actions") {
                            TicketsActionsCard(
                                ticket = ticket,
                                project = project,
                                viewer = detail.viewer,
                                t3Available = detail.t3Available,
                                slots = detail.slots,
                                projectCanStart = projectCanStart,
                                writing = state.writing,
                                onAssign = { viewModel.setAssignee(it) },
                                onStart = viewModel::openStartDialog,
                                permission = detail.repository?.permission,
                            )
                        }
                        item(key = "meta") {
                            TicketsMetaCard(
                                ticket = ticket,
                                t3Available = detail.t3Available,
                                open = open,
                            )
                        }
                        if (ticket.body.isNotBlank()) {
                            item(key = "body") {
                                TonalCard(modifier = Modifier.testTag("tickets_detail_body")) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.tickets_detail_body),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        SelectionContainer {
                                            Text(
                                                text = ticket.body,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        if (detail.messages.isNotEmpty()) {
                            item(key = "messages") {
                                TonalCard(modifier = Modifier.testTag("tickets_detail_messages")) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.tickets_detail_messages),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        detail.messages.forEach { message ->
                                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text(
                                                    text = messageRoleLabel(message.role),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                                SelectionContainer {
                                                    Text(
                                                        text = message.text,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (ticket.thread != null) {
                            item(key = "reply") {
                                TicketsReplyCard(
                                    isQuestion = TicketsReason.fromWire(ticket.reason) == TicketsReason.QUESTION,
                                    project = project,
                                    t3Available = detail.t3Available,
                                    projectCanStart = projectCanStart,
                                    draft = state.draft,
                                    writing = state.writing,
                                    onDraftChange = viewModel::setDraft,
                                    onSend = viewModel::sendMessage,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    state.startDialog?.let { dialog ->
        TicketsStartDialogContent(
            dialog = dialog,
            number = number,
            project = project,
            onSelectModel = viewModel::selectModel,
            onForeignConfirmChange = viewModel::setForeignConfirmed,
            onConfirm = viewModel::confirmStart,
            onDismiss = viewModel::dismissStartDialog,
        )
    }
    state.mergeDialog?.let { prNumber ->
        TicketsMergeDialogContent(
            prNumber = prNumber,
            onConfirm = viewModel::confirmMerge,
            onDismiss = viewModel::dismissMergeDialog,
        )
    }
    state.problem?.let { problem ->
        TicketsProblemDialog(problem = problem, onDismiss = viewModel::dismissProblem)
    }
}

@Composable
private fun TicketsHeaderCard(
    ticket: TicketsTicketDetail,
    t3Available: Boolean,
    open: (String) -> Unit,
) {
    val phase = TicketsPhase.fromWire(ticket.phase)
    val reason = TicketsReason.fromWire(ticket.reason)
    val statusText =
        listOfNotNull(
            phaseLabel(phase),
            reasonLabel(reason),
        ).joinToString(" · ")
    TonalCard(modifier = Modifier.testTag("tickets_detail_header")) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "#${ticket.number}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = ticket.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("tickets_detail_status"),
            )
            if (ticket.url.isNotBlank()) {
                Row(
                    modifier =
                        Modifier
                            .clip(TonalDefaults.ChipShape)
                            .clickable(role = Role.Button) { open(ticket.url) }
                            .padding(vertical = 4.dp)
                            .testTag("tickets_detail_issue_link"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.tickets_open_issue),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            TicketsProgress(phase = phase, reason = reason)
            if (!t3Available) {
                Text(
                    text = stringResource(R.string.tickets_detail_agent_unavailable),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("tickets_detail_t3_off"),
                )
            }
        }
    }
}

@Composable
private fun TicketsProgress(
    phase: TicketsPhase,
    reason: TicketsReason,
) {
    val statusColors = LocalHermesStatusColors.current
    val current = ticketProgressStep(phase, reason)
    val labels =
        listOf(
            stringResource(R.string.tickets_progress_open),
            stringResource(R.string.tickets_progress_working),
            stringResource(R.string.tickets_progress_pr),
            stringResource(R.string.tickets_progress_done),
        )
    Row(
        modifier = Modifier.fillMaxWidth().testTag("tickets_detail_progress"),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        labels.forEachIndexed { index, label ->
            val active = current != null && index <= current
            val isCurrent = current != null && index == current
            val tint =
                when {
                    isCurrent -> MaterialTheme.colorScheme.primary
                    active -> statusColors.success
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector =
                        when {
                            active && !isCurrent -> Icons.Filled.CheckCircle
                            isCurrent -> Icons.Filled.RadioButtonChecked
                            else -> Icons.Filled.RadioButtonUnchecked
                        },
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = tint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun TicketsMetaCard(
    ticket: TicketsTicketDetail,
    t3Available: Boolean,
    open: (String) -> Unit,
) {
    TonalCard(modifier = Modifier.testTag("tickets_detail_meta")) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TicketsMetaRow(
                label = stringResource(R.string.tickets_detail_assignees),
                value = ticket.assignees.joinToString(", ").ifBlank { stringResource(R.string.tickets_detail_none) },
                modifier = Modifier.testTag("tickets_detail_assignees"),
            )
            TicketsMetaRow(
                label = stringResource(R.string.tickets_detail_author),
                value = ticket.author.ifBlank { stringResource(R.string.tickets_detail_none) },
            )
            TicketsMetaRow(
                label = stringResource(R.string.tickets_detail_agent),
                value = agentSummary(ticket.thread, t3Available),
                modifier = Modifier.testTag("tickets_detail_agent"),
            )
            ticket.thread?.link?.takeIf { it.isNotBlank() }?.let { link ->
                Row(
                    modifier =
                        Modifier
                            .clip(TonalDefaults.ChipShape)
                            .clickable(role = Role.Button) { open(link) }
                            .padding(vertical = 4.dp)
                            .testTag("tickets_open_thread"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.tickets_open_in_t3),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            TicketsMetaRow(
                label = stringResource(R.string.tickets_detail_labels),
                value = ticket.labels.joinToString(", ").ifBlank { stringResource(R.string.tickets_detail_none) },
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.tickets_detail_pull_requests),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (ticket.pullRequests.isEmpty()) {
                    Text(
                        text = stringResource(R.string.tickets_detail_pr_none),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                } else {
                    ticket.pullRequests.forEach { pr ->
                        TicketsPullRequestRow(pr = pr, open = open)
                    }
                }
            }
        }
    }
}

@Composable
private fun agentSummary(
    thread: TicketsThread?,
    t3Available: Boolean,
): String {
    if (!t3Available) return stringResource(R.string.tickets_detail_agent_unavailable)
    if (thread == null) return stringResource(R.string.tickets_detail_agent_none)
    return listOfNotNull(
        thread.model?.takeIf { it.isNotBlank() },
        threadStatusText(thread.status),
    ).joinToString(" · ")
}

@Composable
private fun TicketsMetaRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(104.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun TicketsPullRequestRow(
    pr: TicketsPullRequest,
    open: (String) -> Unit,
) {
    val ci = ciLabel(TicketsCiStatus.fromWire(pr.ci))
    val parts =
        listOfNotNull(
            "#${pr.number}",
            ci,
            if (pr.draft) stringResource(R.string.tickets_detail_pr_draft) else null,
        ).joinToString(" · ")
    val rowModifier =
        Modifier
            .fillMaxWidth()
            .clip(TonalDefaults.ChipShape)
            .then(
                if (pr.url.isNotBlank()) {
                    Modifier.clickable(role = Role.Button) { open(pr.url) }
                } else {
                    Modifier
                },
            ).padding(vertical = 6.dp)
            .testTag("tickets_open_pr_${pr.number}")
    Row(
        modifier = rowModifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = parts,
            style = MaterialTheme.typography.bodyMedium,
            color =
                if (pr.url.isNotBlank()) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            modifier = Modifier.weight(1f),
        )
        if (pr.url.isNotBlank()) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun messageRoleLabel(role: String): String =
    when (role.trim().lowercase()) {
        "assistant", "agent" -> stringResource(R.string.tickets_message_role_assistant)
        "user", "human" -> stringResource(R.string.tickets_message_role_user)
        else -> role.trim().ifBlank { stringResource(R.string.tickets_detail_none) }
    }
