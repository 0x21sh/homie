package com.m57.hermescontrol.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.m57.hermescontrol.BuildConfig
import com.m57.hermescontrol.ClientCertificatesScreen
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.R
import com.m57.hermescontrol.SettingsAbout
import com.m57.hermescontrol.SettingsAppearance
import com.m57.hermescontrol.SettingsBehavior
import com.m57.hermescontrol.SettingsChat
import com.m57.hermescontrol.SettingsConnection
import com.m57.hermescontrol.SettingsNotifications
import com.m57.hermescontrol.SettingsSecurity
import com.m57.hermescontrol.applock.LocalAppLockController
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.theme.AppDesign
import com.m57.hermescontrol.theme.LocalAppDesign
import com.m57.hermescontrol.theme.ThemePreference
import com.m57.hermescontrol.ui.chat.label
import com.m57.hermescontrol.ui.common.GroupedCard
import com.m57.hermescontrol.ui.common.GroupedCardDefaults
import com.m57.hermescontrol.ui.common.GroupedCardLabel
import com.m57.hermescontrol.ui.common.GroupedRow
import com.m57.hermescontrol.ui.common.HermesScaffold
import com.m57.hermescontrol.ui.common.NavIcon
import com.m57.hermescontrol.ui.common.languageLabel
import com.m57.hermescontrol.ui.orbit.OrbitGroup
import com.m57.hermescontrol.ui.orbit.OrbitRow
import com.m57.hermescontrol.ui.orbit.OrbitSectionHead
import com.m57.hermescontrol.ui.settings.components.SettingsPageColumn
import com.m57.hermescontrol.ui.settings.components.SettingsSegmentedCard
import com.m57.hermescontrol.ui.settings.components.label
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    onNavigateToLogin: () -> Unit = {},
    onLogout: () -> Unit = {},
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    viewModel: SettingsViewModel = viewModel { SettingsViewModel() },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val liveChatFontScale by AuthManager.chatFontScaleFlow.collectAsStateWithLifecycle()
    val appLockEnabled =
        LocalAppLockController.current
            ?.session
            ?.policy
            ?.enabled == true
    val effectiveState = state.copy(chatFontScale = liveChatFontScale)
    val sections = settingsSections(state = effectiveState, appLockEnabled = appLockEnabled)
    HermesScaffold(
        title = { Text(stringResource(R.string.screen_settings)) },
        // Redesign phase 1: settings is a destination, not a root, so it gets the up arrow.
        navigationIcon = NavIcon.Back { onBack?.invoke() ?: NavigationController.goBack() },
    ) {
        SettingsPageColumn(modifier = modifier) {
            SettingsHubContent(sections = sections)
        }
    }
}

@Composable
internal fun SettingsHubContent(
    sections: List<SettingsSection>,
    modifier: Modifier = Modifier,
) {
    if (LocalAppDesign.current == AppDesign.ORBIT) {
        // Orbit: 14sp muted section headings plus 61dp rows in a 22dp surfaceContainer card.
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            sections.forEach { section ->
                Column(modifier = Modifier.fillMaxWidth()) {
                    OrbitSectionHead(title = section.title)
                    OrbitGroup(
                        modifier =
                            if (section.collapsed) {
                                Modifier.testTag("settings_more_collapsible")
                            } else {
                                Modifier
                            },
                    ) {
                        section.items.forEachIndexed { index, row ->
                            OrbitRow(
                                title = row.label,
                                subtitle = row.summary,
                                icon = row.icon,
                                onClick = row.onClick,
                                divider = index < section.items.lastIndex,
                            )
                        }
                    }
                }
            }
        }
        return
    }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(GroupedCardDefaults.GroupSpacing),
    ) {
        sections.forEach { section ->
            if (section.collapsed) {
                // Fork (homie): simple view folds technical rows into one collapsed section.
                com.m57.hermescontrol.ui.viewmode.AdvancedCollapsible(
                    title = section.title,
                    testTag = "settings_more_collapsible",
                ) {
                    SettingsCategoryCard(items = section.items)
                }
            } else {
                Column(modifier = Modifier.fillMaxWidth()) {
                    GroupedCardLabel(section.title)
                    SettingsCategoryCard(items = section.items)
                }
            }
        }
    }
}

internal data class SettingsSection(
    val title: String,
    val items: List<SettingsRow>,
    val collapsed: Boolean = false,
)

internal data class SettingsRow(
    val icon: ImageVector,
    val label: String,
    val summary: String? = null,
    val onClick: () -> Unit,
    val technical: Boolean = false,
)

/**
 * Fork (homie): navigation rows in the same grouped card as the bot profile
 * (outlined icon, inset dividers, chevron), so every menu page shares one look.
 */
@Composable
internal fun SettingsCategoryCard(
    items: List<SettingsRow>,
    modifier: Modifier = Modifier,
) {
    GroupedCard(
        modifier = modifier,
        rows =
            items.map { row ->
                {
                    GroupedRow(
                        title = row.label,
                        icon = row.icon,
                        subtitle = row.summary,
                        onClick = row.onClick,
                        marked = row.technical,
                    )
                }
            },
    )
}

@Composable
internal fun InfoRow(
    label: String,
    value: String,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
        )
    }
}

/**
 * Single free-form settings card. Fork (homie): delegates to [SettingsSegmentedCard] so free-form
 * cards share the exact shape and surface of the segmented list rows instead of a fixed 16dp radius.
 */
@Composable
internal fun SectionCard(content: @Composable () -> Unit) {
    SettingsSegmentedCard(index = 0, count = 1) {
        content()
    }
}

@Composable
private fun connectionSummary(state: SettingsUiState): String {
    if (state.profiles.isEmpty()) {
        return stringResource(R.string.settings_summary_not_configured)
    }
    val activeName =
        state.profiles.firstOrNull { it.id == state.selectedProfileId }?.name
            ?: state.profiles.firstOrNull()?.name
    return if (!activeName.isNullOrBlank()) {
        stringResource(R.string.settings_summary_profile_active, activeName, state.profiles.size)
    } else {
        stringResource(R.string.settings_summary_profiles, state.profiles.size)
    }
}

@Composable
private fun securitySummary(appLockEnabled: Boolean): String =
    stringResource(
        if (appLockEnabled) {
            R.string.settings_summary_security_app_lock_on
        } else {
            R.string.settings_summary_security_default
        },
    )

@Composable
private fun appearanceSummary(state: SettingsUiState): String =
    when (state.themePreference) {
        ThemePreference.SYSTEM -> stringResource(R.string.settings_summary_theme_system)
        ThemePreference.LIGHT -> stringResource(R.string.settings_summary_theme_light)
        ThemePreference.DARK -> stringResource(R.string.settings_summary_theme_dark)
    }

@Composable
private fun chatSummary(state: SettingsUiState): String {
    val scalePercent = (state.chatFontScale * 100f).roundToInt()
    val busyMode = state.busySendMode.label()
    return stringResource(R.string.settings_summary_chat_detail, scalePercent, busyMode)
}

@Composable
private fun notificationsSummary(state: SettingsUiState): String {
    val total = if (state.notifyCronCompletions) 4 else 3
    val enabled =
        listOf(
            state.notifySessionCompletions,
            state.notifyCronCompletions,
            state.notifyCronCompletions && state.notifyCronAcrossConnections,
            state.notifyKanbanAlerts,
        ).count { it }
    return if (enabled == 0) {
        stringResource(R.string.settings_summary_notifications_off)
    } else {
        stringResource(R.string.settings_summary_notifications_count, enabled, total)
    }
}

@Composable
private fun behaviorSummary(state: SettingsUiState): String {
    val lang = languageLabel(state.appLanguage)
    val activeCount =
        listOf(
            state.autoReconnect,
            state.keepConnectedInBackground,
            state.restoreLastSession,
        ).count { it }
    return if (activeCount == 0) {
        lang
    } else {
        stringResource(R.string.settings_summary_behavior_active, lang, activeCount)
    }
}

@Composable
internal fun settingsSections(
    state: SettingsUiState,
    appLockEnabled: Boolean = false,
): List<SettingsSection> {
    // Fork (homie): server plumbing sits together in the last group.
    val advancedItems =
        listOf(
            SettingsRow(
                icon = Icons.Outlined.Dns,
                label = stringResource(R.string.settings_sec_connection),
                summary = connectionSummary(state),
                onClick = { NavigationController.navigateTo(SettingsConnection) },
                technical = true,
            ),
            SettingsRow(
                icon = Icons.Outlined.VerifiedUser,
                label = stringResource(R.string.tls_mtls_title),
                summary = stringResource(R.string.settings_security_certs_summary),
                onClick = { NavigationController.navigateTo(ClientCertificatesScreen) },
                technical = true,
            ),
        )
    val workspaceItems =
        listOf(
            SettingsRow(
                icon = Icons.Outlined.Shield,
                label = stringResource(R.string.settings_sec_security),
                summary = securitySummary(appLockEnabled),
                onClick = { NavigationController.navigateTo(SettingsSecurity) },
            ),
        )
    val experienceItems =
        listOf(
            SettingsRow(
                icon = Icons.Outlined.Palette,
                label = stringResource(R.string.settings_sec_appearance),
                summary = appearanceSummary(state),
                onClick = { NavigationController.navigateTo(SettingsAppearance) },
            ),
            SettingsRow(
                icon = Icons.Outlined.ChatBubbleOutline,
                label = stringResource(R.string.settings_sec_chat),
                summary = chatSummary(state),
                onClick = { NavigationController.navigateTo(SettingsChat) },
            ),
            SettingsRow(
                icon = Icons.Outlined.Notifications,
                label = stringResource(R.string.settings_sec_notifications),
                summary = notificationsSummary(state),
                onClick = { NavigationController.navigateTo(SettingsNotifications) },
            ),
            SettingsRow(
                icon = Icons.Outlined.Tune,
                label = stringResource(R.string.settings_sec_general),
                summary = behaviorSummary(state),
                onClick = { NavigationController.navigateTo(SettingsBehavior) },
            ),
        )
    val appItems =
        listOfNotNull(
            SettingsRow(
                icon = Icons.Outlined.Info,
                label = stringResource(R.string.settings_sec_about),
                summary = "v${BuildConfig.VERSION_NAME}",
                onClick = { NavigationController.navigateTo(SettingsAbout) },
            ),
        )
    return listOf(
        SettingsSection(
            title = stringResource(R.string.settings_menu_customize),
            items = experienceItems,
        ),
        SettingsSection(
            title = stringResource(R.string.settings_menu_security),
            items = workspaceItems,
        ),
        SettingsSection(
            title = stringResource(R.string.settings_menu_about),
            items = appItems,
        ),
        SettingsSection(
            title = stringResource(R.string.settings_menu_advanced),
            items = advancedItems,
            collapsed = true,
        ),
    )
}
