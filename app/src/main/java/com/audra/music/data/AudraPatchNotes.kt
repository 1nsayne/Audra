package com.audra.music.data

import androidx.compose.runtime.Immutable
import com.audra.music.BuildConfig

enum class PatchChangeType(val sectionTitle: String) {
    NEW("New"),
    IMPROVED("Improvements"),
    BUGFIX("Fixes"),
    SECURITY("Privacy & security")
}

@Immutable
data class PatchChangeItem(
    val type: PatchChangeType,
    val title: String,
    val details: String
)

@Immutable
data class PatchNoteRelease(
    val version: String,
    val title: String,
    val date: String,
    val isLatest: Boolean = false,
    val summary: String,
    val changes: List<PatchChangeItem>
)

/**
 * Audra What's New / Patch Notes registry.
 * Combines all changes since the previous live version into one clean release entry
 * so users always see a simple, readable summary without internal test-build noise.
 */
object AudraPatchNotes {

    val releases: List<PatchNoteRelease>
        get() = listOf(
            PatchNoteRelease(
                version = BuildConfig.VERSION_NAME,
                title = "In-App Update Fix, Multi-Source Lyrics & Cloud Sync",
                date = "January 1, 2027",
                isLatest = true,
                summary = "Fixed the in-app update integrity check error, upgraded synced lyrics with LRCLIB + YouTube Music timed Musixmatch/LyricFind + Lyrics.ovh, added seamless Google Cloud Sync & Lossless sources, redirected downloads to Music/Audra, and fixed Bit-Perfect DSP volume safety.",
                changes = listOf(
                    PatchChangeItem(
                        type = PatchChangeType.BUGFIX,
                        title = "Fixed In-App Update Integrity Check Error",
                        details = "Android's updater now strictly verifies the APK against its exact .apk.sha256 checksum so in-app updates download and verify cleanly every time."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.NEW,
                        title = "Multi-Source Synced Lyrics Engine",
                        details = "Added apostrophe-tolerant LRCLIB matching with strict artist/duration verification, native YouTube Music timed Musixmatch/LyricFind lyrics, and Lyrics.ovh fallback."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.NEW,
                        title = "Seamless Google Cloud Sync, Edit Profile & Lossless Sources",
                        details = "Sync likes, playlists, recents, and profile photos across devices, switch output from the top speaker icon, connect Qobuz/TIDAL/Jellyfin/Subsonic/PC Wi-Fi FLAC sources, and save offline downloads to Music/Audra."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.BUGFIX,
                        title = "Fixed Bit-Perfect DSP Volume Safety & Bluetooth Handoff",
                        details = "Protected Bit-Perfect / Direct Mode against sudden volume spikes and stabilized output switching while connected to Bluetooth."
                    )
                )
            ),
            PatchNoteRelease(
                version = "1.3.02",
                title = "Camera QR Pairing, Full Library Sync & Sound Switching",
                date = "December 27, 2026",
                isLatest = false,
                summary = "Native Camera QR scanner & Settings → Devices screen to pair with Windows PC in 1 second, automatic bidirectional Liked Songs/Playlists/History sync, 1-tap PC account sign-in, multi-user PC Profiles, and hardened live Play/Pause/Volume/Sound switching.",
                changes = listOf(
                    PatchChangeItem(
                        type = PatchChangeType.NEW,
                        title = "Camera QR Scanner & Devices Screen in Settings",
                        details = "Open Settings → Devices & Desktop Sync (or Now Playing → Output) to scan your Windows PC's QR code and send your YouTube Music sign-in and full library in one tap."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.NEW,
                        title = "Automatic Bidirectional Full Library Sync",
                        details = "Likes, Unlikes, Custom Playlists, and Recent History stay synced live in both directions between Android and Windows over encrypted AES-256-GCM LAN Wi-Fi and Cloud Relay."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.NEW,
                        title = "Hardened Live Playback Control & 1-Click Sound Switching",
                        details = "Pause, unpause, skip, shuffle, repeat, adjust volume, and switch sound output between Phone and PC seamlessly from either device."
                    )
                )
            ),
            PatchNoteRelease(
                version = "1.3.01",
                title = "Seamless Desktop Google Sign-In & Audra Connect",
                date = "December 27, 2026",
                isLatest = false,
                summary = "Zero-setup, mobile-style 1-click Google / YouTube Music sign-in in Audra Desktop for every user, alongside Audra Connect Phone ↔ Windows PC sync and chart matching fixes.",
                changes = listOf(
                    PatchChangeItem(
                        type = PatchChangeType.IMPROVED,
                        title = "Zero-setup seamless Google sign-in on Desktop",
                        details = "Removed all Google Cloud OAuth setup and tester locks in Audra Desktop — every user can now click Sign in and log into their Google account just like Audra Mobile to load their personal mixes, liked songs, and playlists."
                    )
                )
            ),
            PatchNoteRelease(
                version = "1.3.00",
                title = "Audra Connect, Windows Desktop & Chart Accuracy",
                date = "December 27, 2026",
                isLatest = false,
                summary = "Spotify Connect–style Audra Connect Phone ↔ Windows PC playback handoff & remote control, the new Audra Desktop for Windows app with external-browser Google Sign-In, and hardened multi-artist chart track matching.",
                changes = listOf(
                    PatchChangeItem(
                        type = PatchChangeType.NEW,
                        title = "Audra Connect (Phone ↔ Windows PC Handoff)",
                        details = "Pair your phone and Windows PC via QR or 6-character code to seamlessly transfer your active track, exact playback position, queue, and remote volume/controls over encrypted AES-256-GCM LAN Wi-Fi with automatic Cloud Relay fallback."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.NEW,
                        title = "Audra Desktop for Windows",
                        details = "New native Windows desktop app with a 3-pane studio layout, external-browser Google Sign-In for per-user playlists & mixes, 10-band DSP EQ, local Hi-Res FLAC/WAV playback, and Vinyl/CD/FFT visualizers."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.BUGFIX,
                        title = "Fixed multi-artist chart mismatches",
                        details = "Fixed subtitle artist truncation and hardened track verification scoring (title, co-artists, duration, and stale-link self-healing) so chart songs like Weng Weng in Top 20 Philippines always play the exact right song."
                    )
                )
            ),
            PatchNoteRelease(
                version = "1.2.09",
                title = "Offline Studio, Personalization Hub, Search Overhaul & Audra Recap",
                date = "December 25, 2026",
                isLatest = false,
                summary = "Dedicated Offline Studio Home, 9-category Personalization Hub (tonearms, seek bars, backgrounds, particles, inline Home Screen editor & presets), Spotify Wrapped–style Audra Recap story cards, multi-layer Search overhaul, and queue/duration/Related playlist fixes.",
                changes = listOf(
                    PatchChangeItem(
                        type = PatchChangeType.NEW,
                        title = "Dedicated Local & Offline Studio Home",
                        details = "Automatically switches to a clean Offline Studio Home layout when offline or in Local-Only Mode, focusing on device audio, offline downloads, and local folders while hiding online-only sections cleanly."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.NEW,
                        title = "9-Category Personalization Hub & Player Studio",
                        details = "Customize tonearm styles & finishes, 5 playback time styles, 5 seek bars (including Waveform & Ring-Dot), Minimal/Classic/Modern player layouts, Blurred & Music-Reactive backgrounds, Ambient Particles, Custom Accent Colors, UI Density, Serif/Mono fonts, Lyrics styling, 5 Studio Presets, and JSON theme import/export."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.NEW,
                        title = "Inline Home Screen customization",
                        details = "Pick Home presets, toggle sections, and reorder them directly inside Settings → Personalize → Home Screen without extra buttons or popups."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.NEW,
                        title = "Spotify Wrapped–style Audra Recap cards",
                        details = "7 full-screen colorful listening story cards with one-tap 1080×1920 PNG Save & Share export, automatically surfacing on Fridays, the last 2 days of each month, and the week before New Year."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.IMPROVED,
                        title = "Multi-layer Search overhaul (Songs + Videos)",
                        details = "Rebuilt search with unfiltered Top Results, automatic Videos fallback on All & Songs, consent/cookie/region fallbacks, and standard YouTube fallback so searches work reliably across all phones."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.IMPROVED,
                        title = "Settings & Personalization UI/UX polish",
                        details = "Added deep-linking Settings Search, Local Music Library rescan, split Playback & Streaming cards, improved Light-theme contrast, and refined haptics."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.BUGFIX,
                        title = "Queue duplicates, negative duration & Related playlists fixed",
                        details = "Blocked duplicate tracks when adding to queue, fixed negative timestamps (-35225252) on unstable internet, fixed empty or 1-song Recommended Playlists in Related, and fixed video artist labels in Search."
                    )
                )
            ),
            PatchNoteRelease(
                version = "1.2.08",
                title = "Fix Next & Previous Queue Loop",
                date = "December 22, 2026",
                isLatest = false,
                summary = "Fixed a bug where tapping Previous and Next repeatedly looped between the same two songs and duplicated them in Up Next.",
                changes = listOf(
                    PatchChangeItem(
                        type = PatchChangeType.BUGFIX,
                        title = "Clean Previous & Next queue navigation",
                        details = "Separated Previous track navigation from Listening History into a dedicated session back stack, deduplicated tracks restored to Up Next, and made Next always advance cleanly from the top of Up Next even with Shuffle on."
                    )
                )
            ),
            PatchNoteRelease(
                version = "1.2.07",
                title = "Full-Screen Queue, EBU R128 Normalization & LHDCv5",
                date = "December 22, 2026",
                isLatest = false,
                summary = "Full-screen Up Next · Lyrics · Related queue with swipe-remove, hold-reorder, full ⋮ menu & scroll-to-load-more, EBU R128 Volume Normalization, LHDCv5 Hi-Res Bluetooth, resilient 5-slot offline downloads, in-app Volume control, and a fixed in-app updater.",
                changes = listOf(
                    // New
                    PatchChangeItem(
                        type = PatchChangeType.NEW,
                        title = "Full-screen Queue (Up Next · Lyrics · Related)",
                        details = "Swipe between Up Next, tap-to-seek Synced Lyrics, and Related (Related music, Music you might like, Recommended playlists, and Other performances) inside a full-screen artwork-tinted drawer with a live mini-player header."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.NEW,
                        title = "Swipe to remove, hold to reorder & load more in Up Next",
                        details = "Queue rows now stay clean with only the ⋮ button — swipe left or right to remove and auto-replace a song without it coming back, press & hold to rearrange, and scroll down to load up to 3 extra batches of related tracks."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.NEW,
                        title = "Full ⋮ track menu",
                        details = "Added Start mix, Play next, Add to queue, Liked songs toggle, Download, Save to playlist, Remove from queue, Go to album, Go to artist, View song credits, and Share right inside the 3-dot sheet."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.NEW,
                        title = "In-app Volume control in Now Playing",
                        details = "Replaced the bottom dock's Lyrics button with an expandable Volume slider synced to your media volume so you can adjust loudness without wearing out your phone's volume buttons."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.NEW,
                        title = "EBU R128 Volume Normalization (streaming + local files)",
                        details = "Balances quiet and loud tracks smoothly to a consistent loudness across YouTube Music streams and local MP3, FLAC, WAV, M4A, Opus, and OGG files with locked per-track gain and a clean linear limiter."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.NEW,
                        title = "LHDCv5 & Hi-Res Bluetooth audio playback",
                        details = "Detects live Bluetooth codecs (LHDCv5, LHDC, LDAC, aptX Lossless/Adaptive/HD, LC3, AAC, SBC) with bit depth and sample rate badges, requests unresampled Hi-Res output on Android 14+, and keeps the visualizer latency-synced."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.NEW,
                        title = "Download network rules & queue controls",
                        details = "Set Downloads to Wi-Fi Only, Wi-Fi or Mobile Data, or Mobile Data Only in Settings, and pause, resume, remove individual items, or clear waiting downloads in one tap."
                    ),

                    // Improvements
                    PatchChangeItem(
                        type = PatchChangeType.IMPROVED,
                        title = "Resilient 5-slot offline download queue",
                        details = "Downloads up to 5 tracks at a time while keeping the rest queued, resumes partial downloads across unstable connections with automatic retries, and auto-pauses when offline before resuming automatically when back online."
                    ),

                    // Fixes
                    PatchChangeItem(
                        type = PatchChangeType.BUGFIX,
                        title = "Fixed repeated in-app update prompts & added seamless retry",
                        details = "Verified live installed version and signing certificate, upgraded installation to Android PackageInstaller.Session with clear error feedback and one-tap retry, and automatically cleaned up old update APKs once updated."
                    )
                )
            ),
            PatchNoteRelease(
                version = "1.2.06",
                title = "Seamless In-Place Updates & Full Light Mode Polish",
                date = "December 15, 2026",
                isLatest = false,
                summary = "Faster playback, clickable Artist pages with full song lists, pull-to-refresh recommendations, new player styles, a cleaner Equalizer, and built-in updates.",
                changes = listOf(
                    // New
                    PatchChangeItem(
                        type = PatchChangeType.NEW,
                        title = "Complete offline downloads (cover art, artist & lyrics)",
                        details = "Downloaded songs now save local cover artwork, artist/title tags in Music/Audra, and synced lyrics so everything works offline, with a Rescan button and instant Delete right inside Downloads."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.NEW,
                        title = "Downloads manager & live Home download button",
                        details = "Home now shows a live progress pill whenever songs are downloading, prompts for Music & Audio access before saving to Music/Audra, and Settings → Offline Downloads opens a full list of your downloaded songs."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.NEW,
                        title = "Live current lyric line in Now Playing",
                        details = "Shows the currently sung synced lyric line right above the song title in Now Playing (tap it to open full lyrics), with an on/off toggle in Settings → Appearance."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.NEW,
                        title = "Real-time Audio-Reactive visualizer",
                        details = "Replaced Pulse Ring in Appearance with an Audio Reactive visualizer synced directly to the song's live bass, vocals, and treble with 64 symmetrical bars, floating peak dots, and beat-reactive cover pulse."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.NEW,
                        title = "Animated logo loading screen on launch",
                        details = "Opening Audra now shows a smooth animated Audra logo with soundwave motion while your theme, queue, and music recommendations load seamlessly in the background."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.NEW,
                        title = "Downloads saved directly to your phone's Music folder",
                        details = "Downloaded songs now save into Music/Audra on your device as real playable audio files so they appear in your phone's Files and Music apps."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.NEW,
                        title = "Themes, Fonts & Keep Screen On",
                        details = "Choose System, Light, Dark, or AMOLED themes, switch fonts between System, YouTube Music, Apple Music, and Spotify styles, and set Keep Screen On to Off, Now Playing, or Always."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.NEW,
                        title = "On Wi-Fi & On Mobile Data audio quality",
                        details = "Pick Lossless, High, Medium, or Low streaming quality independently for Wi-Fi and Mobile Data right inside Settings."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.NEW,
                        title = "In-app updates",
                        details = "Audra now lets you know when a newer version is available, summarizes what's new in plain English, and lets you minimize downloads so you can keep listening."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.NEW,
                        title = "Artist pages & complete song lists",
                        details = "Tap any artist in Now Playing, Lyrics, albums, search, or your library to browse their banner, top songs, full song catalog via Show all, albums, singles, and similar artists."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.NEW,
                        title = "Pull to refresh Home & Explore",
                        details = "Swipe down on Home or Explore anytime to refresh your feed with new Quick Picks and fresh recommendations based on what you listen to."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.NEW,
                        title = "Appearance studio & player visualizers",
                        details = "Customize Now Playing with a spinning Vinyl Turntable (4 finishes), clear CD sleeve disc, Retro Cassette deck, Pulse Ring, animated wavy seek bar, custom navigation bars, and toggleable audio quality badges."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.NEW,
                        title = "Listening History in Library",
                        details = "View recently played songs grouped by Today, Yesterday, This week, and Earlier right inside your Library."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.NEW,
                        title = "Connection status & About page",
                        details = "Subtle status alerts let you know when your connection drops or slows down, plus a dedicated About page with clickable Developer socials (Facebook, Instagram & GitHub), Ko-fi, and GCash QR support."
                    ),

                    // Improvements
                    PatchChangeItem(
                        type = PatchChangeType.IMPROVED,
                        title = "Seamless in-place updates",
                        details = "Official Audra releases now share a permanent signing certificate so future updates install right over your current version without uninstalling or losing your playlists and settings."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.IMPROVED,
                        title = "Complete Light Mode polish, unified headers & smoother navigation",
                        details = "Fixed Light, Dark, and AMOLED contrast across Artist pages, Playlists, Search, Moods, Settings sub-screens, dialogs, and loading shimmers, unified Home/Explore/Library headers, added Delete confirmation in Downloads, stacked top banners cleanly, and added smooth screen transitions."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.IMPROVED,
                        title = "Clean flat Home & full Light Mode player",
                        details = "Removed the background gradient on Home for a simpler Light UI, and updated Now Playing, Lyrics, DSP / EQ, Queue, Output, and Sleep Timer to follow Light, Dark, and AMOLED themes cleanly."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.IMPROVED,
                        title = "Bigger Now Playing title & simple Sleep Timer",
                        details = "Enlarged the Now Playing song title, placed Sleep Timer right beside Output at the top with a live countdown pill, and redesigned the Sleep Timer sheet with +5 min, Turn off, and End of current song."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.IMPROVED,
                        title = "Instant playback & smooth offline queue",
                        details = "Songs start playing much faster, and the next 5 tracks in your queue prepare quietly in the background so playback stays smooth even on weak connections."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.IMPROVED,
                        title = "Simpler Sound & Equalizer",
                        details = "Redesigned the Equalizer with quick presets, simple Bass, Vocals, and Treble sliders, everyday switches, and an optional Advanced toggle for 10-band controls."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.IMPROVED,
                        title = "Smoother Google sign-in & adaptive layouts",
                        details = "Streamlined YouTube Music sign-in and refined layouts to fit compact phones, split-screen windows, and tablets comfortably."
                    ),

                    // Fixes
                    PatchChangeItem(
                        type = PatchChangeType.BUGFIX,
                        title = "Fixed phantom \"Audra\" playlist appearing on Home",
                        details = "Downloading music no longer creates a duplicate \"Audra\" album tile on Home or leaves an empty tile behind after deleting downloaded songs."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.BUGFIX,
                        title = "Back from Lyrics returns to Music Player",
                        details = "Pressing Back or tapping the top-left Back arrow while reading Synced Lyrics now returns smoothly to Now Playing instead of closing back to Home."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.BUGFIX,
                        title = "Saved queue on app restart & working Next button",
                        details = "Closing and reopening Audra while playing now restores your Up Next queue, Shuffle, and Repeat state so Next and Previous always work right away."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.BUGFIX,
                        title = "Accurate album covers everywhere",
                        details = "Fixed songs showing mismatched artwork across imported playlists, charts, listening history, and local music folders."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.BUGFIX,
                        title = "Notification Shuffle, Repeat & reliable controls",
                        details = "Added Shuffle and Repeat buttons to the notification and lockscreen, clear Shuffle on / Repeat labels in Now Playing, and fixed pause and MiniPlayer Previous controls."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.BUGFIX,
                        title = "Cleaner player visuals & navigation icons",
                        details = "Fixed Now Playing backgrounds bleeding through, kept bottom tab icons clearly visible on dark art, showed total track length, and cleaned up Bluetooth device names."
                    ),

                    // Privacy & Security
                    PatchChangeItem(
                        type = PatchChangeType.SECURITY,
                        title = "Stronger account & update protection",
                        details = "Encrypted saved sign-in tokens on your device, enforced HTTPS-only connections, and verified in-app updates before installing."
                    )
                )
            ),
            PatchNoteRelease(
                version = "1.0.0",
                title = "Initial Release",
                date = "December 14, 2026",
                isLatest = false,
                summary = "The first public release of Audra — combining local Hi-Res music playback with YouTube Music, synced lyrics, and a built-in Equalizer.",
                changes = listOf(
                    PatchChangeItem(
                        type = PatchChangeType.NEW,
                        title = "Home & localized Explore",
                        details = "Quick Picks, live mood filters, country Top 20 charts, New Releases, and curated Moods & Genres."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.NEW,
                        title = "Smart search & live radio queue",
                        details = "Search across songs, videos, albums, playlists, artists, and local files, with drag-to-reorder queues and automatic song radio."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.NEW,
                        title = "Synced lyrics & Hi-Res audio engine",
                        details = "Time-synced lyrics with a readable dark backdrop, 10-band Equalizer, volume normalization, and local FLAC/WAV playback."
                    ),
                    PatchChangeItem(
                        type = PatchChangeType.NEW,
                        title = "Library sync, offline downloads & integrations",
                        details = "YouTube Music sync, Spotify playlist import by link, offline song downloads, Discord Rich Presence, Last.fm & ListenBrainz scrobbling, and Listen Together."
                    )
                )
            )
        )
}
