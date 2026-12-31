# WeightBook

[English](../README.md) · [Deutsch](README.de.md) · **Français**

**Un journal de poids et calculateur d'IMC minimaliste pour Android — gratuit, sans publicité, 100 % hors ligne et Open Source (FOSS).**

[![Licence : MIT](https://img.shields.io/badge/Licence-MIT%20(FOSS)-0F8B77.svg)](../LICENSE)
[![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84.svg)](#installation)
[![Sans pub ni suivi](https://img.shields.io/badge/Pub%20%26%20Tracking-Aucun-2E7D32.svg)](#vie-priv%C3%A9e--foss)
[![Langues](https://img.shields.io/badge/Langues-EN%20%7C%20DE%20%7C%20FR-2BB69E.svg)](#fonctionnalit%C3%A9s)
[![Dernière version](https://img.shields.io/badge/Version-v1.0.1-E2A24B.svg)](https://github.com/RRothfeld/WeightBook/releases/latest)

---

> ### Télécharger la dernière APK Android
>
> **[Télécharger WeightBook-v1.0.1.apk (GitHub Release)](https://github.com/RRothfeld/WeightBook/releases/latest/download/WeightBook-v1.0.1.apk)**
>
> Toutes les versions : **[GitHub Releases](https://github.com/RRothfeld/WeightBook/releases/latest)** · Fichier direct dans le dépôt : [`apk/WeightBook-v1.0.1.apk`](../apk/WeightBook-v1.0.1.apk)

---

## Vie privée & FOSS

- **100 % gratuit & Open Source :** Publié sous [licence MIT](../LICENSE) — tout le code source est ouvert et vérifiable.
- **Aucune publicité, aucun abonnement, aucun achat intégré.**
- **Aucun tracking & aucun compte :** Pas de SDK d'analyse, pas de cloud obligatoire, pas d'inscription.
- **100 % hors ligne :** WeightBook ne demande même pas l'autorisation `INTERNET` dans [`AndroidManifest.xml`](../app/src/main/AndroidManifest.xml). Toutes vos pesées restent strictement sur votre appareil et peuvent être sauvegardées à tout moment en CSV UTF-8.

## Captures d'écran

| Aperçu, Graphique & Prévision | Journal de poids | Widgets d'écran d'accueil (`1×1`–`4×1`) | Options & Langue |
| :---: | :---: | :---: | :---: |
| ![Aperçu](screenshots/fr/01_apercu.png) | ![Journal de poids](screenshots/fr/02_journal.png) | ![Widgets](screenshots/fr/03_widgets.png) | ![Options et langue](screenshots/fr/04_options.png) |

## Fonctionnalités

- **Plusieurs profils :** Suivez une ou plusieurs personnes, chacune avec sa propre taille, son poids cible et ses widgets dédiés.
- **Saisie rapide & Journal :** Enregistrez plusieurs pesées par jour avec `−1`, `−0,1`, `+0,1` et `+1` ou saisie directe. Historique regroupé par mois avec moyennes mensuelles, IMC et variation par rapport à la mesure précédente.
- **Widget bord à bord (`1×1`–`4×1`) :** Zones tactiles maximales jusqu'aux bords sans marge morte. Ajustez votre dernier poids et **touchez directement le poids pour enregistrer** — **`−` / `+` (`±0,1`)** en **`1×1`**, et les 4 pas (**`±1` & `±0,1`**) dès **`2×1`**, **`2×2`** et **`3×1` / `4×1`**, avec retour visuel en 3 états (synchronisé → turquoise modifié → vert enregistré) en thèmes clair et sombre.
- **Graphique interactif :** Périodes réglables (`7J`, `30J`, `3M`, `6M`, `1A`, `Tout`), bascule entre **mesures individuelles** et **moyennes** (**jour / semaine / mois**), inspection au toucher et statistiques de la période.
- **IMC & Suivi d'objectif :** Calcul d'IMC selon l'OMS avec zone de poids normal affichable dans le graphique, ligne d'objectif, barre de progression et **prévision linéaire sur 30 jours**.
- **Unités flexibles :** Basculez à tout moment entre **kg** et **lb**.
- **Rappel quotidien :** Notification locale optionnelle à l'heure de votre choix avec option pour l'ignorer si vous avez déjà saisi votre poids du jour.
- **Export & Import CSV :** Exportez tous les profils en CSV UTF-8 et importez sans doublons — avec détection automatique des fichiers CSV **WeightFit** dans le profil actif.
- **Multilingue & Thèmes :** Disponible en **Français**, **English** et **Deutsch** (langue système ou choix dans les options), avec thèmes Sombre, Clair et Système.

## Installation

Prérequis : **Android 8.0 (API 26)** ou plus récent.

1. Téléchargez la dernière APK via le lien ci-dessus ([`WeightBook-v1.0.1.apk`](https://github.com/RRothfeld/WeightBook/releases/latest/download/WeightBook-v1.0.1.apk)).
2. Ouvrez le fichier téléchargé sur votre smartphone Android (depuis les notifications ou *Téléchargements*).
3. Lors de la première installation, autorisez ponctuellement **« Installer des applis inconnues »** pour votre navigateur ou gestionnaire de fichiers.
4. Appuyez sur **Installer** — c'est prêt !

> **Mises à jour :** Toutes les APK officielles sont signées avec la même clé de release. Les nouvelles versions s'installent directement par-dessus l'ancienne sans perdre vos données.

## Compiler depuis les sources

Prérequis : JDK 17+ (JDK 21 recommandé) et Android SDK (API 35).

```bash
./gradlew testDebugUnitTest
./gradlew assembleRelease
```

## Licence

Ce projet est distribué sous [licence MIT](../LICENSE).

## Note sur l'utilisation de l'IA

Cette application a été développée avec l'aide de **Google Antigravity (Gemini)**.
