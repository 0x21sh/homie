package com.m57.hermescontrol.ui.bots

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.theme.parseHexColor

// Fork (homie): the profile accent colour, shared by the create sheet, the edit sheet and the chat.

/** Accent of a new bot, and of every bot without a readable stored colour. */
internal const val DEFAULT_BOT_ACCENT = "#263B50"

private val AccentPresets =
    listOf(
        DEFAULT_BOT_ACCENT,
        "#4F46E5", // Indigo
        "#2563EB", // Blue
        "#0D9488", // Teal
        "#16A34A", // Green
        "#D97706", // Amber
        "#EA580C", // Orange
        "#DC2626", // Red
        "#DB2777", // Pink
        "#9333EA", // Purple
        "#4B5563", // Gray
    )

private const val SWATCHES_PER_ROW = 6

/** The stored accent, or [DEFAULT_BOT_ACCENT] when there is none or it cannot be read. */
internal fun botAccentHex(stored: String?): String =
    stored?.takeIf { parseHexColor(it, Color.Unspecified).isSpecified } ?: DEFAULT_BOT_ACCENT

internal fun botAccentColor(stored: String?): Color = parseHexColor(botAccentHex(stored), Color.Unspecified)

/** Preset swatches plus the free colour choice with hex code. */
@Composable
internal fun BotAccentPicker(
    selected: String,
    onSelect: (String) -> Unit,
) {
    var showCustom by remember { mutableStateOf(selected.uppercase() !in AccentPresets) }

    @Composable
    fun Swatch(hex: String) {
        Box(
            modifier =
                Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(parseHexColor(hex, Color.Unspecified))
                    .clickable(role = Role.RadioButton) {
                        onSelect(hex)
                        showCustom = false
                    }.testTag("bot_color_$hex")
                    .then(
                        if (!showCustom && selected.equals(hex, ignoreCase = true)) {
                            Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                        } else {
                            Modifier
                        },
                    ),
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AccentPresets.take(SWATCHES_PER_ROW).forEach { Swatch(it) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AccentPresets.drop(SWATCHES_PER_ROW).forEach { Swatch(it) }
            CustomColorSwatch(
                selected = showCustom,
                color = if (showCustom) parseHexColor(selected, Color.Unspecified) else null,
                onClick = { showCustom = true },
            )
        }
        if (showCustom) {
            Spacer(modifier = Modifier.height(4.dp))
            BubbleColorSpectrumPicker(initialHex = selected, onColorChange = onSelect)
        }
    }
}
