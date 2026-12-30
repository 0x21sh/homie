package com.m57.hermescontrol.ui.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.Badge
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.InboxMessagesScreen
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.data.ws.CronInboxBadgeState
import com.m57.hermescontrol.data.ws.HomeCronInboxState
import com.m57.hermescontrol.theme.AppDesign
import com.m57.hermescontrol.theme.LocalAppDesign
import com.m57.hermescontrol.ui.bots.BotsViewModel
import com.m57.hermescontrol.ui.bots.connectionOwner
import com.m57.hermescontrol.ui.common.ActionSheet
import com.m57.hermescontrol.ui.common.SheetHeader
import com.m57.hermescontrol.ui.common.SheetRow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Fork (homie): unread inbox deliveries per profile, from the gateway's `inbox.list`. The session list
 * omits `model_config`, so only that call knows which cron runs carry the `cron_inbox` marker. The active
 * profile reads the live badge store, so reading an item clears its badge without waiting for a poll.
 */
internal fun homeInboxUnread(
    profiles: List<ProfileInfo>,
    scope: DataScope?,
    home: HomeCronInboxState,
    active: CronInboxBadgeState,
): Map<String, Int> {
    if (scope == null) return emptyMap()
    val counts = home.profilesFor(scope.connectionOwner()).associate { it.name to it.unreadCount }
    val activeName = activeHomeProfile(profiles, scope.activeProfileId)?.name
    val hasLiveCount = active.supported && active.scope == scope
    return profiles
        .associate { profile ->
            val live = hasLiveCount && profile.name == activeName
            profile.name to if (live) active.unreadCountFor(scope) else counts[profile.name] ?: 0
        }.filterValues { it > 0 }
}

/** Dot for unread inbox messages, without a number, in the colour of [HomeUnreadBadge]. */
@Composable
internal fun HomeInboxDot(modifier: Modifier = Modifier) {
    Badge(
        modifier = modifier.size(10.dp).testTag("home_inbox_dot"),
        containerColor = MaterialTheme.colorScheme.primary,
    )
}

/** Top-left inbox button of home; the dot says that any profile has unread messages, without a count. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HomeInboxButton(
    hasUnread: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val title = stringResource(R.string.cron_inbox_title)
    val unreadLabel = stringResource(R.string.bots_status_unread)
    val menuLabel = stringResource(R.string.home_inbox_menu_open)
    val scheme = MaterialTheme.colorScheme
    val classic = LocalAppDesign.current == AppDesign.CLASSIC
    Box(contentAlignment = Alignment.TopEnd) {
        Box(
            modifier =
                Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .then(
                        if (classic) {
                            Modifier.background(scheme.surfaceContainerHigh)
                        } else {
                            Modifier
                        },
                    ).combinedClickable(
                        role = Role.Button,
                        onClick = onClick,
                        onLongClickLabel = menuLabel,
                        onLongClick = onLongClick,
                    ).semantics {
                        contentDescription = title
                        if (hasUnread) stateDescription = unreadLabel
                    }.testTag("home_inbox_button"),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Inbox, contentDescription = null, tint = scheme.onSurface)
        }
        if (hasUnread) {
            // The canvas-coloured rim keeps the dot apart from the button, as on the hero avatar.
            Box(Modifier.clip(CircleShape).background(scheme.background).padding(2.dp)) {
                HomeInboxDot()
            }
        }
    }
}

/** Long-press sheet of the home inbox icon: "Alle als gelesen markieren", greyed out without unread. */
@Composable
internal fun HomeInboxMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    hasUnread: Boolean,
    onMarkAllRead: () -> Unit,
) {
    if (!expanded) return
    ActionSheet(onDismiss = onDismiss, modifier = Modifier.testTag("home_inbox_menu")) {
        SheetHeader(title = stringResource(R.string.cron_inbox_title), onClose = onDismiss)
        SheetRow(
            label = stringResource(R.string.home_bot_menu_mark_all_read),
            icon = Icons.Filled.MarkEmailRead,
            enabled = hasUnread,
            onClick = {
                onDismiss()
                onMarkAllRead()
            },
            modifier = Modifier.testTag("home_inbox_menu_mark_all_read"),
        )
    }
}

/** Opens the inbox of [profile]; the messages page always shows the active profile, so select it first. */
internal fun openBotInbox(
    scope: CoroutineScope,
    viewModel: BotsViewModel,
    profile: ProfileInfo,
    openError: String,
): Job =
    scope.launch {
        val current = AuthManager.currentDataScope()
        val alreadyActive =
            current != null &&
                current.activeProfileId == profile.name &&
                current.connectionOwner() == viewModel.uiState.value.connectionOwner
        if (alreadyActive || viewModel.selectBot(profile) != null) {
            NavigationController.navigateTo(InboxMessagesScreen)
        } else {
            viewModel.showToast(openError)
        }
    }
