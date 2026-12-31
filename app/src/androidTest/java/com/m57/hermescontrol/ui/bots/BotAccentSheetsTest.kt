package com.m57.hermescontrol.ui.bots

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.requestFocus
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.MediumTest
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.theme.HermesControlTheme
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Fork (homie): the accent colour the create and edit sheets hand over for saving. */
@RunWith(AndroidJUnit4::class)
@MediumTest
class BotAccentSheetsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var color: String? = null

    @Test
    fun newBotGetsTheDefaultAccentWhenNoneIsPicked() {
        openCreate()
        create()
        assertEquals("#314B92", color)
    }

    @Test
    fun newBotKeepsAPickedSwatch() {
        openCreate()
        compose.onNodeWithTag("bot_color_#0D9488").performScrollTo().performClick()
        create()
        assertEquals("#0D9488", color)
    }

    @Test
    fun newBotKeepsATypedHexCode() {
        openCreate()
        typeHex("#3366cc")
        create()
        assertEquals("#3366CC", color)
    }

    @Test
    fun editingABotWithoutAColourStartsAtTheDefault() {
        openEdit(ProfileInfo(name = "scout"))
        save()
        assertEquals("#314B92", color)
    }

    @Test
    fun aTypedHexCodeReplacesTheDefault() {
        openEdit(botWith("#314B92"))
        typeHex("#3366CC")
        save()
        assertEquals("#3366CC", color)
    }

    @Test
    fun aStoredColourSurvivesAnUnrelatedEdit() {
        openEdit(botWith("#FF8800"))
        compose.onNodeWithTag("bot_color_hex").performScrollTo().assertIsDisplayed()
        save()
        assertEquals("#FF8800", color)
    }

    private fun botWith(hex: String) =
        ProfileInfo(
            name = "scout",
            ui_meta = mapOf("hermes-bots" to buildJsonObject { putJsonObject("avatar") { put("color", hex) } }),
        )

    private fun openCreate() =
        compose.setContent {
            HermesControlTheme {
                CreateBotDialog(
                    state = BotsUiState(isLoading = false),
                    onDismiss = {},
                    onCreate = { _, _, _, picked, _, _ -> color = picked },
                )
            }
        }

    private fun openEdit(bot: ProfileInfo) =
        compose.setContent {
            HermesControlTheme {
                EditBotBottomSheet(
                    bot = bot,
                    state = BotsUiState(isLoading = false),
                    onDismiss = {},
                    onSave = { _, _, picked, _, _ -> color = picked },
                    onDelete = {},
                    onChangeIcon = {},
                )
            }
        }

    private fun typeHex(hex: String) {
        compose.onNodeWithTag("bot_color_custom").performScrollTo().performClick()
        compose.onNodeWithTag("bot_color_hex").performScrollTo().requestFocus()
        compose.onNodeWithTag("bot_color_hex").performTextReplacement(hex)
    }

    private fun create() {
        compose.onNodeWithText(string(R.string.bots_create_name_label)).performScrollTo().performTextInput("scout")
        submit(R.string.bots_create_button)
    }

    private fun save() {
        submit(R.string.bots_edit_save)
    }

    /**
     * #138: a touch click is lost when the keyboard insets arrive after the scroll and leave the button
     * below the window, so trigger the click action itself.
     */
    private fun submit(label: Int) {
        compose.onNodeWithText(string(label)).assertIsEnabled().performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    private fun string(id: Int) = compose.activity.getString(id)
}
