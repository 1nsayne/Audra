package com.audra.music.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class AudraDynamicPalette(
    val primaryGlow: Color = AudraAccentRose,
    val secondaryGlow: Color = AudraAccentViolet,
    val deepTint: Color = Color(0xFF1A1124),
    val amoledPureBlack: Boolean = false,
    val baseBg: Color = AudraObsidian,
    val surfaceBg: Color = AudraSurface,
    val elevatedBg: Color = AudraSurfaceElevated
)

val LocalAudraPalette = staticCompositionLocalOf { AudraDynamicPalette() }

@Composable
fun AudraTheme(
    dynamicPalette: AudraDynamicPalette = AudraDynamicPalette(),
    content: @Composable () -> Unit
) {
    val bg = dynamicPalette.baseBg
    val colorScheme = darkColorScheme(
        primary = dynamicPalette.primaryGlow,
        onPrimary = Color.White,
        secondary = dynamicPalette.secondaryGlow,
        onSecondary = Color.White,
        tertiary = AudraAccentCyan,
        background = bg,
        onBackground = AudraTextPrimary,
        surface = dynamicPalette.surfaceBg,
        onSurface = AudraTextPrimary,
        surfaceVariant = dynamicPalette.elevatedBg,
        onSurfaceVariant = AudraTextSecondary,
        outline = AudraGlassBorder,
        outlineVariant = AudraGlassBorderSubtle
    )

    val layoutMetrics = rememberAudraLayoutMetrics()

    CompositionLocalProvider(
        LocalAudraPalette provides dynamicPalette,
        LocalAudraLayout provides layoutMetrics
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AudraTypography,
            content = content
        )
    }
}
