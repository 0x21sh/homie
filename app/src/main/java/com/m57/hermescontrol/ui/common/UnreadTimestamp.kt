package com.m57.hermescontrol.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.em
import com.m57.hermescontrol.theme.homeIndicatorColor

private const val UNREAD_MARKER_ID = "unread_marker"
private val UnreadMarkerDiameter = 0.5.em

/** Keep the timestamp's normal styling; color only the unread marker. */
@Composable
internal fun UnreadTimestamp(
    timestamp: String,
    unread: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val indicatorColor = homeIndicatorColor(MaterialTheme.colorScheme.surface)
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
        modifier = modifier,
        color = color,
        style = MaterialTheme.typography.labelMedium,
        maxLines = 1,
    )
}
