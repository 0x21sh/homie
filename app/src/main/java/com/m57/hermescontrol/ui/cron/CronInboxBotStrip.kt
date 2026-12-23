package com.m57.hermescontrol.ui.cron

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Badge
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.session.ProfileSwitchCoordinator
import com.m57.hermescontrol.data.ws.HomeCronInboxStore
import com.m57.hermescontrol.data.ws.InboxAttentionSnapshot
import com.m57.hermescontrol.data.ws.contract.InboxItem
import com.m57.hermescontrol.ui.bots.BotsViewModel
import com.m57.hermescontrol.ui.bots.connectionOwner
import com.m57.hermescontrol.ui.common.BotAvatar
import com.m57.hermescontrol.ui.common.resolvedBotAvatar
import com.m57.hermescontrol.ui.inbox.InboxFilter
import kotlinx.coroutines.launch

/**
 * Fork (homie): horizontal, swipeable bot bar for the cron inbox. Replaces the former dropdown
 * picker; one pill per bot (avatar + name), the active bot is highlighted, a tap switches to it.
 */
@Composable
internal fun CronInboxBotStrip(dataScope: DataScope?) {
    val homeInbox by HomeCronInboxStore.state.collectAsStateWithLifecycle()
    val profiles = homeInbox.profilesFor(dataScope?.connectionOwner())
    val activeName = dataScope?.activeProfileId
    if (profiles.size < 2 || profiles.none { it.name == activeName }) return
    val botsViewModel: BotsViewModel = viewModel { BotsViewModel() }
    val bots by botsViewModel.uiState.collectAsStateWithLifecycle()
    var switching by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    LaunchedEffect(activeName, profiles.size) {
        val index = profiles.indexOfFirst { it.name == activeName }
        if (index >= 0) listState.animateScrollToItem(index)
    }
    LazyRow(
        state = listState,
        modifier = Modifier.fillMaxWidth().testTag("cron_inbox_bot_strip"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(profiles, key = { it.name }) { profile ->
            val info = bots.profiles.firstOrNull { it.name == profile.name }
            val selected = (switching ?: activeName) == profile.name
            val colors = MaterialTheme.colorScheme
            Surface(
                selected = selected,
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
                enabled = switching == null,
                shape = CircleShape,
                color = if (selected) colors.primaryContainer else colors.surfaceContainerHigh,
                contentColor = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                border = if (selected) BorderStroke(1.5.dp, colors.primary) else null,
                modifier =
                    Modifier
                        .testTag("cron_inbox_bot_${profile.name}")
                        .semantics { this.selected = selected },
            ) {
                Row(
                    modifier = Modifier.padding(start = 4.dp, end = 14.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BotAvatar(
                        name = profile.title,
                        avatar = info?.resolvedBotAvatar(bots.avatarDataUrls),
                        size = 32.dp,
                        showPresence = false,
                        mobileIcon = bots.iconFor(profile.name),
                        animateImage = false,
                        contentDescription = null,
                    )
                    Text(
                        text = profile.title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (profile.unreadCount > 0) {
                        Badge {
                            Text(if (profile.unreadCount > 99) "99+" else profile.unreadCount.toString())
                        }
                    }
                }
            }
        }
    }
}

/** Which cron deliveries a filter shows; attention (waiting sessions) is shown for ALL and ACTION. */
internal fun cronInboxItemsFor(
    items: List<InboxItem>,
    filter: InboxFilter,
): List<InboxItem> =
    when (filter) {
        InboxFilter.ALL, InboxFilter.CRON -> items
        InboxFilter.FINISHED -> items.filterNot { it.running }
        InboxFilter.ACTION -> emptyList()
    }

internal fun cronInboxAttentionFor(
    attention: InboxAttentionSnapshot?,
    filter: InboxFilter,
): InboxAttentionSnapshot? = attention.takeIf { filter == InboxFilter.ALL || filter == InboxFilter.ACTION }
