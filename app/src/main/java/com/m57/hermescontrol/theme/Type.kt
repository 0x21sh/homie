package com.m57.hermescontrol.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/** Family for long-form chat reading text, set by [HermesControlTheme] from the app font. */
val LocalReadingFontFamily = staticCompositionLocalOf<FontFamily> { FontFamily.Default }

/** Emphasis (markdown bold) in reading text: Medium 500, never heavier; body stays Regular 400. */
val ReadingEmphasisWeight = FontWeight.Medium

/** Minimum size of chat reading text before the chat scale slider multiplies it. */
val ReadingFontSize = 15.5.sp

/** ~1.5 line height for chat reading text. */
val ReadingLineHeight = 24.sp

/**
 * [base] with the body styles turned into chat reading styles: [family], [readingSize], 24 sp line height,
 * Regular 400. Labels, titles and bodySmall (dates, status lines) keep the UI family.
 */
fun readingTypography(
    base: Typography,
    family: FontFamily,
    readingSize: TextUnit,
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
    val readingSize = readingSizeForDesign(LocalAppDesign.current)
    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme,
        shapes = MaterialTheme.shapes,
        typography = remember(base, family, readingSize) { readingTypography(base, family, readingSize) },
        content = content,
    )
}

internal fun readingSizeForDesign(design: AppDesign): TextUnit =
    when (design) {
        AppDesign.CLASSIC -> 16.sp
        AppDesign.ORBIT -> ReadingFontSize
    }
