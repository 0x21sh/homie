package com.m57.hermescontrol.ui.home

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.m57.hermescontrol.BotHomeScreen
import com.m57.hermescontrol.ChatScreen
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.data.model.SessionInfo
import com.m57.hermescontrol.data.model.SessionListResponse
import com.m57.hermescontrol.data.remote.ApiClient
import com.m57.hermescontrol.data.remote.HermesApiService
import com.m57.hermescontrol.ui.bots.BotsUiState
import com.m57.hermescontrol.ui.bots.BotsViewModel
import com.m57.hermescontrol.ui.bots.connectionOwner
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.runs
import io.mockk.spyk
import io.mockk.unmockkObject
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import retrofit2.Response

/** Fork (homie): the big default bot opens the same long-press sheet as the bot rows; a tap still opens its chat. */
@RunWith(AndroidJUnit4::class)
class HomeHeroLongPressTest {
    @get:Rule
    val rule = createComposeRule()

    private val def = ProfileInfo(name = "default", is_default = true)
    private val cody = ProfileInfo(name = "cody")
    private val api = mockk<HermesApiService>(relaxed = true)
    private val stack = NavBackStack<NavKey>(BotHomeScreen)
    private var prevActive: String? = null
    private var prevBaseUrl: String? = null
    private lateinit var bots: BotsViewModel

    @Before
    fun setUp() {
        prevActive = AuthManager.activeProfileId.value
        prevBaseUrl = AuthManager.getBaseUrl()
        // Not setBaseUrlForTest: the unread poll needs the stored scope and the scope flow to agree.
        AuthManager.setBaseUrl("https://e2e.invalid")
        AuthManager.setActiveProfileId(null)
        mockkObject(ApiClient)
        every { ApiClient.hermesApi } returns api
        serveUnread(emptyMap())
        NavigationController.backStack = stack
    }

    @After
    fun tearDown() {
        NavigationController.backStack = null
        unmockkObject(ApiClient)
        AuthManager.setBaseUrl(prevBaseUrl.orEmpty())
        AuthManager.setActiveProfileId(prevActive)
    }

    private fun serveUnread(chats: Map<String, String>) {
        coEvery { api.getSessions(any(), any(), any(), any(), any(), any(), any(), any()) } answers {
            val now = System.currentTimeMillis() / 1000.0
            val rows =
                listOfNotNull(chats[arg<String?>(7)]).map {
                    SessionInfo(
                        id = it,
                        message_count = 4,
                        started_at = now - 900,
                        last_active = now - 600,
                        last_read_at = now - 5000,
                        unread = true,
                    )
                }
            Response.success(SessionListResponse(rows, total = rows.size))
        }
        coEvery { api.setSessionRead(any(), any(), any()) } returns Response.success(Unit)
    }

    /** No icon and no photo, but the lookup is done: the hero shows the stock logo. */
    private fun showHome() {
        rule.waitUntil(TIMEOUT_MS) {
            AuthManager.currentDataScope().let { it != null && it == AuthManager.dataScopeFlow.value }
        }
        val scope = AuthManager.currentDataScope()!!
        val state =
            BotsUiState(
                profiles = listOf(def, cody),
                avatarResolved = setOf(def.name, cody.name),
                connectionOwner = scope.connectionOwner(),
            )
        bots =
            spyk(BotsViewModel(autoLoad = false)) {
                every { uiState } returns MutableStateFlow(state)
                every { loadBots(any()) } just runs
                every { togglePinned(any()) } just runs
                coEvery { selectBot(any()) } returns scope
            }
        rule.setContent { BotHome(viewModel = bots) }
        rule.waitForIdle()
    }

    private fun hero() = rule.onNodeWithContentDescription(def.effectiveTitle)

    @Test
    fun longPress_opensTheBotSheet_withoutOpeningTheChat() {
        showHome()
        hero().performTouchInput { longClick() }
        rule.onNodeWithTag("home_bot_menu").assertIsDisplayed()
        rule.onNodeWithTag("home_bot_menu_mark_all_read").assertIsNotEnabled()
        assertEquals(listOf<NavKey>(BotHomeScreen), stack.toList())

        rule.onNodeWithTag("home_bot_menu_pin").performClick()
        rule.waitForIdle()
        verify(exactly = 1) { bots.togglePinned(def.name) }
        rule.onNodeWithTag("home_bot_menu").assertDoesNotExist()
    }

    @Test
    fun tap_opensTheChat_withoutTheSheet() {
        showHome()
        hero().performClick()
        rule.waitForIdle()
        assertEquals(ChatScreen, stack.last())
        rule.onNodeWithTag("home_bot_menu").assertDoesNotExist()
    }

    @Test
    fun markAllRead_isEnabledWithUnreadChats_andMarksOnlyTheDefaultBot() {
        serveUnread(mapOf(def.name to "hero-chat", cody.name to "cody-chat"))
        showHome()
        rule.waitUntil(TIMEOUT_MS) {
            hero()
                .fetchSemanticsNode()
                .config
                .contains(SemanticsProperties.StateDescription)
        }
        hero().performTouchInput { longClick() }
        rule.onNodeWithTag("home_bot_menu_mark_all_read").assertIsEnabled().performClick()
        coVerify(timeout = TIMEOUT_MS) { api.setSessionRead("hero-chat", any(), any()) }
        coVerify(exactly = 0) { api.setSessionRead("cody-chat", any(), any()) }
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
    }
}
