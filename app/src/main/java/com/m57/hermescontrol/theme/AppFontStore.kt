package com.m57.hermescontrol.theme

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Central in-memory holder for the app font selected in Settings > Appearance.
 *
 * The Appearance picker reports changes here; applying the font app-wide and
 * persisting the choice across restarts is handled by the follow-up task.
 */
object AppFontStore {
    private val _font = MutableStateFlow(AppFont.DEFAULT)
    val font: StateFlow<AppFont> = _font.asStateFlow()

    fun setFont(font: AppFont) {
        _font.value = font
    }
}
