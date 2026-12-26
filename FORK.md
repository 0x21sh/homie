# FORK.md — Homie

Bewusste Abweichungen dieses Forks vom Upstream (`Hy4ri/hermes-mobile`).
Bei jeder Übernahme aus dem Upstream prüfen, dass davon nichts verloren geht.

## Remotes & Sync-Stand

- Upstream = https://github.com/Hy4ri/hermes-mobile, `origin` = 0x21sh/homie
- Letzter Voll-Merge: Upstream v5.2.1. **Seit 26.12.2026 gibt es keine Voll-Merges mehr.**
- Der automatische Bericht beginnt nach Upstream `d211df86` (v5.5.0). Die 21 Commits davor behandelt ein eigenes Ticket.

## Übernahme-Regeln

1. **Nie den ganzen Upstream mergen.** Übernommen wird nur einzeln und nur nach Freigabe von Thomas.
2. Je Übernahme ein Commit, per `git cherry-pick -x <hash>` oder als Nachbau. Der Upstream-Hash steht immer in der
   Commit-Nachricht, beim Nachbau als Zeile `Upstream: Hy4ri/hermes-mobile@<hash>`.
3. Bei Konflikten bleiben Homie-Layout und Homie-Funktionen; übernommen wird nur die Logik des Fixes.
4. Gestrichene Bereiche (Admin-Seiten, Pet, Widgets, SSH-Tunnel usw.) kommen nicht über einen Cherry-Pick zurück.
5. Änderungen an Server und Upstream meldet der tägliche Sync-Bericht, siehe `docs/sync-report.md`.
   Er übernimmt nie Code. Seine Tickets starten blockiert.

## Hotspots (Upstream-Dateien mit starken Fork-Änderungen)

`ui/chat/ChatScreen.kt`, `ui/chat/ChatViewModel.kt`, `ui/bots/BotsViewModel.kt`, `ui/bots/BotsScreen.kt`,
`ui/bots/EditBotBottomSheet.kt`, `ui/cron/CronInboxContent.kt`, `ui/cron/CronJobsScreen.kt`,
`ui/cron/CronJobsViewModel.kt`, `ui/common/BotAvatar.kt`, `ui/common/HermesScaffold.kt`,
`Navigation.kt`, alle `res/values*/strings.xml`.

## Fork-Features (Checkliste)

### Home / Bots
- [ ] Bot-Home (`ui/home/BotHome.kt`): Bot-Liste, Suche in Bot-Chats, Gruppenchats als Icon in der unteren Leiste
- [ ] Aktive Bots auf Home (Avatar-Glow, drei animierte Punkte), wartende Chats im Inbox
- [ ] Bot-Icons: animierte/persistente exklusive Icon-Packs, größere Augen, Foto-Upload und Pet-Auswahl im Avatar-Editor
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
