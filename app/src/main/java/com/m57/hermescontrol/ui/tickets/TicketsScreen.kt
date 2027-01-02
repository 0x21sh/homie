package com.m57.hermescontrol.ui.tickets

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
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
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.R
import com.m57.hermescontrol.TicketsCreateKey
import com.m57.hermescontrol.TicketsDetailKey
import com.m57.hermescontrol.applock.ModalBottomSheet
import com.m57.hermescontrol.data.model.TicketsOverviewResponse
import com.m57.hermescontrol.data.model.TicketsProject
import com.m57.hermescontrol.data.model.TicketsTicket
import com.m57.hermescontrol.data.model.isMyTicket
import com.m57.hermescontrol.theme.LocalHermesStatusColors
import com.m57.hermescontrol.ui.common.EmptyState
import com.m57.hermescontrol.ui.common.ExpressiveFilledTonalButton
import com.m57.hermescontrol.ui.common.HermesIconButton
import com.m57.hermescontrol.ui.common.HermesScaffold
import com.m57.hermescontrol.ui.common.LoadingState
import com.m57.hermescontrol.ui.common.NavIcon
import com.m57.hermescontrol.ui.common.SheetHeader
import com.m57.hermescontrol.ui.common.SheetRow
import com.m57.hermescontrol.ui.common.TonalCard
import com.m57.hermescontrol.ui.common.TonalDefaults
import com.m57.hermescontrol.ui.common.TonalFilterChip
import com.m57.hermescontrol.ui.common.rememberHapticClick

@Composable
fun TicketsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TicketsViewModel = viewModel { TicketsViewModel() },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    var showSlotsDialog by rememberSaveable { mutableStateOf(false) }
    var showProjectSheet by rememberSaveable { mutableStateOf(false) }
    var showChecklist by rememberSaveable { mutableStateOf(false) }
    var doneExpanded by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(lifecycleOwner, viewModel) {
        runTicketsPolling(lifecycleOwner.lifecycle) { viewModel.refresh() }
    }

    HermesScaffold(
        modifier = modifier,
        title = { Text(stringResource(R.string.screen_tickets)) },
        navigationIcon = NavIcon.Back(onBack = onBack),
        onRefresh = { viewModel.refresh(isPull = true) },
        isRefreshing = state.isRefreshing,
        actions = {
            val project = state.selectedProject
            HermesIconButton(
                imageVector = Icons.Filled.Checklist,
                label = stringResource(R.string.tickets_checklist_title),
                onClick = {
                    showChecklist = true
                    viewModel.loadChecklist()
                },
                modifier = Modifier.testTag("tickets_checklist_button"),
            )
            HermesIconButton(
                imageVector = Icons.Filled.Add,
                label = stringResource(R.string.tickets_new_ticket),
                onClick = {
                    project?.let { NavigationController.navigateTo(TicketsCreateKey(it.key, it.repo)) }
                },
                enabled = project != null && project.canStart,
                modifier = Modifier.testTag("tickets_new_ticket"),
            )
        },
    ) {
        val overview = state.overview
        val selected = state.selectedProject
        when {
            selected == null && state.projectsLoaded && state.failure == null -> {
                TicketsNoProjectContent(
                    projects = state.projects,
                    onRetry = { viewModel.refresh(isPull = true) },
                    modifier = Modifier.fillMaxSize(),
                )
            }

            selected == null && state.failure != null -> {
                TicketsFailureContent(
                    failure = state.failure!!,
                    onRetry = { viewModel.refresh() },
                    modifier = Modifier.fillMaxSize(),
                )
            }

            selected == null -> {
                LoadingState(modifier = Modifier.fillMaxSize())
            }

            else -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    TicketsProjectHeader(
                        project = selected,
                        canPick = state.projects.count { it.usable && it.key.isNotBlank() } > 1,
                        setup = state.setup,
                        onPick = { showProjectSheet = true },
                        onOpenChecklist = {
                            showChecklist = true
                            viewModel.loadChecklist()
                        },
                    )
                    when {
                        overview == null && state.failure != null -> {
                            TicketsFailureContent(
                                failure = state.failure!!,
                                onRetry = { viewModel.refresh() },
                                modifier = Modifier.fillMaxSize().weight(1f),
                            )
                        }

                        overview == null -> {
                            LoadingState(modifier = Modifier.fillMaxSize().weight(1f))
                        }

                        else -> {
                            TicketsOverviewList(
                                overview = overview,
                                state = state,
                                selected = selected,
                                viewModel = viewModel,
                                onShowSlotsDialog = { showSlotsDialog = it },
                                doneExpanded = doneExpanded,
                                onDoneExpanded = { doneExpanded = it },
                                modifier = Modifier.fillMaxSize().weight(1f),
                            )
                        }
                    }
                }
                if (showProjectSheet) {
                    TicketsProjectPickerSheet(
                        projects = state.projects,
                        selected = selected,
                        onSelect = viewModel::selectProject,
                        onDismiss = { showProjectSheet = false },
                    )
                }
                if (showSlotsDialog && overview != null) {
                    val slotsState = remember(overview.t3Available, overview.slots) { ticketsSlotsState(overview) }
                    TicketsSlotsDialog(
                        state = slotsState,
                        slots = overview.slots,
                        t3Available = overview.t3Available,
                        onDismiss = { showSlotsDialog = false },
                    )
                }
            }
        }
        if (showChecklist) {
            TicketsChecklistSheet(
                setup = state.setup,
                check = state.check,
                loading = state.checkLoading,
                failure = state.checkFailure,
                onRetry = viewModel::loadChecklist,
                onDismiss = { showChecklist = false },
            )
        }
    }
}

@Composable
private fun TicketsOverviewList(
    overview: TicketsOverviewResponse,
    state: TicketsUiState,
    selected: TicketsProject,
    viewModel: TicketsViewModel,
    onShowSlotsDialog: (Boolean) -> Unit,
    doneExpanded: Boolean,
    onDoneExpanded: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val groups =
        remember(overview.tickets, state.filter, overview.viewer) {
            groupTickets(overview.tickets, state.filter, overview.viewer)
        }
    val slotsState = remember(overview.t3Available, overview.slots) { ticketsSlotsState(overview) }
    val projectKey = selected.key.ifBlank { overview.project }
    LazyColumn(
        modifier = modifier.testTag("tickets_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val staleAt = state.staleAt
        if (state.failure is TicketsFailure.DevUnreachable && staleAt != null) {
            item(key = "stale") {
                TicketsStaleBanner(staleAt = staleAt)
            }
        }
        item(key = "slots") {
            TicketsSlotsCard(
                state = slotsState,
                t3Available = overview.t3Available,
                onClick = { onShowSlotsDialog(true) },
            )
        }
        if (slotsState is TicketsSlotsState.Known && slotsState.used >= slotsState.max) {
            item(key = "slots_full") {
                Text(
                    text = stringResource(R.string.tickets_start_block_slots_full),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("tickets_slots_full"),
                )
            }
        }
        item(key = "filters") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TonalFilterChip(
                    label = stringResource(R.string.tickets_filter_all),
                    selected = state.filter == TicketsFilter.ALL,
                    onClick = { viewModel.setFilter(TicketsFilter.ALL) },
                    modifier = Modifier.testTag("tickets_filter_all"),
                )
                TonalFilterChip(
                    label = stringResource(R.string.tickets_filter_mine),
                    selected = state.filter == TicketsFilter.MINE,
                    onClick = { viewModel.setFilter(TicketsFilter.MINE) },
                    modifier = Modifier.testTag("tickets_filter_mine"),
                )
            }
        }
        if (groups.isEmpty()) {
            item(key = "empty") {
                Box(modifier = Modifier.fillMaxWidth().height(260.dp)) {
                    EmptyState(
                        title =
                            if (state.filter == TicketsFilter.MINE) {
                                stringResource(R.string.tickets_empty_mine_title)
                            } else {
                                stringResource(R.string.tickets_empty_title)
                            },
                        subtitle =
                            if (state.filter == TicketsFilter.MINE) {
                                stringResource(R.string.tickets_empty_mine_subtitle)
                            } else {
                                stringResource(R.string.tickets_empty_subtitle)
                            },
                        modifier = Modifier.testTag("tickets_empty"),
                    )
                }
            }
        } else {
            groups.forEach { group ->
                val collapsed = group.phase == TicketsPhase.DONE && !doneExpanded
                item(key = "header_${group.phase.wire}") {
                    TicketsGroupHeader(
                        phase = group.phase,
                        count = group.totalCount,
                        expandable = group.phase == TicketsPhase.DONE,
                        expanded = doneExpanded,
                        onToggle = { onDoneExpanded(!doneExpanded) },
                    )
                }
                if (!collapsed) {
                    items(group.tickets, key = { "ticket_${it.number}" }) { ticket ->
                        TicketsTicketRow(
                            ticket = ticket,
                            project = projectKey,
                            viewer = overview.viewer,
                            startBlock =
                                ticketsStartBlock(
                                    ticket.phase,
                                    ticket.thread != null,
                                    overview.t3Available,
                                    overview.slots,
                                    permission = overview.repository?.permission,
                                    projectCanStart = selected.canStart,
                                ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TicketsProjectHeader(
    project: TicketsProject,
    canPick: Boolean,
    setup: TicketsSetupState,
    onPick: () -> Unit,
    onOpenChecklist: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        TicketsSetupBanner(
            setup = setup,
            onClick = onOpenChecklist,
            modifier = Modifier.padding(bottom = 4.dp),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (canPick) {
                Row(
                    modifier =
                        Modifier
                            .clip(TonalDefaults.ChipShape)
                            .clickable(role = Role.Button, onClick = onPick)
                            .padding(vertical = 4.dp)
                            .testTag("tickets_project_picker"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = project.name.ifBlank { project.key },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Icon(
                        imageVector = Icons.Filled.ArrowDropDown,
                        contentDescription = stringResource(R.string.tickets_project_picker_title),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Text(
                    text = project.name.ifBlank { project.key },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.testTag("tickets_project_name"),
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            if (!project.canStart) {
                Text(
                    text = stringResource(R.string.tickets_view_only),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = LocalHermesStatusColors.current.warning,
                    modifier = Modifier.testTag("tickets_view_only"),
                )
            }
        }
        if (!project.canStart) {
            project.reasonText?.takeIf { it.isNotBlank() }?.let { reason ->
                Text(
                    text = reason,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (project.reason == "not_allowed") {
                Text(
                    text = stringResource(R.string.tickets_allow_command, "homie-tickets allow ${project.key}"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("tickets_allow_command"),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TicketsProjectPickerSheet(
    projects: List<TicketsProject>,
    selected: TicketsProject,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState =
        rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        )
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 16.dp),
        ) {
            SheetHeader(title = stringResource(R.string.tickets_project_picker_title), onClose = onDismiss)
            val usable = projects.filter { it.usable && it.key.isNotBlank() }
            usable.forEach { project ->
                val supporting =
                    when {
                        !project.canStart && project.reason == "not_allowed" -> {
                            stringResource(R.string.tickets_view_only) + " · " +
                                stringResource(
                                    R.string.tickets_allow_command,
                                    "homie-tickets allow ${project.key}",
                                )
                        }

                        !project.canStart -> {
                            project.reasonText ?: stringResource(R.string.tickets_view_only)
                        }

                        else -> {
                            project.repo.takeIf { it.isNotBlank() }
                        }
                    }
                SheetRow(
                    label = project.name.ifBlank { project.key },
                    supporting = supporting,
                    selected = project.key == selected.key,
                    onClick = {
                        onSelect(project.key)
                        onDismiss()
                    },
                    modifier = Modifier.testTag("tickets_project_${project.key}"),
                )
            }
            val unusable = projects.filter { !it.usable }
            if (unusable.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.tickets_project_unusable_header),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
                unusable.forEach { project ->
                    SheetRow(
                        label = project.name.ifBlank { project.key },
                        supporting = project.reasonText?.takeIf { it.isNotBlank() },
                        enabled = false,
                        onClick = {},
                        modifier = Modifier.testTag("tickets_project_unusable_${project.key}"),
                    )
                }
            }
        }
    }
}

@Composable
private fun TicketsNoProjectContent(
    projects: List<TicketsProject>,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            EmptyState(
                title = stringResource(R.string.tickets_no_project_title),
                subtitle = stringResource(R.string.tickets_no_project_subtitle),
                actionLabel = stringResource(R.string.action_retry),
                onAction = onRetry,
                modifier = Modifier.testTag("tickets_no_project"),
            )
        }
        projects.filter { !it.usable }.forEach { project ->
            Text(
                text =
                    listOfNotNull(
                        project.name.ifBlank { project.key },
                        project.reasonText?.takeIf { it.isNotBlank() },
                    ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun TicketsGroupHeader(
    phase: TicketsPhase,
    count: Int,
    expandable: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    val haptic = rememberHapticClick()
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(TonalDefaults.CardShape)
                .then(
                    if (expandable) {
                        Modifier.clickable(role = Role.Button) {
                            haptic()
                            onToggle()
                        }
                    } else {
                        Modifier
                    },
                ).padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = phaseLabel(phase),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (expandable) {
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription =
                    stringResource(
                        if (expanded) R.string.tickets_done_collapse else R.string.tickets_done_expand,
                    ),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun TicketsTicketRow(
    ticket: TicketsTicket,
    project: String,
    viewer: String?,
    startBlock: TicketsStartBlock?,
) {
    val phase = TicketsPhase.fromWire(ticket.phase)
    val reason = TicketsReason.fromWire(ticket.reason)
    val subtitle =
        ticketRowSubtitle(
            phase = phase,
            reason = reason,
            model = ticket.thread?.model,
            pullRequests = ticket.pullRequests,
            labels = ticket.labels,
        )
    val mine = isMyTicket(ticket.assignees, viewer)
    TonalCard(
        onClick = { NavigationController.navigateTo(TicketsDetailKey(project, ticket.number)) },
        modifier = Modifier.testTag("tickets_ticket_${ticket.number}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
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
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (mine) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (phase == TicketsPhase.OPEN && ticket.thread == null) {
                    ExpressiveFilledTonalButton(
                        onClick = {
                            NavigationController.navigateTo(
                                TicketsDetailKey(project, ticket.number, startRequested = true),
                            )
                        },
                        enabled = startBlock == null,
                        modifier = Modifier.padding(top = 8.dp).testTag("tickets_start_${ticket.number}"),
                    ) {
                        Text(stringResource(R.string.tickets_action_start))
                    }
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
