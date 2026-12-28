package com.m57.hermescontrol.ui.settings.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.ContextRowDisplay

/** Fork (homie): chat settings switch that shows or hides the context row above the chat composer. */
@Composable
internal fun ContextRowSetting(
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
) {
    val visible by ContextRowDisplay.visible.collectAsStateWithLifecycle()
    SettingsSegmentedSwitchItem(
        title = stringResource(R.string.homie_context_row_visible),
        subtitle = stringResource(R.string.homie_context_row_visible_desc),
        checked = visible,
        onCheckedChange = { ContextRowDisplay.setVisible(it) },
        index = index,
        count = count,
        modifier = modifier.testTag("context_row_visible"),
    )
}
