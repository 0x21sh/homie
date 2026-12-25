package com.m57.hermescontrol.ui.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MarkChatRead
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.NavKey
import com.m57.hermescontrol.GroupChatKey
import com.m57.hermescontrol.HostedRoomsKey
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.model.GroupChatSyncLogEntry
import com.m57.hermescontrol.data.session.GroupReadMarker
import com.m57.hermescontrol.data.session.groupReadKey
import com.m57.hermescontrol.data.session.hostedRoomGroupKey
import com.m57.hermescontrol.data.session.profileGroupReadKey
import com.m57.hermescontrol.profilelock.ProfileLock
import com.m57.hermescontrol.theme.onSurfaceSubtle
import com.m57.hermescontrol.ui.bots.BotsUiState
import com.m57.hermescontrol.ui.bots.BotsViewModel
import com.m57.hermescontrol.ui.bots.DisbandGroupDialog
import com.m57.hermescontrol.ui.bots.GroupLeadingIcon
import com.m57.hermescontrol.ui.bots.SectionError
import com.m57.hermescontrol.ui.bots.connectionOwner
import com.m57.hermescontrol.ui.common.ActionSheet
import com.m57.hermescontrol.ui.common.SheetHeader
import com.m57.hermescontrol.ui.common.SheetRow
import com.m57.hermescontrol.ui.common.TonalCard
import com.m57.hermescontrol.ui.common.TonalDefaults
import com.m57.hermescontrol.ui.common.TonalDivider
import com.m57.hermescontrol.ui.common.TonalSectionLabel
import com.m57.hermescontrol.ui.common.rememberHapticClick

/** Fork (homie): one group row on home; [roomId] is set for a room hosted by the gateway. */
internal data class HomeGroup(
    val name: String,
    val memberCount: Int,
    val lastActivity: Double,
    val roomId: String? = null,
    /** Profile that serves the room, and the newest entry of its log. */
    val profile: String? = null,
    val latestSeq: Long? = null,
    /** Synced messages of a profile group; a room keeps its log on the gateway. */
    val log: List<GroupChatSyncLogEntry> = emptyList(),
) {
    val key: String get() = if (roomId != null) hostedRoomGroupKey(roomId) else "group_$name"

    /** What [GroupReadMarker] files this group under. */
    val readKey: String get() = if (roomId != null) hostedRoomGroupKey(roomId) else profileGroupReadKey(name)
}

/** Both kinds of group open as a chat; a hosted room keeps its own log, so it is addressed by id, not by name. */
internal fun HomeGroup.chatKey(): NavKey? =
    when {
        roomId != null -> HostedRoomsKey(roomId = roomId, asChat = true)
        memberCount > 0 -> GroupChatKey(name)
        else -> null
    }

/** Profile groups and hosted rooms as one list, latest activity (epoch seconds) first. */
internal fun BotsUiState.homeGroups(): List<HomeGroup> {
    val groups = allGroups.map { HomeGroup(it.name, it.members.size, it.lastActivity / 1000.0, log = it.log) }
    val rooms =
        activeHostedRooms.map {
            HomeGroup(
                name = it.name,
                memberCount = it.members.size,
                lastActivity = it.updatedAt ?: it.createdAt ?: 0.0,
                roomId = it.roomId,
                profile = it.profile,
                latestSeq = it.latestSeq,
            )
        }
    return (rooms + groups).sortedWith(compareByDescending<HomeGroup> { it.lastActivity }.thenBy { it.name })
}

/** Fork (homie): the group chats below the bots, behind a hairline header that folds them away. */
@Composable
internal fun HomeGroupsSection(
    groups: List<HomeGroup>,
    unread: Map<String, HomeGroupUnread>,
    error: String?,
    expanded: Boolean,
    onToggle: () -> Unit,
    canDeleteHosted: Boolean,
    viewModel: BotsViewModel,
) {
    val haptic = rememberHapticClick()
    val appContext = LocalContext.current.applicationContext
    var menuFor by remember { mutableStateOf<HomeGroup?>(null) }
    var deleting by remember { mutableStateOf<HomeGroup?>(null) }

    menuFor?.let { group ->
        HomeGroupContextMenu(
            group = group,
            canDelete = group.roomId == null || canDeleteHosted,
            hasUnread = (unread[group.key]?.count ?: 0) > 0,
            onDismiss = { menuFor = null },
            onOpen = { openHomeGroup(group) },
            onMarkRead = {
                val scope = AuthManager.currentDataScope()
                if (scope != null && scope.connectionOwner() == viewModel.uiState.value.connectionOwner) {
                    unread[group.key]?.let {
                        GroupReadMarker.shared(appContext).markRead(scope.groupReadKey(group.readKey), it.upTo)
                    }
                }
            },
            onDelete = { deleting = group },
        )
    }
    deleting?.let { group ->
        DisbandGroupDialog(
            groupName = group.name,
            onDismiss = { deleting = null },
            onConfirm = {
                val sameConnection =
                    AuthManager.currentDataScope()?.connectionOwner() == viewModel.uiState.value.connectionOwner
                if (sameConnection && !ProfileLock.isLocked) {
                    if (group.roomId != null) {
                        viewModel.disbandHostedRoom(group.roomId) { deleting = null }
                    } else {
                        viewModel.disbandGroupChat(group.name) { deleting = null }
                    }
                }
            },
        )
    }

    Column(Modifier.fillMaxWidth().padding(top = 8.dp).testTag("home_groups")) {
        HomeGroupsHeader(expanded) {
            haptic()
            onToggle()
        }
        if (expanded) {
            // A failed refresh keeps the last known rooms and says so above them.
            if (error != null) SectionError(error, viewModel::refreshHostedRooms)
            if (groups.isNotEmpty()) {
                TonalCard {
                    groups.forEachIndexed { index, group ->
                        key(group.key) {
                            if (index > 0) TonalDivider()
                            HomeGroupRow(
                                group = group,
                                unreadMessages = unread[group.key]?.count ?: 0,
                                onClick = {
                                    haptic()
                                    openHomeGroup(group)
                                },
                                onLongClick = {
                                    haptic()
                                    menuFor = group
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeGroupsHeader(
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    val title = stringResource(R.string.group_list_title)
    val action =
        stringResource(
            if (expanded) R.string.sessions_project_group_collapse else R.string.sessions_project_group_expand,
            title,
        )
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClickLabel = action, onClick = onToggle)
                .heightIn(min = 48.dp)
                .testTag("home_groups_toggle"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The label brings 6dp below itself for a card; the same above centers it on the line.
        TonalSectionLabel(title, Modifier.padding(top = 6.dp))
        TonalDivider(Modifier.weight(1f).padding(horizontal = 12.dp))
        Icon(
            imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
            contentDescription = null,
            modifier = Modifier.padding(end = 4.dp).size(20.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Same measures as a bot row, so both lists line up. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeGroupRow(
    group: HomeGroup,
    unreadMessages: Int,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val stamp = formatBotTime(group.lastActivity)
    val hasUnread = unreadMessages > 0
    val unreadLabel = stringResource(R.string.bots_status_unread)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .combinedClickable(
                    role = Role.Button,
                    onClick = onClick,
                    onLongClickLabel = stringResource(R.string.profiles_more_options),
                    onLongClick = onLongClick,
                ).semantics { if (hasUnread) stateDescription = unreadLabel }
                .testTag("home_${group.key}")
                .padding(start = 12.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(HomeBotRowAvatarSlot), contentAlignment = Alignment.Center) {
            GroupLeadingIcon(hosted = group.roomId != null)
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                text = group.name,
                color = scheme.onSurface,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                fontWeight = if (hasUnread) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.bots_group_members_count, group.memberCount),
                color = scheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                maxLines = 1,
            )
        }
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (stamp.isNotEmpty()) {
                Text(
                    text = stamp,
                    color = if (hasUnread) scheme.primary else scheme.onSurfaceSubtle,
                    style = TonalDefaults.Meta,
                    maxLines = 1,
                )
            }
            HomeUnreadBadge(unreadMessages)
        }
    }
}

/** Long-press sheet of a group row, built like [HomeBotContextMenu]. */
@Composable
private fun HomeGroupContextMenu(
    group: HomeGroup,
    canDelete: Boolean,
    hasUnread: Boolean,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onMarkRead: () -> Unit,
    onDelete: () -> Unit,
) {
    ActionSheet(onDismiss = onDismiss, modifier = Modifier.testTag("home_group_menu")) {
        SheetHeader(title = group.name, onClose = onDismiss)
        SheetRow(
            label = stringResource(R.string.action_progress_open_chat),
            icon = Icons.AutoMirrored.Filled.Chat,
            onClick = {
                onDismiss()
                onOpen()
            },
            modifier = Modifier.testTag("home_group_menu_open"),
        )
        SheetRow(
            label = stringResource(R.string.cron_inbox_action_mark_read),
            icon = Icons.Filled.MarkChatRead,
            enabled = hasUnread,
            onClick = {
                onDismiss()
                onMarkRead()
            },
            modifier = Modifier.testTag("home_group_menu_mark_read"),
        )
        // An older gateway can host rooms without being able to delete them.
        if (canDelete) {
            TonalDivider()
            SheetRow(
                label = stringResource(R.string.action_delete),
                icon = Icons.Filled.Delete,
                destructive = true,
                onClick = {
                    onDismiss()
                    onDelete()
                },
                modifier = Modifier.testTag("home_group_menu_delete"),
            )
        }
    }
}

private fun openHomeGroup(group: HomeGroup) {
    if (!ProfileLock.isLocked) group.chatKey()?.let(NavigationController::navigateTo)
}
