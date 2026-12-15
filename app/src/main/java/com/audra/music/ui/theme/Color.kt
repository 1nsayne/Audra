package com.audra.music.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Core Static Dark Surfaces (used for dark defaults & always-dark Now Playing / MiniPlayer)
val AudraPitchBlack = Color(0xFF000000)
val AudraObsidian = Color(0xFF07080D)

// Adaptive Surfaces (automatically follow System / Light / Dark / AMOLED theme)
val AudraSurface: Color
    @Composable get() = LocalAudraPalette.current.surfaceBg

val AudraSurfaceElevated: Color
    @Composable get() = LocalAudraPalette.current.elevatedBg

val AudraSurfaceBright: Color
    @Composable get() = if (LocalAudraPalette.current.isLight) Color(0xFFDCDCE2) else Color(0xFF212534)

// Adaptive Text & Iconography
val AudraTextPrimary: Color
    @Composable get() = LocalAudraPalette.current.textPrimary

val AudraTextSecondary: Color
    @Composable get() = LocalAudraPalette.current.textSecondary

val AudraTextTertiary: Color
    @Composable get() = if (LocalAudraPalette.current.isLight) Color(0xFF8C8C94) else Color(0xFF697086)

// Brand & Audiophile Accent Palette
val AudraAccentRose = Color(0xFFFF3B6B)
val AudraAccentGold = Color(0xFFF4C56A)       // Hi-Res Lossless / 24-bit gold
val AudraAccentCyan = Color(0xFF47D7FF)       // Bit-Perfect / USB DAC cyan
val AudraAccentEmerald = Color(0xFF39D98A)    // Local / Offline verified
val AudraAccentViolet = Color(0xFF9B7BFF)     // Spatial / DSP glow
val AudraAccentYtRed = Color(0xFFFF4E50)      // YouTube Music badge

// Adaptive Glass Hairlines
val AudraGlassBorder: Color
    @Composable get() = LocalAudraPalette.current.borderColor

val AudraGlassBorderSubtle: Color
    @Composable get() = if (LocalAudraPalette.current.isLight) Color(0x14000000) else Color(0x14FFFFFF)

val AudraGlassFill: Color
    @Composable get() = if (LocalAudraPalette.current.isLight) Color(0x0D000000) else Color(0x16FFFFFF)
