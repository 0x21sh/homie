package com.m57.hermescontrol.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.em
import com.m57.hermescontrol.theme.homeIndicatorColor

private const val UNREAD_MARKER_ID = "unread_marker"
private val UnreadMarkerDiameter = 0.5.em

/**
 * Shared work pulse of the home screen: while [working], breathes the alpha with [pulse]
 * (read in the draw phase only). A null [pulse] (reduced motion) leaves the content static.
 */
internal fun Modifier.homeWorkPulse(
    working: Boolean,
    pulse: State<Float>?,
): Modifier =
    if (working && pulse != null) {
        this.graphicsLayer { alpha = pulse.value }
    } else {
        this
    }

/** Keep the timestamp's normal styling; color only the unread marker. A working bot turns the digits orange and pulsing. */
@Composable
internal fun UnreadTimestamp(
    timestamp: String,
    unread: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
    working: Boolean = false,
    workingPulse: State<Float>? = null,
) {
    val indicatorColor = homeIndicatorColor(MaterialTheme.colorScheme.surface)
    // Working: orange digits breathing via alpha, read in the draw phase only. The unread dot stays.
    val textColor = if (working) indicatorColor else color
    Text(
        text =
            buildAnnotatedString {
                if (unread) {
                    withStyle(SpanStyle(color = indicatorColor)) { appendInlineContent(UNREAD_MARKER_ID, "•") }
                    append('\u00A0')
                }
                append(timestamp)
            },
        inlineContent =
            if (unread) {
                mapOf(
                    UNREAD_MARKER_ID to
                        InlineTextContent(
                            Placeholder(
                                UnreadMarkerDiameter,
                                UnreadMarkerDiameter,
                                PlaceholderVerticalAlign.TextCenter,
                            ),
                        ) {
                            Canvas(Modifier.fillMaxSize()) { drawCircle(indicatorColor) }
                        },
                )
            } else {
                emptyMap()
            },
        modifier = modifier.homeWorkPulse(working, workingPulse),
        color = textColor,
        style = MaterialTheme.typography.labelMedium,
        maxLines = 1,
    )
}
