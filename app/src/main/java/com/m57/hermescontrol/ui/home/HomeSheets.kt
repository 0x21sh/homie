package com.m57.hermescontrol.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import com.m57.hermescontrol.BotSettingsKey
import com.m57.hermescontrol.GroupListKey
import com.m57.hermescontrol.InboxScreen
import com.m57.hermescontrol.KanbanScreen
import com.m57.hermescontrol.ModelScreen
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.R
import com.m57.hermescontrol.ScreenRegistry
import com.m57.hermescontrol.SettingsScreen
import com.m57.hermescontrol.applock.ModalBottomSheet
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.profilelock.ProfileLock
import com.m57.hermescontrol.ui.common.HermesTooltip
import com.m57.hermescontrol.ui.common.TonalDefaults
import com.m57.hermescontrol.ui.viewmode.advancedEntryStroke
import com.m57.hermescontrol.ui.common.ExpressiveIconButton as IconButton

/** Fork (homie): shared radius of the home sheets' tiles and rows (GrokBot-style redesign). */
private val HomeSheetTileShape = TonalDefaults.CardShape

private data class HomeAppTile(
    val id: Any,
    val label: Int,
    val icon: ImageVector,
    val onClick: () -> Unit,
    val testTag: String = "home_app_tile",
)

/**
 * Fork (homie): "Apps entdecken" behind the home grid button. Offers every destination the old
 * navigation drawer offered (same profile-lock filter) plus the profile settings in one
 * continuous list: up to three entries share a row of three, more go two per row.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeAppsSheet(onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val allTiles = rememberHomeAppTiles(onDismiss)
    val dataScope by AuthManager.dataScopeFlow.collectAsStateWithLifecycle()
    val profileLocked = ProfileLock.state.collectAsStateWithLifecycle().value.locked
    // Same target as the profile name in the chat header: Bot Settings of the active profile.
    // Always shown, hidden only while the profile lock is on.
    val profileTile =
        dataScope?.takeUnless { profileLocked }?.let { scope ->
            HomeAppTile(
                id = "profile_settings",
                label = R.string.home_apps_profile_settings,
                icon = Icons.Outlined.ManageAccounts,
                onClick = {
                    onDismiss()
                    NavigationController.navigateTo(BotSettingsKey(scope.inMemoryKey()))
                },
                testTag = "home_apps_profile_settings",
            )
        }
    // Default apps first (pinned order), everything else in registry order.
    val tiles = homeAppsOrder(allTiles + listOfNotNull(profileTile), HomeAppsPinned) { homeAppSlot(it.id) }
    // Fork (homie): the advanced view shows every app flat. The simple view shows the apps chosen
    // with the pencil and folds the rest into the collapsed group below them.
    val advancedView = com.m57.hermescontrol.ui.viewmode.isAdvancedView()
    val resources = LocalContext.current.resources
    val idOf: (HomeAppTile) -> String = { resources.getResourceEntryName(it.label) }
    val visibleIds by HomeAppsVisibilityStore.visible.collectAsStateWithLifecycle()
    var editing by rememberSaveable { mutableStateOf(false) }
    val editMode = editing && !advancedView
    val split =
        if (advancedView || editMode) HomeAppsSplit(tiles, emptyList()) else splitHomeApps(tiles, visibleIds, idOf)
    // Apps the simple view would fold away: the advanced view marks exactly these.
    val advancedOnly =
        if (advancedView) splitHomeApps(tiles, visibleIds, idOf).folded.mapTo(HashSet()) { it.id } else emptySet()
    val columns = homeAppsColumns(split.visible.size)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            modifier = Modifier.fillMaxWidth().testTag("home_apps_sheet"),
            contentPadding =
                androidx.compose.foundation.layout
                    .PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (editMode) {
                // While editing, the pencil sits in the top left corner and closes the editor.
                item(span = { GridItemSpan(maxLineSpan) }) { HomeAppsEditHeader(onDone = { editing = false }) }
                val available = tiles.map(idOf)
                items(tiles, key = { it.id.toString() }) { tile ->
                    val id = idOf(tile)
                    HomeAppEditCell(tile, shown = id in visibleIds) { HomeAppsVisibilityStore.toggle(id, available) }
                }
            } else {
                items(split.visible, key = { it.id.toString() }) { tile ->
                    HomeAppTileCell(tile, marked = tile.id in advancedOnly)
                }
                if (split.folded.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) { HomeTechnicalApps(split.folded, columns) }
                }
                // The pencil exists only in the simple view; bottom left under the apps.
                if (!advancedView) {
                    item(span = { GridItemSpan(maxLineSpan) }) { HomeAppsEditButton(onClick = { editing = true }) }
                }
            }
        }
    }
}

/** Fork (homie): pencil bottom left of the apps sheet; opens the visible-apps editor. */
@Composable
private fun HomeAppsEditButton(onClick: () -> Unit) {
    val description = stringResource(R.string.home_apps_edit_visible)
    Row(Modifier.fillMaxWidth()) {
        HermesTooltip(description) {
            IconButton(
                onClick = onClick,
                modifier = Modifier.semantics { contentDescription = description }.testTag("home_apps_edit"),
            ) {
                Icon(Icons.Outlined.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Fork (homie): editor header; the pencil moves to the top left corner and ends editing. */
@Composable
private fun HomeAppsEditHeader(onDone: () -> Unit) {
    val description = stringResource(R.string.home_apps_edit_done)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        HermesTooltip(description) {
            IconButton(
                onClick = onDone,
                modifier = Modifier.semantics { contentDescription = description }.testTag("home_apps_edit_done"),
            ) {
                Icon(Icons.Outlined.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
        }
        Text(
            text = stringResource(R.string.home_apps_edit_hint),
            modifier = Modifier.weight(1f).padding(start = 4.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Fork (homie): tile in the editor; tap toggles between visible and folded. */
@Composable
private fun HomeAppEditCell(
    tile: HomeAppTile,
    shown: Boolean,
    onToggle: () -> Unit,
) {
    val state = stringResource(if (shown) R.string.home_apps_state_visible else R.string.home_apps_state_folded)
    Box(Modifier.semantics { stateDescription = state }) {
        Box(Modifier.alpha(if (shown) 1f else 0.45f)) {
            HomeAppTileCell(tile.copy(onClick = onToggle, testTag = "home_apps_edit_tile"))
        }
        Icon(
            imageVector = if (shown) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
            contentDescription = null,
            tint = if (shown) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).size(18.dp),
        )
    }
}

/** Fork (homie): every app the old drawer offered (same profile-lock filter), always unfiltered. */
@Composable
private fun rememberHomeAppTiles(onDismiss: () -> Unit): List<HomeAppTile> {
    val lockState by ProfileLock.state.collectAsStateWithLifecycle()
    val dataScope by AuthManager.dataScopeFlow.collectAsStateWithLifecycle()
    fun tile(
        key: NavKey,
        label: Int,
        icon: ImageVector,
    ) = HomeAppTile(key, label, icon, onClick = {
        onDismiss()
        NavigationController.navigateTo(key)
    })
    // Same inventory as the old drawer sections (same profile-lock filter), flattened in section order.
    return buildList {
        com.m57.hermescontrol.DrawerSection.entries.forEach { section ->
            ScreenRegistry.ALL_SCREENS
                .filter {
                    val entrySection = if (lockState.locked) it.lockedDrawerSection else it.drawerSection
                    entrySection == section && ProfileLock.allows(it.key)
                }.mapTo(this) { tile(it.key, it.labelRes, it.icon) }
            val groupScope = dataScope
            val converse = section == com.m57.hermescontrol.DrawerSection.CONVERSE
            if (converse && !lockState.locked && groupScope != null) {
                add(tile(GroupListKey(groupScope.inMemoryKey()), R.string.group_list_title, Icons.Outlined.Group))
            }
        }
        // Settings has no drawer section (it was the drawer footer).
        if (ProfileLock.allows(SettingsScreen)) {
            add(tile(SettingsScreen, R.string.screen_settings, Icons.Outlined.Settings))
        }
    }
}

/** Fork (homie): the default apps lead in this order; everything else follows in registry order. */
private val HomeAppsPinned: List<Any> =
    listOf(InboxScreen, GroupListKey::class, SettingsScreen, "profile_settings", KanbanScreen, ModelScreen)

/** Group-chat keys carry their data scope; they all occupy the same pinned slot. */
private fun homeAppSlot(id: Any): Any = if (id is GroupListKey) GroupListKey::class else id

@Composable
private fun HomeAppTileCell(
    tile: HomeAppTile,
    marked: Boolean = false,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(HomeSheetTileShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .then(if (marked) Modifier.border(advancedEntryStroke(), HomeSheetTileShape) else Modifier)
                .clickable(role = Role.Button, onClick = tile.onClick)
                .heightIn(min = 88.dp)
                .padding(8.dp)
                .testTag(tile.testTag),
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

/** Fork (homie): technical apps, collapsed in the global simple view. */
@Composable
private fun HomeTechnicalApps(
    tiles: List<HomeAppTile>,
    columns: Int,
) {
    Box(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        com.m57.hermescontrol.ui.viewmode.AdvancedCollapsible(
            title = stringResource(R.string.view_mode_technical_apps),
            testTag = "home_apps_technical",
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                tiles.chunked(columns).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { tile ->
                            Box(Modifier.weight(1f)) { HomeAppTileCell(tile) }
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}
