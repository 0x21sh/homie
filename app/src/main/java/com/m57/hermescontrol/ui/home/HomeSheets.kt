package com.m57.hermescontrol.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import com.m57.hermescontrol.BotSettingsKey
import com.m57.hermescontrol.GroupListKey
import com.m57.hermescontrol.InboxScreen
import com.m57.hermescontrol.LocalModelsScreen
import com.m57.hermescontrol.ModelScreen
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.ProvidersScreen
import com.m57.hermescontrol.R
import com.m57.hermescontrol.SettingsScreen
import com.m57.hermescontrol.ScreenRegistry
import com.m57.hermescontrol.applock.Dialog
import com.m57.hermescontrol.applock.ModalBottomSheet
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.SimpleModeStore
import com.m57.hermescontrol.profilelock.ProfileLock
import com.m57.hermescontrol.ui.common.ExpressiveIconButton as IconButton

/** Fork (homie): shared radius of the home sheets' tiles and rows (GrokBot-style redesign). */
private val HomeSheetTileShape = RoundedCornerShape(20.dp)

private data class HomeAppTile(
    val key: NavKey,
    val label: Int,
    val icon: ImageVector,
)

/**
 * Fork (homie): "Apps entdecken" behind the home grid button. Offers every destination the old
 * navigation drawer offered (same profile-lock filter) without section titles: pinned rows, a
 * "More" divider, then rows of three. The home flow no longer needs the drawer.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeAppsSheet(onDismiss: () -> Unit) {
    val simpleMode by SimpleModeStore.config.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showAll by remember { mutableStateOf(false) }
    val allTiles = rememberHomeAppTiles()
    val dataScope by AuthManager.dataScopeFlow.collectAsStateWithLifecycle()
    val profileLocked = ProfileLock.state.collectAsStateWithLifecycle().value.locked
    // Same target as the profile name in the chat header: Bot Settings of the active profile.
    // Always shown (not filtered by Simple Mode), hidden only while the profile lock is on.
    val openProfileSettings: (() -> Unit)? =
        dataScope?.takeUnless { profileLocked }?.let { scope ->
            {
                onDismiss()
                NavigationController.navigateTo(BotSettingsKey(scope.inMemoryKey()))
            }
        }
    // Bottom-left panel: Simple Mode shows the curated set, Advanced every app.
    val tiles = allTiles.filter { simpleMode.isKeyVisible(it.key) }
    val layout = homeAppsLayout(tiles, HomeAppsPinnedRows) { homeAppSlot(it.key) }
    if (showAll) {
        // Full window, reachable in both modes; picking an app closes it and the sheet.
        HomeAllAppsDialog(
            tiles = allTiles,
            onDismiss = { showAll = false },
            onPicked = {
                showAll = false
                onDismiss()
            },
        )
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(HOME_APPS_GRID_SPAN),
            modifier = Modifier.fillMaxWidth().testTag("home_apps_sheet"),
            contentPadding =
                androidx.compose.foundation.layout
                    .PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.home_apps_title),
                        modifier = Modifier.weight(1f).semantics { heading() },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    HomeSimpleModeToggle(simpleModeEnabled = simpleMode.enabled)
                }
            }
            homeAppsGridItems(layout, onDismiss)
            item(span = { GridItemSpan(maxLineSpan) }) {
                Box(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    if (openProfileSettings != null) {
                        HomeSheetPill(
                            icon = Icons.Outlined.ManageAccounts,
                            label = stringResource(R.string.home_apps_profile_settings),
                            onClick = openProfileSettings,
                            modifier = Modifier.align(Alignment.CenterStart).testTag("home_apps_profile_settings"),
                        )
                    }
                    HomeSheetPill(
                        icon = Icons.Outlined.Apps,
                        label = stringResource(R.string.home_apps_all_options),
                        onClick = { showAll = true },
                        modifier = Modifier.align(Alignment.CenterEnd).testTag("home_apps_all_button"),
                    )
                }
            }
        }
    }
}

/** Fork (homie): every app the old drawer offered (same profile-lock filter), unfiltered by Simple Mode. */
@Composable
private fun rememberHomeAppTiles(): List<HomeAppTile> {
    val lockState by ProfileLock.state.collectAsStateWithLifecycle()
    val dataScope by AuthManager.dataScopeFlow.collectAsStateWithLifecycle()
    // Same inventory as the old drawer sections (same profile-lock filter), flattened in section order.
    return buildList {
        com.m57.hermescontrol.DrawerSection.entries.forEach { section ->
            ScreenRegistry.ALL_SCREENS
                .filter {
                    val entrySection = if (lockState.locked) it.lockedDrawerSection else it.drawerSection
                    entrySection == section && ProfileLock.allows(it.key)
                }.mapTo(this) { HomeAppTile(it.key, it.labelRes, it.icon) }
            val groupScope = dataScope
            val converse = section == com.m57.hermescontrol.DrawerSection.CONVERSE
            if (converse && !lockState.locked && groupScope != null) {
                add(
                    HomeAppTile(
                        GroupListKey(groupScope.inMemoryKey()),
                        R.string.group_list_title,
                        Icons.Outlined.Group,
                    ),
                )
            }
        }
        // Settings has no drawer section (it was the drawer footer).
        if (ProfileLock.allows(SettingsScreen)) {
            add(HomeAppTile(SettingsScreen, R.string.screen_settings, Icons.Outlined.Settings))
        }
    }
}

/** Pinned rows, the "More" divider and the remaining tiles; shared by the sheet and the full window. */
private fun LazyGridScope.homeAppsGridItems(
    layout: HomeAppsLayout<HomeAppTile>,
    onPicked: () -> Unit,
) {
    layout.pinnedRows.forEach { row ->
        items(
            row,
            key = { it.key.toString() },
            span = { GridItemSpan(HOME_APPS_GRID_SPAN / row.size) },
        ) { tile ->
            HomeAppTileCell(tile, onPicked)
        }
    }
    if (layout.more.isNotEmpty()) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Text(
                text = stringResource(R.string.home_apps_section_more),
                modifier =
                    Modifier
                        .padding(top = 16.dp, start = 4.dp, bottom = 4.dp)
                        .semantics { heading() }
                        .testTag("home_apps_more"),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        items(
            layout.more,
            key = { it.key.toString() },
            span = { GridItemSpan(HOME_APPS_GRID_SPAN / HOME_APPS_MORE_COLUMNS) },
        ) { tile ->
            HomeAppTileCell(tile, onPicked)
        }
    }
}

/** Fork (homie): pinned rows of "Apps entdecken", top to bottom. */
private val HomeAppsPinnedRows: List<List<Any>> =
    listOf(
        listOf(InboxScreen, GroupListKey::class),
        listOf(ModelScreen, LocalModelsScreen, ProvidersScreen),
        listOf(SettingsScreen),
    )

/** Six columns so rows of one, two and three tiles share the grid evenly. */
private const val HOME_APPS_GRID_SPAN = 6

/** Group-chat keys carry their data scope; they all occupy the same pinned slot. */
private fun homeAppSlot(key: NavKey): Any = if (key is GroupListKey) GroupListKey::class else key

@Composable
private fun HomeAppTileCell(
    tile: HomeAppTile,
    onPicked: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(HomeSheetTileShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .clickable(role = Role.Button) {
                    onPicked()
                    NavigationController.navigateTo(tile.key)
                }.heightIn(min = 88.dp)
                .padding(8.dp)
                .testTag("home_app_tile"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
            Icon(tile.icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
        }
        Spacer(Modifier.size(6.dp))
        Text(
            text = stringResource(tile.label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Fork (homie): eye toggle, closed = Simple Mode (curated apps), open = Advanced (all apps). */
@Composable
private fun HomeSimpleModeToggle(simpleModeEnabled: Boolean) {
    val description =
        stringResource(
            if (simpleModeEnabled) R.string.home_apps_show_advanced else R.string.home_apps_show_simple,
        )
    IconButton(
        onClick = { SimpleModeStore.setSimpleModeEnabled(!simpleModeEnabled) },
        modifier = Modifier.semantics { contentDescription = description }.testTag("home_apps_mode_toggle"),
    ) {
        Icon(
            imageVector = if (simpleModeEnabled) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Fork (homie): pill entry in the apps sheet footer (profile settings left, all options right). */
@Composable
private fun HomeSheetPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.size(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** Fork (homie): full-screen window with every app, independent of Simple Mode. */
@Composable
private fun HomeAllAppsDialog(
    tiles: List<HomeAppTile>,
    onDismiss: () -> Unit,
    onPicked: () -> Unit,
) {
    val layout = homeAppsLayout(tiles, HomeAppsPinnedRows) { homeAppSlot(it.key) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize().testTag("home_apps_all_dialog"),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(HOME_APPS_GRID_SPAN),
                modifier = Modifier.fillMaxSize(),
                contentPadding =
                    androidx.compose.foundation.layout
                        .PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.home_apps_all_title),
                            modifier = Modifier.weight(1f).semantics { heading() },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        val close = stringResource(R.string.grouped_close)
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.semantics { contentDescription = close },
                        ) {
                            Icon(
                                Icons.Outlined.Close,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                homeAppsGridItems(layout, onPicked)
            }
        }
    }
}
