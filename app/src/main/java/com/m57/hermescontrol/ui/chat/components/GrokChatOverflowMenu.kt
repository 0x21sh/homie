package com.m57.hermescontrol.ui.chat.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R

// Fork (homie): GrokBot-style chat overflow menu — profile, rename, search, library,
// share as template, then the fork's own extras, and delete last in red.

/** Shape and colours of the chat's floating menus, shared by the overflow menu. */
internal val ChatFloatingMenuShape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp)

@Composable
internal fun GrokChatOverflowMenuContent(
    hasCurrentSession: Boolean,
    isSearchActive: Boolean,
    isHistoricalTimeline: Boolean,
    canManageSession: Boolean,
    onOpenProfile: (() -> Unit)?,
    onRename: () -> Unit,
    onToggleSearch: () -> Unit,
    onOpenLibrary: () -> Unit,
    onShareAsTemplate: () -> Unit,
    onNewChat: () -> Unit,
    onOpenTimeline: () -> Unit,
    onManageSession: () -> Unit,
    onOpenAdvancedSettings: () -> Unit,
    onDelete: () -> Unit,
) {
    if (onOpenProfile != null) {
        MenuRow(R.string.chat_menu_view_profile, Icons.Filled.Person, "chat_menu_bot_settings", onClick = onOpenProfile)
    }
    MenuRow(
        R.string.chat_menu_rename,
        Icons.Filled.Edit,
        "chat_menu_rename",
        enabled = canManageSession,
        onClick = onRename,
    )
    MenuRow(
        if (isSearchActive) R.string.chat_action_close_search else R.string.chat_menu_search_in_chat,
        if (isSearchActive) Icons.Filled.Close else Icons.Filled.Search,
        "chat_menu_search",
        enabled = !isHistoricalTimeline,
        onClick = onToggleSearch,
    )
    MenuRow(R.string.chat_menu_library, Icons.Filled.CollectionsBookmark, "chat_menu_library", onClick = onOpenLibrary)
    MenuRow(
        R.string.chat_menu_share_template,
        Icons.Filled.Share,
        "chat_menu_export_chat",
        enabled = hasCurrentSession,
        onClick = onShareAsTemplate,
    )
    MenuDivider()
    MenuRow(R.string.content_desc_new_chat, Icons.Filled.Add, "chat_menu_new_chat", onClick = onNewChat)
    MenuRow(
        R.string.chat_action_timeline,
        Icons.Filled.History,
        "chat_menu_timeline",
        enabled = hasCurrentSession,
        onClick = onOpenTimeline,
    )
    MenuRow(
        R.string.chat_session_actions_open,
        Icons.Filled.PushPin,
        "chat_menu_session_actions",
        enabled = canManageSession,
        onClick = onManageSession,
    )
    DropdownMenuItem(
        text = { Text(stringResource(R.string.chat_menu_advanced_settings)) },
        leadingIcon = { Icon(Icons.Filled.Tune, contentDescription = null) },
        trailingIcon = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
        onClick = onOpenAdvancedSettings,
        modifier = Modifier.testTag("chat_menu_advanced_settings"),
    )
    MenuDivider()
    val error = MaterialTheme.colorScheme.error
    DropdownMenuItem(
        text = { Text(stringResource(R.string.chat_menu_delete)) },
        leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null) },
        enabled = canManageSession,
        onClick = onDelete,
        colors = MenuDefaults.itemColors(textColor = error, leadingIconColor = error),
        modifier = Modifier.testTag("chat_menu_delete"),
    )
}

@Composable
private fun MenuRow(
    label: Int,
    icon: ImageVector,
    tag: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = { Text(stringResource(label)) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        enabled = enabled,
        onClick = onClick,
        modifier = Modifier.testTag(tag),
    )
}

@Composable
private fun MenuDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(vertical = 4.dp, horizontal = 12.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
    )
}
