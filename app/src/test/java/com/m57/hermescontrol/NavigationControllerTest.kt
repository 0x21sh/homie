package com.m57.hermescontrol

import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.m57.hermescontrol.data.local.DataScope
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Unit tests for [NavigationController] — the central navigation guard that
 * prevents duplicate screen entries on the back stack and enforces
 * swipe-back-to-chat hierarchy.
 */
class NavigationControllerTest {
    @Before
    fun setUp() {
        // Start fresh — no pinned back stack from a previous test
        NavigationController.backStack = null
        NavigationController.consumePendingSessionId()
        NavigationController.consumePendingNewChatNavigation()
        NavigationController.consumeChatReturnScreen()
    }

    @After
    fun tearDown() {
        NavigationController.backStack = null
        NavigationController.consumePendingSessionId()
        NavigationController.consumePendingNewChatNavigation()
        NavigationController.consumeChatReturnScreen()
    }

    @Test
    fun `first launch can manage certificates and return to landing without a connection`() {
        val stack = NavBackStack<NavKey>(LandingScreen)
        NavigationController.backStack = stack
        NavigationController.navigateTo(ConnectionsScreen)
        NavigationController.navigateTo(ClientCertificatesScreen)
        NavigationController.navigateTo(ClientCertificatesScreen)
        assertEquals(listOf(LandingScreen, ConnectionsScreen, ClientCertificatesScreen), stack.toList())
        NavigationController.goBack()
        assertEquals(ConnectionsScreen, stack.last())
        NavigationController.goBack()
        assertEquals(listOf(LandingScreen), stack.toList())
    }

    // ── Dedup guard: navigateTo with same key ──────────────────────────────

    // ── Primary-screen behaviour: resets stack to [ChatScreen, Target] ───────

    // ── Subscreen behaviour: appends to stack ───────────────────────────────

    @Test
    fun `openChatSession navigates once and exposes a consumable session id`() {
        val backStack = NavBackStack<NavKey>(HistoryScreen)
        NavigationController.backStack = backStack

        NavigationController.openChatSession("stored-session")

        assertEquals(ChatScreen, backStack.lastOrNull())
        assertEquals("stored-session", NavigationController.consumePendingSessionId())
        assertNull(NavigationController.consumePendingSessionId())
    }

    @Test
    fun `openNewChat navigates to chat and exposes a consumable request`() {
        val backStack = NavBackStack<NavKey>(HistoryScreen)
        NavigationController.backStack = backStack

        NavigationController.openNewChat()

        assertEquals(ChatScreen, backStack.lastOrNull())
        assertNotNull(NavigationController.consumePendingNewChatNavigation())
        assertNull(NavigationController.consumePendingNewChatNavigation())
    }

    @Test
    fun `routine ask new chat carries the initial prompt and delivery callback`() {
        val scope = DataScope("gateway", "https://gateway.example", "default")
        val stack = NavBackStack<NavKey>(BotHomeScreen, BotSettingsKey(scope.inMemoryKey(), BotSettingsPage.ROUTINES))
        NavigationController.backStack = stack
        var delivered = false

        NavigationController.openNewChat(
            returnToList = true,
            scope = scope,
            initialPrompt = "Set up a routine: test",
            onInitialPromptSubmitted = { delivered = true },
        )

        val request = NavigationController.consumePendingNewChatNavigation()
        assertEquals("Set up a routine: test", request?.initialPrompt)
        assertEquals(scope, request?.scope)
        request?.onInitialPromptSubmitted?.invoke()
        assertTrue(delivered)
        assertEquals(ChatScreen, stack.lastOrNull())
        assertEquals(
            BotSettingsKey(scope.inMemoryKey(), BotSettingsPage.ROUTINES),
            NavigationController.chatReturnScreen,
        )
    }

    @Test
    fun `tile request waits through login without navigating around authentication`() {
        val stack = NavBackStack<NavKey>(LandingScreen, AuthLoginScreen)
        NavigationController.backStack = stack
        NavigationController.queueNewChatFromTile()
        assertEquals(listOf(LandingScreen, AuthLoginScreen), stack.toList())
        assertTrue(NavigationController.pendingNewChatNavigation?.fromTile == true)
        NavigationController.resetTo(ChatScreen)
        assertTrue(NavigationController.consumePendingNewChatNavigation()?.fromTile == true)
        assertNull(NavigationController.consumePendingNewChatNavigation())
    }

    @Test
    fun `repeated tile taps coalesce until consumed and cancellation leaves the stack alone`() {
        val stack = NavBackStack<NavKey>(ChatScreen, SettingsScreen)
        NavigationController.backStack = stack
        NavigationController.queueNewChatFromTile()
        val first = NavigationController.pendingNewChatNavigation
        NavigationController.queueNewChatFromTile()
        assertEquals(first, NavigationController.pendingNewChatNavigation)
        NavigationController.consumePendingNewChatNavigation()
        assertEquals(listOf(ChatScreen, SettingsScreen), stack.toList())
        NavigationController.queueNewChatFromTile()
        assertTrue(first?.requestId != NavigationController.pendingNewChatNavigation?.requestId)
    }

    @Test
    fun `cold tile request survives missing navigation and supersedes an old session link`() {
        NavigationController.openChatSessionFromNotification("old-session")
        NavigationController.queueNewChatFromTile()
        assertNull(NavigationController.pendingChatNavigation)
        assertTrue(NavigationController.pendingNewChatNavigation?.fromTile == true)
        NavigationController.backStack = NavBackStack<NavKey>(ChatScreen)
        assertNotNull(NavigationController.consumePendingNewChatNavigation())
    }

    @Test
    fun `notification chat request asks for bottom even when chat is already active`() {
        val backStack = NavBackStack<NavKey>(ChatScreen)
        NavigationController.backStack = backStack

        NavigationController.openChatSessionFromNotification("stored-session")
        val first = NavigationController.consumePendingChatNavigation()
        NavigationController.openChatSessionFromNotification("stored-session")
        val second = NavigationController.consumePendingChatNavigation()

        assertEquals(1, backStack.size)
        assertEquals("stored-session", first?.sessionId)
        assertTrue(first?.scrollToBottom == true)
        assertTrue(second?.scrollToBottom == true)
        assertTrue("repeated taps must be distinct events", first?.requestId != second?.requestId)
    }

    @Test
    fun `history chat request does not force bottom`() {
        NavigationController.backStack = NavBackStack<NavKey>(HistoryScreen)

        NavigationController.openChatSession("stored-session")

        assertFalse(NavigationController.consumePendingChatNavigation()?.scrollToBottom == true)
    }

    // ── Chat return screen: back from a list-opened chat returns to that list ──

    @Test
    fun `openChatSession from a list arms the list as the return screen`() {
        NavigationController.backStack = NavBackStack<NavKey>(HistoryScreen)

        NavigationController.openChatSession("stored-session")

        assertEquals(ChatScreen, NavigationController.backStack?.lastOrNull())
        assertEquals(HistoryScreen, NavigationController.chatReturnScreen)
        assertEquals(HistoryScreen, NavigationController.consumeChatReturnScreen())
        assertNull("consume must disarm", NavigationController.consumeChatReturnScreen())
    }

    @Test
    fun `openChatSession from Kanban arms Kanban`() {
        NavigationController.backStack = NavBackStack<NavKey>(KanbanScreen)

        NavigationController.openChatSession("bot-session")

        assertEquals(KanbanScreen, NavigationController.consumeChatReturnScreen())
    }

    @Test
    fun `inbox approval opens the exact scoped card in a writable chat and returns to the inbox`() {
        val scope = DataScope("gateway", "https://gateway.example", "research")
        NavigationController.backStack = NavBackStack<NavKey>(BotHomeScreen, InboxMessagesScreen)

        NavigationController.openChatAttention("stored-session", scope, "request-2")

        val request = NavigationController.consumePendingChatNavigation()
        assertEquals("stored-session", request?.sessionId)
        assertEquals(scope, request?.scope)
        assertEquals("request-2", request?.attention?.approvalId)
        assertFalse(request?.readOnly ?: true)
        assertEquals(InboxMessagesScreen, NavigationController.consumeChatReturnScreen())
    }

    @Test
    fun `back from bot history opened at home reaches that bot's profile before home`() {
        val scope = DataScope("gateway", "https://gateway.example", "research")
        val settings = BotSettingsKey(scope.inMemoryKey())
        val stack = NavBackStack<NavKey>(BotHomeScreen)
        NavigationController.backStack = stack

        NavigationController.navigateTo(settings.copy(page = BotSettingsPage.HISTORY))
        NavigationController.goBack()
        assertEquals(listOf(BotHomeScreen, settings), stack.toList())
        NavigationController.goBack()
        assertEquals(listOf<NavKey>(BotHomeScreen), stack.toList())
    }

    @Test
    fun `resuming a bot chat keeps its scope and restores history under its profile overview on back`() {
        val scope = DataScope("gateway", "https://gateway.example", "research")
        val settings = BotSettingsKey(scope.inMemoryKey())
        val history = settings.copy(page = BotSettingsPage.HISTORY)
        val stack = NavBackStack<NavKey>(ChatScreen)
        NavigationController.backStack = stack
        NavigationController.navigateTo(settings)
        NavigationController.navigateTo(history)
        NavigationController.navigateTo(history)
        assertEquals(listOf(ChatScreen, settings, history), stack.toList())

        NavigationController.openChatSession("older-session", scope = scope)

        assertEquals(scope, NavigationController.consumePendingChatNavigation()?.scope)
        assertEquals(listOf(ChatScreen), stack.toList())
        NavigationController.consumeChatReturnScreen()?.let(NavigationController::navigateTo)
        assertEquals(listOf(ChatScreen, settings, history), stack.toList())
        NavigationController.goBack()
        assertEquals(listOf(ChatScreen, settings), stack.toList())
        NavigationController.goBack()
        assertEquals(listOf<NavKey>(ChatScreen), stack.toList())
    }

    @Test
    fun `swiping to another bot replaces the settings route in place`() {
        val a = DataScope("gateway", "https://gateway.example", "a")
        val b = a.copy(activeProfileId = "b")
        val stack = NavBackStack<NavKey>(ChatScreen, BotSettingsKey(a.inMemoryKey()))
        NavigationController.backStack = stack

        NavigationController.retargetBotSettings(a, b)
        assertEquals(listOf(ChatScreen, BotSettingsKey(b.inMemoryKey())), stack.toList())

        // Left the page before the switch finished: nothing to move, nothing added.
        NavigationController.goBack()
        NavigationController.retargetBotSettings(b, a)
        assertEquals(listOf<NavKey>(ChatScreen), stack.toList())
    }

    @Test
    fun `renaming keeps the profile editor and back leads to renamed bot settings`() {
        val old = DataScope("gateway", "https://gateway.example", "work")
        val renamed = old.copy(activeProfileId = "renamed")
        val settings = BotSettingsKey(old.inMemoryKey())
        val profile = settings.copy(page = BotSettingsPage.PROFILE)
        val stack = NavBackStack<NavKey>(ChatScreen, settings, profile)
        NavigationController.backStack = stack

        NavigationController.retargetBotSettings(old, renamed)

        assertEquals(profile.copy(scopeKey = renamed.inMemoryKey()), stack.last())
        NavigationController.goBack()
        assertEquals(listOf(ChatScreen, BotSettingsKey(renamed.inMemoryKey())), stack.toList())
    }

    @Test
    fun `deleting closes the profile editor and shows default bot settings`() {
        val old = DataScope("gateway", "https://gateway.example", "work")
        val default = old.copy(activeProfileId = "default")
        val settings = BotSettingsKey(old.inMemoryKey())
        val stack = NavBackStack<NavKey>(ChatScreen, settings, settings.copy(page = BotSettingsPage.PROFILE))
        NavigationController.backStack = stack

        NavigationController.retargetBotSettings(old, default, closeProfile = true)

        assertEquals(listOf(ChatScreen, BotSettingsKey(default.inMemoryKey())), stack.toList())
    }

    @Test
    fun `an armed chat return target follows the swiped bot`() {
        val a = DataScope("gateway", "https://gateway.example", "a")
        val b = a.copy(activeProfileId = "b")
        val history = BotSettingsKey(a.inMemoryKey(), BotSettingsPage.HISTORY)
        NavigationController.backStack = NavBackStack<NavKey>(ChatScreen, BotSettingsKey(a.inMemoryKey()), history)
        NavigationController.openChatSession("session", scope = a)
        NavigationController.navigateTo(BotSettingsKey(a.inMemoryKey()))

        NavigationController.retargetBotSettings(a, b)

        assertEquals(history.copy(scopeKey = b.inMemoryKey()), NavigationController.consumeChatReturnScreen())
    }

    @Test
    fun `back from a cron inbox message returns through the inbox to home`() {
        val stack = NavBackStack<NavKey>(BotHomeScreen)
        NavigationController.backStack = stack
        NavigationController.navigateTo(InboxMessagesScreen)
        NavigationController.navigateTo(InboxMessagesScreen)
        assertEquals(listOf(BotHomeScreen, InboxOverviewScreen, InboxMessagesScreen), stack.toList())

        NavigationController.openChatSession("cron-session")

        assertEquals(InboxMessagesScreen, NavigationController.consumeChatReturnScreen())
        NavigationController.navigateTo(InboxMessagesScreen)
        NavigationController.goBack()
        assertEquals(listOf(BotHomeScreen, InboxOverviewScreen), stack.toList())
        NavigationController.goBack()
        assertEquals(listOf(BotHomeScreen), stack.toList())
    }

    @Test
    fun `back from a message opened through the overview returns through messages and overview`() {
        val stack = NavBackStack<NavKey>(BotHomeScreen)
        NavigationController.backStack = stack
        NavigationController.navigateTo(InboxOverviewScreen)
        assertEquals(listOf(BotHomeScreen, InboxOverviewScreen), stack.toList())
        NavigationController.navigateTo(InboxMessagesScreen)
        assertEquals(listOf(BotHomeScreen, InboxOverviewScreen, InboxMessagesScreen), stack.toList())

        NavigationController.openChatSession("cron-session")
        NavigationController.navigateTo(NavigationController.consumeChatReturnScreen()!!)

        assertEquals(listOf(BotHomeScreen, InboxOverviewScreen, InboxMessagesScreen), stack.toList())
        NavigationController.goBack()
        NavigationController.goBack()
        assertEquals(listOf(BotHomeScreen), stack.toList())
    }

    @Test
    fun `notification open never arms a return screen`() {
        NavigationController.backStack = NavBackStack<NavKey>(HistoryScreen)

        NavigationController.openChatSessionFromNotification("stored-session")

        assertEquals(ChatScreen, NavigationController.backStack?.lastOrNull())
        assertNull(NavigationController.consumeChatReturnScreen())
    }

    @Test
    fun `resetTo disarms the return screen`() {
        NavigationController.backStack = NavBackStack<NavKey>(HistoryScreen)
        NavigationController.openChatSession("stored-session")
        assertEquals(HistoryScreen, NavigationController.chatReturnScreen)

        NavigationController.resetTo(ChatScreen)

        assertNull(NavigationController.consumeChatReturnScreen())
    }

    // ── resetTo: atomic clear + navigate ──────────────────────────────────

    // ── goBack: pops stack, preserves chat root ───────────────────────────

    // ── primaryScreens ────────────────────────────────────────────────────

    @Test
    fun `kanban notification deep link queues a valid task and rejects forged ids`() {
        NavigationController.consumePendingKanbanNavigation()
        NavigationController.openKanbanTaskFromNotification("../evil", "t_1234abcd")
        assertNull(NavigationController.pendingKanbanNavigation)
        NavigationController.openKanbanTaskFromNotification("default", "nope")
        assertNull(NavigationController.pendingKanbanNavigation)

        NavigationController.openKanbanTaskFromNotification("default", "t_1234abcd")
        assertEquals(PendingKanbanNavigation("default", "t_1234abcd"), NavigationController.pendingKanbanNavigation)
        NavigationController.consumePendingKanbanNavigation()
        assertNull(NavigationController.pendingKanbanNavigation)
    }
}
