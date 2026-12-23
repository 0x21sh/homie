package com.m57.hermescontrol

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

/**
 * Fork (homie): app settings as the drawer's footer entry, below a divider, instead of one row among
 * the "Untersuchen" screens (redesign phase 1, M3 navigation drawer).
 */
@Composable
internal fun DrawerSettingsFooter(
    selected: Boolean,
    onItemClick: () -> Unit,
) {
    Spacer(modifier = Modifier.height(8.dp))
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Spacer(modifier = Modifier.height(8.dp))
    NavigationDrawerItem(
        icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
        label = { Text(stringResource(R.string.screen_settings)) },
        selected = selected,
        onClick = {
            onItemClick()
            NavigationController.navigateTo(SettingsScreen)
        },
        modifier = Modifier.testTag("nav_drawer_settings_footer"),
        colors =
            NavigationDrawerItemDefaults.colors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
                selectedIconColor = MaterialTheme.colorScheme.primary,
                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
    )
}
