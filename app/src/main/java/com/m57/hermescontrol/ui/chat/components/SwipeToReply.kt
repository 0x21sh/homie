package com.m57.hermescontrol.ui.chat.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m57.hermescontrol.data.local.AuthManager
import kotlin.math.abs
import kotlin.math.roundToInt

private val ReplyThreshold = 56.dp
private val MaxTravel = 64.dp
private val IndicatorSize = 32.dp

private class ReplyGesture {
    var excluded = false
    var coordinates: LayoutCoordinates? = null
}

internal val LocalReplyScrollState = staticCompositionLocalOf<ScrollableState?> { null }

private val LocalReplyGesture = staticCompositionLocalOf<ReplyGesture?> { null }

/** Give a child surface the entire gesture, even when its scroll position is already at an edge. */
@Composable
internal fun Modifier.excludeSwipeToReply(): Modifier {
    val gesture = LocalReplyGesture.current ?: return this
    return pointerInput(gesture) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            gesture.excluded = true
        }
    }
}

@Composable
internal fun SwipeToReply(
    messageId: String,
    onReply: (() -> Unit)?,
    content: @Composable () -> Unit,
) {
    if (onReply == null) {
        content()
        return
    }

    val gesture = remember(messageId) { ReplyGesture() }
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val sign = if (direction == LayoutDirection.Ltr) 1 else -1
    val scrollState = LocalReplyScrollState.current
    val view = LocalView.current
    val insets = WindowInsets.systemGestures
    val haptic = LocalHapticFeedback.current
    val hapticsEnabled by AuthManager.hapticFeedbackEnabledFlow.collectAsStateWithLifecycle()
    val onThreshold by rememberUpdatedState {
        if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
    }
    val reply by rememberUpdatedState(onReply)
    var displacement by remember(messageId) { mutableFloatStateOf(0f) }
    var indicatorTop by remember(messageId) { mutableIntStateOf(0) }
    val indicatorSize = with(density) { IndicatorSize.roundToPx() }
    val threshold = with(density) { ReplyThreshold.toPx() }
    val travel = with(density) { MaxTravel.toPx() }
    val offset by animateFloatAsState(
        targetValue = displacement,
        animationSpec = if (displacement > 0f) snap() else spring(),
        label = "Reply swipe",
    )
    val armed = displacement >= threshold
    val colors = MaterialTheme.colorScheme

    Box(
        modifier =
            Modifier
                .onGloballyPositioned { gesture.coordinates = it }
                .pointerInput(gesture, sign, threshold, travel, indicatorSize, insets, view, scrollState) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        gesture.excluded = false
                        // Descendants mark excluded hit regions in Initial before this Main pass.
                        awaitPointerEvent()
                        if (gesture.excluded || down.type != PointerType.Touch ||
                            scrollState?.isScrollInProgress == true
                        ) {
                            return@awaitEachGesture
                        }

                        val coordinates = gesture.coordinates ?: return@awaitEachGesture
                        if (!coordinates.isAttached) return@awaitEachGesture
                        val x = coordinates.localToWindow(down.position).x
                        if (x < insets.getLeft(this, direction) ||
                            x >= view.rootView.width - insets.getRight(this, direction)
                        ) {
                            return@awaitEachGesture
                        }

                        var dragging = false
                        var feltThreshold = false
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val pointer = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (event.changes.any { it.id != down.id && it.pressed } ||
                                    pointer.isConsumed || scrollState?.isScrollInProgress == true
                                ) {
                                    break
                                }

                                if (!pointer.pressed) {
                                    if (dragging) {
                                        pointer.consume()
                                        if (displacement >= threshold) reply()
                                    }
                                    break
                                }

                                val dx = (pointer.position.x - down.position.x) * sign
                                if (!dragging) {
                                    val dy = abs(pointer.position.y - down.position.y)
                                    val slop = viewConfiguration.touchSlop
                                    if (abs(dx) <= slop && dy <= slop) continue
                                    if (dx <= slop || dx <= dy ||
                                        pointer.uptimeMillis - down.uptimeMillis >=
                                        viewConfiguration.longPressTimeoutMillis
                                    ) {
                                        break
                                    }
                                    val maxTop = (size.height - indicatorSize).coerceAtLeast(0)
                                    indicatorTop =
                                        (down.position.y.roundToInt() - indicatorSize / 2).coerceIn(0, maxTop)
                                    dragging = true
                                }

                                pointer.consume()
                                displacement = dx.coerceIn(0f, travel)
                                if (displacement >= threshold && !feltThreshold) {
                                    feltThreshold = true
                                    onThreshold()
                                }
                            }
                        } finally {
                            displacement = 0f
                        }
                    }
                },
    ) {
        if (offset >= indicatorSize) {
            Box(
                modifier =
                    Modifier
                        .align(Alignment.TopStart)
                        .offset { IntOffset(0, indicatorTop) }
                        .size(IndicatorSize)
                        .background(
                            if (armed) colors.primaryContainer else Color.Transparent,
                            CircleShape,
                        ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Reply,
                    contentDescription = null,
                    tint = if (armed) colors.onPrimaryContainer else colors.onSurface,
                )
            }
        }
        Box(Modifier.graphicsLayer { translationX = offset * sign }) {
            CompositionLocalProvider(LocalReplyGesture provides gesture, content = content)
        }
    }
}
