package com.m57.hermescontrol.ui.chat.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Shared look of every "your voice is live" indicator: the collapsed live-call pill at the top
 * and the voice-note recording strip at the composer. Both read their accent here so the
 * waveform, level meter, record dot and timer stay the same colour instead of drifting apart.
 *
 * The positions differ on purpose: a running call is a global state that survives leaving the
 * chat's fullscreen sheet, so it floats under the top bar; a voice note belongs to the message
 * being composed and therefore replaces the input field.
 *
 * The colour is the theme's ink (`onSurface`): white on the dark canvas, near-black in light mode
 * so the timer stays readable. The orange home indicators are intentionally not used here.
 */
@Composable
internal fun voiceIndicatorColor(): Color = MaterialTheme.colorScheme.onSurface
