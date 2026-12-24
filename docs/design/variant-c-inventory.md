# Design-System Variante C — Inventar und Umsetzungsplan

Vorgabe: `HOMIE_DESIGN_SYSTEM.md` (Drive, Pub → Homie-design). Dieses Dokument listet alle Screens,
Dialoge und Sheets aus dem Code und hält fest, wo die Spezifikation vom Code abweicht.

## Gemeinsame Bausteine (Paket 0, dieser Branch)

| Baustein (Spec) | Code | Wirkung |
|---|---|---|
| Farb-Tokens 2.1 | `theme/Color.kt` (`Home*`, `HomeLight*`), `theme/HomeBotScheme.kt` `homeBot()` | Alle Shell-Screens (via `ShellPalette`) und der Chat bekommen die Werte zentral; `onSurfaceSubtle` als Extension `ColorScheme.onSurfaceSubtle` |
| TonalCardGroup / ListRow | `ui/common/GroupedCard.kt` (`GroupedCard`, `GroupedRow`, `GroupedSwitchRow`), `ui/common/TonalComponents.kt` (`TonalCard`, `TonalCardGroup`, `TonalDivider`, `TonalSectionLabel`) | 18 dp, `surfaceContainer`, 1 dp `outlineVariant`, Hairlines zwischen Zeilen |
| Settings-Gruppen | `SettingsGroup` / `SettingsSegmentedCard` / `SettingsSegmentedSwitchItem` | Eine Gruppe = eine Tonal Card; Zeilen flach mit Hairline (`LocalInTonalGroup`) |
| Unified TopAppBar | `HermesScaffold` | Titel 20 sp Medium für alle Scaffold-Screens |
| Unified Bottom Sheet | `applock/PrivateWindows.kt` `ModalBottomSheet` (Defaults) + `SheetHeader`, `SheetRow`, `TonalDragHandle` | Alle 22 Sheets: 24 dp oben, `surfaceContainer`, Handle 34×4 dp |
| Unified AlertDialog | `applock/PrivateWindows.kt` `AlertDialog` (Defaults) + `KeyValueGrid` | Alle AlertDialogs: 24 dp, `surfaceContainerHigh`, Text `onSurfaceVariant` |
| Filter-Chips / Status-Pills | `TonalFilterChip`, `StatusPill(PillTone)` | neutral, keine Bot-Farben |

## Annahmen der Spezifikation gegen den Code

| Annahme | Befund im Code | Entscheidung |
|---|---|---|
| Schriftart/-größe unter *Darstellung* einstellbar | Ja: `FontFamilyPicker` + Chat-Schriftgrößen-Slider in `AppearanceSection.kt` | bleibt unverändert; nur Default `standard` liest im Chat jetzt Inter statt Literata (Literata wählbar) |
| `outline` = Weiß/Schwarz @ 16 % | `ThemeContrastTest` verlangt 3:1 für `outline` (Feldrahmen, WCAG 1.4.11) | `outline` bleibt deckend (`#889294` / `#6F797B`); nur `outlineVariant` (Card-Kontur, Hairline) nutzt 7 % |
| Segmented „Voice messag" abgeschnitten | Spracheingabe hat drei Modi (`GATEWAY`, `ON_DEVICE`, `VOICE_MESSAGE`) | Labels gekürzt: DE `Gateway / Lokal / Audio`, EN `Gateway / Local / Audio`; Vorlesen ebenso `Lokal` / `Local` |
| Settings-Untermenüs „flach" | Unterseiten nutzen bereits `SettingsGroup`/`SettingsSegmentedCard` (segmentierte Einzelkarten) | jetzt eine Tonal Card je Gruppe, ohne Screen-Änderung |
| Pop-ups *Bot-Long-Press*, *Neuer Chat*, *Agent wechseln* | Long-Press = `HomeBotContextMenu.kt` (DropdownMenu), Agent wechseln = `profiles/AgentSwitcherDropdown.kt` (DropdownMenu), Neuer Chat = `HomeNewMessage.kt` (Sheet) | Paket 3: DropdownMenus → Unified Sheet |
| Dynamic Color / Theme-Presets | Shell nutzt seit Redesign Phase 3 nur `homeBot()`; Presets wirken nicht mehr in der Shell | Tokens nur in `homeBot()` |

## Inventar

**Screens (NavigationKeys):** Achievements, AddGateway, Analytics, AuthLogin, Billing, BotHome, Bots
(nicht mehr in Registry), Capabilities, Channels, Chat, ClientCertificates, Config, Connections,
CronInbox, CronJobs, Files, Gateway, History, Inbox, Kanban (+ KanbanTask), Keys, Landing,
LocalModels, Logs, Memory, Model, Pairing, PetCreate, PetGallery, Pet, Profiles, Projects,
Providers, Settings (+ Connection, Appearance, Language, Chat, Behavior, Notifications, Security,
Vault, About), System, Webhooks; Fork: BotSettings, BotSkills/BotToolsets, GroupList, HostedRooms,
ToolsetDetail, Sessions.

**Sheets (22):** PrivateWindows (Wrapper), Kanban + KanbanFilter, ModelPicker, Projects, Plugins,
CreateBot, EditBot, HomeNewMessage, HomeSheets, SessionIntegrations, SideQuestion,
ConnectionQuickSwitcher, ChatTimeline, ConnectionSetup, McpQuickToggle, ProjectPicker,
SubagentInspection, SessionControl, ContextDetail, PendingSendRecovery, McpServers.

**Dialoge (≈70 Dateien):** u. a. common/ConfirmDialog, DetailDialog, WhatsNew, AppUpdate,
ActionProgress; bots/BotIconPicker, BotPetAvatarPicker, CreateGroupChat, GroupChatSettings,
HostedRoom*; cron/CronJobs + CronInboxContent; kanban/* (CreateTask, Orchestration,
BoardSettings); model/MoaConfig; skills/* (Detail, Preview, Editor); settings/ProfileEditor,
VaultEdit, CustomAccentPicker, AndroidCaPicker, ClientCertificates; sessions/*; chat/ChatDialogs,
ArtifactPreview, MediaViewer, ImageViewer, SandboxApproval, SystemBubble; mcp/McpDialogs;
plugins/PluginDetail; profiles/AgentName, ProfileBuilder; projects/RemoteFolderPicker;
authlogin/CertificatePrompt, DashboardSetupGuide; channels/TelegramOnboarding;
system/HookCreate; wrapped/Wrapped2026Sheet.

**DropdownMenus (22 Dateien):** Config, Kanban (4), Connect, Profiles, AgentSwitcher, CronJobs,
SessionActionMenu, HostedRoomContext, Bots, ExposedDropdownField, AppLanguageMenu, Achievements,
AppearanceSection, VaultEdit, HomeBotContextMenu, PetGallery, PetCreate, ComposerToolbar.

## Pakete

0. Bausteine + Referenz-Screen Einstellungen (Hub + alle Unterseiten) — **Abnahme durch Thomas**
1. Home (`BotHome`, Hero, Ungelesen/Arbeitet nach 3.8, Suche, Apps-Sheet)
2. Chat (Bubbles, Composer, Stop-Button, Wellenpunkte, Top-Bar-Pill)
3. Pop-ups: Bot-Long-Press, Neuer Chat, Agent wechseln, Modell wechseln → Unified Sheet mit `SheetHeader`/`SheetRow`
4. Bot-Profil, Chats-Liste, Bot-Einstellungen
5. Inbox + Cron-Inbox (neutrale Filter-Chips), Routinen + Neuer Cron-Job
6. Memory, Projekte, Skills/Toolsets
7. Restliche Werkzeug-Screens (Kanban, Modelle, Provider, Keys, Logs, System, …) und alle Dialoge
