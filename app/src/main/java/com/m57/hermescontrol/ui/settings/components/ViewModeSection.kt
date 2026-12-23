package com.m57.hermescontrol.ui.settings.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.AppViewModeStore
import com.m57.hermescontrol.ui.viewmode.isAdvancedView

/**
 * Fork (homie): „Ansicht“ — the global switch between the simple view (default) and the advanced
 * view with every technical function. Independent of the eye in „Apps entdecken“.
 */
@Composable
internal fun ViewModeSection(modifier: Modifier = Modifier) {
    val advanced = isAdvancedView()
    Column(modifier = modifier.fillMaxWidth()) {
        SettingsGroupHeader(title = stringResource(R.string.view_mode_section_title))
        SettingsSegmentedSwitchItem(
            title = stringResource(R.string.view_mode_advanced_title),
            subtitle =
                stringResource(
                    if (advanced) R.string.view_mode_advanced_desc_on else R.string.view_mode_advanced_desc_off,
                ),
            checked = advanced,
            onCheckedChange = AppViewModeStore::setAdvanced,
            index = 0,
            count = 1,
            modifier = Modifier.testTag("settings_view_mode_advanced"),
        )
    }
}
