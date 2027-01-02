package com.m57.hermescontrol.ui.activity

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.ws.ConnectionStatus
import com.m57.hermescontrol.data.ws.HermesWsClient
import com.m57.hermescontrol.theme.AppDesign
import com.m57.hermescontrol.theme.LocalAppDesign
import com.m57.hermescontrol.theme.LocalSpacing
import com.m57.hermescontrol.ui.bots.BotsViewModel
import com.m57.hermescontrol.ui.bots.connectionOwner
import com.m57.hermescontrol.ui.common.EmptyState
import com.m57.hermescontrol.ui.common.ErrorState
import com.m57.hermescontrol.ui.common.ExpressiveButton
import com.m57.hermescontrol.ui.common.ExpressiveOutlinedButton
import com.m57.hermescontrol.ui.common.HermesScaffold
import com.m57.hermescontrol.ui.common.NavIcon
import com.m57.hermescontrol.ui.common.PillTone
import com.m57.hermescontrol.ui.common.SkeletonListState
import com.m57.hermescontrol.ui.common.StatusPill
import com.m57.hermescontrol.ui.common.ToastEffect
import com.m57.hermescontrol.ui.common.TonalCard
import com.m57.hermescontrol.ui.common.TonalDivider
import com.m57.hermescontrol.ui.common.TonalFilterChip
import com.m57.hermescontrol.ui.common.TonalSectionLabel
import com.m57.hermescontrol.ui.common.rememberHapticClick
import com.m57.hermescontrol.ui.orbit.OrbitChoiceChips
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import com.m57.hermescontrol.ui.common.ExpressiveCircularProgressIndicator as CircularProgressIndicator
import com.m57.hermescontrol.ui.common.ExpressiveTextButton as TextButton

/**
 * Fork (homie): the activity view behind “Apps entdecken” on home. One place for pending approvals,
 * running turns and the runs that finished today, across all bots.
 */
@Composable
fun ActivityScreenContent(
    onBack: () -> Unit,
    botsViewModel: BotsViewModel = viewModel { BotsViewModel() },
) {
    val bots by botsViewModel.uiState.collectAsStateWithLifecycle()
    val dataScope by AuthManager.dataScopeFlow.collectAsStateWithLifecycle()
    val connection by HermesWsClient.connectionStatus.collectAsStateWithLifecycle()
    val profiles =
        remember(bots.profiles, bots.connectionOwner, dataScope) {
            bots.profiles
                .takeIf { bots.connectionOwner == dataScope?.connectionOwner() }
                .orEmpty()
                .map { ActivityProfile(it.name, it.effectiveTitle) }
        }
    var filter by rememberSaveable { mutableStateOf(ActivityFilter.ALL) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var answered by remember(dataScope) { mutableStateOf(emptySet<String>()) }
    var busyKey by remember { mutableStateOf<String?>(null) }
    var busyTaskKey by remember { mutableStateOf<String?>(null) }
    var taskOverrides by remember(dataScope) { mutableStateOf(emptyMap<String, Boolean>()) }
    var opening by remember { mutableStateOf(false) }
    var toast by remember { mutableStateOf<String?>(null) }
    var nowSeconds by remember { mutableStateOf(System.currentTimeMillis() / 1000.0) }
    val scope = rememberCoroutineScope()
    val feed = rememberActivityFeed(dataScope, profiles, refreshKey)
    val approvalFailed = stringResource(R.string.activity_approval_failed)
    val openFailed = stringResource(R.string.activity_open_failed)
    val unreachable = stringResource(R.string.activity_unreachable)
    val pauseFailed = stringResource(R.string.activity_pause_failed)
    val resumeFailed = stringResource(R.string.activity_resume_failed)
    val pausedToast = stringResource(R.string.activity_paused_toast)
    val resumedToast = stringResource(R.string.activity_resumed_toast)

    LaunchedEffect(feed.tasks) {
        val serverStates = feed.tasks.associate { it.key to it.isPaused }
        taskOverrides = taskOverrides.filter { (key, paused) -> serverStates[key] != paused }
    }

    LaunchedEffect(Unit) {
        while (true) {
            nowSeconds = System.currentTimeMillis() / 1000.0
            delay(1_000L)
        }
    }
    ToastEffect(toastMessage = toast, onClearToast = { toast = null })

    fun answer(
        approval: ActivityApproval,
        allow: Boolean,
    ) {
        val owner = dataScope ?: return
        val requestId = approval.requestId ?: return
        if (busyKey != null) return
        busyKey = requestId
        scope.launch {
            val ok = respondActivityApproval(owner, approval, allow)
            busyKey = null
            if (ok) {
                answered = answered + requestId
                refreshKey++
                // The answered turn often completes right after; pick its done row up without waiting.
                delay(1_200L)
                refreshKey++
            } else {
                toast = approvalFailed
                refreshKey++
            }
        }
    }

    fun open(
        profileName: String,
        sessionId: String,
        approvalId: String?,
    ) {
        val owner = dataScope ?: return
        if (opening) return
        opening = true
        scope.launch {
            val ok = openActivityTarget(owner, profileName, sessionId, approvalId)
            opening = false
            if (!ok) toast = openFailed
        }
    }

    fun toggleTask(task: ActivityTask) {
        val owner = dataScope ?: return
        if (busyTaskKey != null) return
        val nextPaused = !task.isPaused
        busyTaskKey = task.key
        scope.launch {
            val ok = setActivityTaskPaused(owner, task, nextPaused)
            busyTaskKey = null
            if (ok) {
                taskOverrides = taskOverrides + (task.key to nextPaused)
                toast =
                    String.format(
                        Locale.getDefault(),
                        if (nextPaused) pausedToast else resumedToast,
                        task.title,
                    )
            } else {
                toast = if (nextPaused) pauseFailed else resumeFailed
            }
            refreshKey++
        }
    }

    HermesScaffold(
        title = { Text(stringResource(R.string.screen_activity)) },
        navigationIcon = NavIcon.Back(onBack = onBack),
        onRefresh = { refreshKey++ },
    ) {
        val profilesLoading = profiles.isEmpty() && bots.isLoading
        val botsError = bots.errorMessage
        when {
            dataScope == null || profilesLoading -> {
                SkeletonListState()
            }

            profiles.isEmpty() && botsError != null -> {
                ErrorState(message = botsError, onRetry = { botsViewModel.loadBots(isRefresh = true) })
            }

            profiles.isEmpty() -> {
                EmptyState(
                    title = stringResource(R.string.activity_empty_title),
                    subtitle = stringResource(R.string.activity_empty_subtitle),
                    icon = Icons.Filled.Autorenew,
                )
            }

            !feed.loaded && !feed.failed -> {
                SkeletonListState()
            }

            feed.failed && !feed.loaded -> {
                ErrorState(
                    message = unreachable,
                    onRetry = {
                        if (connection != ConnectionStatus.CONNECTED) {
                            HermesWsClient.connect()
                        } else {
                            refreshKey++
                        }
                    },
                )
            }

            else -> {
                val approvals = feed.approvals.filterNot { it.requestId != null && it.requestId in answered }
                val tasks =
                    feed.tasks.map { task ->
                        taskOverrides[task.key]?.let { paused -> task.withPaused(paused) } ?: task
                    }
                val watched = tasks.filter { it.kind == ActivityTaskKind.WATCH }
                val upcoming = tasks.filter { it.kind == ActivityTaskKind.ROUTINE }
                val showWaiting = filter == ActivityFilter.ALL || filter == ActivityFilter.WAITING
                val showRunning = filter == ActivityFilter.ALL || filter == ActivityFilter.RUNNING
                val showWatched = filter == ActivityFilter.ALL || filter == ActivityFilter.WATCHED
                val showUpcoming = filter == ActivityFilter.ALL || filter == ActivityFilter.UPCOMING
                val showDone = filter == ActivityFilter.ALL || filter == ActivityFilter.DONE
                val hasVisible =
                    (showWaiting && approvals.isNotEmpty()) ||
                        (showRunning && feed.runs.isNotEmpty()) ||
                        (showWatched && watched.isNotEmpty()) ||
                        (showUpcoming && upcoming.isNotEmpty()) ||
                        (showDone && feed.done.isNotEmpty())
                Column(Modifier.fillMaxSize()) {
                    if (connection != ConnectionStatus.CONNECTED && feed.loaded) {
                        Text(
                            text = stringResource(R.string.activity_offline_stale),
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surfaceContainer)
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                                    .testTag("activity_offline_stale"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    ActivityFilterRow(
                        filter = filter,
                        upcoming = upcoming.size,
                        watched = watched.size,
                        waiting = approvals.size,
                        running = feed.runs.size,
                        done = feed.done.size,
                        onSelect = { filter = it },
                    )
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        if (!hasVisible) {
                            val orbit = LocalAppDesign.current == AppDesign.ORBIT
                            val allDoneTitle =
                                stringResource(
                                    if (orbit) R.string.orbit_activity_all_done else R.string.activity_empty_title,
                                )
                            val allDoneSubtitle =
                                stringResource(
                                    if (orbit) {
                                        R.string.orbit_activity_all_done_body
                                    } else {
                                        R.string.activity_empty_subtitle
                                    },
                                )
                            val emptyTitle =
                                when (filter) {
                                    ActivityFilter.ALL -> allDoneTitle
                                    ActivityFilter.UPCOMING -> stringResource(R.string.activity_empty_filter_upcoming)
                                    ActivityFilter.WATCHED -> stringResource(R.string.activity_empty_filter_watched)
                                    ActivityFilter.RUNNING -> stringResource(R.string.activity_empty_filter_running)
                                    ActivityFilter.WAITING -> stringResource(R.string.activity_empty_filter_waiting)
                                    ActivityFilter.DONE -> stringResource(R.string.activity_empty_filter_done)
                                }
                            val emptySubtitle = if (filter == ActivityFilter.ALL) allDoneSubtitle else null
                            EmptyState(
                                title = emptyTitle,
                                subtitle = emptySubtitle,
                                icon = Icons.Filled.Autorenew,
                            )
                        } else {
                            ActivityList(
                                approvals = if (showWaiting) approvals else emptyList(),
                                runs = if (showRunning) feed.runs else emptyList(),
                                done = if (showDone) feed.done else emptyList(),
                                nowSeconds = nowSeconds,
                                busyKey = busyKey,
                                onAllow = { answer(it, true) },
                                onDeny = { answer(it, false) },
                                onDetails = { open(it.profileName, it.sessionId, it.requestId) },
                                onOpenRun = { open(it.profileName, it.sessionId, null) },
                                onOpenDone = { open(it.profileName, it.sessionId, null) },
                                tasks =
                                    buildList {
                                        if (showWatched) addAll(watched)
                                        if (showUpcoming) addAll(upcoming)
                                    },
                                busyTaskKey = busyTaskKey,
                                onToggleTaskPause = ::toggleTask,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivityFilterRow(
    filter: ActivityFilter,
    upcoming: Int,
    watched: Int,
    waiting: Int,
    running: Int,
    done: Int,
    onSelect: (ActivityFilter) -> Unit,
) {
    val haptic = rememberHapticClick()
    val spacing = LocalSpacing.current

    fun countLabel(
        label: String,
        count: Int,
    ): String = if (count > 0) "$label $count" else label
    val allLabel = stringResource(R.string.activity_filter_all)
    val upcomingLabel = stringResource(R.string.activity_filter_upcoming)
    val watchedLabel = stringResource(R.string.activity_filter_watched)
    val runningLabel = stringResource(R.string.activity_filter_running)
    val waitingLabel = stringResource(R.string.activity_filter_waiting)
    val doneLabel = stringResource(R.string.activity_filter_done)
    if (LocalAppDesign.current == AppDesign.ORBIT) {
        OrbitChoiceChips(
            options =
                listOf(
                    allLabel,
                    countLabel(upcomingLabel, upcoming),
                    countLabel(watchedLabel, watched),
                    countLabel(runningLabel, running),
                    countLabel(waitingLabel, waiting),
                    doneLabel,
                ),
            selectedIndex = filter.ordinal,
            onSelect = { index ->
                haptic()
                onSelect(ActivityFilter.entries[index])
            },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            testTags =
                listOf(
                    "activity_filter_all",
                    "activity_filter_upcoming",
                    "activity_filter_watched",
                    "activity_filter_running",
                    "activity_filter_waiting",
                    "activity_filter_done",
                ),
        )
        return
    }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = spacing.lg, vertical = spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TonalFilterChip(
            label = allLabel,
            selected = filter == ActivityFilter.ALL,
            onClick = {
                haptic()
                onSelect(ActivityFilter.ALL)
            },
            modifier = Modifier.testTag("activity_filter_all"),
        )
        TonalFilterChip(
            label = countLabel(upcomingLabel, upcoming),
            selected = filter == ActivityFilter.UPCOMING,
            onClick = {
                haptic()
                onSelect(ActivityFilter.UPCOMING)
            },
            modifier = Modifier.testTag("activity_filter_upcoming"),
        )
        TonalFilterChip(
            label = countLabel(watchedLabel, watched),
            selected = filter == ActivityFilter.WATCHED,
            onClick = {
                haptic()
                onSelect(ActivityFilter.WATCHED)
            },
            modifier = Modifier.testTag("activity_filter_watched"),
        )
        TonalFilterChip(
            label = countLabel(runningLabel, running),
            selected = filter == ActivityFilter.RUNNING,
            onClick = {
                haptic()
                onSelect(ActivityFilter.RUNNING)
            },
            modifier = Modifier.testTag("activity_filter_running"),
        )
        TonalFilterChip(
            label = countLabel(waitingLabel, waiting),
            selected = filter == ActivityFilter.WAITING,
            onClick = {
                haptic()
                onSelect(ActivityFilter.WAITING)
            },
            modifier = Modifier.testTag("activity_filter_waiting"),
        )
        TonalFilterChip(
            label = doneLabel,
            selected = filter == ActivityFilter.DONE,
            onClick = {
                haptic()
                onSelect(ActivityFilter.DONE)
            },
            modifier = Modifier.testTag("activity_filter_done"),
        )
    }
}

@Composable
internal fun ActivityList(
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
    if (LocalAppDesign.current == AppDesign.ORBIT) {
        OrbitActivityList(
            approvals = approvals,
            runs = runs,
            done = done,
            nowSeconds = nowSeconds,
            busyKey = busyKey,
            onAllow = onAllow,
            onDeny = onDeny,
            onDetails = onDetails,
            onOpenRun = onOpenRun,
            onOpenDone = onOpenDone,
            tasks = tasks,
            busyTaskKey = busyTaskKey,
            onToggleTaskPause = onToggleTaskPause,
        )
        return
    }
    val spacing = LocalSpacing.current
    val doneGroups = remember(done) { groupActivityDone(done) }
    val watchedTasks =
        remember(tasks) { tasks.filter { it.kind == ActivityTaskKind.WATCH }.sortedBy { it.nextCheck?.toInstant() } }
    val upcomingTasks =
        remember(tasks) { tasks.filter { it.kind == ActivityTaskKind.ROUTINE }.sortedBy { it.nextCheck?.toInstant() } }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = spacing.lg, end = spacing.lg, top = spacing.sm, bottom = spacing.xl),
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        if (approvals.isNotEmpty()) {
            item(key = "waiting-header") {
                TonalSectionLabel(
                    stringResource(R.string.activity_section_waiting),
                    modifier = Modifier.testTag("activity_section_waiting"),
                )
            }
            items(
                items = approvals,
                key = { approval ->
                    "approval-${approval.profileName}-${approval.sessionId}-${approval.requestId ?: "wait"}"
                },
            ) { approval ->
                ApprovalCard(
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
                TonalSectionLabel(
                    stringResource(R.string.activity_section_running),
                    modifier = Modifier.testTag("activity_section_running"),
                )
            }
            item(key = "running-card") {
                RunningCard(runs = runs, nowSeconds = nowSeconds, onOpen = onOpenRun)
            }
        }
        if (watchedTasks.isNotEmpty()) {
            item(key = "watched-header") {
                TonalSectionLabel(
                    stringResource(R.string.activity_section_watched),
                    modifier = Modifier.testTag("activity_section_watched"),
                )
            }
            items(
                items = watchedTasks,
                key = { task -> "watch-${task.key}" },
            ) { task ->
                TaskCard(
                    task = task,
                    nowSeconds = nowSeconds,
                    busy = busyTaskKey == task.key,
                    onTogglePause = { onToggleTaskPause(task) },
                )
            }
        }
        if (upcomingTasks.isNotEmpty()) {
            item(key = "upcoming-header") {
                TonalSectionLabel(
                    stringResource(R.string.activity_section_upcoming),
                    modifier = Modifier.testTag("activity_section_upcoming"),
                )
            }
            items(
                items = upcomingTasks,
                key = { task -> "routine-${task.key}" },
            ) { task ->
                TaskCard(
                    task = task,
                    nowSeconds = nowSeconds,
                    busy = busyTaskKey == task.key,
                    onTogglePause = { onToggleTaskPause(task) },
                )
            }
        }
        if (done.isNotEmpty()) {
            item(key = "done-header") {
                TonalSectionLabel(
                    stringResource(R.string.activity_section_done),
                    modifier = Modifier.testTag("activity_section_done"),
                )
            }
            val grouped = doneGroups.size > 1
            doneGroups.forEach { group ->
                if (grouped) {
                    item(key = "done-group-${group.profileName}") {
                        Text(
                            text = group.profileTitle,
                            modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                item(key = "done-card-${group.profileName}") {
                    DoneCard(items = group.items, onOpen = onOpenDone)
                }
            }
        }
    }
}

@Composable
private fun ApprovalCard(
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
    val subtitle = listOfNotNull(approval.profileTitle, sinceLabel, approval.detail).joinToString(" · ")
    TonalCard(modifier = Modifier.testTag("activity_approval_$key")) {
        Column(Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.tertiaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "!",
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Column(Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = title,
                            modifier = Modifier.weight(1f, fill = false),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        StatusPill(text = stringResource(R.string.activity_approval_tag), tone = PillTone.Attention)
                    }
                    if (subtitle.isNotEmpty()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (approval.requestId != null) {
                    ExpressiveButton(
                        onClick = onAllow,
                        enabled = !busy,
                        modifier = Modifier.weight(1f).testTag("activity_allow_$key"),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(stringResource(R.string.activity_action_allow), maxLines = 1)
                    }
                    ExpressiveOutlinedButton(
                        onClick = onDeny,
                        enabled = !busy,
                        modifier = Modifier.weight(1f).testTag("activity_deny_$key"),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(stringResource(R.string.activity_action_deny), maxLines = 1)
                    }
                }
                TextButton(
                    onClick = onDetails,
                    modifier = Modifier.testTag("activity_details_$key"),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(stringResource(R.string.activity_action_details), maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun RunningCard(
    runs: List<ActivityRun>,
    nowSeconds: Double,
    onOpen: (ActivityRun) -> Unit,
) {
    TonalCard {
        runs.forEachIndexed { index, run ->
            if (index > 0) TonalDivider()
            RunningRow(run = run, nowSeconds = nowSeconds, onClick = { onOpen(run) })
        }
    }
}

@Composable
private fun RunningRow(
    run: ActivityRun,
    nowSeconds: Double,
    onClick: () -> Unit,
) {
    val haptic = rememberHapticClick()
    val elapsed = formatActivityElapsed(run.since, nowSeconds)
    val sinceLabel = elapsed?.let { stringResource(R.string.activity_since, it) }
    val subtitle = listOfNotNull(run.profileTitle, sinceLabel, run.description).joinToString(" · ")
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button) {
                    haptic()
                    onClick()
                }.padding(horizontal = 14.dp, vertical = 12.dp)
                .testTag("activity_run_${run.sessionId}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(20.dp),
            strokeWidth = 2.dp,
            color = MaterialTheme.colorScheme.primary,
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = run.title ?: stringResource(R.string.activity_fallback_run),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotEmpty()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun TaskCard(
    task: ActivityTask,
    nowSeconds: Double,
    busy: Boolean,
    onTogglePause: () -> Unit,
) {
    val haptic = rememberHapticClick()
    var expanded by rememberSaveable(task.key) { mutableStateOf(false) }
    val kindLabel = activityTaskKindTag(task.kind)
    val nextLabel = activityNextCheckLabel(task, nowSeconds)
    val outcomeLabel = activityOutcomeLabel(task, nowSeconds)
    val outcomeColor =
        if (task.lastOutcome.isFailure()) {
            MaterialTheme.colorScheme.error
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }
    val subtitle = listOf(task.profileTitle, nextLabel).joinToString(" · ")
    TonalCard(modifier = Modifier.testTag("activity_task_${task.key}")) {
        Column(Modifier.padding(14.dp)) {
            Row(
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
                    tint =
                        if (task.lastOutcome.isFailure()) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                    modifier = Modifier.size(20.dp),
                )
                Column(Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = task.title,
                            modifier = Modifier.weight(1f, fill = false),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        StatusPill(
                            text = kindLabel,
                            tone = if (task.kind == ActivityTaskKind.WATCH) PillTone.Active else PillTone.Neutral,
                        )
                    }
                    if (subtitle.isNotEmpty()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = outcomeLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = outcomeColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier.testTag("activity_task_toggle_${task.key}"),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(
                        stringResource(
                            if (expanded) R.string.activity_action_hide_details else R.string.activity_action_details,
                        ),
                        maxLines = 1,
                    )
                }
                if (task.canPause || task.canResume) {
                    ExpressiveOutlinedButton(
                        onClick = {
                            haptic()
                            onTogglePause()
                        },
                        enabled = !busy,
                        modifier = Modifier.testTag("activity_task_pause_${task.key}"),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(
                            stringResource(
                                if (task.canResume) R.string.activity_action_resume else R.string.activity_action_pause,
                            ),
                            maxLines = 1,
                        )
                    }
                }
            }
            if (expanded) {
                TonalDivider(Modifier.padding(vertical = 8.dp))
                activityTaskDetailLines(task).forEach { line ->
                    Text(
                        text = line,
                        modifier = Modifier.padding(top = 2.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun DoneCard(
    items: List<ActivityDone>,
    onOpen: (ActivityDone) -> Unit,
) {
    TonalCard {
        items.forEachIndexed { index, item ->
            if (index > 0) TonalDivider()
            DoneRow(item = item, onClick = { onOpen(item) })
        }
    }
}

@Composable
private fun DoneRow(
    item: ActivityDone,
    onClick: () -> Unit,
) {
    val haptic = rememberHapticClick()
    val time = formatActivityClock(item.completedAt)
    val source = activitySourceLabel(item.source)
    val subtitle = listOfNotNull(time, source, item.description).joinToString(" · ")
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button) {
                    haptic()
                    onClick()
                }.padding(horizontal = 14.dp, vertical = 12.dp)
                .testTag("activity_done_${item.sessionId}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = Icons.Filled.Check,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = item.title ?: stringResource(R.string.activity_fallback_run),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotEmpty()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun activitySourceLabel(source: String?): String? =
    when (source?.trim()?.lowercase(Locale.ROOT)) {
        "cron" -> stringResource(R.string.activity_source_routine)
        "oneshot" -> stringResource(R.string.activity_source_script)
        "subagent" -> stringResource(R.string.activity_source_subagent)
        "kanban" -> stringResource(R.string.activity_source_kanban)
        "tool" -> stringResource(R.string.activity_source_tool)
        else -> null
    }
