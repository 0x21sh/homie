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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.PostAdd
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m57.hermescontrol.R
import com.m57.hermescontrol.applock.ModalBottomSheet
import com.m57.hermescontrol.data.local.HomeChatPreviewDisplay
import com.m57.hermescontrol.data.local.homeRowPreviewText
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.share.ShareInbox
import com.m57.hermescontrol.theme.OrbitColors
import com.m57.hermescontrol.theme.OrbitHeroTextStyle
import com.m57.hermescontrol.theme.OrbitShapeTokens
import com.m57.hermescontrol.theme.OrbitSizeTokens
import com.m57.hermescontrol.theme.onSurfaceSubtle
import com.m57.hermescontrol.ui.bots.BotsUiState
import com.m57.hermescontrol.ui.bots.BotsViewModel
import com.m57.hermescontrol.ui.common.HermesIconButton
import com.m57.hermescontrol.ui.common.HoodieBotLogo
import com.m57.hermescontrol.ui.common.TonalDefaults
import com.m57.hermescontrol.ui.common.mostRecentBotSession
import com.m57.hermescontrol.ui.common.resolvedBotAvatar
import com.m57.hermescontrol.ui.orbit.OrbitAgentTabIcon

/**
 * Fork (homie): Orbit home pieces — the four bottom-bar slots (three configurable apps plus the
 * fixed Apps drawer), tonal focus-card hero (no artwork) with a separate avatar well, agent rows
 * with one status indicator and the bottom tab bar. [OrbitTab] holds the original fixed ids and
 * icons; configurable slots are resolved from the app drawer catalog. Data and dialogs stay in
 * [BotHome]. No second "open chat" button and no overflow: a tap opens the chat, a long press opens
 * [HomeBotMenu].
 */
internal enum class OrbitTab(
    val id: String,
    val label: Int,
    val icon: ImageVector,
) {
    AGENTS("agents", R.string.orbit_tab_agents, OrbitAgentTabIcon),
    ACTIVITY("activity", R.string.orbit_tab_activity, Icons.Filled.Autorenew),
    INBOX("inbox", R.string.orbit_tab_inbox, Icons.Filled.Inbox),
    APPS("apps", R.string.orbit_tab_apps, Icons.Outlined.GridView),
}

/** Search toggle, hidden toggle and create — the orbit top bar directly on the canvas. */
@Composable
internal fun OrbitTopBar(
    searchActive: Boolean,
    onSearchActiveChange: (Boolean) -> Unit,
    hasHiddenBots: Boolean,
    showHidden: Boolean,
    onToggleHidden: () -> Unit,
    showCompose: Boolean,
    onNewMessage: () -> Unit,
    onCreate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                // 4dp + the icon button's 12dp inner padding puts the search glyph on the 16dp page edge.
                .padding(start = 4.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HermesIconButton(
            imageVector = if (searchActive) Icons.Filled.Close else Icons.Filled.Search,
            label = stringResource(R.string.home_search_chats),
            onClick = { onSearchActiveChange(!searchActive) },
            modifier = Modifier.testTag("orbit_search_button"),
        )
        Spacer(Modifier.weight(1f))
        if (hasHiddenBots) {
            HermesIconButton(
                imageVector = if (showHidden) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                label = stringResource(if (showHidden) R.string.bots_hide_hidden else R.string.bots_show_hidden),
                onClick = onToggleHidden,
                modifier = Modifier.testTag("home_hidden_button"),
            )
        }
        if (showCompose) {
            HermesIconButton(
                imageVector = Icons.Outlined.PostAdd,
                label = stringResource(R.string.home_new_message),
                onClick = onNewMessage,
                modifier = Modifier.testTag("orbit_new_message"),
            )
        }
        HermesIconButton(
            imageVector = Icons.Filled.Add,
            label = stringResource(R.string.bots_action_create),
            onClick = onCreate,
            modifier = Modifier.testTag("home_create_button"),
        )
    }
}

/** The `.find` search pill of the design: 50dp tall, 30dp radius, focuses itself when opened. */
@Composable
internal fun OrbitFindField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = OrbitSizeTokens.PagePadding, vertical = 4.dp)
                .heightIn(min = OrbitSizeTokens.FindHeight)
                .clip(RoundedCornerShape(OrbitShapeTokens.FindCorner))
                .background(scheme.surfaceContainer)
                .border(1.dp, scheme.outlineVariant, RoundedCornerShape(OrbitShapeTokens.FindCorner))
                .padding(start = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Search, contentDescription = null, tint = scheme.onSurfaceVariant)
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(
                    text = stringResource(R.string.home_search_chats),
                    color = scheme.onSurfaceSubtle,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier =
                    Modifier
                        .focusRequester(focusRequester)
                        .fillMaxWidth()
                        .testTag("orbit_search_field"),
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = scheme.onSurface),
                cursorBrush = SolidColor(scheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
            )
        }
        if (query.isNotEmpty()) {
            HermesIconButton(
                imageVector = Icons.Filled.Close,
                label = stringResource(R.string.home_search_clear),
                onClick = { onQueryChange("") },
                modifier = Modifier.size(40.dp).testTag("home_search_clear"),
                tint = scheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * The Orbit hero is a universal tonal focus card, not an illustrated banner. A soft wash from the
 * theme's accent container into the raised surface carries the agent; the role badge and avatar give
 * it a clear anchor in both light and dark mode. There is no artwork and no direct call button: tap
 * opens the chat, long press opens the menu that already offers the bot call.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun OrbitHeroSection(
    state: HomeHeroState,
    ringAngle: State<Float>?,
    menuLabel: String,
    onClick: () -> Unit,
    menu: @Composable (expanded: Boolean, onDismiss: () -> Unit) -> Unit,
    avatar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(OrbitShapeTokens.HeroCorner)
    val roleShape = RoundedCornerShape(50)
    val statusDescription =
        listOfNotNull(
            if (state.isWorking) stringResource(R.string.bots_status_working) else null,
            if (state.waitingChats > 0) stringResource(R.string.bots_status_waiting) else null,
            if (state.unreadChats > 0) stringResource(R.string.bots_status_unread) else null,
        ).joinToString(", ").takeIf { it.isNotEmpty() }
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = OrbitSizeTokens.PagePadding, vertical = 8.dp)
                .heightIn(min = OrbitSizeTokens.HeroHeight)
                .clip(shape)
                .background(
                    Brush.linearGradient(
                        colors =
                            listOf(
                                scheme.primaryContainer,
                                scheme.surfaceContainerHigh,
                                scheme.surfaceContainerHigh,
                            ),
                        start = Offset.Zero,
                        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
                    ),
                ).border(1.dp, scheme.primary.copy(alpha = 0.24f), shape)
                .combinedClickable(
                    role = Role.Button,
                    onClick = onClick,
                    onLongClickLabel = menuLabel,
                    onLongClick = { menuOpen = true },
                ).semantics {
                    contentDescription = state.title
                    statusDescription?.let { stateDescription = it }
                }.testTag("orbit_hero"),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 16.dp, top = 18.dp, bottom = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .clip(roleShape)
                            .background(scheme.primary)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.orbit_hero_eyebrow),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onPrimary,
                        maxLines = 1,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = state.title,
                        modifier = Modifier.weight(1f, fill = false),
                        style = OrbitHeroTextStyle,
                        color = scheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (state.waitingChats > 0 || state.unreadChats > 0) {
                        Spacer(Modifier.width(8.dp))
                        HomeStatusIndicator(waiting = state.waitingChats, unreadChats = state.unreadChats)
                    }
                }
                if (state.statusText.isNotBlank()) {
                    Text(
                        text = state.statusText,
                        modifier = Modifier.testTag("home_hero_status"),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Box(
                modifier =
                    Modifier
                        .size(96.dp)
                        .clip(CircleShape)
                        .background(scheme.primaryContainer)
                        .border(1.dp, scheme.primary.copy(alpha = 0.24f), CircleShape)
                        .homeWorkRing(state.isWorking, ringAngle, scheme.primary, stroke = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                avatar()
            }
        }
        menu(menuOpen) { menuOpen = false }
    }
}

/** One Orbit agent row: 44dp avatar with work ring, name/time, preview, one status indicator at right. */
@Composable
internal fun OrbitAgentRow(
    state: HomeBotRowState,
    menuLabel: String,
    ringAngle: State<Float>?,
    avatar: @Composable () -> Unit,
    onClick: () -> Unit,
    menu: @Composable (expanded: Boolean, onDismiss: () -> Unit) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    val hasUnread = state.unreadChats > 0
    val statusDescription =
        listOfNotNull(
            if (state.isWorking) stringResource(R.string.bots_status_working) else null,
            if (state.waitingChats > 0) stringResource(R.string.bots_status_waiting) else null,
            if (hasUnread) stringResource(R.string.bots_status_unread) else null,
        ).joinToString(", ").takeIf { it.isNotEmpty() }
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = OrbitSizeTokens.RowMinHeight)
                .combinedClickable(
                    role = Role.Button,
                    onClick = onClick,
                    onLongClickLabel = menuLabel,
                    onLongClick = { menuOpen = true },
                ).semantics { statusDescription?.let { stateDescription = it } }
                .testTag("orbit_agent_row")
                .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .size(OrbitSizeTokens.AvatarSize + 6.dp)
                    .homeWorkRing(state.isWorking, ringAngle, scheme.primary, stroke = 2.dp),
            contentAlignment = Alignment.Center,
        ) {
            avatar()
        }
        Column(Modifier.weight(1f).padding(start = 10.dp, end = 10.dp)) {
            menu(menuOpen) { menuOpen = false }
            Text(
                text = state.title,
                color = scheme.onSurface,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (state.preview.isNotBlank()) {
                Text(
                    text = state.preview,
                    color = if (hasUnread) scheme.onSurface else scheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (state.clock.isNotEmpty()) {
                Text(
                    text = state.clock,
                    color = if (hasUnread) scheme.primary else scheme.onSurfaceSubtle,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            HomeStatusIndicator(waiting = state.waitingChats, unreadChats = state.unreadChats)
        }
    }
}

/** List row of an Orbit agent with its tap target, avatar and long-press menu. */
@Composable
internal fun OrbitBotListRow(
    profile: ProfileInfo,
    state: BotsUiState,
    viewModel: BotsViewModel,
    avatarMotion: InfiniteTransition?,
    statuses: HomeBotStatus,
    ringAngle: State<Float>?,
    onNewGroup: (ProfileInfo) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val openError = stringResource(R.string.bots_open_profile_failed)
    val menuLabel = stringResource(R.string.home_bot_menu_open)
    val recentSession = profile.mostRecentBotSession()
    val previewEnabled by HomeChatPreviewDisplay.visible.collectAsStateWithLifecycle()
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
    OrbitAgentRow(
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
        modifier = modifier,
        avatar = {
            if (profile.name in state.avatarResolved) {
                if (profile.is_default == true && mobileIcon == null && avatar?.image_url.isNullOrBlank()) {
                    HoodieBotLogo(
                        size = OrbitSizeTokens.AvatarSize,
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
                onNewGroup = onNewGroup,
            )
        },
    )
}

/** One bottom-bar slot: either a configured app or the fixed Apps drawer. */
internal data class OrbitNavBarItem(
    val id: String,
    val label: Int,
    val icon: ImageVector,
    val badge: Boolean = false,
    /** 1–3 for the configurable slots; null for the fixed Apps slot. */
    val configurableSlot: Int? = null,
)

/** Four fixed slots at the bottom; badge = unread dot, count stays in the content. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun OrbitBottomNav(
    items: List<OrbitNavBarItem>,
    selectedId: String,
    onSelect: (String) -> Unit,
    onConfigureSlot: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val pickerLabel = stringResource(R.string.orbit_nav_picker_long_press)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .background(scheme.background)
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .testTag("orbit_tabs"),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEach { item ->
            val isSelected = item.id == selectedId
            val slot = item.configurableSlot
            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .heightIn(min = OrbitSizeTokens.ControlHeight)
                        .clip(RoundedCornerShape(OrbitShapeTokens.CardCorner))
                        .background(if (isSelected) scheme.primaryContainer else Color.Transparent)
                        .combinedClickable(
                            role = Role.Tab,
                            onClick = { onSelect(item.id) },
                            onLongClickLabel = if (slot != null) pickerLabel else null,
                            onLongClick = if (slot != null) ({ onConfigureSlot(slot) }) else null,
                        ).semantics { selected = isSelected }
                        .padding(vertical = 5.dp)
                        .testTag("orbit_tab_${item.id}"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = null,
                        tint = if (isSelected) scheme.primary else scheme.onSurfaceVariant,
                    )
                    if (item.badge) {
                        Box(
                            modifier =
                                Modifier
                                    .align(Alignment.TopEnd)
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(scheme.primary)
                                    .testTag("orbit_tab_badge_${item.id}"),
                        )
                    }
                }
                Text(
                    text = stringResource(item.label),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSelected) scheme.primary else scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Fork (homie): long-press picker for one configurable Orbit slot. Lists every app of the drawer
 * (folded ones too); apps already used by another slot stay visible but disabled.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OrbitNavPickerSheet(
    slot: Int,
    apps: List<HomeAppTile>,
    assignedIds: List<String>,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val currentId = assignedIds.getOrNull(slot - 1)
    val usedElsewhere =
        assignedIds.mapIndexedNotNull { index, id ->
            if (index + 1 == slot) null else id
        }
    val assignedLabel = stringResource(R.string.orbit_nav_picker_assigned)
    val selectedLabel = stringResource(R.string.orbit_nav_picker_current)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Text(
            text = stringResource(R.string.orbit_nav_picker_title, slot),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp)
                    .semantics { heading() }
                    .testTag("orbit_nav_picker_title"),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.fillMaxWidth().testTag("orbit_nav_picker"),
            contentPadding =
                androidx.compose.foundation.layout
                    .PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(0.dp)) }
            items(apps, key = { it.stableId }) { app ->
                val usedByOther = app.stableId in usedElsewhere
                val isCurrent = app.stableId == currentId
                OrbitNavPickerTile(
                    app = app,
                    enabled = !usedByOther,
                    selected = isCurrent,
                    stateLabel =
                        if (usedByOther) {
                            assignedLabel
                        } else if (isCurrent) {
                            selectedLabel
                        } else {
                            null
                        },
                    onClick = {
                        onPick(app.stableId)
                        onDismiss()
                    },
                )
            }
        }
    }
}

@Composable
private fun OrbitNavPickerTile(
    app: HomeAppTile,
    enabled: Boolean,
    selected: Boolean,
    stateLabel: String?,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .alpha(if (enabled) 1f else 0.45f)
                .clip(RoundedCornerShape(16.dp))
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .semantics {
                    this.selected = selected
                    if (!enabled) disabled()
                    stateLabel?.let { stateDescription = it }
                }.padding(top = 2.dp, bottom = 5.dp)
                .testTag("orbit_nav_option_${app.stableId}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .size(width = 62.dp, height = 58.dp)
                    .clip(RoundedCornerShape(21.dp))
                    .background(if (selected) scheme.primaryContainer else scheme.surfaceContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = app.icon,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(25.dp),
            )
        }
        Text(
            text = stringResource(app.label),
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurface,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
