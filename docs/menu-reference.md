# Homie – Menüreferenz

Diese Seite erklärt jeden Menüpunkt der Homie-App: wo du ihn findest, was er tut und was dafür
nötig ist. Grundlage ist der Code auf `main` (Version 1.0.12, Commit `6fab5b78`). Die Bezeichnungen
stammen aus den deutschen Texten der App (`app/src/main/res/values-de/`). In Klammern stehen die
internen Namen (Bildschirm-Schlüssel, Text-ID, Datei), damit du Stellen im Code wiederfindest.

Zwei Schalter verändern, was du siehst. Sie sind unabhängig voneinander:

- **Ansicht** (Einstellungen → Darstellung → „Erweiterte Funktionen“): Die einfache Ansicht klappt
  technische Menüs ein, die erweiterte zeigt alles. Eine frische Installation startet in der
  einfachen Ansicht (`AppViewMode.DEFAULT = SIMPLE`).
- **Einfacher Modus von „Apps entdecken“** (das Auge im App-Fenster der Startseite): Er filtert nur
  die Kacheln dieses Fensters auf eine Auswahl. Er ist ab Werk an (`SimpleModeConfig.enabled = true`).

Für fast alles brauchst du eine angemeldete Verbindung zu einem Hermes-Gateway. Ohne Anmeldung
zeigt die App nur den Startbildschirm zum Verbinden.

## Inhalt

- [Grundbegriffe und Voraussetzungen](#grundbegriffe-und-voraussetzungen)
- [Startseite](#startseite)
- [Apps entdecken](#apps-entdecken)
- [Seitenleiste](#seitenleiste)
- [Alle Bildschirme der App](#alle-bildschirme-der-app)
- [Bot-Einstellungen (Profil-Einstellungen)](#bot-einstellungen-profil-einstellungen)
- [Einstellungen](#einstellungen)
- [Einstellungen – Unterseiten](#einstellungen--unterseiten)
- [Profilsperre, App-Sperre und Rechte](#profilsperre-app-sperre-und-rechte)
- [Vollständigkeitsliste](#vollständigkeitsliste)

## Grundbegriffe und Voraussetzungen

| Begriff | Bedeutung |
| --- | --- |
| Gateway | Der Hermes-Server, mit dem sich die App verbindet. Fast alle Bildschirme zeigen Daten von dort. |
| Angemeldet | Die App hat ein gültiges Token für das Gateway (`hasToken` in `Navigation.kt`). Ohne Token startet die App auf dem Verbindungsbildschirm (`LandingScreen`). |
| Profil / Bot | Ein Agentenprofil auf dem Gateway. Auf der Startseite erscheint jedes Profil als Bot. |
| Aktives Profil | Das Profil, auf das sich Chat, Verlauf, Routinen usw. gerade beziehen. |
| Einfache / erweiterte Ansicht | Globale Ansicht, siehe Einleitung (`AppViewModeStore`, `ui/viewmode/AppViewMode.kt`). In der einfachen Ansicht stehen technische Teile in eingeklappten Zeilen mit dem Hinweis „In der einfachen Ansicht eingeklappt · tippen zum Anzeigen“ (`view_mode_collapsible_hint`). Gelöscht wird dabei nichts. |
| Einfacher Modus | Filter für das Fenster „Apps entdecken“ (`SimpleModeStore`, `data/local/SimpleModeStore.kt`). |
| Profilsperre | Sperrt die App per PIN auf ein Profil, siehe [Profilsperre, App-Sperre und Rechte](#profilsperre-app-sperre-und-rechte). |

## Startseite

Die Startseite heißt in der Seitenleiste „Start“ (`home_title`) und ist der normale Einstieg nach
der Anmeldung (`BotHomeScreen`, Datei `ui/home/BotHome.kt`). Ist die Profilsperre aktiv, startet die
App stattdessen direkt im Chat.

| Menüpunkt | Wo/Icon | Was es tut | Voraussetzung/Hinweis |
| --- | --- | --- | --- |
| Posteingang (`cron_inbox_title`) | Rundes Ablage-Symbol ganz oben links (`HomeInboxButton`) | Öffnet den Posteingang aller Profile. Ein blauer Punkt ohne Zahl erscheint, sobald irgendein Profil ungelesene Posteingangs-Nachrichten hat. | Ausgeblendet bei aktiver Profilsperre. |
| Ausgeblendete Bots anzeigen / verbergen (`bots_show_hidden`, `bots_hide_hidden`) | Augen-Symbol oben rechts | Zeigt Bots, die du ausgeblendet hast, wieder in der Liste an oder blendet sie erneut aus. | Erscheint nur, wenn es ausgeblendete Bots gibt. Ausgeblendet bei Profilsperre. |
| Bot erstellen (`bots_action_create`) | Plus-Symbol oben rechts | Öffnet den Dialog zum Anlegen eines neuen Bots mit Name, Titel, Beschreibung, Farbe, Bild oder Icon. Ein Pet-Avatar lässt sich dort ebenfalls wählen (`CreateBotDialog`). | Ausgeblendet bei Profilsperre. Legt ein neues Profil auf dem Gateway an. |
| Haupt-Bot | Großes rundes Bild in der Mitte mit dem Namen darunter | Öffnet den Chat des Standardprofils (des Profils mit `is_default`, sonst „default“, sonst des ersten). | Arbeitet der Bot gerade, pulsiert der Name in der Hinweisfarbe. |
| Bot-Liste | Zeilen unter dem Haupt-Bot | Ein Tipp öffnet den Chat dieses Bots und macht ihn zum aktiven Profil. | Bei Profilsperre erscheinen nur Bots des gesperrten Profils. Ist die Liste leer, steht dort „Keine Bots gefunden“ (`bots_empty_title`). |
| Arbeitsanzeige „Arbeitet“ (`bots_status_working`) | Punkte bzw. Ring um das Bot-Bild | Zeigt, dass in diesem Bot gerade eine Sitzung läuft. Die App fragt den Status regelmäßig beim Gateway ab (`ui/home/HomeBotWorkStatus.kt`). | Hat Vorrang vor dem Ungelesen-Punkt. |
| Ungelesen-Punkt „Ungelesen“ (`bots_status_unread`) | Kleiner Punkt am Bot | Der Bot hat eine fertige Antwort, die du noch nicht gelesen hast. | Verschwindet, sobald du den Chat öffnest. |
| Verbindungshinweis (`HomeConnectionNotice.kt`) | Graue Zeile über der Bot-Liste | Zeigt den Verbindungsstand, wenn die Verbindung zum Gateway länger als zehn Sekunden fehlt. „Neu verbinden“ startet einen neuen Versuch. | Beim Start und beim Zurückholen der App bleibt die Startseite in dieser Zeit ohne Meldung. |
| Bot-Optionen (`home_bot_menu_open`) | Langes Drücken auf eine Zeile der Bot-Liste (`HomeBotContextMenu.kt`) | Öffnet das Kontextmenü dieses Bots, siehe nächste Tabelle. | Nur für die Zeilen der Liste, nicht für den Haupt-Bot in der Mitte. |
| Apps entdecken (`home_apps_title`) | Rundes Raster-Symbol unten links | Öffnet das Fenster mit allen Apps der App, siehe [Apps entdecken](#apps-entdecken). | – |
| Suchen (`home_search`) | Suchfeld unten | Durchsucht die Chats aller sichtbaren Bots. Ein Treffer öffnet den Chat im passenden Bot. Das Kreuz leert die Suche. | Mindestens zwei Zeichen („Gib mindestens zwei Zeichen ein“, `home_search_minimum`). Können einzelne Bots nicht durchsucht werden, erscheint ein Hinweis mit „Erneut versuchen“. |
| Neue Nachricht (`home_new_message`) | Stift-Symbol rechts neben der Suche (`HomeNewMessage.kt`) | Öffnet eine Bot-Auswahl. Nach dem Tipp auf einen Bot öffnet sich ein neuer Chat mit diesem Bot, und das Eingabefeld ist schon aktiv. | Nur sichtbar, wenn mindestens ein Bot da ist und du gerade nicht für eine Freigabe einen Bot auswählst. |
| Neue Gruppe (`home_new_group`) | Runder Gruppen-Knopf oben rechts im Fenster „Neue Nachricht“, rot solange er an ist | Schaltet dasselbe Fenster auf „Neue Gruppe“ um: Bots antippen, Namen eingeben, „Gruppe erstellen“. Ohne Namen heißt die Gruppe wie ihre Mitglieder. | Braucht mindestens zwei Bots und einen noch nicht vergebenen Namen. |
| Gruppenchats (`group_list_title`) | Abschnitt unter der Bot-Liste mit dünner Linie und Pfeil (`HomeGroups.kt`) | Zeigt Gruppenchats und gehostete Räume. Der Pfeil klappt sie ein oder aus, ein Tipp öffnet den Chat. Langes Drücken bietet „Chat öffnen“ und „Löschen“. | Erscheint nur, wenn es Gruppen gibt oder das Laden fehlschlug. Nicht bei Profilsperre oder beim Teilen. „Löschen“ fehlt bei Räumen, deren Gateway das nicht kann. |
| Bot auswählen (`share_choose_bot`) | Leiste oben, wenn du aus einer anderen App etwas an Homie teilst | Hinweis, dass du einen Bot wählen sollst, der das Geteilte als Entwurf bekommt. „Abbrechen“ verwirft das Geteilte. | Nur beim Teilen. Nicht bei Profilsperre. |

### Kontextmenü eines Bots (langes Drücken)

| Menüpunkt | Wo/Icon | Was es tut | Voraussetzung/Hinweis |
| --- | --- | --- | --- |
| Neue Session (`home_bot_menu_new_session`) | Sprechblase mit Plus | Macht den Bot aktiv und öffnet einen neuen, leeren Chat. | – |
| Sitzungen (`home_bot_menu_sessions`) | Sprechblase | Öffnet die letzten Chats des Bots (Bot-Einstellungen → Chats). | – |
| Alle als gelesen markieren (`home_bot_menu_mark_all_read`) | Sprechblase mit Haken | Markiert alle ungelesenen Chats dieses Bots als gelesen (`HomeMarkAllRead.kt`). Zahl oder Punkt an der Zeile verschwinden. | Ausgegraut, wenn der Bot keine ungelesenen Chats hat. Klappt es nicht bei allen, kommt die Meldung „Nicht alle Chats konnten als gelesen markiert werden. Versuch es erneut.“ (`home_bot_mark_all_read_failed`), und der Rest bleibt gezählt. |
| Routinen (`home_bot_menu_routines`) | Uhr | Öffnet die geplanten Aufgaben (Cron-Jobs) des Bots. | – |
| Link zum Profil (`home_bot_menu_profile`) | Personen-Symbol | Öffnet die Übersicht der Bot-Einstellungen. | – |
| Anheften / Lösen (`home_bot_menu_pin`, `home_bot_menu_unpin`) | Pinnadel | Heftet den Bot oben in der Liste an oder löst ihn wieder. | Gilt nur auf diesem Gerät. |
| Bot ausblenden / Bot einblenden (`home_bot_menu_hide`, `home_bot_menu_unhide`) | Durchgestrichenes Auge | Blendet den Bot aus der Liste aus oder wieder ein. | Gilt nur auf diesem Gerät. Ausgeblendete Bots holst du über das Augen-Symbol oben zurück. |

## Apps entdecken

Das Fenster „Apps entdecken“ (`HomeAppsSheet`, Datei `ui/home/HomeSheets.kt`) öffnest du über das
Raster-Symbol unten links auf der Startseite. Es enthält dieselben Ziele wie die Seitenleiste, dazu
„Einstellungen“ und „Profil-Einstellungen“. Als Erstes kommen in fester Reihenfolge
Posteingang, Modelle, Lokale Modelle, Provider und Einstellungen. Danach folgen die
übrigen Apps in der Reihenfolge der Seitenleiste.

| Menüpunkt | Wo/Icon | Was es tut | Voraussetzung/Hinweis |
| --- | --- | --- | --- |
| Apps im einfachen Modus bearbeiten (`home_apps_edit_simple`) | Stift links neben dem Titel | Öffnet Einstellungen → „Simple-Mode-Sichtbarkeit“, wo du festlegst, welche Apps der einfache Modus zeigt. | – |
| Alle Apps anzeigen (Advanced) / Weniger Apps anzeigen (Simple) (`home_apps_show_advanced`, `home_apps_show_simple`) | Auge rechts neben dem Titel. Durchgestrichen bedeutet, dass der einfache Modus an ist. | Schaltet den einfachen Modus dieses Fensters ein oder aus. Im einfachen Modus siehst du nur die ausgewählten Apps (ab Werk Einstellungen, Profil-Einstellungen und Kanban), sonst alle. | Ändert nur dieses Fenster, nicht die globale Ansicht. |
| App-Kacheln | Raster mit Symbol und Name | Ein Tipp schließt das Fenster und öffnet die App. Alle Apps sind unter [Alle Bildschirme der App](#alle-bildschirme-der-app) erklärt. | Bei aktiver Profilsperre erscheinen nur die erlaubten Ziele. |
| Profil-Einstellungen (`home_apps_profile_settings`) | Kachel mit Personen-Zahnrad, immer am Ende | Öffnet die Bot-Einstellungen des aktiven Profils, siehe [Bot-Einstellungen](#bot-einstellungen-profil-einstellungen). | Erscheint immer, auch im einfachen Modus. Fehlt nur bei aktiver Profilsperre. |
| Technik (`view_mode_technical_apps`) | Eingeklappte Zeile am Ende | Sammelt die technischen Apps: Konfiguration, Kopplung, Schlüssel, Kanäle, System, Logs, Lokale Modelle, Provider, Fähigkeiten, Webhooks, Analytics, Abrechnung und Verbindungen (`TECHNICAL_DESTINATIONS`). Ein Tipp klappt sie auf. | Nur, wenn das Auge alle Apps zeigt **und** die globale Ansicht „einfach“ ist. In der erweiterten Ansicht stehen diese Kacheln normal im Raster. |

## Seitenleiste

Die Seitenleiste (`NavigationDrawerBody` in `Navigation.kt`) gibt es als ausklappbares Menü auf
schmalen Displays und als feste Leiste auf breiten. Auf der Startseite ist das Wischen zum Öffnen
abgeschaltet. Die Sektionen stammen aus `DrawerSection` in `ScreenRegistry.kt`. In der Leiste stehen
die Überschriften in Großbuchstaben.

### Kopf der Seitenleiste

| Menüpunkt | Wo/Icon | Was es tut | Voraussetzung/Hinweis |
| --- | --- | --- | --- |
| Agentenname | Bild und Name oben | Ein Tipp öffnet „Agent wechseln“ (`agent_switcher_label`), eine Liste aller Profile zum Umschalten. Langes Drücken öffnet „Agentenname“ (`agent_name_title`), wo du einen Namen nur für dieses Gerät vergibst. | Mit Profilsperre kannst du nicht wechseln (kein Pfeil). Den Namen kannst du trotzdem ändern. |
| Verbindungspunkt | Farbiger Punkt rechts neben dem Namen | Grün: verbunden. Gelb: verbindet gerade. Rot: getrennt, kein Netz oder Anmeldung abgelaufen. | – |
| For Hermes Agent (`nav_drawer_subtitle`) | Untertitel | Reiner Text. | – |
| Start (`home_title`) | Haus-Symbol | Öffnet die Startseite. | Nur angemeldet. Fehlt bei aktiver Profilsperre. |

### Sektionen und Einträge

Ohne Profilsperre:

| Sektion | Einträge |
| --- | --- |
| Unterhalten (`nav_drawer_section_converse`) | Posteingang |
| Automatisieren (`nav_drawer_section_automate`) | Kanban |
| Server konfigurieren (`nav_drawer_section_configure`) | Fähigkeiten, Konfiguration, Modelle, Lokale Modelle, Kopplung, Schlüssel, Kanäle, Provider |
| Untersuchen (`nav_drawer_section_inspect`) | System, Logs, Abrechnung, Dateien, Erfolge |

Mit Profilsperre steht nur noch die Sektion **Unterhalten** da, mit Chat, Verlauf und Projekte
(`lockedDrawerSection`). Alle anderen Sektionen fallen weg, auch der Posteingang.

| Menüpunkt | Wo/Icon | Was es tut | Voraussetzung/Hinweis |
| --- | --- | --- | --- |
| Einstellungen (`screen_settings`) | Fußeintrag mit Zahnrad (`DrawerSettingsFooter.kt`) | Öffnet die [Einstellungen](#einstellungen). | Auch bei Profilsperre vorhanden. |
| Projekt unterstützen (`nav_drawer_support`) | Knopf mit Herz ganz unten | Öffnet die Projektseite im Browser. | Nur in Builds außerhalb von Google Play (`PLAY_DISTRIBUTION = false`). |

Einige Bildschirme haben keinen Eintrag in der Seitenleiste: Chat, Verlauf, Projekte, Profile,
Cron, der Cron-Posteingang, Webhooks, Speicher, Analytics, Verbindungen und Einstellungen. Du
erreichst sie über die Startseite, die Bot-Einstellungen oder andere Wege. Wo genau, steht in der
nächsten Tabelle.

## Alle Bildschirme der App

Hier stehen alle 26 Einträge aus `ScreenRegistry.ALL_SCREENS` in der Reihenfolge des Codes. Die
Spalte „Wo/Icon“ nennt die Sektion in der Seitenleiste oder den Weg dorthin. Mit **Technik** sind
Apps markiert, die in „Apps entdecken“ bei einfacher Ansicht eingeklappt sind.

| Menüpunkt | Wo/Icon | Was es tut | Voraussetzung/Hinweis |
| --- | --- | --- | --- |
| Chat (`screen_chat`, `ChatScreen`, `ui/chat/ChatScreen.kt`) | Sprechblase. Erreichbar über einen Bot auf der Startseite, „Neue Nachricht“ oder die Seitenleiste bei Profilsperre. | Die eigentliche Unterhaltung mit dem Bot: Nachrichten schreiben oder diktieren und Antworten lesen. Über „Chat verwalten“ (`chat_session_actions_open`) kannst du den Chat z. B. in ein Projekt verschieben. Auch einen Modellwechsel nur für diesen Chat (`chat_switch_model_title`) und das Zurückspulen der letzten Züge (`chat_undo_confirm_title`) bietet die App hier an. | In der einfachen Ansicht blendet der Chat Token-Statistik und Providernamen aus und klappt Werkzeugschritte zusammen (`ChatDetailPrefs.effective`). Mit Profilsperre funktionieren nur bestimmte Slash-Befehle, siehe [unten](#profilsperre-app-sperre-und-rechte). |
| Verlauf (`screen_history`, `HistoryScreen`, `ui/sessions/SessionsScreen.kt`) | Uhr mit Pfeil. Erreichbar über die Bot-Einstellungen → Chats → Verlauf, die Chat-Liste und App-Verknüpfungen; bei Profilsperre auch über die Seitenleiste. | Liste aller Sitzungen mit den Reitern „Unterhaltungen“, „Automatisierungen“ und „Archiviert“. Du kannst Sessions durchsuchen, „Nach Projekt gruppieren“ und „Ausgeblendete Sessions anzeigen“. Leere Sessions lassen sich gesammelt löschen, und „Alte Sessions bereinigen“ löscht Sessions ab einer bestimmten Zahl von Tagen, auf Wunsch auch archivierte. Ein Tipp öffnet die Sitzung. | Mehrfachlöschen und Bereinigen lassen sich nicht rückgängig machen. |
| Posteingang (`screen_inbox`, `InboxScreen`, `ui/inbox/InboxScreen.kt`) | Ablage-Symbol. Seitenleiste → Unterhalten, „Apps entdecken“ | Zwei Reiter. **Posteingang** sammelt Freigaben, Eingabeanfragen, erledigte Läufe und Cron-Zustellungen. Du kannst nach „Alle“, „Braucht Aktion“, „Cron“ und „Erledigt“ filtern, einzelne Einträge verwerfen und als gelesen oder ungelesen markieren. **Agenten** zeigt aktive Sitzungen und Hintergrundprozesse. | Zeigt einige Gateways die Prozessliste nicht an, erscheint ein Hinweis. Nicht bei Profilsperre. Ab Werk im einfachen Modus sichtbar. |
| Projekte (`screen_projects`, `ProjectsScreen`, `ui/projects/ProjectsScreen.kt`) | Arbeitsflächen-Symbol. Bot-Einstellungen → Projekte; bei Profilsperre auch die Seitenleiste | Gruppiert Chats nach Ordnern auf dem Gateway-Host. „Neues Projekt“ legt ein Projekt mit Name, Ordnerpfad, Beschreibung, Farbe und Freigabe für Agenten an. Pro Projekt kannst du Ordner hinzufügen, einen primären Ordner festlegen, Ordner entfernen, das Projekt archivieren, wiederherstellen oder löschen. Unter „Aus deinen Sitzungen“ schlägt die App Projekte vor. | Beim Löschen bleiben die Chats erhalten. Ohne Ordner kannst du im Projekt keine neuen Chats starten. |
| Profile (`screen_profiles`, `ProfilesScreen`, `ui/profiles/ProfilesScreen.kt`) | Personen-Symbol. Bot-Einstellungen → Profil | Zeigt das Serverprofil mit Modell, Provider, Skills und Pfad. Du kannst es aktivieren, das Modell festlegen und unter „Verhalten“ den [Charakter](#charakter-eines-bots) einrichten. Unter „Weitere Optionen“ findest du Umbenennen, Automatisch beschreiben, Beschreibung bearbeiten, Klonen, Einrichtungsbefehl, Ausblenden/Einblenden und Löschen. Dazu kommen „Agentenname auf diesem Gerät“ und „Auf dieses Profil sperren“ für die Profilsperre. | Keinen eigenen Eintrag in der Seitenleiste. Bei Profilsperre gesperrt. |
| Cron (`screen_cron`, `CronJobsScreen`, `ui/cron/CronJobsScreen.kt`) | Uhr. Bot-Einstellungen → Routinen, Kontextmenü → Routinen, Cron-Benachrichtigungen | Geplante Aufgaben des Bots. In den Bot-Einstellungen heißt die Seite „Routinen“. „Cron-Job hinzufügen“ legt einen Job an. Pro Job gibt es Bearbeiten, Ausführen, Pausieren/Fortsetzen, Stoppen und Löschen. Angezeigt wird der Status (Läuft, Geplant, Abgeschlossen, Fehler, Pausiert …), dazu der aktive Lauf und die Zustellung. | Bei Profilsperre gesperrt. |
| Posteingang aller Profile (`cron_inbox_title`, `InboxOverviewScreen`, `ui/inbox/InboxOverview.kt`) | Ablage-Symbol. Startseite ganz oben links | Listet alle Profile, auch ausgeblendete. Ein blauer Punkt markiert Profile mit ungelesenen Nachrichten. Ein Tipp macht das Profil aktiv und öffnet seine Nachrichten. | Nicht bei Profilsperre. |
| Posteingang eines Profils (`InboxMessagesScreen`, `CronInboxScreen`, `ui/inbox/InboxMessages.kt`) | Über „Posteingang aller Profile“ | Alle Nachrichten des Profils, neueste zuerst; wartende Freigaben und Rückfragen stehen oben. Ein Tipp öffnet die Nachricht und markiert sie als gelesen. Langes Drücken bietet „Als gelesen/ungelesen markieren“ und „Aus dem Posteingang löschen“. | Einen laufenden Eintrag kannst du erst löschen, wenn er fertig ist. Fehlt dem Gateway diese Funktion, erscheint „Dieses Gateway unterstützt den Posteingang nicht.“ |
| Webhooks (`screen_webhooks`, `WebhooksScreen`, `ui/webhooks/WebhooksScreen.kt`) | Webhook-Symbol. Bot-Einstellungen → Webhooks | Zeigt den globalen Webhook-Status mit der Empfänger-URL und die Abonnements. „Abonnement hinzufügen“ fragt Name, Beschreibung, Events, Zustellziel (z. B. log, telegram) und Secret ab; ein leeres Secret erzeugt die App selbst. Abonnements kannst du durchsuchen und löschen. | **Technik.** In den Bot-Einstellungen nur in der erweiterten Ansicht direkt sichtbar. |
| Kanban (`screen_kanban`, `KanbanScreen`, `ui/kanban/KanbanScreen.kt`) | Kanban-Symbol. Seitenleiste → Automatisieren, „Apps entdecken“ | Das Kanban-Board des Gateways mit Spalten und Aufgaben. Du kannst Aufgaben filtern und hinzufügen und Spalten auf- oder zuklappen. In der Mehrfachauswahl verschiebst, weist zu, archivierst oder löschst du mehrere Aufgaben auf einmal. Die Board-Optionen umfassen Neues Board, Aktive Worker, Board-Einstellungen, Archivieren, Export, Import und Orchestrierungseinstellungen. | Ab Werk im einfachen Modus sichtbar. Für Hinweise bei fertigen Aufgaben siehe [Benachrichtigungen](#benachrichtigungen). |
| Fähigkeiten (`screen_capabilities`, `CapabilitiesScreen`, `ui/capabilities/CapabilitiesScreen.kt`) | Puzzle-Symbol. Seitenleiste → Server konfigurieren | Reiter „Skills“, „Toolsets“, „Plugins“ und „Konnektoren“. Bei Skills schaltest du zwischen „Installiert“ und „Hub durchsuchen“ um und kannst Skills aus dem Hub aktualisieren. | **Technik.** |
| Konfiguration (`screen_config`, `ConfigScreen`, `ui/config/ConfigScreen.kt`) | Code-Symbol. Seitenleiste → Server konfigurieren | Bearbeitet die Hermes-Konfiguration des Gateways. Der Pfad wird angezeigt, du kannst Einstellungen suchen und einzelne Werte ändern, löschen oder auf den Standard zurücksetzen. Alternativ bearbeitest du alles als YAML („YAML speichern“). | **Technik.** Mit Profilsperre werden globale Konfigurationsänderungen abgelehnt. |
| Speicher (`screen_memory`, `MemoryScreen`, `ui/memory/MemoryScreen.kt`) | Gehirn-Symbol. Bot-Einstellungen → Speicher | Zeigt den integrierten Speicher (Größe von MEMORY.md und USER.md) und die Speicher-Provider. Unter „Selbstverbesserung & Lernaktivität“ stehen gelernte Skills, Erinnerungen und Fakten. „MEMORY.md zurücksetzen“, „USER.md zurücksetzen“ und „Alle zurücksetzen“ löschen diese Dateien. | Zurücksetzen lässt sich nicht rückgängig machen. Keinen Eintrag in der Seitenleiste. |
| Modelle (`screen_models`, `ModelScreen`, `ui/model/ModelScreen.kt`) | Kopf-Symbol. Seitenleiste → Server konfigurieren, „Apps entdecken“ | Legt das Hauptmodell, die Modelle für Hilfsaufgaben und Mixture of Agents fest; die Änderung „gilt für neue Sitzungen“. Du kannst Modelle suchen, anheften und „Nicht konfigurierte Provider anzeigen“. Mit „Alle auf Auto zurücksetzen“ gehen die Hilfsaufgaben zurück auf Auto. Bei einem teuren Modell fragt die App vorher nach. | Ab Werk im einfachen Modus sichtbar. |
| Lokale Modelle (`screen_local_models`, `LocalModelsScreen`, `ui/localmodels/LocalModelsScreen.kt`) | Chip-Symbol. Seitenleiste → Server konfigurieren | Zeigt die lokale Engine (llama.cpp) mit Status, Backend und Version, dazu die Hardware (GPU, VRAM, RAM), laufende Downloads, die GGUF-Modelle auf dem Host und die letzten Aufgaben. | **Technik.** Braucht ein Gateway mit der Schnittstelle für lokale Modelle, sonst erscheint „Lokale Modelle nicht verfügbar“. |
| Kopplung (`screen_pairing`, `PairingScreen`, `ui/pairing/PairingScreen.kt`) | Geräte-Symbol. Seitenleiste → Server konfigurieren | Hier landen Anfragen von Nutzern, die über einen Messaging-Kanal Zugriff wollen. Unter „Ausstehende Freigaben“ gibst du sie frei („Freigeben“) oder leerst die Liste („Alle löschen“). Unter „Freigegebene Nutzer“ kannst du den Zugriff widerrufen. | **Technik.** |
| Schlüssel (`screen_keys`, `KeysScreen`, `ui/keys/KeysScreen.kt`) | Schlüssel-Symbol. Seitenleiste → Server konfigurieren | Die Umgebungsschlüssel des Gateways, z. B. `OPENAI_API_KEY`. Du kannst sie suchen, hinzufügen, ihren Wert kopieren und sie löschen. Neben jedem Schlüssel steht „Konfiguriert“ oder „Nicht konfiguriert“. | **Technik.** Laut Löschdialog greifen Änderungen erst nach einem Neustart. |
| Kanäle (`screen_channels`, `ChannelsScreen`, `ui/channels/ChannelsScreen.kt`) | Funk-Symbol. Seitenleiste → Server konfigurieren | Messaging-Plattformen wie Telegram: Du kannst konfigurierte Kanäle durchsuchen, Plattformen aus „Verfügbare Plattformen“ installieren und Einstellungen speichern. Der Bereich „Admin“ zeigt, wohin die Zugangsdaten geschrieben werden. Nach Änderungen bietet die App „Jetzt neu starten“ für das Gateway an. | **Technik.** Läuft das Gateway nicht, zeigt die App den Startbefehl an. |
| Provider (`screen_providers`, `ProvidersScreen`, `ui/providers/ProvidersScreen.kt`) | Wolke. Seitenleiste → Server konfigurieren, „Apps entdecken“ | OAuth-Provider wie das Nous Portal. Hier verbindest und trennst du Konten, fügst weitere hinzu und entfernst sie. Je nach Provider läuft die Anmeldung im Browser, über einen Autorisierungscode oder über eine CLI auf dem Host. | **Technik.** |
| System (`screen_system`, `SystemScreen`, `ui/system/SystemScreen.kt`) | Server-Symbol. Seitenleiste → Untersuchen | Reiter „Übersicht“, „Logs“, „Schlüssel“ und „Konfiguration“. Die Übersicht zeigt Systemdiagnose, Gateway, Host, Software-Update und Gateway-Migration. Dazu kommen gepoolte Zugangsdaten (entfernen), Rollback-Checkpoints (bereinigen), Shell-Hooks und eine Backup-Wiederherstellung. | **Technik.** „Vollständiges Hermes-Backup wiederherstellen?“ überschreibt Konfiguration, Skills, Sessions und Daten. |
| Logs (`screen_logs`, `LogsScreen`, `ui/logs/LogsScreen.kt`) | Schriftrolle. Seitenleiste → Untersuchen | Zeigt die Log-Ausgabe von Hermes live. Du kannst nach Quelle (Agent, Fehler, Gateway) und Stufe (Debug, Info, Warnung, Fehler) filtern, nach Tools/CLI/Cron eingrenzen, durchsuchen, pausieren, fortsetzen und teilen. | **Technik.** |
| Analytics (`screen_analytics`, `AnalyticsScreen`, `ui/analytics/AnalyticsScreen.kt`) | Balkendiagramm. Bot-Einstellungen → Nutzung, App-Verknüpfung | Nutzungsstatistik mit den Reitern Übersicht, Modelle, Skills und Tools. Dazu gibt es eine Tagesaufschlüsselung und die Nutzung durch Hintergrundaufgaben wie Komprimierung oder Titel. | **Technik.** In den Bot-Einstellungen heißt der Eintrag „Nutzung“. |
| Abrechnung (`screen_billing`, `BillingScreen`, `ui/billing/BillingScreen.kt`) | Geldbörse. Seitenleiste → Untersuchen | Zeigt Nutzung, Tarif, verbleibende Credits und das Verlängerungsdatum. „Aufladen“ lädt Guthaben nach. | **Technik.** Nur in Builds außerhalb von Google Play. Braucht eine Anmeldung beim Nous Portal und ein Gateway mit dieser Funktion. |
| Dateien (`screen_files`, `FilesScreen`, `ui/files/FilesScreen.kt`) | Ordner. Seitenleiste → Untersuchen | Durchsucht die verwalteten Dateien auf dem Gateway. Du kannst nach oben wechseln, eine Datei hochladen, einen neuen Ordner anlegen und Einträge löschen. | Löschen lässt sich nicht rückgängig machen. |
| Erfolge (`screen_achievements`, `AchievementsScreen`, `ui/achievements/AchievementsScreen.kt`) | Pokal. Seitenleiste → Untersuchen; Einstellungen → App | Abzeichen und Meilensteine, gezählt als Freigeschaltet, Entdeckt, Geheim und Gesamt. Du kannst suchen und siehst die zuletzt freigeschalteten. Im Menü stehen „Alle Sitzungen neu scannen“ und „Alle Erfolgsdaten zurücksetzen“. | – |
| Verbindungen (`screen_connections`, `ConnectionsScreen`, `ui/settings/ConnectionsPage.kt`) | Server-Symbol. Knopf auf dem Verbindungsbildschirm vor der Anmeldung | Dieselbe Seite wie Einstellungen → [Verbindung](#verbindung), nur ohne Abmelden-Knopf: Serverprofile verwalten, Verbindung testen, SSH-Tunnel. | **Technik.** |
| Einstellungen (`screen_settings`, `SettingsScreen`, `ui/settings/SettingsScreen.kt`) | Zahnrad. Fußeintrag der Seitenleiste, „Apps entdecken“ | Die Einstellungen der App, siehe [Einstellungen](#einstellungen). | Auch bei Profilsperre erreichbar, aber eingeschränkt. |

### Gruppenchats

| Menüpunkt | Wo/Icon | Was es tut | Voraussetzung/Hinweis |
| --- | --- | --- | --- |
| Gruppenchats (`group_list_title`, `GroupListScreen`, `ui/bots/GroupListScreen.kt`) | Bot-Einstellungen → Chats | Liste der Gruppenchats, in denen mehrere Bots zusammenarbeiten. „Gruppenchat erstellen“ legt einen neuen an. Unter „Gehostete Räume“ stehen die Räume des Gateways. | Kein Eintrag aus `ALL_SCREENS`. Nicht bei Profilsperre. |

### Charakter eines Bots

Bot-Einstellungen → Profil zeigt zwei Gruppen (`ui/profiles/ProfileDetailGrouped.kt`), der Charakter
selbst liegt in `ui/profiles/character/`.

| Menüpunkt | Wo/Icon | Was es tut | Voraussetzung/Hinweis |
| --- | --- | --- | --- |
| Charakter (`character_title`, `CharacterFlow`) | Gruppe „Verhalten“ | Richtet in zwei Schritten ein, wie der Bot mit dir redet. Schritt 1: eine von sechs Vorlagen oder „Meinen Text behalten“. Schritt 2: Antwortlänge, Ton, Initiative, Widerspruch, Anrede und ein freier Zusatz. „Text bearbeiten“ zeigt den kompletten Text. Nach dem Speichern gibt es „Rückgängig“. | Gilt für neue Chats und für das offene Profil, auch wenn es nicht aktiv ist. Die App verwaltet nur ihren markierten Abschnitt in `SOUL.md`; der übrige Text bleibt unverändert. Bei Profilsperre gesperrt. |
| Was er über mich weiß (`profile_page_knows_me`) | Gruppe „Verhalten“ | Noch ohne Funktion („Kommt später“). | – |
| Wie er arbeitet (`profile_page_how_it_works`) | Gruppe „Verhalten“ | Noch ohne Funktion („Kommt später“). | – |
| Was er gelernt hat (`profile_page_learned`) | Gruppe „Verhalten“ | Führt zu Skills und Routinen des Bots. | Nur beim aktiven Profil. |
| Beschreibung bearbeiten, Automatisch beschreiben, Umbenennen, Agentenname auf diesem Gerät | Gruppe „Name & Beschreibung“ | Name und Beschreibung des Bots. Der Agentenname gilt nur auf diesem Gerät. | Das Standardprofil lässt sich nicht umbenennen. |

## Bot-Einstellungen (Profil-Einstellungen)

Die Bot-Einstellungen (`BotSettingsKey`, Dateien `ui/bots/BotSettingsScreen.kt` und
`ui/bots/BotProfileOverview.kt`) gehören immer zum aktiven Profil. Du öffnest sie über die Kachel
„Profil-Einstellungen“ in „Apps entdecken“, über „Link zum Profil“ im Kontextmenü eines Bots oder
über Einstellungen → Darstellung → Bot. Oben stehen Bild, Name und „Bearbeiten“ für Name, Bild und
Farbe. Wischst du das Bild nach links oder rechts, wechselst du auf derselben Seite zum nächsten Bot
(`ui/bots/BotProfileCarousel.kt`); er ist danach das aktive Profil. Ausgeblendete Bots fehlen dort.
Dieselbe Seite öffnet ein Tipp auf den Bot-Namen oben im Chat. Über das Menü oben rechts kannst du den Bot löschen („Bot löschen“).

| Menüpunkt | Wo/Icon | Was es tut | Voraussetzung/Hinweis |
| --- | --- | --- | --- |
| Chats (`bot_settings_chats`) | Gruppe „Chats“ | Die letzten Chats dieses Bots. Von dort geht es zum vollständigen Verlauf. | – |
| Gruppenchats (`group_list_title`) | Gruppe „Chats“ | Gruppenchats dieses Bots. | – |
| Profil (`bot_settings_profile`) | Gruppe „Bot konfigurieren“ | Öffnet den Bildschirm [Profile](#alle-bildschirme-der-app) für dieses Serverprofil. | In beiden Ansichten sichtbar. |
| Routinen (`bot_settings_routines`) | Gruppe „Bot konfigurieren“ | Öffnet die Cron-Jobs dieses Bots. | – |
| Speicher (`screen_memory`) | Gruppe „Bot konfigurieren“ | Öffnet den Speicher. | – |
| Projekte (`screen_projects`) | Gruppe „Bot konfigurieren“ | Öffnet die Projekte. | – |
| Skills (`screen_skills`) | Bot konfigurieren | Skills dieses Bots als eigene Seite (`BotSkillsPage`). | In beiden Ansichten sichtbar. |
| Nutzung (`bot_settings_usage`) | Bot konfigurieren | Öffnet Analytics. | In beiden Ansichten sichtbar. |
| Toolsets (`screen_toolsets`) | Erweiterte Bot-Einstellungen | Toolsets dieses Bots als eigene Seite (`BotToolsetsPage`). | In der einfachen Ansicht eingeklappt unter „Erweiterte Bot-Einstellungen“ (`view_mode_bot_advanced`). |
| Webhooks (`screen_webhooks`) | Erweiterte Bot-Einstellungen | Öffnet die Webhooks. | wie oben |
| Benachrichtigungen (`grouped_notifications`) | Schalter in den erweiterten Bot-Einstellungen | Gibt Bescheid, wenn eine Antwort fertig ist und die App im Hintergrund läuft. Das ist derselbe Wert wie „Benachrichtigen, wenn eine Sitzung endet“ in den App-Einstellungen. | wie oben |

## Einstellungen

Die Einstellungen (`SettingsScreen`, `ui/settings/SettingsScreen.kt`) sind in drei Gruppen
geordnet. In der einfachen Ansicht wandern die als technisch markierten Zeilen in eine eingeklappte
Gruppe **Weitere Einstellungen** (`view_mode_more_settings`, `SettingsViewModeFold.kt`). Bei aktiver
Profilsperre steht ganz oben die Karte der Profilsperre.

| Menüpunkt | Wo/Icon | Was es tut | Voraussetzung/Hinweis |
| --- | --- | --- | --- |
| Darstellung (`settings_sec_appearance`) | Gruppe „Darstellung & Bedienung“, Palette | Öffnet [Darstellung](#darstellung). Darunter stehen Design und Farbschema. | – |
| Chat (`settings_sec_chat`) | Gruppe „Darstellung & Bedienung“, Sprechblase | Öffnet [Chat](#chat). Darunter stehen Schriftgröße und Sendeverhalten. | – |
| Benachrichtigungen (`settings_sec_notifications`) | Gruppe „Darstellung & Bedienung“, Glocke | Öffnet [Benachrichtigungen](#benachrichtigungen). Darunter steht, wie viele Hinweise an sind. | – |
| Allgemein & Verhalten (`settings_sec_general`) | Gruppe „Darstellung & Bedienung“, Regler | Öffnet [Allgemein & Verhalten](#allgemein--verhalten). Darunter stehen die Sprache und die Zahl aktiver Optionen. | – |
| Simple-Mode-Sichtbarkeit (`settings_simple_mode_title`) | Gruppe „Darstellung & Bedienung“, Auge | Öffnet [Simple-Mode-Sichtbarkeit](#simple-mode-sichtbarkeit). Darunter steht z. B. „5 von 17 Apps sichtbar“ oder „Aus, alle Apps sichtbar“. | – |
| Verbindung (`settings_sec_connection`) | Gruppe „Arbeitsbereich & Sicherheit“, Server | Öffnet [Verbindung](#verbindung). Darunter stehen das aktive Serverprofil und die Zahl der Profile. | Technisch, fehlt bei Profilsperre. |
| Sicherheit & Datenschutz (`settings_sec_security`) | Gruppe „Arbeitsbereich & Sicherheit“, Schild | Öffnet [Sicherheit & Datenschutz](#sicherheit--datenschutz). Darunter steht der Stand von Profilsperre und App-Sperre. | – |
| Zugangsdaten-Tresor (`settings_sec_vault`) | Gruppe „Arbeitsbereich & Sicherheit“, Schloss | Öffnet [Zugangsdaten-Tresor](#zugangsdaten-tresor) („Passwortmanager & Zugangsdaten“). | Technisch, fehlt bei Profilsperre. |
| Erfolge (`screen_achievements`) | Gruppe „App“, Pokal | Öffnet [Erfolge](#alle-bildschirme-der-app) („Abzeichen und Meilensteine“). | Technisch. |
| Über (`settings_sec_about`) | Gruppe „App“, Info | Öffnet [Über](#über). Darunter steht die Versionsnummer. | – |
| Deine 2026-Zusammenfassung (`wrapped_2026_settings_title`) | Gruppe „App“, Kalender | Öffnet den Jahresrückblick: „Letzte 365 Tage mit Tokens, Serien und Share-Karte“ (`Wrapped2026Notice.openManually`). | Technisch. |
| Homie unterstützen (`settings_support_title`) | Gruppe „App“, Herz | Öffnet die Projektseite auf GitHub im Browser. | – |

## Einstellungen – Unterseiten

### Darstellung

`SettingsAppearancePage` in `ui/settings/SettingsSubPages.kt`, Bausteine in
`ui/settings/components/ViewModeSection.kt`, `AppearanceSection.kt` und `LauncherIconSection.kt`.

| Menüpunkt | Wo/Icon | Was es tut | Voraussetzung/Hinweis |
| --- | --- | --- | --- |
| Erweiterte Funktionen (`view_mode_advanced_title`) | Gruppe „Ansicht“, Schalter | Schaltet die ganze App zwischen einfacher und erweiterter Ansicht um. Laut App-Text zeigt die einfache Ansicht „nur Chatten mit deinen Bots und Darstellung“, die erweiterte zusätzlich Werkzeugschritte, Token-Statistik, Server, Schlüssel und Logs. | Gilt für alle Bildschirme. Deine Einstellungen bleiben dabei gespeichert. |
| Design (`settings_item_theme`) | Gruppe „Design“ | Wahl zwischen System, Hell und Dunkel. | – |
| Dynamische Farben (`settings_item_use_dynamic_colors`) | Gruppe „Design“, Schalter | Leitet das Farbschema aus dem Hintergrundbild ab. | Ab Android 12. |
| Design-Vorlage (`settings_item_theme_preset`) | Gruppe „Farbschema“ | Wahl zwischen Standard, Monochrom, Gruvbox, Catppuccin, AMOLED-Schwarz (nur Dunkel), Nord, Garnet und Benutzerdefiniert. | Sind dynamische Farben an, nutzt die App die Vorlage nur für Statusfarben. |
| Benutzerdefiniertes Theme (`settings_custom_theme_title`) | Gruppe „Personalisierung“ | Eigene Akzentfarbe (Vorlagen Violett, Blau, Petrol, Bernstein, Rosé oder ein Farbrad), Hintergrund und „Gesendete Nachrichtenblasen“ (Voll, Weich, Neutral). | Nur mit der Vorlage „Benutzerdefiniert“. |
| Schriftart (`settings_item_font_family`) | Gruppe „Schrift“ | Schrift der App: Monospace, Sans Serif, Manrope oder Nunito. | – |
| Gesendete Nachrichtenblasen (`settings_chat_bubble_style`) | Gruppe „Schrift“ | Stil der Blasen deiner eigenen Nachrichten. | – |
| Bubble-Chat (`homie_bot_bubble_chat`) | Gruppe „Schrift“, Schalter | „Antworten aller Agenten in einer eigenen Bubble anzeigen“. | Bei neuen Installationen an. |
| Tastatur nach dem Senden einklappen (`homie_collapse_keyboard_after_send`) | Gruppe „Schrift“, Schalter | Schließt die Tastatur nach dem Absenden, auch bei automatisch gesendeten Sprachaufnahmen. | – |
| Layout der Startseite (`homie_home_layout`) | Gruppe „Schrift“ | „Normal“ zeigt den Standard-Bot groß in der Mitte und die anderen Bots darunter. „Minimal“ zeigt alle Bots in einer Liste ohne großes Bild, der Standard-Bot steht oben. Die Gruppen stehen in beiden Fällen unter den Bots. | Standard ist „Normal“. Gilt nur für dieses Gerät. |
| Bot-Einstellungen (`bot_settings_title`) | Gruppe „Bot“ | Öffnet die [Bot-Einstellungen](#bot-einstellungen-profil-einstellungen) des aktiven Bots. | Nur mit aktivem Profil. |
| Pet (`settings_item_pet`) | Gruppe „Begleiter“ | Öffnet die Pet-Einstellungen, siehe nächste Tabelle. | – |
| App-Symbol (`settings_launcher_icon_title`) | Eigene Karte am Ende | Wahl des Symbols auf dem Startbildschirm des Handys mit Vorschau: „Bitcoin, grau“, „Bitcoin, hell“ (Standard) oder „Reißverschluss“; „Symbol übernehmen“ und „Standard wiederherstellen“. | Bis der Launcher das neue Symbol zeigt, kann es kurz dauern. |

#### Pet

`PetSettingsScreen` in `ui/pet/PetSettingsScreen.kt`.

| Menüpunkt | Wo/Icon | Was es tut | Voraussetzung/Hinweis |
| --- | --- | --- | --- |
| Pet aktivieren (`pet_settings_enable_title`) | Gruppe „Gateway“, Schalter | Schaltet den Begleiter für dieses Profil ein, abgeglichen mit Desktop und TUI. | Braucht eine Verbindung zum Gateway. Ohne Verbindung zeigt die App das gespeicherte Pet. |
| Größe (`pet_settings_scale_title`) | Gruppe „Gateway“, Regler | Größe des Pets von 0,1× bis 3,0×. | – |
| Auf diesem Gerät anzeigen (`pet_settings_show_device_title`) | Gruppe „Dieses Gerät“ | Blendet den Begleiter auf dem Handy aus, ohne ihn auf dem Desktop abzuschalten. | – |
| Pet-Statusblase anzeigen (`pet_settings_show_bubble_title`) | Gruppe „Dieses Gerät“ | Zeigt kurze Statuszeilen, während der Agent arbeitet. | – |
| Pet umherlaufen lassen (`pet_roam_toggle_title`) | Gruppe „Dieses Gerät“ | Das Pet läuft im Leerlauf an der unteren Kante des Chats entlang. | – |
| Pets durchsuchen (`pet_settings_browse_title`) | Gruppe „Sammlung“ | Öffnet die Galerie mit installierten Pets zum Suchen, Übernehmen und Verwalten. | – |
| Pet erstellen (`pet_settings_create_title`) | Gruppe „Sammlung“ | Ein eigenes Pet per Prompt oder Foto. | Kann als „Demnächst“ markiert sein (`pet_settings_coming_soon`). |

### Chat

`SettingsChatPage` mit `ChatSection` in `ui/settings/components/AppearanceSection.kt`.

| Menüpunkt | Wo/Icon | Was es tut | Voraussetzung/Hinweis |
| --- | --- | --- | --- |
| Während der Agent arbeitet (`chat_busy_mode_title`) | Gruppe „Eingabe & Streaming“ | Legt fest, was mit einer Nachricht passiert, die du schickst, während der Agent noch arbeitet. Laut Warntext gibt es Einreihen, Lenken und hartes Unterbrechen. | Hartes Unterbrechen kann Sub-Agents stoppen. |
| Spracheingabe (`settings_voice_input_title`) | Gruppe „Eingabe & Streaming“ | **Gateway**: Die Aufnahme wird über dein Gateway in Text umgewandelt. **Auf dem Gerät**: Die Spracherkennung des Handys wandelt um. **Sprachnachricht**: Die Aufnahme geht als Audio an den Agenten, ohne Text. | – |
| Sprachausgabe (`settings_tts_mode_title`) | Gruppe „Eingabe & Streaming“ | **Gateway**: Das Gateway liest vor. **Auf dem Gerät**: Die Sprachausgabe des Handys liest vor. | – |
| Antworten automatisch vorlesen (`settings_auto_speak_title`) | Schalter | Liest jede fertige Antwort automatisch vor. | – |
| Eingabevorschläge (`settings_item_prompt_suggestions`) | Schalter | Schlägt nach einer Antwort eine Folgenachricht über dem Eingabefeld vor. | – |
| Tippeffekt (`settings_item_typing_effect`) | Schalter | Zeigt neue Nachrichten Wort für Wort an. | – |
| Verzögerung (`settings_item_typing_delay`) | Regler von 10 bis 100 ms | Tempo des Tippeffekts. | Nur mit eingeschaltetem Tippeffekt. |
| Diktat automatisch senden (`settings_item_auto_send_dictation`) | Schalter | Schickt den fertigen Text vom Chat-Mikrofon ab, wenn das Nachrichtenfeld vorher leer war. | – |
| Chat-Schriftgröße (`settings_item_chat_font_size`) | Gruppe „Lesen & Typografie“, Regler mit Vorschau | Größe der Schrift in Chat-Nachrichten. | – |
| Zum Zoomen zusammenziehen (`settings_item_chat_pinch_zoom`) | Schalter | Mit zwei Fingern im Chat die Schriftgröße ändern. | – |
| Nachrichtenstatistik (`settings_item_message_stats`) | Gruppe „Nachrichtendetails & Tools“, Schalter | Zeigt Token-Zahlen und Tempo im Chat. Getrennt einstellbar sind „Tokens der Nutzernachricht“, „Tokens der Assistentennachricht“ und „Tokens pro Sekunde (TPS)“. | Die ganze Gruppe ist in der einfachen Ansicht eingeklappt („Nachrichtendetails & Werkzeuge“), und der Chat zeigt diese Werte dort nicht an. |
| Providernamen anzeigen (`settings_item_show_model_provider`) | Schalter | Zeigt im Eingabefeld den Provider vor dem Modellnamen. | Wirkt nur in der erweiterten Ansicht. |
| Kontextzeile anzeigen (`homie_context_row_visible`) | Schalter | Zeigt die Kontextzeile über dem Chat-Eingabefeld. | Bei neuen Installationen aus. |
| Aufeinanderfolgende Tool-Aufrufe gruppieren (`settings_item_group_consecutive_tools`) | Schalter | Fasst Tool-Aufrufe, die direkt nacheinander kommen, unter einer aufklappbaren Kopfzeile zusammen. | In der einfachen Ansicht immer an. |
| Kompakte Chat-Aktivität (`settings_item_compact_chat_activity`) | Schalter | Blendet Denk- und Werkzeugschritte aus. Solange der Agent arbeitet, zeigen drei Punkte seine Aktivität. | In der einfachen Ansicht immer an. |

### Benachrichtigungen

`SettingsNotificationsPage`, Bausteine `NotificationsSection` in `BehaviorSection.kt` und
`ConnectorPushSection.kt`.

| Menüpunkt | Wo/Icon | Was es tut | Voraussetzung/Hinweis |
| --- | --- | --- | --- |
| Benachrichtigen, wenn eine Sitzung endet (`settings_notify_session_completions_title`) | Gruppe „Hintergrund-Benachrichtigungen“, Schalter | Meldet sich, wenn eine Sitzung endet, während die App im Hintergrund ist. | Hält die App im Hintergrund verbunden. Das zeigt eine dauerhafte Benachrichtigung und kostet mehr Akku. |
| Bei Abschluss eines Cron-Jobs benachrichtigen (`settings_notify_cron_completions_title`) | Schalter | Meldet den zuletzt beobachteten Lauf jedes Jobs. | Läufe zwischen zwei Prüfungen können durchrutschen. Hält die Verbindung offen. |
| Andere Gateways einbeziehen (`settings_notify_cron_across_connections_title`) | Schalter | Prüft auch die Standard-Agenten auf anderen angemeldeten Gateways. | Nur zusammen mit den Cron-Hinweisen. |
| Kanban-Benachrichtigungen (`settings_notify_kanban_alerts_title`) | Schalter | Meldet sich, wenn Aufgaben auf aktiven Boards fertig werden oder Aufmerksamkeit brauchen. | Im Hintergrund nur mit „Im Hintergrund verbunden bleiben“ oder einem anderen Hinweis, der die Verbindung offen hält. |
| Android-Benachrichtigungseinstellungen öffnen (`settings_notification_open_android`) | Knopf | Öffnet die Systemeinstellungen für die Benachrichtigungen von Homie. | Erscheint, wenn Android Benachrichtigungen oder den Kanal blockiert. |
| Hermes Mobile Connector (`settings_connector_push_title`) | Eingeklappte Gruppe „Connector-Push“ bzw. „Push-Relay-Connector“ | Push über das Connector-Plugin des Gateways und UnifiedPush. Die App zeigt den Status (nicht installiert, verfügbar, gekoppelt) und den gefundenen UnifiedPush-Distributor. Unter „Push-Relay-URL“ trägst du die Relay-Adresse ein. Die Knöpfe heißen „Profil koppeln“ bzw. „Kopplung aktualisieren“, „Alle Agenten koppeln“, „Entkoppeln“ und „Aktualisieren“. | In der einfachen Ansicht eingeklappt. Braucht das Connector-Plugin auf dem Gateway und eine Distributor-App wie ntfy. Die Vorschauen sind Ende-zu-Ende verschlüsselt. |

### Allgemein & Verhalten

`SettingsBehaviorPage`, Bausteine `LanguageSection` und `BehaviorSection`.

| Menüpunkt | Wo/Icon | Was es tut | Voraussetzung/Hinweis |
| --- | --- | --- | --- |
| Sprache (`settings_item_language`) | Gruppe „Sprache“ | Sprache der App. | Die App startet die Ansicht dafür neu. |
| Bildschirm eingeschaltet lassen (`settings_keep_screen_awake_title`) | Gruppe „Sitzung & Konnektivität“, Schalter | Das Display geht nicht aus, solange der Chat zu sehen ist. | Kostet mehr Akku. |
| Automatisch neu verbinden (`settings_item_auto_reconnect`) | Schalter | Verbindet sich nach einem Abbruch selbst neu. | – |
| Im Hintergrund verbunden bleiben (`settings_keep_connected_in_background_title`) | Schalter | Bleibt mit Hermes verbunden, während du andere Apps nutzt. | Dauerhafte Benachrichtigung, mehr Akku. Nötig für Hinweise im Hintergrund. |
| Letzte Sitzung wiederherstellen (`settings_item_restore_session`) | Schalter | Öffnet beim Start den zuletzt benutzten Chat. | – |
| Haptisches Feedback (`settings_haptic_feedback_title`) | Schalter | Kurzes Vibrieren beim Tipp auf Zurück, auf das Chat-Menü oder auf einen Bot. | – |

### Simple-Mode-Sichtbarkeit

`SettingsSimpleModePage` in `ui/settings/SettingsSimpleModePage.kt`. Auch über den Stift in „Apps
entdecken“ erreichbar.

| Menüpunkt | Wo/Icon | Was es tut | Voraussetzung/Hinweis |
| --- | --- | --- | --- |
| Einfacher Modus (`settings_simple_mode_enabled`) | Schalter | Ist er an, zeigt „Apps entdecken“ nur die unten gewählten Apps. Das ist derselbe Wert wie das Auge im App-Fenster. | – |
| Sichtbare Apps (`settings_simple_mode_group_apps`) | Liste mit Häkchen | Wählt die Apps, die der einfache Modus zeigt. Ohne Profilsperre stehen 17 Apps zur Wahl (Posteingang, Gruppenchats, Modelle, Lokale Modelle, Provider, Einstellungen, Kanban, Fähigkeiten, Konfiguration, Kopplung, Schlüssel, Kanäle, System, Logs, Abrechnung, Dateien, Erfolge). Mit Profilsperre fallen die Gruppenchats weg, dafür kommen Chat, Verlauf und Projekte dazu. | Mindestens eine App bleibt sichtbar („Mindestens eine App bleibt sichtbar“). |
| Standard wiederherstellen (`settings_simple_mode_reset`) | Knopf | Setzt die Auswahl zurück auf Posteingang, Gruppenchats, Kanban, Einstellungen und Modelle. | – |

### Verbindung

`SettingsConnectionPage` in `ui/settings/SettingsSubPages.kt`, Bausteine `ConnectionSection.kt` und
`ui/common/SshTunnelButton.kt`.

| Menüpunkt | Wo/Icon | Was es tut | Voraussetzung/Hinweis |
| --- | --- | --- | --- |
| Gespeicherte Profile (`settings_saved_profiles`) | Gruppe „Serverprofile“ | Liste deiner gespeicherten Gateway-Verbindungen. Ein Tipp wählt eine aus. „Profil bearbeiten“ und „Profil löschen“ stehen pro Eintrag zur Verfügung. | Bei Profilsperre nicht erreichbar. |
| Gateway hinzufügen (`add_gateway_title`) | Gruppe „Serverprofile“ | Öffnet den Dialog für eine neue Gateway-Verbindung. | – |
| Verbindung testen (`settings_action_test_connection`) | Knopf | Prüft die gewählte Verbindung und zeigt das Ergebnis in einer Karte. | – |
| SSH-Tunnel (`ssh_tunnel_title`) | Gruppe „Transport“ | „Über SSH verbinden“: Die Verbindung zum Dashboard läuft über einen SSH-Server. Abgefragt werden SSH-Server, Port, Benutzername, Passwort oder privater Schlüssel samt Passphrase sowie Remote-Host und Remote-Port. Beim ersten Verbinden bestätigst du den Host-Schlüssel („Diesem Host-Schlüssel vertrauen“), später kannst du ihn mit „Gespeicherten Host-Schlüssel vergessen“ entfernen. | Die Zugangsdaten liegen verschlüsselt auf dem Gerät. Der Tunnel öffnet einen lokalen Port auf 127.0.0.1, den auch andere Apps erreichen können. |
| Provider-OAuth-Status (`provider_auth_title`) | Eigene Gruppe | Zeigt für jeden Provider „In Ordnung“, „Veraltet“ oder „Nicht angemeldet“. „Aktualisieren“ erneuert die Anmeldung. | Erscheint nur, wenn das Gateway diese Daten liefert. |
| Abmelden (`settings_logout`) | Roter Knopf unten | Meldet die App vom Gateway ab. | Fehlt, wenn du die Seite über „Verbindungen“ öffnest. |

### Sicherheit & Datenschutz

`SettingsSecurityPage`, Bausteine `ProfileLockCard` (`profilelock/ProfileLockUi.kt`),
`AppLockSettingsSection` (`applock/AppLockSettingsSection.kt`) und `ServerTrustSection`.

| Menüpunkt | Wo/Icon | Was es tut | Voraussetzung/Hinweis |
| --- | --- | --- | --- |
| Profilsperre (`profile_lock_title`) | Gruppe „Zugriffssperre“ | Zeigt, ob und auf welches Profil die App gesperrt ist. „Sperre aufheben“ fragt die PIN ab. Eingeschaltet wird die Sperre unter Profile → „Auf dieses Profil sperren“. | Siehe [Profilsperre](#profilsperre-app-sperre-und-rechte). |
| App-Sperre (`app_lock_title`) | Gruppe „Zugriffssperre“ | Verlangt beim Start und nach der Hintergrundwartezeit eine Entsperrung. „Sperren nach Hintergrundwechsel“ bietet Sofort, 30 Sekunden, 1 Minute und 5 Minuten. | Schaltet sich das Display aus, sperrt die App immer. Screenshots und die Vorschau in „Zuletzt verwendet“ sind ausgeblendet. Direktantworten aus Benachrichtigungen gehen nicht. |
| TLS- und mTLS-Konfiguration (`tls_mtls_title`) | Eingeklappte Gruppe „Netzwerk & Zertifikate“ → „Zertifikate & Vertrauen“ | Öffnet die Liste der Zertifikats-Konfigurationen (`ClientCertificatesPage.kt`). Pro Serveradresse und HTTPS-Port legst du entweder eine **TLS**-Einschränkung fest (welche CA den Server bestätigen darf) oder eine **mTLS**-Client-Identität (ein Clientzertifikat aus Android). Konfigurationen lassen sich hinzufügen, bearbeiten und löschen. | Beim Löschen bleibt das Zertifikat in Android erhalten. Fehlt bei Profilsperre. |
| Vom Nutzer installierten CAs vertrauen (`trust_user_cas_title`) | Gleiche Gruppe, Schalter | Vertraut auch den Zertifizierungsstellen, die du selbst in Android installiert hast. Zertifikats- und Hostnamenprüfung bleiben an. | Ab Werk aus. Wirkt erst nach einem Neustart der App. Fehlt bei Profilsperre. |

### Zugangsdaten-Tresor

`SettingsVaultPage`, Baustein `VaultSection.kt`.

| Menüpunkt | Wo/Icon | Was es tut | Voraussetzung/Hinweis |
| --- | --- | --- | --- |
| Passwortmanager (`vault_sources_title`) | Gruppe oben | Externe Passwortmanager, aus denen der Agent Zugangsdaten zum Ausfüllen bekommt. Angezeigt wird Entsperrt, Gesperrt oder Nicht installiert, mit den Knöpfen „Entsperren“ (Master-Passwort), „Sperren“ und „Alle Manager sperren“. | Fehlt bei Profilsperre. |
| Gespeicherte Einträge (`vault_items_title`) | Gruppe unten | Liste der gespeicherten Einträge. Lokale Einträge kannst du bearbeiten. | Einträge aus dem Passwortmanager sind schreibgeschützt. Ältere Hermes-Versionen erlauben kein Bearbeiten. |

### Über

`SettingsAboutPage`, Baustein `AboutSection.kt`.

| Menüpunkt | Wo/Icon | Was es tut | Voraussetzung/Hinweis |
| --- | --- | --- | --- |
| Version, Build, Commit | Infozeilen | Zeigen Versionsnummer, Build-Art (Debug oder Release) und Commit. | – |
| Datenschutzerklärung (`settings_privacy_policy`) | Link | Öffnet die Datenschutzerklärung. | – |
| Nach Updates suchen (`settings_about_update_check`) | Gruppe „Update“ | Sucht eine neuere Version. „Aktualisieren“ lädt sie herunter und installiert sie. Fehlt die Erlaubnis, führt „Einstellungen öffnen“ zu „Installationen aus dieser Quelle erlauben“. | Nur in Builds, die sich selbst aktualisieren (`UpdatableAboutSection`). |
| Nach Release-Candidate-Updates suchen (`settings_about_rc_updates_title`) | Schalter | Bietet auch Vorabversionen (RC-Builds) an. | Diese können weniger stabil sein. |

## Profilsperre, App-Sperre und Rechte

**Profilsperre** (`profilelock/ProfileLock.kt`). Du schaltest sie unter Profile → „Auf dieses Profil
sperren“ mit einer PIN aus 4–8 Ziffern ein. Danach gilt:

- Erreichbar bleiben nur der Chat, der Verlauf und die Projekte, die Einstellungen mit den Seiten
  Darstellung, Pet, Sprache, Chat, Allgemein & Verhalten, Simple-Mode-Sichtbarkeit,
  Benachrichtigungen, Sicherheit & Datenschutz und Über sowie der Verbindungsbildschirm
  (`allowedWhileLocked`).
- Es **fehlen**: die Startseite und damit „Profil wählen“, „Bot erstellen“ und das Kontextmenü.
  Ebenso der Posteingang, Kanban, die ganze Sektion „Server konfigurieren“ (Fähigkeiten,
  Konfiguration, Modelle, Lokale Modelle, Kopplung, Schlüssel, Kanäle, Provider), die Sektion
  „Untersuchen“ (System, Logs, Abrechnung, Dateien, Erfolge), Profile, Cron, Webhooks, Speicher,
  Analytics, Verbindungen, Gruppenchats und die Profil-Einstellungen. In den Einstellungen fallen
  Verbindung, Zugangsdaten-Tresor sowie Netzwerk & Zertifikate weg.
- Das Profil und die Gateway-Verbindung lassen sich nicht wechseln, auch nicht über die
  Seitenleiste.
- Abgelehnt werden das Ändern von Profilen und Profilbildern und globale Konfigurationsänderungen.
  Änderungen nur für die laufende Sitzung bleiben erlaubt (`allowsRpc`).
- Im Chat funktionieren nur noch harmlose Slash-Befehle wie `/help`, `/status`, `/new`, `/resume`,
  `/retry`, `/undo`, `/stop` und `/model` ohne `--global`. Befehle wie `/config`, `/tools`,
  `/skills`, `/cron` oder `/profile` sind gesperrt (`allowsSlashCommand`).
- Nach 5 falschen PINs musst du 30 Sekunden warten. Hast du die PIN vergessen, hilft nur das Löschen
  der App-Daten. Die Sperre gilt nur in dieser App und begrenzt nicht, was die Werkzeuge des
  Agenten auf dem Server dürfen.

**App-Sperre** (`applock/`). Sie schützt die App als Ganzes vor fremden Blicken: Beim Kaltstart,
nach der eingestellten Hintergrundzeit und immer beim Ausschalten des Displays musst du entsperren.
Screenshots und die Vorschau in der Liste zuletzt verwendeter Apps sind ausgeblendet. Dialoge und
Fenster der App laufen über eigene Hüllen (`applock.AlertDialog`, `Dialog`, `Popup`,
`ModalBottomSheet`), damit dieser Schutz auch dort greift. Direktantworten aus Benachrichtigungen
sind abgeschaltet, solange die App-Sperre aktiv ist.

**Admin-Token.** Ein eigenes Admin-Token oder eine Rollenprüfung gibt es in der App nicht. Die
einzige Voraussetzung im Code ist das Anmelde-Token des Gateways (`AuthManager.tokenFlow`). Was ein
Bildschirm dann darf, entscheidet das Gateway. Fehlt dort eine Funktion, zeigt der Bildschirm einen
Hinweis, z. B. „Abrechnung ist auf diesem Server nicht verfügbar“ oder „Lokale Modelle nicht
verfügbar“. Der Bereich „Admin“ unter Kanäle ist nur ein Infokasten mit dem Ablageort der
Zugangsdaten, keine Rechtestufe.

## Vollständigkeitsliste

**`ScreenRegistry.ALL_SCREENS` (26 Einträge, alle beschrieben):** Chat, Verlauf, Posteingang,
Projekte, Profile, Cron, Posteingang (Cron), Webhooks, Kanban, Fähigkeiten, Konfiguration, Speicher,
Modelle, Lokale Modelle, Kopplung, Schlüssel, Kanäle, Provider, System, Logs, Analytics, Abrechnung,
Dateien, Erfolge, Verbindungen, Einstellungen.

**Einstellungen (12 Zeilen der Übersicht, alle beschrieben):** Darstellung, Chat,
Benachrichtigungen, Allgemein & Verhalten, Simple-Mode-Sichtbarkeit, Verbindung, Sicherheit &
Datenschutz, Zugangsdaten-Tresor, Erfolge, Über, Deine 2026-Zusammenfassung, Homie unterstützen.

**Unterseiten:** Darstellung (mit Pet), Chat, Benachrichtigungen, Allgemein & Verhalten,
Simple-Mode-Sichtbarkeit, Verbindung, Sicherheit & Datenschutz (mit TLS/mTLS), Zugangsdaten-Tresor
und Über. Die Seite „Sprache“ (`SettingsLanguage`) ist registriert, aber kein Menüpunkt öffnet sie;
die Sprache stellst du unter „Allgemein & Verhalten“ ein.
