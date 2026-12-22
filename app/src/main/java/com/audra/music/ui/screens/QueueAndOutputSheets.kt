package com.audra.music.ui.screens

import android.content.Intent
import android.provider.Settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.audra.music.data.model.AudioFormatInfo
import com.audra.music.data.model.DetectedAudioDevice
import com.audra.music.data.model.MusicCollection
import com.audra.music.data.model.OutputDeviceKind
import com.audra.music.data.model.Track
import com.audra.music.ui.components.AnimatedEqualizerBars
import com.audra.music.ui.components.AudraArtwork
import com.audra.music.ui.components.QualityBadge
import com.audra.music.ui.state.AudraUiState
import com.audra.music.ui.theme.AudraAccentCyan
import com.audra.music.ui.theme.AudraSurface
import com.audra.music.ui.theme.AudraSurfaceElevated
import com.audra.music.ui.theme.AudraTextPrimary
import com.audra.music.ui.theme.AudraTextSecondary
import com.audra.music.ui.theme.AudraTextTertiary
import com.audra.music.ui.theme.LocalAudraLayout
import com.audra.music.ui.theme.LocalAudraPalette

@Composable
fun QueueBottomSheet(
    uiState: AudraUiState,
    onDismiss: () -> Unit,
    onTogglePlayPause: () -> Unit = {},
    onPlayFromUserQueue: (Int) -> Unit,
    onPlayFromContextQueue: (Int) -> Unit,
    onRemoveUserQueue: (Int) -> Unit,
    onMoveUserQueue: (Int, Int) -> Unit,
    onClearUserQueue: () -> Unit,
    onRemoveContextQueue: (Int) -> Unit,
    onMoveContextQueue: (Int, Int) -> Unit,
    onLoadRelated: () -> Unit = {},
    onPlayRelatedTrack: (Track, List<Track>, String) -> Unit = { _, _, _ -> },
    onAddRelatedToQueue: (Track) -> Unit = {},
    onRelatedTrackMore: (Track) -> Unit = {},
    onOpenRecommendedPlaylist: (MusicCollection) -> Unit = {}
) {
    val upcomingCount = uiState.userQueue.size + uiState.contextQueue.size
    val density = LocalDensity.current
    val itemSpacingPx = with(density) { 6.dp.toPx() }
    val defaultRowHeightPx = with(density) { 64.dp.toPx() }
    val palette = LocalAudraPalette.current

    // 0 = Up Next, 1 = Related
    var selectedTab by remember { mutableIntStateOf(0) }

    // Automatically load Related content whenever user opens the Related tab or song changes while viewing it
    LaunchedEffect(selectedTab, uiState.currentTrack.id) {
        if (selectedTab == 1 && uiState.hasActiveTrack) {
            onLoadRelated()
        }
    }

    // Active drag state across both Up Next sections
    var draggingKey by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    // Build stable position-independent keys so dragging an item never cancels its pointerInput gesture
    val userQueueKeys = remember(uiState.userQueue) {
        val counts = mutableMapOf<String, Int>()
        uiState.userQueue.map { t ->
            val n = counts.getOrDefault(t.id, 0)
            counts[t.id] = n + 1
            "uq_${t.id}_$n"
        }
    }
    val contextQueueKeys = remember(uiState.contextQueue) {
        val counts = mutableMapOf<String, Int>()
        uiState.contextQueue.map { t ->
            val n = counts.getOrDefault(t.id, 0)
            counts[t.id] = n + 1
            "cq_${t.id}_$n"
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.baseBg)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Full-Screen Header: Close + Compact Now Playing strip + Play/Pause
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(PlayerSheetCardBg)
                        .border(0.75.dp, palette.borderColor, CircleShape)
                        .clickable(onClick = onDismiss)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Close Queue",
                        tint = PlayerSheetTextPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                if (uiState.hasActiveTrack) {
                    AudraArtwork(
                        spec = uiState.currentTrack.artwork,
                        modifier = Modifier.size(40.dp),
                        cornerRadius = 9.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = uiState.currentTrack.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = PlayerSheetTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = uiState.currentTrack.artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = PlayerSheetMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(PlayerSheetPrimaryBtnBg)
                            .clickable(onClick = onTogglePlayPause)
                    ) {
                        Icon(
                            imageVector = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (uiState.isPlaying) "Pause" else "Play",
                            tint = PlayerSheetPrimaryBtnFg,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                } else {
                    Text(
                        text = "Queue",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = PlayerSheetTextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Segmented Tab Bar: Up Next | Related
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .clip(CircleShape)
                    .background(PlayerSheetCardBg)
                    .border(0.75.dp, palette.borderColor, CircleShape)
                    .padding(4.dp)
            ) {
                val tabs = listOf(
                    if (upcomingCount > 0) "Up Next ($upcomingCount)" else "Up Next",
                    "Related"
                )
                tabs.forEachIndexed { idx, label ->
                    val isSelected = selectedTab == idx
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) PlayerSheetPrimaryBtnBg else Color.Transparent)
                            .clickable { selectedTab = idx }
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (isSelected) PlayerSheetPrimaryBtnFg else PlayerSheetMuted,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            if (selectedTab == 0) {
                // TAB 0: FULL-SCREEN UP NEXT QUEUE
                LazyColumn(
                    userScrollEnabled = draggingKey == null,
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    // 1. NOW PLAYING
                    if (uiState.hasActiveTrack) {
                        item(key = "hdr_now") {
                            Text(
                                text = "NOW PLAYING",
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                                color = AudraTextTertiary,
                                modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 4.dp)
                            )
                        }
                        item(key = "now_playing_${uiState.currentTrack.id}") {
                            QueueTrackCard(
                                track = uiState.currentTrack,
                                stableKey = "now_playing_${uiState.currentTrack.id}",
                                index = 0,
                                listSize = 1,
                                isCurrent = true,
                                isPlaying = uiState.isPlaying,
                                showQualityBadge = uiState.settings.showBitrateBadges,
                                isDragging = false,
                                dragOffsetY = 0f,
                                itemSpacingPx = itemSpacingPx,
                                defaultRowHeightPx = defaultRowHeightPx,
                                onClick = {},
                                onDragStart = null,
                                onDragDelta = null,
                                onDragEnd = null,
                                onMove = null,
                                onRemove = null
                            )
                        }
                    }

                    // 2. NEXT IN QUEUE (manually added via Play Next / Add to Queue — drag handle to reorder)
                    if (uiState.userQueue.isNotEmpty()) {
                        item(key = "hdr_user_queue") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 4.dp, top = 14.dp, bottom = 4.dp)
                            ) {
                                Text(
                                    text = "NEXT IN QUEUE (${uiState.userQueue.size})",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 0.8.sp
                                    ),
                                    color = PlayerSheetTextPrimary
                                )
                                Text(
                                    text = "Clear queue",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PlayerSheetMuted,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(PlayerSheetPillBg)
                                        .clickable(onClick = onClearUserQueue)
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        itemsIndexed(
                            items = uiState.userQueue,
                            key = { idx, _ -> userQueueKeys[idx] }
                        ) { idx, track ->
                            val itemKey = userQueueKeys[idx]
                            val isDragged = draggingKey == itemKey
                            QueueTrackCard(
                                track = track,
                                stableKey = itemKey,
                                index = idx,
                                listSize = uiState.userQueue.size,
                                isCurrent = false,
                                isPlaying = false,
                                showQualityBadge = uiState.settings.showBitrateBadges,
                                isDragging = isDragged,
                                dragOffsetY = if (isDragged) dragOffsetY else 0f,
                                itemSpacingPx = itemSpacingPx,
                                defaultRowHeightPx = defaultRowHeightPx,
                                onClick = { onPlayFromUserQueue(idx) },
                                onDragStart = {
                                    draggingKey = itemKey
                                    dragOffsetY = 0f
                                },
                                onDragDelta = { delta -> dragOffsetY += delta },
                                onDragEnd = {
                                    draggingKey = null
                                    dragOffsetY = 0f
                                },
                                onMove = { from, to, offsetAdjust ->
                                    onMoveUserQueue(from, to)
                                    dragOffsetY += offsetAdjust
                                },
                                onRemove = { onRemoveUserQueue(idx) },
                                modifier = if (isDragged) Modifier else Modifier.animateItem()
                            )
                        }
                    }

                    // 3. NEXT FROM: <Playlist / Radio / Album> — removing excludes & auto-recommends a fresh song!
                    if (uiState.contextQueue.isNotEmpty()) {
                        item(key = "hdr_context_queue") {
                            Text(
                                text = "NEXT FROM: ${uiState.queueSourceLabel.uppercase()}",
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                                color = AudraTextTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(start = 4.dp, top = 14.dp, bottom = 4.dp)
                            )
                        }
                        itemsIndexed(
                            items = uiState.contextQueue,
                            key = { idx, _ -> contextQueueKeys[idx] }
                        ) { idx, track ->
                            val itemKey = contextQueueKeys[idx]
                            val isDragged = draggingKey == itemKey
                            QueueTrackCard(
                                track = track,
                                stableKey = itemKey,
                                index = idx,
                                listSize = uiState.contextQueue.size,
                                isCurrent = false,
                                isPlaying = false,
                                showQualityBadge = uiState.settings.showBitrateBadges,
                                isDragging = isDragged,
                                dragOffsetY = if (isDragged) dragOffsetY else 0f,
                                itemSpacingPx = itemSpacingPx,
                                defaultRowHeightPx = defaultRowHeightPx,
                                onClick = { onPlayFromContextQueue(idx) },
                                onDragStart = {
                                    draggingKey = itemKey
                                    dragOffsetY = 0f
                                },
                                onDragDelta = { delta -> dragOffsetY += delta },
                                onDragEnd = {
                                    draggingKey = null
                                    dragOffsetY = 0f
                                },
                                onMove = { from, to, offsetAdjust ->
                                    onMoveContextQueue(from, to)
                                    dragOffsetY += offsetAdjust
                                },
                                onRemove = { onRemoveContextQueue(idx) },
                                modifier = if (isDragged) Modifier else Modifier.animateItem()
                            )
                        }
                    }

                    if (!uiState.hasActiveTrack && uiState.userQueue.isEmpty() && uiState.contextQueue.isEmpty()) {
                        item(key = "empty_queue") {
                            Text(
                                text = "Your queue is empty. Play a song or tap ⋮ → Play next / Add to queue.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = AudraTextSecondary,
                                modifier = Modifier.padding(vertical = 32.dp, horizontal = 8.dp)
                            )
                        }
                    }
                }
            } else {
                // TAB 1: RELATED (Related Music, Music you might like, Recommended Playlists, Other performances)
                val related = uiState.relatedContent
                if (related.isLoading) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                color = PlayerSheetTextPrimary,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = "Finding related music…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = PlayerSheetMuted
                            )
                        }
                    }
                } else if (related.isEmpty) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 28.dp)
                    ) {
                        Text(
                            text = if (uiState.settings.localOnlyMode) {
                                "Turn off Local-Only Mode in Settings to browse Related Music, Recommended Playlists, and Other Performances."
                            } else {
                                "Play a song while online to discover Related Music, Playlists, and Other Performances."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = PlayerSheetMuted
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(top = 6.dp, bottom = 30.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        // 1. RELATED MUSIC
                        if (related.relatedMusic.isNotEmpty()) {
                            item(key = "rel_music_section") {
                                RelatedTrackSection(
                                    heading = "RELATED MUSIC",
                                    tracks = related.relatedMusic,
                                    currentTrackId = uiState.currentTrack.id,
                                    isPlaying = uiState.isPlaying,
                                    onPlay = { t -> onPlayRelatedTrack(t, related.relatedMusic, "Related Music") },
                                    onAddToQueue = onAddRelatedToQueue,
                                    onMore = onRelatedTrackMore
                                )
                            }
                        }

                        // 2. MUSIC YOU MIGHT LIKE
                        if (related.musicYouMightLike.isNotEmpty()) {
                            item(key = "rel_might_like_section") {
                                RelatedTrackSection(
                                    heading = "MUSIC YOU MIGHT LIKE",
                                    tracks = related.musicYouMightLike,
                                    currentTrackId = uiState.currentTrack.id,
                                    isPlaying = uiState.isPlaying,
                                    onPlay = { t -> onPlayRelatedTrack(t, related.musicYouMightLike, "Music You Might Like") },
                                    onAddToQueue = onAddRelatedToQueue,
                                    onMore = onRelatedTrackMore
                                )
                            }
                        }

                        // 3. RECOMMENDED PLAYLISTS
                        if (related.recommendedPlaylists.isNotEmpty()) {
                            item(key = "rel_playlists_section") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        text = "RECOMMENDED PLAYLISTS",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            letterSpacing = 0.8.sp
                                        ),
                                        color = AudraTextTertiary,
                                        modifier = Modifier.padding(horizontal = 20.dp)
                                    )
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        items(
                                            items = related.recommendedPlaylists,
                                            key = { it.id }
                                        ) { playlist ->
                                            Column(
                                                modifier = Modifier
                                                    .width(138.dp)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .clickable { onOpenRecommendedPlaylist(playlist) }
                                                    .padding(2.dp)
                                            ) {
                                                AudraArtwork(
                                                    spec = playlist.artwork,
                                                    modifier = Modifier.size(134.dp),
                                                    cornerRadius = 14.dp
                                                )
                                                Spacer(modifier = Modifier.height(7.dp))
                                                Text(
                                                    text = playlist.title,
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                    color = PlayerSheetTextPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = playlist.subtitle,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = PlayerSheetMuted,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 4. OTHER PERFORMANCES
                        if (related.otherPerformances.isNotEmpty()) {
                            item(key = "rel_performances_section") {
                                RelatedTrackSection(
                                    heading = "OTHER PERFORMANCES",
                                    tracks = related.otherPerformances,
                                    currentTrackId = uiState.currentTrack.id,
                                    isPlaying = uiState.isPlaying,
                                    onPlay = { t -> onPlayRelatedTrack(t, related.otherPerformances, "Other Performances") },
                                    onAddToQueue = onAddRelatedToQueue,
                                    onMore = onRelatedTrackMore
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RelatedTrackSection(
    heading: String,
    tracks: List<Track>,
    currentTrackId: String,
    isPlaying: Boolean,
    onPlay: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onMore: (Track) -> Unit
) {
    val palette = LocalAudraPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = heading,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp
            ),
            color = AudraTextTertiary,
            modifier = Modifier.padding(start = 4.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(PlayerSheetCardBg)
                .border(0.75.dp, palette.borderColor, RoundedCornerShape(18.dp))
        ) {
            tracks.forEachIndexed { idx, track ->
                val isActive = track.id == currentTrackId
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPlay(track) }
                        .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp)
                ) {
                    Box(modifier = Modifier.size(46.dp)) {
                        AudraArtwork(
                            spec = track.artwork,
                            modifier = Modifier.size(46.dp),
                            cornerRadius = 10.dp
                        )
                        if (isActive) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .matchParentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.Black.copy(alpha = 0.45f))
                            ) {
                                AnimatedEqualizerBars(isPlaying = isPlaying, color = Color.White)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = PlayerSheetTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = PlayerSheetMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = { onAddToQueue(track) },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add to queue",
                            tint = PlayerSheetTextPrimary.copy(alpha = 0.85f),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(
                        onClick = { onMore(track) },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "More options",
                            tint = PlayerSheetMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                if (idx < tracks.lastIndex) {
                    HorizontalDivider(
                        color = PlayerSheetDivider,
                        thickness = 0.6.dp,
                        modifier = Modifier.padding(start = 70.dp, end = 12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun QueueTrackCard(
    track: Track,
    stableKey: String,
    index: Int,
    listSize: Int,
    isCurrent: Boolean,
    isPlaying: Boolean,
    showQualityBadge: Boolean = true,
    isDragging: Boolean,
    dragOffsetY: Float,
    itemSpacingPx: Float,
    defaultRowHeightPx: Float,
    onClick: () -> Unit,
    onDragStart: (() -> Unit)?,
    onDragDelta: ((Float) -> Unit)?,
    onDragEnd: (() -> Unit)?,
    onMove: ((from: Int, to: Int, offsetAdjust: Float) -> Unit)?,
    onRemove: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val palette = LocalAudraPalette.current
    var measuredHeightPx by remember { mutableFloatStateOf(defaultRowHeightPx) }
    val latestIndex by rememberUpdatedState(index)
    val latestListSize by rememberUpdatedState(listSize)
    val latestDragOffset by rememberUpdatedState(dragOffsetY)
    val latestMove by rememberUpdatedState(onMove)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .zIndex(if (isDragging) 12f else 0f)
            .onSizeChanged { if (it.height > 0) measuredHeightPx = it.height.toFloat() }
            .graphicsLayer {
                translationY = if (isDragging) dragOffsetY else 0f
                scaleX = if (isDragging) 1.03f else 1f
                scaleY = if (isDragging) 1.03f else 1f
            }
            .then(
                if (isDragging) Modifier.shadow(16.dp, RoundedCornerShape(14.dp))
                else Modifier
            )
            .clip(RoundedCornerShape(14.dp))
            .background(
                when {
                    isDragging -> PlayerSheetPillBg
                    isCurrent -> if (palette.isLight) Color(0xFFE8E8EE) else track.artwork.primaryColor.copy(alpha = 0.16f)
                    else -> PlayerSheetCardBg
                }
            )
            .then(
                if (isDragging) Modifier.border(1.dp, palette.borderColor, RoundedCornerShape(14.dp))
                else Modifier
            )
            .clickable(enabled = !isCurrent && !isDragging, onClick = onClick)
            .padding(start = if (onMove != null) 4.dp else 10.dp, end = 10.dp, top = 9.dp, bottom = 9.dp)
    ) {
        if (onMove != null && onDragStart != null && onDragDelta != null && onDragEnd != null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .width(28.dp)
                    .height(44.dp)
                    .pointerInput(stableKey) {
                        detectVerticalDragGestures(
                            onDragStart = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onDragStart()
                            },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                onDragDelta(dragAmount)
                                val step = measuredHeightPx + itemSpacingPx
                                val curOffset = latestDragOffset + dragAmount
                                val curIdx = latestIndex
                                val size = latestListSize
                                if (curOffset > step * 0.55f && curIdx < size - 1) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    latestMove?.invoke(curIdx, curIdx + 1, -step)
                                } else if (curOffset < -step * 0.55f && curIdx > 0) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    latestMove?.invoke(curIdx, curIdx - 1, step)
                                }
                            },
                            onDragEnd = { onDragEnd() },
                            onDragCancel = { onDragEnd() }
                        )
                    }
            ) {
                Icon(
                    imageVector = Icons.Rounded.DragHandle,
                    contentDescription = "Drag to reorder",
                    tint = PlayerSheetTextPrimary.copy(alpha = if (isDragging) 0.85f else 0.28f),
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
        }

        Box(modifier = Modifier.size(46.dp)) {
            AudraArtwork(
                spec = track.artwork,
                modifier = Modifier.size(46.dp),
                cornerRadius = 10.dp
            )
            if (isCurrent) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .matchParentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.Black.copy(alpha = 0.45f))
                ) {
                    AnimatedEqualizerBars(isPlaying = isPlaying, color = Color.White)
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (isCurrent && !palette.isLight) track.artwork.accentColor else PlayerSheetTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = track.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = AudraTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (showQualityBadge) {
                    QualityBadge(format = track.format, compact = true)
                }
            }
        }

        if (onRemove != null) {
            IconButton(
                onClick = onRemove,
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Remove",
                    tint = AudraTextTertiary,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }
}

private val PlayerSheetBg: Color
    @Composable get() = when {
        LocalAudraPalette.current.isLight -> Color(0xFFF4F4F6)
        LocalAudraPalette.current.amoledPureBlack -> Color(0xFF0A0A0C)
        else -> Color(0xFF121216)
    }
private val PlayerSheetCardBg: Color
    @Composable get() = LocalAudraPalette.current.surfaceBg
private val PlayerSheetPillBg: Color
    @Composable get() = LocalAudraPalette.current.chipBg
private val PlayerSheetDivider: Color
    @Composable get() = LocalAudraPalette.current.dividerColor
private val PlayerSheetTextPrimary: Color
    @Composable get() = LocalAudraPalette.current.textPrimary
private val PlayerSheetMuted: Color
    @Composable get() = LocalAudraPalette.current.textSecondary
private val PlayerSheetPrimaryBtnBg: Color
    @Composable get() = if (LocalAudraPalette.current.isLight) Color(0xFF111114) else Color.White
private val PlayerSheetPrimaryBtnFg: Color
    @Composable get() = if (LocalAudraPalette.current.isLight) Color.White else Color(0xFF0E0E11)
private val PlayerSheetSubtleIconBg: Color
    @Composable get() = if (LocalAudraPalette.current.isLight) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.08f)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepTimerSheet(
    remainingSec: Int?,
    endOfTrack: Boolean,
    selectedMinutes: Int?,
    onDismiss: () -> Unit,
    onSelectMinutes: (Int) -> Unit,
    onSelectEndOfTrack: () -> Unit,
    onExtendMinutes: (Int) -> Unit,
    onTurnOff: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isActive = remainingSec != null || endOfTrack
    val presets = remember {
        listOf(
            5 to "5 minutes",
            10 to "10 minutes",
            15 to "15 minutes",
            30 to "30 minutes",
            45 to "45 minutes",
            60 to "1 hour"
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PlayerSheetBg,
        contentColor = PlayerSheetTextPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "Sleep timer",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp
                    ),
                    color = PlayerSheetTextPrimary
                )
                Text(
                    text = "Pause playback automatically",
                    style = MaterialTheme.typography.bodySmall,
                    color = PlayerSheetMuted
                )
            }

            AnimatedVisibility(
                visible = isActive,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(PlayerSheetCardBg)
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (endOfTrack) "PAUSING AT" else "PAUSING IN",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.8.sp
                        ),
                        color = PlayerSheetMuted
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (endOfTrack) {
                            "End of current song"
                        } else {
                            formatSleepCountdown(remainingSec ?: 0)
                        },
                        style = if (endOfTrack) {
                            MaterialTheme.typography.titleLarge.copy(
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            MaterialTheme.typography.displaySmall.copy(
                                fontSize = 36.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            )
                        },
                        color = PlayerSheetTextPrimary
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (!endOfTrack && remainingSec != null) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(PlayerSheetPillBg)
                                    .clickable { onExtendMinutes(5) }
                            ) {
                                Text(
                                    text = "+5 min",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = PlayerSheetTextPrimary
                                )
                            }
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(PlayerSheetPrimaryBtnBg)
                                .clickable {
                                    onTurnOff()
                                    onDismiss()
                                }
                        ) {
                            Text(
                                text = "Turn off",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = PlayerSheetPrimaryBtnFg
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(PlayerSheetCardBg)
            ) {
                presets.forEach { (mins, label) ->
                    val selected = !endOfTrack && remainingSec != null && selectedMinutes == mins
                    SleepTimerOptionRow(
                        label = label,
                        selected = selected,
                        onClick = {
                            onSelectMinutes(mins)
                            onDismiss()
                        }
                    )
                    HorizontalDivider(
                        color = PlayerSheetDivider,
                        thickness = 0.6.dp,
                        modifier = Modifier.padding(horizontal = 18.dp)
                    )
                }

                SleepTimerOptionRow(
                    label = "End of current song",
                    selected = endOfTrack,
                    onClick = {
                        onSelectEndOfTrack()
                        onDismiss()
                    }
                )
            }
        }
    }
}

@Composable
private fun SleepTimerOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 15.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontSize = 15.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = if (selected) PlayerSheetTextPrimary else PlayerSheetTextPrimary.copy(alpha = 0.86f),
            modifier = Modifier.weight(1f)
        )
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Selected",
                tint = PlayerSheetTextPrimary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

private fun formatSleepCountdown(totalSec: Int): String {
    val clamped = totalSec.coerceAtLeast(0)
    val hours = clamped / 3600
    val mins = (clamped % 3600) / 60
    val secs = clamped % 60
    return if (hours > 0) {
        String.format(java.util.Locale.US, "%d:%02d:%02d", hours, mins, secs)
    } else {
        String.format(java.util.Locale.US, "%d:%02d", mins, secs)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioOutputSheet(
    detectedDevices: List<DetectedAudioDevice>,
    activeDevice: DetectedAudioDevice,
    currentTrackFormat: AudioFormatInfo? = null,
    liveMixerSummary: String? = null,
    onDismiss: () -> Unit,
    onSelectOutput: (DetectedAudioDevice) -> Unit,
    onRequestBluetoothPermission: () -> Unit = {}
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val hasBluetoothDevice = detectedDevices.any { it.kind == OutputDeviceKind.BLUETOOTH }
    val needsBtPerm = detectedDevices.any { it.needsBluetoothPermission }

    val trackIsHiRes = currentTrackFormat != null &&
        (currentTrackFormat.sampleRateHz > 48_000 || (currentTrackFormat.bitDepth ?: 16) >= 24)
    val isDownsamplingHiResOnBt = trackIsHiRes &&
        activeDevice.kind == OutputDeviceKind.BLUETOOTH &&
        !activeDevice.needsBluetoothPermission &&
        activeDevice.negotiatedSampleRateHz in 1..48_000 &&
        !activeDevice.isHiResWireless

    fun openBluetoothSettings() {
        runCatching {
            val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PlayerSheetBg,
        contentColor = PlayerSheetTextPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "Audio output",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp
                    ),
                    color = PlayerSheetTextPrimary
                )
                Text(
                    text = liveMixerSummary?.let { "Active path: $it" }
                        ?: "Choose where your music plays",
                    style = MaterialTheme.typography.bodySmall,
                    color = PlayerSheetMuted
                )
            }

            // Optional one-tap permission card to show live Bluetooth codec (LHDCv5 / LDAC / aptX)
            if (needsBtPerm) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(PlayerSheetCardBg)
                        .clickable(onClick = onRequestBluetoothPermission)
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BluetoothAudio,
                        contentDescription = null,
                        tint = PlayerSheetTextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Detect Bluetooth codec",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = PlayerSheetTextPrimary
                        )
                        Text(
                            text = "Allow Bluetooth access to display LHDCv5, LDAC, aptX & bit depth",
                            style = MaterialTheme.typography.bodySmall,
                            color = PlayerSheetMuted
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(PlayerSheetPrimaryBtnBg)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Allow",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = PlayerSheetPrimaryBtnFg
                        )
                    }
                }
            }

            // Subtle Hi-Res downsampling warning when a 96/192kHz track plays over 48kHz SBC/AAC Bluetooth
            val activeFormat = currentTrackFormat
            if (isDownsamplingHiResOnBt && activeFormat != null) {
                Row(
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (LocalAudraPalette.current.isLight) Color(0xFFFFF7ED) else Color(0xFF231D15))
                        .clickable { openBluetoothSettings() }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = Color(0xFFF59E0B),
                        modifier = Modifier
                            .padding(top = 1.dp)
                            .size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Hi-Res downsampled to ${activeDevice.maxSampleRateLabel}",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = PlayerSheetTextPrimary
                        )
                        Text(
                            text = "${activeFormat.compactSpec} is playing over ${activeDevice.codecName ?: "standard Bluetooth"}. Tap to open Bluetooth settings and enable LHDCv5 or LDAC.",
                            style = MaterialTheme.typography.bodySmall,
                            color = PlayerSheetMuted
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(PlayerSheetCardBg)
            ) {
                detectedDevices.forEachIndexed { index, device ->
                    val selected = device.id == activeDevice.id && device.name == activeDevice.name
                    val icon = when (device.kind) {
                        OutputDeviceKind.USB_DAC -> Icons.Rounded.Usb
                        OutputDeviceKind.BLUETOOTH -> Icons.Rounded.BluetoothAudio
                        OutputDeviceKind.WIRED_HEADSET -> Icons.Rounded.Headphones
                        OutputDeviceKind.SPEAKER -> Icons.Rounded.Speaker
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelectOutput(device)
                                onDismiss()
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selected) PlayerSheetPrimaryBtnBg else PlayerSheetSubtleIconBg
                                )
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (selected) PlayerSheetPrimaryBtnFg else PlayerSheetTextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Text(
                                    text = device.name,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    color = PlayerSheetTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (device.isHiResWireless && !device.codecName.isNullOrBlank()) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(PlayerSheetSubtleIconBg)
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = device.codecName,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = PlayerSheetTextPrimary
                                        )
                                    }
                                }
                            }
                            Text(
                                text = device.codecSpecLabel ?: "${device.detail} · ${device.maxSampleRateLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = PlayerSheetMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (selected) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selected",
                                tint = PlayerSheetTextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    if (index < detectedDevices.lastIndex) {
                        HorizontalDivider(
                            color = PlayerSheetDivider,
                            thickness = 0.6.dp,
                            modifier = Modifier.padding(start = 68.dp, end = 16.dp)
                        )
                    }
                }
            }

            if (hasBluetoothDevice) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(CircleShape)
                        .background(PlayerSheetCardBg)
                        .clickable { openBluetoothSettings() }
                        .padding(horizontal = 16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = null,
                        tint = PlayerSheetTextPrimary,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Device Bluetooth & Codec Settings",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = PlayerSheetTextPrimary
                    )
                }
            }
        }
    }
}
