package com.m57.hermescontrol.ui.home

import android.graphics.BitmapFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.m57.hermescontrol.R
import com.m57.hermescontrol.theme.homeOrbitColors
import com.m57.hermescontrol.theme.luminanceContrast
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.hypot

@RunWith(AndroidJUnit4::class)
class HomeBotWorkOrbitTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theRingStaysClosedWhileItsBrighterArcRotates() {
        val phase = mutableFloatStateOf(0f)
        val scheme = darkColorScheme()
        val colors = homeOrbitColors(scheme.background)
        compose.setContent {
            MaterialTheme(colorScheme = scheme) {
                Box(Modifier.background(scheme.background)) {
                    HomeBotWorkOrbit("test", avatarSize = 52.dp, phase = phase)
                }
            }
        }
        val orbit = compose.onNodeWithTag("home_bot_work_orbit_test")

        fun assertRing(brightArcBelowCenter: Boolean) {
            val pixels = orbit.captureToImage().toPixelMap()
            val cx = pixels.width / 2
            val cy = pixels.height / 2
            val background = pixels[cx, cy]
            assertTrue((0 until cy).any { pixels[cx, it] != background })
            assertTrue((cy + 1 until pixels.height).any { pixels[cx, it] != background })
            assertTrue((0 until cx).any { pixels[it, cy] != background })
            assertTrue((cx + 1 until pixels.width).any { pixels[it, cy] != background })
            var brightAbove = 0
            var brightBelow = 0
            for (y in 0 until pixels.height) {
                for (x in 0 until pixels.width) {
                    if (pixels[x, y] == colors.arc) {
                        if (y < cy) brightAbove++ else brightBelow++
                    }
                }
            }
            assertTrue(if (brightArcBelowCenter) brightBelow > brightAbove else brightAbove > brightBelow)
        }

        assertRing(brightArcBelowCenter = true)
        compose.runOnIdle { phase.floatValue = 180f }
        assertRing(brightArcBelowCenter = false)
    }

    @Test
    fun ringAndArcAreNeutralAndVisibleAgainstLightAndDarkBackgrounds() {
        for (scheme in listOf(lightColorScheme(), darkColorScheme())) {
            val colors = homeOrbitColors(scheme.background)
            assertTrue(colors.track != colors.arc)
            for (color in listOf(colors.track, colors.arc)) {
                assertTrue(color.red == color.green && color.green == color.blue && color.alpha == 1f)
                assertTrue(luminanceContrast(color.luminance(), scheme.background.luminance()) >= 3f)
            }
        }
    }

    @Test
    fun packOrbitClearsTheArtworkAndStaysClosedWithoutMotion() {
        val marker = homeOrbitColors(lightColorScheme().background).track
        val diameter = homePackArtworkDiameter(HomeBotRowAvatarSlot)
        val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources
        val artwork = BitmapFactory.decodeResource(resources, R.drawable.bot_icon_sculpted_paper_fold)
        val maxArtworkRadius = diameter.value / (2 * HomeBotRowAvatarSlot.value)
        for (y in 0 until artwork.height) {
            for (x in 0 until artwork.width) {
                if (artwork.getPixel(x, y) ushr 24 >= 16) {
                    assertTrue(
                        hypot((x + 0.5f) / artwork.width - 0.5f, (y + 0.5f) / artwork.height - 0.5f) < maxArtworkRadius,
                    )
                }
            }
        }
        compose.setContent {
            MaterialTheme(colorScheme = lightColorScheme()) { HomeBotWorkOrbit("static", diameter, phase = null) }
        }
        val pixels = compose.onNodeWithTag("home_bot_work_orbit_static").captureToImage().toPixelMap()
        val cx = pixels.width / 2
        val cy = pixels.height / 2
        assertTrue((0 until cy).any { pixels[cx, it] == marker })
        assertTrue((cy + 1 until pixels.height).any { pixels[cx, it] == marker })
        assertTrue((0 until cx).any { pixels[it, cy] == marker })
        assertTrue((cx + 1 until pixels.width).any { pixels[it, cy] == marker })
    }
}
