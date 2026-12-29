package com.m57.hermescontrol.ui.bots

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.R
import com.m57.hermescontrol.applock.AlertDialog
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.model.SessionInfo
import com.m57.hermescontrol.data.remote.NetworkResult
import com.m57.hermescontrol.data.session.SessionReadMarker
import com.m57.hermescontrol.data.session.isSessionUnread
import com.m57.hermescontrol.ui.common.EmptyState
import com.m57.hermescontrol.ui.common.ErrorState
import com.m57.hermescontrol.ui.common.HapticBackHandler
import com.m57.hermescontrol.ui.common.HermesScaffold
import com.m57.hermescontrol.ui.common.LoadingState
import com.m57.hermescontrol.ui.common.LocalActionSheetCards
import com.m57.hermescontrol.ui.common.NavIcon
import com.m57.hermescontrol.ui.common.ToastEffect
import com.m57.hermescontrol.ui.common.rememberHapticClick
import com.m57.hermescontrol.ui.sessions.HistoryActionSnackbarHost
import com.m57.hermescontrol.ui.sessions.SessionsViewModel
import com.m57.hermescontrol.ui.sessions.activityEpochSeconds
import com.m57.hermescontrol.ui.sessions.components.DeleteSessionDialog
import com.m57.hermescontrol.ui.sessions.components.RenameSessionDialog
import com.m57.hermescontrol.ui.sessions.components.SessionActionItems
import com.m57.hermescontrol.ui.sessions.components.SessionActionMenu
import kotlinx.coroutines.launch
import com.m57.hermescontrol.ui.common.ExpressiveButton as Button
import com.m57.hermescontrol.ui.common.ExpressiveCircularProgressIndicator as CircularProgressIndicator
import com.m57.hermescontrol.ui.common.ExpressiveTextButton as TextButton

private val HistoryPillShape = RoundedCornerShape(999.dp)
private val BulkBarShape = RoundedCornerShape(18.dp)

private val botRecentChatActionsFactory =
    viewModelFactory {
        initializer { SessionsViewModel(actionsOnly = true) }
    }

/**
 * Fork (homie): bot chats list order — pinned chats first, then the existing recent-activity order.
 */
internal fun pinnedFirstRecentChats(sessions: List<SessionInfo>): List<SessionInfo> =
    sessions.sortedWith(
        compareByDescending<SessionInfo> { it.pinned == true }
            .thenByDescending { it.activityEpochSeconds() ?: 0.0 },
    )

/**
 * Fork (homie): the "Chats" page behind the bot profile (bot-chats redesign). Card list with
 * long-press actions, multi-select mode and bulk pin/delete; actions reuse [SessionsViewModel]'s
 * single-session pipeline (`actionsOnly`), so rename/pin/delete behave exactly like in history.
 */
@Composable
internal fun BotRecentChats(
    scope: DataScope,
    onBack: () -> Unit,
    onOpenHistory: () -> Unit,
) {
    var refresh by remember { mutableIntStateOf(0) }
    val result by rememberRecentBotChats(scope, refresh)
    val localReads by SessionReadMarker.shared.localReads.collectAsStateWithLifecycle()
    val actions: SessionsViewModel =
        viewModel(
            key = "botRecentChatActions_${scope.inMemoryKey()}",
            factory = botRecentChatActionsFactory,
        )
    val actionState by actions.uiState.collectAsStateWithLifecycle()
    val remote = (result as? NetworkResult.Success)?.data
    var local by remember(scope, remote) { mutableStateOf(remote) }
    val sessions = remember(local) { local?.let(::pinnedFirstRecentChats).orEmpty() }
    val isSelecting = actionState.isSelecting
    val selectedIds = actionState.selectedIds
    var menuSessionId by remember { mutableStateOf<String?>(null) }
    val coroutineScope = rememberCoroutineScope()

    fun reloadFromServer() {
        coroutineScope.launch { (loadRecentBotChats(scope) as? NetworkResult.Success)?.let { local = it.data } }
    }

    HapticBackHandler(enabled = isSelecting) { actions.stopSelecting() }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { actions.clearHistoryFeedback() }
    ToastEffect(toastMessage = actionState.toastMessage, onClearToast = actions::clearToast)
    DisposableEffect(Unit) {
        onDispose {
            actions.stopSelecting()
            actions.clearHistoryFeedback()
            actions.closeRenameDialog()
            actions.cancelDeleteSession()
            actions.clearToast()
        }
    }

    HermesScaffold(
        title = {
            Text(
                if (isSelecting) {
                    stringResource(R.string.sessions_selected_n, selectedIds.size)
                } else {
                    stringResource(R.string.bot_settings_chats)
                },
            )
        },
        navigationIcon =
            if (isSelecting) {
                NavIcon.Close(onClose = actions::stopSelecting)
            } else {
                NavIcon.Back(onBack)
            },
        actions = {
            if (!isSelecting) {
                HistoryPill(onClick = onOpenHistory)
            }
        },
        snackbarHost = {
            HistoryActionSnackbarHost(
                feedback = actionState.historyFeedback,
                onUndo = { id -> actions.undoHistoryChange(id, onUndone = ::reloadFromServer) },
                onDismiss = actions::dismissHistoryFeedback,
            )
        },
    ) {
        when (val loaded = result) {
            null -> {
                LoadingState()
            }

            is NetworkResult.Failure -> {
                ErrorState(message = loaded.error.message, onRetry = { refresh++ })
            }

            is NetworkResult.Success -> {
                if (sessions.isEmpty()) {
                    EmptyState(
                        title = stringResource(R.string.history_empty_title),
                        subtitle = stringResource(R.string.history_empty_desc),
                        icon = Icons.AutoMirrored.Filled.Chat,
                    )
                } else {
                    Box(Modifier.fillMaxSize()) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding =
                                PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 14.dp,
                                    bottom = if (isSelecting) 96.dp else 16.dp,
                                ),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(sessions, key = { it.id }) { session ->
                                BotRecentChatRow(
                                    session = session,
                                    isUnread = isSessionUnread(session, localReads[session.id]),
                                    isSelecting = isSelecting,
                                    isSelected = session.id in selectedIds,
                                    isDeleting = session.id in actionState.deletingSessionIds,
                                    onClick = {
                                        if (AuthManager.currentDataScope() == scope) {
                                            NavigationController.openChatSession(session.id, scope = scope)
                                        }
                                    },
                                    onLongClick = { menuSessionId = session.id },
                                    onToggleSelection = { actions.toggleSessionSelection(session.id) },
                                )
                            }
                        }
                        AnimatedVisibility(
                            visible = isSelecting,
                            modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
                            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                        ) {
                            BotChatsBulkBar(
                                selectedCount = selectedIds.size,
                                allSelected = sessions.all { it.id in selectedIds },
                                isDeleting = actionState.isDeletingBulk,
                                busy = actionState.isDeletingBulk || actionState.isChangingHistory,
                                onSelectAllToggle = {
                                    if (sessions.all { it.id in selectedIds }) {
                                        actions.clearSelection()
                                    } else {
                                        actions.selectAll(sessions.mapTo(linkedSetOf()) { it.id })
                                    }
                                },
                                onPin = {
                                    val targets = sessions.filter { it.id in selectedIds }
                                    actions.pinSessions(targets, scope) { pinnedIds ->
                                        if (pinnedIds.isNotEmpty()) {
                                            local =
                                                local?.map { item ->
                                                    if (item.id in pinnedIds) item.copy(pinned = true) else item
                                                }
                                        }
                                    }
                                },
                                onDelete = actions::requestBulkDelete,
                            )
                        }
                    }
                }
            }
        }
    }

    val menuSession = menuSessionId?.let { id -> sessions.firstOrNull { it.id == id } }
    if (menuSession != null) {
        CompositionLocalProvider(LocalActionSheetCards provides true) {
            SessionActionMenu(expanded = true, onDismiss = { menuSessionId = null }) {
                SessionActionItems(
                    title = menuSession.botChatLabel(),
                    onDismiss = { menuSessionId = null },
                    isDeleting = menuSession.id in actionState.deletingSessionIds,
                    onRename = { actions.openRenameDialog(menuSession.id, menuSession.title.orEmpty(), scope) },
                    onDelete = { actions.requestDeleteSession(menuSession.id, scope) },
                    isPinned = menuSession.pinned == true,
                    onTogglePin = {
                        actions.togglePin(menuSession, scope) { pinned ->
                            local =
                                local?.map { item ->
                                    if (item.id == menuSession.id) item.copy(pinned = pinned) else item
                                }
                        }
                    },
                    onSelect = { actions.startSelecting(menuSession.id) },
                )
            }
        }
    }

    val confirmDeleteId = actionState.sessionToDeleteConfirm
    if (confirmDeleteId != null) {
        val deleteSession = sessions.firstOrNull { it.id == confirmDeleteId }
        DeleteSessionDialog(
            title =
                if (deleteSession !=
                    null
                ) {
                    deleteSession.botChatLabel()
                } else {
                    stringResource(R.string.history_untitled)
                },
            onConfirm = {
                actions.confirmDeleteSession { deletedId ->
                    local = local?.filterNot { it.id == deletedId }
                }
            },
            onDismiss = actions::cancelDeleteSession,
        )
    }

    if (actionState.showBulkDeleteConfirm) {
        val selectedCount = selectedIds.size
        AlertDialog(
            onDismissRequest = actions::cancelBulkDelete,
            title = { Text(stringResource(R.string.sessions_bulk_delete_title)) },
            text = { Text(stringResource(R.string.sessions_bulk_delete_message, selectedCount)) },
            confirmButton = {
                Button(
                    onClick = {
                        actions.confirmBulkDelete { removedIds ->
                            local = local?.filterNot { it.id in removedIds }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = actions::cancelBulkDelete) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    val renamingId = actionState.renamingSessionId
    if (renamingId != null) {
        RenameSessionDialog(
            draft = actionState.renameDraft,
            isSaving = actionState.isRenaming,
            error = actionState.renameError,
            onDraftChange = actions::updateRenameDraft,
            onConfirm = {
                val newTitle = actionState.renameDraft.trim()
                actions.renameSession(renamingId, newTitle) {
                    local =
                        local?.map { item ->
                            if (item.id == renamingId) item.copy(title = newTitle) else item
                        }
                }
            },
            onDismiss = actions::closeRenameDialog,
        )
    }
}

/** Accent pill "History" in the app bar (bot chats redesign). */
@Composable
internal fun HistoryPill(onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val haptic = rememberHapticClick()
    Box(
        modifier =
            Modifier
                .padding(end = 8.dp)
                .testTag("bot_chats_history")
                .clip(HistoryPillShape)
                .background(scheme.primaryContainer)
                .border(1.dp, scheme.primary.copy(alpha = 0.32f), HistoryPillShape)
                .clickable(role = Role.Button, onClick = {
                    haptic()
                    onClick()
                })
                .padding(horizontal = 15.dp, vertical = 7.dp),
    ) {
        Text(
            text = stringResource(R.string.screen_history),
            color = scheme.primary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/** Card bulk bar of the selection mode (bot chats redesign): select-all circle, Pin, Delete N. */
@Composable
internal fun BotChatsBulkBar(
    selectedCount: Int,
    allSelected: Boolean,
    isDeleting: Boolean,
    busy: Boolean,
    onSelectAllToggle: () -> Unit,
    onPin: () -> Unit,
    onDelete: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val highlight = scheme.onSurface.copy(alpha = 0.05f)
    val selectLabel =
        stringResource(
            if (allSelected) R.string.sessions_action_deselect_all else R.string.sessions_action_select_all,
        )
    val selectHaptic = rememberHapticClick()
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("bot_chats_bulk_bar")
                .clip(BulkBarShape)
                .background(scheme.surfaceContainerHigh)
                .border(1.dp, scheme.onSurface.copy(alpha = 0.12f), BulkBarShape)
                .drawBehind {
                    drawRect(highlight, topLeft = Offset.Zero, size = Size(size.width, 1.dp.toPx()))
                }.padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .size(48.dp)
                    .testTag("bot_chats_select_all")
                    .clip(CircleShape)
                    .clickable(enabled = !busy, role = Role.Button) {
                        selectHaptic()
                        onSelectAllToggle()
                    }.semantics { contentDescription = selectLabel },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier =
                    Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(scheme.surfaceContainer)
                        .border(1.dp, scheme.outlineVariant, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (allSelected) Icons.Filled.Close else Icons.Filled.SelectAll,
                    contentDescription = null,
                    tint = scheme.onSurface,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Box(Modifier.weight(1f))
        BulkPill(
            label = stringResource(R.string.sessions_action_pin),
            icon = Icons.Filled.PushPin,
            enabled = selectedCount > 0 && !busy,
            onClick = onPin,
            container = scheme.primaryContainer,
            content = scheme.primary,
            outline = scheme.primary.copy(alpha = 0.4f),
            testTag = "bot_chats_bulk_pin",
        )
        BulkPill(
            label = stringResource(R.string.sessions_action_delete_n, selectedCount),
            icon = Icons.Filled.Delete,
            enabled = selectedCount > 0 && !busy,
            loading = isDeleting,
            onClick = onDelete,
            container = scheme.error.copy(alpha = 0.16f),
            content = scheme.error,
            outline = scheme.error.copy(alpha = 0.42f),
            testTag = "bot_chats_bulk_delete",
        )
    }
}

@Composable
private fun BulkPill(
    label: String,
    icon: ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
    container: Color,
    content: Color,
    outline: Color,
    testTag: String,
    loading: Boolean = false,
) {
    val haptic = rememberHapticClick()
    val pillShape = RoundedCornerShape(999.dp)
    Box(
        modifier =
            Modifier
                .testTag(testTag)
                .heightIn(min = 48.dp)
                .clip(pillShape)
                .clickable(enabled = enabled, role = Role.Button) {
                    haptic()
                    onClick()
                }.padding(vertical = 5.dp)
                .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier =
                Modifier
                    .alpha(if (enabled) 1f else 0.38f)
                    .clip(pillShape)
                    .background(container)
                    .border(1.dp, outline, pillShape)
                    .padding(horizontal = 13.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(15.dp),
                    color = content,
                    strokeWidth = 2.dp,
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = content,
                    modifier = Modifier.size(15.dp),
                )
            }
            Text(
                text = label,
                color = content,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}
