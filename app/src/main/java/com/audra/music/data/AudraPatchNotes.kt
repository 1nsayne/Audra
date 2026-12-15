package com.audra.music.data

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

enum class PatchChangeType(
    val badge: String,
    val filterLabel: String,
    val color: Color
) {
    NEW("NEW", "New", Color(0xFF22C55E)),
    IMPROVED("BUFFED", "Improved", Color(0xFF38BDF8)),
    UI_FIX("UI / UX", "UI / UX", Color(0xFFA855F7)),
    BUGFIX("BUGFIX", "Bugfixes", Color(0xFFFF6B6B)),
    SECURITY("SECURITY", "Security", Color(0xFFF59E0B))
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
    val codename: String,
    val date: String,
    val isLatest: Boolean = false,
    val highlights: String,
    val changes: List<PatchChangeItem>
)

/**
 * Audra League-of-Legends–style Patch Notes Registry.
 * To add a new patch, prepend a new [PatchNoteRelease] at the top of [releases]
 * (and set `isLatest = false` on the previous entry).
 */
object AudraPatchNotes {

    val releases: List<PatchNoteRelease> = listOf(
        PatchNoteRelease(
            version = "1.1.16",
            codename = "Complete Artist Songs & Show All",
            date = "December 15, 2026",
            isLatest = true,
            highlights = "Fixed tapping Show all on an Artist Page so it loads the artist's full song catalog (up to 200 tracks via YouTube Music's official all-songs endpoint & pagination), and moved the Show all button cleanly below the songs.",
            changes = listOf(
                PatchChangeItem(
                    type = PatchChangeType.BUGFIX,
                    title = "Complete Artist Songs Loading",
                    details = "Now follows each artist's official YouTube Music All Songs endpoint with paginated continuations (plus discography & artist-verified fallback for indie artists) so Show all displays their complete catalog instead of a short preview."
                ),
                PatchChangeItem(
                    type = PatchChangeType.UI_FIX,
                    title = "Show All Pill Below Songs",
                    details = "Moved Show all / Show less from the top-right header to a clean full-width pill directly below the top 5 songs on every Artist Page."
                )
            )
        ),
        PatchNoteRelease(
            version = "1.1.15",
            codename = "In-App Auto-Updater",
            date = "December 15, 2026",
            isLatest = false,
            highlights = "Users on older versions of Audra now automatically see a clean update popup with a plain-English What's New summary, can download & install directly in-app, and can minimize the download to keep listening.",
            changes = listOf(
                PatchChangeItem(
                    type = PatchChangeType.NEW,
                    title = "Automatic Update Popup & Friendly Summary",
                    details = "Audra checks for newer GitHub Releases on launch and presents a minimal update popup that summarizes the latest changes in plain English — no raw markdown or dev jargon."
                ),
                PatchChangeItem(
                    type = PatchChangeType.NEW,
                    title = "Background Download & Minimize Pill",
                    details = "Tap Update now to download directly inside Audra with live progress, or tap Minimize to collapse it into a compact top floating pill so you can keep browsing and playing music until it's ready to install."
                ),
                PatchChangeItem(
                    type = PatchChangeType.NEW,
                    title = "Check for Updates in About",
                    details = "Added a manual Check for Updates row inside Settings → About with live download & ready-to-install status."
                ),
                PatchChangeItem(
                    type = PatchChangeType.SECURITY,
                    title = "SHA-256 Verified APK Installs",
                    details = "Downloads strictly over HTTPS from official GitHub Release hosts, verifies the APK's SHA-256 integrity hash, and hands off safely to Android's package installer."
                )
            )
        ),
        PatchNoteRelease(
            version = "1.1.14",
            codename = "Artist Pages & Pull-to-Refresh",
            date = "December 15, 2026",
            isLatest = false,
            highlights = "Added native YouTube Music–style pull-to-refresh on Home & Explore with fresh taste-seeded Quick Picks, plus clickable artist names opening a dedicated Artist Page with Top songs, Albums, Singles, and related artists.",
            changes = listOf(
                PatchChangeItem(
                    type = PatchChangeType.NEW,
                    title = "Pull-to-Refresh on Home & Explore",
                    details = "Swipe down from the top of Home to pull fresh YouTube Music recommendations, rotate taste-seeded Song Radio tracks from your recent plays & liked songs, refresh active mood pills, and bring brand-new music to the front of Quick Picks. Explore also supports pull-to-refresh for Top 20 and New Releases."
                ),
                PatchChangeItem(
                    type = PatchChangeType.NEW,
                    title = "Clickable Artists & Dedicated Artist Page",
                    details = "Tap any artist in Now Playing, Lyrics, Track Actions (⋮), Albums, Search, or Library to browse their full-bleed banner, monthly audience, Play / Shuffle / Radio actions, Top songs, Albums, Singles & EPs, Fans might also like, and About bio."
                ),
                PatchChangeItem(
                    type = PatchChangeType.NEW,
                    title = "Multi-Artist Collaboration Picker",
                    details = "Songs with multiple featured artists open a clean Go to artist picker so you can jump straight to any credited artist."
                ),
                PatchChangeItem(
                    type = PatchChangeType.UI_FIX,
                    title = "Larger CD / SACD Disc Framing",
                    details = "Tightened side padding and aspect ratio so the album sleeve and translucent frosted disc fill the Now Playing stage over 40% larger."
                )
            )
        ),
        PatchNoteRelease(
            version = "1.1.12",
            codename = "Clear Glass Disc & Sleeve Visualizer",
            date = "December 15, 2026",
            isLatest = false,
            highlights = "Redesigned the CD / SACD Disc player into a printed album sleeve with an overlapping translucent frosted disc, spinning curved track & artist label typography, and an animated black-and-gold tonearm.",
            changes = listOf(
                PatchChangeItem(
                    type = PatchChangeType.UI_FIX,
                    title = "Album Sleeve & Translucent Disc Visualizer",
                    details = "Updated CD / SACD Disc in Now Playing & Appearance Studio to render a square album jacket, semi-transparent grooved glass disc letting the cover shine through, curved song/artist typography spinning on a matte-black center label, and a progress-tracking gold straight tonearm."
                )
            )
        ),
        PatchNoteRelease(
            version = "1.1.11",
            codename = "Accurate Song Covers & Cleaner Player Bar",
            date = "December 15, 2026",
            isLatest = false,
            highlights = "Fixed songs displaying mismatched album covers across imported playlists, charts, history, and local downloads, and made the Now Playing DSP / EQ icon match the neutral bottom bar.",
            changes = listOf(
                PatchChangeItem(
                    type = PatchChangeType.BUGFIX,
                    title = "Fixed Mismatched Song Album Covers",
                    details = "Fetched exact per-track covers via Spotify oEmbed with persistent disk caching, verified title + artist before matching YouTube Music tracks, stopped playlist covers from overriding individual track artwork during library merges, auto-healed saved Listening History covers, and extracted per-file embedded artwork for local songs."
                ),
                PatchChangeItem(
                    type = PatchChangeType.UI_FIX,
                    title = "Neutral Now Playing DSP / EQ Icon",
                    details = "Removed the permanent bright-cyan active highlight from the DSP / EQ icon in the Now Playing bottom bar so it no longer looks stuck clicked."
                )
            )
        ),
        PatchNoteRelease(
            version = "1.1.9",
            codename = "Minimal Equalizer & Advanced DSP",
            date = "December 15, 2026",
            isLatest = false,
            highlights = "Redesigned the DSP / EQ sheet into a minimal, native monochrome Equalizer with 1-tap preset pills, thin Bass / Vocals / Treble sliders, everyday playback switches, and a simple Advanced toggle for pro DSP controls.",
            changes = listOf(
                PatchChangeItem(
                    type = PatchChangeType.UI_FIX,
                    title = "Minimal Native Equalizer Redesign",
                    details = "Cleaned up DSP / EQ into borderless matte cards with solid-white preset pills (including Rock & Band and Pop & Club), thin center-zero Bass / Vocals / Treble sliders, and everyday Normalize volume, Gapless playback, and Crossfade controls."
                ),
                PatchChangeItem(
                    type = PatchChangeType.UI_FIX,
                    title = "Clean Expandable Advanced Section",
                    details = "Added a simple Advanced toggle revealing the 10-band center-zero fader rack, Preamp, Peak limiter, Automix, Bit-perfect USB output, and a concise Signal Info readout."
                )
            )
        ),
        PatchNoteRelease(
            version = "1.1.7",
            codename = "Backdrop Polish & Release Automation",
            date = "December 15, 2026",
            isLatest = false,
            highlights = "Fixed translucent Now Playing backdrop bleed-through across all 4 player backgrounds, sanitized internal Bluetooth ROM labels, and added automated cumulative GitHub Release notes with What's New snapshots.",
            changes = listOf(
                PatchChangeItem(
                    type = PatchChangeType.UI_FIX,
                    title = "Opaque Now Playing Backdrop Base",
                    details = "Added a solid theme base layer behind Ambient Wash and Subtle Tint gradients so Home or Settings never bleed through behind the Now Playing screen."
                ),
                PatchChangeItem(
                    type = PatchChangeType.UI_FIX,
                    title = "Clean Bluetooth Audio Output Labels",
                    details = "Filtered internal Android/HyperOS ROM placeholder names (such as dontapplycevolumeBT) so wireless outputs display cleanly as Bluetooth Audio."
                ),
                PatchChangeItem(
                    type = PatchChangeType.NEW,
                    title = "Automated Cumulative Release Notes & Snapshots",
                    details = "GitHub Releases now automatically compile every Patch Notes entry since the previous release tag, embed What's New screenshots, and attach SHA-256 verification."
                )
            )
        ),
        PatchNoteRelease(
            version = "1.1.6",
            codename = "Studio Customization Suite",
            date = "December 15, 2026",
            isLatest = false,
            highlights = "Expanded Settings → Appearance into a full customization studio with Retro Cassette & Pulse Ring visualizers, 4 Vinyl Deck finishes, an animated Wavy Seek Bar, 3 Bottom Nav & MiniPlayer styles, 4 Now Playing backdrops, and global show/hide control for the Hi-Fi · OPUS 160 KBPS badge.",
            changes = listOf(
                PatchChangeItem(
                    type = PatchChangeType.NEW,
                    title = "Retro Cassette Deck & Radial Pulse Ring Visualizers",
                    details = "Added 2 new animated Now Playing styles: a smoked dual-reel Retro Cassette deck whose tape spools wind with song progress, and a 40-bar circular Pulse Ring equalizer aura around album art."
                ),
                PatchChangeItem(
                    type = PatchChangeType.NEW,
                    title = "4 Vinyl Turntable Deck Finishes",
                    details = "Customize the Vinyl Turntable hardware deck between Studio Silver, Stealth Black, Vintage Walnut Woodgrain, and Obsidian Gold (with gold tonearm & knobs)."
                ),
                PatchChangeItem(
                    type = PatchChangeType.NEW,
                    title = "Animated Wavy Seek Bar & Player Backdrops",
                    details = "Switch between Smooth, Android 16–style Animated Wavy, and Ultra-Thin Minimal seek bars, plus 4 Now Playing backdrops (Ambient Wash, Subtle Tint, Spotlight Halo, Pure Dark)."
                ),
                PatchChangeItem(
                    type = PatchChangeType.NEW,
                    title = "Custom Bottom Nav & MiniPlayer Bar Styles",
                    details = "Choose between Floating Pill, Edge-to-Edge Docked Bar, or Minimal Icons-Only bottom navigation, plus Color Glass, Clean Dark, or Capsule Pill MiniPlayer styles."
                ),
                PatchChangeItem(
                    type = PatchChangeType.UI_FIX,
                    title = "Global Show/Hide for Hi-Fi · OPUS 160 KBPS & Source Pill",
                    details = "Toggling 'Show Hi-Fi · OPUS 160 KBPS Badge' in Appearance now cleanly hides or shows audio quality pills everywhere (Now Playing, MiniPlayer, Queue, Track Actions, Library, History & Search), alongside a toggle for the top Source pill and a 1-tap Reset to Defaults button."
                )
            )
        ),
        PatchNoteRelease(
            version = "1.1.5",
            codename = "Vinyl Studio & Seamless Playback",
            date = "December 15, 2026",
            isLatest = false,
            highlights = "Introducing the dedicated Appearance Hub with an animated Vinyl Turntable player & moving tonearm, instant ~240ms YouTube audio playback, silent 5-song offline queue caching, responsive layouts for every Android screen, and League-style Patch Notes.",
            changes = listOf(
                PatchChangeItem(
                    type = PatchChangeType.NEW,
                    title = "Settings → Appearance Hub & Vinyl Turntable",
                    details = "Switch Now Playing between Classic Card, spinning Vinyl Turntable (with album art in the center label & animated moving tonearm that tracks song progress), Holographic CD / SACD Disc, and Full-Bleed Editorial. Also customize App Theme surfaces, 7 Accent Colors, artwork corners, and ambient glow with a live preview."
                ),
                PatchChangeItem(
                    type = PatchChangeType.NEW,
                    title = "In-App Patch Notes (What's New)",
                    details = "Browse every Audra update by version with color-coded New, Buffed, UI / UX, Bugfix, and Security badges right inside Settings → About Audra."
                ),
                PatchChangeItem(
                    type = PatchChangeType.NEW,
                    title = "Live Network Status Messages",
                    details = "Floating dark-glass status pill alerts you on No connection, Slow connection (including buffering/resolve stalls), and auto-dismisses on Connected while automatically resuming prefetch & scrobbles."
                ),
                PatchChangeItem(
                    type = PatchChangeType.NEW,
                    title = "Dedicated About Page, Ko-fi & GCash QR",
                    details = "Added clickable About Audra page with creator credits, GitHub link, pre-filled Support Email, Ko-fi link, and a high-res GCash QR viewer with 1-tap Save QR to Gallery & Copy Mobile Number."
                ),
                PatchChangeItem(
                    type = PatchChangeType.NEW,
                    title = "YouTube Music–Style History in Library",
                    details = "Moved listening history out of Queue and into Library with a top-bar History clock icon and a History tab grouped by Today, Yesterday, This week, and Earlier (up to 100 tracks + Clear History)."
                ),
                PatchChangeItem(
                    type = PatchChangeType.IMPROVED,
                    title = "Instant Playback (~240ms) + Silent 5-Song Offline Queue",
                    details = "Switched fast stream resolution to the VISIONOS InnerTube client with pre-warmed session tokens and a tuned 450ms ExoPlayer start buffer. The next 5 queued songs cache silently in the background for 0ms skips and uninterrupted offline listening."
                ),
                PatchChangeItem(
                    type = PatchChangeType.IMPROVED,
                    title = "Responsive Layouts for All Android Devices",
                    details = "Added adaptive window-class layout metrics supporting compact phones, short/split-screen windows, 2-pane landscape & tablet Now Playing, and 2/3/4-column grids."
                ),
                PatchChangeItem(
                    type = PatchChangeType.IMPROVED,
                    title = "Seamless Google Sign-In Flow",
                    details = "Upgraded YouTube Music Google sign-in with dynamic Chromium user-agent, regional Google domains, Android Autofill, in-flow back navigation, popup support, and a zero-flash connecting overlay."
                ),
                PatchChangeItem(
                    type = PatchChangeType.UI_FIX,
                    title = "Minimized MiniPlayer Previous Button",
                    details = "Added the missing Previous (⏮) button beside Play/Pause and Next in the floating MiniPlayer, with responsive sizing on narrow screens."
                ),
                PatchChangeItem(
                    type = PatchChangeType.UI_FIX,
                    title = "Bottom Navigation Active Icon Visibility",
                    details = "Fixed selected Home / Explore / Library icons disappearing when playing dark or monochrome album art by using a high-contrast pure white active icon inside a frosted pill and adding a minimum-lightness safeguard in ArtworkPaletteExtractor."
                ),
                PatchChangeItem(
                    type = PatchChangeType.UI_FIX,
                    title = "Static Total Track Duration",
                    details = "Now Playing right timestamp now shows static total duration (e.g. 4:13) instead of counting down."
                ),
                PatchChangeItem(
                    type = PatchChangeType.BUGFIX,
                    title = "Fixed HTTP 403 Playback Failure",
                    details = "Resolved ExoPlayer Source Error (HTTP 403) caused by YouTube iOS client PO-token gating by migrating to VISIONOS full HTTP 200 streams with automatic NewPipeExtractor fallback on retry."
                ),
                PatchChangeItem(
                    type = PatchChangeType.BUGFIX,
                    title = "Fixed Pause Button & Lockscreen Next/Previous Controls",
                    details = "Replaced the custom ForwardingPlayer listener wrapper with Media3's official ForwardingSimpleBasePlayer so Pause, Play, end-of-track auto-advance, and both Lockscreen / Notification / Bluetooth Previous (⏮) & Next (⏭) controls work reliably."
                ),
                PatchChangeItem(
                    type = PatchChangeType.SECURITY,
                    title = "Keystore AES-256-GCM Encryption & Hardening",
                    details = "Encrypted all persisted tokens/cookies with Android Keystore AES-256-GCM, enforced HTTPS-only network_security_config, disabled cloud backup (allowBackup=false), encrypted Listen Together rooms, restricted external MediaSession playlist mutations, and removed legacy Spotify/Discord WebViews."
                )
            )
        ),
        PatchNoteRelease(
            version = "1.0.0",
            codename = "Initial Launch",
            date = "December 14, 2026",
            isLatest = false,
            highlights = "First public release of Audra on GitHub Releases & Packages — a native Android audiophile music player blending Local Hi-Res FLAC/WAV playback with YouTube Music, synced lyrics, and 10-band DSP EQ.",
            changes = listOf(
                PatchChangeItem(
                    type = PatchChangeType.NEW,
                    title = "Hybrid Home & Localized Explore",
                    details = "Spotify + YouTube Music hybrid Home with live inline mood filters, country-localized Top 20 Hits, New Releases, and Moods & Genres hubs with real album cover art."
                ),
                PatchChangeItem(
                    type = PatchChangeType.NEW,
                    title = "Multi-Category Smart Search",
                    details = "Live autocomplete suggestions, instant cached search across All, Songs, Videos, Albums, Playlists, Artists, and Library, plus persisted recent searches."
                ),
                PatchChangeItem(
                    type = PatchChangeType.NEW,
                    title = "Smart Radio & Drag-to-Reorder Queue",
                    details = "2-tier Spotify/YT Music queue (Next in Queue + Next From) with smooth left-side drag handles and genre/artist-matched YouTube Music Song Radio autoplay."
                ),
                PatchChangeItem(
                    type = PatchChangeType.NEW,
                    title = "Audiophile DSP Engine & Synced Lyrics",
                    details = "Float32 internal audio pipeline, 10-band EQ with presets, peak limiter, loudness normalization, bit-perfect USB DAC awareness, and LRCLIB time-synced lyrics with high-contrast dark backdrop."
                ),
                PatchChangeItem(
                    type = PatchChangeType.NEW,
                    title = "Integrations & Offline Downloads",
                    details = "YouTube Music account sync, Spotify playlist paste-link & Share-to-Audra import, 1-tap Discord Rich Presence, Last.fm & ListenBrainz scrobbling, Listen Together rooms, and offline track caching."
                ),
                PatchChangeItem(
                    type = PatchChangeType.UI_FIX,
                    title = "Dark Obsidian Shimmer Loading",
                    details = "Replaced procedural placeholder shapes with smooth dark obsidian shimmer skeletons and minimal matte-black fallback artwork across all screens."
                )
            )
        )
    )
}
