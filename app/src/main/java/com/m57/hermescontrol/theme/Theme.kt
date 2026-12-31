package com.m57.hermescontrol.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import com.m57.hermescontrol.ui.common.ProvideAppHaptics
import kotlinx.serialization.Serializable

@Serializable
enum class ThemePreference { SYSTEM, LIGHT, DARK }

val LocalThemePreference = compositionLocalOf { ThemePreference.SYSTEM }
val LocalChatFontScale = compositionLocalOf { DEFAULT_CHAT_FONT_SCALE }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HermesControlTheme(
    themePreference: ThemePreference = LocalThemePreference.current,
    chatFontScale: Float = LocalChatFontScale.current,
    chatBubbleStyle: ChatBubbleStyle = ChatBubbleStyle.SOLID,
    appFont: AppFont = AppFont.DEFAULT,
    appDesign: AppDesign = LocalAppDesign.current,
    content: @Composable () -> Unit,
) {
    val darkTheme =
        when (themePreference) {
            ThemePreference.SYSTEM -> isSystemInDarkTheme()
            ThemePreference.LIGHT -> false
            ThemePreference.DARK -> true
        }
    val colorScheme = remember(appDesign, darkTheme) { colorSchemeForDesign(appDesign, darkTheme) }
    val statusColors = remember(appDesign, darkTheme) { statusColorsForDesign(appDesign, darkTheme) }

    CompositionLocalProvider(
        LocalAppDesign provides appDesign,
        LocalThemePreference provides themePreference,
        LocalChatFontScale provides chatFontScale,
        LocalReadingFontFamily provides appFont.readingFamily,
        LocalAppFont provides appFont,
        LocalChatBubbleStyle provides chatBubbleStyle,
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
) = when (design) {
    AppDesign.CLASSIC -> classicColorScheme(dark)
    AppDesign.ORBIT -> orbitColorScheme(dark)
}

internal fun statusColorsForDesign(
    design: AppDesign,
    dark: Boolean,
) = when (design) {
    AppDesign.CLASSIC -> classicStatusColors(dark)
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
