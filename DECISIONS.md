# Entscheidungen

Offene Punkte der Spezifikation wurden jeweils mit der einfacheren Lösung entschieden. Hier ist festgehalten, was und warum.

## Build & Technik

| Thema | Entscheidung | Begründung |
|---|---|---|
| Toolchain | AGP 9.5, Gradle 9.9 (Wrapper), Kotlin 2.4 über AGPs eingebautes Kotlin, compileSdk/targetSdk 37 (Minor 37.2) | Aktuell stabile Versionen. Compose-BOM 2026.12 verlangt compileSdk ≥ 37.1, daher `release(37) { minorApiLevel = 2 }`. |
| JDK | Java 17 als Ziel (`sourceCompatibility`/`targetCompatibility`), CI mit Temurin 17 | Vorgabe. Lokal baut das Projekt auch mit neueren JDKs. |
| ABI | ABI-Split: je ein APK für `arm64-v8a` (Geräte) und `x86_64` (Emulator), kein Universal-APK | OpenCV bringt native Bibliotheken für alle ABIs mit; ein APK pro ABI hält die Datei klein. |
| OpenCV | `org.opencv:opencv:4.13.0` von Maven Central | 4.x-Java-API ist stabil und gut dokumentiert; 5.x bringt für die benötigten Funktionen (Threshold, Konturen, approxPolyDP) keinen Vorteil. |
| Haze | Haze 2.2 (`haze` + `haze-blur`), `hazeSource` auf dem Inhalt, `hazeBlur` auf den Glasflächen | Aktuelle Version. Unter API 31 wird statt Blur eine stärker getönte Fläche gezeichnet. |
| Icons | Eigene Linien-Icons als `ImageVector` (`ui/glass/GlassIcons.kt`) | Kein Icon-Paket nötig, Stil passt zur Glas-Optik. |
| Schrift | Inter (OFL), in vier statische Schnitte (400/500/600/700) instanziiert und auf Latin-1 + Satzzeichen reduziert (~53 KB je Schnitt) | Kleine APK, keine Variable-Font-Sonderfälle unter API 26. Lizenz: `app/src/main/assets/Inter-OFL.txt`. |
| Sheets/Dialoge | Glas-Sheet, Dialog und Toast sind Teil des Layouts (kein eigenes Fenster) | Nur so kann Haze den Inhalt dahinter weichzeichnen. |
| JSON | kotlinx.serialization | Läuft auch in JVM-Unit-Tests (org.json ist dort nur ein Stub). |

## Palette

| Thema | Entscheidung | Begründung |
|---|---|---|
| „Produziert in Farbe X“ | Teil+Farbe gilt als produziert, wenn Rebrickable ein LEGO-Element (`elements.csv`) **oder** ein Vorkommen in einem offiziellen Set-Inventar (`inventory_parts.csv`) kennt. | Beide Quellen belegen eine echte Produktion; zusammen fehlen weniger alte Farben. |
| „Aktuell“ vs. „ausgelaufen“ | Pro Teil: aktuell, wenn die Kombination in einem Set ab `--current-since` (Standard: Vorjahr) vorkommt. Eine Farbe ist insgesamt „aktuell“, wenn sie es für mindestens ein Teil ist. | Rebrickable liefert keine Lieferbarkeit; das letzte Set-Jahr ist die beste frei verfügbare Näherung. |
| BrickLink-/LEGO-IDs | Mit `REBRICKABLE_API_KEY` direkt aus der Rebrickable-API. Ohne Key: LEGO-ID/-Name aus LDraws `LDConfig.ldr` (Abgleich über den Farbnamen, nicht über die ID, da Rebrickable- und LDraw-IDs nicht immer übereinstimmen), BrickLink-IDs aus der kuratierten `tools/color_overrides.csv`. | Die öffentlichen CSVs enthalten keine externen IDs, die API braucht einen Key. Unsichere BrickLink-IDs bleiben leer statt geraten; in CSV/PDF steht dann „–“. Ein Lauf mit API-Key füllt sie auf. |
| Standard-Auswahl | Alle deckenden („solid“) Farben aktiv; transparente, Glitter-, Opal-, Glow- und Metallic-Farben sind verfügbar, aber zunächst abgewählt. | Sie wirken im Mosaik anders als ihr RGB-Wert vermuten lässt. |
| Farbabgleich | sRGB → CIELAB (D65), Distanz CIEDE2000, exhaustive Suche zum Füllen einer 32³-LUT (8 Threads). Pro Pixel/Zelle nur noch LUT-Zugriff. | Ein ΔE76-Vorfilter war schneller, lag aber im Einzelfall um bis zu ΔE00 4,4 daneben. Die exakte LUT kostet ~350 ms Single-Thread auf dem Desktop und wird nur bei Palettenänderungen neu gebaut (mit Cache). |

## Brickifier

| Thema | Entscheidung | Begründung |
|---|---|---|
| Zuschnitt vs. Raster | Zuschneiden mit „Raster W:H“ (Standard) oder „Frei“. Weicht das Zuschnitt-Seitenverhältnis vom Raster ab, wird der größte mittige Ausschnitt mit Raster-Seitenverhältnis verwendet. | Keine Verzerrung, keine Ränder; das Raster bleibt frei wählbar. |
| Flächenmittelung | Exakter Box-Filter mit anteiliger Pixelabdeckung, zweistufig (horizontal, dann vertikal), Mittelung in sRGB. Ergebnis wird gecacht, solange sich Bild, Ausschnitt und Raster nicht ändern. | Jede Noppe repräsentiert ihre ganze Fläche; Mittelung in linearem Licht hätte kaum sichtbaren Nutzen bei mehr Aufwand. |
| Bildregler | Helligkeit/Kontrast/Sättigung wirken auf die gemittelten Zellfarben, vor der Quantisierung. | Gleiches Ergebnis wie auf dem Vollbild, aber pro Reglerbewegung nur W×H statt bis zu 4 Mio. Pixel. |
| Max. Farben | Gierige Rückwärtselimination auf einem 15-Bit-Farbhistogramm der Zellen: Es wird jeweils die Farbe entfernt, deren Wegfall den mit der Zellzahl gewichteten CIEDE2000-Fehler am wenigsten erhöht. | Deterministisch, schnell, wählt die für *dieses* Bild besten Farben. |
| Freies Raster im Bauplan | Freie Größen werden für die Bauplan-Seiten in 16×16-Abschnitte geteilt (Randabschnitte ggf. kleiner). | Kleinste Standard-Grundplatte; die Seiten bleiben gut lesbar. |
| Grenzen | 1–12 Platten je Richtung, freie Größe 4–256 Noppen. | Deckt übliche Mosaike ab, Berechnung bleibt interaktiv. |
| Vorschau | Mosaik wird im Hintergrund in eine Bitmap gerendert (Fliesen mit Fuge und Lichtkante bzw. runde Dots auf dunkler Grundplatte), Pinch-Zoom/Pan, Doppeltipp zum Zoomen/Zurücksetzen. | Flüssiges Zoomen auch bei >100.000 Teilen, kein Zeichnen pro Frame. |
| Hintergrund-Berechnung | Einstellungen → `debounce(150 ms)` → `collectLatest` auf `Dispatchers.Default`, Abbruchpunkte zwischen den Stufen, LUT-Cache (6 Paletten). | Regler bleiben flüssig, veraltete Berechnungen werden verworfen. |
