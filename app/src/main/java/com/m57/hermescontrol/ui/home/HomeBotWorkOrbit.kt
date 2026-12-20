package com.m57.hermescontrol.ui.home

import androidx.compose.animation.core.InfiniteTransition
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.theme.homeOrbitColors

private const val ORBIT_PERIOD_MILLIS = 1_800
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
            animationSpec = infiniteRepeatable(tween(durationMillis = ORBIT_PERIOD_MILLIS, easing = LinearEasing)),
            label = "bot activity orbit",
        )
    } else {
        null
    }

/** A thin, closed ring whose contrasting arc revolves around the visible avatar. */
@Composable
internal fun HomeBotWorkOrbit(
    botId: String,
    avatarSize: Dp,
    phase: State<Float>?,
) {
    val colors = homeOrbitColors(MaterialTheme.colorScheme.background)
    Canvas(Modifier.size(avatarSize + HomeBotOrbitMargin * 2).testTag("home_bot_work_orbit_$botId")) {
        val ringRadius = avatarSize.toPx() / 2f + 4.dp.toPx()
        val stroke = Stroke(width = 1.5.dp.toPx())
        if (phase == null) {
            drawCircle(colors.track, radius = ringRadius, style = stroke)
        } else {
            val sweep =
                Brush.sweepGradient(
                    0f to colors.track,
                    0.15f to colors.track,
                    0.32f to colors.arc,
                    0.45f to colors.arc,
                    0.62f to colors.track,
                    1f to colors.track,
                    center = center,
                )
            // Read the animation state during drawing, without recomposing the avatar.
            rotate(phase.value) {
                drawCircle(sweep, radius = ringRadius, style = stroke)
            }
        }
    }
}
