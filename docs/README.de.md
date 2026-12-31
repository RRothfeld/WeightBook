# WeightBook

[English](../README.md) · **Deutsch** · [Français](README.fr.md)

**Minimalistisches Offline-First-Gewichtstagebuch & BMI-Tracker für Android – kostenlos, werbefrei, 100 % offline & Open Source (FOSS).**

[![Lizenz: MIT](https://img.shields.io/badge/Lizenz-MIT%20(FOSS)-0F8B77.svg)](../LICENSE)
[![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84.svg)](#installation)
[![Keine Werbung](https://img.shields.io/badge/Werbung%20%26%20Tracking-Keine-2E7D32.svg)](#datenschutz--foss)
[![Sprachen](https://img.shields.io/badge/Sprachen-EN%20%7C%20DE%20%7C%20FR-2BB69E.svg)](#funktionen)
[![Aktuelle Version](https://img.shields.io/badge/Release-v1.0.2-E2A24B.svg)](https://github.com/RRothfeld/WeightBook/releases/latest)

---

> ### Aktuelle Android-APK herunterladen
>
> **[WeightBook-v1.0.2.apk direkt herunterladen (GitHub Release)](https://github.com/RRothfeld/WeightBook/releases/latest/download/WeightBook-v1.0.2.apk)**
>
> Alle Releases: **[GitHub Releases](https://github.com/RRothfeld/WeightBook/releases/latest)** · Direkt im Repository: [`apk/WeightBook-v1.0.2.apk`](../apk/WeightBook-v1.0.2.apk)

---

## Datenschutz & FOSS

- **100 % kostenlos & Open Source:** Unter der [MIT-Lizenz](../LICENSE) veröffentlicht – der komplette Quellcode ist offen einsehbar.
- **Keine Werbung, keine Abos, keine In-App-Käufe.**
- **Kein Tracking & kein Account:** Keine Analyse-SDKs, keine Cloud-Pflicht, keine Anmeldung.
- **100 % Offline:** WeightBook fordert im [`AndroidManifest.xml`](../app/src/main/AndroidManifest.xml) **keine Internet-Berechtigung** an. Alle Gewichtsdaten bleiben ausschließlich lokal auf deinem Gerät und lassen sich jederzeit als offene UTF-8-CSV-Datei sichern.

## Beispiel-Screenshots

| Übersicht, Diagramm & Prognose | Gewichtstagebuch | Home-Screen-Widgets (`1×1`–`4×1`) | Optionen & Sprache |
| :---: | :---: | :---: | :---: |
| ![Übersicht](screenshots/de/01_uebersicht.png) | ![Gewichtstagebuch](screenshots/de/02_tagebuch.png) | ![Home-Screen-Widgets](screenshots/de/03_widgets.png) | ![Optionen und Sprache](screenshots/de/04_optionen.png) |

## Funktionen

- **Mehrere Profile:** Verwalte beliebig viele Personen mit eigener Körpergröße, eigenem Zielgewicht und eigenen Home-Screen-Widgets.
- **Schnelle Erfassung & Tagebuch:** Mehrere Messungen pro Tag möglich, bequem über `−1`, `−0,1`, `+0,1` und `+1` oder Direkteingabe. Im Tagebuch nach Monaten gruppiert inkl. Monatsdurchschnitt, BMI und Differenz zum vorherigen Eintrag.
- **Randloses Home-Screen-Widget (`1×1`–`4×1`):** Maximale Klickflächen bis direkt an den Widget-Rand. Ausgehend vom letzten Gewicht per `±` anpassen und **direkt auf die Gewichtszahl tippen zum Speichern** – **`−` / `+` (`±0,1`)** in **`1×1`** sowie alle 4 Schrittweiten (**`±1` & `±0,1`**) in **`2×1`**, **`2×2`** und **`3×1` / `4×1`**, mit klarem 3-Stufen-Farbfeedback (synchron → Petrol geändert → Grün gespeichert) im Hell- und Dunkelmodus.
- **Interaktive Übersicht & Diagramm:** Einstellbare Zeiträume (`7T`, `30T`, `3M`, `6M`, `1J`, `Alle`), umschaltbar zwischen **einzelnen Messpunkten** und **Durchschnitten** (**Tag / Woche / Monat**), mit Punkt-Details beim Antippen und Zeitraum-Kennzahlen.
- **BMI & Ziel-Fortschritt:** Live-BMI nach WHO-Kategorien inkl. Normalgewichtsbereich (optional als Zone direkt im Diagramm), Zielgewichtslinie, Fortschrittsbalken und **30-Tage-Trendprognose** zum geschätzten Zieldatum.
- **Einheiten-Wahl:** Jederzeit umschaltbar zwischen **kg** und **lb**.
- **Tägliche Wiege-Erinnerung:** Optionale lokale Benachrichtigung zu frei wählbarer Uhrzeit inkl. Option *„Nur erinnern, wenn heute noch nichts eingetragen wurde“*.
- **CSV-Export & -Import:** Exportiert alle Profile gemeinsam als UTF-8-CSV und importiert Backups duplikatfrei – inklusive automatischer Erkennung von **WeightFit-CSV-Dateien** (Import ins aktive Profil).
- **Mehrsprachig & Nachtmodus:** Verfügbar auf **Deutsch**, **English** und **Français** (automatisch oder direkt in den Optionen wählbar) mit Dunkel-, Hell- und System-Design.

## Installation

Voraussetzung: **Android 8.0 (API 26)** oder neuer.

1. Lade die aktuelle APK über den Download-Link oben herunter ([`WeightBook-v1.0.2.apk`](https://github.com/RRothfeld/WeightBook/releases/latest/download/WeightBook-v1.0.2.apk)).
2. Öffne die heruntergeladene Datei auf deinem Android-Smartphone (z. B. über die Benachrichtigungsleiste oder die *Downloads*-App).
3. Erlaube beim ersten Mal – falls Android danach fragt – in den Einstellungen einmalig **„Installation aus dieser Quelle zulassen“**.
4. Tippe auf **Installieren** – fertig!

> **Updates:** Alle offiziellen APKs werden mit demselben Release-Keystore signiert. Neuere Versionen kannst du einfach direkt über die bestehende App installieren – alle gespeicherten Gewichtsdaten bleiben dabei erhalten.

## Selbst bauen

Voraussetzungen: JDK 17+ (empfohlen JDK 21) und Android SDK (API 35).

```bash
./gradlew testDebugUnitTest
./gradlew assembleRelease
```

## Lizenz

Dieses Projekt steht unter der [MIT-Lizenz](../LICENSE).

## Hinweis zur KI-Nutzung

Diese App wurde mit Unterstützung von **Google Antigravity (Gemini)** entwickelt.
