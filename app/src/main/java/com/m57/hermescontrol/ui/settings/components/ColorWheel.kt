package com.m57.hermescontrol.ui.settings.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.theme.AccentHsv
import com.m57.hermescontrol.theme.accentHex
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

// Fork (homie): circular hue/saturation picker that replaces the three HSV sliders.

/**
 * Maps a touch point in a wheel of [radius] centred at ([cx], [cy]) to hue (angle, 0° = right,
 * counter-clockwise on screen) and saturation (distance from the centre). Points outside the
 * wheel are clamped to its rim. Brightness is fixed at full value: the wheel shows bright colors,
 * darker shades are entered as a hex code.
 */
internal fun wheelColorAt(
    x: Float,
    y: Float,
    cx: Float,
    cy: Float,
    radius: Float,
): AccentHsv {
    val dx = x - cx
    val dy = cy - y
    val angle = Math.toDegrees(atan2(dy, dx).toDouble()).toFloat()
    val hue = (angle + 360f) % 360f
    val saturation = if (radius <= 0f) 0f else (hypot(dx, dy) / radius).coerceIn(0f, 1f)
    return AccentHsv(hue, saturation, 1f)
}

/** Inverse of [wheelColorAt]: where the marker for [hsv] sits, relative to the wheel centre. */
internal fun wheelOffsetOf(
    hsv: AccentHsv,
    radius: Float,
): Offset {
    val rad = hsv.hue / 180f * PI.toFloat()
    val r = hsv.saturation.coerceIn(0f, 1f) * radius
    return Offset(cos(rad) * r, -sin(rad) * r)
}

// Zero saturation at the centre of the HSV wheel.
private val wheelCentre = Color.hsv(0f, 0f, 1f)

private val wheelHues = (0..360 step 30).map { Color.hsv(((360 - it) % 360).toFloat(), 1f, 1f) }

@Composable
internal fun ColorWheel(
    hsv: AccentHsv,
    label: String,
    onPick: (AccentHsv) -> Unit,
    onPickFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pick by rememberUpdatedState(onPick)
    val finished by rememberUpdatedState(onPickFinished)
    val outline = MaterialTheme.colorScheme.outline
    val markerRing = MaterialTheme.colorScheme.surface
    val markerFill = Color.hsv(hsv.hue, hsv.saturation, hsv.value)
    val current = accentHex(hsv.toRgb())
    Canvas(
        modifier =
            modifier
                .widthIn(max = 280.dp)
                .fillMaxWidth()
                .aspectRatio(1f)
                .semantics {
                    contentDescription = label
                    stateDescription = current
                }.pointerInput(Unit) {
                    detectTapGestures { p ->
                        val r = minOf(size.width, size.height) / 2f
                        pick(wheelColorAt(p.x, p.y, size.width / 2f, size.height / 2f, r))
                        finished()
                    }
                }.pointerInput(Unit) {
                    detectDragGestures(
                        onDragEnd = { finished() },
                        onDragCancel = { finished() },
                    ) { change, _ ->
                        change.consume()
                        val r = minOf(size.width, size.height) / 2f
                        val p = change.position
                        pick(wheelColorAt(p.x, p.y, size.width / 2f, size.height / 2f, r))
                    }
                },
    ) {
        val radius = size.minDimension / 2f
        // Clockwise sweep with reversed hues = counter-clockwise hue, matching wheelColorAt.
        drawCircle(Brush.sweepGradient(wheelHues, center), radius)
        drawCircle(Brush.radialGradient(listOf(wheelCentre, Color.Transparent), center, radius), radius)
        drawCircle(outline, radius, style = Stroke(1.dp.toPx()))
        val marker = center + wheelOffsetOf(hsv, radius)
        drawCircle(markerFill, 10.dp.toPx(), marker)
        drawCircle(markerRing, 10.dp.toPx(), marker, style = Stroke(3.dp.toPx()))
        drawCircle(outline, 11.5.dp.toPx(), marker, style = Stroke(1.dp.toPx()))
    }
}
