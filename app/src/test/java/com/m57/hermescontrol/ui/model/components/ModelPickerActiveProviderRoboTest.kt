package com.m57.hermescontrol.ui.model.components

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.model.ModelCapabilities
import com.m57.hermescontrol.data.model.ModelProvider
import com.m57.hermescontrol.theme.AppDesign
import com.m57.hermescontrol.theme.HermesControlTheme
import com.m57.hermescontrol.theme.ThemePreference
import com.m57.hermescontrol.theme.classicColorScheme
import com.m57.hermescontrol.theme.homeColorScheme
import com.m57.hermescontrol.theme.orbitColorScheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Fork (homie): the model sheet opens with every provider collapsed, marks the active provider
 * blue (card, outline, name) in every design and light/dark, and expands only on tap.
 */
@RunWith(AndroidJUnit4::class)
@Config(application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ModelPickerActiveProviderRoboTest {
    @get:Rule
    val rule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private val providers =
        listOf(
            ModelProvider(slug = "openai", name = "OpenAI", models = listOf("gpt-4", "gpt-5")),
            ModelProvider(slug = "anthropic", name = "Anthropic", models = listOf("claude-3")),
        )

    private fun stateDescription(text: String) =
        SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, text)

    private fun activeCollapsed() =
        "${context.getString(R.string.model_provider_active_state)}, " +
            context.getString(R.string.model_provider_collapsed_state)

    private fun activeExpanded() =
        "${context.getString(R.string.model_provider_active_state)}, " +
            context.getString(R.string.model_provider_expanded_state)

    private fun collapsed() = context.getString(R.string.model_provider_collapsed_state)

    @Test
    fun configuredEffortAppearsWhenTheCatalogArrivesAndDoesNotChangeThePick() {
        var catalog by mutableStateOf(providers)
        var picked = ""
        val label =
            context.getString(
                R.string.homie_model_configured_effort,
                context.getString(R.string.model_reasoning_off_label),
            )
        rule.setContent {
            HermesControlTheme {
                ModelPickerDialog(
                    providers = catalog,
                    title = "Choose model",
                    currentModel = "openai/gpt-4",
                    onSelect = { provider, model -> picked = "$provider/$model" },
                    onDismiss = {},
                )
            }
        }
        rule.onNodeWithTag("model_provider_header_openai").performClick()
        rule.onNodeWithText(label, useUnmergedTree = true).assertDoesNotExist()
        rule.runOnIdle {
            catalog =
                listOf(
                    providers.first().copy(
                        capabilities =
                            mapOf("gpt-4" to ModelCapabilities(configured_effort = "none")),
                    ),
                )
        }
        rule.onNodeWithText(label, useUnmergedTree = true).assertExists()
        rule.onNodeWithTag("model_item_openai_gpt-5").performClick()
        assertEquals("openai/gpt-5", picked)
    }

    @Test
    fun activeProviderStartsCollapsed_markedBlue_andExpandsOnTap() {
        var current by mutableStateOf("openai/gpt-4")
        var picked = ""
        rule.setContent {
            HermesControlTheme {
                ModelPickerDialog(
                    providers = providers,
                    title = "Choose model",
                    currentModel = current,
                    onSelect = { provider, model ->
                        picked = "$provider/$model"
                        current = picked
                    },
                    onDismiss = {},
                )
            }
        }
        rule.waitForIdle()

        // Nothing is expanded on open, not even the active provider.
        rule.onNodeWithTag("model_item_openai_gpt-4").assertDoesNotExist()
        rule.onNodeWithTag("model_item_openai_gpt-5").assertDoesNotExist()
        rule.onNodeWithTag("model_item_anthropic_claude-3").assertDoesNotExist()
        rule
            .onNodeWithTag("model_provider_header_openai")
            .assertIsSelected()
            .assert(stateDescription(activeCollapsed()))
        rule
            .onNodeWithTag("model_provider_header_anthropic")
            .assertIsNotSelected()
            .assert(stateDescription(collapsed()))

        // A tap on the provider opens its models; the active card is blue in the default design.
        rule.onNodeWithTag("model_provider_header_openai").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("model_provider_header_openai").assert(stateDescription(activeExpanded()))
        rule.onNodeWithTag("model_item_openai_gpt-5").assertExists()

        rule.onNodeWithTag("model_item_openai_gpt-5").performClick()
        rule.waitForIdle()
        assertEquals("openai/gpt-5", picked)
        rule.onNodeWithTag("model_provider_header_openai").assertIsSelected()

        // Choosing a model of another provider moves the active mark there.
        rule.onNodeWithTag("model_provider_header_anthropic").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("model_item_anthropic_claude-3").performClick()
        rule.waitForIdle()
        assertEquals("anthropic/claude-3", picked)
        rule.onNodeWithTag("model_provider_header_anthropic").assertIsSelected()
        rule.onNodeWithTag("model_provider_header_openai").assertIsNotSelected()
    }

    @Test
    fun activeProviderCardIsBlueInBothDesignsAndModes() {
        var design by mutableStateOf(AppDesign.GROK_GEMINI)
        var theme by mutableStateOf(ThemePreference.DARK)
        rule.setContent {
            HermesControlTheme(appDesign = design, themePreference = theme) {
                ModelPickerDialog(
                    providers = providers,
                    title = "Choose model",
                    currentModel = "openai/gpt-4",
                    onSelect = { _, _ -> },
                    onDismiss = {},
                )
            }
        }
        rule.waitForIdle()

        for (nextDesign in AppDesign.entries) {
            for (nextTheme in listOf(ThemePreference.DARK, ThemePreference.LIGHT)) {
                design = nextDesign
                theme = nextTheme
                rule.waitForIdle()
                val scheme =
                    when (nextDesign) {
                        AppDesign.CLASSIC -> classicColorScheme(nextTheme == ThemePreference.DARK)
                        AppDesign.ORBIT -> orbitColorScheme(nextTheme == ThemePreference.DARK)
                        AppDesign.GROK_GEMINI -> homeColorScheme(nextTheme == ThemePreference.DARK)
                    }
                val image = rule.onNodeWithTag("model_provider_card_openai").captureToImage()
                val borderPixel = image.toPixelMap()[image.width / 2, 1]
                assertEquals(
                    "$nextDesign/$nextTheme active outline",
                    scheme.primary.toArgb(),
                    borderPixel.copy(alpha = 1f).toArgb(),
                )
                rule.onNodeWithTag("model_provider_header_openai").assertIsSelected()
            }
        }
    }
}
