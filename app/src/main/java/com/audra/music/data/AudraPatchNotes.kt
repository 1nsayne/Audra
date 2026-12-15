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
                title = "Latest Update",
                date = "December 15, 2026",
                isLatest = true,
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
