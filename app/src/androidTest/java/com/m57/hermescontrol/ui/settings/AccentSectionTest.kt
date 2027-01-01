package com.m57.hermescontrol.ui.settings

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.MediumTest
import com.m57.hermescontrol.R
import com.m57.hermescontrol.theme.AppDesign
import com.m57.hermescontrol.theme.HermesControlTheme
import com.m57.hermescontrol.ui.settings.components.AccentSection
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Fork (homie): typing an own code for the global accent (#146). */
@RunWith(AndroidJUnit4::class)
@MediumTest
class AccentSectionTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun aTypedHexCodeBecomesTheAccent() {
        var accent by mutableStateOf<String?>(null)
        compose.setContent {
            HermesControlTheme(accentHex = accent) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    AccentSection(accentHex = accent, onAccentChange = { accent = it })
                }
            }
        }

        compose.onNodeWithTag("accent_custom").performScrollTo().performClick()
        compose.onNodeWithTag("bot_color_hex").performScrollTo().requestFocus()
        compose.onNodeWithTag("bot_color_hex").performTextReplacement("#3366cc")

        compose.runOnIdle { assertEquals("#3366CC", accent) }
        compose.onNodeWithTag("settings_accent_hex").assertTextEquals("#3366CC")
    }

    @Test
    fun customChatTextUpdatesTheAccentBubblePreview() {
        var userBubbleText by mutableStateOf<String?>(null)
        val label = compose.activity.getString(R.string.settings_user_bubble_text_preview)
        compose.setContent {
            HermesControlTheme(appDesign = AppDesign.CLASSIC, userBubbleTextHex = userBubbleText) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    AccentSection(
                        accentHex = null,
                        onAccentChange = {},
                        onUserBubbleTextChange = { userBubbleText = it },
                    )
                }
            }
        }

        val preview = compose.onNodeWithText(label)

        fun previewTextColor(): Color {
            val layouts = mutableListOf<TextLayoutResult>()
            preview.performScrollTo().performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            return layouts
                .single()
                .layoutInput.style.color
        }

        val auto = previewTextColor()
        compose.onNodeWithTag("user_bubble_text_custom").performScrollTo().performClick()
        compose.onNodeWithTag("bot_color_hex").performScrollTo().requestFocus()
        compose.onNodeWithTag("bot_color_hex").performTextReplacement("#dcaacc")
        assertEquals(Color(0xFFDCAACC), previewTextColor())

        compose
            .onNodeWithTag("user_bubble_text_auto")
            .performScrollTo()
            .performClick()
            .assertIsSelected()
        assertEquals(auto, previewTextColor())
    }
}
