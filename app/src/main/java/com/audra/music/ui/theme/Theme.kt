package com.audra.music.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.audra.music.data.model.AppFontStyle
import com.audra.music.data.model.UiDensity

@Immutable
data class AudraDynamicPalette(
    val primaryGlow: Color = AudraAccentRose,
    val secondaryGlow: Color = AudraAccentViolet,
    val deepTint: Color = Color(0xFF1A1124),
    val amoledPureBlack: Boolean = false,
    val isLight: Boolean = false,
    val baseBg: Color = AudraObsidian,
    val surfaceBg: Color = Color(0xFF10121A),
    val elevatedBg: Color = Color(0xFF171A24),
    val textPrimary: Color = Color(0xFFF6F7FB),
    val textSecondary: Color = Color(0xFFA6ACBE),
    val dividerColor: Color = Color(0xFF26262A),
    val chipBg: Color = Color(0xFF1F1F24),
    val borderColor: Color = Color.White.copy(alpha = 0.12f)
)

val LocalAudraPalette = staticCompositionLocalOf { AudraDynamicPalette() }

@Composable
fun AudraTheme(
    dynamicPalette: AudraDynamicPalette = AudraDynamicPalette(),
    fontStyle: AppFontStyle = AppFontStyle.SYSTEM,
    uiDensity: UiDensity = UiDensity.COMFORTABLE,
    content: @Composable () -> Unit
) {
    val colorScheme = if (dynamicPalette.isLight) {
        lightColorScheme(
            primary = dynamicPalette.primaryGlow,
            onPrimary = Color.White,
            secondary = dynamicPalette.secondaryGlow,
            onSecondary = Color.White,
            tertiary = AudraAccentCyan,
            background = dynamicPalette.baseBg,
            onBackground = dynamicPalette.textPrimary,
            surface = dynamicPalette.surfaceBg,
            onSurface = dynamicPalette.textPrimary,
            surfaceVariant = dynamicPalette.elevatedBg,
            onSurfaceVariant = dynamicPalette.textSecondary,
            outline = dynamicPalette.borderColor,
            outlineVariant = dynamicPalette.dividerColor
        )
    } else {
        darkColorScheme(
            primary = dynamicPalette.primaryGlow,
            onPrimary = Color.White,
            secondary = dynamicPalette.secondaryGlow,
            onSecondary = Color.White,
            tertiary = AudraAccentCyan,
            background = dynamicPalette.baseBg,
            onBackground = dynamicPalette.textPrimary,
            surface = dynamicPalette.surfaceBg,
            onSurface = dynamicPalette.textPrimary,
            surfaceVariant = dynamicPalette.elevatedBg,
            onSurfaceVariant = dynamicPalette.textSecondary,
            outline = dynamicPalette.borderColor,
            outlineVariant = dynamicPalette.dividerColor
        )
    }

    val typography = remember(fontStyle) { audraTypographyFor(fontStyle) }
    val layoutMetrics = rememberAudraLayoutMetrics(uiDensity)

    CompositionLocalProvider(
        LocalAudraPalette provides dynamicPalette,
        LocalAudraLayout provides layoutMetrics
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content
        )
    }
}
