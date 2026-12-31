package com.m57.hermescontrol.ui.home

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
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Fork (homie): the classic home activity button draws the feed icon (design proposal 2,
 * "Ereignisliste"): three dots at cx=5 with a rounded bar each, the third bar shorter than the
 * other two. The pixel checks guard the layout that makes it read as a feed instead of a reload.
 */
@RunWith(AndroidJUnit4::class)
@Config(application = android.app.Application::class, qualifiers = "w411dp-h891dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeActivityFeedIconTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun threeDotsAndBarsWithAShorterThirdRow() {
        rule.setContent {
            Box(
                modifier =
                    Modifier
                        .size(240.dp)
                        .background(Color.White)
                        .testTag("feed_icon"),
            ) {
                Icon(
                    imageVector = HomeActivityFeedIcon,
                    contentDescription = null,
                    tint = Color.Black,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        val pixels = rule.onNodeWithTag("feed_icon").captureToImage().toPixelMap()
        val scale = pixels.width / 24f
        val inkAt = { x: Float, y: Float -> pixels[(x * scale).toInt(), (y * scale).toInt()].red }

        // Every row: the dot at cx=5 and its bar are inked.
        for (y in listOf(6f, 12f, 18f)) {
            assertTrue("dot at y=$y is not inked", inkAt(5f, y) < 0.2f)
            assertTrue("bar at y=$y is not inked", inkAt(12f, y) < 0.2f)
        }
        // First row reaches x=20, the third stops at x=16.
        assertTrue("first bar ends early", inkAt(18.5f, 6f) < 0.2f)
        assertTrue("third bar is as long as the others", inkAt(18.5f, 18f) > 0.9f)
        // The gap between dot and bar, and the space above the first row, stay clear.
        assertTrue("dot and bar run together", inkAt(7.6f, 6f) > 0.9f)
        assertTrue("first row sits too high", inkAt(14f, 3f) > 0.9f)
    }
}
