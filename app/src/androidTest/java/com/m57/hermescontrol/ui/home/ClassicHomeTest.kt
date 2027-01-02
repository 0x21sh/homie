package com.m57.hermescontrol.ui.home

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.m57.hermescontrol.BotHomeScreen
import com.m57.hermescontrol.ChatScreen
import com.m57.hermescontrol.GroupListKey
import com.m57.hermescontrol.HostedRoomsKey
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.data.ws.HostedCapabilities
import com.m57.hermescontrol.share.IncomingShare
import com.m57.hermescontrol.share.ShareInbox
import com.m57.hermescontrol.theme.AppDesign
import com.m57.hermescontrol.theme.HermesControlTheme
import com.m57.hermescontrol.ui.bots.BotsUiState
import com.m57.hermescontrol.ui.bots.BotsViewModel
import com.m57.hermescontrol.ui.bots.connectionOwner
import com.m57.hermescontrol.ui.common.ComposerFocusRequest
import io.mockk.coEvery
import io.mockk.coVerify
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
 * Fork (homie): classic home keeps the apps button on the left and the search field beside it, opens the
 * new-chat picker from its single right button (the pencil), and carries chat, call and new group chat in a bot's
 * long-press sheet.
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
        ShareInbox.clear()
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

    private fun string(id: Int): String = InstrumentationRegistry.getInstrumentation().targetContext.getString(id)

    private fun closeSearch(): String = string(R.string.chat_action_close_search)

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
    fun dock_showsTheSearchFieldBetweenAppsAndCompose() {
        showHome()

        rule.onNodeWithTag("home_apps_button").assertIsDisplayed()
        val search = rule.onNodeWithTag("home_chat_search").assertIsDisplayed().getUnclippedBoundsInRoot()
        val compose =
            rule
                .onNodeWithTag("home_compose_button")
                .assertIsDisplayed()
                .assertContentDescriptionEquals(string(R.string.home_new_message))
                .getUnclippedBoundsInRoot()
        val apps = rule.onNodeWithTag("home_apps_button").getUnclippedBoundsInRoot()
        rule.onNodeWithTag("home_call_button").assertDoesNotExist()
        rule.onNodeWithTag("home_activity_button").assertDoesNotExist()
        rule.onNodeWithTag("home_activity_badge", useUnmergedTree = true).assertDoesNotExist()
        assertTrue("search ${search.left} vs apps ${apps.right}", search.left > apps.right)
        assertTrue("search ${search.right} vs compose ${compose.left}", search.right < compose.left)
        val gaps = (search.left - apps.right) + (compose.left - search.right)
        assertTrue("field fills the space, gaps $gaps", gaps < 24.dp)
    }

    @Test
    fun appsDrawer_groupsTileOpensTheGroupsOverview() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        HomeAppsVisibilityStore.attach(
            object : HomeAppsVisibilityPersistence {
                override fun load(): Set<String>? = null

                override fun save(ids: Set<String>) = Unit
            },
        )
        try {
            showHome()
            rule.onNodeWithTag("home_apps_button").performClick()
            rule.waitUntil(TIMEOUT_MS) {
                rule.onAllNodesWithTag("home_apps_sheet").fetchSemanticsNodes().isNotEmpty()
            }
            rule
                .onNodeWithTag("home_apps_sheet")
                .performScrollToNode(hasTestTag("home_apps_group_list_title"))
            rule.onNodeWithTag("home_apps_group_list_title").performClick()
            rule.waitForIdle()
            val scope = AuthManager.currentDataScope()!!
            assertEquals(GroupListKey(scope.inMemoryKey()), stack.last())
        } finally {
            HomeAppsVisibilityStore.init(context)
        }
    }

    @Test
    fun search_centersThePlaceholderInTheField() {
        showHome()

        val field = rule.onNodeWithTag("home_chat_search").getUnclippedBoundsInRoot()
        val placeholder = rule.onNodeWithText(string(R.string.home_search), useUnmergedTree = true)
        val layouts = mutableListOf<TextLayoutResult>()
        placeholder.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val text = layouts.single()
        val glyphCenter = with(rule.density) { ((text.getLineLeft(0) + text.getLineRight(0)) / 2).toDp() }
        val offset = placeholder.getUnclippedBoundsInRoot().left + glyphCenter - (field.left + field.right) / 2
        assertTrue("placeholder is off center by $offset", offset > (-1).dp && offset < 1.dp)
    }

    @Test
    fun composeButton_listsTheBots_andAPickOpensANewChatWithTheComposerFocused() {
        showHome()
        rule.onNodeWithTag("home_compose_button").performClick()
        rule.waitUntil(TIMEOUT_MS) {
            rule.onAllNodesWithTag("home_new_message_sheet").fetchSemanticsNodes().isNotEmpty()
        }
        rule.waitForIdle()

        rule.onNodeWithTag("home_new_message_bot_default").assertExists()
        rule.onNodeWithTag("home_new_message_bot_licht").assertExists()
        rule.onNodeWithTag("home_new_message_bot_cody").performClick()
        rule.waitUntil(TIMEOUT_MS) { stack.lastOrNull() == ChatScreen }

        rule.onNodeWithTag("home_new_message_sheet").assertDoesNotExist()
        assertEquals(false, NavigationController.pendingNewChatNavigation?.startLiveCall)
        assertTrue(ComposerFocusRequest.pending)
        coVerify { bots.selectBot(cody) }
    }

    @Test
    fun search_typesInPlace_andTheClearButtonLeavesIt() {
        showHome()
        rule.onNodeWithContentDescription(closeSearch()).assertDoesNotExist()

        rule.onNodeWithTag("home_chat_search").performClick()
        rule.onNodeWithTag("home_chat_search").assertIsFocused().performTextInput("a")
        rule.onNodeWithTag("home_apps_button").assertIsDisplayed()
        rule.onNodeWithTag("home_compose_button").assertIsDisplayed()
        rule.onNodeWithTag("home_bot_list").assertDoesNotExist()

        rule.onNodeWithContentDescription(closeSearch()).performClick()
        rule.onNodeWithTag("home_chat_search").assertIsNotFocused()
        rule.onNodeWithTag("home_bot_list").assertIsDisplayed()
    }

    @Test
    fun search_backClearsTheQueryAndShowsTheBotsAgain() {
        showHome()
        rule.onNodeWithTag("home_chat_search").performClick()
        rule.onNodeWithTag("home_chat_search").performTextInput("a")

        Espresso.closeSoftKeyboard()
        Espresso.pressBack()
        rule.waitForIdle()

        rule.onNodeWithTag("home_chat_search").assertIsNotFocused()
        rule.onNodeWithContentDescription(closeSearch()).assertDoesNotExist()
        rule.onNodeWithTag("home_bot_list").assertIsDisplayed()
    }

    @Test
    fun search_staysHiddenWhileASharedItemWaitsForABot() {
        ShareInbox.offer(IncomingShare(text = "shared"))
        showHome()

        rule.onNodeWithTag("home_apps_button").assertIsDisplayed()
        rule.onNodeWithTag("home_chat_search").assertDoesNotExist()
        rule.onNodeWithTag("home_compose_button").assertDoesNotExist()
    }

    @Test
    fun botMenu_listsCallChatAndNewGroupFirst() {
        showHome()
        longPressRow("Cody")

        val chat = rule.onNodeWithTag("home_bot_menu_new_session").assertIsDisplayed().getUnclippedBoundsInRoot()
        val call = rule.onNodeWithTag("home_bot_menu_live_call").assertIsDisplayed().getUnclippedBoundsInRoot()
        val group = rule.onNodeWithTag("home_bot_menu_new_group").assertIsDisplayed().getUnclippedBoundsInRoot()
        val sessions = rule.onNodeWithTag("home_bot_menu_history").assertIsDisplayed().getUnclippedBoundsInRoot()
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
