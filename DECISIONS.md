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

## Brickifier-Export

| Thema | Entscheidung | Begründung |
|---|---|---|
| Speichern/Teilen | Jede Exportart hat „Speichern“ (SAF `CreateDocument`) und „Teilen“ (Datei im Cache + `FileProvider` + Share-Sheet). | Vorgabe; keine Speicherberechtigung nötig. |
| PNG | „PNG-Vorschau“ = flache Farbfelder, 10 px pro Noppe. „Hohe Auflösung“ = Teiledarstellung (Fliese/Round Tile), bis 40 px pro Noppe, lange Kante max. 8192 px. | Kleine Datei für den schnellen Überblick, große für Druck/Präsentation. |
| CSV | Komma-getrennt (RFC 4180), UTF-8, CRLF, Spalten wie gefordert. Fehlende BrickLink-ID = leeres Feld. | Standard-CSV, lässt sich in BrickLink-/Rebrickable-Werkzeuge und Tabellen importieren. |
| Farbkürzel | A, B, …, Z, AA, … nach Häufigkeit absteigend. | Häufigste Farben bekommen die kürzesten Kürzel; maximal zwei Zeichen bei ≤ 702 Farben. |
| Plattenbezeichnung | Spalte als Buchstabe, Reihe als Zahl („B1“), dazu Spalte/Reihe ausgeschrieben und eine Minikarte mit markierter Platte. | Eindeutig und schnell zu finden. |
| Koordinaten | Lokal 1…n je Platte; Kopfzeile nennt den globalen Noppenbereich. Dicke Linie alle 8 Noppen. | Beim Bauen zählt man innerhalb der Platte; die 8er-Linien erleichtern das Abzählen. |
| Kontrast der Kürzel | Schwarz oder Weiß, je nachdem welches den höheren WCAG-Kontrast zur Zellfarbe hat. | Lesbar auf hellen und dunklen Farben. |
| PDF-Test | `PdfDocument` hat in Robolectric kein natives Backend. Die Seiten werden deshalb als Zeichenfunktionen erzeugt; der Test rendert dieselben Funktionen in Bitmaps. | Prüft Seitenzahl und Layout ohne Gerät. |

## Cutliner

| Thema | Entscheidung | Begründung |
|---|---|---|
| Vordergrund | Standard: dunkle Bildteile sind Vordergrund (Motiv auf hellem Grund). „Invertieren“ dreht das um. | Häufigster Fall bei Fotos von Zeichnungen, Logos, Scherenschnitten. |
| Vorglättung | Regler 0–7: Median-Filter (Kern 2k+1) plus leichter 3×3-Gauß; Otsu-Startwert wird nach der Glättung bestimmt. | Median entfernt Körnung und erhält Kanten, der Gauß glättet die Treppenstufen. |
| Konturen | `findContours(RETR_TREE, CHAIN_APPROX_NONE)`; Löcher bleiben als eigene Konturen erhalten. Koordinaten +0,5 px (OpenCV liefert Pixelmitten). Fällt eine Kontur unter die Mindestfläche, fallen ihre Löcher mit weg. Obergrenze 4000 Konturen (die größten). | Löcher sind beim Schneiden essenziell; die Obergrenze hält die Oberfläche bei verrauschten Bildern bedienbar. |
| Vereinfachung | Normalmodus: `approxPolyDP` mit Epsilon (0,5–12 px). | Vorgabe. |
| Linien & Bögen | Eigene RDP-Variante liefert Knickpunkte; ab jedem Knickpunkt wird gierig über folgende Knickpunkte erweitert, solange alle dichten Konturpunkte innerhalb von Epsilon auf einem Kreis (Kåsa-Fit) liegen, der Winkel monoton läuft und der Bogen 10°–300° überstreicht. Ganze Kreise werden zu zwei Halbbögen. Bogenendpunkte bleiben auf der Kontur, der Radius ist der gefittete. | Robust, deterministisch und ohne Zusatzbibliothek; die Endpunkte liegen innerhalb Epsilon auf dem Kreis, SVG-Programme zeichnen daher denselben Bogen. Die App rechnet Bögen nach der SVG-Formel (F.6.5) um, damit Vorschau und Datei identisch sind. |
| Mindestgröße | Logarithmischer Regler von 10⁻⁶ bis 10⁻² der Bildfläche. | Ein Regler deckt Staubkörner bis große Flecken ab, unabhängig von der Bildgröße. |
| Gleichzeitigkeit | Konturberechnung läuft unter einem Mutex, weil der Extraktor native OpenCV-Mats hält; `collectLatest` bricht veraltete Läufe an Kontrollpunkten ab. | Keine Abstürze durch gleichzeitig freigegebene Mats. |

## Cutliner: Bearbeiten und SVG

| Thema | Entscheidung | Begründung |
|---|---|---|
| Gesten | Ein einziger Gestenerkenner für die Arbeitsfläche: zwei Finger zoomen/verschieben immer (ein angefangenes Lasso wird verworfen); ein Finger ohne Bewegung = Tippen; ein Finger mit Bewegung = Lasso im Lasso-Werkzeug, sonst Verschieben. Lasso ist ein eigenes Werkzeug in der schwebenden Leiste. | Vorgabe „Lasso als explizites Werkzeug“; keine Konflikte zwischen Zoom und Auswahl. Doppeltippen zum Zoomen entfällt dafür. |
| Tippen | Trifft die Kontur, deren Pfad (nicht Bounding Box) am nächsten liegt, mit 24 dp Fingertoleranz, umgerechnet in Bildpixel beim aktuellen Zoom. Erneutes Tippen hebt die Auswahl dieser Kontur auf, Tippen ins Leere hebt alles auf. | Daumenfreundlich bei jeder Zoomstufe; Mehrfachauswahl ohne Zusatztaste. |
| Lasso | Wählt Konturen, deren Punkte vollständig im Lasso liegen, und ergänzt die bestehende Auswahl. | Vorgabe „vollständig innerhalb“. |
| Löschen | Gelöschte Konturen werden als Signatur (Bounding Box + Fläche) gemerkt und nach einer Neuberechnung wiedererkannt (IoU ≥ 0,75, Flächenverhältnis 0,6–1,65). Neues Bild oder Zuschnitt setzt das zurück. Kein Rückgängig. | Reglerbewegungen erzeugen neue Konturen-IDs; so bleiben Löschungen trotzdem erhalten. Rückgängig ist laut Vorgabe ausgeschlossen. |
| Maßstab | Werkzeug „Maßstab“: zwei Punkte antippen, dann Länge in mm eingeben (Komma oder Punkt). mm/px = Länge / Pixelabstand. Bleibt beim Zuschneiden erhalten (keine Neuskalierung), wird bei neuem Bild gelöscht. Mindestgröße wird bei gesetztem Maßstab in mm² angezeigt. | Einfachste genaue Methode; der Zuschnitt ändert die Pixelgröße nicht. |
| SVG-Einheiten | Mit Maßstab: `width`/`height` in mm und `viewBox` in mm, eine Nutzereinheit = 1 mm, Koordinaten werden umgerechnet. Ohne Maßstab: Pixel ohne Einheit, Hinweis im Exportdialog. Strichstärke 0,1 mm bzw. 1 px, `fill="none"`. Zahlen mit max. 3 Nachkommastellen, immer mit Punkt. | Inkscape, LightBurn & Co. übernehmen so die echte Größe ohne DPI-Annahmen. |
| SVG-Pfade | Ein `<path>` pro Kontur mit `id="c…"`, alle in einer Gruppe; Löcher sind eigene Pfade. Linien als `L`, Bögen als `A`, Abschluss mit `Z`. | Laser-Software behandelt jeden geschlossenen Pfad als eigenen Schnitt; einzelne Pfade lassen sich in Inkscape leicht nachbearbeiten. |

## Feinschliff

| Thema | Entscheidung | Begründung |
|---|---|---|
| Panel einklappen | Tippen auf die Arbeitsfläche (Brickifier-Vorschau, Cutliner-Zeichenfläche) und Lasso-Ziehen klappen das Einstellungs-Panel ein. | Das ausgeklappte Panel verdeckt viel vom Bild. Wer im Bild arbeitet, will es sehen. |
| Werkzeugleiste | Cutliner-Werkzeuge schweben senkrecht oben rechts unter der Kopfleiste, nicht mittig, damit sie das Panel nie überlappen. | Im ersten Screenshot-Durchlauf lag die Leiste hinter dem ausgeklappten Panel. |
| Ansichtsumschalter | „Original / Mono / Konturen“ (vorher „Monochrom“). | Auf 393-dp-Displays wurde „Monochrom“ abgeschnitten. |
| Fehlermeldungen | Glas-Toasts für: Bild nicht ladbar, Kamera, Palette nicht ladbar, Mosaik-Fehler, zu wenig Speicher, OpenCV-Start, keine Konturen, Konturen gekappt (> 4000), Export fehlgeschlagen, ungültige Referenzlänge. Leerer Zustand mit Palette-Knopf, wenn keine Farbe aktiv ist. | Kein stilles Scheitern; jede Meldung sagt, was man tun kann. |
| Screenshots | Robolectric rendert die echte App mit synthetischen Beispielbildern (keine Fremdfotos im Repo). Für den Cutliner ersetzt eine reine Kotlin-`ContourEngine` OpenCV, denn das OpenCV-Paket hat keine JVM-Binärdateien. Opt-in über `-Dbrickline.screenshotDir`, eine JVM pro Testklasse. | Reproduzierbare README-Bilder ohne Gerät. Die Konturquelle ist dafür über den manuellen DI-Container austauschbar (`AppContainer.contourEngineFactory`). |
| Startreiter | `MainActivity` akzeptiert das Extra `com.artvanced.brickline.TAB` (0/1). | Für Screenshots und später für App-Shortcuts nutzbar. |
| Leistung | Gemessen per `PerformanceTest` auf der JVM (Werte im README). Ein Profiling auf echten Geräten war in der Build-Umgebung nicht möglich, da dort kein Emulator läuft. | Die Messung zeigt trotzdem, dass Reglerbewegungen dank Caches (Abtastung, LUT-LRU) im Millisekundenbereich bleiben. |
