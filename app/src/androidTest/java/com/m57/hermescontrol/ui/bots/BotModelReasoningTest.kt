package com.m57.hermescontrol.ui.bots

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.MediumTest
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.model.ModelCapabilities
import com.m57.hermescontrol.data.model.ModelProvider
import com.m57.hermescontrol.data.model.ModelRoute
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.theme.HermesControlTheme
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@MediumTest
class BotModelReasoningTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun profilePickerRestoresReasoningAndOnlyOffersSupportedLevels() {
        val owner = DataScope("local", "https://example.test", "default")
        val profile = ProfileInfo(name = "scout")
        val model = ModelRoute("test-model", "test-provider")
        val state =
            BotsUiState(
                profiles = listOf(profile),
                connectionOwner = owner,
                modelProviders =
                    listOf(
                        ModelProvider(
                            slug = model.provider,
                            name = "Test Provider",
                            models = listOf(model.model),
                            capabilities =
                                mapOf(model.model to ModelCapabilities(reasoning_efforts = listOf("low", "high"))),
                        ),
                    ),
            )
        val viewModel = mockk<BotsViewModel>(relaxed = true)
        every { viewModel.uiState } returns MutableStateFlow(state)
        every { viewModel.savedModelReasoning(owner, profile.name, model) } returns "high"
        compose.setContent {
            HermesControlTheme {
                BotEditorDialogs(profile, viewModel, onDismiss = {})
            }
        }

        compose.onNodeWithText(string(R.string.bots_model_label)).performScrollTo().performClick()
        compose.onNodeWithText("Test Provider").performClick()
        compose.onNodeWithText(model.model).performClick()
        compose.onNodeWithText(string(R.string.kanban_effort_high)).assertIsSelected()
        compose.onNodeWithText(string(R.string.kanban_effort_medium)).assertDoesNotExist()
        compose.onNodeWithText(string(R.string.kanban_effort_low)).performClick()
        verify(exactly = 1) { viewModel.updateBotModel(owner, profile.name, model, "low", true, any()) }
    }

    @Test
    fun profilePickerOffersCanonicalLevelsWhenModelDeclaresNoEfforts() {
        val owner = DataScope("local", "https://example.test", "default")
        val profile = ProfileInfo(name = "scout")
        val model = ModelRoute("deepseek-v4-1-flash", "tinfoil-oauth")
        val state =
            BotsUiState(
                profiles = listOf(profile),
                connectionOwner = owner,
                modelProviders =
                    listOf(
                        ModelProvider(
                            slug = model.provider,
                            name = "Tinfoil OAuth",
                            models = listOf(model.model),
                            capabilities = mapOf(model.model to ModelCapabilities(reasoning = true)),
                        ),
                    ),
            )
        val viewModel = mockk<BotsViewModel>(relaxed = true)
        every { viewModel.uiState } returns MutableStateFlow(state)
        every { viewModel.savedModelReasoning(owner, profile.name, model) } returns null
        compose.setContent {
            HermesControlTheme {
                BotEditorDialogs(profile, viewModel, onDismiss = {})
            }
        }

        compose.onNodeWithText(string(R.string.bots_model_label)).performScrollTo().performClick()
        compose.onNodeWithText("Tinfoil OAuth").performClick()
        compose.onNodeWithText(model.model).performClick()
        compose.onNodeWithText(string(R.string.kanban_reasoning_effort)).assertExists()
        compose.onNodeWithText(string(R.string.kanban_effort_medium)).assertExists()
        compose.onNodeWithText(string(R.string.kanban_effort_high)).performClick()
        verify(exactly = 1) { viewModel.updateBotModel(owner, profile.name, model, "high", true, any()) }
    }

    private fun string(id: Int) = compose.activity.getString(id)
}
