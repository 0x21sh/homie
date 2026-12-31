package com.m57.hermescontrol.ui.settings

import android.app.Application
import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.AppDesignStore
import com.m57.hermescontrol.data.local.SharedPreferencesAppDesignPersistence
import com.m57.hermescontrol.theme.AppDesign
import com.m57.hermescontrol.theme.HermesControlTheme
import com.m57.hermescontrol.theme.ThemePreference
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class, qualifiers = "de-w320dp-h820dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppDesignAppearanceTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun appearanceSwitchesBothDesignsImmediatelyAndRemembersTheChoice() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val viewModel = mockk<SettingsViewModel>()
        every { viewModel.uiState } returns MutableStateFlow(SettingsUiState())
        AppDesignStore.init(context)

        compose.setContent {
            val design by AppDesignStore.design.collectAsState()
            HermesControlTheme(themePreference = ThemePreference.LIGHT, appDesign = design) {
                SettingsAppearancePage(onBack = {}, viewModel = viewModel)
            }
        }

        val options =
            compose.onAllNodes(
                hasAnyAncestor(hasTestTag("settings_app_design_selector")) and
                    SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton),
            )
        options.assertCountEquals(2)
        options[0]
            .assertIsDisplayed()
            .assertTextEquals(
                context.getString(R.string.app_design_classic),
            ).assertIsSelected()
        options[1]
            .assertIsDisplayed()
            .assertTextEquals(
                context.getString(R.string.app_design_orbit),
            ).assertIsNotSelected()

        options[1].performClick().assertIsSelected()
        options[0].assertIsNotSelected()
        compose.runOnIdle {
            assertEquals(AppDesign.ORBIT, SharedPreferencesAppDesignPersistence(context).load())
            AppDesignStore.init(context)
        }
        options[1].assertIsSelected()

        options[0].performClick().assertIsSelected()
        options[1].assertIsNotSelected()
        compose.runOnIdle {
            assertEquals(AppDesign.CLASSIC, SharedPreferencesAppDesignPersistence(context).load())
        }
    }
}
