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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.em

private const val UNREAD_MARKER_ID = "unread_marker"
private val UnreadMarkerDiameter = 0.5.em

/** Timestamp of a chat row. Unread: accent dot in front and the digits in `primary`; read: [color]. */
@Composable
internal fun UnreadTimestamp(
    timestamp: String,
    unread: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
    style: TextStyle? = null,
    showInlineMarker: Boolean = true,
) {
    val indicatorColor = MaterialTheme.colorScheme.primary
    val marker = unread && showInlineMarker
    Text(
        text =
            buildAnnotatedString {
                if (marker) {
                    withStyle(SpanStyle(color = indicatorColor)) { appendInlineContent(UNREAD_MARKER_ID, "•") }
                    append('\u00A0')
                }
                append(timestamp)
            },
        inlineContent =
            if (marker) {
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
        color = if (unread) indicatorColor else color,
        style = style ?: MaterialTheme.typography.labelMedium,
        maxLines = 1,
    )
}
