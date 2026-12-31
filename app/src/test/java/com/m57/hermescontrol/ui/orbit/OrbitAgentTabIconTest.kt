package com.m57.hermescontrol.ui.orbit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.m57.hermescontrol.ui.home.OrbitTab
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Fork (homie): Orbit's Agenten tab uses the A3 disc with two cut-out, -18° tilted eyes
 * (`#i-bot` in `docs/design/orbit/Homie-Orbit.html`). The pixel checks guard the holes:
 * an even-odd miss would leave solid black where the eyes must show the canvas.
 */
@RunWith(AndroidJUnit4::class)
@Config(application = android.app.Application::class, qualifiers = "w411dp-h891dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OrbitAgentTabIconTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun agentTabUsesA3Icon() {
        assertSame(OrbitAgentTabIcon, OrbitTab.AGENTS.icon)
    }

    @Test
    fun discIsFilledAndBothEyesAreCutOut() {
        rule.setContent {
            Box(
                modifier =
                    Modifier
                        .size(240.dp)
                        .background(Color.White)
                        .testTag("a3_icon"),
            ) {
                Icon(
                    imageVector = OrbitAgentTabIcon,
                    contentDescription = null,
                    tint = Color.Black,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        val pixels = rule.onNodeWithTag("a3_icon").captureToImage().toPixelMap()
        val scale = pixels.width / 24f

        val inkAt = { x: Float, y: Float ->
            pixels[(x * scale).toInt(), (y * scale).toInt()].red
        }

        // Filled disc: centre below the eyes and the lower rim must be ink.
        assertTrue("disc body is not filled", inkAt(12f, 16.5f) < 0.2f)
        assertTrue("disc rim is not filled", inkAt(12f, 3.6f) < 0.2f)
        // Outside the r=9.2 circle stays clear.
        assertTrue("canvas outside the disc is inked", inkAt(1.2f, 1.2f) > 0.9f)
        // Both oval eye centres are holes (cut out of the disc).
        assertTrue("left eye is not cut out", inkAt(11.2f, 10.3f) > 0.9f)
        assertTrue("right eye is not cut out", inkAt(15.4f, 9.3f) > 0.9f)
    }
}
