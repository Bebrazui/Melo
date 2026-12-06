<div align="center">

<img src="docs/media/icon.png" alt="Melo" width="112" height="112" />

# Melo

**Native Android & Desktop Music Player with On-Device Streaming, ByeDPI & Material 3 Expressive UI**

English | [Русский](README.ru.md)

[![Latest Release](https://img.shields.io/github/v/release/Bebrazui/Melo?style=for-the-badge&color=00875a&label=Release)](https://github.com/Bebrazui/Melo/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/Bebrazui/Melo/total?style=for-the-badge&color=1a73e8&label=Downloads)](https://github.com/Bebrazui/Melo/releases)
[![License](https://img.shields.io/github/license/Bebrazui/Melo?style=for-the-badge&color=444746)](LICENSE)
[![Stars](https://img.shields.io/github/stars/Bebrazui/Melo?style=for-the-badge&color=fbbc04)](https://github.com/Bebrazui/Melo/stargazers)

[![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3ddc84?style=flat-square&logo=android&logoColor=white)](https://github.com/Bebrazui/Melo/releases/latest)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.1-7f52ff?style=flat-square&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203%20Expressive-4285f4?style=flat-square&logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![Media3](https://img.shields.io/badge/AndroidX-Media3%20ExoPlayer-00875a?style=flat-square)](https://developer.android.com/media/media3)

<br />

[![Download APK](https://img.shields.io/badge/Download_Latest_APK-00875a?style=for-the-badge&logo=android&logoColor=white)](https://github.com/Bebrazui/Melo/releases/latest)
[![Report Bug](https://img.shields.io/badge/Report_Issue-444746?style=for-the-badge&logo=github&logoColor=white)](https://github.com/Bebrazui/Melo/issues/new)

</div>

---

## Overview

Melo is an open-source music player and streaming client for Android (with a companion Compose Desktop module). All search queries, stream extraction, audio DSP effects, and playback run directly on your device without intermediary proxy servers.

---

## Key Features

### Material 3 Expressive Interface
- Physics-based spring animations (`MotionScheme.expressive()`) with smooth morphing controls and shared transitions.
- Rotating Vinyl Record mode and full-screen player with real-time cover art palette theming.
- In-app UI scaling (75%–135%) for compact phones, tablets, and car head units.

### On-Device Streaming & Network Resilience
- Local YouTube Music and SoundCloud stream resolution powered by NewPipe Extractor and InnerTube.
- Automatic CDN/format fallback (`altAudioUrls`) on transient HTTP errors and stream cache stored in Room.
- Embedded native **ByeDPI** C/JNI SOCKS5 proxy with DNS-over-HTTPS (IPv4-first with round-robin IP rotation) and automatic network handover recovery.

### Audio Engine & DSP
- Equal-power **Crossfade** between tracks (`0–12 s` configurable in settings) with preloading and unified audio focus management.
- 10-band equalizer, presets, **Pure Acoustic**, 3D Surround virtualizer, bass boost, pitch shift, and playback speed control.

### Library, Sync & Discovery
- **YouTube Music Sync**: imports Liked Music (`VLLM`) and user playlists via InnerTube.
- **Cloud Sync**: optional Appwrite synchronization for playlists and favorites across devices.
- **Offline Mode**: multi-stream background downloader with progress notifications and automatic caching of favorites.
- **Synchronized Lyrics**: time-synced lyrics with tap-to-seek support.
- **Year Review & Music Map**: listening statistics, top artists/tracks, and taste breakdown rendered natively.

---

## Previews

<div align="center">
  <img src="docs/media/year_review.png" alt="Year Review" width="260" />
  <img src="docs/media/year_review_artists.png" alt="Top Artists" width="260" />
  <img src="docs/media/year_review_tracks.png" alt="Top Tracks" width="260" />
</div>

---

## Tech Stack

| Layer | Technologies |
|---|---|
| UI | Jetpack Compose, Material 3 Expressive, Compose Navigation, Coil |
| Playback | AndroidX Media3 (ExoPlayer), `MediaSessionService`, custom DSP `AudioProcessor` |
| Audio Effects | Equalizer, Virtualizer, Equal-power dual-player Crossfade |
| Extraction | NewPipe Extractor, InnerTube API |
| Network | OkHttp 4, DNS-over-HTTPS, Custom `ProxySelector`, IPv4 round-robin |
| Native Proxy | C, CMake, Android NDK, Embedded ByeDPI |
| Storage | Room SQLite, SharedPreferences |
| Desktop | Compose Multiplatform Desktop (`:desktop` module) |

---

## Building from Source

### Prerequisites
- JDK 17+
- Android SDK (Platform 35, Build-Tools 35.0.0)
- Android NDK 27 and CMake 3.22+ (for native ByeDPI)

### Commands

```bash
git clone https://github.com/Bebrazui/Melo.git
cd Melo

# Run unit tests
./gradlew :app:testGoogleDebugUnitTest

# Build debug APK
./gradlew :app:assembleGoogleDebug

# Build release APKs (Google & RuStore flavors)
./gradlew :app:assembleGoogleRelease :app:assembleRuStoreRelease
```

### Install via ADB

```bash
adb install -r app/build/outputs/apk/google/release/app-google-release.apk
```

---

## Project Structure

```text
Melo/
├── app/                        # Android application module
│   └── src/main/
│       ├── cpp/                # Native ByeDPI engine & JNI bindings
│       └── java/com/melo/music/
│           ├── audio/          # Equalizer, Pure Acoustic, MeloDspAudioProcessor
│           ├── byedpi/         # ByeDPI lifecycle & network strategy controller
│           ├── db/             # Room database, DAOs, migrations
│           ├── extractor/      # NewPipe & InnerTube search/resolve/cache
│           ├── favorites/      # Liked tracks manager
│           ├── lyrics/         # Synchronized lyrics providers
│           ├── net/            # DoH, IPv4 DNS, ProxySelector, connect tracker
│           ├── offline/        # Background downloader & offline storage
│           ├── playback/       # MediaSessionService, crossfade, AudioFocus
│           ├── recommend/      # Recommendation & taste profile engine
│           ├── stats/          # Listening stats & Year Review aggregator
│           ├── sync/           # YouTube Music & Appwrite sync
│           └── ui/             # Compose screens, player, sheets, theme
├── desktop/                    # Compose Desktop client module
├── docs/media/                 # README visual assets
├── functions/                  # Cloud functions
├── site/                       # Landing page (HTML/CSS/JS)
├── .github/workflows/          # CI release pipeline (Google + RuStore + version.json)
├── LICENSE                     # GNU Affero General Public License v3.0
└── version.json                # In-app auto-update manifest
```

---

## Privacy

Melo performs search, stream resolution, and listening analytics locally on your device. No tracking SDKs or third-party ad networks are included.

---

## License

Licensed under the **GNU Affero General Public License v3.0 (AGPL-3.0)**. See [LICENSE](LICENSE) for details.
