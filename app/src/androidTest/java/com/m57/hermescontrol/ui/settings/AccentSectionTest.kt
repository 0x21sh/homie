package com.m57.hermescontrol.ui.settings

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.requestFocus
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.MediumTest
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
}
