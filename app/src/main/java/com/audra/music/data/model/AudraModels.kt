package com.audra.music.data.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

enum class AudioSource(val label: String, val shortLabel: String) {
    LOCAL("Local Hi-Res", "LOCAL"),
    YOUTUBE_MUSIC("YouTube Music", "YT MUSIC"),
    DOWNLOADED("Offline Cache", "OFFLINE")
}

enum class QualityTier(val badge: String) {
    HI_RES_LOSSLESS("HI-RES LOSSLESS"),
    LOSSLESS("LOSSLESS"),
    HIGH_RES_STREAM("HI-FI AUDIO"),
    STANDARD("STANDARD")
}

enum class ArtworkStyle {
    ORBITAL_RINGS,
    PRISM_WAVE,
    VINYL_GROOVE,
    AURORA_MESH,
    MINIMAL_GRID,
    SONIC_SOLAR
}

@Immutable
data class ArtworkSpec(
    val primaryColor: Color,
    val secondaryColor: Color,
    val accentColor: Color,
    val style: ArtworkStyle,
    val monogram: String,
    val imageUri: String? = null
)

@Immutable
data class AudioFormatInfo(
    val codec: String,
    val bitDepth: Int?,
    val sampleRateHz: Int,
    val bitrateKbps: Int,
    val qualityTier: QualityTier,
    val bitPerfectEligible: Boolean = true,
    val sourceOrigin: String? = null
) {
    val sampleRateLabel: String
        get() {
            val khz = sampleRateHz / 1000.0
            return if (khz % 1.0 == 0.0) "${khz.toInt()} kHz" else "${"%.1f".format(khz)} kHz"
        }

    val compactSpec: String
        get() = if (bitDepth != null) {
            "$codec ${bitDepth}-bit/${sampleRateLabel.replace(" ", "")}"
        } else if (bitrateKbps > 0) {
            "$codec ${bitrateKbps} kbps"
        } else {
            "$codec ${sampleRateLabel}"
        }
}

@Immutable
data class LyricLine(
    val timeSec: Int,
    val text: String,
    val isInstrumental: Boolean = false
)

@Immutable
data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: String,
    val durationSec: Int,
    val source: AudioSource,
    val format: AudioFormatInfo,
    val artwork: ArtworkSpec,
    val mediaUri: String? = null,
    val youtubeVideoId: String? = null,
    val spotifyUri: String? = null,
    val folderPath: String? = null,
    val isDownloaded: Boolean = false,
    val isFavorite: Boolean = false,
    val trackNumber: Int = 1,
    val year: Int = 2025,
    val lyrics: List<LyricLine> = emptyList()
) {
    /** True when this track can play right now without any internet/data connection. */
    val isPlayableOffline: Boolean
        get() = source == AudioSource.LOCAL ||
            source == AudioSource.DOWNLOADED ||
            isDownloaded ||
            (!mediaUri.isNullOrBlank() && !mediaUri.startsWith("http", ignoreCase = true))

    /** True when this track is lossless or Hi-Res (>48 kHz or >=24-bit or FLAC/WAV/ALAC). */
    val isHiResAudio: Boolean
        get() = format.qualityTier == QualityTier.HI_RES_LOSSLESS ||
            format.qualityTier == QualityTier.LOSSLESS ||
            format.codec.equals("FLAC", ignoreCase = true) ||
            format.codec.equals("WAV", ignoreCase = true) ||
            format.codec.equals("ALAC", ignoreCase = true) ||
            (format.bitDepth ?: 16) >= 24 ||
            format.sampleRateHz > 48_000
}

@Immutable
data class MusicCollection(
    val id: String,
    val title: String,
    val subtitle: String,
    val type: CollectionType,
    val source: AudioSource,
    val artwork: ArtworkSpec,
    val trackIds: List<String>,
    val year: Int = 2025,
    val description: String = "",
    val ytBrowseId: String? = null,
    val spotifyPlaylistId: String? = null,
    val isCustomEditable: Boolean = false
)

enum class CollectionType(val label: String) {
    ALBUM("Album"),
    PLAYLIST("Playlist"),
    MIX("Audra Mix"),
    FOLDER("Folder")
}

@Immutable
data class ArtistItem(
    val id: String,
    val name: String,
    val monthlyListeners: String,
    val trackCount: Int,
    val artwork: ArtworkSpec
)

@Immutable
data class GenreMood(
    val id: String,
    val title: String,
    val subtitle: String,
    val startColor: Color,
    val endColor: Color
)

enum class RepeatMode {
    OFF, ALL, ONE
}

enum class LibrarySourceFilter(val label: String) {
    ALL("All"),
    LOCAL("Local Files"),
    YOUTUBE_MUSIC("YouTube Music"),
    DOWNLOADED("Downloads")
}

enum class LibraryCategoryTab(val label: String) {
    SONGS("Songs"),
    ALBUMS("Albums"),
    PLAYLISTS("Playlists"),
    ARTISTS("Artists"),
    HISTORY("History"),
    FOLDERS("Folders")
}

enum class OutputDeviceKind {
    USB_DAC,
    BLUETOOTH,
    WIRED_HEADSET,
    SPEAKER
}

@Immutable
data class DetectedAudioDevice(
    val id: Int,
    val name: String,
    val detail: String,
    val maxSampleRateLabel: String,
    val kind: OutputDeviceKind,
    val supportsBitPerfect: Boolean,
    val codecName: String? = null,
    val negotiatedSampleRateHz: Int = 0,
    val negotiatedBitDepth: Int = 0,
    val isHiResWireless: Boolean = false,
    val isLowLatency: Boolean = false,
    val needsBluetoothPermission: Boolean = false
) {
    /** Compact pill label for Now Playing (e.g. "LHDCv5 · 96 kHz", "LDAC · 96 kHz", or device short name). */
    val compactPillLabel: String
        get() = when {
            kind == OutputDeviceKind.BLUETOOTH && !codecName.isNullOrBlank() -> {
                val rate = if (negotiatedSampleRateHz > 0) formatShortRate(negotiatedSampleRateHz) else ""
                if (rate.isNotBlank()) "$codecName · $rate" else codecName
            }
            else -> name.substringBefore(" ")
        }

    /** Full codec + bit depth + sample rate readout for Output Sheet & Signal Info. */
    val codecSpecLabel: String?
        get() {
            val c = codecName?.takeIf { it.isNotBlank() } ?: return null
            val parts = mutableListOf(c)
            val formatPart = buildString {
                if (negotiatedBitDepth > 0) append("${negotiatedBitDepth}-bit")
                if (negotiatedSampleRateHz > 0) {
                    if (isNotEmpty()) append(" / ")
                    append(formatShortRate(negotiatedSampleRateHz))
                }
            }
            if (formatPart.isNotBlank()) parts.add(formatPart)
            if (isLowLatency) parts.add("Low-Latency")
            return parts.joinToString(" · ")
        }

    private fun formatShortRate(hz: Int): String {
        val khz = hz / 1000.0
        return if (khz % 1.0 == 0.0) "${khz.toInt()} kHz" else "${"%.1f".format(khz)} kHz"
    }
}

@Immutable
data class EqPreset(
    val name: String,
    val bandsDb: List<Float>
)

@Immutable
data class AudioEngineState(
    val bitPerfectEnabled: Boolean = false,
    val float32Pipeline: Boolean = true,
    val eqEnabled: Boolean = true,
    val peakLimiterEnabled: Boolean = true,
    val loudnessNormalization: Boolean = true,
    val gaplessPlayback: Boolean = true,
    val automixEnabled: Boolean = false,
    val crossfadeSeconds: Int = 0,
    val preampDb: Float = 0.0f,
    val activePreset: String = "Audiophile",
    val eqBandsDb: List<Float> = listOf(1.5f, 1.0f, 0.4f, 0.0f, -0.3f, 0.2f, 1.0f, 1.8f, 2.2f, 1.6f),
    val detectedDevices: List<DetectedAudioDevice> = listOf(
        DetectedAudioDevice(
            id = 0,
            name = "Phone Stereo Speakers",
            detail = "Android AudioTrack Float32",
            maxSampleRateLabel = "48 kHz",
            kind = OutputDeviceKind.SPEAKER,
            supportsBitPerfect = false
        )
    ),
    val activeOutputDevice: DetectedAudioDevice = DetectedAudioDevice(
        id = 0,
        name = "Phone Stereo Speakers",
        detail = "Android AudioTrack Float32",
        maxSampleRateLabel = "48 kHz",
        kind = OutputDeviceKind.SPEAKER,
        supportsBitPerfect = false
    ),
    val dspHardwareAttached: Boolean = false,
    val liveCodecDetail: String? = null,
    val liveMixerSummary: String? = null
)

@Immutable
data class AudraCloudAccountInfo(
    val userId: String,
    val email: String,
    val displayName: String,
    val avatarColor: String = "#1ED760",
    val avatarUrl: String? = null,
    val favoriteArtists: List<String> = emptyList()
)

@Immutable
data class YouTubeAccountInfo(
    val name: String,
    val email: String = "",
    val avatarUrl: String? = null
)

@Immutable
data class SpotifyAccountInfo(
    val name: String,
    val avatarUrl: String? = null,
    val playlistCount: Int = 0
)

@Immutable
data class ListenTogetherState(
    val isActive: Boolean = false,
    val isHost: Boolean = false,
    val roomCode: String = "",
    val hostName: String = "",
    val peers: List<String> = emptyList(),
    val statusText: String = "Not in a room",
    val syncedTrackTitle: String? = null
)

enum class ConnectDeviceType {
    ANDROID,
    WINDOWS,
    DESKTOP
}

enum class ConnectTransportMode(val label: String) {
    OFFLINE("Offline"),
    RELAY("Cloud Relay"),
    LAN_WIFI("Local Wi-Fi")
}

@Immutable
data class AudraConnectDevice(
    val deviceId: String,
    val name: String,
    val type: ConnectDeviceType = ConnectDeviceType.WINDOWS,
    val isActivePlayer: Boolean = false,
    val transport: ConnectTransportMode = ConnectTransportMode.RELAY,
    val lanHost: String? = null,
    val lanPort: Int = 47922,
    val volume: Int = 80,
    val nowPlayingTitle: String? = null,
    val nowPlayingArtist: String? = null,
    val lastSeenMs: Long = 0L
)

@Immutable
data class PendingPcLoginRequest(
    val deviceId: String,
    val deviceName: String,
    val requestedAtMs: Long = System.currentTimeMillis()
)

@Immutable
data class AudraConnectState(
    val isPaired: Boolean = false,
    val pairCode: String = "",
    val myDeviceId: String = "",
    val myDeviceName: String = "Android Phone",
    val transport: ConnectTransportMode = ConnectTransportMode.OFFLINE,
    val lanConnected: Boolean = false,
    val relayConnected: Boolean = false,
    val devices: List<AudraConnectDevice> = emptyList(),
    val activeDeviceId: String? = null,
    val activeDeviceName: String? = null,
    val remoteIsPlaying: Boolean = false,
    val remoteVolume: Int = 80,
    val statusText: String = "Not paired with Audra PC",
    val pendingPcLoginRequest: PendingPcLoginRequest? = null
) {
    val isControllingRemote: Boolean
        get() = isPaired && !activeDeviceId.isNullOrBlank() && activeDeviceId != myDeviceId

    val activeRemoteDevice: AudraConnectDevice?
        get() = if (isControllingRemote) devices.find { it.deviceId == activeDeviceId } else null

    val formattedPairCode: String
        get() = if (pairCode.length == 8) "${pairCode.take(4)}-${pairCode.drop(4)}" else pairCode
}

enum class PlayerVisualStyle(val label: String, val subtitle: String) {
    CLASSIC("Classic Card", "Rounded album artwork"),
    VINYL("Vinyl Turntable", "Spinning vinyl & moving tonearm"),
    CD_DISC("CD / SACD Disc", "Album sleeve, clear disc & gold tonearm"),
    CASSETTE("Retro Cassette", "Spinning dual-reel tape deck"),
    WAVEFORM("Audio Reactive", "Live spectrum synced to song beats"),
    POSTER("Full-Bleed", "Sharp editorial framing")
}

enum class VinylDeckFinish(
    val label: String,
    val topColor: Color,
    val midColor: Color,
    val fasciaTop: Color,
    val fasciaBottom: Color,
    val metalAccent: Color
) {
    SILVER_STUDIO(
        label = "Studio Silver",
        topColor = Color(0xFF2B2E36),
        midColor = Color(0xFF1F2229),
        fasciaTop = Color(0xFF3A3E48),
        fasciaBottom = Color(0xFF2D3038),
        metalAccent = Color(0xFFD5D9E2)
    ),
    MATTE_BLACK(
        label = "Stealth Black",
        topColor = Color(0xFF16171C),
        midColor = Color(0xFF0E0F13),
        fasciaTop = Color(0xFF1E2027),
        fasciaBottom = Color(0xFF15171D),
        metalAccent = Color(0xFF9CA3AF)
    ),
    WALNUT_WOOD(
        label = "Walnut Wood",
        topColor = Color(0xFF4A2E1B),
        midColor = Color(0xFF362012),
        fasciaTop = Color(0xFF5A3923),
        fasciaBottom = Color(0xFF432918),
        metalAccent = Color(0xFFE2C9A0)
    ),
    GOLD_EDITION(
        label = "Obsidian Gold",
        topColor = Color(0xFF1A1815),
        midColor = Color(0xFF11100E),
        fasciaTop = Color(0xFF26211B),
        fasciaBottom = Color(0xFF1B1712),
        metalAccent = Color(0xFFE8C168)
    )
}

enum class NavBarStyle(val label: String, val subtitle: String) {
    FLOATING_GLASS("Floating Pill", "Rounded glass dock"),
    DOCKED_BAR("Docked Bar", "Edge-to-edge classic bar"),
    MINIMAL_ICONS("Minimal", "Icons-only sleek pill")
}

enum class MiniPlayerStyle(val label: String, val subtitle: String) {
    COLORED_GLASS("Color Glass", "Album-tinted gradient"),
    DARK_MINIMAL("Clean Dark", "Matte obsidian bar"),
    COMPACT_PILL("Capsule Pill", "Rounded floating pill")
}

enum class ProgressBarStyle(val label: String) {
    SMOOTH("Smooth"),
    WAVY("Wavy"),
    WAVEFORM("Waveform"),
    RING_DOT("Ring"),
    MINIMAL("Minimal");

    companion object {
        fun fromSaved(raw: String?): ProgressBarStyle =
            runCatching { valueOf(raw.orEmpty()) }.getOrDefault(SMOOTH)
    }
}

enum class PlaybackTimeStyle(val label: String, val previewSample: String) {
    ELAPSED_TOTAL("Elapsed / Total", "1:24 · 3:45"),
    ELAPSED_REMAINING("Remaining", "1:24 · -2:21"),
    CENTER_PILL("Center Pill", "01:24 / 03:45"),
    PERCENTAGE("Percent", "1:24 · 37%"),
    HIDDEN("Hidden", "Clean view");

    companion object {
        fun fromSaved(raw: String?): PlaybackTimeStyle =
            runCatching { valueOf(raw.orEmpty()) }.getOrDefault(ELAPSED_TOTAL)
    }
}

enum class NowPlayingBgStyle(val label: String) {
    AMBIENT_WASH("Gradient"),
    BLURRED_ART("Blurred Art"),
    MUSIC_REACTIVE("Reactive"),
    SPOTLIGHT("Spotlight"),
    SUBTLE_TINT("Subtle"),
    PURE_DARK("Solid");

    companion object {
        fun fromSaved(raw: String?): NowPlayingBgStyle =
            runCatching { valueOf(raw.orEmpty()) }.getOrDefault(AMBIENT_WASH)
    }
}

enum class PlayerLayoutMode(val label: String, val subtitle: String) {
    MINIMAL("Minimal", "Centered clean typography & zen controls"),
    CLASSIC("Classic", "Balanced studio layout with badges & dock"),
    MODERN("Modern", "Top hi-fi spec bar & expressive controls");

    companion object {
        fun fromSaved(raw: String?): PlayerLayoutMode =
            runCatching { valueOf(raw.orEmpty()) }.getOrDefault(CLASSIC)
    }
}

enum class TonearmStyle(val label: String, val subtitle: String) {
    REALISTIC("Realistic", "Machined gimbal, counterweight & stylus"),
    CLASSIC("Classic", "Audiophile rounded pivot & straight arm"),
    MINIMAL("Minimal", "Ultra-slim precision hairline wand"),
    NONE("Hidden", "Clean floating spinning disc");

    companion object {
        fun fromSaved(raw: String?): TonearmStyle =
            runCatching { valueOf(raw.orEmpty()) }.getOrDefault(REALISTIC)
    }
}

enum class TonearmColorStyle(
    val label: String,
    val lightMetal: Color?,
    val darkMetal: Color?,
    val housingColor: Color
) {
    SILVER("Silver", Color(0xFFE6E9F0), Color(0xFF7B8190), Color(0xFF191B21)),
    MATTE_BLACK("Stealth", Color(0xFF474B57), Color(0xFF1A1C22), Color(0xFF0E1014)),
    GOLD("Warm Gold", Color(0xFFF3D27E), Color(0xFF966B1F), Color(0xFF1F1B14)),
    ROSE_COPPER("Copper", Color(0xFFF2B394), Color(0xFF9A563E), Color(0xFF211715)),
    ACCENT("Accent", null, null, Color(0xFF171920));

    companion object {
        fun fromSaved(raw: String?): TonearmColorStyle =
            runCatching { valueOf(raw.orEmpty()) }.getOrDefault(SILVER)
    }
}

enum class PlayerParticleEffect(val label: String) {
    NONE("Off"),
    SPARKLES("Sparkles"),
    EMBERS("Embers"),
    COSMIC("Cosmic"),
    PETALS("Petals");

    companion object {
        fun fromSaved(raw: String?): PlayerParticleEffect =
            runCatching { valueOf(raw.orEmpty()) }.getOrDefault(NONE)
    }
}

enum class PlayButtonStyle(val label: String) {
    CIRCLE("Circle"),
    SQUIRCLE("Rounded Sq"),
    GLOW("Accent Glow");

    companion object {
        fun fromSaved(raw: String?): PlayButtonStyle =
            runCatching { valueOf(raw.orEmpty()) }.getOrDefault(CIRCLE)
    }
}

enum class UiDensity(val label: String, val scale: Float) {
    COMPACT("Compact", 0.86f),
    COMFORTABLE("Comfortable", 1.0f),
    SPACIOUS("Spacious", 1.14f);

    companion object {
        fun fromSaved(raw: String?): UiDensity =
            runCatching { valueOf(raw.orEmpty()) }.getOrDefault(COMFORTABLE)
    }
}

enum class LyricsTextSize(val label: String, val activeSp: Float, val inactiveSp: Float) {
    SMALL("Compact", 21f, 18f),
    MEDIUM("Standard", 25f, 21f),
    LARGE("Large", 30f, 24f);

    companion object {
        fun fromSaved(raw: String?): LyricsTextSize =
            runCatching { valueOf(raw.orEmpty()) }.getOrDefault(MEDIUM)
    }
}

enum class LyricsAlignment(val label: String) {
    LEFT("Left"),
    CENTER("Centered");

    companion object {
        fun fromSaved(raw: String?): LyricsAlignment =
            runCatching { valueOf(raw.orEmpty()) }.getOrDefault(LEFT)
    }
}

enum class LyricsHighlightStyle(val label: String) {
    BRIGHT("Crisp White"),
    ACCENT_GLOW("Accent Color"),
    PILL("Highlighted Card");

    companion object {
        fun fromSaved(raw: String?): LyricsHighlightStyle =
            runCatching { valueOf(raw.orEmpty()) }.getOrDefault(BRIGHT)
    }
}

enum class AppThemeSurface(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
    AMOLED("AMOLED");

    fun isLightTheme(systemInDark: Boolean): Boolean = when (this) {
        SYSTEM -> !systemInDark
        LIGHT -> true
        DARK, AMOLED -> false
    }

    fun baseColor(systemInDark: Boolean): Color = when {
        isLightTheme(systemInDark) -> Color(0xFFF4F4F6)
        this == AMOLED -> Color(0xFF000000)
        else -> Color(0xFF121216)
    }

    fun surfaceColor(systemInDark: Boolean): Color = when {
        isLightTheme(systemInDark) -> Color(0xFFFFFFFF)
        this == AMOLED -> Color(0xFF121215)
        else -> Color(0xFF1C1C22)
    }

    fun elevatedColor(systemInDark: Boolean): Color = when {
        isLightTheme(systemInDark) -> Color(0xFFE8E8ED)
        this == AMOLED -> Color(0xFF1C1C21)
        else -> Color(0xFF26262E)
    }

    companion object {
        fun fromSaved(raw: String?): AppThemeSurface = when (raw?.uppercase()) {
            "SYSTEM" -> SYSTEM
            "LIGHT" -> LIGHT
            "DARK", "OBSIDIAN", "MIDNIGHT", "CHARCOAL" -> DARK
            "AMOLED" -> AMOLED
            else -> AMOLED
        }
    }
}

enum class AppFontStyle(
    val label: String,
    val dropdownDisplayName: String,
    val subtitle: String
) {
    SYSTEM("System", "System (Default)", "Default device font"),
    YOUTUBE_MUSIC("YT Music", "Plus Jakarta Sans (YT Music)", "Bold geometric sans"),
    APPLE_MUSIC("Apple Music", "Inter (Apple Music)", "Clean neo-grotesque"),
    SPOTIFY("Spotify", "DM Sans (Spotify)", "Rounded circular sans"),
    EDITORIAL_SERIF("Editorial", "Editorial Serif", "Timeless serif elegance"),
    STUDIO_MONO("Studio Mono", "Studio Mono", "Crisp technical hi-fi mono");

    companion object {
        fun fromSaved(raw: String?): AppFontStyle =
            runCatching { valueOf(raw.orEmpty()) }.getOrDefault(SYSTEM)
    }
}

enum class StreamQualityPreset(
    val label: String,
    val subtitle: String,
    val maxBitrateKbps: Int
) {
    LOSSLESS(
        label = "Lossless",
        subtitle = "True FLAC when available · Max OPUS 160k / 256k on YouTube",
        maxBitrateKbps = Int.MAX_VALUE
    ),
    HIGH(
        label = "High",
        subtitle = "Up to 256 kbps Opus / AAC · 115 MB/hr",
        maxBitrateKbps = 256
    ),
    MEDIUM(
        label = "Medium",
        subtitle = "Best available · ~160 kbps Opus · 72 MB/hr",
        maxBitrateKbps = 175
    ),
    LOW(
        label = "Low",
        subtitle = "~64 kbps · smallest download · 29 MB/hr",
        maxBitrateKbps = 72
    );

    companion object {
        fun fromSaved(raw: String?, fallback: StreamQualityPreset): StreamQualityPreset =
            when (raw?.trim()?.uppercase()) {
                "LOSSLESS" -> LOSSLESS
                "HIGH", "OPUS 256K" -> HIGH
                "MEDIUM", "AAC 128K" -> MEDIUM
                "LOW", "DATA SAVER" -> LOW
                else -> fallback
            }
    }
}

enum class DownloadNetworkPolicy(
    val label: String,
    val subtitle: String
) {
    WIFI_ONLY(
        label = "Wi-Fi Only",
        subtitle = "Only download on Wi-Fi · auto-pause on Mobile Data"
    ),
    WIFI_AND_DATA(
        label = "Wi-Fi or Mobile Data",
        subtitle = "Download over any available internet connection"
    ),
    DATA_ONLY(
        label = "Mobile Data Only",
        subtitle = "Only download when using Mobile Data"
    );

    companion object {
        fun fromSaved(raw: String?): DownloadNetworkPolicy =
            runCatching { valueOf(raw.orEmpty()) }.getOrDefault(WIFI_AND_DATA)
    }
}

enum class KeepScreenOnMode(val label: String, val subtitle: String) {
    OFF("Off", "Use default screen timeout"),
    NOW_PLAYING("Now Playing", "Stay awake on the player screen"),
    ALWAYS("Always", "Keep screen awake while Audra is open");

    companion object {
        fun fromSaved(raw: String?): KeepScreenOnMode =
            runCatching { valueOf(raw.orEmpty()) }.getOrDefault(OFF)
    }
}

enum class AppAccentStyle(val label: String, val swatchColor: Color?) {
    DYNAMIC("Dynamic", null),
    CUSTOM("Custom", null),
    ROSE("Rose", Color(0xFFFF3B6B)),
    CYAN("Cyan", Color(0xFF38BDF8)),
    AMBER("Amber", Color(0xFFF59E0B)),
    EMERALD("Emerald", Color(0xFF1DB954)),
    VIOLET("Violet", Color(0xFFA855F7)),
    WHITE("Mono", Color(0xFFF4F4F6));

    fun resolveColor(customAccentArgb: Long): Color? = when (this) {
        DYNAMIC -> null
        CUSTOM -> Color(customAccentArgb.toInt())
        else -> swatchColor
    }
}

enum class ArtworkCornerStyle(val label: String, val radiusDp: Int) {
    SQUARE("Square", 6),
    ROUNDED("Rounded", 22),
    CIRCULAR("Circular", 999);

    companion object {
        fun fromSaved(raw: String?): ArtworkCornerStyle = when (raw?.uppercase()) {
            "SQUARE", "SHARP" -> SQUARE
            "CIRCULAR", "CIRCLE" -> CIRCULAR
            else -> ROUNDED
        }
    }
}

enum class HomeSectionId(
    val title: String,
    val subtitle: String,
    val defaultEnabled: Boolean = true
) {
    RECAP_CARD("Your Recap", "Fridays, month-end & New Year week", true),
    SHORTCUT_GRID("Quick Shortcuts", "2-column grid of your playlists & albums", true),
    LISTEN_AGAIN("Listen Again", "Recently played horizontal carousel", true),
    QUICK_PICKS("Quick Picks", "Swipeable 4-song radio & local picks", true),
    YOUR_LIBRARY("Playlists & Albums", "Editorial shelf of your playlists & albums", true),
    TOP_CHARTS("Top Charts", "Country top hits & featured mixes", true),
    NEW_RELEASES("New Releases", "Fresh album & single releases", true);

    companion object {
        val DEFAULT_ORDER: List<HomeSectionId> = entries.toList()

        fun parseOrder(raw: String?): List<HomeSectionId> {
            if (raw.isNullOrBlank()) return DEFAULT_ORDER
            val parsed = raw.split(",")
                .mapNotNull { token -> runCatching { valueOf(token.trim()) }.getOrNull() }
                .distinct()
            val missing = DEFAULT_ORDER.filterNot { it in parsed }
            return parsed + missing
        }

        fun parseHidden(raw: String?): Set<HomeSectionId> {
            if (raw.isNullOrBlank()) return emptySet()
            return raw.split(",")
                .mapNotNull { token -> runCatching { valueOf(token.trim()) }.getOrNull() }
                .toSet()
        }

        fun serializeOrder(order: List<HomeSectionId>): String =
            order.distinct().joinToString(",") { it.name }

        fun serializeHidden(hidden: Set<HomeSectionId>): String =
            hidden.joinToString(",") { it.name }
    }
}

enum class HomeLayoutPreset(
    val label: String,
    val order: List<HomeSectionId>,
    val hidden: Set<HomeSectionId>,
    val showMoodPills: Boolean
) {
    BALANCED(
        label = "Balanced",
        order = HomeSectionId.DEFAULT_ORDER,
        hidden = emptySet(),
        showMoodPills = true
    ),
    MINIMAL(
        label = "Minimal",
        order = listOf(
            HomeSectionId.RECAP_CARD,
            HomeSectionId.LISTEN_AGAIN,
            HomeSectionId.QUICK_PICKS,
            HomeSectionId.SHORTCUT_GRID,
            HomeSectionId.YOUR_LIBRARY,
            HomeSectionId.TOP_CHARTS,
            HomeSectionId.NEW_RELEASES
        ),
        hidden = setOf(
            HomeSectionId.SHORTCUT_GRID,
            HomeSectionId.YOUR_LIBRARY,
            HomeSectionId.TOP_CHARTS,
            HomeSectionId.NEW_RELEASES
        ),
        showMoodPills = false
    ),
    DISCOVERY(
        label = "Discovery",
        order = listOf(
            HomeSectionId.QUICK_PICKS,
            HomeSectionId.TOP_CHARTS,
            HomeSectionId.NEW_RELEASES,
            HomeSectionId.RECAP_CARD,
            HomeSectionId.LISTEN_AGAIN,
            HomeSectionId.SHORTCUT_GRID,
            HomeSectionId.YOUR_LIBRARY
        ),
        hidden = emptySet(),
        showMoodPills = true
    ),
    LIBRARY_FIRST(
        label = "Library First",
        order = listOf(
            HomeSectionId.SHORTCUT_GRID,
            HomeSectionId.YOUR_LIBRARY,
            HomeSectionId.LISTEN_AGAIN,
            HomeSectionId.RECAP_CARD,
            HomeSectionId.QUICK_PICKS,
            HomeSectionId.TOP_CHARTS,
            HomeSectionId.NEW_RELEASES
        ),
        hidden = setOf(HomeSectionId.TOP_CHARTS, HomeSectionId.NEW_RELEASES),
        showMoodPills = true
    )
}

enum class ReplayGainMode(val label: String) {
    OFF("Off"),
    TRACK("Track"),
    ALBUM("Album"),
    SMART("Smart")
}

enum class AutomixPerformanceMode(val label: String) {
    BATTERY("Battery Saver"),
    BALANCED("Balanced"),
    HIGH("High")
}

enum class LocalMusicLayoutMode(val label: String) {
    MENU("Menu"),
    TABS("Tabs")
}

enum class LibraryFastScrollMode(val label: String) {
    ALPHABET("Alphabet (A–Z)"),
    SCROLLBAR("Scroll bar")
}

@Immutable
data class ExtendedSettings(
    // Downloads & Lossless Audio Sources (Stash-style priority chain & token-only account auth)
    val downloadQuality: String = "Lossless",
    val losslessAudioEnabled: Boolean = true,
    val lossyFallbackEnabled: Boolean = true,
    val losslessPreferOpusDownloads: Boolean = true,
    val losslessInternetArchiveEnabled: Boolean = true,
    // 1. Audra Desktop PC Wi-Fi Lossless Server
    val pcLosslessEnabled: Boolean = false,
    val pcLosslessUrl: String = "",
    val pcLosslessToken: String = "",
    val pcLosslessServerName: String = "",
    // 2. Jellyfin Account (stores minted AccessToken ONLY — never stores password!)
    val jellyfinEnabled: Boolean = false,
    val jellyfinServerUrl: String = "",
    val jellyfinUserId: String = "",
    val jellyfinUserName: String = "",
    val jellyfinAccessToken: String = "",
    // 3. Official TIDAL OAuth 2.1 PKCE Account (stores OAuth token ONLY — never password!)
    val tidalClientId: String = "",
    val tidalAccessToken: String = "",
    val tidalRefreshToken: String = "",
    val tidalUserName: String = "",
    // 4. Navidrome / OpenSubsonic Server
    val subsonicEnabled: Boolean = false,
    val subsonicServerUrl: String = "",
    val subsonicUsername: String = "",
    val subsonicPassword: String = "",
    val fileFolderTemplate: String = "{artist} - {title}",
    val playlistTemplate: String = "{artist} - {title}",
    val keepPlaylistsUpdated: Boolean = false,
    val downloadLikedSongs: Boolean = false,
    // Playback
    val replayGainMode: ReplayGainMode = ReplayGainMode.OFF,
    val playResetsShuffle: Boolean = false,
    val continueToNextAlbum: Boolean = false,
    val fadeOnPlayPauseMs: Int = 0,
    val automixEnabled: Boolean = false,
    val automixPerformance: AutomixPerformanceMode = AutomixPerformanceMode.BALANCED,
    val skipSilence: Boolean = false,
    val fadeOutBeforePausing: Boolean = true,
    val spatialAudio: Boolean = false,
    // Content Preferences
    val preferMusicOnly: Boolean = true,
    val hideVideosFromHome: Boolean = false,
    val squareVideoThumbnails: Boolean = false,
    // Appearance & Lyrics Extras
    val reduceAnimation: Boolean = false,
    val reduceDynamicBlur: Boolean = false,
    val disableBlendEffects: Boolean = false,
    val fullScreenCovers: Boolean = false,
    val artworkMeshBackground: Boolean = true,
    val blurUnfocusedLyrics: Boolean = true,
    val autoRomanizeLyrics: Boolean = true,
    // Performance
    val highPerformanceMode: Boolean = false,
    // Local Music
    val localMusicLayout: LocalMusicLayoutMode = LocalMusicLayoutMode.MENU,
    val libraryFastScroll: LibraryFastScrollMode = LibraryFastScrollMode.ALPHABET,
    val filterNonMusicAudio: Boolean = true,
    val ignoreShortAudioSec: Int = 30,
    val skipNomediaFolders: Boolean = true,
    // Storage
    val showCachedSongsFolder: Boolean = false,
    val songCacheLimitMb: Int = 512,
    // Your Data
    val workOutGenres: Boolean = true,
    // Miscellaneous
    val playNextOnSwipe: Boolean = false,
    val dontRepeatInSession: Boolean = false,
    val stopMusicOnCloseFromRecents: Boolean = true,
    val hideStatusBarInPlayer: Boolean = false,
    val showQueueHistory: Boolean = false,
    val hideSongStatus: Boolean = false,
    // Language
    val appLanguage: String = "English"
)

@Immutable
data class SettingsState(
    val localOnlyMode: Boolean = false,
    val amoledPureBlack: Boolean = true,
    val dynamicArtworkTheme: Boolean = true,
    val liquidGlassEnabled: Boolean = true,
    val showBitrateBadges: Boolean = true,
    val playerVisualStyle: PlayerVisualStyle = PlayerVisualStyle.CLASSIC,
    val vinylDeckFinish: VinylDeckFinish = VinylDeckFinish.SILVER_STUDIO,
    val navBarStyle: NavBarStyle = NavBarStyle.FLOATING_GLASS,
    val miniPlayerStyle: MiniPlayerStyle = MiniPlayerStyle.COLORED_GLASS,
    val progressBarStyle: ProgressBarStyle = ProgressBarStyle.SMOOTH,
    val nowPlayingBgStyle: NowPlayingBgStyle = NowPlayingBgStyle.AMBIENT_WASH,
    val showSourcePillInPlayer: Boolean = true,
    val showInlineLyricsInPlayer: Boolean = true,
    val appThemeSurface: AppThemeSurface = AppThemeSurface.AMOLED,
    val appFontStyle: AppFontStyle = AppFontStyle.SYSTEM,
    val keepScreenOnMode: KeepScreenOnMode = KeepScreenOnMode.OFF,
    val appAccentStyle: AppAccentStyle = AppAccentStyle.DYNAMIC,
    val customAccentArgb: Long = 0xFFFF3B6BL,
    val artworkCornerStyle: ArtworkCornerStyle = ArtworkCornerStyle.ROUNDED,
    val uiDensity: UiDensity = UiDensity.COMFORTABLE,
    val playerLayoutMode: PlayerLayoutMode = PlayerLayoutMode.CLASSIC,
    val tonearmStyle: TonearmStyle = TonearmStyle.REALISTIC,
    val tonearmColor: TonearmColorStyle = TonearmColorStyle.SILVER,
    val playbackTimeStyle: PlaybackTimeStyle = PlaybackTimeStyle.ELAPSED_TOTAL,
    val playButtonStyle: PlayButtonStyle = PlayButtonStyle.CIRCLE,
    val particleEffect: PlayerParticleEffect = PlayerParticleEffect.NONE,
    val smoothAlbumTransitions: Boolean = true,
    val animatedPlayButton: Boolean = true,
    val rotatingCircularArt: Boolean = true,
    val hapticFeedbackEnabled: Boolean = true,
    val swipeGesturesEnabled: Boolean = true,
    val pageTransitionsEnabled: Boolean = true,
    val lyricsTextSize: LyricsTextSize = LyricsTextSize.MEDIUM,
    val lyricsAlignment: LyricsAlignment = LyricsAlignment.LEFT,
    val lyricsHighlightStyle: LyricsHighlightStyle = LyricsHighlightStyle.BRIGHT,
    val lyricsAutoScroll: Boolean = true,
    val lyricsShowTimestamps: Boolean = true,
    val nowPlayingAmbientGlow: Boolean = true,
    val vinylTonearmMotion: Boolean = true,
    val homeSectionOrder: List<HomeSectionId> = HomeSectionId.DEFAULT_ORDER,
    val homeHiddenSections: Set<HomeSectionId> = emptySet(),
    val showHomeMoodPills: Boolean = true,
    val audraCloudAccount: AudraCloudAccountInfo? = null,
    val ytMusicSignedIn: Boolean = false,
    val ytAccount: YouTubeAccountInfo? = null,
    val spotifyConnected: Boolean = false,
    val spotifyAccount: SpotifyAccountInfo? = null,
    val spotifyClientId: String = "",
    val ytStreamingQuality: String = "Lossless",
    val wifiStreamingQuality: StreamQualityPreset = StreamQualityPreset.LOSSLESS,
    val cellularStreamingQuality: StreamQualityPreset = StreamQualityPreset.MEDIUM,
    val downloadNetworkPolicy: DownloadNetworkPolicy = DownloadNetworkPolicy.WIFI_AND_DATA,
    val offlineDownloadQuality: String = "High",
    val localScanFolders: List<String> = listOf("/Music", "/Download"),
    val lrclibSyncedLyrics: Boolean = true,
    val lastFmScrobbling: Boolean = false,
    val lastFmUsername: String? = null,
    val listenBrainzScrobbling: Boolean = false,
    val listenBrainzUsername: String? = null,
    val pendingScrobbleCount: Int = 0,
    val discordRichPresence: Boolean = false,
    val discordRpcStatus: String = "Disconnected",
    val discordTokenConfigured: Boolean = false,
    val discordRemoteAuthActive: Boolean = false,
    val discordRemoteAuthStatus: String = "",
    val discordRemoteAuthUrl: String? = null,
    val discordLeadWithSong: Boolean = true,
    val discordShowAudioQuality: Boolean = true,
    val discordShowTimestamps: Boolean = true,
    val sleepTimerMinutes: Int? = null,
    val extended: ExtendedSettings = ExtendedSettings()
)

@Immutable
data class MoodGenreItem(
    val id: String,
    val title: String,
    val section: String,
    val stripeColor: Color,
    val browseId: String,
    val params: String
)

@Immutable
data class MoodCategoryShelf(
    val title: String,
    val collections: List<MusicCollection>
)

enum class SearchCategoryTab(val label: String) {
    ALL("All"),
    SONGS("Songs"),
    VIDEOS("Videos"),
    ALBUMS("Albums"),
    PLAYLISTS("Playlists"),
    ARTISTS("Artists"),
    LIBRARY("Library")
}

@Immutable
data class SearchArtistResult(
    val id: String,
    val name: String,
    val subtitle: String,
    val browseId: String,
    val artwork: ArtworkSpec
)

@Immutable
data class ArtistProfile(
    val name: String,
    val browseId: String? = null,
    val subtitle: String = "Artist",
    val description: String = "",
    val bannerUrl: String? = null,
    val avatarUrl: String? = null,
    val topSongs: List<Track> = emptyList(),
    val allSongsBrowseId: String? = null,
    val allSongsParams: String? = null,
    val hasLoadedAllSongs: Boolean = false,
    val albums: List<MusicCollection> = emptyList(),
    val singles: List<MusicCollection> = emptyList(),
    val relatedArtists: List<SearchArtistResult> = emptyList()
)

@Immutable
data class SearchResultsBundle(
    val topResultTrack: Track? = null,
    val topResultIsVideo: Boolean = false,
    val songs: List<Track> = emptyList(),
    val videos: List<Track> = emptyList(),
    val albums: List<MusicCollection> = emptyList(),
    val playlists: List<MusicCollection> = emptyList(),
    val artists: List<SearchArtistResult> = emptyList(),
    val usedVideoFallback: Boolean = false
) {
    val isEmpty: Boolean
        get() = topResultTrack == null &&
            songs.isEmpty() &&
            videos.isEmpty() &&
            albums.isEmpty() &&
            playlists.isEmpty() &&
            artists.isEmpty()
}

@Immutable
data class TrackRelatedContent(
    val seedTrackId: String = "",
    val relatedMusic: List<Track> = emptyList(),
    val musicYouMightLike: List<Track> = emptyList(),
    val recommendedPlaylists: List<MusicCollection> = emptyList(),
    val otherPerformances: List<Track> = emptyList(),
    val isLoading: Boolean = false
) {
    val isEmpty: Boolean
        get() = relatedMusic.isEmpty() &&
            musicYouMightLike.isEmpty() &&
            recommendedPlaylists.isEmpty() &&
            otherPerformances.isEmpty()
}
