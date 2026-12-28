package com.m57.hermescontrol.ui.bots.group

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.data.ws.HostedAttachmentManifestEntry
import com.m57.hermescontrol.data.ws.HostedEvent
import com.m57.hermescontrol.data.ws.HostedRoomMember
import com.m57.hermescontrol.data.ws.HostedTask
import com.m57.hermescontrol.theme.LocalChatFontScale
import com.m57.hermescontrol.ui.bots.group.components.GroupChatComposer
import com.m57.hermescontrol.ui.bots.group.components.GroupMessageCard
import com.m57.hermescontrol.ui.chat.components.ChatScrollToBottomFab
import com.m57.hermescontrol.ui.chat.components.TypingIndicator
import com.m57.hermescontrol.ui.chat.components.rememberChatScrollController
import com.m57.hermescontrol.ui.common.EmptyState
import com.m57.hermescontrol.ui.common.ErrorState
import com.m57.hermescontrol.ui.common.FloatingPillTextPadding
import com.m57.hermescontrol.ui.common.HermesIconButton
import com.m57.hermescontrol.ui.common.HermesScaffold
import com.m57.hermescontrol.ui.common.NavIcon
import com.m57.hermescontrol.ui.common.SkeletonListState
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** Room events a chat reader needs besides the messages; the room view lists all of them. */
private val CHAT_NOTES = setOf("turn.failed", "member.unavailable", "room.stop_requested", "room.renamed")

internal fun List<HostedEvent>.chatEvents(): List<HostedEvent> =
    filter { it.kind == "message.user" || it.kind == "message.member" || it.kind in CHAT_NOTES }

/** The members as the composer and avatars need them: named by handle, because the gateway routes on it. */
internal fun hostedChatMembers(
    members: List<HostedRoomMember>,
    profiles: List<ProfileInfo>,
): List<ProfileInfo> =
    members.mapNotNull { member ->
        val handle = member.handle ?: member.profile ?: member.memberId ?: return@mapNotNull null
        val profile = if (member.isPeer) null else profiles.find { it.name == member.profile }
        profile?.copy(name = handle) ?: ProfileInfo(name = handle, display_name = member.displayName)
    }

/** Who to show as typing; null once nothing is left that Stop could cancel. */
internal fun HostedRoomsState.activeSpeaker(): String? {
    val driver = snapshot?.driverStatus
    if (!hostedRoomTarget(driver).canCancel) return null
    val activity = driver?.memberActivity.orEmpty()
    val memberId = (activity.find { it.status == "running" } ?: activity.firstOrNull())?.memberId
    val member = snapshot?.room?.members?.find { it.memberId == memberId && memberId != null }
    return member?.displayName ?: member?.profile ?: memberId ?: snapshot?.room?.name
}

internal fun HostedEvent.toChatMessage(
    members: List<HostedRoomMember>,
    profiles: List<ProfileInfo>,
    senderLabel: String,
    note: String?,
): GroupChatMessage {
    val profileName = (actor["profile"] as? JsonPrimitive)?.contentOrNull
    val actorId = (actor["id"] as? JsonPrimitive)?.contentOrNull
    val isPeer = members.find { it.memberId == actorId }?.isPeer == true
    return GroupChatMessage(
        id = eventId,
        senderName = profileName ?: actorId ?: senderLabel,
        senderDisplayName = senderLabel,
        isUser = kind == "message.user",
        avatarMeta = if (isPeer) null else profiles.find { it.name == profileName }?.displayAvatarMeta,
        text = note ?: (payload["text"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
        timestamp = ((createdAt ?: 0.0) * 1000).toLong(),
        isSystem = note != null,
    )
}

/** Fork (homie): a room hosted by the gateway, shown as a plain group chat like [GroupChatScreen]. */
@Composable
internal fun HostedGroupChatContent(
    state: HostedRoomsState,
    roomId: String,
    profiles: List<ProfileInfo>,
    onBack: () -> Unit,
    onOpenRoom: () -> Unit,
    onRefresh: () -> Unit,
    onSend: (String) -> Unit,
    onRetrySend: () -> Unit,
    onDiscardSend: () -> Unit,
    onStop: () -> Unit,
    onContinueDiscussion: () -> Unit,
    onRetry: (HostedTask) -> Unit,
    onApprove: (HostedTask, String) -> Unit,
    onDownloadAttachment: (String, HostedAttachmentManifestEntry) -> Unit,
) {
    val room = state.snapshot?.room ?: state.rooms.find { it.roomId == roomId }
    val members = room?.members.orEmpty()
    val events = remember(state.events) { state.events.chatEvents() }
    val driver = state.snapshot?.driverStatus
    val pendingActions = driver?.pendingActions.orEmpty()
    val speaker = state.activeSpeaker()
    val peerStatuses = hostedPeerStatuses(members, driver?.peerRoutes)
    val thinking = state.thinkingSpeaker(peerStatuses)
    val listState = rememberLazyListState()
    val scrollController = rememberChatScrollController(listState, rememberCoroutineScope())
    var input by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("")) }
    var isFocused by remember { mutableStateOf(false) }
    var confirmation by remember(state.owner, roomId) { mutableStateOf<Pair<HostedTask, String?>?>(null) }
    var confirmDiscard by remember(state.owner, roomId) { mutableStateOf(false) }

    confirmation?.let { (task, choice) ->
        HostedActionDialog(
            task = task,
            choice = choice,
            enabled = state.writable && task in pendingActions,
            onDismiss = { confirmation = null },
            onConfirm = {
                confirmation = null
                if (choice == null) onRetry(task) else onApprove(task, choice)
            },
        )
    }
    if (confirmDiscard && state.pendingSend != null) {
        HostedDiscardDialog(
            onDismiss = { confirmDiscard = false },
            onConfirm = {
                confirmDiscard = false
                onDiscardSend()
            },
        )
    }

    LaunchedEffect(scrollController) { scrollController.observeUserScrollPosition() }
    val tailKey = listOf(hostedRoomTailKey(events, pendingActions), speaker)
    LaunchedEffect(tailKey) { scrollController.onTailChanged(tailKey = tailKey, messageCount = events.size) }

    HermesScaffold(
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = room?.name.orEmpty(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (members.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.group_chat_members_count, members.size),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        navigationIcon = NavIcon.Back(onBack),
        floatingTopBar = true,
        floatingTitlePadding = FloatingPillTextPadding,
        actions = {
            HermesIconButton(
                imageVector = Icons.Filled.Settings,
                label = stringResource(R.string.hosted_context_settings),
                onClick = onOpenRoom,
                modifier = Modifier.testTag("hosted_chat_open_room"),
            )
        },
        modifier = Modifier.testTag("hosted_group_chat"),
    ) { inner ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(top = inner.calculateTopPadding(), bottom = 8.dp)
                .imePadding(),
        ) {
            val area = Modifier.weight(1f).fillMaxWidth()
            val gone =
                state.selectedRoomId == null && state.capabilities != null && !state.loading &&
                    state.rooms.none { it.roomId == roomId }
            when {
                state.owner?.connected != true && events.isEmpty() -> {
                    EmptyState(title = stringResource(R.string.hosted_offline), modifier = area)
                }

                state.unsupported -> {
                    EmptyState(title = stringResource(R.string.hosted_unavailable), modifier = area)
                }

                state.error != null && events.isEmpty() -> {
                    ErrorState(message = state.error, onRetry = onRefresh, modifier = area)
                }

                gone -> {
                    EmptyState(title = stringResource(R.string.hosted_rooms_empty), modifier = area)
                }

                state.snapshot == null || (events.isEmpty() && state.cursor < (state.snapshot.room.latestSeq ?: 0)) -> {
                    SkeletonListState(modifier = area)
                }

                events.isEmpty() && pendingActions.isEmpty() && thinking == null -> {
                    EmptyState(
                        title = stringResource(R.string.group_chat_empty_title),
                        subtitle = stringResource(R.string.group_chat_empty_subtitle),
                        modifier = area,
                    )
                }

                else -> {
                    val density = LocalDensity.current
                    val fontScale = density.fontScale * LocalChatFontScale.current
                    Box(area) {
                        CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(events, key = { it.seq }) { event ->
                                    HostedChatEvent(event, members, profiles, state, onDownloadAttachment)
                                }
                                items(
                                    pendingActions,
                                    key = { "${it.kind}:${it.memberId}:${it.taskId}:${it.requestId}" },
                                ) { task ->
                                    HostedPendingActionCard(
                                        task = task,
                                        writable = state.writable,
                                        onRetry = { confirmation = task to null },
                                        onApprove = { choice -> confirmation = task to choice },
                                    )
                                }
                                if (thinking != null && pendingActions.isEmpty()) {
                                    item(key = "active_speaker") { HostedChatThinking(thinking) }
                                }
                            }
                        }
                        ChatScrollToBottomFab(
                            show = scrollController.showFab(events.isNotEmpty() || pendingActions.isNotEmpty()),
                            pendingCount = scrollController.pendingCount,
                            onScrollToBottom = { scrollController.resumeFollowing() },
                        )
                    }
                }
            }

            Column(Modifier.padding(horizontal = 12.dp)) {
                // A send in flight is also pending; only an unconfirmed one needs a decision.
                state.pendingSend?.takeIf { !state.busy }?.let { pending ->
                    HostedPendingSendCard(
                        text = pending.text,
                        attachmentCount = pending.attachments.size,
                        writable = state.writable,
                        onRetry = onRetrySend,
                        onDiscard = { confirmDiscard = true },
                    )
                }
                if (state.canContinueDiscussion) {
                    HostedContinueCard(
                        enabled = true,
                        onContinue = {
                            scrollController.jumpToBottom()
                            onContinueDiscussion()
                        },
                    )
                }
                if (state.error != null && events.isNotEmpty()) {
                    Text(state.error, color = MaterialTheme.colorScheme.error)
                }
                if (driver != null && (state.capabilities?.driver != true || !driver.running)) {
                    Text(
                        text = stringResource(R.string.hosted_read_only),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                HostedPeerStatusList(peerStatuses)
            }

            GroupChatComposer(
                inputFieldValue = input,
                onInputValueChange = { input = it },
                groupBots = remember(members, profiles) { hostedChatMembers(members, profiles) },
                groupName = room?.name.orEmpty(),
                activeSpeaker = speaker,
                isFocused = isFocused,
                onFocusChanged = { isFocused = it },
                onSend = {
                    // Keep the draft when the room cannot take it right now.
                    if (input.text.isNotBlank() && state.writable && state.pendingSend == null) {
                        scrollController.jumpToBottom()
                        onSend(input.text)
                        input = TextFieldValue("")
                    }
                },
                onStop = onStop,
            )
        }
    }
}

@Composable
private fun HostedChatEvent(
    event: HostedEvent,
    members: List<HostedRoomMember>,
    profiles: List<ProfileInfo>,
    state: HostedRoomsState,
    onDownloadAttachment: (String, HostedAttachmentManifestEntry) -> Unit,
) {
    val note = if (event.kind in CHAT_NOTES) hostedEventSummary(event) else null
    val label = hostedActorLabel(event)
    val message =
        remember(event, members, profiles, label, note) { event.toChatMessage(members, profiles, label, note) }
    val attachments = remember(event) { parseHostedEventAttachments(event) }
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (message.isUser) Alignment.End else Alignment.Start,
    ) {
        GroupMessageCard(message = message)
        if (attachments.isNotEmpty()) {
            HostedAttachmentChips(
                eventId = event.eventId,
                attachments = attachments,
                downloadingAttachmentIds = state.downloadingAttachmentIds,
                enabled = state.capabilities?.attachmentsSupported == true,
                onDownloadAttachment = onDownloadAttachment,
            )
        }
    }
}

@Composable
private fun HostedChatThinking(speaker: String) {
    Row(
        modifier = Modifier.padding(start = 8.dp, top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TypingIndicator()
        Text(
            text = stringResource(R.string.group_chat_thinking, speaker),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}
