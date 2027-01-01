package com.m57.hermescontrol.ui.settings

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.m57.hermescontrol.AddGatewayScreen
import com.m57.hermescontrol.BuildConfig
import com.m57.hermescontrol.ClientCertificatesScreen
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.R
import com.m57.hermescontrol.applock.AppLockSettingsSection
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.ws.HermesWsClient
import com.m57.hermescontrol.notification.push.ConnectorPushManager
import com.m57.hermescontrol.notification.push.ConnectorPushUiStatus
import com.m57.hermescontrol.notification.push.HomiePushPairing
import com.m57.hermescontrol.notification.push.relayFieldValue
import com.m57.hermescontrol.ui.common.HermesScaffold
import com.m57.hermescontrol.ui.common.NavIcon
import com.m57.hermescontrol.ui.settings.components.AboutSection
import com.m57.hermescontrol.ui.settings.components.AppearanceSection
import com.m57.hermescontrol.ui.settings.components.BehaviorSection
import com.m57.hermescontrol.ui.settings.components.ChatSection
import com.m57.hermescontrol.ui.settings.components.ConnectionSection
import com.m57.hermescontrol.ui.settings.components.ConnectorPushSection
import com.m57.hermescontrol.ui.settings.components.LanguageSection
import com.m57.hermescontrol.ui.settings.components.LauncherIconSection
import com.m57.hermescontrol.ui.settings.components.LiveConnectionStatusBlock
import com.m57.hermescontrol.ui.settings.components.NotificationsSection
import com.m57.hermescontrol.ui.settings.components.ServerTrustSection
import com.m57.hermescontrol.ui.settings.components.SettingsGroupHeader
import com.m57.hermescontrol.ui.settings.components.SettingsPageColumn
import com.m57.hermescontrol.ui.settings.components.TestConnectionButton
import com.m57.hermescontrol.ui.settings.components.TestResultCard
import com.m57.hermescontrol.ui.settings.components.isLiveConnectionActive
import kotlinx.coroutines.launch
import com.m57.hermescontrol.ui.common.ExpressiveButton as Button

@Composable
internal fun SettingsConnectionPage(
    onBack: () -> Unit,
    onLogout: () -> Unit,
    showLogout: Boolean = true,
    viewModel: SettingsViewModel = viewModel { SettingsViewModel() },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val providerAuthHealth by viewModel.providerAuthHealth.collectAsStateWithLifecycle()
    androidx.compose.runtime.LaunchedEffect(Unit) {
        viewModel.loadProviderAuthHealth()
    }
    HermesScaffold(
        title = { Text(stringResource(R.string.settings_sec_connection)) },
        navigationIcon = NavIcon.Back(onBack),
    ) {
        SettingsPageColumn {
            Column(modifier = Modifier.fillMaxWidth()) {
                SettingsGroupHeader(title = stringResource(R.string.settings_connection_group_profiles))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ConnectionSection(
                        state = state,
                        viewModel = viewModel,
                        onAddGateway = { NavigationController.navigateTo(AddGatewayScreen) },
                    )
                    TestResultCard(testResult = state.testResult)
                    TestConnectionButton(
                        isTesting = state.isTesting,
                        onTest = viewModel::testConnection,
                    )
                }
            }

            CertificatesAndTrustGroup()

            if (providerAuthHealth.isNotEmpty()) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SettingsGroupHeader(title = stringResource(R.string.provider_auth_title))
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        SectionCard {
                            providerAuthHealth.forEach { entry ->
                                androidx.compose.foundation.layout.Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entry.providerLabel,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        val statusLabel =
                                            when (entry.status) {
                                                "healthy" -> stringResource(R.string.provider_auth_status_healthy)
                                                "stale" -> stringResource(R.string.provider_auth_status_stale)
                                                else -> stringResource(R.string.provider_auth_status_absent)
                                            }
                                        val detailText =
                                            listOfNotNull(statusLabel, entry.reason, entry.detail).joinToString(" · ")
                                        Text(
                                            text = detailText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color =
                                                if (entry.isHealthy) {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                } else {
                                                    MaterialTheme.colorScheme.error
                                                },
                                        )
                                    }
                                    com.m57.hermescontrol.ui.common.ExpressiveTextButton(
                                        onClick = { viewModel.refreshProviderAuth(entry.provider) },
                                        enabled = state.refreshingProvider == null,
                                    ) {
                                        Text(stringResource(R.string.provider_auth_refresh))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            if (showLogout) {
                Button(
                    onClick = {
                        viewModel.logout()
                        onLogout()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    // Non-classic danger button: soft error container at 16dp, not a solid alarm block.
                    // Classic keeps main's solid error fill.
                    shape =
                        if (com.m57.hermescontrol.theme.LocalAppDesign.current ==
                            com.m57.hermescontrol.theme.AppDesign.CLASSIC
                        ) {
                            null
                        } else {
                            RoundedCornerShape(16.dp)
                        },
                    colors =
                        if (com.m57.hermescontrol.theme.LocalAppDesign.current ==
                            com.m57.hermescontrol.theme.AppDesign.CLASSIC
                        ) {
                            ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                        } else {
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        },
                ) {
                    Text(stringResource(R.string.settings_logout))
                }
            }
        }
    }
}

@Composable
internal fun SettingsSecurityPage(onBack: () -> Unit) {
    HermesScaffold(
        title = { Text(stringResource(R.string.settings_sec_security)) },
        navigationIcon = NavIcon.Back(onBack),
    ) {
        SettingsPageColumn {
            Column(modifier = Modifier.fillMaxWidth()) {
                SettingsGroupHeader(title = stringResource(R.string.settings_security_group_access))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AppLockSettingsSection()
                }
            }

            CertificatesAndTrustGroup()
        }
    }
}

@Composable
private fun CertificatesAndTrustGroup() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SettingsGroupHeader(title = stringResource(R.string.settings_security_group_network))
        SettingsCategoryCard(
            items =
                listOf(
                    SettingsRow(
                        icon = Icons.Filled.VerifiedUser,
                        label = stringResource(R.string.tls_mtls_title),
                        summary = stringResource(R.string.settings_security_certs_summary),
                        onClick = { NavigationController.navigateTo(ClientCertificatesScreen) },
                    ),
                ),
        )
        ServerTrustSection()
    }
}

@Composable
internal fun SettingsAppearancePage(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = viewModel { SettingsViewModel() },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val chatBubbleStyle by AuthManager.chatBubbleStyleFlow.collectAsStateWithLifecycle()

    HermesScaffold(
        title = { Text(stringResource(R.string.settings_sec_appearance)) },
        navigationIcon = NavIcon.Back(onBack),
    ) {
        SettingsPageColumn {
            // Fork (homie): global „Ansicht“ (einfach/erweitert) heads the look & feel page.
            com.m57.hermescontrol.ui.settings.components
                .ViewModeSection()
            AppearanceSection(
                themePreference = state.themePreference,
                onThemeChange = viewModel::onThemeChange,
                bubbleStyle = chatBubbleStyle,
                onBubbleStyleChange = AuthManager::setChatBubbleStyle,
                fontFamily = state.appFontFamily,
                onFontFamilyChange = viewModel::onAppFontChange,
            )
            LauncherIconSection()
        }
    }
}

@Composable
internal fun SettingsChatPage(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = viewModel { SettingsViewModel() },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // The pinch gesture writes through AuthManager, not this ViewModel. Read the
    // live value so the slider always shows the size actually in effect, even
    // when this page's ViewModel was created before the pinch.
    val chatFontScale by AuthManager.chatFontScaleFlow.collectAsStateWithLifecycle()

    HermesScaffold(
        title = { Text(stringResource(R.string.settings_sec_chat)) },
        navigationIcon = NavIcon.Back(onBack),
    ) {
        SettingsPageColumn {
            ChatSection(
                busySendMode = state.busySendMode,
                onBusySendModeChange = viewModel::onBusySendModeChange,
                voiceInputMode = state.voiceInputMode,
                onVoiceInputModeChange = viewModel::onVoiceInputModeChange,
                ttsMode = state.ttsMode,
                onTtsModeChange = viewModel::onTtsModeChange,
                autoSpeakReplies = state.autoSpeakReplies,
                onAutoSpeakRepliesChange = viewModel::onAutoSpeakRepliesChange,
                typingEffectEnabled = state.typingEffectEnabled,
                onTypingEffectEnabledChange = viewModel::onTypingEffectEnabledChange,
                promptSuggestionsEnabled = state.promptSuggestionsEnabled,
                onPromptSuggestionsEnabledChange = viewModel::onPromptSuggestionsEnabledChange,
                typingEffectDelayMs = state.typingEffectDelayMs,
                onTypingEffectDelayMsChange = viewModel::onTypingEffectDelayMsChange,
                chatFontScale = chatFontScale,
                onChatFontScaleChange = viewModel::onChatFontScaleChange,
                chatPinchZoomEnabled = state.chatPinchZoomEnabled,
                onChatPinchZoomEnabledChange = viewModel::onChatPinchZoomEnabledChange,
                messageStatsEnabled = state.messageStatsEnabled,
                onMessageStatsEnabledChange = viewModel::onMessageStatsEnabledChange,
                showUserMessageTokens = state.showUserMessageTokens,
                onUserMessageTokensChange = viewModel::onUserMessageTokensChange,
                showAssistantMessageTokens = state.showAssistantMessageTokens,
                onAssistantMessageTokensChange = viewModel::onAssistantMessageTokensChange,
                showTokensPerSecond = state.showTokensPerSecond,
                onTokensPerSecondChange = viewModel::onTokensPerSecondChange,
                showModelProvider = state.showModelProvider,
                onShowModelProviderChange = viewModel::onShowModelProviderChange,
                groupReasoningSteps = state.groupReasoningSteps,
                onGroupReasoningStepsChange = viewModel::onGroupReasoningStepsChange,
                groupConsecutiveTools = state.groupConsecutiveTools,
                onGroupConsecutiveToolsChange = viewModel::onGroupConsecutiveToolsChange,
                groupToolOutputs = state.groupToolOutputs,
                onGroupToolOutputsChange = viewModel::onGroupToolOutputsChange,
                compactChatActivity = state.compactChatActivity,
                onCompactChatActivityChange = viewModel::onCompactChatActivityChange,
                autoSendDictation = state.autoSendDictation,
                onAutoSendDictationChange = viewModel::onAutoSendDictationChange,
            )
        }
    }
}

@Composable
internal fun SettingsNotificationsPage(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = viewModel { SettingsViewModel() },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val statusTick by ConnectorPushManager.statusChanges.collectAsStateWithLifecycle()
    val connectionStatus by HermesWsClient.connectionStatus.collectAsStateWithLifecycle()
    val preview = LocalInspectionMode.current
    val liveConnected = if (preview) true else isLiveConnectionActive(connectionStatus)
    val dataScope = AuthManager.currentDataScope()
    val profileName = dataScope?.activeProfileId ?: AuthManager.DEFAULT_PROFILE_ID
    var connectorStatus by remember { mutableStateOf(ConnectorPushUiStatus()) }
    var relayUrlInput by remember { mutableStateOf("") }
    var pairAllSummary by remember { mutableStateOf<String?>(null) }

    fun refreshConnector() {
        val currentOwner = AuthManager.currentDataScope() ?: return
        scope.launch {
            connectorStatus = connectorStatus.copy(isBusy = true, errorMessage = null)
            val inspected = ConnectorPushManager.inspectStatus(context, currentOwner)
            connectorStatus = inspected
            relayUrlInput = relayFieldValue(relayUrlInput, inspected.relayUrl)
            pairAllSummary = HomiePushPairing.pairedSummary(context, currentOwner)
        }
    }

    LaunchedEffect(dataScope, statusTick) {
        val currentOwner = dataScope ?: return@LaunchedEffect
        val inspected = ConnectorPushManager.inspectStatus(context, currentOwner)
        connectorStatus = inspected
        relayUrlInput = relayFieldValue(relayUrlInput, inspected.relayUrl)
        pairAllSummary = HomiePushPairing.pairedSummary(context, currentOwner)
    }

    HermesScaffold(
        title = { Text(stringResource(R.string.settings_sec_notifications)) },
        navigationIcon = NavIcon.Back(onBack),
    ) {
        SettingsPageColumn {
            LiveConnectionStatusBlock(
                connected = liveConnected,
                onReconnect = viewModel::reconnectLiveConnection,
            )
            Column(modifier = Modifier.fillMaxWidth()) {
                SettingsGroupHeader(title = stringResource(R.string.settings_notifications_group_alerts))
                NotificationsSection(
                    notifySessionCompletions = state.notifySessionCompletions,
                    onNotifySessionCompletionsChange = viewModel::onNotifySessionCompletionsChange,
                    notifyCronCompletions = state.notifyCronCompletions,
                    onNotifyCronCompletionsChange = viewModel::onNotifyCronCompletionsChange,
                    notifyCronAcrossConnections = state.notifyCronAcrossConnections,
                    onNotifyCronAcrossConnectionsChange = viewModel::onNotifyCronAcrossConnectionsChange,
                    notifyKanbanAlerts = state.notifyKanbanAlerts,
                    onNotifyKanbanAlertsChange = viewModel::onNotifyKanbanAlertsChange,
                    keepConnectedInBackground = state.keepConnectedInBackground,
                )
            }

            SettingsGroupHeader(title = stringResource(R.string.settings_notifications_group_push_connector))
            ConnectorPushSection(
                profileName = profileName,
                status = connectorStatus,
                relayUrlInput = relayUrlInput,
                onRelayUrlInputChange = { relayUrlInput = it },
                onPair = {
                    val currentOwner = AuthManager.currentDataScope() ?: return@ConnectorPushSection
                    scope.launch {
                        connectorStatus = connectorStatus.copy(isBusy = true, errorMessage = null)
                        HomiePushPairing.relayInputError(context, relayUrlInput)?.let { relayError ->
                            connectorStatus = connectorStatus.copy(isBusy = false, errorMessage = relayError)
                            return@launch
                        }
                        val result = ConnectorPushManager.pair(context, currentOwner, relayUrlInput)
                        val refreshed = ConnectorPushManager.inspectStatus(context, currentOwner)
                        connectorStatus =
                            result.fold(
                                onSuccess = { refreshed },
                                onFailure = { err ->
                                    refreshed.copy(errorMessage = err.message ?: err.javaClass.simpleName)
                                },
                            )
                    }
                },
                onUnpair = {
                    val currentOwner = AuthManager.currentDataScope() ?: return@ConnectorPushSection
                    scope.launch {
                        connectorStatus = connectorStatus.copy(isBusy = true, errorMessage = null)
                        val result = ConnectorPushManager.unpair(context, currentOwner)
                        val refreshed = ConnectorPushManager.inspectStatus(context, currentOwner)
                        connectorStatus =
                            result.fold(
                                onSuccess = { refreshed },
                                onFailure = { err ->
                                    refreshed.copy(errorMessage = err.message ?: err.javaClass.simpleName)
                                },
                            )
                    }
                },
                onRefresh = ::refreshConnector,
                pairAllSummary = pairAllSummary,
                onPairAll = {
                    val currentOwner = AuthManager.currentDataScope() ?: return@ConnectorPushSection
                    scope.launch {
                        connectorStatus = connectorStatus.copy(isBusy = true, errorMessage = null)
                        HomiePushPairing.relayInputError(context, relayUrlInput)?.let { relayError ->
                            connectorStatus = connectorStatus.copy(isBusy = false, errorMessage = relayError)
                            return@launch
                        }
                        val result = HomiePushPairing.pairAll(context, currentOwner, relayUrlInput)
                        val refreshed = ConnectorPushManager.inspectStatus(context, currentOwner)
                        connectorStatus =
                            result.fold(
                                onSuccess = { refreshed },
                                onFailure = { err ->
                                    refreshed.copy(errorMessage = err.message ?: err.javaClass.simpleName)
                                },
                            )
                        result.onSuccess { pairAllSummary = HomiePushPairing.describe(context, it) }
                    }
                },
            )
        }
    }
}

@Composable
internal fun SettingsBehaviorPage(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = viewModel { SettingsViewModel() },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    HermesScaffold(
        title = { Text(stringResource(R.string.settings_sec_general)) },
        navigationIcon = NavIcon.Back(onBack),
    ) {
        SettingsPageColumn {
            Column(modifier = Modifier.fillMaxWidth()) {
                SettingsGroupHeader(title = stringResource(R.string.settings_behavior_group_language))
                LanguageSection(
                    appLanguage = state.appLanguage,
                    onAppLanguageChange = viewModel::onAppLanguageChange,
                )
            }
            Column(modifier = Modifier.fillMaxWidth()) {
                SettingsGroupHeader(title = stringResource(R.string.settings_behavior_group_session))
                BehaviorSection(
                    autoReconnect = state.autoReconnect,
                    onAutoReconnectChange = viewModel::onAutoReconnectChange,
                    keepConnectedInBackground = state.keepConnectedInBackground,
                    onKeepConnectedInBackgroundChange = viewModel::onKeepConnectedInBackgroundChange,
                    restoreLastSession = state.restoreLastSession,
                    onRestoreLastSessionChange = viewModel::onRestoreLastSessionChange,
                    hapticFeedbackEnabled = state.hapticFeedbackEnabled,
                    onHapticFeedbackEnabledChange = viewModel::onHapticFeedbackEnabledChange,
                    autoRotateScreenEnabled = state.autoRotateScreenEnabled,
                    onAutoRotateScreenEnabledChange = viewModel::onAutoRotateScreenEnabledChange,
                )
            }
        }
    }
}

@Composable
internal fun SettingsAboutPage(onBack: () -> Unit) {
    HermesScaffold(
        title = { Text(stringResource(R.string.settings_sec_about)) },
        navigationIcon = NavIcon.Back(onBack),
    ) {
        SettingsPageColumn {
            if (BuildConfig.PLAY_DISTRIBUTION) {
                AboutSection()
            } else {
                UpdatableAboutSection()
            }
        }
    }
}

@Composable
private fun UpdatableAboutSection(
    viewModel: AppUpdateViewModel =
        viewModel {
            val app =
                this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                    ?: error("Application not available")
            // Explicit factory lambda: the default AndroidViewModelFactory
            // resolves ctors via reflection, which cannot see Kotlin
            // default-arg synthetic constructors — opening About crashed with
            // NoSuchMethodException AppUpdateViewModel.<init>(Application).
            AppUpdateViewModel(app)
        },
) {
    val updateState by viewModel.state.collectAsStateWithLifecycle()
    val currentUpdateState by androidx.compose.runtime.rememberUpdatedState(updateState)
    val checkReleaseCandidateUpdates by viewModel.checkReleaseCandidateUpdates.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current

    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer =
            androidx.lifecycle.LifecycleEventObserver { _, event ->
                if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                    if (currentUpdateState is
                            com.m57.hermescontrol.data.update.AppUpdateState.NeedsUnknownSourcesPermission
                    ) {
                        viewModel.resumeInstallAfterPermission()
                    } else {
                        viewModel.reconcileInstallerReturn()
                    }
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    AboutSection(
        updateState = updateState,
        checkReleaseCandidateUpdates = checkReleaseCandidateUpdates,
        onCheckUpdate = viewModel::checkForUpdate,
        onStartUpdate = viewModel::startUpdate,
        onCheckReleaseCandidateUpdatesChange = viewModel::setCheckReleaseCandidateUpdates,
        onOpenInstallSettings = {
            val intent =
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}"),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        },
    )
}
