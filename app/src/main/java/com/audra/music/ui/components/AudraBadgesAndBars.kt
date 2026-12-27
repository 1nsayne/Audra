package com.audra.music.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Stream
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.audra.music.data.model.AudioFormatInfo
import com.audra.music.data.model.AudioSource
import com.audra.music.data.model.QualityTier
import com.audra.music.ui.theme.AudraAccentCyan
import com.audra.music.ui.theme.AudraAccentEmerald
import com.audra.music.ui.theme.AudraAccentGold
import com.audra.music.ui.theme.AudraAccentYtRed
import com.audra.music.ui.theme.AudraGlassBorder
import com.audra.music.ui.theme.AudraTextPrimary
import com.audra.music.ui.theme.AudraTextSecondary
import com.audra.music.ui.theme.LocalAudraPalette

fun formatDuration(totalSeconds: Int): String {
    val safe = totalSeconds.coerceIn(0, 86_400)
    val hours = safe / 3600
    val mins = (safe % 3600) / 60
    val secs = safe % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, mins, secs)
    } else {
        "%d:%02d".format(mins, secs)
    }
}

@Composable
fun QualityBadge(
    format: AudioFormatInfo,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val isLight = LocalAudraPalette.current.isLight
    val accent = when (format.qualityTier) {
        QualityTier.HI_RES_LOSSLESS -> if (isLight) Color(0xFFB45309) else AudraAccentGold
        QualityTier.LOSSLESS -> if (isLight) Color(0xFF0284C7) else AudraAccentCyan
        QualityTier.HIGH_RES_STREAM -> if (isLight) Color(0xFFDC2626) else AudraAccentYtRed
        QualityTier.STANDARD -> AudraTextSecondary
    }

    val originSuffix = format.sourceOrigin?.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
    val label = if (compact) {
        if (format.bitDepth != null) "${format.codec} ${format.bitDepth}/${format.sampleRateHz / 1000}k"
        else "${format.codec} ${format.bitrateKbps}k"
    } else {
        "${format.qualityTier.badge}  •  ${format.compactSpec}$originSuffix"
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(accent.copy(alpha = 0.14f))
            .border(0.75.dp, accent.copy(alpha = 0.42f), RoundedCornerShape(6.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = if (compact) 6.dp else 9.dp, vertical = if (compact) 2.5.dp else 4.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.GraphicEq,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(if (compact) 11.dp else 13.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = if (compact) 9.5.sp else 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp,
                fontFeatureSettings = "tnum"
            ),
            color = accent
        )
    }
}

@Composable
fun SourcePill(
    source: AudioSource,
    modifier: Modifier = Modifier,
    extraText: String? = null
) {
    val isLight = LocalAudraPalette.current.isLight
    val (tint, icon) = when (source) {
        AudioSource.LOCAL -> (if (isLight) Color(0xFF059669) else AudraAccentEmerald) to Icons.Rounded.SdStorage
        AudioSource.YOUTUBE_MUSIC -> (if (isLight) Color(0xFFDC2626) else AudraAccentYtRed) to Icons.Rounded.Stream
        AudioSource.DOWNLOADED -> (if (isLight) Color(0xFF0284C7) else AudraAccentCyan) to Icons.Rounded.CloudDone
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(CircleShape)
            .background(if (isLight) Color.Black.copy(alpha = 0.05f) else Color.White.copy(alpha = 0.08f))
            .border(0.75.dp, tint.copy(alpha = if (isLight) 0.35f else 0.45f), CircleShape)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(12.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = if (extraText != null) "${source.shortLabel} • $extraText" else source.shortLabel,
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.7.sp),
            color = AudraTextPrimary
        )
    }
}

@Composable
fun AnimatedEqualizerBars(
    isPlaying: Boolean,
    color: Color = AudraAccentCyan,
    modifier: Modifier = Modifier,
    maxHeight: Dp = 14.dp
) {
    val transition = rememberInfiniteTransition(label = "eqBars")
    val bar1 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(420, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "b1"
    )
    val bar2 by transition.animateFloat(
        initialValue = 0.9f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(350, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "b2"
    )
    val bar3 by transition.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "b3"
    )

    val heights = if (isPlaying) listOf(bar1, bar2, bar3) else listOf(0.35f, 0.55f, 0.35f)
    Row(
        modifier = modifier.height(maxHeight),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        heights.forEach { frac ->
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height(maxHeight * frac)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color)
            )
        }
    }
}

@Composable
fun AudraBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String = "Back"
) {
    val palette = LocalAudraPalette.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(palette.surfaceBg)
            .border(0.75.dp, palette.borderColor, CircleShape)
            .clickable(onClick = onClick)
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
            contentDescription = contentDescription,
            tint = palette.textPrimary,
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
fun AudraFilterChip(
    label: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAudraPalette.current
    val selectedBg = if (palette.isLight) Color(0xFF111114) else Color.White
    val selectedText = if (palette.isLight) Color.White else Color.Black

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(CircleShape)
            .background(if (selected) selectedBg else palette.chipBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (selected) selectedText else palette.textPrimary.copy(alpha = 0.84f)
        )
    }
}
