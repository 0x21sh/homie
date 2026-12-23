# Ansicht (einfach/erweitert) – Funktions- und Menü-Review

Ticket t_fe04a7c5. Branch `feat/global-view-mode-1.0.10`, Basis = Stand Release 1.0.10 (`576812d0`).

## Konfigurationsmodell

| Baustein | Ort | Aufgabe |
|---|---|---|
| `AppViewMode` (`SIMPLE`/`ADVANCED`, Default `SIMPLE`) | `data/local/AppViewModeStore.kt` | persistierter Modus, eigene Prefs `homie_app_view_mode` |
| `AppViewModeStore` | dto. | Prozess-Store, `init` in `HermesControlApp`, `isAdvanced()` für Nicht-Compose-Code (ChatViewModel) |
| `LocalAppViewMode` / `ProvideAppViewMode` | `ui/viewmode/AppViewMode.kt` | CompositionLocal, einmal in `MainActivity.setContent` bereitgestellt → Umschalten wirkt sofort app-weit |
| `isAdvancedView()`, `AdvancedCollapsible` | dto. | zentrale Sichtbarkeit; einfache Ansicht = eingeklappte Zeile „… · tippen zum Anzeigen“, nie Sackgasse |
| `TECHNICAL_DESTINATIONS` | dto. | Liste technischer App-Ziele |
| `ChatDetailPrefs.effective()` | dto. | was der Chat rendert (Stats/Provider/Tool-Schritte) |
| `foldTechnicalRows()` | `ui/settings/SettingsViewModeFold.kt` | Settings-Hub: technische Zeilen → eingeklappte Sektion „Weitere Einstellungen“ |
| `ViewModeSection` | `ui/settings/components/ViewModeSection.kt` | Schalter „Ansicht → Erweiterte Funktionen“ oben in Darstellung |

Unabhängig vom Auge in „Apps entdecken“: `SimpleModeStore` wird nicht gelesen oder geschrieben (Test `AppViewModeStoreTest.view mode does not touch the apps Simple Mode`).

## Inventar und Urteil

Legende Urteil: **S** = bleibt immer sichtbar, **E** = nur erweitert (einfach: eingeklappt), **Z** = gehört zusammen/gebündelt, **T** = toter Upstream-/Legacy-Rest.

### Einstellungen-Hub (`ui/settings/SettingsScreen.kt` → `settingsSections`)

| Eintrag | Ziel | Zweck | Zielgruppe | Urteil | Umsetzung |
|---|---|---|---|---|---|
| Darstellung | `SettingsAppearance` | Theme, Farben, Schrift, Icon, **Ansicht** | Endbenutzer | S | + Sektion „Ansicht“ |
| Chat | `SettingsChat` | Schriftgröße, Eingabe, Vorlesen | Endbenutzer | S | Gruppe „Nachrichtendetails & Werkzeuge“ eingeklappt |
| Benachrichtigungen | `SettingsNotifications` | Alerts | Endbenutzer | S | Connector-Push eingeklappt |
| Allgemein | `SettingsBehavior` | Sprache, Bildschirm an, Haptik | Endbenutzer | S | – |
| Simple-Mode-Sichtbarkeit | `SettingsSimpleMode` | Apps des Auges | Endbenutzer | S | unverändert |
| Verbindung | `SettingsConnection` | Server-Profile, URLs, Tokens | technisch | E | in „Weitere Einstellungen“ |
| Sicherheit | `SettingsSecurity` | Profil-/App-Sperre | Endbenutzer | S | Netzwerk/Zertifikate eingeklappt |
| Tresor | `SettingsVault` | Vault-Quellen/-Einträge | technisch | E | in „Weitere Einstellungen“ |
| Erfolge | `AchievementsScreen` | Upstream-Gamification | Nebenfunktion | E | in „Weitere Einstellungen“ |
| Über | `SettingsAbout` | Version/Update | Endbenutzer | S | – |
| Rückblick 2026 | `Wrapped2026Notice` | Upstream-Jahresrückblick | Nebenfunktion | E | in „Weitere Einstellungen“ |
| Unterstützen | Support-URL | Spende | Endbenutzer | S | – |

### Unterseiten

| Pfad | Abschnitt | Zielgruppe | Urteil | Umsetzung |
|---|---|---|---|---|
| `SettingsSubPages.kt` `SettingsAppearancePage` | AppearanceSection, LauncherIconSection | Endbenutzer | S | `ViewModeSection()` oben |
| `components/AppearanceSection.kt` `ChatSection` Gruppen 1–2 | Eingabe, Lesen (Schriftgröße, Pinch) | Endbenutzer | S | – |
| dto. Gruppe 3 | `settings_item_message_stats`, Token/TPS, `settings_item_show_model_provider`, Tools gruppieren, kompakte Aktivität | technisch | E | `AdvancedCollapsible`; Werte wirken in einfacher Ansicht nicht (s. Chat) |
| `SettingsSecurityPage` | Zugriff (Profil-/App-Sperre) | Endbenutzer | S | – |
| dto. | Netzwerk: mTLS-Zertifikate, `ServerTrustSection` | technisch | E | `AdvancedCollapsible` |
| `SettingsNotificationsPage` | Alerts | Endbenutzer | S | – |
| dto. | `ConnectorPushSection` (Relay-URL, Pairing) | technisch | E | `AdvancedCollapsible` |
| `SettingsBehaviorPage` | Sprache + Sitzung | Endbenutzer | S | – |
| `SettingsLanguagePage` / Route `SettingsLanguage` | Sprache (Duplikat) | – | Z/T | einziger Aufrufer war `HomeSettingsSheet` (tot, entfernt); Sprache liegt in „Allgemein“. Route bleibt registriert (Backstack-Restore) |
| `SettingsConnectionPage`, `ConnectionsPage`, `ClientCertificatesPage` | Server | technisch | E | über „Weitere Einstellungen“/Sicherheit erreichbar |
| `SettingsVaultPage` | Vault | technisch | E | über „Weitere Einstellungen“ |

### Apps-Sheet (`ui/home/HomeSheets.kt`, Quelle `ScreenRegistry.ALL_SCREENS`)

| App (Key) | Zielgruppe | Urteil | Umsetzung |
|---|---|---|---|
| Inbox, Gruppenchats, Modelle, Kanban, Dateien, Erfolge, Einstellungen | Endbenutzer | S | – |
| Config, Pairing, Keys, Channels, System, Logs, Local Models, Providers, Capabilities, Webhooks, Analytics, Billing, Connections | technisch | E | Auge offen (alle Apps) + einfache Ansicht: am Listenende in eingeklappter Gruppe „Technik“; erweiterte Ansicht: normal in der Liste |
| Auge geschlossen (`SimpleModeStore`, kuratierte Auswahl), Stift → `SettingsSimpleMode` | – | S | **unverändert**: die vom Nutzer gewählte Auswahl wird von der Ansicht nie gefiltert |
| Profil-Einstellungen-Kachel | Endbenutzer | S | – |


### Bot-/Profilseite (`ui/bots/BotProfileOverview.kt`, Aufrufer `BotSettingsScreen.kt` `BotSettingsPage.OVERVIEW`)

| Zeile | Ziel | Zielgruppe | Urteil | Umsetzung |
|---|---|---|---|---|
| Chats, Gruppenchats | Chats | Endbenutzer | S | – |
| Routinen, Erinnerung, Projekte, Benachrichtigungen | Bot konfigurieren | Endbenutzer | S | – |
| Profil (Server-Profil/Config), Skills, Nutzung (Analytics), Toolsets, Webhooks | Bot konfigurieren | technisch | E | einfache Ansicht: eingeklappte Karte „Erweiterte Bot-Einstellungen“ am Ende; erweitert: an alter Stelle |
| Bearbeiten, Löschen | Kopf | Endbenutzer | S | – |
| `BotSettingsOverview` + Hub-Seiten `AUTOMATION`/`CAPABILITIES`/`KNOWLEDGE` (`BotSettingsScreen.kt`) | Legacy-Übersicht | – | T | nur noch von einer Preview erreicht; **nicht** entfernt, weil `BotSettingsScreen.kt`/`NavigationKeys.kt` Merge-Hotspots sind und die Enum-Werte serialisiert werden. Folgeaufgabe |

### Chat

| Pfad | Element | Zielgruppe | Urteil | Umsetzung |
|---|---|---|---|---|
| `ChatScreen.kt` Kopf | „+“ neuer Chat, Profilname → Bot-Seite | Endbenutzer | S | – |
| `fullbleed/FullBleedAgentMessage.kt`, `UserBubble.kt` | Token-/TPS-Statistik | technisch | E | `ChatViewModel.refreshSettings` → `ChatDetailPrefs.effective(false)`: aus |
| `components/ComposerToolbar.kt` | Provider im Modell-Label | technisch | E | dto.: aus |
| `fullbleed/FullBleedTurns.kt` `forChatActivityMode` / `groupIntoTurns` | Tool-Schritte | technisch | E | einfache Ansicht: kompakt + gruppiert (Freigaben/Rückfragen bleiben sichtbar); gespeicherte Einstellungen bleiben unverändert |
| `components/GrokChatOverflowMenu.kt` | altes „…“-Menü | – | T | **entfernt**: kein Aufrufer (Overflow-Menü wurde durch „+“ ersetzt, Kommentar in `ChatScreen.kt`) |
| `components/ChatOverflowMenu.kt` | Upstream-„…“-Menü | – | T | nur Preview-Aufrufer; Upstream-Datei, bleibt wegen Merge, Folgeaufgabe |
| Composer: Modell-Sheet, Reasoning, Mikrofon, Live | Endbenutzer | S | – |

### Sonstige Reste

| Pfad | Befund | Urteil | Umsetzung |
|---|---|---|---|
| `ui/home/HomeSettingsSheet.kt` | GrokBot-Settings-Sheet, kein Aufrufer (`grep -rn "HomeSettingsSheet("` leer) | T | **entfernt**; alle Ziele (Billing, Connections, Appearance, Language, Security, Channels, Config, Pairing, Memory, Vault, Certificates, About) bleiben über Hub/Apps erreichbar |

## Belege (grep)

```
grep -rn "HomeSettingsSheet(\|GrokChatOverflowMenuContent(" app/src   # nur Definitionen
grep -rn "ChatOverflowMenuContent(" app/src                          # nur Preview
grep -rn "BotSettingsOverview(" app/src                               # nur Preview
grep -rn "navigateTo(SettingsLanguage)\|open(SettingsLanguage)" app/src  # nur im toten Sheet
grep -rn "isMessageStatsEnabled\|isModelProviderShown" app/src/main   # ChatViewModel.refreshSettings + SettingsViewModel
```
