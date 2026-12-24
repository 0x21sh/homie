package com.m57.hermescontrol.ui.bots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Webhook
import com.m57.hermescontrol.ui.common.ExpressiveFilledTonalButton as FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m57.hermescontrol.BotSettingsPage
import com.m57.hermescontrol.R
import com.m57.hermescontrol.applock.AlertDialog
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.model.BotAvatarMeta
import com.m57.hermescontrol.data.model.BotIcon
import com.m57.hermescontrol.ui.common.BotAvatar
import com.m57.hermescontrol.ui.common.GroupedCard
import com.m57.hermescontrol.ui.common.GroupedCardDefaults
import com.m57.hermescontrol.ui.common.GroupedCardLabel
import com.m57.hermescontrol.ui.common.GroupedCircleButton
import com.m57.hermescontrol.ui.common.GroupedRow
import com.m57.hermescontrol.ui.common.GroupedSwitchRow
import com.m57.hermescontrol.ui.common.ExpressiveTextButton as TextButton
import com.m57.hermescontrol.ui.common.ExpressiveFilledTonalButton as FilledTonalButton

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
 * Fork (homie): GrokBot-style bot profile — big avatar, name, „Bearbeiten" pill and calm grouped
 * cards (Bibliothek, Computer, Bot konfigurieren). Same destinations as before, regrouped.
 */
@Composable
internal fun BotProfileOverview(
    name: String,
    avatar: BotAvatarMeta?,
    mobileIcon: BotIcon?,
    onOpenPage: (BotSettingsPage) -> Unit,
    onEdit: (() -> Unit)? = null,
    extraContent: @Composable () -> Unit = {},
) {
    var notify by remember { mutableStateOf(AuthManager.isNotifySessionCompletions()) }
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
        Column(
            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BotAvatar(
                name = name,
                avatar = avatar?.copy(shape = "circle"),
                size = 104.dp,
                showPresence = false,
                mobileIcon = mobileIcon,
                // Canvas colour, not primaryContainer (= chat bubble colour in HomeBotTheme).
                backgroundColor = MaterialTheme.colorScheme.background,
            )
            Text(
                text = name,
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            if (onEdit != null) {
                // The editor is a bottom sheet, which vibrates itself when it opens.
                FilledTonalButton(onClick = onEdit, shape = CircleShape) {
                    Text(stringResource(R.string.grouped_edit))
                }
            }
        }

        val row: (Int, androidx.compose.ui.graphics.vector.ImageVector, BotSettingsPage) -> @Composable () -> Unit =
            { label, icon, page ->
                { GroupedRow(title = stringResource(label), icon = icon, onClick = { onOpenPage(page) }) }
            }

        GroupedSection(stringResource(R.string.bot_settings_chats)) {
            GroupedCard(
                rows =
                    listOf(
                        row(R.string.bot_settings_chats, Icons.AutoMirrored.Outlined.Chat, BotSettingsPage.CHATS),
                        row(R.string.group_list_title, Icons.Outlined.Group, BotSettingsPage.GROUPS),
                    ),
            )
        }

        // Fork (homie): the simple view moves skills, usage, toolsets and webhooks
        // into one collapsed „Erweiterte Bot-Einstellungen“ card at the end.
        val advanced = com.m57.hermescontrol.ui.viewmode.isAdvancedView()
        // Fork (homie): the server profile always sits in „Bot konfigurieren“, in both views.
        val profileRow = row(R.string.bot_settings_profile, Icons.Outlined.Memory, BotSettingsPage.PROFILE)
        val technicalRows =
            listOf(
                row(R.string.screen_skills, Icons.AutoMirrored.Outlined.MenuBook, BotSettingsPage.SKILLS),
                row(R.string.bot_settings_usage, Icons.Outlined.BarChart, BotSettingsPage.ANALYTICS),
                row(R.string.screen_toolsets, Icons.Outlined.Tune, BotSettingsPage.TOOLSETS),
                row(R.string.screen_webhooks, Icons.Outlined.Webhook, BotSettingsPage.WEBHOOKS),
                // Fork (homie): the notification switch lives in the advanced bot settings.
                {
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
                },
            ).map<@Composable () -> Unit, @Composable () -> Unit> { entry ->
                { com.m57.hermescontrol.ui.viewmode.AdvancedEntry(content = entry) }
            }

        GroupedSection(stringResource(R.string.grouped_configure_bot)) {
            GroupedCard(
                rows =
                    listOf(
                        profileRow,
                        row(R.string.bot_settings_routines, Icons.Outlined.Schedule, BotSettingsPage.ROUTINES),
                        row(R.string.screen_memory, Icons.Outlined.Psychology, BotSettingsPage.MEMORY),
                        row(R.string.screen_projects, Icons.Outlined.Folder, BotSettingsPage.PROJECTS),
                    ) + (if (advanced) technicalRows else emptyList()),
            )
        }

        if (!advanced) {
            com.m57.hermescontrol.ui.viewmode.AdvancedCollapsible(
                title = stringResource(R.string.view_mode_bot_advanced),
                testTag = "bot_profile_advanced_collapsible",
            ) {
                GroupedCard(rows = technicalRows)
            }
        }

        extraContent()
    }
}

@Composable
private fun GroupedSection(
    label: String,
    content: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        GroupedCardLabel(label)
        content()
    }
}
