package com.m57.hermescontrol.ui.chat

import android.app.Application
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.m57.hermescontrol.theme.AppDesign
import com.m57.hermescontrol.theme.HermesControlTheme
import com.m57.hermescontrol.theme.ThemePreference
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
}
