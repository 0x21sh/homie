package com.m57.hermescontrol.ui.chat

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.m57.hermescontrol.theme.AppDesign
import com.m57.hermescontrol.theme.HaloPalette
import com.m57.hermescontrol.theme.HermesControlTheme
import com.m57.hermescontrol.theme.ThemePreference
import com.m57.hermescontrol.theme.onAccentColor
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class, qualifiers = "w360dp-h640dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class UserBubbleAccentTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun ownBubbleIsFilledWithTheGlobalAccent() {
        compose.setContent {
            HermesControlTheme(
                themePreference = ThemePreference.DARK,
                appDesign = AppDesign.CLASSIC,
                accentHex = "#DC2626",
            ) {
                UserBubble(message = ChatMessage(role = MessageRole.USER, content = "Hallo"))
            }
        }

        val pixels = compose.onNodeWithTag("chat_bubble_user").captureToImage().toPixelMap()
        // Inside the left padding, clear of the text and the rounded corners.
        assertEquals(Color(0xFFDC2626), pixels[8, pixels.height / 2])
    }

    @Test
    fun customFillChangesTheBubbleAndItsAutoInkIndependentlyOfTheAccent() {
        var palette by mutableStateOf(HaloPalette())
        var primary = Color.Unspecified
        compose.setContent {
            HermesControlTheme(
                themePreference = ThemePreference.DARK,
                appDesign = AppDesign.CLASSIC,
                accentHex = "#8AB4F8",
                haloPalette = palette,
            ) {
                primary = MaterialTheme.colorScheme.primary
                UserBubble(message = ChatMessage(role = MessageRole.USER, content = "Hallo"))
            }
        }

        compose.runOnIdle { palette = HaloPalette(userBackground = Color.Black) }
        val pixels = compose.onNodeWithTag("chat_bubble_user").captureToImage().toPixelMap()
        assertEquals(Color.Black, pixels[8, pixels.height / 2])
        assertEquals(onAccentColor(Color.Black), messageTextColor())
        assertEquals(Color(0xFF8AB4F8), primary)
    }

    @Test
    fun customTextColorOnlyAppliesToOwnHaloMessageText() {
        var design by mutableStateOf(AppDesign.CLASSIC)
        var overrideHex by mutableStateOf<String?>(null)
        var onPrimary = Color.Unspecified
        compose.setContent {
            HermesControlTheme(
                themePreference = ThemePreference.DARK,
                appDesign = design,
                accentHex = "#DC2626",
                userBubbleTextHex = overrideHex,
            ) {
                onPrimary = MaterialTheme.colorScheme.onPrimary
                UserBubble(message = ChatMessage(role = MessageRole.USER, content = "Hallo"))
            }
        }

        val auto = messageTextColor()
        assertEquals(onPrimary, auto)
        compose.runOnIdle { overrideHex = "#DC2626" }
        assertEquals(Color(0xFFDC2626), messageTextColor())
        assertEquals(auto, onPrimary)
        compose.runOnIdle { overrideHex = null }
        assertEquals(auto, messageTextColor())

        compose.runOnIdle { design = AppDesign.ORBIT }
        val orbit = messageTextColor()
        compose.runOnIdle { overrideHex = "#DC2626" }
        assertEquals(orbit, messageTextColor())
    }

    private fun messageTextColor(): Color {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText("Hallo").performSemanticsAction(SemanticsActions.GetTextLayoutResult) {
            it(layouts)
        }
        return layouts
            .single()
            .layoutInput.style.color
    }
}
