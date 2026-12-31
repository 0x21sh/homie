package com.m57.hermescontrol.ui.home

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.MarkChatRead
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.m57.hermescontrol.BotSettingsKey
import com.m57.hermescontrol.BotSettingsPage
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.data.session.UnreadTrackingBaseline
import com.m57.hermescontrol.ui.bots.BotsUiState
import com.m57.hermescontrol.ui.bots.BotsViewModel
import com.m57.hermescontrol.ui.common.ActionSheet
import com.m57.hermescontrol.ui.common.SheetHeader
import com.m57.hermescontrol.ui.common.SheetRow
import com.m57.hermescontrol.ui.common.TonalDivider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Entries of the long-press menu on a home bot row. */
internal enum class HomeBotMenuAction { NEW_SESSION, LIVE_CALL, NEW_GROUP, SESSIONS, MARK_ALL_READ, PROFILE, PIN, HIDE }

/** Fork (homie): the long-press sheet of [profile] with its actions, shared by the big default bot and the rows. */
@Composable
internal fun HomeBotMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    profile: ProfileInfo,
    state: BotsUiState,
    viewModel: BotsViewModel,
    hasUnread: Boolean,
    onNewGroup: ((ProfileInfo) -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    val openError = stringResource(R.string.bots_open_profile_failed)
    val markReadError = stringResource(R.string.home_bot_mark_all_read_failed)
    val appContext = LocalContext.current.applicationContext
    HomeBotContextMenu(
        expanded = expanded,
        onDismiss = onDismiss,
        title = profile.effectiveTitle,
        isPinned = profile.name in state.pinnedProfiles,
        isHidden = profile.isHidden || profile.name in state.hiddenProfiles,
        hasUnread = hasUnread,
        showNewGroup = onNewGroup != null && state.canCreateHostedRooms,
        onAction = { action ->
            when (action) {
                HomeBotMenuAction.PIN -> {
                    viewModel.togglePinned(profile.name)
                }

                HomeBotMenuAction.HIDE -> {
                    viewModel.toggleHidden(profile.name)
                }

                HomeBotMenuAction.MARK_ALL_READ -> {
                    markBotChatsRead(
                        viewModel = viewModel,
                        profile = profile.name,
                        untrackedSince = UnreadTrackingBaseline.since(appContext),
                        failedMessage = markReadError,
                    )
                }

                HomeBotMenuAction.NEW_GROUP -> {
                    onNewGroup?.invoke(profile)
                }

                else -> {
                    openBotTarget(scope, viewModel, profile, openError, action)
                }
            }
        },
    )
}

/**
 * Fork (homie): long-press sheet of a home bot. Navigation entries act on the pressed bot,
 * Pin/Hide are local, on-device list preferences. "Mark all as read" is greyed out without [hasUnread].
 */
@Composable
internal fun HomeBotContextMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    title: String,
    isPinned: Boolean,
    isHidden: Boolean,
    hasUnread: Boolean,
    showNewGroup: Boolean = false,
    onAction: (HomeBotMenuAction) -> Unit,
) {
    if (!expanded) return
    ActionSheet(onDismiss = onDismiss, modifier = Modifier.testTag("home_bot_menu")) {
        @Composable
        fun item(
            action: HomeBotMenuAction,
            label: Int,
            icon: ImageVector,
            enabled: Boolean = true,
        ) = SheetRow(
            label = stringResource(label),
            icon = icon,
            enabled = enabled,
            onClick = {
                onDismiss()
                onAction(action)
            },
            modifier = Modifier.testTag("home_bot_menu_${action.name.lowercase()}"),
        )
        SheetHeader(title = title, onClose = onDismiss)
        // Same menu in every design; only the sheet look follows the active design.
        item(HomeBotMenuAction.LIVE_CALL, R.string.home_bot_menu_call, Icons.Filled.Phone)
        item(HomeBotMenuAction.NEW_SESSION, R.string.home_bot_menu_new_session, Icons.Filled.AddComment)
        if (showNewGroup) {
            item(HomeBotMenuAction.NEW_GROUP, R.string.home_bot_menu_new_group, Icons.Outlined.GroupAdd)
        }
        item(HomeBotMenuAction.SESSIONS, R.string.home_bot_menu_sessions, Icons.AutoMirrored.Filled.Chat)
        item(
            HomeBotMenuAction.MARK_ALL_READ,
            R.string.home_bot_menu_mark_all_read,
            Icons.Filled.MarkChatRead,
            enabled = hasUnread,
        )
        item(HomeBotMenuAction.PROFILE, R.string.home_bot_menu_profile, Icons.Outlined.AccountCircle)
        TonalDivider()
        item(
            HomeBotMenuAction.PIN,
            if (isPinned) R.string.home_bot_menu_unpin else R.string.home_bot_menu_pin,
            if (isPinned) Icons.Outlined.PushPin else Icons.Filled.PushPin,
        )
        item(
            HomeBotMenuAction.HIDE,
            if (isHidden) R.string.home_bot_menu_unhide else R.string.home_bot_menu_hide,
            if (isHidden) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
        )
    }
}

/** Switches to [profile] and opens the screen behind a navigation [action]. */
internal fun openBotTarget(
    scope: CoroutineScope,
    viewModel: BotsViewModel,
    profile: ProfileInfo,
    openError: String,
    action: HomeBotMenuAction,
) {
    scope.launch {
        val owner = viewModel.selectBot(profile)
        if (owner == null) {
            viewModel.showToast(openError)
            return@launch
        }
        when (action) {
            HomeBotMenuAction.NEW_SESSION -> {
                NavigationController.openNewChat(returnToList = true, scope = owner)
            }

            HomeBotMenuAction.LIVE_CALL -> {
                NavigationController.openNewChat(returnToList = true, scope = owner, startLiveCall = true)
            }

            HomeBotMenuAction.SESSIONS -> {
                NavigationController.navigateTo(BotSettingsKey(owner.inMemoryKey(), BotSettingsPage.CHATS))
            }

            HomeBotMenuAction.PROFILE -> {
                NavigationController.navigateTo(BotSettingsKey(owner.inMemoryKey(), BotSettingsPage.OVERVIEW))
            }

            HomeBotMenuAction.MARK_ALL_READ,
            HomeBotMenuAction.PIN,
            HomeBotMenuAction.HIDE,
            HomeBotMenuAction.NEW_GROUP,
            -> {
                Unit
            }
        }
    }
}
