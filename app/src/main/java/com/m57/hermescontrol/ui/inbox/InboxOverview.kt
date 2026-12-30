package com.m57.hermescontrol.ui.inbox

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.data.ws.CronInboxBadgeStore
import com.m57.hermescontrol.data.ws.CronInboxProfile
import com.m57.hermescontrol.data.ws.HomeCronInboxStore
import com.m57.hermescontrol.theme.AppDesign
import com.m57.hermescontrol.theme.LocalAppDesign
import com.m57.hermescontrol.theme.LocalSpacing
import com.m57.hermescontrol.ui.bots.BotsViewModel
import com.m57.hermescontrol.ui.bots.connectionOwner
import com.m57.hermescontrol.ui.common.BotAvatar
import com.m57.hermescontrol.ui.common.CountBadge
import com.m57.hermescontrol.ui.common.EmptyState
import com.m57.hermescontrol.ui.common.ErrorState
import com.m57.hermescontrol.ui.common.HermesScaffold
import com.m57.hermescontrol.ui.common.NavIcon
import com.m57.hermescontrol.ui.common.SheetRow
import com.m57.hermescontrol.ui.common.SkeletonListState
import com.m57.hermescontrol.ui.common.ToastEffect
import com.m57.hermescontrol.ui.common.TonalCardGroup
import com.m57.hermescontrol.ui.common.rememberHapticClick
import com.m57.hermescontrol.ui.common.resolvedBotAvatar
import com.m57.hermescontrol.ui.cron.rememberInboxAttention
import com.m57.hermescontrol.ui.home.HomeBotAvatar
import com.m57.hermescontrol.ui.home.HomeCronInboxRefresh
import com.m57.hermescontrol.ui.home.HomeInboxDot
import com.m57.hermescontrol.ui.home.homeInboxUnread
import com.m57.hermescontrol.ui.home.openBotInbox
import com.m57.hermescontrol.ui.orbit.OrbitGroup
import com.m57.hermescontrol.ui.orbit.OrbitRow
import com.m57.hermescontrol.ui.orbit.OrbitSectionHead
import com.m57.hermescontrol.ui.orbit.OrbitTag
import kotlinx.coroutines.Job

/** Default bot first, like on home; the others by name, so a row never moves under the finger. */
internal fun inboxProfileOrder(profiles: List<ProfileInfo>): List<ProfileInfo> =
    profiles.sortedWith(
        compareByDescending<ProfileInfo> { it.is_default == true }.thenBy { it.effectiveTitle.lowercase() },
    )

/**
 * Fork (homie): the inbox behind the top-left home button. Lists every profile, hidden ones too: the
 * dot on home counts them all, so each one has to be reachable here.
 */
@Composable
fun InboxOverviewContent(
    viewModel: BotsViewModel = viewModel { BotsViewModel() },
    onBack: () -> Unit = { NavigationController.goBack() },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val dataScope by AuthManager.dataScopeFlow.collectAsStateWithLifecycle()
    val homeInbox by HomeCronInboxStore.state.collectAsStateWithLifecycle()
    val activeInbox by CronInboxBadgeStore.state.collectAsStateWithLifecycle()
    val profiles =
        remember(state.profiles, state.connectionOwner, dataScope) {
            state.profiles
                .takeIf { state.connectionOwner == dataScope?.connectionOwner() }
                .orEmpty()
                .let(::inboxProfileOrder)
        }
    val unread =
        remember(profiles, dataScope, homeInbox, activeInbox) {
            homeInboxUnread(profiles, dataScope, homeInbox, activeInbox)
        }
    val inboxProfiles = remember(state.profiles) { state.profiles.map { CronInboxProfile(it.name, it.effectiveTitle) } }
    HomeCronInboxRefresh(state.connectionOwner, inboxProfiles)
    val waiting =
        rememberInboxAttention(dataScope)
            ?.items
            .orEmpty()
            .groupingBy { it.profile.name }
            .eachCount()
    ToastEffect(toastMessage = state.toastMessage, onClearToast = viewModel::clearToast)

    val scope = rememberCoroutineScope()
    val haptic = rememberHapticClick()
    val openError = stringResource(R.string.bots_open_profile_failed)
    val unreadLabel = stringResource(R.string.bots_status_unread)
    var opening by remember { mutableStateOf<Job?>(null) }

    HermesScaffold(
        title = { Text(stringResource(R.string.cron_inbox_title)) },
        navigationIcon = NavIcon.Back { onBack() },
    ) {
        val error = state.errorMessage
        when {
            profiles.isNotEmpty() && LocalAppDesign.current == AppDesign.ORBIT -> {
                // Orbit: „Alle Profile" heading plus grouped rows with a status subtitle,
                // an open-count tag or the unread dot on the right.
                val needsYou = stringResource(R.string.orbit_inbox_needs_you)
                val quiet = stringResource(R.string.orbit_inbox_quiet)
                Column(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 32.dp),
                ) {
                    OrbitSectionHead(title = stringResource(R.string.orbit_inbox_all_profiles))
                    OrbitGroup(modifier = Modifier.testTag("inbox_overview")) {
                        profiles.forEachIndexed { index, profile ->
                            val hasUnread = profile.name in unread
                            val open = waiting[profile.name] ?: 0
                            val rowTest =
                                Modifier
                                    .semantics { if (hasUnread) stateDescription = unreadLabel }
                                    .testTag("inbox_profile_${profile.name}")
                            OrbitRow(
                                title = profile.effectiveTitle,
                                subtitle = if (open > 0 || hasUnread) needsYou else quiet,
                                modifier = rowTest,
                                divider = index < profiles.lastIndex,
                                leading = {
                                    BotAvatar(
                                        name = profile.effectiveTitle,
                                        avatar =
                                            profile
                                                .resolvedBotAvatar(
                                                    state.avatarDataUrls,
                                                )?.copy(shape = "circle"),
                                        mobileIcon = state.iconFor(profile.name),
                                        defaultLogo = state.usesDefaultLogo(profile.name),
                                        size = 38.dp,
                                        showPresence = false,
                                        animateImage = false,
                                        backgroundColor = MaterialTheme.colorScheme.surfaceContainer,
                                    )
                                },
                                onClick = {
                                    if (opening?.isActive != true) {
                                        haptic()
                                        opening =
                                            openBotInbox(scope, viewModel, profile, openError)
                                    }
                                },
                                end = {
                                    if (open > 0) {
                                        OrbitTag(stringResource(R.string.orbit_inbox_open_count, open))
                                    } else if (hasUnread) {
                                        HomeInboxDot()
                                    }
                                },
                            )
                        }
                    }
                }
            }

            profiles.isNotEmpty() -> {
                Column(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(LocalSpacing.current.lg),
                ) {
                    TonalCardGroup(
                        modifier = Modifier.testTag("inbox_overview"),
                        rows =
                            profiles.map { profile ->
                                {
                                    val hasUnread = profile.name in unread
                                    SheetRow(
                                        label = profile.effectiveTitle,
                                        onClick = {
                                            if (opening?.isActive != true) {
                                                haptic()
                                                opening =
                                                    openBotInbox(scope, viewModel, profile, openError)
                                            }
                                        },
                                        modifier =
                                            Modifier
                                                .semantics { if (hasUnread) stateDescription = unreadLabel }
                                                .testTag("inbox_profile_${profile.name}"),
                                        leading = {
                                            HomeBotAvatar(
                                                profile = profile,
                                                avatar = profile.resolvedBotAvatar(state.avatarDataUrls),
                                                mobileIcon = state.iconFor(profile.name),
                                                motion = null,
                                            )
                                        },
                                        // Open requests are counted; unread results only get a dot.
                                        trailing = {
                                            val open = waiting[profile.name] ?: 0
                                            if (open > 0) {
                                                CountBadge(open)
                                            } else if (hasUnread) {
                                                HomeInboxDot()
                                            }
                                        },
                                    )
                                }
                            },
                    )
                }
            }

            state.isLoading -> {
                SkeletonListState()
            }

            error != null -> {
                ErrorState(message = error, onRetry = { viewModel.loadBots() })
            }

            else -> {
                EmptyState(icon = Icons.Outlined.Inbox, title = stringResource(R.string.bots_empty_title))
            }
        }
    }
}
