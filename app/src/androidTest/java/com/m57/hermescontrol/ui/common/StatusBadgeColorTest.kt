package com.m57.hermescontrol.ui.common

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.MediumTest
import com.m57.hermescontrol.data.model.SessionLiveStatus
import com.m57.hermescontrol.theme.HermesControlTheme
import com.m57.hermescontrol.theme.ThemePreference
import com.m57.hermescontrol.ui.sessions.components.SessionLiveStatusIndicator
import com.m57.hermescontrol.ui.sessions.components.badgeType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@MediumTest
class StatusBadgeColorTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun badgesRenderPillColors() {
        lateinit var scheme: ColorScheme
        composeTestRule.setContent {
            HermesControlTheme(themePreference = ThemePreference.LIGHT) {
                scheme = MaterialTheme.colorScheme
                // At 160 dpi the thin default-font strokes are all antialiased; render larger.
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density * 2)) {
                    Column {
                        StatusBadgeType.entries.forEach { type ->
                            StatusBadge(type.name, type, Modifier.testTag("badge_$type"))
                        }
                    }
                }
            }
        }
        StatusBadgeType.entries.forEach { type ->
            val (background, foreground) = type.pillTone().colors(scheme)
            assertRenderedPair("badge_$type", background.toArgb(), foreground.toArgb())
        }
    }

    @Test
    fun liveIndicatorsRenderPillColors() {
        lateinit var scheme: ColorScheme
        composeTestRule.setContent {
            HermesControlTheme(themePreference = ThemePreference.LIGHT) {
                scheme = MaterialTheme.colorScheme
                Column {
                    SessionLiveStatus.entries.forEach { SessionLiveStatusIndicator(it, it.name) }
                }
            }
        }
        SessionLiveStatus.entries.forEach { status ->
            val (background, foreground) = status.badgeType().pillTone().colors(scheme)
            assertRenderedPair("session_live_status_${status.name}", background.toArgb(), foreground.toArgb())
        }
    }

    private fun assertRenderedPair(
        tag: String,
        background: Int,
        foreground: Int,
    ) {
        // PR #1417: verify pixels as well as the palette mapping, so a renderer
        // switching back to accent-on-container cannot leave the contrast test green.
        val pixels = composeTestRule.onNodeWithTag(tag).captureToImage().toPixelMap()
        assertEquals("$tag must render the status fill", background, pixels[pixels.width / 2, 1].toArgb())
        assertTrue(
            "$tag must render the matching on-status text/icon",
            (0 until pixels.height).any { y ->
                (0 until pixels.width).any { x -> pixels[x, y].toArgb() == foreground }
            },
        )
    }
}
