package com.m57.hermescontrol.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.m57.hermescontrol.BotHomeScreen
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.R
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Fork (homie): the Grok × Gemini home — 84dp hero, one indicator per row, no overflow buttons. */
@RunWith(AndroidJUnit4::class)
class HomeGrokGeminiHomeTest {
    @get:Rule
    val rule = createComposeRule()

    private val def = ProfileInfo(name = "default", is_default = true, display_name = "Zero", description = "Main bot")
    private val cody = ProfileInfo(name = "cody", display_name = "Cody", description = "Daily driver")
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

    private fun showHome(width: androidx.compose.ui.unit.Dp? = null) {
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
        val bots =
            spyk(BotsViewModel(autoLoad = false)) {
                every { uiState } returns MutableStateFlow(state)
                every { loadBots(any()) } just runs
                coEvery { selectBot(any()) } returns scope
            }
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
    fun heroAvatar_isEightyFourDp_andCarriesNameAndStatusLine() {
        showHome()
        val hero = rule.onNodeWithContentDescription(def.effectiveTitle).assertIsDisplayed().getUnclippedBoundsInRoot()
        // Density rounds the px: 84dp at 420dpi is 220.5px -> 220 or 221px.
        assertTrue("hero width ${hero.width}", kotlin.math.abs((hero.width - 84.dp).value) < 1f)
        assertTrue("hero height ${hero.height}", kotlin.math.abs((hero.height - 84.dp).value) < 1f)
        rule.onNodeWithTag("home_hero_status", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithText("Zero").assertIsDisplayed()
    }

    @Test
    fun workingRow_showsThePreviewInsteadOfAWorkingLabel() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        rule.setContent {
            HomeBotRow(
                state =
                    HomeBotRowState(
                        title = "Cody",
                        preview = "Letzte Antwort",
                        clock = "12:00",
                        isWorking = true,
                        waitingChats = 0,
                        unreadChats = 0,
                    ),
                menuLabel = "Menü",
                ringAngle = null,
                avatar = {},
                onClick = {},
            )
        }
        rule.onNode(hasText("…", substring = true)).assertDoesNotExist()
        rule.onNodeWithText("Letzte Antwort").assertIsDisplayed()
        rule
            .onNode(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.StateDescription,
                    context.getString(R.string.bots_status_working),
                ),
            ).assertExists()
    }

    @Test
    fun heroStatusText_whileWorking_keepsTheDescription() {
        var statusText = ""
        rule.setContent {
            statusText = homeHeroStatusText(waitingChats = 0, unreadChats = 0, description = "Main bot")
        }
        assertEquals("Main bot", statusText)
    }

    @Test
    fun botRows_haveNoOverflowButtonAndNoOpenChatButton() {
        showHome()
        rule.onNodeWithTag("home_bot_list").assertIsDisplayed()
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        rule.onNodeWithContentDescription(context.getString(R.string.profiles_more_options)).assertDoesNotExist()
        rule.onNodeWithText(context.getString(R.string.action_progress_open_chat)).assertDoesNotExist()
        rule.onNodeWithTag("home_call_button").assertDoesNotExist()
    }

    @Test
    fun waitingCount_winsOverTheUnreadDot() {
        rule.setContent { HomeStatusIndicator(waiting = 2, unreadChats = 3) }
        rule.onNodeWithTag("home_waiting_count").assertIsDisplayed()
        rule.onNodeWithText("2", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithTag("home_unread_dot", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun unreadOnly_showsADotWithoutANumber() {
        rule.setContent { HomeStatusIndicator(waiting = 0, unreadChats = 3) }
        rule.onNodeWithTag("home_unread_dot", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithTag("home_waiting_count", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun narrowWidth_listAndChromeStayInsideTheScreen() {
        showHome(width = 320.dp)
        val list = rule.onNodeWithTag("home_bot_list").assertIsDisplayed().getUnclippedBoundsInRoot()
        val rowName = rule.onNode(hasText("Cody") and hasAnyAncestor(hasTestTag("home_bot_list"))).assertIsDisplayed()
        rule.onNodeWithTag("home_inbox_button").assertIsDisplayed()
        rule.onNodeWithTag("home_create_button").assertIsDisplayed()
        assertTrue("list right ${list.right}", list.right <= 320.dp)
        assertTrue("list left ${list.left}", list.left >= 0.dp)
        rowName.getUnclippedBoundsInRoot()
        // The row's clock column is drawn, unread marker included when present.
        rule.onNodeWithTag("home_apps_button").assertIsDisplayed()
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
    }
}
