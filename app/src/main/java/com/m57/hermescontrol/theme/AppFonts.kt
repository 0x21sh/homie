package com.m57.hermescontrol.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.m57.hermescontrol.R

/**
 * App-wide font catalog.
 *
 * Font-family names exposed to the UI / persisted settings:
 *  - "monospace"  -> platform generic monospace ([FontFamily.Monospace])
 *  - "sans-serif" -> platform generic sans-serif ([FontFamily.SansSerif])
 *  - "Manrope"    -> bundled Manrope static weights (res/font/manrope_*.ttf)
 *  - "Nunito"     -> bundled Nunito static weights (res/font/nunito_*.ttf)
 *
 * Manrope and Nunito are local assets (no runtime network request), licensed
 * under the SIL Open Font License 1.1 (see assets/fonts/OFL-*.txt).
 */
enum class AppFont(
    val id: String,
    val displayName: String,
    val family: FontFamily,
) {
    MONOSPACE("monospace", "Monospace", FontFamily.Monospace),
    SANS_SERIF("sans-serif", "Sans Serif", FontFamily.SansSerif),
    MANROPE("Manrope", "Manrope", ManropeFontFamily),
    NUNITO("Nunito", "Nunito", NunitoFontFamily),
    ;

    companion object {
        val DEFAULT: AppFont = SANS_SERIF
        private val byId = entries.associateBy { it.id }

        /** Resolves a persisted/selected family name; falls back to [DEFAULT]. */
        fun fromId(id: String?): AppFont = byId[id] ?: DEFAULT
    }
}


val ManropeFontFamily = FontFamily(
    Font(R.font.manrope_400, FontWeight.Normal),
    Font(R.font.manrope_500, FontWeight.Medium),
    Font(R.font.manrope_600, FontWeight.SemiBold),
    Font(R.font.manrope_700, FontWeight.Bold),
)

val NunitoFontFamily = FontFamily(
    Font(R.font.nunito_400, FontWeight.Normal),
    Font(R.font.nunito_500, FontWeight.Medium),
    Font(R.font.nunito_600, FontWeight.SemiBold),
    Font(R.font.nunito_700, FontWeight.Bold),
)

/** Referencable family names: "monospace", "sans-serif", "Manrope", "Nunito". */
val AppFontFamilies: Map<String, FontFamily> by lazy { AppFont.entries.associate { it.id to it.family } }
