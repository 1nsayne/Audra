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

### Resilient Offline Download Queue (Max 5 Concurrent + Auto-Pause/Resume)
> **Goal:** Limit active offline downloads to **5 at a time** with the rest cleanly shown as **Queued / Waiting**, finish downloads reliably even on slow or unstable connections without corrupt/partial files, and automatically pause when internet drops and resume when back online.

- [ ] **Concurrency Limit (5 Active) & Download Queue (`AudraViewModel.kt` + `OfflineDownloadManager.kt` + `DownloadsScreen.kt`)**
  - Replace unbounded per-track `viewModelScope.launch` downloads with a centralized FIFO download queue capped at **5 concurrent downloads** at a time.
  - Track distinct per-item states (`QUEUED`, `DOWNLOADING`, `PAUSED_NO_INTERNET`, `RETRYING`, `FAILED`, `COMPLETED`) so tracks beyond the active 5 clearly show as **Waiting / Queued** in `DownloadsScreen.kt` (with cancel/retry controls).
  - Persist queued/in-progress download metadata so pending downloads survive backgrounding or app restarts cleanly.
- [ ] **Resilient & Resumable Downloads for Unstable Internet (`OfflineDownloadManager.kt`)**
  - Stage downloads to a local `.part` file instead of streaming directly into `MediaStore`, and only commit the verified, complete file into `Music/Audra/` once all bytes are received (never leaving corrupt or half-downloaded files).
  - Support HTTP `Range: bytes=<downloaded>-` resumption with automatic exponential backoff retries on socket drops/timeouts, and automatically re-resolve fresh YouTube stream URLs if a signed URL expires mid-download (`HTTP 403`).
- [ ] **Auto-Pause Offline & Auto-Resume Online (`NetworkMonitor` + `OfflineDownloadManager.kt` + `DownloadsScreen.kt`)**
  - Observe `NetworkMonitor` connectivity state: when internet drops, immediately auto-pause active downloads while preserving `.part` progress (instead of failing and discarding them) and show a clear **"Paused — No internet"** status.
  - Automatically resume paused downloads (5 at a time) from their saved byte offset as soon as internet connectivity is restored.

### LHDCv5 & Hi-Res Bluetooth Audio Playback Support
> **Context:** LHDCv5 (up to 24-bit / 192 kHz over Bluetooth A2DP) is negotiated at the Android Bluetooth stack level, so Audra already outputs over an active LHDCv5 connection when enabled in system settings. However, Audra does not yet detect/display LHDCv5 or preserve a native 24-bit / 96–192 kHz output path without Android AudioFlinger downsampling to 48 kHz.

- [ ] **Real Bluetooth Codec Detection (`AudioOutputMonitor.kt` + `AndroidManifest.xml`)**
  - Add optional runtime `BLUETOOTH_CONNECT` permission (Android 12+ / API 31+) with graceful fallback when denied.
  - Query active Bluetooth A2DP codec (`BluetoothA2dp` / `BluetoothCodecConfig`) to detect and display **LHDCv5**, **LDAC**, **aptX Adaptive / Lossless**, **AAC**, and **SBC** along with actual negotiated sample rate (`44.1 / 48 / 96 / 192 kHz`) and bit depth (`16 / 24 / 32-bit`) instead of the generic `"Bluetooth A2DP / Hi-Res Wireless"` label.
- [ ] **Hi-Res Direct / Unresampled Output Path (`AudraPlaybackService.kt`)**
  - Configure Android 14+ (`API 34+`) `AudioManager.setPreferredMixerAttributes()` / direct Hi-Res PCM output when playing 24-bit / 96–192 kHz local FLAC/WAV files to an LHDCv5 / LDAC / USB DAC sink so AudioFlinger avoids downsampling to 48 kHz before Bluetooth encoding.
  - Add a **Bit-Perfect / Direct Mode** toggle in DSP settings that bypasses `DynamicsProcessing` / `Equalizer` effects when active to keep the 24-bit / 96–192 kHz signal chain untouched.
- [ ] **LHDCv5 Status Badge & Output Sheet Controls**
  - Show the live Bluetooth codec, bit depth, and sample rate (e.g., `LHDCv5 · 24-bit / 192 kHz` or `LHDCv5 · 96 kHz`) in the **Audio Output** sheet and Now Playing audio-path pill.
  - Warn subtly if a Hi-Res file is being downsampled to `48 kHz`, and provide a quick shortcut to Android Bluetooth / Device Audio settings.
- [ ] **Low-Latency Mode Awareness**
  - Handle LHDCv5 low-latency audio buffer/latency reporting accurately in `AudraSpectrumAudioProcessor` so the 64-bar Audio-Reactive visualizer stays tightly beat-synced over LHDCv5 wireless output.

---

## Future Audio & Format Ideas
- [ ] **ALAC Software Decoder Support:** Evaluate bundling Media3 FFmpeg audio extension (or verified codec check) so local `.alac` files play reliably on Android devices without a hardware ALAC decoder.
- [ ] **True USB DAC Direct (Exclusive USB Audio) Mode:** Direct USB audio driver path for bit-perfect external DAC playback bypassing Android AudioFlinger.
