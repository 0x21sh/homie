package com.m57.hermescontrol.ui.settings.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.AppDesignStore
import com.m57.hermescontrol.theme.AppDesign
import com.m57.hermescontrol.theme.LocalAppDesign
import com.m57.hermescontrol.ui.common.ExpressiveChoiceRow

/**
 * Fork (homie): „App-Design" — Halo (floating dock), Orbit (four destinations) or Classic (the
 * previous Homie look). A layout and interaction choice, independent of light/dark,
 * simple/advanced, fonts and bot colours.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AppDesignSection(
    modifier: Modifier = Modifier,
    design: AppDesign = LocalAppDesign.current,
    onDesignChange: (AppDesign) -> Unit = AppDesignStore::setDesign,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        SettingsGroupHeader(title = stringResource(R.string.settings_app_design_title))
        SettingsTonalBlock {
            SettingsSegmentedCard(index = 0, count = 1) {
                ExpressiveChoiceRow(
                    options =
                        listOf(
                            stringResource(R.string.app_design_grok_gemini),
                            stringResource(R.string.app_design_orbit),
                            stringResource(R.string.app_design_classic),
                        ),
                    selectedIndex = AppDesign.entries.indexOf(design),
                    onSelect = { onDesignChange(AppDesign.entries[it]) },
                    modifier = Modifier.fillMaxWidth().testTag("settings_app_design_selector"),
                )
            }
        }
    }
}
