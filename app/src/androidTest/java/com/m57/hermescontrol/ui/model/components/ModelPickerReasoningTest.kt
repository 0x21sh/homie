package com.m57.hermescontrol.ui.model.components

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.MediumTest
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.model.ModelCapabilities
import com.m57.hermescontrol.data.model.ModelProvider
import com.m57.hermescontrol.theme.HermesControlTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@MediumTest
class ModelPickerReasoningTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun inlineSelectorIsShownForEveryProviderAndPicksLevelWithTheModel() {
        var picked: Triple<String, String, String?>? = null
        var fellBackFrom: String? = null
        compose.setContent {
            HermesControlTheme {
                ModelPickerDialog(
                    providers =
                        listOf(
                            ModelProvider(
                                slug = "openai",
                                name = "OpenAI",
                                models = listOf("gpt-4"),
                                capabilities =
                                    mapOf(
                                        "gpt-4" to
                                            ModelCapabilities(
                                                reasoning = true,
                                                can_disable_reasoning = true,
                                                reasoning_efforts = listOf("high", "medium", "low"),
                                            ),
                                    ),
                            ),
                            ModelProvider(
                                slug = "anthropic",
                                name = "Anthropic",
                                models = listOf("claude-3"),
                                capabilities =
                                    mapOf(
                                        "claude-3" to
                                            ModelCapabilities(
                                                reasoning = true,
                                                can_disable_reasoning = false,
                                                reasoning_efforts = listOf("minimal", "high"),
                                            ),
                                    ),
                            ),
                        ),
                    title = string(R.string.model_set_main),
                    currentModel = "openai/gpt-4",
                    showReasoningSelector = true,
                    initialReasoning = "high",
                    onSelectWithReasoning = { provider, model, reasoning, fallback ->
                        picked = Triple(provider, model, reasoning)
                        fellBackFrom = fallback
                    },
                    onSelect = { _, _ -> },
                    onDismiss = {},
                )
            }
        }

        // Visible before any provider is expanded, in the server's own order with "none" first.
        compose.onNodeWithTag("model_reasoning_selector").assertIsDisplayed()
        compose.onNodeWithTag("model_reasoning_none").assertIsDisplayed()
        compose.onNodeWithTag("model_reasoning_medium").assertIsDisplayed()
        compose.onNodeWithTag("model_reasoning_high").assertIsDisplayed().assertIsSelected()
        compose.onNodeWithTag("model_reasoning_low").assertIsDisplayed()
        // The value pill shows the selected level, the dial repeat it under the rail.
        compose.onNodeWithTag("model_reasoning_value").assertIsDisplayed()
        compose.onAllNodesWithText(string(R.string.kanban_effort_high)).assertCountEquals(2)

        // The active provider opens collapsed; its model appears on the first tap.
        compose.onNodeWithTag("model_item_openai_gpt-4").assertDoesNotExist()
        compose.onNodeWithTag("model_provider_header_openai").performClick()
        compose.onNodeWithTag("model_item_openai_gpt-4").performClick()
        assertEquals(Triple("openai", "gpt-4", "high"), picked)

        // The second provider keeps the selected level; it is still offered by the new model.
        compose.onNodeWithTag("model_provider_header_anthropic").performClick()
        compose.onNodeWithTag("model_reasoning_high").assertIsSelected()
        compose.onNodeWithTag("model_item_anthropic_claude-3").performClick()
        assertEquals(Triple("anthropic", "claude-3", "high"), picked)
        assertEquals(null, fellBackFrom)
    }

    @Test
    fun levelUnavailableOnNewProviderFallsBackAndReportsTheDrop() {
        var picked: Triple<String, String, String?>? = null
        var fellBackFrom: String? = null
        compose.setContent {
            HermesControlTheme {
                ModelPickerDialog(
                    providers =
                        listOf(
                            ModelProvider(
                                slug = "a",
                                name = "Provider A",
                                models = listOf("model-a"),
                                capabilities =
                                    mapOf(
                                        "model-a" to
                                            ModelCapabilities(
                                                reasoning = true,
                                                can_disable_reasoning = false,
                                                reasoning_efforts = listOf("low", "high"),
                                            ),
                                    ),
                            ),
                            ModelProvider(
                                slug = "b",
                                name = "Provider B",
                                models = listOf("model-b"),
                                capabilities =
                                    mapOf(
                                        "model-b" to
                                            ModelCapabilities(
                                                reasoning = true,
                                                can_disable_reasoning = true,
                                                reasoning_efforts = listOf("minimal", "low"),
                                            ),
                                    ),
                            ),
                        ),
                    title = string(R.string.model_set_main),
                    showReasoningSelector = true,
                    initialReasoning = "high",
                    onSelectWithReasoning = { provider, model, reasoning, fallback ->
                        picked = Triple(provider, model, reasoning)
                        fellBackFrom = fallback
                    },
                    onSelect = { _, _ -> },
                    onDismiss = {},
                )
            }
        }

        compose.onNodeWithTag("model_provider_header_b").performClick()
        compose.onNodeWithTag("model_item_b_model-b").performClick()
        assertEquals(Triple("b", "model-b", "minimal"), picked)
        assertEquals("high", fellBackFrom)
    }

    @Test
    fun invalidSavedLevelFallsBackVisiblyInsideTheSheet() {
        compose.setContent {
            HermesControlTheme {
                ModelPickerDialog(
                    providers =
                        listOf(
                            ModelProvider(
                                slug = "p",
                                name = "Provider",
                                models = listOf("m"),
                                capabilities =
                                    mapOf(
                                        "m" to
                                            ModelCapabilities(
                                                reasoning = true,
                                                can_disable_reasoning = false,
                                                reasoning_efforts = listOf("low", "high"),
                                            ),
                                    ),
                            ),
                        ),
                    title = string(R.string.model_set_main),
                    currentModel = "p/m",
                    showReasoningSelector = true,
                    initialReasoning = "ultra",
                    onSelect = { _, _ -> },
                    onDismiss = {},
                )
            }
        }

        compose.onNodeWithTag("model_reasoning_fallback_note").assertIsDisplayed()
        compose.onNodeWithTag("model_reasoning_low").assertIsSelected()
    }

    @Test
    fun unsupportedModelShowsReasonCardAsInfoWithoutDial() {
        compose.setContent {
            HermesControlTheme {
                ModelPickerDialog(
                    providers =
                        listOf(
                            ModelProvider(
                                slug = "p",
                                name = "Provider",
                                models = listOf("plain"),
                                capabilities =
                                    mapOf(
                                        "plain" to ModelCapabilities(reasoning = false),
                                    ),
                            ),
                        ),
                    title = string(R.string.model_set_main),
                    currentModel = "p/plain",
                    showReasoningSelector = true,
                    onSelect = { _, _ -> },
                    onDismiss = {},
                )
            }
        }

        compose.onNodeWithTag("model_reasoning_selector").assertIsDisplayed()
        compose.onNodeWithText(string(R.string.chat_reasoning_unsupported)).assertIsDisplayed()
        compose.onNodeWithTag("model_reasoning_value").assertDoesNotExist()
        compose.onNodeWithTag("model_reasoning_none").assertDoesNotExist()
    }

    @Test
    fun singleLevelModelShowsAlwaysOnInfoWithoutDial() {
        compose.setContent {
            HermesControlTheme {
                ModelPickerDialog(
                    providers =
                        listOf(
                            ModelProvider(
                                slug = "p",
                                name = "Provider",
                                models = listOf("always"),
                                capabilities =
                                    mapOf(
                                        "always" to
                                            ModelCapabilities(
                                                reasoning = true,
                                                can_disable_reasoning = false,
                                                reasoning_efforts = listOf("high"),
                                            ),
                                    ),
                            ),
                        ),
                    title = string(R.string.model_set_main),
                    currentModel = "p/always",
                    showReasoningSelector = true,
                    onSelect = { _, _ -> },
                    onDismiss = {},
                )
            }
        }

        compose.onNodeWithTag("model_reasoning_selector").assertIsDisplayed()
        compose.onNodeWithTag("model_reasoning_value").assertDoesNotExist()
        compose.onNodeWithTag("model_reasoning_high").assertDoesNotExist()
    }

    private fun string(
        id: Int,
        vararg args: Any,
    ) = compose.activity.getString(id, *args)
}
