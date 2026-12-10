# BrickLine

Android-App mit zwei Werkzeugen für Fotos:

* **Brickifier** – macht aus einem Foto ein Mosaik aus 1×1-Teilen (Tile 1 x 1 `3070b` oder Tile Round 1 x 1 `98138`) in echten LEGO®-Farben, mit Stückliste und Bauplan als PDF.
* **Cutliner** – macht aus einem Foto saubere Umrisse und exportiert sie maßstabsgetreu als SVG für Plotter, Schneideplotter und Laser.

Kotlin · Jetpack Compose · MVVM · OpenCV · komplett offline, keine Konten, keine Werbung, kein Tracking.

| Brickifier | Einstellungen | Dunkel, Round Tiles | Cutliner |
|---|---|---|---|
| ![Brickifier](docs/screenshots/brickifier.png) | ![Brickifier-Einstellungen](docs/screenshots/brickifier-settings.png) | ![Brickifier dunkel](docs/screenshots/brickifier-dark.png) | ![Cutliner](docs/screenshots/cutliner.png) |

| Cutliner-Einstellungen | Leerer Zustand |
|---|---|
| ![Cutliner-Einstellungen](docs/screenshots/cutliner-settings.png) | ![Leerer Zustand](docs/screenshots/brickifier-empty.png) |

> Die Screenshots werden automatisch mit Robolectric auf der JVM gerendert (siehe [Screenshots neu erzeugen](#screenshots-neu-erzeugen)). Die Beispielbilder sind synthetisch. Dort gibt es keine GPU, deshalb fehlt der Unschärfe-Effekt des Glases. Auf Geräten ab Android 12 ist das Glas echt verschwommen.

---

## App installieren

### APK aus GitHub Actions (ohne eigenen Build)

1. Im Repository auf **Actions** gehen, den neuesten erfolgreichen Lauf von **Android CI** öffnen.
2. Unten unter **Artifacts** die Datei **brickline-debug-apk** herunterladen und entpacken.
3. Die richtige APK wählen:
   * `app-arm64-v8a-debug.apk` – für praktisch alle Android-Smartphones und -Tablets (64-Bit-ARM).
   * `app-x86_64-debug.apk` – nur für den Android-Emulator auf einem PC/Mac mit Intel/AMD-Prozessor.
4. APK aufs Gerät kopieren und antippen. Android fragt beim ersten Mal, ob die App (z. B. „Dateien“ oder der Browser) **unbekannte Apps installieren** darf: einmal erlauben, dann installieren.

Alternativ per USB mit aktiviertem USB-Debugging:

```bash
adb install -r app-arm64-v8a-debug.apk
```

Voraussetzung: Android 8.0 (API 26) oder neuer. Der Glas-Unschärfe-Effekt braucht Android 12 (API 31). Auf älteren Geräten sind die Flächen stattdessen halbtransparent mit stärkerer Tönung.

> Debug-APKs sind mit einem Debug-Schlüssel signiert. Wer vorher eine anders signierte Version installiert hatte, muss diese zuerst deinstallieren.

### Signiertes Release-APK

Der Job **Signiertes Release-APK** läuft auf `main` und bei Tags, sobald diese Repository-Secrets gesetzt sind:

| Secret | Inhalt |
|---|---|
| `BRICKLINE_KEYSTORE_BASE64` | Keystore-Datei (`.jks`), Base64-kodiert (`base64 -w0 release.jks`) |
| `BRICKLINE_KEYSTORE_PASSWORD` | Passwort des Keystores |
| `BRICKLINE_KEY_ALIAS` | Alias des Schlüssels |
| `BRICKLINE_KEY_PASSWORD` | Passwort des Schlüssels |

Das Ergebnis erscheint als Artefakt **brickline-release-apk**. Ohne Secrets wird der Job übersprungen.

---

## Bedienung

### Brickifier

1. **Foto wählen** (Fotoauswahl des Systems, keine Speicherberechtigung nötig) oder **Kamera**.
2. **Zuschneiden** – frei oder passend zum Raster-Seitenverhältnis.
3. **Raster** – Grundplatten 16×16, 32×32 oder 48×48 mit Anzahl in Breite × Höhe (z. B. 3 × 2 × 32 = 96 × 64 Noppen) oder frei in Noppen. Angezeigt werden echte Größe (1 Noppe = 8 mm) und Teilezahl.
4. **Teil** – Tile 1 x 1 oder Tile Round 1 x 1. Die Vorschau zeigt die Teileform.
5. **Farbpalette** – nur Farben, in denen das gewählte Teil produziert wurde. Farben lassen sich einzeln an- und abwählen. Der Filter „Nur aktuell lieferbare“ / „Inkl. ausgelaufen“ blendet nicht mehr produzierte Farben ein oder aus. „Max. Farben“ wählt automatisch die besten N.
6. **Mehr** – Helligkeit, Kontrast, Sättigung und optional Floyd-Steinberg-Dithering.
7. **Export** – PNG (Vorschau oder hochauflösend in Teileform), CSV-Stückliste, Bauplan-PDF (A4: Deckblatt mit Vorschau, Maßen, Plattenaufteilung und Farblegende, danach eine Seite pro Grundplatte mit Raster, Farbkürzeln und Koordinaten). Jeweils **Speichern** oder **Teilen**.

Die Stückliste ist auch in der App zu sehen (Listensymbol oben).

### Cutliner

1. Foto wählen, optional zuschneiden.
2. Ansicht oben umschalten: **Original**, **Mono**, **Konturen**.
3. **Schwellwert** – startet mit Otsu (Auto), manuell einstellbar, **Invertieren** tauscht Vorder- und Hintergrund.
4. **Vereinfachung** (Epsilon), **Linien & Bögen** (ersetzt Konturen durch ideale Geraden und Kreisbögen), unter **Mehr**: Glättung und Mindestgröße.
5. Werkzeugleiste rechts:
   * **Auswählen** – Kontur antippen (Fingertoleranz, Treffer auf der Linie). Erneutes Tippen hebt die Auswahl auf.
   * **Lasso** – Konturen mit einem Finger umkreisen. Ausgewählt werden die, die ganz innerhalb liegen.
   * **Maßstab** – zwei Punkte mit bekanntem Abstand antippen und die echte Länge in mm eingeben.
   * **Löschen** und **Auswahl aufheben** erscheinen, sobald etwas ausgewählt ist.
   * **Export** – SVG speichern oder teilen.
6. Zwei Finger zoomen und verschieben immer, in jedem Werkzeug. Tippen auf die Arbeitsfläche klappt das Einstellungs-Panel ein.

**SVG-Format:** Mit Maßstab sind `width`/`height` in mm angegeben, die `viewBox` ebenfalls in mm (1 Einheit = 1 mm). Inkscape, LightBurn und andere Laser-Software öffnen die Datei damit in Originalgröße. Ohne Maßstab wird in Pixeln exportiert (die App weist darauf hin). Pro Kontur ein `<path>` mit `fill="none"` und dünner Linie, Löcher als eigene Pfade, Bögen als echte `A`-Befehle. Beispiel: [docs/screenshots/cutliner-sample.svg](docs/screenshots/cutliner-sample.svg).

---

## Selbst bauen

Voraussetzungen: JDK 17+ und Android SDK (Plattform 37). Den SDK-Pfad entweder in `local.properties` (`sdk.dir=…`) eintragen oder `ANDROID_HOME` setzen.

```bash
./gradlew assembleDebug
```

Die APKs liegen danach unter `app/build/outputs/apk/debug/`.

```bash
./gradlew testDebugUnitTest
```

Die Unit-Tests decken ab: CIEDE2000 (Referenzwerte nach Sharma), Farbzuordnung und LUT, Raster/Abtastung/Quantisierung, CSV, PNG-Export und PDF-Seiten (mit Robolectric gerendert), Linien-/Bogen-Fit, Konturauswahl, SVG-Genauigkeit (viewBox/mm) sowie grobe Laufzeiten.

### Screenshots neu erzeugen

```bash
./gradlew testDebugUnitTest --tests '*Screenshot' -Dbrickline.screenshotDir=$PWD/docs/screenshots
```

Für den Cutliner nutzt der Screenshot-Test einen reinen Kotlin-Ersatz für OpenCV, denn das OpenCV-Paket enthält nur Android-Binärdateien.

### Farbpalette aktualisieren

`app/src/main/assets/palette.json` wird von `tools/build_palette.py` aus den öffentlichen Rebrickable-CSV-Downloads erzeugt und ist eingecheckt. Das Skript braucht nur die Python-Standardbibliothek:

```bash
python3 tools/build_palette.py --refresh
```

Mit `REBRICKABLE_API_KEY` liest das Skript BrickLink- und LEGO-IDs direkt aus der Rebrickable-API. Ohne Key kommen sie aus der LDraw-Farbtabelle und aus `tools/color_overrides.csv`. Pro Farbe gespeichert werden: Name, RGB, Rebrickable-ID, BrickLink-ID, LEGO-ID/-Name, Oberfläche, aktuell/ausgelaufen und die Teile, in denen sie produziert wurde.

**Hinweis:** Die RGB-Werte sind Näherungen der Community-Datenbanken. Echte Teile sehen je nach Licht, Charge und Oberfläche anders aus. Bei 14 neueren oder seltenen Farben ist keine BrickLink-ID hinterlegt (in der CSV bleibt das Feld leer).

---

## Leistung

Gemessen auf der JVM mit 4 Kernen in der CI-Umgebung (`PerformanceTest`). Smartphones sind etwa 2–4× langsamer.

| Schritt | Zeit |
|---|---|
| 32³-Farbtabelle (LUT), 73 Farben, CIEDE2000, ein Thread | ~370 ms (in der App parallel, wird zwischengespeichert) |
| Mosaik 96×64 aus 2048×1536, erster Lauf inkl. Abtastung und LUT | ~160 ms |
| Mosaik 96×64 nach Reglerbewegung (Abtastung und LUT im Cache) | 1–2 ms |
| Mosaik 96×64 mit „max. 12 Farben“ | ~90 ms |
| Mosaik 256×192 | ~35 ms |
| Linien & Bögen für eine Kontur mit 2000 Punkten | ~3 ms |

Alle Berechnungen laufen auf `Dispatchers.Default` mit 150 ms Entprellung. Veraltete Läufe werden abgebrochen (`collectLatest`), Eingabebilder werden auf höchstens 2048 px lange Kante verkleinert. So bleiben die Regler flüssig.

---

## Aufbau

```
app/src/main/java/com/artvanced/brickline/
  ui/glass/        GlassPanel, GlassButton, GlassSlider, GlassTabBar, GlassSheet, … ("Liquid Glass", Haze)
  ui/brickifier/   Screen + ViewModel, Palette und Stückliste
  ui/cutliner/     Screen + ViewModel, Zeichenfläche, Gesten
  ui/common/       Zuschnitt, Bildquelle (Fotoauswahl/CameraX), Zoom, Export-Panel
  core/image/      Laden (EXIF, max. 2048 px), Zuschnitt
  core/color/      CIELAB, CIEDE2000, Palette, 32³-LUT
  core/mosaic/     Raster, Flächenmittelung, Quantisierung, Dithering, Renderer
  core/contour/    OpenCV-Pipeline, Linien-/Bogen-Fit, Geometrie, Auswahl
  export/          PNG, CSV, PDF, SVG, Dateien/Teilen
tools/build_palette.py
.github/workflows/android.yml
```

Entscheidungen, die die Vorgabe offenließ, stehen in [DECISIONS.md](DECISIONS.md).

## Lizenzen und Hinweise

* Schrift **Inter** – SIL Open Font License 1.1 (`app/src/main/assets/Inter-OFL.txt`).
* Farb- und Teiledaten: [Rebrickable](https://rebrickable.com/downloads/), LDraw `LDConfig.ldr`.
* LEGO® ist eine Marke der LEGO Gruppe. Diese App wird von der LEGO Gruppe weder unterstützt noch autorisiert.
