package com.m57.hermescontrol.theme

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Fork (homie): the app-wide design surface selected under Einstellungen → Darstellung → App-Design.
 *
 * [CLASSIC] keeps the classic Homie layout; [ORBIT] is the four-destination layout.
 * Independent of light/dark, the simple/advanced view mode, fonts and bot colours.
 * [id] is persisted; never rename an id.
 */
enum class AppDesign(
    val id: String,
) {
    CLASSIC("classic"),
    ORBIT("orbit"),
    ;

    companion object {
        /** A fresh install and any missing or unknown stored value use the classic layout. */
        val DEFAULT = CLASSIC

        fun fromId(id: String?): AppDesign = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

/** The design currently painted; provided by [HermesControlTheme] so it recomposes live. */
val LocalAppDesign = staticCompositionLocalOf { AppDesign.DEFAULT }
