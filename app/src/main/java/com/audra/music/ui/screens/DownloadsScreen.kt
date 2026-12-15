package com.audra.music.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.audra.music.data.model.AudioSource
import com.audra.music.data.model.Track
import com.audra.music.ui.components.AnimatedEqualizerBars
import com.audra.music.ui.components.AudraArtwork
import com.audra.music.ui.components.AudraBackButton
import com.audra.music.ui.components.formatDuration
import com.audra.music.ui.state.AudraUiState
import com.audra.music.ui.theme.LocalAudraPalette

@Composable
fun DownloadsScreen(
    uiState: AudraUiState,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onPlayTrack: (Track, List<Track>, String) -> Unit,
    onPlayAll: (List<Track>, Boolean) -> Unit,
    onRemoveDownload: (Track) -> Unit,
    onTrackMore: (Track) -> Unit,
    onRescanDownloads: () -> Unit,
    onRequestPermission: () -> Unit
) {
    val palette = LocalAudraPalette.current
    val isLight = palette.isLight
    val bgColor = palette.baseBg
    val cardBg = palette.surfaceBg
    val pillBg = palette.chipBg
    val textPrimary = palette.textPrimary
    val textSecondary = palette.textSecondary
    val dividerColor = palette.dividerColor
    val primaryBtnBg = if (isLight) Color(0xFF111114) else Color.White
    val primaryBtnFg = if (isLight) Color.White else Color(0xFF0E0E11)

    val downloadedTracks = uiState.downloadedTracks
    var trackPendingDelete by remember { mutableStateOf<Track?>(null) }

    trackPendingDelete?.let { pending ->
        AlertDialog(
            onDismissRequest = { trackPendingDelete = null },
            containerColor = palette.elevatedBg,
            titleContentColor = textPrimary,
            textContentColor = textSecondary,
            shape = RoundedCornerShape(22.dp),
            title = {
                Text(
                    text = "Delete downloaded song?",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Text(
                    text = "Remove \"${pending.title}\" from Music/Audra and offline storage?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = textSecondary
                )
            },
            dismissButton = {
                TextButton(onClick = { trackPendingDelete = null }) {
                    Text("Cancel", color = textSecondary)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        trackPendingDelete = null
                        onRemoveDownload(pending)
                    }
                ) {
                    Text(
                        text = "Delete",
                        color = if (isLight) Color(0xFFDC2626) else Color(0xFFFF6B7A),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        )
    }

    val spinTransition = rememberInfiniteTransition(label = "downloadsRescanSpin")
    val spinAngle by spinTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rescanDeg"
    )

    val activeDownloadItems = remember(uiState.downloadProgress, uiState.activeDownloadTracks, uiState.tracks) {
        uiState.downloadProgress.entries.map { (trackId, progress) ->
            val track = uiState.activeDownloadTracks[trackId]
                ?: uiState.tracks.find { it.id == trackId }
                ?: if (uiState.currentTrack.id == trackId) uiState.currentTrack else null
            Triple(trackId, track, progress)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 10.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Header
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AudraBackButton(onClick = onBack)

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .height(40.dp)
                            .clip(CircleShape)
                            .background(cardBg)
                            .border(0.75.dp, palette.borderColor, CircleShape)
                            .clickable(enabled = !uiState.isScanningLocal, onClick = onRescanDownloads)
                            .padding(horizontal = 14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Rescan downloads & device audio",
                            tint = textPrimary,
                            modifier = Modifier
                                .size(18.dp)
                                .rotate(if (uiState.isScanningLocal) spinAngle else 0f)
                        )
                        Text(
                            text = if (uiState.isScanningLocal) "Rescanning..." else "Rescan",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = textPrimary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Downloads",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.7).sp
                    ),
                    color = textPrimary
                )

                Spacer(modifier = Modifier.height(4.dp))

                val countLabel = if (downloadedTracks.size == 1) "1 song" else "${downloadedTracks.size} songs"
                Text(
                    text = "Saved to Music/Audra · $countLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = textSecondary
                )
            }
        }

        // Storage Permission Banner (shown if Music & Audio permission hasn't been granted yet)
        if (!uiState.hasAudioPermission) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(cardBg)
                        .border(0.75.dp, palette.borderColor, RoundedCornerShape(18.dp))
                        .clickable(onClick = onRequestPermission)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(pillBg)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            tint = textPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Allow Music & Audio access",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = textPrimary
                        )
                        Text(
                            text = "Needed to save downloaded songs to Music/Audra",
                            style = MaterialTheme.typography.bodySmall,
                            color = textSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(primaryBtnBg)
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = "Allow",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = primaryBtnFg
                        )
                    }
                }
            }
        }

        // Downloading Now Section (only shown while songs are actively downloading)
        item {
            AnimatedVisibility(
                visible = activeDownloadItems.isNotEmpty(),
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Text(
                        text = "DOWNLOADING NOW (${activeDownloadItems.size})",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.8.sp
                        ),
                        color = textSecondary,
                        modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(cardBg)
                    ) {
                        activeDownloadItems.forEachIndexed { idx, (_, track, progress) ->
                            val pct = (progress.coerceIn(0f, 1f) * 100).toInt()
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                            ) {
                                if (track != null) {
                                    AudraArtwork(
                                        spec = track.artwork,
                                        modifier = Modifier.size(46.dp),
                                        cornerRadius = 10.dp
                                    )
                                } else {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(pillBg)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CloudDownload,
                                            contentDescription = null,
                                            tint = textPrimary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = track?.title ?: "Downloading track...",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "$pct%",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = textPrimary
                                        )
                                    }
                                    if (!track?.artist.isNullOrBlank()) {
                                        Text(
                                            text = track?.artist.orEmpty(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(7.dp))
                                    LinearProgressIndicator(
                                        progress = { progress.coerceIn(0.02f, 1f) },
                                        color = textPrimary,
                                        trackColor = textPrimary.copy(alpha = 0.14f),
                                        strokeCap = StrokeCap.Round,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(3.5.dp)
                                            .clip(CircleShape)
                                    )
                                }
                            }
                            if (idx < activeDownloadItems.lastIndex) {
                                HorizontalDivider(
                                    color = dividerColor,
                                    thickness = 0.6.dp,
                                    modifier = Modifier.padding(start = 72.dp, end = 14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Play & Shuffle Action Row
        if (downloadedTracks.isNotEmpty()) {
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clip(CircleShape)
                            .background(primaryBtnBg)
                            .clickable { onPlayAll(downloadedTracks, false) }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = primaryBtnFg,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Play",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = primaryBtnFg
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clip(CircleShape)
                            .background(cardBg)
                            .border(0.75.dp, palette.borderColor, CircleShape)
                            .clickable { onPlayAll(downloadedTracks, true) }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = null,
                            tint = textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Shuffle",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = textPrimary
                        )
                    }
                }
            }

            // Downloaded Tracks List
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Text(
                        text = "DOWNLOADED MUSIC",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.8.sp
                        ),
                        color = textSecondary,
                        modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(cardBg)
                            .border(0.75.dp, palette.borderColor, RoundedCornerShape(18.dp))
                    ) {
                        downloadedTracks.forEachIndexed { idx, track ->
                            val isActive = uiState.hasActiveTrack && uiState.currentTrack.id == track.id
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onPlayTrack(track, downloadedTracks, "Downloads")
                                    }
                                    .padding(start = 14.dp, end = 6.dp, top = 11.dp, bottom = 11.dp)
                            ) {
                                Box(modifier = Modifier.size(48.dp)) {
                                    AudraArtwork(
                                        spec = track.artwork,
                                        modifier = Modifier.size(48.dp),
                                        cornerRadius = 10.dp
                                    )
                                    if (isActive) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .matchParentSize()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(Color.Black.copy(alpha = 0.48f))
                                        ) {
                                            AnimatedEqualizerBars(
                                                isPlaying = uiState.isPlaying,
                                                color = Color.White,
                                                maxHeight = 16.dp
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.title,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    val sub = buildString {
                                        append(track.artist)
                                        if (uiState.settings.showBitrateBadges && track.format.compactSpec.isNotBlank()) {
                                            append(" · ")
                                            append(track.format.compactSpec)
                                        }
                                        if (track.lyrics.isNotEmpty()) {
                                            append(" · Lyrics")
                                        }
                                    }
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (track.durationSec > 0) {
                                    Text(
                                        text = formatDuration(track.durationSec),
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = textSecondary,
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    )
                                }

                                IconButton(
                                    onClick = { trackPendingDelete = track },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Remove download",
                                        tint = textSecondary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.width(4.dp))

                                IconButton(
                                    onClick = { onTrackMore(track) },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MoreVert,
                                        contentDescription = "More options",
                                        tint = textSecondary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }

                            if (idx < downloadedTracks.lastIndex) {
                                HorizontalDivider(
                                    color = dividerColor,
                                    thickness = 0.6.dp,
                                    modifier = Modifier.padding(start = 74.dp, end = 14.dp)
                                )
                            }
                        }
                    }
                }
            }
        } else if (activeDownloadItems.isEmpty()) {
            // Clean Empty State
            item {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 28.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(cardBg)
                        .border(0.75.dp, palette.borderColor, RoundedCornerShape(20.dp))
                        .padding(horizontal = 24.dp, vertical = 32.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(pillBg)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudDownload,
                            contentDescription = null,
                            tint = textPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "No downloaded music yet",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = textPrimary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Tap the download button on any song to save it directly into Music/Audra on your phone for offline listening.",
                        style = MaterialTheme.typography.bodySmall,
                        color = textSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
fun DownloadPermissionDialog(
    track: Track,
    onDismiss: () -> Unit,
    onAllow: () -> Unit
) {
    val palette = LocalAudraPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceBg,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        shape = RoundedCornerShape(22.dp),
        icon = {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(palette.chipBg)
            ) {
                Icon(
                    imageVector = Icons.Rounded.FolderOpen,
                    contentDescription = null,
                    tint = palette.textPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
        },
        title = {
            Text(
                text = "Allow Music & Audio access",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                textAlign = TextAlign.Center
            )
        },
        text = {
            Text(
                text = "To download \"${track.title}\" and save it to your phone's Music/Audra folder, Audra needs permission to access Music & Audio files.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Not now", color = palette.textSecondary)
            }
        },
        confirmButton = {
            TextButton(onClick = onAllow) {
                Text(
                    text = "Allow",
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    )
}
