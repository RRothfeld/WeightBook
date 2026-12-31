# WeightBook

**English** · [Deutsch](docs/README.de.md) · [Français](docs/README.fr.md)

**A minimalist, offline-first weight diary & BMI tracker for Android — free, ad-free, 100% offline & Open Source (FOSS).**

[![License: MIT](https://img.shields.io/badge/License-MIT%20(FOSS)-0F8B77.svg)](LICENSE)
[![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84.svg)](#installation)
[![No Ads or Tracking](https://img.shields.io/badge/Ads%20%26%20Tracking-None-2E7D32.svg)](#privacy--foss)
[![Languages](https://img.shields.io/badge/Languages-EN%20%7C%20DE%20%7C%20FR-2BB69E.svg)](#features)
[![Latest Release](https://img.shields.io/badge/Release-v1.0.1-E2A24B.svg)](https://github.com/RRothfeld/WeightBook/releases/latest)

---

> ### Download the Latest Android APK
>
> **[Download WeightBook-v1.0.1.apk (GitHub Release)](https://github.com/RRothfeld/WeightBook/releases/latest/download/WeightBook-v1.0.1.apk)**
>
> All releases: **[GitHub Releases](https://github.com/RRothfeld/WeightBook/releases/latest)** · Direct file in repo: [`apk/WeightBook-v1.0.1.apk`](apk/WeightBook-v1.0.1.apk)

---

## Privacy & FOSS

- **100% Free & Open Source:** Licensed under the [MIT License](LICENSE) — the entire source code is publicly auditable.
- **No Ads, No Subscriptions, No In-App Purchases.**
- **Zero Tracking & No Account:** No analytics SDKs, no cloud lock-in, no sign-up required.
- **100% Offline:** WeightBook does not even request the `INTERNET` permission in [`AndroidManifest.xml`](app/src/main/AndroidManifest.xml). All weight entries stay strictly on your device and can be backed up anytime as open UTF-8 CSV files.

## Screenshots

| Overview, Chart & Forecast | Weight Diary | Home Screen Widgets (`1×1`–`4×1`) | Settings & Languages |
| :---: | :---: | :---: | :---: |
| ![Overview screen](docs/screenshots/en/01_overview.png) | ![Weight diary](docs/screenshots/en/02_diary.png) | ![Home screen widgets](docs/screenshots/en/03_widgets.png) | ![Settings screen](docs/screenshots/en/04_settings.png) |

## Features

- **Multiple Profiles:** Track one or more people, each with their own height, target weight, and dedicated home screen widgets.
- **Fast Weight Logging & Diary:** Log multiple entries per day with `−1`, `−0.1`, `+0.1`, and `+1` quick-step buttons or direct input. Entries are grouped cleanly by month with monthly averages, BMI badges, and deltas to the previous measurement.
- **Resizable Edge-to-Edge Widget (`1×1`–`4×1`):** Full-bleed touch zones with zero outer padding. Adjust from your last saved weight and **tap the weight itself to save** directly from the home screen — `−` / `+` (`±0.1`) in **`1×1`**, and full **`±1` & `±0.1`** controls in **`2×1`**, **`2×2`**, and **`3×1` / `4×1`**, with instant 3-state color feedback (synced → teal unsaved → green saved) in light and dark themes.
- **Interactive Overview & Charts:** Switch freely between `7D`, `30D`, `3M`, `6M`, `1Y`, and `All`, and toggle between **individual data points** and **averages** (by **day**, **week**, or **month**), with tap-to-inspect details and period statistics.
- **BMI & Goal Tracking:** Live WHO BMI calculation with normal weight range (optionally shaded right inside the chart), target weight progress bar, and a **30-day linear trend forecast** estimating your target arrival date.
- **Flexible Units:** Switch seamlessly between **kg** and **lb** at any time.
- **Daily Weigh-In Reminder:** Optional local notification at your chosen time with a toggle to skip the reminder when you already logged today.
- **CSV Export & Import:** Export all profiles together as UTF-8 CSV and import backups with duplicate-free merging — including automatic detection and import of **WeightFit** CSV files into the active profile.
- **Multilingual & Themes:** Available in **English**, **Deutsch**, and **Français** (automatic system language or selectable directly in Settings), with Dark, Light, and System themes.

## Installation

Requires **Android 8.0 (API 26)** or newer.

1. Download the latest APK using the link above ([`WeightBook-v1.0.1.apk`](https://github.com/RRothfeld/WeightBook/releases/latest/download/WeightBook-v1.0.1.apk)).
2. Open the downloaded file on your Android phone (from your notification shade or *Downloads* app).
3. If prompted for the first time, allow **"Install unknown apps"** for your browser or file manager.
4. Tap **Install** — done!

> **Seamless Updates:** All official releases are signed with the same persistent release keystore. Newer APKs can be installed directly over your existing app without losing any recorded weight data.

## Build from Source

Requirements: JDK 17+ (JDK 21 recommended) and Android SDK (API 35).

```bash
./gradlew testDebugUnitTest
./gradlew assembleRelease
```

### Project Structure

- `app/src/main/java/de/weightbook/app/data/` – Room database, DataStore settings, repository
- `app/src/main/java/de/weightbook/app/domain/` – BMI calculator, 30-day linear trend & forecast (`WeightAnalytics`), chart aggregation (`WeightChartAggregator`), CSV codec (`WeightCsvCodec`)
- `app/src/main/java/de/weightbook/app/notifications/` – Daily local weigh-in reminder scheduler & receivers
- `app/src/main/java/de/weightbook/app/widget/` – Resizable Jetpack Glance widget (`1×1`–`4×1`) & profile configuration activity
- `app/src/main/java/de/weightbook/app/ui/` – Material 3 Jetpack Compose UI (Overview, Diary, Settings)

## License

This project is licensed under the [MIT License](LICENSE).

## AI Assistance Note

This app was developed with the assistance of **Google Antigravity (Gemini)**.
