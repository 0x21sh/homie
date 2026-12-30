package com.m57.hermescontrol.ui.home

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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.theme.onSurfaceSubtle
import com.m57.hermescontrol.ui.common.HermesIconButton
import com.m57.hermescontrol.ui.common.TonalDefaults

/**
 * Fork (homie): the Grok × Gemini home layout. Every value comes in through the small state
 * holders below and every action through a callback, so a second layout (Orbit) can reuse the
 * same screen data without touching [BotHome]'s data flow.
 */
internal data class HomeTopChromeState(
    val inboxUnread: Boolean,
    val hasHiddenBots: Boolean,
    val showHidden: Boolean,
)

/** Dock inputs of the home screen: the always visible search pill plus the two round actions. */
internal data class HomeDockState(
    val searchQuery: String,
    val searchEnabled: Boolean,
    val canCompose: Boolean,
)

/** Everything the centred hero shows; the visible status line is already resolved to text. */
internal data class HomeHeroState(
    val title: String,
    val isWorking: Boolean,
    val waitingChats: Int,
    val unreadChats: Int,
    val statusText: String,
)

/** Row values of one bot; the avatar and the context sheet are composed by the caller. */
internal data class HomeBotRowState(
    val title: String,
    val preview: String,
    val clock: String,
    val isWorking: Boolean,
    val waitingChats: Int,
    val unreadChats: Int,
)

internal val HomeDockPillSize = 48.dp

/** Floating top chrome directly on the canvas: inbox left, hidden toggle and create right. */
@Composable
internal fun HomeTopChrome(
    state: HomeTopChromeState,
    onInboxClick: () -> Unit,
    onMarkAllInboxRead: () -> Unit,
    hasInboxUnreadToMark: Boolean,
    onToggleHidden: () -> Unit,
    onCreate: () -> Unit,
) {
    var inboxMenuOpen by remember { mutableStateOf(false) }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HomeInboxButton(
            hasUnread = state.inboxUnread,
            onClick = onInboxClick,
            onLongClick = { inboxMenuOpen = true },
        )
        HomeInboxMenu(
            expanded = inboxMenuOpen,
            onDismiss = { inboxMenuOpen = false },
            hasUnread = hasInboxUnreadToMark,
            onMarkAllRead = {
                inboxMenuOpen = false
                onMarkAllInboxRead()
            },
        )
        Spacer(Modifier.weight(1f))
        if (state.hasHiddenBots) {
            HermesIconButton(
                imageVector = if (state.showHidden) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                label = stringResource(if (state.showHidden) R.string.bots_hide_hidden else R.string.bots_show_hidden),
                onClick = onToggleHidden,
                modifier = Modifier.testTag("home_hidden_button"),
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

/** The centred default bot: 84dp avatar, bold name, quiet status line, orbit only while working. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HomeHeroSection(
    state: HomeHeroState,
    ringAngle: State<Float>?,
    menuLabel: String,
    onClick: () -> Unit,
    menu: @Composable (expanded: Boolean, onDismiss: () -> Unit) -> Unit,
    avatar: @Composable () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    val statusDescription =
        listOfNotNull(
            if (state.isWorking) stringResource(R.string.bots_status_working) else null,
            if (state.waitingChats > 0) stringResource(R.string.bots_status_waiting) else null,
            if (state.unreadChats > 0) stringResource(R.string.bots_status_unread) else null,
        ).joinToString(", ").takeIf { it.isNotEmpty() }
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(top = 14.dp, bottom = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier =
                    Modifier
                        .clip(CircleShape)
                        .combinedClickable(
                            role = Role.Button,
                            onClick = onClick,
                            onLongClickLabel = menuLabel,
                            onLongClick = { menuOpen = true },
                        ).semantics {
                            contentDescription = state.title
                            statusDescription?.let { stateDescription = it }
                        },
            ) {
                avatar()
            }
            Box(
                modifier =
                    Modifier
                        .size(HomeHeroSize + HomeHeroRingMargin * 2)
                        .homeWorkRing(state.isWorking, ringAngle, scheme.primary, HomeHeroRingStroke),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(HomeHeroSize).border(TonalDefaults.Hairline, scheme.outlineVariant, CircleShape))
                if (state.waitingChats > 0 || state.unreadChats > 0) {
                    // The circle meets its 45 degree diagonal at 0.3536 of the diameter from the center.
                    Box(
                        modifier =
                            Modifier
                                .offset(x = HomeHeroSize * 0.3536f, y = -HomeHeroSize * 0.3536f)
                                .clip(CircleShape)
                                .background(scheme.background)
                                .padding(3.dp),
                    ) {
                        HomeStatusIndicator(
                            waiting = state.waitingChats,
                            unreadChats = state.unreadChats,
                            dotSize = 14.dp,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = state.title,
            modifier = Modifier.padding(horizontal = 16.dp),
            color = if (state.isWorking) scheme.primary else scheme.onSurface,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = state.statusText,
            modifier =
                Modifier
                    .padding(top = 3.dp, start = 16.dp, end = 16.dp)
                    .testTag("home_hero_status"),
            color = scheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        menu(menuOpen) { menuOpen = false }
    }
}

/** Section header above the bot list or the group chats, Title-Case in the secondary ink. */
@Composable
internal fun HomeListSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        modifier =
            modifier
                .padding(start = 4.dp, top = 8.dp, bottom = 8.dp)
                .semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * Exactly one status indicator per row: a blue count while the bot waits on you (approval or
 * question), otherwise a single blue dot for unread chats. Never both.
 */
@Composable
internal fun HomeStatusIndicator(
    waiting: Int,
    unreadChats: Int,
    modifier: Modifier = Modifier,
    dotSize: Dp = 8.dp,
) {
    when {
        waiting > 0 -> HomeWaitingCount(waiting, modifier)
        unreadChats > 0 -> HomeUnreadDot(modifier, dotSize)
    }
}

/** Blue count pill of open approvals/questions on home; deliberately distinct from the unread dot. */
@Composable
internal fun HomeWaitingCount(
    count: Int,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier =
            modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(scheme.primary)
                .testTag("home_waiting_count"),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (count > MAX_HOME_WAITING_COUNT) "$MAX_HOME_WAITING_COUNT+" else count.toString(),
            style = TonalDefaults.Meta,
            color = scheme.onPrimary,
            maxLines = 1,
        )
    }
}

/** One calm accent dot for unread chats, no number. */
@Composable
internal fun HomeUnreadDot(
    modifier: Modifier = Modifier,
    size: Dp = 8.dp,
) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
            .testTag("home_unread_dot"),
    )
}

private const val MAX_HOME_WAITING_COUNT = 99

/** One bot of the home list: 64dp row, round avatar with work ring, one indicator on the right. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HomeBotRow(
    state: HomeBotRowState,
    menuLabel: String,
    ringAngle: State<Float>?,
    avatar: @Composable () -> Unit,
    onClick: () -> Unit,
    menu: @Composable (expanded: Boolean, onDismiss: () -> Unit) -> Unit = { _, _ -> },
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
            Modifier
                .fillMaxWidth()
                .combinedClickable(
                    role = Role.Button,
                    onClick = onClick,
                    onLongClickLabel = menuLabel,
                    onLongClick = { menuOpen = true },
                ).semantics { statusDescription?.let { stateDescription = it } }
                .padding(start = 12.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .size(HomeBotRowAvatarSlot)
                    .homeWorkRing(state.isWorking, ringAngle, scheme.primary, stroke = 2.dp),
            contentAlignment = Alignment.Center,
        ) {
            avatar()
        }
        Column(Modifier.weight(1f).padding(start = 12.dp, end = 12.dp)) {
            menu(menuOpen) { menuOpen = false }
            Text(
                text = state.title,
                color = scheme.onSurface,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (state.isWorking) {
                Text(
                    text = stringResource(R.string.home_status_working),
                    color = scheme.primary,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else if (state.preview.isNotBlank()) {
                Text(
                    text = state.preview,
                    color = if (hasUnread) scheme.onSurface else scheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (state.clock.isNotEmpty()) {
                Text(
                    text = state.clock,
                    color = if (hasUnread) scheme.primary else scheme.onSurfaceSubtle,
                    style = TonalDefaults.Meta,
                    maxLines = 1,
                )
            }
            Box(Modifier.size(width = 24.dp, height = 22.dp), contentAlignment = Alignment.CenterEnd) {
                HomeStatusIndicator(
                    waiting = state.waitingChats,
                    unreadChats = state.unreadChats,
                )
            }
        }
    }
}

/** The floating bottom dock: apps grid, the search pill and the compose toggle. */
@Composable
internal fun HomeDock(
    state: HomeDockState,
    searchFocus: FocusRequester?,
    onSearchChange: (String) -> Unit,
    onAppsClick: () -> Unit,
    modifier: Modifier = Modifier,
    composeButton: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val focusManager = LocalFocusManager.current
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        HomeDockPillButton(
            imageVector = Icons.Outlined.GridView,
            contentDescription = stringResource(R.string.home_apps_title),
            onClick = onAppsClick,
            modifier = Modifier.testTag("home_apps_button"),
        )
        Row(
            modifier =
                Modifier
                    .weight(1f)
                    .height(HomeDockPillSize)
                    .clip(CircleShape)
                    .background(scheme.surfaceContainer)
                    .border(TonalDefaults.Hairline, scheme.outlineVariant, CircleShape)
                    .padding(start = 14.dp, end = 4.dp)
                    .testTag("home_dock_search"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(8.dp))
            Box(Modifier.weight(1f)) {
                if (state.searchQuery.isEmpty()) {
                    Text(
                        text = stringResource(R.string.home_search_chats),
                        color = scheme.onSurfaceSubtle,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.5.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = state.searchQuery,
                    onValueChange = onSearchChange,
                    modifier =
                        (if (searchFocus != null) Modifier.focusRequester(searchFocus) else Modifier)
                            .fillMaxWidth()
                            .testTag("home_chat_search"),
                    enabled = state.searchEnabled,
                    singleLine = true,
                    textStyle =
                        MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 14.5.sp,
                            color = scheme.onSurface,
                        ),
                    cursorBrush = SolidColor(scheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                )
            }
            if (state.searchQuery.isNotEmpty()) {
                HermesIconButton(
                    imageVector = Icons.Filled.Close,
                    label = stringResource(R.string.home_search_clear),
                    onClick = { onSearchChange("") },
                    modifier = Modifier.size(40.dp).testTag("home_search_clear"),
                    tint = scheme.onSurfaceVariant,
                )
            }
        }
        if (state.canCompose) {
            composeButton()
        }
    }
}

/** A round 48dp dock action directly on the canvas: `surfaceContainer` pill with a hairline. */
@Composable
internal fun HomeDockPillButton(
    imageVector: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier =
            modifier
                .size(HomeDockPillSize)
                .clip(CircleShape)
                .background(scheme.surfaceContainer)
                .border(TonalDefaults.Hairline, scheme.outlineVariant, CircleShape)
                .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = imageVector,
            contentDescription = contentDescription,
            tint = scheme.onSurface,
        )
    }
}

/** The hero name and its quiet status text, resolved from the live state. */
@Composable
internal fun homeHeroStatusText(
    isWorking: Boolean,
    waitingChats: Int,
    unreadChats: Int,
    description: String?,
): String =
    when {
        isWorking -> stringResource(R.string.home_status_working)
        waitingChats > 0 -> stringResource(R.string.bots_status_waiting)
        unreadChats > 0 -> pluralStringResource(R.plurals.home_status_unread_chats, unreadChats, unreadChats)
        else -> description.orEmpty()
    }
