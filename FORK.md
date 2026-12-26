# FORK.md — Homie

Bewusste Abweichungen dieses Forks vom Upstream (`Hy4ri/hermes-mobile`).
Bei jedem Upstream-Merge: Punkt für Punkt prüfen, dass nichts verloren geht.

## Remotes & Sync-Stand

- Upstream = https://github.com/Hy4ri/hermes-mobile (kein Git-Remote eingerichtet; Sync per `git fetch <URL> main`), `origin` = 0x21sh/homie
- Letzter Sync-Stand: Upstream v5.2.1 (Branch `chore/merge-upstream-5.2.1`); davor Tag `fork-sync-v5.0.1` (nach jedem Merge neuen Tag `fork-sync-vX.Y.Z` setzen)
- `git rerere` ist aktiviert (gelöste Konflikte werden wiederverwendet)

## Merge-Regeln

1. Immer mergen (kein Rebase), Branch `chore/merge-upstream-X.Y.Z`, PR gegen `main`.
2. Konflikte: Fork-Layout und Fork-Features behalten, neue Upstream-Logik/Bugfixes einbauen.
3. Vorab: `git diff --stat fork-sync-vOLD..upstream/main` und Überschneidungen mit
   `comm -12 <(git diff --name-only fork-sync-vOLD upstream/main | sort) <(git diff --name-only fork-sync-vOLD HEAD | sort)`.
4. Nach dem Merge: `git diff fork-sync-vOLD HEAD -- <Hotspot-Dateien>` auf stille Verluste prüfen.
5. Neue Fork-Features in eigene Dateien; in Upstream-Dateien nur kleine Einhängepunkte.

## Hotspots (Upstream-Dateien mit starken Fork-Änderungen)

`ui/chat/ChatScreen.kt`, `ui/chat/ChatViewModel.kt`, `ui/bots/BotsViewModel.kt`, `ui/bots/BotGroupCards.kt`,
`ui/bots/EditBotBottomSheet.kt`, `ui/cron/CronInboxContent.kt`, `ui/cron/CronJobsScreen.kt`,
`ui/cron/CronJobsViewModel.kt`, `ui/common/BotAvatar.kt`, `ui/common/HermesScaffold.kt`,
`Navigation.kt`, alle `res/values*/strings.xml`.

## Bewusst entfernt (beim Übernehmen aus Upstream nicht zurückholen)

- Navigations-Seitenleiste mit allen Wischgesten (`AdaptiveNavigationShell`, `NavigationDrawerBody`, `DrawerGestureController`);
  Ersatz ist „Apps entdecken“, sortiert nach `AppGroup`. `NavIcon` kennt nur noch `Back`.
- Alte Bot-Übersicht (`BotsScreen`, `BotCard`), `ConnectScreen` + `ConnectViewModel`, `ChatOverflowMenu`, `SessionsDialogs`,
  `SupportSection`, `CustomThemeSection` + `CustomThemePickerDialog`, `KanbanSyncCoordinator`, `ToolSchemaRegistry`
- Free-Tier-Hinweise (`free_tier.status`, `FreeTierNoticeCard`)
- Jahresrückblick 2026 (`ui/wrapped`, `data/wrapped`)
- Seiten Abrechnung, Erfolge, Dateien, lokale Modelle, System, Logs (`ui/billing`, `ui/achievements`, `ui/files`,
  `ui/localmodels`, `ui/system`, `ui/logs`) und die Tresor-Verwaltung; die Tresor-Karten im Chat bleiben
- Seiten Fähigkeiten-Hub, Plugins, MCP, Toolsets, Webhooks, Kanäle, Kopplung, Konfiguration, Schlüssel, Provider
  (`ui/capabilities`, `ui/connectors`, `ui/plugins`, `ui/mcp`, `ui/toolsets`, `ui/webhooks`, `ui/channels`,
  `ui/pairing`, `ui/config`, `ui/keys`, `ui/providers`) samt Toolset-Schnellschalter im Chat; Skills je Bot,
  Speicher-Provider und Push-Kopplung bleiben
- 32-Bit- und x86-Bibliotheken: Release nur `arm64-v8a`, Debug zusätzlich `x86_64` für den Emulator

## Fork-Features (Checkliste)

### Home / Bots
- [ ] Bot-Home (`ui/home/BotHome.kt`): Bot-Liste, Suche in Bot-Chats, Gruppenchats als Icon in der unteren Leiste
- [ ] Aktive Bots auf Home (Avatar-Glow, drei animierte Punkte), wartende Chats im Inbox
- [ ] Bot-Icons: animierte/persistente exklusive Icon-Packs, größere Augen, Foto-Upload im Avatar-Editor
- [ ] Bot-Settings: Profil- und Gruppennavigation konsolidiert, im Chat-Menü erreichbar
- [ ] Share-Intent: Bot auswählen beim Teilen nach Hermes
- [ ] Launcher-Icon (Hoodie-Character)

### Cron Inbox
- [ ] Posteingang auf Home (`HomeInboxButton`, `ui/inbox/InboxOverview.kt`, `ui/inbox/InboxMessages.kt`): Punkt über alle Profile, Übersicht, Nachrichten je Profil

### Chat
- [ ] Schwebender Chat-Header (nur Bot-Name), Text blendet hinter der Leiste aus
- [ ] Modell-Picker in der Composer-Toolbar
- [ ] Feinere Schriftgrößen-Stufen, kompakter Aktivitätsmodus, abgeschlossene Terminal-Ausgabe ausgeblendet
- [ ] Diktat mit automatischem Senden
- [ ] Haptisches Feedback in Menüs, Home, Bot Settings
- [ ] Komfort-Einstellungen im Login-Screen

### Voice
- Live Voice kommt komplett vom Upstream (`voice/live/*`, `ChatVoiceLiveDelegate`, `VoiceLive*`-UI). Der eigene Gemini-Live-Code des Forks
  (`data/voice/gemini/*`, `BotVoiceDialog`, `VoiceCallControls`, `VoiceCallSection`) wurde mit dem Merge auf 5.2.1 entfernt.
- [ ] Mikrofon: Tap = On-Device-Diktat (Standard `VoiceInputMode.ON_DEVICE`, Fork-Abweichung), Halten = Sprachnotiz; Diktat läuft über
  `dictationTarget`/`onDictation` und kann automatisch senden (`autoSendDictation`)

### i18n
- [ ] Fork-Strings in 12 Locales übersetzt (Ziel: in `strings_fork.xml` auslagern)

## Backlog (Konfliktreduzierung)

- [ ] `ChatScreen.kt`: Fork-Teile in eigene Composables/Dateien auslagern
- [ ] Fork-Strings pro Locale in `strings_fork.xml` trennen
- [ ] Allgemein nützliche Fixes als PR an Upstream schicken
