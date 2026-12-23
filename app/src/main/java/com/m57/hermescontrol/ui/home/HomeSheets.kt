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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Settings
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import com.m57.hermescontrol.ConnectionsScreen
import com.m57.hermescontrol.GroupListKey
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.R
import com.m57.hermescontrol.ScreenRegistry
import com.m57.hermescontrol.SettingsScreen
import com.m57.hermescontrol.applock.ModalBottomSheet
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.profilelock.ProfileLock

/** Fork (homie): shared radius of the home sheets' tiles and rows (GrokBot-style redesign). */
private val HomeSheetTileShape = RoundedCornerShape(20.dp)

/**
 * Fork (homie): the profile avatar's sheet — replaces the drawer header/footer on the home screen.
 * Shows who is active and routes to the app settings and connections.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeProfileSheet(
    title: String,
    avatar: @Composable () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 16.dp)) {
                avatar()
                Spacer(Modifier.width(12.dp))
                Text(
                    text = title,
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val rows =
                listOfNotNull(
                    Triple(SettingsScreen as NavKey, R.string.screen_settings, Icons.Outlined.Settings)
                        .takeIf { ProfileLock.allows(SettingsScreen) },
                    Triple(ConnectionsScreen as NavKey, R.string.home_profile_connections, Icons.Outlined.Hub)
                        .takeIf { ProfileLock.allows(ConnectionsScreen) },
                )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                rows.forEachIndexed { index, (key, label, icon) ->
                    val shape =
                        when {
                            rows.size == 1 -> HomeSheetTileShape
                            index == 0 -> RoundedCornerShape(20.dp, 20.dp, 4.dp, 4.dp)
                            index == rows.lastIndex -> RoundedCornerShape(4.dp, 4.dp, 20.dp, 20.dp)
                            else -> RoundedCornerShape(4.dp)
                        }
                    HomeSheetRow(
                        label = stringResource(label),
                        icon = icon,
                        shape = shape,
                        onClick = {
                            onDismiss()
                            NavigationController.navigateTo(key)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeSheetRow(
    label: String,
    icon: ImageVector,
    shape: androidx.compose.ui.graphics.Shape,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(16.dp))
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private data class HomeAppTile(
    val key: NavKey,
    val label: Int,
    val icon: ImageVector,
)

/**
 * Fork (homie): "Apps entdecken" behind the home grid button. Lists every destination the old
 * navigation drawer offered (same sections, same profile-lock filter) as a tile grid, so the
 * home flow no longer needs the drawer.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeAppsSheet(onDismiss: () -> Unit) {
    val lockState by ProfileLock.state.collectAsStateWithLifecycle()
    val dataScope by AuthManager.dataScopeFlow.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sections =
        com.m57.hermescontrol.DrawerSection.entries.mapNotNull { section ->
            val tiles =
                ScreenRegistry.ALL_SCREENS
                    .filter {
                        val entrySection = if (lockState.locked) it.lockedDrawerSection else it.drawerSection
                        entrySection == section && ProfileLock.allows(it.key)
                    }.map { HomeAppTile(it.key, it.labelRes, it.icon) }
                    .toMutableList()
            val groupScope = dataScope
            val converse = section == com.m57.hermescontrol.DrawerSection.CONVERSE
            if (converse && !lockState.locked && groupScope != null) {
                tiles +=
                    HomeAppTile(
                        GroupListKey(groupScope.inMemoryKey()),
                        R.string.group_list_title,
                        Icons.Outlined.Group,
                    )
            }
            if (tiles.isEmpty()) null else section to tiles
        }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 96.dp),
            modifier = Modifier.fillMaxWidth().testTag("home_apps_sheet"),
            contentPadding =
                androidx.compose.foundation.layout
                    .PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = stringResource(R.string.home_apps_title),
                    modifier = Modifier.padding(bottom = 4.dp).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            sections.forEach { (section, tiles) ->
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        text = stringResource(section.titleRes),
                        modifier = Modifier.padding(top = 12.dp, start = 4.dp).semantics { heading() },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(tiles, key = { it.key.toString() }) { tile ->
                    Column(
                        modifier =
                            Modifier
                                .clip(HomeSheetTileShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .clickable(role = Role.Button) {
                                    onDismiss()
                                    NavigationController.navigateTo(tile.key)
                                }.heightIn(min = 88.dp)
                                .padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                tile.icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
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
            }
        }
    }
}
