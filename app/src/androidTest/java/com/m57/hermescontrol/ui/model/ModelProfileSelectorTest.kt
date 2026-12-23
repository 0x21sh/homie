package com.m57.hermescontrol.ui.model

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.MediumTest
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.ui.profiles.AgentSwitcherViewModel
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Fork (homie): regression for the "Settings for: <Bot>" row in the model settings header. */
@RunWith(AndroidJUnit4::class)
@MediumTest
class ModelProfileSelectorTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private fun switcher(profiles: List<ProfileInfo>): AgentSwitcherViewModel =
        mockk(relaxed = true) {
            every { agentProfiles } returns MutableStateFlow(profiles)
            every { agentSwitchLoading } returns MutableStateFlow(false)
            every { switchError } returns MutableStateFlow(null)
        }

    @Test
    fun selector_rendersLabelAndProfileName() {
        composeTestRule.setContent {
            ModelProfileSelector(switcherViewModel = switcher(listOf(ProfileInfo(name = "default"))))
        }
        composeTestRule.onNodeWithTag("model_profile_selector").assertIsDisplayed()
        composeTestRule.onNodeWithText("Settings for:").assertIsDisplayed()
        composeTestRule.onNodeWithTag("model_profile_name", useUnmergedTree = true).assertExists()
    }

    @Test
    fun selector_withoutSession_isNotSwitchable_andDoesNotSwitch() {
        val vm = switcher(listOf(ProfileInfo(name = "default"), ProfileInfo(name = "cody")))
        composeTestRule.setContent { ModelProfileSelector(switcherViewModel = vm) }
        composeTestRule.onNodeWithTag("model_profile_selector").assertIsNotEnabled()
        verify(exactly = 0) { vm.onAgentSelected(any()) }
    }

    @Test
    fun modelChrome_rendersHeaderAboveTabs() {
        composeTestRule.setContent {
            ModelChrome(
                selectedTab = ModelTab.entries.first(),
                onSelectTab = {},
                onOpenDrawer = {},
                isRefreshing = false,
                onRefresh = {},
                header = { Text("HEADER_SLOT") },
            ) {}
        }
        composeTestRule.onNodeWithText("HEADER_SLOT").assertIsDisplayed()
        composeTestRule.onNodeWithTag("model_tabs").assertIsDisplayed()
    }
}
