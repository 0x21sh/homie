package com.m57.hermescontrol.ui.home

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.InfiniteTransition
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private const val PULSE_HALF_PERIOD_MILLIS = 900
internal val HomeBotOrbitMargin = 9.dp
internal val HomeHeroPackIconSize = 200.dp

// Bundled pack artwork fits within 37% of the square's width from its center.
internal fun homePackArtworkDiameter(packSize: Dp): Dp = packSize * 0.76f

/**
 * Alpha pulse (1 -> 0.45 -> 1) for the orange timestamp of working bots; null when no bot
 * works or motion is reduced (then the timestamp stays fully orange).
 */
@Composable
internal fun rememberHomeBotWorkPulse(
    motion: InfiniteTransition?,
    anyWorking: Boolean,
): State<Float>? =
    if (anyWorking) {
        motion?.animateFloat(
            initialValue = 1f,
            targetValue = 0.45f,
            animationSpec =
                infiniteRepeatable(
                    tween(durationMillis = PULSE_HALF_PERIOD_MILLIS, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
            label = "bot activity timestamp pulse",
        )
    } else {
        null
    }
