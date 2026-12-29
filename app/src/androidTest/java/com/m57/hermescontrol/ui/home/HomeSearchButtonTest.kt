package com.m57.hermescontrol.ui.home

import android.content.Context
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
import com.m57.hermescontrol.data.ws.HostedRoom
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Fork (homie): the magnifier in the bottom-left corner opens the home chat search. */
@RunWith(AndroidJUnit4::class)
class HomeSearchButtonTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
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
        HomeLayoutStore.init(context)
        NavigationController.backStack = stack
    }

    @After
    fun tearDown() {
        NavigationController.backStack = null
        AuthManager.setBaseUrl(prevBaseUrl.orEmpty())
        AuthManager.setActiveProfileId(prevActive)
    }

    private fun showHome() {
        rule.waitUntil(TIMEOUT_MS) {
            AuthManager.currentDataScope().let { it != null && it == AuthManager.dataScopeFlow.value }
        }
        val scope = AuthManager.currentDataScope()!!
        val state =
            BotsUiState(
                profiles = listOf(cody, def),
                avatarResolved = setOf(def.name, cody.name),
                hostedRooms = listOf(HostedRoom(roomId = "r1", name = "Team")),
                connectionOwner = scope.connectionOwner(),
            )
        val bots =
            spyk(BotsViewModel(autoLoad = false)) {
                every { uiState } returns MutableStateFlow(state)
                every { loadBots(any()) } just runs
                every { refreshHostedRooms() } just runs
                coEvery { selectBot(any()) } returns scope
            }
        rule.setContent { BotHome(viewModel = bots) }
        rule.waitForIdle()
    }

    @Test
    fun magnifier_sitsBesideTheAppsButton_inTheSameSize() {
        showHome()
        rule.onNodeWithTag("home_chat_search").assertDoesNotExist()
        val apps = rule.onNodeWithTag("home_apps_button").assertIsDisplayed().getUnclippedBoundsInRoot()
        val search = rule.onNodeWithTag("home_search_button").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertEquals(48.dp, apps.width)
        assertEquals(apps.width, search.width)
        assertEquals(apps.height, search.height)
        assertEquals(apps.top, search.top)
        assertTrue("search left ${search.left} apps right ${apps.right}", search.left >= apps.right)
        assertTrue("gap ${search.left - apps.right}", search.left - apps.right <= 16.dp)
    }

    @Test
    fun magnifierTapped_opensTheSearchField_andCloseLeavesIt() {
        showHome()
        rule.onNodeWithTag("home_search_button").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("home_chat_search").assertIsDisplayed()
        rule.onNodeWithTag("home_search_button").assertDoesNotExist()

        rule.onNodeWithTag("home_chat_search").performTextInput("h")
        rule.waitForIdle()
        rule.onNodeWithTag("home_search_close").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("home_chat_search").assertDoesNotExist()
        rule.onNodeWithTag("home_search_button").assertIsDisplayed()
        rule.onNodeWithTag("home_apps_button").assertIsDisplayed()
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
    }
}
