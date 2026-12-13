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
    HIGH_RES_STREAM("OPUS HI-FI"),
    STANDARD("AAC 256K")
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
    val imageUri: String? = null // Ready for local album art Uri or YT Music thumbnail URL
)

@Immutable
data class AudioFormatInfo(
    val codec: String,            // e.g. "FLAC", "ALAC", "WAV", "OPUS"
    val bitDepth: Int?,           // e.g. 24, 16, null for lossy
    val sampleRateHz: Int,        // e.g. 192000, 96000, 48000, 44100
    val bitrateKbps: Int,         // e.g. 4820, 1411, 256
    val qualityTier: QualityTier,
    val bitPerfectEligible: Boolean = true
) {
    val sampleRateLabel: String
        get() {
            val khz = sampleRateHz / 1000.0
            return if (khz % 1.0 == 0.0) "${khz.toInt()} kHz" else "${"%.1f".format(khz)} kHz"
        }

    val compactSpec: String
        get() = if (bitDepth != null) {
            "$codec ${bitDepth}-bit/${sampleRateLabel.replace(" ", "")}"
        } else {
            "$codec ${bitrateKbps} kbps"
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
    val folderPath: String? = null,
    val isDownloaded: Boolean = false,
    val isFavorite: Boolean = false,
    val trackNumber: Int = 1,
    val year: Int = 2025,
    val lyrics: List<LyricLine> = emptyList()
)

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
    val description: String = ""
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
    FOLDERS("Folders")
}

enum class OutputRoute(
    val title: String,
    val subtitle: String,
    val maxSampleRate: String,
    val supportsBitPerfect: Boolean
) {
    USB_DAC("FiiO KA17 USB-C DAC", "Direct USB Audio Class 2.0", "32-bit / 384 kHz", true),
    LDAC_BT("Sony WH-1000XM5", "Bluetooth LDAC 990 kbps", "24-bit / 96 kHz", false),
    PHONE_SPEAKER("Phone Stereo Speakers", "Android AudioTrack Float32", "24-bit / 48 kHz", false)
}

@Immutable
data class EqPreset(
    val name: String,
    val bandsDb: List<Float> // 10 bands: 31, 62, 125, 250, 500, 1k, 2k, 4k, 8k, 16k
)

@Immutable
data class AudioEngineState(
    val bitPerfectEnabled: Boolean = true,
    val float32Pipeline: Boolean = true,
    val eqEnabled: Boolean = true,
    val peakLimiterEnabled: Boolean = true,
    val loudnessNormalization: Boolean = false,
    val gaplessPlayback: Boolean = true,
    val automixEnabled: Boolean = false,
    val crossfadeSeconds: Int = 0,
    val preampDb: Float = 0.0f,
    val activePreset: String = "Audiophile",
    val eqBandsDb: List<Float> = listOf(1.5f, 1.0f, 0.4f, 0.0f, -0.3f, 0.2f, 1.0f, 1.8f, 2.2f, 1.6f),
    val outputRoute: OutputRoute = OutputRoute.USB_DAC
)

@Immutable
data class SettingsState(
    val amoledPureBlack: Boolean = false,
    val dynamicArtworkTheme: Boolean = true,
    val liquidGlassEnabled: Boolean = true,
    val showBitrateBadges: Boolean = true,
    val ytMusicSignedIn: Boolean = false,
    val ytStreamingQuality: String = "Opus 256 kbps (High)",
    val offlineDownloadQuality: String = "Opus 256 kbps + Cover Art",
    val localScanFolders: List<String> = listOf("/Music/Hi-Res FLAC", "/Music/Studio Masters", "/Download/Audio"),
    val lrclibSyncedLyrics: Boolean = true,
    val lastFmScrobbling: Boolean = true,
    val listenBrainzScrobbling: Boolean = false,
    val discordRichPresence: Boolean = false,
    val sleepTimerMinutes: Int? = null
)
