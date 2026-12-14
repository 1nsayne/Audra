package com.audra.music.data.repository

import androidx.compose.ui.graphics.Color
import com.audra.music.data.model.ArtworkSpec
import com.audra.music.data.model.ArtworkStyle
import com.audra.music.data.model.AudioFormatInfo
import com.audra.music.data.model.AudioSource
import com.audra.music.data.model.EqPreset
import com.audra.music.data.model.GenreMood
import com.audra.music.data.model.QualityTier
import com.audra.music.data.model.Track

/**
 * Static audio presets, EQ band labels, genre browse cards, and empty-player sentinel.
 * No fake/placeholder songs or playlists are included — all tracks come from the user's
 * local library, YouTube Music, or imported Spotify playlists.
 */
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

    val emptyTrack = Track(
        id = "",
        title = "Nothing playing",
        artist = "Pick a song to play",
        album = "Audra",
        albumId = "",
        durationSec = 0,
        source = AudioSource.LOCAL,
        format = AudioFormatInfo("PCM", 16, 48000, 0, QualityTier.STANDARD_STREAM, false),
        artwork = ArtworkSpec(
            primaryColor = Color(0xFF47D7FF),
            secondaryColor = Color(0xFF141824),
            accentColor = Color(0xFF9B7BFF),
            style = ArtworkStyle.MINIMAL_GRID,
            monogram = "AU"
        )
    )

    val moodsAndGenres: List<GenreMood> = listOf(
        GenreMood("g_1", "Hi-Res Masters", "24-bit FLAC & WAV", Color(0xFFD99B26), Color(0xFF5C3806)),
        GenreMood("g_2", "Late Night Focus", "Ambient & Synth", Color(0xFF6A38FF), Color(0xFF1D104A)),
        GenreMood("g_3", "Analog Jazz", "Warm Tape Classics", Color(0xFFD64550), Color(0xFF4B1219)),
        GenreMood("g_4", "Deep Electronic", "Sub-Bass & Spatial", Color(0xFF0099CC), Color(0xFF042D42)),
        GenreMood("g_5", "Nordic Acoustic", "Intimate & Unplugged", Color(0xFF19A974), Color(0xFF073B28)),
        GenreMood("g_6", "YT Music Charts", "Trending Worldwide", Color(0xFFE53935), Color(0xFF4C0D12))
    )
}
