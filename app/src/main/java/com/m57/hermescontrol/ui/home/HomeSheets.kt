package com.m57.hermescontrol.ui.home

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.m57.hermescontrol.SettingsSimpleMode
import com.m57.hermescontrol.ScreenRegistry
import com.m57.hermescontrol.applock.ModalBottomSheet
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.SimpleModeStore
import com.m57.hermescontrol.profilelock.ProfileLock
import com.m57.hermescontrol.ui.common.ExpressiveIconButton as IconButton
import com.m57.hermescontrol.ui.common.HermesTooltip
import com.m57.hermescontrol.ui.viewmode.isTechnicalDestination

/** Fork (homie): shared radius of the home sheets' tiles and rows (GrokBot-style redesign). */
private val HomeSheetTileShape = RoundedCornerShape(20.dp)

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
    val simpleMode by SimpleModeStore.config.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val allTiles = rememberHomeAppTiles(onDismiss)
    val dataScope by AuthManager.dataScopeFlow.collectAsStateWithLifecycle()
    val profileLocked = ProfileLock.state.collectAsStateWithLifecycle().value.locked
    // Simple Mode shows the curated set, Advanced every app.
    val visible = allTiles.filter { it.id !is NavKey || simpleMode.isKeyVisible(it.id) }
    // Same target as the profile name in the chat header: Bot Settings of the active profile.
    // Always shown (not filtered by Simple Mode), hidden only while the profile lock is on.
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
    val tiles = homeAppsOrder(visible, HomeAppsPinned) { homeAppSlot(it.id) } + listOfNotNull(profileTile)
    // Fork (homie): with the eye open (all apps) the global simple view folds technical apps
    // into a collapsed „Technik“ group; the eye's own curated set is never touched.
    val advancedView = com.m57.hermescontrol.ui.viewmode.isAdvancedView()
    val technical =
        if (advancedView || simpleMode.enabled) {
            emptyList()
        } else {
            tiles.filter { (it.id as? NavKey)?.let { key -> isTechnicalDestination(key) } == true }
        }
    val columns = homeAppsColumns(tiles.size - technical.size)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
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
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HomeSimpleModeEditButton(onDismiss)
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
            items(tiles - technical.toSet(), key = { it.id.toString() }) { tile -> HomeAppTileCell(tile) }
            if (technical.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) { HomeTechnicalApps(technical, columns) }
            }
        }
    }
}

/** Fork (homie): every app the old drawer offered (same profile-lock filter), unfiltered by Simple Mode. */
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

/** Fork (homie): pinned order of "Apps entdecken"; everything else follows in registry order. */
private val HomeAppsPinned: List<Any> =
    listOf(InboxScreen, GroupListKey::class, ModelScreen, LocalModelsScreen, ProvidersScreen, SettingsScreen)

/** Group-chat keys carry their data scope; they all occupy the same pinned slot. */
private fun homeAppSlot(id: Any): Any = if (id is GroupListKey) GroupListKey::class else id

@Composable
private fun HomeAppTileCell(tile: HomeAppTile) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(HomeSheetTileShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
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

/** Fork (homie): pencil left of the title, opens the Simple-Mode app selection (main entry point). */
@Composable
private fun HomeSimpleModeEditButton(onDismiss: () -> Unit) {
    val description = stringResource(R.string.home_apps_edit_simple)
    HermesTooltip(description) {
        IconButton(
            onClick = {
                onDismiss()
                NavigationController.navigateTo(SettingsSimpleMode)
            },
            modifier = Modifier.semantics { contentDescription = description }.testTag("home_apps_edit_simple"),
        ) {
            Icon(
                imageVector = Icons.Outlined.Edit,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Fork (homie): eye toggle, closed = Simple Mode (curated apps), open = Advanced (all apps). */
@Composable
private fun HomeSimpleModeToggle(simpleModeEnabled: Boolean) {
    val description =
        stringResource(
            if (simpleModeEnabled) R.string.home_apps_show_advanced else R.string.home_apps_show_simple,
        )
    HermesTooltip(description) {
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
