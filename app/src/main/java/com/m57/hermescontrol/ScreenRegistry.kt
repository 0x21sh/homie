package com.m57.hermescontrol

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ViewKanban
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation3.runtime.NavKey
import com.m57.hermescontrol.ui.activity.ActivityScreenContent
import com.m57.hermescontrol.ui.inbox.InboxMessagesContent
import com.m57.hermescontrol.ui.inbox.InboxOverviewContent
import com.m57.hermescontrol.ui.settings.ConnectionsPage
import com.m57.hermescontrol.ui.chat.ChatScreen as ChatScreenContent
import com.m57.hermescontrol.ui.cron.CronJobsScreen as CronJobsScreenContent
import com.m57.hermescontrol.ui.kanban.KanbanScreen as KanbanScreenContent
import com.m57.hermescontrol.ui.sessions.SessionsScreen as HistoryScreenContent
import com.m57.hermescontrol.ui.settings.SettingsScreen as SettingsScreenContent
import com.m57.hermescontrol.ui.tickets.TicketsScreen as TicketsScreenContent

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
    val content: @Composable (sessionId: String?, onBack: () -> Unit) -> Unit,
)

object ScreenRegistry {
    val ALL_SCREENS =
        listOfNotNull(
            ScreenDefinition(
                ChatScreen,
                R.string.screen_chat,
                Icons.AutoMirrored.Filled.Chat,
                AppGroup.CONVERSE,
            ) { sessionId, onBack -> ChatScreenContent(sessionId = sessionId, onBack = onBack) },
            ScreenDefinition(
                HistoryScreen,
                R.string.screen_history,
                Icons.Filled.History,
                AppGroup.CONVERSE,
            ) { _, onBack -> HistoryScreenContent(onBack = onBack) },
            ScreenDefinition(
                ActivityScreen,
                R.string.screen_activity,
                Icons.Filled.Autorenew,
                AppGroup.CONVERSE,
            ) { _, onBack -> ActivityScreenContent(onBack = onBack) },
            ScreenDefinition(
                CronJobsScreen,
                R.string.screen_cron,
                Icons.Filled.Schedule,
                AppGroup.AUTOMATE,
            ) { _, onBack -> CronJobsScreenContent(onBack = onBack) },
            ScreenDefinition(
                InboxOverviewScreen,
                R.string.cron_inbox_title,
                Icons.Filled.Inbox,
                AppGroup.CONVERSE,
            ) { _, onBack -> InboxOverviewContent(onBack = onBack) },
            ScreenDefinition(
                InboxMessagesScreen,
                R.string.cron_inbox_title,
                Icons.Filled.Inbox,
                null,
            ) { _, _ -> InboxMessagesContent() },
            ScreenDefinition(
                TicketsScreen,
                R.string.screen_tickets,
                Icons.Filled.ConfirmationNumber,
                AppGroup.AUTOMATE,
            ) { _, onBack -> TicketsScreenContent(onBack = onBack) },
            ScreenDefinition(
                LibraryScreen,
                R.string.chat_library,
                Icons.Filled.Folder,
                AppGroup.CONVERSE,
            ) { _, onBack ->
                com.m57.hermescontrol.ui.chat
                    .ChatLibrary(onBack)
            },
            ScreenDefinition(
                KanbanScreen,
                R.string.screen_kanban,
                Icons.Filled.ViewKanban,
                AppGroup.AUTOMATE,
            ) { _, onBack -> KanbanScreenContent(onBack = onBack) },
            ScreenDefinition(
                ConnectionsScreen,
                R.string.screen_connections,
                Icons.Filled.Dns,
                AppGroup.CONFIGURE,
            ) { _, onBack -> ConnectionsPage(onBack = onBack) },
            ScreenDefinition(
                SettingsScreen,
                R.string.screen_settings,
                Icons.Filled.Settings,
                // Fork (homie): „Apps entdecken“ adds settings itself.
                null,
            ) { _, onBack ->
                SettingsScreenContent(
                    onNavigateToLogin = {
                        NavigationController.navigateTo(AuthLoginScreen)
                    },
                    onBack = onBack,
                )
            },
        )
}
