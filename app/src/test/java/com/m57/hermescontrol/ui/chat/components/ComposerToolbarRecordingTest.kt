package com.m57.hermescontrol.ui.chat.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ComposerToolbarRecordingTest {
    @Test
    fun lockedRecordingHidesToolbar() {
        assertTrue(hidesToolbarWhileRecording(isRecordingVoice = true, isVoiceNoteLocked = true))
    }

    @Test
    fun holdRecordingKeepsToolbarForTheMicGesture() {
        assertFalse(hidesToolbarWhileRecording(isRecordingVoice = true, isVoiceNoteLocked = false))
    }

    @Test
    fun toolbarReturnsAfterRecordingEnds() {
        assertFalse(hidesToolbarWhileRecording(isRecordingVoice = false, isVoiceNoteLocked = true))
        assertFalse(hidesToolbarWhileRecording(isRecordingVoice = false, isVoiceNoteLocked = false))
    }
}
