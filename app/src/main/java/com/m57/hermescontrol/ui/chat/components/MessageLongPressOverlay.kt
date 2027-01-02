package com.m57.hermescontrol.ui.chat.components

import android.os.Build
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m57.hermescontrol.R
import com.m57.hermescontrol.applock.Dialog
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.model.MessageReaction
import com.m57.hermescontrol.theme.LongPressScrim
import com.m57.hermescontrol.theme.Motion
import com.m57.hermescontrol.theme.rememberAnimationsEnabled
import com.m57.hermescontrol.ui.chat.ChatMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

// Fork (homie): GrokBot-style long-press overlay for chat messages — blurred scrim, floating
// reaction pill above the message and a floating action card below it.

/** Quick reactions shown in the pill, in GrokBot order. */
internal val QuickReactions = listOf("👍", "👎", "❤️", "😂", "🎉", "😮")

/** Extra reactions revealed by the pill's + button. */
internal val MoreReactions = listOf("🙏", "🔥", "👀", "💯", "🤔", "😢", "👏", "✅")

/**
 * Chat-level actions the message menu can offer. The chat screen provides them; a bubble
 * rendered elsewhere (previews, tests) gets the empty default and shows only copy/select.
 */
data class MessageMenuActions(
    val onReply: ((ChatMessage) -> Unit)? = null,
    val onMarkUnread: (() -> Unit)? = null,
    val onReport: ((String) -> Unit)? = null,
    val isMessagePinned: ((ChatMessage) -> Boolean)? = null,
    val onTogglePin: ((ChatMessage) -> Unit)? = null,
)

val LocalMessageMenuActions = compositionLocalOf { MessageMenuActions() }

/**
 * Reactions set on this phone. The gateway has no RPC to store a reaction, so they live in
 * memory for the app session and are drawn next to the server-side tapbacks.
 */
object ChatLocalReactions {
    private val state = MutableStateFlow<Map<String, String>>(emptyMap())
    val reactions: StateFlow<Map<String, String>> = state.asStateFlow()

    /** Sets [emoji] on [messageId], or clears it when it is already the chosen one. */
    fun toggle(
        messageId: String,
        emoji: String,
    ) {
        state.update { if (it[messageId] == emoji) it - messageId else it + (messageId to emoji) }
    }
}

internal const val LOCAL_REACTION_AUTHOR = "me"

/** [reactions] plus this phone's local reaction for the message, without duplicating an own emoji. */
internal fun withLocalReaction(
    reactions: List<MessageReaction>,
    local: String?,
): List<MessageReaction> =
    if (local == null || reactions.any { it.emoji == local }) {
        reactions
    } else {
        reactions + MessageReaction(emoji = local, author = LOCAL_REACTION_AUTHOR)
    }

@Composable
fun rememberLocalReaction(messageId: String?): String? {
    val all by ChatLocalReactions.reactions.collectAsStateWithLifecycle()
    return messageId?.let { all[it] }
}

/** A stronger tick than a click, honouring the app's haptic-feedback switch. */
@Composable
internal fun rememberLongPressHaptic(): () -> Unit {
    val haptic = LocalHapticFeedback.current
    val enabled by AuthManager.hapticFeedbackEnabledFlow.collectAsStateWithLifecycle()
    return remember(haptic, enabled) {
        { if (enabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
    }
}

internal data class MessageMenuEntry(
    val label: String,
    val icon: ImageVector,
    val group: Int,
    val testTag: String? = null,
    val destructive: Boolean = false,
    val onClick: () -> Unit,
)

private val OverlayCardShape = RoundedCornerShape(22.dp)

/**
 * Full-screen overlay for a long-pressed message. [anchor] is the message's window bounds; when it
 * fits, [preview] is redrawn there undimmed, the reaction pill floats above and the card below.
 * Every exit animates out first and then runs the chosen action.
 */
@Composable
internal fun MessageLongPressOverlay(
    anchor: Rect?,
    alignEnd: Boolean,
    selectedReaction: String?,
    onReact: ((String) -> Unit)?,
    entries: List<MessageMenuEntry>,
    onDismiss: () -> Unit,
    preview: @Composable () -> Unit,
) {
    val animate = rememberAnimationsEnabled()
    val visible = remember { MutableTransitionState(false) }
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var closing by remember { mutableStateOf(false) }
    val close: ((() -> Unit)?) -> Unit = { action ->
        if (!closing) {
            pendingAction = action
            closing = true
        }
    }
    visible.targetState = !closing
    LaunchedEffect(closing, visible.isIdle, visible.currentState) {
        if (closing && visible.isIdle && !visible.currentState) {
            onDismiss()
            pendingAction?.invoke()
        }
    }

    val transition = rememberTransition(visible, label = "messageOverlay")
    val progress by transition.animateFloat(
        transitionSpec = {
            if (!animate) {
                tween(0)
            } else if (targetState) {
                tween(Motion.DURATION_MEDIUM_MS, easing = Motion.EmphasizedDecelerate)
            } else {
                tween(Motion.DURATION_SHORT_MS, easing = Motion.EmphasizedAccelerate)
            }
        },
        label = "progress",
    ) { if (it) 1f else 0f }

    Dialog(
        onDismissRequest = { close(null) },
        properties =
            DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
    ) {
        BlurBehindWindow(radiusDp = 24)
        val density = LocalDensity.current
        val topInset = WindowInsets.statusBars.getTop(density)
        val bottomInset = WindowInsets.navigationBars.getBottom(density)
        val margin = with(density) { 12.dp.roundToPx() }
        val gap = with(density) { 10.dp.roundToPx() }
        // The theme scrim token is a light colour in light presets; the overlay always dims with black.
        val scrimAlpha = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) 0.5f else 0.3f
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(LongPressScrim.copy(alpha = scrimAlpha * progress))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { close(null) },
                        ).testTag("message_overlay_scrim"),
            )
            Layout(
                modifier = Modifier.fillMaxSize(),
                content = {
                    Box(
                        modifier =
                            Modifier.graphicsLayer {
                                alpha = progress
                                val s = 0.7f + 0.3f * progress
                                scaleX = s
                                scaleY = s
                                transformOrigin = TransformOrigin(if (alignEnd) 1f else 0f, 1f)
                            },
                    ) {
                        if (onReact != null) {
                            ReactionPill(
                                selected = selectedReaction,
                                onPick = { emoji -> close { onReact(emoji) } },
                            )
                        }
                    }
                    Box { preview() }
                    Box(
                        modifier =
                            Modifier.graphicsLayer {
                                alpha = progress
                                val s = 0.9f + 0.1f * progress
                                scaleX = s
                                scaleY = s
                                transformOrigin = TransformOrigin(if (alignEnd) 1f else 0f, 0f)
                            },
                    ) {
                        MessageActionCard(entries = entries, onPick = { action -> close(action) })
                    }
                },
            ) { measurables, constraints ->
                val loose = constraints.copy(minWidth = 0, minHeight = 0)
                val width = constraints.maxWidth
                val height = constraints.maxHeight
                val top = topInset + margin
                val bottom = height - bottomInset - margin
                val pill = measurables[0].measure(loose.copy(maxWidth = width - 2 * margin))
                val card = measurables[2].measure(loose.copy(maxWidth = width - 2 * margin))
                val space = bottom - top
                val needed = pill.height + card.height + 2 * gap
                val previewHeightLimit = space - needed
                val anchorH = anchor?.height?.toInt() ?: 0
                val showPreview = anchor != null && anchorH in 1..previewHeightLimit && anchor.width >= 1f
                val preview =
                    if (showPreview) {
                        val w = anchor!!.width.toInt()
                        measurables[1].measure(Constraints(minWidth = w, maxWidth = w, minHeight = 0))
                    } else {
                        null
                    }
                layout(width, height) {
                    fun xFor(itemWidth: Int): Int {
                        val raw =
                            if (anchor == null) {
                                (width - itemWidth) / 2
                            } else if (alignEnd) {
                                anchor.right.toInt() - itemWidth
                            } else {
                                anchor.left.toInt()
                            }
                        return raw.coerceIn(margin, maxOf(margin, width - margin - itemWidth))
                    }
                    if (preview != null && anchor != null) {
                        val minY = top + pill.height + gap
                        val maxY = bottom - card.height - gap - preview.height
                        val y = anchor.top.toInt().coerceIn(minY, maxOf(minY, maxY))
                        preview.place(anchor.left.toInt(), y)
                        pill.place(xFor(pill.width), y - gap - pill.height)
                        card.place(xFor(card.width), y + preview.height + gap)
                    } else {
                        // Message too tall (or unknown): stack pill and card around the middle.
                        val startY = top + ((space - needed) / 2).coerceAtLeast(0)
                        pill.place(xFor(pill.width), startY)
                        card.place(xFor(card.width), startY + pill.height + 2 * gap)
                    }
                }
            }
        }
    }
}

/** Turns on window blur behind the dialog (API 31+); older devices keep the plain dim scrim. */
@Composable
private fun BlurBehindWindow(radiusDp: Int) {
    val view = LocalView.current
    val density = LocalDensity.current
    DisposableEffect(view) {
        val window = (view.parent as? DialogWindowProvider)?.window
        if (window != null) {
            window.setDimAmount(0f)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                window.attributes =
                    window.attributes.apply {
                        blurBehindRadius = with(density) { radiusDp.dp.roundToPx() }
                    }
            }
        }
        onDispose {}
    }
}

@Composable
private fun ReactionPill(
    selected: String?,
    onPick: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 10.dp,
        modifier = Modifier.testTag("message_reaction_pill"),
    ) {
        Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                QuickReactions.forEach { emoji -> ReactionButton(emoji, emoji == selected, onPick) }
                val moreLabel =
                    stringResource(
                        if (expanded) R.string.chat_message_reactions_less else R.string.chat_message_reactions_more,
                    )
                Box(
                    modifier =
                        Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            .clickable { expanded = !expanded }
                            .semantics {
                                contentDescription = moreLabel
                                role = Role.Button
                            },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Filled.Close else Icons.Filled.Add,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Row(horizontalArrangement = Arrangement.Start) {
                    MoreReactions.forEach { emoji -> ReactionButton(emoji, emoji == selected, onPick, size = 36) }
                }
            }
        }
    }
}

@Composable
private fun ReactionButton(
    emoji: String,
    isSelected: Boolean,
    onPick: (String) -> Unit,
    size: Int = 40,
) {
    Box(
        modifier =
            Modifier
                .size(size.dp)
                .clip(CircleShape)
                .then(
                    if (isSelected) {
                        Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))
                    } else {
                        Modifier
                    },
                ).clickable { onPick(emoji) }
                .semantics {
                    role = Role.Button
                    selected = isSelected
                },
        contentAlignment = Alignment.Center,
    ) {
        Text(text = emoji, fontSize = (size * 0.55f).sp)
    }
}

@Composable
private fun MessageActionCard(
    entries: List<MessageMenuEntry>,
    onPick: (() -> Unit) -> Unit,
) {
    Surface(
        shape = OverlayCardShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 12.dp,
        modifier = Modifier.testTag("message_action_card"),
    ) {
        Column(modifier = Modifier.width(260.dp).padding(vertical = 6.dp)) {
            var lastGroup: Int? = null
            entries.forEach { entry ->
                if (lastGroup != null && entry.group != lastGroup) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp, horizontal = 12.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                }
                lastGroup = entry.group
                val tint =
                    if (entry.destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { onPick(entry.onClick) }
                            .padding(horizontal = 16.dp)
                            .then(entry.testTag?.let { Modifier.testTag(it) } ?: Modifier)
                            .semantics { role = Role.Button },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(entry.icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(14.dp))
                    Text(text = entry.label, color = tint, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}
