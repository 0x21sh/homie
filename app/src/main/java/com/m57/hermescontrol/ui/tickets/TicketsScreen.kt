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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.R
import com.m57.hermescontrol.TicketsCreateKey
import com.m57.hermescontrol.TicketsDetailKey
import com.m57.hermescontrol.data.model.TICKETS_OWNER
import com.m57.hermescontrol.data.model.TICKETS_PROJECT
import com.m57.hermescontrol.data.model.TicketsTicket
import com.m57.hermescontrol.data.model.isMyTicket
import com.m57.hermescontrol.ui.common.EmptyState
import com.m57.hermescontrol.ui.common.ExpressiveFilledTonalButton
import com.m57.hermescontrol.ui.common.HermesIconButton
import com.m57.hermescontrol.ui.common.HermesScaffold
import com.m57.hermescontrol.ui.common.LoadingState
import com.m57.hermescontrol.ui.common.NavIcon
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
            HermesIconButton(
                imageVector = Icons.Filled.Add,
                label = stringResource(R.string.tickets_new_ticket),
                onClick = { NavigationController.navigateTo(TicketsCreateKey) },
                modifier = Modifier.testTag("tickets_new_ticket"),
            )
        },
    ) {
        val overview = state.overview
        when {
            overview == null && state.failure != null -> {
                TicketsFailureContent(
                    failure = state.failure!!,
                    onRetry = { viewModel.refresh() },
                    modifier = Modifier.fillMaxSize(),
                )
            }

            overview == null -> {
                LoadingState(modifier = Modifier.fillMaxSize())
            }

            else -> {
                val groups = remember(overview.tickets, state.filter) { groupTickets(overview.tickets, state.filter) }
                val slotsState = remember(overview.t3Available, overview.slots) { ticketsSlotsState(overview) }
                LazyColumn(
                    modifier = Modifier.fillMaxSize().testTag("tickets_list"),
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
                            onClick = { showSlotsDialog = true },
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
                                            stringResource(
                                                R.string.tickets_empty_mine_subtitle,
                                                TICKETS_OWNER,
                                            )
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
                                    onToggle = { doneExpanded = !doneExpanded },
                                )
                            }
                            if (!collapsed) {
                                items(group.tickets, key = { "ticket_${it.number}" }) { ticket ->
                                    TicketsTicketRow(
                                        ticket = ticket,
                                        project = overview.project.ifBlank { TICKETS_PROJECT },
                                        startBlock =
                                            ticketsStartBlock(
                                                ticket.phase,
                                                ticket.thread != null,
                                                overview.t3Available,
                                                overview.slots,
                                                overview.repository?.permission,
                                            ),
                                    )
                                }
                            }
                        }
                    }
                }
                if (showSlotsDialog) {
                    TicketsSlotsDialog(
                        state = slotsState,
                        slots = overview.slots,
                        t3Available = overview.t3Available,
                        onDismiss = { showSlotsDialog = false },
                    )
                }
            }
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
    val mine = isMyTicket(ticket.assignees)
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
