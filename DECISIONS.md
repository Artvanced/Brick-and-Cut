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
