package com.m57.hermescontrol.data.local

import com.m57.hermescontrol.data.model.VoiceInputMode
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ComposerKeyboardBehaviorTest {
    @Before
    fun setUp() = ComposerKeyboardBehavior.resetForTest()

    @After
    fun tearDown() = ComposerKeyboardBehavior.resetForTest()

    @Test
    fun onByDefault() {
        assertTrue(ComposerKeyboardBehavior.isCollapseAfterSendEnabled())
    }

    @Test
    fun settingControlsCollapseAfterSend() {
        ComposerKeyboardBehavior.setCollapseAfterSend(false)
        assertFalse(shouldCollapseKeyboardAfterSend(ComposerKeyboardBehavior.isCollapseAfterSendEnabled()))
        ComposerKeyboardBehavior.setCollapseAfterSend(true)
        assertTrue(shouldCollapseKeyboardAfterSend(ComposerKeyboardBehavior.isCollapseAfterSendEnabled()))
    }

    @Test
    fun armedAutoSendKeepsKeyboardDownAfterRecordingWhenEnabled() {
        assertFalse(shouldRestoreKeyboardAfterRecording(true, true, autoSendArmed = true, draftAtStart = false))
    }

    @Test
    fun disabledSettingRestoresKeyboardAsBefore() {
        assertTrue(shouldRestoreKeyboardAfterRecording(true, false, autoSendArmed = true, draftAtStart = false))
    }

    @Test
    fun sentVoiceMessageCollapsesKeyboardWithoutAutoSendDictation() {
        assertTrue(shouldCollapseKeyboardAfterVoiceNoteSend(true, VoiceInputMode.VOICE_MESSAGE, false))
    }

    @Test
    fun autoSentDictationClipCollapsesKeyboard() {
        assertTrue(shouldCollapseKeyboardAfterVoiceNoteSend(true, VoiceInputMode.GATEWAY, true))
        assertTrue(shouldCollapseKeyboardAfterVoiceNoteSend(true, VoiceInputMode.ON_DEVICE, true))
    }

    @Test
    fun clipTranscribedForReviewKeepsKeyboard() {
        assertFalse(shouldCollapseKeyboardAfterVoiceNoteSend(true, VoiceInputMode.GATEWAY, false))
        assertFalse(shouldCollapseKeyboardAfterVoiceNoteSend(true, VoiceInputMode.ON_DEVICE, false))
    }

    @Test
    fun disabledSettingKeepsKeyboardForEveryVoiceMode() {
        VoiceInputMode.entries.forEach { mode ->
            assertFalse(shouldCollapseKeyboardAfterVoiceNoteSend(false, mode, true))
        }
    }

    @Test
    fun dictationIntoExistingDraftRestoresKeyboard() {
        // A non-empty draft is never auto-sent, so the user keeps typing.
        assertTrue(shouldRestoreKeyboardAfterRecording(true, true, autoSendArmed = true, draftAtStart = true))
        assertTrue(shouldRestoreKeyboardAfterRecording(true, true, autoSendArmed = false, draftAtStart = false))
        assertFalse(shouldRestoreKeyboardAfterRecording(false, true, autoSendArmed = false, draftAtStart = false))
    }
}
