# App-Schriftart in Homie

## Ziel

Die Wahl unter **Einstellungen → Darstellung → App-Schriftart** gilt für App-Texte in Classic/Halo und Orbit, hell und dunkel. Bereits geöffnete Oberflächen aktualisieren ihre Schrift, wenn `AppFontStore.font` einen neuen Wert liefert. Standard bleibt Inter für UI und Chat.

## Befund auf dem Ausgangsstand

| Stelle | Befund |
| --- | --- |
| Auswahl | `FontFamilyPicker` → `SettingsViewModel.onAppFontChange` → `AuthManager.setAppFont` aktualisiert den Flow vor dem Speichern. |
| Einstellungen | `MainActivity` sammelt den Flow bereits. Überschriften und Zeilen des Settings-Hubs sind auf `origin/main` nach `6af06ab3` schon an die Theme-Familie angeschlossen; der Fehler ist dort auf diesem Stand nicht mehr reproduzierbar. Fest verdrahtet waren zuvor die geteilten `TonalDefaults` und Orbit-Schriftstile. |
| Übrige App | Monospace-Overrides in Code, Tools, Logs und Metadaten überstimmten das Theme. Einzelne eigene `TextStyle`-Instanzen fielen auf Androids Systemschrift zurück. Inline-Code verwendete separate Span-Schriften. |
| WebView und XML | Kein festes `android:fontFamily` in den App-Ressourcen. Artefaktvorschauen hatten eigene CSS-Familien; komplette HTML-Dokumente erhielten keinen App-Schriftstil. |

## Änderungen und Grenzen

- Material-Typografierollen und deren `copy` liefern die Schrift, einschließlich der Expressive-Rollen. Explizite Größen, Gewichte, Hervorhebungen und Abstände bleiben erhalten; Hell-/Dunkel-Farbwerte ändern sich nicht. Inline-Code und `<kbd>` erben die Textschrift, behalten aber ihre Hervorhebung.
- `LocalAppFont` gibt der WebView die gleiche Auswahl. Ihre HTML-, SVG- und Mermaid-Vorschau bekommt die CSS-Familie; gebündelte Schriften werden als lokale Android-Ressourcen über eine feste URL-Zuordnung ausgeliefert. Das Quellartefakt und sein Export bleiben unverändert. Browser-Navigation, Datei-/Content-Zugriff und der CDN-Filter bleiben unverändert.
- Android-Systemoberflächen, die Native-Login-Seite im externen Browser, Text in Bildern und die für mathematische Symbole notwendigen KaTeX-Glyphen sind keine App-Typografierollen. In fremdem HTML können bewusst gesetzte `!important`-Regeln oder eine restriktive Content Security Policy den Vorschau-Stil überstimmen.

## Abnahme

- Robolectric liest echte Compose-`TextLayoutResult`s in Classic und Orbit, jeweils hell und dunkel: Settings-Überschrift, Settings-Zeile und Font-Chip nach Klick und Flow-Wechsel; Startseiten-Gruppenzeile; Chat-Markdown inkl. Inline-Code; Tool-Header und Zusammenfassung; Code-Block; Dialogtitel und Log.
- Die betroffenen Stellen müssen sowohl Inter (Standard) als auch Manrope und Monospace korrekt darstellen; dadurch gilt der Test nicht schon wegen der früheren Monospace-Overrides als bestanden.
- WebView-Instrumentierung prüft im offenen Vorschaufenster CSS-Familie und geladenes Schriftasset sowie den anschließenden Wechsel zu Monospace.
