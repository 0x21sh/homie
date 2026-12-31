package com.m57.hermescontrol.ui.home

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.m57.hermescontrol.theme.AppDesign
import com.m57.hermescontrol.theme.AppFont
import com.m57.hermescontrol.theme.HermesControlTheme
import com.m57.hermescontrol.theme.OrbitHeroTextStyle
import com.m57.hermescontrol.theme.ThemePreference
import com.m57.hermescontrol.ui.common.TonalDefaults
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Fork (homie): the home-screen text styles built on [TonalDefaults] and the Orbit hero follow
 * the app font chosen in Einstellungen → Darstellung in every design and light/dark mode.
 */
@RunWith(AndroidJUnit4::class)
@Config(application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeAppFontTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun tonalStylesAndOrbitHeroFollowTheSelectedAppFont() {
        var font by mutableStateOf(AppFont.MANROPE)
        var design by mutableStateOf(AppDesign.GROK_GEMINI)
        var dark by mutableStateOf(false)
        var captured: List<TextStyle> = emptyList()
        rule.setContent {
            HermesControlTheme(
                themePreference = if (dark) ThemePreference.DARK else ThemePreference.LIGHT,
                appFont = font,
                appDesign = design,
            ) {
                captured =
                    listOf(
                        TonalDefaults.Meta,
                        TonalDefaults.SectionLabel,
                        TonalDefaults.TopBarTitle,
                        TonalDefaults.DialogTitle,
                        TonalDefaults.SheetTitle,
                        OrbitHeroTextStyle,
                        MaterialTheme.typography.displayLargeEmphasized,
                    )
            }
        }
        val names =
            listOf(
                "Meta",
                "SectionLabel",
                "TopBarTitle",
                "DialogTitle",
                "SheetTitle",
                "OrbitHero",
                "Emphasized display",
            )
        for (candidate in listOf(AppFont.MANROPE, AppFont.LITERATA, AppFont.INTER, AppFont.MONOSPACE)) {
            for (appDesign in AppDesign.entries) {
                for (night in listOf(false, true)) {
                    font = candidate
                    design = appDesign
                    dark = night
                    rule.waitForIdle()
                    val wrong =
                        captured.mapIndexedNotNull { index, style ->
                            if (style.fontFamily == candidate.family) null else names[index]
                        }
                    assertEquals(
                        "${candidate.displayName} / $appDesign / dark=$night:",
                        emptyList<String>(),
                        wrong,
                    )
                }
            }
        }
    }

    @Test
    fun tonalMetaKeepsItsSizeAndWeight() {
        var captured: TextStyle? = null
        rule.setContent {
            HermesControlTheme(appFont = AppFont.LITERATA, appDesign = AppDesign.ORBIT) {
                captured = TonalDefaults.Meta
            }
        }
        rule.waitForIdle()
        val meta = requireNotNull(captured)
        assertEquals(FontWeight.Medium, meta.fontWeight)
        assertEquals(11.5.sp, meta.fontSize)
        assertEquals(AppFont.LITERATA.family, meta.fontFamily)
    }
}
