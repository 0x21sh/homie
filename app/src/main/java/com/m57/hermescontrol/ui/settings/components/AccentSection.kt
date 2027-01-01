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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.AccentStore
import com.m57.hermescontrol.data.local.PaletteRole
import com.m57.hermescontrol.theme.AppDesign
import com.m57.hermescontrol.theme.LocalDefaultSurfaceText
import com.m57.hermescontrol.theme.LocalHaloPalette
import com.m57.hermescontrol.theme.MessageColors
import com.m57.hermescontrol.theme.UserMessageBubbleShape
import com.m57.hermescontrol.theme.botBubble
import com.m57.hermescontrol.theme.chatCanvas
import com.m57.hermescontrol.theme.colorSchemeForDesign
import com.m57.hermescontrol.theme.onAccentColor
import com.m57.hermescontrol.theme.parseHexColor
import com.m57.hermescontrol.theme.userBubble
import com.m57.hermescontrol.ui.chat.fullbleed.AgentMessageBubbleShape
import com.m57.hermescontrol.ui.common.BubbleColorSpectrumPicker
import com.m57.hermescontrol.ui.common.hexOf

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

private val TextPresets = listOf("#FFFFFF", "#1C1B1F", "#E0E7FF", "#FEF3C7")

@Composable
internal fun AccentSection(
    accentHex: String?,
    onAccentChange: (String?) -> Unit,
    onUserBubbleTextChange: (String?) -> Unit = AccentStore::setUserBubbleText,
) {
    val scheme = MaterialTheme.colorScheme
    val palette = LocalHaloPalette.current
    val light = scheme.background.luminance() >= 0.5f
    val defaultScheme = colorSchemeForDesign(AppDesign.CLASSIC, dark = !light)
    val defaultText = LocalDefaultSurfaceText.current.takeOrElse { defaultScheme.onSurface }
    val own = palette.userBubble(scheme)
    val bot = palette.botBubble(scheme.surfaceContainer, defaultText)
    val canvas = palette.chatCanvas(scheme)
    var customTag by rememberSaveable { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxWidth().testTag("settings_accent")) {
        SettingsGroupHeader(title = stringResource(R.string.settings_palette))
        SettingsSegmentedCard(index = 0, count = 1) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                PalettePicker(
                    title = R.string.settings_palette_accent,
                    tag = "accent",
                    choice = parseHexColor(accentHex, Color.Unspecified),
                    sample = MessageColors(scheme.primary, scheme.onPrimary),
                    auto = defaultScheme.primary,
                    presets = AccentPresets,
                    customTag = customTag,
                    onCustomTagChange = { customTag = it },
                    onColorChange = onAccentChange,
                )
                PalettePicker(
                    title = R.string.settings_palette_user_background,
                    tag = "user_bubble_background",
                    choice = palette.userBackground,
                    sample = own,
                    auto = scheme.primary,
                    presets = AccentPresets,
                    customTag = customTag,
                    onCustomTagChange = { customTag = it },
                    onColorChange = { AccentStore.setColor(PaletteRole.USER_BACKGROUND, it) },
                )
                PalettePicker(
                    title = R.string.settings_user_bubble_text,
                    tag = "user_bubble_text",
                    choice = palette.userText,
                    sample = own,
                    auto = palette.copy(userText = Color.Unspecified).userBubble(scheme).text,
                    presets = TextPresets,
                    customTag = customTag,
                    onCustomTagChange = { customTag = it },
                    onColorChange = onUserBubbleTextChange,
                    picksText = true,
                )
                PalettePicker(
                    title = R.string.settings_palette_bot_background,
                    tag = "bot_bubble_background",
                    choice = palette.botBackground,
                    sample = bot,
                    auto = scheme.surfaceContainer,
                    presets = AccentPresets,
                    customTag = customTag,
                    onCustomTagChange = { customTag = it },
                    onColorChange = { AccentStore.setColor(PaletteRole.BOT_BACKGROUND, it) },
                )
                PalettePicker(
                    title = R.string.settings_palette_bot_text,
                    tag = "bot_bubble_text",
                    choice = palette.botText,
                    sample = bot,
                    auto =
                        palette
                            .copy(
                                botText = Color.Unspecified,
                            ).botBubble(scheme.surfaceContainer, defaultText)
                            .text,
                    presets = TextPresets,
                    customTag = customTag,
                    onCustomTagChange = { customTag = it },
                    onColorChange = { AccentStore.setColor(PaletteRole.BOT_TEXT, it) },
                    picksText = true,
                )
                val canvasSample = MessageColors(canvas, scheme.onSurface)
                PalettePicker(
                    title = R.string.settings_palette_chat_background,
                    tag = "chat_background",
                    choice = palette.chatBackground,
                    sample = canvasSample,
                    auto = scheme.background,
                    presets = TextPresets + AccentPresets,
                    customTag = customTag,
                    onCustomTagChange = { customTag = it },
                    onColorChange = { AccentStore.setColor(PaletteRole.CHAT_BACKGROUND, it) },
                )
                PalettePicker(
                    title = R.string.settings_palette_normal_text,
                    tag = "normal_text",
                    choice = palette.normalText,
                    sample = canvasSample,
                    auto = defaultText,
                    presets = TextPresets,
                    customTag = customTag,
                    onCustomTagChange = { customTag = it },
                    onColorChange = { AccentStore.setColor(PaletteRole.NORMAL_TEXT, it) },
                    picksText = true,
                )
                PalettePreview(canvasSample, own, bot, scheme.primary)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PalettePicker(
    title: Int,
    tag: String,
    choice: Color,
    sample: MessageColors,
    auto: Color,
    presets: List<String>,
    customTag: String?,
    onCustomTagChange: (String?) -> Unit,
    onColorChange: (String?) -> Unit,
    picksText: Boolean = false,
) {
    val customOpen = customTag == tag
    val choiceHex = if (choice == Color.Unspecified) null else hexOf(choice)
    val shownHex = hexOf(if (picksText) sample.text else sample.background)
    val autoLabel = stringResource(R.string.settings_user_bubble_text_auto)
    val titleText = stringResource(title)
    Column(
        modifier = Modifier.testTag("settings_$tag").selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PaletteSample("Aa", sample, Modifier.clearAndSetSemantics {})
            Column {
                Text(titleText, style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = shownHex,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("settings_${tag}_hex"),
                )
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            AccentSwatch(
                color = auto,
                label = autoLabel,
                tag = if (tag == "accent") "accent_default" else "${tag}_auto",
                selected = choiceHex == null,
                isAuto = true,
            ) {
                onCustomTagChange(null)
                onColorChange(null)
            }
            presets.forEach { hex ->
                AccentSwatch(
                    color = parseHexColor(hex, Color.Unspecified),
                    label = hex,
                    tag = "${tag}_$hex",
                    selected = choiceHex == hex,
                ) {
                    onCustomTagChange(null)
                    onColorChange(hex)
                }
            }
            CustomAccentSwatch(
                selected = customOpen || (choiceHex != null && choiceHex !in presets),
                tag = "${tag}_custom",
                label = stringResource(R.string.settings_palette_custom, titleText),
            ) { onCustomTagChange(if (customOpen) null else tag) }
        }
        if (customOpen) {
            BubbleColorSpectrumPicker(initialHex = shownHex, onColorChange = onColorChange)
        }
    }
}

@Composable
private fun AccentSwatch(
    color: Color,
    label: String,
    tag: String,
    selected: Boolean,
    isAuto: Boolean = false,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .widthIn(min = 48.dp)
                .heightIn(min = 48.dp)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .semantics { contentDescription = label }
                .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        val ringColor = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline
        Box(
            Modifier
                .then(if (isAuto) Modifier.heightIn(min = 34.dp) else Modifier.size(34.dp))
                .clip(CircleShape)
                .background(color)
                .border(if (selected) 2.dp else 1.dp, ringColor, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (isAuto) {
                Text(
                    text = label,
                    color = onAccentColor(color),
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp).clearAndSetSemantics {},
                )
            }
        }
    }
}

@Composable
private fun CustomAccentSwatch(
    selected: Boolean,
    tag: String,
    label: String,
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

@Composable
private fun PalettePreview(
    canvas: MessageColors,
    own: MessageColors,
    bot: MessageColors,
    accent: Color,
) {
    Column(
        modifier =
            Modifier
                .testTag("palette_preview")
                .fillMaxWidth()
                .background(canvas.background, MaterialTheme.shapes.medium)
                .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.size(8.dp).background(accent, CircleShape))
            Text(
                text = stringResource(R.string.settings_palette_preview),
                color = canvas.text,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        PaletteSample(
            stringResource(R.string.settings_user_bubble_text_preview),
            own,
            Modifier.align(Alignment.End),
            UserMessageBubbleShape,
        )
        PaletteSample(
            stringResource(R.string.settings_palette_bot_preview),
            bot,
            shape = AgentMessageBubbleShape,
        )
    }
}

@Composable
private fun PaletteSample(
    text: String,
    colors: MessageColors,
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
) {
    Text(
        text = text,
        color = colors.text,
        style = MaterialTheme.typography.bodyMedium,
        modifier = modifier.background(colors.background, shape).padding(horizontal = 10.dp, vertical = 6.dp),
    )
}
