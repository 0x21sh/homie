package com.m57.hermescontrol.theme

import androidx.compose.ui.graphics.Color

// Shared color tokens — only what code OUTSIDE the theme presets consumes.
// The preset palettes themselves are self-contained template fills in
// presets/ (see PaletteTemplate.kt); they don't import from here.

// Semantic status colors (always brand-defined).
val StatusGreen = Color(0xFF3DDC84)
val StatusGreenContainer = Color(0xFF143A23)
val StatusRed = Color(0xFFFF5C5C)
val StatusRedContainer = Color(0xFF3D1414)
val StatusYellow = Color(0xFFFFB627)
val StatusYellowContainer = Color(0xFF3D2F0F)
val StatusBlue = Color(0xFF4DA8FF)
val StatusBlueContainer = Color(0xFF0F2A3D)
val StatusGrey = Color(0xFF9E9E9E)
val StatusGreyDark = Color(0xFF1A1A24)
val StatusGreyLight = Color(0xFFF5F5F5)

// Chat-specific fallback tokens (default theme surface text colors).
val DarkOnSurface = Color(0xFFE8E6EE)
val LightOnSurface = Color(0xFF1A1A24)

// Syntax highlighting tokens (code blocks) — VS Code Dark+ palette — good
// general readability across all presets. Consumed by CodeBlockCard.
val CodeKeyword = Color(0xFF569CD6) // blue — for val, fun, class, etc.
val CodeString = Color(0xFFCE9178) // orange — for "string literals"
val CodeComment = Color(0xFF6A9955) // green — for // comments
val CodeNumber = Color(0xFFB5CEA8) // light green — for 42, 0xFF
val CodePunctuation = Color(0xFFD4D4D4) // gray — for {, (, ;, etc.

// Code block / terminal surface colors (issue #659).
val CodeTerminalBg = Color(0xFF1E1E1E)
val CodeTerminalBorder = Color(0xFF333333)
val CodeTerminalText = Color(0xFFD4D4D4)
val CodeTerminalMuted = Color(0xFF808080)

// Diff viewer tokens (issue #738).
val CodeDiffAddBg = Color(0x263DDC84)
val CodeDiffAddText = Color(0xFF3DDC84)
val CodeDiffDeleteBg = Color(0x26FF5C5C)
val CodeDiffDeleteText = Color(0xFFFF5C5C)
val CodeDiffHunkBg = Color(0x264DA8FF)
val CodeDiffHunkText = Color(0xFF4DA8FF)

// Custom vector icons — default fill for hand-declared ImageVector icons
// (e.g. NeurologyIcon). Mirrors Material's own icon set: vectors are drawn
// opaque black and Icon()'s tint (LocalContentColor) replaces the RGB at
// draw time — only the alpha channel survives, so this must stay opaque.
val IconDefaultFill = Color.Black

/**
 * Safely parse a hex color string (#RGB, #RRGGBB, or #AARRGGBB), returning [fallback] if invalid.
 */
fun parseHexColor(
    hex: String?,
    fallback: Color,
): Color {
    if (hex.isNullOrBlank()) return fallback
    val clean = hex.removePrefix("#").trim()
    return try {
        val parsed = clean.toLong(16)
        when (clean.length) {
            6 -> Color((0xFF000000 or parsed).toInt())
            8 -> Color(parsed.toInt())
            else -> fallback
        }
    } catch (_: Exception) {
        fallback
    }
}

private val HSL_COLOR =
    Regex("""^hsla?\(\s*([\d.]+)(?:deg)?[\s,]+([\d.]+)%[\s,]+([\d.]+)%\s*(?:[,/]\s*[\d.]+%?\s*)?\)$""")

/**
 * Parse a project color chosen in the desktop app: CSS `hsl(210 68% 58%)` (space or comma
 * separated) or hex. Returns null for anything else so callers can simply omit the accent.
 */
fun parseProjectColor(raw: String?): Color? {
    val value = raw?.trim().orEmpty()
    if (value.isEmpty()) return null
    if (value.startsWith("#")) return parseHexColor(value, Color.Unspecified).takeIf { it != Color.Unspecified }
    val match = HSL_COLOR.matchEntire(value.lowercase()) ?: return null
    val (hue, saturation, lightness) = match.destructured
    val h = hue.toFloatOrNull() ?: return null
    val s = saturation.toFloatOrNull()?.div(100f) ?: return null
    val l = lightness.toFloatOrNull()?.div(100f) ?: return null
    if (h !in 0f..360f || s !in 0f..1f || l !in 0f..1f) return null
    return Color.hsl(h % 360f, s, l)
}

/** Pure white glyph for filled accent controls (composer action button) when it is legible on the preset primary. */
val GlyphWhite = Color(0xFFFFFFFF)

// Central dark canvas: the background upstream gets from dynamicDarkColorScheme() with the stock system
// palette (measured #121318) — neutral, no green cast, not pure black. Dark* steps follow that scheme.
val DarkCanvasBase = Color(0xFF121318)
val DarkCanvasLowest = Color(0xFF0D0E13)
val DarkCanvasLow = Color(0xFF1A1B20)
val DarkCanvasHigh = Color(0xFF282A2F)
val DarkCanvasHighest = Color(0xFF33353A)

// Bot shell: neutral Slate Dark palette (aligned with DefaultScheme) to avoid harsh pure black/white contrast.
val HomeCanvas = DarkCanvasBase
val HomeChatCanvas = DarkCanvasBase
val HomeInk = Color(0xFFDEE3E5)
val HomeMuted = Color(0xFFBEC8CA)
val HomeBubble = DarkCanvasHigh

// Outgoing (user) chat bubble: desaturated slate blue instead of vivid royal blue (7.1:1 contrast with HomeInk).
val HomeBubbleUser = Color(0xFF2F4A61)
val HomeChip = DarkCanvasLow
val HomeInboxUnread = Color(0xFFFF9F0A)
internal val HomeIndicatorBurntOrange = Color(0xFFA44400)
internal val HomeIndicatorDeepOrange = Color(0xFF431600)
val HomeField = DarkCanvasLow
val HomeHairline = DarkCanvasHighest

// Outline of fields and outlined controls (non-text, 3:1); the hairline stays for dividers.
val HomeOutline = Color(0xFF889294)
val HomeAccent = Color(0xFFA3C9EC)
val HomeSecondary = Color(0xFFB2CBD0)

// Light bot shell: the Slate light roles, so Home, chat and bot settings share one light look.
val HomeLightCanvas = Color(0xFFF5FAFC)
val HomeLightField = Color(0xFFE9EEF0)
val HomeLightBubble = Color(0xFFE3E8EA)
val HomeLightHighest = Color(0xFFDEE3E5)
val HomeLightInk = Color(0xFF171C1E)
val HomeLightMuted = Color(0xFF3F484A)
val HomeLightAccent = Color(0xFF3B6184)
val HomeLightBubbleUser = Color(0xFFD0E4F7)
val HomeLightOnBubbleUser = Color(0xFF0E1D2A)
val HomeLightSecondary = Color(0xFF4A6367)
val HomeLightOutline = Color(0xFF6F797B)
val HomeLightOnAccent = Color(0xFFFFFFFF)

// Long-press overlay dim: always black so the focused message pops in light and dark themes.
val LongPressScrim = Color.Black
