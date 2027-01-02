package com.m57.hermescontrol.ui.chat.orbit

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.MediumTest
import com.m57.hermescontrol.data.model.VoiceLiveMode
import com.m57.hermescontrol.theme.AppDesign
import com.m57.hermescontrol.theme.HermesControlTheme
import com.m57.hermescontrol.voice.audio.CallAudioRoute
import com.m57.hermescontrol.voice.live.LiveSpeaker
import com.m57.hermescontrol.voice.live.VoiceLiveCaption
import com.m57.hermescontrol.voice.live.VoiceLivePhase
import com.m57.hermescontrol.voice.live.VoiceLiveUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Fork (homie): the Orbit live-call action group (route, mute, hang up) sits centred in the
 * screen with equal outer margins and equal gaps, at every phone width and large font scale.
 * Regression: the buttons used to hang inside the tooltip wrapper, where the row weight was
 * ignored and the whole group was packed against the left edge.
 */
@RunWith(AndroidJUnit4::class)
@MediumTest
class OrbitLiveCallLayoutTest {
    @get:Rule
    val rule = createComposeRule()

    private val actionTags =
        listOf("voice_live_route_button", "voice_live_mute_button", "voice_live_hangup_button")

    @Test
    fun actionsAreCentredWithEqualGapsAcrossWidths() {
        var design by mutableStateOf(AppDesign.ORBIT)
        var widthDp by mutableStateOf(320)
        var fontScale by mutableStateOf(1f)
        rule.setContent {
            HermesControlTheme(appDesign = design) {
                val base = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale)) {
                    Box(Modifier.requiredSize(widthDp.dp, 800.dp).testTag("frame")) {
                        OrbitLiveCall(
                            state = callState(),
                            botName = "Reiseplaner",
                            avatar = {},
                            onCollapse = {},
                            onToggleMute = {},
                            onSelectAudioRoute = {},
                            onToggleKeepScreenOn = {},
                            onHangUp = {},
                        )
                    }
                }
            }
        }
        for (currentDesign in AppDesign.entries) {
            design = currentDesign
            for ((width, scale) in listOf(320 to 1f, 360 to 1f, 390 to 1f, 412 to 1f, 320 to 2f, 412 to 2f)) {
                widthDp = width
                fontScale = scale
                rule.waitForIdle()
                val pxPerDp = with(rule.density) { 1.dp.toPx() }
                val frame = rule.onNodeWithTag("frame", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
                val bounds =
                    actionTags.map {
                        rule.onNodeWithTag(it, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
                    }
                val label = "design=${currentDesign.id} w=${width}dp fontScale=$scale"
                val leftGap = bounds.first().left - frame.left
                val rightGap = frame.right - bounds.last().right
                assertEquals("$label: outer margins differ", leftGap, rightGap, pxPerDp)
                val gapOne = bounds[1].left - bounds[0].right
                val gapTwo = bounds[2].left - bounds[1].right
                assertEquals("$label: gaps differ", gapOne, gapTwo, pxPerDp)
                assertTrue("$label: gap collapsed", gapOne >= 12.dp.value * pxPerDp)
                bounds.forEach { node ->
                    assertTrue("$label: touch target too small", node.width >= 48.dp.value * pxPerDp)
                    assertTrue("$label: touch target too small", node.height >= 48.dp.value * pxPerDp)
                }
            }
        }
    }

    @Test
    fun actionsKeepTheirCallbacks() {
        var routeSelected = false
        var muteToggled = false
        var hungUp = false
        rule.setContent {
            HermesControlTheme(appDesign = AppDesign.CLASSIC) {
                OrbitLiveCall(
                    state = callState(),
                    botName = "Reiseplaner",
                    avatar = {},
                    onCollapse = {},
                    onToggleMute = { muteToggled = true },
                    onSelectAudioRoute = { routeSelected = true },
                    onToggleKeepScreenOn = {},
                    onHangUp = { hungUp = true },
                )
            }
        }
        rule.onNodeWithTag("voice_live_route_button").performClick()
        rule.onNodeWithTag("voice_live_mute_button").performClick()
        rule.onNodeWithTag("voice_live_hangup_button").performClick()
        rule.waitForIdle()
        assertTrue(routeSelected)
        assertTrue(muteToggled)
        assertTrue(hungUp)
    }

    private fun callState() =
        VoiceLiveUiState(
            phase = VoiceLivePhase.LISTENING,
            engine = VoiceLiveMode.GEMINI_LIVE,
            voice = "Kore",
            showTranscript = true,
            audioRoute = CallAudioRoute.SPEAKER,
            elapsedSeconds = 134,
            captions =
                listOf(
                    VoiceLiveCaption(
                        id = "1",
                        speaker = LiveSpeaker.USER,
                        text = "Wie viel Zeit sollten wir für den Tempel einplanen?",
                    ),
                ),
        )
}
