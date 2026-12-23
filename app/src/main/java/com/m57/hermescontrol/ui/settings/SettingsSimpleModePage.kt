package com.m57.hermescontrol.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ListItemDefaults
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
import com.m57.hermescontrol.ScreenRegistry
import com.m57.hermescontrol.data.local.SimpleModeApp
import com.m57.hermescontrol.data.local.SimpleModeStore
import com.m57.hermescontrol.profilelock.ProfileLock
import com.m57.hermescontrol.ui.common.HermesScaffold
import com.m57.hermescontrol.ui.common.NavIcon
import com.m57.hermescontrol.ui.home.simpleModeAppOf
import com.m57.hermescontrol.ui.settings.components.SettingsGroupHeader
import com.m57.hermescontrol.ui.settings.components.SettingsSegmentedSwitchItem
import com.m57.hermescontrol.ui.common.ExpressiveTextButton as TextButton

/** Apps that only exist in the home sheet while the profile lock is on. */
private val LOCKED_ONLY_APPS = setOf(SimpleModeApp.CHAT, SimpleModeApp.HISTORY, SimpleModeApp.PROJECTS)

/** Label of every app the sheet can show; group chats and settings are not drawer screens. */
private fun simpleModeAppLabels(): Map<SimpleModeApp, Int> =
    buildMap {
        ScreenRegistry.ALL_SCREENS.forEach { screen ->
            simpleModeAppOf(screen.key)?.let { putIfAbsent(it, screen.labelRes) }
        }
        put(SimpleModeApp.GROUP_CHATS, R.string.group_list_title)
        put(SimpleModeApp.SETTINGS, R.string.screen_settings)
    }

private data class SimpleModeAppOption(
    val app: SimpleModeApp,
    @param:StringRes val label: Int,
)

/** The apps offered on this page, in sheet order, matching what the sheet can show right now. */
@Composable
private fun rememberSimpleModeOptions(): List<SimpleModeAppOption> {
    val locked = ProfileLock.state.collectAsStateWithLifecycle().value.locked
    val labels = simpleModeAppLabels()
    return SimpleModeApp.entries.mapNotNull { app ->
        val label = labels[app] ?: return@mapNotNull null
        val offered = if (locked) app != SimpleModeApp.GROUP_CHATS else app !in LOCKED_ONLY_APPS
        SimpleModeAppOption(app, label).takeIf { offered }
    }
}

/** Summary on the settings hub row. */
@Composable
internal fun simpleModeSummary(): String {
    val config by SimpleModeStore.config.collectAsStateWithLifecycle()
    val options = rememberSimpleModeOptions()
    if (!config.enabled) return stringResource(R.string.settings_simple_mode_summary_off)
    val visible = options.count { it.app in config.visibleApps }
    return stringResource(R.string.settings_simple_mode_summary, visible, options.size)
}

/**
 * Fork (homie): "Darstellung & Bedienung" → Simple-Mode-Sichtbarkeit. Every switch writes straight
 * into [SimpleModeStore] (persisted), which the "Apps entdecken" sheet filters by. The last visible
 * app cannot be switched off.
 */
@Composable
internal fun SettingsSimpleModePage(onBack: () -> Unit) {
    val config by SimpleModeStore.config.collectAsStateWithLifecycle()
    val options = rememberSimpleModeOptions()
    val visibleCount = config.visibleApps.size
    HermesScaffold(
        title = { Text(stringResource(R.string.settings_simple_mode_title)) },
        navigationIcon = NavIcon.Back(onBack),
        drawerGesturesEnabled = false,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 24.dp)
                    .testTag("settings_simple_mode"),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SettingsSegmentedSwitchItem(
                title = stringResource(R.string.settings_simple_mode_enabled),
                subtitle = stringResource(R.string.settings_simple_mode_enabled_desc),
                checked = config.enabled,
                onCheckedChange = SimpleModeStore::setSimpleModeEnabled,
                index = 0,
                count = 1,
            )
            Column(modifier = Modifier.fillMaxWidth()) {
                SettingsGroupHeader(title = stringResource(R.string.settings_simple_mode_group_apps))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                ) {
                    options.forEachIndexed { index, option ->
                        val checked = option.app in config.visibleApps
                        val label = stringResource(option.label)
                        SettingsSegmentedSwitchItem(
                            title = label,
                            subtitle = null,
                            checked = checked,
                            onCheckedChange = { SimpleModeStore.setAppVisible(option.app, it) },
                            index = index,
                            count = options.size,
                            // Fallback: the last visible app stays on.
                            enabled = !(checked && visibleCount <= 1),
                            switchContentDescription = label,
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.settings_simple_mode_min_one),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 16.dp, top = 8.dp),
                )
            }
            TextButton(onClick = SimpleModeStore::resetVisibleApps) {
                Text(stringResource(R.string.settings_simple_mode_reset))
            }
        }
    }
}
