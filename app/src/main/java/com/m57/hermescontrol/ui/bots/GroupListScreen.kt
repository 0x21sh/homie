package com.m57.hermescontrol.ui.bots

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.m57.hermescontrol.GroupChatKey
import com.m57.hermescontrol.GroupListKey
import com.m57.hermescontrol.HostedRoomsKey
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.ws.ChangeEventHub
import com.m57.hermescontrol.data.ws.HostedRoom
import com.m57.hermescontrol.profilelock.ProfileLock
import com.m57.hermescontrol.ui.common.ErrorState
import com.m57.hermescontrol.ui.common.HermesIconButton
import com.m57.hermescontrol.ui.common.HermesScaffold
import com.m57.hermescontrol.ui.common.LoadingState
import com.m57.hermescontrol.ui.common.NavIcon
import com.m57.hermescontrol.ui.common.ToastEffect

@Composable
internal fun GroupListDestination(key: GroupListKey) {
    val scope by AuthManager.dataScopeFlow.collectAsStateWithLifecycle()
    val lock by ProfileLock.state.collectAsStateWithLifecycle()
    val owner = scope?.takeIf { it.inMemoryKey() == key.scopeKey && !lock.locked }
    val onBack: () -> Unit = { NavigationController.goBack() }
    if (owner == null) {
        HermesScaffold(
            title = { Text(stringResource(R.string.group_list_title)) },
            navigationIcon = NavIcon.Back(onBack),
            drawerGesturesEnabled = false,
        ) {
            ErrorState(stringResource(R.string.bot_settings_scope_changed))
        }
        return
    }
    GroupListScreen(scope = owner, onBack = onBack)
}

@Composable
internal fun GroupListScreen(
    scope: DataScope,
    onBack: () -> Unit,
    botName: String? = null,
    viewModel: BotsViewModel = viewModel { BotsViewModel() },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val data = state.takeIf { it.connectionOwner == scope.connectionOwner() }
    val groups = data?.allGroups.orEmpty()
    var creating by remember(scope, botName) { mutableStateOf(false) }
    var disbanding by remember(scope, botName) { mutableStateOf<GroupInfo?>(null) }
    var disbandingRoom by remember(scope, botName) { mutableStateOf<HostedRoom?>(null) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.loadBots() }
    LaunchedEffect(viewModel) {
        ChangeEventHub.groupsChanged.collect { viewModel.refreshHostedRooms() }
    }
    ToastEffect(toastMessage = data?.toastMessage, onClearToast = viewModel::clearToast)

    if (creating && data != null) {
        CreateGroupChatDialog(
            availableBots = data.profiles,
            onDismiss = { creating = false },
            onCreateGroup = { name, members ->
                if (AuthManager.currentDataScope() == scope && !ProfileLock.isLocked) {
                    viewModel.createGroupChat(name, members) { creating = false }
                }
            },
            initialBot = botName,
            existingGroupNames = groups.map { it.name },
        )
    }

    disbanding?.let { group ->
        DisbandGroupDialog(
            groupName = group.name,
            onDismiss = { disbanding = null },
            onConfirm = {
                if (AuthManager.currentDataScope() == scope && !ProfileLock.isLocked) {
                    viewModel.disbandGroupChat(group.name) { disbanding = null }
                }
            },
        )
    }

    disbandingRoom?.let { room ->
        DisbandGroupDialog(
            groupName = room.name,
            onDismiss = { disbandingRoom = null },
            onConfirm = {
                if (AuthManager.currentDataScope() == scope && !ProfileLock.isLocked) {
                    viewModel.disbandHostedRoom(room.roomId) { disbandingRoom = null }
                }
            },
        )
    }

    HermesScaffold(
        title = { Text(stringResource(R.string.group_list_title)) },
        navigationIcon = NavIcon.Back(onBack),
        drawerGesturesEnabled = false,
        isRefreshing = data?.isRefreshing == true,
        onRefresh = { viewModel.loadBots(isRefresh = true) },
        actions = {
            HermesIconButton(
                imageVector = Icons.Filled.GroupAdd,
                label = stringResource(R.string.bots_action_create_group),
                onClick = { creating = true },
                enabled = data != null && data.profiles.size >= 2,
            )
        },
    ) {
        val error = state.errorMessage
        when {
            data == null && error != null -> {
                ErrorState(error, onRetry = { viewModel.loadBots(isRefresh = true) })
            }

            data == null -> {
                LoadingState()
            }

            else -> {
                GroupListContent(
                    state = data,
                    botName = botName,
                    onOpenGroup = { group ->
                        if (group.members.isNotEmpty() && AuthManager.currentDataScope() == scope) {
                            NavigationController.navigateTo(GroupChatKey(group.name))
                        }
                    },
                    onDisbandGroup = { disbanding = it },
                    onOpenRoom = { room ->
                        if (AuthManager.currentDataScope() == scope) {
                            NavigationController.navigateTo(HostedRoomsKey(roomId = room.roomId))
                        }
                    },
                    onDisbandRoom = { disbandingRoom = it },
                    onRetryGroups = { viewModel.loadBots(isRefresh = true) },
                    onRetryRooms = viewModel::refreshHostedRooms,
                )
            }
        }
    }
}
