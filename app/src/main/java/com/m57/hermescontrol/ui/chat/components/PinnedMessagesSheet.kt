package com.m57.hermescontrol.ui.chat.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.applock.ModalBottomSheet
import com.m57.hermescontrol.data.session.PinnedMessage
import com.m57.hermescontrol.ui.common.HermesIconButton
import com.m57.hermescontrol.ui.common.SheetHeader

/** Compact entry to this chat's pinned-message list; visible only while this chat has pins. */
@Composable
fun PinnedMessagesBanner(
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick).testTag("pinned_messages_banner"),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.PushPin,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = stringResource(R.string.chat_pinned_open, count),
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PinnedMessagesSheet(
    pins: List<PinnedMessage>,
    onDismiss: () -> Unit,
    onJump: (PinnedMessage) -> Unit,
    onUnpin: (PinnedMessage) -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
            SheetHeader(title = stringResource(R.string.chat_pinned_title), onClose = onDismiss)
            Text(
                text = stringResource(R.string.chat_pinned_subtitle),
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (pins.isEmpty()) {
                Text(
                    text = stringResource(R.string.chat_pinned_empty),
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp)) {
                    items(items = pins, key = { it.messageId + ":" + it.rowId }) { pin ->
                        PinnedMessageRow(pin = pin, onJump = onJump, onUnpin = onUnpin)
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun PinnedMessageRow(
    pin: PinnedMessage,
    onJump: (PinnedMessage) -> Unit,
    onUnpin: (PinnedMessage) -> Unit,
) {
    val roleLabel =
        when (pin.role) {
            "USER" -> stringResource(R.string.chat_pinned_role_user)
            "ASSISTANT" -> stringResource(R.string.chat_pinned_role_assistant)
            else -> stringResource(R.string.chat_pinned_role_message)
        }
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        leadingContent = {
            Icon(
                imageVector = if (pin.unavailable) Icons.Filled.LinkOff else Icons.Filled.PushPin,
                contentDescription = null,
                tint =
                    if (pin.unavailable) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                modifier = Modifier.size(20.dp),
            )
        },
        supportingContent = {
            Column {
                Text(
                    text = roleLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (pin.unavailable) {
                    Text(
                        text = stringResource(R.string.chat_pinned_unavailable),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        headlineContent = {
            Text(
                text = pin.preview.ifBlank { stringResource(R.string.chat_pinned_preview_fallback) },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color =
                    if (pin.unavailable) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
            )
        },
        trailingContent = {
            HermesIconButton(
                imageVector = Icons.Outlined.PushPin,
                label = stringResource(R.string.chat_pinned_unpin),
                onClick = { onUnpin(pin) },
                modifier = Modifier.testTag("pinned_message_unpin"),
            )
        },
        modifier =
            Modifier
                .clickable(enabled = !pin.unavailable) { onJump(pin) }
                .testTag("pinned_message_${pin.messageId}"),
    )
}
