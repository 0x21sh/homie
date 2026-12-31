# Homie · Orbit

[**Prototyp herunterladen**](./Homie-Orbit.html) und die HTML-Datei im Browser öffnen. Alles ist eingebettet. Der Entwurf ist unabhängig von der Android-App und braucht weder Server noch Konto.

![Agenten, Chat, Live, Aktivität, Profil und Kanban in der Vorschau](Screens.webp)

**146 Ansichten**, davon 77 Vollbildansichten und 69 Menüs, Dialoge und eingeblendete Bedienflächen. Darin enthalten sind Varianten wie leerer Start, laufender Chat und Fehler. Die Zahl ist nicht die Zahl der Android-Routen. Der Entwurf ist ein Gestaltungsvorschlag für Homie 1.6.10 (`709ca414`), kein verbindlicher neuer App-Standard.

## Bedienung

- **Direkt einsteigen:** Ein Tipp auf die Hauptagentenkarte oder eine Agentenzeile öffnet den Chat. Der Name im Chat öffnet das Profil. Der Hauptagentenbereich ist eine ruhige Fokus-Karte: ein thematischer Farbverlauf ohne Bild, eine „Hauptagent“-Kapsel und der Avatar in einer runden Fläche. Einen eigenen Anruf-Button gibt es dort nicht; langes Drücken öffnet das Kontextmenü mit „Anrufen“. Agenten lassen sich im Profil durch Wischen wechseln.
- **Kontextmenüs:** Agent gedrückt halten → Agent verwalten. Auch bei Antworten und Chats im Verlauf öffnet ein langer Druck das jeweilige Kontextmenü. Am Computer funktionieren Rechtsklick und `Umschalt + F10`. Das Startmenü oben rechts enthält die allgemeinen Aktionen.
- **Entscheiden:** Aktivität → Details ansehen → Einmal erlauben oder Ablehnen. Der offene Vorgang verschwindet. Im Eingang stehen stattdessen die Nachrichten nach Profil geordnet.
- **Arbeiten:** Apps → Kanban → Aufgabe → Alle Details. Zwischen Übersicht, Diskussion, Läufen, Aktivität und Dateien wechseln. Die letzte Leiste ist horizontal scrollbar.
- **Ansichten gezielt aufrufen:** links in der Liste suchen, bei schmalem Fenster oben auf das Raster tippen. Vor/Zurück mit den Pfeilen oder ← und →. `Esc` schließt zuerst das offene Fenster. In der reinen App-Ansicht führt ein Klick auf die Uhr zurück. Sonne/Mond wechselt das Design, der Kreispfeil setzt die Beispieldaten zurück. Lokale Direktaufrufe über `Homie-Orbit.html#live` oder `#board`.

## Gestaltungsentscheidungen

| Beobachtung | Übertragung auf Homie |
| --- | --- |
| Google Material 3 trennt Farbrollen, Schrift und Formen.[1] | Eine gemeinsame Palette für Chat und Verwaltung. Handlungsfarbe auf der aktiven Rubrik, am Sendeknopf und für neuen Inhalt; keine neue Farbe je Unterseite. |
| Apple empfiehlt kurze Beschriftungen auch für Tabs mit Symbol.[2] | Vier dauerhafte Ziele auf der obersten Ebene: **Agenten · Aktivität · Eingang · Apps**. „Neu“ ist eine Aktion, kein Navigationsziel. |
| Fluent nutzt räumliche Nähe, um Beziehungen sichtbar zu machen.[3] | Zeit und Vorschau stehen beim Agenten. Ruhige Abstände statt Karten für jede einzelne Nachricht. Einstellungen gruppieren dagegen zusammengehörige Schalter. |
| Grok Bot dokumentiert den mobilen Weg von der Unterhaltung zur Freigabe und das Bot-Profil am Chatkopf.[4] | Direkte Profilwahl, sichtbare Freigaben, laufende Arbeit und Ergebnisse. Keine Übernahme von Abos oder Cloud-Computer. |
| Gemini verbindet eine fortlaufende Unterhaltung mit Arbeit im Hintergrund. Live trennt Stummschalten und Beenden; die neue Gestaltung nutzt Farbe und Bewegung.[5][7][8] | Ruhige Textfläche, bewegter Arbeitsring und eine eigenständige Live-Ansicht mit Mikrofon, Audioausgabe, Stimme und Transkript. Keine zusätzlichen Google-Dienste. |
| Der Designbericht zu Meta Muse beschreibt parallele Anfragen und klar strukturierte Zustimmungsdialoge.[6] | Die Eingabe bleibt während einer laufenden Antwort nutzbar. Erlauben und Ablehnen sind getrennt; die Details sind vor der Entscheidung sichtbar. |

**Layout:** 4er-Raster, meist 16–18 px Seitenabstand, 44–48 px Bedienflächen im Webentwurf. Für eine Android-Umsetzung 48 dp Touch-Ziele und skalierbare Schrift in sp vorsehen. Manrope für Überschriften, Inter für Text, 16 px für den Chat. Hauptfläche dunkel `#101216`, hell `#F7F9FD`. Blau `#A1C7FF` auf dunkel, `#1456AD` auf hell. Der Arbeitsring ergänzt die Textmeldung, der Punkt bedeutet ungelesen. Reduzierte Bewegung wird respektiert. In der Normalansicht steht der Hauptagent in einer ruhigen Fokus-Karte ohne Grafik: Der Hintergrund ist ein Verlauf von `--soft` (oben links) zu `--raised` (unten rechts), mit dünner Akzentkontur. Die Rolle „Hauptagent“ sitzt als `--accent/--ink`-Kapsel darüber, der Avatar rechts in einer runden `--soft`-Fläche (96 px, 1 px Kontur). Das bleibt unabhängig vom Agentennamen, Avatar und Hell/Dunkel-Modus. Es gibt weder ein Hintergrundbild noch einen direkten Anruf-Button im Hero; Anrufen liegt im Langdruckmenü. In der Minimalansicht steht der Hauptagent in der Liste.

**Umfang:** Es gelten die erreichbaren Funktionen des Forks, nicht die Produktlisten der Vorbilder. Der Abgleich erfolgte mit `NavigationKeys.kt`, `Navigation.kt`, `ScreenRegistry.kt`, `BotSettingsScreen.kt` sowie Seiten, Komponenten und deutschen Ressourcen unter `app/src/main/`. Anders als in `docs/menu-reference.md` beschrieben bietet `ui/projects/ProjectsScreen.kt` auch Erstellen, Ordner, Bearbeiten und Archivieren. `ui/home/HomeSheets.kt` enthält zusätzliche Profilkacheln. Die neue Tab-Leiste, die Gruppierung der Menüs und die thematische Fokus-Karte sind Designvorschläge, keine Änderungen an `DESIGN.md` oder der Android-Navigation.

**Grenzen:** Fiktive Namen, Nachrichten und Nutzungswerte. Textfelder, Auswahl, Filter und wichtige Übergänge lassen sich lokal ausprobieren. Kein Versand, keine echte Aufnahme, keine Berechtigungen, keine Anmeldung, keine echten Dateien oder Serveraktionen. Systemdialoge, vom Server gelieferte Sonderfälle und wiederkehrende Bestätigungen sind exemplarisch dargestellt, nicht einzeln reproduziert. Manche Aktionen zeigen nur eine lokale Rückmeldung. Nicht für echte Zugangsdaten verwenden. Keine Speicherung nach dem Neuladen.

## Abgleich mit den App-Zielen

Alle 26 Navigationsschlüssel und 13 Werte der Profil-Unterseiten sind einem Einstieg im Prototyp zugeordnet. Mehrere Schlüssel verwenden dieselbe Ansicht.

| Android-Ziel | Nr. | Direktziel |
| --- | ---: | --- |
| `LandingScreen` | 131 | `#landing` |
| `AuthLoginScreen` | 132 | `#login` |
| `AddGatewayScreen` | 133 | `#gateway` |
| `ChatScreen` | 16 | `#chat` |
| `BotHomeScreen` | 1 | `#home` |
| `SettingsScreen` | 118 | `#settings` |
| `CronJobsScreen` | 92 | `#routine` |
| `InboxOverviewScreen` | 12 | `#inbox` |
| `InboxMessagesScreen` | 13 | `#mailbox` |
| `HistoryScreen` | 59 | `#history` |
| `ActivityScreen` | 10 | `#activity` |
| `BotSettingsKey` | 53 | `#profile` |
| `CharacterKey` | 79 | `#character` |
| `GroupListKey` | 45 | `#groups` |
| `HostedRoomsKey` | 49 | `#room` |
| `KanbanScreen` | 95 | `#board` |
| `KanbanTaskDetailKey` | 106 | `#task0` |
| `SettingsConnection` | 135 | `#connection` |
| `SettingsAppearance` | 119 | `#look` |
| `SettingsChat` | 123 | `#chatprefs` |
| `SettingsBehavior` | 126 | `#behavior` |
| `SettingsNotifications` | 124 | `#notify` |
| `SettingsSecurity` | 127 | `#security` |
| `SettingsAbout` | 128 | `#about` |
| `ConnectionsScreen` | 134 | `#connections` |
| `ClientCertificatesScreen` | 138 | `#tls` |
| `BotSettingsPage.OVERVIEW` | 53 | `#profile` |
| `BotSettingsPage.PROFILE` | 73 | `#personal` |
| `BotSettingsPage.HISTORY` | 59 | `#history` |
| `BotSettingsPage.GROUPS` | 45 | `#groups` |
| `BotSettingsPage.ROUTINES` | 92 | `#routine` |
| `BotSettingsPage.SKILLS` | 90 | `#skill` |
| `BotSettingsPage.MODEL` | 82 | `#model` |
| `BotSettingsPage.SPEECH` | 87 | `#speech` |
| `BotSettingsPage.MEMORY` | 89 | `#memory` |
| `BotSettingsPage.PROJECTS` | 65 | `#projects` |
| `BotSettingsPage.ANALYTICS` | 88 | `#usage` |
| `BotSettingsPage.PROVIDER_MENU` | 71 | `#provider` |
| `BotSettingsPage.PROFILE_MENU` | 72 | `#persona` |

## Verzeichnis

1. Agenten · `#home`
2. Startmenü · `#homeMenu` · Dialog/Menü
3. Agent verwalten · `#botMenu` · Dialog/Menü
4. Neue Nachricht · `#new` · Dialog/Menü
5. Live-Anruf · `#callpick` · Dialog/Menü
6. Mit Homie teilen · `#share`
7. Chats suchen · `#search`
8. Apps · `#apps`
9. Apps bearbeiten · `#appedit`
10. Aktivität · `#activity`
11. Freigabe prüfen · `#approval` · Dialog/Menü
12. Posteingang · `#inbox`
13. Nachrichten · `#mailbox`
14. Nachricht lesen · `#letter`
15. Nachrichtenoptionen · `#mailmenu` · Dialog/Menü
16. Unterhaltung · `#chat`
17. Neuer Chat · `#blank`
18. Freigabe im Chat · `#waiting`
19. Chat verwalten · `#chatmenu` · Dialog/Menü
20. Nachricht · `#msg` · Dialog/Menü
21. Text auswählen · `#selecttext` · Dialog/Menü
22. Nachricht melden · `#report` · Dialog/Menü
23. Im Chat suchen · `#chatsearch` · Dialog/Menü
24. Gesprächszeitleiste · `#timeline` · Dialog/Menü
25. Anhängen · `#attach` · Dialog/Menü
26. Diktat · `#dictate` · Dialog/Menü
27. Medienansicht · `#media`
28. Dateivorschau · `#artifact`
29. Kontextfenster · `#context` · Dialog/Menü
30. Nebenfrage · `#side` · Dialog/Menü
31. Sitzung steuern · `#control` · Dialog/Menü
32. Aufgaben und Plan · `#inspect` · Dialog/Menü
33. Integrationen · `#integrations` · Dialog/Menü
34. Verbindung wechseln · `#quick` · Dialog/Menü
35. Verbindung einrichten · `#setup` · Dialog/Menü
36. Geschützte Eingabe · `#secret` · Dialog/Menü
37. Rückfrage · `#clarify` · Dialog/Menü
38. Agent arbeitet · `#busy` · Dialog/Menü
39. Reasoning-Optionen · `#reasoning` · Dialog/Menü
40. Werkzeugaufruf · `#toolview` · Dialog/Menü
41. Tresor entsperren · `#vault` · Dialog/Menü
42. Senden nicht bestätigt · `#recover` · Dialog/Menü
43. Live-Anruf · `#live`
44. Audioeinstellungen · `#audio` · Dialog/Menü
45. Gruppenchats · `#groups`
46. Neue Gruppe · `#newgroup`
47. Gruppenchat · `#groupchat`
48. Gruppe verwalten · `#roomMenu` · Dialog/Menü
49. Gehosteter Raum · `#room`
50. Raum umbenennen · `#renameRoom` · Dialog/Menü
51. Mitglieder · `#members`
52. Raumeinstellungen · `#roomedit`
53. Agentenprofil · `#profile`
54. Profil verwalten · `#profilemenu` · Dialog/Menü
55. Agent erstellen · `#create`
56. Agent bearbeiten · `#edit`
57. Profilbild · `#icons` · Dialog/Menü
58. Chats · `#recent` (nur historischer Prototyp, in der App durch Verlauf ersetzt)
59. Verlauf · `#history`
60. Verlauf verwalten · `#historymenu` · Dialog/Menü
61. Chatoptionen · `#sessionmenu` · Dialog/Menü
62. Chat umbenennen · `#renamechat` · Dialog/Menü
63. Chats auswählen · `#multiRecent`
64. Alte Sitzungen bereinigen · `#cleanup` · Dialog/Menü
65. Projekte · `#projects`
66. Projekt verwalten · `#projmenu` · Dialog/Menü
67. Neues Projekt · `#projectnew` · Dialog/Menü
68. Projekt bearbeiten · `#projectedit` · Dialog/Menü
69. Ordner hinzufügen · `#addfolder` · Dialog/Menü
70. In Projekt verschieben · `#projectpick` · Dialog/Menü
71. Provider · `#provider`
72. Profil · `#persona`
73. Persönlichkeit · `#personal`
74. Beschreibung bearbeiten · `#description` · Dialog/Menü
75. Umbenennen · `#renamebot` · Dialog/Menü
76. Lokaler Name · `#localname` · Dialog/Menü
77. Profil klonen · `#clone` · Dialog/Menü
78. Einrichtungsbefehl · `#command` · Dialog/Menü
79. Charakter · Vorlage · `#character`
80. Charakter · Feinabstimmung · `#traits`
81. Charaktertext · `#soul`
82. Modell · `#model`
83. Hauptmodell · `#models` · Dialog/Menü
84. Modell für diesen Chat · `#chatmodels` · Dialog/Menü
85. Backup-Modell · `#backup` · Dialog/Menü
86. Teures Modell · `#price` · Dialog/Menü
87. Sprach-Provider · `#speech`
88. Nutzung · `#usage`
89. Speicher · `#memory`
90. Skills · `#skill`
91. Skill-Details · `#skilldetail`
92. Routinen · `#routine`
93. Neue Routine · `#cronnew`
94. Routine bearbeiten · `#cronedit`
95. Kanban-Board · `#board`
96. Mehrfachauswahl · `#multi`
97. Verschieben · `#massmove` · Dialog/Menü
98. Zuweisen · `#assign` · Dialog/Menü
99. Board wechseln · `#boards` · Dialog/Menü
100. Board-Optionen · `#boardmenu` · Dialog/Menü
101. Filter und Ansicht · `#filters` · Dialog/Menü
102. Neue Aufgabe · `#tasknew`
103. Aufgabe bearbeiten · `#taskedit`
104. Modell überschreiben · `#override` · Dialog/Menü
105. Aufgabe im Board · `#taskmini` · Dialog/Menü
106. Aufgabe · Übersicht · `#task0`
107. Aufgabe · Diskussion · `#task1`
108. Aufgabe · Läufe · `#task2`
109. Aufgabe · Aktivität · `#task3`
110. Aufgabe · Dateien · `#task4`
111. Lauf-Details · `#run`
112. Aktive Worker · `#workers`
113. Neues Board · `#boardnew` · Dialog/Menü
114. Board-Einstellungen · `#boardsettings`
115. Orchestrierung · `#orchestration`
116. Board importieren · `#import` · Dialog/Menü
117. Board exportieren · `#export` · Dialog/Menü
118. Einstellungen · `#settings`
119. Darstellung · `#look`
120. Schriftart · `#font` · Dialog/Menü
121. Nachrichtenblasen · `#bubbles` · Dialog/Menü
122. App-Symbol · `#launcher`
123. Chat-Einstellungen · `#chatprefs`
124. Benachrichtigungen · `#notify`
125. Push-Kopplung · `#push`
126. Allgemein und Verhalten · `#behavior`
127. Sicherheit und Datenschutz · `#security`
128. Über Homie · `#about`
129. Software-Update · `#update` · Dialog/Menü
130. Was ist neu? · `#changes`
131. Willkommen · `#landing`
132. Anmelden · `#login`
133. Gateway hinzufügen · `#gateway`
134. Verbindungen · `#connections`
135. Verbindung · `#connection`
136. Verbindungsprofil · `#serveredit` · Dialog/Menü
137. Provider-OAuth-Status · `#oauth` · Dialog/Menü
138. TLS und mTLS · `#tls`
139. Zertifikat einrichten · `#tlsform`
140. Zertifikat auswählen · `#ca` · Dialog/Menü
141. Serverzertifikat prüfen · `#trust` · Dialog/Menü
142. App gesperrt · `#locked`
143. Verbindungsfehler · `#offline`
144. Leerer Start · `#empty`
145. Chat wird geladen · `#loading`
146. Bestätigung · `#confirm` · Dialog/Menü

## Prüfung & Material

Chromium, 320 × 640, 360 × 800, 390 × 844, 412 × 915 und 1180 × 900: jede Ansicht hell und dunkel gerendert. Auf fehlende SVGs, unbeschriftete Tasten, horizontales Überlaufen der Hauptflächen und JavaScript-Fehler geprüft. Stichproben mit echten Klicks und Eingaben u. a. bei Suche, Chat, Sprachwechsel, Freigabe, Gruppen, Projekten, Agenten, Routinen und Aufgaben. Kein Android-Gerätetest, kein Nachweis der Barrierefreiheit.

Bilder: Homie-Ressourcen aus `app/src/main/res`. Eingebettete Schrift-Teilmengen aus dem Repo: Inter, Manrope, Nunito und Literata (OFL). Symbole: Lucide 0.468.0, Lizenzen am Ende der HTML-Datei.

## Quellen

1. [Material Design 3 in Compose | Jetpack Compose | Android ...](https://developer.android.com/develop/ui/compose/designsystems/material3)
2. [Tab bars | Apple Developer Documentation](https://developer.apple.com/design/human-interface-guidelines/tab-bars)
3. [Fluent 2 Design System](https://fluent2.microsoft.design/layout)
4. [Grok Bot for mobile](https://docs.x.ai/grok-bot/mobile)
5. [Google introduces the new proactive Gemini agent](https://blog.google/innovation-and-ai/products/gemini-app/new-gemini-agent/)
6. [How We Designed Muse — Muse](https://muse.ai/blog/how-we-designed-muse)
7. [Talk naturally with Gemini Live - Android phone & tablet - Gemini Apps Help](https://support.google.com/gemini/answer/15274899?hl=en)
8. [The Gemini app becomes more agentic, delivering proactive, 24/7 help](https://blog.google/innovation-and-ai/products/gemini-app/next-evolution-gemini-app/)
