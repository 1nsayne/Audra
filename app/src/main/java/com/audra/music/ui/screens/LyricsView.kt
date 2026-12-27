package com.audra.music.ui.screens

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.audra.music.data.model.LyricLine
import com.audra.music.data.model.LyricsAlignment
import com.audra.music.data.model.LyricsHighlightStyle
import com.audra.music.data.model.LyricsTextSize
import com.audra.music.data.model.Track
import com.audra.music.ui.components.AudraArtwork
import com.audra.music.ui.components.formatDuration
import com.audra.music.ui.theme.AudraTextPrimary
import com.audra.music.ui.theme.AudraTextSecondary
import com.audra.music.ui.theme.AudraStrings
import com.audra.music.ui.theme.LocalAudraPalette

@Composable
fun SyncedLyricsPane(
    track: Track,
    activeIndex: Int,
    isLoading: Boolean,
    textSize: LyricsTextSize = LyricsTextSize.MEDIUM,
    alignment: LyricsAlignment = LyricsAlignment.LEFT,
    highlightStyle: LyricsHighlightStyle = LyricsHighlightStyle.BRIGHT,
    autoScroll: Boolean = true,
    showTimestamps: Boolean = true,
    blurUnfocused: Boolean = true,
    autoRomanize: Boolean = true,
    onSeekToSeconds: (Int) -> Unit,
    onRetryLyrics: () -> Unit,
    onBackToPlayer: () -> Unit = {},
    onOpenArtist: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val palette = LocalAudraPalette.current
    val isLight = palette.isLight
    val lyricFg = if (isLight) Color(0xFF111114) else Color.White
    val lyricSpinnerColor = if (isLight) Color(0xFF111114) else palette.primaryGlow

    LaunchedEffect(activeIndex, track.id, autoScroll) {
        if (autoScroll && activeIndex >= 0 && track.lyrics.isNotEmpty()) {
            listState.animateScrollToItem(
                index = (activeIndex - 1).coerceAtLeast(0),
                scrollOffset = 0
            )
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Compact header strip inside Lyrics mode
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 6.dp)
        ) {
            AudraArtwork(
                spec = track.artwork,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onBackToPlayer),
                cornerRadius = 10.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = lyricFg,
                    maxLines = 1
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = lyricFg.copy(alpha = if (isLight) 0.78f else 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clip(RoundedCornerShape(4.dp))
                            .clickable { onOpenArtist(track.artist) }
                    )
                    Text(
                        text = "  •  LRCLIB Synced",
                        style = MaterialTheme.typography.bodySmall,
                        color = lyricFg.copy(alpha = if (isLight) 0.54f else 0.65f),
                        maxLines = 1
                    )
                }
            }
            IconButton(
                onClick = onRetryLyrics,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Refresh synced lyrics",
                    tint = lyricFg.copy(alpha = 0.72f),
                    modifier = Modifier.size(19.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (isLoading && track.lyrics.isEmpty()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                CircularProgressIndicator(
                    color = lyricSpinnerColor,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(32.dp)
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Fetching synced lyrics from LRCLIB...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = lyricFg.copy(alpha = 0.72f)
                )
            }
        } else if (track.lyrics.isEmpty()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                Text(
                    text = "No synced lyrics found for this track.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = lyricFg.copy(alpha = 0.72f)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.14f))
                        .clickable(onClick = onRetryLyrics)
                        .padding(horizontal = 18.dp, vertical = 9.dp)
                ) {
                    Text(
                        text = "Retry LRCLIB",
                        style = MaterialTheme.typography.labelLarge,
                        color = lyricFg
                    )
                }
            }
        } else {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 40.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                    .drawWithContent {
                        drawContent()
                        // Smooth Apple Music-style top & bottom alpha dissolve
                        drawRect(
                            brush = Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                0.07f to Color.Black,
                                0.92f to Color.Black,
                                1.0f to Color.Transparent
                            ),
                            blendMode = BlendMode.DstIn
                        )
                    }
            ) {
                itemsIndexed(track.lyrics) { index, line ->
                    LyricLineItem(
                        line = line,
                        isActive = index == activeIndex,
                        isPast = index < activeIndex,
                        hasActive = activeIndex >= 0,
                        accentColor = palette.primaryGlow,
                        textSize = textSize,
                        alignment = alignment,
                        highlightStyle = highlightStyle,
                        showTimestamps = showTimestamps,
                        blurUnfocused = blurUnfocused,
                        autoRomanize = autoRomanize,
                        onClick = { onSeekToSeconds(line.timeSec) }
                    )
                }
            }
        }
    }
}

@Composable
private fun LyricLineItem(
    line: LyricLine,
    isActive: Boolean,
    isPast: Boolean,
    hasActive: Boolean = false,
    accentColor: Color,
    textSize: LyricsTextSize,
    alignment: LyricsAlignment,
    highlightStyle: LyricsHighlightStyle,
    showTimestamps: Boolean,
    blurUnfocused: Boolean = true,
    autoRomanize: Boolean = true,
    onClick: () -> Unit
) {
    val isLight = LocalAudraPalette.current.isLight
    val baseFg = if (isLight) Color(0xFF111114) else Color.White
    val activeAccent = if (isLight) accentColor else accentColor
    val activeTextTarget = when (highlightStyle) {
        LyricsHighlightStyle.ACCENT_GLOW -> activeAccent
        else -> baseFg
    }
    val textColor by animateColorAsState(
        targetValue = when {
            isActive -> activeTextTarget
            isPast -> baseFg.copy(alpha = if (isLight) 0.30f else 0.45f)
            else -> baseFg.copy(alpha = if (isLight) 0.46f else 0.64f)
        },
        animationSpec = tween(280),
        label = "lyricColor"
    )

    val scale by animateFloatAsState(
        targetValue = if (isActive) 1.03f else 0.98f,
        animationSpec = tween(260),
        label = "lyricScale"
    )
    val textAlign = if (alignment == LyricsAlignment.CENTER) TextAlign.Center else TextAlign.Start
    val horizAlign = if (alignment == LyricsAlignment.CENTER) Alignment.CenterHorizontally else Alignment.Start
    val pillBg = if (isActive && highlightStyle == LyricsHighlightStyle.PILL) {
        if (isLight) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.12f)
    } else Color.Transparent

    Column(
        horizontalAlignment = horizAlign,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(pillBg)
            .clickable(onClick = onClick)
            .padding(
                vertical = if (isActive && highlightStyle == LyricsHighlightStyle.PILL) 10.dp else 4.dp,
                horizontal = if (isActive && highlightStyle == LyricsHighlightStyle.PILL) 12.dp else 4.dp
            )
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
    ) {
        if (line.isInstrumental) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                repeat(3) {
                    Box(
                        modifier = Modifier
                            .size(if (isActive) 8.dp else 6.dp)
                            .clip(CircleShape)
                            .background(if (isActive) activeAccent else textColor)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = line.text,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontStyle = FontStyle.Italic,
                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal
                    ),
                    color = if (isActive) activeAccent else textColor
                )
            }
        } else {
            val shouldBlur = blurUnfocused && hasActive && !isActive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            val romanized = if (autoRomanize) AudraStrings.romanizeLyricsLine(line.text) else ""
            Text(
                text = line.text,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = if (isActive) textSize.activeSp.sp else textSize.inactiveSp.sp,
                    lineHeight = if (isActive) (textSize.activeSp + 8f).sp else (textSize.inactiveSp + 7f).sp,
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold
                ),
                textAlign = textAlign,
                color = textColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (shouldBlur) Modifier.blur(1.5.dp) else Modifier)
            )
            if (romanized.isNotBlank()) {
                Text(
                    text = romanized,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    textAlign = textAlign,
                    color = if (isActive) accentColor.copy(alpha = 0.88f) else textColor.copy(alpha = 0.72f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 3.dp)
                        .then(if (shouldBlur) Modifier.blur(1.dp) else Modifier)
                )
            }
            if (isActive && showTimestamps) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = formatDuration(line.timeSec),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = accentColor.copy(alpha = 0.85f)
                )
            }
        }
    }
}
