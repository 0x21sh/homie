package com.m57.hermescontrol.ui.bots

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.model.SessionInfo
import com.m57.hermescontrol.theme.unreadChatCard
import com.m57.hermescontrol.ui.common.UnreadTimestamp
import com.m57.hermescontrol.ui.common.rememberHapticClick
import com.m57.hermescontrol.ui.sessions.activityEpochSeconds
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val ChatCardShape = RoundedCornerShape(16.dp)
private val ChatTileShape = RoundedCornerShape(12.dp)
private val ChatCheckShape = RoundedCornerShape(7.dp)

/** Fork (homie): bot chats list card — 16dp card, tile, 2-line preview, time/unread dot/pin. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun BotRecentChatRow(
    session: SessionInfo,
    isUnread: Boolean,
    isSelecting: Boolean,
    isSelected: Boolean,
    isDeleting: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleSelection: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = rememberHapticClick()
    val preview = session.preview?.takeIf { it.isNotBlank() }
    val title = session.botChatTitle
    val cardColor = if (isUnread) scheme.unreadChatCard else scheme.surfaceContainerHigh
    val borderColor =
        when {
            isSelected -> scheme.primary
            isUnread -> scheme.primary.copy(alpha = 0.42f)
            else -> scheme.outlineVariant
        }
    val borderWidth = if (isSelected) 2.dp else 1.dp
    val highlight = scheme.onSurface.copy(alpha = 0.05f)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("bot_chat_card_${session.id}")
                .clip(ChatCardShape)
                .background(cardColor)
                .then(
                    if (isSelected) {
                        Modifier.background(
                            Brush.verticalGradient(
                                listOf(
                                    scheme.primary.copy(alpha = 0.14f),
                                    scheme.primary.copy(alpha = 0.04f),
                                ),
                            ),
                        )
                    } else {
                        Modifier
                    },
                ).border(borderWidth, borderColor, ChatCardShape)
                .drawBehind {
                    drawRect(highlight, topLeft = Offset.Zero, size = Size(size.width, 1.dp.toPx()))
                }.combinedClickable(
                    onLongClickLabel = stringResource(R.string.bot_chat_actions),
                    onLongClick = {
                        if (!isSelecting) {
                            haptic()
                            onLongClick()
                        }
                    },
                    onClick = {
                        haptic()
                        if (isSelecting) onToggleSelection() else onClick()
                    },
                ).alpha(if (isDeleting) 0.5f else 1f)
                .padding(
                    horizontal = if (isSelected) 13.dp else 14.dp,
                    vertical = if (isSelected) 11.dp else 12.dp,
                ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (isSelecting) {
            SelectionCheckbox(
                checked = isSelected,
                label = stringResource(R.string.sessions_select_chat),
                onToggle = onToggleSelection,
                modifier = Modifier.padding(top = 6.dp),
            )
        } else {
            BotChatTile(isUnread = isUnread)
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = session.botChatLabel(),
                style =
                    MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 15.sp,
                        lineHeight = 19.sp,
                        fontWeight = if (isUnread) FontWeight.Bold else FontWeight.Medium,
                    ),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (preview != null && title != null && preview != title) {
                Text(
                    text = preview,
                    style =
                        MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 12.5.sp,
                            lineHeight = 17.sp,
                        ),
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Column(
            modifier = Modifier.padding(top = 1.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            session.activityEpochSeconds()?.let { timestamp ->
                val zone = ZoneId.systemDefault()
                val time = Instant.ofEpochMilli((timestamp * 1000).toLong()).atZone(zone)
                val pattern = if (time.toLocalDate() == LocalDate.now(zone)) "HH:mm" else "dd.MM. HH:mm"
                val stamp = time.format(DateTimeFormatter.ofPattern(pattern))
                val unreadDescription = stringResource(R.string.bots_status_unread)
                UnreadTimestamp(
                    timestamp = stamp,
                    unread = isUnread,
                    color = scheme.onSurfaceVariant,
                    style =
                        MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 12.sp,
                            lineHeight = 15.sp,
                            fontWeight = if (isUnread) FontWeight.SemiBold else FontWeight.Normal,
                            fontFeatureSettings = "tnum",
                        ),
                    showInlineMarker = false,
                    modifier = Modifier.semantics { if (isUnread) stateDescription = unreadDescription },
                )
            }
            if (isUnread) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(scheme.primary))
            }
            if (session.pinned == true) {
                Icon(
                    imageVector = Icons.Filled.PushPin,
                    contentDescription = stringResource(R.string.sessions_pinned_indicator),
                    tint = scheme.primary,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
    }
}

@Composable
private fun BotChatTile(isUnread: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val highlight = scheme.onSurface.copy(alpha = 0.07f)
    Box(
        modifier =
            Modifier
                .size(40.dp)
                .clip(ChatTileShape)
                .background(if (isUnread) scheme.primaryContainer else scheme.surfaceContainerHighest)
                .then(
                    if (isUnread) {
                        Modifier.border(2.dp, scheme.primary.copy(alpha = 0.5f), ChatTileShape)
                    } else {
                        Modifier
                    },
                ).drawBehind {
                    drawRect(highlight, topLeft = Offset.Zero, size = Size(size.width, 1.dp.toPx()))
                },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.Chat,
            contentDescription = null,
            tint = if (isUnread) scheme.primary else scheme.onSurfaceVariant,
            modifier = Modifier.size(19.dp),
        )
    }
}

@Composable
private fun SelectionCheckbox(
    checked: Boolean,
    label: String,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = rememberHapticClick()
    Box(
        modifier =
            modifier
                .size(22.dp)
                .clip(ChatCheckShape)
                .background(if (checked) scheme.primary else Color.Transparent)
                .then(
                    if (checked) {
                        Modifier
                    } else {
                        Modifier.border(2.dp, scheme.outline, ChatCheckShape)
                    },
                ).toggleable(
                    value = checked,
                    role = Role.Checkbox,
                    onValueChange = {
                        haptic()
                        onToggle()
                    },
                ).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        if (checked) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = scheme.onPrimary,
                modifier = Modifier.size(15.dp),
            )
        }
    }
}
