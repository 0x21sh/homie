package com.m57.hermescontrol.ui.inbox

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.MarkEmailUnread
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.ws.contract.InboxItem
import com.m57.hermescontrol.ui.common.ActionSheet
import com.m57.hermescontrol.ui.common.SheetHeader
import com.m57.hermescontrol.ui.common.SheetRow
import com.m57.hermescontrol.ui.common.TonalDivider

/**
 * Fork (homie): long-press sheet of one inbox message. One source for the Classic and the Halo
 * inbox list, so the entries, order, icons and enabled states never drift apart; only the sheet
 * look follows the active design.
 */
@Composable
internal fun InboxMessageMenu(
    item: InboxItem,
    readPending: Boolean,
    onDismiss: () -> Unit,
    onToggleRead: () -> Unit,
    onDelete: () -> Unit,
) {
    ActionSheet(onDismiss = onDismiss, modifier = Modifier.testTag("inbox_message_menu")) {
        SheetHeader(title = item.jobName.ifBlank { item.jobId }, onClose = onDismiss)
        SheetRow(
            label =
                stringResource(
                    if (item.unread) R.string.cron_inbox_action_mark_read else R.string.cron_inbox_action_mark_unread,
                ),
            icon = if (item.unread) Icons.Filled.MarkEmailRead else Icons.Filled.MarkEmailUnread,
            enabled = !readPending,
            onClick = {
                onDismiss()
                onToggleRead()
            },
            modifier = Modifier.testTag("inbox_message_toggle_read"),
        )
        TonalDivider()
        SheetRow(
            label = stringResource(R.string.cron_inbox_action_delete),
            icon = Icons.Filled.Delete,
            // The backend refuses to delete a session that is still running.
            supporting = if (item.running) stringResource(R.string.cron_inbox_delete_running) else null,
            enabled = !item.running,
            destructive = true,
            onClick = {
                onDismiss()
                onDelete()
            },
            modifier = Modifier.testTag("inbox_message_delete"),
        )
    }
}
