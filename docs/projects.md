# Projekte in Hermes und die Verwaltungs-UI in Homie

Stand: Ticket `t_63c0cbc6`. Grundlage: `hermes project --help` (Gateway-Host), `hermes_cli/projects_db.py`
und `tui_gateway/methods_projects.py` auf dem Hermes-Server sowie der OpenRPC-Vertrag
(`app/src/test/resources/gateway-contract/openrpc.json`). Der Vertrag ist die Quelle für alle
Parameter- und Ergebnistypen in der App.

## 1. Wie Projekte in Hermes funktionieren

- Ein Projekt ist ein **benannter Multi-Ordner-Workspace**, gespeichert **pro Profil** in
  `$HERMES_HOME/projects.db` (SQLite). Die CLI `hermes project …` kennt `create`, `list`, `show`,
  `add-folder`, `remove-folder`, `rename`, `set-primary`, `use`, `archive`, `restore`, `bind-board`.
- Felder (`projects_db.Project`): `id` (`p_…`), `slug` (aus dem Namen abgeleitet, unveränderlich),
  `name`, `description`, `icon`, `color`, `board_slug`, `primary_path`, `archived`,
  `folders` (Liste aus `path`, `label`, `is_primary`), `agents` (freigegebene Profile).
- **Ordner**: Ein Projekt kann mehrere Ordner haben. Genau ein Ordner ist der Primärordner
  (`is_primary`); ein Primärordner gehört nur einem nicht-archivierten Projekt.
- **Archivieren** setzt nur `archived` und ist umkehrbar (`restore`). **Löschen** entfernt nur den
  Projektdatensatz samt Ordnerverknüpfungen; Ordner auf der Platte und Chats bleiben erhalten.
- **Wirkung**:
  - Desktop-Sidebar gruppiert Chats anhand ihres `cwd`/Repo-Roots per längstem Ordnerpfad.
  - `projects.set_active` ist nur ein Marker (aktives Projekt), keine Session-Umschaltung.
  - Kanban-Tasks eines Projekt-Boards (`board_slug`) erben das Projekt; Worktrees entstehen unter dem
    Primärordner.
- **Gateway-RPCs** (`tui_gateway/methods_projects.py`, alle profilbezogen über
  `_registry.profile_scoped`, der Client injiziert `profile` über `WsProfileParams`):
  `projects.list`, `projects.get`, `projects.create`, `projects.update`,
  `projects.add_folder`, `projects.remove_folder`, `projects.set_primary`, `projects.archive`
  (`restore: true` = wiederherstellen), `projects.delete`, `projects.set_agents`,
  `projects.set_active`, `projects.for_cwd`, `projects.discover_repos`, `projects.tree`.
  Fehlercodes: `5061` allgemein, `5062` Projekt nicht gefunden, `5063` ungültiges Argument
  (z. B. „folder already belongs to project …“).

### Parameter der in Homie genutzten Mutationen (Vertrag)

| RPC | Params | Erklärung |
| --- | --- | --- |
| `projects.create` | `name`, `folders: [path]`, `description`, `color` | Legt an; erster Ordner wird primär. |
| `projects.update` | `id`, `name`, `description`, `color` | Nur gesetzte Felder; `""` löscht die Farbe. |
| `projects.add_folder` | `id`, `path` | Hängt einen Ordner an. |
| `projects.remove_folder` | `id`, `path` | Entfernt den Ordner aus dem Projekt. |
| `projects.set_primary` | `id`, `path` | Macht `path` zum Primärordner. |
| `projects.archive` | `id`, `restore` | Archiviert oder stellt wieder her. |
| `projects.delete` | `id` | Löscht den Projektdatensatz. |
| `projects.set_active` | `id` (nullable) | Setzt oder leert das aktive Projekt. |

## 2. Verwaltungs-UI im App-Drawer-Screen „Projekte“

Einstieg: App-Drawer-Kachel „Projekte“ → `ProjectsScreen` (auch aus dem Bot-Profil über
`BotSettingsPage.PROJECTS`).

### Liste und Leerzustand

- Kein Projekt vorhanden: Leerzustand `projects_empty_title` mit Untertitel und sichtbarem Knopf
  „Neues Projekt“ (`projects_action_new`). Zusätzlich sitzt derselbe Einstieg als Plus-Icon in der
  oberen Leiste.
- Mit Projekten: Suchfeld (`projects_search_placeholder`), Filter-Chips „Aktiv“ und
  „Archiviert (n)“ (`projects_filter_active`, `projects_filter_archived`), darunter je Projekt eine
  Karte mit Namenszeile, Beschreibung oder Primärpfad, Ordneranzahl, ggf. Badge „Archiviert“ und
  Ordnerliste.
- **Aktive Auswahl** wie bisher: Tippen auf die Namenszeile setzt das Projekt aktiv
  (`projects.set_active`); erneutes Tippen auf das aktive Projekt leert die Auswahl. Das Häkchen
  (`Icons.Filled.Check`) markiert das aktive Projekt. Die Auswahl bleibt profilgebunden
  (`AuthManager.dataScopeFlow`, RPC-Profilinjektion über `WsMethods.PROFILE_SCOPED_METHODS`).
  Archivierte Projekte sind nicht selektierbar.

### Projekt-Menü (⋮ auf der Karte → `ActionSheet`)

- **Bearbeiten** (`projects_edit_title`): Sheet mit Name, Beschreibung, Farbe (12 HSL-Swatches wie
  im Desktop plus „Keine Farbe“).
- **Ordner hinzufügen** (`projects_action_add_folder`): Dialog mit Pfadfeld, Hinweis auf absoluten
  Pfad auf dem Gateway-Host.
- **Archivieren / Wiederherstellen** (`projects_action_archive` / `projects_action_restore`):
  Bestätigungsdialog; archivierte Projekte erscheinen und verschwinden über den Filter „Aktiv“ /
  „Archiviert (n)“.
- **Löschen** (`action_delete`): destruktiver Bestätigungsdialog
  (`projects_delete_title`, `projects_delete_message`) – nur der Datensatz wird entfernt.

### Ordner auf der Karte

- Stern-Symbol setzt den Ordner als Primärordner (`projects_folder_make_primary` /
  `projects_folder_primary`).
- X-Symbol entfernt den Ordner (`projects_folder_remove`).
- Ohne Ordner erscheint der Hinweis `projects_no_folders`.

### Erstellen / Bearbeiten

- „Neues Projekt“ öffnet ein Bottom-Sheet mit Name, Beschreibung, Ordnerpfad (erster Ordner) und
  optionaler Farbe; „Erstellen“ sendet `projects.create` mit genau diesen Feldern.
- „Bearbeiten“ öffnet dasselbe Sheet mit Name, Beschreibung und Farbe (Ordner werden auf der Karte
  verwaltet) und sendet `projects.update`.
- Name leer → das Sheet bleibt offen und zeigt lokal `projects_error_name_required`
  („Name ist erforderlich“ / „Name is required“). Die Prüfung passiert erst beim Speichern, damit
  der Fehler sichtbar wird.

### Fehlerbehandlung

- Alle Mutationen laufen über `ProjectsRepository`; ein Fehler wird **nie verschluckt**, sondern als
  Toast/Snackbar gezeigt und die Liste anschließend neu geladen.
- Gateway-Meldungen wie `folder already belongs to project 'x'` (Code `5063`) werden wörtlich
  angezeigt. `5062` (Projekt nicht gefunden) wird als verständlicher, lokalisierter Text
  (`projects_error_not_found`) gezeigt, generische Fehler als `projects_error_generic`.
- Nach jeder erfolgreichen Mutation lädt der ViewModel die Liste neu; zusätzlich hört er auf
  `ChangeEvents.PROJECTS` (entprellt) und `GatewayReady`.

## 3. Umsetzung in Homie

- `data/ws/WsMethods.kt`: neue Konstanten `PROJECTS_CREATE`, `PROJECTS_UPDATE`,
  `PROJECTS_ADD_FOLDER`, `PROJECTS_REMOVE_FOLDER`, `PROJECTS_SET_PRIMARY`, `PROJECTS_ARCHIVE`,
  `PROJECTS_DELETE`; alle in `PROFILE_SCOPED_METHODS` freigeschaltet.
- `data/ws/contract/ProjectsMutationParams.kt`: Params-Typen exakt nach OpenRPC-Vertrag.
- `data/ws/contract/RpcMethod.kt`: `RpcMethods.PROJECTS_*` inkl. `all`-Liste (Vertragstests prüfen
  die Param-Schlüssel automatisch).
- `data/ws/ProjectsRepository.kt`: `create`, `update`, `setArchived`, `delete`, `addFolder`,
  `removeFolder`, `setPrimaryFolder`; Fehlerübersetzung (5062/5063/5061).
- `ui/projects/ProjectsViewModel.kt`: Zustand mit Filter, Suche, Editor-Draft, Archiv-/Löschziel,
  Busy-Id, Toast; Mutationen + Reload; `ChangeEvents.PROJECTS`.
- `ui/projects/ProjectsScreen.kt`: Liste, Suche/Filter, Karten mit Ordnerzeilen, Menü-Sheet,
  Editor-Sheet, Ordner-Dialog, Bestätigungsdialoge; Design-Bausteine aus `ui/common` (TonalCard,
  ActionSheet, SheetRow, ConfirmDialog, EmptyState) und `applock`-Fenster-Wrapper.
