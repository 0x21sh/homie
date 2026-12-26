package com.m57.hermescontrol

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HistoryEdu
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ViewKanban
import androidx.compose.material.icons.filled.Webhook
import androidx.compose.material.icons.filled.Workspaces
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation3.runtime.NavKey
import com.m57.hermescontrol.ui.common.NeurologyIcon
import com.m57.hermescontrol.ui.inbox.InboxMessagesContent
import com.m57.hermescontrol.ui.inbox.InboxOverviewContent
import com.m57.hermescontrol.ui.settings.ConnectionsPage
import com.m57.hermescontrol.ui.achievements.AchievementsScreen as AchievementsScreenContent
import com.m57.hermescontrol.ui.analytics.AnalyticsScreen as AnalyticsScreenContent
import com.m57.hermescontrol.ui.billing.BillingScreen as BillingScreenContent
import com.m57.hermescontrol.ui.capabilities.CapabilitiesScreen as CapabilitiesScreenContent
import com.m57.hermescontrol.ui.channels.ChannelsScreen as ChannelsScreenContent
import com.m57.hermescontrol.ui.chat.ChatScreen as ChatScreenContent
import com.m57.hermescontrol.ui.config.ConfigScreen as ConfigScreenContent
import com.m57.hermescontrol.ui.cron.CronJobsScreen as CronJobsScreenContent
import com.m57.hermescontrol.ui.files.FilesScreen as FilesScreenContent
import com.m57.hermescontrol.ui.inbox.InboxScreen as InboxScreenContent
import com.m57.hermescontrol.ui.kanban.KanbanScreen as KanbanScreenContent
import com.m57.hermescontrol.ui.keys.KeysScreen as KeysScreenContent
import com.m57.hermescontrol.ui.localmodels.LocalModelsScreen as LocalModelsScreenContent
import com.m57.hermescontrol.ui.logs.LogsScreen as LogsScreenContent
import com.m57.hermescontrol.ui.memory.MemoryScreen as MemoryScreenContent
import com.m57.hermescontrol.ui.model.ModelScreen as ModelScreenContent
import com.m57.hermescontrol.ui.pairing.PairingScreen as PairingScreenContent
import com.m57.hermescontrol.ui.profiles.ProfilesScreen as ProfilesScreenContent
import com.m57.hermescontrol.ui.projects.ProjectsScreen as ProjectsScreenContent
import com.m57.hermescontrol.ui.providers.ProvidersScreen as ProvidersScreenContent
import com.m57.hermescontrol.ui.sessions.SessionsScreen as HistoryScreenContent
import com.m57.hermescontrol.ui.settings.SettingsScreen as SettingsScreenContent
import com.m57.hermescontrol.ui.system.SystemScreen as SystemScreenContent
import com.m57.hermescontrol.ui.webhooks.WebhooksScreen as WebhooksScreenContent

/** Order of the tiles in „Apps entdecken“. */
enum class AppGroup {
    CONVERSE,
    AUTOMATE,
    CONFIGURE,
    INSPECT,
}

data class ScreenDefinition(
    val key: NavKey,
    @param:StringRes val labelRes: Int,
    val icon: ImageVector,
    /** Group in „Apps entdecken“; null keeps the screen out of it. */
    val appGroup: AppGroup?,
    val lockedAppGroup: AppGroup? = appGroup,
    val content: @Composable (sessionId: String?, onBack: () -> Unit) -> Unit,
)

object ScreenRegistry {
    val ALL_SCREENS =
        listOfNotNull(
            ScreenDefinition(
                ChatScreen,
                R.string.screen_chat,
                Icons.AutoMirrored.Filled.Chat,
                null,
                lockedAppGroup = AppGroup.CONVERSE,
            ) { sessionId, _ -> ChatScreenContent(sessionId = sessionId) },
            ScreenDefinition(
                HistoryScreen,
                R.string.screen_history,
                Icons.Filled.History,
                null,
                lockedAppGroup = AppGroup.CONVERSE,
            ) { _, onBack -> HistoryScreenContent(onBack = onBack) },
            ScreenDefinition(
                InboxScreen,
                R.string.screen_inbox,
                Icons.Filled.Inbox,
                AppGroup.CONVERSE,
            ) { _, onBack -> InboxScreenContent(onBack = onBack) },
            ScreenDefinition(
                ProjectsScreen,
                R.string.screen_projects,
                Icons.Filled.Workspaces,
                null,
                lockedAppGroup = AppGroup.CONVERSE,
            ) { _, onBack -> ProjectsScreenContent(onBack = onBack) },
            ScreenDefinition(
                ProfilesScreen,
                R.string.screen_profiles,
                Icons.Filled.AccountCircle,
                null,
            ) { _, onBack -> ProfilesScreenContent(onBack = onBack) },
            ScreenDefinition(
                CronJobsScreen,
                R.string.screen_cron,
                Icons.Filled.Schedule,
                null,
            ) { _, onBack -> CronJobsScreenContent(onBack = onBack) },
            ScreenDefinition(
                InboxOverviewScreen,
                R.string.cron_inbox_title,
                Icons.Filled.Inbox,
                null,
            ) { _, _ -> InboxOverviewContent() },
            ScreenDefinition(
                InboxMessagesScreen,
                R.string.cron_inbox_title,
                Icons.Filled.Inbox,
                null,
            ) { _, _ -> InboxMessagesContent() },
            ScreenDefinition(
                WebhooksScreen,
                R.string.screen_webhooks,
                Icons.Filled.Webhook,
                null,
            ) { _, onBack -> WebhooksScreenContent(onBack = onBack) },
            ScreenDefinition(
                KanbanScreen,
                R.string.screen_kanban,
                Icons.Filled.ViewKanban,
                AppGroup.AUTOMATE,
            ) { _, onBack -> KanbanScreenContent(onBack = onBack) },
            ScreenDefinition(
                CapabilitiesScreen,
                R.string.screen_capabilities,
                Icons.Filled.Extension,
                AppGroup.CONFIGURE,
            ) { _, onBack -> CapabilitiesScreenContent(onBack = onBack) },
            ScreenDefinition(
                ConfigScreen,
                R.string.screen_config,
                Icons.Filled.Code,
                AppGroup.CONFIGURE,
            ) { _, onBack -> ConfigScreenContent(onBack = onBack) },
            ScreenDefinition(
                MemoryScreen,
                R.string.screen_memory,
                NeurologyIcon,
                null,
            ) { _, onBack -> MemoryScreenContent(onBack = onBack) },
            ScreenDefinition(
                ModelScreen,
                R.string.screen_models,
                Icons.Filled.Psychology,
                AppGroup.CONFIGURE,
            ) { _, onBack -> ModelScreenContent(onBack = onBack) },
            ScreenDefinition(
                LocalModelsScreen,
                R.string.screen_local_models,
                Icons.Filled.Memory,
                AppGroup.CONFIGURE,
            ) { _, onBack -> LocalModelsScreenContent(onBack = onBack) },
            ScreenDefinition(
                PairingScreen,
                R.string.screen_pairing,
                Icons.Filled.Devices,
                AppGroup.CONFIGURE,
            ) { _, onBack -> PairingScreenContent(onBack = onBack) },
            ScreenDefinition(
                KeysScreen,
                R.string.screen_keys,
                Icons.Filled.Key,
                AppGroup.CONFIGURE,
            ) { _, onBack -> KeysScreenContent(onBack = onBack) },
            ScreenDefinition(
                ChannelsScreen,
                R.string.screen_channels,
                Icons.Filled.Sensors,
                AppGroup.CONFIGURE,
            ) { _, onBack -> ChannelsScreenContent(onBack = onBack) },
            ScreenDefinition(
                ProvidersScreen,
                R.string.screen_providers,
                Icons.Filled.Cloud,
                AppGroup.CONFIGURE,
            ) { _, onBack -> ProvidersScreenContent(onBack = onBack) },
            ScreenDefinition(
                SystemScreen,
                R.string.screen_system,
                Icons.Filled.Dns,
                AppGroup.INSPECT,
            ) { _, onBack -> SystemScreenContent(onBack = onBack) },
            ScreenDefinition(
                LogsScreen,
                R.string.screen_logs,
                Icons.Filled.HistoryEdu,
                AppGroup.INSPECT,
            ) { _, onBack -> LogsScreenContent(onBack = onBack) },
            ScreenDefinition(
                AnalyticsScreen,
                R.string.screen_analytics,
                Icons.Filled.BarChart,
                null,
            ) { _, onBack -> AnalyticsScreenContent(onBack = onBack) },
            if (BuildConfig.PLAY_DISTRIBUTION) {
                null
            } else {
                ScreenDefinition(
                    BillingScreen,
                    R.string.screen_billing,
                    Icons.Filled.AccountBalanceWallet,
                    AppGroup.INSPECT,
                ) { _, onBack -> BillingScreenContent(onBack = onBack) }
            },
            ScreenDefinition(
                FilesScreen,
                R.string.screen_files,
                Icons.Filled.Folder,
                AppGroup.INSPECT,
            ) { _, onBack -> FilesScreenContent(onBack = onBack) },
            ScreenDefinition(
                AchievementsScreen,
                R.string.screen_achievements,
                Icons.Filled.EmojiEvents,
                AppGroup.INSPECT,
            ) { _, onBack -> AchievementsScreenContent(onBack = onBack) },
            ScreenDefinition(
                ConnectionsScreen,
                R.string.screen_connections,
                Icons.Filled.Dns,
                null,
            ) { _, _ -> ConnectionsPage() },
            ScreenDefinition(
                SettingsScreen,
                R.string.screen_settings,
                Icons.Filled.Settings,
                // Fork (homie): „Apps entdecken“ adds settings itself.
                null,
            ) { _, _ ->
                SettingsScreenContent(
                    onNavigateToLogin = {
                        NavigationController.navigateTo(AuthLoginScreen)
                    },
                )
            },
        )
}
