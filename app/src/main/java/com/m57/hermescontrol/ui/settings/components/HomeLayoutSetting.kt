package com.m57.hermescontrol.ui.settings.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.HomeLayout
import com.m57.hermescontrol.data.local.HomeLayoutStore
import com.m57.hermescontrol.ui.common.ExpressiveChoiceRow

/** Fork (homie): appearance choice between the large default bot and one plain list on the home screen. */
@Composable
internal fun HomeLayoutSetting(
    index: Int,
    count: Int,
) {
    val layout by HomeLayoutStore.layout.collectAsStateWithLifecycle()
    SettingsSegmentedCard(index = index, count = count) {
        Text(
            text = stringResource(R.string.homie_home_layout),
            style = MaterialTheme.typography.bodyLarge,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text =
                stringResource(
                    when (layout) {
                        HomeLayout.NORMAL -> R.string.homie_home_layout_normal_desc
                        HomeLayout.MINIMAL -> R.string.homie_home_layout_minimal_desc
                    },
                ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(10.dp))
        ExpressiveChoiceRow(
            options =
                HomeLayout.entries.map {
                    stringResource(
                        when (it) {
                            HomeLayout.NORMAL -> R.string.homie_home_layout_normal
                            HomeLayout.MINIMAL -> R.string.homie_home_layout_minimal
                        },
                    )
                },
            selectedIndex = HomeLayout.entries.indexOf(layout),
            onSelect = { HomeLayoutStore.setLayout(HomeLayout.entries[it]) },
            modifier = Modifier.fillMaxWidth().testTag("home_layout_selector"),
        )
    }
}
