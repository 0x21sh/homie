package com.m57.hermescontrol.ui.bots

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.BotSettingsPage
import com.m57.hermescontrol.R
import com.m57.hermescontrol.applock.AlertDialog
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.theme.AppDesign
import com.m57.hermescontrol.theme.LocalAppDesign
import com.m57.hermescontrol.ui.common.GroupedCard
import com.m57.hermescontrol.ui.common.GroupedCardDefaults
import com.m57.hermescontrol.ui.common.GroupedCircleButton
import com.m57.hermescontrol.ui.common.GroupedRow
import com.m57.hermescontrol.ui.common.GroupedSwitchRow
import com.m57.hermescontrol.ui.orbit.OrbitGroup
import com.m57.hermescontrol.ui.orbit.OrbitRow
import com.m57.hermescontrol.ui.settings.components.SettingsPageColumn
import com.m57.hermescontrol.ui.common.ExpressiveTextButton as TextButton

/** Fork (homie): trailing action of the bot profile — a direct, confirmed delete button. */
@Composable
internal fun BotProfileActions(
    name: String,
    onDelete: (() -> Unit)?,
) {
    if (onDelete == null) return
    var confirmDelete by remember { mutableStateOf(false) }
    GroupedCircleButton(
        icon = Icons.Outlined.Delete,
        contentDescription = stringResource(R.string.grouped_delete_bot),
        onClick = { confirmDelete = true },
        tint = MaterialTheme.colorScheme.error,
        modifier = Modifier.padding(end = 8.dp).testTag("bot_profile_delete"),
    )
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.grouped_delete_bot)) },
            text = { Text(stringResource(R.string.grouped_delete_bot_confirm, name)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDelete()
                }) { Text(stringResource(R.string.grouped_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(android.R.string.cancel)) }
            },
        )
    }
}

/**
 * Fork (homie): GrokBot-style bot profile — [header] ([BotProfileCarousel]), the card „Chats“ and
 * one entry each for the Provider and Profil sub-menus, plus the single rows Projekte and
 * Benachrichtigungen. Same destinations as before, regrouped.
 */
@Composable
internal fun BotProfileOverview(
    onOpenPage: (BotSettingsPage) -> Unit,
    header: @Composable () -> Unit,
    extraContent: @Composable () -> Unit = {},
) {
    var notify by remember { mutableStateOf(AuthManager.isNotifySessionCompletions()) }
    if (LocalAppDesign.current == AppDesign.ORBIT) {
        // Orbit: portrait header plus 61dp rows in 22dp surfaceContainer groups.
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .testTag("bot_profile_overview")
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            header()
            OrbitGroup {
                OrbitRow(
                    title = stringResource(R.string.bot_settings_chats),
                    icon = Icons.AutoMirrored.Outlined.Chat,
                    onClick = { onOpenPage(BotSettingsPage.CHATS) },
                )
                OrbitRow(
                    title = stringResource(R.string.group_list_title),
                    icon = Icons.Outlined.Group,
                    onClick = { onOpenPage(BotSettingsPage.GROUPS) },
                )
            }
            OrbitGroup {
                OrbitRow(
                    title = stringResource(R.string.grouped_provider),
                    icon = Icons.Outlined.Tune,
                    onClick = { onOpenPage(BotSettingsPage.PROVIDER_MENU) },
                )
            }
            OrbitGroup {
                OrbitRow(
                    title = stringResource(R.string.grouped_profile),
                    icon = Icons.Outlined.Person,
                    onClick = { onOpenPage(BotSettingsPage.PROFILE_MENU) },
                )
            }
            OrbitGroup {
                OrbitRow(
                    title = stringResource(R.string.grouped_notifications),
                    subtitle = stringResource(R.string.grouped_bot_notifications_help),
                    icon = Icons.Outlined.Notifications,
                    showChevron = false,
                    divider = false,
                    end = {
                        com.m57.hermescontrol.ui.common.ExpressiveSwitch(
                            checked = notify,
                            onCheckedChange = {
                                notify = it
                                AuthManager.setNotifySessionCompletions(it)
                            },
                            modifier = Modifier.testTag("bot_profile_notifications_switch"),
                        )
                    },
                )
            }
            extraContent()
        }
        return
    }
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .testTag("bot_profile_overview")
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(GroupedCardDefaults.GroupSpacing),
    ) {
        header()

        val row: (Int, ImageVector, BotSettingsPage) -> @Composable () -> Unit =
            { label, icon, page ->
                botMenuRow(label, icon, page, onOpenPage)
            }

        GroupedCard(
            rows =
                listOf(
                    row(R.string.bot_settings_chats, Icons.AutoMirrored.Outlined.Chat, BotSettingsPage.CHATS),
                    row(R.string.group_list_title, Icons.Outlined.Group, BotSettingsPage.GROUPS),
                ),
        )

        GroupedCard(
            rows = listOf(row(R.string.grouped_provider, Icons.Outlined.Tune, BotSettingsPage.PROVIDER_MENU)),
        )

        GroupedCard(
            rows = listOf(row(R.string.grouped_profile, Icons.Outlined.Person, BotSettingsPage.PROFILE_MENU)),
        )

        val notificationRow: @Composable () -> Unit = {
            GroupedSwitchRow(
                title = stringResource(R.string.grouped_notifications),
                subtitle = stringResource(R.string.grouped_bot_notifications_help),
                icon = Icons.Outlined.Notifications,
                checked = notify,
                onCheckedChange = {
                    notify = it
                    AuthManager.setNotifySessionCompletions(it)
                },
                modifier = Modifier.testTag("bot_profile_notifications_switch"),
            )
        }

        GroupedCard(rows = listOf(notificationRow))

        extraContent()
    }
}

/** Fork (homie): the „Provider“ sub-menu of the bot profile (Modell, Sprach-Provider, Nutzung). */
@Composable
internal fun BotProfileProviderMenu(
    onOpenPage: (BotSettingsPage) -> Unit,
    onBack: () -> Unit,
) {
    BotSettingsScaffold(title = R.string.grouped_provider, onBack = onBack) {
        SettingsPageColumn {
            GroupedCard(
                rows =
                    listOf(
                        botMenuRow(R.string.profile_page_model, Icons.Outlined.Tune, BotSettingsPage.MODEL, onOpenPage),
                        botMenuRow(
                            R.string.homie_speech_providers_title,
                            Icons.Outlined.RecordVoiceOver,
                            BotSettingsPage.SPEECH,
                            onOpenPage,
                        ),
                        botMenuRow(
                            R.string.bot_settings_usage,
                            Icons.Outlined.BarChart,
                            BotSettingsPage.ANALYTICS,
                            onOpenPage,
                        ),
                    ),
            )
        }
    }
}

/** Fork (homie): the „Profil“ sub-menu of the bot profile (Routinen, Skills, Speicher, Persönlichkeit). */
@Composable
internal fun BotProfileProfileMenu(
    onOpenPage: (BotSettingsPage) -> Unit,
    onBack: () -> Unit,
) {
    BotSettingsScaffold(title = R.string.grouped_profile, onBack = onBack) {
        SettingsPageColumn {
            GroupedCard(
                rows =
                    listOf(
                        botMenuRow(
                            R.string.bot_settings_routines,
                            Icons.Outlined.Schedule,
                            BotSettingsPage.ROUTINES,
                            onOpenPage,
                        ),
                        botMenuRow(
                            R.string.screen_skills,
                            Icons.AutoMirrored.Outlined.MenuBook,
                            BotSettingsPage.SKILLS,
                            onOpenPage,
                        ),
                        botMenuRow(
                            R.string.screen_memory,
                            Icons.Outlined.Psychology,
                            BotSettingsPage.MEMORY,
                            onOpenPage,
                        ),
                        botMenuRow(
                            R.string.bot_settings_personality,
                            Icons.Outlined.Memory,
                            BotSettingsPage.PROFILE,
                            onOpenPage,
                        ),
                    ),
            )
        }
    }
}

private fun botMenuRow(
    @StringRes label: Int,
    icon: ImageVector,
    page: BotSettingsPage,
    onOpenPage: (BotSettingsPage) -> Unit,
): @Composable () -> Unit =
    {
        GroupedRow(title = stringResource(label), icon = icon, onClick = { onOpenPage(page) })
    }
