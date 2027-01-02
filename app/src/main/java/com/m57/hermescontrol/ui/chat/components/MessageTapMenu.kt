package com.m57.hermescontrol.ui.chat.components

import android.content.ClipData
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.MarkChatUnread
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupPositionProvider
import com.m57.hermescontrol.R
import com.m57.hermescontrol.applock.Dialog
import com.m57.hermescontrol.data.model.MessageReaction
import com.m57.hermescontrol.ui.chat.ChatMessage
import com.m57.hermescontrol.ui.chat.MessageRole
import kotlinx.coroutines.launch
import com.m57.hermescontrol.ui.common.ExpressiveTextButton as TextButton

/**
 * The part of the window the message menu may use, in window pixels. The chat list sets it to the visible
 * transcript, so the menu never lands on the floating header or on the composer.
 */
val LocalMessageMenuArea = compositionLocalOf<MutableState<Rect?>?> { null }

/**
 * Places the menu next to the press point and keeps it inside [area] (or the window when no area is known):
 * below the press when it fits, above otherwise.
 */
internal class MessageMenuPositionProvider(
    private val tap: IntOffset,
    private val area: Rect?,
    private val margin: Int,
    private val gap: Int,
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val left = (area?.left ?: 0f).toInt() + margin
        val right = (area?.right ?: windowSize.width.toFloat()).toInt() - margin
        val top = (area?.top ?: 0f).toInt() + margin
        val bottom = (area?.bottom ?: windowSize.height.toFloat()).toInt() - margin
        val tapX = anchorBounds.left + tap.x
        val tapY = anchorBounds.top + tap.y
        val x = (tapX - popupContentSize.width / 2).coerceIn(left, maxOf(left, right - popupContentSize.width))
        val below = tapY + gap
        val y =
            if (below + popupContentSize.height <= bottom) below else tapY - gap - popupContentSize.height
        return IntOffset(x, y.coerceIn(top, maxOf(top, bottom - popupContentSize.height)))
    }
}

/**
 * Long-pressing a message opens the GrokBot-style overlay ([MessageLongPressOverlay]): a reaction pill
 * above the message and an action card below (reply, mark unread, copy, select text, copy request ID,
 * report). [content] is the raw message text for copying; [selectionContent] optionally renders
 * formatted content inside the selection dialog instead of raw Markdown. [message] enables the
 * message-specific actions; without it only copy and select text are offered.
 */
@Composable
fun MessageTapMenu(
    content: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    message: ChatMessage? = null,
    showLocalReaction: Boolean = true,
    selectionContent: (@Composable () -> Unit)? = null,
    swipeToReply: Boolean = false,
    block: @Composable () -> Unit,
) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val haptic = rememberLongPressHaptic()
    val actions = LocalMessageMenuActions.current
    val copyLabel = stringResource(R.string.chat_message_copy_short)
    val selectTextLabel = stringResource(R.string.chat_message_select_text)
    val replyLabel = stringResource(R.string.chat_message_reply)
    val unreadLabel = stringResource(R.string.chat_message_mark_unread)
    val requestIdLabel = stringResource(R.string.chat_message_copy_request_id)
    val reportLabel = stringResource(R.string.chat_message_report)
    val pinLabel = stringResource(R.string.chat_message_pin)
    val unpinLabel = stringResource(R.string.chat_message_unpin)
    val pinnedLabel = stringResource(R.string.chat_message_pinned_label)
    var menuOpen by remember { mutableStateOf(false) }
    var selecting by remember { mutableStateOf(false) }
    var bounds by remember { mutableStateOf<Rect?>(null) }
    val reactionKey = message?.id
    val localReaction = rememberLocalReaction(reactionKey)
    val alignEnd = message?.role == MessageRole.USER
    val pinned = message != null && actions.isMessagePinned?.invoke(message) == true
    val onTogglePin = actions.onTogglePin?.takeIf { message != null }

    val copy: (String) -> Unit = { text ->
        scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(null, text))) }
    }
    val requestId = message?.let { it.restId ?: it.id }
    val onReply = actions.onReply?.takeIf { message != null }
    val entries =
        buildList {
            if (onReply != null && message != null) {
                add(
                    MessageMenuEntry(replyLabel, Icons.AutoMirrored.Filled.Reply, 0, "message_menu_reply") {
                        onReply(message)
                    },
                )
            }
            actions.onMarkUnread?.let {
                add(MessageMenuEntry(unreadLabel, Icons.Filled.MarkChatUnread, 0, "message_menu_unread", onClick = it))
            }
            if (onTogglePin != null && message != null) {
                add(
                    MessageMenuEntry(
                        label = if (pinned) unpinLabel else pinLabel,
                        icon = if (pinned) Icons.Outlined.PushPin else Icons.Filled.PushPin,
                        group = 0,
                        testTag = if (pinned) "message_menu_unpin" else "message_menu_pin",
                    ) {
                        onTogglePin(message)
                    },
                )
            }
            add(MessageMenuEntry(copyLabel, Icons.Filled.ContentCopy, 1, "message_menu_copy") { copy(content) })
            add(
                MessageMenuEntry(selectTextLabel, Icons.Filled.SelectAll, 1, "message_menu_select") {
                    selecting = true
                },
            )
            if (requestId != null) {
                add(
                    MessageMenuEntry(requestIdLabel, Icons.Filled.Tag, 1, "message_menu_request_id") {
                        copy(requestId)
                    },
                )
            }
            actions.onReport?.let { report ->
                add(
                    MessageMenuEntry(reportLabel, Icons.Filled.Flag, 2, "message_menu_report", destructive = true) {
                        report(content)
                    },
                )
            }
        }

    Column(
        modifier = modifier,
        horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start,
    ) {
        if (pinned) {
            Row(
                modifier =
                    Modifier
                        .padding(bottom = 2.dp)
                        .testTag("message_pinned_indicator")
                        .semantics { contentDescription = pinnedLabel },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.PushPin,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(12.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = pinnedLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Box(
            modifier =
                if (enabled && content.isNotBlank()) {
                    // Use long-press so scrolling and link taps never trigger the menu accidentally,
                    // and expose the same actions via semantics for TalkBack and keyboard users.
                    Modifier
                        .onGloballyPositioned { bounds = it.boundsInWindow() }
                        .semantics {
                            customActions =
                                entries.map { entry ->
                                    CustomAccessibilityAction(entry.label) {
                                        entry.onClick()
                                        true
                                    }
                                }
                        }.pointerInput(Unit) {
                            detectTapGestures(
                                onLongPress = {
                                    haptic()
                                    menuOpen = true
                                },
                            )
                        }
                } else {
                    Modifier
                },
        ) {
            if (swipeToReply && enabled && content.isNotBlank() &&
                message != null && onReply != null
            ) {
                SwipeToReply(messageId = message.id, onReply = { onReply(message) }, content = block)
            } else {
                block()
            }
        }
        if (showLocalReaction && localReaction != null) {
            MessageReactionChips(
                reactions = listOf(MessageReaction(localReaction, LOCAL_REACTION_AUTHOR)),
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }

    if (menuOpen) {
        MessageLongPressOverlay(
            anchor = bounds,
            alignEnd = alignEnd,
            selectedReaction = localReaction,
            onReact = reactionKey?.let { key -> { emoji -> ChatLocalReactions.toggle(key, emoji) } },
            entries = entries,
            onDismiss = { menuOpen = false },
            preview = { block() },
        )
    }

    if (selecting) {
        Dialog(onDismissRequest = { selecting = false }) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SelectionContainer(
                        modifier =
                            Modifier
                                .heightIn(max = 420.dp)
                                .verticalScroll(rememberScrollState()),
                    ) {
                        if (selectionContent != null) {
                            selectionContent()
                        } else {
                            Text(text = content, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    TextButton(
                        onClick = { selecting = false },
                        modifier = Modifier.align(Alignment.End),
                    ) {
                        Text(stringResource(R.string.action_close))
                    }
                }
            }
        }
    }
}

/** Reports the visible part of the transcript (below [topInsetPx], above the composer) to the message menus. */
fun Modifier.reportMessageMenuArea(
    area: MutableState<Rect?>,
    topInsetPx: Float,
): Modifier =
    onGloballyPositioned {
        val bounds = it.boundsInWindow()
        area.value = Rect(bounds.left, bounds.top + topInsetPx, bounds.right, bounds.bottom)
    }
