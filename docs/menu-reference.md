# Homie – Menüreferenz

Diese Seite erklärt jeden Menüpunkt der Homie-App: wo du ihn findest, was er tut und was dafür
nötig ist. Grundlage ist der Code auf `feat/slim-07-pages`. Die Bezeichnungen
stammen aus den deutschen Texten der App (`app/src/main/res/values-de/`). In Klammern stehen die
internen Namen (Bildschirm-Schlüssel, Text-ID, Datei), damit du Stellen im Code wiederfindest.

Es gibt nur eine Ansicht. Technische Server-Einstellungen stehen in den Einstellungen in der Gruppe
**Erweitert**. Allein das Fenster „Apps entdecken“ kannst du mit dem Stift auf eine Auswahl
beschränken.

Für fast alles brauchst du eine angemeldete Verbindung zu einem Hermes-Gateway. Ohne Anmeldung
zeigt die App nur den Startbildschirm zum Verbinden.

## Inhalt

- [Grundbegriffe und Voraussetzungen](#grundbegriffe-und-voraussetzungen)
- [Startseite](#startseite)
- [Apps entdecken](#apps-entdecken)
- [Alle Bildschirme der App](#alle-bildschirme-der-app)
- [Bot-Einstellungen (Profil-Einstellungen)](#bot-einstellungen-profil-einstellungen)
- [Einstellungen](#einstellungen)
- [Einstellungen – Unterseiten](#einstellungen--unterseiten)
- [App-Sperre und Rechte](#app-sperre-und-rechte)
- [Vollständigkeitsliste](#vollständigkeitsliste)

## Grundbegriffe und Voraussetzungen

| Begriff | Bedeutung |
| --- | --- |
| Gateway | Der Hermes-Server, mit dem sich die App verbindet. Fast alle Bildschirme zeigen Daten von dort. |
| Angemeldet | Die App hat ein gültiges Token für das Gateway (`hasToken` in `Navigation.kt`). Ohne Token startet die App auf dem Verbindungsbildschirm (`LandingScreen`). |
| Profil / Bot | Ein Agentenprofil auf dem Gateway. Auf der Startseite erscheint jedes Profil als Bot. |
| Aktives Profil | Das Profil, auf das sich Chat, Verlauf, Routinen usw. gerade beziehen. |

## Startseite

Die Startseite ist der normale Einstieg nach der Anmeldung (`BotHomeScreen`, Datei `ui/home/BotHome.kt`).

| Menüpunkt | Wo/Icon | Was es tut | Voraussetzung/Hinweis |
| --- | --- | --- | --- |
| Posteingang (`cron_inbox_title`) | Rundes Ablage-Symbol ganz oben links (`HomeInboxButton`) | Öffnet den Posteingang aller Profile. Ein blauer Punkt erscheint, sobald ein Profil ungelesene Nachrichten oder offene Anfragen hat. Langes Drücken öffnet „Alle als gelesen markieren“ und markiert alle ungelesenen Nachrichten aller Profile als gelesen. (`HomeInboxMenu`) | – |
| Ausgeblendete Bots anzeigen / verbergen (`bots_show_hidden`, `bots_hide_hidden`) | Augen-Symbol oben rechts | Zeigt Bots, die du ausgeblendet hast, wieder in der Liste an oder blendet sie erneut aus. | Erscheint nur, wenn es ausgeblendete Bots gibt. |
| Bot erstellen (`bots_action_create`) | Plus-Symbol oben rechts | Öffnet den Dialog zum Anlegen eines neuen Bots mit Name, Titel, Beschreibung, Farbe, Bild oder Icon. (`CreateBotDialog`) | Legt ein neues Profil auf dem Gateway an. |
| Haupt-Bot | Großes rundes Bild in der Mitte mit dem Namen darunter | Öffnet den Chat des Standardprofils (des Profils mit `is_default`, sonst „default“, sonst des ersten). | Arbeitet der Bot gerade, pulsiert der Name in der Hinweisfarbe. |
| Bot-Liste | Zeilen unter dem Haupt-Bot | Ein Tipp öffnet den Chat dieses Bots und macht ihn zum aktiven Profil. | Ist die Liste leer, steht dort „Keine Bots gefunden“ (`bots_empty_title`). |
| Arbeitsanzeige „Arbeitet“ (`bots_status_working`) | Punkte bzw. Ring um das Bot-Bild | Zeigt, dass in diesem Bot gerade eine Sitzung läuft. Die App fragt den Status regelmäßig beim Gateway ab (`ui/home/HomeBotWorkStatus.kt`). | Hat Vorrang vor dem Ungelesen-Punkt. |
| Ungelesen-Punkt „Ungelesen“ (`bots_status_unread`) | Kleiner Punkt am Bot | Der Bot hat eine fertige Antwort, die du noch nicht gelesen hast. | Verschwindet, sobald du den Chat öffnest. |
| Verbindungshinweis (`HomeConnectionNotice.kt`) | Graue Zeile über der Bot-Liste | Zeigt den Verbindungsstand, wenn die Verbindung zum Gateway länger als zehn Sekunden fehlt. „Neu verbinden“ startet einen neuen Versuch. | Beim Start und beim Zurückholen der App bleibt die Startseite in dieser Zeit ohne Meldung. |
| Bot-Optionen (`home_bot_menu_open`) | Langes Drücken auf eine Zeile der Bot-Liste (`HomeBotContextMenu.kt`) | Öffnet das Kontextmenü dieses Bots, siehe nächste Tabelle. | Nur für die Zeilen der Liste, nicht für den Haupt-Bot in der Mitte. |
| Apps entdecken (`home_apps_title`) | Rundes Raster-Symbol unten links, links neben der Lupe | Öffnet das Fenster mit allen Apps der App, siehe [Apps entdecken](#apps-entdecken). | – |
| Suchen (`home_search`) | Lupen-Symbol unten links, direkt rechts neben „Apps entdecken“ (gleiche Größe und Farben) | Öffnet die Suche: Unten erscheint das Suchfeld (`home_chat_search`, Tastatur offen), der Rest der Leiste weicht. Durchsucht die Chats aller sichtbaren Bots. Ein Treffer öffnet den Chat im passenden Bot. Das Kreuz im Feld leert die Suche, das Schließen-Symbol rechts daneben schließt die Suche wieder. | Mindestens zwei Zeichen („Gib mindestens zwei Zeichen ein“, `home_search_minimum`). Können einzelne Bots nicht durchsucht werden, erscheint ein Hinweis mit „Erneut versuchen“. |
| Neue Nachricht (`home_new_message`) | Stift-Symbol unten rechts (`HomeNewMessage.kt`) | Öffnet eine Bot-Auswahl. Nach dem Tipp auf einen Bot öffnet sich ein neuer Chat mit diesem Bot, und das Eingabefeld ist schon aktiv. | Nur sichtbar, wenn mindestens ein Bot da ist und du gerade nicht für eine Freigabe einen Bot auswählst. Im klassischen Design gibt es keinen Stift unten rechts; Neue Chats und Gruppen startest du dort über das Langdruckmenü eines Bots. |
| Aktivitäten (`home_activity_button`) | Rundes Ereignislisten-Symbol unten rechts — drei Punkte mit Balken, der dritte Balken kürzer (`HomeActivityFeedIcon` in `ui/home/HomeActivityFeedIcon.kt`, klassisches Design) | Öffnet die Aktivitätenanzeige (`ActivityScreen`). Zurück führt auf die Startseite. | Ein Punkt erscheint, wenn offene Anfragen oder ungelesene Hinweise auf dich warten. |
| Neue Gruppe (`home_new_group`) | Runder Gruppen-Knopf oben rechts im Fenster „Neue Nachricht“, rot solange er an ist | Schaltet dasselbe Fenster auf „Neue Gruppe“ um: Bots antippen, Namen eingeben, „Gruppe erstellen“. Ohne Namen heißt die Gruppe wie ihre Mitglieder. | Braucht mindestens zwei Bots und einen noch nicht vergebenen Namen. |
| Gruppenchats (`group_list_title`) | Abschnitt unter der Bot-Liste mit dünner Linie und Pfeil (`HomeGroups.kt`) | Zeigt Gruppenchats und gehostete Räume. Der Pfeil klappt sie ein oder aus, ein Tipp öffnet den Chat. Langes Drücken bietet „Chat öffnen“ und „Löschen“. | Erscheint nur, wenn es Gruppen gibt oder das Laden fehlschlug. Nicht beim Teilen. „Löschen“ fehlt bei Räumen, deren Gateway das nicht kann. |
| Bot auswählen (`share_choose_bot`) | Leiste oben, wenn du aus einer anderen App etwas an Homie teilst | Hinweis, dass du einen Bot wählen sollst, der das Geteilte als Entwurf bekommt. „Abbrechen“ verwirft das Geteilte. | Nur beim Teilen. |

### Kontextmenü eines Bots (langes Drücken)

| Menüpunkt | Wo/Icon | Was es tut | Voraussetzung/Hinweis |
| --- | --- | --- | --- |
| Chat (`home_bot_menu_new_session`) | Sprechblase mit Plus | Macht den Bot aktiv und öffnet einen neuen, leeren Chat. | – |
| Anruf (`home_bot_menu_call`) | Telefonhörer | Macht den Bot aktiv, öffnet einen neuen Chat und startet darin den Live-Anruf. | – |
| Neuer Gruppenchat (`home_bot_menu_new_group`) | Gruppe mit Plus | Öffnet die Bot-Auswahl im Gruppenmodus; der gedrückte Bot ist schon ausgewählt. Danach weitere Bots tippen, Raumnamen eingeben und den Raum erstellen. | Erscheint nur, wenn das Gateway gehostete Räume anlegen kann (`canCreateHostedRooms`). |
| Verlauf (`screen_history`) | Uhr mit Pfeil | Öffnet den Verlauf des Bots (Bot-Einstellungen → Verlauf). | – |
| Alle als gelesen markieren (`home_bot_menu_mark_all_read`) | Sprechblase mit Haken | Markiert alle ungelesenen Chats dieses Bots als gelesen (`HomeMarkAllRead.kt`). Zahl oder Punkt an der Zeile verschwinden. | Ausgegraut, wenn der Bot keine ungelesenen Chats hat. Klappt es nicht bei allen, kommt die Meldung „Nicht alle Chats konnten als gelesen markiert werden. Versuch es erneut.“ (`home_bot_mark_all_read_failed`), und der Rest bleibt gezählt. |
| Profil (`home_bot_menu_profile`) | Personen-Symbol | Öffnet die Übersicht der Bot-Einstellungen. | – |
| Anheften / Lösen (`home_bot_menu_pin`, `home_bot_menu_unpin`) | Pinnadel | Heftet den Bot oben in der Liste an oder löst ihn wieder. | Gilt nur auf diesem Gerät. |
| Bot ausblenden / Bot einblenden (`home_bot_menu_hide`, `home_bot_menu_unhide`) | Durchgestrichenes Auge | Blendet den Bot aus der Liste aus oder wieder ein. | Gilt nur auf diesem Gerät. Ausgeblendete Bots holst du über das Augen-Symbol oben zurück. |

## Apps entdecken

Das Fenster „Apps entdecken“ (`HomeAppsSheet`, `ui/home/HomeSheets.kt`) öffnest du über das
Raster-Symbol unten links auf der Startseite. Es enthält Einstellungen, Profil-Einstellungen,
Aktivität und Kanban.

| Menüpunkt | Wo/Icon | Was es tut | Voraussetzung/Hinweis |
| --- | --- | --- | --- |
| App-Kacheln | Raster mit Symbol und Name | Ein Tipp schließt das Fenster und öffnet die App. | – |
| Apps bearbeiten | Stift unter den Kacheln | Wählt, welche Kacheln oben stehen. | – |
| Weitere Apps (`home_apps_more`) | Eingeklappte Zeile am Ende | Die nicht gewählten Apps. Ein Tipp klappt sie auf. | Nur wenn es nicht gewählte Apps gibt. |

## Alle Bildschirme der App

Hier stehen alle Einträge aus `ScreenRegistry.ALL_SCREENS` in der Reihenfolge des Codes. Die
Spalte „Wo/Icon“ nennt das Symbol und den Weg dorthin.

| Menüpunkt | Wo/Icon | Was es tut | Voraussetzung/Hinweis |
| --- | --- | --- | --- |
| Chat (`screen_chat`, `ChatScreen`, `ui/chat/ChatScreen.kt`) | Sprechblase. Erreichbar über einen Bot auf der Startseite oder „Neue Nachricht“. | Die eigentliche Unterhaltung mit dem Bot: Nachrichten schreiben oder diktieren und Antworten lesen. Über „Chat verwalten“ (`chat_session_actions_open`) kannst du den Chat z. B. in ein Projekt verschieben. Auch einen Modellwechsel nur für diesen Chat (`chat_switch_model_title`) und das Zurückspulen der letzten Züge (`chat_undo_confirm_title`) bietet die App hier an. | Was der Chat an Details zeigt, legst du unter Einstellungen → Chat fest. |
| Verlauf (`screen_history`, `HistoryScreen`, `ui/sessions/SessionsScreen.kt`) | Uhr mit Pfeil. Erreichbar über das Bot-Kontextmenü, die Bot-Einstellungen, das Chat-Menü und die App-Verknüpfung. | Zeigt die Sitzungen des Bots in „Unterhaltungen“, „Automatisierungen“ und „Archiviert“. Du kannst Sessions durchsuchen, „Nach Projekt gruppieren“ und „Ausgeblendete Sessions anzeigen“. Leere Sessions lassen sich gesammelt löschen, und „Alte Sessions bereinigen“ löscht Sessions ab einer bestimmten Zahl von Tagen, auf Wunsch auch archivierte. Ein Tipp öffnet die Sitzung. | Mehrfachlöschen und Bereinigen lassen sich nicht rückgängig machen. |
| Aktivität (`screen_activity`, `ActivityScreen`, `ui/activity/ActivityScreen.kt`) | Kreispfeile. „Apps entdecken“ | Ein Ort für alle Bots: „Wartet auf dich“ mit Freigabe-Karte (Erlauben, Ablehnen, Details), „Läuft“ mit laufender Zeit und „Heute erledigt“. Filterchips Alle, Läuft, Wartet und Fertig. Ein Tipp auf eine Zeile öffnet den Chat. | Läuft- und Wartet-Zustand kommen vom Gateway (`session.active_list`, `approval.pending`); ist es nicht erreichbar, erscheint ein Fehlerzustand mit Wiederholen. |
| Projekte (`screen_projects`, `ui/projects/ProjectsScreen.kt`) | Bot-Einstellungen → Projekte | Zeigt die Projekte des Bots. Ein Tipp wählt das aktive Projekt (Häkchen), ein zweiter Tipp hebt die Wahl auf. | Anlegen und Verwalten: Desktop- oder Web-App. |
| Profil (`bot_settings_profile`, `ui/profiles/ProfilesScreen.kt`) | Bot-Einstellungen → Profil | Das Profil dieses Bots: Pfad, [Charakter](#charakter-eines-bots), Beschreibung, Agentenname, Einrichtungsbefehl, Klonen, Aktivieren, Ausblenden und Löschen. | Neue Bots legst du auf der Startseite an. Beim Umbenennen bleibt das Profil geöffnet. Beim Löschen kehrst du zu den Einstellungen des Standardbots zurück. Das Standardprofil selbst lässt sich nicht umbenennen oder löschen. |
| Cron (`screen_cron`, `CronJobsScreen`, `ui/cron/CronJobsScreen.kt`) | Uhr. Bot-Einstellungen → Routinen, Cron-Benachrichtigungen | Geplante Aufgaben des Bots. Die Liste zeigt nächsten und letzten Lauf, einen Schalter sowie Aktionen zum Ausführen, Bearbeiten und Löschen. Der Editor fragt „Was? Wann? Wohin?“; nicht darstellbare Zeitpläne und nicht sichtbare Desktop-Felder bleiben beim Bearbeiten erhalten. | |
| Posteingang aller Profile (`cron_inbox_title`, `InboxOverviewScreen`, `ui/inbox/InboxOverview.kt`) | Ablage-Symbol. Startseite ganz oben links | Listet alle Profile, auch ausgeblendete. Eine Zahl zeigt offene Anfragen („Wartet auf dich“), sonst markiert ein blauer Punkt ungelesene Nachrichten. Ein Tipp macht das Profil aktiv und öffnet seine Nachrichten. Langes Drücken auf das Symbol auf der Startseite bietet „Alle als gelesen markieren“ (ausgegraut ohne ungelesene Nachrichten). | – |
| Posteingang eines Profils (`InboxMessagesScreen`, `ui/inbox/InboxMessages.kt`) | Über „Posteingang aller Profile“ | Wartende Freigaben und Rückfragen stehen oben unter „Braucht deine Antwort“. Antippen öffnet den Chat zum Antworten. Darunter stehen die übrigen Nachrichten, neueste zuerst. Antippen öffnet eine Nachricht und markiert sie als gelesen; langes Drücken bietet Optionen zum Gelesen-Status und Löschen. | Einen laufenden Eintrag kannst du erst löschen, wenn er fertig ist. Fehlt dem Gateway diese Funktion, erscheint „Dieses Gateway unterstützt den Posteingang nicht.“ |
| Kanban (`screen_kanban`, `KanbanScreen`, `ui/kanban/KanbanScreen.kt`) | Kanban-Symbol. „Apps entdecken“ | Das Kanban-Board des Gateways mit Spalten und Aufgaben. Du kannst Aufgaben filtern und hinzufügen und Spalten auf- oder zuklappen. In der Mehrfachauswahl verschiebst, weist zu, archivierst oder löschst du mehrere Aufgaben auf einmal. Die Board-Optionen umfassen Neues Board, Aktive Worker, Board-Einstellungen, Archivieren, Export, Import und Orchestrierungseinstellungen. | Für Hinweise bei fertigen Aufgaben siehe [Benachrichtigungen](#benachrichtigungen). |
| Speicher (`screen_memory`, `ui/memory/MemoryScreen.kt`) | Bot-Einstellungen → Speicher | Zeigt die gespeicherten Einträge, getrennt nach „Notizen“ und „Über dich“. Das Papierkorb-Symbol löscht einen Eintrag nach Rückfrage. Oben stehen „Ausstehende Änderungen“, wenn der Gateway Schreibvorgänge zur Prüfung zurückhält: „Freigeben“ oder „Verwerfen“ je Eintrag, „Alle …“ nur für die angezeigten. | Löschen und Verwerfen lassen sich nicht rückgängig machen. |
| Modell (`profile_page_model`, `ui/model/ModelScreen.kt`) | Bot-Einstellungen → Modell | Zeigt das Modell des Bots. Ein Tipp öffnet die Auswahl; die Änderung gilt für neue Sitzungen. | Bei einem teuren Modell fragt die App vorher nach. |
| Nutzung (`bot_settings_usage`, `ui/analytics/AnalyticsScreen.kt`) | Bot-Einstellungen → Nutzung | Eine Seite je Bot: Tokens, Sitzungen, API-Aufrufe, geschätzte Kosten und die fünf meistgenutzten Modelle, wahlweise für 7, 30 oder 90 Tage. | – |
| Verbindungen (`screen_connections`, `ui/settings/ConnectionsPage.kt`) | Knopf auf dem Verbindungsbildschirm vor der Anmeldung | Serverprofile verwalten und Verbindung testen. | Nach der Anmeldung: Einstellungen → Erweitert → Verbindung. |
| Einstellungen (`screen_settings`, `SettingsScreen`, `ui/settings/SettingsScreen.kt`) | Zahnrad. „Apps entdecken“ | Die Einstellungen der App, siehe [Einstellungen](#einstellungen). | – |

### Gruppenchats

| Menüpunkt | Wo/Icon | Was es tut | Voraussetzung/Hinweis |
| --- | --- | --- | --- |
| Gruppenchats (`group_list_title`, `GroupListScreen`, `ui/bots/GroupListScreen.kt`) | Bot-Einstellungen → Gruppenchats | Liste der Gruppenchats, in denen mehrere Bots zusammenarbeiten. „Gruppenchat erstellen“ legt einen neuen an. Unter „Gehostete Räume“ stehen die Räume des Gateways. | Kein Eintrag aus `ALL_SCREENS`. |

### Charakter eines Bots

Bot-Einstellungen → Profil zeigt den Charakter (`ui/profiles/ProfileDetailGrouped.kt`), der Charakter
selbst liegt in `ui/profiles/character/`.

| Menüpunkt | Wo/Icon | Was es tut | Voraussetzung/Hinweis |
| --- | --- | --- | --- |
| Charakter (`character_title`, `CharacterFlow`) | Gruppe „Verhalten“ | Richtet in zwei Schritten ein, wie der Bot mit dir redet. Schritt 1: eine von sechs Vorlagen oder „Meinen Text behalten“. Schritt 2: Antwortlänge, Ton, Initiative, Widerspruch, Anrede und ein freier Zusatz. „Text bearbeiten“ zeigt den kompletten Text. Nach dem Speichern gibt es „Rückgängig“. | Gilt für neue Chats und für das offene Profil, auch wenn es nicht aktiv ist. Die App verwaltet nur ihren markierten Abschnitt in `SOUL.md`; der übrige Text bleibt unverändert. |
| Beschreibung bearbeiten, Automatisch beschreiben, Umbenennen, Agentenname auf diesem Gerät | Gruppe „Name & Beschreibung“ | Name und Beschreibung des Bots. Der Agentenname gilt nur auf diesem Gerät. | Das Standardprofil lässt sich nicht umbenennen. |

## Bot-Einstellungen (Profil-Einstellungen)

Die Bot-Einstellungen (`BotSettingsKey`, Dateien `ui/bots/BotSettingsScreen.kt` und
`ui/bots/BotProfileOverview.kt`) gehören immer zum aktiven Profil. Du öffnest sie über die Kachel
„Profil-Einstellungen“ in „Apps entdecken“, über „Profil“ im Kontextmenü eines Bots oder
über Einstellungen → Darstellung → Bot. Oben stehen Bild, Name und „Bearbeiten“ für Name, Bild und
Farbe. Wischst du das Bild nach links oder rechts oder tippst du auf ein kleines Bot-Bild daneben,
wechselst du auf derselben Seite zu diesem Bot (`ui/bots/BotProfileCarousel.kt`); er ist danach das
aktive Profil. Ausgeblendete Bots fehlen dort.
Dieselbe Seite öffnet ein Tipp auf den Bot-Namen oben im Chat. Langes Drücken öffnet das Chat-Menü mit „Verlauf“. Über das Menü oben rechts kannst du den Bot löschen („Bot löschen“).

| Menüpunkt | Wo/Icon | Was es tut | Voraussetzung/Hinweis |
| --- | --- | --- | --- |
| Verlauf (`screen_history`) | Erste Zeile der Karte „Verlauf“ | Öffnet den Verlauf dieses Bots (`BotSettingsPage.HISTORY` → `SessionsScreen`): Tabs „Unterhaltungen“, „Automatisierungen“ und „Archiviert“, mit Suche, Projekten und Aktionen. | – |
| Gruppenchats (`group_list_title`) | Zeile direkt unter „Verlauf“ | Gruppenchats dieses Bots. | – |
| Provider (`grouped_provider`) | Einzelne Zeile unter der Karte „Verlauf“ | Öffnet das Untermenü „Provider“ (`BotSettingsPage.PROVIDER_MENU`): Modell, Sprach-Provider, Nutzung. | – |
| Profil (`grouped_profile`) | Einzelne Zeile unter „Provider“ | Öffnet das Untermenü „Profil“ (`BotSettingsPage.PROFILE_MENU`): Routinen, Skills, Speicher, Persönlichkeit. | – |
| Projekte (`screen_projects`) | Einzelne Karte | Öffnet die Projekte. | – |
| Benachrichtigungen (`grouped_notifications`) | Einzelne Karte, Schalter | Gibt Bescheid, wenn eine Antwort fertig ist und die App im Hintergrund läuft. Das ist derselbe Wert wie „Benachrichtigen, wenn eine Sitzung endet“ in den App-Einstellungen. | wie oben |

### Untermenü „Provider“

`BotProfileProviderMenu` in `ui/bots/BotProfileOverview.kt`, Titel `grouped_provider`.

| Menüpunkt | Wo/Icon | Was es tut | Voraussetzung/Hinweis |
| --- | --- | --- | --- |
| Modell (`profile_page_model`) | Regler | Wählt das Modell dieses Bots. | – |
| Sprach-Provider (`homie_speech_providers_title`) | Sprechblase, direkt unter „Modell“ | Unterseite mit zwei Auswahlfeldern pro Profil: **TTS-Provider** (`tts.provider`, Sprachausgabe) und **Voice-Live-Provider** (`voice.voice_chat_mode`, Live-Voice-Chat). Die Listen kommen aus dem Schema des Gateways (`/api/config/schema`), gespeichert wird im Profil. Ohne Auswahl gilt weiter die Voreinstellung („Standard“). | – |
| Nutzung (`bot_settings_usage`) | Balkendiagramm | Öffnet Analytics. | – |

### Untermenü „Profil“

`BotProfileProfileMenu` in `ui/bots/BotProfileOverview.kt`, Titel `grouped_profile`.

| Menüpunkt | Wo/Icon | Was es tut | Voraussetzung/Hinweis |
| --- | --- | --- | --- |
| Routinen (`bot_settings_routines`) | Uhr | Öffnet die Cron-Jobs dieses Bots. | – |
| Skills (`screen_skills`) | Buch | Skills dieses Bots suchen, lesen und ein- oder ausschalten. „Neuen Skill wünschen“ öffnet einen Chatentwurf, ohne ihn zu senden. | – |
| Speicher (`screen_memory`) | Denkblase | Öffnet den Speicher. | – |
| Persönlichkeit (`bot_settings_personality`, vormals „Profil“) | Speicherchip | Öffnet das Profil dieses Bots (`BotSettingsPage.PROFILE`). | – |

## Einstellungen

Die Einstellungen (`SettingsScreen`, `ui/settings/SettingsScreen.kt`) sind in Gruppen geordnet.

| Menüpunkt | Wo/Icon | Was es tut | Voraussetzung/Hinweis |
| --- | --- | --- | --- |
| Darstellung (`settings_sec_appearance`) | Gruppe „Darstellung & Bedienung“, Palette | Öffnet [Darstellung](#darstellung). Darunter stehen Design und Farbschema. | – |
| Chat (`settings_sec_chat`) | Gruppe „Darstellung & Bedienung“, Sprechblase | Öffnet [Chat](#chat). Darunter stehen Schriftgröße und Sendeverhalten. | – |
| Benachrichtigungen (`settings_sec_notifications`) | Gruppe „Darstellung & Bedienung“, Glocke | Öffnet [Benachrichtigungen](#benachrichtigungen). Darunter steht, wie viele Hinweise an sind. | – |
| Allgemein & Verhalten (`settings_sec_general`) | Gruppe „Darstellung & Bedienung“, Regler | Öffnet [Allgemein & Verhalten](#allgemein--verhalten). Darunter stehen die Sprache und die Zahl aktiver Optionen. | – |
| Sicherheit & Datenschutz (`settings_sec_security`) | Gruppe „Arbeitsbereich & Sicherheit“, Schild | Öffnet [Sicherheit & Datenschutz](#sicherheit--datenschutz). Darunter steht der Stand der App-Sperre. | – |
| Über (`settings_sec_about`) | Gruppe „App“, Info | Öffnet [Über](#über). Darunter steht die Versionsnummer. | – |
| Verbindung (`settings_sec_connection`) | Gruppe „Erweitert“, Server | Öffnet [Verbindung](#verbindung). Darunter stehen das aktive Serverprofil und die Zahl der Profile. | – |
| TLS- und mTLS-Konfiguration (`tls_mtls_title`) | Gruppe „Erweitert“, Schild | Zertifikats-Konfigurationen (`ClientCertificatesPage.kt`): pro Serveradresse und HTTPS-Port eine **TLS**-Einschränkung oder eine **mTLS**-Client-Identität. | Beim Löschen bleibt das Zertifikat in Android erhalten. |

## Einstellungen – Unterseiten

### Darstellung

`SettingsAppearancePage` in `ui/settings/SettingsSubPages.kt`, Bausteine in
`ui/settings/components/AppearanceSection.kt` und `LauncherIconSection.kt`.

| Menüpunkt | Wo/Icon | Was es tut | Voraussetzung/Hinweis |
| --- | --- | --- | --- |
| Design (`settings_item_theme`) | Gruppe „Design“ | Wahl zwischen System, Hell und Dunkel. | – |
| Schriftart (`settings_item_font_family`) | Gruppe „Schrift“ | Schrift der App: Monospace, Sans Serif, Manrope oder Nunito. | – |
| Gesendete Nachrichtenblasen (`settings_chat_bubble_style`) | Gruppe „Schrift“ | Stil der Blasen deiner eigenen Nachrichten: Voll, Weich oder Neutral. | – |
| Bubble-Chat (`homie_bot_bubble_chat`) | Gruppe „Schrift“, Schalter | „Antworten aller Agenten in einer eigenen Bubble anzeigen“. | Bei neuen Installationen an. |
| Tastatur nach dem Senden einklappen (`homie_collapse_keyboard_after_send`) | Gruppe „Schrift“, Schalter | Schließt die Tastatur nach dem Absenden, auch bei automatisch gesendeten Sprachaufnahmen. | – |
| Layout der Startseite (`homie_home_layout`) | Gruppe „Schrift“ | „Normal“ zeigt den Standard-Bot groß in der Mitte und die anderen Bots darunter. „Minimal“ zeigt alle Bots in einer Liste ohne großes Bild, der Standard-Bot steht oben. Die Gruppen stehen in beiden Fällen unter den Bots. | Standard ist „Normal“. Gilt nur für dieses Gerät. |
| Bot-Einstellungen (`bot_settings_title`) | Gruppe „Bot“ | Öffnet die [Bot-Einstellungen](#bot-einstellungen-profil-einstellungen) des aktiven Bots. | Nur mit aktivem Profil. |
| App-Symbol (`settings_launcher_icon_title`) | Eigene Karte am Ende | Wahl des Symbols auf dem Startbildschirm des Handys mit Vorschau: „Bitcoin, grau“, „Bitcoin, hell“ (Standard) oder „Reißverschluss“; „Symbol übernehmen“ und „Standard wiederherstellen“. | Bis der Launcher das neue Symbol zeigt, kann es kurz dauern. |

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
| Nachrichtenstatistik (`settings_item_message_stats`) | Gruppe „Nachrichtendetails & Tools“, Schalter | Zeigt Token-Zahlen und Tempo im Chat. Getrennt einstellbar sind „Tokens der Nutzernachricht“, „Tokens der Assistentennachricht“ und „Tokens pro Sekunde (TPS)“. | – |
| Providernamen anzeigen (`settings_item_show_model_provider`) | Schalter | Zeigt im Eingabefeld den Provider vor dem Modellnamen. | – |
| Kontextzeile anzeigen (`homie_context_row_visible`) | Schalter | Zeigt die Kontextzeile über dem Chat-Eingabefeld. | Bei neuen Installationen aus. |
| Aufeinanderfolgende Tool-Aufrufe gruppieren (`settings_item_group_consecutive_tools`) | Schalter | Fasst Tool-Aufrufe, die direkt nacheinander kommen, unter einer aufklappbaren Kopfzeile zusammen. | – |
| Kompakte Chat-Aktivität (`settings_item_compact_chat_activity`) | Schalter | Blendet Denk- und Werkzeugschritte aus. Solange der Agent arbeitet, zeigen drei Punkte seine Aktivität. | – |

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
| Hermes Mobile Connector (`settings_connector_push_title`) | Eingeklappte Gruppe „Connector-Push“ bzw. „Push-Relay-Connector“ | Push über das Connector-Plugin des Gateways und UnifiedPush. Die App zeigt den Status (nicht installiert, verfügbar, gekoppelt) und den gefundenen UnifiedPush-Distributor. Unter „Push-Relay-URL“ trägst du die Relay-Adresse ein. Die Knöpfe heißen „Profil koppeln“ bzw. „Kopplung aktualisieren“, „Alle Agenten koppeln“, „Entkoppeln“ und „Aktualisieren“. | Braucht das Connector-Plugin auf dem Gateway und eine Distributor-App wie ntfy. Die Vorschauen sind Ende-zu-Ende verschlüsselt. |

### Allgemein & Verhalten

`SettingsBehaviorPage`, Bausteine `LanguageSection` und `BehaviorSection`.

| Menüpunkt | Wo/Icon | Was es tut | Voraussetzung/Hinweis |
| --- | --- | --- | --- |
| Sprache (`settings_item_language`) | Gruppe „Sprache“ | Sprache der App. | Die App startet die Ansicht dafür neu. |
| Automatisch neu verbinden (`settings_item_auto_reconnect`) | Schalter | Verbindet sich nach einem Abbruch selbst neu. | – |
| Im Hintergrund verbunden bleiben (`settings_keep_connected_in_background_title`) | Schalter | Bleibt mit Hermes verbunden, während du andere Apps nutzt. | Dauerhafte Benachrichtigung, mehr Akku. Nötig für Hinweise im Hintergrund. |
| Letzte Sitzung wiederherstellen (`settings_item_restore_session`) | Schalter | Öffnet beim Start den zuletzt benutzten Chat. | – |
| Haptisches Feedback (`settings_haptic_feedback_title`) | Schalter | Kurzes Vibrieren beim Tippen, langen Drücken und bei der Zurück-Geste. | – |
| Bildschirm automatisch drehen (`settings_auto_rotate_screen_title`) | Schalter | Folgt der Geräteausrichtung, wenn das Telefon gedreht wird. | Standardmäßig aus: die App bleibt dann fest im Hochformat. Wirkt sofort ohne Neustart. |

### Verbindung

`SettingsConnectionPage` in `ui/settings/SettingsSubPages.kt`, Bausteine `ConnectionSection.kt`.

| Menüpunkt | Wo/Icon | Was es tut | Voraussetzung/Hinweis |
| --- | --- | --- | --- |
| Gespeicherte Profile (`settings_saved_profiles`) | Gruppe „Serverprofile“ | Liste deiner gespeicherten Gateway-Verbindungen. Ein Tipp wählt eine aus. „Profil bearbeiten“ und „Profil löschen“ stehen pro Eintrag zur Verfügung. | – |
| Gateway hinzufügen (`add_gateway_title`) | Gruppe „Serverprofile“ | Öffnet den Dialog für eine neue Gateway-Verbindung. | – |
| Verbindung testen (`settings_action_test_connection`) | Knopf | Prüft die gewählte Verbindung und zeigt das Ergebnis in einer Karte. | – |
| Provider-OAuth-Status (`provider_auth_title`) | Eigene Gruppe | Zeigt für jeden Provider „In Ordnung“, „Veraltet“ oder „Nicht angemeldet“. „Aktualisieren“ erneuert die Anmeldung. | Erscheint nur, wenn das Gateway diese Daten liefert. |
| Abmelden (`settings_logout`) | Roter Knopf unten | Meldet die App vom Gateway ab. | Fehlt, wenn du die Seite über „Verbindungen“ öffnest. |

### Sicherheit & Datenschutz

`SettingsSecurityPage`, Bausteine
`AppLockSettingsSection` (`applock/AppLockSettingsSection.kt`) und `ServerTrustSection`.

| Menüpunkt | Wo/Icon | Was es tut | Voraussetzung/Hinweis |
| --- | --- | --- | --- |
| App-Sperre (`app_lock_title`) | Gruppe „Zugriffssperre“ | Verlangt beim Start und nach der Hintergrundwartezeit eine Entsperrung. „Sperren nach Hintergrundwechsel“ bietet Sofort, 30 Sekunden, 1 Minute und 5 Minuten. | Schaltet sich das Display aus, sperrt die App immer. Screenshots und die Vorschau in „Zuletzt verwendet“ sind ausgeblendet. Direktantworten aus Benachrichtigungen gehen nicht. |
| Vom Nutzer installierten CAs vertrauen (`trust_user_cas_title`) | Gruppe „Netzwerk & Zertifikate“, Schalter | Vertraut auch den Zertifizierungsstellen, die du selbst in Android installiert hast. Zertifikats- und Hostnamenprüfung bleiben an. | Ab Werk aus. Wirkt erst nach einem Neustart der App. |

### Über

`SettingsAboutPage`, Baustein `AboutSection.kt`.

| Menüpunkt | Wo/Icon | Was es tut | Voraussetzung/Hinweis |
| --- | --- | --- | --- |
| Version, Build, Commit | Infozeilen | Zeigen Versionsnummer, Build-Art (Debug oder Release) und Commit. | – |
| Datenschutzerklärung (`settings_privacy_policy`) | Link | Öffnet die Datenschutzerklärung. | – |
| Nach Updates suchen (`settings_about_update_check`) | Gruppe „Update“ | Sucht eine neuere Version. „Aktualisieren“ lädt sie herunter und installiert sie. Fehlt die Erlaubnis, führt „Einstellungen öffnen“ zu „Installationen aus dieser Quelle erlauben“. | Nur in Builds, die sich selbst aktualisieren (`UpdatableAboutSection`). |
| Nach Release-Candidate-Updates suchen (`settings_about_rc_updates_title`) | Schalter | Bietet auch Vorabversionen (RC-Builds) an. | Diese können weniger stabil sein. |

## App-Sperre und Rechte

**App-Sperre** (`applock/`). Sie schützt die App als Ganzes vor fremden Blicken: Beim Kaltstart,
nach der eingestellten Hintergrundzeit und immer beim Ausschalten des Displays musst du entsperren.
Screenshots und die Vorschau in der Liste zuletzt verwendeter Apps sind ausgeblendet. Dialoge und
Fenster der App laufen über eigene Hüllen (`applock.AlertDialog`, `Dialog`, `Popup`,
`ModalBottomSheet`), damit dieser Schutz auch dort greift. Direktantworten aus Benachrichtigungen
sind abgeschaltet, solange die App-Sperre aktiv ist.

**Admin-Token.** Ein eigenes Admin-Token oder eine Rollenprüfung gibt es in der App nicht. Die
einzige Voraussetzung im Code ist das Anmelde-Token des Gateways (`AuthManager.tokenFlow`). Was ein
Bildschirm dann darf, entscheidet das Gateway. Fehlt dort eine Funktion, zeigt der Bildschirm einen
Hinweis, statt Daten anzuzeigen.

## Vollständigkeitsliste

**`ScreenRegistry.ALL_SCREENS`:** Chat, Verlauf, Cron, Posteingang aller Profile, Posteingang eines
Profils, Kanban, Verbindungen, Einstellungen.

**Nur über die Bot-Einstellungen:** Profil, Modell, Speicher, Projekte, Skills, Routinen, Nutzung.

**Am Telefon nicht mehr vorhanden:** Abrechnung, Erfolge, Verwaltung des Zugangsdaten-Tresors,
Dateien, lokale Modelle, System und Logs. Dafür die Desktop- oder Web-App nutzen. Fragt ein Bot im
Chat nach Master-Passwort, neuem Login oder Bestätigungscode, erscheint die Karte weiterhin im Chat.
