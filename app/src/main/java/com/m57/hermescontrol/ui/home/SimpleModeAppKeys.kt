package com.m57.hermescontrol.ui.home

import androidx.navigation3.runtime.NavKey
import com.m57.hermescontrol.AchievementsScreen
import com.m57.hermescontrol.BillingScreen
import com.m57.hermescontrol.CapabilitiesScreen
import com.m57.hermescontrol.ChannelsScreen
import com.m57.hermescontrol.ChatScreen
import com.m57.hermescontrol.ConfigScreen
import com.m57.hermescontrol.FilesScreen
import com.m57.hermescontrol.GroupListKey
import com.m57.hermescontrol.HistoryScreen
import com.m57.hermescontrol.InboxScreen
import com.m57.hermescontrol.KanbanScreen
import com.m57.hermescontrol.KeysScreen
import com.m57.hermescontrol.LocalModelsScreen
import com.m57.hermescontrol.LogsScreen
import com.m57.hermescontrol.ModelScreen
import com.m57.hermescontrol.PairingScreen
import com.m57.hermescontrol.ProjectsScreen
import com.m57.hermescontrol.ProvidersScreen
import com.m57.hermescontrol.SettingsScreen
import com.m57.hermescontrol.SystemScreen
import com.m57.hermescontrol.data.local.SimpleModeApp
import com.m57.hermescontrol.data.local.SimpleModeConfig

/** Fork (homie): maps an "Apps entdecken" destination to its Simple Mode id; null = not filterable. */
internal fun simpleModeAppOf(key: NavKey): SimpleModeApp? =
    when (key) {
        is GroupListKey -> SimpleModeApp.GROUP_CHATS
        InboxScreen -> SimpleModeApp.INBOX
        ModelScreen -> SimpleModeApp.MODELS
        LocalModelsScreen -> SimpleModeApp.LOCAL_MODELS
        ProvidersScreen -> SimpleModeApp.PROVIDERS
        SettingsScreen -> SimpleModeApp.SETTINGS
        KanbanScreen -> SimpleModeApp.KANBAN
        CapabilitiesScreen -> SimpleModeApp.CAPABILITIES
        ConfigScreen -> SimpleModeApp.CONFIG
        PairingScreen -> SimpleModeApp.PAIRING
        KeysScreen -> SimpleModeApp.KEYS
        ChannelsScreen -> SimpleModeApp.CHANNELS
        SystemScreen -> SimpleModeApp.SYSTEM
        LogsScreen -> SimpleModeApp.LOGS
        BillingScreen -> SimpleModeApp.BILLING
        FilesScreen -> SimpleModeApp.FILES
        AchievementsScreen -> SimpleModeApp.ACHIEVEMENTS
        ChatScreen -> SimpleModeApp.CHAT
        HistoryScreen -> SimpleModeApp.HISTORY
        ProjectsScreen -> SimpleModeApp.PROJECTS
        else -> null
    }

/** Destinations without a Simple Mode id stay visible, so nothing becomes unreachable by accident. */
internal fun SimpleModeConfig.isKeyVisible(key: NavKey): Boolean = simpleModeAppOf(key)?.let(::isAppVisible) ?: true
