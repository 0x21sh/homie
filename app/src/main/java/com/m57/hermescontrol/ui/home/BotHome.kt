package com.m57.hermescontrol.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.m57.hermescontrol.HostedRoomsKey
import com.m57.hermescontrol.InboxOverviewScreen
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.local.HomeChatPreviewDisplay
import com.m57.hermescontrol.data.local.HomeLayout
import com.m57.hermescontrol.data.local.HomeLayoutStore
import com.m57.hermescontrol.data.local.homeRowPreviewText
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.data.ws.ChangeEventHub
import com.m57.hermescontrol.data.ws.ConnectionStatus
import com.m57.hermescontrol.data.ws.CronInboxBadgeStore
import com.m57.hermescontrol.data.ws.CronInboxProfile
import com.m57.hermescontrol.data.ws.HermesWsClient
import com.m57.hermescontrol.data.ws.HomeCronInboxStore
import com.m57.hermescontrol.share.ShareInbox
import com.m57.hermescontrol.theme.AppDesign
import com.m57.hermescontrol.theme.LocalAppDesign
import com.m57.hermescontrol.theme.OrbitColors
import com.m57.hermescontrol.ui.activity.ActivityScreenContent
import com.m57.hermescontrol.ui.bots.BotsUiState
import com.m57.hermescontrol.ui.bots.BotsViewModel
import com.m57.hermescontrol.ui.bots.CreateBotDialog
import com.m57.hermescontrol.ui.bots.connectionOwner
import com.m57.hermescontrol.ui.bots.group.components.PeerJoinNoticeDialog
import com.m57.hermescontrol.ui.bots.openBotChat
import com.m57.hermescontrol.ui.common.BotAvatar
import com.m57.hermescontrol.ui.common.ComposerFocusRequest
import com.m57.hermescontrol.ui.common.EmptyState
import com.m57.hermescontrol.ui.common.ErrorState
import com.m57.hermescontrol.ui.common.HapticBackHandler
import com.m57.hermescontrol.ui.common.HoodieBotLogo
import com.m57.hermescontrol.ui.common.LoadingState
import com.m57.hermescontrol.ui.common.ToastEffect
import com.m57.hermescontrol.ui.common.TonalCard
import com.m57.hermescontrol.ui.common.TonalDefaults
import com.m57.hermescontrol.ui.common.TonalDivider
import com.m57.hermescontrol.ui.common.mostRecentBotSession
import com.m57.hermescontrol.ui.common.resolvedBotAvatar
import com.m57.hermescontrol.ui.cron.rememberInboxAttention
import com.m57.hermescontrol.ui.inbox.InboxOverviewContent
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import com.m57.hermescontrol.ui.common.ExpressiveTextButton as TextButton

/**
 * Bot home in the Grok × Gemini standard: floating top chrome, the 84dp default bot in the
 * centre, a list of the other bots with one status indicator each, the group chats below and a
 * floating dock with the always visible chat search. The layout lives in `GrokGeminiHome.kt`.
 */
@Composable
fun BotHome(
    modifier: Modifier = Modifier,
    viewModel: BotsViewModel = viewModel { BotsViewModel() },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val dataScope by AuthManager.dataScopeFlow.collectAsStateWithLifecycle()
    val connectionOwner = dataScope?.connectionOwner()
    var searchText by rememberSaveable(connectionOwner?.inMemoryKey()) { mutableStateOf("") }
    val choosingShareBot = ShareInbox.pending != null && ShareInbox.destination == null
    val searchQuery = if (choosingShareBot) "" else searchText.trim()
    var openingSearchResult by remember { mutableStateOf(false) }
    var showCreate by remember(state.connectionOwner) { mutableStateOf(false) }
    var showAppsSheet by remember { mutableStateOf(false) }
    var showNewMessage by remember { mutableStateOf(false) }
    var creatingGroup by remember(state.connectionOwner) { mutableStateOf(false) }
    var groupsExpanded by rememberSaveable { mutableStateOf(true) }
    val scope = rememberCoroutineScope()
    val openError = stringResource(R.string.bots_open_profile_failed)
    val markInboxReadError = stringResource(R.string.home_inbox_mark_all_read_failed)
    ToastEffect(toastMessage = state.toastMessage, onClearToast = viewModel::clearToast)
    val avatarMotion = rememberHomeBotAvatarMotion()
    val center =
        state.profiles.firstOrNull { it.is_default == true }
            ?: state.profiles.firstOrNull { it.name.equals("default", ignoreCase = true) }
            ?: state.profiles.firstOrNull()
    val others =
        state.displayProfiles.filter { profile ->
            profile.name != center?.name
        }
    val appDesign = LocalAppDesign.current
    val orbit = appDesign == AppDesign.ORBIT
    var orbitTab by rememberSaveable { mutableStateOf(OrbitTab.AGENTS) }
    var orbitSearchActive by rememberSaveable { mutableStateOf(false) }
    // Fork (homie): "Layout der Startseite" (Darstellung); minimal lists the default bot as the first row.
    val homeLayout by HomeLayoutStore.layout.collectAsStateWithLifecycle()
    val minimalLayout = choosingShareBot || homeLayout == HomeLayout.MINIMAL
    val listedBots = if (minimalLayout) listOfNotNull(center) + others else others
    val profilesOnHome =
        remember(center, others) {
            listOfNotNull(center) + others
        }
    val homeGroups = remember(state.profiles, state.hostedRooms) { state.homeGroups() }
    val connection by HermesWsClient.connectionStatus.collectAsStateWithLifecycle()
    val connected = connection == ConnectionStatus.CONNECTED
    val errorsVisible = rememberHomeErrorsVisible(connected)
    // Without a connection the notice above the list says so; the raw transport error adds nothing.
    val groupsError = state.hostedRoomsError.takeIf { errorsVisible && connected }
    val showGroups =
        !choosingShareBot &&
            state.connectionOwner == connectionOwner &&
            (homeGroups.isNotEmpty() || groupsError != null)
    val botStatuses = rememberHomeBotStatuses(state.connectionOwner, profilesOnHome)
    val groupUnread =
        rememberHomeGroupUnread(
            rosterOwner = state.connectionOwner,
            groups = if (showGroups) homeGroups else emptyList(),
            pageLimit = state.hostedCapabilities?.maxLogLimit ?: GROUP_LOG_PAGE,
        )
    val homeInbox by HomeCronInboxStore.state.collectAsStateWithLifecycle()
    val activeInbox by CronInboxBadgeStore.state.collectAsStateWithLifecycle()
    // Every profile counts here, also hidden ones without a row of their own on home.
    val anyInboxUnread =
        remember(state.profiles, dataScope, homeInbox, activeInbox) {
            homeInboxUnread(state.profiles, dataScope, homeInbox, activeInbox).isNotEmpty()
        }
    val workingBots = botStatuses.working
    val ringAngle = rememberHomeBotRingAngle(avatarMotion, workingBots.isNotEmpty())
    val centerIsWorking = center != null && center.name in workingBots
    val centerUnreadChats = center?.let { botStatuses.unreadChats[it.name] } ?: 0
    val centerWaitingChats = center?.let { botStatuses.waitingChats[it.name] } ?: 0
    val botMenuLabel = stringResource(R.string.home_bot_menu_open)
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.loadBots() }
    LaunchedEffect(viewModel) {
        ChangeEventHub.groupsChanged.collect { viewModel.refreshHostedRooms() }
    }

    if (showCreate) {
        CreateBotDialog(
            state = state,
            onDismiss = {
                viewModel.dismissCreateBot()
                showCreate = false
            },
            onCreate = { name, title, description, color, imageUrl, icon ->
                viewModel.createBot(name, title, description, color, imageUrl, icon) {
                    showCreate = false
                }
            },
        )
    }

    if (showAppsSheet) HomeAppsSheet(onDismiss = { showAppsSheet = false })
    if (showNewMessage && profilesOnHome.isNotEmpty()) {
        HomeNewMessageSheet(
            profiles = profilesOnHome,
            avatarFor = { it.resolvedBotAvatar(state.avatarDataUrls) },
            iconFor = { state.iconFor(it.name) },
            onPick = { profile ->
                showNewMessage = false
                openBot(
                    scope,
                    viewModel,
                    profile,
                    openError,
                    focusComposer = true,
                    newChat = true,
                )
            },
            onDismiss = { showNewMessage = false },
            existingGroupNames = remember(state.hostedRooms) { state.activeHostedRooms.map { it.name } },
            creatingGroup = creatingGroup,
            remoteBotSource = remember(state.hostedCapabilities) { viewModel.remoteBotSource() },
            allowGroupChat = state.canCreateHostedRooms,
            seatableProfiles = state.hostedCapabilities?.seatableProfiles?.toSet(),
            onCreateGroup = { name, members, remoteBots ->
                if (!creatingGroup && state.connectionOwner == connectionOwner) {
                    creatingGroup = true
                    viewModel.createHostedRoom(name, members, remoteBots, { creatingGroup = false }) { roomId ->
                        creatingGroup = false
                        groupsExpanded = true
                        // Closed in the meantime: the user moved on, so do not pull them into the room.
                        // A Bot that did not join is told first; the notice opens the room.
                        if (showNewMessage && roomId != null && viewModel.uiState.value.peerJoinFailure == null) {
                            NavigationController.navigateTo(HostedRoomsKey(roomId = roomId))
                        }
                        showNewMessage = false
                    }
                }
            },
        )
    }
    state.peerJoinFailure?.let { notice ->
        PeerJoinNoticeDialog(
            notice = notice,
            onDismiss = viewModel::dismissPeerJoinFailure,
            onOpenGroup = { roomId ->
                viewModel.dismissPeerJoinFailure()
                NavigationController.navigateTo(HostedRoomsKey(roomId = roomId))
            },
        )
    }
    if (orbit) {
        val inboxProfiles =
            remember(state.profiles) {
                state.profiles.map { CronInboxProfile(it.name, it.effectiveTitle) }
            }
        val attention = rememberInboxAttention(dataScope)
        val inboxBadge = anyInboxUnread || !attention?.items.isNullOrEmpty()
        val activityBadge = !attention?.items.isNullOrEmpty()
        Column(
            modifier =
                modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .imePadding(),
        ) {
            HomeCronInboxRefresh(state.connectionOwner, inboxProfiles)
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (orbitTab) {
                    OrbitTab.AGENTS -> {
                        Column(Modifier.fillMaxSize().statusBarsPadding()) {
                            if (choosingShareBot) {
                                ShareHomeBanner(onCancel = ShareInbox::discardPending)
                            }
                            OrbitTopBar(
                                searchActive = orbitSearchActive,
                                onSearchActiveChange = { active ->
                                    orbitSearchActive = active
                                    if (!active) searchText = ""
                                },
                                hasHiddenBots = state.hasHiddenBots,
                                showHidden = state.showHidden,
                                onToggleHidden = viewModel::toggleShowHidden,
                                onCreate = { showCreate = true },
                            )
                            if (orbitSearchActive) {
                                OrbitFindField(query = searchText, onQueryChange = { searchText = it })
                            }
                            if (searchQuery.isNotEmpty()) {
                                HomeSearchBlock(
                                    searchScope = dataScope,
                                    state = state,
                                    connectionOwner = connectionOwner,
                                    searchQuery = searchQuery,
                                    viewModel = viewModel,
                                    openingSearchResult = openingSearchResult,
                                    onOpeningChange = { openingSearchResult = it },
                                    modifier = Modifier.weight(1f).fillMaxWidth(),
                                )
                            } else {
                                if (!minimalLayout && center != null) {
                                    val centerAvatar = center.resolvedBotAvatar(state.avatarDataUrls)
                                    val centerImageUrl = centerAvatar?.image_url?.takeIf { it.isNotBlank() }
                                    val centerIcon = state.iconFor(center.name)
                                    OrbitHeroSection(
                                        state =
                                            HomeHeroState(
                                                title = center.effectiveTitle,
                                                isWorking = centerIsWorking,
                                                waitingChats = centerWaitingChats,
                                                unreadChats = centerUnreadChats,
                                                statusText =
                                                    homeHeroStatusText(
                                                        isWorking = centerIsWorking,
                                                        waitingChats = centerWaitingChats,
                                                        unreadChats = centerUnreadChats,
                                                        description =
                                                            center.effectiveDescription
                                                                .takeIf {
                                                                    it.isNotBlank() &&
                                                                        !it.equals(
                                                                            center.effectiveTitle,
                                                                            ignoreCase = true,
                                                                        )
                                                                },
                                                    ),
                                            ),
                                        menuLabel = botMenuLabel,
                                        liveDescription =
                                            stringResource(
                                                R.string.orbit_live_with,
                                                center.effectiveTitle,
                                            ),
                                        onClick = { openBot(scope, viewModel, center, openError) },
                                        onLiveCall = {
                                            openBotTarget(
                                                scope,
                                                viewModel,
                                                center,
                                                openError,
                                                HomeBotMenuAction.LIVE_CALL,
                                            )
                                        },
                                        menu = { expanded, onDismiss ->
                                            HomeBotMenu(
                                                expanded = expanded,
                                                onDismiss = onDismiss,
                                                profile = center,
                                                state = state,
                                                viewModel = viewModel,
                                                hasUnread = centerUnreadChats > 0 || centerWaitingChats > 0,
                                            )
                                        },
                                        avatar = {
                                            if (centerAvatar != null && centerImageUrl != null) {
                                                BotAvatar(
                                                    name = center.effectiveTitle,
                                                    avatar = centerAvatar.copy(shape = "circle"),
                                                    size = HomeHeroSize,
                                                    showPresence = false,
                                                    animateImage = false,
                                                    backgroundColor = OrbitColors.HeroBackground,
                                                )
                                            } else if (center.name !in state.avatarResolved) {
                                                Spacer(Modifier.size(HomeHeroSize))
                                            } else if (centerIcon != null) {
                                                BotAvatar(
                                                    name = center.effectiveTitle,
                                                    avatar = centerAvatar?.copy(shape = "circle"),
                                                    size = HomeHeroSize,
                                                    showPresence = false,
                                                    mobileIcon = centerIcon,
                                                    mobileIconDescription = center.effectiveTitle,
                                                    animateImage = false,
                                                    packIconSize = homePackIconSize(HomeHeroSize),
                                                    backgroundColor = OrbitColors.HeroBackground,
                                                )
                                            } else {
                                                HoodieBotLogo(
                                                    size = HomeHeroSize,
                                                    contentDescription =
                                                        stringResource(R.string.bots_default_logo_description),
                                                )
                                            }
                                        },
                                    )
                                }

                                val error = state.errorMessage
                                when {
                                    state.profiles.isEmpty() &&
                                        (state.isLoading || (error != null && !errorsVisible)) -> {
                                        LoadingState(modifier = Modifier.weight(1f))
                                    }

                                    state.profiles.isEmpty() && error != null -> {
                                        ErrorState(
                                            error,
                                            onRetry = { viewModel.loadBots(isRefresh = true) },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }

                                    state.profiles.isEmpty() -> {
                                        EmptyState(
                                            stringResource(R.string.bots_empty_title),
                                            modifier = Modifier.weight(1f),
                                        )
                                    }

                                    else -> {
                                        Box(Modifier.weight(1f).fillMaxWidth()) {
                                            LazyColumn(
                                                modifier = Modifier.fillMaxSize(),
                                                contentPadding =
                                                    PaddingValues(
                                                        start = 16.dp,
                                                        top = 8.dp,
                                                        end = 16.dp,
                                                        bottom = 16.dp,
                                                    ),
                                            ) {
                                                if (errorsVisible && !connected) {
                                                    item(key = "connection") {
                                                        HomeConnectionNotice(
                                                            connection,
                                                            onReconnect = HermesWsClient::connect,
                                                        )
                                                    }
                                                }
                                                if (listedBots.isNotEmpty()) {
                                                    item(key = "bots") {
                                                        Column(Modifier.testTag("home_bot_list")) {
                                                            OrbitAgentsHeader(
                                                                title =
                                                                    stringResource(
                                                                        if (minimalLayout) {
                                                                            R.string.home_all_bots
                                                                        } else {
                                                                            R.string.orbit_agents_section
                                                                        },
                                                                    ),
                                                                showCompose =
                                                                    !choosingShareBot && profilesOnHome.isNotEmpty(),
                                                                onNewMessage = { showNewMessage = true },
                                                            )
                                                            TonalCard {
                                                                listedBots.forEachIndexed { index, profile ->
                                                                    key(profile.name) {
                                                                        if (index > 0) TonalDivider()
                                                                        OrbitBotListRow(
                                                                            profile = profile,
                                                                            state = state,
                                                                            viewModel = viewModel,
                                                                            avatarMotion = avatarMotion,
                                                                            statuses = botStatuses,
                                                                            ringAngle = ringAngle,
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                                if (showGroups) {
                                                    item(key = "groups") {
                                                        HomeGroupsSection(
                                                            groups = homeGroups,
                                                            unread = groupUnread,
                                                            error = groupsError,
                                                            expanded = groupsExpanded,
                                                            onToggle = { groupsExpanded = !groupsExpanded },
                                                            canDeleteHosted = state.canDisbandHostedRooms,
                                                            disbandingRoomIds = state.disbandingRoomIds,
                                                            viewModel = viewModel,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    OrbitTab.ACTIVITY -> {
                        ActivityScreenContent(onBack = { orbitTab = OrbitTab.AGENTS })
                    }

                    OrbitTab.INBOX -> {
                        InboxOverviewContent(onBack = { orbitTab = OrbitTab.AGENTS })
                    }

                    OrbitTab.APPS -> {
                        Box(Modifier.fillMaxSize().statusBarsPadding()) {
                            HomeAppsContent(
                                onDismiss = { orbitTab = OrbitTab.AGENTS },
                                modifier = Modifier.fillMaxSize().testTag("orbit_apps_tab"),
                            )
                        }
                    }
                }
            }
            OrbitBottomNav(
                selected = orbitTab,
                inboxBadge = inboxBadge,
                activityBadge = activityBadge,
                onSelect = { orbitTab = it },
                modifier = Modifier.navigationBarsPadding(),
            )
        }
        HapticBackHandler(enabled = orbitTab != OrbitTab.AGENTS) { orbitTab = OrbitTab.AGENTS }
    } else {
        Column(
            modifier =
                modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding(),
        ) {
            val inboxProfiles =
                remember(state.profiles) {
                    state.profiles.map { CronInboxProfile(it.name, it.effectiveTitle) }
                }
            HomeCronInboxRefresh(state.connectionOwner, inboxProfiles)
            if (choosingShareBot) {
                ShareHomeBanner(onCancel = ShareInbox::discardPending)
            }
            val attention = rememberInboxAttention(dataScope)
            HomeTopChrome(
                state =
                    HomeTopChromeState(
                        inboxUnread = anyInboxUnread || !attention?.items.isNullOrEmpty(),
                        hasHiddenBots = state.hasHiddenBots,
                        showHidden = state.showHidden,
                    ),
                onInboxClick = { NavigationController.navigateTo(InboxOverviewScreen) },
                onMarkAllInboxRead = { markHomeInboxRead(viewModel, inboxProfiles, markInboxReadError) },
                hasInboxUnreadToMark = anyInboxUnread,
                onToggleHidden = viewModel::toggleShowHidden,
                onCreate = { showCreate = true },
            )
            if (searchQuery.isNotEmpty()) {
                HomeSearchBlock(
                    searchScope = dataScope,
                    state = state,
                    connectionOwner = connectionOwner,
                    searchQuery = searchQuery,
                    viewModel = viewModel,
                    openingSearchResult = openingSearchResult,
                    onOpeningChange = { openingSearchResult = it },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            } else {
                if (!minimalLayout && center != null) {
                    val centerAvatar = center.resolvedBotAvatar(state.avatarDataUrls)
                    val centerImageUrl = centerAvatar?.image_url?.takeIf { it.isNotBlank() }
                    val centerIcon = state.iconFor(center.name)
                    HomeHeroSection(
                        state =
                            HomeHeroState(
                                title = center.effectiveTitle,
                                isWorking = centerIsWorking,
                                waitingChats = centerWaitingChats,
                                unreadChats = centerUnreadChats,
                                statusText =
                                    homeHeroStatusText(
                                        isWorking = centerIsWorking,
                                        waitingChats = centerWaitingChats,
                                        unreadChats = centerUnreadChats,
                                        description =
                                            center.effectiveDescription
                                                .takeIf {
                                                    it.isNotBlank() &&
                                                        !it.equals(center.effectiveTitle, ignoreCase = true)
                                                },
                                    ),
                            ),
                        ringAngle = ringAngle,
                        menuLabel = botMenuLabel,
                        onClick = { openBot(scope, viewModel, center, openError) },
                        menu = { expanded, onDismiss ->
                            HomeBotMenu(
                                expanded = expanded,
                                onDismiss = onDismiss,
                                profile = center,
                                state = state,
                                viewModel = viewModel,
                                hasUnread = centerUnreadChats > 0 || centerWaitingChats > 0,
                            )
                        },
                        avatar = {
                            if (centerAvatar != null && centerImageUrl != null) {
                                BotAvatar(
                                    name = center.effectiveTitle,
                                    // Match the round default avatar even if the stored shape differs.
                                    avatar = centerAvatar.copy(shape = "circle"),
                                    size = HomeHeroSize,
                                    showPresence = false,
                                    animateImage = false,
                                    backgroundColor = MaterialTheme.colorScheme.background,
                                )
                            } else if (center.name !in state.avatarResolved) {
                                // Photo lookup still running: stay empty rather than flash the stock icon.
                                Spacer(Modifier.size(HomeHeroSize))
                            } else if (centerIcon != null) {
                                // The bot's chosen pack icon wins over the stock hoodie, like in the bot rows.
                                BotAvatar(
                                    name = center.effectiveTitle,
                                    avatar = centerAvatar?.copy(shape = "circle"),
                                    size = HomeHeroSize,
                                    showPresence = false,
                                    mobileIcon = centerIcon,
                                    mobileIconDescription = center.effectiveTitle,
                                    animateImage = false,
                                    packIconSize = homePackIconSize(HomeHeroSize),
                                    backgroundColor = MaterialTheme.colorScheme.background,
                                )
                            } else {
                                HoodieBotLogo(
                                    size = HomeHeroSize,
                                    contentDescription = stringResource(R.string.bots_default_logo_description),
                                )
                            }
                        },
                    )
                }

                val error = state.errorMessage
                when {
                    state.profiles.isEmpty() && (state.isLoading || (error != null && !errorsVisible)) -> {
                        LoadingState(modifier = Modifier.weight(1f))
                    }

                    state.profiles.isEmpty() && error != null -> {
                        ErrorState(
                            error,
                            onRetry = { viewModel.loadBots(isRefresh = true) },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    state.profiles.isEmpty() -> {
                        EmptyState(stringResource(R.string.bots_empty_title), modifier = Modifier.weight(1f))
                    }

                    else -> {
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding =
                                    PaddingValues(
                                        start = 16.dp,
                                        // Without the hero the list would stick to the buttons above.
                                        top = if (minimalLayout) 16.dp else 0.dp,
                                        end = 16.dp,
                                        bottom = 16.dp,
                                    ),
                            ) {
                                if (errorsVisible && !connected) {
                                    item(key = "connection") {
                                        HomeConnectionNotice(connection, onReconnect = HermesWsClient::connect)
                                    }
                                }
                                if (listedBots.isNotEmpty()) {
                                    item(key = "bots") {
                                        Column(Modifier.testTag("home_bot_list")) {
                                            HomeListSectionLabel(
                                                stringResource(
                                                    if (minimalLayout) {
                                                        R.string.home_all_bots
                                                    } else {
                                                        R.string.home_more_bots
                                                    },
                                                ),
                                            )
                                            TonalCard {
                                                listedBots.forEachIndexed { index, profile ->
                                                    key(profile.name) {
                                                        if (index > 0) TonalDivider()
                                                        HomeBotListRow(
                                                            profile = profile,
                                                            state = state,
                                                            viewModel = viewModel,
                                                            avatarMotion = avatarMotion,
                                                            statuses = botStatuses,
                                                            ringAngle = ringAngle,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                // Shared content goes to one bot, not to a group chat.
                                if (showGroups) {
                                    item(key = "groups") {
                                        HomeGroupsSection(
                                            groups = homeGroups,
                                            unread = groupUnread,
                                            error = groupsError,
                                            expanded = groupsExpanded,
                                            onToggle = { groupsExpanded = !groupsExpanded },
                                            canDeleteHosted = state.canDisbandHostedRooms,
                                            disbandingRoomIds = state.disbandingRoomIds,
                                            viewModel = viewModel,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HomeDock(
                state =
                    HomeDockState(
                        searchQuery = searchText,
                        searchEnabled = !choosingShareBot,
                        canCompose = !choosingShareBot && profilesOnHome.isNotEmpty(),
                    ),
                searchFocus = null,
                onSearchChange = { searchText = it },
                onAppsClick = { showAppsSheet = true },
                composeButton = {
                    HomeNewMessageButton(
                        onClick = {
                            showNewMessage = true
                        },
                    )
                },
            )
        }
    }
}

/**
 * Fork (homie): the roster entry of the globally active profile ([AuthManager] data scope);
 * the server's "default" alias maps onto the default profile.
 */
internal fun activeHomeProfile(
    profiles: List<ProfileInfo>,
    activeProfileId: String?,
): ProfileInfo? {
    if (activeProfileId == null) return null
    return profiles.firstOrNull { it.name == activeProfileId }
        ?: if (activeProfileId == AuthManager.DEFAULT_PROFILE_ID) {
            profiles.firstOrNull { it.is_default == true }
        } else {
            null
        }
}

/** One bot of the home list with its tap target, avatar and long-press menu. */
@Composable
private fun HomeBotListRow(
    profile: ProfileInfo,
    state: BotsUiState,
    viewModel: BotsViewModel,
    avatarMotion: androidx.compose.animation.core.InfiniteTransition?,
    statuses: HomeBotStatus,
    ringAngle: State<Float>?,
) {
    val scope = rememberCoroutineScope()
    val openError = stringResource(R.string.bots_open_profile_failed)
    val menuLabel = stringResource(R.string.home_bot_menu_open)
    val recentSession = profile.mostRecentBotSession()
    // Fork (homie): "Chat-Vorschau auf der Startseite" (Darstellung) switches this line off.
    val previewEnabled by HomeChatPreviewDisplay.visible
        .collectAsStateWithLifecycle()
    val sharing = ShareInbox.pending != null && ShareInbox.destination == null
    val preview =
        if (sharing) {
            stringResource(R.string.action_progress_open_chat)
        } else {
            homeRowPreviewText(previewEnabled, recentSession?.preview, profile.effectiveDescription)
        }
    val clock = if (sharing) "" else formatBotTime(recentSession?.lastActivity ?: 0.0)
    val avatar = profile.resolvedBotAvatar(state.avatarDataUrls)
    val mobileIcon = state.iconFor(profile.name)
    val waitingChats = statuses.waitingChats[profile.name] ?: 0
    val unreadChats = statuses.unreadChats[profile.name] ?: 0
    HomeBotRow(
        state =
            HomeBotRowState(
                title = profile.effectiveTitle,
                preview = preview,
                clock = clock,
                isWorking = profile.name in statuses.working,
                waitingChats = waitingChats,
                unreadChats = unreadChats,
            ),
        menuLabel = menuLabel,
        ringAngle = ringAngle,
        avatar = {
            // Photo lookup running: keep the slot empty instead of flashing the pack icon.
            if (profile.name in state.avatarResolved) {
                if (profile.is_default == true && mobileIcon == null && avatar?.image_url.isNullOrBlank()) {
                    // Same stock logo as the large picture; only the minimal layout lists the default bot.
                    HoodieBotLogo(
                        size = HomeBotRowAvatarSize,
                        contentDescription = stringResource(R.string.bots_default_logo_description),
                    )
                } else {
                    HomeBotAvatar(
                        profile = profile,
                        avatar = avatar,
                        mobileIcon = mobileIcon,
                        motion = avatarMotion,
                    )
                }
            }
        },
        onClick = { openBot(scope, viewModel, profile, openError) },
        menu = { expanded, onDismiss ->
            HomeBotMenu(
                expanded = expanded,
                onDismiss = onDismiss,
                profile = profile,
                state = state,
                viewModel = viewModel,
                hasUnread = unreadChats > 0 || waitingChats > 0,
            )
        },
    )
}

internal fun openBot(
    scope: kotlinx.coroutines.CoroutineScope,
    viewModel: BotsViewModel,
    profile: ProfileInfo,
    openError: String,
    focusComposer: Boolean = false,
    newChat: Boolean = false,
) {
    // Fork (homie): the new-message picker opens the chat ready to type; armed right before navigating.
    val openChat = { owner: com.m57.hermescontrol.data.local.DataScope ->
        if (focusComposer) ComposerFocusRequest.request()
        // Fork (homie): the pencil always starts a fresh chat; a bot tap resumes its last one.
        if (newChat) {
            NavigationController.openNewChat(returnToList = true, scope = owner)
        } else {
            openBotChat(owner, profile)
        }
    }
    val current = AuthManager.currentDataScope()
    val activeName = current?.activeProfileId
    val isDefaultActive =
        activeName == profile.name ||
            (profile.is_default == true && activeName == AuthManager.DEFAULT_PROFILE_ID)
    if (current != null &&
        current.connectionOwner() == viewModel.uiState.value.connectionOwner &&
        isDefaultActive
    ) {
        // Same bot is already selected: skip the suspend profile switch and open the chat at once.
        openChat(current)
        // Shared content waits for a bot: tapping one here is the pick, no dialog needed.
        if (current == AuthManager.currentDataScope()) ShareInbox.addressTo(current)
        return
    }
    scope.launch {
        val owner = viewModel.selectBot(profile)
        if (owner == null) {
            viewModel.showToast(openError)
            return@launch
        }
        openChat(owner)
        // Shared content waits for a bot: tapping one here is the pick, no dialog needed.
        if (owner == AuthManager.currentDataScope()) ShareInbox.addressTo(owner)
    }
}

/** Shared chat search results of the Grok × Gemini and Orbit home layouts. */
@Composable
private fun HomeSearchBlock(
    searchScope: DataScope?,
    state: BotsUiState,
    connectionOwner: DataScope?,
    searchQuery: String,
    viewModel: BotsViewModel,
    openingSearchResult: Boolean,
    onOpeningChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val searchableBots =
        state.profiles
            .takeIf { state.connectionOwner == connectionOwner }
            .orEmpty()
            .associateBy { it.name }
    if (searchableBots.isEmpty() && state.isLoading) {
        LoadingState(modifier = modifier)
    } else {
        val scope = rememberCoroutineScope()
        val focusManager = LocalFocusManager.current
        val openError = stringResource(R.string.bots_open_profile_failed)
        HomeChatSearch(
            scope = searchScope,
            profiles = searchableBots.mapValues { it.value.effectiveTitle },
            query = searchQuery,
            onOpenChat = { profileName, sessionId ->
                val profile = searchableBots[profileName]
                if (!openingSearchResult && profile != null) {
                    focusManager.clearFocus()
                    onOpeningChange(true)
                    scope.launch {
                        try {
                            if (AuthManager.currentDataScope() != searchScope) return@launch
                            val owner = viewModel.selectBot(profile)
                            if (owner == null || owner.connectionOwner() != connectionOwner) {
                                viewModel.showToast(openError)
                            } else {
                                NavigationController.openChatSession(sessionId, scope = owner)
                            }
                        } finally {
                            onOpeningChange(false)
                        }
                    }
                }
            },
            modifier = modifier,
        )
    }
}

/** Shown on the home screen while shared content waits for a bot; the bots below are the choices. */
@Composable
private fun ShareHomeBanner(onCancel: () -> Unit) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .clip(TonalDefaults.CardShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
                .padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                stringResource(R.string.share_choose_bot),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
                stringResource(R.string.share_open_as_draft),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        TextButton(onClick = onCancel) { Text(stringResource(R.string.action_cancel)) }
    }
}

internal fun formatBotTime(epochSeconds: Double): String {
    if (epochSeconds <= 0.0) return ""
    val zone = ZoneId.systemDefault()
    val dateTime = Instant.ofEpochMilli((epochSeconds * 1000).toLong()).atZone(zone)
    val pattern = if (dateTime.toLocalDate() == LocalDate.now(zone)) "HH:mm" else "dd.MM."
    return dateTime.format(DateTimeFormatter.ofPattern(pattern))
}
