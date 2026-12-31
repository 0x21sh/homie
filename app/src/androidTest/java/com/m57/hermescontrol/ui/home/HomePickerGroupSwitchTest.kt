package com.m57.hermescontrol.ui.home

import androidx.compose.ui.test.assertIsSelected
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
import com.m57.hermescontrol.BotHomeScreen
import com.m57.hermescontrol.ChatScreen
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
 * Fork (homie): the live call sits in the bot's long-press sheet and opens a new chat without the
 * group switch; Orbit's compose picker keeps the group switch and its form. Both paths stay apart.
 */
@RunWith(AndroidJUnit4::class)
class HomePickerGroupSwitchTest {
    @get:Rule
    val rule = createComposeRule()

    private val def = ProfileInfo(name = "default", is_default = true, display_name = "Zero")
    private val cody = ProfileInfo(name = "cody", display_name = "Cody")
    private val licht = ProfileInfo(name = "licht", display_name = "Licht")
    private val stack = NavBackStack<NavKey>(BotHomeScreen)
    private var prevActive: String? = null
    private var prevBaseUrl: String? = null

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

    /** Three bots on home: enough for the group switch wherever it is allowed. */
    private fun showHome(design: AppDesign = AppDesign.CLASSIC) {
        rule.waitUntil(TIMEOUT_MS) {
            AuthManager.currentDataScope().let { it != null && it == AuthManager.dataScopeFlow.value }
        }
        val state =
            BotsUiState(
                profiles = listOf(def, cody, licht),
                avatarResolved = setOf(def.name, cody.name, licht.name),
                connectionOwner = AuthManager.currentDataScope()!!.connectionOwner(),
                hostedCapabilities =
                    HostedCapabilities(
                        supported = true,
                        driver = true,
                        maxLogLimit = 100,
                        createSupported = true,
                    ),
            )
        val scope = AuthManager.currentDataScope()!!
        val bots =
            spyk(BotsViewModel(autoLoad = false)) {
                every { uiState } returns MutableStateFlow(state)
                every { loadBots(any()) } just runs
                coEvery { selectBot(any()) } returns scope
            }
        rule.setContent {
            HermesControlTheme(appDesign = design) {
                BotHome(viewModel = bots)
            }
        }
        rule.waitForIdle()
    }

    private fun openPicker(buttonTag: String) {
        rule.onNodeWithTag(buttonTag).performClick()
        rule.waitUntil(TIMEOUT_MS) {
            rule.onAllNodesWithTag("home_new_message_sheet").fetchSemanticsNodes().isNotEmpty()
        }
        rule.waitForIdle()
        rule.onNodeWithTag("home_new_message_sheet").assertExists()
    }

    @Test
    fun botContextMenu_offersTheLiveCall_withoutTheGroupSwitch() {
        showHome()
        val row = rule.onNode(hasText("Cody") and hasAnyAncestor(hasTestTag("home_bot_list")))
        row.performTouchInput { longClick() }
        rule.waitForIdle()
        rule.onNodeWithTag("home_bot_menu").assertExists()
        rule.onNodeWithTag("home_bot_menu_live_call").assertExists()
        // One entry, no extra open-chat button and no group switch inside the bot sheet.
        rule.onNodeWithTag("home_group_mode").assertDoesNotExist()
    }

    @Test
    fun penPicker_keepsGroupSwitch_andOpensTheGroupForm() {
        showHome(AppDesign.ORBIT)
        openPicker("orbit_new_message")
        rule.waitUntil(TIMEOUT_MS) {
            rule.onAllNodesWithTag("home_group_mode").fetchSemanticsNodes().isNotEmpty()
        }

        rule.onNodeWithTag("home_group_mode").performClick()
        rule.waitUntil(TIMEOUT_MS) {
            rule.onAllNodesWithTag("home_group_name").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithTag("home_group_name").assertExists()
    }

    @Test
    fun contextMenuLiveCall_startsALiveCallInANewChat() {
        showHome()
        val row = rule.onNode(hasText("Cody") and hasAnyAncestor(hasTestTag("home_bot_list")))
        row.performTouchInput { longClick() }
        rule.waitForIdle()
        rule.waitUntil(TIMEOUT_MS) {
            rule.onAllNodesWithTag("home_bot_menu_live_call").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithTag("home_bot_menu_live_call").performClick()
        rule.waitUntil(TIMEOUT_MS) { stack.lastOrNull() == ChatScreen }

        assertEquals(ChatScreen, stack.lastOrNull())
        assertTrue(NavigationController.pendingNewChatNavigation?.startLiveCall == true)
        assertFalse(ComposerFocusRequest.pending)
    }

    @Test
    fun contextMenuNewGroup_opensThePickerInGroupModeWithThePressedBot() {
        showHome()
        val row = rule.onNode(hasText("Cody") and hasAnyAncestor(hasTestTag("home_bot_list")))
        row.performTouchInput { longClick() }
        rule.waitForIdle()
        rule.waitUntil(TIMEOUT_MS) {
            rule.onAllNodesWithTag("home_bot_menu_new_group").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithTag("home_bot_menu_new_session").assertExists()
        rule.onNodeWithTag("home_bot_menu_live_call").assertExists()
        rule.onNodeWithTag("home_bot_menu_new_group").performClick()
        rule.waitUntil(TIMEOUT_MS) {
            rule.onAllNodesWithTag("home_new_message_sheet").fetchSemanticsNodes().isNotEmpty()
        }
        rule.waitForIdle()
        rule.onNodeWithTag("home_group_name").assertExists()
        rule.onNodeWithTag("home_new_message_bot_cody").assertIsSelected()
    }

    @Test
    fun penPicker_pick_opensTheChatWithFocusInTheComposer() {
        showHome(AppDesign.ORBIT)
        openPicker("orbit_new_message")

        rule.onNodeWithTag("home_new_message_bot_default").performClick()
        rule.waitForIdle()

        assertEquals(ChatScreen, stack.lastOrNull())
        assertEquals(false, NavigationController.pendingNewChatNavigation?.startLiveCall)
        assertTrue(ComposerFocusRequest.pending)
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
    }
}
