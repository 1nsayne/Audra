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
        EqPreset("Rock & Band", listOf(3.2f, 2.4f, 1.0f, -0.4f, -0.8f, 0.6f, 2.0f, 2.8f, 2.4f, 1.5f)),
        EqPreset("Pop & Club", listOf(2.6f, 3.0f, 1.8f, 0.2f, -0.4f, 0.8f, 1.8f, 2.6f, 2.8f, 2.0f)),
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
        format = AudioFormatInfo("PCM", 16, 48000, 0, QualityTier.STANDARD, false),
        artwork = ArtworkSpec(
            primaryColor = Color(0xFF47D7FF),
            secondaryColor = Color(0xFF141824),
            accentColor = Color(0xFF9B7BFF),
            style = ArtworkStyle.MINIMAL_GRID,
            monogram = "AU"
        )
    )

    val moodsAndGenres: List<GenreMood> = listOf(
        GenreMood("g_1", "OPM & Pinoy", "Bands & Classics", Color(0xFFE11D48), Color(0xFF7F1D1D)),
        GenreMood("g_2", "Pop", "Global Hits", Color(0xFFDB2777), Color(0xFF701A75)),
        GenreMood("g_3", "Rock & Alt", "Guitars & Anthems", Color(0xFFEA580C), Color(0xFF7C2D12)),
        GenreMood("g_4", "Hip-Hop", "Rap & Trap", Color(0xFFD97706), Color(0xFF78350F)),
        GenreMood("g_5", "R&B & Chill", "Late Night Soul", Color(0xFF7C3AED), Color(0xFF3B0764)),
        GenreMood("g_6", "Lo-Fi & Focus", "Beats to Study", Color(0xFF0D9488), Color(0xFF134E4A)),
        GenreMood("g_7", "Electronic", "Synth & Bass", Color(0xFF0284C7), Color(0xFF0C4A6E)),
        GenreMood("g_8", "Top Charts", "Trending Now", Color(0xFF16A34A), Color(0xFF14532D))
    )
}
