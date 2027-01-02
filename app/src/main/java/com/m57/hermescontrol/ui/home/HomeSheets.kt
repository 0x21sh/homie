package com.m57.hermescontrol.ui.home

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Workspaces
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import com.m57.hermescontrol.BotSettingsKey
import com.m57.hermescontrol.BotSettingsPage
import com.m57.hermescontrol.GroupListKey
import com.m57.hermescontrol.KanbanScreen
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.R
import com.m57.hermescontrol.ScreenRegistry
import com.m57.hermescontrol.SettingsScreen
import com.m57.hermescontrol.applock.ModalBottomSheet
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.theme.AppDesign
import com.m57.hermescontrol.theme.LocalAppDesign
import com.m57.hermescontrol.ui.common.HermesTooltip
import com.m57.hermescontrol.ui.common.TonalDefaults
import com.m57.hermescontrol.ui.orbit.OrbitAgentTabIcon
import com.m57.hermescontrol.ui.orbit.OrbitTileButton
import com.m57.hermescontrol.ui.settings.components.SettingsSegmentedCard
import com.m57.hermescontrol.ui.common.ExpressiveIconButton as IconButton

/** Fork (homie): shared radius of the home sheets' tiles and rows (GrokBot-style redesign). */
private val HomeSheetTileShape: androidx.compose.ui.graphics.Shape
    @Composable get() = TonalDefaults.CardShape

internal data class HomeAppTile(
    val id: Any,
    /** Stable id used by the Orbit nav store and picker; independent of the tile's nav key. */
    val stableId: String,
    val label: Int,
    val icon: ImageVector,
    val onClick: () -> Unit,
    val testTag: String = "home_app_tile",
)

/** One active-profile page offered in the app drawer and the Orbit nav picker. */
internal data class HomeProfilePage(
    val navId: String,
    val tileId: String,
    val label: Int,
    val icon: ImageVector,
    val page: BotSettingsPage?,
)

internal val HomeProfilePages: List<HomeProfilePage> =
    listOf(
        HomeProfilePage(
            "home_apps_profile_settings",
            "profile_settings",
            R.string.home_apps_profile_settings,
            Icons.Outlined.ManageAccounts,
            null,
        ),
        HomeProfilePage(
            "screen_memory",
            "bot_memory",
            R.string.screen_memory,
            Icons.Outlined.Psychology,
            BotSettingsPage.MEMORY,
        ),
        HomeProfilePage(
            "screen_projects",
            "bot_projects",
            R.string.screen_projects,
            Icons.Outlined.Workspaces,
            BotSettingsPage.PROJECTS,
        ),
        HomeProfilePage(
            "screen_skills",
            "bot_skills",
            R.string.screen_skills,
            Icons.Outlined.AutoAwesome,
            BotSettingsPage.SKILLS,
        ),
        HomeProfilePage(
            "screen_analytics",
            "bot_analytics",
            R.string.screen_analytics,
            Icons.Outlined.BarChart,
            BotSettingsPage.ANALYTICS,
        ),
    )

/** Stable app id for a drawer tile; Activity and Inbox keep the original Orbit tab ids. */
internal fun homeAppStableId(
    resources: android.content.res.Resources,
    label: Int,
): String =
    when (label) {
        R.string.screen_activity -> "activity"
        R.string.cron_inbox_title -> "inbox"
        R.string.orbit_tab_agents -> ORBIT_NAV_AGENTS_ID
        else -> resources.getResourceEntryName(label)
    }

/**
 * Fork (homie): "Apps entdecken" behind the home grid button. Offers every destination the old
 * classic navigation offered plus the profile settings in one
 * continuous list: up to three entries share a row of three, more go two per row.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeAppsSheet(onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        HomeAppsContent(
            onDismiss = onDismiss,
            modifier = Modifier.fillMaxWidth().testTag("home_apps_sheet"),
        )
    }
}

/** The apps grid on its own, reused by the sheet and the Orbit Apps destination. */
@Composable
internal fun HomeAppsContent(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenAgents: (() -> Unit)? = null,
) {
    val tiles = rememberHomeAppDrawerTiles(onDismiss = onDismiss, onOpenAgents = onOpenAgents)
    // Fork (homie): the apps chosen with the pencil; the rest sits in the collapsed group below them.
    val resources = LocalContext.current.resources
    val idOf: (HomeAppTile) -> String = { resources.getResourceEntryName(it.label) }
    val visibleIds by HomeAppsVisibilityStore.visible.collectAsStateWithLifecycle()
    var editing by rememberSaveable { mutableStateOf(false) }
    val split =
        if (editing) HomeAppsSplit(tiles, emptyList()) else splitHomeApps(tiles, visibleIds, idOf)
    val orbit = LocalAppDesign.current == AppDesign.ORBIT
    val columns = if (orbit) 3 else homeAppsColumns(split.visible.size)
    val classic = LocalAppDesign.current == AppDesign.CLASSIC
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = modifier,
        contentPadding =
            androidx.compose.foundation.layout
                .PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (!classic) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                HomeAppsSheetHeader(editing = editing, onToggleEdit = { editing = !editing })
            }
        }
        if (editing) {
            if (classic) {
                // Classic: the pencil sits in the top left corner and closes the editor.
                item(span = { GridItemSpan(maxLineSpan) }) { HomeAppsEditHeader(onDone = { editing = false }) }
            }
            val available = tiles.map(idOf)
            items(tiles, key = { it.id.toString() }) { tile ->
                val id = idOf(tile)
                HomeAppEditCell(tile, shown = id in visibleIds) { HomeAppsVisibilityStore.toggle(id, available) }
            }
        } else {
            items(split.visible, key = { it.id.toString() }) { tile ->
                HomeAppTileCell(tile)
            }
            if (split.folded.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) { HomeMoreApps(split.folded, columns) }
            }
            if (classic) {
                item(span = { GridItemSpan(maxLineSpan) }) { HomeAppsEditButton(onClick = { editing = true }) }
            }
        }
    }
}

/** Fork (homie): every tile of the app drawer, in drawer order (independent of visibility). */
@Composable
internal fun rememberHomeAppDrawerTiles(
    onDismiss: () -> Unit,
    onOpenAgents: (() -> Unit)? = null,
): List<HomeAppTile> {
    val allTiles = rememberHomeAppTiles(onDismiss, onOpenAgents)
    val dataScope by AuthManager.dataScopeFlow.collectAsStateWithLifecycle()
    val resources = LocalContext.current.resources
    val profileTiles =
        remember(dataScope, resources, onDismiss) {
            dataScope
                ?.let { scope ->
                    val key = scope.inMemoryKey()
                    val groupTile =
                        HomeAppTile(
                            id = "group_list_title",
                            stableId = "group_list_title",
                            label = R.string.group_list_title,
                            icon = Icons.Outlined.Group,
                            onClick = {
                                onDismiss()
                                NavigationController.navigateTo(GroupListKey(key))
                            },
                            testTag = "home_apps_group_list_title",
                        )
                    listOf(groupTile) +
                        HomeProfilePages.map { entry ->
                            HomeAppTile(
                                id = entry.tileId,
                                stableId = entry.navId,
                                label = entry.label,
                                icon = entry.icon,
                                onClick = {
                                    onDismiss()
                                    val destination = entry.page
                                    NavigationController.navigateTo(
                                        if (destination == null) {
                                            BotSettingsKey(key)
                                        } else {
                                            BotSettingsKey(key, destination)
                                        },
                                    )
                                },
                                testTag = "home_apps_${entry.tileId}",
                            )
                        }
                }.orEmpty()
        }
    // Default apps first (pinned order), everything else in registry order.
    return homeAppsOrder(allTiles + profileTiles, HomeAppsPinned) { it.id }
}

/** Classic apps sheet: pencil bottom left opens the visible-apps editor. */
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

/** Classic editor header: the pencil moves to the top left corner and ends editing. */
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

/** Fork (homie): sheet header (title left, edit action right) above the grid. */
@Composable
private fun HomeAppsSheetHeader(
    editing: Boolean,
    onToggleEdit: () -> Unit,
) {
    val description = stringResource(if (editing) R.string.home_apps_edit_done else R.string.home_apps_edit_visible)
    Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.home_apps_title),
                modifier = Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            com.m57.hermescontrol.ui.common.HermesIconButton(
                imageVector = if (editing) Icons.Outlined.Check else Icons.Outlined.Edit,
                label = description,
                onClick = onToggleEdit,
                modifier = Modifier.testTag(if (editing) "home_apps_edit_done" else "home_apps_edit"),
            )
        }
        if (editing) {
            Text(
                text = stringResource(R.string.home_apps_edit_hint),
                modifier = Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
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

/** Fork (homie): every app of the registry, in group order. */
@Composable
private fun rememberHomeAppTiles(
    onDismiss: () -> Unit,
    onOpenAgents: (() -> Unit)? = null,
): List<HomeAppTile> {
    val resources = LocalContext.current.resources

    fun tile(
        key: NavKey,
        label: Int,
        icon: ImageVector,
    ) = HomeAppTile(
        id = key,
        stableId = homeAppStableId(resources, label),
        label = label,
        icon = icon,
        onClick = {
            onDismiss()
            NavigationController.navigateTo(key)
        },
    )
    return buildList {
        if (onOpenAgents != null) {
            add(
                HomeAppTile(
                    id = ORBIT_NAV_AGENTS_ID,
                    stableId = ORBIT_NAV_AGENTS_ID,
                    label = R.string.orbit_tab_agents,
                    icon = OrbitAgentTabIcon,
                    onClick = {
                        onDismiss()
                        onOpenAgents()
                    },
                ),
            )
        }
        com.m57.hermescontrol.AppGroup.entries.forEach { group ->
            ScreenRegistry.ALL_SCREENS
                .filter { it.appGroup == group }
                .mapTo(this) { tile(it.key, it.labelRes, it.icon) }
        }
        // Settings has no group: it always comes last.
        add(tile(SettingsScreen, R.string.screen_settings, Icons.Outlined.Settings))
    }
}

/** Fork (homie): the default apps lead in this order; everything else follows in registry order. */
private val HomeAppsPinned: List<Any> =
    listOf("agents", SettingsScreen, "profile_settings", KanbanScreen, "group_list_title")

@Composable
internal fun HomeAppTileCell(tile: HomeAppTile) {
    if (LocalAppDesign.current == AppDesign.ORBIT) {
        // Orbit `.tiles`: 62×58dp icon plate with a 12sp label, no card background.
        OrbitTileButton(
            icon = tile.icon,
            label = stringResource(tile.label),
            onClick = tile.onClick,
            modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp),
            testTag = tile.testTag,
        )
        return
    }
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(HomeSheetTileShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .clickable(role = Role.Button, onClick = tile.onClick)
                .heightIn(min = 88.dp)
                .padding(horizontal = 8.dp, vertical = 8.dp)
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

/** Fork (homie): the apps not chosen for the sheet, collapsed until tapped. */
@Composable
private fun HomeMoreApps(
    tiles: List<HomeAppTile>,
    columns: Int,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SettingsSegmentedCard(
            index = 0,
            count = 1,
            onClick = { expanded = !expanded },
            modifier = Modifier.testTag("home_apps_more"),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.home_apps_more),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        AnimatedVisibility(visible = expanded) {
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
