package com.m57.hermescontrol.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.m57.hermescontrol.theme.homeIndicatorColor
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeBotWorkArcTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun onlyAQuarterArcIsDrawnAndItMovesWithThePhase() {
        val phase = mutableFloatStateOf(0f)
        val scheme = darkColorScheme()
        compose.setContent {
            MaterialTheme(colorScheme = scheme) {
                Box(Modifier.background(scheme.background)) {
                    HomeBotWorkArc("test", avatarSize = 52.dp, phase = phase)
                }
            }
        }
        val arc = compose.onNodeWithTag("home_bot_work_arc_test")

        // Counts painted pixels per quadrant: 0 = top-right, 1 = bottom-right, 2 = bottom-left, 3 = top-left.
        fun quadrants(): IntArray {
            val pixels = arc.captureToImage().toPixelMap()
            val cx = pixels.width / 2
            val cy = pixels.height / 2
            val background = pixels[cx, cy]
            val counts = IntArray(4)
            for (y in 0 until pixels.height) {
                for (x in 0 until pixels.width) {
                    if (pixels[x, y] == background) continue
                    val q = if (y < cy) (if (x >= cx) 0 else 3) else (if (x >= cx) 1 else 2)
                    counts[q]++
                }
            }
            return counts
        }

        // Phase 0 starts at twelve o'clock and sweeps clockwise to three: top-right only, no closed ring.
        val start = quadrants()
        assertTrue(start[0] > 0)
        assertTrue(start[2] == 0)
        compose.runOnIdle { phase.floatValue = 180f }
        val half = quadrants()
        assertTrue(half[2] > 0)
        assertTrue(half[0] == 0)
    }

    @Test
    fun arcRestsAtTwelveWithoutMotionInTheIndicatorColor() {
        val scheme = lightColorScheme()
        val marker = homeIndicatorColor(scheme.background)
        compose.setContent {
            MaterialTheme(colorScheme = scheme) {
                Box(Modifier.background(scheme.background)) {
                    HomeBotWorkArc("static", avatarSize = 52.dp, phase = null)
                }
            }
        }
        val pixels = compose.onNodeWithTag("home_bot_work_arc_static").captureToImage().toPixelMap()
        val cx = pixels.width / 2
        val cy = pixels.height / 2
        assertTrue((0 until cy).any { pixels[cx, it] == marker })
        assertTrue((cy + 1 until pixels.height).none { pixels[cx, it] == marker })
        assertTrue((0 until cx).none { pixels[it, cy] == marker })
    }
}
