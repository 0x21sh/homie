package com.m57.hermescontrol.ui.inbox

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.session.ProfileSwitchCoordinator
import com.m57.hermescontrol.data.ws.CronInboxBadgeStore
import com.m57.hermescontrol.data.ws.CronInboxProfile
import com.m57.hermescontrol.data.ws.HomeCronInboxStore
import com.m57.hermescontrol.profilelock.ProfileLock
import com.m57.hermescontrol.ui.bots.BotsViewModel
import com.m57.hermescontrol.ui.bots.connectionOwner
import com.m57.hermescontrol.ui.common.BotAvatar
import com.m57.hermescontrol.ui.common.CountBadge
import com.m57.hermescontrol.ui.common.resolvedBotAvatar
import com.m57.hermescontrol.ui.home.HomeCronInboxRefresh
import com.m57.hermescontrol.ui.home.homeInboxUnread
import kotlinx.coroutines.launch

/**
 * Fork (homie): which agent's inbox is open, as a horizontal pill bar above the triage tabs.
 * One pill per profile (avatar + name), the active one highlighted; a tap
 * switches the active profile and the existing dataScope effect reloads the inbox. No dropdown.
 * Shown with a single agent too, so the agent context of the inbox is always visible.
 */
@Composable
internal fun InboxAgentStrip(dataScope: DataScope?) {
    val homeInbox by HomeCronInboxStore.state.collectAsStateWithLifecycle()
    val botsViewModel: BotsViewModel = viewModel { BotsViewModel() }
    val bots by botsViewModel.uiState.collectAsStateWithLifecycle()
    val lock by ProfileLock.state.collectAsStateWithLifecycle()
    val activeName = dataScope?.activeProfileId
    val profiles =
        agentScopeProfiles(
            cached = homeInbox.profilesFor(dataScope?.connectionOwner()),
            known =
                bots.profiles
                    .filterNot { it.isHidden || it.name in bots.hiddenProfiles }
                    .map { CronInboxProfile(it.name, it.effectiveTitle) },
            activeName = activeName,
        )
    // Always shown, even with a single agent: the inbox must always name whose items it lists.
    if (profiles.isEmpty()) return
    val activeInbox by CronInboxBadgeStore.state.collectAsStateWithLifecycle()
    val unread = homeInboxUnread(bots.profiles, dataScope, homeInbox, activeInbox)
    if (!lock.locked) {
        // Same roster as home, so opening this page never changes which counts home gets.
        val roster = remember(bots.profiles) { bots.profiles.map { CronInboxProfile(it.name, it.effectiveTitle) } }
        HomeCronInboxRefresh(bots.connectionOwner, roster)
    }
    var switching by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    LaunchedEffect(activeName, profiles.size) {
        val index = profiles.indexOfFirst { it.name == activeName }
        if (index >= 0) listState.animateScrollToItem(index)
    }
    LazyRow(
        state = listState,
        modifier = Modifier.fillMaxWidth().testTag("inbox_agent_strip"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(profiles, key = { it.name }) { profile ->
            val info = bots.profiles.firstOrNull { it.name == profile.name }
            val selected = (switching ?: activeName) == profile.name
            InboxAgentPill(
                title = profile.title,
                selected = selected,
                enabled = switching == null && (!lock.locked || selected),
                locked = lock.locked && !selected,
                unread = unread[profile.name] ?: 0,
                onClick = {
                    if (profile.name != activeName && switching == null) {
                        switching = profile.name
                        scope.launch {
                            try {
                                ProfileSwitchCoordinator.switchProfile(profile.name)
                            } finally {
                                switching = null
                            }
                        }
                    }
                },
                modifier = Modifier.testTag("inbox_agent_${profile.name}"),
            ) {
                BotAvatar(
                    name = profile.title,
                    avatar = info?.resolvedBotAvatar(bots.avatarDataUrls),
                    size = 36.dp,
                    showPresence = false,
                    mobileIcon = bots.iconFor(profile.name),
                    defaultLogo = bots.usesDefaultLogo(profile.name),
                    animateImage = false,
                    contentDescription = null,
                )
            }
        }
    }
}

private const val DISABLED_PILL_ALPHA = 0.5f

/** One bot of the strip: 48dp pill with avatar, name, unread count and a lock while the profile lock is on. */
@Composable
internal fun InboxAgentPill(
    title: String,
    selected: Boolean,
    enabled: Boolean,
    locked: Boolean,
    unread: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    avatar: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val name = stringResource(R.string.inbox_agent_pill, title)
    val description =
        if (unread > 0) pluralStringResource(R.plurals.inbox_agent_pill_unread, unread, name, unread) else name
    val lockedLabel = stringResource(R.string.inbox_agent_locked)
    Surface(
        selected = selected,
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = if (selected) colors.primaryContainer else colors.surfaceContainerHigh,
        contentColor = if (selected) colors.onPrimaryContainer else colors.onSurface,
        border = if (selected) BorderStroke(1.5.dp, colors.primary) else null,
        modifier =
            modifier
                .alpha(if (enabled || selected) 1f else DISABLED_PILL_ALPHA)
                .semantics {
                    this.selected = selected
                    contentDescription = description
                    if (locked) stateDescription = lockedLabel
                },
    ) {
        Row(
            modifier = Modifier.heightIn(min = 48.dp).padding(start = 6.dp, end = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            avatar()
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 140.dp),
            )
            if (locked) Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
            CountBadge(unread, containerColor = colors.error, contentColor = colors.onError)
        }
    }
}

/**
 * Pills to show: the cached home roster when present, otherwise the bot
 * list; the active profile is always included so the current inbox never loses its label.
 */
internal fun agentScopeProfiles(
    cached: List<CronInboxProfile>,
    known: List<CronInboxProfile>,
    activeName: String?,
): List<CronInboxProfile> {
    val base = cached.ifEmpty { known }
    if (activeName == null || base.any { it.name == activeName }) return base
    val active = known.firstOrNull { it.name == activeName } ?: CronInboxProfile(activeName, activeName)
    return listOf(active) + base
}
