package com.m57.hermescontrol.ui.home

import androidx.compose.animation.core.InfiniteTransition
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.theme.homeIndicatorColor

private const val ARC_PERIOD_MILLIS = 1_700
private const val ARC_SWEEP_DEGREES = 90f

/** Twelve o'clock in Compose's arc coordinates; also the resting position when motion is off. */
internal const val HOME_BOT_ARC_REST_ANGLE = -90f
private const val HOME_BOT_ARC_FADE_MILLIS = 150
internal val HomeBotOrbitMargin = 9.dp
internal val HomeHeroPackIconSize = 200.dp

// Bundled pack artwork fits within 37% of the square's width from its center.
internal fun homePackArtworkDiameter(packSize: Dp): Dp = packSize * 0.76f

@Composable
internal fun rememberHomeBotWorkPhase(
    motion: InfiniteTransition?,
    anyWorking: Boolean,
): State<Float>? =
    if (anyWorking) {
        motion?.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(durationMillis = ARC_PERIOD_MILLIS, easing = LinearEasing)),
            label = "bot activity arc",
        )
    } else {
        null
    }

/**
 * A single 90° arc that circles the visible avatar while the bot works. No track and no closed
 * ring; without motion ([phase] == null) the arc rests at twelve o'clock.
 */
@Composable
internal fun HomeBotWorkArc(
    botId: String,
    avatarSize: Dp,
    phase: State<Float>?,
    visible: Boolean = true,
) {
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(HOME_BOT_ARC_FADE_MILLIS),
        label = "bot activity arc fade",
    )
    if (!visible && alpha == 0f) return
    val color = homeIndicatorColor(MaterialTheme.colorScheme.background)
    Canvas(Modifier.size(avatarSize + HomeBotOrbitMargin * 2).testTag("home_bot_work_arc_$botId")) {
        val radius = avatarSize.toPx() / 2f + 4.dp.toPx()
        // Read the animation state during drawing, without recomposing the avatar.
        val start = HOME_BOT_ARC_REST_ANGLE + (phase?.value ?: 0f)
        drawArc(
            color = color,
            alpha = alpha,
            startAngle = start,
            sweepAngle = ARC_SWEEP_DEGREES,
            useCenter = false,
            topLeft = Offset(center.x - radius, center.y - radius),
            size = Size(radius * 2, radius * 2),
            style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round),
        )
    }
}
