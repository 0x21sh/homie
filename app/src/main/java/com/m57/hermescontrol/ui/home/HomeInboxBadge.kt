package com.m57.hermescontrol.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Badge
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.CronInboxScreen
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.data.ws.CronInboxBadgeState
import com.m57.hermescontrol.data.ws.HomeCronInboxState
import com.m57.hermescontrol.ui.bots.BotsViewModel
import com.m57.hermescontrol.ui.bots.connectionOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Fork (homie): unread inbox deliveries per profile, from the gateway's `inbox.list`. The session list
 * omits `model_config`, so only that call knows which cron runs carry the `cron_inbox` marker. The active
 * profile reads the drawer's live count, so reading an item clears its badge without waiting for a poll.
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

/** The drawer's inbox badge with its own 48 dp tap target. */
@Composable
internal fun HomeInboxBadge(
    profileName: String,
    unread: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (unread <= 0) return
    val title = stringResource(R.string.cron_inbox_title)
    val description = title + ", " + pluralStringResource(R.plurals.cron_inbox_unread_count, unread, unread)
    Box(
        modifier =
            modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClickLabel = title, onClick = onClick)
                .semantics { contentDescription = description }
                .testTag("home_inbox_badge_$profileName"),
        contentAlignment = Alignment.Center,
    ) {
        Badge(Modifier.clearAndSetSemantics {}) {
            Text(if (unread > 99) "99+" else unread.toString())
        }
    }
}

/** Opens the inbox of [profile]; the inbox screen always shows the active profile, so select it first. */
internal fun openBotInbox(
    scope: CoroutineScope,
    viewModel: BotsViewModel,
    profile: ProfileInfo,
    openError: String,
) {
    scope.launch {
        val current = AuthManager.currentDataScope()
        val alreadyActive =
            current != null &&
                current.activeProfileId == profile.name &&
                current.connectionOwner() == viewModel.uiState.value.connectionOwner
        if (alreadyActive || viewModel.selectBot(profile) != null) {
            NavigationController.navigateTo(CronInboxScreen)
        } else {
            viewModel.showToast(openError)
        }
    }
}
