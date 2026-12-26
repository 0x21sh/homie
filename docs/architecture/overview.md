# Homie Architektur-Überblick & Modul-Zielbild (`t_022240fb`)

Stand: Branch `refactor/slim-10-modules`, Basis `747ed0fe` (nach `t_3eda44bd` / Abspecken 9/10).

## 1. Zielbild

Homie ist der mobile Client für **Bots, Chat, Voice, Gruppen, Posteingang, Kanban, einfache Routinen und Mitteilungen**. Alle administrativen Bereiche (Skills-Hub, Plugins, MCP, Toolsets, Webhooks, Kanäle, Konfiguration, Provider, lokale Modelle, System, Logs, Abrechnung, Erfolge, Tresor, Dateien, Pet, Widgets, SSH-Tunnel, Profilsperre, Theme-Presets, Jahresrückblick) wurden in der Reihe `slim-01` bis `slim-09` entfernt.

## 2. Geplante Gradle-Module & Abhängigkeitsrichtung

```text
          ┌─────────┐
          │   app   │  Application, Navigation, Manifest, Launcher-Aliase,
          └────┬────┘  Home, Bots, Gruppen, Posteingang, Kanban, Routinen, Skills, Settings
        ┌──────┴──────┐
        ▼             ▼
   ┌─────────┐   ┌─────────┐
   │  chat   │   │  voice  │
   └────┬────┘   └────┬────┘
        └──────┬──────┘
               ▼
          ┌─────────┐
          │   ui    │  Theme (HomeScheme/Color/Motion), gemeinsame Compose-Bausteine
          └────┬────┘
               ▼
          ┌─────────┐
          │  core   │  Server (REST/WS/RPC), Daten (Room, DataStore, Auth), Sitzung, Push
          └─────────┘
```

### Begründung für ein fünftes Modul `ui`
`theme/` (13 Dateien, 962 Zeilen) und `ui/common/` (52 Dateien, 7.039 Zeilen) sind reine Compose-/Material-3-Bausteine. Sie in `core` abzulegen, würde `core` unnötig mit Compose-UI-Abhängigkeiten belasten und reine JVM-Tests im Daten-/Netzwerkkern verlangsamen. Ein eigenes `ui`-Modul hält `core` frei von Compose-UI und erlaubt später getrennte UI-Tests.

### Invarianten (bleiben unverändert)
- **Paketname:** `com.m57.hermescontrol`
- **App-ID:** `co.homie.app` (Debug: `co.homie.app.dev`)
- **Gespeicherte Daten:** `EncryptedSharedPreferences`, DataStore (`server_store.json`), Room-DB, `BOT_ICON_META_KEY`, `CLIENT_NAME`, `hermes-mobile-app-connector`
- **Manifest-Klassennamen:** Alle `activity-alias`-Launcher-Icons, Services, Receiver und `MainActivity` bleiben identisch.

## 3. Gemessene Ist-Kopplung (Ausgangslage vor dem physischen Modulschnitt)

Statische Auswertung der `import com.m57.hermescontrol.*`-Kanten über `app/src/main/java/com/m57/hermescontrol/` (Stand `747ed0fe`, 165.412 Zeilen Kotlin):

| Paket | Dateien | Zeilen | Ausgehende Kanten (Anzahl Imports) |
|---|---:|---:|---|
| `data/` | 220 | 30.559 | `ui/chat:12`, `theme:9`, `root:9`, `ui/other:5`, `notification:4`, `util:2` |
| `voice/` | 18 | 6.321 | `data:33`, `root:2` |
| `theme/` | 13 | 962 | `root:1` |
| `ui/common/` | 52 | 7.039 | `data:50`, `theme:27`, `root:25`, `applock:11`, `util:1` |
| `ui/chat/` | 206 | 58.686 | `data:369`, `ui/common:140`, `theme:106`, `root:88`, `voice:35`, `applock:23`, `ui/other:15`, `util:11`, `notification:9`, `share:3` |
| `ui/other/` | — | — | `data:721`, `ui/common:519`, `root:179`, `theme:93`, `applock:47`, `ui/chat:18`, `notification:10`, `util:7`, `shortcuts:4`, `share:4` |
| `notification/` | 37 | 7.539 | `data:145`, `root:13`, `applock:3`, `ui/chat:2` |
| `applock/` | 8 | 1.107 | `ui/common:6`, `root:4`, `ui/other:3` |
| `shortcuts/` | 8 | 568 | `data:19`, `root:7` |
| `share/` | 3 | 362 | `ui/chat:4`, `data:2`, `root:1` |
| `util/` | 6 | 594 | `root:1` |

### Konkrete Blocker für den physischen Gradle-Schnitt
1. **Rückwärtskanten aus `data/` (41 Imports):** `data/` importiert u. a. `ui/chat`, `theme`, `ui/other`, `notification` und `root` (`R`, `BuildConfig`, Navigation). Diese müssen über Interfaces/Events oder Verschiebung in `core` aufgelöst werden, bevor `:core` ein eigenes Android-Library-Modul werden kann.
2. **Gemeinsamer `R`-Namespace:** `data`, `ui/common`, `voice` und `ui/chat` nutzen `com.m57.hermescontrol.R`. Beim Aufteilen in Library-Module müssen Ressourcen (`strings.xml` in 13 Sprachen, Drawables) mit dem jeweiligen Modul wandern oder zentral über `:core`/`:ui` exportiert werden.
3. **Globales `AuthManager`-Singleton & `ui/chat`:** `ChatViewModel.kt` liegt nach Schritt 1 von `t_3eda44bd` bei 10.218 Zeilen (Schnittplan in [`chat.md`](chat.md)). Die restlichen 5 Schritte sollten abgeschlossen sein, bevor `:chat` physisch verschoben wird.
4. **Kandidat für den ersten physischen Schnitt:** `:voice` hat die geringste Kopplung (`data:33`, `root:2`) und eignet sich als erster risikoarmer Schnitt nach dem Auflösen der `data/`-Rückwärtskanten.

## 4. Baseline-Profil & Startzeit

Ein Baseline-Profil (`androidx.profileinstaller` / `:baselineprofile`-Modul) ist aktuell **noch nicht** im Repo eingebunden. Da in diesem Lauf weder ein echtes Android-Gerät noch ein Makrobenchmark-Lauf vorhanden war, wurde kein Profil auf einem Gerät erzeugt und keine reale Startzeit-Messung behauptet.

## 5. Abschlussbilanz der Abspeck-Reihe (`ca043a90` → `747ed0fe`)

| Kennzahl | Vorher (v1.2.0 / `ca043a90`) | Nachher (`747ed0fe` / slim-10) | Differenz |
|---|---:|---:|---:|
| Kotlin `src/main` | 233.183 Zeilen | 165.412 Zeilen | **−67.771 (−29,1 %)** |
| Kotlin `src/test` | 122.444 Zeilen | 107.581 Zeilen | **−14.863 (−12,1 %)** |
| Kotlin `src/androidTest` | 16.223 Zeilen | 14.692 Zeilen | **−1.531 (−9,4 %)** |
| Release-APK (unsigniert) | 66.990.781 Bytes (~63,9 MB, 4 ABIs) | siehe Release-Kandidat unten | nur `arm64-v8a` |

Hinweis zu `slim-01` (`58108cc4`): Allein der Wechsel auf `arm64-v8a` senkte die unsignierte Release-APK bereits von 66.990.781 auf 29.301.004 Bytes (−56,3 %).
