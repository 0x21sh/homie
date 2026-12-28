package com.m57.hermescontrol.ui.common

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Fork (homie): one-shot request to focus the chat composer (and raise the keyboard) the next time
 * a chat composes. Set by the home "new message" button right before it navigates; the composer
 * consumes it once, so a later chat opened the normal way does not pop the keyboard.
 */
object ComposerFocusRequest {
    var pending by mutableStateOf(false)
        private set

    fun request() {
        pending = true
    }

    /** Returns true once per [request]. */
    fun consume(): Boolean {
        if (!pending) return false
        pending = false
        return true
    }

    fun clear() {
        pending = false
    }
}

/** Fork (homie): wait for the chat frame to attach the composer before focusing it. */
const val COMPOSER_FOCUS_DELAY_MS = 150L
