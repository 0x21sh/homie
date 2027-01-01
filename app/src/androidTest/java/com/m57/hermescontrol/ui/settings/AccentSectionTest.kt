package com.m57.hermescontrol.ui.settings

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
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
import androidx.test.platform.app.InstrumentationRegistry
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.AccentStore
import com.m57.hermescontrol.data.local.PaletteRole
import com.m57.hermescontrol.theme.AppDesign
import com.m57.hermescontrol.theme.HermesControlTheme
import com.m57.hermescontrol.theme.ThemePreference
import com.m57.hermescontrol.theme.storedHaloPalette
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

    @Test
    fun paletteSwatchesUpdateThePreviewAndResetIndependently() {
        val installed = InstrumentationRegistry.getInstrumentation().targetContext
        val roles =
            mapOf(
                PaletteRole.USER_BACKGROUND to ("user_bubble_background" to "#0D9488"),
                PaletteRole.USER_TEXT to ("user_bubble_text" to "#FFFFFF"),
                PaletteRole.BOT_BACKGROUND to ("bot_bubble_background" to "#4F46E5"),
                PaletteRole.BOT_TEXT to ("bot_bubble_text" to "#E0E7FF"),
                PaletteRole.CHAT_BACKGROUND to ("chat_background" to "#FEF3C7"),
                PaletteRole.NORMAL_TEXT to ("normal_text" to "#1C1B1F"),
            )
        AccentStore.init(installed)
        roles.keys.forEach { AccentStore.setColor(it, null) }

        try {
            compose.setContent {
                val accent by AccentStore.accent.collectAsState()
                HermesControlTheme(
                    themePreference = ThemePreference.LIGHT,
                    appDesign = AppDesign.CLASSIC,
                    accentHex = accent,
                    haloPalette = storedHaloPalette(),
                ) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        AccentSection(accentHex = accent, onAccentChange = AccentStore::setAccent)
                    }
                }
            }

            roles.forEach { (_, swatch) ->
                val (tag, hex) = swatch
                compose.onNodeWithTag("${tag}_auto").performScrollTo().assertIsSelected()
                compose
                    .onNodeWithTag("${tag}_$hex")
                    .performScrollTo()
                    .performClick()
                    .assertIsSelected()
            }

            val preview = compose.onNodeWithTag("palette_preview").performScrollTo()
            val pixels = preview.captureToImage().toPixelMap()
            assertEquals(Color(0xFFFEF3C7), pixels[pixels.width / 2, pixels.height - 2])
            val labels =
                mapOf(
                    R.string.settings_palette_preview to Color(0xFF1C1B1F),
                    R.string.settings_user_bubble_text_preview to Color.White,
                    R.string.settings_palette_bot_preview to Color(0xFFE0E7FF),
                )
            labels.forEach { (label, color) ->
                val layouts = mutableListOf<TextLayoutResult>()
                compose
                    .onNodeWithText(installed.getString(label))
                    .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
                assertEquals(
                    color,
                    layouts
                        .single()
                        .layoutInput.style.color,
                )
            }

            compose.onNodeWithTag("chat_background_custom").performScrollTo().performClick()
            compose.onNodeWithTag("bot_color_hex").performScrollTo().requestFocus()
            compose.onNodeWithTag("bot_color_hex").performTextReplacement("#dceeff")
            compose.onNodeWithTag("settings_chat_background_hex").assertTextEquals("#DCEEFF")
            compose
                .onNodeWithTag("chat_background_auto")
                .performScrollTo()
                .performClick()
                .assertIsSelected()
            compose.runOnIdle {
                AccentStore.init(installed)
                assertEquals(null, AccentStore.color(PaletteRole.CHAT_BACKGROUND).value)
                roles.filterKeys { it != PaletteRole.CHAT_BACKGROUND }.forEach { (role, swatch) ->
                    assertEquals(swatch.second, AccentStore.color(role).value)
                }
            }
        } finally {
            roles.keys.forEach { AccentStore.setColor(it, null) }
        }
    }
}
