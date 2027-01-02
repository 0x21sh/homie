package com.m57.hermescontrol.ui.cron

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Schedule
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.R
import com.m57.hermescontrol.applock.AlertDialog
import com.m57.hermescontrol.applock.Dialog
import com.m57.hermescontrol.data.local.AgentDisplayName
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.ws.ConnectionStatus
import com.m57.hermescontrol.data.ws.HermesWsClient
import com.m57.hermescontrol.theme.LocalSpacing
import com.m57.hermescontrol.ui.bots.BotsViewModel
import com.m57.hermescontrol.ui.bots.connectionOwner
import com.m57.hermescontrol.ui.common.EmptyState
import com.m57.hermescontrol.ui.common.ErrorState
import com.m57.hermescontrol.ui.common.HermesIconButton
import com.m57.hermescontrol.ui.common.HermesScaffold
import com.m57.hermescontrol.ui.common.NavIcon
import com.m57.hermescontrol.ui.common.SkeletonListState
import com.m57.hermescontrol.ui.common.ToastEffect
import kotlinx.coroutines.launch
import com.m57.hermescontrol.ui.common.ExpressiveTextButton as TextButton

@Composable
fun CronJobsScreen(
    modifier: Modifier = Modifier,
    viewModel: CronJobsViewModel = viewModel(),
    onBack: (() -> Unit)? = null,
    /** Bot settings show the routines alone, without the inbox tab. */
    routinesOnly: Boolean = false,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val dataScope by AuthManager.dataScopeFlow.collectAsStateWithLifecycle()
    val wsStatus by HermesWsClient.connectionStatus.collectAsStateWithLifecycle()
    val botsViewModel: BotsViewModel = viewModel { BotsViewModel() }
    val botsState by botsViewModel.uiState.collectAsStateWithLifecycle()
    val agentNames by AgentDisplayName.names.collectAsStateWithLifecycle()
    val spacing = LocalSpacing.current
    LaunchedEffect(dataScope) {
        viewModel.clearScopeOwnedState()
        viewModel.loadCronJobs()
        viewModel.loadServerZone()
    }

    LaunchedEffect(dataScope, wsStatus) {
        if (dataScope != null && wsStatus == ConnectionStatus.CONNECTED) {
            viewModel.loadInbox(silent = true)
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (state.inboxSupported && wsStatus == ConnectionStatus.CONNECTED) {
            viewModel.loadInbox(silent = true)
        }
    }

    ToastEffect(toastMessage = state.toastMessage, onClearToast = viewModel::clearToast)

    val hasTabs = !routinesOnly
    val showingInbox = hasTabs && state.inboxSupported && state.activeSection == CronSection.INBOX
    val connectionOwner = dataScope?.connectionOwner()
    var attentionRefresh by remember { mutableIntStateOf(0) }
    var inboxFilter by rememberSaveable { mutableStateOf(InboxFilter.ALL) }
    val attention = if (showingInbox) rememberInboxAttention(dataScope, attentionRefresh) else null
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val resources = LocalResources.current
    val openError = stringResource(R.string.bots_open_profile_failed)
    var openingAttention by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val deletedMessage = stringResource(R.string.cron_inbox_deleted)
    val undoLabel = stringResource(R.string.cron_inbox_action_undo)
    val runningRefusedMessage = stringResource(R.string.cron_inbox_delete_running)
    val title =
        when {
            routinesOnly -> R.string.bot_settings_routines
            else -> R.string.screen_cron
        }

    val ownerMatches = dataScope != null && botsState.connectionOwner == dataScope?.connectionOwner()
    val profiles = if (ownerMatches) botsState.profiles else emptyList()
    val botNote =
        if (dataScope != null && profiles.size > 1) {
            val activeName =
                profiles
                    .firstOrNull { it.name == dataScope?.activeProfileId }
                    ?.effectiveTitle
                    ?: AgentDisplayName.resolve(
                        dataScope?.connectionProfileId,
                        dataScope?.activeProfileId,
                        agentNames,
                    )
            stringResource(R.string.routine_ask_bot_note, activeName)
        } else {
            null
        }

    LaunchedEffect(state.routineAskHandoff?.requestId) {
        val handoff = state.routineAskHandoff ?: return@LaunchedEffect
        val scope = dataScope ?: return@LaunchedEffect
        viewModel.consumeRoutineAskHandoff()
        NavigationController.openNewChat(
            returnToList = true,
            scope = scope,
            initialPrompt = handoff.prompt,
            onInitialPromptSubmitted = viewModel::clearRoutineAsk,
        )
    }

    if (state.editorState.isOpen) {
        RoutineEditor(
            state = state.editorState,
            inboxSupported = state.inboxSupported,
            serverZone = state.serverZone,
            zoneSample = state.jobs.firstNotNullOfOrNull { it.next_run_at },
            botName = dataScope?.activeProfileId.orEmpty(),
            onPromptChange = viewModel::updatePrompt,
            onNameChange = viewModel::updateName,
            onScheduleChange = viewModel::updateSchedule,
            onDeliverChange = viewModel::updateDeliver,
            onSave = viewModel::saveEditor,
            onDismiss = viewModel::closeEditor,
        )
        return
    }

    HermesScaffold(
        title = { Text(stringResource(title)) },
        navigationIcon = onBack?.let { NavIcon.Back(it) },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        isRefreshing = if (showingInbox) state.inboxLoading else state.isLoading,
        onRefresh = {
            if (showingInbox) {
                attentionRefresh++
                viewModel.loadInbox(silent = false)
            } else {
                viewModel.loadCronJobs(forceRefresh = true)
                if (wsStatus == ConnectionStatus.CONNECTED) {
                    viewModel.loadInbox(silent = true)
                }
            }
        },
        actions = {
            HermesIconButton(
                imageVector = Icons.Filled.Add,
                label = stringResource(R.string.cron_action_add),
                onClick = { viewModel.openNewJobDialog() },
            )
        },
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (hasTabs && state.inboxSupported) {
                CronSectionTabs(
                    activeSection = state.activeSection,
                    onSelectSection = viewModel::selectSection,
                )
            }

            if (!showingInbox) {
                RoutineAskField(
                    value = state.routineAskText,
                    onValueChange = viewModel::updateRoutineAskText,
                    onSubmit = {
                        viewModel.submitRoutineAsk { sentence ->
                            resources.getString(R.string.routine_ask_prefix, sentence)
                        }
                    },
                    blocked = state.routineAskBlocked,
                    submitting = state.routineAskSubmitting,
                    showExamples = state.jobs.isEmpty() && !state.isLoading && state.errorMessage == null,
                    botNote = botNote,
                )
            }

            if (showingInbox) {
                val error =
                    if (state.inboxUnavailable) {
                        stringResource(R.string.cron_inbox_unavailable)
                    } else {
                        state.inboxErrorMessage
                    }
                CronInboxContent(
                    filter = inboxFilter,
                    onSelectFilter = { inboxFilter = it },
                    items = state.inboxItems.filterNot { it.sessionId in state.pendingInboxDeleteIds },
                    isLoading = error == null && state.inboxLoading,
                    errorMessage = error,
                    pendingReadIds = state.pendingInboxReadIds,
                    onRetry = {
                        attentionRefresh++
                        viewModel.loadInbox(silent = false)
                    },
                    onOpenItem = { item ->
                        viewModel.openInboxItem(item) { sessionId, readOnly ->
                            NavigationController.openChatSession(sessionId, readOnly = readOnly)
                        }
                    },
                    onToggleRead = { item ->
                        viewModel.markInboxItemRead(item.sessionId, read = item.unread)
                    },
                    onDeleteItem = { item ->
                        if (item.running) {
                            scope.launch { snackbarHostState.showSnackbar(runningRefusedMessage) }
                        } else {
                            scope.launch {
                                snackbarHostState.deleteInboxItemWithUndo(viewModel, item, deletedMessage, undoLabel)
                            }
                        }
                    },
                    attention = attention,
                    openingAttention = openingAttention,
                    onOpenAttention = { item ->
                        if (!openingAttention && connectionOwner != null) {
                            openingAttention = true
                            scope.launch {
                                try {
                                    if (openInboxAttention(item, connectionOwner) == false) {
                                        Toast.makeText(context, openError, Toast.LENGTH_SHORT).show()
                                    }
                                } finally {
                                    openingAttention = false
                                }
                            }
                        }
                    },
                )
            } else {
                when {
                    state.isLoading && state.jobs.isEmpty() -> {
                        SkeletonListState()
                    }

                    state.errorMessage != null -> {
                        ErrorState(
                            message = state.errorMessage ?: "Unknown error",
                            onRetry = { viewModel.loadCronJobs() },
                        )
                    }

                    state.jobs.isEmpty() -> {
                        EmptyState(
                            icon = Icons.Filled.Schedule,
                            title = stringResource(R.string.cron_empty_title),
                            subtitle = stringResource(R.string.cron_empty_desc),
                            actionLabel = stringResource(R.string.empty_action_create_job),
                            onAction = { viewModel.openNewJobDialog() },
                        )
                    }

                    else -> {
                        RoutineList(
                            jobs = state.jobs,
                            serverZone = state.serverZone,
                            stoppingJobIds = state.stoppingJobIds,
                            onPause = viewModel::pauseCronJob,
                            onResume = viewModel::resumeCronJob,
                            onRun = viewModel::triggerCronJob,
                            onStop = viewModel::stopCronJob,
                            onEdit = viewModel::openEditJobDialog,
                            onDelete = viewModel::requestDeleteJob,
                        )
                    }
                }
            }
        }
    }

    // ── Delete Confirm Dialog ──
    state.deleteTarget?.let { job ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissDeleteDialog() },
            title = { Text(stringResource(R.string.cron_delete_title)) },
            text = { Text(stringResource(R.string.cron_delete_message, job.name)) },
            confirmButton = {
                TextButton(onClick = { viewModel.confirmDeleteJob() }) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissDeleteDialog() }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}
