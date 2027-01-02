# Strategie: T3-Tickets in Homie steuern (Issue #181)

Status: **Vorschlag, wartet auf Freigabe** · Stand: 01.01.2027 · Owner: Thomas (0x21)

Dieses Dokument ist das Ergebnis der Evaluierung. Es enthält bewusst keinen App-Code. Umgesetzt wird
erst nach Freigabe der Entscheidungen in Abschnitt 11.

## 1. Empfehlung in Kürze

1. **Anbindung:** Homie spricht nur mit dem Hermes-Gateway. Dort vermittelt ein kleines Plugin
   zum Helfer `t3auftrag` auf `dev`. Homie verbindet sich nicht selbst mit T3.
2. **Datenquelle:** GitHub sagt, welche Tickets es gibt und wem sie gehören. T3 sagt, woran gerade
   gearbeitet wird. `t3auftrag.json` liefert nur die Zuordnung Ticket ↔ Thread.
3. **Zuweisen heißt zweierlei** und bekommt zwei getrennte Aktionen: **„Mir zuweisen“**
   (GitHub-Assignee) und **„An Agenten geben“** (T3-Thread starten). Nur die zweite belegt einen der
   drei Slots.
4. **v1** kommt in zwei Schritten: v1a zeigt die Übersicht, v1b ergänzt beide Zuweisungen und das
   Antworten auf Rückfragen. Mergen, Stoppen und Modell-Feintuning bleiben draußen.
5. **Ort:** neue App „Tickets“ in „Apps entdecken“, Gruppe `AUTOMATE`, als gruppierte Liste mit
   Detailseite.

## 2. Ausgangslage

Geprüft am 01.01.2027 mit T3 Code v0.1.18, `t3auftrag`, `gh` und dem Code auf `main`.

| Befund | Folge für die App |
|---|---|
| Keines der 48 Issues im Repo hat einen Assignee. Zuweisbar ist nur das Konto `0x21sh`. | „Mir zugewiesen“ wäre heute leer. Startansicht ist daher „Alle offenen“, „Meine“ ist ein Filter. |
| `t3auftrag uebersicht` fragt jeden Thread einzeln ab: 21 Aufträge brauchten 9,6 s. `t3 thread list --json` liefert alle Threads des Projekts in 0,6 s. | Die Übersicht braucht einen neuen Sammelbefehl, nicht die vorhandene Textausgabe. |
| T3 meldet `waiting` auch, wenn ein Thread nur seinen offenen PR beobachtet. So war es bei #168 und #169: `waitingForInput` war `false`, der PR stand auf `watching`. | `waiting` allein darf nicht als „Rückfrage“ erscheinen. |
| `t3auftrag` zählte bei der Prüfung jedes `waiting` als aktiv. Die beiden PR-Beobachter belegten also zwei von drei Slots. Inzwischen geändert (Abschnitt 5). | Die App muss zeigen, **wer** die Slots belegt und warum. |
| `t3auftrag` erlaubt pro Ticket genau einen Thread, auch wenn dieser längst fertig ist. | Ein zweiter Anlauf braucht eine eigene Aktion. In v1 wird stattdessen in den alten Thread geschrieben. |
| `t3 thread` kennt `list`, `start`, `send`, `show`, `configure`, `settle` und `unsettle`, aber kein Stoppen. | „Stoppen“ ist mit der CLI nicht machbar und gehört nicht in v1. |
| `t3 thread list` nennt pro Thread die verknüpften PRs mit Status. Den CI-Stand liefert GitHub. | PR-Status braucht keine eigene Buchführung. |
| Homie nutzt bereits Gateway-Plugins über `/api/plugins/<name>/…` (Kanban, Mobile Connector). | Das Muster ist vorhanden. Der Gateway-RPC-Vertrag muss nicht wachsen. |
| T3 hat eigene Clients. Jeder Thread hat einen Link auf `app.t3.codes`. | Homie baut den T3-Chat nicht nach, sondern verlinkt ihn. |

## 3. Architektur

| | (a) Direkt zu T3 | **(b) Über das Gateway** | (c) Gemischt |
|---|---|---|---|
| Erreichbarkeit | Nur im LAN/Tailnet oder über T3 Connect | Überall, wo Homie heute funktioniert | Zwei Wege mit zwei Fehlerbildern |
| Anmeldung | Zweite Kopplung, zweites Token auf dem Handy | Vorhandene Anmeldung | Beides |
| Rechte auf dem Handy | `orchestration:operate` gilt nicht nur für erlaubte Tickets | Nur die Aktionen, die der Helfer anbietet | Wie (a), sobald direkt geschrieben wird |
| GitHub und Slot-Limit | Fehlen in T3, müssten in die App | Liegen schon in `t3auftrag` | Geteilt, kann auseinanderlaufen |
| Kopplung an T3-Interna | Die App hängt am T3-Protokoll (derzeit Version 2) | Nur der Helfer hängt an der T3-CLI | Beides |
| Live-Updates | Am besten | Abfragen, später Push | Gut, aber aufwendig |
| Aufwand | Hoch in der App | Mittel, verteilt auf drei Stellen | Am höchsten |

**Empfehlung: (b).** Regeln wie erlaubte Projekte, Slot-Limit und Modellliste bleiben an einer Stelle,
und Cody und die App nutzen denselben Weg. Der Preis ist ein zusätzlicher Sprung: Ist das Gateway
oder `dev` aus, sieht die App nur den letzten Stand.

```
Homie ──REST, vorhandene Anmeldung──▶ Hermes-Gateway ──SSH, fester Befehl──▶ dev: t3auftrag
        /api/plugins/homie-tickets/…   (Plugin)                                ├─ gh  ─▶ GitHub
                                                                              └─ t3  ─▶ T3-Server
```

Bewusst **nicht** genutzt werden:

- **`shell.exec` und `cli.exec`** aus dem Gateway-Vertrag. Damit ginge es ohne Plugin, aber die App
  würde freie Befehle verschicken.
- **Das Kanban-Plugin.** Es liefert nur das Vorbild für Aufbau und Darstellung.
- **Ein Cody-Chat als Schnittstelle.** Antworten eines Modells sind keine verlässlichen Daten.

Vor der Umsetzung ist auf dem Gateway-Host zu prüfen, wie ein eigenes Plugin installiert wird und
Upstream-Updates übersteht. Diese Evaluierung hat nur den Vertrag und die App-Seite gelesen.

## 4. Datenquellen und Status

| Information | Maßgeblich | Hinweis |
|---|---|---|
| Ticket, Titel, Labels, offen/geschlossen | GitHub | |
| Zuständige Person | GitHub-Assignee | |
| Agent arbeitet, fragt oder ist fertig | T3-Thread | |
| PR, CI, gemergt | GitHub | Verknüpfung aus dem T3-Thread |
| Ticket ↔ Thread | `t3auftrag.json` | Einziger Ort der Zuordnung |
| Angezeigte Phase | **abgeleitet** | Wird nie gespeichert |

Die Phase berechnet der Helfer auf `dev`, damit App und Cody dasselbe sagen. Die erste zutreffende
Zeile gilt:

| # | Bedingung | Phase |
|---|---|---|
| 1 | Issue geschlossen | **Erledigt** |
| 2 | Thread wartet auf Eingabe (`waitingForInput` oder offene Anfrage) | **Braucht dich** |
| 3 | Thread-Status `preparing`, `queued`, `starting` oder `running` | **In Arbeit** |
| 4 | Offener PR, CI fehlgeschlagen | **Braucht dich** (CI rot) |
| 5 | Offener PR, sonst | **PR offen** (CI läuft / bereit zur Prüfung) |
| 6 | Thread vorhanden, kein offener PR, Issue offen | **Braucht dich** (beendet ohne PR, fehlgeschlagen oder unklar) |
| 7 | Kein Thread | **Offen** |

Gegenprobe am 01.01.2027 mit den echten Daten: 34 erledigt, 11 offen, 1 in Arbeit (#181), 2 mit offenem PR
(#168, #169). Die Abfrage aller Quellen dauerte 1,8 s. Die „Braucht dich“-Fälle kamen dabei nicht vor.

Zeile 6 ist Absicht: Ein unbekannter T3-Status landet sichtbar bei „Braucht dich“ und verschwindet
nicht. Lässt sich T3 gar nicht abfragen, bleibt die Ticketliste stehen und der Agentenstatus heißt
„unbekannt“, nicht „Offen“. Sonst ließe sich ein laufendes Ticket scheinbar neu starten.

## 5. Zuweisen

| | **Mir zuweisen** | **An Agenten geben** |
|---|---|---|
| Bedeutung | Ich bin zuständig. Es startet nichts. | Ein T3-Thread beginnt sofort mit der Arbeit. |
| Technik | `gh issue edit <nr> --add-assignee @me` bzw. `--remove-assignee @me` | `t3auftrag umsetzen <projekt> <nr> <modell>` |
| Schreibrecht | Issues schreiben. Das vorhandene `gh`-Konto auf `dev` hat es. | T3-Zugriff auf `dev`. GitHub wird zum Start nur gelesen, der Agent pusht später und öffnet den PR. |
| Belegt einen Slot | Nein | Ja |
| Kosten | Keine | Modellverbrauch |
| Rückgängig | Jederzeit | Nicht wirklich: Der Thread hat schon gearbeitet |
| Bestätigung | Nein, mit „Rückgängig“ | Ja, mit Ticket und Modell |

**Empfehlung für v1: beides, aber als zwei Aktionen.** Ein gemeinsames „Zuweisen“ würde einen
harmlosen Vermerk mit einem kostenpflichtigen Start vermischen.

- **Keine Kopplung:** Wer ein Ticket an einen Agenten gibt, ändert den Assignee nicht. Ein T3-Agent
  ist kein GitHub-Konto. Dass er arbeitet, zeigt die Phase. Ein Label „agent“ wäre eine zweite
  Wahrheit und entfällt.
- **Andere Personen:** Zuweisbar ist heute nur ein Konto, deshalb genügt in v1 ein Schalter. Kommen
  Mitwirkende dazu, wird daraus eine Auswahl aus den zuweisbaren Konten.
- **Nebenwirkung:** Assignees sind im öffentlichen Repo für alle sichtbar.

### Verhalten beim 3-Slot-Limit

- Die Kopfzeile zeigt immer „2 von 3 Slots belegt“. Antippen nennt die Tickets und den Grund.
- Sind alle Slots belegt, ist „An Agenten geben“ gesperrt und erklärt warum. „Mir zuweisen“ geht weiter.
- Die App prüft nicht selbst. Der Helfer entscheidet beim Start unter seiner Dateisperre, denn Cody
  könnte gleichzeitig starten. Lehnt er ab, zeigt die App den frischen Stand.
- **Keine Warteschlange in v1.** Ein Start Stunden später, ohne erneute Bestätigung, wäre eine
  Überraschung. „Mir zuweisen“ reicht als Merkzettel.
- **PR-Beobachter belegen keinen Slot** (entschieden am 01.01.2027). Gemeint sind Threads im Status
  `waiting`, die keine Eingabe brauchen und nur noch auf ihren PR warten (`pendingBackgroundTasks`
  enthält ausschließlich `pull-request-watch:…`). Rückfragen und andere Wartegründe zählen weiter.
- **Folge:** Läuft ein Beobachter wegen roter CI oder eines Reviews wieder an, können kurzzeitig mehr als
  drei Threads aktiv sein. Die App zeigt dann etwa „4 von 3 Slots belegt“. Nichts wird abgebrochen, neue
  Starts bleiben gesperrt, bis wieder ein Slot frei ist.
- Die Regel gilt seit dem 01.01.2027 in `t3auftrag` und damit für App und Cody gleich.

## 6. Umfang

| Aktion | v1a | v1b | Später | Bestätigung |
|---|:-:|:-:|:-:|---|
| Tickets nach Phase sehen, Filter „Meine“ | ✅ | | | – |
| Slots, PR- und CI-Stand sehen | ✅ | | | – |
| Ticket, PR oder T3-Thread im Browser öffnen | ✅ | | | – |
| Mir zuweisen / Zuweisung entfernen | | ✅ | | Nein, „Rückgängig“ |
| An Agenten geben, Modell wählen | | ✅ | | **Ja** |
| Rückfrage beantworten, Nachricht senden | | ✅ | | Nein, Absenden genügt |
| Push bei „Braucht dich“ | | | ✅ | – |
| Ticket anlegen, neuer Anlauf, Thread abschließen | | | ✅ | Je Aktion |
| Stoppen | | | ✅ | **Ja**, braucht erst einen Weg in T3 |
| PR mergen | | ✅ | | **Ja**, nur bereite PRs (ein offener, kein Entwurf, CI grün, mergebar) per Squash |

Zum Startdialog gehören Ticketnummer, aktueller Titel, der Anfang des Textes, Modell und die
Empfehlung des Helfers. Der Text ist wichtig: Bei #181 selbst wurde die Beschreibung kurz nach dem
Anlegen mit fremdem Inhalt überschrieben. Der Agent liest, was beim Start dort steht.

## 7. Oberfläche

**Gruppierte Liste statt Spalten.** Ein Board mit vier Spalten zeigt auf dem Handy immer nur eine.
Die Liste beantwortet von oben nach unten: Was braucht mich, was läuft, was kann ich starten?

```
┌──────────────────────────────────┐   ┌──────────────────────────────────┐
│ ←  Tickets                    ⟳  │   │ ←  #169                       ↗  │
│ ● ● ○  2 von 3 Slots belegt    › │   │ Chat: Resume at first unread     │
│ [ Alle ]  [ Meine ]              │   │ PR offen · CI läuft              │
│                                  │   │                                  │
│ Braucht dich                   1 │   │ ●──────●──────●──────○           │
│  #172  Restore unsent drafts     │   │ Offen  Arbeit  PR   Erledigt     │
│        Rückfrage · vor 4 Min.    │   │                                  │
│ In Arbeit                      1 │   │ Zuständig   Niemand  [Mir zuw.]  │
│  #181  T3 Code control app       │   │ Agent       Opus                 │
│        Opus · seit 12 Min.       │   │ Pull Request  #182            ↗  │
│ PR offen                       1 │   │                                  │
│  #169  Resume at first unread    │   │ Letzte Nachricht des Agenten     │
│        PR #182 · CI läuft        │   │ „PR ist offen, CI läuft …“       │
│ Offen                         11 │   │                                  │
│  #184  Remove estimated cost     │   │ [ Nachricht an den Agenten    ➤ ]│
│        [ An Agenten geben ]      │   │ In T3 öffnen                  ↗  │
└──────────────────────────────────┘   └──────────────────────────────────┘
```

Die Inhalte sind Beispiele. „Erledigt“ ist eingeklappt und zeigt die letzten zehn Tickets.

- **Einbau:** `NavKey` in `NavigationKeys.kt` (Liste und Detail), ein `ScreenDefinition` in
  `ScreenRegistry.kt`. Navigation läuft über `NavigationController.navigateTo()`.
- **Gruppe `AUTOMATE`** neben Kanban, nicht `CONFIGURE`: Es ist eine Arbeitsansicht. Ob die App in
  `HomeAppsPinned` nach vorn kommt, entscheidet sich nach v1a.
- **Keine Konfigurationsseite in v1.** Projekte, Modelle und das Limit kommen vom Helfer. In der App
  gibt es nichts einzustellen, also auch nichts falsch einzustellen.
- **Zustände:** Laden, Fehler und Leer wie in `DESIGN.md`. Dazu drei eigene Fälle: Plugin fehlt,
  `dev` nicht erreichbar (letzter Stand mit Uhrzeit) und T3 aus (Tickets ja, Agentenstatus unbekannt).
- **Aktualisieren:** beim Öffnen, per Ziehen und alle 30 s, solange der Screen sichtbar ist. Keine
  Abfragen im Hintergrund.
- Phasen werden mit Text und Symbol gezeigt, nicht nur mit Farbe.

## 8. Schnittstelle und Sicherheit

Entwurf für das Plugin. Die Namen sind noch nicht verbindlich.

| Route unter `/api/plugins/homie-tickets` | Zweck | Helfer auf `dev` |
|---|---|---|
| `GET /overview?project=homie` | Tickets, Phasen, Slots, Modelle, Zeitstempel | neu: `uebersicht --json` |
| `GET /tickets/{project}/{nr}` | Detail und letzte Nachrichten | neu: `stand --json` |
| `PUT` / `DELETE /tickets/{project}/{nr}/assignee` | Mir zuweisen / entfernen | neu: `zuweisen`, `freigeben` |
| `POST /tickets/{project}/{nr}/start` | An Agenten geben | `umsetzen`, Ausgabe als JSON |
| `POST /tickets/{project}/{nr}/messages` | Antworten | `antwort` |

Fehler kommen als fester Code, etwa `slots_full`, `already_started`, `t3_unavailable` oder
`github_unavailable`. Die App übersetzt sie und wertet keinen Fehlertext aus.

- **Keine Zugangsdaten in der App.** GitHub-Anmeldung und T3-Zugang bleiben auf `dev`. Die App
  kennt nur ihre vorhandene Gateway-Anmeldung.
- **Der SSH-Schlüssel des Gateways darf nur den Helfer ausführen** (fester Befehl, kein Terminal,
  keine Weiterleitungen). Das ist vor v1a sicherzustellen und zu testen. Der Helfer unterstützt den
  Betrieb als festen Befehl bereits.
- **Eingaben eng prüfen:** Projekt und Modell aus festen Listen, Nummer nur als Zahl, freier Text nur
  über die Standardeingabe.
- **Ticket-Texte sind nicht vertrauenswürdig.** Im öffentlichen Repo kann jeder Issues schreiben, und
  ein Agent mit weitreichenden Rechten liest sie. Der Startdialog zeigt deshalb den Autor und warnt
  bei fremden Issues. Kein Start ohne Bestätigung.
- **Doppelte Starts:** Nach einem Timeout wird `start` nicht automatisch wiederholt, sondern der
  Stand neu geladen. Die Sperre und die Zuordnung im Helfer verhindern einen zweiten Thread. Eine
  Lücke bleibt: Bricht der Helfer zwischen Thread-Start und Speichern ab, fehlt die Zuordnung. Er
  sollte vor dem Start auch nach einem Thread mit dem Branch `t3/issue-<nr>` suchen.
- **Wer darf?** Jeder mit Zugang zum Gateway könnte Agenten starten. Solange nur Thomas Zugang hat,
  passt das. Vor weiteren Nutzern braucht das Plugin eine eigene Berechtigung.

Zum Vergleich: Bei direkter Anbindung (a) läge ein T3-Token auf dem Handy, das auch außerhalb der
Ticket-Regeln Threads starten kann.

## 9. Umsetzung in Schritten

Der Umfang ist relativ angegeben (S, M, L), keine Zeitschätzung.

| # | Schritt | Ort | Umfang | Fertig, wenn |
|---|---|---|:-:|---|
| 1 | SSH-Zugang auf den Helfer beschränken | `dev` | S | Jeder andere Befehl wird abgelehnt |
| 2 | `uebersicht --json` und `stand --json` mit Phasen und einer Sammelabfrage | `dev` | M | Phasentabelle durch Tests abgedeckt, Antwort unter 3 s |
| 3 | Plugin mit den beiden Leserouten, kurzer Zwischenspeicher | Gateway | M | Antwort auch bei ausgeschaltetem `dev` eindeutig |
| 4 | **v1a:** Liste, Detail, Zustände | Homie | L | Auf dem Gerät geprüft |
| 5 | Schreibbefehle mit Fehlercodes, Schutz vor doppeltem Start | `dev`, Gateway | M | Gleichzeitiger Start ergibt genau einen Thread |
| 6 | **v1b:** Mir zuweisen, An Agenten geben, Antworten | Homie | M | Slots voll, Timeout und Ablehnung getestet |
| 7 | Push bei „Braucht dich“ über den Mobile Connector | Gateway, Homie | M | Nach v1, siehe `docs/specs/push-notifications.md` |

Die vorhandenen Textbefehle von `t3auftrag` bleiben unverändert, damit Cody weiter funktioniert.
Nach v1a lohnt sich ein Halt: Reicht die Übersicht im Alltag, oder fehlt etwas anderes als gedacht?

## 10. Nutzung durch andere

Weitergeführt in [Tickets-App für beliebige Repos](t3-tickets-any-repo.md) (Issue #200).

v1 ist für Thomas' Aufbau gedacht. Damit andere die App nutzen können, gelten diese Voraussetzungen:

| Wo | Voraussetzung |
|---|---|
| Hermes-Host | Selbst gehostetes Hermes mit dem Plugin `homie-tickets` |
| Hermes-Host | Privater SSH-Schlüssel, lesbar nur für das Konto, unter dem Hermes läuft, und der geprüfte Host-Schlüssel des Entwicklungsservers |
| Entwicklungsserver | Öffentlicher Teil dieses Schlüssels in `~/.ssh/authorized_keys`, beschränkt auf den Helfer |
| Entwicklungsserver | Unter **demselben Benutzer**: laufender T3-Code-Server, angemeldete Modell-Anbieter, `gh` mit Anmeldung, der Helfer |
| Homie | Nichts außer der vorhandenen Gateway-Anmeldung |

Der private Schlüssel verlässt den Hermes-Host nie. Er wird eigens hierfür erzeugt und weder in Homie
noch im Chat eingegeben. Im Plugin stehen nur Host, Benutzer und der Pfad zum Schlüssel. Auf dem
Entwicklungsserver sieht der Eintrag so aus:

```
restrict,command="/home/<user>/.local/bin/t3auftrag" ssh-ed25519 <öffentlicher Schlüssel> homie-tickets
```

- **T3 Connect ist nicht nötig.** Gebraucht wird T3 Code. T3 Connect ist dessen optionaler
  Fernzugriff. Der Helfer läuft auf demselben Rechner wie T3 und spricht es lokal an.
- **SSH entfällt**, wenn Hermes und T3 unter demselben Benutzer auf einem Rechner laufen. Das Plugin
  sollte den Helfer dann direkt starten können.
- **Der Helfer muss verteilbar werden.** `t3auftrag` ist heute ein privates Skript mit festem Projekt,
  festen Modellen und deutschen Texten. Nötig sind eine Konfigurationsdatei, ein Platz im Repo und eine
  Prüfung der Voraussetzungen (`check`), deren Ergebnis die App anzeigt.

### Gibt es ein Standardprotokoll?

Teilweise. T3 Code bietet unter `/mcp` einen Server für **MCP**, einen offenen Standard, mit
OAuth-Anmeldung und den Rechten `orchestration:read` und `orchestration:operate`. Das eigene
HTTP/WebSocket-Protokoll der T3-Clients ist dagegen T3-spezifisch.

MCP könnte SSH später ersetzen, wenn der Entwicklungsserver für Hermes erreichbar ist. Es ersetzt aber
nicht den Helfer: Slot-Limit, Ticket-Zuordnung und der Assignee kommen nicht aus T3. Auch sind die
MCP-Rechte breiter als der feste Befehl. Deshalb bleibt v1 bei SSH. Die Plugin-Routen hängen nicht vom
Transport ab, ein Wechsel ließe Homie unverändert.

## 11. Offene Entscheidungen für Thomas

| # | Frage | Empfehlung |
|---|---|---|
| 1 | Anbindung über das Gateway statt direkt? | **Entschieden: Ja**, per SSH zum Helfer (Thomas, 01.01.2027) |
| 2 | v1 mit beiden Zuweisungsarten, als getrennte Aktionen? | Ja |
| 3 | Startansicht „Alle offenen“, weil noch nichts zugewiesen ist? | Ja, „Meine“ als Filter |
| 4 | Sollen Threads, die nur ihren PR beobachten, einen Slot belegen? | **Entschieden: Nein** (Thomas, 01.01.2027) |
| 5 | Nur das Projekt `homie` in v1? | Ja, die Schnittstelle trägt das Projekt schon mit |
| 6 | Name der App: „Tickets“? | Ja, „T3“ beschreibt die Technik und nicht den Zweck |

Nach der Freigabe entstehen für die Schritte 1 bis 6 eigene Issues.
