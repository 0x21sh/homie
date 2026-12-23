package com.m57.hermescontrol.ui.system.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.ui.settings.components.SettingsGroupHeader
import com.m57.hermescontrol.ui.settings.components.SettingsSegmentedCard

/*
 * Fork (homie): the System tab in the segmented settings language (SettingsGroupHeader +
 * ListItemDefaults.segmentedShapes), matching Settings, the bot profile and the Models tab.
 */

/** Top gap of a group header, so groups keep the 16dp rhythm of SettingsPageColumn. */
internal val SystemGroupTopGap = 14.dp

/** Group header of a System section with an optional trailing action. */
@Composable
internal fun SystemGroupHeader(
    title: String,
    modifier: Modifier = Modifier,
    first: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(top = if (first) 0.dp else SystemGroupTopGap),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingsGroupHeader(title = title, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}

/**
 * Segmented surface for a System section body. Content keeps its own inner padding, so the
 * default [contentPadding] is zero.
 */
@Composable
internal fun SystemCard(
    modifier: Modifier = Modifier,
    index: Int = 0,
    count: Int = 1,
    containerColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    SettingsSegmentedCard(
        index = index,
        count = count,
        modifier = modifier,
        containerColor = containerColor,
        contentPadding = contentPadding,
        content = content,
    )
}
