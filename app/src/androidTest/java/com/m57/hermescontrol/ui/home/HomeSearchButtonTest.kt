package com.m57.hermescontrol.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.m57.hermescontrol.BotHomeScreen
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.HomeLayoutStore
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.ui.bots.BotsUiState
import com.m57.hermescontrol.ui.bots.BotsViewModel
import com.m57.hermescontrol.ui.bots.connectionOwner
import io.mockk.coEvery
import io.mockk.every
import io.mockk.just
import io.mockk.runs
import io.mockk.spyk
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Fork (homie): the grok × gemini dock — apps pill, always visible search pill and compose pill. */
@RunWith(AndroidJUnit4::class)
class HomeSearchButtonTest {
    @get:Rule
    val rule = createComposeRule()

    private val def = ProfileInfo(name = "default", is_default = true, display_name = "Zero")
    private val cody = ProfileInfo(name = "cody", display_name = "Cody")
    private val stack = NavBackStack<NavKey>(BotHomeScreen)
    private var prevActive: String? = null
    private var prevBaseUrl: String? = null

    @Before
    fun setUp() {
        prevActive = AuthManager.activeProfileId.value
        prevBaseUrl = AuthManager.getBaseUrl()
        AuthManager.setBaseUrl("https://e2e.invalid")
        AuthManager.setActiveProfileId(null)
        HomeLayoutStore.init(ApplicationProvider.getApplicationContext())
        NavigationController.backStack = stack
    }

    @After
    fun tearDown() {
        NavigationController.backStack = null
        AuthManager.setBaseUrl(prevBaseUrl.orEmpty())
        AuthManager.setActiveProfileId(prevActive)
    }

    private fun bots(): BotsViewModel {
        rule.waitUntil(TIMEOUT_MS) {
            AuthManager.currentDataScope().let { it != null && it == AuthManager.dataScopeFlow.value }
        }
        val scope = AuthManager.currentDataScope()!!
        val state =
            BotsUiState(
                profiles = listOf(cody, def),
                avatarResolved = setOf(def.name, cody.name),
                connectionOwner = scope.connectionOwner(),
            )
        return spyk(BotsViewModel(autoLoad = false)) {
            every { uiState } returns MutableStateFlow(state)
            every { loadBots(any()) } just runs
            coEvery { selectBot(any()) } returns scope
        }
    }

    private fun showHome(width: androidx.compose.ui.unit.Dp? = null) {
        val bots = bots()
        rule.setContent {
            if (width == null) {
                BotHome(viewModel = bots)
            } else {
                Box(Modifier.size(width = width, height = 640.dp)) {
                    BotHome(viewModel = bots)
                }
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun dock_showsAppsSearchPillAndComposeInOneRow() {
        showHome()
        val apps = rule.onNodeWithTag("home_apps_button").assertIsDisplayed().getUnclippedBoundsInRoot()
        val pill = rule.onNodeWithTag("home_dock_search").assertIsDisplayed().getUnclippedBoundsInRoot()
        val compose = rule.onNodeWithTag("home_new_message").assertIsDisplayed().getUnclippedBoundsInRoot()
        rule.onNodeWithTag("home_chat_search").assertIsDisplayed()

        assertTrue("apps width ${apps.width}", apps.width == 48.dp && apps.height == 48.dp)
        assertTrue("compose width ${compose.width}", compose.width == 48.dp && compose.height == 48.dp)
        assertTrue("search pill left ${pill.left}", pill.left >= apps.right)
        assertTrue("compose left ${compose.left}", compose.left >= pill.right)
        assertTrue(
            "rows differ: ${apps.top} vs ${pill.top} vs ${compose.top}",
            apps.top == pill.top && pill.top == compose.top,
        )
    }

    @Test
    fun searchingInThePill_showsTheClearAction_andClearingLeavesTheSearchField() {
        showHome()
        rule.onNodeWithTag("home_search_clear").assertDoesNotExist()
        rule.onNodeWithTag("home_chat_search").performTextInput("h")
        rule.waitForIdle()
        rule.onNodeWithTag("home_search_clear").assertIsDisplayed().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("home_search_clear").assertDoesNotExist()
        rule.onNodeWithTag("home_chat_search").assertIsDisplayed()
        rule.onNodeWithTag("home_apps_button").assertIsDisplayed()
        rule.onNodeWithTag("home_new_message").assertIsDisplayed()
    }

    @Test
    fun narrowWidth_dockStaysInBoundsAndNothingOverlaps() {
        showHome(width = 320.dp)
        val apps = rule.onNodeWithTag("home_apps_button").assertIsDisplayed().getUnclippedBoundsInRoot()
        val pill = rule.onNodeWithTag("home_dock_search").assertIsDisplayed().getUnclippedBoundsInRoot()
        val compose = rule.onNodeWithTag("home_new_message").assertIsDisplayed().getUnclippedBoundsInRoot()

        assertTrue("apps left ${apps.left}", apps.left >= 0.dp)
        assertTrue("pill overlaps apps: ${pill.left} < ${apps.right}", pill.left >= apps.right)
        assertTrue("compose overlaps pill: ${compose.left} < ${pill.right}", compose.left >= pill.right)
        assertTrue("compose right ${compose.right}", compose.right <= 320.dp)
        assertTrue("search pill too narrow ${pill.width}", pill.width >= 120.dp)
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
    }
}
