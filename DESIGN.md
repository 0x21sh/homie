# Homie Design System

## Scope and sources of truth

This document defines visual and interaction requirements for new or changed UI.
It is not an architecture manual or a claim that every existing screen already
meets every requirement. Flag existing deviations when touching the relevant UI;
do not silently redesign unrelated screens.

- [README.md](README.md): installation and product overview; connection details live in the [wiki](https://github.com/Hy4ri/hermes-mobile/wiki).
- [CONTRIBUTING.md](CONTRIBUTING.md): contribution workflow and verification.
- [AGENTS.md](AGENTS.md): operational rules and architecture conventions.

Kotlin sources are authoritative for implemented token values and component APIs.
Use this document for intent; investigate and report conflicts rather than assuming
that either stale prose or an existing deviation grants permission to change behavior.

## Token source map

Use semantic Kotlin tokens, not copied hex values or a parallel web/CSS token set.
Android layout dimensions use `dp`; text sizes, line heights, and tracking use `sp`.

| Concern | Authoritative source |
| --- | --- |
| Mode selection | [Theme.kt](app/src/main/java/com/m57/hermescontrol/theme/Theme.kt) |
| Palettes, Material role mapping and status colors | [ClassicDesign.kt](app/src/main/java/com/m57/hermescontrol/theme/ClassicDesign.kt), [OrbitDesign.kt](app/src/main/java/com/m57/hermescontrol/theme/OrbitDesign.kt) |
| Shared component colors | [HomeScheme.kt](app/src/main/java/com/m57/hermescontrol/theme/HomeScheme.kt), [Color.kt](app/src/main/java/com/m57/hermescontrol/theme/Color.kt) |
| Semantic status model | [HermesStatusColors.kt](app/src/main/java/com/m57/hermescontrol/theme/HermesStatusColors.kt) |
| Terminal, code, and diff colors | [Color.kt](app/src/main/java/com/m57/hermescontrol/theme/Color.kt) |
| Typography | `classicTypographyFor`, `orbitTypography`, chat reading styles in [Type.kt](app/src/main/java/com/m57/hermescontrol/theme/Type.kt) |
| Spacing and shapes | [Spacing.kt](app/src/main/java/com/m57/hermescontrol/theme/Spacing.kt), `ClassicShapes`, `OrbitShapes` |
| Motion | [Motion.kt](app/src/main/java/com/m57/hermescontrol/theme/Motion.kt) |

## Overview
Homie (`com.m57.hermescontrol`) is a native Android client for the Hermes Agent platform. Prioritize useful information density, clear touch interactions, and timely, honest feedback over decorative visual noise. Density must not compromise accessibility.

The visual language adopts applicable Material 3 Expressive components, adapted for developer utilities:
- **Tone**: Technical, focused, utilitarian, crisp.
- **Form Factors**: Verify changed layouts at narrow phone widths and larger window sizes; Navigation 3 alone does not establish adaptive-layout support.
- **Core Principle**: Zero fluff. Fast render cycles, explicit states, flat surfaces, and zero visual ambiguity.

### Material 3 Expressive

`MaterialExpressiveTheme` receives the existing explicit palettes, typography,
shape scale, and Expressive motion scheme. It does not replace those tokens with
baseline Expressive colors or type sizes. Use native components and the shared
adapters in `ui/common/`; do not draw parallel approximations of Material controls.
Compose animations respect the platform's animator duration scale; do not add
independent animation loops.

- **Settings index**: interactive segmented Material list rows group destinations
  with native press-shape feedback, tonal surfaces, and `titleMedium` labels.
  Current-setting summaries and destinations are unchanged.
- **Chat composer**: standard action buttons use Material's expressive press
  shapes. The primary action changes its outline between voice, send, and stop
  using the theme's fast spatial motion; glyph crossfades use fast effects motion.
  Its gesture-owning container stays composed throughout voice recording.
- **Density**: composer actions have 48dp targets. At narrow widths or enlarged
  system text, the model/reasoning pill gets its own line rather than losing its
  label to fixed action targets. Normal-width chat keeps the single-row toolbar.
  Chat text, message surfaces, global type sizes, B4 scaffolding, dropdowns, and
  the no-FAB rule stay unchanged.
- **Buttons**: filled, tonal, outlined, text, and standard icon actions use shared
  native press-shape adapters. Existing explicit shapes, padding, colors, enabled
  states, callbacks, and tooltips remain owned by the caller. Disabled icon actions
  inherit Material's disabled foreground rather than the enabled tint.
- **Progress**: inline circular progress uses native wavy indicators. Linear progress uses
  straight Material bars with rounded ends and animates changes to determinate values.
  Unknown-length work stays indeterminate. Shared full-screen `LoadingState` uses the native morphing
  loading indicator. Existing skeleton loading remains a content placeholder.
- **Choices**: existing single-choice segmented groups use connected native
  `ButtonGroup` / `ToggleButton` shapes and press motion, retaining one real
  selection. Narrow or enlarged-text groups scroll horizontally rather than hide
  options. Unselected choice labels use the existing `onSurface` token because
  native `onSurfaceVariant` misses normal-text contrast on Gruvbox's container.
  Other native state colors are retained. Switches retain native motion and show a decorative check in the
  checked thumb, in addition to their native accessibility state.
- **Other native controls**: sliders retain Material's current thumb, track,
  ticks, stop indicator, ranges, steps, and callbacks. Existing checkboxes, radios,
  chips, tabs, menus, dialogs, sheets, tooltips, and navigation keep their native
  implementations and themed motion. They have no separate Expressive variant
  to substitute in the pinned dependency.
- **Applicability**: do not add carousels without matching content, split buttons
  without a primary-plus-menu action, or floating toolbars without an existing
  job. FAB variants remain prohibited. Broad adoption is not permission to add
  redundant controls, alter the B4 scaffold, or replace the composer gesture owner.

## Colors
Halo uses the classic layout and is the default; Orbit remains the alternative. The user's
System/Light/Dark setting is independent of the design. Keep the existing app font, chat scale
and per-bot preferences; do not derive colors from the wallpaper.

Use `surface` for the canvas, then `surfaceContainer`, `surfaceContainerHigh` and `surfaceContainerHighest` for cards, inset controls and pressed surfaces. The accent is not always suitable for small text: use contrast-checked foregrounds, especially on tinted surfaces. For example, light error containers need a deeper red than the status mark.

1. **Surfaces**:
   - `MaterialTheme.colorScheme.background`: Main canvas and the default full-bleed chat background.
   - `surface` and `surfaceContainer*`: Use the existing component's semantic surface tier for bars, panels, cards, and sheets.
   - Pair surfaces with their corresponding foreground tokens; do not assume dark values apply to light mode.
2. **Accents & Tints**:
   - Primary accent is reserved for interactive controls, user bubbles, and active tabs.
   - Halo's accent comes from Settings → Appearance → Colour palette (#146, #155). Use the `primary` family for components that follow the accent.
3. **Semantic Status Colors (`HermesStatusColors`)**:
   - Access semantic status colors through `LocalHermesStatusColors.current`. Do not substitute Material accent colors for success/warning/error/info.
   - Pair status colors with icons or labels; color alone is insufficient. The palette depends on the active design.
   - Both modes must define `onErrorContainer`. Apply the accessibility contrast requirements below to the actual foreground/background pair.

## Typography
- **Font family**: The app font chosen under Settings → Appearance supplies every Material typography role
  and the chat reading family. Standard uses Inter for both. Code, logs and other metadata inherit
  that same family; distinguish them with the existing styling, not a second fixed font.
- **Scale discipline**: Use the active design's Material type hierarchy. Chat reading uses the
  configured reading font at 16 sp in Halo and 15.5 sp in Orbit before the user scale, with 24 sp
  line height. Dates and labels keep the UI family.

## Layout
- **Scaffolding (`HermesScaffold`)**:
  - Use the shared scaffold's top bar and supported action slots; do not duplicate its insets or hardcode a parallel top-bar height.
  - **No Floating Action Buttons (FABs)**: Primary triggers live in the top-bar actions or fixed bottom composer docks.
  - **Scaffold Padding Rule**: Do not reapply the supplied `paddingValues` inside the content lambda — the scaffold already handles insets. This includes loading, error, and empty branches. Content-specific spacing is separate from scaffold insets.
- **Spacing Scale (`Spacing.kt`)**:
  - `xs: 2dp`: Hairline gaps, micro dividers.
  - `sm: 8dp`: Default inner padding, icon-to-text gap.
  - `md: 12dp`: Card content and section gaps.
  - `lg: 16dp`: Screen edge, hero spacing, between major sections.
  - `xl: 24dp`: Full-feature spacing, large section break.
  - `xxl: 32dp`: Maximum outer margin.
- **Controls & Navigation**:
  - Horizontal chip bars must be single-row with `horizontalScroll()`. Never stack chips vertically into multi-row wraps.
  - Dropdown pickers take precedence over cycle buttons to ensure all options are discoverable in one tap.

## Halo colour palette

Appearance → Colour palette offers independent choices for the accent, own and bot bubble fills
and text, the chat background, and normal text. Choices apply across profiles
on this device and are saved as the same opaque hex value in Light and Dark. System follows
the current mode. Orbit uses its own palette, and returning to Halo restores the saved choices.

Auto is the first swatch and clears that role's override. It resolves against the active mode.
An Auto own-bubble fill follows the accent. Auto bubble text uses the design foreground for the
default fill and recalculates contrast for a custom fill. Auto bot colours keep the existing
bubble surface and text. Bot bubble colours respect the device-wide bubble chat setting and also apply
to messages from other bots that already use a bubble. Normal text uses the Material
`onSurface` and `onBackground` roles, including full-bleed assistant prose. The chat background
changes the chat canvas and its toolbar fade. Row samples and the chat preview reflect the
active combination. Explicit colours are used as chosen, even at low contrast.

## Elevation & Depth
- **Elevation Language**: Surface luminance layering (`surfaceContainer` tiers) and restrained `dp` borders (`outline` / `outlineVariant`) replace heavy drop shadows.
- **Flat Surface Rule**:
  - The chat canvas and message bubble fills stay flat. Halo defaults to the theme background and
    a primary fill for own bubbles. Orbit uses the primary container for own bubbles and offers
    alternate bubble styles in light mode.
  - Shimmer effects (`StateViews.kt`) are used strictly as animated loading states, never as static background decorations.

## Shapes
- Use the active design's shape hierarchy (`ClassicShapes` or `OrbitShapes`) and the existing shared
  component's shape contract. Square and circular shapes are component choices, not additional tokens.

## Components
- **Top App Bar**: Flat surface; reuse `HermesScaffold` and its supported slots instead of duplicating dimensions or controls.
- **Grouped cards, sheets and sub-pages**: Use `GroupedCard`, `SettingsSegmentedCard`, or the existing
  Orbit blocks as appropriate to the screen. The shared `TonalDefaults` provide design-aware radii,
  title styles and metadata styles. Keep loading, empty and error states and use the same underlying
  controls, persistence and callbacks in both designs.
- **Chat Timeline**:
  - **User Bubbles**: Right-aligned. Halo pairs the primary fill with `onPrimary` by default. A custom
    text colour applies to the written message, while quotes and attachments use the automatic colours.
  - **Assistant Content**: Preserve the active renderer's layout. Full-bleed prose renders on the chat background; do not force every assistant message into a filled card. Reuse the existing Markdown renderer.
  - **Tool Bubbles**: Expandable rows with tool vector icon, execution state indicator, parameter summary, and full payload bottom sheet.
- **Chat chrome**: The chat header in both designs shows the bot name and avatar. Model and reasoning
  stay in the composer toolbar. Halo uses a centered title, a 26 dp composer card and the floating
  live-call pill; Orbit uses its left-aligned title, flat 27 dp composer island and copyable call dock.
  The active call and composer draft remain independent of design selection.
- **Action & Filter Chips**:
  - Must represent real system state (e.g., active model, selected profile, filter criteria).
  - Active chips: `primaryContainer` fill with `onPrimaryContainer` text/icon.
  - Inactive chips: Use the component's Material surface and foreground tokens.
  - Disabled controls: Use the component's disabled styling and semantics; do not treat a single alpha as a universal contract.
- **Dialogs & Bottom Sheets**:
  - Standard CRUD flows must provide all 4 operations (Create, Read, Update, Delete) with confirmation gates for destructive actions.
  - Every managed resource must have a discoverable navigation surface in the UI.

## Do's and Don'ts

### Do's
- **DO** use vector icons for app-owned controls and status indicators, reusing existing Material icons or project vector assets.
- **DO** use `Icons.AutoMirrored.Filled.*` for directional icons (`ArrowBack`, `Send`, `VolumeUp`, `MenuBook`).
- **DO** verify contrast for the actual foreground/background pairs under the accessibility requirements below.
- **DO** use Android string `<plurals>` for count labels (`1 agent` vs `2 agents`).
- **DO** grey out disabled controls (`enabled = false`) visibly.
- **DO** ensure every created resource has a discoverable UI list or navigation tab.

### Don'ts
- **DON'T** use emoji glyphs as app-owned status icons or controls; use vectors. This does not prohibit emoji in user/assistant messages or other user-authored content.
- **DON'T** use Floating Action Buttons (FABs); anchor actions in top bars or fixed docks.
- **DON'T** apply `Modifier.padding(paddingValues)` inside `HermesScaffold` content lambdas.
- **DON'T** use gradient backgrounds on chat surfaces or message bubbles.
- **DON'T** create multi-layer nested cards or unnecessary decorative borders.
- **DON'T** use cycle buttons where a dropdown menu provides immediate option visibility.

## Halo and Orbit as app designs

- **One switch, two designs.** Einstellungen → Darstellung → App-Design offers Halo (default) and
  Orbit. Halo is the display name for `AppDesign.CLASSIC`, stored as `classic`. Orbit is stored as
  `orbit`. Missing and unknown IDs, including the retired third design's ID, resolve to the default;
  it is not written on start. `AppDesignStore` uses its own `homie_app_design` SharedPreferences file.
  Switching through `LocalAppDesign` is live and preserves theme mode, fonts, chat scale, profiles,
  navigation, drafts, approvals and voice state.
- **Orbit tokens** live in `theme/OrbitDesign.kt`: dark canvas `#101216`, light `#F7F9FD`,
  brand blue `#A1C7FF` dark / `#1456AD` light, the selected app font across UI type roles,
  shape set `OrbitShapes` (cards 22 dp, hero/dialog 28 dp, sheet 30 dp top,
  composer 27 dp, find pill 30 dp, bubbles 23 dp with 6 dp tail). Use `OrbitColors`,
  `OrbitShapeTokens`, `OrbitSizeTokens`; no hex literals in composables. `OrbitDesignTest` guards
  the WCAG floor in both modes.
- **Orbit home** (`BotHome.kt` + `OrbitHome.kt`) has four permanent destinations — Agenten ·
  Aktivität · Eingang · Apps; „Neu“ is an action, not a destination. The tonal hero card opens chat
  on tap or the existing context menu, including the call action, on long press. Agent rows show a 44 dp avatar with the working ring, name/time, preview
  and exactly one status indicator at the right (blue count badge = waiting for you, blue dot =
  unread). No separate „Chat öffnen“ button, no ⋮, no gesture hint label. Activity and Inbox
  embed their existing content and back (UI and system) returns to Agenten; Apps reuses
  `HomeAppsContent`.
- **Orbit chat** (`ui/chat/orbit/OrbitChat.kt`) replaces the centered pill with a left-aligned
  header (bot avatar and name only — no model line in the header; model and reasoning are chosen
  through the composer toolbar's pill) and draws the composer as a flat 27 dp island with a
  hairline. Actions, data flow, drafts and Voice-Live stay shared with the default design.
- **Orbit surfaces** (`ui/orbit/OrbitBlocks.kt` + `ui/orbit/OrbitActivity.kt`,
  `ui/chat/orbit/OrbitLiveCall.kt`, `ui/bots/OrbitBotProfileHeader.kt`) share one set of building
  blocks: 14 sp muted section heads, `OrbitGroup` cards (22 dp `surfaceContainer`, inset 1 dp
  `background` dividers), `OrbitRow` (61 dp, 15 dp padding, 21 dp muted icon, chevron),
  `OrbitChoiceChips` (44 dp, 14 dp corners, soft accent + check when selected), capsule
  `OrbitPrimaryAction`/`OrbitSecondaryAction` (32 dp corners, 48 dp), `OrbitTileButton`
  (62×58 dp plate, 21 dp corners) and `OrbitTag` (26 dp). Orbit chat replies carry an author row
  (avatar 26, name, clock) and bubbles with 23 dp corners and one 6 dp tail corner; the Orbit live
  call draws the 11-ring orb around the avatar, status, quoted transcript line, `route · voice`
  and three 62 dp round actions (hang-up uses `OrbitColors.LiveHang`), resting when animations are
  off or muted. Activities, inbox, apps, bot profile, settings, Kanban cards and the welcome screen
  use these; sub-pages of the bot profile, inbox threads, login, groups and Kanban task details
  keep the Material structure with Orbit palette/typography/shapes. No animated work dots: the
  working ring around the bot icon is the only visual working indicator in both designs, and the
  working state is announced to screen readers through `stateDescription`, never as visible text.
- **Halo** uses the classic Homie palette, type scale, shape scale and status colours in
  `theme/ClassicDesign.kt`. Its original home layout (`ClassicHome.kt`), login, landing,
  usage page, inbox, Kanban and apps sheet stay unchanged. `ClassicDesignTest`, `OrbitDesignTest`,
  `AppDesignStoreTest` and `AppDesignPersistenceTest` cover the preserved themes and selection
  behavior.

## Accessibility and verification requirements

These are requirements for UI work, not a declaration that the entire app has
passed an accessibility audit.

- **Touch targets**: Interactive targets must be at least `48dp` in each dimension. A smaller visible icon is fine when its actual hit target meets this requirement.
- **Text scaling**: Use `sp` and semantic typography. Exercise larger system font/display sizes; essential labels, values, and actions must remain readable and reachable rather than clipped into fixed-height containers.
- **TalkBack**: Give meaningful images and icon-only actions localized labels. Decorative icons use `contentDescription = null`; avoid announcing the same label twice. Verify focus order and state announcements in the changed flow.
- **RTL**: Use start/end spacing and auto-mirrored directional icons where appropriate. Check Arabic layout, mixed-direction text, and action order; do not mirror non-directional icons arbitrarily.
- **Contrast**: Target at least `4.5:1` for normal text, `3:1` for large text, and `3:1` for meaningful non-text indicators/control boundaries against adjacent colors. This is not a blanket requirement that every decorative container contrast with every other container by `3:1`.
- **Themes**: Check light and dark. Do not rely on color alone to convey selection, failure, or success.
- **Narrow layouts**: Check long localized labels, keyboard-open states, and scrolling at small widths; density must not hide essential actions.

[ThemeContrastTest.kt](app/src/test/java/com/m57/hermescontrol/theme/ThemeContrastTest.kt)
guards the contrast floor of the color scheme in both modes, and the instrumented component gallery
guards enabled Material control states. Those tests are useful but do not establish contrast or
accessibility compliance for every rendered component or alpha blend.
Record device/emulator steps and observed results for changed UI; explicitly name
any gate that could not be verified.
