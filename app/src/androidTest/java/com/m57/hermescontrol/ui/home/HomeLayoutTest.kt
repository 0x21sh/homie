package com.m57.hermescontrol.ui.home

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.m57.hermescontrol.BotHomeScreen
import com.m57.hermescontrol.ChatScreen
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.HomeLayout
import com.m57.hermescontrol.data.local.HomeLayoutStore
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.data.ws.HostedRoom
import com.m57.hermescontrol.theme.AppDesign
import com.m57.hermescontrol.theme.LocalAppDesign
import com.m57.hermescontrol.ui.bots.BotsUiState
import com.m57.hermescontrol.ui.bots.BotsViewModel
import com.m57.hermescontrol.ui.bots.connectionOwner
import com.m57.hermescontrol.ui.settings.components.HomeLayoutSetting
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

/** Fork (homie): the home screen layout choice, from the setting to the arrangement of the bots. */
@RunWith(AndroidJUnit4::class)
class HomeLayoutTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val def = ProfileInfo(name = "default", is_default = true, display_name = "Zero")
    private val cody = ProfileInfo(name = "cody", display_name = "Cody")
    private val stack = NavBackStack<NavKey>(BotHomeScreen)
    private var prevActive: String? = null
    private var prevBaseUrl: String? = null
    private var prevLayout = HomeLayout.NORMAL

    @Before
    fun setUp() {
        prevActive = AuthManager.activeProfileId.value
        prevBaseUrl = AuthManager.getBaseUrl()
        AuthManager.setBaseUrl("https://e2e.invalid")
        AuthManager.setActiveProfileId(null)
        HomeLayoutStore.init(context)
        prevLayout = HomeLayoutStore.layout.value
        NavigationController.backStack = stack
    }

    @After
    fun tearDown() {
        NavigationController.backStack = null
        HomeLayoutStore.setLayout(prevLayout)
        AuthManager.setBaseUrl(prevBaseUrl.orEmpty())
        AuthManager.setActiveProfileId(prevActive)
    }

    private fun showHome(design: AppDesign = AppDesign.DEFAULT) {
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
        rule.setContent {
            CompositionLocalProvider(LocalAppDesign provides design) {
                BotHome(viewModel = bots)
            }
        }
        rule.waitForIdle()
    }

    private fun listHeading() =
        rule.onNode(
            hasAnyAncestor(hasTestTag("home_bot_list")) and
                SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading),
        )

    private fun row(title: String): SemanticsNodeInteraction =
        rule.onNode(hasText(title) and hasAnyAncestor(hasTestTag("home_bot_list")))

    private fun hero() = rule.onNodeWithTag("home_hero_status", useUnmergedTree = true)

    @Test
    fun normal_keepsTheDefaultBotOutOfTheList() {
        HomeLayoutStore.setLayout(HomeLayout.NORMAL)
        showHome()
        hero().assertExists()
        row("Zero").assertDoesNotExist()
        row("Cody").assertIsDisplayed()
        listHeading().assertDoesNotExist()
    }

    @Test
    fun minimal_listsTheDefaultBotFirst_andTheGroupsBelowTheBots() {
        HomeLayoutStore.setLayout(HomeLayout.MINIMAL)
        showHome()
        hero().assertDoesNotExist()
        listHeading().assertDoesNotExist()
        val first = row("Zero").assertIsDisplayed().getUnclippedBoundsInRoot()
        val second = row("Cody").assertIsDisplayed().getUnclippedBoundsInRoot()
        val groups = rule.onNodeWithTag("home_groups").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(first.bottom <= second.top)
        assertTrue(second.bottom <= groups.top)

        row("Zero").performTouchInput { longClick() }
        rule.onNodeWithTag("home_bot_menu").assertIsDisplayed()
    }

    @Test
    fun minimal_orbitShowsNoHeadingButKeepsTheComposeEntry() {
        HomeLayoutStore.setLayout(HomeLayout.MINIMAL)
        showHome(design = AppDesign.ORBIT)
        listHeading().assertDoesNotExist()
        rule.onNodeWithTag("orbit_new_message").assertIsDisplayed()
        row("Zero").assertIsDisplayed()
        row("Cody").assertIsDisplayed()
    }

    @Test
    fun minimal_keepsTheListClearOfTheTopButtons() {
        HomeLayoutStore.setLayout(HomeLayout.MINIMAL)
        showHome()
        val button =
            rule.onNodeWithContentDescription(context.getString(R.string.bots_action_create)).getUnclippedBoundsInRoot()
        val list = rule.onNodeWithTag("home_bot_list").getUnclippedBoundsInRoot()
        val gap = list.top - button.bottom
        assertTrue("gap $gap", gap >= 20.dp && gap <= 28.dp)
    }

    @Test
    fun minimal_tapOnTheDefaultBotOpensItsChat() {
        HomeLayoutStore.setLayout(HomeLayout.MINIMAL)
        showHome()
        row("Zero").performClick()
        rule.waitForIdle()
        assertEquals(ChatScreen, stack.last())
    }

    @Test
    fun setting_storesTheChoiceAcrossARestart() {
        HomeLayoutStore.setLayout(HomeLayout.NORMAL)
        rule.setContent { HomeLayoutSetting(index = 0, count = 1) }
        rule.onNodeWithText(context.getString(R.string.homie_home_layout_normal)).assertIsSelected()
        rule.onNodeWithText(context.getString(R.string.homie_home_layout_minimal)).performClick()
        rule.onNodeWithText(context.getString(R.string.homie_home_layout_minimal)).assertIsSelected()

        HomeLayoutStore.resetForTest()
        assertEquals(HomeLayout.NORMAL, HomeLayoutStore.layout.value)
        HomeLayoutStore.init(context)
        assertEquals(HomeLayout.MINIMAL, HomeLayoutStore.layout.value)
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
    }
}
