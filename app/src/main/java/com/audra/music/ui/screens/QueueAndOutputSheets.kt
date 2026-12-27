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
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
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
import com.audra.music.data.model.AudraConnectState
import com.audra.music.data.model.AudioFormatInfo
import com.audra.music.data.model.ConnectDeviceType
import com.audra.music.data.model.DetectedAudioDevice
import com.audra.music.data.model.MusicCollection
import com.audra.music.data.model.OutputDeviceKind
import com.audra.music.data.model.Track
import com.audra.music.ui.components.AnimatedEqualizerBars
import com.audra.music.ui.components.AudraArtwork
import com.audra.music.ui.components.QualityBadge
import com.audra.music.ui.components.formatDuration
import com.audra.music.ui.state.AudraUiState
import com.audra.music.ui.theme.AudraAccentCyan
import com.audra.music.ui.theme.AudraSurface
import com.audra.music.ui.theme.AudraSurfaceElevated
import com.audra.music.ui.theme.AudraTextPrimary
import com.audra.music.ui.theme.AudraTextSecondary
import com.audra.music.ui.theme.AudraTextTertiary
import com.audra.music.ui.theme.AudraStrings
import com.audra.music.ui.theme.LocalAudraLayout
import com.audra.music.ui.theme.LocalAudraPalette

@Composable
fun QueueBottomSheet(
    uiState: AudraUiState,
    initialTab: Int = 0,
    onDismiss: () -> Unit,
    onTogglePlayPause: () -> Unit = {},
    onPlayFromUserQueue: (Int) -> Unit,
    onPlayFromContextQueue: (Int) -> Unit,
    onRemoveUserQueue: (Int) -> Unit,
    onMoveUserQueue: (Int, Int) -> Unit,
    onClearUserQueue: () -> Unit,
    onRemoveContextQueue: (Int) -> Unit,
    onMoveContextQueue: (Int, Int) -> Unit,
    onLoadMoreQueue: () -> Unit = {},
    onEnsureLyrics: () -> Unit = {},
    onSeekToSeconds: (Int) -> Unit = {},
    onLoadRelated: () -> Unit = {},
    onPlayRelatedTrack: (Track, List<Track>, String) -> Unit = { _, _, _ -> },
    onAddRelatedToQueue: (Track) -> Unit = {},
    onQueueTrackMore: (Track, (() -> Unit)?) -> Unit = { _, _ -> },
    onRelatedTrackMore: (Track) -> Unit = {},
    onOpenRecommendedPlaylist: (MusicCollection) -> Unit = {}
) {
    val density = LocalDensity.current
    val itemSpacingPx = with(density) { 2.dp.toPx() }
    val defaultRowHeightPx = with(density) { 64.dp.toPx() }
    val palette = LocalAudraPalette.current
    val isLight = palette.isLight
    val scope = rememberCoroutineScope()

    // Offline / Local-Only Mode shows 2 clean tabs (UP NEXT | LYRICS); Online shows 3 (UP NEXT | LYRICS | RELATED)
    val appLang = uiState.settings.extended.appLanguage
    val tabTitles = if (uiState.isOfflineExperience) {
        listOf(AudraStrings.tr(appLang, "upNext"), AudraStrings.tr(appLang, "lyrics"))
    } else {
        listOf(
            AudraStrings.tr(appLang, "upNext"),
            AudraStrings.tr(appLang, "lyrics"),
            AudraStrings.tr(appLang, "related")
        )
    }
    val pagerState = rememberPagerState(
        initialPage = initialTab.coerceIn(0, tabTitles.lastIndex),
        pageCount = { tabTitles.size }
    )

    // Tinted YT Music backdrop derived smoothly from the current track's artwork
    val artAccent = uiState.currentTrack.artwork.primaryColor
    val drawerTopBg = if (isLight) {
        lerp(Color(0xFFF6F6F8), artAccent, 0.08f)
    } else {
        lerp(Color(0xFF0E0E12), artAccent, 0.22f)
    }
    val drawerBodyBg = if (isLight) {
        Color(0xFFFFFFFF)
    } else {
        lerp(Color(0xFF09090C), artAccent, 0.09f)
    }
    val primaryText = if (isLight) Color(0xFF111114) else Color.White
    val secondaryText = if (isLight) Color(0xFF5A5A64) else Color(0xFFA8A8B3)
    val subtleDivider = if (isLight) Color(0x18000000) else Color(0x1FFFFFFF)

    // Trigger Lyrics or Related data automatically when landing on their tab (or when song changes)
    LaunchedEffect(pagerState.currentPage, uiState.currentTrack.id) {
        if (!uiState.hasActiveTrack) return@LaunchedEffect
        when (pagerState.currentPage) {
            1 -> onEnsureLyrics()
            2 -> onLoadRelated()
        }
    }

    // Active drag state across both Up Next sections
    var draggingKey by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    // Stable position-independent keys so dragging an item never cancels its gesture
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
                .background(
                    Brush.verticalGradient(
                        colors = listOf(drawerTopBg, drawerBodyBg, drawerBodyBg)
                    )
                )
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // ── YT Music Top Mini-Player Header (swipe down or tap artwork to return to Now Playing) ──
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        var totalPull = 0f
                        detectVerticalDragGestures(
                            onDragStart = { totalPull = 0f },
                            onVerticalDrag = { _, dragAmount ->
                                if (dragAmount > 0f) totalPull += dragAmount
                            },
                            onDragEnd = {
                                if (totalPull > 90f) onDismiss()
                            }
                        )
                    }
            ) {
                // Subtle sheet drag handle
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(36.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(primaryText.copy(alpha = 0.24f))
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onDismiss)
                        .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 10.dp)
                ) {
                    if (uiState.hasActiveTrack) {
                        AudraArtwork(
                            spec = uiState.currentTrack.artwork,
                            modifier = Modifier.size(44.dp),
                            cornerRadius = 6.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = uiState.currentTrack.title,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(1.dp))
                            Text(
                                text = uiState.currentTrack.artist,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                color = secondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = onTogglePlayPause,
                            modifier = Modifier.size(42.dp)
                        ) {
                            Icon(
                                imageVector = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (uiState.isPlaying) "Pause" else "Play",
                                tint = primaryText,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Back to player",
                                tint = primaryText.copy(alpha = 0.8f),
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    } else {
                        Text(
                            text = "Queue",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = primaryText,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Close",
                                tint = primaryText
                            )
                        }
                    }
                }

                // Signature YT Music thin live playback progress bar across bottom of mini-player
                if (uiState.hasActiveTrack) {
                    LinearProgressIndicator(
                        progress = { uiState.progress.coerceIn(0f, 1f) },
                        color = primaryText,
                        trackColor = primaryText.copy(alpha = 0.14f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                    )
                }
            }

            // ── YT Music Tab Underline Strip: UP NEXT | LYRICS (| RELATED when online) ──
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    tabTitles.forEachIndexed { idx, title ->
                        val isSelected = pagerState.currentPage == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .clickable {
                                    scope.launch { pagerState.animateScrollToPage(idx) }
                                }
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.7.sp
                                ),
                                color = if (isSelected) primaryText else primaryText.copy(alpha = 0.50f),
                                maxLines = 1,
                                modifier = Modifier.align(Alignment.Center)
                            )
                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth(0.72f)
                                        .height(2.2.dp)
                                        .clip(CircleShape)
                                        .background(primaryText)
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = subtleDivider, thickness = 0.6.dp)
            }

            // ── Swipeable 3-Page Content (UP NEXT | LYRICS | RELATED) ──
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = draggingKey == null,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) { page ->
                when (page) {
                    // PAGE 0: UP NEXT (YT Music borderless clean list + drag-to-reorder + smart replacement)
                    0 -> {
                        val upNextListState = rememberLazyListState()
                        val latestCanLoadMore by rememberUpdatedState(uiState.canLoadMoreQueue)
                        val latestOnLoadMore by rememberUpdatedState(onLoadMoreQueue)

                        LaunchedEffect(upNextListState, uiState.currentTrack.id) {
                            snapshotFlow {
                                val layoutInfo = upNextListState.layoutInfo
                                val totalItems = layoutInfo.totalItemsCount
                                val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
                                Triple(
                                    upNextListState.isScrollInProgress || upNextListState.firstVisibleItemIndex > 0,
                                    lastVisible,
                                    totalItems
                                )
                            }.collect { (hasScrolled, lastVisible, totalItems) ->
                                if (hasScrolled && draggingKey == null && totalItems > 0 && lastVisible >= totalItems - 4 && latestCanLoadMore) {
                                    latestOnLoadMore()
                                }
                            }
                        }

                        LazyColumn(
                            state = upNextListState,
                            userScrollEnabled = draggingKey == null,
                            contentPadding = PaddingValues(top = 6.dp, bottom = 28.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            // Playing From Header Strip (exact YT Music layout)
                            if (uiState.hasActiveTrack) {
                                item(key = "yt_playing_from_hdr") {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 10.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Playing from",
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                                                color = secondaryText
                                            )
                                            Text(
                                                text = uiState.queueSourceLabel,
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                color = primaryText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (uiState.userQueue.isNotEmpty()) {
                                            Text(
                                                text = "Clear queue",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                color = primaryText,
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(primaryText.copy(alpha = 0.12f))
                                                    .clickable(onClick = onClearUserQueue)
                                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }

                                // Queue History (shown above Now Playing when Misc -> Show queue history is ON)
                                if (uiState.settings.extended.showQueueHistory && uiState.history.isNotEmpty()) {
                                    val pastTracks = uiState.history
                                        .filterNot { it.id == uiState.currentTrack.id }
                                        .take(25)
                                    if (pastTracks.isNotEmpty()) {
                                        item(key = "hdr_queue_history") {
                                            Text(
                                                text = "Recently played · ${pastTracks.size}",
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 12.sp
                                                ),
                                                color = secondaryText,
                                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 4.dp)
                                            )
                                        }
                                        itemsIndexed(
                                            items = pastTracks,
                                            key = { idx, t -> "hist_${t.id}_$idx" }
                                        ) { idx, past ->
                                            QueueTrackCard(
                                                track = past,
                                                stableKey = "hist_${past.id}_$idx",
                                                index = idx,
                                                listSize = pastTracks.size,
                                                isCurrent = false,
                                                isPlaying = false,
                                                showQualityBadge = uiState.settings.showBitrateBadges,
                                                isDragging = false,
                                                dragOffsetY = 0f,
                                                itemSpacingPx = itemSpacingPx,
                                                defaultRowHeightPx = defaultRowHeightPx,
                                                onClick = { onPlayRelatedTrack(past, pastTracks, "History") },
                                                onDragStart = null,
                                                onDragDelta = null,
                                                onDragEnd = null,
                                                onMove = null,
                                                onRemove = null,
                                                onMore = { onQueueTrackMore(past, null) }
                                            )
                                        }
                                    }
                                }

                                // Currently Playing Row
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
                                        onRemove = null,
                                        onMore = { onQueueTrackMore(uiState.currentTrack, null) }
                                    )
                                }
                            }

                            // Manual User Queue ("Next in queue")
                            if (uiState.userQueue.isNotEmpty()) {
                                item(key = "hdr_user_queue") {
                                    Text(
                                        text = "Next in queue · ${uiState.userQueue.size}",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.5.sp
                                        ),
                                        color = secondaryText,
                                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp)
                                    )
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
                                        anyRowDragging = draggingKey != null,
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
                                        onMore = { onQueueTrackMore(track) { onRemoveUserQueue(idx) } },
                                        modifier = if (isDragged) Modifier else Modifier.animateItem()
                                    )
                                }
                            }

                            // Autoplay / Context Queue (swipe left/right to remove + exclude & auto-recommend, hold to rearrange)
                            if (uiState.contextQueue.isNotEmpty()) {
                                if (uiState.userQueue.isNotEmpty()) {
                                    item(key = "hdr_context_queue") {
                                        Text(
                                            text = "Autoplay · ${uiState.queueSourceLabel}",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 12.5.sp
                                            ),
                                            color = secondaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp)
                                        )
                                    }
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
                                        anyRowDragging = draggingKey != null,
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
                                        onMore = { onQueueTrackMore(track) { onRemoveContextQueue(idx) } },
                                        modifier = if (isDragged) Modifier else Modifier.animateItem()
                                    )
                                }
                            }

                            if (uiState.isLoadingMoreQueue) {
                                item(key = "up_next_loading_more") {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 18.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            color = primaryText.copy(alpha = 0.7f),
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }

                            if (!uiState.hasActiveTrack && uiState.userQueue.isEmpty() && uiState.contextQueue.isEmpty()) {
                                item(key = "empty_queue") {
                                    Text(
                                        text = "Your queue is empty. Play any song or tap ⋮ → Play next / Add to queue.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = secondaryText,
                                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 36.dp)
                                    )
                                }
                            }
                        }
                    }

                    // PAGE 1: LYRICS (Full-Screen Auto-Scrolling Synced Lyrics — Tap Any Line to Seek!)
                    1 -> {
                        YtMusicLyricsPage(
                            uiState = uiState,
                            primaryText = primaryText,
                            secondaryText = secondaryText,
                            onSeekToSeconds = onSeekToSeconds
                        )
                    }

                    // PAGE 2: RELATED (YT Music-style Related Music, Music You Might Like, Recommended Playlists, Other Performances)
                    else -> {
                        YtMusicRelatedPage(
                            uiState = uiState,
                            primaryText = primaryText,
                            secondaryText = secondaryText,
                            onPlayTrack = onPlayRelatedTrack,
                            onAddToQueue = onAddRelatedToQueue,
                            onTrackMore = onRelatedTrackMore,
                            onOpenPlaylist = onOpenRecommendedPlaylist
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun YtMusicLyricsPage(
    uiState: AudraUiState,
    primaryText: Color,
    secondaryText: Color,
    onSeekToSeconds: (Int) -> Unit
) {
    val lyrics = uiState.currentTrack.lyrics
    val listState = rememberLazyListState()

    val activeIndex = remember(lyrics, uiState.positionSec) {
        if (lyrics.isEmpty()) -1
        else {
            val pos = uiState.positionSec
            var idx = -1
            for (i in lyrics.indices) {
                if (lyrics[i].timeSec <= pos) idx = i else break
            }
            idx
        }
    }

    val lyricsSize = uiState.settings.lyricsTextSize
    val lyricsAlign = uiState.settings.lyricsAlignment
    val lyricsHighlight = uiState.settings.lyricsHighlightStyle
    val lyricsAutoScroll = uiState.settings.lyricsAutoScroll
    val lyricsShowTs = uiState.settings.lyricsShowTimestamps
    val accentGlow = LocalAudraPalette.current.primaryGlow

    LaunchedEffect(activeIndex, uiState.currentTrack.id, lyricsAutoScroll) {
        if (lyricsAutoScroll && activeIndex >= 0 && activeIndex < lyrics.size) {
            listState.animateScrollToItem(
                index = (activeIndex - 2).coerceAtLeast(0)
            )
        }
    }

    when {
        uiState.isLoadingLyrics && lyrics.isEmpty() -> {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(
                        color = primaryText,
                        strokeWidth = 2.4.dp,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = "Loading synced lyrics…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = secondaryText
                    )
                }
            }
        }

        lyrics.isEmpty() -> {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lyrics,
                        contentDescription = null,
                        tint = primaryText.copy(alpha = 0.35f),
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = "Lyrics not available",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = primaryText
                    )
                    Text(
                        text = "Synced lyrics weren't found for this song yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = secondaryText
                    )
                }
            }
        }

        else -> {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 28.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(
                    items = lyrics,
                    key = { idx, line -> "lyr_${idx}_${line.timeSec}" }
                ) { idx, line ->
                    val isCurrent = idx == activeIndex
                    val isPast = activeIndex >= 0 && idx < activeIndex
                    val lineAlpha = when {
                        isCurrent -> 1f
                        isPast -> 0.42f
                        else -> 0.56f
                    }
                    val lineColor = when {
                        isCurrent && lyricsHighlight == com.audra.music.data.model.LyricsHighlightStyle.ACCENT_GLOW -> accentGlow
                        else -> primaryText.copy(alpha = lineAlpha)
                    }
                    val lineBg = if (isCurrent && lyricsHighlight == com.audra.music.data.model.LyricsHighlightStyle.PILL) {
                        primaryText.copy(alpha = 0.11f)
                    } else Color.Transparent
                    val align = if (lyricsAlign == com.audra.music.data.model.LyricsAlignment.CENTER) {
                        androidx.compose.ui.text.style.TextAlign.Center
                    } else {
                        androidx.compose.ui.text.style.TextAlign.Start
                    }
                    val romanizedLine = if (uiState.settings.extended.autoRomanizeLyrics && !line.isInstrumental) {
                        AudraStrings.romanizeLyricsLine(line.text)
                    } else ""
                    val blurInactive = uiState.settings.extended.blurUnfocusedLyrics && !isCurrent && activeIndex >= 0
                    Column(
                        horizontalAlignment = if (lyricsAlign == com.audra.music.data.model.LyricsAlignment.CENTER) {
                            Alignment.CenterHorizontally
                        } else Alignment.Start,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(lineBg)
                            .clickable { onSeekToSeconds(line.timeSec) }
                            .padding(
                                vertical = if (isCurrent && lyricsHighlight == com.audra.music.data.model.LyricsHighlightStyle.PILL) 8.dp else 2.dp,
                                horizontal = if (isCurrent && lyricsHighlight == com.audra.music.data.model.LyricsHighlightStyle.PILL) 10.dp else 0.dp
                            )
                    ) {
                        Text(
                            text = if (line.isInstrumental) "♪  ♪  ♪" else line.text,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontSize = if (isCurrent) lyricsSize.activeSp.sp else lyricsSize.inactiveSp.sp,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                                lineHeight = if (isCurrent) (lyricsSize.activeSp + 9f).sp else (lyricsSize.inactiveSp + 8f).sp,
                                letterSpacing = (-0.2).sp
                            ),
                            textAlign = align,
                            color = if (blurInactive) lineColor.copy(alpha = lineAlpha * 0.7f) else lineColor,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (romanizedLine.isNotBlank()) {
                            Text(
                                text = romanizedLine,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                textAlign = align,
                                color = if (isCurrent) accentGlow.copy(alpha = 0.88f) else secondaryText.copy(alpha = 0.72f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 2.dp)
                            )
                        }
                        if (isCurrent && lyricsShowTs) {
                            Text(
                                text = formatDuration(line.timeSec),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = accentGlow.copy(alpha = 0.82f),
                                modifier = Modifier.padding(top = 3.dp)
                            )
                        }
                    }
                }

                item(key = "lyrics_source_footer") {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Source: LRCLIB · Tap any line to jump",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = secondaryText.copy(alpha = 0.7f),
                        modifier = Modifier.padding(bottom = 24.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun YtMusicRelatedPage(
    uiState: AudraUiState,
    primaryText: Color,
    secondaryText: Color,
    onPlayTrack: (Track, List<Track>, String) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onTrackMore: (Track) -> Unit,
    onOpenPlaylist: (MusicCollection) -> Unit
) {
    val related = uiState.relatedContent
    when {
        related.isLoading -> {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(
                        color = primaryText,
                        strokeWidth = 2.4.dp,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = "Finding related music…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = secondaryText
                    )
                }
            }
        }

        related.isEmpty -> {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 30.dp)
            ) {
                Text(
                    text = if (uiState.settings.localOnlyMode) {
                        "Turn off Local-Only Mode in Settings to browse Related Music, Recommended Playlists, and Other Performances."
                    } else {
                        "Play a song while online to explore Related Music, Music you might like, Recommended Playlists, and Other Performances."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = secondaryText
                )
            }
        }

        else -> {
            LazyColumn(
                contentPadding = PaddingValues(top = 14.dp, bottom = 34.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                // 1. Related music
                if (related.relatedMusic.isNotEmpty()) {
                    item(key = "rel_music_section") {
                        YtRelatedTrackShelf(
                            heading = "Related music",
                            tracks = related.relatedMusic,
                            currentTrackId = uiState.currentTrack.id,
                            isPlaying = uiState.isPlaying,
                            primaryText = primaryText,
                            secondaryText = secondaryText,
                            wideThumbnails = false,
                            onPlay = { t -> onPlayTrack(t, related.relatedMusic, "Related music") },
                            onAddToQueue = onAddToQueue,
                            onMore = onTrackMore
                        )
                    }
                }

                // 2. Music you might like
                if (related.musicYouMightLike.isNotEmpty()) {
                    item(key = "rel_might_like_section") {
                        YtRelatedTrackShelf(
                            heading = "Music you might like",
                            tracks = related.musicYouMightLike,
                            currentTrackId = uiState.currentTrack.id,
                            isPlaying = uiState.isPlaying,
                            primaryText = primaryText,
                            secondaryText = secondaryText,
                            wideThumbnails = false,
                            onPlay = { t -> onPlayTrack(t, related.musicYouMightLike, "Music you might like") },
                            onAddToQueue = onAddToQueue,
                            onMore = onTrackMore
                        )
                    }
                }

                // 3. Recommended playlists (exact YT Music horizontal square cards)
                if (related.recommendedPlaylists.isNotEmpty()) {
                    item(key = "rel_playlists_section") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = "Recommended playlists",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.2).sp
                                ),
                                color = primaryText,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                items(
                                    items = related.recommendedPlaylists,
                                    key = { it.id }
                                ) { playlist ->
                                    Column(
                                        modifier = Modifier
                                            .width(146.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { onOpenPlaylist(playlist) }
                                    ) {
                                        AudraArtwork(
                                            spec = playlist.artwork,
                                            modifier = Modifier.size(146.dp),
                                            cornerRadius = 8.dp
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = playlist.title,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                lineHeight = 18.sp
                                            ),
                                            color = primaryText,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = playlist.subtitle,
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                                            color = secondaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Other performances (wide YT Music video-style thumbnail rows)
                if (related.otherPerformances.isNotEmpty()) {
                    item(key = "rel_performances_section") {
                        YtRelatedTrackShelf(
                            heading = "Other performances",
                            tracks = related.otherPerformances,
                            currentTrackId = uiState.currentTrack.id,
                            isPlaying = uiState.isPlaying,
                            primaryText = primaryText,
                            secondaryText = secondaryText,
                            wideThumbnails = true,
                            onPlay = { t -> onPlayTrack(t, related.otherPerformances, "Other performances") },
                            onAddToQueue = onAddToQueue,
                            onMore = onTrackMore
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun YtRelatedTrackShelf(
    heading: String,
    tracks: List<Track>,
    currentTrackId: String,
    isPlaying: Boolean,
    primaryText: Color,
    secondaryText: Color,
    wideThumbnails: Boolean,
    onPlay: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onMore: (Track) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = heading,
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.2).sp
            ),
            color = primaryText,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        )
        tracks.forEach { track ->
            val isActive = track.id == currentTrackId
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (isActive) primaryText.copy(alpha = 0.08f) else Color.Transparent)
                    .clickable { onPlay(track) }
                    .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
            ) {
                Box(
                    modifier = if (wideThumbnails) {
                        Modifier
                            .width(64.dp)
                            .height(44.dp)
                    } else {
                        Modifier.size(48.dp)
                    }
                ) {
                    AudraArtwork(
                        spec = track.artwork,
                        modifier = Modifier.fillMaxSize(),
                        cornerRadius = 6.dp
                    )
                    if (isActive) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .matchParentSize()
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.Black.copy(alpha = 0.48f))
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
                            fontSize = 14.5.sp,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    val sub = if (track.durationSec > 0) {
                        "${track.artist} · ${formatDuration(track.durationSec)}"
                    } else {
                        track.artist
                    }
                    Text(
                        text = sub,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                        color = secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = { onAddToQueue(track) },
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add to queue",
                        tint = primaryText.copy(alpha = 0.80f),
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = { onMore(track) },
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "More options",
                        tint = secondaryText,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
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
    anyRowDragging: Boolean = false,
    dragOffsetY: Float,
    itemSpacingPx: Float,
    defaultRowHeightPx: Float,
    onClick: () -> Unit,
    onDragStart: (() -> Unit)?,
    onDragDelta: ((Float) -> Unit)?,
    onDragEnd: (() -> Unit)?,
    onMove: ((from: Int, to: Int, offsetAdjust: Float) -> Unit)?,
    onRemove: (() -> Unit)?,
    onMore: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val palette = LocalAudraPalette.current
    var measuredHeightPx by remember { mutableFloatStateOf(defaultRowHeightPx) }
    val latestIndex by rememberUpdatedState(index)
    val latestListSize by rememberUpdatedState(listSize)
    val latestDragOffset by rememberUpdatedState(dragOffsetY)
    val latestMove by rememberUpdatedState(onMove)
    val latestRemove by rememberUpdatedState(onRemove)

    val rowContent: @Composable () -> Unit = {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { if (it.height > 0) measuredHeightPx = it.height.toFloat() }
                .then(
                    if (onMove != null && onDragStart != null && onDragDelta != null && onDragEnd != null) {
                        Modifier.pointerInput(stableKey) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onDragStart()
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    onDragDelta(dragAmount.y)
                                    val step = measuredHeightPx + itemSpacingPx
                                    val curOffset = latestDragOffset + dragAmount.y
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
                    } else Modifier
                )
                .then(
                    if (isDragging) Modifier.shadow(16.dp, RoundedCornerShape(10.dp))
                    else Modifier
                )
                .background(
                    when {
                        isDragging -> if (palette.isLight) Color(0xFFE6E6EC) else Color(0xFF25252E)
                        isCurrent -> if (palette.isLight) Color(0x14000000) else Color(0x18FFFFFF)
                        else -> Color.Transparent
                    }
                )
                .clickable(enabled = !isCurrent && !isDragging, onClick = onClick)
                .padding(start = 16.dp, end = 6.dp, top = 9.dp, bottom = 9.dp)
        ) {
            Box(modifier = Modifier.size(48.dp)) {
                AudraArtwork(
                    spec = track.artwork,
                    modifier = Modifier.size(48.dp),
                    cornerRadius = 6.dp
                )
                if (isCurrent) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .matchParentSize()
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.Black.copy(alpha = 0.48f))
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
                        fontSize = 14.5.sp,
                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = PlayerSheetTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val sub = if (track.durationSec > 0) {
                        "${track.artist} · ${formatDuration(track.durationSec)}"
                    } else {
                        track.artist
                    }
                    Text(
                        text = sub,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                        color = AudraTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (showQualityBadge && isCurrent) {
                        QualityBadge(format = track.format, compact = true)
                    }
                }
            }

            // Clean YouTube Music 3-dot button ONLY (swipe left/right to remove, press & hold to rearrange)
            IconButton(
                onClick = onMore,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Song options",
                    tint = PlayerSheetTextPrimary.copy(alpha = 0.72f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }

    val containerModifier = modifier
        .fillMaxWidth()
        .zIndex(if (isDragging) 12f else 0f)
        .graphicsLayer {
            translationY = if (isDragging) dragOffsetY else 0f
            scaleX = if (isDragging) 1.03f else 1f
            scaleY = if (isDragging) 1.03f else 1f
        }

    if (onRemove != null && !isCurrent) {
        val dismissState = rememberSwipeToDismissBoxState(
            confirmValueChange = { value ->
                if (value == SwipeToDismissBoxValue.StartToEnd || value == SwipeToDismissBoxValue.EndToStart) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    latestRemove?.invoke()
                    true
                } else false
            }
        )
        SwipeToDismissBox(
            state = dismissState,
            enableDismissFromStartToEnd = !anyRowDragging,
            enableDismissFromEndToStart = !anyRowDragging,
            gesturesEnabled = !anyRowDragging,
            backgroundContent = {},
            modifier = containerModifier
        ) {
            rowContent()
        }
    } else {
        Box(modifier = containerModifier) {
            rowContent()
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
    connectState: AudraConnectState = AudraConnectState(),
    onDismiss: () -> Unit,
    onSelectOutput: (DetectedAudioDevice) -> Unit,
    onRequestBluetoothPermission: () -> Unit = {},
    onOpenAudraAccount: () -> Unit = {},
    onTransferToConnectDevice: (String) -> Unit = {},
    onPullToThisPhone: () -> Unit = {},
    onSetRemoteVolume: (Int) -> Unit = {},
    onSyncFavorites: () -> Unit = {}
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val hasBluetoothDevice = detectedDevices.any { it.kind == OutputDeviceKind.BLUETOOTH }
    val needsBtPerm = detectedDevices.any { it.needsBluetoothPermission }
    var sliderVolume by remember { mutableFloatStateOf(connectState.remoteVolume.toFloat()) }
    var isDraggingRemoteVol by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(connectState.remoteVolume, isDraggingRemoteVol) {
        if (!isDraggingRemoteVol) {
            sliderVolume = connectState.remoteVolume.toFloat()
        }
    }
    val connectGreen = Color(0xFF1ED760)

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
                    text = "Connect & audio output",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp
                    ),
                    color = PlayerSheetTextPrimary
                )
                Text(
                    text = if (connectState.isControllingRemote) {
                        "Playing on ${connectState.activeDeviceName ?: "Audra PC"} · Live Sync"
                    } else {
                        liveMixerSummary?.let { "Active path: $it" }
                            ?: "Switch between your phone, PC, or headphones"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (connectState.isControllingRemote) connectGreen else PlayerSheetMuted
                )
            }

            // =================================================================
            // Audra Connect — Seamless Phone <-> Windows PC Device Switching
            // =================================================================
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(PlayerSheetCardBg)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Devices,
                        contentDescription = null,
                        tint = if (connectState.isPaired) connectGreen else PlayerSheetTextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Output to PC or Mobile",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = PlayerSheetTextPrimary
                        )
                        Text(
                            text = connectState.statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (connectState.devices.isNotEmpty()) connectGreen else PlayerSheetMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (!connectState.isPaired) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(connectGreen)
                                .clickable(onClick = onOpenAudraAccount)
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "Sign in",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.Black
                            )
                        }
                    }
                }

                // This Phone row (tap to pull playback back from PC!)
                if (connectState.isPaired) {
                    val phoneIsActive = !connectState.isControllingRemote
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (phoneIsActive) connectGreen.copy(alpha = 0.14f) else PlayerSheetSubtleIconBg.copy(alpha = 0.6f)
                            )
                            .clickable {
                                if (!phoneIsActive) {
                                    onPullToThisPhone()
                                    onDismiss()
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhoneAndroid,
                            contentDescription = null,
                            tint = if (phoneIsActive) connectGreen else PlayerSheetTextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Output to Mobile (${connectState.myDeviceName})",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (phoneIsActive) connectGreen else PlayerSheetTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (phoneIsActive) "Currently playing on mobile" else "Tap to switch sound to this phone",
                                style = MaterialTheme.typography.bodySmall,
                                color = PlayerSheetMuted
                            )
                        }
                        if (phoneIsActive) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Active",
                                tint = connectGreen,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Live paired Windows PC / Desktop devices (or calm empty hint when none online)
                    if (connectState.devices.isEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(PlayerSheetSubtleIconBg.copy(alpha = 0.45f))
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Computer,
                                contentDescription = null,
                                tint = PlayerSheetMuted,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "No PC online yet",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = PlayerSheetTextPrimary
                                )
                                Text(
                                    text = "Open Audra Desktop signed into the same Google account",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PlayerSheetMuted
                                )
                            }
                        }
                    } else {
                    connectState.devices.forEach { peer ->
                        val peerActive = connectState.activeDeviceId == peer.deviceId
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (peerActive) connectGreen.copy(alpha = 0.16f) else PlayerSheetSubtleIconBg.copy(alpha = 0.6f)
                                )
                                .clickable {
                                    if (!peerActive) {
                                        onTransferToConnectDevice(peer.deviceId)
                                    }
                                    onDismiss()
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = if (peer.type == ConnectDeviceType.ANDROID) Icons.Rounded.PhoneAndroid else Icons.Rounded.Computer,
                                contentDescription = null,
                                tint = if (peerActive) connectGreen else PlayerSheetTextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = if (peer.type == ConnectDeviceType.ANDROID) "Output to Mobile · ${peer.name}" else "Output to PC · ${peer.name}",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (peerActive) connectGreen else PlayerSheetTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(PlayerSheetCardBg)
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = if (peerActive) "LIVE" else "ONLINE",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = if (peerActive) connectGreen else PlayerSheetMuted
                                        )
                                    }
                                }
                                Text(
                                    text = if (peerActive) {
                                        "Active device · Use controls to remote control"
                                    } else {
                                        "Tap to switch sound to ${peer.name}"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PlayerSheetMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (peerActive) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Active",
                                    tint = connectGreen,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    }

                    // Live Remote PC Volume Slider when playing on PC
                    if (connectState.isControllingRemote) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VolumeUp,
                                contentDescription = "PC Volume",
                                tint = connectGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Slider(
                                value = sliderVolume,
                                onValueChange = {
                                    isDraggingRemoteVol = true
                                    sliderVolume = it
                                },
                                onValueChangeFinished = {
                                    isDraggingRemoteVol = false
                                    onSetRemoteVolume(sliderVolume.toInt())
                                },
                                valueRange = 0f..100f,
                                colors = SliderDefaults.colors(
                                    thumbColor = connectGreen,
                                    activeTrackColor = connectGreen,
                                    inactiveTrackColor = PlayerSheetSubtleIconBg
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${sliderVolume.toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = PlayerSheetMuted
                            )
                        }
                    }
                }

                if (connectState.isPaired) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp)
                            .clip(RoundedCornerShape(50))
                            .background(PlayerSheetSubtleIconBg)
                            .clickable(onClick = onSyncFavorites)
                            .padding(horizontal = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sync,
                            contentDescription = null,
                            tint = connectGreen,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Sync Library with Cloud",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = PlayerSheetTextPrimary
                        )
                    }
                } else {
                    Text(
                        text = "Sign in with Google on both your phone and Windows PC to switch sound and sync playback live.",
                        style = MaterialTheme.typography.bodySmall,
                        color = PlayerSheetMuted
                    )
                }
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
                    val selected = !connectState.isControllingRemote &&
                        device.id == activeDevice.id &&
                        device.name == activeDevice.name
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
                                if (connectState.isControllingRemote) {
                                    onPullToThisPhone()
                                }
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
