package com.m57.hermescontrol.ui.chat.grok

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.model.VoiceLiveMode
import com.m57.hermescontrol.theme.HermesControlTheme
import com.m57.hermescontrol.voice.live.LiveSpeaker
import com.m57.hermescontrol.voice.live.VoiceLiveCaption
import com.m57.hermescontrol.voice.live.VoiceLivePhase
import com.m57.hermescontrol.voice.live.VoiceLiveUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Fork (homie): Grok × Gemini chat chrome — header pill and the floating live-voice dock. */
@RunWith(AndroidJUnit4::class)
class GrokGeminiChatTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun liveState(
        engine: VoiceLiveMode = VoiceLiveMode.GEMINI_LIVE,
        voice: String = "Kore",
        muted: Boolean = false,
    ) = VoiceLiveUiState(
        phase = VoiceLivePhase.LISTENING,
        engine = engine,
        voice = voice,
        isMuted = muted,
        captions =
            listOf(
                VoiceLiveCaption(id = "c1", speaker = LiveSpeaker.USER, text = "Fass die Punkte zusammen"),
                VoiceLiveCaption(id = "c2", speaker = LiveSpeaker.ASSISTANT, text = "Klar, hier sind sie."),
            ),
    )

    @Test
    fun headerPill_showsNameAndModelChip_andOpensTheModelPicker() {
        var modelTaps = 0
        rule.setContent {
            HermesControlTheme {
                GrokChatHeaderPill(
                    modelLabel = "gpt-5",
                    onModelTap = { modelTaps++ },
                    name = { Text("Cody") },
                )
            }
        }
        rule.onNodeWithText("Cody").assertIsDisplayed()
        rule
            .onNodeWithContentDescription(context.getString(R.string.chat_header_model_pill_desc, "gpt-5"))
            .assertIsDisplayed()
        rule.onNodeWithTag("chat_header_model_pill").performClick()
        assertEquals(1, modelTaps)
    }

    @Test
    fun liveDock_showsDialogAndCopiesTheJoinedTranscript() {
        var copied: String? = null
        rule.setContent {
            HermesControlTheme {
                GrokLiveVoiceDock(
                    state = liveState(),
                    onExpand = {},
                    onToggleMute = {},
                    onHangUp = {},
                    onSelectVoice = {},
                    onCopyTranscript = { copied = it },
                )
            }
        }
        rule.onNodeWithText("Fass die Punkte zusammen").assertIsDisplayed()
        rule.onNodeWithText("Klar, hier sind sie.").assertIsDisplayed()
        rule.onNodeWithTag("grok_live_copy_transcript").performClick()
        val you = context.getString(R.string.chat_live_speaker_you)
        val bot = context.getString(R.string.chat_live_speaker_assistant)
        assertEquals("$you: Fass die Punkte zusammen\n$bot: Klar, hier sind sie.", copied)
    }

    @Test
    fun liveDock_voiceChipCyclesToNextVoice_andMuteAndHangUpFire() {
        var selected: String? = null
        var muted = 0
        var hungUp = 0
        rule.setContent {
            HermesControlTheme {
                GrokLiveVoiceDock(
                    state = liveState(),
                    onExpand = {},
                    onToggleMute = { muted++ },
                    onHangUp = { hungUp++ },
                    onSelectVoice = { selected = it },
                    onCopyTranscript = {},
                )
            }
        }
        rule.onNodeWithTag("grok_live_voice_choice").performClick()
        assertEquals("Charon", selected)
        rule.onNodeWithTag("voice_live_pill_mute").performClick()
        rule.onNodeWithTag("voice_live_pill_hangup").performClick()
        assertEquals(1, muted)
        assertEquals(1, hungUp)
    }

    @Test
    fun liveDock_hidesVoiceChipWhenTheEngineIgnoresVoice_andExpandsOnPillTap() {
        var expanded = 0
        rule.setContent {
            HermesControlTheme {
                GrokLiveVoiceDock(
                    state = liveState(engine = VoiceLiveMode.GPT_LIVE, voice = ""),
                    onExpand = { expanded++ },
                    onToggleMute = {},
                    onHangUp = {},
                    onSelectVoice = {},
                    onCopyTranscript = {},
                )
            }
        }
        rule.onNodeWithTag("grok_live_voice_choice").assertDoesNotExist()
        rule.onNodeWithTag("voice_live_pill_expand").performClick()
        assertEquals(1, expanded)
    }

    @Test
    fun liveDock_mutedStateSaysSo() {
        rule.setContent {
            HermesControlTheme {
                GrokLiveVoiceDock(
                    state = liveState(muted = true),
                    onExpand = {},
                    onToggleMute = {},
                    onHangUp = {},
                    onSelectVoice = {},
                    onCopyTranscript = {},
                )
            }
        }
        rule.onNodeWithText(context.getString(R.string.chat_live_muted)).assertIsDisplayed()
    }
}
