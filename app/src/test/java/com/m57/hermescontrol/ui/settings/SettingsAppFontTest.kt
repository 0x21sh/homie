package com.m57.hermescontrol.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontFamily
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.m57.hermescontrol.theme.AppDesign
import com.m57.hermescontrol.theme.AppFont
import com.m57.hermescontrol.theme.AppFontStore
import com.m57.hermescontrol.theme.HermesControlTheme
import com.m57.hermescontrol.theme.InterFontFamily
import com.m57.hermescontrol.theme.ThemePreference
import com.m57.hermescontrol.ui.settings.components.FontFamilyPicker
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Fork (homie): every text on the settings pages uses the app font selected in
 * Einstellungen → Darstellung, in Classic and Orbit, light and dark, and switches live.
 */
@RunWith(AndroidJUnit4::class)
@Config(application = android.app.Application::class, qualifiers = "de-w411dp-h891dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SettingsAppFontTest {
    @get:Rule
    val rule = createComposeRule()

    private val savedFont = AppFontStore.font.value

    @After
    fun restoreFont() = AppFontStore.setFont(savedFont)

    private val sections =
        listOf(
            SettingsSection(
                title = "Allgemein",
                items =
                    listOf(
                        SettingsRow(
                            icon = Icons.Outlined.Palette,
                            label = "Darstellung",
                            summary = "Design, Schriftart, Theme",
                            onClick = {},
                        ),
                    ),
            ),
        )

    private fun familyOf(text: String): FontFamily {
        val layouts = mutableListOf<TextLayoutResult>()
        rule
            .onNodeWithText(text, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        return layouts
            .first()
            .layoutInput.style.fontFamily ?: FontFamily.Default
    }

    @Test
    fun settingsHeadingAndRowsFollowAppFontInClassicAndOrbitAndSwitchLive() {
        var design by mutableStateOf(AppDesign.CLASSIC)
        var dark by mutableStateOf(false)
        AppFontStore.setFont(AppFont.STANDARD)
        rule.setContent {
            val font by AppFontStore.font.collectAsState()
            HermesControlTheme(
                themePreference = if (dark) ThemePreference.DARK else ThemePreference.LIGHT,
                appFont = font,
                appDesign = design,
            ) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    Column {
                        FontFamilyPicker(selected = font, onSelect = AppFontStore::setFont)
                        SettingsHubContent(sections = sections)
                    }
                }
            }
        }
        for (appDesign in listOf(AppDesign.CLASSIC, AppDesign.ORBIT)) {
            for (night in listOf(false, true)) {
                rule.runOnIdle {
                    design = appDesign
                    dark = night
                    AppFontStore.setFont(AppFont.STANDARD)
                }
                assertEquals("heading $appDesign dark=$night", InterFontFamily, familyOf("Allgemein"))
                assertEquals("row $appDesign dark=$night", InterFontFamily, familyOf("Darstellung"))
                assertEquals("picker $appDesign dark=$night", InterFontFamily, familyOf("Monospace"))
                rule.onNodeWithText("Monospace").performClick()
                assertEquals("heading $appDesign dark=$night", FontFamily.Monospace, familyOf("Allgemein"))
                assertEquals("row $appDesign dark=$night", FontFamily.Monospace, familyOf("Darstellung"))
                assertEquals("picker $appDesign dark=$night", FontFamily.Monospace, familyOf("Monospace"))
            }
        }
    }
}
