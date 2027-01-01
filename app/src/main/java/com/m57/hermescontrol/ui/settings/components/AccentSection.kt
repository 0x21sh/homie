package com.m57.hermescontrol.ui.settings.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.AccentStore
import com.m57.hermescontrol.theme.AppDesign
import com.m57.hermescontrol.theme.LocalUserBubbleTextColor
import com.m57.hermescontrol.theme.UserMessageBubbleShape
import com.m57.hermescontrol.theme.colorSchemeForDesign
import com.m57.hermescontrol.theme.parseHexColor
import com.m57.hermescontrol.ui.common.BubbleColorSpectrumPicker
import com.m57.hermescontrol.ui.common.hexOf

// Fork (homie): the app-wide accent colour under Settings → Appearance (#146).

/** Offered next to the design's own accent, which is the first swatch. */
internal val AccentPresets =
    listOf(
        "#314B92",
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AccentSection(
    accentHex: String?,
    onAccentChange: (String?) -> Unit,
    onUserBubbleTextChange: (String?) -> Unit = AccentStore::setUserBubbleText,
) {
    // The active scheme already carries the accent, so this is also the default of the current mode.
    val accent = MaterialTheme.colorScheme.primary
    val shownHex = accentHex ?: hexOf(accent)
    var showCustom by rememberSaveable { mutableStateOf(accentHex != null && accentHex !in AccentPresets) }

    Column(modifier = Modifier.fillMaxWidth().testTag("settings_accent")) {
        SettingsGroupHeader(title = stringResource(R.string.bots_create_avatar_color))
        SettingsSegmentedCard(index = 0, count = 1) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(34.dp).clip(CircleShape).background(accent))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.bots_create_avatar_color),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Text(
                            text = stringResource(R.string.settings_accent_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    text = shownHex,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("settings_accent_hex"),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val defaultLabel = stringResource(R.string.settings_accent_default)
                    AccentSwatch(
                        color =
                            colorSchemeForDesign(
                                AppDesign.CLASSIC,
                                MaterialTheme.colorScheme.background.luminance() < 0.5f,
                            ).primary,
                        label = defaultLabel,
                        tag = "accent_default",
                        selected = !showCustom && accentHex == null,
                    ) {
                        showCustom = false
                        onAccentChange(null)
                    }
                    AccentPresets.forEach { hex ->
                        AccentSwatch(
                            color = parseHexColor(hex, Color.Unspecified),
                            label = hex,
                            tag = "accent_$hex",
                            selected = !showCustom && accentHex == hex,
                        ) {
                            showCustom = false
                            onAccentChange(hex)
                        }
                    }
                    CustomAccentSwatch(selected = showCustom) { showCustom = true }
                }
                if (showCustom) {
                    BubbleColorSpectrumPicker(initialHex = shownHex, onColorChange = onAccentChange)
                }
                UserBubbleTextPicker(onUserBubbleTextChange)
                AccentPreview()
            }
        }
    }
}

private val UserBubbleTextPresets = listOf("#FFFFFF", "#1C1B1F", "#E0E7FF", "#FEF3C7")

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UserBubbleTextPicker(onColorChange: (String?) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val customColor = LocalUserBubbleTextColor.current
    val customHex = if (customColor == Color.Unspecified) null else hexOf(customColor)
    val textColor = customColor.takeOrElse { colors.onPrimary }
    var showCustom by rememberSaveable {
        mutableStateOf(customHex != null && customHex !in UserBubbleTextPresets)
    }

    Column(
        modifier = Modifier.testTag("settings_user_bubble_text"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(34.dp).background(textColor, CircleShape))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.settings_user_bubble_text), style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = stringResource(R.string.settings_user_bubble_text_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            FilterChip(
                selected = !showCustom && customHex == null,
                onClick = {
                    showCustom = false
                    onColorChange(null)
                },
                label = { Text(stringResource(R.string.settings_user_bubble_text_auto)) },
                modifier = Modifier.testTag("user_bubble_text_auto"),
            )
            UserBubbleTextPresets.forEach { hex ->
                AccentSwatch(
                    color = parseHexColor(hex, Color.Unspecified),
                    label = hex,
                    tag = "user_bubble_text_$hex",
                    selected = !showCustom && customHex == hex,
                ) {
                    showCustom = false
                    onColorChange(hex)
                }
            }
            CustomAccentSwatch(
                selected = showCustom,
                tag = "user_bubble_text_custom",
                label = stringResource(R.string.settings_user_bubble_text_custom),
            ) { showCustom = true }
        }
        Text(
            text = stringResource(R.string.settings_user_bubble_text_preview),
            modifier =
                Modifier
                    .background(colors.primary, UserMessageBubbleShape)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            color = textColor,
            style = MaterialTheme.typography.bodyMedium,
        )
        if (showCustom) {
            BubbleColorSpectrumPicker(initialHex = hexOf(textColor), onColorChange = onColorChange)
        }
    }
}

@Composable
private fun AccentSwatch(
    color: Color,
    label: String,
    tag: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .size(48.dp)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .semantics { contentDescription = label }
                .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        val ringColor = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline
        Box(
            Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(color)
                .border(if (selected) 2.dp else 1.dp, ringColor, CircleShape),
        )
    }
}

@Composable
private fun CustomAccentSwatch(
    selected: Boolean,
    tag: String = "accent_custom",
    label: String = stringResource(R.string.settings_accent_custom),
    onClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .size(48.dp)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = label }
                .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier
                    .size(34.dp)
                    .border(
                        width = if (selected) 2.dp else 1.dp,
                        color =
                            if (selected) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.outline
                            },
                        shape = CircleShape,
                    ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Static samples of what follows the accent: dot, badge, slider and switch. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccentPreview() {
    val colors = MaterialTheme.colorScheme
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PreviewItem(R.string.settings_accent_preview_dot) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(colors.primary))
        }
        PreviewItem(R.string.settings_accent_preview_badge) {
            Box(
                modifier = Modifier.size(20.dp).clip(CircleShape).background(colors.primary),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = "12", style = MaterialTheme.typography.labelSmall, color = colors.onPrimary)
            }
        }
        PreviewItem(R.string.settings_accent_preview_slider) {
            Box(Modifier.width(56.dp).height(16.dp), contentAlignment = Alignment.CenterStart) {
                Box(Modifier.fillMaxWidth().height(4.dp).background(colors.surfaceContainerHighest, CircleShape))
                Box(Modifier.width(34.dp).height(4.dp).background(colors.primary, CircleShape))
            }
        }
        PreviewItem(R.string.settings_accent_preview_switch) {
            Box(
                modifier = Modifier.width(34.dp).height(20.dp).background(colors.primary, CircleShape),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Box(Modifier.padding(horizontal = 3.dp).size(14.dp).background(colors.onPrimary, CircleShape))
            }
        }
    }
}

@Composable
private fun PreviewItem(
    label: Int,
    sample: @Composable () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        sample()
        Text(
            text = stringResource(label),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
