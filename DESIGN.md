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
| Material slot mapping and status colors | [HomeScheme.kt](app/src/main/java/com/m57/hermescontrol/theme/HomeScheme.kt) |
| Palette values | `Home*` / `HomeLight*` in [Color.kt](app/src/main/java/com/m57/hermescontrol/theme/Color.kt) |
| Semantic status model | [HermesStatusColors.kt](app/src/main/java/com/m57/hermescontrol/theme/HermesStatusColors.kt) |
| Terminal, code, and diff colors | [Color.kt](app/src/main/java/com/m57/hermescontrol/theme/Color.kt) |
| Typography | [Type.kt](app/src/main/java/com/m57/hermescontrol/theme/Type.kt) |
| Spacing and shapes | [Spacing.kt](app/src/main/java/com/m57/hermescontrol/theme/Spacing.kt), [Shapes.kt](app/src/main/java/com/m57/hermescontrol/theme/Shapes.kt) |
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
- **Progress**: inline circular and linear progress use native wavy indicators.
  Determinate values stay determinate; unknown-length work stays indeterminate.
  Give linear waves their native height; do not squash or clip them into a thin
  straight-bar slot. Shared full-screen `LoadingState` uses the native morphing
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
Halo is the default design. [Specification, §2](https://github.com/0x21sh/homie/blob/c105838b9a271af7d2fc5f8c3a3bd24a8babdefe/docs/design/grok-gemini-redesign/DESIGN_SPEC.md) defines its palette and scale. The user's System/Light/Dark setting is independent of the design. Keep the existing app font, chat scale and per-bot preferences; do not derive colors from the wallpaper.

Use `surface` for the canvas, then `surfaceContainer`, `surfaceContainerHigh` and `surfaceContainerHighest` for cards, inset controls and pressed surfaces. The accent is not always suitable for small text: use contrast-checked foregrounds, especially on tinted surfaces. For example, light error containers need a deeper red than the status mark.

1. **Surfaces**:
   - `MaterialTheme.colorScheme.background`: Main canvas and full-bleed chat background.
   - `surface` and `surfaceContainer*`: Use the existing component's semantic surface tier for bars, panels, cards, and sheets.
   - Pair surfaces with their corresponding foreground tokens; do not assume dark values apply to light mode.
2. **Accents & Tints**:
   - Primary accent is reserved for interactive controls, user bubbles, and active tabs.
3. **Semantic Status Colors (`HermesStatusColors`)**:
   - Access semantic status colors through `LocalHermesStatusColors.current`. Do not substitute Material accent colors for success/warning/error/info.
   - Pair status colors with icons or labels; color alone is insufficient. Halo uses green for success, blue for information, amber for warnings and red for errors.
   - Both modes must define `onErrorContainer`. Apply the accessibility contrast requirements below to the actual foreground/background pair.

## Typography
- **Font family**: The app font chosen under Settings → Appearance supplies every Material typography role
  and the chat reading family. Standard uses Inter for both. Code, logs and other metadata inherit
  that same family; distinguish them with the existing styling, not a second fixed font.
- **Scale Discipline (`Type.kt`)**:
  - Hero: `24/30sp` (`headline-small`); screen titles: `20/26sp` (`title-large`).
  - List titles: `15/20sp` (`title-medium`); section headers: `13/18sp` (`title-small`).
  - Chat content: `15.5sp` (`body-large`) with 24sp line-height for readability.
  - Metadata & Subtitles: `14sp` (`body-medium`) or `12.5sp` (`body-small` / `label-medium`).
  - Hero stats & Display numbers: `44sp` (`display-large`) down to `30sp` (`display-small`).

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

## Elevation & Depth
- **Elevation Language**: Surface luminance layering (`surfaceContainer` tiers) and restrained `dp` borders (`outline` / `outlineVariant`) replace heavy drop shadows.
- **Flat Surface Rule**:
  - Chat background is flat `colorScheme.background`.
  - User message bubbles default to solid primary. The user can choose a soft accent tint or a neutral surface instead. All fills stay flat with automatically readable text; status colors and assistant messages are unaffected.
  - Shimmer effects (`StateViews.kt`) are used strictly as animated loading states, never as static background decorations.

## Shapes
- **Corner Radii Hierarchy (`Shapes.kt`)**:
  - `MaterialTheme.shapes.extraSmall`: `4dp`.
  - `MaterialTheme.shapes.small`: `8dp`.
  - `MaterialTheme.shapes.medium`: `12dp`.
  - `MaterialTheme.shapes.large`: `20dp` for grouped tonal cards.
  - `MaterialTheme.shapes.extraLarge`: `28dp`.
  - Use the existing component's shape contract. Square and circular shapes are component choices, not additional `HermesShapes` tokens.

## Components
- **Top App Bar**: Flat surface; reuse `HermesScaffold` and its supported slots instead of duplicating dimensions or controls.
- **Grouped cards, sheets and sub-pages (Halo)** — the shared adapters live in
  `ui/common/TonalComponents.kt` (`TonalDefaults`, `TonalCard`, `TonalCardGroup`, `TonalSectionLabel`,
  `TonalFilterChip`, `SheetRow`) and `ui/common/GroupedCard.kt` (`GroupedCard`, `GroupedRow`,
  `GroupedSwitchRow`); screens compose these instead of choosing their own radius or colors:
  - **Radii**: grouped tonal cards `20dp`, bottom sheets `28dp` top, dialogs `28dp`, chips `12dp`.
  - **Section headers**: `13/18sp` SemiBold, Title-Case, in the secondary ink token
    (`onSurfaceVariant`); top-bar titles `20/26sp` SemiBold.
  - **Apps sheet (`HomeSheets.kt`)**: sheet header with the title left and one tonal „Bearbeiten“ /
    „Fertig“ pill right, which toggles the visibility editor; the tile grid (`surfaceContainerHigh`,
    `20dp`) stays borderless. Editing spans every app, folded apps stay under „Weitere Apps“.
  - **Inbox messages (`ui/inbox/InboxMessages.kt`)**: single-row filter chips (Alle / Ungelesen /
    Laufend, each reading a real `InboxItem` field), the „Braucht deine Antwort“ card carries a
    `primary`-tinted contour (34 % alpha), and messages sit in one grouped tonal card.
  - **Usage (`AnalyticsScreen.kt`)**: four KPI cards in a 2×2 grid (tokens, estimated cost in the
    accent, sessions, API calls) and a „Top models“ card with each model's share bar.
  - **Bot profile (`BotProfileCarousel.kt`)**: active avatar, name and the profile description as a
    muted subtitle; the edit action stays a tonal pill.
  - **Skills (`SkillsScreen.kt`)**: grouped tonal cards with a 16/12dp inset and a two-line
    description in the secondary ink token.
  - **Kanban (`ui/kanban/`)**: board chrome is one single-row chip bar above the status tabs —
    „Alle (N)“ (clears every filter), „Hoch“ (priority ≥ 2), „Filter“ (opens the real filter sheet,
    selected while a sheet filter is set) and „+ Neue Aufgabe“ (replaces the top-bar plus; tag
    `kanban_add_task`). Multi-select is a top-bar toggle (`kanban_multi_select_toggle`, tinted
    `primaryContainer` while active) instead of a hidden menu item. Task cards sit on
    `surfaceContainerHigh` (Karte 2) with a `14dp` radius; the selected card keeps
    `primaryContainer`. The task detail title uses the shared `TopBarTitle` (`20/26sp` SemiBold).
    Every status column stays a real backend status; loading, empty and filtered states unchanged.
  - **Onboarding & sign-in (`ui/landing/LandingScreen.kt`, `ui/authlogin/AuthLoginScreen.kt`)**:
    centred hero disc (84dp landing / 72dp login) in the bot accent with a light bolt, the claim
    `homie_claim` („Your bots. Your Homies.“) under the landing title, one primary button
    („Connect & sign in“ / „Verbinden & Anmelden“) above the tonal connections action. Login fields
    use `TonalDefaults.FieldShape`; the language menu stays reachable before the first sign-in.
    About repeats the claim under the app name.
  - **Settings (`ui/settings/`)**: the hub and its seven sub-pages keep `GroupedCard` / `SettingsSegmentedCard`;
    the logout action is a soft `errorContainer`/`onErrorContainer` button at `16dp`, not a solid
    error block. Route-by-route inventory: [docs/design/coverage.md](docs/design/coverage.md).
  - Lists keep their real loading, empty and error branches (`SkeletonListState`, `ErrorState`,
    `EmptyState`); a design change must not replace them with mock content.
- **Chat Timeline**:
  - **User Bubbles**: Right-aligned, solid primary fill, high-contrast text (`onPrimary`).
  - **Assistant Content**: Preserve the active renderer's layout. Full-bleed prose renders on the chat background; do not force every assistant message into a filled card. Reuse the existing Markdown renderer.
  - **Tool Bubbles**: Expandable rows with tool vector icon, execution state indicator, parameter summary, and full payload bottom sheet.
- **Chat Chrome (Halo)** — the fork's default chat layout lives in
  `ui/chat/grok/GrokGeminiChat.kt`; each piece takes state through a holder and emits callbacks, so
  Orbit can swap the layout without touching `ChatScreen`'s view-model wiring:
  - **Header**: the centred floating pill holds only the bot avatar and the bot name (opens the
    bot); the freed width belongs to the name, which wraps/ellipsizes late instead of early. No
    model pill or model name in the header. The right actions are `⋯` (chat management:
    chats/history, rename, pin, archive, delete) and `+` (new chat). Model and reasoning stay
    reachable through the composer toolbar's model · reasoning pill (opens the model picker and
    the reasoning menu).
  - **Composer island**: `GrokComposerIsland` — `surfaceContainer` fill, 1dp contour at
    `outline` 34% alpha, `26dp` radius, `2dp` shadow; actions keep `48dp` targets and the
    expressive voice/send/stop morph.
  - **Live call**: while a call runs collapsed, `GrokLiveVoiceDock` sits above the composer — the
    running dialog as a plain-text card (last three lines, assistant `bodyLarge`, user `bodyMedium`
    muted) with a copy action, and a pill with waveform, status label, voice choice (cycles the
    engine's voices, hidden when the engine ignores voice), mute and error-coloured hang-up. A
    radial accent aura at 18% alpha behind the pill is the only permitted gradient and exists only
    while a call is active. The composer stays composed underneath so drafts and IME state survive.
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

## Orbit and Classic as app designs

- **One switch, three surfaces.** Einstellungen → Darstellung → App-Design offers
  Halo (default), Orbit and Classic (`theme/AppDesign.kt`,
  `data/local/AppDesignStore.kt`, own SharedPreferences file `homie_app_design`). It is a layout/interaction choice, independent
  of light/dark/system, simple/advanced view, app font, chat size and bot accent colours; switching
  is live through `LocalAppDesign` and never clears navigation, chats, profiles, drafts, approvals
  or voice state. Missing or unknown stored values fall back to Halo; the default is
  never written on start.
- **Orbit tokens** live in `theme/OrbitDesign.kt`: dark canvas `#101216`, light `#F7F9FD`,
  brand blue `#A1C7FF` dark / `#1456AD` light, Manrope headings and the selected app font for body
  text (16 sp chat), shape set `OrbitShapes` (cards 22 dp, hero/dialog 28 dp, sheet 30 dp top,
  composer 27 dp, find pill 30 dp, bubbles 23 dp with 6 dp tail). Use `OrbitColors`,
  `OrbitShapeTokens`, `OrbitSizeTokens`; no hex literals in composables. The Orbit palette never
  replaces `homeColorScheme` for Halo, and `OrbitDesignTest` guards the same WCAG floor
  in both modes.
- **Orbit home** (`BotHome.kt` + `OrbitHome.kt`) has four permanent destinations — Agenten ·
  Aktivität · Eingang · Apps; „Neu“ is an action, not a destination. The hero card carries the
  local mountain/night artwork (`drawable-nodpi/orbit_hero_bg.webp`) with the bot figure in a
  separate layer and a waveform button for the live call; tap opens chat, long press opens the
  existing context menu. Agent rows show a 44 dp avatar with the working ring, name/time, preview
  and exactly one status indicator at the right (blue count badge = waiting for you, blue dot =
  unread). No separate „Chat öffnen“ button, no ⋮, no gesture hint label. Activity and Inbox
  embed their existing content and back (UI and system) returns to Agenten; Apps reuses
  `HomeAppsContent`. The Halo floating dock is unaffected by Orbit.
- **Orbit chat** (`ui/chat/grok/OrbitChat.kt`) replaces the centered pill with a left-aligned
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
- **Classic** is the previous Homie look from main before the design branches, with id `classic`
  and label „Klassisch“/„Classic“. Its frozen palette, type scale, shape scale and status colours
  live in `theme/ClassicDesign.kt` (`classicColorScheme`, `classicStatusColors`,
  `classicTypographyFor`, `ClassicShapes`) and never follow Halo token changes. Classic
  routes to main's original home (`ui/home/ClassicHome.kt` + `HomeCallButton.kt`), chat chrome
  (round chats/new-chat buttons, title row, `VoiceLiveFloatingPill`, 24 dp composer card, 16 sp
  reading size), login, landing, usage page, inbox list, Kanban header/cards and apps sheet, plus
  Classic's shared `TonalDefaults` radii and title styles; the new
  designs keep their Halo and Orbit layouts. `AppDesign` ids stay `grok_gemini`, `orbit`
  and `classic`; `DEFAULT` remains `GROK_GEMINI` and unknown values fall back to it.
- `OrbitDesignTest`, `ClassicDesignTest`, `AppDesignStoreTest`/`AppDesignPersistenceTest` and
  `OrbitProfileNeighboursTest` cover palette contrast, fallbacks, the three design ids, the
  forward/back switch and the profile switcher's wrap-around.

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
