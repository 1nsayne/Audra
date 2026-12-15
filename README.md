<div align="center">

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="./logo_black.jpeg">
  <source media="(prefers-color-scheme: light)" srcset="./logo_white.jpeg">
  <img alt="Audra Logo" src="./logo_black.jpeg" width="120" style="border-radius: 24px;" />
</picture>

# Audra

**Native Android audiophile music player blending Local Hi-Res audio, instant YouTube Music streaming, Vinyl Turntable & Retro Cassette visualizers, silent 5-song offline queueing, 10-band DSP EQ, and synced lyrics.**

[![Release](https://img.shields.io/github/v/release/1nsayne/Audra?style=flat-square&color=1DB954&label=Release)](https://github.com/1nsayne/Audra/releases/latest)
[![Build](https://img.shields.io/github/actions/workflow/status/1nsayne/Audra/release.yml?style=flat-square&label=Release%20CI)](https://github.com/1nsayne/Audra/actions)
[![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84?style=flat-square&logo=android&logoColor=white)](https://github.com/1nsayne/Audra/releases/latest)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.2.10-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![Ko-fi](https://img.shields.io/badge/Support-Ko--fi-FF5E5B?style=flat-square&logo=ko-fi&logoColor=white)](https://ko-fi.com/1nsayne)

[**Download Latest APK**](https://github.com/1nsayne/Audra/releases/latest) · [**Patch Notes (What's New)**](./PATCH_NOTES.md) · [**GitHub Packages**](https://github.com/1nsayne/Audra/packages) · [**Report an Issue**](https://github.com/1nsayne/Audra/issues)

</div>

---

## Screenshots

<table align="center">
  <tr>
    <td align="center" valign="top">
      <img src="./docs/screenshots/homev1.png" alt="Audra Home Screen" width="235" />
      <br /><sub><b>Hybrid Home &amp; MiniPlayer</b></sub>
    </td>
    <td align="center" valign="top">
      <img src="./docs/screenshots/now_playing_vinyl.png" alt="Now Playing Vinyl Turntable" width="235" />
      <br /><sub><b>Vinyl Turntable Player</b></sub>
    </td>
    <td align="center" valign="top">
      <img src="./docs/screenshots/lyrics.png" alt="Synced LRCLIB Lyrics" width="235" />
      <br /><sub><b>Synced LRCLIB Lyrics</b></sub>
    </td>
  </tr>
</table>

> Every screenshot in [`docs/screenshots/`](./docs/screenshots/) is also embedded automatically into each GitHub Release's **What's New** gallery.

### Why Audra?

| | Highlight | What You Get |
| :---: | --- | --- |
| **Playback** | **Instant Start + Silent Offline Queue** | ~240ms stream resolution with up to 5 upcoming queued songs silently pre-cached on disk for gapless, unstable-network continuity. |
| **Visuals** | **Appearance Studio (Themes, Fonts & Visualizers)** | **System, Light, Dark & AMOLED** themes, selectable fonts (*YT Music*, *Apple Music*, *Spotify*), spinning **Vinyl Turntable**, **Clear CD Sleeve**, **Retro Cassette**, **Real-Time Audio-Reactive Visualizer** (512-pt FFT), and live inline lyrics in Now Playing. |
| **Offline** | **Complete Offline Downloads** | Saves songs directly into `Music/Audra` on your phone with bundled cover artwork, title/artist metadata, synced `.lrc` lyrics, and a dedicated **Downloads** manager. |
| **Audio** | **Audiophile DSP & Local Hi-Res** | Float32 audio pipeline, 10-band graphic EQ with presets, peak limiter, loudness normalization, USB DAC awareness, and `FLAC` / `WAV` / `ALAC` playback. |
| **Discovery** | **Spotify + YouTube Music Hybrid** | Live mood filters, country-localized **Top 20 Hits**, **New Releases**, **Moods & Genres**, real Song Radio autoplay, and instant multi-category search. |
| **Security** | **Encrypted On-Device Credentials** | Android Keystore **AES-256-GCM** encrypted auth cookies & tokens, HTTPS-only network policy, and `allowBackup="false"`. |

---

## Features

### Appearance Studio & Player Visualizers
- **6 Now Playing Visualizers:** Switch freely between **Classic Card**, spinning **Vinyl Turntable** (center album art label + animated metallic tonearm that drops on Play, tracks song progress, and lifts on Pause), **Retro Cassette Deck** (dual spinning tape reels winding with track progress), **Real-Time Audio-Reactive Visualizer** (64 symmetrical FFT bars synced directly to bass, vocals & treble), **Clear CD Sleeve Disc**, and **Full-Bleed Editorial**.
- **4 Vinyl Hardware Finishes:** Customize the turntable deck between **Studio Silver**, **Stealth Black**, **Walnut Wood**, and **Obsidian Gold**.
- **Deep UI Customization:** Live interactive preview in **Settings → Appearance** for **System, Light, Dark & AMOLED** themes, dropdown **Font Picker** (*System*, *Plus Jakarta Sans*, *Inter*, *DM Sans*), **Keep Screen On** (*Off*, *Now Playing*, *Always*), **Current Lyrics Above Title** toggle, **3 Seek Bar Styles** (*Smooth*, *Animated Wavy*, *Minimal*), **3 Bottom Nav Styles**, **3 MiniPlayer Styles**, artwork corner radius, and a global **Show `Hi-Fi · OPUS 160 KBPS` Badge** toggle.

### Home & Discovery
- **Hybrid Spotify + YouTube Music Home:** Quick shortcut tiles, **Listen again** carousel, horizontally swipeable 4-song **Quick picks**, **Your playlists & albums**, **Top charts**, and **New releases**.
- **Smart Home Filters & Inline Live Moods:** Filter Home by **All**, **Music**, **Playlists**, or **Local**, or tap live mood pills (**Chill**, **Energize**, **Focus**, **Workout**, **Feel good**, **Romance**, **Party**, **Sleep**) to update Home inline.
- **Country-Localized Explore:** Automatically detects your country for daily **Top 20 Hits**, **Top 20 Global**, **New Releases**, and live **Moods & Genres** hubs (including local genres such as **OPM** in the Philippines).
- **Responsive Across Android Devices:** Adaptive `LocalAudraLayout` metrics scale cleanly across compact phones, tall displays, split-screen windows, landscape 2-pane Now Playing, and tablets.
- **Dark Shimmer Loading:** Pure dark obsidian shimmer placeholders while artwork and feeds load.

### Fast Multi-Category Search
- **Live Autocomplete Suggestions:** Instant query completions as you type with one-tap fill (`↖`) or immediate submit.
- **Search Anything:** Dedicated filter tabs for **All**, **Songs**, **Videos & Live** (live sessions, acoustic covers, remixes, karaoke, OSTs), **Albums**, **Playlists**, **Artists**, and **Library** (local & offline files).
- **Cached & Persistent:** Instant tab switching with in-memory caching and persisted recent searches.

### Instant Playback, Smart Radio & Silent Offline Queue
- **Fast Stream Resolution (~240ms):** Pre-warmed InnerTube `VISIONOS` streaming with automatic **NewPipeExtractor** fallback, Media3 **ExoPlayer**, and local `FLAC` / `WAV` / `ALAC` / `MP3` MediaStore scanning.
- **Silent 5-Song Offline Queue Cache:** Automatically pre-caches up to 5 upcoming songs in the background so playback continues smoothly during drops or tunnel dead zones.
- **Live Network Status Banner:** Subtle floating dark-glass status pill notifies you on **No connection**, **Slow connection**, and **Connected**, automatically resuming feed sync and scrobbles when online.
- **2-Tier Smart Queue & Lockscreen Controls:** Separate **Next in queue** and **Next from** sections with left-side drag-to-reorder handles, real YouTube Music Song Radio (`RDAMVM`) autoplay, full Lockscreen / Notification / Bluetooth **Previous (`⏮`)** & **Next (`⏭`)** support, and a floating MiniPlayer with `[⏮] [▶/⏸] [⏭]`.

### Audiophile DSP & Synced Lyrics
- **10-Band Graphic Equalizer & DSP:** Built-in presets (*Flat*, *Audiophile*, *Deep Sub*, *Vocal Air*, *Late Night*, *Studio Ref*), custom band tuning, preamp gain, peak limiter, gapless playback, loudness normalization, and USB DAC / audio output detection.
- **Dynamic Artwork Theme & Synced Lyrics:** Ambient artwork-driven player gradients in cover mode, switching automatically to a high-contrast opaque dark backdrop with synchronized **LRCLIB** lyrics when reading lyrics.

### Library, Listening History & Playlist Controls
- **YouTube Music–Style Listening History:** Dedicated **History** tab & top-bar `↺` button inside **Library**, grouped by **Today**, **Yesterday**, **This week**, and **Earlier** (up to 100 tracks with Play All, Shuffle, and Clear History).
- **Full Playlist & Track Toolkit:** Inline playlist search, sorting (*Default*, *Title*, *Artist*, *Album*, *Date added*, *Duration*), pin/unpin, rename, song reordering, **Play next**, **Add to queue**, **Download all**, and per-track `⋮` quick actions.

### Account, Social Integrations & In-App Changelog
- **Seamless YouTube Music Sign-In:** Sign in with your Google account to sync Liked Songs, personal playlists, and profile avatar—stored encrypted via Android Keystore AES-256-GCM.
- **Spotify Playlist Import:** Paste any public Spotify playlist or album link (including `spotify.link` / `spoti.fi` short links) or use **Share → Audra** directly from Spotify.
- **Discord Rich Presence & Scrobbling:** 1-tap sign-in via Discord Remote Auth v2 with live timestamps, native **Last.fm** and **ListenBrainz** scrobbling with offline retry queue, and encrypted **Listen Together** rooms.
- **In-App Patch Notes:** Browse every update directly inside **Settings → About Audra → Patch Notes** with League-style highlights and category filter pills (`New`, `Improved`, `UI / UX`, `Bugfixes`, `Security`).

---

## Download & Installation

### Option 1: GitHub Releases (Recommended)
1. Open the [**Latest Release**](https://github.com/1nsayne/Audra/releases/latest) page.
2. Under **Assets**, download `Audra-v<version>.apk` (Android 8.0 / API 26 or newer).
3. *(Optional)* Verify the APK against the attached `.sha256` checksum file (or the SHA-256 hash printed in the release notes).
4. Open the APK on your Android device and allow installation from unknown sources if prompted.

### Option 2: GitHub Packages
Every production release APK is also published as a Maven artifact under [**GitHub Packages**](https://github.com/1nsayne/Audra/packages):
- **Group ID:** `com.audra.music`
- **Artifact ID:** `audra-android`

---

## Tech Stack

| Layer | Technology |
| --- | --- |
| **Language** | Kotlin `2.2.10` + Coroutines `1.10.2` |
| **UI** | Jetpack Compose (`BOM 2025.05.00`), Material 3, Coil 3 (`3.1.0`), Palette |
| **Audio Engine** | AndroidX Media3 (`1.6.1`) — ExoPlayer, `ForwardingSimpleBasePlayer`, HLS, MediaSession, 10-band DSP EQ |
| **Streaming & Lyrics** | OkHttp `4.12.0`, NewPipeExtractor `v0.27.1`, YouTube Music InnerTube, LRCLIB |
| **Security & Storage** | Android Keystore (`AES-256-GCM`), DataStore Preferences `1.1.4`, HTTPS-only `network_security_config` |
| **SDK** | `minSdk 26`, `compileSdk 36.1`, `targetSdk 36`, Gradle `9.3.1`, AGP `9.1.0` |

---

## Project Structure

```text
Audra/
├── .github/workflows/release.yml   # Automated signed APK build, Release Notes compiler & Packages CI
├── scripts/
│   └── compile_release_notes.py    # Compiles PATCH_NOTES.md range (prev tag → current) + snapshots
├── docs/screenshots/               # App screenshots embedded in README.md & GitHub Releases
├── PATCH_NOTES.md                  # Full versioned changelog (source for GitHub Release rollups)
├── version.properties              # Single source of truth for auto-bumped test → exact prod versions
├── app/src/main/java/com/audra/music/
│   ├── MainActivity.kt             # Edge-to-edge activity & Share/Deep-link handling
│   ├── data/
│   │   ├── AudraAppInfo.kt         # Creator metadata, Ko-fi, GCash & support links
│   │   ├── AudraPatchNotes.kt      # In-app Patch Notes dataset
│   │   ├── downloads/              # Offline downloads & silent 5-song queue prefetch cache
│   │   ├── history/                # Date-grouped listening history store
│   │   ├── integrations/           # Discord Remote Auth/RPC, Last.fm, ListenBrainz, Listen Together
│   │   ├── local/                  # MediaStore Hi-Res local audio scanner
│   │   ├── network/                # Live connectivity & slow-network monitor
│   │   ├── playlists/              # Custom playlist persistence
│   │   ├── prefs/                  # DataStore appearance, playback & Keystore-encrypted secrets
│   │   └── remote/                 # YouTube Music InnerTube (VISIONOS), Spotify import, LRCLIB, NewPipe
│   ├── player/                     # Media3 ForwardingSimpleBasePlayer service, 10-band DSP, DAC monitor
│   └── ui/
│       ├── AudraApp.kt             # Root navigation, adaptive dock, mini-player, network banner & sheets
│       ├── components/             # PlayerVisualizers (Vinyl/Cassette/Pulse/CD), MiniPlayer, AudraArtwork
│       ├── screens/                # Home, Explore, Search, Library, History, NowPlaying, Appearance, About, PatchNotes
│       ├── state/                  # AudraViewModel & AudraUiState
│       └── theme/                  # Responsive LocalAudraLayout & dynamic obsidian / AMOLED Material 3 theme
└── app/build.gradle.kts            # Auto test-version bumping, release signing & GitHub Packages config
```

---

## Build From Source

### Prerequisites
- **JDK 17 or JDK 21** (CI uses Temurin JDK 21)
- **Android Studio** or Android SDK with `platforms;android-36.1`

### Build Debug Test APK *(auto-increments patch version in `version.properties`)*
```bash
# macOS / Linux
./gradlew assembleDebug

# Windows PowerShell
.\gradlew.bat assembleDebug
```

### Build Signed Release APK *(uses exact `version.properties` version without bumping)*
```bash
# macOS / Linux
./gradlew :app:assembleRelease

# Windows PowerShell
.\gradlew.bat :app:assembleRelease
```

The signed APK is written to `app/build/outputs/apk/release/app-release.apk`.

---

## Automated Releases & Patch Note Rules (CI/CD)

[`.github/workflows/release.yml`](.github/workflows/release.yml) runs automatically whenever a version tag matching `v*` is pushed—or when triggered manually via **Actions → Release & Packages → Run workflow** (leaving the version input blank publishes the exact tested version in [`version.properties`](./version.properties)):

```bash
git tag -a v1.1.6 -m "Audra v1.1.6"
git push origin v1.1.6
```

### Release Notes Compilation Rules
Every GitHub Release automatically runs [`scripts/compile_release_notes.py`](./scripts/compile_release_notes.py):
1. **Cumulative Patch Rollup:** Detects the previous release tag (e.g. `v1.0.0`) and compiles **every** `## Patch X.Y.Z` entry in [`PATCH_NOTES.md`](./PATCH_NOTES.md) strictly newer than the previous tag up through the current version into one unified, categorized changelog (`New Features`, `Performance & Improvements`, `UI / UX Fixes`, `Bugfixes`, `Security`).
2. **What's New Visual Snapshots:** Automatically embeds screenshots referenced inside the included patches plus showcase images in `docs/screenshots/` (and release-specific highlights in `docs/screenshots/whats_new/`), pinned to the release tag so historical releases never break.
   - Recommended filenames in `docs/screenshots/`: `home.png`, `now_playing_vinyl.png`, `appearance_studio.png`, `explore.png`, `patch_notes.png` (or any custom screenshot inside `docs/screenshots/whats_new/`).
3. **Verification & Compare Links:** Embeds the built APK's **SHA-256** checksum, GitHub Packages Maven coordinates, and the full GitHub commit comparison link (`prev_tag...current_tag`).

### Optional Persistent Signing Secrets
To keep the same signing certificate across updates so users can upgrade without uninstalling, configure these secrets in **Settings → Secrets and variables → Actions**:
- `AUDRA_KEYSTORE_BASE64` — Base64-encoded `.jks` / `.keystore` file
- `AUDRA_KEYSTORE_PASSWORD` — Keystore password
- `AUDRA_KEY_ALIAS` — Signing key alias (default: `audra`)
- `AUDRA_KEY_PASSWORD` — Key password

---

## Author & Support

Built by **Eljan F. Ajento (`1nsayne`)**

- **GitHub:** [@1nsayne](https://github.com/1nsayne)
- **Support Email:** [eljanajento2003@gmail.com](mailto:eljanajento2003@gmail.com)
- **Buy me a coffee:** [ko-fi.com/1nsayne](https://ko-fi.com/1nsayne) *(GCash QR is also available in-app under **Settings → About Audra**)*
