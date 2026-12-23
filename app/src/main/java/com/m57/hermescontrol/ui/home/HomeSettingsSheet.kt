package com.m57.hermescontrol.ui.home

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Message
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import com.m57.hermescontrol.BillingScreen
import com.m57.hermescontrol.ChannelsScreen
import com.m57.hermescontrol.ClientCertificatesScreen
import com.m57.hermescontrol.ConfigScreen
import com.m57.hermescontrol.ConnectionsScreen
import com.m57.hermescontrol.MemoryScreen
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.PairingScreen
import com.m57.hermescontrol.R
import com.m57.hermescontrol.SettingsAbout
import com.m57.hermescontrol.SettingsAppearance
import com.m57.hermescontrol.SettingsLanguage
import com.m57.hermescontrol.SettingsScreen
import com.m57.hermescontrol.SettingsSecurity
import com.m57.hermescontrol.SettingsVault
import com.m57.hermescontrol.applock.ModalBottomSheet
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.profilelock.ProfileLock
import com.m57.hermescontrol.theme.ThemePreference
import com.m57.hermescontrol.ui.common.GroupedCard
import com.m57.hermescontrol.ui.common.GroupedCardDefaults
import com.m57.hermescontrol.ui.common.GroupedCardLabel
import com.m57.hermescontrol.ui.common.GroupedCircleButton
import com.m57.hermescontrol.ui.common.GroupedRow
import com.m57.hermescontrol.ui.common.GroupedSwitchRow
import com.m57.hermescontrol.ui.common.languageLabel
import com.m57.hermescontrol.ui.settings.SettingsViewModel
import java.time.ZoneId

/**
 * Fork (homie): GrokBot-style app settings sheet behind the home profile avatar. Everyday
 * options sit in calm grouped cards; admin pages stay reachable under „Erweitert".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeSettingsSheet(
    title: String,
    avatar: @Composable () -> Unit,
    onDismiss: () -> Unit,
    viewModel: SettingsViewModel = viewModel { SettingsViewModel() },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val baseUrl by AuthManager.baseUrlFlow.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val open: (NavKey) -> Unit = { key ->
        onDismiss()
        NavigationController.navigateTo(key)
    }

    /** Row only when the profile lock permits its destination. */
    fun allowed(key: NavKey) = ProfileLock.allows(key)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = null,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .testTag("home_settings_sheet")
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(GroupedCardDefaults.GroupSpacing),
        ) {
            Box(Modifier.fillMaxWidth()) {
                GroupedCircleButton(
                    icon = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.grouped_close),
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.CenterStart),
                )
                Text(
                    text = stringResource(R.string.screen_settings),
                    modifier = Modifier.align(Alignment.Center).semantics { heading() },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }

            // Konto
            val host = remember(baseUrl) { runCatching { Uri.parse(baseUrl).host }.getOrNull() ?: baseUrl }
            GroupedCard(
                insetDividers = false,
                rows =
                    listOfNotNull(
                        {
                            Row(
                                Modifier.fillMaxWidth().padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                avatar()
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (host.isNotBlank()) {
                                        Text(
                                            host,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        },
                        (@Composable {
                            GroupedRow(
                                title = stringResource(R.string.grouped_account_plan),
                                icon = Icons.Outlined.WorkspacePremium,
                                onClick = { open(BillingScreen) },
                            )
                        }).takeIf { allowed(BillingScreen) },
                        (@Composable {
                            GroupedRow(
                                title = stringResource(R.string.home_profile_connections),
                                icon = Icons.Outlined.Tune,
                                onClick = { open(ConnectionsScreen) },
                            )
                        }).takeIf { allowed(ConnectionsScreen) },
                    ),
            )

            // Allgemein
            Column {
                GroupedCardLabel(stringResource(R.string.grouped_general))
                val themeValue =
                    when (state.themePreference) {
                        ThemePreference.SYSTEM -> stringResource(R.string.settings_summary_theme_system)
                        ThemePreference.LIGHT -> stringResource(R.string.settings_summary_theme_light)
                        ThemePreference.DARK -> stringResource(R.string.settings_summary_theme_dark)
                    }
                val language = languageLabel(state.appLanguage)
                GroupedCard(
                    rows =
                        listOfNotNull(
                            {
                                GroupedSwitchRow(
                                    title = stringResource(R.string.grouped_notifications),
                                    icon = Icons.Outlined.Notifications,
                                    checked = state.notifySessionCompletions,
                                    onCheckedChange = viewModel::onNotifySessionCompletionsChange,
                                )
                            },
                            (@Composable {
                                GroupedRow(
                                    title = stringResource(R.string.grouped_appearance),
                                    icon = Icons.Outlined.Palette,
                                    value = themeValue,
                                    onClick = { open(SettingsAppearance) },
                                )
                            }).takeIf { allowed(SettingsAppearance) },
                            (@Composable {
                                GroupedRow(
                                    title = stringResource(R.string.grouped_language),
                                    icon = Icons.Outlined.Language,
                                    value = language,
                                    onClick = { open(SettingsLanguage) },
                                )
                            }).takeIf { allowed(SettingsLanguage) },
                            {
                                GroupedSwitchRow(
                                    title = stringResource(R.string.grouped_haptics),
                                    icon = Icons.Outlined.Vibration,
                                    checked = state.hapticFeedbackEnabled,
                                    onCheckedChange = viewModel::onHapticFeedbackEnabledChange,
                                )
                            },
                            (@Composable {
                                GroupedRow(
                                    title = stringResource(R.string.grouped_privacy),
                                    icon = Icons.Outlined.Shield,
                                    onClick = { open(SettingsSecurity) },
                                )
                            }).takeIf { allowed(SettingsSecurity) },
                        ),
                )
            }

            // Apps
            val appRows =
                listOfNotNull(
                    (@Composable {
                        GroupedRow(
                            title = stringResource(R.string.grouped_apps_connect),
                            icon = Icons.Outlined.Extension,
                            onClick = { open(ConnectionsScreen) },
                        )
                    }).takeIf { allowed(ConnectionsScreen) },
                    (@Composable {
                        GroupedRow(
                            title = stringResource(R.string.grouped_text_messages),
                            subtitle = stringResource(R.string.grouped_text_messages_desc),
                            icon = Icons.AutoMirrored.Outlined.Message,
                            onClick = { open(ChannelsScreen) },
                        )
                    }).takeIf { allowed(ChannelsScreen) },
                )
            if (appRows.isNotEmpty()) {
                Column {
                    GroupedCardLabel(stringResource(R.string.grouped_apps))
                    GroupedCard(rows = appRows)
                }
            }

            // Bot
            val zone = remember { ZoneId.systemDefault().id }
            val botRows =
                listOfNotNull(
                    (@Composable {
                        GroupedRow(
                            title = stringResource(R.string.grouped_permissions),
                            icon = Icons.Outlined.AdminPanelSettings,
                            onClick = { open(ConfigScreen) },
                        )
                    }).takeIf { allowed(ConfigScreen) },
                    {
                        GroupedRow(
                            title = stringResource(R.string.grouped_timezone),
                            icon = Icons.Outlined.Schedule,
                            value = zone,
                            onClick = null,
                        )
                    },
                    (@Composable {
                        GroupedRow(
                            title = stringResource(R.string.grouped_devices),
                            icon = Icons.Outlined.Devices,
                            onClick = { open(PairingScreen) },
                        )
                    }).takeIf { allowed(PairingScreen) },
                    (@Composable {
                        GroupedRow(
                            title = stringResource(R.string.grouped_memory),
                            icon = Icons.Outlined.Psychology,
                            onClick = { open(MemoryScreen) },
                        )
                    }).takeIf { allowed(MemoryScreen) },
                    (@Composable {
                        GroupedRow(
                            title = stringResource(R.string.grouped_vault),
                            icon = Icons.Outlined.Lock,
                            onClick = { open(SettingsVault) },
                        )
                    }).takeIf { allowed(SettingsVault) },
                    (@Composable {
                        GroupedRow(
                            title = stringResource(R.string.grouped_certificates),
                            icon = Icons.Outlined.Key,
                            onClick = { open(ClientCertificatesScreen) },
                        )
                    }).takeIf { allowed(ClientCertificatesScreen) },
                )
            Column {
                GroupedCardLabel(stringResource(R.string.grouped_bot))
                GroupedCard(rows = botRows)
            }

            // Erweitert: everything admin-ish lives on the full settings hub.
            val advancedRows =
                listOfNotNull(
                    (@Composable {
                        GroupedRow(
                            title = stringResource(R.string.grouped_all_settings),
                            icon = Icons.Outlined.Tune,
                            onClick = { open(SettingsScreen) },
                        )
                    }).takeIf { allowed(SettingsScreen) },
                    (@Composable {
                        GroupedRow(
                            title = stringResource(R.string.settings_sec_about),
                            icon = Icons.Outlined.Info,
                            onClick = { open(SettingsAbout) },
                        )
                    }).takeIf { allowed(SettingsAbout) },
                )
            if (advancedRows.isNotEmpty()) {
                Column {
                    GroupedCardLabel(stringResource(R.string.grouped_advanced))
                    GroupedCard(rows = advancedRows)
                }
            }
        }
    }
}
