# Audra — Roadmap & TODO

Planned bug fixes, audio engine, playback, and UX enhancements for **Audra**.

---

## Critical (Address First)

### ✅ In-App Update Loop Bug & Seamless Error / Retry Handling (Completed)
> **User Report:** Even after updating the app, Audra still prompts the user to update on every launch.
> **Goal:** Once the phone is already on the latest version, never ask to update again. If an update fails at any point (download, verification, or Android package install), display a clear error message explaining what happened and let the user retry seamlessly.

- [x] **Track Real Install Outcomes with `PackageInstaller.Session` (`AppUpdateManager.kt` + `AppUpdateInstallReceiver.kt` + `AudraViewModel.kt`)**
  - Replaced fire-and-forget `Intent.ACTION_VIEW` install launch with Android's `PackageInstaller.Session` API + explicit status `BroadcastReceiver` (`AppUpdateInstallReceiver`) and `AppUpdateInstallBus`.
  - Handles every Android install status (`STATUS_PENDING_USER_ACTION`, `STATUS_SUCCESS`, `STATUS_FAILURE_ABORTED`, `STATUS_FAILURE_CONFLICT`, `STATUS_FAILURE_STORAGE`, `STATUS_FAILURE_INVALID`, `STATUS_FAILURE_INCOMPATIBLE`, `STATUS_FAILURE_BLOCKED`) plus an OEM back-button resume safeguard.
- [x] **Verify Installed Package Version & Inspect Downloaded APK Pre-Install (`AppUpdateManager.kt`)**
  - Cross-checks live `PackageManager.getPackageInfo()` (`versionName`, `longVersionCode`, and signing certificate SHA-256) alongside `BuildConfig.VERSION_NAME`, so an already-updated device immediately treats itself as up to date and never re-prompts.
  - Pre-validates downloaded APKs with `PackageManager.getPackageArchiveInfo()` before installing (package name, archive integrity, `archiveVersionCode`, and signing certificate match) to catch corrupt files or pre-v1.2.06 signing-key conflicts upfront with clear instructions.
- [x] **Clear Error UI, Automatic Cache Cleanup & Seamless Retry (`AppUpdateOverlays.kt` + `AboutScreen.kt` + `AudraViewModel.kt`)**
  - Added dedicated `INSTALLING` state, highlighted error banner with exact failure details, smart one-tap **Try again** (`retryAppUpdate()` reuses valid cached APKs or clears & re-downloads corrupt ones), one-tap **Download APK** link on signing-key conflicts, and automatic resume once "Install unknown apps" permission is granted.
  - Automatically deletes stale APKs in `cacheDir/updates` and resets `AppUpdateState` to `IDLE` whenever the installed version already satisfies the latest release or on `STATUS_SUCCESS`.
- [x] **Guarantee Monotonic `versionCode` in CI Releases (`.github/workflows/release.yml` + `app/build.gradle.kts`)**
  - Derived a strictly monotonic SemVer `versionCode` floor (`major * 10000 + minor * 100 + patch`) in `app/build.gradle.kts` and added an `aapt2 dump badging` verification step in `.github/workflows/release.yml` to block mismatched release APKs.

---

## High Priority

### ✅ Resilient Offline Download Queue (Max 5 Concurrent + Auto-Pause/Resume) (Completed)
> **Goal:** Limit active offline downloads to **5 at a time** with the rest cleanly shown as **Queued / Waiting**, finish downloads reliably even on slow or unstable connections without corrupt/partial files, and automatically pause when internet drops and resume when back online.

- [x] **Concurrency Limit (5 Active) & Download Queue (`AudraViewModel.kt` + `OfflineDownloadManager.kt` + `DownloadsScreen.kt`)**
  - Replaced unbounded per-track downloads with a centralized FIFO download queue capped strictly at **5 concurrent downloads** at a time.
  - Added distinct per-item states (`QUEUED`, `DOWNLOADING`, `RETRYING`, `PAUSED_NO_INTERNET`, `FAILED`) and upgraded `DownloadsScreen.kt` with `DOWNLOADING NOW (x/5)`, `PAUSED`, `WAITING IN QUEUE`, and `NEEDS RETRY` sections plus cancel/retry/clear-all controls.
  - Persists pending/in-progress download queue metadata to `pending_queue.json` (reusing `.part` staging files) so unfinished downloads survive app restarts cleanly.
- [x] **Resilient & Resumable Downloads for Unstable Internet (`OfflineDownloadManager.kt`)**
  - Stages downloads to local `.part` files and only commits verified, complete files into `Music/Audra/` once all expected bytes are received (preventing corrupt or half-downloaded files).
  - Supports HTTP `Range: bytes=<offset>-` resumption, premature-EOF detection, up to 8 exponential-backoff retries on socket/timeout drops, and automatic fresh YouTube stream URL re-resolution on `HTTP 403/410` expiry.
- [x] **Auto-Pause Offline & Auto-Resume Online (`NetworkStatusMonitor` + `OfflineDownloadManager.kt` + `DownloadsScreen.kt`)**
  - Hooks directly into `NetworkStatusMonitor`: immediately auto-pauses active downloads when offline while preserving `.part` progress and showing the **"Downloads paused — No internet"** banner.
  - Automatically resumes paused downloads (up to 5 at a time) from their exact saved byte offset as soon as connectivity returns.

### ✅ LHDCv5 & Hi-Res Bluetooth Audio Playback Support (Completed)
> **Context:** LHDCv5 (up to 24-bit / 192 kHz over Bluetooth A2DP) is negotiated at the Android Bluetooth stack level. Audra now detects real-time negotiated Bluetooth codecs, requests unresampled Hi-Res output paths on Android 14+, and keeps the visualizer latency-synced over wireless Hi-Res links.

- [x] **Real Bluetooth Codec Detection (`AudioOutputMonitor.kt` + `AndroidManifest.xml`)**
  - Added optional runtime `BLUETOOTH_CONNECT` permission (Android 12+ / API 31+) with graceful fallback when denied and a one-tap **Allow** prompt in `AudioOutputSheet`.
  - Queries live `BluetoothA2dp` / `BluetoothCodecConfig` (plus live codec-change broadcasts) to detect and display **LHDCv5**, **LHDC**, **LDAC**, **aptX Lossless / Adaptive / HD / aptX**, **LC3**, **Opus**, **AAC**, and **SBC** along with actual negotiated sample rate (`44.1 / 48 / 88.2 / 96 / 176.4 / 192 kHz`) and bit depth (`16 / 24 / 32-bit`).
- [x] **Hi-Res Direct / Unresampled Output Path (`AudraPlaybackService.kt`)**
  - Configures Android 14+ (`API 34+`) `AudioManager.setPreferredMixerAttributes()` when playing 24-bit / 96–192 kHz audio or when Bit-Perfect / Direct Mode is active on LHDCv5 / LDAC / USB DAC sinks so AudioFlinger avoids downsampling to 48 kHz.
  - Expanded **Bit-Perfect / Direct Mode** in DSP & Settings to support both USB-C DACs and Hi-Res Bluetooth (`LHDCv5` / `LDAC` / `aptX HD / Adaptive / Lossless`), bypassing `DynamicsProcessing` / EQ / Normalization to keep the signal chain untouched.
- [x] **LHDCv5 Status Badge & Output Sheet Controls (`QueueAndOutputSheets.kt` + `NowPlayingScreen.kt` + `AudioEngineSheet.kt`)**
  - Displays live codec, bit depth, and sample rate (e.g. `LHDCv5 · 24-bit / 192 kHz` or `LHDCv5 · 96 kHz`) in the **Audio Output** sheet, **Signal Info**, and **Now Playing** audio-path pill.
  - Shows a subtle warning when a Hi-Res track is downsampled to `48 kHz` over standard Bluetooth, plus a quick **Device Bluetooth & Codec Settings** shortcut.
- [x] **Low-Latency Mode & 24/32-bit Visualizer Awareness (`AudraSpectrumAudioProcessor.kt` + `AudraEngineBridge.kt`)**
  - Added 24-bit and 32-bit Hi-Res PCM tapping (bit-transparent passthrough) and output-aware latency compensation (`95ms` USB DAC, `115ms` speaker/wired, `145ms` LHDCv5 Low-Latency / LE Audio, `205ms` Hi-Res BT, `245ms` standard BT) so the 64-bar visualizer stays tightly beat-synced over LHDCv5.

---

## Future Audio & Format Ideas
- [ ] **ALAC Software Decoder Support:** Evaluate bundling Media3 FFmpeg audio extension (or verified codec check) so local `.alac` files play reliably on Android devices without a hardware ALAC decoder.
- [ ] **True USB DAC Direct (Exclusive USB Audio) Mode:** Direct USB audio driver path for bit-perfect external DAC playback bypassing Android AudioFlinger.
