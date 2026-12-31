package com.m57.hermescontrol.ui.chat.orbit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.m57.hermescontrol.theme.AppDesign
import com.m57.hermescontrol.theme.HermesControlTheme
import com.m57.hermescontrol.theme.ThemePreference
import com.m57.hermescontrol.theme.orbitColorScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Fork (homie): Orbit's keep-screen toggle must read as on/off at a glance — solid primary button
 * with filled sun when on, outlined button with outlined sun when off — and act as a switch for
 * TalkBack in light and dark, even at a large font scale.
 */
@RunWith(AndroidJUnit4::class)
@Config(application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OrbitKeepScreenToggleTest {
    @get:Rule
    val rule = createComposeRule()

    private var toggles = 0

    private fun render(
        initiallyChecked: Boolean,
        dark: Boolean,
        fontScale: Float = 1f,
    ) {
        rule.setContent {
            HermesControlTheme(
                themePreference = if (dark) ThemePreference.DARK else ThemePreference.LIGHT,
                appDesign = AppDesign.ORBIT,
            ) {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                    val scheme = MaterialTheme.colorScheme
                    Box(
                        modifier = Modifier.size(120.dp).background(scheme.surface).testTag("root"),
                        contentAlignment = Alignment.Center,
                    ) {
                        var checked by remember { mutableStateOf(initiallyChecked) }
                        OrbitKeepScreenToggle(
                            checked = checked,
                            onToggle = {
                                toggles++
                                checked = !checked
                            },
                        )
                    }
                }
            }
        }
        rule.waitForIdle()
    }

    private fun toggleNode() = rule.onNodeWithTag("voice_live_keep_screen_button")

    @Test
    fun offStateAnnouncesItselfAsAnOffSwitch_andTapFlipsBothStateAndLook() {
        render(initiallyChecked = false, dark = true)

        toggleNode()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
            .assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.ContentDescription,
                    listOf("Bildschirm während des Anrufs an lassen"),
                ),
            ).assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Aus"))

        val offPixels = rule.onNodeWithTag("root").captureToImage().toPixelMap()
        toggleNode().performClick()
        rule.waitForIdle()

        assertEquals(1, toggles)
        toggleNode()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "An"))
            .assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.ToggleableState,
                    androidx.compose.ui.state.ToggleableState.On,
                ),
            )

        val onPixels = rule.onNodeWithTag("root").captureToImage().toPixelMap()
        val center = offPixels.width / 2 to offPixels.height / 2
        // The icon in the middle changes colour; the disc behind it gains a filled surface.
        assertNotEquals(offPixels[center.first, center.second], onPixels[center.first, center.second])
        val discPoint = center.first - (20 * offPixels.width / 120) to center.second
        assertEquals(orbitColorScheme(true).primary, onPixels[discPoint.first, discPoint.second])
        assertEquals(orbitColorScheme(true).surface, offPixels[discPoint.first, discPoint.second])
    }

    @Test
    fun lightThemeAndLargeFont_keepTheSameSwitchAndDistinctStates() {
        render(initiallyChecked = true, dark = false, fontScale = 2f)

        toggleNode()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "An"))

        val onPixels = rule.onNodeWithTag("root").captureToImage().toPixelMap()
        toggleNode().performClick()
        rule.waitForIdle()

        assertEquals(1, toggles)
        toggleNode().assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Aus"))
        val offPixels = rule.onNodeWithTag("root").captureToImage().toPixelMap()
        val center = offPixels.width / 2 to offPixels.height / 2
        assertNotEquals(offPixels[center.first, center.second], onPixels[center.first, center.second])
        val discPoint = center.first - (20 * offPixels.width / 120) to center.second
        assertEquals(orbitColorScheme(false).primary, onPixels[discPoint.first, discPoint.second])
        assertEquals(orbitColorScheme(false).surface, offPixels[discPoint.first, discPoint.second])
    }

    @Test
    fun stateSurfacesAndIconsMeetTheContrastFloorInBothModes() {
        listOf(true to "dark", false to "light").forEach { (dark, name) ->
            val scheme = orbitColorScheme(dark)

            fun contrast(
                a: Color,
                b: Color,
            ) = (maxOf(a.luminance(), b.luminance()) + 0.05f) /
                (minOf(a.luminance(), b.luminance()) + 0.05f)

            // On: filled primary button on the canvas, icon on the button.
            assertTrue(
                "$name primary/surface=${contrast(scheme.primary, scheme.surface)}",
                contrast(scheme.primary, scheme.surface) >= 3f,
            )
            assertTrue(
                "$name onPrimary/primary=${contrast(scheme.onPrimary, scheme.primary)}",
                contrast(scheme.onPrimary, scheme.primary) >= 4.5f,
            )
            // Off: outline ring on the canvas, outlined icon on the canvas.
            assertTrue(
                "$name outline/surface=${contrast(scheme.outline, scheme.surface)}",
                contrast(scheme.outline, scheme.surface) >= 3f,
            )
            assertTrue(
                "$name onSurfaceVariant/surface=${contrast(scheme.onSurfaceVariant, scheme.surface)}",
                contrast(scheme.onSurfaceVariant, scheme.surface) >= 4.5f,
            )
        }
    }
}
