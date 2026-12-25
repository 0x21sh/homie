package com.m57.hermescontrol.ui.home

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertLeftPositionInRootIsEqualTo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
import com.m57.hermescontrol.ui.bots.BotsUiState
import com.m57.hermescontrol.ui.bots.BotsViewModel
import com.m57.hermescontrol.ui.bots.connectionOwner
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
            listOf(CronInboxProfile(def.name, def.effectiveTitle), CronInboxProfile(cody.name, "cody", count)),
        )
    }

    private fun showHome(codyUnread: Int) {
        rule.waitUntil(TIMEOUT_MS) {
            AuthManager.currentDataScope().let { it != null && it == AuthManager.dataScopeFlow.value }
        }
        publishUnread(codyUnread)
        val state =
            BotsUiState(
                profiles = listOf(def, cody),
                avatarResolved = setOf(def.name, cody.name),
                connectionOwner = AuthManager.currentDataScope()!!.connectionOwner(),
            )
        val bots =
            spyk(BotsViewModel(autoLoad = false)) {
                every { uiState } returns MutableStateFlow(state)
                every { loadBots(any()) } just runs
            }
        rule.setContent { BotHome(viewModel = bots) }
        rule.waitForIdle()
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
    fun unreadInAnyProfile_showsADotWithoutANumber_untilItIsRead() {
        showHome(codyUnread = 120)
        rule.onNodeWithTag("home_inbox_dot", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithText("120", useUnmergedTree = true).assertDoesNotExist()
        rule.onNodeWithText("99+", useUnmergedTree = true).assertDoesNotExist()

        publishUnread(0)
        rule.waitForIdle()
        rule.onNodeWithTag("home_inbox_dot", useUnmergedTree = true).assertDoesNotExist()
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
    }
}
