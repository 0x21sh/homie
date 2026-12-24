package com.m57.hermescontrol.ui.settings.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.HomeChatPreviewDisplay

/** Fork (homie): appearance switch that shows or hides the chat preview line on the home screen. */
@Composable
internal fun HomeChatPreviewSetting(
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
) {
    val visible by HomeChatPreviewDisplay.visible.collectAsStateWithLifecycle()
    SettingsSegmentedSwitchItem(
        title = stringResource(R.string.homie_home_chat_preview),
        subtitle = stringResource(R.string.homie_home_chat_preview_desc),
        checked = visible,
        onCheckedChange = { HomeChatPreviewDisplay.setVisible(it) },
        index = index,
        count = count,
        modifier = modifier.testTag("home_chat_preview_visible"),
    )
}
