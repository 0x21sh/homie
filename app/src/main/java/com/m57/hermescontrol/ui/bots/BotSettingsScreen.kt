package com.m57.hermescontrol.ui.bots

import android.app.Application
import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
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
import com.m57.hermescontrol.data.model.BotAvatarMeta
import com.m57.hermescontrol.data.model.BotIcon
import com.m57.hermescontrol.data.model.SessionInfo
import com.m57.hermescontrol.data.remote.ApiClient
import com.m57.hermescontrol.data.remote.NetworkResult
import com.m57.hermescontrol.data.session.SessionReadMarker
import com.m57.hermescontrol.data.session.isSessionUnread
import com.m57.hermescontrol.profilelock.ProfileLock
import com.m57.hermescontrol.theme.HermesControlTheme
import com.m57.hermescontrol.theme.HomeBotTheme
import com.m57.hermescontrol.theme.LocalSpacing
import com.m57.hermescontrol.ui.analytics.AnalyticsScreen
import com.m57.hermescontrol.ui.common.BotAvatar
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
import com.m57.hermescontrol.ui.profiles.ProfilesScreen
import com.m57.hermescontrol.ui.projects.ProjectsScreen
import com.m57.hermescontrol.ui.sessions.SessionsScreen
import com.m57.hermescontrol.ui.sessions.activityEpochSeconds
import com.m57.hermescontrol.ui.settings.SettingsCategoryCard
import com.m57.hermescontrol.ui.settings.SettingsRow
import com.m57.hermescontrol.ui.skills.SkillsViewModel
import com.m57.hermescontrol.ui.webhooks.WebhooksScreen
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
    HomeBotTheme { BotSettingsDestinationContent(destination) }
}

@Composable
private fun BotSettingsDestinationContent(destination: BotSettingsKey) {
    val dataScope by AuthManager.dataScopeFlow.collectAsStateWithLifecycle()
    val lock by ProfileLock.state.collectAsStateWithLifecycle()
    val scope = dataScope
    val onBack: () -> Unit = { NavigationController.goBack() }
    var switching by remember { mutableStateOf<BotCarouselSwitch?>(null) }
    var finishedSwitches by remember { mutableIntStateOf(0) }
    // While the carousel switches, route and scope change one after the other; both ends are ours.
    val inScope = scope != null && (scope.inMemoryKey() == destination.scopeKey || switching?.covers(scope) == true)
    if (scope == null || !inScope || lock.locked) {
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
                if (switching == null && AuthManager.currentDataScope() == scope && !ProfileLock.isLocked) {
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
                drawerGesturesEnabled = false,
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
            ProfilesScreen(onBack = onBack, profileName = scope.activeProfileId)
        }

        BotSettingsPage.HISTORY -> {
            SessionsScreen(onBack = onBack)
        }

        BotSettingsPage.GROUPS -> {
            GroupListScreen(scope = scope, onBack = onBack, botName = scope.activeProfileId)
        }

        BotSettingsPage.AUTOMATION,
        BotSettingsPage.CAPABILITIES,
        BotSettingsPage.KNOWLEDGE,
        BotSettingsPage.LEARNED,
        -> {
            BotSettingsSection(destination.page, onBack) {
                NavigationController.navigateTo(destination.copy(page = it))
            }
        }

        BotSettingsPage.WEBHOOKS -> {
            WebhooksScreen(onBack = onBack)
        }

        BotSettingsPage.TOOLSETS -> {
            BotToolsetsPage(onBack = onBack)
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
            CronJobsScreen(viewModel = routines, onBack = onBack)
        }

        BotSettingsPage.SKILLS -> {
            val application = LocalContext.current.applicationContext as Application
            val skills: SkillsViewModel =
                viewModel(viewModelStoreOwner = rememberBotSettingsOwner(scope)) {
                    SkillsViewModel(application, ApiClient.hermesApiForScope(scope))
                }
            BotSkillsPage(viewModel = skills, onBack = onBack)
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
private fun BotSettingsScaffold(
    @StringRes title: Int,
    onBack: () -> Unit,
    content: @Composable () -> Unit,
) {
    HermesScaffold(
        title = { Text(stringResource(title)) },
        navigationIcon = NavIcon.Back(onBack),
        drawerGesturesEnabled = false,
    ) {
        content()
    }
}

@Composable
private fun BotSettingsOverview(
    name: String,
    avatar: BotAvatarMeta?,
    mobileIcon: BotIcon?,
    onOpenPage: (BotSettingsPage) -> Unit,
    onEdit: (() -> Unit)? = null,
) {
    val spacing = LocalSpacing.current
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(spacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.xl),
    ) {
        Column(
            modifier = Modifier.padding(vertical = spacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            BotAvatar(
                name = name,
                avatar = avatar?.copy(shape = "circle"),
                size = 88.dp,
                showPresence = false,
                mobileIcon = mobileIcon,
            )
            Text(text = name, style = MaterialTheme.typography.headlineSmall)
            if (onEdit != null) {
                // The editor is a bottom sheet, which vibrates itself when it opens.
                TextButton(onClick = onEdit) { Text(stringResource(R.string.bots_edit_title)) }
            }
        }

        BotSettingsLinks(
            links =
                listOf(
                    BotSettingsLink(R.string.bot_settings_profile, Icons.Filled.Person, BotSettingsPage.PROFILE),
                    BotSettingsLink(R.string.bot_settings_chats, Icons.AutoMirrored.Filled.Chat, BotSettingsPage.CHATS),
                    BotSettingsLink(R.string.group_list_title, Icons.Filled.Group, BotSettingsPage.GROUPS),
                    BotSettingsLink(
                        R.string.bot_settings_automation,
                        Icons.Filled.Schedule,
                        BotSettingsPage.AUTOMATION,
                    ),
                    BotSettingsLink(
                        R.string.bot_settings_capabilities,
                        Icons.AutoMirrored.Filled.MenuBook,
                        BotSettingsPage.CAPABILITIES,
                    ),
                    BotSettingsLink(R.string.bot_settings_knowledge, Icons.Filled.Folder, BotSettingsPage.KNOWLEDGE),
                    BotSettingsLink(R.string.bot_settings_usage, Icons.Filled.BarChart, BotSettingsPage.ANALYTICS),
                ),
            onOpenPage = onOpenPage,
        )
    }
}

private data class BotSettingsLink(
    @param:StringRes val label: Int,
    val icon: ImageVector,
    val page: BotSettingsPage,
)

@Composable
private fun BotSettingsSection(
    page: BotSettingsPage,
    onBack: () -> Unit,
    onOpenPage: (BotSettingsPage) -> Unit,
) {
    val (title, links) =
        when (page) {
            BotSettingsPage.AUTOMATION -> {
                R.string.bot_settings_automation to
                    listOf(
                        BotSettingsLink(
                            R.string.bot_settings_routines,
                            Icons.Filled.Schedule,
                            BotSettingsPage.ROUTINES,
                        ),
                        BotSettingsLink(R.string.screen_webhooks, Icons.Filled.Tune, BotSettingsPage.WEBHOOKS),
                    )
            }

            BotSettingsPage.CAPABILITIES -> {
                R.string.bot_settings_capabilities to
                    listOf(
                        BotSettingsLink(
                            R.string.screen_skills,
                            Icons.AutoMirrored.Filled.MenuBook,
                            BotSettingsPage.SKILLS,
                        ),
                        BotSettingsLink(R.string.screen_toolsets, Icons.Filled.Tune, BotSettingsPage.TOOLSETS),
                    )
            }

            BotSettingsPage.LEARNED -> {
                R.string.profile_page_learned to
                    listOf(
                        BotSettingsLink(
                            R.string.screen_skills,
                            Icons.AutoMirrored.Filled.MenuBook,
                            BotSettingsPage.SKILLS,
                        ),
                        BotSettingsLink(
                            R.string.bot_settings_routines,
                            Icons.Filled.Schedule,
                            BotSettingsPage.ROUTINES,
                        ),
                    )
            }

            BotSettingsPage.KNOWLEDGE -> {
                R.string.bot_settings_knowledge to
                    listOf(
                        BotSettingsLink(
                            R.string.screen_memory,
                            Icons.AutoMirrored.Filled.MenuBook,
                            BotSettingsPage.MEMORY,
                        ),
                        BotSettingsLink(R.string.screen_projects, Icons.Filled.Folder, BotSettingsPage.PROJECTS),
                    )
            }

            else -> {
                return
            }
        }
    BotSettingsScaffold(title, onBack) {
        Column(modifier = Modifier.padding(LocalSpacing.current.lg)) {
            BotSettingsLinks(links, onOpenPage)
        }
    }
}

@Composable
private fun BotSettingsLinks(
    links: List<BotSettingsLink>,
    onOpenPage: (BotSettingsPage) -> Unit,
) {
    val haptic = rememberHapticClick()
    SettingsCategoryCard(
        items =
            links.map { link ->
                SettingsRow(icon = link.icon, label = stringResource(link.label)) {
                    haptic()
                    onOpenPage(link.page)
                }
            },
    )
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
        drawerGesturesEnabled = false,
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
                                if (AuthManager.currentDataScope() == scope && !ProfileLock.isLocked) {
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

@Preview(
    name = "Bot Settings",
    widthDp = 360,
    heightDp = 590,
    locale = "de",
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun BotSettingsPreview() {
    HermesControlTheme {
        BotSettingsScaffold(R.string.bot_settings_title, onBack = {}) {
            BotSettingsOverview(
                name = "Jacky",
                avatar = BotAvatarMeta(shape = "circle", color = "#285D77", icon = "smart_toy"),
                mobileIcon = null,
                onOpenPage = {},
            )
        }
    }
}
