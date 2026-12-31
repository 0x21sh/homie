package com.m57.hermescontrol.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * Full Material 3 type hierarchy — every style explicitly tuned so the
 * app stops inheriting Compose defaults.
 *
 * Letter spacing is tighter than M3 defaults (modern look), line heights are
 * comfortable for long-form.
 */
val Typography = typographyFor(FontFamily.Default)

/** Same hierarchy with every style set to [family] (the user's app font). */
fun typographyFor(family: FontFamily): Typography =
    Typography(
        fontFamily = family,
        // Display — hero numbers, big stats
        displayLarge =
            TextStyle(
                fontFamily = family,
                fontWeight = FontWeight.Bold,
                fontSize = 44.sp,
                lineHeight = 52.sp,
                letterSpacing = (-0.5).sp,
            ),
        displayMedium =
            TextStyle(
                fontFamily = family,
                fontWeight = FontWeight.Bold,
                fontSize = 36.sp,
                lineHeight = 44.sp,
                letterSpacing = (-0.25).sp,
            ),
        displaySmall =
            TextStyle(
                fontFamily = family,
                fontWeight = FontWeight.SemiBold,
                fontSize = 30.sp,
                lineHeight = 38.sp,
                letterSpacing = 0.sp,
            ),
        // Headline — empty-state titles, screen intros
        headlineLarge =
            TextStyle(
                fontFamily = family,
                fontWeight = FontWeight.SemiBold,
                fontSize = 28.sp,
                lineHeight = 36.sp,
                letterSpacing = 0.sp,
            ),
        headlineMedium =
            TextStyle(
                fontFamily = family,
                fontWeight = FontWeight.SemiBold,
                fontSize = 28.sp,
                lineHeight = 36.sp,
                letterSpacing = 0.sp,
            ),
        headlineSmall =
            TextStyle(
                fontFamily = family,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
                lineHeight = 30.sp,
                letterSpacing = (-0.48).sp,
            ),
        // Title — TopAppBar, card headings
        titleLarge =
            TextStyle(
                fontFamily = family,
                fontWeight = FontWeight.SemiBold,
                fontSize = 20.sp,
                lineHeight = 26.sp,
                letterSpacing = (-0.3).sp,
            ),
        titleMedium =
            TextStyle(
                fontFamily = family,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                letterSpacing = 0.sp,
            ),
        titleSmall =
            TextStyle(
                fontFamily = family,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                letterSpacing = 0.sp,
            ),
        // Body — primary reading
        bodyLarge =
            TextStyle(
                fontFamily = family,
                fontWeight = FontWeight.Normal,
                fontSize = 15.5.sp,
                lineHeight = 24.sp,
                letterSpacing = 0.sp,
            ),
        bodyMedium =
            TextStyle(
                fontFamily = family,
                fontWeight = FontWeight.Normal,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                letterSpacing = 0.2.sp,
            ),
        bodySmall =
            TextStyle(
                fontFamily = family,
                fontWeight = FontWeight.Medium,
                fontSize = 12.5.sp,
                lineHeight = 16.sp,
                letterSpacing = 0.sp,
            ),
        // Label — buttons, chips, captions
        labelLarge =
            TextStyle(
                fontFamily = family,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                letterSpacing = 0.1.sp,
            ),
        labelMedium =
            TextStyle(
                fontFamily = family,
                fontWeight = FontWeight.Medium,
                fontSize = 12.5.sp,
                lineHeight = 16.sp,
                letterSpacing = 0.sp,
            ),
        labelSmall =
            TextStyle(
                fontFamily = family,
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                lineHeight = 16.sp,
                letterSpacing = 0.5.sp,
            ),
    )

/** Family for long-form chat reading text, set by [HermesControlTheme] from the app font. */
val LocalReadingFontFamily = staticCompositionLocalOf<FontFamily> { FontFamily.Default }

/** Emphasis (markdown bold) in reading text: Medium 500, never heavier; body stays Regular 400. */
val ReadingEmphasisWeight = FontWeight.Medium

/** Minimum size of chat reading text before the chat scale slider multiplies it. */
val ReadingFontSize = 15.5.sp

/** ~1.5 line height for chat reading text. */
val ReadingLineHeight = 24.sp

/**
 * [base] with the body styles turned into chat reading styles: [family], 15.5 sp, 24 sp line height,
 * Regular 400. Labels, titles and bodySmall (dates, status lines) keep the UI family.
 */
fun readingTypography(
    base: Typography,
    family: FontFamily,
    readingSize: TextUnit = ReadingFontSize,
): Typography {
    val reading =
        base.bodyLarge.copy(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontSize = readingSize,
            lineHeight = ReadingLineHeight,
            letterSpacing = 0.sp,
        )
    return base.copy(bodyLarge = reading, bodyMedium = reading)
}

/** Renders [content] (chat message prose) with the reading typography of the current app font. */
@Composable
fun ChatReadingTypography(content: @Composable () -> Unit) {
    val base = MaterialTheme.typography
    val family = LocalReadingFontFamily.current
    // Classic keeps main's 16 sp reading size; the new designs read at 15.5 sp.
    val readingSize = if (LocalAppDesign.current == AppDesign.CLASSIC) 16.sp else ReadingFontSize
    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme,
        shapes = MaterialTheme.shapes,
        typography = remember(base, family, readingSize) { readingTypography(base, family, readingSize) },
        content = content,
    )
}
