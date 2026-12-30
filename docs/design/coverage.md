# Grok × Gemini: Abgleich aller Routen und Bot-Einstellungsseiten mit der Umsetzung

Abgleich der Navigationsflächen gegen `origin/feat/homie-design-05-surfaces`
(Phase 1 der Design-Umstellung). Quelle des Inventars ist der Code:
`NavigationKeys.kt`, `Navigation.kt` (`appEntryProvider`), `ScreenRegistry.kt` und
`BotSettingsPage` in `BotSettingsScreen.kt`. Vorgabe ist
`docs/design/grok-gemini-redesign/DESIGN_SPEC.md` (§3 Screen-Inventar) und der
Prototyp `index.html` auf `origin/docs/grok-gemini-redesign-mockups` (c105838b).

Status: **umgesetzt** = in der neuen Formensprache (Tokens aus `HomeScheme.kt`,
`TonalDefaults`, `HermesScaffold`), **bewusst abweichend** = Bedienung oder
Datenlage weicht vom Mockup ab und ist in `DESIGN.md` begründet, **offen** =
Fläche fehlt noch oder nutzt noch eigene Radien/Farben.

## Phasenstand

| Phase | Branch (Commit) | Schwerpunkte |
| --- | --- | --- | --- |
| 1 Grundlagen | `feat/homie-design-01-foundation` (38930072) | Tokens, Type-Skala, Status-Rollen, Sheets/Dialoge/Chips |
| 2 Startseite | `feat/homie-design-02-home` (1e442fa0) | Hero, Bot-Liste, schwebendes Dock, Apps-Sheet |
| 3 Chat | `feat/homie-design-03-chat` (3757f450) | Header-Pille, Composer-Insel, Live-Dock |
| 4 Apps/Eingang/Profil | `feat/homie-design-04-profiles` (5023fd6d) | Apps-Sheet, Eingang, Bot-Profil, Unterseiten, Nutzung, Skills |
| 5 Flächen | `feat/homie-design-05-surfaces` | Kanban, Einstellungen, Onboarding/Login, Coverage |
| 6 Orbit | `feat/homie-design-06-orbit-switch` | App-Design-Wechsel, Orbit-Startseite (vier Ziele), Orbit-Chat-Chrome, Palettes/Typo/Shapes |

## NavigationKeys → Ist-Umsetzung

| Key | Ziel | Umsetzung (Datei) | Status |
| --- | --- | --- | --- |
| `LandingScreen` | Onboarding | `ui/landing/LandingScreen.kt` | umgesetzt (5): 84dp-Hero auf Akzentfarbe, Claim „Your bots. Your Homies.“, ein Primär-Button, Verbindungen darunter; Sprache bleibt vor der Anmeldung wählbar |
| `AuthLoginScreen` | Anmeldung | `ui/authlogin/AuthLoginScreen.kt` | umgesetzt (5): 72dp-Hero, 20dp-Rand, Felder in `TonalDefaults.FieldShape`, Profil-Buttons über `ExpressiveOutlinedButton`; Provider-Chips, OAuth-Browser-Wartestatus und Fehlermeldungen unverändert |
| `AddGatewayScreen` | weiteres Gateway | `ui/authlogin/AuthLoginScreen.kt` (`addGateway = true`), `AddGatewayForm.kt`, `AuthProviders.kt` | umgesetzt (5): gleiche Feldform und Abstände; Formularlogik unverändert |
| `BotHomeScreen` | Startseite | `ui/home/BotHome.kt`, `ui/home/GrokGeminiHome.kt`, `ui/home/OrbitHome.kt` | umgesetzt (2); Orbit-Fassung ab 6: vier Ziele Agenten · Aktivität · Eingang · Apps, Hero mit Berg-/Sternenhimmel-Grafik und separatem Figuren-Layer, Zeilen mit einem Statusindikator rechts, Langdruck-Menü |
| `ChatScreen` | 1:1-Chat | `ui/chat/ChatScreen.kt`, `ui/chat/grok/{GrokGeminiChat,OrbitChat}.kt` | umgesetzt (3); Orbit-Fassung ab 6: linksbündiger Header mit Bot-Name und Modell als Zweitzeile (öffnet Modell-Picker), flache Composer-Insel (27dp, Hairline) |
| `BotSettingsKey` (OVERVIEW) | Bot-Einstellungen | `ui/bots/BotSettingsScreen.kt`, `BotProfileCarousel.kt`, `BotProfileOverview.kt` | umgesetzt (4) |
| `BotSettingsKey` (übrige Seiten) | Unterseiten | siehe Tabelle BotSettingsPage | umgesetzt (4) |
| `CharacterKey` | Charakter-Assistent | `ui/profiles/character/CharacterScreen.kt` | umgesetzt (1): nutzt `TonalDefaults`/`HermesScaffold` |
| `GroupListKey` | Gruppenchats | `ui/bots/GroupListSections.kt`, `GroupListDestination` | umgesetzt (1): gruppierte Karten, Hosted-Room-Abschnitt aus `BotsViewModel` |
| `HostedRoomsKey` | Raum / Raum als Chat | `ui/bots/group/HostedRoomsScreen.kt` | umgesetzt (1) |
| `KanbanScreen` | Kanban-Board | `ui/kanban/KanbanScreen.kt`, `components/KanbanBoardHeader.kt`, `KanbanTaskCard.kt`, `KanbanFilterSheet.kt`, `KanbanCreateTaskSheet.kt`, `KanbanBoardSettingsDialog.kt`, `KanbanOrchestrationDialog.kt`, `KanbanTaskSheet.kt` | umgesetzt (5): Schnellfilter-Zeile „Alle (N) / Hoch / Filter / + Neue Aufgabe“, Mehrfachauswahl-Schalter in der Top-Bar, Aufgabenkarten auf `surfaceContainerHigh` mit 14dp, Filter-Sheet und Mehrfachauswahl unverändert |
| `KanbanTaskDetailKey` | Aufgabendetail | `ui/kanban/KanbanTaskScreen.kt` | umgesetzt (5): Titel in der Top-Bar-Pille (`TopBarTitle` 20/26sp SemiBold) mit Board-/ID-Unterzeile, 5 Tabs, Karten in `TonalCard` |
| `SettingsScreen` | Einstellungen (Hub) | `ui/settings/SettingsScreen.kt`, `components/SettingsPrimitives.kt` | umgesetzt (1): `GroupedCard`-Listen mit Title-Case-Abschnitten, erweiterter Bereich eingeklappt |
| `SettingsAppearance` | Darstellung | `ui/settings/SettingsSubPages.kt` (`SettingsAppearancePage`), `components/AppearanceSection.kt`, `AppDesignSection.kt`, `LauncherIconSection` | umgesetzt (1); App-Design ab 6: Grok × Gemini / Orbit, persistiert in eigener Prefs-Datei, live ohne Activity-Neustart |
| `SettingsChat` | Chat | `SettingsChatPage`, `ChatSection` | umgesetzt (1) |
| `SettingsNotifications` | Benachrichtigungen | `SettingsNotificationsPage`, `ConnectorPushSection` | umgesetzt (1): inkl. UnifiedPush/Connector-Push, Relay ohne Vorgabewert |
| `SettingsBehavior` | Allgemein & Verhalten | `SettingsBehaviorPage` | umgesetzt (1) |
| `SettingsSecurity` | Sicherheit & Datenschutz | `SettingsSecurityPage` → `AppLockSettingsSection`, `ServerTrustSection` | umgesetzt (1): App-Sperre, Server-Vertrauen (TLS/mTLS) |
| `SettingsConnection` | Verbindung | `SettingsConnectionPage` | umgesetzt (5): Serverprofil-Karten wie im Hub; Abmelden als weicher Fehler-Container (16dp) statt Alarmblock |
| `SettingsAbout` | Über | `SettingsAboutPage` → `AboutSection` | umgesetzt (5): App-Karte trägt jetzt den Claim „Your bots. Your Homies.“ unter dem Namen; Update-Suche, Lizenzen, Debug-Infos unverändert |
| `ConnectionsScreen` | gespeicherte Verbindungen | `ui/settings/ConnectionsPage` | umgesetzt (1) |
| `ClientCertificatesScreen` | Client-Zertifikate (mTLS) | `ClientCertificatesPage` | umgesetzt (1) |
| `CronJobsScreen` | Routinen | `ui/cron/CronJobsScreen.kt` | umgesetzt (1) |
| `InboxOverviewScreen` | Eingang (alle Bots) | `ui/inbox/InboxOverview*` | umgesetzt (4) |
| `InboxMessagesScreen` | Eingangsnachrichten | `ui/inbox/InboxMessages.kt` | umgesetzt (4): Filter-Chips Alle / Ungelesen / Laufend aus echten `InboxItem`-Feldern (statt Routinen-Chip des Mockups) |
| `HistoryScreen` | Verlauf | `ui/sessions/SessionsScreen.kt` | umgesetzt (1) |
| `ActivityScreen` | Aktivität | `ui/activity/ActivityScreen.kt` | umgesetzt (1) |
| `SettingsScreen`-App-Kacheln | Apps entdecken | `ui/home/HomeSheets.kt` | umgesetzt (4): Sheet-Header mit Bearbeiten/Fertig-Pille, Kacheln in `surfaceContainerHigh` |

## BotSettingsPage → Ist-Umsetzung

Alle Seiten laufen über `BotSettingsDestination` in `ui/bots/BotSettingsScreen.kt`
mit `HermesScaffold` (Titel, Zurück, Aktionen) und den Bausteinen aus
`ui/settings/components/SettingsPrimitives.kt` bzw. `ui/common/TonalComponents.kt`.

| Seite | Inhalt | Umsetzung | Status |
| --- | --- | --- | --- |
| `OVERVIEW` | Bot-Karussell + Karten | `BotProfileCarousel.kt`, `BotProfileOverview.kt` | umgesetzt (4); Anheften/Ausblenden/Provider- und Profil-Untermenüs bleiben als eigene Karten (Test `BotProfileOverviewGroupingTest`) |
| `CHATS` | letzte Chats des Bots | `BotRecentChats` (`ui/bots/BotRecentChatsScreen.kt`) | umgesetzt (1); Einstieg öffnet `HISTORY` |
| `HISTORY` | Sitzungsverlauf | `ui/sessions/SessionsScreen.kt` | umgesetzt (1) |
| `PROFILE` | Profil / SOUL | `ProfilesScreen` (`ui/profiles/`) | umgesetzt (4); Umbenennen setzt den Pfad über `retargetBotSettings` um |
| `GROUPS` | Gruppenchats | `GroupListScreen` (`ui/bots/GroupListScreen.kt`) | umgesetzt (1) |
| `MODEL` | Modellwahl | `ModelScreen` (`ui/model/ModelScreen.kt`) | umgesetzt (1): Provider-Gruppen, echte Modellliste |
| `SPEECH` | Sprache & Stimme | `SpeechProvidersScreen` (`ui/bots/SpeechProvidersScreen.kt`) | umgesetzt (1) |
| `MEMORY` | Speicher | `MemoryScreen` (`ui/memory/`) | umgesetzt (1) |
| `PROJECTS` | Projekte | `ProjectsScreen` (`ui/projects/ProjectsScreen.kt`) | umgesetzt (1): Anlegen, Bearbeiten, Archivieren, Ordner |
| `ANALYTICS` | Nutzung | `AnalyticsScreen` (`ui/analytics/AnalyticsScreen.kt`) | umgesetzt (4): 2×2-KPI-Karten und Top-Modelle mit Anteilsbalken |
| `ROUTINES` | Routinen | `CronJobsScreen(routinesOnly = true)` (`ui/cron/`) | umgesetzt (1) |
| `SKILLS` | Skills | `BotSkillsPage` (`ui/bots/BotSkillsPage.kt`) | umgesetzt (4): Karten mit 16/12dp-Inset |
| `PROVIDER_MENU` | Provider-Untermenü | `BotProfileProviderMenu` (`ui/bots/BotProfileOverview.kt`) | umgesetzt (4) |
| `PROFILE_MENU` | Profil-Untermenü | `BotProfileProfileMenu` (`ui/bots/BotProfileOverview.kt`) | umgesetzt (4) |

## Orbit als zweite App-Gestaltung (Phase 6)

- Umschalter: Einstellungen → Darstellung → **App-Design** mit genau Grok × Gemini und Orbit
  (`AppDesignSection.kt`, `AppDesignStore.kt`, eigenes SharedPreferences-File `homie_app_design`).
  Unabhängig von Hell/Dunkel/System, Einfach-/Erweitert-Ansicht, Schriftfamilie und Bot-Farben.
  Fehlende oder unbekannte Werte fallen auf Grok × Gemini (Default) zurück; der Default wird beim
  Start nie geschrieben. Der Wechsel läuft über `LocalAppDesign` live, ohne Activity-Neustart und
  ohne Navigation, Gespräche, Profile, Drafts, Freigaben oder Voice anzufassen.
- Tokens: `theme/OrbitDesign.kt` (`OrbitColors`, `OrbitShapes`, `OrbitSizeTokens`,
  `OrbitShapeTokens`, `orbitTypography`, `orbitColorScheme`, `orbitStatusColors`), Dunkel `#101216`,
  Hell `#F7F9FD`, Blau `#A1C7FF` dunkel / `#1456AD` hell, Manrope-Überschriften, Inter-Fließtext
  (bzw. gewählte App-Schrift), 16sp Chat. Keine Hex-Literale in Composables.
- Startseite (`BotHome.kt` + `OrbitHome.kt`): vier dauerhafte Ziele Agenten · Aktivität · Eingang ·
  Apps; „Neu“ ist Aktion (Composer-Kopfzeile), kein Ziel. Hero mit eingebetteter lokaler
  Berg-/Sternenhimmel-Grafik (`drawable-nodpi/orbit_hero_bg.webp`) und separatem Figuren-Layer,
  Waveform-Button startet den Live-Anruf. Agentenzeile: Avatar 44dp mit Arbeitsring, Name, Vorschau,
  Zeit und **ein** Statusindikator rechts (blauer Zähler = wartet auf dich, blauer Punkt =
  ungelesen). Tipp öffnet den Chat, Langdruck das vorhandene Kontextmenü – kein extra
  „Chat öffnen“, kein ⋮, kein Hinweistext. Eingang/Aktivität sind eingebettet, ihr Zurück wechselt
  auf Agenten, System-Zurück ebenso; Apps nutzt das vorhandene `HomeAppsContent`. Das
  Grok-Dock bleibt unverändert unabhängig.
- Chat: `OrbitChat.kt` (linksbündiger Header, Modell als Zweitzeile mit 48dp-Ziel und
  TalkBack-Label, flache 27dp-Composer-Insel) über `ChatHeaderPillForDesign`/`ChatComposerIsland`
  gewählt; Aktionen, Datenfluss und Voice-Live bleiben unverändert.
- Bewusst offen/abweichend: Kanban-, Profil- und Einstellungs-Unterseiten behalten die
  Grok-×-Gemini-/Material-Formensprache mit Orbit-Palette und -Typografie, keine
  Orbit-Sonderlayouts; der Prototyp ist ein Gestaltungsvorschlag, kein neuer Standard.
  Arbeitsring am Avatar ergänzt die Textmeldung „Arbeitet…“; die im Web animierten Punkte
  entfallen (reduzierte Bewegung, keine zusätzliche Animation).

## Lücken, die dieses Ticket schließt

- Kanban: sichtbare Schnellfilter (Alle / Hoch / Filter / + Neue Aufgabe) statt
  verstecktem Filter-Sheet und reinem Zurücksetzen-Link; Mehrfachauswahl aus der
  Top-Bar erreichbar (vorher nur über das Überlaufmenü); Aufgabenkarte hebt sich
  als `surfaceContainerHigh` (Karte 2) vom Board ab; Detail-Titel nutzt die
  gemeinsame Top-Bar-Typografie.
- Einstellungen: Abmelden folgt der Danger-Form der Spezifikation; Über-Karte
  trägt den App-Claim.
- Onboarding/Login: Hero, Claim und Buttonbeschriftung („Verbinden & Anmelden“ /
  „Connect & sign in“) entsprechen der Spezifikation; Eingabefelder in
  `TonalDefaults.FieldShape`, ältere rohe Material-Buttons entfernt.
- `docs/design/coverage.md` (diese Datei) hält den Abgleich dauerhaft fest.

## Bewusst offen (kein Platzhalter, nur nicht Teil dieses Tickets)

- Kanban-Mockup zeigt „Arbeit / Bereit / Prüfung / Fertig“; die App behält alle
  echten Statusspalten (`triage`, `todo`, `scheduled`, `ready`, `running`,
  `blocked`, `review`, `done`, `archived`) – Spalten sind reine Filterschips der
  Statusleiste, keine Platzhalter.
- Die Mockup-Karte zeigt einen Prioritäts-Schip „Hoch“ pro Aufgabe; die App
  filtert danach in der Schnellfilter-Zeile und behält die vorhandenen
  Status-/Zuweisungs-Schips auf der Karte.
- `BotProfileOverview` behält seine Untermenüs (siehe `DESIGN.md`), weiterhin
  kein eigener Abschnittstitel über den Karten.
