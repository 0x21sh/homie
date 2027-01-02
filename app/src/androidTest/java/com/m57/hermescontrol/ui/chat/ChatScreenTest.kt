package com.m57.hermescontrol.ui.chat

import android.content.pm.PackageManager
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.MediumTest
import androidx.test.platform.app.InstrumentationRegistry
import com.m57.hermescontrol.BotHomeScreen
import com.m57.hermescontrol.BotSettingsKey
import com.m57.hermescontrol.BotSettingsPage
import com.m57.hermescontrol.HistoryScreen
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.model.Attachment
import com.m57.hermescontrol.data.model.SessionInfo
import com.m57.hermescontrol.data.model.VoiceLiveStatusResponse
import com.m57.hermescontrol.data.remote.HermesApiService
import com.m57.hermescontrol.data.remote.ServerEndpoint
import com.m57.hermescontrol.data.ws.ConnectionStatus
import com.m57.hermescontrol.theme.AppDesign
import com.m57.hermescontrol.theme.HermesControlTheme
import com.m57.hermescontrol.theme.LocalAppDesign
import com.m57.hermescontrol.ui.chat.fullbleed.TranscriptUiState
import com.m57.hermescontrol.ui.common.HermesUpdateController
import com.m57.hermescontrol.ui.sessions.SessionsViewModel
import com.m57.hermescontrol.voice.live.VoiceLiveUiState
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.mockkStatic
import io.mockk.unmockkObject
import io.mockk.verify
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import retrofit2.Response

/**
 * Instrumented Compose UI tests for ChatScreen composable (TEST-09, issue #292).
 *
 * Validates that the chat screen renders correctly, its send button is
 * displayed, and the input field accepts text.
 */
@RunWith(AndroidJUnit4::class)
@MediumTest
class ChatScreenTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    companion object {
        private var authManagerMocked = false

        @AfterClass
        @JvmStatic
        fun restoreAuthManager() {
            if (authManagerMocked) {
                unmockkObject(AuthManager)
                authManagerMocked = false
            }
        }
    }

    @Before
    fun setUp() {
        if (!authManagerMocked) {
            mockkObject(AuthManager)
            authManagerMocked = true
        }
        stubChatAuthManager(DataScope("local", "https://example.invalid", "work"))
        // Suppress the POST_NOTIFICATIONS runtime permission dialog that
        // the ChatScreen's LaunchedEffect(Unit) would otherwise trigger.
        // On the emulator this dialog pauses the activity and disposes the
        // compose hierarchy, making subsequent node lookups fail.
        mockkStatic(ContextCompat::class)
        every {
            ContextCompat.checkSelfPermission(any(), any())
        } returns PackageManager.PERMISSION_GRANTED
    }

    @Test
    fun chatScreen_renders_and_acceptsInput() {
        // Default ChatUiState has connectionStatus=DISCONNECTED which
        // disables the input field and hides the send button.  Override
        // so the interactive controls are active.
        val uiState =
            ChatUiState(
                connectionStatus = ConnectionStatus.CONNECTED,
            )
        val mockViewModel = mockk<ChatViewModel>(relaxed = true)
        every { mockViewModel.uiState } returns MutableStateFlow(uiState).asStateFlow()
        every { mockViewModel.streamingState } returns MutableStateFlow(StreamingState()).asStateFlow()
        every { mockViewModel.timelineState } returns MutableStateFlow(ChatTimelineState()).asStateFlow()
        every { mockViewModel.reloginState } returns MutableStateFlow(ReloginUiState()).asStateFlow()
        every { mockViewModel.transcriptState } returns
            MutableStateFlow(
                TranscriptUiState.resolve(uiState, ChatTimelineState(), StreamingState(), null, null),
            ).asStateFlow()
        every { mockViewModel.connectionOperationState } returns
            MutableStateFlow(ConnectionOperationUiState()).asStateFlow()
        every { mockViewModel.sessionControlState } returns
            MutableStateFlow(SessionControlUiState()).asStateFlow()
        // ActionProgressDialog collects the controller's StateFlow — a relaxed
        // mock proxy would crash the cast inside collectAsStateWithLifecycle.
        // A real controller (never started here) stays invisible.
        every { mockViewModel.serverUpdate } returns
            HermesUpdateController(scope = CoroutineScope(Dispatchers.Main))
        every { mockViewModel.voiceLiveStatus } returns MutableStateFlow<VoiceLiveStatusResponse?>(null).asStateFlow()
        every { mockViewModel.voiceLiveState } returns MutableStateFlow(VoiceLiveUiState()).asStateFlow()
        every { mockViewModel.autoSpeakEvents } returns emptyFlow()

        composeTestRule.setContent {
            ChatScreen(
                sessionId = null,
                viewModel = mockViewModel,
            )
        }

        // Verify the mic button is displayed initially and send button is not
        composeTestRule.onNodeWithTag("mic_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("send_button").assertDoesNotExist()

        // Verify entering text shows send button in input row
        // Mic stays visible in toolbar row (new two-row layout)
        composeTestRule.onNodeWithTag("chat_input").performTextInput("Hello Hermes")
        composeTestRule.onNodeWithTag("send_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mic_button").assertIsDisplayed()
    }

    @Test
    fun chatScreen_sendButtonShownForAttachmentWithEmptyInput() {
        // Issue #956: an attachment queued with an EMPTY input must still show
        // the send button — the old AnimatedContent gate required non-blank
        // text even though ChatInputPolicy.canSend already allowed
        // attachment-only sends.
        val uiState =
            ChatUiState(
                connectionStatus = ConnectionStatus.CONNECTED,
                pendingAttachments =
                    listOf(
                        Attachment(
                            uri = "content://test/photo.jpg",
                            name = "photo.jpg",
                            mimeType = "image/jpeg",
                        ),
                    ),
            )
        val mockViewModel = mockk<ChatViewModel>(relaxed = true)
        every { mockViewModel.uiState } returns MutableStateFlow(uiState).asStateFlow()
        every { mockViewModel.streamingState } returns MutableStateFlow(StreamingState()).asStateFlow()
        every { mockViewModel.timelineState } returns MutableStateFlow(ChatTimelineState()).asStateFlow()
        every { mockViewModel.reloginState } returns MutableStateFlow(ReloginUiState()).asStateFlow()
        every { mockViewModel.transcriptState } returns
            MutableStateFlow(
                TranscriptUiState.resolve(uiState, ChatTimelineState(), StreamingState(), null, null),
            ).asStateFlow()
        every { mockViewModel.connectionOperationState } returns
            MutableStateFlow(ConnectionOperationUiState()).asStateFlow()
        every { mockViewModel.sessionControlState } returns
            MutableStateFlow(SessionControlUiState()).asStateFlow()
        every { mockViewModel.serverUpdate } returns
            HermesUpdateController(scope = CoroutineScope(Dispatchers.Main))
        every { mockViewModel.voiceLiveStatus } returns MutableStateFlow<VoiceLiveStatusResponse?>(null).asStateFlow()
        every { mockViewModel.voiceLiveState } returns MutableStateFlow(VoiceLiveUiState()).asStateFlow()
        every { mockViewModel.autoSpeakEvents } returns emptyFlow()

        composeTestRule.setContent {
            ChatScreen(
                sessionId = null,
                viewModel = mockViewModel,
            )
        }

        composeTestRule.onNodeWithTag("chat_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("send_button").assertIsDisplayed()

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        composeTestRule.onNodeWithContentDescription(context.getString(R.string.home_play)).assertDoesNotExist()
        composeTestRule.onNodeWithTag("chat_bot_settings").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chat_session_menu_button").assertDoesNotExist()
        composeTestRule
            .onNodeWithContentDescription(context.getString(R.string.content_desc_new_chat))
            .assertIsDisplayed()
            .performClick()
        verify { mockViewModel.createNewSession() }
    }

    @Test
    fun chatScreen_acceptedSendHidesKeyboardAndClearsFocus() {
        val keyboard = FakeKeyboardController()
        val mockViewModel = chatViewModel(sendResult = true)

        composeTestRule.setContent {
            CompositionLocalProvider(LocalSoftwareKeyboardController provides keyboard) {
                ChatScreen(
                    sessionId = null,
                    viewModel = mockViewModel,
                )
            }
        }

        composeTestRule.onNodeWithTag("chat_input").performClick()
        composeTestRule.onNodeWithTag("chat_input").performTextInput("Hello Hermes")
        composeTestRule.onNodeWithTag("chat_input").assertIsFocused()
        composeTestRule.onNodeWithTag("send_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("chat_input").assertIsNotFocused()
        assertTrue("accepted send must hide the keyboard", keyboard.hideCount > 0)
    }

    @Test
    fun chatScreen_rejectedSendKeepsFocusAndKeyboardOpen() {
        val keyboard = FakeKeyboardController()
        val mockViewModel = chatViewModel(sendResult = false)

        composeTestRule.setContent {
            CompositionLocalProvider(LocalSoftwareKeyboardController provides keyboard) {
                ChatScreen(
                    sessionId = null,
                    viewModel = mockViewModel,
                )
            }
        }

        composeTestRule.onNodeWithTag("chat_input").performClick()
        composeTestRule.onNodeWithTag("chat_input").performTextInput("Hello Hermes")
        composeTestRule.onNodeWithTag("chat_input").assertIsFocused()
        composeTestRule.onNodeWithTag("send_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("chat_input").assertIsFocused()
        assertEquals("rejected send must keep the keyboard open", 0, keyboard.hideCount)
    }

    @Test
    fun titleMenu_goHomeDismissesSheetAndBypassesHistory() {
        val scope = DataScope("local", "https://example.invalid", "work")
        val chat =
            ChatUiState(
                connectionStatus = ConnectionStatus.CONNECTED,
                isSessionReady = true,
                currentSessionId = "saved",
                messages = listOf(ChatMessage(role = MessageRole.USER, content = "Hello")),
            )
        val chatModel = chatViewModel(sendResult = false, uiState = chat)
        val api = mockk<HermesApiService>()
        coEvery { api.getSessionInfo("saved", "work") } returns Response.success(SessionInfo("saved", "Saved chat"))
        val previousStack = NavigationController.backStack
        val stack = NavBackStack<NavKey>(HistoryScreen)
        try {
            stubChatAuthManager(scope)
            NavigationController.backStack = stack
            NavigationController.openChatSession("saved", scope = scope)
            NavigationController.consumePendingChatNavigation()
            assertEquals(HistoryScreen, NavigationController.chatReturnScreen)
            composeTestRule.setContent {
                viewModel(key = "chatSessionActions") {
                    SessionsViewModel(
                        currentActionScope = { scope },
                        actionServiceFactory = { api },
                        actionsOnly = true,
                    )
                }
                ChatScreen(viewModel = chatModel)
            }

            composeTestRule.onNodeWithTag("chat_bot_settings").performTouchInput { longClick() }
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val home = composeTestRule.onNodeWithText(context.getString(R.string.chat_session_go_home))
            val rename = composeTestRule.onNodeWithTag("session_action_rename")
            composeTestRule.waitUntil(5_000) {
                composeTestRule.onAllNodesWithTag("session_action_rename").fetchSemanticsNodes().isNotEmpty()
            }
            assertTrue(home.fetchSemanticsNode().boundsInRoot.top < rename.fetchSemanticsNode().boundsInRoot.top)
            home.performClick()
            composeTestRule.onNodeWithTag("session_action_menu").assertDoesNotExist()
            assertEquals(BotHomeScreen, stack.single())
            assertEquals(null, NavigationController.chatReturnScreen)
            verify(exactly = 0) { chatModel.createNewSession() }
        } finally {
            NavigationController.consumeChatReturnScreen()
            NavigationController.backStack = previousStack
        }
    }

    @Test
    fun titleMenu_ordersHomeThenHistoryBeforeSessionActions() {
        val scope = DataScope("local", "https://example.invalid", "work")
        val chat =
            ChatUiState(
                connectionStatus = ConnectionStatus.CONNECTED,
                isSessionReady = true,
                currentSessionId = "saved",
                messages = listOf(ChatMessage(role = MessageRole.USER, content = "Hello")),
            )
        val chatModel = chatViewModel(sendResult = false, uiState = chat)
        val api = mockk<HermesApiService>()
        coEvery { api.getSessionInfo("saved", "work") } returns Response.success(SessionInfo("saved", "Saved chat"))
        val previousStack = NavigationController.backStack
        val stack = NavBackStack<NavKey>(BotHomeScreen)
        try {
            stubChatAuthManager(scope)
            every { AuthManager.currentDataScope() } returns scope
            NavigationController.backStack = stack
            NavigationController.openChatSession("saved", scope = scope)
            NavigationController.consumePendingChatNavigation()
            composeTestRule.setContent {
                CompositionLocalProvider(LocalAppDesign provides AppDesign.ORBIT) {
                    viewModel(key = "chatSessionActions") {
                        SessionsViewModel(
                            currentActionScope = { scope },
                            actionServiceFactory = { api },
                            actionsOnly = true,
                        )
                    }
                    ChatScreen(viewModel = chatModel)
                }
            }

            composeTestRule.onNodeWithTag("chat_bot_settings").performTouchInput { longClick() }
            composeTestRule.waitUntil(5_000) {
                composeTestRule.onAllNodesWithTag("session_action_rename").fetchSemanticsNodes().isNotEmpty()
            }
            val home = composeTestRule.onNodeWithTag("chat_action_home").fetchSemanticsNode().boundsInRoot
            val history = composeTestRule.onNodeWithTag("chat_action_history").fetchSemanticsNode().boundsInRoot
            val groups = composeTestRule.onNodeWithTag("chat_action_groups").fetchSemanticsNode().boundsInRoot
            val rename = composeTestRule.onNodeWithTag("session_action_rename").fetchSemanticsNode().boundsInRoot
            assertTrue(home.top < history.top)
            assertTrue(history.top < groups.top)
            assertTrue(groups.top < rename.top)

            composeTestRule.onNodeWithTag("chat_action_chats").assertDoesNotExist()
            composeTestRule.onNodeWithTag("chat_action_history").performClick()
            composeTestRule.onNodeWithTag("session_action_menu").assertDoesNotExist()
            assertEquals(BotSettingsKey(scope.inMemoryKey(), BotSettingsPage.HISTORY), stack.last())
        } finally {
            NavigationController.consumeChatReturnScreen()
            NavigationController.backStack = previousStack
        }
    }

    @Test
    fun titleMenu_groupsOpensBotSettingsGroupsAndDismissesSheet() {
        val scope = DataScope("local", "https://example.invalid", "work")
        val chat =
            ChatUiState(
                connectionStatus = ConnectionStatus.CONNECTED,
                isSessionReady = true,
                currentSessionId = "saved",
                messages = listOf(ChatMessage(role = MessageRole.USER, content = "Hello")),
            )
        val chatModel = chatViewModel(sendResult = false, uiState = chat)
        val api = mockk<HermesApiService>()
        coEvery { api.getSessionInfo("saved", "work") } returns Response.success(SessionInfo("saved", "Saved chat"))
        val previousStack = NavigationController.backStack
        val stack = NavBackStack<NavKey>(BotHomeScreen)
        try {
            stubChatAuthManager(scope)
            every { AuthManager.currentDataScope() } returns scope
            NavigationController.backStack = stack
            NavigationController.openChatSession("saved", scope = scope)
            NavigationController.consumePendingChatNavigation()
            composeTestRule.setContent {
                CompositionLocalProvider(LocalAppDesign provides AppDesign.ORBIT) {
                    viewModel(key = "chatSessionActions") {
                        SessionsViewModel(
                            currentActionScope = { scope },
                            actionServiceFactory = { api },
                            actionsOnly = true,
                        )
                    }
                    ChatScreen(viewModel = chatModel)
                }
            }

            composeTestRule.onNodeWithTag("chat_bot_settings").performTouchInput { longClick() }
            composeTestRule.waitUntil(5_000) {
                composeTestRule.onAllNodesWithTag("session_action_rename").fetchSemanticsNodes().isNotEmpty()
            }
            composeTestRule.onNodeWithTag("chat_action_groups").performClick()
            composeTestRule.onNodeWithTag("session_action_menu").assertDoesNotExist()
            assertEquals(BotSettingsKey(scope.inMemoryKey(), BotSettingsPage.GROUPS), stack.last())
        } finally {
            NavigationController.consumeChatReturnScreen()
            NavigationController.backStack = previousStack
        }
    }

    @Test
    fun titleMenu_haloKeepsHistoryBeforeSessionActions() {
        val scope = DataScope("local", "https://example.invalid", "work")
        val chat =
            ChatUiState(
                connectionStatus = ConnectionStatus.CONNECTED,
                isSessionReady = true,
                currentSessionId = "saved",
                messages = listOf(ChatMessage(role = MessageRole.USER, content = "Hello")),
            )
        val chatModel = chatViewModel(sendResult = false, uiState = chat)
        val api = mockk<HermesApiService>()
        coEvery { api.getSessionInfo("saved", "work") } returns Response.success(SessionInfo("saved", "Saved chat"))
        val previousStack = NavigationController.backStack
        val stack = NavBackStack<NavKey>(BotHomeScreen)
        try {
            stubChatAuthManager(scope)
            NavigationController.backStack = stack
            NavigationController.openChatSession("saved", scope = scope)
            NavigationController.consumePendingChatNavigation()
            composeTestRule.setContent {
                CompositionLocalProvider(LocalAppDesign provides AppDesign.CLASSIC) {
                    viewModel(key = "chatSessionActions") {
                        SessionsViewModel(
                            currentActionScope = { scope },
                            actionServiceFactory = { api },
                            actionsOnly = true,
                        )
                    }
                    ChatScreen(viewModel = chatModel)
                }
            }

            composeTestRule.onNodeWithTag("chat_bot_settings").performTouchInput { longClick() }
            composeTestRule.waitUntil(5_000) {
                composeTestRule.onAllNodesWithTag("session_action_rename").fetchSemanticsNodes().isNotEmpty()
            }
            val home = composeTestRule.onNodeWithTag("chat_action_home").fetchSemanticsNode().boundsInRoot
            val history = composeTestRule.onNodeWithTag("chat_action_history").fetchSemanticsNode().boundsInRoot
            val groups = composeTestRule.onNodeWithTag("chat_action_groups").fetchSemanticsNode().boundsInRoot
            val rename = composeTestRule.onNodeWithTag("session_action_rename").fetchSemanticsNode().boundsInRoot
            assertTrue(home.top < history.top)
            assertTrue(history.top < groups.top)
            assertTrue(groups.top < rename.top)
        } finally {
            NavigationController.consumeChatReturnScreen()
            NavigationController.backStack = previousStack
        }
    }

    @Test
    fun classicChat_usesHaloHeaderWithManageAndNewChatButtons() {
        val scope = DataScope("local", "https://example.invalid", "work")
        val chat =
            ChatUiState(
                connectionStatus = ConnectionStatus.CONNECTED,
                isSessionReady = true,
                currentSessionId = "saved",
                messages = listOf(ChatMessage(role = MessageRole.USER, content = "Hello")),
            )
        val chatModel = chatViewModel(sendResult = false, uiState = chat)
        val api = mockk<HermesApiService>()
        coEvery { api.getSessionInfo("saved", "work") } returns Response.success(SessionInfo("saved", "Saved chat"))
        val previousStack = NavigationController.backStack
        val stack = NavBackStack<NavKey>(BotHomeScreen)
        try {
            stubChatAuthManager(scope)
            NavigationController.backStack = stack
            NavigationController.openChatSession("saved", scope = scope)
            NavigationController.consumePendingChatNavigation()
            composeTestRule.setContent {
                HermesControlTheme(appDesign = AppDesign.CLASSIC) {
                    viewModel(key = "chatSessionActions") {
                        SessionsViewModel(
                            currentActionScope = { scope },
                            actionServiceFactory = { api },
                            actionsOnly = true,
                        )
                    }
                    ChatScreen(viewModel = chatModel)
                }
            }

            composeTestRule.onNodeWithTag("chat_bot_settings").assertIsDisplayed()
            composeTestRule.onNodeWithTag("chat_action_chats").assertDoesNotExist()
            composeTestRule.onNodeWithTag("chat_new_chat_button").assertIsDisplayed().performClick()
            verify { chatModel.createNewSession() }

            composeTestRule.onNodeWithTag("chat_manage_button").assertIsDisplayed().performClick()
            composeTestRule.waitUntil(5_000) {
                composeTestRule.onAllNodesWithTag("session_action_rename").fetchSemanticsNodes().isNotEmpty()
            }
            composeTestRule.onNodeWithTag("chat_action_history").assertExists()
            composeTestRule.onNodeWithTag("chat_action_groups").assertExists()
            composeTestRule.onNodeWithTag("session_action_rename").assertExists()
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            composeTestRule.onNodeWithText(context.getString(R.string.sessions_action_archive)).assertExists()
            composeTestRule.onNodeWithTag("session_action_delete").assertExists()
        } finally {
            NavigationController.consumeChatReturnScreen()
            NavigationController.backStack = previousStack
        }
    }

    /**
     * AuthManager is a mockkObject in these tests. Background OkHttp calls from the chat screen
     * still reach its interceptors; stub every method they read so a late request cannot throw
     * MockKException on a worker thread and fail the test run.
     */
    private fun stubChatAuthManager(scope: DataScope) {
        every { AuthManager.dataScopeFlow } returns MutableStateFlow(scope)
        every { AuthManager.isRetiredTunnelUrl(any()) } returns false
        every { AuthManager.currentDataScope() } returns scope
        every { AuthManager.baseUrlFlow } returns MutableStateFlow(scope.baseUrl)
        every { AuthManager.getToken() } returns "test-token"
        every { AuthManager.isGatedMode() } returns false
        every { AuthManager.destructiveProfileId() } returns scope.activeProfileId
        every { AuthManager.endpoint() } returns ServerEndpoint.parseForBuild(scope.baseUrl)
        every { AuthManager.endpointForBuild() } returns ServerEndpoint.parseForBuild(scope.baseUrl)
    }

    private fun chatViewModel(
        sendResult: Boolean,
        uiState: ChatUiState =
            ChatUiState(
                connectionStatus = ConnectionStatus.CONNECTED,
                isSessionReady = true,
            ),
    ): ChatViewModel {
        val mockViewModel = mockk<ChatViewModel>(relaxed = true)
        every { mockViewModel.uiState } returns MutableStateFlow(uiState).asStateFlow()
        every { mockViewModel.streamingState } returns MutableStateFlow(StreamingState()).asStateFlow()
        every { mockViewModel.timelineState } returns MutableStateFlow(ChatTimelineState()).asStateFlow()
        every { mockViewModel.reloginState } returns MutableStateFlow(ReloginUiState()).asStateFlow()
        every { mockViewModel.transcriptState } returns
            MutableStateFlow(
                TranscriptUiState.resolve(uiState, ChatTimelineState(), StreamingState(), null, null),
            ).asStateFlow()
        every { mockViewModel.connectionOperationState } returns
            MutableStateFlow(ConnectionOperationUiState()).asStateFlow()
        every { mockViewModel.sessionControlState } returns
            MutableStateFlow(SessionControlUiState()).asStateFlow()
        every { mockViewModel.serverUpdate } returns
            HermesUpdateController(scope = CoroutineScope(Dispatchers.Main))
        every { mockViewModel.voiceLiveStatus } returns MutableStateFlow<VoiceLiveStatusResponse?>(null).asStateFlow()
        every { mockViewModel.voiceLiveState } returns MutableStateFlow(VoiceLiveUiState()).asStateFlow()
        every { mockViewModel.autoSpeakEvents } returns emptyFlow()
        every { mockViewModel.sendMessage(any()) } returns sendResult
        return mockViewModel
    }

    private class FakeKeyboardController : SoftwareKeyboardController {
        var hideCount = 0
            private set

        override fun show() = Unit

        override fun hide() {
            hideCount++
        }
    }
}
