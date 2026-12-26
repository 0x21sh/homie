package com.m57.hermescontrol

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.update.WhatsNewNotice
import com.m57.hermescontrol.data.ws.ConnectionStatus
import com.m57.hermescontrol.data.ws.CronInboxBadgeStore
import com.m57.hermescontrol.data.ws.HermesWsClient
import com.m57.hermescontrol.data.ws.WsCronInboxSource
import com.m57.hermescontrol.data.ws.cronInboxRefreshes
import com.m57.hermescontrol.data.ws.isInboxMethodUnsupported
import com.m57.hermescontrol.profilelock.ProfileLock
import com.m57.hermescontrol.profilelock.ProfileLockEnforcer
import com.m57.hermescontrol.share.ShareInbox
import com.m57.hermescontrol.shortcuts.LauncherShortcutNavigationEffect
import com.m57.hermescontrol.ui.bots.ShareBotPickerEffect
import com.m57.hermescontrol.ui.common.WhatsNewDialog
import com.m57.hermescontrol.ui.common.fastNavTransition
import com.m57.hermescontrol.ui.common.rememberHapticClick
import com.m57.hermescontrol.ui.plugins.MemoryProviderDetailScreen
import com.m57.hermescontrol.ui.settings.ClientCertificatesPage
import com.m57.hermescontrol.ui.settings.SettingsAboutPage
import com.m57.hermescontrol.ui.settings.SettingsAppearancePage
import com.m57.hermescontrol.ui.settings.SettingsBehaviorPage
import com.m57.hermescontrol.ui.settings.SettingsChatPage
import com.m57.hermescontrol.ui.settings.SettingsConnectionPage
import com.m57.hermescontrol.ui.settings.SettingsNotificationsPage
import com.m57.hermescontrol.ui.settings.SettingsSecurityPage
import com.m57.hermescontrol.ui.settings.SettingsVaultPage
import com.m57.hermescontrol.ui.settings.SettingsViewModel
import com.m57.hermescontrol.ui.toolsets.ToolsetDetailScreen
import com.m57.hermescontrol.widget.NewChatWidgetNavigation
import kotlinx.coroutines.CancellationException
import com.m57.hermescontrol.ui.authlogin.AuthLoginScreen as AuthLoginScreenContent
import com.m57.hermescontrol.ui.landing.LandingScreen as LandingScreenContent

private fun appEntryProvider(sessionId: String?) =
    entryProvider {
        entry<LandingScreen> {
            // B7 (Jun 30 2026, kanban t_424): route landing screen buttons through navigateTo to prevent duplicate screens
            val activity = LocalActivity.current
            LandingScreenContent(
                appLanguage = AuthManager.getAppLanguage(),
                onAppLanguageChange = { code ->
                    AuthManager.setAppLanguage(code)
                    // MainActivity applies the stored locale when it attaches its base context.
                    activity?.recreate()
                },
                locked =
                    ProfileLock.state
                        .collectAsState()
                        .value.locked,
                onConnections = { NavigationController.navigateTo(ConnectionsScreen) },
                onAuthLogin = {
                    NavigationController.navigateTo(AuthLoginScreen)
                },
            )
        }

        entry<AuthLoginScreen> {
            AuthLoginScreenContent(
                onConnected = {
                    NavigationController.resetTo(BotHomeScreen)
                },
                onBack = {
                    NavigationController.goBack()
                },
            )
        }

        entry<BotHomeScreen> {
            com.m57.hermescontrol.ui.home
                .BotHome()
        }

        // One identity for the overview of every profile: swiping to another bot replaces the key in
        // place, and the page must stay (no transition, no lost pager) instead of being rebuilt.
        entry<BotSettingsKey>(
            clazzContentKey = { if (it.page == BotSettingsPage.OVERVIEW) "bot_settings_overview" else it.toString() },
        ) { key ->
            com.m57.hermescontrol.ui.bots
                .BotSettingsDestination(key)
        }

        entry<CharacterKey> { key ->
            com.m57.hermescontrol.ui.profiles.character
                .CharacterDestination(key)
        }

        entry<AddGatewayScreen> {
            AuthLoginScreenContent(
                onConnected = { NavigationController.resetTo(BotHomeScreen) },
                onBack = { NavigationController.goBack() },
                addGateway = true,
            )
        }

        ScreenRegistry.ALL_SCREENS.forEach { screen ->
            addEntryProvider(clazz = screen.key::class) {
                screen.content(sessionId) { NavigationController.navigateTo(BotHomeScreen) }
            }
        }

        // ── Settings drill-down sub-pages ───────────────────────────────────
        entry<ClientCertificatesScreen> {
            ClientCertificatesPage(onBack = { NavigationController.goBack() })
        }
        entry<SettingsConnection> {
            SettingsConnectionPage(
                onBack = { NavigationController.goBack() },
                onLogout = { /* handled by caller via goBack fallback */ },
                viewModel = viewModel { SettingsViewModel() },
            )
        }
        entry<SettingsAppearance> {
            SettingsAppearancePage(
                onBack = { NavigationController.goBack() },
                viewModel = viewModel { SettingsViewModel() },
            )
        }
        entry<PetScreen> {
            com.m57.hermescontrol.ui.pet.PetSettingsScreen(
                onBack = { NavigationController.goBack() },
                onBrowsePets = { NavigationController.navigateTo(PetGalleryScreen) },
            )
        }
        entry<PetGalleryScreen> {
            com.m57.hermescontrol.ui.pet.PetGalleryScreen(
                onBack = { NavigationController.goBack() },
            )
        }
        entry<SettingsChat> {
            SettingsChatPage(
                onBack = { NavigationController.goBack() },
                viewModel = viewModel { SettingsViewModel() },
            )
        }
        entry<SettingsBehavior> {
            SettingsBehaviorPage(
                onBack = { NavigationController.goBack() },
                viewModel = viewModel { SettingsViewModel() },
            )
        }
        entry<SettingsNotifications> {
            SettingsNotificationsPage(
                onBack = { NavigationController.goBack() },
                viewModel = viewModel { SettingsViewModel() },
            )
        }
        entry<SettingsSecurity> {
            SettingsSecurityPage(
                onBack = { NavigationController.goBack() },
            )
        }
        entry<SettingsVault> {
            SettingsVaultPage(
                onBack = { NavigationController.goBack() },
            )
        }
        entry<SettingsAbout> {
            SettingsAboutPage(
                onBack = { NavigationController.goBack() },
            )
        }
        // ── Petdex create & hatch (issue #2005) ────────────────────────────
        entry<PetCreateScreen> {
            com.m57.hermescontrol.ui.pet.create.PetCreateScreen(
                onBack = { NavigationController.goBack() },
            )
        }

        // ── Toolset detail drill-down (issue #782) ────────────────────────
        entry<ToolsetDetailKey> { key ->
            ToolsetDetailScreen(
                name = key.name,
                label = key.label,
                onBack = { NavigationController.goBack() },
            )
        }

        // ── Memory provider detail drill-down (issue #783) ─────────────────
        entry<MemoryProviderDetailKey> { key ->
            MemoryProviderDetailScreen(
                name = key.name,
                label = key.label,
                onBack = { NavigationController.goBack() },
            )
        }

        entry<GroupListKey> { key ->
            com.m57.hermescontrol.ui.bots
                .GroupListDestination(key)
        }

        entry<HostedRoomsKey> { key ->
            com.m57.hermescontrol.ui.bots.group.HostedRoomsScreen(
                initialRoomId = key.roomId,
                onBack = { NavigationController.goBack() },
                asChat = key.asChat,
            )
        }

        // ── Multi-Agent Group Chat Room ─────────────────────────────────────
        entry<GroupChatKey> { key ->
            com.m57.hermescontrol.ui.bots.group.GroupChatScreen(
                groupName = key.groupName,
                onBack = { NavigationController.goBack() },
            )
        }

        // ── Kanban Task Detail ─────────────────────────────────────────────
        entry<KanbanTaskDetailKey> { key ->
            com.m57.hermescontrol.ui.kanban.KanbanTaskScreen(
                boardSlug = key.boardSlug,
                taskId = key.taskId,
                onBack = { NavigationController.goBack() },
            )
        }
    }

@Composable
fun MainNavigation(sessionId: String? = null) {
    val token by AuthManager.tokenFlow.collectAsState()
    val hasToken = !token.isNullOrBlank()
    val startScreen: NavKey =
        remember(hasToken) {
            when {
                !hasToken -> LandingScreen
                ProfileLock.isLocked -> ChatScreen
                else -> BotHomeScreen
            }
        }

    val backStack = remember(startScreen) { NavBackStack(startScreen) }
    NavigationController.backStack = backStack
    LauncherShortcutNavigationEffect(hasToken)
    NewChatWidgetNavigation()
    ProfileLockEnforcer(hasToken)
    CronInboxBadgeEffect(hasToken)

    val pendingNewChat = NavigationController.pendingNewChatNavigation
    LaunchedEffect(pendingNewChat, hasToken) {
        if (pendingNewChat?.fromTile == true) {
            NavigationController.navigateTo(if (hasToken) ChatScreen else AuthLoginScreen)
        }
    }

    val pendingCronNotification = NavigationController.pendingCronNotification
    LaunchedEffect(pendingCronNotification, hasToken) {
        if (pendingCronNotification != null && hasToken) {
            if (pendingCronNotification.target?.applySelection() != false) {
                NavigationController.navigateTo(CronJobsScreen)
            }
            NavigationController.consumeCronNotification()
        }
    }

    val pendingPetCreateNotification = NavigationController.pendingPetCreateNotification
    LaunchedEffect(pendingPetCreateNotification, hasToken) {
        if (pendingPetCreateNotification && hasToken) {
            NavigationController.navigateTo(PetCreateScreen)
            NavigationController.consumePetCreateNotification()
        }
    }

    val pendingDetachedReply = NavigationController.pendingDetachedReply
    LaunchedEffect(pendingDetachedReply, hasToken) {
        if (pendingDetachedReply != null && hasToken) {
            val owner = pendingDetachedReply.applySelection()
            if (owner != null) {
                NavigationController.openChatSessionFromShortcut(pendingDetachedReply.sessionId, owner)
            }
            NavigationController.consumeDetachedReplyNotification(pendingDetachedReply)
        }
    }

    val pendingKanban = NavigationController.pendingKanbanNavigation
    LaunchedEffect(pendingKanban, hasToken) {
        if (hasToken && pendingKanban != null) {
            NavigationController.navigateTo(KanbanScreen)
            NavigationController.navigateTo(KanbanTaskDetailKey(pendingKanban.boardSlug, pendingKanban.taskId))
            NavigationController.consumePendingKanbanNavigation()
        }
    }

    val currentScreen = backStack.lastOrNull() ?: startScreen

    val context = LocalContext.current
    var lastBackPressTime by remember { mutableLongStateOf(0L) }
    val backToastText = stringResource(R.string.press_back_again_to_exit)

    // Double-back to exit on root ChatScreen — unless the chat was opened from
    // a list (History, Bots): then the first back returns to that list (Telegram
    // chat-list parity) and only a further double-back exits.
    BackHandler(enabled = (currentScreen == ChatScreen || currentScreen == BotHomeScreen) && backStack.size == 1) {
        val pendingReturn = NavigationController.chatReturnScreen
        if (pendingReturn != null) {
            NavigationController.consumeChatReturnScreen()
            NavigationController.navigateTo(pendingReturn)
        } else {
            val now = System.currentTimeMillis()
            if (now - lastBackPressTime < 2000L) {
                (context as? Activity)?.finish()
            } else {
                lastBackPressTime = now
                Toast.makeText(context, backToastText, Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Safety fallback: if a non-chat screen somehow sits alone on stack, swipe back returns to ChatScreen
    BackHandler(
        enabled =
            currentScreen != ChatScreen &&
                currentScreen != LandingScreen &&
                currentScreen != BotHomeScreen &&
                backStack.size == 1,
    ) {
        NavigationController.goBack()
    }

    Scaffold(
        contentWindowInsets = WindowInsets.navigationBars,
    ) { paddingValues ->
        val backHaptic = rememberHapticClick()
        NavDisplay(
            backStack = backStack,
            onBack = {
                backHaptic()
                NavigationController.goBack()
            },
            transitionSpec = fastNavTransition,
            popTransitionSpec = fastNavTransition,
            entryProvider =
                withShellPalette(appEntryProvider(sessionId)),
            modifier =
                Modifier
                    .padding(paddingValues)
                    .consumeWindowInsets(paddingValues)
                    .fillMaxSize(),
        )
    }

    ShareBotPickerEffect(hasToken, homeShowsBots = currentScreen == BotHomeScreen)
    if (!BuildConfig.PLAY_DISTRIBUTION && ShareInbox.pending == null && ShareInbox.destination == null) {
        WhatsNewNotice.release?.let { release ->
            WhatsNewDialog(
                tag = release.tagName,
                releaseNotes = release.body,
                releaseUrl = release.htmlUrl,
                onDismiss = { WhatsNewNotice.dismiss() },
            )
        }
    }
}

@Composable
private fun CronInboxBadgeEffect(hasToken: Boolean) {
    val dataScope by AuthManager.dataScopeFlow.collectAsState()
    val wsStatus by HermesWsClient.connectionStatus.collectAsState()
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    LaunchedEffect(hasToken, dataScope, wsStatus, lifecycle) {
        val scope = dataScope
        if (!hasToken || scope == null) {
            CronInboxBadgeStore.clear(null)
            return@LaunchedEffect
        }
        CronInboxBadgeStore.clear(scope)
        if (wsStatus != ConnectionStatus.CONNECTED) return@LaunchedEffect

        val profile = scope.activeProfileId.takeIf { it.isNotBlank() }

        suspend fun refreshBadge(): Boolean =
            try {
                val result = WsCronInboxSource.list(profile = profile, limit = 1)
                if (AuthManager.currentDataScope() == scope) {
                    CronInboxBadgeStore.publish(scope, supported = true, unreadCount = result.unreadCount)
                }
                true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val unsupported = isInboxMethodUnsupported(e)
                if (unsupported && AuthManager.currentDataScope() == scope) {
                    CronInboxBadgeStore.publish(scope, supported = false, unreadCount = 0)
                }
                !unsupported
            }

        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var supported = true
            cronInboxRefreshes().collect {
                if (supported && AuthManager.currentDataScope() == scope) supported = refreshBadge()
            }
        }
    }
}
