package com.m57.hermescontrol.ui.chat.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.m57.hermescontrol.theme.homeIndicatorColor

/**
 * Shared look of every "your voice is live" indicator: the collapsed live-call pill at the top
 * and the voice-note recording strip at the composer. Both read their accent here so the
 * waveform, level meter, record dot and timer stay the same orange instead of drifting apart.
 *
 * The positions differ on purpose: a running call is a global state that survives leaving the
 * chat's fullscreen sheet, so it floats under the top bar; a voice note belongs to the message
 * being composed and therefore replaces the input field.
 */
@Composable
internal fun voiceIndicatorColor(): Color = homeIndicatorColor(MaterialTheme.colorScheme.surface)
