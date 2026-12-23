package com.m57.hermescontrol.ui.home

import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.BotSettingsKey
import com.m57.hermescontrol.BotSettingsPage
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.R
import com.m57.hermescontrol.applock.DropdownMenu
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.ui.bots.BotsViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Entries of the long-press menu on a home bot row. */
internal enum class HomeBotMenuAction { NEW_SESSION, SESSIONS, ROUTINES, PROFILE, PIN, HIDE }

/**
 * Fork (homie): long-press menu on a home bot row. Navigation entries act on the pressed bot,
 * Pin/Hide are local, on-device list preferences.
 */
@Composable
internal fun HomeBotContextMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    isPinned: Boolean,
    isHidden: Boolean,
    onAction: (HomeBotMenuAction) -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier.widthIn(min = 220.dp, max = 280.dp).testTag("home_bot_menu"),
        shape = MaterialTheme.shapes.large,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        @Composable
        fun item(
            action: HomeBotMenuAction,
            label: Int,
            icon: ImageVector,
        ) = DropdownMenuItem(
            text = { Text(stringResource(label)) },
            leadingIcon = { Icon(icon, contentDescription = null) },
            onClick = {
                onDismiss()
                onAction(action)
            },
            modifier = Modifier.testTag("home_bot_menu_${action.name.lowercase()}"),
        )
        item(HomeBotMenuAction.NEW_SESSION, R.string.home_bot_menu_new_session, Icons.Filled.AddComment)
        item(HomeBotMenuAction.SESSIONS, R.string.home_bot_menu_sessions, Icons.AutoMirrored.Filled.Chat)
        item(HomeBotMenuAction.ROUTINES, R.string.home_bot_menu_routines, Icons.Outlined.Schedule)
        item(HomeBotMenuAction.PROFILE, R.string.home_bot_menu_profile, Icons.Outlined.AccountCircle)
        HorizontalDivider(modifier = Modifier.widthIn(max = 280.dp))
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
            HomeBotMenuAction.NEW_SESSION -> NavigationController.openNewChat(returnToList = true, scope = owner)
            HomeBotMenuAction.SESSIONS ->
                NavigationController.navigateTo(BotSettingsKey(owner.inMemoryKey(), BotSettingsPage.CHATS))
            HomeBotMenuAction.ROUTINES ->
                NavigationController.navigateTo(BotSettingsKey(owner.inMemoryKey(), BotSettingsPage.ROUTINES))
            HomeBotMenuAction.PROFILE ->
                NavigationController.navigateTo(BotSettingsKey(owner.inMemoryKey(), BotSettingsPage.OVERVIEW))
            HomeBotMenuAction.PIN, HomeBotMenuAction.HIDE -> Unit
        }
    }
}
