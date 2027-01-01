# Audra — Patch Notes

All notable updates, new features, performance buffs, UI/UX refinements, bugfixes, and security patches for **Audra**.

> **How to add a new patch:** Prepend a new `## Patch X.Y.Z` section below and mirror the entry at the top of [AudraPatchNotes.kt](app/src/main/java/com/audra/music/data/AudraPatchNotes.kt) so it also appears in-app under **Settings → About Audra → Patch Notes**. When a GitHub Release is built, [`scripts/compile_release_notes.py`](scripts/compile_release_notes.py) automatically compiles every patch since the previous release tag into clean, text-only patch notes.

---

## Patch 1.3.19 — *In-App Update Integrity Fix, Multi-Source Synced Lyrics & Mobile Cloud Sync*
**Date:** January 1, 2027

> **Patch Highlights:** Fixed the in-app update **"Integrity check failed"** error so Android users updating from `v1.2.09` and earlier can install smoothly, upgraded Mobile lyrics with a multi-source **LRCLIB + YouTube Music timed Musixmatch/LyricFind + Lyrics.ovh** waterfall, fixed Bit-Perfect DSP volume safety, redirected offline downloads to **`Music/Audra`**, and added seamless Google Cloud Sync, Edit Profile, and Lossless Audio sources.

### New Features (`NEW`)
- **Multi-Source Synced Lyrics Waterfall:** Upgraded Android lyrics with strict artist/duration matching on **LRCLIB** (with Filipino apostrophe normalization for classic OPM & Curse One tracks), **YouTube Music native millisecond-synced Musixmatch & LyricFind lyrics**, and **Lyrics.ovh** fallback.
- **Seamless Google Sign-In, Cloud Sync & Edit Profile:** Sign in with Google on Android to automatically detect your devices, sync Liked Songs, Playlists, and Recent History, edit your display name and compressed profile photo in **Settings**, and switch audio output from the top speaker icon.
- **Lossless Audio Sources & `Music/Audra` Offline Downloads:** Connect your own Qobuz, TIDAL, Jellyfin, Navidrome/OpenSubsonic, or PC Wi-Fi Lossless library in **Settings → Audio & Quality**, and save offline downloads directly to **`Music/Audra`** so your local library scan picks them up automatically.

### Bugfixes (`BUGFIX`)
- **Fixed In-App Update "Integrity check failed" Error:** Android's updater now strictly matches the `.apk.sha256` checksum for the downloaded APK instead of picking unrelated checksum files, and validates checksum filenames cleanly — fixing blocked updates from `v1.2.09` and preventing future collisions.
- **Fixed Bit-Perfect / Direct Mode Volume Spike:** Added safe gain ramp and headroom limits in **DSP / EQ → Advanced** so enabling Bit-Perfect Direct Mode never causes loud bursts.
- **Fixed Bluetooth Playback Handoff & What's New Formatting:** Stabilized mobile-to-PC audio switching while connected to Bluetooth and fixed sentence truncation around abbreviations like `e.g.` inside the What's New update sheet.

---

## Patch 1.3.02 — *Camera QR Pairing, Full Bidirectional Library Sync & 1-Click Sound Switching*
**Date:** December 27, 2026

> **Patch Highlights:** Inspired by SimpMusic's Devices & Library Sync and Spotify Connect — added a native **Camera QR Scanner** & **Devices & Desktop Sync** screen in Android Settings, **automatic bidirectional Full Library Sync** (Liked Songs, Custom Playlists & Recent History in both directions with live deltas), **1-Tap Sign-In via Audra Mobile**, **Multi-User PC Profiles**, and **1-click Phone ↔ PC Sound Switching** with live Play/Pause/Shuffle/Repeat/Volume remote control.

### New Features (`NEW`)
- **Camera QR Scanner & `Settings → Devices & Desktop Sync` (Android):** Point your phone camera at Audra Desktop's QR code to pair over encrypted LAN Wi-Fi + Cloud Relay in one second, then selectively transfer your **YouTube Music account**, **Spotify account**, and **Full Library** to Windows with one tap.
- **Automatic Bidirectional Full Library Sync (Phone ↔ PC):** Automatically syncs **Liked Songs** (including live Like & Unlike deltas), **Custom Playlists** (create, rename, add/remove tracks, delete), and **Recent History** in both directions using relay-safe chunking over AES-256-GCM encryption.
- **1-Tap Sign-In via Audra Mobile & Multi-User PC Profiles (Windows):** Approve Audra Desktop sign-in right from your Android phone (Discord / WhatsApp Web style, zero Google blocks) — or create multi-user **PC Profiles** with a favorite-artists taste picker for instant `Made For <Name>` Daily Mixes even without a phone.
- **Hardened Live Remote Controls & 1-Click Sound Switching:** Play/Pause/Unpause, Next/Prev, Seek, Shuffle, Repeat, and live Volume now sync bidirectionally between Phone and PC, with one-click **"Switch sound to This PC"** and **"Switch sound to Phone"** bars right in the bottom player.

---

## Patch 1.3.01 — *Zero-Setup Seamless Google Sign-In on Windows Desktop*
**Date:** December 27, 2026

> **Patch Highlights:** Replaced Google Cloud OAuth configuration in Audra Desktop with the exact same zero-setup, 1-click Google / YouTube Music sign-in used on Audra Mobile — no developer keys, no tester limits, and instant per-user `Made For` mixes, Quick Picks, Liked Songs, and playlists for every user.

### Improvements (`BUFFED`)
- **Zero-Setup Seamless Google Sign-In (Desktop):** Clicking **Sign in** now opens Google's AccountChooser directly to YouTube Music (mirroring Audra Mobile's `YouTubeLoginScreen` with real bundled Chromium User-Agent cleanup, 4-origin cookie merge, and 2FA popup handling) with DPAPI-encrypted local storage — working out of the box for every user with zero configuration.

---

## Patch 1.3.00 — *Audra Connect (Phone ↔ PC Sync), Windows Desktop App & Chart Match Fix*
**Date:** December 27, 2026

> **Patch Highlights:** Introducing **Audra Connect** (Spotify Connect–style seamless playback handoff & remote control between your Android phone and Windows PC) and the brand-new **Audra Desktop for Windows** app — complete with a Spotify-inspired 3-pane dark studio UI, external-browser Google Sign-In for per-user mixes & playlists, 10-band DSP EQ, 512-pt FFT visualizers, and local Hi-Res FLAC/WAV playback — plus a hardened chart track matcher fixing multi-artist mismatches like *Weng Weng* in Top 20 Philippines.

### New Features (`NEW`)
- **Audra Connect (Seamless Phone ↔ Windows PC Sync):** Pair your Android phone and Windows PC once via a 6-character code or QR code and switch active playback between devices in one tap — carrying over the exact song, millisecond timestamp, Up Next queue, Shuffle/Repeat state, and live remote volume/playback controls over encrypted AES-256-GCM LAN Wi-Fi with automatic HTTPS Cloud Relay fallback.
- **Audra Desktop for Windows (`Setup.exe` & `Portable.exe`):** Native Windows Electron app featuring a Spotify-style 3-pane layout with Audra branding, local Hi-Res FLAC/WAV/MP3/OPUS folder scanning, 10-band Web Audio DSP equalizer, loudness normalization, Vinyl/CD/Cassette/FFT Now Playing Studio, synced lyrics, and hardware media key support.
- **External-Browser Google Sign-In & Per-User Recommendations (Desktop):** Sign in via your default browser (Chrome/Edge/Firefox) using official Google OAuth 2.0 (PKCE + loopback) with Windows DPAPI encryption to sync your personal YouTube playlists, Liked Songs, and tailored `Made For` mixes — plus public Spotify playlist/album URL import.

### Bugfixes (`BUGFIX`)
- **Fixed Multi-Artist Chart Track Mismatches (e.g. Top 20 Philippines):** Fixed multi-artist subtitle truncation in `YouTubeMusicClient` and hardened verified track scoring (`scoreYouTubeCandidate`) with strict title/co-artist verification, duration sanity checks, variant penalties, and automatic self-healing for stale cached track links so songs like *Weng Weng* by *Uncle Dags, Gaspari* always play the exact right track.

---

## Patch 1.2.09 — *Offline Studio, Personalization Hub, Search Overhaul & Audra Recap*
**Date:** December 25, 2026

> **Patch Highlights:** Major personalization, offline, and search upgrade — a dedicated **Local & Offline Studio** Home layout, a full **9-category Personalization Hub** (tonearm styles & finishes, 5 seek bars, 5 playback time formats, blurred & music-reactive backgrounds, ambient particles, custom accent picker, inline Home Screen editor, presets & theme import/export), full-screen **Spotify Wrapped–style Audra Recap** story cards with 1080×1920 PNG sharing, a **multi-layer Search overhaul** with automatic Videos & multi-region fallbacks, and key queue, duration, and Related playlist fixes.

### New Features (`NEW`)
- **Dedicated Local & Offline Studio Home:** Automatically switches to a focused **Offline Studio** layout when you go offline or enable **Local-Only Mode**, spotlighting device audio, offline downloads, and local folders while hiding online-only sections and Explore cleanly.
- **9-Category Personalization Hub & Player Customization Studio:** Reorganized customization under **Settings → Personalize** (**Appearance**, **Now Playing**, **Visualizer**, **Audio**, **Lyrics**, **Home Screen**, **Animations & Gestures**, **Mini-Player & Notifications**, **Advanced**) with **Realistic / Classic / Minimal / Hidden Tonearm** styles and 5 finishes, **5 Playback Time** layouts, **5 Seek Bars** (including 52-bar Waveform and Ring-Dot), **Minimal / Classic / Modern** player layouts, **Blurred Art** & **Music-Reactive** backgrounds, **4 Ambient Particle** effects, **Custom Accent Color Picker**, **UI Density** (*Compact / Comfortable / Spacious*), **Editorial Serif** & **Studio Mono** fonts, **Circular Rotating Vinyl**, **Lyrics styling**, **5 Studio Presets**, and **JSON Theme Export / Import**.
- **Inline Home Screen Customization:** Configure Home screen presets, toggle individual sections on or off, and reorder sections with Up/Down controls directly inside **Settings → Personalize → Home Screen** with no extra modal or top-bar icon clutter.
- **Full-Screen Spotify Wrapped–Style Audra Recap:** Added a 7-card colorful full-screen listening story (**Audra Recap**) highlighting plays, listening time, top songs, top artists, and streaks with one-tap **1080×1920 PNG Save & Share** export. The slim **Your Audra Recap ›** banner surfaces automatically on **Fridays** (weekly), the **last 2 days of each month** (monthly), and **Dec 25–31** (yearly).
- **Upgraded `version.properties` Release System:** Unified semantic version, monotonic `versionCode`, release channel (`stable` / `beta` / `dev`), release codename, release date, and Git commit metadata across Gradle, `BuildConfig`, and About Audra.

### Improvements (`BUFFED`)
- **Multi-Layer Search Overhaul (Songs + Videos Across All Devices):** Rebuilt search to query unfiltered YouTube Music **Top Results**, **Songs**, and **Videos**, automatically include **Videos** fallback results on All & Songs when official song entries are missing, and add consent-bypass (`SOCS`), stale-cookie anonymous retry, region (`gl=US`), standard YouTube (`WEB` / `ANDROID`), and public autocomplete fallbacks for reliable search across every phone and region.
- **Settings & Personalization UI/UX Polish:** Added deep-linking **Settings Search** (jumping directly into personalization sub-screens), added one-tap **Local Music Library** rescan inside Settings, split **Playback & Audio** and **Streaming & Library** into clean cards, improved Light-theme switch contrast, and refined button haptics.

### Bugfixes (`BUGFIX`)
- **Prevented Duplicate Songs in Queue:** Adding a song that is already queued in **Up Next** now deduplicates cleanly instead of inserting repeated copies.
- **Fixed Negative Track Duration on Unstable Internet:** Guarded Media3 `C.TIME_UNSET` duration reads so slow or unstable connections never render corrupted negative times like `-35225252`.
- **Fixed Empty / 1-Song Recommended Playlists in Related:** Added `watchPlaylistEndpoint` and `youtubei/v1/next` playlist fallbacks so Recommended Playlists in **Related** reliably load full tracklists instead of showing empty collections.
- **Fixed Video Artist Labels & Settings Search Empty States:** Video search results now display the real artist/channel name instead of `"Video"`, and Settings Search cleanly removes dangling dividers and blank states.

---

## Patch 1.2.08 — *Fix Next & Previous Queue Loop*
**Date:** December 22, 2026

> **Patch Highlights:** Fixed a playback queue bug where tapping **Previous** and **Next** repeatedly could ping-pong between the same two songs and fill **Up Next** with duplicates.

### Bugfixes (`BUGFIX`)
- **Dedicated Session Back Stack for Previous:** Separated the **Previous (`⏮`)** button from persistent Listening History so pressing Previous steps cleanly backward through your session and restarts from `0:00` at the beginning instead of looping between two recent songs.
- **Deduplicated Queue Restoration & Deterministic Next:** Pressing Previous now restores the outgoing track cleanly without duplicating entries in **Up Next**, and pressing Next always plays the exact top song shown in **Up Next** (even with Shuffle enabled).

---

## Patch 1.2.07 — *Full-Screen Queue, EBU R128 Normalization, Resilient Downloads & LHDCv5*
**Date:** December 22, 2026

> **Patch Highlights:** Major playback, audio, and queue upgrade — redesigned **Up Next · Lyrics · Related** full-screen queue with swipe-to-remove, hold-to-reorder, full `⋮` menu, and scroll-to-load-more; true **EBU R128 Volume Normalization** for streaming and local files; **LHDCv5 & Hi-Res Bluetooth** detection and direct routing; a **resilient 5-slot offline download queue** with network rules and pause/resume controls; an in-app **Volume** button in Now Playing; and a permanent fix for the in-app update loop.

### New Features (`NEW`)
- **Full-Screen Queue Drawer (`UP NEXT · LYRICS · RELATED`):** Swipe seamlessly between **Up Next**, auto-scrolling **Lyrics** (tap any line to jump), and **Related** (**Related music**, **Music you might like**, **Recommended playlists**, and **Other performances**) inside an artwork-tinted full-screen sheet with a live mini-player header and progress strip.
- **Clean Queue Gestures, Smart Exclusion & Scroll-to-Load-More:** Queue rows now show only the `⋮` button — swipe left or right to remove a song (permanently excluding it for the current track and auto-recommending a fresh replacement), press & hold anywhere on a row to lift and rearrange, and scroll down in **Up Next** to load up to 3 extra batches of related tracks (stopping cleanly when no more related music is available).
- **Full `⋮` Track Action Menu:** Tapping `⋮` now opens **Start mix**, **Play next**, **Add to queue**, **Add to / Remove from liked songs**, **Download / Remove download**, **Save to playlist** (inline picker + new playlist), **Remove from queue**, **Go to album**, **Go to artist**, **View song credits**, and **Share**.
- **In-App Volume Control in Now Playing:** Replaced the bottom dock's Lyrics button with a live **Volume** control (expandable glassmorphic slider with `-`, `+`, and mute synced to media volume) to protect hardware volume buttons; tapping the inline lyric line still opens Synced Lyrics directly.
- **EBU R128 Volume Normalization (Streaming + Local Files):** Added ITU-R BS.1770-4 / EBU R128 K-weighted loudness normalization (`-13.5 LUFS` target) with an on/off switch in **Settings** and **DSP / EQ**, balancing volume cleanly across YouTube Music streams and local `.mp3`, `.flac`, `.wav`, `.m4a`, `.opus`, and `.ogg` tracks using locked per-track gain, a distortion-free linear limiter, and automatic EQ headroom compensation.
- **LHDCv5 & Hi-Res Bluetooth Audio Support:** Detects live negotiated Bluetooth codecs (**LHDCv5**, **LHDC**, **LDAC**, **aptX Lossless / Adaptive / HD**, **LC3**, **Opus**, **AAC**, **SBC**) with bit depth and sample rate badges, requests unresampled Hi-Res output paths on Android 14+, expands Bit-Perfect Direct Mode to Hi-Res Bluetooth, and adds 24/32-bit visualizer tapping with Bluetooth latency compensation.
- **Download Network Policy & Queue Controls:** Choose **Wi-Fi Only**, **Wi-Fi or Mobile Data**, or **Mobile Data Only** in **Settings**, and manage queued downloads with per-song and bulk **Pause**, **Resume**, **Remove**, **Remove all**, and **Remove all in queue** actions.

### Improvements (`BUFFED`)
- **Resilient 5-Slot Offline Download Queue:** Strictly limits active downloads to **5 at a time** while keeping remaining songs queued, stages downloads to `.part` files with HTTP `Range` resumption and 8-retry exponential backoff for unstable internet, and automatically pauses when offline and resumes from the exact saved byte offset once connectivity returns.

### Bugfixes (`BUGFIX`)
- **Fixed Repeated In-App Update Loop & Seamless Retry:** Upgraded in-app updates to use Android `PackageInstaller.Session` with real install status tracking, live installed-package version & signing certificate verification, pre-install APK checks, clear error banners with one-tap **Try again**, automatic update cache cleanup, and monotonic `versionCode` enforcement so updated devices never re-prompt.

---

## Patch 1.2.06 — *Seamless In-Place Updates*
**Date:** December 15, 2026

> **Patch Highlights:** Enabled permanent release signing across local and GitHub Release builds so Audra updates smoothly in-place without uninstalling or losing your playlists, history, or downloads.

### Improvements (`BUFFED`)
- **Seamless In-Place Updates:** Every official Audra release is now signed with a permanent release certificate (V1/V2/V3) so updating to newer versions preserves all your settings, playlists, listening history, and offline downloads automatically.

---

## Patch 1.2.05 — *Fix Phantom "Audra" Playlist from Downloads on Home*
**Date:** December 15, 2026

> **Patch Highlights:** Fixed a bug where downloading songs into `Music/Audra` automatically created a duplicate **"Audra"** playlist/album tile on **Home** that stayed behind even after deleting the downloaded songs.

### Bugfixes (`BUGFIX`)
- **No More Phantom "Audra" Playlist on Home:** Excluded Audra's managed `Music/Audra` downloads folder from the device's local album scanner so downloaded songs stay cleanly inside **Downloads** (and your phone's Files/Music apps) instead of spawning an extra **"Audra"** album tile on Home.
- **Pruned Empty Local Collections Automatically:** Local collections now drop tracks that are deleted and remove themselves immediately if no tracks remain, preventing empty ghost tiles from lingering on Home or in Library.

---

## Patch 1.2.04 — *Full Light Mode Parity, Unified UI & Tactile Polish*
**Date:** December 15, 2026

> **Patch Highlights:** Completed a full UI/UX polish pass across the entire app — every screen, shimmer, dialog, and overlay now adapts cleanly to **Light, Dark, and AMOLED** themes, top-level tabs (**Home**, **Explore**, **Library**) share unified header metrics and a consistent back button, Downloads now confirms before deleting a song, top banners stack without overlapping, and screen navigation uses smooth crossfade transitions.

### UI & UX Improvements (`IMPROVED`)
- **Complete Light, Dark & AMOLED Parity:** Adapted **Playlist / Album Detail**, **Artist**, **Search**, **Moods & Genres**, **Account & Integrations**, **Discord**, **Spotify**, **Listen Together**, **About dialogs**, **Update overlays**, **Network Status pills**, and **loading shimmers** to follow the active theme cleanly with crisp contrast.
- **Unified Tab Headers & Calm Monochrome Styling:** Standardized header typography, spacing, and icon sizing across **Home**, **Explore**, and **Library**, introduced a shared `AudraBackButton`, and cleaned up legacy neon cyan/gradient cards across Library, Explore, and playlist/integration dialogs.
- **Safer Downloads & Easier Touch Targets:** Added a confirmation dialog before deleting an offline download in **Downloads**, added spacing between **Delete** and **More (`⋮`)**, and widened compact icon buttons (`38dp–40dp`) across track rows, search results, downloads, and the Up Next queue.
- **Non-Overlapping Overlays & Smooth Transitions:** Stacked network banners, minimized update pills, and toast snackbars cleanly so they never collide at the top of the screen, and added fast `150ms` crossfade transitions between views.

---

## Patch 1.2.03 — *Offline Cover Art & Lyrics, Fixed Delete & Downloads Rescan*
**Date:** December 15, 2026

> **Patch Highlights:** Downloads now bundle each song's **cover artwork (logo), artist/title metadata, and synced lyrics** for 100% offline playback, fixed the **Delete** button in Downloads so removed songs vanish immediately, removed the separate **Rescan device audio** card from Settings, and placed a clean **Rescan** button right inside **Downloads**.

### New Features (`NEW`)
- **Complete Offline Downloads (Artwork + Artist + Lyrics):** Downloading a track now saves a local copy of its album cover art, full title/artist/album tags in `Music/Audra`, and its synced lyrics (`.lrc` + offline index) so artwork, artist credits, and live lyrics all work without internet.
- **Rescan Button Inside Downloads:** Removed the separate **Rescan device audio** section from Settings and added a spinning **Rescan** refresh button at the top of **Downloads** to refresh downloaded files and device audio in one tap.

### Bugfixes (`BUGFIX`)
- **Fixed Delete Button in Downloads:** Fixed deleted downloads lingering in the list by removing the audio file, cached cover art, offline lyrics, and stale cached playlist/library references immediately upon deletion.

---

## Patch 1.2.02 — *Active Download Pill on Home, Storage Permission & Downloads Manager*
**Date:** December 15, 2026

> **Patch Highlights:** Added a live **Download progress button on Home** that appears only while songs are actively downloading, added a clear **Music & Audio permission check** before saving downloads into `Music/Audra`, and made **Settings → Offline Downloads** clickable to browse, play, and manage all your downloaded music.

### New Features (`NEW`)
- **Active-Only Download Button on Home:** Shows a compact circular progress pill with live percentage right beside Search on the Home top bar only while downloads are in progress, and hides automatically once finished.
- **Music & Audio Permission Prompt for Downloads:** Requests Android's Music & Audio permission before saving offline songs to `Music/Audra` (and starts the download automatically the moment permission is allowed).
- **Downloads Manager in Settings:** Tapping **Settings → Offline Downloads** (or Home's active download pill) now opens a dedicated **Downloads** screen displaying active downloads with live progress bars and every saved offline song with **Play**, **Shuffle**, and **Remove** controls.

---

## Patch 1.2.01 — *Lyrics Back Navigation Fix*
**Date:** December 15, 2026

> **Patch Highlights:** Fixed pressing Back or tapping the top-left button while viewing **Synced Lyrics** so it returns cleanly to the **Music Player** instead of collapsing all the way to Home.

### Bugfixes (`BUGFIX`)
- **Return from Lyrics to Music Player:** Pressing the Android Back button/gesture, tapping the top-left Back arrow, swiping down, or tapping the compact cover thumbnail in Lyrics now returns directly to the **Now Playing** screen instead of exiting straight to Home.

---

## Patch 1.1.26 — *Live Current Lyric in Now Playing*
**Date:** December 15, 2026

> **Patch Highlights:** Added a live synced **Current Lyric** line directly above the song title inside **Now Playing** (tappable to open full lyrics) with an on/off toggle and live preview in **Settings → Appearance**.

### New Features (`NEW`)
- **Current Lyrics Above Song Title:** Displays the actively sung synced lyric line cleanly right above the song title in **Now Playing** with smooth vertical crossfade transitions, automatic marquee for longer lines, and one-tap jump into full Synced Lyrics.
- **Appearance Toggle & Preview:** Added a **Current Lyrics in Player** switch inside **Settings → Appearance** (with live preview and persistent preference) so you can turn the inline lyric line on or off anytime.
- **Dropdown Font Picker:** Redesigned the **Font** selector in **Settings → Appearance** into a compact dropdown listing each font with an `Aa` typeface preview and name (e.g., `Aa Plus Jakarta Sans (YT Music)`, `Aa Inter (Apple Music)`, `Aa DM Sans (Spotify)`).

---

## Patch 1.1.25 — *Real-Time Audio-Reactive Visualizer*
**Date:** December 15, 2026

> **Patch Highlights:** Replaced the old static **Pulse Ring** style in **Settings → Appearance** with a real-time **Audio Reactive** visualizer synced directly to the playing song's actual bass, vocals, and treble via a bit-transparent 512-point FFT engine — no microphone permission required.

### New Features (`NEW`)
- **Real-Time Audio-Reactive Visualizer:** Reads the live decoded audio stream directly from ExoPlayer (bit-transparent passthrough with AudioTrack latency alignment) to drive 64 symmetrical precision frequency bars, gravity peak-hold dots, a fluid inner audio contour ribbon, kick-reactive shockwave rings, and subtle beat-synced cover pulse.
- **Zero-Permission & All-Output Compatible:** Works across phone speakers, Bluetooth earbuds, wired headphones, and USB DACs on every local or streaming track without asking for microphone permission.
- **Updated Appearance Studio Preview:** Renamed **Pulse Ring** to **Audio Reactive** with a refreshed icon and a live preview card that also adapts to Light, Dark, and AMOLED themes.

---

## Patch 1.1.24 — *Animated Audra Logo Launch Loader*
**Date:** December 15, 2026

> **Patch Highlights:** Added a smooth **Audra Logo Launch Screen** with native Android 12+ splash handoff, subtle soundwave ripple & animated equalizer bars, and live status feedback so opening Audra feels polished and responsive while your library and recommendations load.

### New Features (`NEW`)
- **Animated Logo Loading Screen:** Displays the Audra logo with a gentle pulse, soft concentric soundwave ripples, animated 5-bar waveform, and live status text (`Opening Audra...` → `Loading your music...` → `Ready`) adapted cleanly to **Light**, **Dark**, and **AMOLED** themes, transitioning smoothly into Home as soon as your music is ready.
- **Native Cold-Start Splash Theme:** Configured Android 12+ splash screen styling (`values-v31` & `values-night-v31`) with the Audra emblem so cold starts never flash a blank screen.

---

## Patch 1.1.23 — *Clean Flat Home & Full Light Mode Player*
**Date:** December 15, 2026

> **Patch Highlights:** Removed the colored background gradient behind **Home** for a crisp, simple, user-friendly look across Light, Dark, and AMOLED themes, and adapted the **Now Playing** screen, **Lyrics**, **DSP / EQ**, **Queue**, **Audio Output**, and **Sleep Timer** sheets to follow **Light**, **Dark**, and **AMOLED** seamlessly.

### UI / UX Fixes (`UI / UX`)
- **Clean, Gradient-Free Home:** Removed the top artwork gradient wash behind Home and replaced Home banner gradients and dark-only text colors with flat, high-contrast theme cards so Light Mode looks crisp and uncluttered.
- **Full Light Mode for Music Player & Sheets:** Adapted **Now Playing**, **Synced Lyrics**, **Equalizer (DSP / EQ)**, **Queue**, **Audio Output**, **Sleep Timer**, and quality/source badges so every player panel matches your selected **System**, **Light**, **Dark**, or **AMOLED** theme with clear text and status-bar contrast.

---

## Patch 1.1.22 — *Bigger Now Playing Title & Simple Sleep Timer*
**Date:** December 15, 2026

> **Patch Highlights:** Enlarged the **Now Playing** song title for clearer readability, placed a dedicated **Sleep Timer** button right beside **Output** at the top of Now Playing with a live countdown pill, and redesigned both the **Sleep Timer** and **Audio Output** sheets to be clean, simple, and effortless to use.

### UI / UX Fixes (`UI / UX`)
- **Bigger Now Playing Song Title:** Increased the song title size and bold weight on the Now Playing screen with smooth auto-scrolling marquee on long titles so tracks read clearly at a glance.
- **Top-Bar Sleep Timer Beside Output:** Added a dedicated **Sleep Timer** button directly next to the **Output** button at the top right of Now Playing that transforms into a live countdown pill (e.g. `14:32` or `End`) while active.
- **Simple, User-Friendly Sleep Timer:** Replaced the cramped timer chips inside Output with a clean dedicated bottom sheet featuring a live countdown display, quick **+5 min** and **Turn off** buttons, one-tap duration presets (`5 min` to `1 hour`), and **End of current song**.
- **Cleaner Audio Output Sheet:** Refreshed the Audio Output picker into a calm matte device list matching the rest of Audra.

---

## Patch 1.1.21 — *Music Folder Downloads, Themes, Fonts, Keep Screen On & Wi-Fi/Data Quality*
**Date:** December 15, 2026

> **Patch Highlights:** Downloaded songs now save directly into your phone's **Music/Audra** folder as real playable music files, **Settings → Appearance** now leads with **Theme (System, Light, Dark, AMOLED)**, custom **Fonts (System, YouTube Music, Apple Music, Spotify)**, and **Keep Screen On (Off, Now Playing, Always)**, plus dedicated **On Wi-Fi** and **On Mobile Data** streaming quality pickers.

### New Features (`NEW`)
- **Save Downloads to Phone Music (`Music/Audra`):** Downloading a track now saves a real `.m4a` music file directly into your phone's public **Music/Audra** folder with song title, artist, and album tags so it shows up in Android's Files and stock Music apps.
- **Themes (`System`, `Light`, `Dark`, `AMOLED`):** Placed **Theme** first inside **Settings → Appearance** with full Light Mode support, automatic System theme following, and live status/navigation bar contrast.
- **Custom App Fonts:** Switch Audra's typography instantaneously between **System**, **YouTube Music**, **Apple Music**, and **Spotify** font styles (bundled offline with live font previews).
- **Keep Screen On:** Choose between **Off (Default)**, **Now Playing**, or **Always** in **Settings → Appearance**.
- **On Wi-Fi & On Mobile Data Streaming Quality:** Added dedicated clickable **On Wi-Fi** and **On Mobile Data** screens (`Lossless`, `High`, `Medium`, `Low`) with a live `IN USE` indicator and real bitrate selection.

---

## Patch 1.1.19 — *Saved Queue on Reopen & Notification Shuffle/Repeat*
**Date:** December 15, 2026

> **Patch Highlights:** Fixed losing your Up Next queue and Next button when closing and reopening Audra while playing, added **Shuffle** and **Repeat** buttons directly to the Android media notification & lockscreen, and added clean **Shuffle on** / **Repeat** text labels inside Now Playing.

### Bugfixes (`BUGFIX`)
- **Persistent Dynamic Player & MiniPlayer Colors:** Saved extracted album-art colors to the playback session & listening history and preserved them across startup syncs so the translucent MiniPlayer glass and Now Playing tint stay matched to the song's album art immediately after closing and reopening Audra.
- **Preserved Queue & Next Skip After Closing App:** Saved the active track, Up Next queue, Shuffle, and Repeat state on device so reopening Audra restores your exact queue and Next/Previous controls immediately — plus automatic Song Radio recovery if you tap Play or Next on a song without a queue.

### New Features (`NEW`)
- **Notification & Lockscreen Shuffle and Repeat:** Added **Shuffle** and **Repeat** controls to the Android media notification and lockscreen with live active-state icons synced bidirectionally with Audra.
- **Shuffle & Repeat Labels in Now Playing:** Added clear **Shuffle / Shuffle on** and **Repeat / Repeat all / Repeat one** text labels exclusively inside the Now Playing screen (kept icon-only in the notification and minimized player).

---

## Patch 1.1.17 — *Simple What's New & Combined Live Updates*
**Date:** December 15, 2026

> **Patch Highlights:** Redesigned **What's New** into a calm, simple, user-friendly layout, combined intermediate patches cleanly into live releases, and made the in-app update dialog smoothly scrollable across multi-version jumps.

### UI / UX Fixes (`UI / UX`)
- **Simple, User-Friendly What's New Screen:** Replaced bordered gold cards, rainbow badges, and duplicate filter bars with a clean matte dark layout grouped simply into **New**, **Improvements**, **Fixes**, and **Privacy & security**, written in plain everyday English.
- **Scrollable In-App Update Notes:** Made the **What's New** card inside the update popup smoothly scrollable with a subtle fade & edge scroll indicator so users can easily read every combined update without cutoff.

### Improvements (`BUFFED`)
- **Combined Multi-Version Updates:** Updating from any older live version (such as `v1.1.0` to `v1.2.1`) automatically combines every release in between into one unified, deduplicated What's New list, and live GitHub Releases roll all intermediate patches cleanly into the target live version without internal test-build noise.

---

## Patch 1.1.16 — *Complete Artist Songs & Show All*
**Date:** December 15, 2026

> **Patch Highlights:** Fixed the Artist Page **"Show all"** button so it loads the artist's complete song catalog (up to 200 tracks across YouTube Music's full songs endpoint, pagination, and discography) instead of stopping at a small preview, and moved the **Show all** / **Show less** pill directly underneath the songs list.

### Bugfixes (`BUGFIX`)
- **Complete Artist Songs Catalog:** Followed each artist's official YouTube Music **All Songs** browse endpoint (`bottomEndpoint` + paginated continuations) plus discography & artist-verified fallback so tapping **Show all** reveals their entire song list (and **Play** / **Shuffle** queue the full catalog).
- **Accurate Album & Duration Metadata on Artist Rows:** Parsed extra flex/fixed columns on artist song lists so album subtitles and durations appear cleanly on every track.

### UI / UX Fixes (`UI / UX`)
- **Show All Button Below Songs:** Removed the small top-right **See all** label beside **Top songs** and placed a clean **Show all** / **Show less** matte pill directly underneath the top 5 songs (with a subtle inline spinner while loading remaining tracks).

---

## Patch 1.1.15 — *In-App Auto-Updater*
**Date:** December 15, 2026

> **Patch Highlights:** Added a built-in **In-App Auto-Updater** so users on older Audra versions automatically receive a clean update popup with a plain-English **What's New** summary, can download & install directly inside the app, and can **Minimize** the download into a compact floating pill to keep listening uninterrupted.

### New Features (`NEW`)
- **Automatic In-App Update Popup:** Checks GitHub Releases on startup and pops up a clean native update sheet whenever a newer version of Audra is available, summarizing the release notes into short, easy-to-read highlights without technical jargon.
- **Background Download & Minimize Pill:** Tap **Update now** to stream the verified APK inside Audra with live MB and percentage progress, or tap **Minimize** to collapse it into a compact top pill so you can keep playing music and browsing — then tap the pill once it finishes to launch Android's installer.
- **Manual Check for Updates:** Added a **Check for Updates** row in **Settings → About** showing your current version and live download/ready status at any time.

### Security (`SECURITY`)
- **Verified HTTPS & SHA-256 APK Integrity:** Enforces HTTPS downloads strictly from official GitHub Release hosts, verifies the downloaded APK's **SHA-256** checksum before launching Android's package installer, and scopes the app's `FileProvider` strictly to `cache/updates/`.

---

## Patch 1.1.14 — *Artist Pages & Pull-to-Refresh*
**Date:** December 15, 2026

> **Patch Highlights:** Added native YouTube Music–style **pull-to-refresh** on **Home** & **Explore** with fresh taste-seeded **Quick picks**, plus clickable artist names opening a dedicated **Artist Page** with Top songs, Albums, Singles, and related artists.

### New Features (`NEW`)
- **Pull-to-Refresh on Home & Explore:** Swipe down from the top of **Home** to pull fresh personalized YouTube Music recommendations, rotate 2 taste-seeded Song Radio sources from your history & liked songs, surface unseen tracks first in **Quick picks**, and refresh active inline moods or local songs—plus native pull-to-refresh on **Explore** for Top 20, New Releases, and Charts.
- **Clickable Artists & Full Artist Page (`ArtistScreen`):** Tap any artist name right inside **Now Playing**, **Synced Lyrics**, **Track Actions (`⋮` → Go to artist)**, **Album headers**, **Search**, or **Library → Artists** to open their dedicated Artist Page with full-bleed banner art, monthly listener count, **Play / Shuffle / Radio** controls, **Top songs**, **Albums**, **Singles & EPs**, **Fans might also like** (clickable!), and expandable **About** bio.
- **Multi-Artist Picker:** Tapping a collaboration track (e.g., *Artist A, Artist B*) opens a clean **Go to artist** picker so you can jump to any featured artist.

### UI / UX Fixes (`UI / UX`)
- **Larger CD / SACD Disc Framing:** Expanded the sleeve-and-translucent-disc player to fill the Now Playing stage over 40% larger with tighter edge margins.

---

## Patch 1.1.12 — *Clear Glass Disc & Sleeve Visualizer*
**Date:** December 15, 2026

> **Patch Highlights:** Redesigned the **CD / SACD Disc** Now Playing visualizer with a square album sleeve, translucent frosted grooved disc, spinning matte-black center label with curved track & artist typography, and an animated black-and-gold straight tonearm.

### UI / UX Fixes (`UI / UX`)
- **Clear Disc & Album Sleeve Player (`CD / SACD Disc`):** Replaced the circular holographic disc with a wide album-sleeve + semi-transparent frosted grooved disc composition (letting the album cover show through the glass edge), dynamic curved song & artist lettering spinning on the matte-black center label, and a brushed-gold straight tonearm that drops onto the grooves on Play and tracks song progress.

---

## Patch 1.1.11 — *Accurate Song Covers & Cleaner Player Bar*
**Date:** December 15, 2026

> **Patch Highlights:** Fixed songs showing the wrong album cover (such as playlist covers bleeding onto individual tracks or shared local folder covers) and neutralized the permanently-highlighted cyan **DSP / EQ** icon in Now Playing.

### Bugfixes (`BUGFIX`)
- **Fixed Wrong Album Covers on Imported Playlists, Charts & Local Songs:** Stopped Spotify playlist embeds and YouTube playlists from stamping one playlist cover onto every track, added exact per-track **Spotify oEmbed** cover lookup with persistent disk caching, upgraded YouTube Music song matching to strict title + artist verification (no more blind first-result mismatches), replaced `.distinctBy` track merging with cover-preserving merging + automatic History self-healing, and switched local audio cover loading to per-file embedded ID3/FLAC artwork extraction.

### UI / UX Fixes (`UI / UX`)
- **Neutral Now Playing `DSP / EQ` Icon:** Removed the always-on cyan tint from **DSP / EQ** in the Now Playing bottom dock so it matches **Queue** and **Output** cleanly when idle.

---

## Patch 1.1.9 — *Minimal Equalizer & Advanced DSP*
**Date:** December 15, 2026

> **Patch Highlights:** Redesigned the **DSP / EQ** sheet into a calm, native monochrome **Equalizer** with 1-tap preset pills, thin **Bass / Vocals / Treble** sliders, everyday playback switches, and a simple **Advanced** toggle for pro DSP controls.

### UI / UX Fixes (`UI / UX`)
- **Minimal Native Equalizer Sheet:** Replaced cluttered technical cards with borderless matte surfaces, solid-white preset pills (*Flat*, *Audiophile*, *Deep Sub*, *Vocal Air*, *Rock & Band*, *Pop & Club*, *Late Night*, *Studio Ref*), custom thin center-zero sliders for **Bass**, **Vocals**, and **Treble**, and clean `AudraIosSwitch` toggles for **Normalize volume**, **Gapless playback**, and **Crossfade**.
- **Expandable `Advanced` Section:** Tucked the **10-Band Equalizer** (with center-outward vertical faders), **Preamp**, **Peak limiter**, **Automix**, **Bit-perfect USB output**, and a compact **Signal Info** readout behind a single **Advanced** row.

---

## Patch 1.1.7 — *Backdrop Polish & Release Automation*
**Date:** December 15, 2026

> **Patch Highlights:** Fixed translucent Now Playing background bleed-through across all 4 backdrop styles, sanitized internal HyperOS Bluetooth output labels, and added automated cumulative GitHub Release notes with **What's New** visual snapshots.

### What's New — Snapshots

<table align="center">
  <tr>
    <td align="center" valign="top">
      <img src="./docs/screenshots/archive/homev1.png" alt="Home &amp; Quick Picks" width="220" />
      <br /><sub><b>Home &amp; MiniPlayer Controls</b></sub>
    </td>
    <td align="center" valign="top">
      <img src="./docs/screenshots/archive/now_playing_vinyl.png" alt="Vinyl Turntable Player" width="220" />
      <br /><sub><b>Now Playing · Vinyl Turntable</b></sub>
    </td>
    <td align="center" valign="top">
      <img src="./docs/screenshots/archive/lyrics.png" alt="Synced LRCLIB Lyrics" width="220" />
      <br /><sub><b>LRCLIB Synced Lyrics</b></sub>
    </td>
  </tr>
</table>

### New Features (`NEW`)
- **Automated Cumulative GitHub Release Notes:** Every GitHub Release now compiles all `PATCH_NOTES.md` entries since the previous release tag, embeds **What's New** screenshots from `docs/screenshots/`, attaches the APK SHA-256 hash, and links the full commit diff.

### UI / UX Fixes (`UI / UX`)
- **Opaque Now Playing Backdrop Base:** Added a solid theme base layer underneath `Ambient Wash` and `Subtle Tint` gradients so **Home** or **Settings** never bleed through behind the full-screen player.
- **Clean Bluetooth Output Names:** Filtered out internal Android/HyperOS ROM placeholder tokens (such as `dontapplycevolumeBT`) so wireless audio outputs display cleanly as **Bluetooth Audio** when no friendly name is reported.

---

## Patch 1.1.6 — *Studio Customization Suite*
**Date:** December 15, 2026

> **Patch Highlights:** Expanded **Settings → Appearance** into a full UI customization studio with **Retro Cassette** & **Pulse Ring** visualizers, **4 Vinyl Deck Finishes**, an **Animated Wavy Seek Bar**, **3 Bottom Nav & MiniPlayer styles**, **4 Now Playing backdrops**, and global show/hide control for the **`Hi-Fi · OPUS 160 KBPS`** badge.

### New Features (`NEW`)
- **Retro Cassette & Pulse Ring Visualizers:** Added a dual-reel smoked **Retro Cassette Deck** (whose tape spools wind from left to right as the song plays) and a **40-Bar Radial Pulse Ring** around circular album art—bringing Now Playing to 6 total visualizers.
- **4 Vinyl Turntable Deck Finishes:** Switch your turntable hardware between **Studio Silver**, **Stealth Black**, **Walnut Wood**, and **Obsidian Gold** (with matching brushed-gold tonearm, platter rim & knobs).
- **Animated Wavy Seek Bar & 4 Player Backdrops:** Switch between **Smooth**, **Animated Wavy**, and **Minimal** scrubbers, plus **Ambient Wash**, **Subtle Tint**, **Spotlight**, and **Pure Dark** Now Playing backdrops.
- **Bottom Nav & MiniPlayer Styles:** Choose **Floating Pill**, **Docked Bar**, or **Minimal** icons-only bottom navigation, plus **Color Glass**, **Clean Dark**, or **Capsule Pill** MiniPlayer bars.

### UI / UX Fixes (`UI / UX`)
- **Global `Hi-Fi · OPUS 160 KBPS` Show/Hide Toggle:** Toggling **Show Hi-Fi · OPUS 160 KBPS Badge** in **Settings → Appearance** now hides or shows quality pills across Now Playing, MiniPlayer, Queue, Track Actions, Library, History, and Search—plus a new toggle for the top Source pill and a 1-tap **Reset Appearance to Defaults** action.

---

## Patch 1.1.5 — *Vinyl Studio & Seamless Playback*
**Date:** December 15, 2026

> **Patch Highlights:** Introducing the dedicated **Appearance Hub** with an animated **Vinyl Turntable** player & moving tonearm, instant ~240ms YouTube audio playback, silent 5-song offline queue caching, responsive layouts for every Android device, and in-app Patch Notes.

### New Features (`NEW`)
- **Settings → Appearance Hub & Vinyl Turntable:** Switch Now Playing between **Classic Card**, spinning **Vinyl Turntable** (with album art spinning inside the center label & an animated metallic tonearm that drops on Play, tracks song progress, and lifts off on Pause), **Holographic CD / SACD Disc**, and **Full-Bleed Editorial**. Customize **App Theme** (`AMOLED Black`, `Obsidian Dark`, `Midnight Navy`, `Warm Charcoal`), **7 Accent Colors**, artwork corners, and ambient glow with a live interactive preview.
- **In-App What's New:** Clean, simple changelog right inside **Settings → About → What's New** summarizing new features, improvements, fixes, and security updates in plain English.
- **Live Network Status Messages:** Floating dark-glass status pill displays **No connection**, **Slow connection**, and **Connected**, automatically resuming catalog refresh, queue prefetch, and scrobble sync when back online.
- **Dedicated About Page, Developer Socials, Ko-fi & GCash QR:** Clickable **About Audra** screen featuring creator credits (`Eljan F. Ajento (1nsayne)`) with a clickable Developer socials popup (**Facebook**, **Instagram**, and **GitHub**), pre-filled Support Email, **Ko-fi** (`ko-fi.com/1nsayne`), and a high-res **GCash QR** dialog with 1-tap **Save QR to Gallery** and **Copy Mobile Number**.
- **YouTube Music–Style History in Library:** Moved History out of Queue into Library (top-bar `↺` History clock icon + `History` tab) grouped by **Today**, **Yesterday**, **This week**, and **Earlier** (up to 100 tracks + Clear History).
- **Automatic Test → Prod Versioning:** Local debug test builds auto-increment `VERSION_PATCH` & `VERSION_CODE` via `version.properties`, while production GitHub Releases publish that exact tested version APK.

### Performance & Improvements (`BUFFED`)
- **Instant Playback (~240ms) + Silent 5-Song Offline Queue:** Upgraded stream resolution to the `VISIONOS` InnerTube client with pre-warmed session tokens and a 450ms ExoPlayer start buffer. Up to 5 upcoming queued songs silently pre-cache to disk for 0ms skips and offline continuity.
- **Responsive Layouts for All Android Devices:** Centralized `LocalAudraLayout` window-class metrics supporting compact small phones, short/split-screen windows, automatic 2-pane landscape & tablet Now Playing, and 2/3/4-column adaptive grids.
- **Seamless Google Sign-In:** Dynamic Chromium user-agent, regional Google domains, Android Autofill, popup & back-navigation support, and zero-flash dark connecting overlay.

### UI / UX Fixes (`UI / UX`)
- **Minimized MiniPlayer Previous Button:** Added the left **Previous (`⏮`)** control beside Play/Pause and Next in the floating MiniPlayer with compact-width scaling.
- **Bottom Navigation Icon Contrast:** Fixed active **Home / Explore / Library** icons becoming invisible on dark/monochrome album art using pure white active icons inside a frosted pill plus a minimum-lightness safeguard in `ArtworkPaletteExtractor`.
- **Static Total Track Duration:** Right timestamp on Now Playing now shows static total duration (e.g., `4:13`) instead of counting down.
- **Natural Silent Caching:** Removed technical "5 songs ready offline / Buffering" labels so background queue pre-caching works seamlessly behind the scenes.

### Bugfixes (`BUGFIX`)
- **Fixed HTTP 403 Playback Failure:** Resolved ExoPlayer `Source error (Response code: 403)` triggered by YouTube iOS PO-token gating by migrating to `VISIONOS` full HTTP 200 streams with automatic NewPipeExtractor fallback on retry.
- **Fixed Pause Button & Lockscreen Next/Previous Controls:** Migrated `QueueForwardingPlayer` to Media3's official `ForwardingSimpleBasePlayer` so Pause, Play, end-of-track auto-advance, and Lockscreen / Notification / Bluetooth **Previous (`⏮`)** & **Next (`⏭`)** buttons all work reliably.

### Security (`SECURITY`)
- **Android Keystore AES-256-GCM Encryption:** Encrypted all persisted auth cookies & integration tokens at rest with automatic migration from plaintext.
- **Network & Platform Hardening:** Enforced HTTPS-only `network_security_config`, set `android:allowBackup="false"`, authenticated & encrypted Listen Together payloads, restricted external `MediaSession` playlist mutation commands, and removed legacy Spotify/Discord WebViews.

---

## Patch 1.0.0 — *Initial Launch*
**Date:** December 14, 2026

> **Patch Highlights:** First public release of Audra on GitHub Releases & GitHub Packages — native Android audiophile music player blending Local Hi-Res FLAC/WAV playback with YouTube Music, synced lyrics, and 10-band DSP EQ.

### New Features (`NEW`)
- **Hybrid Home & Localized Explore:** Spotify + YouTube Music hybrid Home with live inline mood filters, country-localized **Top 20 Hits**, **New Releases**, and **Moods & Genres** hubs with real cover artwork.
- **Multi-Category Smart Search:** Live autocomplete suggestions, cached search across **All**, **Songs**, **Videos**, **Albums**, **Playlists**, **Artists**, and **Library**, plus persisted recent searches.
- **Smart Radio & Drag-to-Reorder Queue:** 2-tier queue (**Next in Queue** + **Next From**) with left-side drag handles and genre/artist-matched YouTube Music Song Radio autoplay.
- **Audiophile DSP Engine & Synced Lyrics:** Float32 internal audio pipeline, 10-band EQ with presets, peak limiter, loudness normalization, bit-perfect USB DAC awareness, and LRCLIB synced lyrics with opaque dark readability mode.
- **Integrations & Offline Downloads:** YouTube Music account sync, Spotify playlist paste-link & Share-to-Audra import, 1-tap Discord Rich Presence, Last.fm & ListenBrainz scrobbling, Listen Together rooms, and offline track caching.

### UI / UX Fixes (`UI / UX`)
- **Dark Obsidian Shimmer Loading:** Replaced procedural placeholder shapes with smooth animated dark shimmer skeletons and minimal matte-black fallback artwork across all screens.
