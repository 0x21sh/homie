package com.m57.hermescontrol

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable data object LandingScreen : NavKey

@Serializable data object AuthLoginScreen : NavKey

@Serializable data object AddGatewayScreen : NavKey

@Serializable data object ChatScreen : NavKey

@Serializable data object BotHomeScreen : NavKey

@Serializable data object SettingsScreen : NavKey

@Serializable data object CronJobsScreen : NavKey

/** Fork (homie): the inbox of all profiles, behind the top-left button on home. */
@Serializable data object InboxOverviewScreen : NavKey

/** Fork (homie): the inbox messages of the active profile; back returns to [InboxOverviewScreen]. */
@Serializable data object InboxMessagesScreen : NavKey

@Serializable data object HistoryScreen : NavKey

/** Fork (homie): activity view with running turns, pending approvals and today's finished runs. */
@Serializable data object ActivityScreen : NavKey

@Serializable
internal enum class BotSettingsPage {
    OVERVIEW,
    PROFILE,
    HISTORY,
    GROUPS,
    ROUTINES,
    SKILLS,
    MODEL,
    SPEECH,
    MEMORY_PROVIDER,
    MEMORY,
    PROJECTS,
    ANALYTICS,
    PROVIDER_MENU,
}

@Serializable
internal data class BotSettingsKey(
    val scopeKey: String,
    val page: BotSettingsPage = BotSettingsPage.OVERVIEW,
) : NavKey

/** Fork (homie): guided character setup of one profile, active or not. */
@Serializable internal data class CharacterKey(
    val scopeKey: String,
    val profileName: String,
) : NavKey

@Serializable internal data class GroupListKey(
    val scopeKey: String,
) : NavKey

@Serializable data class HostedRoomsKey(
    val roomId: String? = null,
    /** Fork (homie): show [roomId] as a plain group chat instead of the room view. */
    val asChat: Boolean = false,
) : NavKey

// Fork (homie): standalone destinations kept after upstream folded them
// into the System / Models / Channels / Analytics hubs (upstream v5.3.x).
@Serializable data object LibraryScreen : NavKey

@Serializable data object KanbanScreen : NavKey

@Serializable data class KanbanTaskDetailKey(
    val boardSlug: String,
    val taskId: String,
) : NavKey

/** Fork (homie): T3 Tickets list and ticket detail (issues #187 and #189). */
@Serializable data object TicketsScreen : NavKey

/** Fork (homie): create a ticket from a rough note, review the AI draft, then post it (#202). */
@Serializable
data class TicketsCreateKey(
    val project: String,
    val repo: String,
) : NavKey

@Serializable data class TicketsDetailKey(
    val project: String,
    val number: Int,
    /** Open the start confirmation right away (the list's „An Agenten geben“). */
    val startRequested: Boolean = false,
) : NavKey

// ── Settings drill-down sub-pages ──────────────────────────────────────

@Serializable data object SettingsConnection : NavKey

@Serializable data object SettingsAppearance : NavKey

@Serializable data object SettingsChat : NavKey

@Serializable data object SettingsBehavior : NavKey

@Serializable data object SettingsNotifications : NavKey

@Serializable data object SettingsSecurity : NavKey

@Serializable data object SettingsAbout : NavKey

@Serializable data object ConnectionsScreen : NavKey

@Serializable data object ClientCertificatesScreen : NavKey
