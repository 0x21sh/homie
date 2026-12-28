package com.m57.hermescontrol.ui.home

import androidx.compose.animation.core.InfiniteTransition
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.ui.common.TonalDefaults

private const val RING_TURN_MILLIS = 1_800
private const val RING_SWEEP_DEGREES = 290f
private const val MAX_BADGE_COUNT = 99

/** Hero: 3dp ring, 6dp away from the picture. */
internal val HomeHeroSize = 128.dp
internal val HomeHeroRingStroke = 3.dp
internal val HomeHeroRingMargin = 9.dp
internal val HomeHeroPackIconSize = 200.dp

// Bundled pack artwork fits within 37% of the square's width from its center.
internal fun homePackArtworkDiameter(packSize: Dp): Dp = packSize * 0.76f

/** Box size a pack icon needs so its artwork is as wide as a photo of [diameter]. */
internal fun homePackIconSize(diameter: Dp): Dp = diameter / 0.76f

/** One shared rotation (0..360) for every work ring on Home; null when idle or motion is reduced. */
@Composable
internal fun rememberHomeBotRingAngle(
    motion: InfiniteTransition?,
    anyWorking: Boolean,
): State<Float>? =
    if (anyWorking) {
        motion?.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(durationMillis = RING_TURN_MILLIS, easing = LinearEasing)),
            label = "bot work ring",
        )
    } else {
        null
    }

/**
 * Work ring along the inner edge of the bounds: an accent arc with a soft tail. The angle is read
 * in the draw phase only. A null [angle] (reduced motion) rests as a closed ring.
 */
internal fun Modifier.homeWorkRing(
    visible: Boolean,
    angle: State<Float>?,
    color: Color,
    stroke: Dp,
): Modifier =
    if (!visible) {
        this
    } else {
        drawWithCache {
            val width = stroke.toPx()
            val topLeft = Offset(width / 2f, width / 2f)
            val arcSize = Size(size.width - width, size.height - width)
            val tail =
                Brush.sweepGradient(
                    0f to color.copy(alpha = 0f),
                    RING_SWEEP_DEGREES / 360f to color,
                    // The round head reaches past the sweep; keep it solid there, clear at the tail.
                    0.9f to color,
                    0.91f to color.copy(alpha = 0f),
                )
            onDrawBehind {
                if (angle == null) {
                    drawCircle(color = color, radius = arcSize.minDimension / 2f, style = Stroke(width))
                } else {
                    rotate(angle.value) {
                        drawArc(
                            brush = tail,
                            startAngle = 0f,
                            sweepAngle = RING_SWEEP_DEGREES,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width, cap = StrokeCap.Round),
                        )
                    }
                }
            }
        }
    }

/** Unread marker: a calm accent dot for one chat, a small number pill from two chats on. */
@Composable
internal fun HomeUnreadBadge(
    chats: Int,
    modifier: Modifier = Modifier,
    dotSize: Dp = 8.dp,
) {
    if (chats <= 0) return
    val scheme = MaterialTheme.colorScheme
    if (chats == 1) {
        Box(
            modifier
                .size(dotSize)
                .clip(CircleShape)
                .background(scheme.primary)
                .testTag("home_unread_dot"),
        )
    } else {
        Box(
            modifier
                .defaultMinSize(minWidth = 18.dp, minHeight = 18.dp)
                .clip(CircleShape)
                .background(scheme.primary)
                .padding(horizontal = 5.dp)
                .testTag("home_unread_count"),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (chats > MAX_BADGE_COUNT) "$MAX_BADGE_COUNT+" else chats.toString(),
                style = TonalDefaults.Meta,
                color = scheme.onPrimary,
                maxLines = 1,
            )
        }
    }
}
