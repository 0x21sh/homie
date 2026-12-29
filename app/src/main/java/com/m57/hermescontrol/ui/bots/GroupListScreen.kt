package com.m57.hermescontrol.ui.bots

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.m57.hermescontrol.GroupListKey
import com.m57.hermescontrol.HostedRoomsKey
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.ws.ChangeEventHub
import com.m57.hermescontrol.data.ws.HostedRoom
import com.m57.hermescontrol.ui.bots.group.components.PeerJoinNoticeDialog
import com.m57.hermescontrol.ui.common.ErrorState
import com.m57.hermescontrol.ui.common.HermesIconButton
import com.m57.hermescontrol.ui.common.HermesScaffold
import com.m57.hermescontrol.ui.common.LoadingState
import com.m57.hermescontrol.ui.common.NavIcon
import com.m57.hermescontrol.ui.common.ToastEffect

@Composable
internal fun GroupListDestination(key: GroupListKey) {
    val scope by AuthManager.dataScopeFlow.collectAsStateWithLifecycle()
    val owner = scope?.takeIf { it.inMemoryKey() == key.scopeKey }
    val onBack: () -> Unit = { NavigationController.goBack() }
    if (owner == null) {
        HermesScaffold(
            title = { Text(stringResource(R.string.group_list_title)) },
            navigationIcon = NavIcon.Back(onBack),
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
    var creating by remember(scope, botName) { mutableStateOf(false) }
    var createError by remember(scope, botName) { mutableStateOf<String?>(null) }
    var disbandingRoom by remember(scope, botName) { mutableStateOf<HostedRoom?>(null) }
    var disbandError by remember(scope, botName) { mutableStateOf<Pair<HostedRoom, String>?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val retryLabel = stringResource(R.string.action_retry)

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.loadBots() }
    LaunchedEffect(viewModel) {
        ChangeEventHub.groupsChanged.collect { viewModel.refreshHostedRooms() }
    }
    LaunchedEffect(disbandError) {
        val entry = disbandError ?: return@LaunchedEffect
        val result =
            snackbarHostState.showSnackbar(
                message = entry.second,
                actionLabel = retryLabel,
                duration = SnackbarDuration.Long,
            )
        disbandError = null
        val room = entry.first
        if (result == SnackbarResult.ActionPerformed && AuthManager.currentDataScope() == scope) {
            viewModel.disbandHostedRoom(
                roomId = room.roomId,
                onSuccess = {},
                onFailure = { msg -> disbandError = room to msg },
            )
        }
    }
    ToastEffect(toastMessage = data?.toastMessage, onClearToast = viewModel::clearToast)

    if (creating && data != null) {
        CreateHostedRoomDialog(
            availableBots = data.profiles,
            onDismiss = {
                if (!data.creatingHostedRoom) {
                    creating = false
                    createError = null
                }
            },
            onCreateRoom = { name, members, remoteBots ->
                if (!data.creatingHostedRoom && AuthManager.currentDataScope() == scope) {
                    createError = null
                    viewModel.createHostedRoom(
                        roomName = name,
                        botNames = members,
                        remoteBots = remoteBots,
                        onFailure = { msg -> createError = msg },
                    ) {
                        creating = false
                        createError = null
                    }
                }
            },
            initialBot = botName,
            existingRoomNames = data.activeHostedRooms.map { it.name },
            seatableProfiles = data.hostedCapabilities?.seatableProfiles?.toSet(),
            remoteBotSource = remember(data.hostedCapabilities) { viewModel.remoteBotSource() },
            creating = data.creatingHostedRoom,
            error = createError,
        )
    }

    data?.peerJoinFailure?.let { PeerJoinNoticeDialog(it, onDismiss = viewModel::dismissPeerJoinFailure) }

    disbandingRoom?.let { room ->
        DisbandGroupDialog(
            groupName = room.name,
            onDismiss = { if (room.roomId !in data?.disbandingRoomIds.orEmpty()) disbandingRoom = null },
            onConfirm = {
                if (AuthManager.currentDataScope() == scope) {
                    viewModel.disbandHostedRoom(
                        roomId = room.roomId,
                        onSuccess = { disbandingRoom = null },
                        onFailure = { msg ->
                            disbandingRoom = null
                            disbandError = room to msg
                        },
                    )
                }
            },
            disbanding = room.roomId in data?.disbandingRoomIds.orEmpty(),
        )
    }

    val canCreate = data?.canCreateHostedRooms == true
    val caps = data?.hostedCapabilities
    HermesScaffold(
        title = { Text(stringResource(R.string.group_list_title)) },
        navigationIcon = NavIcon.Back(onBack),
        isRefreshing = data?.isRefreshing == true,
        onRefresh = { viewModel.loadBots(isRefresh = true) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        actions = {
            if (data != null && caps?.supported == true) {
                HermesIconButton(
                    imageVector = Icons.Filled.GroupAdd,
                    label = stringResource(R.string.bots_action_create_group),
                    onClick = {
                        createError = null
                        creating = true
                    },
                    enabled = canCreate && !data.creatingHostedRoom,
                    modifier = Modifier.testTag("hosted_room_create_button"),
                )
            }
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
                    onOpenRoom = { room ->
                        if (AuthManager.currentDataScope() == scope) {
                            NavigationController.navigateTo(HostedRoomsKey(roomId = room.roomId))
                        }
                    },
                    onDisbandRoom = { disbandingRoom = it },
                    onRetryRooms = viewModel::refreshHostedRooms,
                )
            }
        }
    }
}
