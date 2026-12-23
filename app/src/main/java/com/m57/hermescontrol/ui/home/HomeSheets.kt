package com.m57.hermescontrol.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Group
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
import com.m57.hermescontrol.GroupListKey
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.R
import com.m57.hermescontrol.SettingsScreen
import com.m57.hermescontrol.ScreenRegistry
import com.m57.hermescontrol.applock.ModalBottomSheet
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.profilelock.ProfileLock

/** Fork (homie): shared radius of the home sheets' tiles and rows (GrokBot-style redesign). */
private val HomeSheetTileShape = RoundedCornerShape(20.dp)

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
            if (tiles.isEmpty()) null else section.titleRes to tiles
        }.map { it.first to it.second.toList() }.toMutableList().also { list ->
            // Settings has no drawer section (it was the drawer footer); it goes first, ahead of the server config tile.
            if (ProfileLock.allows(SettingsScreen)) {
                val settingsTile = HomeAppTile(SettingsScreen, R.string.screen_settings, Icons.Outlined.Settings)
                if (list.isEmpty()) {
                    list += R.string.home_apps_section_more to listOf(settingsTile)
                } else {
                    list[0] = list[0].first to (listOf(settingsTile) + list[0].second)
                }
            }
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
            sections.forEach { (titleRes, tiles) ->
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        text = stringResource(titleRes),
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
