package com.m57.hermescontrol.ui.home

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.ui.bots.BotsUiState
import com.m57.hermescontrol.ui.bots.BotsViewModel
import com.m57.hermescontrol.ui.model.ModelProfileSelector
import com.m57.hermescontrol.ui.profiles.AgentSwitcherViewModel
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Fork (homie): E2E-ish chain for the top-left profile picker with faked server state. */
@RunWith(AndroidJUnit4::class)
class HomeProfileSwitchE2ETest {
    @get:org.junit.Rule
    val rule = createComposeRule()

    private val def = ProfileInfo(name = "default", is_default = true)
    private val cody = ProfileInfo(name = "cody")
    private var prevActive: String? = null

    @Before
    fun setUp() {
        prevActive = AuthManager.activeProfileId.value
        AuthManager.setBaseUrlForTest("https://e2e.invalid")
        AuthManager.setActiveProfileId(null)
    }

    @After
    fun tearDown() {
        AuthManager.setActiveProfileId(prevActive)
    }

    private fun menuItem(t: String) = rule.onAllNodes(hasText(t) and hasAnyAncestor(isPopup()))[0]

    @Test
    fun profileChain_switchesEverywhere_andBackToDefault() {
        val bots =
            mockk<BotsViewModel>(relaxed = true) {
                every { uiState } returns MutableStateFlow(BotsUiState(profiles = listOf(def, cody)))
                every { petPickerState } returns MutableStateFlow(mockk(relaxed = true))
                coEvery { selectBot(any()) } answers {
                    AuthManager.setActiveProfileId(firstArg<ProfileInfo>().name)
                    AuthManager.dataScopeFlow.value ?: DataScope("default", "https://e2e.invalid", firstArg<ProfileInfo>().name)
                }
            }
        val switcher =
            mockk<AgentSwitcherViewModel>(relaxed = true) {
                every { agentProfiles } returns MutableStateFlow(listOf(def, cody))
                every { agentSwitchLoading } returns MutableStateFlow(false)
                every { switchError } returns MutableStateFlow(null)
            }
        rule.setContent {
            Column {
                BotHome(viewModel = bots)
                ModelProfileSelector(switcherViewModel = switcher)
            }
        }
        // 1: initial default; header menu marks default active (click on it must not switch).
        rule.waitForIdle()
        assertEquals("default", AuthManager.dataScopeFlow.value?.activeProfileId)
        rule.onNodeWithTag("home_profile_start").assertIsDisplayed().performClick()
        menuItem("cody").assertIsDisplayed()
        menuItem("@default").assertIsDisplayed()
        // 2: pick cody -> global scope switches immediately.
        menuItem("cody").performClick()
        rule.waitForIdle()
        coVerify(exactly = 1) { bots.selectBot(cody) }
        assertEquals("cody", AuthManager.dataScopeFlow.value?.activeProfileId)
        // header now reflects cody: re-selecting cody in its menu is a no-op.
        rule.onNodeWithTag("home_profile_start").performClick()
        menuItem("cody").performClick()
        rule.waitForIdle()
        coVerify(exactly = 1) { bots.selectBot(cody) }
        // 4: models header follows the scope.
        rule.onNodeWithTag("model_profile_name", useUnmergedTree = true).assertExists()
        // 7: big center icon is still the default bot.
        rule.onNodeWithContentDescription(def.effectiveTitle).assertExists()
        // 6: back to default.
        rule.onNodeWithTag("home_profile_start").performClick()
        menuItem("@default").performClick()
        rule.waitForIdle()
        coVerify(exactly = 1) { bots.selectBot(def) }
        assertEquals("default", AuthManager.dataScopeFlow.value?.activeProfileId)
        rule.onNodeWithContentDescription(def.effectiveTitle).assertExists()
    }
}
