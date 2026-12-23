package com.m57.hermescontrol

import androidx.navigation3.runtime.NavEntry
import com.m57.hermescontrol.theme.HomeBotTheme

/*
 * Fork (homie): redesign phase 2. Screens reached from the bot shell (settings tree, group
 * chats, cron inbox) render in the Home palette instead of the theme preset, so leaving Home
 * no longer switches colours. Upstream screens stay untouched; the palette is applied around
 * their navigation entries.
 */

/** True for destinations that belong to the bot shell and therefore use [HomeBotTheme]. */
internal fun usesShellPalette(key: Any): Boolean =
    when (key) {
        SettingsScreen,
        SettingsConnection,
        SettingsAppearance,
        SettingsLanguage,
        SettingsChat,
        SettingsBehavior,
        SettingsNotifications,
        SettingsSecurity,
        SettingsVault,
        SettingsAbout,
        ConnectionsScreen,
        ClientCertificatesScreen,
        PetScreen,
        PetGalleryScreen,
        PetCreateScreen,
        CronInboxScreen,
        -> true

        is GroupListKey, is HostedRoomsKey, is GroupChatKey -> true

        else -> false
    }

/** Wraps [provider] so shell destinations render inside [HomeBotTheme]. */
internal fun <T : Any> withShellPalette(provider: (T) -> NavEntry<T>): (T) -> NavEntry<T> =
    { key ->
        val entry = provider(key)
        if (usesShellPalette(key)) {
            NavEntry<T>(entry) { _: T -> HomeBotTheme { entry.Content() } }
        } else {
            entry
        }
    }
