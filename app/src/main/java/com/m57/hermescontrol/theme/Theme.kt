package com.m57.hermescontrol.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import com.m57.hermescontrol.ui.common.ProvideAppHaptics
import kotlinx.serialization.Serializable

@Serializable
enum class ThemePreference { SYSTEM, LIGHT, DARK }

val LocalThemePreference = compositionLocalOf { ThemePreference.SYSTEM }
val LocalChatFontScale = compositionLocalOf { DEFAULT_CHAT_FONT_SCALE }

/** The global accent as `#RRGGBB`; null keeps the design's own accent. */
val LocalAccentHex = compositionLocalOf<String?> { null }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HermesControlTheme(
    themePreference: ThemePreference = LocalThemePreference.current,
    chatFontScale: Float = LocalChatFontScale.current,
    chatBubbleStyle: ChatBubbleStyle = ChatBubbleStyle.SOLID,
    appFont: AppFont = AppFont.DEFAULT,
    appDesign: AppDesign = LocalAppDesign.current,
    accentHex: String? = LocalAccentHex.current,
    userBubbleTextHex: String? = null,
    haloPalette: HaloPalette = HaloPalette(),
    content: @Composable () -> Unit,
) {
    val darkTheme =
        when (themePreference) {
            ThemePreference.SYSTEM -> isSystemInDarkTheme()
            ThemePreference.LIGHT -> false
            ThemePreference.DARK -> true
        }
    val designScheme =
        remember(appDesign, darkTheme, accentHex) { colorSchemeForDesign(appDesign, darkTheme, accentHex) }
    val palette =
        remember(appDesign, haloPalette, userBubbleTextHex) {
            val userText = userBubbleTextHex?.let { parseHexColor(it, haloPalette.userText) }
            haloPalette.copy(userText = userText ?: haloPalette.userText).forDesign(appDesign)
        }
    val colorScheme = remember(designScheme, palette.normalText) { palette.applyNormalText(designScheme) }
    val statusColors =
        remember(appDesign, darkTheme, designScheme) { statusColorsForDesign(appDesign, darkTheme, designScheme) }

    CompositionLocalProvider(
        LocalAppDesign provides appDesign,
        LocalAccentHex provides accentHex,
        LocalThemePreference provides themePreference,
        LocalChatFontScale provides chatFontScale,
        LocalReadingFontFamily provides appFont.readingFamily,
        LocalAppFont provides appFont,
        LocalChatBubbleStyle provides chatBubbleStyle,
        LocalHaloPalette provides palette,
        LocalDefaultSurfaceText provides designScheme.onSurface,
        LocalHermesStatusColors provides statusColors,
        LocalSpacing provides SpacingDefaults,
        LocalMotion provides MotionDefaults,
    ) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = MotionScheme.expressive(),
            typography = remember(appDesign, appFont) { typographyForDesign(appDesign, appFont) },
            shapes = shapesForDesign(appDesign),
            content = { ProvideAppHaptics { content() } },
        )
    }
}

internal fun colorSchemeForDesign(
    design: AppDesign,
    dark: Boolean,
    accentHex: String? = null,
) = when (design) {
    AppDesign.CLASSIC -> {
        val accent = accentHex?.let { parseHexColor(it, Color.Unspecified) }?.takeIf { it != Color.Unspecified }
        applyAccent(classicColorScheme(dark), accent, dark)
    }

    // The global accent belongs to Halo; Orbit keeps its own tokens.
    AppDesign.ORBIT -> {
        orbitColorScheme(dark)
    }
}

internal fun statusColorsForDesign(
    design: AppDesign,
    dark: Boolean,
    scheme: ColorScheme = colorSchemeForDesign(design, dark),
) = when (design) {
    AppDesign.CLASSIC -> classicStatusColors(dark, scheme)
    AppDesign.ORBIT -> orbitStatusColors(dark)
}

internal fun typographyForDesign(
    design: AppDesign,
    appFont: AppFont,
) = when (design) {
    AppDesign.CLASSIC -> classicTypographyFor(appFont.family)
    AppDesign.ORBIT -> orbitTypography(appFont.family)
}

internal fun shapesForDesign(design: AppDesign) =
    when (design) {
        AppDesign.CLASSIC -> ClassicShapes
        AppDesign.ORBIT -> OrbitShapes
    }
