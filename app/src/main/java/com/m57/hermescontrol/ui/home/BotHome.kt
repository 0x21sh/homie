package com.m57.hermescontrol.ui.home

import androidx.compose.animation.core.InfiniteTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.HomeChatPreviewDisplay
import com.m57.hermescontrol.data.local.homeRowPreviewText
import com.m57.hermescontrol.data.model.BotAvatarMeta
import com.m57.hermescontrol.data.model.BotIcon
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.data.ws.CronInboxProfile
import com.m57.hermescontrol.data.ws.HomeCronInboxStore
import com.m57.hermescontrol.profilelock.ProfileLock
import com.m57.hermescontrol.share.ShareInbox
import com.m57.hermescontrol.theme.homeBot
import com.m57.hermescontrol.theme.homeIndicatorColor
import com.m57.hermescontrol.ui.bots.BotsViewModel
import com.m57.hermescontrol.ui.bots.CreateBotDialog
import com.m57.hermescontrol.ui.bots.connectionOwner
import com.m57.hermescontrol.ui.bots.openBotChat
import com.m57.hermescontrol.ui.common.BotAvatar
import com.m57.hermescontrol.ui.common.extractInitials
import com.m57.hermescontrol.ui.common.ComposerFocusRequest
import com.m57.hermescontrol.ui.common.DisableDrawerGestures
import com.m57.hermescontrol.ui.common.EmptyState
import com.m57.hermescontrol.ui.common.ErrorState
import com.m57.hermescontrol.ui.common.HermesIconButton
import com.m57.hermescontrol.ui.common.HermesTooltip
import com.m57.hermescontrol.ui.common.HoodieBotLogo
import com.m57.hermescontrol.ui.common.LoadingState
import com.m57.hermescontrol.ui.common.ToastEffect
import com.m57.hermescontrol.ui.common.UnreadTimestamp
import com.m57.hermescontrol.ui.common.homeWorkPulse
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
    val botStatuses = rememberHomeBotStatuses(state.connectionOwner, profilesOnHome)
    val workingBots = botStatuses.working
    val unreadBots = botStatuses.unread
    val workPhase = rememberHomeBotWorkPulse(avatarMotion, workingBots.isNotEmpty())
    val centerIsWorking = center != null && center.name in workingBots
    val centerHasUnread = center != null && center.name in unreadBots
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.loadBots() }

    if (showCreate) {
        CreateBotDialog(
            state = state,
            onDismiss = {
                viewModel.dismissCreateBot()
                showCreate = false
            },
            onCreate = { name, title, description, shape, color, imageUrl, icon ->
                viewModel.createBot(name, title, description, shape, color, imageUrl, icon) {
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
        colorScheme = MaterialTheme.colorScheme.homeBot(),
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
                        }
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
                                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f))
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
                            .padding(top = 28.dp, bottom = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (center != null) {
                        val centerAvatar = center.resolvedBotAvatar(state.avatarDataUrls)
                        val centerImageUrl = centerAvatar?.image_url?.takeIf { it.isNotBlank() }
                        val centerIcon = state.iconFor(center.name)
                        val statusDescription =
                            listOfNotNull(
                                if (centerIsWorking) stringResource(R.string.bots_status_working) else null,
                                if (centerHasUnread) stringResource(R.string.bots_status_unread) else null,
                            ).joinToString(", ").takeIf { it.isNotEmpty() }
                        Box(contentAlignment = Alignment.Center) {
                            Box(
                                modifier =
                                    Modifier
                                        .padding(HomeBotOrbitMargin)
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
                            modifier =
                                Modifier
                                    .padding(horizontal = 16.dp)
                                    .homeWorkPulse(centerIsWorking, workPhase),
                            color =
                                if (centerIsWorking) {
                                    homeIndicatorColor(MaterialTheme.colorScheme.surface)
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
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
                                    .PaddingValues(bottom = 16.dp),
                        ) {
                            state.iconRefreshError?.let { error ->
                                item {
                                    TextButton(onClick = { viewModel.loadBots(isRefresh = true) }) {
                                        Text(stringResource(error))
                                    }
                                }
                            }
                            items(others, key = { it.name }) { profile ->
                                BotRow(
                                    profile = profile,
                                    avatar = profile.resolvedBotAvatar(state.avatarDataUrls),
                                    mobileIcon = state.iconFor(profile.name),
                                    photoPending = profile.name !in state.avatarResolved,
                                    avatarMotion = avatarMotion,
                                    isWorking = profile.name in workingBots,
                                    hasUnread = profile.name in unreadBots,
                                    workPhase = workPhase,
                                    onClick = {
                                        haptic()
                                        openBot(scope, viewModel, profile, openError)
                                    },
                                    menu = { expanded, onDismiss ->
                                        HomeBotContextMenu(
                                            expanded = expanded,
                                            onDismiss = onDismiss,
                                            isPinned = profile.name in state.pinnedProfiles,
                                            isHidden = profile.isHidden || profile.name in state.hiddenProfiles,
                                            onAction = { action ->
                                                when (action) {
                                                    HomeBotMenuAction.PIN -> viewModel.togglePinned(profile.name)
                                                    HomeBotMenuAction.HIDE -> viewModel.toggleHidden(profile.name)
                                                    else -> openBotTarget(scope, viewModel, profile, openError, action)
                                                }
                                            },
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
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
                            .shadow(3.dp, CircleShape)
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
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            cursorColor = MaterialTheme.colorScheme.onSurface,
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
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)),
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BotRow(
    profile: ProfileInfo,
    avatar: BotAvatarMeta?,
    mobileIcon: BotIcon?,
    photoPending: Boolean,
    avatarMotion: InfiniteTransition?,
    isWorking: Boolean,
    hasUnread: Boolean,
    workPhase: State<Float>?,
    onClick: () -> Unit,
    menu: @Composable (expanded: Boolean, onDismiss: () -> Unit) -> Unit = { _, _ -> },
) {
    var menuOpen by remember { mutableStateOf(false) }
    val longPressHaptic = rememberHapticClick()
    val menuLabel = stringResource(R.string.home_bot_menu_open)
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
                .layout { measurable, constraints ->
                    // Icons carry transparent padding, so trim row pitch by ~1/4 of the visible gap.
                    val placeable = measurable.measure(constraints)
                    val trim = 12.dp.roundToPx()
                    layout(placeable.width, placeable.height - trim) { placeable.place(0, -trim / 2) }
                }.combinedClickable(
                    role = Role.Button,
                    onClick = onClick,
                    onLongClickLabel = menuLabel,
                    onLongClick = {
                        longPressHaptic()
                        menuOpen = true
                    },
                )
                .semantics { statusDescription?.let { stateDescription = it } }
                // The avatar slot is 88dp but the visible circle only 52dp, so ~18dp of transparent edge
                // already pads the left side. Drop the start padding so the visible gaps match the
                // 16dp on the right (18dp left vs 16dp right: centred, a hair to the left).
                .padding(start = 0.dp, end = 16.dp, top = 3.5.dp, bottom = 3.5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(HomeBotRowAvatarSlot), contentAlignment = Alignment.Center) {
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
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .offset(x = (-6).dp)
                    .padding(end = 12.dp),
        ) {
            menu(menuOpen) { menuOpen = false }
            Text(
                text = profile.effectiveTitle,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (preview.isNotBlank()) {
                Text(
                    text = preview,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (stamp.isNotEmpty()) {
            UnreadTimestamp(
                timestamp = stamp,
                unread = hasUnread,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                working = isWorking,
                workingPulse = workPhase,
            )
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
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.secondaryContainer)
                .padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                stringResource(R.string.share_choose_bot),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Text(
                stringResource(R.string.share_open_as_draft),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
        TextButton(onClick = onCancel) { Text(stringResource(R.string.action_cancel)) }
    }
}

private fun formatBotTime(epochSeconds: Double): String {
    if (epochSeconds <= 0.0) return ""
    val zone = ZoneId.systemDefault()
    val dateTime = Instant.ofEpochMilli((epochSeconds * 1000).toLong()).atZone(zone)
    val pattern = if (dateTime.toLocalDate() == LocalDate.now(zone)) "HH:mm" else "dd.MM."
    return dateTime.format(DateTimeFormatter.ofPattern(pattern))
}
