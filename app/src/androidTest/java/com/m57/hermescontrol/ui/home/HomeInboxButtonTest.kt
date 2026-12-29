package com.m57.hermescontrol.ui.home

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertLeftPositionInRootIsEqualTo
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.m57.hermescontrol.BotHomeScreen
import com.m57.hermescontrol.InboxOverviewScreen
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.data.ws.CronInboxProfile
import com.m57.hermescontrol.data.ws.HomeCronInboxStore
import com.m57.hermescontrol.theme.HermesControlTheme
import com.m57.hermescontrol.theme.ThemePreference
import com.m57.hermescontrol.ui.bots.BotsUiState
import com.m57.hermescontrol.ui.bots.BotsViewModel
import com.m57.hermescontrol.ui.bots.connectionOwner
import com.m57.hermescontrol.ui.inbox.InboxOverviewContent
import io.mockk.every
import io.mockk.just
import io.mockk.runs
import io.mockk.spyk
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Fork (homie): the inbox button is the first thing on home; unread shows as a dot, never as a number. */
@RunWith(AndroidJUnit4::class)
class HomeInboxButtonTest {
    @get:Rule
    val rule = createComposeRule()

    private val def = ProfileInfo(name = "default", is_default = true)
    private val cody = ProfileInfo(name = "cody")
    private val licht = ProfileInfo(name = "licht")
    private val stack = NavBackStack<NavKey>(BotHomeScreen)
    private var prevActive: String? = null
    private var prevBaseUrl: String? = null
    private var primary = Color.Unspecified

    @Before
    fun setUp() {
        prevActive = AuthManager.activeProfileId.value
        prevBaseUrl = AuthManager.getBaseUrl()
        AuthManager.setBaseUrl("https://e2e.invalid")
        AuthManager.setActiveProfileId(null)
        NavigationController.backStack = stack
    }

    @After
    fun tearDown() {
        publishUnread(0)
        NavigationController.backStack = null
        AuthManager.setBaseUrl(prevBaseUrl.orEmpty())
        AuthManager.setActiveProfileId(prevActive)
    }

    /** Unread messages of the profile that is not active. */
    private fun publishUnread(count: Int) {
        val owner = AuthManager.currentDataScope()?.connectionOwner() ?: return
        HomeCronInboxStore.publish(
            owner,
            listOf(CronInboxProfile(def.name, def.effectiveTitle), CronInboxProfile(cody.name, "cody", count))
                .plus(CronInboxProfile(licht.name, "licht")),
        )
    }

    private fun showHome(codyUnread: Int) = show(codyUnread) { BotHome(viewModel = it) }

    /** [cody] is hidden on home; the inbox has to report it all the same. */
    private fun show(
        codyUnread: Int,
        theme: ThemePreference = ThemePreference.DARK,
        content: @Composable (BotsViewModel) -> Unit,
    ) {
        rule.waitUntil(TIMEOUT_MS) {
            AuthManager.currentDataScope().let { it != null && it == AuthManager.dataScopeFlow.value }
        }
        publishUnread(codyUnread)
        val state =
            BotsUiState(
                profiles = listOf(def, cody, licht),
                hiddenProfiles = setOf(cody.name),
                avatarResolved = setOf(def.name, cody.name, licht.name),
                connectionOwner = AuthManager.currentDataScope()!!.connectionOwner(),
            )
        val bots =
            spyk(BotsViewModel(autoLoad = false)) {
                every { uiState } returns MutableStateFlow(state)
                every { loadBots(any()) } just runs
            }
        rule.setContent {
            HermesControlTheme(themePreference = theme) {
                primary = MaterialTheme.colorScheme.primary
                content(bots)
            }
        }
        rule.waitForIdle()
    }

    private fun assertDotHasUnreadColour() {
        val dot = rule.onNodeWithTag("home_inbox_dot", useUnmergedTree = true).assertIsDisplayed()
        val pixels = dot.captureToImage().toPixelMap()
        assertEquals(primary.toArgb(), pixels[pixels.width / 2, pixels.height / 2].toArgb())
    }

    @Test
    fun inboxButton_sitsAtTheLeftEdge_andOpensTheOverview() {
        showHome(codyUnread = 0)
        // 16 dp is the padding of the header row: nothing stands before the button.
        rule.onNodeWithTag("home_inbox_button").assertIsDisplayed().assertLeftPositionInRootIsEqualTo(16.dp)
        rule.onNodeWithTag("home_inbox_button").performClick()
        rule.waitForIdle()
        assertEquals(InboxOverviewScreen, stack.last())
    }

    @Test
    fun longPressOnInboxButton_opensMarkAllAsRead() {
        showHome(codyUnread = 1)
        rule.onNodeWithTag("home_inbox_button").performTouchInput { longClick() }
        rule.waitForIdle()
        rule.onNodeWithTag("home_inbox_menu_mark_all_read").assertIsDisplayed()
    }

    @Test
    fun unreadInAnyProfile_showsADotWithoutANumber_untilItIsRead() {
        showHome(codyUnread = 120)
        assertDotHasUnreadColour()
        rule.onNodeWithText("120", useUnmergedTree = true).assertDoesNotExist()
        rule.onNodeWithText("99+", useUnmergedTree = true).assertDoesNotExist()

        publishUnread(0)
        rule.waitForIdle()
        rule.onNodeWithTag("home_inbox_dot", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun homeDot_hasTheUnreadColour_inTheLightTheme() {
        show(codyUnread = 1, theme = ThemePreference.LIGHT) { BotHome(viewModel = it) }
        assertDotHasUnreadColour()
    }

    @Test
    fun overview_marksOnlyTheProfileWithUnreadMessages_evenAHiddenOne() {
        show(codyUnread = 2) { InboxOverviewContent(viewModel = it) }
        // Only one dot exists on the page, and it sits in the row of the hidden profile.
        assertDotHasUnreadColour()
        val inCodysRow = hasTestTag("home_inbox_dot") and hasAnyAncestor(hasTestTag("inbox_profile_cody"))
        rule.onNode(inCodysRow, useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithTag("inbox_profile_default").assertIsDisplayed()
        rule.onNodeWithTag("inbox_profile_licht").assertIsDisplayed()

        publishUnread(0)
        rule.waitForIdle()
        rule.onNodeWithTag("home_inbox_dot", useUnmergedTree = true).assertDoesNotExist()
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
    }
}
