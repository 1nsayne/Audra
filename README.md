<div align="center">

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="./logo_black.jpeg">
  <source media="(prefers-color-scheme: light)" srcset="./logo_white.jpeg">
  <img alt="Audra Logo" src="./logo_black.jpeg" width="120" style="border-radius: 24px;" />
</picture>

# Audra

**Native Android audiophile music player combining Local Hi-Res audio, YouTube Music streaming, smart radio queueing, synced lyrics, DSP EQ, and social integrations.**

[![Release](https://img.shields.io/github/v/release/1nsayne/Audra?style=flat-square&color=1DB954&label=Release)](https://github.com/1nsayne/Audra/releases/latest)
[![Build](https://img.shields.io/github/actions/workflow/status/1nsayne/Audra/release.yml?style=flat-square&label=Release%20CI)](https://github.com/1nsayne/Audra/actions)
[![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84?style=flat-square&logo=android&logoColor=white)](https://github.com/1nsayne/Audra/releases)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.2.10-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)

[Download Latest APK](https://github.com/1nsayne/Audra/releases/latest) · [GitHub Packages](https://github.com/1nsayne/Audra/packages) · [Report an Issue](https://github.com/1nsayne/Audra/issues)

</div>

---

## Features

### Home & Discovery
- **Hybrid Spotify + YouTube Music Home:** Quick shortcut tiles, **Listen again** history carousel, horizontally swipeable 4-song **Quick picks**, **Your playlists & albums**, **Top charts**, and **New releases**.
- **Smart Home Filters & Inline Live Moods:** Filter Home by **All**, **Music**, **Playlists**, or **Local**, or tap live mood pills (**Chill**, **Energize**, **Focus**, **Workout**, **Feel good**, **Romance**, **Party**, **Sleep**) to filter Home inline with curated playlists and songs.
- **Country-Localized Explore:** Automatically detects your country for daily **Top 20 Hits** (with per-song album art & instant YouTube Music playback), **Top 20 Global**, **New Releases**, and live **Moods & Genres** hubs (including local genres such as **OPM** in the Philippines).
- **Dark Shimmer Loading:** Pure dark obsidian shimmer placeholders while album art, song icons, playlists, and search feeds load—no jarring placeholder flashes.

### Fast Multi-Category Search
- **Live Autocomplete Suggestions:** Instant query completions as you type with one-tap fill (`↖`) or immediate submit.
- **Search Anything:** Dedicated filter tabs for **All**, **Songs**, **Videos & Live** (live sessions, acoustic covers, remixes, karaoke, OSTs), **Albums**, **Playlists**, **Artists**, and **Library** (local & offline files).
- **Cached & Persistent:** In-memory caching makes switching between search tabs instant, and recent searches persist across sessions with individual remove and **Clear all**.

### Playback, Queue & Smart Song Radio
- **YouTube Music + Local Hi-Res Engine:** Powered by **Media3 ExoPlayer** with **NewPipeExtractor** stream resolution, offline download caching, and local `FLAC` / `WAV` / `ALAC` / `MP3` MediaStore scanning.
- **Spotify / YouTube Music 2-Tier Queue:** Separate **Next in queue** (Play Next / Add to Queue) and **Next from** sections with left-side drag-to-reorder handles.
- **Real Song Radio Autoplay:** Uses YouTube Music's `RDAMVM` song radio so playing a track automatically queues popular hits from the same artist/band and related artists in the same genre and era.

### Audiophile DSP & Synced Lyrics
- **10-Band Graphic Equalizer & DSP:** Built-in presets (*Flat*, *Audiophile*, *Deep Sub*, *Vocal Air*, *Late Night*, *Studio Ref*), custom band tuning, preamp gain, peak limiter, gapless playback, loudness normalization, and USB DAC / audio output detection.
- **Dynamic Artwork Theme & Synced Lyrics:** Ambient artwork-driven player gradients in cover mode, switching automatically to a high-contrast opaque dark backdrop with synchronized **LRCLIB** lyrics when reading lyrics.

### Library & Playlist Controls
- **Full Playlist Toolkit:** Inline search inside any playlist, sorting (*Default*, *Title*, *Artist*, *Album*, *Date added*, *Duration*), pin/unpin, rename, song reordering, **Play next**, **Add to queue**, **Download all**, and share.
- **Track Quick Actions (`⋮`):** Like, Dislike, Share, Add to playlist, Start radio, Play next, Add to queue, Offline download / cache management, Open album, Open artist, and Song Info.

### Account & Social Integrations
- **YouTube Music Account Sync:** Sign in to sync your Liked Songs, personal playlists, and profile avatar.
- **Spotify Playlist Import:** Paste any public Spotify playlist or album link (including `spotify.link` / `spoti.fi` short links) or use **Share → Audra** directly from the Spotify app—tracks match seamlessly to YouTube Music for playback.
- **Discord Rich Presence:** 1-tap sign-in via Discord Remote Auth v2 (opens the installed Discord app for approval) with optional track-first layout, audio quality specs, and live timestamps.
- **Scrobbling & Listen Together:** Native **Last.fm** and **ListenBrainz** scrobbling with an offline retry queue, plus real-time **Listen Together** room codes to stay in sync with friends.

---

## Download & Installation

### Option 1: GitHub Releases (Recommended)
1. Go to the [**Latest Release**](https://github.com/1nsayne/Audra/releases/latest).
2. Download `Audra-v1.0.0.apk` (Android 8.0 / API 26 or newer).
3. *(Optional)* Verify the download against `Audra-v1.0.0.apk.sha256`.
4. Open the APK on your Android device and allow installing from unknown sources if prompted.

### Option 2: GitHub Packages
Signed release APKs are also published as Maven packages under [**GitHub Packages**](https://github.com/1nsayne/Audra/packages):
- **Group ID:** `com.audra.music`
- **Artifact ID:** `audra-android`
- **Version:** `1.0.0`

---

## Tech Stack

| Layer | Technology |
| --- | --- |
| **Language** | Kotlin `2.2.10` + Coroutines `1.10.2` |
| **UI** | Jetpack Compose (`BOM 2025.05.00`), Material 3, Coil 3 (`3.1.0`), Palette |
| **Audio Engine** | AndroidX Media3 (`1.6.1`) — ExoPlayer, HLS, MediaSession, custom DSP EQ |
| **Streaming & Lyrics** | OkHttp `4.12.0`, NewPipeExtractor `v0.27.1`, YouTube Music InnerTube, LRCLIB |
| **Persistence** | AndroidX DataStore Preferences `1.1.4`, local JSON stores |
| **SDK** | `minSdk 26`, `compileSdk 36.1`, `targetSdk 36`, Gradle `9.3.1`, AGP `9.1.0` |

---

## Project Structure

```text
Audra/
├── .github/workflows/release.yml   # Automated signed APK build, GitHub Packages & Release CI
├── app/src/main/java/com/audra/music/
│   ├── MainActivity.kt             # Edge-to-edge activity & Share/Deep-link handling
│   ├── data/
│   │   ├── downloads/              # Offline audio cache manager
│   │   ├── history/                # Listening history store
│   │   ├── integrations/           # Discord Remote Auth/RPC, Last.fm, ListenBrainz, Listen Together
│   │   ├── local/                  # MediaStore Hi-Res local audio scanner
│   │   ├── model/                  # Immutable domain models (Tracks, Collections, Moods, Search)
│   │   ├── playlists/              # Custom playlist persistence
│   │   ├── prefs/                  # DataStore settings, pins, & recent searches
│   │   └── remote/                 # YouTube Music, Spotify embed/link import, LRCLIB, NewPipe
│   ├── player/                     # Media3 playback service, 10-band DSP, DAC output monitor, palette
│   └── ui/
│       ├── AudraApp.kt             # Root navigation, glass bottom dock, mini-player & sheets
│       ├── components/             # AudraArtwork (dark shimmer), MiniPlayer, TrackRow, Badges
│       ├── screens/                # Home, Explore, Moods & Genres, Search, Library, NowPlaying, Settings
│       ├── state/                  # AudraViewModel & AudraUiState
│       └── theme/                  # Dynamic obsidian / AMOLED Material 3 theme
└── app/build.gradle.kts            # App config, release signing & GitHub Packages publication
```

---

## Build From Source

### Prerequisites
- **JDK 17 or JDK 21** (CI uses Temurin JDK 21)
- **Android Studio** or Android SDK with `platforms;android-36.1`

### Build Debug APK
```bash
# macOS / Linux
./gradlew assembleDebug

# Windows PowerShell
.\gradlew.bat assembleDebug
```

### Build Signed Release APK
```bash
# macOS / Linux
./gradlew :app:assembleRelease

# Windows PowerShell
.\gradlew.bat :app:assembleRelease
```

The output APK is written to `app/build/outputs/apk/release/app-release.apk`.

---

## Automated Releases (CI/CD)

[`.github/workflows/release.yml`](.github/workflows/release.yml) runs automatically whenever a version tag matching `v*` is pushed (or when triggered manually from **Actions → Release & Packages → Run workflow**):

```bash
git tag -a v1.0.1 -m "Audra v1.0.1"
git push origin v1.0.1
```

### Optional Persistent Signing Secrets
To keep the same signing certificate across updates so users can upgrade without uninstalling, configure these secrets in **Settings → Secrets and variables → Actions**:
- `AUDRA_KEYSTORE_BASE64` — Base64-encoded `.jks` / `.keystore` file
- `AUDRA_KEYSTORE_PASSWORD` — Keystore password
- `AUDRA_KEY_ALIAS` — Signing key alias (default: `audra`)
- `AUDRA_KEY_PASSWORD` — Key password
