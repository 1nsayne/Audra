package com.audra.music.data.repository

import androidx.compose.ui.graphics.Color
import com.audra.music.data.model.ArtistItem
import com.audra.music.data.model.ArtworkSpec
import com.audra.music.data.model.ArtworkStyle
import com.audra.music.data.model.AudioFormatInfo
import com.audra.music.data.model.AudioSource
import com.audra.music.data.model.CollectionType
import com.audra.music.data.model.EqPreset
import com.audra.music.data.model.GenreMood
import com.audra.music.data.model.LyricLine
import com.audra.music.data.model.MusicCollection
import com.audra.music.data.model.QualityTier
import com.audra.music.data.model.Track

object SampleCatalog {

    val eqFrequencies = listOf("31", "62", "125", "250", "500", "1K", "2K", "4K", "8K", "16K")

    val eqPresets = listOf(
        EqPreset("Flat", listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
        EqPreset("Audiophile", listOf(1.5f, 1.0f, 0.4f, 0.0f, -0.3f, 0.2f, 1.0f, 1.8f, 2.2f, 1.6f)),
        EqPreset("Deep Sub", listOf(5.2f, 4.4f, 2.8f, 1.0f, -0.5f, -0.5f, 0.5f, 1.2f, 1.8f, 1.2f)),
        EqPreset("Vocal Air", listOf(-1.5f, -1.0f, -0.5f, 0.8f, 2.4f, 3.2f, 3.0f, 1.8f, 1.4f, 1.0f)),
        EqPreset("Late Night", listOf(2.4f, 1.8f, 0.6f, -0.8f, -1.2f, -0.6f, 0.4f, 1.5f, 2.0f, 0.8f)),
        EqPreset("Studio Ref", listOf(0.5f, 0.2f, 0.0f, -0.2f, 0.0f, 0.3f, 0.6f, 0.8f, 0.5f, 0.2f))
    )

    private val artMidnight = ArtworkSpec(
        primaryColor = Color(0xFFFF3B6B),
        secondaryColor = Color(0xFF5D2BFF),
        accentColor = Color(0xFFFFB86C),
        style = ArtworkStyle.ORBITAL_RINGS,
        monogram = "MN"
    )

    private val artSolstice = ArtworkSpec(
        primaryColor = Color(0xFF00C6FF),
        secondaryColor = Color(0xFF0052D4),
        accentColor = Color(0xFF6EF3D6),
        style = ArtworkStyle.PRISM_WAVE,
        monogram = "SL"
    )

    private val artVelvet = ArtworkSpec(
        primaryColor = Color(0xFFF5A623),
        secondaryColor = Color(0xFF9B2C2C),
        accentColor = Color(0xFFFFE082),
        style = ArtworkStyle.VINYL_GROOVE,
        monogram = "VT"
    )

    private val artAurora = ArtworkSpec(
        primaryColor = Color(0xFF2CE69B),
        secondaryColor = Color(0xFF0B4F6C),
        accentColor = Color(0xFFA2FFDF),
        style = ArtworkStyle.AURORA_MESH,
        monogram = "AR"
    )

    private val artObsidian = ArtworkSpec(
        primaryColor = Color(0xFF9B7BFF),
        secondaryColor = Color(0xFF281C59),
        accentColor = Color(0xFFE0C3FC),
        style = ArtworkStyle.MINIMAL_GRID,
        monogram = "OB"
    )

    private val artSolar = ArtworkSpec(
        primaryColor = Color(0xFFFF6B4A),
        secondaryColor = Color(0xFF6D1B4D),
        accentColor = Color(0xFFFFD166),
        style = ArtworkStyle.SONIC_SOLAR,
        monogram = "SR"
    )

    val tracks: List<Track> = listOf(
        Track(
            id = "trk_01",
            title = "Midnight Resonance",
            artist = "Kaelen Voss",
            album = "Nocturne in 24-Bit",
            albumId = "col_nocturne",
            durationSec = 256,
            source = AudioSource.LOCAL,
            format = AudioFormatInfo("FLAC", 24, 192000, 5140, QualityTier.HI_RES_LOSSLESS, true),
            artwork = artMidnight,
            folderPath = "/Music/Hi-Res FLAC/Kaelen Voss",
            isDownloaded = true,
            isFavorite = true,
            trackNumber = 1,
            year = 2026,
            lyrics = listOf(
                LyricLine(0, "Instrumental Intro — Analog Tape Warmup", isInstrumental = true),
                LyricLine(14, "City lights dissolve beneath the rain on glass"),
                LyricLine(24, "Every silent frequency is pulling from the past"),
                LyricLine(35, "Neon echoes shimmer on the avenue tonight"),
                LyricLine(46, "Holding onto static till the dark turns bright"),
                LyricLine(58, "Can you hear the resonance inside the quiet room?"),
                LyricLine(70, "Every chord is floating like a signal on the moon"),
                LyricLine(84, "Turn the dial slowly, let the harmonics breathe"),
                LyricLine(98, "Lost inside the warmth of what the speakers weave"),
                LyricLine(116, "— Instrumental Bridge —", isInstrumental = true),
                LyricLine(142, "Midnight resonance, crystal clear and wide"),
                LyricLine(158, "Waves across the dark with nowhere left to hide"),
                LyricLine(176, "Stay until the final fading overtone is gone"),
                LyricLine(196, "We'll keep the record spinning till the silver dawn")
            )
        ),
        Track(
            id = "trk_02",
            title = "Glass Horizon",
            artist = "Sora Takahashi",
            album = "Solstice Drift",
            albumId = "col_solstice",
            durationSec = 234,
            source = AudioSource.LOCAL,
            format = AudioFormatInfo("FLAC", 24, 96000, 3120, QualityTier.HI_RES_LOSSLESS, true),
            artwork = artSolstice,
            folderPath = "/Music/Hi-Res FLAC/Sora Takahashi",
            isDownloaded = true,
            isFavorite = true,
            trackNumber = 1,
            year = 2025,
            lyrics = listOf(
                LyricLine(0, "— Ambient Ocean Swell —", isInstrumental = true),
                LyricLine(12, "Blue light breaking over quiet piers"),
                LyricLine(26, "Reflections carrying the weight of distant years"),
                LyricLine(42, "Through the glass horizon where the water meets the sky"),
                LyricLine(58, "Everything is weightless when the tide runs high"),
                LyricLine(78, "Drift out past the harbor bells, drift out past the sound"),
                LyricLine(96, "Floating in the stillness that we finally found")
            )
        ),
        Track(
            id = "trk_03",
            title = "Velvet Tape Loops",
            artist = "Miles & The Analog Quartet",
            album = "Warmth on Reel",
            albumId = "col_velvet",
            durationSec = 289,
            source = AudioSource.LOCAL,
            format = AudioFormatInfo("ALAC", 24, 96000, 2940, QualityTier.HI_RES_LOSSLESS, true),
            artwork = artVelvet,
            folderPath = "/Music/Studio Masters/Analog Quartet",
            isDownloaded = true,
            isFavorite = false,
            trackNumber = 2,
            year = 2024,
            lyrics = listOf(
                LyricLine(0, "— Upright Bass & Rhodes Intro —", isInstrumental = true),
                LyricLine(18, "Dust motes dancing in the amber studio glow"),
                LyricLine(34, "Fifteen inches every second, spinning soft and slow"),
                LyricLine(52, "Brass notes curling upwards like the smoke in winter air"),
                LyricLine(70, "Every imperfection tells you someone real was there")
            )
        ),
        Track(
            id = "trk_04",
            title = "Starlight Protocol",
            artist = "Nyx Mercer",
            album = "Orbital Sessions",
            albumId = "col_obsidian",
            durationSec = 212,
            source = AudioSource.YOUTUBE_MUSIC,
            format = AudioFormatInfo("OPUS", null, 48000, 256, QualityTier.HIGH_RES_STREAM, false),
            artwork = artObsidian,
            isDownloaded = false,
            isFavorite = true,
            trackNumber = 1,
            year = 2026,
            lyrics = listOf(
                LyricLine(0, "— Synth Arpeggio Intro —", isInstrumental = true),
                LyricLine(10, "Signal locked above the clouds at zero-four-fifteen"),
                LyricLine(22, "Tracing constellations on a glowing violet screen"),
                LyricLine(36, "Every pulse is synced across the midnight stratosphere"),
                LyricLine(50, "Whispering the coordinates to bring you closer here"),
                LyricLine(68, "Starlight protocol, running through our veins"),
                LyricLine(84, "Static fades to melody and nothing else remains")
            )
        ),
        Track(
            id = "trk_05",
            title = "Northern Canopy",
            artist = "Elin Lindqvist",
            album = "Boreal Acoustics",
            albumId = "col_aurora",
            durationSec = 264,
            source = AudioSource.DOWNLOADED,
            format = AudioFormatInfo("OPUS", null, 48000, 256, QualityTier.HIGH_RES_STREAM, false),
            artwork = artAurora,
            isDownloaded = true,
            isFavorite = false,
            trackNumber = 3,
            year = 2025,
            lyrics = listOf(
                LyricLine(0, "— Acoustic Guitar & Cello —", isInstrumental = true),
                LyricLine(16, "Emerald ribbons drifting over frozen pines"),
                LyricLine(32, "Footsteps in the powder drawing silver lines"),
                LyricLine(50, "Breathe the crisp horizon under northern skies"),
                LyricLine(68, "Quiet as a snowfall where the silence lies")
            )
        ),
        Track(
            id = "trk_06",
            title = "Solar Flare Afterglow",
            artist = "Kaelen Voss",
            album = "Nocturne in 24-Bit",
            albumId = "col_nocturne",
            durationSec = 242,
            source = AudioSource.LOCAL,
            format = AudioFormatInfo("FLAC", 24, 192000, 4980, QualityTier.HI_RES_LOSSLESS, true),
            artwork = artSolar,
            folderPath = "/Music/Hi-Res FLAC/Kaelen Voss",
            isDownloaded = true,
            isFavorite = true,
            trackNumber = 2,
            year = 2026,
            lyrics = listOf(
                LyricLine(0, "— Sub-Bass Horizon —", isInstrumental = true),
                LyricLine(15, "Golden embers scatter across the evening haze"),
                LyricLine(31, "Chasing every silhouette through crimson-tinted days"),
                LyricLine(48, "Solar flare afterglow burning low and warm"),
                LyricLine(64, "Shelter in the stereo from every coming storm")
            )
        ),
        Track(
            id = "trk_07",
            title = "Rain over Shibuya",
            artist = "Sora Takahashi",
            album = "Solstice Drift",
            albumId = "col_solstice",
            durationSec = 198,
            source = AudioSource.YOUTUBE_MUSIC,
            format = AudioFormatInfo("OPUS", null, 48000, 256, QualityTier.HIGH_RES_STREAM, false),
            artwork = artSolstice,
            isDownloaded = false,
            isFavorite = false,
            trackNumber = 2,
            year = 2025,
            lyrics = listOf(
                LyricLine(0, "— Raindrop Field Recording —", isInstrumental = true),
                LyricLine(12, "Umbrellas bloom like lanterns at the crossing light"),
                LyricLine(28, "Footsteps keep a rhythm in the electric night"),
                LyricLine(45, "Neon puddles mirror every passing train"),
                LyricLine(62, "Everything sounds softer underneath the rain")
            )
        ),
        Track(
            id = "trk_08",
            title = "Analog Reverie (Studio Master)",
            artist = "Miles & The Analog Quartet",
            album = "Warmth on Reel",
            albumId = "col_velvet",
            durationSec = 315,
            source = AudioSource.LOCAL,
            format = AudioFormatInfo("WAV", 24, 192000, 9216, QualityTier.HI_RES_LOSSLESS, true),
            artwork = artVelvet,
            folderPath = "/Music/Studio Masters/Analog Quartet",
            isDownloaded = true,
            isFavorite = true,
            trackNumber = 1,
            year = 2024,
            lyrics = listOf(
                LyricLine(0, "Pure Instrumental — Live One-Take Studio Master", isInstrumental = true),
                LyricLine(45, "Recorded directly to 2-inch analog tape at 30 IPS", isInstrumental = true),
                LyricLine(110, "Captured at 24-bit / 192 kHz uncompressed PCM", isInstrumental = true)
            )
        ),
        Track(
            id = "trk_09",
            title = "Subzero Telemetry",
            artist = "Nyx Mercer",
            album = "Orbital Sessions",
            albumId = "col_obsidian",
            durationSec = 228,
            source = AudioSource.DOWNLOADED,
            format = AudioFormatInfo("FLAC", 16, 44100, 1084, QualityTier.LOSSLESS, true),
            artwork = artObsidian,
            folderPath = "/Download/Audio",
            isDownloaded = true,
            isFavorite = false,
            trackNumber = 2,
            year = 2026,
            lyrics = listOf(
                LyricLine(0, "— Modular Pulse —", isInstrumental = true),
                LyricLine(18, "Cold telemetry blinking in the dark"),
                LyricLine(35, "Every modulation leaves a silver spark")
            )
        ),
        Track(
            id = "trk_10",
            title = "Cinder & Quartz",
            artist = "Elin Lindqvist",
            album = "Boreal Acoustics",
            albumId = "col_aurora",
            durationSec = 248,
            source = AudioSource.YOUTUBE_MUSIC,
            format = AudioFormatInfo("AAC", null, 44100, 256, QualityTier.STANDARD, false),
            artwork = artAurora,
            isDownloaded = false,
            isFavorite = true,
            trackNumber = 1,
            year = 2025,
            lyrics = listOf(
                LyricLine(0, "— Piano Harmonics —", isInstrumental = true),
                LyricLine(16, "Cinder and quartz resting by the flame"),
                LyricLine(34, "Every winter evening softly speaks your name")
            )
        )
    )

    val collections: List<MusicCollection> = listOf(
        MusicCollection(
            id = "col_nocturne",
            title = "Nocturne in 24-Bit",
            subtitle = "Kaelen Voss • FLAC 192 kHz",
            type = CollectionType.ALBUM,
            source = AudioSource.LOCAL,
            artwork = artMidnight,
            trackIds = listOf("trk_01", "trk_06", "trk_02", "trk_08"),
            year = 2026,
            description = "Mastered natively at 24-bit/192kHz for direct USB DAC playback with lush analog depth."
        ),
        MusicCollection(
            id = "col_solstice",
            title = "Solstice Drift",
            subtitle = "Sora Takahashi • Local + YT",
            type = CollectionType.ALBUM,
            source = AudioSource.LOCAL,
            artwork = artSolstice,
            trackIds = listOf("trk_02", "trk_07", "trk_05"),
            year = 2025,
            description = "Atmospheric electronics and field recordings capturing midnight rain across Tokyo."
        ),
        MusicCollection(
            id = "col_velvet",
            title = "Warmth on Reel",
            subtitle = "Miles & The Analog Quartet",
            type = CollectionType.ALBUM,
            source = AudioSource.LOCAL,
            artwork = artVelvet,
            trackIds = listOf("trk_08", "trk_03", "trk_01"),
            year = 2024,
            description = "Uncompressed jazz quartet recordings captured live on studio tape."
        ),
        MusicCollection(
            id = "col_obsidian",
            title = "Orbital Sessions",
            subtitle = "Nyx Mercer • YouTube Music",
            type = CollectionType.PLAYLIST,
            source = AudioSource.YOUTUBE_MUSIC,
            artwork = artObsidian,
            trackIds = listOf("trk_04", "trk_09", "trk_01", "trk_06"),
            year = 2026,
            description = "Curated late-night synthwave and spatial soundscapes streamed via YouTube Music."
        ),
        MusicCollection(
            id = "col_aurora",
            title = "Boreal Acoustics",
            subtitle = "Elin Lindqvist • Offline Ready",
            type = CollectionType.MIX,
            source = AudioSource.DOWNLOADED,
            artwork = artAurora,
            trackIds = listOf("trk_05", "trk_10", "trk_02"),
            year = 2025,
            description = "Intimate Nordic acoustic arrangements cached offline for uninterrupted listening."
        ),
        MusicCollection(
            id = "col_audiophile_ref",
            title = "Bit-Perfect Reference",
            subtitle = "Audra Curated • Hi-Res Picks",
            type = CollectionType.MIX,
            source = AudioSource.LOCAL,
            artwork = artSolar,
            trackIds = listOf("trk_01", "trk_08", "trk_02", "trk_03", "trk_06"),
            year = 2026,
            description = "Showcase tracks engineered to test dynamic range, imaging, and USB DAC clarity."
        )
    )

    val artists: List<ArtistItem> = listOf(
        ArtistItem("art_1", "Kaelen Voss", "1.4M monthly listeners", 14, artMidnight),
        ArtistItem("art_2", "Sora Takahashi", "890K monthly listeners", 11, artSolstice),
        ArtistItem("art_3", "Miles & The Analog Quartet", "420K monthly listeners", 9, artVelvet),
        ArtistItem("art_4", "Nyx Mercer", "2.1M monthly listeners", 18, artObsidian),
        ArtistItem("art_5", "Elin Lindqvist", "640K monthly listeners", 8, artAurora)
    )

    val moodsAndGenres: List<GenreMood> = listOf(
        GenreMood("g_1", "Hi-Res Masters", "24-bit FLAC & WAV", Color(0xFFD99B26), Color(0xFF5C3806)),
        GenreMood("g_2", "Late Night Focus", "Ambient & Synth", Color(0xFF6A38FF), Color(0xFF1D104A)),
        GenreMood("g_3", "Analog Jazz", "Warm Tape Classics", Color(0xFFD64550), Color(0xFF4B1219)),
        GenreMood("g_4", "Deep Electronic", "Sub-Bass & Spatial", Color(0xFF0099CC), Color(0xFF042D42)),
        GenreMood("g_5", "Nordic Acoustic", "Intimate & Unplugged", Color(0xFF19A974), Color(0xFF073B28)),
        GenreMood("g_6", "YT Music Charts", "Trending Worldwide", Color(0xFFE53935), Color(0xFF4C0D12))
    )

    val folders: List<Pair<String, Int>> = listOf(
        "/Music/Hi-Res FLAC/Kaelen Voss" to 2,
        "/Music/Hi-Res FLAC/Sora Takahashi" to 1,
        "/Music/Studio Masters/Analog Quartet" to 2,
        "/Download/Audio" to 1
    )
}
