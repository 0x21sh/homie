package com.m57.hermescontrol.theme

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Fork (homie): the app-wide design surface selected under Einstellungen → Darstellung → App-Design.
 *
 * [GROK_GEMINI] is the default floating-dock layout; [ORBIT] is the four-destination layout from
 * `docs/design/orbit`. Independent of light/dark, the simple/advanced view mode, fonts and bot colours.
 * [id] is persisted; never rename an id.
 */
enum class AppDesign(
    val id: String,
) {
    GROK_GEMINI("grok_gemini"),
    ORBIT("orbit"),
    ;

    companion object {
        /** A fresh install and any missing or unknown stored value use Grok × Gemini. */
        val DEFAULT = GROK_GEMINI

        fun fromId(id: String?): AppDesign = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

/** The design currently painted; provided by [HermesControlTheme] so it recomposes live. */
val LocalAppDesign = staticCompositionLocalOf { AppDesign.DEFAULT }
