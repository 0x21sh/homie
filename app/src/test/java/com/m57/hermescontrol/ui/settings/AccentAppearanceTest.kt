package com.m57.hermescontrol.ui.settings

import android.app.Application
import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.requestFocus
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.m57.hermescontrol.data.local.AccentStore
import com.m57.hermescontrol.data.local.PaletteRole
import com.m57.hermescontrol.data.local.SharedPreferencesAccentPersistence
import com.m57.hermescontrol.theme.AppDesign
import com.m57.hermescontrol.theme.HermesControlTheme
import com.m57.hermescontrol.theme.ThemePreference
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class, qualifiers = "de-w320dp-h820dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AccentAppearanceTest {
    @get:Rule
    val compose = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @After
    fun tearDown() {
        AccentStore.setAccent(null)
        AccentStore.setUserBubbleText(null)
    }

    @Test
    fun pickingASwatchRepaintsTheAppAndIsRemembered() {
        val viewModel = mockk<SettingsViewModel>()
        every { viewModel.uiState } returns MutableStateFlow(SettingsUiState())
        AccentStore.init(context)
        var primary = Color.Unspecified

        compose.setContent {
            val accent by AccentStore.accent.collectAsState()
            HermesControlTheme(
                themePreference = ThemePreference.DARK,
                appDesign = AppDesign.CLASSIC,
                accentHex = accent,
            ) {
                val current = MaterialTheme.colorScheme.primary
                SideEffect { primary = current }
                SettingsAppearancePage(onBack = {}, viewModel = viewModel)
            }
        }

        compose.onNodeWithTag("accent_default").performScrollTo().assertIsSelected()
        compose
            .onNodeWithTag("accent_#0D9488")
            .performScrollTo()
            .performClick()
            .assertIsSelected()
        compose.onNodeWithTag("settings_accent_hex").assertTextEquals("#0D9488")
        compose.runOnIdle {
            assertEquals(Color(0xFF0D9488), primary)
            assertEquals("#0D9488", SharedPreferencesAccentPersistence(context).load(PaletteRole.ACCENT))
        }

        compose
            .onNodeWithTag("accent_default")
            .performScrollTo()
            .performClick()
            .assertIsSelected()
        compose.onNodeWithTag("accent_#0D9488").assertIsNotSelected()
        compose.runOnIdle {
            assertEquals(Color(0xFF8AB4F8), primary)
            assertEquals(null, SharedPreferencesAccentPersistence(context).load(PaletteRole.ACCENT))
        }
    }

    @Test
    fun bubbleTextColorCanBeCustomizedReloadedAndResetIndependently() {
        val viewModel = mockk<SettingsViewModel>()
        every { viewModel.uiState } returns MutableStateFlow(SettingsUiState())
        AccentStore.init(context)
        AccentStore.setAccent("#0D9488")
        compose.setContent {
            val userBubbleText by AccentStore.userBubbleText.collectAsState()
            HermesControlTheme(appDesign = AppDesign.CLASSIC, userBubbleTextHex = userBubbleText) {
                SettingsAppearancePage(onBack = {}, viewModel = viewModel)
            }
        }

        compose.onNodeWithTag("user_bubble_text_auto").performScrollTo().assertIsSelected()
        compose
            .onNodeWithTag("user_bubble_text_#FFFFFF")
            .performScrollTo()
            .performClick()
            .assertIsSelected()
        compose.onNodeWithTag("user_bubble_text_custom").performScrollTo().performClick()
        compose
            .onNode(hasTestTag("bot_color_hex") and hasAnyAncestor(hasTestTag("settings_user_bubble_text")))
            .performScrollTo()
            .requestFocus()
            .performTextReplacement("#dcaacc")

        compose.runOnIdle {
            assertEquals("#DCAACC", SharedPreferencesAccentPersistence(context).load(PaletteRole.USER_TEXT))
            AccentStore.init(context)
            assertEquals("#DCAACC", AccentStore.userBubbleText.value)
        }

        compose
            .onNodeWithTag("user_bubble_text_auto")
            .performScrollTo()
            .performClick()
            .assertIsSelected()
        compose.runOnIdle {
            val persistence = SharedPreferencesAccentPersistence(context)
            assertEquals(null, persistence.load(PaletteRole.USER_TEXT))
            assertEquals("#0D9488", persistence.load(PaletteRole.ACCENT))
        }
    }

    @Test
    fun orbitOffersNoAccent() {
        compose.setContent {
            HermesControlTheme(appDesign = AppDesign.ORBIT) {
                com.m57.hermescontrol.ui.settings.components.AppearanceSection(
                    themePreference = ThemePreference.DARK,
                    onThemeChange = {},
                )
            }
        }
        compose.onNodeWithTag("settings_accent").assertDoesNotExist()
    }
}
