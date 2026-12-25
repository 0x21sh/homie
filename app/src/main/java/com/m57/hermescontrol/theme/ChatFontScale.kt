package com.m57.hermescontrol.theme

import kotlin.math.abs

/** Chat text size until the user picks one. */
const val DEFAULT_CHAT_FONT_SCALE: Float = 1.15f

/**
 * Discrete scales used for pinch-to-zoom in the chat transcript (issue #1004).
 * Each one is also a stop of the settings slider.
 */
val CHAT_FONT_SCALE_PRESETS: List<Float> = listOf(0.85f, 1.0f, DEFAULT_CHAT_FONT_SCALE, 1.2f, 1.3f, 1.5f)

/** Index of [DEFAULT_CHAT_FONT_SCALE], used as the fallback for unknown input. */
const val DEFAULT_CHAT_FONT_SCALE_INDEX: Int = 2

/** Index of the preset closest to [scale]; non-finite input resolves to the default. */
fun chatFontScaleIndex(scale: Float): Int {
    if (!scale.isFinite()) return DEFAULT_CHAT_FONT_SCALE_INDEX
    return CHAT_FONT_SCALE_PRESETS
        .indices
        .minByOrNull { abs(CHAT_FONT_SCALE_PRESETS[it] - scale) }
        ?: DEFAULT_CHAT_FONT_SCALE_INDEX
}

/** The preset at [index], clamped into range. */
fun chatFontScaleForIndex(index: Int): Float =
    CHAT_FONT_SCALE_PRESETS[index.coerceIn(0, CHAT_FONT_SCALE_PRESETS.lastIndex)]
