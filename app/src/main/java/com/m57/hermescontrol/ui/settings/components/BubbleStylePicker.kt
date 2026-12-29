package com.m57.hermescontrol.ui.settings.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.theme.ChatBubbleStyle
import com.m57.hermescontrol.theme.LocalSpacing
import com.m57.hermescontrol.ui.common.ExpressiveChoiceRow
import com.m57.hermescontrol.ui.common.HapticFilterChip as FilterChip

@Composable
internal fun BubbleStylePicker(
    selected: ChatBubbleStyle,
    onSelect: (ChatBubbleStyle) -> Unit,
) {
    val spacing = LocalSpacing.current
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        Text(stringResource(R.string.settings_chat_bubble_style), style = MaterialTheme.typography.titleSmall)
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            if (maxWidth < 280.dp || LocalDensity.current.fontScale >= 1.5f) {
                FlowRow(
                    modifier = Modifier.selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    ChatBubbleStyle.entries.forEach { style ->
                        FilterChip(
                            selected = style == selected,
                            onClick = { onSelect(style) },
                            label = { Text(style.label()) },
                            leadingIcon =
                                if (style == selected) {
                                    {
                                        Icon(
                                            Icons.Default.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                } else {
                                    null
                                },
                        )
                    }
                }
            } else {
                ExpressiveChoiceRow(
                    options = ChatBubbleStyle.entries.map { it.label() },
                    selectedIndex = selected.ordinal,
                    onSelect = { onSelect(ChatBubbleStyle.entries[it]) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
internal fun ChatBubbleStyle.label(): String =
    stringResource(
        when (this) {
            ChatBubbleStyle.SOLID -> R.string.settings_chat_bubble_solid
            ChatBubbleStyle.SOFT -> R.string.settings_chat_bubble_soft
            ChatBubbleStyle.NEUTRAL -> R.string.settings_chat_bubble_neutral
        },
    )
