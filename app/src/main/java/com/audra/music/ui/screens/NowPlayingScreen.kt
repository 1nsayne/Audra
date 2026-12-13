package com.audra.music.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SpeakerGroup
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.audra.music.data.model.AudioSource
import com.audra.music.data.model.RepeatMode
import com.audra.music.ui.components.AudraArtwork
import com.audra.music.ui.components.QualityBadge
import com.audra.music.ui.components.SourcePill
import com.audra.music.ui.components.formatDuration
import com.audra.music.ui.state.AudraUiState
import com.audra.music.ui.theme.AudraAccentCyan
import com.audra.music.ui.theme.AudraAccentRose

@Composable
fun NowPlayingScreen(
    uiState: AudraUiState,
    onCollapse: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeek: (Float) -> Unit,
    onSeekSeconds: (Int) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleDownload: () -> Unit,
    onAddToPlaylist: () -> Unit = {},
    onToggleLyrics: () -> Unit,
    onRetryLyrics: () -> Unit,
    onOpenAudioEngine: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenOutput: () -> Unit
) {
    val track = uiState.currentTrack

    val bgPrimary by animateColorAsState(
        targetValue = track.artwork.primaryColor,
        animationSpec = tween(700),
        label = "npBgPrimary"
    )
    val bgSecondary by animateColorAsState(
        targetValue = track.artwork.secondaryColor,
        animationSpec = tween(700),
        label = "npBgSecondary"
    )
    val artworkScale by animateFloatAsState(
        targetValue = if (uiState.isPlaying) 1.0f else 0.90f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow),
        label = "artScale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (uiState.showLyricsInPlayer) {
                    Modifier
                        .background(Color(0xFF07080C))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    bgSecondary.copy(alpha = 0.45f),
                                    bgPrimary.copy(alpha = 0.16f),
                                    Color(0xFF090A0F),
                                    Color(0xFF050608)
                                )
                            )
                        )
                } else {
                    Modifier.background(
                        Brush.verticalGradient(
                            colors = listOf(
                                bgSecondary.copy(alpha = 0.92f),
                                bgPrimary.copy(alpha = 0.42f),
                                Color(0xFF0A0B12),
                                Color(0xFF06070B)
                            )
                        )
                    )
                }
            )
            .pointerInput(Unit) {
                detectVerticalDragGestures { _, dragAmount ->
                    if (dragAmount > 36f) onCollapse()
                }
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(bottom = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Drag Handle
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .width(40.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.34f))
                    .clickable(onClick = onCollapse)
            )

            // Top Bar: Collapse + Source Pill + Output Route Pill
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                IconButton(onClick = onCollapse) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Collapse",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                SourcePill(
                    source = track.source,
                    extraText = if (uiState.audioEngine.bitPerfectEnabled) "BIT-PERFECT" else null
                )

                Spacer(modifier = Modifier.weight(1f))

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .clickable(onClick = onOpenOutput)
                ) {
                    Icon(
                        imageVector = if (uiState.audioEngine.bitPerfectEnabled) Icons.Rounded.Usb else Icons.Rounded.SpeakerGroup,
                        contentDescription = "Output route",
                        tint = if (uiState.audioEngine.bitPerfectEnabled) AudraAccentCyan else Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Center Stage: Artwork OR Synced Lyrics
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = uiState.showLyricsInPlayer,
                    transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(200)) },
                    label = "playerCenterStage"
                ) { showLyrics ->
                    if (showLyrics) {
                        SyncedLyricsPane(
                            track = track,
                            activeIndex = uiState.activeLyricIndex,
                            isLoading = uiState.isLoadingLyrics,
                            onSeekToSeconds = onSeekSeconds,
                            onRetryLyrics = onRetryLyrics
                        )
                    } else {
                        var artDragX by remember(track.id) { mutableFloatStateOf(0f) }
                        val artOffsetX by animateFloatAsState(
                            targetValue = artDragX.coerceIn(-120f, 120f),
                            animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
                            label = "artSwipeX"
                        )
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 28.dp)
                        ) {
                            AudraArtwork(
                                spec = track.artwork,
                                cornerRadius = 26.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .pointerInput(track.id) {
                                        detectHorizontalDragGestures(
                                            onDragStart = { artDragX = 0f },
                                            onHorizontalDrag = { _, dragAmount -> artDragX += dragAmount },
                                            onDragEnd = {
                                                if (artDragX < -90f) onNext()
                                                else if (artDragX > 90f) onPrevious()
                                                artDragX = 0f
                                            },
                                            onDragCancel = { artDragX = 0f }
                                        )
                                    }
                                    .graphicsLayer {
                                        scaleX = artworkScale
                                        scaleY = artworkScale
                                        translationX = artOffsetX * 0.55f
                                    }
                                    .shadow(
                                        elevation = if (uiState.isPlaying) 36.dp else 14.dp,
                                        shape = RoundedCornerShape(26.dp),
                                        ambientColor = bgPrimary.copy(alpha = 0.7f),
                                        spotColor = bgPrimary.copy(alpha = 0.8f)
                                    )
                            )
                        }
                    }
                }
            }

            // Track Metadata + Favorite & Offline Action Row (compact when in lyrics mode)
            if (!uiState.showLyricsInPlayer) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 26.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = "${track.artist}  •  ${track.album}",
                                style = MaterialTheme.typography.bodyLarge,
                                color = Color.White.copy(alpha = 0.72f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (track.source != AudioSource.LOCAL) {
                            val dlProg = uiState.downloadProgress[track.id]
                            if (dlProg != null) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(44.dp)) {
                                    CircularProgressIndicator(
                                        progress = { dlProg },
                                        color = AudraAccentCyan,
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            } else {
                                IconButton(onClick = onToggleDownload) {
                                    Icon(
                                        imageVector = if (track.isDownloaded) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                                        contentDescription = "Download offline",
                                        tint = if (track.isDownloaded) AudraAccentCyan else Color.White.copy(alpha = 0.78f)
                                    )
                                }
                            }
                        }

                        IconButton(onClick = onAddToPlaylist) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                                contentDescription = "Add to playlist",
                                tint = Color.White.copy(alpha = 0.82f)
                            )
                        }

                        IconButton(onClick = onToggleFavorite) {
                            Icon(
                                imageVector = if (track.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Favorite",
                                tint = if (track.isFavorite) AudraAccentRose else Color.White.copy(alpha = 0.8f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Interactive Quality Badge -> opens Live Signal Pipeline & EQ
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QualityBadge(
                            format = track.format,
                            compact = false,
                            onClick = onOpenAudioEngine
                        )
                        Text(
                            text = uiState.audioEngine.activeOutputDevice.name.substringBefore(" "),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.58f),
                            modifier = Modifier.clickable(onClick = onOpenOutput)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            // Progress Scrubber
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp)
            ) {
                Slider(
                    value = uiState.progress,
                    onValueChange = onSeek,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.White,
                        inactiveTrackColor = Color.White.copy(alpha = 0.22f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp)
                ) {
                    Text(
                        text = formatDuration(uiState.positionSec),
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = Color.White.copy(alpha = 0.72f)
                    )
                    Text(
                        text = "-${formatDuration((track.durationSec - uiState.positionSec).coerceAtLeast(0))}",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = Color.White.copy(alpha = 0.72f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Transport Controls
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
            ) {
                IconButton(onClick = onToggleShuffle) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (uiState.shuffleEnabled) track.artwork.accentColor else Color.White.copy(alpha = 0.62f),
                        modifier = Modifier.size(23.dp)
                    )
                }

                IconButton(
                    onClick = onPrevious,
                    modifier = Modifier.size(52.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Previous",
                        tint = Color.White,
                        modifier = Modifier.size(38.dp)
                    )
                }

                // Sculptural Glass Play/Pause Button
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(72.dp)
                        .shadow(20.dp, CircleShape, spotColor = bgPrimary.copy(alpha = 0.75f))
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable(onClick = onTogglePlayPause)
                ) {
                    if (uiState.isResolvingStream) {
                        CircularProgressIndicator(
                            color = Color.Black,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(30.dp)
                        )
                    } else {
                        Icon(
                            imageVector = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (uiState.isPlaying) "Pause" else "Play",
                            tint = Color.Black,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onNext,
                    modifier = Modifier.size(52.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next",
                        tint = Color.White,
                        modifier = Modifier.size(38.dp)
                    )
                }

                IconButton(onClick = onCycleRepeat) {
                    Icon(
                        imageVector = if (uiState.repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = "Repeat",
                        tint = if (uiState.repeatMode != RepeatMode.OFF) track.artwork.accentColor else Color.White.copy(alpha = 0.62f),
                        modifier = Modifier.size(23.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Bottom Utility Dock: Lyrics • Audio Engine / EQ • Queue • Output/Timer
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(0.75.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(20.dp))
                    .padding(vertical = 8.dp)
            ) {
                PlayerDockAction(
                    icon = Icons.Rounded.Lyrics,
                    label = "Lyrics",
                    active = uiState.showLyricsInPlayer,
                    accent = track.artwork.accentColor,
                    onClick = onToggleLyrics
                )
                PlayerDockAction(
                    icon = Icons.Rounded.Equalizer,
                    label = if (uiState.audioEngine.bitPerfectEnabled) "Bit-Perfect" else "DSP / EQ",
                    active = uiState.audioEngine.bitPerfectEnabled || uiState.audioEngine.eqEnabled,
                    accent = AudraAccentCyan,
                    onClick = onOpenAudioEngine
                )
                PlayerDockAction(
                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                    label = "Queue",
                    active = false,
                    accent = Color.White,
                    onClick = onOpenQueue
                )
                PlayerDockAction(
                    icon = Icons.Rounded.SpeakerGroup,
                    label = "Output",
                    active = uiState.settings.sleepTimerMinutes != null,
                    accent = AudraAccentCyan,
                    onClick = onOpenOutput
                )
            }
        }
    }
}

@Composable
private fun PlayerDockAction(
    icon: ImageVector,
    label: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) accent else Color.White.copy(alpha = 0.72f),
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) accent else Color.White.copy(alpha = 0.65f)
        )
    }
}
