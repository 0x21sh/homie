package com.m57.hermescontrol.ui.settings.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.ComposerKeyboardBehavior

// Fork (homie): global "collapse keyboard after sending" switch in the appearance settings.

@Composable
internal fun CollapseKeyboardSetting(
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
) {
    val enabled by ComposerKeyboardBehavior.collapseAfterSend.collectAsStateWithLifecycle()
    SettingsSegmentedSwitchItem(
        title = stringResource(R.string.homie_collapse_keyboard_after_send),
        subtitle = stringResource(R.string.homie_collapse_keyboard_after_send_desc),
        checked = enabled,
        onCheckedChange = { ComposerKeyboardBehavior.setCollapseAfterSend(it) },
        index = index,
        count = count,
        modifier = modifier.testTag("collapse_keyboard_after_send"),
    )
}
