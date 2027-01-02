<p align="center">
  <img src="docs/cadence_logo.jpg" alt="Cadence Logo" width="128" style="border-radius: 28px;" />
</p>

<h1 align="center">Cadence</h1>

<p align="center">
  <img src="https://img.shields.io/github/license/ksisodiya90/cadence-podcasts?style=for-the-badge" alt="License" />
  <img src="https://img.shields.io/badge/Android-8.0%20--%2016-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Platform" />
  <img src="https://img.shields.io/badge/Version-2.9.0-C83E2B?style=for-the-badge" alt="Version" />
</p>

**Cadence** is a modern, open-source **Material 3 Expressive** podcast player for **Android**, built with Kotlin and Jetpack Compose. It pairs fluid spring-driven gestures and adaptive artwork theming with **100% on-device offline transcription**, **word-by-word synced transcripts**, and **5-tier podcast chapters**.

---

## Features

- **Material 3 Expressive UI & Gestures** — Fluid swipe-up / swipe-down Now Playing dock, floating bottom playing pill, animated waveform scrubber, organic library shapes, and spring-physics micro-interactions.
- **100% On-Device Offline Transcription** — Download and transcribe any episode locally right on your phone using Vosk ASR + Android `MediaExtractor`/`MediaCodec` (one-time ~41 MB offline speech model — private, free, no cloud APIs).
- **Word-by-Word Synced Transcripts** — Real-time karaoke-style word highlighting with zero layout jitter, tap any word to seek, manual-scroll yield with a floating *Jump to current* pill, and in-transcript search with match navigation.
- **5-Tier Chapters + Automatic Logical Chapters** — Supports Podcasting 2.0 JSON chapters, Podlove Simple Chapters, MP3 ID3v2 (`CHAP`/`CTOC`), show-note timestamps, and automatic on-device logical chapters generated from local transcripts (TextTiling + acoustic pauses + transition cues).
- **Multi-Source Free Discovery** — Browse **Chapters & CC** (Podcasting 2.0 spotlight), **Apple Charts**, **Podverse**, and **fyyd**, or paste any RSS feed URL directly.
- **Themes & Personalization** — System, Light, Dark, and **AMOLED Pure Black** modes, plus Material You dynamic wallpaper colors or curated accent palettes and dynamic artwork-tinted player/show screens.
- **Downloads, Queue, Sync & Android Auto** — Offline downloads with auto-cleanup rules, playback speed & silence trimming, sleep timer, OPML import/export, **gPodder / Nextcloud** sync, and **Android Auto** support.

---

## Download

- **Released APKs**: [GitHub Releases](https://github.com/ksisodiya90/cadence-podcasts/releases) (check the available release version; it may differ from `main`).
- **Hosted APK**: [Cadence download page](https://cadence-android-824792569744.asia-southeast1.run.app) (verify the version offered before installing).
- **Release architecture**: ARM64 (`arm64-v8a`); debug builds also support `x86_64` emulators.
- **Package ID**: `com.cadence.podcasts` (Android 8.0 / API 26+)

---

## Screenshots

<p align="center">
  <img width="210" alt="Home (Dark AMOLED)" src="docs/screenshots/home_dark.png" />
  <img width="210" alt="Now Playing" src="docs/screenshots/now_playing_dark.png" />
  <img width="210" alt="Word-Synced Transcript" src="docs/screenshots/transcript_dark.png" />
  <img width="210" alt="Chapters Sheet" src="docs/screenshots/chapters_dark.png" />
</p>
<p align="center">
  <img width="210" alt="Discover (Light)" src="docs/screenshots/discover_light.png" />
  <img width="210" alt="Library (Light)" src="docs/screenshots/library_light.png" />
  <img width="210" alt="Episode Detail" src="docs/screenshots/episode_detail_dark.png" />
  <img width="210" alt="Appearance Settings" src="docs/screenshots/appearance_dark.png" />
</p>

---

## Building from Source

```bash
git clone https://github.com/ksisodiya90/cadence-podcasts.git
cd cadence-podcasts
./gradlew assembleDebug
```

To build a release APK, provide your signing keystore environment variables (`SIGNING_STORE_FILE`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`) and run:

```bash
./gradlew assembleRelease
```

---

## Credits & License

Cadence is forked from the open-source [aimok04/podium](https://github.com/aimok04/podium) project and licensed under the **[GNU General Public License v3.0 or later](LICENSE)**.
