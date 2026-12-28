package com.m57.hermescontrol.ui.sessions.components

import android.content.res.Configuration
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.theme.HermesControlTheme
import com.m57.hermescontrol.theme.LocalSpacing
import com.m57.hermescontrol.ui.common.ActionSheet
import com.m57.hermescontrol.ui.common.SheetHeader
import com.m57.hermescontrol.ui.common.SheetRow
import com.m57.hermescontrol.ui.common.TonalDivider

@Composable
internal fun SessionActionMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (!expanded) return
    ActionSheet(onDismiss = onDismiss, modifier = Modifier.testTag("session_action_menu"), content = content)
}

@Composable
internal fun SessionActionItems(
    title: String,
    onDismiss: () -> Unit,
    isDeleting: Boolean,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    isPinned: Boolean = false,
    onTogglePin: (() -> Unit)? = null,
    isArchived: Boolean = false,
    onToggleArchive: (() -> Unit)? = null,
    onSelect: (() -> Unit)? = null,
    historyActionsEnabled: Boolean = true,
    canCloseSession: Boolean = true,
    canCloseSessionHint: String? = null,
    leadingActions: @Composable () -> Unit = {},
) {
    val spacing = LocalSpacing.current
    val canDelete = !isDeleting && canCloseSession

    fun closing(action: () -> Unit): () -> Unit =
        {
            onDismiss()
            action()
        }

    SheetHeader(title = title.ifBlank { stringResource(R.string.history_untitled) }, onClose = onDismiss)
    leadingActions()
    SheetRow(
        label = stringResource(R.string.sessions_action_rename),
        icon = Icons.Filled.Edit,
        enabled = !isDeleting,
        onClick = closing(onRename),
        modifier = Modifier.testTag("session_action_rename"),
    )
    if (onTogglePin != null) {
        SheetRow(
            label = stringResource(if (isPinned) R.string.sessions_action_unpin else R.string.sessions_action_pin),
            icon = if (isPinned) Icons.Outlined.PushPin else Icons.Filled.PushPin,
            enabled = historyActionsEnabled && !isDeleting,
            onClick = closing(onTogglePin),
        )
    }
    if (onToggleArchive != null) {
        SheetRow(
            label =
                stringResource(
                    if (isArchived) R.string.sessions_action_unarchive else R.string.sessions_action_archive,
                ),
            icon = if (isArchived) Icons.Filled.Unarchive else Icons.Filled.Archive,
            enabled = historyActionsEnabled && !isDeleting && (isArchived || canCloseSession),
            onClick = closing(onToggleArchive),
        )
    }
    if (onSelect != null) {
        SheetRow(
            label = stringResource(R.string.sessions_action_select),
            icon = Icons.Filled.CheckCircle,
            enabled = !isDeleting,
            onClick = closing(onSelect),
        )
    }
    TonalDivider()
    SheetRow(
        label = stringResource(R.string.action_delete),
        icon = Icons.Filled.Delete,
        destructive = true,
        enabled = canDelete,
        onClick = closing(onDelete),
        modifier = Modifier.testTag("session_action_delete"),
    )
    if (!canCloseSession && canCloseSessionHint != null) {
        Text(
            text = canCloseSessionHint,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = spacing.sm),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Preview(name = "Chat actions", widthDp = 240)
@Preview(name = "History actions", widthDp = 240, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Narrow RTL, large text", widthDp = 240, fontScale = 1.5f, locale = "ar")
@Composable
private fun SessionActionMenuPreview() {
    val isDark = androidx.compose.foundation.isSystemInDarkTheme()
    val direction =
        if (androidx.compose.ui.platform.LocalConfiguration.current.layoutDirection ==
            android.view.View.LAYOUT_DIRECTION_RTL
        ) {
            androidx.compose.ui.unit.LayoutDirection.Rtl
        } else {
            androidx.compose.ui.unit.LayoutDirection.Ltr
        }
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalLayoutDirection provides direction,
    ) {
        HermesControlTheme {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.medium) {
                Column(Modifier.padding(vertical = LocalSpacing.current.sm)) {
                    SessionActionItems(
                        title = stringResource(R.string.history_untitled),
                        onDismiss = {},
                        isDeleting = false,
                        onRename = {},
                        onDelete = {},
                        isPinned = isDark,
                        isArchived = isDark,
                        onTogglePin = {},
                        onToggleArchive = {},
                        onSelect = if (isDark) ({}) else null,
                    )
                }
            }
        }
    }
}
