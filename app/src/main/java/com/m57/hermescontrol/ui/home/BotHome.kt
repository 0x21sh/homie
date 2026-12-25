package com.m57.hermescontrol.ui.home

import androidx.compose.animation.core.InfiniteTransition
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.m57.hermescontrol.HostedRoomsKey
import com.m57.hermescontrol.InboxOverviewScreen
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.HomeChatPreviewDisplay
import com.m57.hermescontrol.data.local.homeRowPreviewText
import com.m57.hermescontrol.data.model.BotAvatarMeta
import com.m57.hermescontrol.data.model.BotIcon
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.data.session.UnreadTrackingBaseline
import com.m57.hermescontrol.data.ws.ChangeEventHub
import com.m57.hermescontrol.data.ws.CronInboxBadgeStore
import com.m57.hermescontrol.data.ws.CronInboxProfile
import com.m57.hermescontrol.data.ws.HomeCronInboxStore
import com.m57.hermescontrol.profilelock.ProfileLock
import com.m57.hermescontrol.share.ShareInbox
import com.m57.hermescontrol.theme.LocalCustomAccentActive
import com.m57.hermescontrol.theme.homeBot
import com.m57.hermescontrol.theme.onSurfaceSubtle
import com.m57.hermescontrol.ui.bots.BotsUiState
import com.m57.hermescontrol.ui.bots.BotsViewModel
import com.m57.hermescontrol.ui.bots.CreateBotDialog
import com.m57.hermescontrol.ui.bots.connectionOwner
import com.m57.hermescontrol.ui.bots.openBotChat
import com.m57.hermescontrol.ui.common.BotAvatar
import com.m57.hermescontrol.ui.common.ComposerFocusRequest
import com.m57.hermescontrol.ui.common.DisableDrawerGestures
import com.m57.hermescontrol.ui.common.EmptyState
import com.m57.hermescontrol.ui.common.ErrorState
import com.m57.hermescontrol.ui.common.HermesIconButton
import com.m57.hermescontrol.ui.common.HermesTooltip
import com.m57.hermescontrol.ui.common.HoodieBotLogo
import com.m57.hermescontrol.ui.common.LoadingState
import com.m57.hermescontrol.ui.common.ToastEffect
import com.m57.hermescontrol.ui.common.TonalCard
import com.m57.hermescontrol.ui.common.TonalDefaults
import com.m57.hermescontrol.ui.common.TonalDivider
import com.m57.hermescontrol.ui.common.extractInitials
import com.m57.hermescontrol.ui.common.mostRecentBotSession
import com.m57.hermescontrol.ui.common.rememberHapticClick
import com.m57.hermescontrol.ui.common.resolvedBotAvatar
import com.m57.hermescontrol.ui.profiles.AgentSwitcherMenu
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch
import com.m57.hermescontrol.ui.common.ExpressiveTextButton as TextButton

/**
 * Bot home: the default bot in the center, the other bots underneath,
 * each painted with its assigned icon or its server avatar.
 */
@Composable
fun BotHome(
    modifier: Modifier = Modifier,
    viewModel: BotsViewModel = viewModel { BotsViewModel() },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lockState by ProfileLock.state.collectAsStateWithLifecycle()
    val dataScope by AuthManager.dataScopeFlow.collectAsStateWithLifecycle()
    val connectionOwner = dataScope?.connectionOwner()
    var searchText by rememberSaveable(connectionOwner?.inMemoryKey()) { mutableStateOf("") }
    val choosingShareBot = ShareInbox.pending != null && ShareInbox.destination == null
    val searchQuery = if (choosingShareBot) "" else searchText.trim()
    val focusManager = LocalFocusManager.current
    val haptic = rememberHapticClick()
    var openingSearchResult by remember { mutableStateOf(false) }
    val petPickerState by viewModel.petPickerState.collectAsStateWithLifecycle()
    var showCreate by remember(state.connectionOwner) { mutableStateOf(false) }
    var showAppsSheet by remember { mutableStateOf(false) }
    var showNewMessage by remember { mutableStateOf(false) }
    var creatingGroup by remember(state.connectionOwner) { mutableStateOf(false) }
    var groupsExpanded by rememberSaveable { mutableStateOf(true) }
    val scope = rememberCoroutineScope()
    val openError = stringResource(R.string.bots_open_profile_failed)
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
    val profilesOnHome =
        remember(center, others, lockState) {
            (listOfNotNull(center) + others).filter { ProfileLock.allowsActiveProfile(it.name) }
        }
    val homeGroups = remember(state.profiles, state.hostedRooms) { state.homeGroups() }
    val showGroups =
        !choosingShareBot &&
            !lockState.locked &&
            state.connectionOwner == connectionOwner &&
            (homeGroups.isNotEmpty() || state.hostedRoomsError != null)
    val botStatuses = rememberHomeBotStatuses(state.connectionOwner, profilesOnHome)
    val homeInbox by HomeCronInboxStore.state.collectAsStateWithLifecycle()
    val activeInbox by CronInboxBadgeStore.state.collectAsStateWithLifecycle()
    val inboxUnread =
        remember(profilesOnHome, dataScope, homeInbox, activeInbox, lockState) {
            if (lockState.locked) emptyMap() else homeInboxUnread(profilesOnHome, dataScope, homeInbox, activeInbox)
        }
    // Every profile counts here, also hidden ones without a row of their own on home.
    val anyInboxUnread =
        remember(state.profiles, dataScope, homeInbox, activeInbox) {
            homeInboxUnread(state.profiles, dataScope, homeInbox, activeInbox).isNotEmpty()
        }
    val workingBots = botStatuses.working
    val ringAngle = rememberHomeBotRingAngle(avatarMotion, workingBots.isNotEmpty())
    val centerIsWorking = center != null && center.name in workingBots
    val centerUnreadChats = center?.let { botStatuses.unreadChats[it.name] } ?: 0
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
            petPickerState = petPickerState,
            onLoadPetOptions = viewModel::loadPetAvatarOptions,
            onRequestPetThumb = viewModel::loadPetAvatarThumb,
            onPickPet = { pet, onPicked ->
                viewModel.pickPetAvatar(pet.slug, pet.spritesheetUrl, onPicked)
            },
        )
    }

    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme.homeBot(keepPrimary = LocalCustomAccentActive.current),
    ) {
        if (showAppsSheet) HomeAppsSheet(onDismiss = { showAppsSheet = false })
        if (showNewMessage && profilesOnHome.isNotEmpty()) {
            HomeNewMessageSheet(
                profiles = profilesOnHome,
                avatarFor = { it.resolvedBotAvatar(state.avatarDataUrls) },
                iconFor = { state.iconFor(it.name) },
                onPick = { profile ->
                    haptic()
                    showNewMessage = false
                    openBot(scope, viewModel, profile, openError, focusComposer = true, newChat = true)
                },
                onDismiss = { showNewMessage = false },
                existingGroupNames = remember(state.profiles) { state.allGroups.map { it.name } },
                creatingGroup = creatingGroup,
                onCreateGroup = { name, members ->
                    if (!creatingGroup && !lockState.locked && state.connectionOwner == connectionOwner) {
                        haptic()
                        creatingGroup = true
                        viewModel.createGroupChat(name, members, onFailure = { creatingGroup = false }) { roomId ->
                            creatingGroup = false
                            groupsExpanded = true
                            // Closed in the meantime: the user moved on, so do not pull them into the room.
                            if (showNewMessage && roomId != null) {
                                NavigationController.navigateTo(HostedRoomsKey(roomId = roomId))
                            }
                            showNewMessage = false
                        }
                    }
                },
            )
        }
        Column(
            modifier =
                modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding(),
        ) {
            if (!lockState.locked) {
                val inboxProfiles =
                    remember(state.profiles) {
                        state.profiles.map { CronInboxProfile(it.name, it.effectiveTitle) }
                    }
                HomeCronInboxRefresh(state.connectionOwner, inboxProfiles)
            }
            if (choosingShareBot && !lockState.locked) {
                ShareHomeBanner(onCancel = ShareInbox::discardPending)
            }
            if (searchQuery.isNotEmpty()) {
                val searchScope = dataScope
                val searchableBots =
                    state.profiles
                        .takeIf { state.connectionOwner == connectionOwner }
                        .orEmpty()
                        .filter { ProfileLock.allowsActiveProfile(it.name) }
                        .associateBy { it.name }
                if (searchableBots.isEmpty() && state.isLoading) {
                    LoadingState(modifier = Modifier.weight(1f))
                } else {
                    HomeChatSearch(
                        scope = searchScope,
                        profiles = searchableBots.mapValues { it.value.effectiveTitle },
                        query = searchQuery,
                        onOpenChat = { profileName, sessionId ->
                            val profile = searchableBots[profileName]
                            if (!openingSearchResult && profile != null) {
                                focusManager.clearFocus()
                                openingSearchResult = true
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
                                        openingSearchResult = false
                                    }
                                }
                            }
                        },
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                }
            } else {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!lockState.locked) {
                        val headerProfile = activeHomeProfile(profilesOnHome, dataScope?.activeProfileId) ?: center
                        headerProfile?.let { profile ->
                            ProfileStartButton(
                                profile = profile,
                                profiles = profilesOnHome,
                                connectionProfileId = dataScope?.connectionProfileId,
                                onSelect = { name ->
                                    val target = profilesOnHome.firstOrNull { it.name == name }
                                    if (target != null) {
                                        scope.launch {
                                            if (viewModel.selectBot(target) == null) viewModel.showToast(openError)
                                        }
                                    }
                                },
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        HomeInboxButton(
                            hasUnread = anyInboxUnread,
                            onClick = {
                                haptic()
                                NavigationController.navigateTo(InboxOverviewScreen)
                            },
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    if (!lockState.locked) {
                        if (state.hasHiddenBots) {
                            HermesIconButton(
                                imageVector =
                                    if (state.showHidden) {
                                        Icons.Filled.VisibilityOff
                                    } else {
                                        Icons.Filled.Visibility
                                    },
                                label =
                                    stringResource(
                                        if (state.showHidden) R.string.bots_hide_hidden else R.string.bots_show_hidden,
                                    ),
                                onClick = viewModel::toggleShowHidden,
                            )
                        }
                        Box(
                            modifier =
                                Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .clickable(role = Role.Button) {
                                        haptic()
                                        showCreate = true
                                    },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = stringResource(R.string.bots_action_create),
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }

                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp, bottom = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (center != null) {
                        val centerAvatar = center.resolvedBotAvatar(state.avatarDataUrls)
                        val centerImageUrl = centerAvatar?.image_url?.takeIf { it.isNotBlank() }
                        val centerIcon = state.iconFor(center.name)
                        val statusDescription =
                            listOfNotNull(
                                if (centerIsWorking) stringResource(R.string.bots_status_working) else null,
                                if (centerUnreadChats > 0) stringResource(R.string.bots_status_unread) else null,
                            ).joinToString(", ").takeIf { it.isNotEmpty() }
                        // Pack artwork is wider than a photo; ring, contour and badge follow what is visible.
                        val centerUsesPack =
                            centerImageUrl == null &&
                                centerIcon?.onLightDisc == false &&
                                center.name in state.avatarResolved
                        val heroDiameter =
                            if (centerUsesPack) homePackArtworkDiameter(HomeHeroPackIconSize) else HomeHeroSize
                        HomeHero(
                            diameter = heroDiameter,
                            isWorking = centerIsWorking,
                            unreadChats = centerUnreadChats,
                            ringAngle = ringAngle,
                            inboxBadge = { badgeModifier ->
                                HomeInboxBadge(
                                    profileName = center.name,
                                    unread = inboxUnread[center.name] ?: 0,
                                    onClick = {
                                        haptic()
                                        openBotInbox(scope, viewModel, center, openError)
                                    },
                                    modifier = badgeModifier,
                                )
                            },
                        ) {
                            Box(
                                modifier =
                                    Modifier
                                        // Round like the avatar, so the tap ripple is not a square.
                                        .clip(CircleShape)
                                        .clickable(role = Role.Button) {
                                            haptic()
                                            openBot(scope, viewModel, center, openError)
                                        }.semantics {
                                            contentDescription = center.effectiveTitle
                                            statusDescription?.let { stateDescription = it }
                                        },
                            ) {
                                if (centerAvatar != null && centerImageUrl != null) {
                                    BotAvatar(
                                        name = center.effectiveTitle,
                                        // Match the round default avatar even if the stored shape differs.
                                        avatar = centerAvatar.copy(shape = "circle"),
                                        size = 128.dp,
                                        showPresence = false,
                                        animateImage = false,
                                        backgroundColor = MaterialTheme.colorScheme.background,
                                    )
                                } else if (center.name !in state.avatarResolved) {
                                    // Photo lookup still running: stay empty rather than flash the stock icon.
                                    Spacer(Modifier.size(128.dp))
                                } else if (centerIcon != null) {
                                    // The bot's chosen pack icon wins over the stock hoodie, like in the bot rows.
                                    BotAvatar(
                                        name = center.effectiveTitle,
                                        avatar = centerAvatar?.copy(shape = "circle"),
                                        size = 128.dp,
                                        showPresence = false,
                                        mobileIcon = centerIcon,
                                        mobileIconDescription = center.effectiveTitle,
                                        animateImage = false,
                                        // Pack icons carry transparent padding, so they draw larger than photos.
                                        packIconSize = HomeHeroPackIconSize,
                                        backgroundColor = MaterialTheme.colorScheme.background,
                                    )
                                } else {
                                    HoodieBotLogo(
                                        size = 128.dp,
                                        contentDescription = stringResource(R.string.bots_default_logo_description),
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = center.effectiveTitle,
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        HomeHeroStatus(isWorking = centerIsWorking, unreadChats = centerUnreadChats)
                    }
                }

                val error = state.errorMessage
                when {
                    state.profiles.isEmpty() && state.isLoading -> {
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

                    else -> Box(Modifier.weight(1f).fillMaxWidth()) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding =
                                androidx.compose.foundation.layout
                                    .PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                        ) {
                            state.iconRefreshError?.let { error ->
                                item {
                                    TextButton(onClick = { viewModel.loadBots(isRefresh = true) }) {
                                        Text(stringResource(error))
                                    }
                                }
                            }
                            if (others.isNotEmpty()) {
                                item(key = "bots") {
                                    TonalCard(Modifier.testTag("home_bot_list")) {
                                        others.forEachIndexed { index, profile ->
                                            key(profile.name) {
                                                if (index > 0) TonalDivider()
                                                HomeBotListRow(
                                                    profile = profile,
                                                    state = state,
                                                    viewModel = viewModel,
                                                    avatarMotion = avatarMotion,
                                                    statuses = botStatuses,
                                                    inboxUnread = inboxUnread[profile.name] ?: 0,
                                                    ringAngle = ringAngle,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            // Shared content goes to one bot, and a locked profile has no group chats.
                            if (showGroups) {
                                item(key = "groups") {
                                    HomeGroupsSection(
                                        groups = homeGroups,
                                        error = state.hostedRoomsError,
                                        expanded = groupsExpanded,
                                        onToggle = { groupsExpanded = !groupsExpanded },
                                        canDeleteHosted = state.canDisbandHostedRooms,
                                        viewModel = viewModel,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .clickable(role = Role.Button) {
                                haptic()
                                showAppsSheet = true
                            }.testTag("home_apps_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.GridView,
                        contentDescription = stringResource(R.string.home_apps_title),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                OutlinedTextField(
                    value = searchText,
                    onValueChange = { searchText = it },
                    modifier =
                        Modifier
                            .weight(1f)
                            .testTag("home_chat_search"),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                    shape = CircleShape,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.home_search),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    trailingIcon = {
                        if (searchText.isNotEmpty()) {
                            HermesIconButton(
                                imageVector = Icons.Filled.Close,
                                label = stringResource(R.string.chat_action_close_search),
                                onClick = {
                                    searchText = ""
                                    focusManager.clearFocus()
                                },
                            )
                        }
                    },
                    colors =
                        OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            cursorColor = MaterialTheme.colorScheme.primary,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                        ),
                )
                // Fork (homie): the pencil sits beside the search, mirroring the apps button on the left.
                if (!choosingShareBot && profilesOnHome.isNotEmpty()) {
                    HomeNewMessageButton(
                        onClick = {
                            haptic()
                            showNewMessage = true
                        },
                    )
                }
            }
        }
    }
    DisableDrawerGestures()
}

/**
 * Fork (homie): the profile shown top left on home is the globally active one
 * ([AuthManager] data scope); the server's "default" alias maps onto the default profile.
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

/** Top-left home action: neutral initials of the active profile, opening a picker of all profiles. */
@Composable
private fun ProfileStartButton(
    profile: ProfileInfo,
    profiles: List<ProfileInfo>,
    connectionProfileId: String?,
    onSelect: (String) -> Unit,
) {
    val lock by ProfileLock.state.collectAsStateWithLifecycle()
    val label = stringResource(R.string.home_profile_choose)
    val haptic = rememberHapticClick()
    var menuOpen by remember { mutableStateOf(false) }
    HermesTooltip(label) {
        Box(
            modifier =
                Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClickLabel = label) {
                        if (!lock.locked) {
                            haptic()
                            menuOpen = true
                        }
                    }
                    .semantics { contentDescription = label }
                    .testTag("home_profile_start"),
            contentAlignment = Alignment.Center,
        ) {
            val initials = remember(profile.effectiveTitle) { extractInitials(profile.effectiveTitle) }
            Box(
                modifier =
                    Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = initials,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
            }
            AgentSwitcherMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                profiles = profiles,
                activeProfileId = profile.name,
                connectionProfileId = connectionProfileId,
                onSelect = onSelect,
            )
        }
    }
}

/** One bot of the home list with its tap target and long-press menu. */
@Composable
private fun HomeBotListRow(
    profile: ProfileInfo,
    state: BotsUiState,
    viewModel: BotsViewModel,
    avatarMotion: InfiniteTransition?,
    statuses: HomeBotStatus,
    inboxUnread: Int,
    ringAngle: State<Float>?,
) {
    val scope = rememberCoroutineScope()
    val haptic = rememberHapticClick()
    val openError = stringResource(R.string.bots_open_profile_failed)
    val markReadError = stringResource(R.string.home_bot_mark_all_read_failed)
    val appContext = LocalContext.current.applicationContext
    BotRow(
        profile = profile,
        avatar = profile.resolvedBotAvatar(state.avatarDataUrls),
        mobileIcon = state.iconFor(profile.name),
        photoPending = profile.name !in state.avatarResolved,
        avatarMotion = avatarMotion,
        isWorking = profile.name in statuses.working,
        unreadChats = statuses.unreadChats[profile.name] ?: 0,
        inboxUnread = inboxUnread,
        onOpenInbox = {
            haptic()
            openBotInbox(scope, viewModel, profile, openError)
        },
        ringAngle = ringAngle,
        onClick = {
            haptic()
            openBot(scope, viewModel, profile, openError)
        },
        menu = { expanded, onDismiss ->
            HomeBotContextMenu(
                expanded = expanded,
                onDismiss = onDismiss,
                title = profile.effectiveTitle,
                isPinned = profile.name in state.pinnedProfiles,
                isHidden = profile.isHidden || profile.name in state.hiddenProfiles,
                hasUnread = profile.name in statuses.unread,
                onAction = { action ->
                    when (action) {
                        HomeBotMenuAction.PIN -> viewModel.togglePinned(profile.name)
                        HomeBotMenuAction.HIDE -> viewModel.toggleHidden(profile.name)
                        HomeBotMenuAction.MARK_ALL_READ ->
                            markBotChatsRead(
                                viewModel = viewModel,
                                profile = profile.name,
                                untrackedSince = UnreadTrackingBaseline.since(appContext),
                                failedMessage = markReadError,
                            )
                        else -> openBotTarget(scope, viewModel, profile, openError, action)
                    }
                },
            )
        },
    )
}

/** The big default bot: contour at rest, work ring around it, unread badge at its upper right edge. */
@Composable
private fun HomeHero(
    diameter: Dp,
    isWorking: Boolean,
    unreadChats: Int,
    ringAngle: State<Float>?,
    inboxBadge: @Composable (Modifier) -> Unit,
    content: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Box(contentAlignment = Alignment.Center) {
        content()
        Box(
            modifier =
                Modifier
                    .size(diameter + HomeHeroRingMargin * 2)
                    .homeWorkRing(isWorking, ringAngle, scheme.primary, HomeHeroRingStroke),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(diameter).border(TonalDefaults.Hairline, scheme.outlineVariant, CircleShape))
            if (unreadChats > 0) {
                // The circle meets its 45 degree diagonal at 0.3536 of the diameter from the center.
                Box(
                    modifier =
                        Modifier
                            .offset(x = diameter * 0.3536f, y = -diameter * 0.3536f)
                            .clip(CircleShape)
                            .background(scheme.background)
                            .padding(3.dp),
                ) {
                    HomeUnreadBadge(unreadChats, dotSize = 14.dp)
                }
            }
        }
        // Mirrors the unread chat badge on the upper left edge, so both stay readable side by side.
        inboxBadge(Modifier.offset(x = -diameter * 0.3536f, y = -diameter * 0.3536f))
    }
}

/**
 * Status line under the hero name, for screen readers only: ring and badge already show the state.
 * The empty line keeps its height, so the bot list never jumps.
 */
@Composable
private fun HomeHeroStatus(
    isWorking: Boolean,
    unreadChats: Int,
) {
    val text =
        listOfNotNull(
            if (isWorking) stringResource(R.string.home_status_working) else null,
            if (unreadChats > 0) {
                pluralStringResource(R.plurals.home_status_unread_chats, unreadChats, unreadChats)
            } else {
                null
            },
        ).joinToString(" · ")
    Text(
        text = "",
        modifier =
            Modifier
                // Outside the padding: a node without any width would be skipped by TalkBack.
                .clearAndSetSemantics {
                    testTag = "home_hero_status"
                    this.text = AnnotatedString(text)
                }.padding(horizontal = 16.dp),
        style = TonalDefaults.SectionLabel,
        maxLines = 1,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BotRow(
    profile: ProfileInfo,
    avatar: BotAvatarMeta?,
    mobileIcon: BotIcon?,
    photoPending: Boolean,
    avatarMotion: InfiniteTransition?,
    isWorking: Boolean,
    unreadChats: Int,
    inboxUnread: Int,
    onOpenInbox: () -> Unit,
    ringAngle: State<Float>?,
    onClick: () -> Unit,
    menu: @Composable (expanded: Boolean, onDismiss: () -> Unit) -> Unit = { _, _ -> },
) {
    var menuOpen by remember { mutableStateOf(false) }
    val longPressHaptic = rememberHapticClick()
    val menuLabel = stringResource(R.string.home_bot_menu_open)
    val scheme = MaterialTheme.colorScheme
    val hasUnread = unreadChats > 0
    val recentSession = profile.mostRecentBotSession()
    // Fork (homie): "Chat-Vorschau auf der Startseite" (Darstellung) switches this line off.
    val previewEnabled by HomeChatPreviewDisplay.visible
        .collectAsStateWithLifecycle()
    val preview = homeRowPreviewText(previewEnabled, recentSession?.preview, profile.effectiveDescription)
    val stamp = formatBotTime(recentSession?.lastActivity ?: 0.0)
    val statusDescription =
        listOfNotNull(
            if (isWorking) stringResource(R.string.bots_status_working) else null,
            if (hasUnread) stringResource(R.string.bots_status_unread) else null,
        ).joinToString(", ").takeIf { it.isNotEmpty() }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .combinedClickable(
                    role = Role.Button,
                    onClick = onClick,
                    onLongClickLabel = menuLabel,
                    onLongClick = {
                        longPressHaptic()
                        menuOpen = true
                    },
                ).semantics { statusDescription?.let { stateDescription = it } }
                // The avatar slot carries 4dp for the work ring, so the picture itself starts at 16dp.
                .padding(start = 12.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .size(HomeBotRowAvatarSlot)
                    .homeWorkRing(isWorking, ringAngle, scheme.primary, stroke = 2.dp),
            contentAlignment = Alignment.Center,
        ) {
            // Photo lookup running: keep the slot empty instead of flashing the pack icon.
            if (!photoPending) {
                HomeBotAvatar(
                    profile = profile,
                    avatar = avatar,
                    mobileIcon = mobileIcon,
                    motion = avatarMotion,
                )
            }
        }
        Column(Modifier.weight(1f).padding(start = 12.dp, end = 12.dp)) {
            menu(menuOpen) { menuOpen = false }
            Text(
                text = profile.effectiveTitle,
                color = scheme.onSurface,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                fontWeight = if (hasUnread) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (isWorking) {
                // The ring shows the work; only screen readers still get the label, in place of the preview.
                val workingLabel = stringResource(R.string.home_status_working)
                Spacer(Modifier.semantics { text = AnnotatedString(workingLabel) })
            }
            if (preview.isNotBlank()) {
                Text(
                    text = preview,
                    modifier = if (isWorking) Modifier.clearAndSetSemantics {} else Modifier,
                    color = if (hasUnread) scheme.onSurface else scheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                    fontWeight = if (hasUnread) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        HomeInboxBadge(profile.name, inboxUnread, onOpenInbox)
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (stamp.isNotEmpty()) {
                Text(
                    text = stamp,
                    color = if (hasUnread) scheme.primary else scheme.onSurfaceSubtle,
                    style = TonalDefaults.Meta,
                    maxLines = 1,
                )
            }
            HomeUnreadBadge(unreadChats)
        }
    }
}

private fun openBot(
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
        isDefaultActive &&
        ProfileLock.allowsActiveProfile(profile.name)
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
