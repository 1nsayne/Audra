export interface ScreenshotItem {
  id: string;
  src: string;
  title: string;
  subtitle: string;
  category: "Player" | "Discovery" | "Customization" | "Audio" | "System";
  aspect?: "tall" | "standard";
}

export interface EqPreset {
  id: string;
  name: string;
  description: string;
  bass: number;
  vocals: number;
  treble: number;
  bands: [number, number, number, number, number, number, number, number, number, number];
}

export interface PatchEntry {
  version: string;
  title: string;
  date: string;
  highlight: string;
  badge: "Latest" | "UI & UX" | "Feature" | "Fix";
  items: {
    tag: "NEW" | "IMPROVED" | "FIX" | "SECURITY";
    label: string;
    detail: string;
  }[];
}

export interface FaqItem {
  question: string;
  answer: string;
}

export const AUDRA_LINKS = {
  repo: "https://github.com/1nsayne/Audra",
  license: "https://github.com/1nsayne/Audra/blob/main/LICENSE",
  releasesLatest: "https://github.com/1nsayne/Audra/releases/latest",
  releasesAll: "https://github.com/1nsayne/Audra/releases",
  packages: "https://github.com/1nsayne/Audra/packages",
  issues: "https://github.com/1nsayne/Audra/issues",
  patchNotes: "https://github.com/1nsayne/Audra/blob/main/PATCH_NOTES.md",
  kofi: "https://ko-fi.com/1nsayne",
  githubProfile: "https://github.com/1nsayne",
  facebook: "https://www.facebook.com/1nsayne",
  instagram: "https://www.instagram.com/_yashiooo/",
  email: "mailto:eljanajento2003@gmail.com",
  emailAddress: "eljanajento2003@gmail.com",
} as const;

export const AUDRA_META = {
  name: "Audra",
  tagline: "Native Android & Windows audiophile music player",
  fallbackVersion: "1.3.02",
  fallbackTag: "v1.3.02",
  fallbackBuild: 10302,
  fallbackDate: "December 27, 2026",
  fallbackPublishedAt: "2026-12-27T08:05:00Z",
  fallbackApkUrl:
    "https://github.com/1nsayne/Audra/releases/download/v1.3.02/Audra-v1.3.02.apk",
  fallbackApkSizeBytes: 19960000,
  fallbackApkSizeLabel: "19.0 MB",
  fallbackSha256Url:
    "https://github.com/1nsayne/Audra/releases/download/v1.3.02/Audra-v1.3.02.apk.sha256",
  fallbackSha256Hash: "",
  fallbackWinSetupUrl:
    "https://github.com/1nsayne/Audra/releases/download/v1.3.02/Audra-Windows-v1.3.2-Setup.exe",
  fallbackWinSetupName: "Audra-Windows-v1.3.2-Setup.exe",
  fallbackWinPortableUrl:
    "https://github.com/1nsayne/Audra/releases/download/v1.3.02/Audra-Windows-v1.3.2-Portable.exe",
  fallbackWinPortableName: "Audra-Windows-v1.3.2-Portable.exe",
  minAndroid: "Android 8.0+ (API 26)",
  minWindows: "Windows 10 / 11 (x64)",
  developer: "Eljan F. Ajento",
  handle: "1nsayne",
  mavenCoordinates: "com.audra.music:audra-android",
} as const;

export const HERO_SHOWCASE_SCREENS = [
  {
    id: "cd",
    label: "Clear CD / SACD",
    caption: "Translucent sleeve disc, metallic tonearm & live inline lyric",
    src: "/screenshots/now_playing_cd.jpg",
    glow: "rgba(186, 78, 56, 0.34)",
  },
  {
    id: "visualizer",
    label: "Audio-Reactive",
    caption: "64 symmetrical FFT spectrum bars synced to live bass, vocals & treble",
    src: "/screenshots/now_playing_visualizer.jpg",
    glow: "rgba(196, 86, 62, 0.32)",
  },
  {
    id: "home",
    label: "Hybrid Home",
    caption: "Spotify + YouTube Music feed, live mood pills & floating MiniPlayer",
    src: "/screenshots/home.jpg",
    glow: "rgba(57, 217, 138, 0.22)",
  },
  {
    id: "dsp",
    label: "10-Band DSP",
    caption: "31 Hz – 16 kHz graphic EQ, gapless playback, crossfade & USB DAC",
    src: "/screenshots/dsp_eq.png",
    glow: "rgba(57, 217, 138, 0.20)",
  },
  {
    id: "lyrics",
    label: "Synced Lyrics",
    caption: "Time-synced LRCLIB lyrics with instant return to Now Playing",
    src: "/screenshots/lyrics.jpg",
    glow: "rgba(182, 92, 74, 0.28)",
  },
] as const;

export const GALLERY_SCREENSHOTS: ScreenshotItem[] = [
  {
    id: "home",
    src: "/screenshots/home.jpg",
    title: "Hybrid Home & MiniPlayer",
    subtitle: "Quick picks, Listen again, mood filters & frosted MiniPlayer",
    category: "Discovery",
  },
  {
    id: "cd",
    src: "/screenshots/now_playing_cd.jpg",
    title: "Clear CD / SACD Disc",
    subtitle: "Album sleeve, translucent spinning disc, gold tonearm & live lyric",
    category: "Player",
  },
  {
    id: "visualizer",
    src: "/screenshots/now_playing_visualizer.jpg",
    title: "Real-Time Audio-Reactive",
    subtitle: "Bit-transparent 512-pt FFT engine — 64 precision bars, zero mic permission",
    category: "Player",
  },
  {
    id: "vinyl",
    src: "/screenshots/now_playing_vinyl.png",
    title: "Vinyl Turntable Deck",
    subtitle: "Spinning record, 4 hardware finishes & progress-tracking tonearm",
    category: "Player",
  },
  {
    id: "lyrics",
    src: "/screenshots/lyrics.jpg",
    title: "Synced LRCLIB Lyrics",
    subtitle: "Line-by-line synchronized lyrics cached offline with every download",
    category: "Player",
  },
  {
    id: "appearance-studio",
    src: "/screenshots/appearance_studio.jpg",
    title: "Themes, Fonts & Layout",
    subtitle: "System, Light, Dark & AMOLED themes plus bundled font families",
    category: "Customization",
  },
  {
    id: "appearance-styles",
    src: "/screenshots/appearance_styles.jpg",
    title: "6 Player Visualizers",
    subtitle: "Interactive live preview in Settings → Appearance",
    category: "Customization",
  },
  {
    id: "dsp-eq",
    src: "/screenshots/dsp_eq.png",
    title: "10-Band DSP & Equalizer",
    subtitle: "Quick Bass / Vocals / Treble controls plus expandable 10-band EQ",
    category: "Audio",
  },
  {
    id: "about",
    src: "/screenshots/about.jpg",
    title: "In-App Updates & About",
    subtitle: "Seamless in-place APK upgrades & summarized What's New notes",
    category: "System",
  },
];

export const EQ_BAND_LABELS = ["31", "62", "125", "250", "500", "1K", "2K", "4K", "8K", "16K"] as const;

export const EQ_PRESETS: EqPreset[] = [
  {
    id: "audiophile",
    name: "Audiophile",
    description: "Gentle low-end weight and open air sparkle without coloring mids.",
    bass: 1,
    vocals: 0,
    treble: 2,
    bands: [2, 1, 0, 0, 0, 0, 1, 2, 2, 2],
  },
  {
    id: "flat",
    name: "Flat",
    description: "Pure reference output straight through ExoPlayer & USB DACs.",
    bass: 0,
    vocals: 0,
    treble: 0,
    bands: [0, 0, 0, 0, 0, 0, 0, 0, 0, 0],
  },
  {
    id: "deep-sub",
    name: "Deep Sub",
    description: "Tactile sub-bass rumble tuned for IEMs and closed-back headphones.",
    bass: 5,
    vocals: -1,
    treble: 1,
    bands: [6, 5, 3, 1, -1, -1, 0, 1, 1, 2],
  },
  {
    id: "vocal-air",
    name: "Vocal Air",
    description: "Forward acoustic clarity for OPM ballads, live sessions & vocals.",
    bass: -1,
    vocals: 4,
    treble: 3,
    bands: [-1, -1, 0, 1, 3, 4, 4, 3, 2, 3],
  },
  {
    id: "rock",
    name: "Rock",
    description: "Punchy kick drums, crisp cymbals and full-bodied guitar presence.",
    bass: 3,
    vocals: 1,
    treble: 3,
    bands: [4, 3, 2, 0, -1, 1, 2, 3, 4, 3],
  },
  {
    id: "late-night",
    name: "Late Night",
    description: "Warm, fatigue-free curve crafted for quiet low-volume listening.",
    bass: 2,
    vocals: 1,
    treble: -2,
    bands: [2, 2, 1, 1, 1, 0, -1, -2, -2, -3],
  },
  {
    id: "studio-ref",
    name: "Studio Ref",
    description: "Micro-balanced monitoring curve with controlled upper-mid detail.",
    bass: 0,
    vocals: 1,
    treble: 1,
    bands: [1, 0, 0, 0, 1, 1, 1, 1, 0, 1],
  },
];

export const PATCH_NOTES: PatchEntry[] = [
  {
    version: "1.3.02",
    title: "Camera QR Pairing, Full Bidirectional Library Sync & 1-Click Sound Switching",
    date: "December 27, 2026",
    highlight:
      "SimpMusic-style Camera QR pairing and Devices screen in Android Settings, automatic bidirectional Liked Songs/Playlists/History sync, 1-Tap Sign-In from Mobile + Multi-User PC Profiles, and live Play/Pause/Volume/Sound switching across Phone and PC.",
    badge: "Latest",
    items: [
      {
        tag: "NEW",
        label: "Camera QR Scanner & Settings → Devices (Android ↔ Windows)",
        detail:
          "Scan your Windows PC's QR code with your phone camera to pair over encrypted LAN Wi-Fi + Cloud Relay and send your YouTube Music sign-in & library in one tap.",
      },
      {
        tag: "NEW",
        label: "Automatic Bidirectional Full Library Sync",
        detail:
          "Likes, Unlikes, Custom Playlists, and Recent History stay synced live in both directions between Android and Windows over AES-256-GCM encryption.",
      },
      {
        tag: "NEW",
        label: "1-Click Sound Switching & Multi-User PC Profiles",
        detail:
          "Play/pause, adjust volume, and switch sound output seamlessly between Phone and PC from either device — plus local PC Profiles with artist taste mixing for PC-only users.",
      },
    ],
  },
  {
    version: "1.3.01",
    title: "Zero-Setup Seamless Google Sign-In on Windows Desktop",
    date: "December 27, 2026",
    highlight:
      "Replaced Google Cloud OAuth configuration in Audra Desktop with the exact same zero-setup, 1-click Google / YouTube Music sign-in used on Audra Mobile — instant personalized mixes, Quick Picks, Liked Songs, and playlists for every user.",
    badge: "Feature",
    items: [
      {
        tag: "IMPROVED",
        label: "Zero-Setup Seamless Google Sign-In on Desktop",
        detail:
          "Removed Google Cloud OAuth setup and tester limits in Audra Desktop — clicking Sign in opens Google AccountChooser directly to YouTube Music with DPAPI-encrypted local storage, working out of the box for every user.",
      },
    ],
  },
  {
    version: "1.3.00",
    title: "Audra Connect (Phone ↔ PC Sync), Windows Desktop & Chart Accuracy",
    date: "December 27, 2026",
    highlight:
      "Seamless Spotify Connect–style playback handoff and remote control between Android and the brand-new Audra Desktop for Windows app, external-browser Google Sign-In for per-user playlists & mixes, and hardened multi-artist chart track verification.",
    badge: "Feature",
    items: [
      {
        tag: "NEW",
        label: "Audra Connect (Seamless Phone ↔ Windows PC Sync)",
        detail:
          "Pair Android and Windows via a 6-character code or QR code and transfer playback in one tap — carrying over the active track, millisecond timestamp, queue, shuffle/repeat state, and remote volume over encrypted AES-256-GCM LAN Wi-Fi with automatic Cloud Relay fallback.",
      },
      {
        tag: "NEW",
        label: "Audra Desktop for Windows (Setup & Portable)",
        detail:
          "Native Windows desktop player featuring a Spotify-style 3-pane studio layout, local Hi-Res FLAC/WAV/MP3 scanning, 10-band DSP EQ, Vinyl/CD/Cassette/FFT studio visualizers, synced lyrics, and hardware media keys.",
      },
      {
        tag: "NEW",
        label: "External-Browser Google Sign-In & Per-User Mixes",
        detail:
          "Sign in with Google right in Chrome/Edge/Firefox via PKCE OAuth with Windows DPAPI encryption to sync personal YouTube playlists, Liked Songs, and tailored Made For mixes.",
      },
      {
        tag: "FIX",
        label: "Fixed Multi-Artist Chart Track Mismatches",
        detail:
          "Fixed subtitle artist truncation and hardened verified track scoring with strict title/co-artist/duration checks and stale-link self-healing so Top 20 Philippines tracks always play the exact song.",
      },
    ],
  },
  {
    version: "1.2.09",
    title: "Offline Studio, Personalization Hub, Search Overhaul & Audra Recap",
    date: "December 25, 2026",
    highlight:
      "Dedicated Local & Offline Studio Home, a full 9-category Personalization Hub (tonearm styles & finishes, 5 seek bars, 5 playback time formats, blurred & music-reactive backgrounds, ambient particles, inline Home Screen editor, presets & theme export/import), Spotify Wrapped–style Audra Recap story cards, a multi-layer Search overhaul, and queue/duration/Related playlist fixes.",
    badge: "Feature",
    items: [
      {
        tag: "NEW",
        label: "Dedicated Local & Offline Studio Home",
        detail:
          "Automatically switches to a focused Offline Studio layout when offline or in Local-Only Mode, highlighting local audio, offline downloads, and folders while hiding online-only sections and Explore cleanly.",
      },
      {
        tag: "NEW",
        label: "9-Category Personalization Hub & Inline Home Screen Editor",
        detail:
          "Customize Realistic/Classic/Minimal/Hidden tonearms with 5 finishes, 5 playback time layouts, 5 seek bars (including 52-bar Waveform & Ring-Dot), Minimal/Classic/Modern player layouts, Blurred Art & Music-Reactive backgrounds, Ambient Particles, Custom Accent Picker, UI Density, Serif/Mono fonts, Lyrics styling, inline Home Screen presets/reordering, 5 Studio Presets, and JSON theme import/export.",
      },
      {
        tag: "NEW",
        label: "Full-Screen Spotify Wrapped–Style Audra Recap",
        detail:
          "7 colorful full-screen listening story cards with one-tap 1080×1920 PNG Save & Share export, surfacing automatically on Fridays (weekly), the last 2 days of each month (monthly), and Dec 25–31 (yearly).",
      },
      {
        tag: "IMPROVED",
        label: "Multi-Layer Search Overhaul (Songs + Videos Across All Devices)",
        detail:
          "Queries unfiltered YouTube Music Top Results, Songs, and Videos together with automatic Videos fallback on All & Songs plus consent, region, stale-cookie anonymous retry, and standard YouTube fallbacks.",
      },
      {
        tag: "IMPROVED",
        label: "Settings & Personalization UI/UX Polish",
        detail:
          "Added deep-linking Settings Search, Local Music Library rescan inside Settings, split Playback & Streaming cards, improved Light-theme switch contrast, and subtle haptics.",
      },
      {
        tag: "FIX",
        label: "Queue Duplicates, Negative Duration & Empty Related Playlists Fixed",
        detail:
          "Blocked duplicate tracks in Up Next, fixed corrupted negative durations (-35225252) on unstable internet, fixed empty or 1-song Recommended Playlists in Related, and fixed video artist labels in Search.",
      },
    ],
  },
  {
    version: "1.2.08",
    title: "Fix Next & Previous Queue Loop",
    date: "December 22, 2026",
    highlight:
      "Fixed a playback queue bug where tapping Previous and Next repeatedly could ping-pong between the same two songs and fill Up Next with duplicates.",
    badge: "Fix",
    items: [
      {
        tag: "FIX",
        label: "Dedicated Session Back Stack for Previous",
        detail:
          "Separated Previous track navigation from persistent Listening History so stepping backward moves cleanly through your session and restarts at 0:00 at the start instead of looping between two songs.",
      },
      {
        tag: "FIX",
        label: "Deduplicated Queue Restoration & Deterministic Next",
        detail:
          "Restoring the outgoing song when tapping Previous now deduplicates Up Next, and tapping Next always plays the exact top song shown in Up Next even with Shuffle enabled.",
      },
    ],
  },
  {
    version: "1.2.07",
    title: "Full-Screen Queue, EBU R128 Normalization, Resilient Downloads & LHDCv5",
    date: "December 22, 2026",
    highlight:
      "Redesigned full-screen Up Next · Lyrics · Related queue with swipe-to-remove, hold-to-reorder, full ⋮ menu & scroll-to-load-more, true EBU R128 Volume Normalization for streaming and local files, LHDCv5 & Hi-Res Bluetooth playback, a resilient 5-slot offline download queue, an in-app Volume dock slider, and a fixed in-app updater.",
    badge: "Feature",
    items: [
      {
        tag: "NEW",
        label: "Full-Screen Queue (Up Next · Lyrics · Related)",
        detail:
          "Swipe between Up Next, tap-to-seek Synced Lyrics, and Related (Related music, Music you might like, Recommended playlists, and Other performances) with a live mini-player header, swipe-left/right removal with smart auto-replacement, press-and-hold drag reordering, scroll-to-load-more (up to 3 batches), and a full ⋮ action sheet.",
      },
      {
        tag: "NEW",
        label: "EBU R128 Volume Normalization (Streaming + Local Files)",
        detail:
          "Balances quiet and loud tracks smoothly to −13.5 LUFS across YouTube Music streams and local MP3, FLAC, WAV, M4A, Opus, and OGG files with locked per-track gain, a distortion-free linear limiter, and automatic EQ headroom compensation.",
      },
      {
        tag: "NEW",
        label: "LHDCv5 & Hi-Res Bluetooth Audio Support",
        detail:
          "Detects live negotiated Bluetooth codecs (LHDCv5, LHDC, LDAC, aptX Lossless/Adaptive/HD, LC3, AAC, SBC) with bit depth and sample rate badges, requests unresampled Hi-Res output paths on Android 14+, and keeps the 64-bar visualizer latency-synced.",
      },
      {
        tag: "NEW",
        label: "In-App Volume Control & Download Network Rules",
        detail:
          "Added an expandable media Volume slider right on the Now Playing dock, plus Wi-Fi Only / Wi-Fi or Data / Mobile Data Only download rules and pause, resume, remove, and clear-queue controls in Downloads.",
      },
      {
        tag: "IMPROVED",
        label: "Resilient 5-Slot Resumable Offline Download Queue",
        detail:
          "Limits active downloads strictly to 5 at a time while keeping the rest queued, resumes partial .part downloads across unstable internet with exponential-backoff retries, and auto-pauses offline before resuming automatically.",
      },
      {
        tag: "FIX",
        label: "Fixed Repeated In-App Update Loop & Seamless Retry",
        detail:
          "Upgraded updates to Android PackageInstaller.Session with live installed-version and signing-certificate checks, pre-install APK validation, clear error messages with one-tap Try again, and automatic stale APK cache cleanup.",
      },
    ],
  },
  {
    version: "1.2.06",
    title: "Seamless In-Place Updates",
    date: "December 15, 2026",
    highlight:
      "Enabled permanent release signing across local and GitHub Release builds so Audra updates smoothly in-place without uninstalling or losing playlists, history, or downloads.",
    badge: "Feature",
    items: [
      {
        tag: "IMPROVED",
        label: "Permanent Release Certificate (V1/V2/V3)",
        detail:
          "Every official Audra release shares the same permanent signing key so upgrading preserves your library, settings, listening history, and offline downloads automatically.",
      },
    ],
  },
  {
    version: "1.2.05",
    title: "Clean Local Album Scanning",
    date: "December 15, 2026",
    highlight:
      "Prevented downloaded songs in Music/Audra from spawning a duplicate 'Audra' album tile on Home and automatically pruned empty local collections.",
    badge: "Fix",
    items: [
      {
        tag: "FIX",
        label: "No Phantom 'Audra' Playlist on Home",
        detail:
          "Excluded Audra's managed Music/Audra downloads directory from the local album scanner so offline downloads remain cleanly inside Downloads.",
      },
      {
        tag: "FIX",
        label: "Automatic Empty Collection Pruning",
        detail:
          "Deleted tracks are removed immediately from local collections without leaving ghost cards behind.",
      },
    ],
  },
  {
    version: "1.2.04",
    title: "Full Light Mode Parity & Calm Monochrome Polish",
    date: "December 15, 2026",
    highlight:
      "Completed a full UI/UX polish pass — every screen, shimmer, dialog, and overlay adapts cleanly across Light, Dark, and AMOLED themes with unified headers and 150ms crossfade navigation.",
    badge: "UI & UX",
    items: [
      {
        tag: "IMPROVED",
        label: "Complete Light, Dark & AMOLED Parity",
        detail:
          "Playlist, Artist, Search, Explore, Integrations, About, Update overlays, and loading shimmers all follow your active theme seamlessly.",
      },
      {
        tag: "IMPROVED",
        label: "Safer Downloads & Larger Touch Targets",
        detail:
          "Added delete confirmations in Downloads, wider 38dp–40dp touch targets across rows, and non-overlapping top status banners.",
      },
    ],
  },
  {
    version: "1.2.03",
    title: "Complete Offline Downloads (Art + Tags + Synced Lyrics)",
    date: "December 15, 2026",
    highlight:
      "Offline downloads now bundle album cover artwork, complete title/artist metadata in Music/Audra, and synced .lrc lyrics so everything works 100% offline.",
    badge: "Feature",
    items: [
      {
        tag: "NEW",
        label: "Bundled Offline Artwork & Lyrics",
        detail:
          "Every downloaded track saves cover art, tags, and synchronized .lrc lyrics directly alongside the audio file.",
      },
      {
        tag: "NEW",
        label: "One-Tap Rescan in Downloads",
        detail:
          "Added a spinning Rescan button directly at the top of the Downloads manager for instant library refresh.",
      },
    ],
  },
  {
    version: "1.1.25",
    title: "Real-Time Audio-Reactive 512-pt FFT Visualizer",
    date: "December 15, 2026",
    highlight:
      "Introduced a bit-transparent 512-point FFT audio-reactive visualizer synced directly to ExoPlayer's decoded audio stream — zero microphone permission required.",
    badge: "Feature",
    items: [
      {
        tag: "NEW",
        label: "64 Symmetrical Precision Spectrum Bars",
        detail:
          "Reacts to live bass, vocals, and treble with gravity peak-hold dots, contour ribbon, and beat-synced artwork pulse across speakers, Bluetooth, and USB DACs.",
      },
    ],
  },
  {
    version: "1.1.21",
    title: "Appearance Studio, Custom Fonts & Wi-Fi/Data Quality",
    date: "December 15, 2026",
    highlight:
      "Added System/Light/Dark/AMOLED themes, bundled YT Music / Apple Music / Spotify typography styles, Keep Screen On controls, and independent Wi-Fi vs. Mobile Data bitrates.",
    badge: "Feature",
    items: [
      {
        tag: "NEW",
        label: "Music/Audra Public Offline Storage",
        detail:
          "Saved tracks appear as playable .m4a audio files in Android Files and stock music apps.",
      },
      {
        tag: "NEW",
        label: "Separate Wi-Fi & Mobile Data Streaming Quality",
        detail:
          "Choose Lossless, High, Medium, or Low streaming independently for Wi-Fi and cellular networks.",
      },
    ],
  },
];

export const FAQ_ITEMS: FaqItem[] = [
  {
    question: "Is Audra free, ad-free, and open source?",
    answer:
      "Yes. Audra is 100% free with zero ads, zero subscriptions, and fully open-source code on GitHub. Every official release APK is built automatically in GitHub Actions with a published SHA-256 checksum so you can verify exactly what you install.",
  },
  {
    question: "Will installing a future update erase my playlists or offline downloads?",
    answer:
      "No. Starting with permanent release signing, every official Audra APK shares the exact same certificate. You can upgrade directly in-place through Settings → About → Check for Updates without uninstalling or losing playlists, listening history, settings, or saved songs.",
  },
  {
    question: "How safe is signing in with YouTube Music, Discord, or Last.fm?",
    answer:
      "All authentication cookies and tokens stay strictly on your device and are encrypted using Android Keystore AES-256-GCM. Audra enforces an HTTPS-only network security policy and sets allowBackup=\"false\" so private credentials never leak.",
  },
  {
    question: "Where are my offline downloads saved on Android?",
    answer:
      "Offline tracks are saved into your phone's public Music/Audra folder as real playable audio files with embedded title/artist tags, bundled cover art, and synchronized .lrc lyrics. Downloads run up to 5 at a time with HTTP Range resumption for unstable connections, auto-pause when offline, and let you choose Wi-Fi Only, Wi-Fi or Data, or Data Only in Settings.",
  },
  {
    question: "Can I import my existing Spotify playlists?",
    answer:
      "Yes. Paste any public Spotify playlist or album URL (including spotify.link and spoti.fi short links), or tap Share → Audra directly inside the Spotify app to bring your tracks over effortlessly.",
  },
  {
    question: "Does Audra work with USB DACs, LHDCv5 Bluetooth, and local FLAC files?",
    answer:
      "Yes. Audra scans your device for local FLAC, WAV, ALAC, and MP3 files via MediaStore, detects wired headphones, USB DACs, and live Hi-Res Bluetooth codecs (LHDCv5, LDAC, aptX Lossless/Adaptive/HD) with unresampled Android 14+ output routing, and includes EBU R128 loudness normalization, gapless playback, crossfade, and a 10-band DSP equalizer (31 Hz – 16 kHz).",
  },
  {
    question: "What Android version is required — and is iOS supported?",
    answer:
      "Audra runs natively on Android 8.0 (API 26) and newer, including compact phones, large displays, foldables, and tablets with adaptive 2-pane landscape support. Because Audra is engineered natively in Kotlin, Jetpack Compose, and AndroidX Media3, it is currently Android-only.",
  },
];
