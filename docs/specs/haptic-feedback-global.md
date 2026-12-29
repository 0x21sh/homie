# Haptisches Feedback global (Settings → General)

Status: Entwurf · Stand: 29.12.2026 · Branch: `fix/haptic-feedback-global`

## 1. Ziel

Der Schalter **Einstellungen → Allgemein → Haptisches Feedback** wird zu einem echten, app-weiten
Schalter: Ist er an, gibt jeder Tap, jedes lange Drücken und die Zurück-Geste ein kurzes haptisches
Feedback; ist er aus, vibriert die App nirgends. Es soll keine handverlesene Liste von Stellen mehr
geben, an denen jemand `haptic()` aufruft (oder es vergisst).

## 2. Ausgangslage

- `AuthManager.hapticFeedbackEnabledFlow` (Default `true`, persistiert in `ServerStoreState`) ist die
  einzige Quelle; `rememberHapticClick()` las sie bislang nur an wenigen Stellen
  (`Navigation.kt`, `HermesScaffold`, `PrivateWindows.VibrateWhenOpened`, `BotHome`,
  `BotSettingsScreen`).
- Zwei Arten von Klickflächen verhalten sich unterschiedlich:
  - Foundation-`clickable`/`toggleable`/`selectable` holen ihre Indication aus `LocalIndication` und
    können dort zentral erweitert werden.
  - Material-3-Bausteine (`Button`, `Surface(onClick)`, `IconButton`, `ListItem`, `FilterChip`,
    `Checkbox`, `Switch`, `RadioButton`, `Tab`) übergeben ihren Ripple direkt und gehen an
    `LocalIndication` vorbei. Die App nutzt für fast alle davon eigene Wrapper in `ui/common`.
- Zurück-Gesten liefen an `BackHandler`-Stellen (Character, Routine-Editor, Login, Kanban,
  Hosted Rooms, Navigation) ohne Haptik; Long-Press-Haptik von Compose selbst war nicht vom
  Schalter abhängig.
- Die Beschreibung im Settings-Screen nannte nur „Zurück, Chat-Menü, Bot".

## 3. Architektur

- **Ein)** `ProvideAppHaptics` (in `ui/common/HapticClick.kt`), einmal in
  `HermesControlTheme` installiert, spiegelt sich in jeden Screen, Dialog und jedes Sheet:
  1. `LocalHapticFeedback` wird durch `GatedHapticFeedback` ersetzt. Der Gate liest den Schalter
     bei **jedem** Aufruf (`AuthManager.hapticFeedbackEnabledFlow.value`). Damit ist „aus = nirgends
     Haptik" auch für fremde/Upstream-Aufrufe, Compose-eigene Long-Press-Haptik und die
     Zurück-Geste garantiert.
  2. `LocalIndication` wird durch `HapticIndication` gewrappt: eine `IndicationNodeFactory`, die das
     Material-Ripple delegiert (`DelegatingNode`) und bei `PressInteraction.Press` einen
     `ContextClick` auslöst.
- **Zwei)** `rememberHapticClick()` bleibt der Helfer für Flächen, die an `LocalIndication` vorbei
  gehen. Er wird in den zentralen Bausteinen aufgerufen:
  `ExpressiveButton`/`ExpressiveFilledTonalButton`/`ExpressiveOutlinedButton`/`ExpressiveTextButton`,
  `ExpressiveIconButton` (damit auch `HermesIconButton`), `ExpressiveSwitch`, `ExpressiveChoiceRow`,
  `TonalCard(onClick)`, `SettingsSegmentedCard`, `SettingsSegmentedSwitchItem`,
  `FloatingCircleButton`, sowie `Surface(onClick)`-Sonderfälle und die wenigen direkten
  `ListItem`/`IconButton`-Aufrufe.
- **Drei)** `ui/common/HapticMaterial.kt` stellt Haptic-Wrapper für die Material-3-Bausteine mit
  eigenem Ripple bereit (`HapticFilterChip`, `HapticDropdownMenuItem`, `HapticRadioButton`,
  `HapticCheckbox`, `HapticFilledIconButton`, `HapticFilledTonalIconButton`, `HapticTab`). Die
  Aufrufer importieren sie unter dem Material-Namen (Alias), z. B.
  `import com.m57.hermescontrol.ui.common.HapticFilterChip as FilterChip`.
- **Vier)** `HapticBackHandler` ersetzt `BackHandler` in allen Screens und in `Navigation.kt`
  (inkl. Doppel-Zurück-Logik); `NavDisplay(onBack = …)` und `VibrateWhenOpened` bleiben wie gehabt.

## 4. Ablauf

1. App startet → `HermesControlTheme` → `ProvideAppHaptics` legt Gate + Indication einmal an.
2. Setting an → Tap auf eine `clickable`-Fläche löst `PressInteraction.Press` aus → `HapticIndicationNode`
   ruft `GatedHapticFeedback.performHapticFeedback(ContextClick)` → kurzer Klick. Tap auf einen
   M3-Wrapper (z. B. `ExpressiveButton`, `HapticFilterChip`) → dessen `onClick` ruft
   `rememberHapticClick()` → derselbe Klick. Tap auf eine Zurück-Geste oder einen
   `HapticBackHandler` → `rememberHapticClick()` → Klick.
3. Setting aus (Umschalten in den Einstellungen) → `setHapticFeedbackEnabled` schreibt Store und
   `_hapticFeedbackEnabledFlow` sofort. `GatedHapticFeedback` verwirft danach jeden Aufruf,
   `rememberHapticClick()` liefert eine leere Funktion; kein Neustart nötig.
4. Material-Long-Press (`combinedClickable`) vibriert über `LocalHapticFeedback.current` →
   Long-Press-Typ, gated durch denselben Schalter.

## 5. Anforderungen

| ID | Art | Anforderung |
|---|---|---|
| HAP-1 | Muss | Ist das Setting an, gibt jeder Tap auf eine interaktive Fläche (Buttons, Zeilen, Chips, Tabs, Listen, Sheets, Long-Press) genau ein Klick-Feedback. |
| HAP-2 | Muss | Ist das Setting an, gibt die Zurück-Geste (System-Back, `NavDisplay.onBack`, alle `HapticBackHandler`) ein Klick-Feedback. |
| HAP-3 | Muss | Ist das Setting aus, vibriert die App nirgends — auch nicht bei Zurück-Geste, Long-Press oder direkten `LocalHapticFeedback`-Aufrufen. |
| HAP-4 | Muss | Umschalten wirkt sofort ohne Neustart; Default ist `true`; der Wert bleibt nach Prozess-Neustart erhalten (`ServerStoreState.hapticFeedbackEnabled`). |
| HAP-5 | Muss | Es gibt eine zentrale Stelle (`ProvideAppHaptics` + `rememberHapticClick`), kein Screen bringt eigenes Verhalten mit. |
| HAP-6 | Soll | Kleine Bausteine in `ui/common` (Buttons, Switch, Karten, Chips) tragen die Haptik zentral, damit Aufrufer nichts wiederholen müssen. |
| HAP-7 | Soll | Die Settings-Beschreibung nennt die tatsächliche Wirkung (Tippen, langes Drücken, Zurück-Geste) in allen Locales. |
| HAP-8 | Kann | Haptik-Typ pro Situation (z. B. `Confirm` bei Bestätigungen) beibehalten wie bisher. |

## 6. Nicht im Umfang

- Haptik für Text-Eingabe/Tastatur, Slider-Ziehen oder Scrollen.
- Eigene Haptik-Stärke/Einstellungen (Amplitude, Muster).
- Android-`HapticFeedbackConstants`-Aufrufe außerhalb von Compose (keine vorhanden).
- Umstellung von Test-Infrastruktur oder Emulator-Screenshots.

## 7. Abnahmekriterien

- [ ] Setting an: Startseite (Bot-Zeilen, Neu-Chat-Button, Apps-Button, Menü), Chat (Buttons, Menü,
      Sheets), Einstellungen (Zeilen, Schalter, Dialoge) und Zurück-Geste vibrieren.
- [ ] Setting aus: dieselben Stellen vibrieren nicht (auch nicht die Zurück-Geste).
- [ ] Umschalten in den Einstellungen wirkt ohne Neustart.
- [ ] `AppHapticsTest` (Robolectric/Compose) grün: an → drei Klick-Haptiken, aus → keine, wieder an →
      wieder eine.
- [ ] Bestehende Unit-Tests (`BotProfileOverviewGroupingTest`, `SettingsViewModelTest`,
      `TopBarIconActionRatchetTest`) grün; `assembleDebug` grün.

## 8. Umsetzungsplan

| Meilenstein | Inhalt |
|---|---|
| M1 | `HapticClick.kt`: `ProvideAppHaptics`, Gate, `HapticIndication`, `HapticBackHandler`; `Theme.kt` bindet ein. |
| M2 | Haptik in `ui/common`-Wrappern (`Expressive*`, `TonalCard`, `FloatingCircleButton`) und Settings-Primitives; doppelte `haptic()`-Aufrufe in `BotHome`, `ChatScreen`, `HermesScaffold`, `HomeNewMessage` entfernt. |
| M3 | `HapticMaterial.kt` + Alias-Importe in 41 Dateien; direkte `ListItem(onClick)`- und `Surface(onClick)`-Stellen gewrappt; alle `BackHandler` → `HapticBackHandler`. |
| M4 | Strings (14 Locales), `docs/menu-reference.md`, Kommentare; `AppHapticsTest`; Ratchet-Ausnahme für den Wrapper-Adapter. |

## 9. Offene Fragen

- Soll langes Drücken zusätzlich zum Klick beim Aufsetzen ein eigenes Long-Press-Feedback geben
  (Compose-Standard) oder nur der Klick? Aktuell beides (Press-Klick + Long-Press-Bestätigung).
- Sollen Material-3-Wrapper langfristig komplett durch `Hermes*`-Bausteine ersetzt werden, damit
  `HapticMaterial.kt` schrumpfen kann?
