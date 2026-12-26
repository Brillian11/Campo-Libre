<div align="center">

<img src="app/src/main/res/drawable/ic_nomad_icon_1797788884076.jpg" alt="Campo Libre App Icon" width="112" height="112" style="border-radius: 24px;" />

# Campo Libre

### Offline-First Field Research, Local AI RAG, Knowledge Library, Navigation, Weather & Survival Companion for Android

[![Build Android APK](https://github.com/Brillian11/campo-libre/actions/workflows/build_apk.yml/badge.svg)](https://github.com/Brillian11/campo-libre/actions/workflows/build_apk.yml)
![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack_Compose-Material_3-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)
![Android](https://img.shields.io/badge/Android-API_24%E2%80%9337-3DDC84?style=flat-square&logo=android&logoColor=white)
![MapLibre](https://img.shields.io/badge/MapLibre-13.6.1-2D6CDF?style=flat-square)
![llama.cpp](https://img.shields.io/badge/llama.cpp-On--Device_GGUF-FF6F00?style=flat-square)
![Android Auto](https://img.shields.io/badge/Android_Auto-Car_App_1.7-00897B?style=flat-square)

<br />

<img src="app/src/main/res/drawable/img_field_hero_1797788879940.jpg" alt="Campo Libre Field Companion Banner" width="100%" />

</div>

---

## Overview

**Campo Libre** is an all-in-one, offline-first Android field companion inspired by [Project NOMAD](https://github.com/Crosstalk-Solutions/project-nomad). Built natively in **Kotlin** and **Jetpack Compose**, it brings together local AI chat with dense-vector RAG, an offline encyclopedia/PDF/EPUB/OpenZIM/Kolibri library, 50+ language neural translation, offline vector/satellite/topo mapping with turn-by-turn navigation and Android Auto, Zoom Earth–style global weather & live radar layers, a 12-tool emergency & survival toolkit, a LAN Wi-Fi field server, an open-access content store, and 20 built-in offline games—all inside a single Android app.

---

## Table of Contents

- [Screenshots](#-screenshots)
- [Core Features](#-core-features)
  - [1. Dual-Model Offline AI & Semantic RAG (`Ask`)](#1-dual-model-offline-ai--semantic-rag-ask)
  - [2. Offline Library, PDF, EPUB & OpenZIM Readers (`Library`)](#2-offline-library-pdf-epub--openzim-readers-library)
  - [3. Offline Maps, Navigation & Android Auto (`Map`)](#3-offline-maps-navigation--android-auto-map)
  - [4. Global Weather, Live Radar & Hazard Tracking](#4-global-weather-live-radar--hazard-tracking)
  - [5. 12-Tool Field & Emergency Toolkit](#5-12-tool-field--emergency-toolkit)
  - [6. Offline Translator & Word Dictionary](#6-offline-translator--word-dictionary)
  - [7. Open-Access Store & AI Model Hub (`Store`)](#7-open-access-store--ai-model-hub-store)
  - [8. Campo Libre LAN Field Server (Wi-Fi Web UI)](#8-campo-libre-lan-field-server-wi-fi-web-ui)
  - [9. 20 Built-In Offline Field Games (`Games`)](#9-20-built-in-offline-field-games-games)
  - [10. Settings, Localization, Engine Governor & Storage](#10-settings-localization-engine-governor--storage)
- [Tech Stack & Architecture](#-tech-stack--architecture)
- [Automated APK Builds (CI/CD)](#-automated-apk-builds-cicd)
- [Project Structure](#-project-structure)
- [Getting Started](#-getting-started)
- [Data Sources & Open-Source Credits](#-data-sources--open-source-credits)

---

## 📸 Screenshots

| Illustrated Field Guide | PDF Research Reader | Local AI Model Store |
| :---: | :---: | :---: |
| <img src="public/assets/aistudio/screenshot_1_efcc2048.png" width="240" alt="Off-Grid Solar and SOS Field Guide" /> | <img src="public/assets/aistudio/screenshot_2_68f11154.png" width="240" alt="Offline PDF Research Reader" /> | <img src="public/assets/aistudio/screenshot_2_58e70eea.png" width="240" alt="Local GGUF AI Model Detail Page" /> |

| Satellite & Offline Map | Distance & Area Measurement | Weather & Precipitation Radar |
| :---: | :---: | :---: |
| <img src="public/assets/aistudio/screenshot_2_5ef23c63.png" width="240" alt="Satellite Offline Map" /> | <img src="public/assets/aistudio/screenshot_3_49060da0.png" width="240" alt="Map Distance Measurement Tool" /> | <img src="public/assets/aistudio/WhatsApp_Image_2026-12-26_at_05.50.53__1__4d4e6ec2.jpeg" width="240" alt="Weather Precipitation Radar Overlay" /> |

| Settings & Localization |
| :---: |
| <img src="public/assets/aistudio/screenshot_1_09f4f808.png" width="240" alt="Settings Screen" /> |

---

## ✨ Core Features

### 1. Dual-Model Offline AI & Semantic RAG (`Ask`)
- **On-Device GGUF Inference**: Runs quantized open-weight LLMs (Qwen, SmolLM2, Gemma, Llama, and more) completely privately on CPU via `llama.cpp` (`llama-android`).
- **Dedicated Embedding Model Support**: Pair any local chat LLM with a separate quantized embedding model (EmbeddingGemma, MiniLM, Nomic, BGE) for dense vector semantic retrieval (`ChunkVectorEntity`) across your entire offline Library.
- **Hybrid Retrieval & Online Research Mode**: Works seamlessly with local RAG, a clean keyword/FTS offline Search fallback when no LLM is loaded, and optional cloud AI assistance (via Firebase AI Logic) when connected.
- **Rich Chat UX**: Multi-session chat history, clickable source citations, image attachments (`ChatImageStore`), markdown rendering, and single-tap Text-to-Speech **Listen / Pause** playback.
- **GGUF Inspector & Capability Advisor**: Inspect model metadata, quantization, and estimated RAM usage directly before loading, with safety warnings for low-RAM devices.
- **RAM-Safe Engine Governor**: Live memory monitoring with **Eco**, **Balanced**, **Fast**, and **Max Mode** profiles (optional Do Not Disturb focus) plus a built-in multi-thread CPU benchmark.

### 2. Offline Library, PDF, EPUB & OpenZIM Readers (`Library`)
- **Native PDF Reader**: Powered by `PdfRenderer` with real thumbnail previews, white-paper reading lock, pinch zoom, page scrubbing, and auto-hiding fullscreen chrome.
- **EPUB & Ebook Support**: Import local PDF/EPUB files or scan folders via Android Storage Access Framework (SAF) for indexing and reading.
- **Multi-Language Illustrated Field Guides**: Built-in survival, first-aid, knots & ropework, shelter & fire, water & food, and solar/radio signaling guides with schematic vector diagrams and zoomable illustrations.
- **Unified OpenZIM Archive Reader**: Reads compressed `.zim` knowledge archives (Wikipedia, Wikimed, survival wikis) using native **Zstandard (`zstd-jni`)** and **XZ/LZMA** cluster decompression with SQLite FTS4 full-text search and recent history.
- **Kolibri Curriculum Reader**: Compatible with Learning Equality Kolibri educational channels and offline lessons.
- **Highlights, Clippings & Ask-from-Passage**: Highlight passages, save field clippings with notes, or send any section directly to the AI chat.

### 3. Offline Maps, Navigation & Android Auto (`Map`)
- **MapLibre Native 13.6.1**: Fast vector and raster map engine supporting **10 map styles**:
  - `Dark`, `Street`, `Topo` (OpenTopoMap), `Satellite` (Esri World Imagery), `Hybrid`, `Live Sat`, `Trails` (CyclOSM), `Marine` (OpenSeaMap), `Night Lights` (NASA VIIRS), and user-defined `Custom` tile layers.
- **3D Terrain Relief**: Global elevation hillshading and 3D terrain via Mapzen Terrarium DEM tiles.
- **Offline Region Downloads**: Download map areas for off-grid use with background foreground-service progress (`NomadDownloadService`).
- **Turn-by-Turn Routing**: Road (`Drive`), `Walk`, and `Bike` routing powered by Valhalla & OSRM with voice guidance, auto-reroute, auto-PiP (Picture-in-Picture), wake-on-turn, and **custom start origin** selection.
- **Android Auto Support**: Integrated `CarAppService` (`NomadCarAppService`) providing car dashboard navigation and map templates.
- **Tracks, Pins & Measurements**: Record GPS breadcrumb tracks in the background (`NomadLocationService`), drop customizable pins with photos and category icons, measure multi-leg distances/areas, and export/import **GPX** & **JSON**.
- **Deep Link & Traffic Support**: Opens `geo:`, `google.navigation:`, and Google Maps URLs (including `maps.app.goo.gl`), plus optional live traffic congestion and road incident overlays.
- **POI Search & Geocoding**: Powered by Overpass API, Nominatim, and Photon (Komoot).

### 4. Global Weather, Live Radar & Hazard Tracking
- **10 Overlay Modes**:
  - `Radar` (live & nowcast RainViewer tiles)
  - `Precipitation` (smooth rain swaths without dark outlines, zoom-consistent across scales)
  - `Wind` (**Speed** / **Gusts**) with high-density animated vector streamlines (640 particles with curved trail histories)
  - `Temperature` (**Actual** / **Feels Like**)
  - `Humidity` (**Relative Humidity** / **Dew Point** / **Wet Bulb**)
  - `Pressure` (diverging red-cream-blue field, white 4-hPa isobars & synoptic **H**/**L** center markers)
  - `Cloud Cover`, `UV Index`, `Air Quality` (US AQI), and `Off`
- **Multi-Model Sources**: Open-Meteo (Blend, **ECMWF**, **GFS**, **DWD ICON**), plus custom endpoint option.
- **Zoom Earth–Inspired Details**: Adaptive Natural Earth coastlines and national borders rendered above heatmaps, subtle solar night terminator, interactive forecast timeline ruler with collision-free tick labels, pinpoint spot weather callout bubbles (including `"No Radar Data"` in uncovered radar zones), and detailed analytics charts.
- **Active Hazard Telemetry**: Automatically surfaces **NASA EONET** wildfire/storm events, **GDACS** tropical cyclone advisories, and **NOAA / NWS** severe weather alerts directly on the map.
- **Offline Caching & Units**: Caches global/regional weather grids for offline viewing and supports **Celsius** (`°C · km/h · mm`) and **Fahrenheit** (`°F · mph · in`).

### 5. 12-Tool Field & Emergency Toolkit
Accessible anywhere inside the app with live Android hardware sensors:

| Tool | Category | Capabilities |
| :--- | :--- | :--- |
| **Compass** | Navigation | True & Magnetic North, declination offset, bearing lock |
| **GNSS & Sky** | Navigation | Live satellite skyplot, NOAA sunrise/sunset, moon phase & golden hour |
| **Grid & Coords** | Navigation | Bidirectional **MGRS**, **UTM**, **DMS**, and **DD** converter |
| **Barometer** | Sensors | Barometric altimeter, QNH calibration & 3-hour pressure storm watch |
| **Clinometer** | Sensors | Live slope angle, grade `%`, and avalanche risk bands |
| **SOS & Torch** | Signal & Units | Morse code light beacon, emergency strobe & screen flash |
| **Water & Units** | Signal & Units | Bleach disinfection dosing, distance & temperature calculators |
| **Emergency Hub** | Emergency | ICE medical ID card, SMS check-in, SOS audio whistle/siren & safety timer |
| **Kits & Dialer** | Emergency | 72-hour Go-Bag, SAR checklists & 65-country emergency numbers |
| **Field SITREP** | Field Ops | Timestamped incident log with MGRS coordinates & CSV/GeoJSON export |
| **Travel Desk** | Travel | Offline-cached 36-currency FX converter, power plugs & world clocks |
| **Translator** | Language | Quick launch to offline translator & word dictionary |

### 6. Offline Translator & Word Dictionary
- **50+ Languages Offline**: On-device neural machine translation powered by **Google ML Kit Translate** with automatic language-pack downloads and live progress tracking.
- **Built-In Word Dictionary**: Instant per-word offline definitions and lexicon lookups unified inside the same screen.

### 7. Open-Access Store & AI Model Hub (`Store`)
Play Store–style browsing, detail pages, cached catalogs, and daily background sync (`StoreRepoSyncJobService`) across 10 curated categories:
`For you` · `AI Models` · `Research` · `Survival` · `DIY & Craft` · `Cooking` · `Medical` · `Army & Field` · `Learn` · `Kolibri`

- **Open-Access Research PDFs**: Search and download legal open-access papers and public-domain manuals straight into your Library from **OpenAlex**, **arXiv**, **Europe PMC / PubMed Central**, **bioRxiv & medRxiv**, **Semantic Scholar**, **DOAJ**, **Zenodo**, **HAL**, **Internet Archive**, **OpenLibrary**, and **Unpaywall**.
- **Field Knowledge Packs**: Direct HTTPS downloads of **Kiwix OpenZIM** archives and **Kolibri** channels.
- **Local AI Model Hub**: Browse RAM-filtered **Hugging Face** quantized GGUF chatbot models and dedicated RAG embedding models.

### 8. Campo Libre LAN Field Server (Wi-Fi Web UI)
- **Local Wi-Fi Hosting**: Embedded HTTP server (`NomadFieldServer`) running as a foreground service (`NomadServerService`).
- **Secure Sharing & Discovery**: Password-protected access, **QR code** connection sheet (`NomadQrEncoder`), and local **mDNS / NSD** peer discovery.
- **Browser Web UI**: Any phone, tablet, or laptop on the same Wi-Fi/hotspot can browse your Library, read PDFs and Field Guides, explore OpenZIM archives, and optionally upload files back to your device.

### 9. 20 Built-In Offline Field Games (`Games`)
Playable 100% offline with search, categories, persistent saved progress, and high scores:

| Category | Games |
| :--- | :--- |
| **Board & Strategy** | Camp Chess (vs Bot / 2P), Field Reversi (Othello), Field Checkers, Camp Four (Connect 4), Tactics X/O |
| **Card & Tile** | Camp Solitaire (Klondike), Mahjong Pairs (3-Layer Pyramid) |
| **Puzzle & Logic** | Classic Sudoku (9×9), Basecamp 2048, Field Sweep (Minesweeper), Lights Out, 15-Tile Slide |
| **Arcade & Skill** | Trail Snake, Trail Blocks, Reflex Lab (ms reaction timer) |
| **Memory & Word** | Simon Signal (light & sound), Gear Match, Word Scout (survival vocab) |
| **Field Skill & Trivia** | Morse Key Lab (audio keying & decoding quiz), Survival Quiz (first aid, nav, knots, radio) |

### 10. Settings, Localization, Engine Governor & Storage
- **Grouped Clean Settings**: Organized into Display & Language, Maps & Navigation, Weather, AI & Performance, Storage & Backup, Field Server, and System—using clean dropdown selectors.
- **6 Localized UI Languages**: English, Bahasa Indonesia, Español, Français, Deutsch, and العربية (**RTL**), with automatic Android system language sync.
- **Expedition Themes**: Low-glare **Expedition Dark** and **Daylight** themes with Material 3 styling.
- **Storage & Backup**: Zero-permission SAF folder mirroring (including SD cards) and full backup/restore via `NomadBackupManager`.

---

## 🛠️ Tech Stack & Architecture

- **Language**: 100% Kotlin (`2.4.21`)
- **UI**: Jetpack Compose (`BOM 2026.06.01`), Material Design 3, edge-to-edge adaptive layouts
- **Architecture**: MVVM (`NomadViewModel`) with Kotlin Coroutines, `StateFlow`, and modular engine/client classes under `core/`
- **Local Database**: **Room (`2.7.0`)** with 14 entities (`KnowledgeDocEntity`, `DocumentChunkEntity`, `ChunkVectorEntity`, `FieldPinEntity`, `FieldTrackEntity`, `PackEntryEntity`, `ChatSessionEntity`, `AskRecordEntity`, `RoadmapTaskEntity`, `BenchmarkResultEntity`, `ArticleHighlightEntity`, `FieldSitrepEntity`, `ChecklistGroupEntity`, `ChecklistItemEntity`) + **DataStore Preferences**
- **AI & ML**: `llama-android` (`llama.cpp` GGUF chat + embeddings), Google ML Kit Translate (`17.0.3`), Firebase AI Logic
- **Maps & Automotive**: MapLibre Android SDK (`13.6.1`), AndroidX Car App Library (`1.7.0`), Valhalla/OSRM routing
- **Archives & Networking**: `zstd-jni`, `org.tukaani:xz`, SQLite FTS4, OkHttp, Retrofit, Moshi, Coil
- **Background Services**: `NomadLocationService` (GPS/nav), `NomadDownloadService` (downloads), `NomadServerService` (LAN server), `StoreRepoSyncJobService` (catalog sync)
- **Testing**: JUnit 4 & **Robolectric (`4.16.1`)** local JVM test suite (including weather precipitation, pressure isobar, sub-mode, and zoom consistency tests)

---

## 🚀 Automated APK Builds (CI/CD)

This repository includes a GitHub Actions workflow at [`.github/workflows/build_apk.yml`](.github/workflows/build_apk.yml) that automatically compiles a debug APK on every push to `main`/`master`, every pull request, or manually via **Actions → Run workflow**:

1. Sets up JDK 17 with Gradle caching.
2. Prepares `debug.keystore` (decoding `debug.keystore.base64` if present, otherwise generating a standard debug keystore).
3. Runs `./gradlew assembleDebug --no-daemon`.
4. Uploads **`campo-libre-debug-apk`** as a downloadable artifact (retained for 30 days).

To download the latest APK: open the **Actions** tab on GitHub → select the latest green workflow run → download **`campo-libre-debug-apk`** under **Artifacts**.

---

## 📦 Project Structure

```text
.
├── .github/workflows/
│   └── build_apk.yml             # Automated GitHub Actions debug APK builder
├── app/
│   ├── src/main/
│   │   ├── assets/               # MapLibre style JSONs & Natural Earth coastlines GeoJSON
│   │   ├── java/com/example/
│   │   │   ├── auto/             # Android Auto CarAppService
│   │   │   ├── core/             # 65 engines: AI/RAG, ZIM/Kolibri, Weather, Maps, LAN Server, Toolkit
│   │   │   ├── data/             # Room DB (14 entities), repository, preferences, seed guides & translations
│   │   │   └── ui/
│   │   │       ├── components/   # 42 reusable components: Toolkit, Weather, Charts, Readers, Nav HUD
│   │   │       ├── screens/      # Ask, Library, Map, Games, Store, Settings, About, ZIM/Kolibri readers
│   │   │       ├── store/        # Store catalog & 20 built-in offline games
│   │   │       └── theme/        # Material 3 colors, typography & Expedition Dark/Light themes
│   │   └── res/                  # App icon, field guide illustrations, map previews, strings
│   └── src/test/                 # Robolectric & JUnit unit tests
├── gradle/libs.versions.toml     # Dependency version catalog
├── public/assets/aistudio/       # App screenshots
├── build.gradle.kts
├── metadata.json
└── settings.gradle.kts
```

---

## 💻 Getting Started

1. Clone the repository:
   ```bash
   git clone https://github.com/Brillian11/campo-libre.git
   cd campo-libre
   ```
2. Open the project in **Android Studio** (or build via CLI with JDK 17):
   ```bash
   ./gradlew assembleDebug
   ```
3. Run the local JVM & Robolectric test suite:
   ```bash
   ./gradlew :app:testDebugUnitTest
   ```
4. *(Optional)* Copy `.env.example` to `.env` if configuring optional Firebase/API secrets for cloud features. All core offline features (Library, Field Guides, ZIM reader, local GGUF AI, Translator, Toolkit, Games, LAN server, and offline maps) work without any API keys.

---

## 🙏 Data Sources & Open-Source Credits

- **Architecture Inspiration**: Project NOMAD (Crosstalk Solutions)
- **AI & Language**: `llama.cpp` / `llama-android`, Qwen, SmolLM2, Gemma, Llama, EmbeddingGemma, MiniLM, Nomic, BGE, Google ML Kit Translate
- **Research & Knowledge**: OpenAlex, arXiv, Europe PMC / PubMed Central, bioRxiv, medRxiv, Semantic Scholar, DOAJ, Zenodo, HAL Open Archive, Internet Archive, OpenLibrary, Unpaywall, Wikipedia & Wikimedia Commons, Kiwix / OpenZIM, Kolibri Studio, Hugging Face Hub
- **Maps & Routing**: MapLibre Native Android, OpenFreeMap, OpenTopoMap, CyclOSM, OpenSeaMap, Esri World Imagery / Ocean / Reference Layers, Mapzen Terrarium DEM (AWS), Overpass API, Nominatim, Photon (Komoot), Valhalla, OSRM, Waze Live Map
- **Weather & Hazards**: Open-Meteo (ECMWF, GFS, DWD ICON, Air Quality), RainViewer, NASA EONET & Earthdata GIBS, GDACS, NOAA / NWS
- **Core Libraries**: Jetpack Compose, Material 3, AndroidX Room, DataStore, Car App, Zstandard (`zstd-jni`), XZ, Coil, OkHttp, Retrofit, Moshi
