package com.m57.hermescontrol.ui.settings.components

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.theme.AppFont
import com.m57.hermescontrol.theme.LocalSpacing
import com.m57.hermescontrol.ui.common.HapticFilterChip as FilterChip

@Composable
internal fun AppFont.label(): String =
    stringResource(
        when (this) {
            AppFont.STANDARD -> R.string.settings_font_family_standard
            AppFont.MONOSPACE -> R.string.settings_font_family_monospace
            AppFont.SANS_SERIF -> R.string.settings_font_family_sans_serif
            AppFont.MANROPE -> R.string.settings_font_family_manrope
            AppFont.NUNITO -> R.string.settings_font_family_nunito
            AppFont.INTER -> R.string.settings_font_family_inter
            AppFont.LITERATA -> R.string.settings_font_family_literata
        },
    )

@Composable
internal fun FontFamilyPicker(
    selected: AppFont,
    onSelect: (AppFont) -> Unit,
) {
    val spacing = LocalSpacing.current
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        Text(
            text = stringResource(R.string.settings_item_font_family),
            style = MaterialTheme.typography.bodyLarge,
        )
        FlowRow(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .selectableGroup()
                    .testTag("settings_font_family_picker"),
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            AppFont.entries.forEach { family ->
                val isSelected = family == selected
                FilterChip(
                    selected = isSelected,
                    onClick = { if (!isSelected) onSelect(family) },
                    label = { Text(family.label()) },
                    leadingIcon =
                        if (isSelected) {
                            {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        } else {
                            null
                        },
                    modifier = Modifier.testTag("settings_font_family_${family.name.lowercase()}"),
                )
            }
        }
    }
}
