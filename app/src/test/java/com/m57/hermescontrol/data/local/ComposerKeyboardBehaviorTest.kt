package com.m57.hermescontrol.data.local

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
    fun dictationIntoExistingDraftRestoresKeyboard() {
        // A non-empty draft is never auto-sent, so the user keeps typing.
        assertTrue(shouldRestoreKeyboardAfterRecording(true, true, autoSendArmed = true, draftAtStart = true))
        assertTrue(shouldRestoreKeyboardAfterRecording(true, true, autoSendArmed = false, draftAtStart = false))
        assertFalse(shouldRestoreKeyboardAfterRecording(false, true, autoSendArmed = false, draftAtStart = false))
    }
}
