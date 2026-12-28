package com.m57.hermescontrol.ui.bots

import android.app.Application
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.m57.hermescontrol.BotSettingsKey
import com.m57.hermescontrol.BotSettingsPage
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.AgentDisplayName
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.model.SessionInfo
import com.m57.hermescontrol.data.remote.ApiClient
import com.m57.hermescontrol.data.remote.NetworkResult
import com.m57.hermescontrol.data.session.SessionReadMarker
import com.m57.hermescontrol.data.session.isSessionUnread
import com.m57.hermescontrol.share.IncomingShare
import com.m57.hermescontrol.share.ShareInbox
import com.m57.hermescontrol.theme.LocalSpacing
import com.m57.hermescontrol.ui.analytics.AnalyticsScreen
import com.m57.hermescontrol.ui.common.EmptyState
import com.m57.hermescontrol.ui.common.ErrorState
import com.m57.hermescontrol.ui.common.HermesScaffold
import com.m57.hermescontrol.ui.common.LoadingState
import com.m57.hermescontrol.ui.common.NavIcon
import com.m57.hermescontrol.ui.common.ToastEffect
import com.m57.hermescontrol.ui.common.UnreadTimestamp
import com.m57.hermescontrol.ui.common.rememberHapticClick
import com.m57.hermescontrol.ui.common.resolvedBotAvatar
import com.m57.hermescontrol.ui.cron.CronJobsScreen
import com.m57.hermescontrol.ui.cron.CronJobsViewModel
import com.m57.hermescontrol.ui.memory.MemoryScreen
import com.m57.hermescontrol.ui.model.ModelScreen
import com.m57.hermescontrol.ui.profiles.ProfilesScreen
import com.m57.hermescontrol.ui.projects.ProjectsScreen
import com.m57.hermescontrol.ui.sessions.SessionsScreen
import com.m57.hermescontrol.ui.sessions.activityEpochSeconds
import com.m57.hermescontrol.ui.skills.SkillsViewModel
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import com.m57.hermescontrol.ui.common.ExpressiveTextButton as TextButton

private const val SCOPE_FLOW_TIMEOUT_MS = 2_000L

@Composable
internal fun BotSettingsDestination(destination: BotSettingsKey) {
    // Bot settings share the Home/chat shell palette in every preset (redesign phase 1).
    BotSettingsDestinationContent(destination)
}

@Composable
private fun BotSettingsDestinationContent(destination: BotSettingsKey) {
    val dataScope by AuthManager.dataScopeFlow.collectAsStateWithLifecycle()
    val scope = dataScope
    val onBack: () -> Unit = { NavigationController.goBack() }
    var switching by remember { mutableStateOf<BotCarouselSwitch?>(null) }
    var finishedSwitches by remember { mutableIntStateOf(0) }
    // While the carousel switches, route and scope change one after the other; both ends are ours.
    val inScope = scope != null && (scope.inMemoryKey() == destination.scopeKey || switching?.covers(scope) == true)
    if (scope == null || !inScope) {
        val title =
            if (destination.page == BotSettingsPage.CHATS) R.string.bot_settings_chats else R.string.bot_settings_title
        BotSettingsScaffold(title, onBack) {
            ErrorState(message = stringResource(R.string.bot_settings_scope_changed))
        }
        return
    }

    when (destination.page) {
        BotSettingsPage.OVERVIEW -> {
            val botsViewModel: BotsViewModel =
                // Per connection, not per profile: the roster has to survive a swipe to another bot.
                viewModel(viewModelStoreOwner = rememberBotSettingsOwner(scope.connectionOwner())) {
                    BotsViewModel()
                }
            val bots by botsViewModel.uiState.collectAsStateWithLifecycle()
            val names by AgentDisplayName.names.collectAsStateWithLifecycle()
            val bot =
                bots.profiles
                    .firstOrNull { it.name == scope.activeProfileId }
                    ?.takeIf { bots.connectionOwner == scope.connectionOwner() }
            val name =
                bot?.effectiveTitle ?: AgentDisplayName.resolve(scope.connectionProfileId, scope.activeProfileId, names)
            var showEditor by remember(scope) { mutableStateOf(false) }
            val openPage: (BotSettingsPage) -> Unit = {
                if (switching == null && AuthManager.currentDataScope() == scope) {
                    NavigationController.navigateTo(BotSettingsKey(scope.inMemoryKey(), it))
                }
            }
            val coroutineScope = rememberCoroutineScope()
            val switchFailed = stringResource(R.string.bots_open_profile_failed)
            val switchTo: (String) -> Unit = { target ->
                val targetBot = bots.profiles.firstOrNull { it.name == target }
                if (switching == null && targetBot != null) {
                    switching = BotCarouselSwitch(scope, target)
                    coroutineScope.launch {
                        try {
                            // Leaving the page must not separate a committed switch from its route.
                            val selected =
                                withContext(NonCancellable) {
                                    botsViewModel.selectBot(targetBot)?.also {
                                        NavigationController.retargetBotSettings(scope, it)
                                    }
                                }
                            if (selected == null) {
                                botsViewModel.showToast(switchFailed)
                            } else {
                                // The scope flow trails the switch; ending earlier would flash the scope error.
                                withTimeoutOrNull(SCOPE_FLOW_TIMEOUT_MS) {
                                    AuthManager.dataScopeFlow.first { it != scope }
                                }
                            }
                        } finally {
                            switching = null
                            finishedSwitches++
                        }
                    }
                }
            }
            ToastEffect(toastMessage = bots.toastMessage, onClearToast = botsViewModel::clearToast)
            HermesScaffold(
                title = {},
                navigationIcon = NavIcon.Back(onBack),
                actions = {
                    // Keyed, so an open delete confirmation never carries over to another bot.
                    key(bot?.name) {
                        BotProfileActions(
                            name = name,
                            onDelete = bot?.let { b -> { botsViewModel.deleteBot(b.name) { onBack() } } },
                        )
                    }
                },
            ) {
                val items =
                    remember(bots, bot == null, scope.activeProfileId, name) {
                        if (bot == null) {
                            listOf(BotCarouselItem(scope.activeProfileId, name, avatar = null, icon = null))
                        } else {
                            bots.carouselProfiles(scope.activeProfileId).map {
                                BotCarouselItem(
                                    name = it.name,
                                    title = it.effectiveTitle,
                                    avatar = it.resolvedBotAvatar(bots.avatarDataUrls),
                                    icon = bots.iconFor(it.name),
                                    defaultLogo = bots.usesDefaultLogo(it.name),
                                )
                            }
                        }
                    }
                BotProfileOverview(
                    onOpenPage = openPage,
                    header = {
                        BotProfileCarousel(
                            items = items,
                            activeName = scope.activeProfileId,
                            switching = switching != null,
                            finishedSwitches = finishedSwitches,
                            onSelect = switchTo,
                            onEdit = bot?.let { { showEditor = true } },
                        )
                    },
                )
            }
            if (showEditor && bot != null) {
                BotEditorDialogs(bot, botsViewModel, onDismiss = { showEditor = false })
            }
        }

        BotSettingsPage.PROFILE -> {
            ProfilesScreen(
                onBack = onBack,
                profileName = scope.activeProfileId,
                onProfileRenamed = { from, to -> NavigationController.retargetBotSettings(from, to) },
                onProfileDeleted = {
                    from,
                    to,
                    ->
                    NavigationController.retargetBotSettings(from, to, closeProfile = true)
                },
            )
        }

        BotSettingsPage.HISTORY -> {
            SessionsScreen(onBack = onBack)
        }

        BotSettingsPage.GROUPS -> {
            GroupListScreen(scope = scope, onBack = onBack, botName = scope.activeProfileId)
        }

        BotSettingsPage.MODEL -> {
            ModelScreen(onBack = onBack)
        }

        BotSettingsPage.SPEECH -> {
            SpeechProvidersScreen(onBack = onBack)
        }

        BotSettingsPage.MEMORY -> {
            MemoryScreen(onBack = onBack)
        }

        BotSettingsPage.PROJECTS -> {
            ProjectsScreen(onBack = onBack)
        }

        BotSettingsPage.ANALYTICS -> {
            AnalyticsScreen(onBack = onBack)
        }

        BotSettingsPage.PROVIDER_MENU -> {
            BotProfileProviderMenu(
                onOpenPage = { page -> NavigationController.navigateTo(destination.copy(page = page)) },
                onBack = onBack,
            )
        }

        BotSettingsPage.PROFILE_MENU -> {
            BotProfileProfileMenu(
                onOpenPage = { page -> NavigationController.navigateTo(destination.copy(page = page)) },
                onBack = onBack,
            )
        }

        BotSettingsPage.CHATS -> {
            BotRecentChats(scope = scope, onBack = onBack, onOpenHistory = {
                NavigationController.navigateTo(destination.copy(page = BotSettingsPage.HISTORY))
            })
        }

        BotSettingsPage.ROUTINES -> {
            val application = LocalContext.current.applicationContext as Application
            val routines: CronJobsViewModel =
                viewModel(viewModelStoreOwner = rememberBotSettingsOwner(scope)) {
                    CronJobsViewModel(application, ApiClient.hermesApiForScope(scope))
                }
            CronJobsScreen(viewModel = routines, onBack = onBack, routinesOnly = true)
        }

        BotSettingsPage.SKILLS -> {
            val application = LocalContext.current.applicationContext as Application
            val skills: SkillsViewModel =
                viewModel(viewModelStoreOwner = rememberBotSettingsOwner(scope)) {
                    SkillsViewModel(application, ApiClient.hermesApiForScope(scope))
                }
            val request = stringResource(R.string.skill_request_draft)
            BotSkillsPage(viewModel = skills, onBack = onBack, onRequest = {
                if (AuthManager.currentDataScope() == scope) {
                    ShareInbox.offer(IncomingShare(text = request))
                    ShareInbox.addressTo(scope)
                    NavigationController.openNewChat(returnToList = true, scope = scope)
                }
            })
        }
    }
}

@Composable
private fun rememberBotSettingsOwner(scope: DataScope): ViewModelStoreOwner {
    val owner =
        remember(scope) {
            object : ViewModelStoreOwner {
                override val viewModelStore = ViewModelStore()
            }
        }
    DisposableEffect(owner) {
        onDispose { owner.viewModelStore.clear() }
    }
    return owner
}

@Composable
internal fun BotSettingsScaffold(
    @StringRes title: Int,
    onBack: () -> Unit,
    content: @Composable () -> Unit,
) {
    HermesScaffold(
        title = { Text(stringResource(title)) },
        navigationIcon = NavIcon.Back(onBack),
    ) {
        content()
    }
}

@Composable
private fun BotRecentChats(
    scope: DataScope,
    onBack: () -> Unit,
    onOpenHistory: () -> Unit,
) {
    var refresh by remember { mutableIntStateOf(0) }
    val result by rememberRecentBotChats(scope, refresh)
    val localReads by SessionReadMarker.shared.localReads.collectAsStateWithLifecycle()
    HermesScaffold(
        title = { Text(stringResource(R.string.bot_settings_chats)) },
        navigationIcon = NavIcon.Back(onBack),
        actions = { TextButton(onClick = onOpenHistory) { Text(stringResource(R.string.screen_history)) } },
    ) {
        when (val loaded = result) {
            null -> {
                LoadingState()
            }

            is NetworkResult.Failure -> {
                ErrorState(message = loaded.error.message, onRetry = { refresh++ })
            }

            is NetworkResult.Success -> {
                val sessions = loaded.data
                if (sessions.isEmpty()) {
                    EmptyState(
                        title = stringResource(R.string.history_empty_title),
                        subtitle = stringResource(R.string.history_empty_desc),
                        icon = Icons.AutoMirrored.Filled.Chat,
                    )
                } else {
                    val spacing = LocalSpacing.current
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(spacing.md),
                    ) {
                        items(sessions, key = { it.id }) { session ->
                            BotRecentChatRow(session, isUnread = isSessionUnread(session, localReads[session.id])) {
                                if (AuthManager.currentDataScope() == scope) {
                                    NavigationController.openChatSession(session.id, scope = scope)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BotRecentChatRow(
    session: SessionInfo,
    isUnread: Boolean,
    onClick: () -> Unit,
) {
    val preview = session.preview?.takeIf { it.isNotBlank() }
    val title = session.botChatTitle
    val unreadDescription = stringResource(R.string.bots_status_unread)
    val haptic = rememberHapticClick()
    ListItem(
        onClick = {
            haptic()
            onClick()
        },
        content = {
            Text(
                session.botChatLabel(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        supportingContent =
            preview?.takeIf { title != null && it != title }?.let { text ->
                { Text(text, maxLines = 2, overflow = TextOverflow.Ellipsis) }
            },
        leadingContent = { Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null) },
        trailingContent = {
            session.activityEpochSeconds()?.let { timestamp ->
                val zone = ZoneId.systemDefault()
                val time = Instant.ofEpochMilli((timestamp * 1000).toLong()).atZone(zone)
                val pattern = if (time.toLocalDate() == LocalDate.now(zone)) "HH:mm" else "dd.MM. HH:mm"
                val stamp = time.format(DateTimeFormatter.ofPattern(pattern))
                UnreadTimestamp(
                    timestamp = stamp,
                    unread = isUnread,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.semantics { if (isUnread) stateDescription = unreadDescription },
                )
            }
        },
    )
}
