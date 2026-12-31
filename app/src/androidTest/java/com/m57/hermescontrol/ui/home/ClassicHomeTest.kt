package com.m57.hermescontrol.ui.home

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.m57.hermescontrol.ActivityScreen
import com.m57.hermescontrol.BotHomeScreen
import com.m57.hermescontrol.ChatScreen
import com.m57.hermescontrol.HostedRoomsKey
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.data.ws.HostedCapabilities
import com.m57.hermescontrol.theme.AppDesign
import com.m57.hermescontrol.theme.HermesControlTheme
import com.m57.hermescontrol.ui.bots.BotsUiState
import com.m57.hermescontrol.ui.bots.BotsViewModel
import com.m57.hermescontrol.ui.bots.connectionOwner
import com.m57.hermescontrol.ui.common.ComposerFocusRequest
import io.mockk.coEvery
import io.mockk.every
import io.mockk.just
import io.mockk.runs
import io.mockk.spyk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Fork (homie): classic home keeps the apps and search buttons on the left, opens the activity feed
 * from its single right button, and carries chat, call and new group chat in a bot's long-press sheet.
 */
@RunWith(AndroidJUnit4::class)
class ClassicHomeTest {
    @get:Rule
    val rule = createComposeRule()

    private val def = ProfileInfo(name = "default", is_default = true, display_name = "Zero")
    private val cody = ProfileInfo(name = "cody", display_name = "Cody")
    private val licht = ProfileInfo(name = "licht", display_name = "Licht")
    private val stack = NavBackStack<NavKey>(BotHomeScreen)
    private var prevActive: String? = null
    private var prevBaseUrl: String? = null
    private lateinit var bots: BotsViewModel

    @Before
    fun setUp() {
        prevActive = AuthManager.activeProfileId.value
        prevBaseUrl = AuthManager.getBaseUrl()
        AuthManager.setBaseUrl("https://e2e.invalid")
        AuthManager.setActiveProfileId(null)
        NavigationController.backStack = stack
        NavigationController.consumePendingNewChatNavigation()
        ComposerFocusRequest.clear()
    }

    @After
    fun tearDown() {
        NavigationController.backStack = null
        NavigationController.consumePendingNewChatNavigation()
        ComposerFocusRequest.clear()
        AuthManager.setBaseUrl(prevBaseUrl.orEmpty())
        AuthManager.setActiveProfileId(prevActive)
    }

    private fun showHome(canCreateRooms: Boolean = true) {
        rule.waitUntil(TIMEOUT_MS) {
            AuthManager.currentDataScope().let { it != null && it == AuthManager.dataScopeFlow.value }
        }
        val scope = AuthManager.currentDataScope()!!
        val state =
            BotsUiState(
                profiles = listOf(def, cody, licht),
                avatarResolved = setOf(def.name, cody.name, licht.name),
                connectionOwner = scope.connectionOwner(),
                hostedCapabilities =
                    HostedCapabilities(
                        supported = true,
                        driver = true,
                        maxLogLimit = 100,
                        createSupported = canCreateRooms,
                    ),
            )
        bots =
            spyk(BotsViewModel(autoLoad = false)) {
                every { uiState } returns MutableStateFlow(state)
                every { loadBots(any()) } just runs
                every { refreshHostedRooms() } just runs
                coEvery { selectBot(any()) } returns scope
                every {
                    createHostedRoom(any(), any(), any(), any(), any())
                } answers { arg<(String?) -> Unit>(4).invoke("room-1") }
            }
        rule.setContent {
            HermesControlTheme(appDesign = AppDesign.CLASSIC) {
                ClassicBotHome(viewModel = bots)
            }
        }
        rule.waitForIdle()
    }

    private fun longPressRow(title: String) {
        rule
            .onNode(hasText(title) and hasAnyAncestor(hasTestTag("home_bot_list")))
            .performTouchInput { longClick() }
        rule.waitUntil(TIMEOUT_MS) {
            rule.onAllNodesWithTag("home_bot_menu").fetchSemanticsNodes().isNotEmpty()
        }
        rule.waitForIdle()
    }

    @Test
    fun dock_keepsAppsAndSearch_andShowsOneActivityButtonOnTheRight() {
        showHome()

        rule.onNodeWithTag("home_apps_button").assertIsDisplayed()
        rule.onNodeWithTag("home_search_button").assertIsDisplayed()
        val activity = rule.onNodeWithTag("home_activity_button").assertIsDisplayed().getUnclippedBoundsInRoot()
        val apps = rule.onNodeWithTag("home_apps_button").getUnclippedBoundsInRoot()
        rule.onNodeWithTag("home_call_button").assertDoesNotExist()
        rule.onNodeWithTag("home_new_message").assertDoesNotExist()
        assertTrue("activity right ${activity.right} vs apps left ${apps.left}", activity.left > apps.right)

        rule.onNodeWithTag("home_activity_button").performClick()
        rule.waitForIdle()
        assertEquals(ActivityScreen, stack.lastOrNull())
        assertEquals(BotHomeScreen, stack.firstOrNull())
    }

    @Test
    fun botMenu_listsCallChatAndNewGroupFirst() {
        showHome()
        longPressRow("Cody")

        val chat = rule.onNodeWithTag("home_bot_menu_new_session").assertIsDisplayed().getUnclippedBoundsInRoot()
        val call = rule.onNodeWithTag("home_bot_menu_live_call").assertIsDisplayed().getUnclippedBoundsInRoot()
        val group = rule.onNodeWithTag("home_bot_menu_new_group").assertIsDisplayed().getUnclippedBoundsInRoot()
        val sessions = rule.onNodeWithTag("home_bot_menu_sessions").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue("call ${call.top} vs chat ${chat.top}", call.top < chat.top)
        assertTrue("chat ${chat.top} vs group ${group.top}", chat.top < group.top)
        assertTrue("group ${group.top} vs sessions ${sessions.top}", group.top < sessions.top)
    }

    @Test
    fun botMenu_newGroupEntryStaysHiddenWithoutHostedRooms() {
        showHome(canCreateRooms = false)
        longPressRow("Cody")

        rule.onNodeWithTag("home_bot_menu_new_session").assertIsDisplayed()
        rule.onNodeWithTag("home_bot_menu_live_call").assertIsDisplayed()
        rule.onNodeWithTag("home_bot_menu_new_group").assertDoesNotExist()
    }

    @Test
    fun botMenu_chatOpensANewChat() {
        showHome()
        longPressRow("Cody")
        rule.onNodeWithTag("home_bot_menu_new_session").performClick()
        rule.waitUntil(TIMEOUT_MS) { stack.lastOrNull() == ChatScreen }

        assertEquals(ChatScreen, stack.lastOrNull())
        assertEquals(false, NavigationController.pendingNewChatNavigation?.startLiveCall)
    }

    @Test
    fun botMenu_callStartsTheLiveCall() {
        showHome()
        longPressRow("Cody")
        rule.onNodeWithTag("home_bot_menu_live_call").performClick()
        rule.waitUntil(TIMEOUT_MS) { stack.lastOrNull() == ChatScreen }

        assertEquals(ChatScreen, stack.lastOrNull())
        assertTrue(NavigationController.pendingNewChatNavigation?.startLiveCall == true)
        assertFalse(ComposerFocusRequest.pending)
    }

    @Test
    fun botMenu_newGroupOpensThePickerInGroupModeWithThePressedBot_andCreatesTheRoom() {
        showHome()
        longPressRow("Cody")
        rule.onNodeWithTag("home_bot_menu_new_group").performClick()
        rule.waitUntil(TIMEOUT_MS) {
            rule.onAllNodesWithTag("home_new_message_sheet").fetchSemanticsNodes().isNotEmpty()
        }
        rule.waitForIdle()

        rule.onNodeWithTag("home_group_name").assertExists()
        rule.onNodeWithTag("home_new_message_bot_cody").assertIsSelected()
        rule.onNodeWithTag("home_new_message_bot_licht").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("home_group_create").assertIsEnabled().performClick()
        rule.waitForIdle()

        verify {
            bots.createHostedRoom(
                any(),
                match { it.containsAll(listOf("cody", "licht")) },
                any(),
                any(),
                any(),
            )
        }
        rule.waitForIdle()
        assertEquals(HostedRoomsKey(roomId = "room-1"), stack.lastOrNull())
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
    }
}
