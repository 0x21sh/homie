package com.m57.hermescontrol.ui.chat

import android.app.Application
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.local.HermesDatabase
import com.m57.hermescontrol.data.model.BusySendMode
import com.m57.hermescontrol.data.model.SessionInfo
import com.m57.hermescontrol.data.model.TtsMode
import com.m57.hermescontrol.data.model.VoiceInputMode
import com.m57.hermescontrol.data.remote.ApiClient
import com.m57.hermescontrol.data.session.ProfileSwitchCoordinator
import com.m57.hermescontrol.data.ws.ConnectionStatus
import com.m57.hermescontrol.data.ws.HermesWsClient
import com.m57.hermescontrol.data.ws.WsEvent
import com.m57.hermescontrol.data.ws.WsMethods
import com.m57.hermescontrol.ui.chat.fakes.FakeChatPersistenceRepository
import com.m57.hermescontrol.ui.chat.fakes.FakeSlashUsageStore
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SideChatStripViewModelTest {
    private val testDispatcher = StandardTestDispatcher()
    private val mockEventsFlow = MutableSharedFlow<WsEvent>(extraBufferCapacity = 64)
    private val mockConnectionStatus = MutableStateFlow(ConnectionStatus.DISCONNECTED)
    private lateinit var app: Application
    private lateinit var fakeRepo: FakeChatPersistenceRepository
    private var reqCount = 0
    private var sessionCreateRequestId: String? = null
    private val sent = mutableListOf<Pair<String, Map<String, Any>>>()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        reqCount = 0
        sessionCreateRequestId = null
        sent.clear()

        mockkStatic(android.util.Log::class)
        every { android.util.Log.d(any(), any()) } returns 0
        every { android.util.Log.i(any(), any()) } returns 0
        every { android.util.Log.w(any(), any<String>()) } returns 0
        every { android.util.Log.e(any(), any(), any()) } returns 0

        mockkObject(AuthManager)
        every { AuthManager.getPinnedModels() } returns emptyList()
        every { AuthManager.dataScopeFlow } returns MutableStateFlow<DataScope?>(null)
        every { AuthManager.activeProfileId } returns MutableStateFlow<String?>(null)
        every { AuthManager.currentDataScope() } returns null
        every { AuthManager.getToken() } returns "test-token"
        every { AuthManager.getBaseUrl() } returns "http://test.local/"
        every { AuthManager.getSelectedProfileId() } returns null
        every { AuthManager.getBusySendMode() } returns BusySendMode.CORRECT
        every { AuthManager.getVoiceInputMode() } returns VoiceInputMode.GATEWAY
        every { AuthManager.getTtsMode() } returns TtsMode.GATEWAY
        every { AuthManager.isAutoSpeakRepliesEnabled() } returns false
        every { AuthManager.isTypingEffectEnabled() } returns true
        every { AuthManager.isPromptSuggestionsEnabled() } returns true
        every { AuthManager.getTypingEffectDelayMs() } returns 30
        every { AuthManager.isMessageStatsEnabled() } returns false
        every { AuthManager.isUserMessageTokensEnabled() } returns true
        every { AuthManager.isAssistantMessageTokensEnabled() } returns true
        every { AuthManager.isTokensPerSecondEnabled() } returns true
        every { AuthManager.isModelProviderShown() } returns false
        every { AuthManager.isGroupConsecutiveTools() } returns false
        every { AuthManager.isCompactChatActivityEnabled() } returns false
        every { AuthManager.isAutoReconnect() } returns false
        every { AuthManager.isRestoreLastSession() } returns false
        every { AuthManager.getLastOpenedSessionId() } returns null
        every { AuthManager.setLastOpenedSessionId(any()) } returns Unit
        every { AuthManager.clearLastOpenedSessionId() } returns Unit

        mockkObject(HermesWsClient)
        every { HermesWsClient.events } returns mockEventsFlow
        every { HermesWsClient.connectionStatus } returns mockConnectionStatus
        every { HermesWsClient.connect() } answers {
            mockConnectionStatus.value = ConnectionStatus.CONNECTING
        }
        every { HermesWsClient.disconnect() } returns Unit

        every { HermesWsClient.send(any(), any(), any()) } answers {
            reqCount++
            val id = "req-id-$reqCount"
            val method = arg<String>(0)
            sent += method to arg<Map<String, Any>>(1)
            if (method == WsMethods.SESSION_CREATE) {
                sessionCreateRequestId = id
            }
            arg<((String) -> Unit)?>(2)?.invoke(id)
            id
        }
        every { HermesWsClient.sendMessage(any(), any(), any(), any()) } answers {
            reqCount++
            val id = "req-msg-$reqCount"
            arg<((String) -> Unit)?>(2)?.invoke(id)
            id
        }
        every { HermesWsClient.request(any(), any(), any()) } answers {
            HermesWsClient.send(arg(0), arg(1)) {}
            CompletableDeferred<Any?>(Unit)
        }

        mockkObject(ApiClient)
        coEvery { ApiClient.hermesApi.getModelInfo() } returns retrofit2.Response.success(mockk(relaxed = true))
        coEvery { ApiClient.hermesApi.getProfiles() } returns
            retrofit2.Response.success(
                com.m57.hermescontrol.data.model
                    .ProfilesResponse(emptyList()),
            )

        mockkObject(HermesDatabase)
        mockkObject(ProfileSwitchCoordinator)
        every { ProfileSwitchCoordinator.switched } returns MutableSharedFlow<String>()
        every { ProfileSwitchCoordinator.connectionSwitched } returns MutableSharedFlow<String>()

        app = mockk(relaxed = true)
        every { app.getString(any()) } returns "Side-Chat"
        fakeRepo = FakeChatPersistenceRepository()
        mockConnectionStatus.value = ConnectionStatus.DISCONNECTED
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        unmockkAll()
    }

    private suspend fun TestScope.createViewModelWithSession(
        runtimeId: String = "runtime-123",
        storageId: String = "history-456",
        sessionSource: MutableList<SessionInfo>? = null,
        deletedIds: MutableList<String>? = null,
    ): ChatViewModel {
        val vm =
            ChatViewModel(
                app,
                startCleanup = false,
                repo = fakeRepo,
                slashUsageStore = FakeSlashUsageStore(),
                searchDispatcher = testDispatcher,
                ioDispatcher = testDispatcher,
                historyDispatcher = testDispatcher,
                sendStore = ChatSendStore(),
                sideChatsLoader = sessionSource?.let { source -> { source.toList() } },
                sideChatDeleter =
                    deletedIds?.let { ids ->
                        { id ->
                            ids += id
                            sessionSource?.removeAll { it.id == id }
                        }
                    },
            )
        advanceUntilIdle()
        mockConnectionStatus.value = ConnectionStatus.CONNECTED
        mockEventsFlow.emit(WsEvent.GatewayReady(null))
        advanceUntilIdle()
        vm.mintDraftSession()
        advanceUntilIdle()
        val createRequestId = requireNotNull(sessionCreateRequestId) { "session.create was not sent" }
        mockEventsFlow.emit(
            WsEvent.RpcResult(
                createRequestId,
                mapOf("session_id" to runtimeId, "stored_session_id" to storageId),
            ),
        )
        advanceUntilIdle()
        return vm
    }

    private fun sideChat(
        id: String,
        title: String,
        active: Double,
    ): SessionInfo =
        SessionInfo(
            id = id,
            title = title,
            parent_session_id = "history-456",
            branchedFrom = "history-456",
            last_active = active,
        )

    private fun mainSession(): SessionInfo = SessionInfo(id = "history-456", title = "Alfred", last_active = 10.0)

    @Test
    fun `createSideChat branches the live session and switches into the stored child`() =
        runTest {
            val vm = createViewModelWithSession(runtimeId = "runtime-123", storageId = "history-456")
            sent.clear()

            vm.createSideChat()
            advanceUntilIdle()

            val (method, params) = sent.single { it.first == WsMethods.SESSION_BRANCH_WHOLE }
            assertEquals("session.branch_whole", method)
            assertEquals(kotlinx.serialization.json.JsonPrimitive("runtime-123"), params["session_id"])
            assertEquals(kotlinx.serialization.json.JsonPrimitive("Side-Chat 1"), params["name"])
            assertTrue(vm.uiState.value.sideChats.isCreating)

            mockEventsFlow.emit(
                WsEvent.RpcResult(
                    "req-id-$reqCount",
                    mapOf(
                        "session_id" to "runtime-side-1",
                        "stored_session_id" to "side-1",
                        "branched_session_id" to "side-1",
                        "title" to "Side-Chat 1",
                    ),
                ),
            )
            advanceUntilIdle()

            assertEquals("side-1", vm.uiState.value.currentSessionId)
            assertFalse(vm.uiState.value.sideChats.isCreating)
        }

    @Test
    fun `createSideChat picks the next unused side chat name`() =
        runTest {
            val source = mutableListOf(mainSession(), sideChat("side-1", "Side-Chat 1", 20.0))
            val vm = createViewModelWithSession(sessionSource = source)
            vm.refreshSideChats()
            advanceUntilIdle()
            assertEquals(
                listOf("side-1"),
                vm.uiState.value.sideChats.sideChats
                    .map { it.id },
            )
            sent.clear()

            vm.createSideChat()
            advanceUntilIdle()

            val (_, params) = sent.single { it.first == WsMethods.SESSION_BRANCH_WHOLE }
            assertEquals(kotlinx.serialization.json.JsonPrimitive("runtime-123"), params["session_id"])
            assertEquals(kotlinx.serialization.json.JsonPrimitive("Side-Chat 2"), params["name"])
        }

    @Test
    fun `refreshSideChats shows up to three branch children and blocks a fourth`() =
        runTest {
            val source =
                mutableListOf(
                    mainSession(),
                    sideChat("side-1", "Steuer 2025", 20.0),
                    sideChat("side-2", "Reise März", 30.0),
                    sideChat("side-3", "Haus", 40.0),
                    sideChat("side-4", "Alt", 5.0),
                )
            val vm = createViewModelWithSession(sessionSource = source)
            vm.refreshSideChats()
            advanceUntilIdle()

            val tabs = vm.uiState.value.sideChats
            assertEquals("history-456", tabs.rootSessionId)
            assertEquals(listOf("side-3", "side-2", "side-1"), tabs.sideChats.map { it.id })
            assertTrue(tabs.isFull)

            sent.clear()
            vm.createSideChat()
            advanceUntilIdle()
            assertTrue(sent.none { it.first == WsMethods.SESSION_BRANCH_WHOLE })
        }

    @Test
    fun `removeSideChat deletes the session and drops it from the strip`() =
        runTest {
            val deleted = mutableListOf<String>()
            val source =
                mutableListOf(
                    mainSession(),
                    sideChat("side-1", "Steuer 2025", 20.0),
                    sideChat("side-2", "Reise März", 30.0),
                )
            val vm = createViewModelWithSession(sessionSource = source, deletedIds = deleted)
            vm.refreshSideChats()
            advanceUntilIdle()
            assertEquals(2, vm.uiState.value.sideChats.sideChats.size)

            vm.removeSideChat("side-1")
            advanceUntilIdle()

            assertEquals(listOf("side-1"), deleted)
            assertEquals(
                listOf("side-2"),
                vm.uiState.value.sideChats.sideChats
                    .map { it.id },
            )
            assertEquals("history-456", vm.uiState.value.currentSessionId)
        }

    @Test
    fun `removeSideChat switches to the main chat when the open side chat is removed`() =
        runTest {
            val deleted = mutableListOf<String>()
            val source =
                mutableListOf(mainSession(), sideChat("side-1", "Steuer 2025", 20.0))
            val vm = createViewModelWithSession(sessionSource = source, deletedIds = deleted)
            vm.switchSession("side-1")
            advanceUntilIdle()
            assertEquals("side-1", vm.uiState.value.currentSessionId)

            vm.removeSideChat("side-1")
            advanceUntilIdle()

            assertEquals(listOf("side-1"), deleted)
            assertEquals("history-456", vm.uiState.value.currentSessionId)
            assertTrue(
                vm.uiState.value.sideChats.sideChats
                    .isEmpty(),
            )
        }
}
