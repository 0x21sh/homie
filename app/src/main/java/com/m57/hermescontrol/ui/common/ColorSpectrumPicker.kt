package com.m57.hermescontrol.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.theme.UnparsedColorFallback
import com.m57.hermescontrol.theme.parseHexColor
import com.m57.hermescontrol.ui.common.TonalDefaults

// Fork (homie): free colour choice for the profile's chat bubble, next to the preset swatches.

private val HueStops = (0..360 step 30).map { Color.hsv(it.toFloat() % 360f, 1f, 1f) }

/** Round swatch with a hue sweep that opens the free colour picker. */
@Composable
internal fun CustomColorSwatch(
    selected: Boolean,
    color: Color?,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(Brush.sweepGradient(HueStops))
                .clickable(onClick = onClick)
                .testTag("bot_color_custom")
                .then(
                    if (selected) {
                        Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                    } else {
                        Modifier
                    },
                ),
        contentAlignment = Alignment.Center,
    ) {
        if (color != null) {
            Box(
                Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}

/** Hue + saturation + brightness drag bars; reports every change as `#RRGGBB`. */
@Composable
internal fun BubbleColorSpectrumPicker(
    initialHex: String,
    onColorChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val start = remember(Unit) { hsvOf(initialHex) }
    var hue by remember { mutableFloatStateOf(start[0]) }
    var sat by remember { mutableFloatStateOf(start[1]) }
    var value by remember { mutableFloatStateOf(start[2]) }
    val current = Color.hsv(hue, sat, value)

    fun emit() = onColorChange(hexOf(Color.hsv(hue, sat, value)))

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier
                    .size(28.dp)
                    .clip(TonalDefaults.ChipShape)
                    .background(current),
            )
            HexCodeField(
                hex = hexOf(current),
                onHexChange = { hex ->
                    val hsv = hsvOf(hex)
                    hue = hsv[0]
                    sat = hsv[1]
                    value = hsv[2]
                    onColorChange(hex)
                },
            )
        }
        Text(
            stringResource(R.string.bots_bubble_color_hue),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        GradientDragBar(
            brush = Brush.horizontalGradient(HueStops),
            fraction = hue / 360f,
            tag = "bot_color_hue",
        ) {
            hue = it * 360f
            emit()
        }
        Text(
            stringResource(R.string.bots_bubble_color_saturation),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        GradientDragBar(
            brush = Brush.horizontalGradient(listOf(Color.hsv(hue, 0f, value), Color.hsv(hue, 1f, value))),
            fraction = sat,
            tag = "bot_color_saturation",
        ) {
            sat = it
            emit()
        }
        Text(
            stringResource(R.string.bots_bubble_color_brightness),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        GradientDragBar(
            brush = Brush.horizontalGradient(listOf(Color.hsv(hue, sat, 0f), Color.hsv(hue, sat, 1f))),
            fraction = value,
            tag = "bot_color_brightness",
        ) {
            value = it
            emit()
        }
    }
}

/**
 * Editable `#RRGGBB` code. A complete code applies at once, so saving without confirming keeps it;
 * anything else stays a draft and falls back to [hex] on Done or focus loss.
 */
@Composable
private fun HexCodeField(
    hex: String,
    onHexChange: (String) -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val label = stringResource(R.string.bots_bubble_color_hex)
    var focused by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf<TextFieldValue?>(null) }

    LaunchedEffect(focused) {
        // Select the whole code on entry so that a paste replaces it.
        draft = if (focused) TextFieldValue(hex, TextRange(0, hex.length)) else null
    }
    LaunchedEffect(hex) {
        // A slider moved the colour while the field was open: the draft is outdated.
        if (draft?.let { parseHexInput(it.text) } != hex) draft = null
    }

    BasicTextField(
        value = draft ?: TextFieldValue(hex),
        onValueChange = { next ->
            draft = next
            parseHexInput(next.text)?.let { if (it != hex) onHexChange(it) }
        },
        modifier =
            Modifier
                .width(120.dp)
                .onFocusChanged { focused = it.isFocused }
                .semantics { contentDescription = label }
                .testTag("bot_color_hex"),
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions =
            KeyboardOptions(
                capitalization = KeyboardCapitalization.Characters,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Ascii,
                imeAction = ImeAction.Done,
            ),
        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
        decorationBox = { innerTextField ->
            Box(
                modifier =
                    Modifier
                        .heightIn(min = 48.dp)
                        .border(
                            width = 1.dp,
                            color =
                                if (focused) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outline
                                },
                            shape = TonalDefaults.ChipShape,
                        ).padding(horizontal = 12.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                innerTextField()
            }
        },
    )
}

private val HexDigits = Regex("[0-9A-Fa-f]{6}")

/** Normalises a typed or pasted code to `#RRGGBB`; null while it is incomplete or invalid. */
internal fun parseHexInput(text: String): String? =
    text
        .trim()
        .removePrefix("#")
        .takeIf { HexDigits.matches(it) }
        ?.let { "#" + it.uppercase(java.util.Locale.ROOT) }

@Composable
private fun GradientDragBar(
    brush: Brush,
    fraction: Float,
    tag: String,
    onFraction: (Float) -> Unit,
) {
    val callback by rememberUpdatedState(onFraction)
    val thumb = MaterialTheme.colorScheme.onSurface
    val thumbInner = MaterialTheme.colorScheme.surface
    Canvas(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(32.dp)
                .testTag(tag)
                .pointerInput(Unit) {
                    detectTapGestures { callback((it.x / size.width).coerceIn(0f, 1f)) }
                }.pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { callback((it.x / size.width).coerceIn(0f, 1f)) },
                    ) { change, _ ->
                        change.consume()
                        callback((change.position.x / size.width).coerceIn(0f, 1f))
                    }
                },
    ) {
        val barHeight = size.height * 0.6f
        val top = (size.height - barHeight) / 2f
        drawRoundRect(
            brush = brush,
            topLeft = Offset(0f, top),
            size =
                androidx.compose.ui.geometry
                    .Size(size.width, barHeight),
            cornerRadius =
                androidx.compose.ui.geometry
                    .CornerRadius(barHeight / 2f),
        )
        val x = fraction.coerceIn(0f, 1f) * size.width
        val center = Offset(x.coerceIn(size.height / 2f, size.width - size.height / 2f), size.height / 2f)
        val ring = size.height / 2f - 2.dp.toPx()
        drawCircle(color = thumbInner, radius = ring, center = center, style = Stroke(3.dp.toPx()))
        drawCircle(color = thumb, radius = size.height / 2f, center = center, style = Stroke(2.dp.toPx()))
    }
}

private fun hsvOf(hex: String): FloatArray {
    val out = FloatArray(3)
    android.graphics.Color.colorToHSV(parseHexColor(hex, UnparsedColorFallback).toArgb(), out)
    return out
}

internal fun hexOf(color: Color): String = String.format(java.util.Locale.ROOT, "#%06X", color.toArgb() and 0xFFFFFF)
