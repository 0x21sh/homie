package com.m57.hermescontrol.ui.settings.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.ToolOutputDisplay

/** Fork (homie): appearance switch that hides the context meter above the chat composer. */
@Composable
internal fun SuppressToolOutputSetting(
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
) {
    val suppressed by ToolOutputDisplay.suppressed.collectAsStateWithLifecycle()
    SettingsSegmentedSwitchItem(
        title = stringResource(R.string.homie_suppress_tool_output),
        subtitle = stringResource(R.string.homie_suppress_tool_output_desc),
        checked = suppressed,
        onCheckedChange = { ToolOutputDisplay.setSuppressed(it) },
        index = index,
        count = count,
        modifier = modifier.testTag("suppress_tool_output"),
    )
}
