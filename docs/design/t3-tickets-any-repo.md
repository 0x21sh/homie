# Tickets-App für beliebige Repos (Issue #200)

Status: **Empfehlungen freigegeben am 02.01.2027** · Stand: 02.01.2027 · Owner: Thomas (0x21)

Ergebnis der Recherche, ohne Code. Baut auf dem [Strategiepapier](t3-ticket-app.md) auf. Umgesetzt wird
in eigenen Folge-Issues (Abschnitt 12).

## 1. Empfehlung in Kürze

1. **Projektliste:** Sie kommt aus T3 Code. Wer ein Repo in T3 als Projekt anlegt, sieht es in der App.
2. **Anbindung:** Der Helfer bleibt, wird aber allgemein und kommt ins Homie-Repo. Das Plugin startet ihn
   **direkt**, wenn Hermes und T3 auf demselben Rechner laufen, sonst wie heute über SSH.
3. **MCP ersetzt den Helfer noch nicht.** Externe Clients bekommen dort keinen PR- und CI-Stand, können keine
   Zuweisung ändern und müssen sich alle 30 Tage neu anmelden.
4. **Anzeigen ist automatisch, Starten nicht.** Agentenstarts sind für jedes neue Repo aus, bis der Besitzer
   sie auf dem T3-Rechner mit einem Befehl freigibt. Laufen Hermes und T3 als derselbe Benutzer, schützt das vor
   Versehen, nicht vor einem Bot mit Terminal (Abschnitt 8).
5. **Bedienung:** Projektauswahl in der Kopfzeile mit gemerkter letzter Auswahl. Bei einem Repo entfällt sie.
6. **Slots:** ein gemeinsames Limit für alle Repos.
7. **Hermes-Profile:** Die App fragt die Ticket-Routen ohne Profil ab. Eine Installation genügt dann für alle Profile.

## 2. Wie geprüft wurde

Geprüft mit T3 Code v0.1.18, `gh` 2.46 und Hermes auf Commit
[`24a63fc`](https://github.com/NousResearch/hermes-agent/tree/24a63fc31eb841de307e15fbc9b0820701b4424c).

| Kürzel | Bedeutung |
|---|---|
| **[M]** | Am laufenden System gemessen oder ausprobiert |
| **[Q]** | Im Quelltext oder in der Dokumentation der genannten Version gelesen, nicht ausprobiert |

Das Verhalten von Plugins und Profilen wurde mit dem heutigen Plugin 1.1.0 und der echten Dashboard-App dieses
Hermes-Stands geprüft, in einem Wegwerf-Ordner mit mehreren Profilen.

Nicht ausprobiert: die MCP-Anmeldung von Hermes an T3, eine Installation auf einem fremden System und ein Fork
mit mehreren Remotes in T3.

## 3. Woher kommt die Projektliste?

| | **(a) Projekte aus T3 Code** | (b) Repos des GitHub-Kontos | (c) Auswahl in der App |
|---|---|---|---|
| Neues Repo | In T3 anlegen, fertig | Erscheint von selbst | Zusätzlich in der App eintragen |
| Ordner auf dem Rechner | Bekannt | Fehlt, ohne ihn kann T3 nicht starten | Muss jemand eintippen |
| GitHub-Repo | T3 liest es aus dem Git-Remote | Bekannt | Muss jemand eintippen |
| Menge | Nur Repos, an denen hier gearbeitet wird | Alles, auch Altes und Fremdes | Klein |
| Doppelte Pflege | Nein | Nein, aber Zuordnung zum Ordner nötig | Ja |

**Empfehlung: (a).** Nur T3 kennt Ordner und Repo zusammen. Aus (c) bleibt die gemerkte Auswahl, aus (b) werden
nur Eigenschaften abgefragt (Abschnitt 7).

Belege:

- T3 liefert je Projekt `repositoryIdentity` mit `provider`, `owner`, `name` und `remoteName`. Ein Projekt ohne
  Git-Repo hat dort `null`. **[M]**
- **Die CLI hat kein `t3 project list`**, nur `add`, `remove` und `rename`. **[M]** Die Bitte um mehr
  Projektbefehle wurde in die Diskussionen verschoben
  ([#33851](https://github.com/pingdotgg/t3code/issues/33851)).
- Es geht trotzdem ohne Bastelei: `t3 auth session issue --scope orchestration:read --ttl 1m` stellt lokal ein
  Token nur zum Lesen aus. `GET /api/orchestration/shell` liefert damit alle Projekte **und** alle Threads samt
  Branch. Das Token kostete 0,4 s, die Abfrage 0,03 s. Nach dem Widerruf kam 401. **[M]**

**Risiko:** Diese HTTP-Schnittstelle ist für T3s eigene Clients gedacht. Sie verlangt den Header
`x-t3-orchestration-protocol: 2`, ohne ihn kam 400. **[M]** Ändert T3 die Version, fällt die Projektliste aus. Der
Helfer meldet dann „T3-Version nicht unterstützt“ statt einer leeren Liste. Freigegebene Projekte stehen mit Ordner
und Repo in seiner Konfiguration und laufen weiter, denn Starten und Antworten nutzen `t3 thread`.

## 4. Welche Anbindung ist am universellsten?

| | (A) Heute: Plugin, SSH, privater Helfer | **(B) Plugin mit allgemeinem Helfer** | (C) Plugin über T3s MCP | (D) App direkt an T3 |
|---|---|---|---|---|
| Projekte | Fest eingetragen | Aus T3 | Aus T3 | Aus T3 |
| Tickets lesen | Ja | Ja | Ja, auch andere Anbieter | Ja |
| PR- und CI-Stand | Ja, über `gh` | Ja, über `gh` | **Nein** für externe Clients | Nur über T3s internes Protokoll |
| Mir zuweisen | Ja | Ja | **Nein**, nur beim Anlegen | Nur über T3s internes Protokoll |
| Starten, Antworten | Ja | Ja | Ja | Ja |
| Anmeldung | SSH-Schlüssel | Keine (ein Rechner) oder SSH-Schlüssel | Browser, **alle 30 Tage neu** | Zweites Token auf dem Handy |
| Rechte | Nur die Befehle des Helfers | Nur die Befehle des Helfers | Alle Projekte und Threads | Alle Projekte und Threads |
| Ein Rechner | SSH zu sich selbst | **Direkter Aufruf** | `localhost` reicht | LAN nötig |
| Zwei Rechner | SSH | SSH | HTTPS, T3 Connect oder SSH-Tunnel | LAN oder T3 Connect |
| Für andere nutzbar | Nein | Ja | Ja, mit Lücken | Ja, aber hoher Aufwand |

**Empfehlung: (B).** Sie ändert am wenigsten, behält alle heutigen Funktionen und spart auf einem einzelnen Rechner
SSH ganz. (D) ist schon im Strategiepapier verworfen, daran hat sich nichts geändert.

### Was MCP kann und was fehlt

MCP wäre der Standardweg und ist näher dran als gedacht:

- T3 bietet `/mcp` mit OAuth und den Rechten `orchestration:read` und `orchestration:operate`. **[M]**
- `t3_project_list`, `list_issues`, `read_issue`, `t3_thread_launch` und `t3_thread_send` decken den Kern ab.
  Issues kommen mit Autor, Labels und Zuständigen. **[M]** für die lesenden Werkzeuge, **[Q]** für externe Clients
- Hermes-Plugins dürfen MCP-Server aufrufen, wenn der Betreiber sie in `mcp_allowlist` einträgt
  ([`services.mcp.call`](https://github.com/NousResearch/hermes-agent/blob/24a63fc31eb841de307e15fbc9b0820701b4424c/apps/docs/content/en/developer-guide/plugins/sdk/services.md)).
  **[Q]**

Dagegen sprechen heute:

1. **PR und CI fehlen.** `pull_request_list` und `pull_request_read` verlangen einen T3-Thread als Aufrufer. Ohne CI
   entfallen „CI rot“ und „bereit zur Prüfung“. **[Q]**
2. **Keine Zuweisung bestehender Issues.** Es gibt nur `assignees` beim Anlegen. **[Q]** GitHubs eigener
   [MCP-Server](https://github.com/github/github-mcp-server) könnte es (`issue_write`, `get_me`), wäre aber eine
   zweite Anmeldung.
3. **Anmeldung läuft nach 30 Tagen ab** und lässt sich nicht erneuern
   ([Doku](https://github.com/pingdotgg/t3code/blob/v0.1.18/docs/user/outside-agents.md)). Der Server meldet nur
   `authorization_code` als Verfahren. **[M]** Der Wunsch nach Refresh-Token und Rechten je Projekt ist im Tracker
   geschlossen ([#37422](https://github.com/pingdotgg/t3code/issues/37422)).
4. **Zu breite Rechte.** Wer starten darf, darf es in allen Projekten. Ist T3 in Hermes als MCP-Server
   eingetragen, bekommt außerdem jeder Bot dessen Werkzeuge, sofern man sie nicht filtert. **[Q]**

**MCP wieder prüfen**, wenn T3 Refresh-Token und PR-Werkzeuge für externe Clients anbietet. Dann wird es ein weiterer
Transport hinter denselben Plugin-Routen. Homie merkt davon nichts.

### Hermes und T3 auf einem Rechner

Das Plugin bekommt die Einstellung `mode: local` oder `mode: ssh`. Bei `local` startet es den Helfer als
Unterprozess mit fester Argumentliste, ohne Shell. Voraussetzung ist derselbe Benutzer. Läuft Hermes im Container oder
unter einem anderen Benutzer, bleibt es bei SSH, notfalls zum selben Rechner.

Der Preis: Bei `local` trennt kein SSH-Schlüssel mehr Hermes vom Helfer. Da beide derselbe Benutzer sind, kann Hermes
T3 und `gh` ohnehin aufrufen. Was das für die Freigabe heißt, steht in Abschnitt 8.

## 5. Wie lösen andere das?

| Produkt | Repo-Auswahl | Wer darf starten? | Einrichtung |
|---|---|---|---|
| [GitHub Copilot](https://docs.github.com/en/copilot/concepts/agents/cloud-agent/risks-and-mitigations) (auch in GitHub Mobile) | Ergibt sich aus dem Issue | Nur Nutzer mit Schreibrecht. Kommentare anderer sieht der Agent nicht. | Organisation schaltet [alle, ausgewählte oder keine Repos](https://docs.github.com/en/copilot/how-tos/administer-copilot/manage-for-organization/add-copilot-cloud-agent) frei |
| [Linear Code](https://linear.app/docs/linear-cloud-coding-agent) | Eine Umgebung je Haupt-Repo | Umgebung anlegen und pushen nur mit Schreibrecht | GitHub-Anbindung, dann Umgebung anlegen |
| [Cursor in Linear](https://cursor.com/docs/integrations/linear) | Angabe im Issue, dann Label am Issue, Label am Projekt, zuletzt Standard-Repo | Verknüpftes Konto | Anbieter verbinden, Standard-Repo wählen |
| [Claude Code im Web](https://code.claude.com/docs/en/claude-code-on-the-web) | Repo-Auswahl vor dem Start | Wer das GitHub-Konto verbunden hat | GitHub-App je Repo oder Token der `gh`-CLI |

Übernehmen:

- **Erst verbinden, dann je Repo freischalten.** Copilot und Linear trennen Zugriff und Erlaubnis für den Agenten.
- **Schreibrecht als Maßstab für Vertrauen**, nicht der Name eines Kontos.
- **Vorhandene `gh`-Anmeldung nutzen**, wie `/web-setup` bei Claude Code.

Nicht übernehmen: das Repo aus Labels oder dem Issue-Text ableiten. Bei uns gehört jedes Ticket schon zu einem Repo.

## 6. Bedienung

| | **Projektwechsel** | Gemeinsame Liste |
|---|---|---|
| Übersicht | Ein Repo, klare Phasen | Alles, aber Nummern doppelt (`#12` in zwei Repos) |
| Ausfall eines Repos | Betrifft nur dieses | Liste teilweise unvollständig |
| Ladezeit | Wie heute, 0,9 s **[M]** | Wächst mit jedem Repo |
| Passt zu Version 1 | Ja | Neue Antwortform nötig |

**Empfehlung: Projektwechsel.** Damit in anderen Repos nichts untergeht, zeigt die Auswahl je Projekt die Zahl der
Tickets unter „Braucht dich“. Eine gemeinsame Liste kann später folgen.

```
┌──────────────────────────────────┐   ┌──────────────────────────────────┐
│ ←  Tickets                    ⟳  │   │ Projekt wählen                   │
│ homie ▾                          │   │ ✓ homie            1 braucht dich│
│ ● ● ○  2 von 3 Slots belegt    › │ → │   webshop                        │
│ [ Alle ]  [ Meine ]              │   │   notizen          Nur ansehen   │
│ …                                │   │ Nicht nutzbar                    │
│                                  │   │   skripte          Kein Git-Repo │
└──────────────────────────────────┘   └──────────────────────────────────┘
```

- **Ein nutzbares Repo:** keine Auswahl, der Projektname steht als Text da. Die App sieht dann aus wie heute.
- **Letzte Auswahl:** merkt sich das Gerät je Verbindungsprofil. Gibt es das Projekt nicht mehr, gilt das erste
  nutzbare.
- **Kein nutzbares Repo:** Leerzustand mit dem nächsten Schritt aus Abschnitt 9.
- **„Nur ansehen“:** Der Startknopf ist gesperrt und nennt den Befehl zur Freigabe.
- Die Auswahl wird ein Bottom Sheet nach `DESIGN.md`.

Die Zahl „Braucht dich“ kommt für alle Projekte aus einer Sammelabfrage. Eine GraphQL-Anfrage über zwei Repos mit
Issues, CI, Rechten und eigenem Konto dauerte 0,75 s und kostete einen von 5.000 Punkten pro Stunde. **[M]**

## 7. Was wird ermittelt statt eingetragen?

| Angabe | Quelle | Verhalten |
|---|---|---|
| Standard-Branch | GitHub `defaultBranchRef` **[M]** | Basis ist `origin/<branch>`. Nicht aus `origin/HEAD` lesen, das kann lokal veralten. |
| Eigenes Konto | GitHub `viewer.login` **[M]** | Ersetzt `TICKETS_OWNER`, kommt mit der Übersicht |
| Fremder Autor | GitHub `authorAssociation` **[M]** | Vertraut sind `OWNER`, `MEMBER`, `COLLABORATOR`. Alle anderen bekommen die Warnung, auch `CONTRIBUTOR`. |
| Eigene Rechte | GitHub `viewerPermission` **[M]** | Bei `READ` oder `TRIAGE` kein Start, der Agent könnte nicht pushen. Zuweisen ab `TRIAGE`. |
| Repo ohne Issues | GitHub `hasIssuesEnabled` **[M]** | „Nicht nutzbar: Issues sind aus“ statt Fehler. `gh issue list` bricht dort ab. **[M]** |
| Archiviertes Repo | GitHub `isArchived` **[M]** | Nur ansehen |
| Modelle | Konfiguration des Helfers | Siehe unten |
| Auftragstext | Vorlage des Helfers | Englisch, mit dem Satz „Antworte in der Sprache des Issues“. Eigene Vorlage je Installation möglich, Thomas behält so den deutschen Text. |

**Modelle** lassen sich lokal nicht automatisch auflisten: Die CLI hat dafür keinen Befehl, nur das MCP-Werkzeug
`orchestrator_capabilities`. **[M]** Die Liste bleibt deshalb in der Konfiguration. Ohne Eintrag bietet die App nur
„Standard des Projekts“ an, der Helfer lässt `--model` dann weg. Hat das Projekt keinen Standard, kommt ein eigener
Fehler mit Hinweis.

**Forks mit mehreren Remotes** sind eine Falle. T3 nimmt die Wahl von `gh repo set-default`, sonst `upstream`, erst dann
`origin` ([Quelltext](https://github.com/pingdotgg/t3code/blob/v0.1.18/apps/server/src/project/RepositoryIdentityResolver.ts)).
**[Q]** Homie ist selbst ein Fork: Ein zusätzliches Remote `upstream` würde die Tickets plötzlich aus dem Original
holen. Deshalb gilt:

- Weichen `upstream` und `origin` voneinander ab, startet nichts, bis der Besitzer bei der Freigabe ein Repo nennt.
- Die Freigabe gilt für genau ein Repo. Meldet T3 später ein anderes, ist sie ungültig und die App sagt warum.

**Andere Anbieter als GitHub** erscheinen als „Noch nicht unterstützt“. T3 selbst kann auch GitLab, Forgejo, Linear und
weitere ([Doku](https://github.com/pingdotgg/t3code/blob/v0.1.18/docs/user/source-control.md)). Der Weg dorthin wäre
später MCP, nicht ein zweites Werkzeug neben `gh`.

**Projekte mit mehreren Repos** haben in T3 keine eindeutige Zuordnung, wenn der Projektordner selbst kein Git-Repo ist.
Sie gelten vorerst als nicht nutzbar.

## 8. Sicherheit und Slots

### Anzeigen und Starten getrennt

| | Anzeigen | Zuweisen | Starten und Antworten |
|---|---|---|---|
| Voreinstellung | An für T3-Projekte mit GitHub-Repo | Wie Anzeigen | **Aus** |
| Wer schaltet? | Besitzer, kann Projekte ausblenden | – | Besitzer |
| Wo? | T3-Rechner | – | T3-Rechner |
| Wie? | `homie-tickets hide <projekt>` | – | `homie-tickets allow <projekt>` |

**Warum nicht in der App?** Jeder mit Zugang zum Dashboard kann dessen Routen aufrufen. Könnte er dort auch freigeben,
wäre die Freigabe keine Grenze mehr. Der SSH-Zugang erlaubt `allow` und `hide` ebenfalls nicht. Der Befehl ist nur
einmal je Repo nötig, und die App zeigt ihn zum Kopieren.

**Wie hart ist diese Grenze?** Das hängt vom Aufbau ab:

| Aufbau | Was ein Bot mit Terminal auf dem Hermes-Rechner kann | Die Freigabe ist |
|---|---|---|
| `mode: local`, derselbe Benutzer | `allow` selbst ausführen, die Konfiguration ändern oder `t3 thread start` direkt aufrufen | **Keine harte Grenze**, nur Schutz vor Versehen und vor Aufrufen über das Dashboard |
| `mode: ssh`, anderer Rechner oder anderer Benutzer | Mit dem Schlüssel des Plugins freigegebene Repos starten, aber nichts freigeben | Eine Grenze, solange dieser Benutzer keinen anderen Zugang zum T3-Konto hat |

Eine Rückfrage im Terminal ändert daran bei `mode: local` nichts, ein Bot kann sie selbst beantworten. Wer Bots mit
Terminal betreibt und eine harte Grenze braucht, lässt Hermes unter einem eigenen Benutzer laufen und nutzt
`mode: ssh`, auch auf demselben Rechner. `setup` und die Anleitung sagen das bei der Wahl von `local` ausdrücklich.

`allow` zeigt vor dem Bestätigen Ordner, Repo, Sichtbarkeit und Basis-Branch. Bei öffentlichen Repos steht dabei,
dass jeder dort Issues schreiben kann.

### Öffentliche Repos

Ein Agent liest das Issue selbst und folgt womöglich fremdem Text. Zusätzlich zur Bestätigung in der App gilt:

1. **Fremder Autor:** Die App verlangt eine zweite, ausdrückliche Bestätigung. Der Helfer prüft den Autor selbst und
   lehnt ohne sie ab.
2. **Geänderter Text:** Die App schickt mit, welchen Stand (`updatedAt`) sie gezeigt hat. Hat sich das Issue seitdem
   geändert, lehnt der Helfer ab und die App lädt neu. Bei #181 wurde der Text kurz nach dem Anlegen überschrieben.
3. **Fremde Kommentare:** Der Auftragstext sagt, dass nur das Issue und Kommentare von Mitwirkenden mit Schreibrecht
   gelten. Das ist eine Bitte an das Modell und **keine technische Grenze**.

Rest-Risiko: Zwischen Start und Lesen kann sich der Text noch ändern. Wer das ausschließen will, lässt den Helfer den
geprüften Text in den Auftrag kopieren. Die Rechte des Agenten bestimmt weiter T3 über den Modus des Projekts.

### Slot-Limit

**Ein Limit für alle Repos zusammen**, voreingestellt auf 3. Knapp sind Rechner, Modellkontingent und Aufmerksamkeit,
und die teilen sich alle Repos. Ein Limit je Repo würde bei fünf Repos bis zu 15 Agenten erlauben. Die Kopfzeile zeigt
deshalb in jedem Projekt dieselben Slots und nennt das Repo dazu. Eine zusätzliche Obergrenze je Repo ist möglich,
aber nicht nötig. Wie heute zählen nur Aufträge aus der Tickets-App und dem Helfer, nicht jeder T3-Thread.

## 9. Abläufe

Befehle und Pfade sind Entwürfe.

### Neues Repo hinzufügen

Voraussetzung: Die App ist eingerichtet.

1. Repo in T3 als Projekt anlegen, über „Add Project“ oder `t3 project add <ordner>`. Liegt es dort schon, entfällt
   der Schritt.
2. In Homie „Tickets“ öffnen und das Projekt wählen. Tickets sind sofort sichtbar, Starten ist gesperrt.
3. Auf dem T3-Rechner `homie-tickets allow <projekt>` ausführen und bestätigen. Nur nötig, wenn Agenten starten sollen.
4. In Homie aktualisieren. „An Agenten geben“ ist frei.

Keine Codeänderung, keine neue App-Version, kein Neustart. Fehlt etwas, steht der Grund beim Projekt.

### Hermes-Profile

Homie hängt an alle Plugin-Anfragen `?profile=<aktives Profil>` an. Heute muss das Plugin deshalb in jedem Profil
eingerichtet sein. Beobachtet wurde, ohne echten T3-Rechner und daher nur bis zum SSH-Aufruf: **[M]**

| Profil | Antwort der Ticket-Routen |
|---|---|
| Startprofil, Plugin eingerichtet | Plugin ruft den Helfer auf, mit und ohne `?profile=` |
| Weiteres Profil ohne eigene Einrichtung | 404 |
| Weiteres Profil, Plugin nur aktiviert | Plugin antwortet, meldet aber „nicht konfiguriert“ |
| Weiteres Profil, aktiviert und mit Einstellungen | Plugin ruft den Helfer auf, auch **ohne eigene Kopie** |

Anders als die Plugin-Anleitung sagt, findet dieser Hermes-Stand die Kopie im Hauptordner auch für andere Profile.
Aktivierung und Einstellungen bleiben aber je Profil nötig. „Startprofil“ ist das Profil, mit dem der Hermes-Prozess
gestartet wurde.

| | (a) `setup` richtet alle Profile ein | (b) Ein Plugin für alle Profile | **(c) App fragt ohne Profil** |
|---|---|---|---|
| Kopien | Eine je Profil oder gemeinsam | Eine | Eine |
| Aktivieren und einstellen | Je Profil, macht `setup` | Je Profil, Hermes verlangt es so | Einmal, im Startprofil |
| Neues Profil | 404, bis `setup` erneut läuft | 404, bis es aktiviert ist | Funktioniert sofort |
| Aktualisieren | Mehrere Stände möglich | Ein Stand | Ein Stand |
| Laufende Instanzen | Eine je Profil, jede mit eigenem Zwischenspeicher | Ebenso | Eine |
| Aufwand | Mittel, dauerhaft | Änderung in Hermes nötig | Klein, eine Ausnahme in der App |

**Empfehlung: (c).** T3, seine Projekte und die Slots gehören zum Rechner, nicht zu einem Hermes-Profil. Ohne Angabe
antwortet das Startprofil, auch beim Starten eines Agenten. **[M]** In der App genügt eine Ausnahme für
`/api/plugins/homie-tickets` im `ProfileScopeInterceptor`. Andere Plugins wie Kanban behalten ihr Profil.

Folgen:

- Alle Profile zeigen dieselben Tickets. Das Plugin in einem einzelnen Profil abzuschalten, blendet sie nicht aus.
- Die letzte Projektauswahl gilt je Verbindungsprofil, nicht je Hermes-Profil.
- Läuft für ein Profil ein eigener Hermes-Prozess mit eigener Adresse, ist es dort das Startprofil und braucht
  eine eigene Einrichtung.
- Alte App-Versionen schicken das Profil weiter mit. Vorhandene Einrichtungen in weiteren Profilen bleiben deshalb, bis
  die neue App verteilt ist.

### Den richtigen Prozess neu starten

Neu gestartet werden muss **der Prozess, mit dem die App spricht**, also der hinter der Adresse in Homie. Das kann der
Gateway-Dienst sein, auch wenn zusätzlich ein Dashboard läuft, denn beide stellen dieselben Routen bereit
([Quelltext](https://github.com/NousResearch/hermes-agent/blob/24a63fc31eb841de307e15fbc9b0820701b4424c/gateway/run_api.py)).
**[Q]** Ein Neustart des anderen Prozesses ändert nichts.

| Die App spricht mit | Neustart |
|---|---|
| Gateway-Dienst | `hermes gateway restart`, unterbricht kurz auch Chats und Bots |
| Eigenem Dashboard | Den Dienst oder das Terminal, in dem `hermes dashboard` läuft |

Das gilt beim **Einrichten und bei jedem Aktualisieren**:

- **Einrichten:** `hermes plugins enable` ändert nur die Konfiguration. Auf einem laufenden Gateway hat das allein nicht
  gereicht (Erfahrung von Thomas). Der geprüfte Hermes-Stand hängte ein neues Plugin zwar bei der ersten Anfrage selbst
  ein **[M]**, darauf verlässt sich die Anleitung aber nicht.
- **Aktualisieren:** Nach dem Ersetzen der Dateien lief im Prozess weiter der **alte** Code, ohne Fehlermeldung. **[M]**

**Veraltete Version erkennen:** Das Plugin merkt sich beim Laden seine Version und meldet sie in `GET /projects` als
`runningVersion`. Daneben steht `installedVersion`, bei jeder Anfrage frisch aus `plugin.yaml` gelesen, und
`helperVersion`. Die App zeigt sie in der Prüfliste:

| Befund | Anzeige in der App |
|---|---|
| `runningVersion` ungleich `installedVersion` | „Aktualisiert, aber noch nicht neu gestartet“. Ob Gateway oder Dashboard, kann das Plugin bei Hermes abfragen (`ProcessRole`) **[Q]** |
| `runningVersion` älter als von der App verlangt | „Plugin aktualisieren“ |
| Helfer passt nicht zum Plugin | „Helfer aktualisieren“ |
| `GET /projects` gibt 404, `overview` antwortet | Plugin aus der Zeit vor `GET /projects`: „Plugin aktualisieren und neu starten“ |
| Beide geben 404 | „Plugin fehlt, ist nicht aktiviert oder der falsche Prozess wurde neu gestartet“ |

`check` im Terminal ist ein eigener Prozess. Es sieht nur die installierte Version und sagt das auch. Die laufende
Version kennt nur die App, weil sie den richtigen Prozess fragt.

### Ersteinrichtung heute

Für Fremde ist sie **nicht möglich**, weil der Helfer privat ist und das Projekt `homie` in Helfer, Plugin und App fest
steht. Mit dem Helfer wären es diese Schritte aus der
[Plugin-Anleitung](../../scripts/homie-tickets/README.md):

| Heutiger Schritt | Künftig |
|---|---|
| T3 Code einrichten, Anbieter anmelden | Bleibt, `check` prüft es |
| `gh` anmelden | Bleibt, `check` prüft Konto und Rechte |
| Helfer besorgen und anpassen | Kommt mit dem Plugin, nichts anzupassen |
| SSH-Schlüssel erzeugen | Entfällt auf einem Rechner, sonst macht es `setup` |
| Zeile in `authorized_keys` eintragen | Entfällt auf einem Rechner, sonst gibt `setup` die Zeile aus |
| Host-Schlüssel abgleichen | Entfällt auf einem Rechner, sonst **bleibt er von Hand** |
| Plugin aus einem Checkout kopieren | Ein Befehl: `hermes plugins install` kann Unterordner **[Q]** |
| Vier Einstellungen setzen | Entfällt auf einem Rechner, sonst macht es `setup` |
| Für jedes weitere Hermes-Profil wiederholen | Entfällt, die App fragt ohne Profil |
| Dashboard neu starten | Bleibt, gemeint ist der Prozess, mit dem die App spricht. Die App zeigt, ob es gewirkt hat |
| Routen mit `curl` testen | Die App zeigt das Ergebnis von `check` |

### Fremder Nutzer richtet alles ein

**Ein Rechner, ein Benutzer:**

1. T3 Code läuft, mindestens ein Modell-Anbieter und `gh` sind angemeldet, das Repo ist ein T3-Projekt.
2. `hermes plugins install 0x21sh/homie/scripts/homie-tickets/plugin --enable`
   Nur einmal, im Startprofil, nicht je Hermes-Profil.
3. Den Prozess neu starten, mit dem Homie spricht: `hermes gateway restart` oder das eigene Dashboard.
4. Homie mit dem Gateway verbinden und „Tickets“ öffnen. Die App zeigt die Tickets oder eine Prüfliste mit der
   laufenden Plugin-Version.
5. `homie-tickets allow <projekt>`, wenn Agenten starten sollen.

**Aktualisieren:** `hermes plugins update homie-tickets`, denselben Prozess neu starten, in der App die laufende Version
prüfen. Bei zwei Rechnern auch die Datei des Helfers ersetzen.

**Zwei Rechner:** nach Schritt 2 zusätzlich

1. Helfer auf den T3-Rechner legen: eine Datei aus dem Homie-Release, mit Prüfsumme.
2. Auf dem Gateway `setup` ausführen. Es erzeugt den Schlüssel, zeigt die Zeile für `authorized_keys` und den
   Fingerabdruck des T3-Rechners.
3. Zeile auf dem T3-Rechner eintragen und den Fingerabdruck vergleichen. Das bleibt Handarbeit, sonst prüft niemand,
   ob es der richtige Rechner ist.

`check` prüft in dieser Reihenfolge und nennt beim ersten Fehler den nächsten Schritt: Helfer erreichbar, Version passt
zum installierten Plugin, T3 läuft und wird unterstützt, `gh` angemeldet, mindestens ein nutzbares Projekt, Modell
wählbar. Die Ausgabe enthält keine Token und keine Pfade.

## 10. Übergang: nichts geht kaputt

- **Version 1 bleibt.** Alle Routen und Felder gelten weiter, Neues kommt nur dazu. Die App ignoriert unbekannte
  Felder schon heute.
- **Neu im Plugin:** `GET /projects` mit Schlüssel, Name, Repo, Rechten, „darf starten“, Grund und den Versionen. Die Übersicht bekommt
  dazu `viewer`, `repository` und je Ticket `authorTrusted`.
- **Projektschlüssel:** Neue Projekte nutzen die T3-Projekt-ID. `homie` bleibt als Alias in der Konfiguration, so
  funktionieren alte App-Versionen und die Befehle von Cody weiter.
- **Bestehende Aufträge:** `homie#<nr>` in der Zustandsdatei bleibt lesbar. Neue Einträge nutzen
  `github.com/<owner>/<repo>#<nr>`, damit ein umbenanntes T3-Projekt keinen Auftrag verliert.
- **Erste Konfiguration:** Der Umzug übernimmt `homie` als freigegeben, mit den heutigen Modellen, dem Limit 3 und dem
  deutschen Text.
- **Prüfungen für fremde und geänderte Issues:** Für neue Projekte von Anfang an Pflicht. Für `homie` erst, wenn die neue
  App verteilt ist, denn alte Versionen schicken die Angaben nicht mit.

| App | Plugin | Ergebnis |
|---|---|---|
| alt | alt | Wie heute |
| alt | neu | Wie heute, nur `homie` |
| neu | alt | `GET /projects` gibt 404, die App lädt `homie` wie bisher und rät zum Aktualisieren |
| neu | neu | Alle Projekte |

## 11. Entscheidungen

Alle Fragen sind am 02.01.2027 wie empfohlen entschieden.

| # | Frage | Entschieden |
|---|---|---|
| 1 | Projektliste aus T3, obwohl die Abfrage T3s interne HTTP-Schnittstelle nutzt? | Ja, mit klarer Fehlermeldung bei neuer Version |
| 2 | Helfer verallgemeinern statt auf MCP wechseln? | Ja, MCP später erneut prüfen |
| 3 | Helfer öffentlich ins Homie-Repo? | Ja, sonst kann ihn niemand nutzen |
| 4 | Freigabe nur auf dem T3-Rechner oder auch in der App? Bei `mode: local` ist sie so oder so keine harte Grenze: Ein Bot mit Terminal läuft als derselbe Benutzer und könnte `allow` selbst ausführen. | Nur auf dem T3-Rechner. Wer eine harte Grenze braucht, trennt die Benutzer und nutzt `mode: ssh` |
| 5 | Alle T3-Projekte mit GitHub-Repo automatisch anzeigen, auch private? | Ja, ausblenden ist möglich |
| 6 | Ein Slot-Limit für alle Repos? | Ja, 3 |
| 7 | Projektwechsel statt gemeinsamer Liste? | Ja |
| 8 | Auftragstext auf Englisch, für dich weiter Deutsch? | Ja |
| 9 | Soll der Helfer den geprüften Issue-Text in den Auftrag kopieren? | Ja für fremde Autoren, sonst nicht |
| 10 | Ticket-Routen ohne Hermes-Profil abfragen, also dieselben Tickets in allen Profilen? | Ja |

## 12. Vorschläge für die Folge-Issues

Umfang relativ (S, M, L), keine Zeitschätzung. Die Reihenfolge ist wichtig: Die Sperre aus 2 muss stehen, bevor 3
beliebige Projekte durchlässt.

| # | Titel | Ort | Umfang | Fertig, wenn |
|---|---|---|:-:|---|
| 1 | Helfer ins Repo holen, mit Konfigurationsdatei und Tests | Helfer | M | `homie` verhält sich gleich, keine privaten Angaben im Code |
| 2 | Projekte aus T3, `allow`, `hide` und `check` | Helfer | L | Neues Repo sichtbar ohne Codeänderung, Start ohne Freigabe abgelehnt, Forks getestet |
| 3 | `GET /projects` mit Versionen, `mode: local` und beliebige Projekte im Plugin | Plugin | M | Alte App läuft unverändert, beide Modi getestet, laufende und installierte Version unterscheiden sich nach einem Update ohne Neustart |
| 4 | Projektauswahl, Ticket-Routen ohne Profil, feste Werte `TICKETS_PROJECT` und `TICKETS_OWNER` entfernen | Homie | M | Auf dem Gerät mit keinem, einem und mehreren Repos geprüft. Tickets gehen in einem Profil ohne Plugin, Kanban schickt sein Profil weiter mit |
| 5 | Sicher starten: Standard-Branch, Vorlage, fremde und geänderte Issues | Helfer, Plugin, Homie | M | Jede Ablehnung hat Code, Text und Test |
| 6 | Ersteinrichtung: `setup`, Prüfliste mit Versionen in der App, neue Anleitung samt Aktualisieren und Abschnitt „Profiles“ | alle | M | Jemand ohne Vorwissen schafft es allein nach Anleitung, auch mit mehreren Profilen. Ein fehlender Neustart wird in der App erkannt |

Die Ausnahme für das Profil aus 4 ist klein und unabhängig, sie kann vorgezogen werden.

Nach Schritt 4 ist das Ziel für Thomas erreicht, nach Schritt 6 auch für andere.
