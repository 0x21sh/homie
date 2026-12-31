package com.m57.hermescontrol.ui.home

import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.theme.HermesControlTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Fork (homie): the bot picker hides its group switch when the caller only starts a live call
 * (`allowGroupChat = false`); the pencil path keeps the switch and the group form.
 */
@RunWith(AndroidJUnit4::class)
@Config(application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeNewMessageSheetTest {
    @get:Rule
    val rule = createComposeRule()

    private val def = ProfileInfo(name = "default", is_default = true, display_name = "Zero")
    private val cody = ProfileInfo(name = "cody", display_name = "Cody")
    private val licht = ProfileInfo(name = "licht", display_name = "Licht")

    private fun showSheet(
        profiles: List<ProfileInfo> = listOf(def, cody, licht),
        allowGroupChat: Boolean = true,
        initialGroupMode: Boolean = false,
        initialSelection: Set<String> = emptySet(),
    ) {
        rule.setContent {
            HermesControlTheme {
                HomeNewMessageSheet(
                    profiles = profiles,
                    avatarFor = { null },
                    iconFor = { null },
                    onPick = {},
                    onDismiss = {},
                    allowGroupChat = allowGroupChat,
                    initialGroupMode = initialGroupMode,
                    initialSelection = initialSelection,
                )
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun callPicker_offersNoGroupSwitch_evenWithSeveralBots() {
        showSheet(allowGroupChat = false)

        rule.onNodeWithTag("home_new_message_sheet").assertExists()
        rule.onNodeWithTag("home_new_message_bot_cody").assertExists()
        rule.onNodeWithTag("home_group_mode").assertDoesNotExist()
    }

    @Test
    fun penPicker_keepsTheGroupSwitch_andTheGroupForm() {
        showSheet(allowGroupChat = true)

        rule.onNodeWithTag("home_group_mode").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("home_group_name").assertExists()
    }

    @Test
    fun penPicker_withASingleBot_stillHasNoGroupSwitch() {
        showSheet(profiles = listOf(def), allowGroupChat = true)

        rule.onNodeWithTag("home_group_mode").assertDoesNotExist()
    }

    @Test
    fun groupStart_opensTheGroupFormWithThePressedBotSelected() {
        showSheet(initialGroupMode = true, initialSelection = setOf("cody"))

        rule.onNodeWithTag("home_group_name").assertExists()
        rule.onNodeWithTag("home_new_message_bot_cody").assertIsSelected()
        rule.onNodeWithTag("home_new_message_bot_licht").assertIsNotSelected()
    }

    @Test
    fun defaultPicker_startsWithoutPreselection() {
        showSheet()

        rule.onNodeWithTag("home_group_name").assertDoesNotExist()
        rule.onNodeWithTag("home_group_mode").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("home_new_message_bot_cody").assertIsNotSelected()
    }
}
