package com.m57.hermescontrol.ui.chat.components

import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import kotlin.math.PI
import kotlin.math.cos

private const val LIGHT_STREAK_PERIOD_MILLIS = 1_600
private const val LIGHT_STREAK_REST_PROGRESS = 0.5f

/** Ease-in-out yoyo over one loop: 0 → 1 → 0 while [t] runs 0 → 1. */
internal fun lightStreakProgress(t: Float): Float = 0.5f - 0.5f * cos(2f * PI.toFloat() * t)

/**
 * "Lichtstrich": a short light streak glides back and forth on a hairline track while the
 * assistant has not produced visible content yet. With system animations off it rests centred.
 */
@Composable
fun TypingIndicator(modifier: Modifier = Modifier) {
    val description = stringResource(R.string.chat_agent_status_typing)
    val context = LocalContext.current
    val animate =
        remember(context) {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
        }
    val track = MaterialTheme.colorScheme.outlineVariant
    val thumb = MaterialTheme.colorScheme.onSurface
    val time =
        if (animate) {
            rememberInfiniteTransition(label = "typing_streak").animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(LIGHT_STREAK_PERIOD_MILLIS, easing = LinearEasing)),
                label = "typing_streak_time",
            )
        } else {
            null
        }
    Box(
        modifier =
            modifier
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .size(width = 26.dp, height = 8.dp)
                .semantics { contentDescription = description }
                .testTag("typing_indicator"),
        contentAlignment = Alignment.CenterStart,
    ) {
        Canvas(Modifier.size(width = 26.dp, height = 2.dp)) {
            val radius = CornerRadius(size.height / 2f)
            drawRoundRect(color = track, cornerRadius = radius)
            val p = time?.let { lightStreakProgress(it.value) } ?: LIGHT_STREAK_REST_PROGRESS
            val thumbWidth = 10.dp.toPx()
            drawRoundRect(
                color = thumb,
                topLeft = Offset(p * (size.width - thumbWidth), 0f),
                size = Size(thumbWidth, size.height),
                cornerRadius = radius,
                alpha = if (time == null) 1f else 0.55f + 0.45f * p,
            )
        }
    }
}
