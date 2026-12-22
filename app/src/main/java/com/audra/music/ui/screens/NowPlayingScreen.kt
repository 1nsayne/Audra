package com.audra.music.ui.screens

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlin.math.roundToInt
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.audra.music.data.model.AudioSource
import com.audra.music.data.model.NowPlayingBgStyle
import com.audra.music.data.model.PlayerVisualStyle
import com.audra.music.data.model.ProgressBarStyle
import com.audra.music.data.model.RepeatMode
import com.audra.music.ui.components.AudraArtwork
import com.audra.music.ui.components.MinimalAudioScrubber
import com.audra.music.ui.components.QualityBadge
import com.audra.music.ui.components.RetroCassettePlayer
import com.audra.music.ui.components.SourcePill
import com.audra.music.ui.components.SpinningCdDiscPlayer
import com.audra.music.ui.components.VinylTurntablePlayer
import com.audra.music.ui.components.WaveformPulsePlayer
import com.audra.music.ui.components.WavyAudioScrubber
import com.audra.music.ui.components.formatDuration
import com.audra.music.ui.state.AudraUiState
import com.audra.music.ui.theme.AudraAccentCyan
import com.audra.music.ui.theme.AudraAccentRose
import com.audra.music.ui.theme.LocalAudraLayout
import com.audra.music.ui.theme.LocalAudraPalette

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
    onOpenOutput: () -> Unit,
    onOpenSleepTimer: () -> Unit = {},
    onOpenArtist: (String) -> Unit = {}
) {
    val track = uiState.currentTrack
    val layout = LocalAudraLayout.current
    val themePalette = LocalAudraPalette.current
    val isLight = themePalette.isLight
    val playerBase = themePalette.baseBg
    val playerSurface = themePalette.surfaceBg
    val playerElevated = themePalette.elevatedBg
    val npOnBg = if (isLight) Color(0xFF111114) else Color.White
    val npChipBg = if (isLight) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.12f)
    val npPrimaryPillBg = if (isLight) Color(0xFF111114) else Color.White
    val npPrimaryPillFg = if (isLight) Color.White else Color(0xFF0E0E11)
    val isTightVertical = layout.isShortHeight || layout.useTwoPanePlayer

    val bgPrimary by animateColorAsState(
        targetValue = uiState.settings.appAccentStyle.swatchColor ?: track.artwork.primaryColor,
        animationSpec = tween(700),
        label = "npBgPrimary"
    )
    val bgSecondary by animateColorAsState(
        targetValue = track.artwork.secondaryColor,
        animationSpec = tween(700),
        label = "npBgSecondary"
    )
    val artworkScale by animateFloatAsState(
        targetValue = if (
            uiState.isPlaying ||
            uiState.settings.playerVisualStyle == PlayerVisualStyle.VINYL ||
            uiState.settings.playerVisualStyle == PlayerVisualStyle.CD_DISC ||
            uiState.settings.playerVisualStyle == PlayerVisualStyle.CASSETTE ||
            uiState.settings.playerVisualStyle == PlayerVisualStyle.WAVEFORM
        ) 1.0f else 0.92f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow),
        label = "artScale"
    )

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = Modifier
            .fillMaxSize()
            .background(playerBase)
            .then(
                if (uiState.showLyricsInPlayer) {
                    if (isLight) {
                        Modifier
                            .background(Color(0xFFF6F6F9))
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        bgSecondary.copy(alpha = 0.09f),
                                        Color(0xFFF6F6F9),
                                        playerBase
                                    )
                                )
                            )
                    } else {
                        Modifier
                            .background(playerBase)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        bgSecondary.copy(alpha = 0.42f),
                                        bgPrimary.copy(alpha = 0.14f),
                                        playerSurface,
                                        playerBase
                                    )
                                )
                            )
                    }
                } else if (isLight) {
                    when (uiState.settings.nowPlayingBgStyle) {
                        NowPlayingBgStyle.PURE_DARK -> Modifier.background(playerBase)
                        NowPlayingBgStyle.SUBTLE_TINT -> Modifier.background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    bgSecondary.copy(alpha = 0.12f),
                                    Color(0xFFF6F6F9),
                                    playerBase
                                )
                            )
                        )
                        NowPlayingBgStyle.SPOTLIGHT -> Modifier.background(
                            Brush.radialGradient(
                                colors = listOf(
                                    bgPrimary.copy(alpha = 0.16f),
                                    bgSecondary.copy(alpha = 0.07f),
                                    Color.Transparent
                                )
                            )
                        )
                        NowPlayingBgStyle.AMBIENT_WASH -> Modifier.background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    bgSecondary.copy(alpha = 0.22f),
                                    bgPrimary.copy(alpha = 0.09f),
                                    Color(0xFFF6F6F9),
                                    playerBase
                                )
                            )
                        )
                    }
                } else {
                    when (uiState.settings.nowPlayingBgStyle) {
                        NowPlayingBgStyle.PURE_DARK -> Modifier.background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    playerElevated,
                                    playerBase,
                                    playerBase
                                )
                            )
                        )
                        NowPlayingBgStyle.SUBTLE_TINT -> Modifier.background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    bgSecondary.copy(alpha = 0.42f),
                                    playerSurface,
                                    playerBase
                                )
                            )
                        )
                        NowPlayingBgStyle.SPOTLIGHT -> Modifier.background(
                            Brush.radialGradient(
                                colors = listOf(
                                    bgPrimary.copy(alpha = 0.46f),
                                    bgSecondary.copy(alpha = 0.22f),
                                    Color.Transparent
                                )
                            )
                        )
                        NowPlayingBgStyle.AMBIENT_WASH -> Modifier.background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    bgSecondary.copy(alpha = 0.88f),
                                    bgPrimary.copy(alpha = 0.42f),
                                    playerSurface,
                                    playerBase
                                )
                            )
                        )
                    }
                }
            )
            .pointerInput(uiState.showLyricsInPlayer) {
                detectVerticalDragGestures { _, dragAmount ->
                    if (dragAmount > 36f) {
                        if (uiState.showLyricsInPlayer) onToggleLyrics() else onCollapse()
                    }
                }
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (!layout.useTwoPanePlayer && layout.isTabletOrFoldable) {
                        Modifier.widthIn(max = 560.dp)
                    } else if (layout.useTwoPanePlayer) {
                        Modifier.widthIn(max = 1040.dp)
                    } else Modifier
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(bottom = if (isTightVertical) 8.dp else 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!layout.useTwoPanePlayer) {
                // Drag Handle
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(npOnBg.copy(alpha = if (isLight) 0.22f else 0.34f))
                        .clickable(onClick = onCollapse)
                )
            }

            // Top Bar: Collapse + Source Pill + Sleep Timer & Output Controls
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = if (isTightVertical) 4.dp else 8.dp)
            ) {
                IconButton(
                    onClick = {
                        if (uiState.showLyricsInPlayer) onToggleLyrics() else onCollapse()
                    }
                ) {
                    Icon(
                        imageVector = if (uiState.showLyricsInPlayer) {
                            Icons.AutoMirrored.Rounded.KeyboardArrowLeft
                        } else {
                            Icons.Rounded.KeyboardArrowDown
                        },
                        contentDescription = if (uiState.showLyricsInPlayer) "Back to player" else "Collapse",
                        tint = npOnBg,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp)
                ) {
                    if (uiState.settings.showSourcePillInPlayer) {
                        SourcePill(
                            source = track.source,
                            extraText = if (uiState.audioEngine.bitPerfectEnabled) "BIT-PERFECT" else null
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Sleep Timer Button (expands into sleek live countdown pill when active)
                    val timerActive = uiState.isSleepTimerActive
                    val timerBadgeLabel = formatCompactSleepBadge(
                        remainingSec = uiState.sleepTimerRemainingSec,
                        endOfTrack = uiState.sleepTimerEndOfTrack
                    )
                    if (timerActive && timerBadgeLabel != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier
                                .height(40.dp)
                                .clip(CircleShape)
                                .background(npPrimaryPillBg)
                                .clickable(onClick = onOpenSleepTimer)
                                .padding(horizontal = 12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bedtime,
                                contentDescription = "Sleep timer active",
                                tint = npPrimaryPillFg,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = timerBadgeLabel,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = npPrimaryPillFg,
                                maxLines = 1
                            )
                        }
                    } else {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(npChipBg)
                                .clickable(onClick = onOpenSleepTimer)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bedtime,
                                contentDescription = "Sleep timer",
                                tint = npOnBg,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    // Audio Output Button
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(npChipBg)
                            .clickable(onClick = onOpenOutput)
                    ) {
                        Icon(
                            imageVector = if (uiState.audioEngine.bitPerfectEnabled) Icons.Rounded.Usb else Icons.Rounded.SpeakerGroup,
                            contentDescription = "Output route",
                            tint = npOnBg,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            if (layout.useTwoPanePlayer) {
                // Adaptive 2-Pane Landscape / Foldable / Tablet Player Layout
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center
                    ) {
                        NowPlayingCenterStage(
                            uiState = uiState,
                            bgPrimary = bgPrimary,
                            artworkScale = artworkScale,
                            horizontalArtPadding = 8.dp,
                            onNext = onNext,
                            onPrevious = onPrevious,
                            onSeekSeconds = onSeekSeconds,
                            onRetryLyrics = onRetryLyrics,
                            onBackFromLyrics = onToggleLyrics,
                            onOpenArtist = onOpenArtist
                        )
                    }

                    Column(
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1.1f)
                            .fillMaxHeight()
                    ) {
                        NowPlayingControlsSection(
                            uiState = uiState,
                            bgPrimary = bgPrimary,
                            showFullMetadata = true,
                            isTightVertical = true,
                            horizontalPadding = 4.dp,
                            onTogglePlayPause = onTogglePlayPause,
                            onSeek = onSeek,
                            onNext = onNext,
                            onPrevious = onPrevious,
                            onToggleShuffle = onToggleShuffle,
                            onCycleRepeat = onCycleRepeat,
                            onToggleFavorite = onToggleFavorite,
                            onToggleDownload = onToggleDownload,
                            onAddToPlaylist = onAddToPlaylist,
                            onToggleLyrics = onToggleLyrics,
                            onOpenAudioEngine = onOpenAudioEngine,
                            onOpenQueue = onOpenQueue,
                            onOpenOutput = onOpenOutput,
                            onOpenArtist = onOpenArtist
                        )
                    }
                }
            } else {
                // Portrait Phone / Portrait Tablet Layout (bounded artwork never clips controls)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    NowPlayingCenterStage(
                        uiState = uiState,
                        bgPrimary = bgPrimary,
                        artworkScale = artworkScale,
                        horizontalArtPadding = when {
                            uiState.settings.playerVisualStyle == PlayerVisualStyle.CD_DISC ||
                                uiState.settings.playerVisualStyle == PlayerVisualStyle.WAVEFORM -> 10.dp
                            layout.isCompactWidth -> 20.dp
                            else -> 28.dp
                        },
                        onNext = onNext,
                        onPrevious = onPrevious,
                        onSeekSeconds = onSeekSeconds,
                        onRetryLyrics = onRetryLyrics,
                        onBackFromLyrics = onToggleLyrics,
                        onOpenArtist = onOpenArtist
                    )
                }

                NowPlayingControlsSection(
                    uiState = uiState,
                    bgPrimary = bgPrimary,
                    showFullMetadata = !uiState.showLyricsInPlayer,
                    isTightVertical = layout.isShortHeight,
                    horizontalPadding = if (layout.isCompactWidth) 18.dp else 24.dp,
                    onTogglePlayPause = onTogglePlayPause,
                    onSeek = onSeek,
                    onNext = onNext,
                    onPrevious = onPrevious,
                    onToggleShuffle = onToggleShuffle,
                    onCycleRepeat = onCycleRepeat,
                    onToggleFavorite = onToggleFavorite,
                    onToggleDownload = onToggleDownload,
                    onAddToPlaylist = onAddToPlaylist,
                    onToggleLyrics = onToggleLyrics,
                    onOpenAudioEngine = onOpenAudioEngine,
                    onOpenQueue = onOpenQueue,
                    onOpenOutput = onOpenOutput,
                    onOpenArtist = onOpenArtist
                )
            }
        }
    }
}

@Composable
private fun NowPlayingCenterStage(
    uiState: AudraUiState,
    bgPrimary: Color,
    artworkScale: Float,
    horizontalArtPadding: androidx.compose.ui.unit.Dp,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekSeconds: (Int) -> Unit,
    onRetryLyrics: () -> Unit,
    onBackFromLyrics: () -> Unit = {},
    onOpenArtist: (String) -> Unit = {}
) {
    val track = uiState.currentTrack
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
                onRetryLyrics = onRetryLyrics,
                onBackToPlayer = onBackFromLyrics,
                onOpenArtist = onOpenArtist
            )
        } else {
            var artDragX by remember(track.id) { mutableFloatStateOf(0f) }
            val artOffsetX by animateFloatAsState(
                targetValue = artDragX.coerceIn(-120f, 120f),
                animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
                label = "artSwipeX"
            )
            BoxWithConstraints(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = horizontalArtPadding, vertical = 8.dp)
            ) {
                // Constrain square visualizer to the smaller of width & height so small/short screens never clip!
                val squareSide = minOf(maxWidth, maxHeight).coerceIn(112.dp, 400.dp)
                val swipeMod = Modifier
                    .size(squareSide)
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

                when (uiState.settings.playerVisualStyle) {
                    PlayerVisualStyle.VINYL -> {
                        VinylTurntablePlayer(
                            artwork = track.artwork,
                            isPlaying = uiState.isPlaying,
                            progress = uiState.progress,
                            tonearmMotionEnabled = uiState.settings.vinylTonearmMotion,
                            deckFinish = uiState.settings.vinylDeckFinish,
                            modifier = swipeMod
                        )
                    }

                    PlayerVisualStyle.CD_DISC -> {
                        val wideW = maxWidth.coerceAtMost(460.dp)
                        val wideH = (wideW / 1.18f).coerceIn(160.dp, maxHeight)
                        val cdMod = Modifier
                            .size(width = wideW, height = wideH)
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
                        SpinningCdDiscPlayer(
                            artwork = track.artwork,
                            isPlaying = uiState.isPlaying,
                            trackTitle = track.title,
                            trackArtist = track.artist,
                            progress = uiState.progress,
                            tonearmMotionEnabled = uiState.settings.vinylTonearmMotion,
                            modifier = cdMod
                        )
                    }

                    PlayerVisualStyle.CASSETTE -> {
                        RetroCassettePlayer(
                            artwork = track.artwork,
                            isPlaying = uiState.isPlaying,
                            progress = uiState.progress,
                            accentColor = bgPrimary,
                            modifier = swipeMod
                        )
                    }

                    PlayerVisualStyle.WAVEFORM -> {
                        WaveformPulsePlayer(
                            artwork = track.artwork,
                            isPlaying = uiState.isPlaying,
                            accentColor = bgPrimary,
                            modifier = swipeMod
                        )
                    }

                    PlayerVisualStyle.POSTER -> {
                        AudraArtwork(
                            spec = track.artwork,
                            cornerRadius = 8.dp,
                            showGlassRim = false,
                            modifier = swipeMod.shadow(
                                elevation = if (uiState.isPlaying) 32.dp else 14.dp,
                                shape = RoundedCornerShape(8.dp),
                                ambientColor = bgPrimary.copy(alpha = 0.7f),
                                spotColor = bgPrimary.copy(alpha = 0.8f)
                            )
                        )
                    }

                    PlayerVisualStyle.CLASSIC -> {
                        val cornerRad = if (squareSide < 180.dp) {
                            (uiState.settings.artworkCornerStyle.radiusDp * 0.75f).dp
                        } else {
                            uiState.settings.artworkCornerStyle.radiusDp.dp
                        }
                        AudraArtwork(
                            spec = track.artwork,
                            cornerRadius = cornerRad,
                            modifier = swipeMod.shadow(
                                elevation = if (uiState.isPlaying) 32.dp else 14.dp,
                                shape = RoundedCornerShape(cornerRad),
                                ambientColor = bgPrimary.copy(alpha = 0.7f),
                                spotColor = bgPrimary.copy(alpha = 0.8f)
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NowPlayingControlsSection(
    uiState: AudraUiState,
    bgPrimary: Color,
    showFullMetadata: Boolean,
    isTightVertical: Boolean,
    horizontalPadding: androidx.compose.ui.unit.Dp,
    onTogglePlayPause: () -> Unit,
    onSeek: (Float) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleDownload: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onToggleLyrics: () -> Unit,
    onOpenAudioEngine: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenOutput: () -> Unit,
    onOpenArtist: (String) -> Unit = {}
) {
    val track = uiState.currentTrack
    val layout = LocalAudraLayout.current
    val isLight = LocalAudraPalette.current.isLight
    val npOnBg = if (isLight) Color(0xFF111114) else Color.White
    val npMuted = npOnBg.copy(alpha = if (isLight) 0.62f else 0.72f)
    val npSubtle = npOnBg.copy(alpha = if (isLight) 0.50f else 0.56f)
    val npTrackInactive = if (isLight) Color.Black.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.22f)
    val npPlayBg = if (isLight) Color(0xFF111114) else Color.White
    val npPlayFg = if (isLight) Color.White else Color.Black
    val npDownloadActive = if (isLight) Color(0xFF0284C7) else AudraAccentCyan
    val npDockBg = if (isLight) Color.White.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.08f)
    val npDockBorder = if (isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.14f)
    val playBtnSize = if (isTightVertical) 60.dp else 72.dp
    val playIconSize = if (isTightVertical) 32.dp else 38.dp
    val skipBtnSize = if (isTightVertical) 46.dp else 52.dp
    val skipIconSize = if (isTightVertical) 32.dp else 38.dp

    Column(modifier = Modifier.fillMaxWidth()) {
        // Track Metadata + Favorite & Offline Action Row (compact when in portrait lyrics mode)
        if (showFullMetadata) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPadding)
            ) {
                // Live Current Synced Lyric Line directly above the song title (toggleable in Appearance)
                val inlineLyricText = if (uiState.settings.showInlineLyricsInPlayer && !uiState.showLyricsInPlayer) {
                    uiState.currentLyricText
                } else null

                AnimatedVisibility(
                    visible = !inlineLyricText.isNullOrBlank(),
                    enter = fadeIn(tween(220)) + expandVertically(tween(220)),
                    exit = fadeOut(tween(180)) + shrinkVertically(tween(180))
                ) {
                    val activeLine = inlineLyricText.orEmpty()
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onToggleLyrics)
                            .padding(vertical = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lyrics,
                            contentDescription = "Open full lyrics",
                            tint = npOnBg.copy(alpha = if (isLight) 0.56f else 0.62f),
                            modifier = Modifier.size(14.dp)
                        )
                        AnimatedContent(
                            targetState = activeLine,
                            transitionSpec = {
                                (fadeIn(tween(240)) + slideInVertically(tween(240)) { it / 3 }) togetherWith
                                    (fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 3 })
                            },
                            label = "inlineCurrentLyric",
                            modifier = Modifier.weight(1f)
                        ) { line ->
                            Text(
                                text = line,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = if (isTightVertical) 13.sp else 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    fontStyle = FontStyle.Italic
                                ),
                                color = npOnBg.copy(alpha = if (isLight) 0.74f else 0.80f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.basicMarquee(
                                    iterations = Int.MAX_VALUE,
                                    repeatDelayMillis = 1800
                                )
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = track.title,
                        style = (if (layout.isCompactWidth || isTightVertical) {
                            MaterialTheme.typography.headlineSmall
                        } else {
                            MaterialTheme.typography.headlineMedium
                        }).copy(
                            fontSize = if (layout.isCompactWidth || isTightVertical) 23.sp else 27.sp,
                            lineHeight = if (layout.isCompactWidth || isTightVertical) 28.sp else 33.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.5).sp
                        ),
                        color = npOnBg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .basicMarquee(
                                iterations = Int.MAX_VALUE,
                                repeatDelayMillis = 2500
                            )
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    val actionBtnSize = if (layout.isCompactWidth) 36.dp else 40.dp

                    if (track.source != AudioSource.LOCAL) {
                        val dlProg = uiState.downloadProgress[track.id]
                        if (dlProg != null) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(actionBtnSize)) {
                                CircularProgressIndicator(
                                    progress = { dlProg },
                                    color = npDownloadActive,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        } else {
                            IconButton(
                                onClick = onToggleDownload,
                                modifier = Modifier.size(actionBtnSize)
                            ) {
                                Icon(
                                    imageVector = if (track.isDownloaded) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                                    contentDescription = "Download offline",
                                    tint = if (track.isDownloaded) npDownloadActive else npOnBg.copy(alpha = 0.78f)
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = onAddToPlaylist,
                        modifier = Modifier.size(actionBtnSize)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                            contentDescription = "Add to playlist",
                            tint = npOnBg.copy(alpha = 0.82f)
                        )
                    }

                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.size(actionBtnSize)
                    ) {
                        Icon(
                            imageVector = if (track.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Favorite",
                            tint = if (track.isFavorite) AudraAccentRose else npOnBg.copy(alpha = 0.8f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                val hasAlbumSubtitle = track.album.isNotBlank() &&
                    !track.album.equals("YouTube Music", ignoreCase = true) &&
                    !track.album.equals("Radio Mix", ignoreCase = true)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = track.artist,
                        style = (if (isTightVertical) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge).copy(
                            fontWeight = FontWeight.Medium
                        ),
                        color = npOnBg.copy(alpha = if (isLight) 0.78f else 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onOpenArtist(track.artist) }
                            .padding(vertical = 1.dp)
                    )
                    if (hasAlbumSubtitle) {
                        Text(
                            text = "  •  ${track.album}",
                            style = if (isTightVertical) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
                            color = npSubtle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                }

                // Interactive Quality Badge (Hi-Fi · OPUS 160 KBPS) — controlled by Appearance toggle!
                if (uiState.settings.showBitrateBadges) {
                    Spacer(modifier = Modifier.height(if (isTightVertical) 6.dp else 10.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QualityBadge(
                            format = track.format,
                            compact = isTightVertical,
                            onClick = onOpenAudioEngine
                        )
                        Text(
                            text = uiState.audioEngine.activeOutputDevice.compactPillLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = npSubtle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable(onClick = onOpenOutput)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(if (isTightVertical) 6.dp else 14.dp))
        }

        // Progress Scrubber (Smooth / Animated Wavy / Thin Minimal)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = (horizontalPadding - 2.dp).coerceAtLeast(12.dp))
        ) {
            when (uiState.settings.progressBarStyle) {
                ProgressBarStyle.WAVY -> {
                    WavyAudioScrubber(
                        progress = uiState.progress,
                        isPlaying = uiState.isPlaying,
                        activeColor = npOnBg,
                        inactiveColor = npTrackInactive,
                        onSeek = onSeek
                    )
                }

                ProgressBarStyle.MINIMAL -> {
                    MinimalAudioScrubber(
                        progress = uiState.progress,
                        activeColor = npOnBg,
                        inactiveColor = npTrackInactive,
                        onSeek = onSeek
                    )
                }

                ProgressBarStyle.SMOOTH -> {
                    Slider(
                        value = uiState.progress,
                        onValueChange = onSeek,
                        colors = SliderDefaults.colors(
                            thumbColor = npOnBg,
                            activeTrackColor = npOnBg,
                            inactiveTrackColor = npTrackInactive
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
            ) {
                Text(
                    text = formatDuration(uiState.positionSec),
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = npMuted
                )
                Text(
                    text = formatDuration(track.durationSec.coerceAtLeast(0)),
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = npMuted
                )
            }
        }

        Spacer(modifier = Modifier.height(if (isTightVertical) 4.dp else 10.dp))

        // Transport Controls (Shuffle + Repeat labels appear ONLY here in Now Playing, not in notification or MiniPlayer)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = (horizontalPadding - 8.dp).coerceAtLeast(6.dp))
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .widthIn(min = 58.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onToggleShuffle)
                    .padding(horizontal = 4.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = if (uiState.shuffleEnabled) "Shuffle on" else "Shuffle",
                    tint = if (uiState.shuffleEnabled) npOnBg else npSubtle,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = if (uiState.shuffleEnabled) "Shuffle on" else "Shuffle",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = if (uiState.shuffleEnabled) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = if (uiState.shuffleEnabled) npOnBg else npSubtle,
                    maxLines = 1
                )
            }

            IconButton(
                onClick = onPrevious,
                modifier = Modifier.size(skipBtnSize)
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous",
                    tint = npOnBg,
                    modifier = Modifier.size(skipIconSize)
                )
            }

            // Sculptural Play/Pause Button
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(playBtnSize)
                    .shadow(
                        elevation = if (isLight) 10.dp else 20.dp,
                        shape = CircleShape,
                        spotColor = if (isLight) Color.Black.copy(alpha = 0.22f) else bgPrimary.copy(alpha = 0.75f)
                    )
                    .clip(CircleShape)
                    .background(npPlayBg)
                    .clickable(onClick = onTogglePlayPause)
            ) {
                if (uiState.isResolvingStream) {
                    CircularProgressIndicator(
                        color = npPlayFg,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(if (isTightVertical) 24.dp else 30.dp)
                    )
                } else {
                    Icon(
                        imageVector = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (uiState.isPlaying) "Pause" else "Play",
                        tint = npPlayFg,
                        modifier = Modifier.size(playIconSize)
                    )
                }
            }

            IconButton(
                onClick = onNext,
                modifier = Modifier.size(skipBtnSize)
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Next",
                    tint = npOnBg,
                    modifier = Modifier.size(skipIconSize)
                )
            }

            val repeatActive = uiState.repeatMode != RepeatMode.OFF
            val repeatLabel = when (uiState.repeatMode) {
                RepeatMode.OFF -> "Repeat"
                RepeatMode.ALL -> "Repeat all"
                RepeatMode.ONE -> "Repeat one"
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .widthIn(min = 58.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onCycleRepeat)
                    .padding(horizontal = 4.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = if (uiState.repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    contentDescription = repeatLabel,
                    tint = if (repeatActive) npOnBg else npSubtle,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = repeatLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = if (repeatActive) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = if (repeatActive) npOnBg else npSubtle,
                    maxLines = 1
                )
            }
        }

        Spacer(modifier = Modifier.height(if (isTightVertical) 8.dp else 14.dp))

        // Live In-App Media Volume Controller (protects physical hardware volume buttons!)
        val context = LocalContext.current
        val haptic = LocalHapticFeedback.current
        val audioManager = remember(context) {
            context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        }
        val maxVol = remember(audioManager) {
            audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        }
        var currentVol by remember(audioManager) {
            mutableIntStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, maxVol))
        }
        var lastNonZeroVol by remember {
            mutableIntStateOf(currentVol.takeIf { it > 0 } ?: (maxVol / 2).coerceAtLeast(1))
        }
        var showVolumePanel by remember { mutableStateOf(false) }

        DisposableEffect(audioManager) {
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    val v = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, maxVol)
                    currentVol = v
                    if (v > 0) lastNonZeroVol = v
                }
            }
            val filter = IntentFilter("android.media.VOLUME_CHANGED_ACTION")
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
                } else {
                    @Suppress("DEPRECATION")
                    context.registerReceiver(receiver, filter)
                }
            }
            onDispose {
                runCatching { context.unregisterReceiver(receiver) }
            }
        }

        fun setMediaVolume(target: Int, withHaptic: Boolean = false) {
            val clamped = target.coerceIn(0, maxVol)
            if (clamped != currentVol) {
                currentVol = clamped
                if (clamped > 0) lastNonZeroVol = clamped
                runCatching {
                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, clamped, 0)
                }
                if (withHaptic) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
            }
        }

        val volumePct = ((currentVol.toFloat() / maxVol.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
        val volumeIcon = when {
            currentVol == 0 -> Icons.AutoMirrored.Rounded.VolumeOff
            volumePct <= 45 -> Icons.AutoMirrored.Rounded.VolumeDown
            else -> Icons.AutoMirrored.Rounded.VolumeUp
        }

        AnimatedVisibility(
            visible = showVolumePanel,
            enter = fadeIn(tween(180)) + expandVertically(tween(200)),
            exit = fadeOut(tween(150)) + shrinkVertically(tween(180))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPadding)
                    .padding(bottom = 10.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(npDockBg)
                    .border(0.75.dp, npDockBorder, RoundedCornerShape(18.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                if (currentVol > 0) setMediaVolume(0, withHaptic = true)
                                else setMediaVolume(lastNonZeroVol.coerceAtLeast(1), withHaptic = true)
                            }
                            .padding(horizontal = 2.dp, vertical = 2.dp)
                    ) {
                        Icon(
                            imageVector = volumeIcon,
                            contentDescription = if (currentVol == 0) "Unmute" else "Mute",
                            tint = npOnBg,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (currentVol == 0) "Muted · Tap to unmute" else "Volume · $volumePct%",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = npOnBg
                        )
                    }
                    Text(
                        text = uiState.audioEngine.activeOutputDevice.compactPillLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = npSubtle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(npOnBg.copy(alpha = if (isLight) 0.08f else 0.12f))
                            .clickable { setMediaVolume(currentVol - 1, withHaptic = true) }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = "Volume down",
                            tint = npOnBg,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Slider(
                        value = currentVol.toFloat(),
                        onValueChange = { raw ->
                            setMediaVolume(raw.roundToInt(), withHaptic = true)
                        },
                        valueRange = 0f..maxVol.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = npOnBg,
                            activeTrackColor = npOnBg,
                            inactiveTrackColor = npTrackInactive
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(32.dp)
                    )

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(npOnBg.copy(alpha = if (isLight) 0.08f else 0.12f))
                            .clickable { setMediaVolume(currentVol + 1, withHaptic = true) }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Volume up",
                            tint = npOnBg,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Bottom Utility Dock: Volume • Audio Engine / EQ • Queue • Output
        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPadding)
                .clip(RoundedCornerShape(20.dp))
                .background(npDockBg)
                .border(0.75.dp, npDockBorder, RoundedCornerShape(20.dp))
                .padding(vertical = if (isTightVertical) 6.dp else 8.dp)
        ) {
            PlayerDockAction(
                icon = volumeIcon,
                label = if (currentVol == 0) "Muted" else "Volume",
                active = showVolumePanel,
                accent = npOnBg,
                inactiveColor = npOnBg.copy(alpha = if (isLight) 0.58f else 0.72f),
                compact = layout.isCompactWidth,
                onClick = { showVolumePanel = !showVolumePanel }
            )
            PlayerDockAction(
                icon = Icons.Rounded.Equalizer,
                label = if (uiState.audioEngine.bitPerfectEnabled) "Bit-Perfect" else "DSP / EQ",
                active = false,
                accent = npOnBg,
                inactiveColor = npOnBg.copy(alpha = if (isLight) 0.58f else 0.72f),
                compact = layout.isCompactWidth,
                onClick = onOpenAudioEngine
            )
            PlayerDockAction(
                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                label = "Queue",
                active = false,
                accent = npOnBg,
                inactiveColor = npOnBg.copy(alpha = if (isLight) 0.58f else 0.72f),
                compact = layout.isCompactWidth,
                onClick = onOpenQueue
            )
            PlayerDockAction(
                icon = Icons.Rounded.SpeakerGroup,
                label = "Output",
                active = false,
                accent = npOnBg,
                inactiveColor = npOnBg.copy(alpha = if (isLight) 0.58f else 0.72f),
                compact = layout.isCompactWidth,
                onClick = onOpenOutput
            )
        }
    }
}

private fun formatCompactSleepBadge(remainingSec: Int?, endOfTrack: Boolean): String? {
    if (endOfTrack) return "End"
    val sec = remainingSec ?: return null
    val clamped = sec.coerceAtLeast(0)
    val hours = clamped / 3600
    val mins = (clamped % 3600) / 60
    val remSec = clamped % 60
    return if (hours > 0) {
        String.format(java.util.Locale.US, "%dh %02dm", hours, mins)
    } else {
        String.format(java.util.Locale.US, "%d:%02d", mins, remSec)
    }
}

@Composable
private fun PlayerDockAction(
    icon: ImageVector,
    label: String,
    active: Boolean,
    accent: Color,
    inactiveColor: Color = Color.White.copy(alpha = 0.72f),
    compact: Boolean = false,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = if (compact) 8.dp else 12.dp, vertical = 4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) accent else inactiveColor,
            modifier = Modifier.size(if (compact) 20.dp else 22.dp)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = if (active) accent else inactiveColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
