package com.m57.hermescontrol.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.m57.hermescontrol.R

/** The app-wide font currently selected in Einstellungen → Darstellung. */
val LocalAppFont = staticCompositionLocalOf { AppFont.DEFAULT }

/**
 * App-wide font catalog.
 *
 * Font-family names exposed to the UI / persisted settings:
 *  - "standard"   -> Inter for UI and chat (design variant C); Literata stays selectable
 *  - "monospace"  -> platform generic monospace ([FontFamily.Monospace])
 *  - "sans-serif" -> platform generic sans-serif ([FontFamily.SansSerif])
 *  - "Manrope"    -> bundled Manrope static weights (res/font/manrope_*.ttf)
 *  - "Nunito"     -> bundled Nunito static weights (res/font/nunito_*.ttf), the default
 *  - "Inter"      -> bundled Inter static weights (res/font/inter_*.ttf)
 *  - "Literata"   -> bundled Literata static weights (res/font/literata_*.ttf)
 *
 * The bundled families are local assets (no runtime network request), licensed
 * under the SIL Open Font License 1.1 (see assets/fonts/OFL-*.txt).
 */
enum class AppFont(
    val id: String,
    val displayName: String,
    val family: FontFamily,
    /** Family for long-form chat reading text; equals [family] for every manual override. */
    val readingFamily: FontFamily = family,
) {
    STANDARD("standard", "Standard", InterFontFamily, InterFontFamily),
    MONOSPACE("monospace", "Monospace", FontFamily.Monospace),
    SANS_SERIF("sans-serif", "Sans Serif", FontFamily.SansSerif),
    MANROPE("Manrope", "Manrope", ManropeFontFamily),
    NUNITO("Nunito", "Nunito", NunitoFontFamily),
    INTER("Inter", "Inter", InterFontFamily),
    LITERATA("Literata", "Literata", LiterataFontFamily),
    ;

    companion object {
        val DEFAULT: AppFont = NUNITO
        private val byId = entries.associateBy { it.id }

        /** Resolves a persisted/selected family name; falls back to [DEFAULT]. */
        fun fromId(id: String?): AppFont = byId[id] ?: DEFAULT
    }
}

val ManropeFontFamily =
    FontFamily(
        Font(R.font.manrope_400, FontWeight.Normal),
        Font(R.font.manrope_500, FontWeight.Medium),
        Font(R.font.manrope_600, FontWeight.SemiBold),
        Font(R.font.manrope_700, FontWeight.Bold),
    )

val NunitoFontFamily =
    FontFamily(
        Font(R.font.nunito_400, FontWeight.Normal),
        Font(R.font.nunito_500, FontWeight.Medium),
        Font(R.font.nunito_600, FontWeight.SemiBold),
        Font(R.font.nunito_700, FontWeight.Bold),
    )

val InterFontFamily =
    FontFamily(
        Font(R.font.inter_400, FontWeight.Normal),
        Font(R.font.inter_500, FontWeight.Medium),
        Font(R.font.inter_600, FontWeight.SemiBold),
        Font(R.font.inter_700, FontWeight.Bold),
    )

val LiterataFontFamily =
    FontFamily(
        Font(R.font.literata_400, FontWeight.Normal),
        Font(R.font.literata_500, FontWeight.Medium),
        Font(R.font.literata_600, FontWeight.SemiBold),
        Font(R.font.literata_700, FontWeight.Bold),
    )

/** Referencable family names: "standard", "monospace", "sans-serif", "Manrope", "Nunito", "Inter", "Literata". */
val AppFontFamilies: Map<String, FontFamily> by lazy { AppFont.entries.associate { it.id to it.family } }
