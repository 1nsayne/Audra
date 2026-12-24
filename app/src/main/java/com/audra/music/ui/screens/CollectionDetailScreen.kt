package com.audra.music.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.HeartBroken
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistRemove
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.audra.music.data.model.AudioSource
import com.audra.music.data.model.MusicCollection
import com.audra.music.data.model.Track
import com.audra.music.ui.components.AnimatedEqualizerBars
import com.audra.music.ui.components.AudraArtwork
import com.audra.music.ui.components.AudraBackButton
import com.audra.music.ui.components.AudraTrackRowSkeleton
import com.audra.music.ui.components.formatDuration
import com.audra.music.ui.state.AudraUiState
import com.audra.music.ui.theme.AudraAccentCyan
import com.audra.music.ui.theme.AudraAccentGold
import com.audra.music.ui.theme.AudraAccentYtRed
import com.audra.music.ui.theme.AudraSurfaceElevated
import com.audra.music.ui.theme.AudraTextPrimary
import com.audra.music.ui.theme.AudraTextSecondary
import com.audra.music.ui.theme.LocalAudraLayout
import com.audra.music.ui.theme.LocalAudraPalette
import com.audra.music.ui.theme.AudraTextTertiary

private enum class PlaylistSortOrder(val label: String) {
    DEFAULT("Default order"),
    TITLE("Title"),
    ARTIST("Artist"),
    ALBUM("Album"),
    DATE_ADDED("Date added"),
    DURATION("Duration")
}

private val MenuGlassBg: Color
    @Composable get() = LocalAudraPalette.current.elevatedBg
private val MenuGlassBorder: Color
    @Composable get() = LocalAudraPalette.current.borderColor
private val MenuDividerColor: Color
    @Composable get() = LocalAudraPalette.current.dividerColor
private val PillSurface: Color
    @Composable get() = LocalAudraPalette.current.surfaceBg

@Composable
fun CollectionDetailScreen(
    collection: MusicCollection,
    uiState: AudraUiState,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onPlayCollection: (Boolean) -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onDislikeTrack: (Track) -> Unit = {},
    onAddToPlaylistSheet: (Track) -> Unit = {},
    onAddToQueueNext: (Track) -> Unit,
    onAddToQueueEnd: (Track) -> Unit = {},
    onToggleDownloadTrack: (Track) -> Unit = {},
    onStartTrackRadio: (Track) -> Unit = {},
    onOpenAlbumOrArtistSearch: (String) -> Unit = {},
    onOpenArtist: (String) -> Unit = {},
    onPlayCollectionNext: (List<Track>) -> Unit = {},
    onAddCollectionToQueue: (List<Track>) -> Unit = {},
    onDownloadAllTracks: (List<Track>) -> Unit = {},
    onTogglePinCollection: (String) -> Unit = {},
    onRenamePlaylist: (MusicCollection) -> Unit = {},
    onDeletePlaylist: (MusicCollection) -> Unit = {},
    onMoveTrack: (String, Int, Int) -> Unit = { _, _, _ -> },
    onRemoveTrack: (String, String) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val palette = LocalAudraPalette.current
    val isLight = palette.isLight
    val activeAccent = if (isLight) Color(0xFF0284C7) else AudraAccentCyan
    val primaryBtnBg = if (isLight) Color(0xFF111114) else Color.White
    val primaryBtnFg = if (isLight) Color.White else Color.Black
    val liveCollection = uiState.collections.find { it.id == collection.id }
        ?: uiState.exploreNewReleases.find { it.id == collection.id }
        ?: uiState.exploreCharts.find { it.id == collection.id }
        ?: uiState.moodCategoryShelves.asSequence().flatMap { it.collections.asSequence() }.find { it.id == collection.id }
        ?: uiState.homeMoodShelves.asSequence().flatMap { it.collections.asSequence() }.find { it.id == collection.id }
        ?: uiState.activeArtistProfile?.albums?.find { it.id == collection.id }
        ?: uiState.activeArtistProfile?.singles?.find { it.id == collection.id }
        ?: uiState.searchResults.albums.find { it.id == collection.id }
        ?: uiState.searchResults.playlists.find { it.id == collection.id }
        ?: uiState.relatedContent.recommendedPlaylists.find {
            it.id == collection.id || (collection.ytBrowseId != null && it.ytBrowseId == collection.ytBrowseId)
        }
        ?: collection
    val rawBaseTracks = liveCollection.trackIds.mapNotNull { id -> uiState.tracks.find { it.id == id } }
    val baseTracks = if (uiState.isOfflineExperience) {
        rawBaseTracks.filter { it.isPlayableOffline }
    } else rawBaseTracks
    val primary = liveCollection.artwork.primaryColor
    val isPinned = liveCollection.id in uiState.pinnedCollectionIds

    var reorderMode by remember(liveCollection.id) { mutableStateOf(false) }
    var searchOpen by remember(liveCollection.id) { mutableStateOf(false) }
    var searchQuery by remember(liveCollection.id) { mutableStateOf("") }
    var sortOrder by remember(liveCollection.id) { mutableStateOf(PlaylistSortOrder.DEFAULT) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var trackInfoDialog by remember { mutableStateOf<Track?>(null) }

    val displayedTracks = remember(baseTracks, searchQuery, sortOrder) {
        val filtered = if (searchQuery.isBlank()) baseTracks else {
            val q = searchQuery.trim()
            baseTracks.filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.artist.contains(q, ignoreCase = true) ||
                    it.album.contains(q, ignoreCase = true)
            }
        }
        when (sortOrder) {
            PlaylistSortOrder.DEFAULT -> filtered
            PlaylistSortOrder.TITLE -> filtered.sortedBy { it.title.lowercase() }
            PlaylistSortOrder.ARTIST -> filtered.sortedBy { it.artist.lowercase() }
            PlaylistSortOrder.ALBUM -> filtered.sortedBy { it.album.lowercase() }
            PlaylistSortOrder.DATE_ADDED -> filtered.reversed()
            PlaylistSortOrder.DURATION -> filtered.sortedByDescending { it.durationSec }
        }
    }

    val totalMin = remember(baseTracks) { (baseTracks.sumOf { it.durationSec } / 60).coerceAtLeast(1) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        primary.copy(alpha = if (isLight) 0.14f else 0.28f),
                        palette.baseBg,
                        palette.baseBg
                    )
                )
            )
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(top = 10.dp, bottom = bottomContentPadding)
        ) {
            // Top Bar: Circular Back + Floating 3-Action Pill (Search | Sort | ...)
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    AudraBackButton(onClick = onBack)

                    Spacer(modifier = Modifier.weight(1f))

                    // Unified Theme-Adaptive Pill: Search | Order/Sort | More (...)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .height(42.dp)
                            .clip(CircleShape)
                            .background(PillSurface.copy(alpha = if (isLight) 0.96f else 0.90f))
                            .border(0.75.dp, palette.borderColor, CircleShape)
                            .padding(horizontal = 6.dp)
                    ) {
                        // 1. Search toggle (Search <-> X)
                        IconButton(
                            onClick = {
                                searchOpen = !searchOpen
                                if (!searchOpen) searchQuery = ""
                            },
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                                contentDescription = "Search in playlist",
                                tint = palette.textPrimary,
                                modifier = Modifier.size(21.dp)
                            )
                        }

                        // 2. Sort / Order Menu
                        Box {
                            IconButton(
                                onClick = { showSortMenu = true },
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Sort,
                                    contentDescription = "Sort order",
                                    tint = if (sortOrder != PlaylistSortOrder.DEFAULT) activeAccent else palette.textPrimary,
                                    modifier = Modifier.size(21.dp)
                                )
                            }

                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false },
                                shape = RoundedCornerShape(22.dp),
                                containerColor = MenuGlassBg.copy(alpha = 0.98f),
                                modifier = Modifier
                                    .widthIn(min = 210.dp)
                                    .border(0.75.dp, MenuGlassBorder, RoundedCornerShape(22.dp))
                            ) {
                                PlaylistSortOrder.entries.forEach { order ->
                                    val selected = order == sortOrder
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                sortOrder = order
                                                showSortMenu = false
                                            }
                                            .padding(horizontal = 18.dp, vertical = 12.dp)
                                    ) {
                                        Text(
                                            text = order.label,
                                            style = MaterialTheme.typography.bodyLarge.copy(
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                            ),
                                            color = palette.textPrimary,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (selected) {
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = palette.textPrimary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 3. Playlist More (...) Menu
                        Box {
                            IconButton(
                                onClick = { showMoreMenu = true },
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreHoriz,
                                    contentDescription = "Playlist options",
                                    tint = palette.textPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            DropdownMenu(
                                expanded = showMoreMenu,
                                onDismissRequest = { showMoreMenu = false },
                                shape = RoundedCornerShape(22.dp),
                                containerColor = MenuGlassBg.copy(alpha = 0.98f),
                                modifier = Modifier
                                    .widthIn(min = 230.dp)
                                    .border(0.75.dp, MenuGlassBorder, RoundedCornerShape(22.dp))
                            ) {
                                GlassMenuActionRow(
                                    icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                                    label = "Play next",
                                    onClick = {
                                        showMoreMenu = false
                                        onPlayCollectionNext(displayedTracks)
                                    }
                                )
                                GlassMenuActionRow(
                                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                                    label = "Add to queue",
                                    onClick = {
                                        showMoreMenu = false
                                        onAddCollectionToQueue(displayedTracks)
                                    }
                                )
                                GlassMenuActionRow(
                                    icon = Icons.Rounded.DownloadForOffline,
                                    label = "Download all",
                                    onClick = {
                                        showMoreMenu = false
                                        onDownloadAllTracks(baseTracks)
                                    }
                                )
                                GlassMenuActionRow(
                                    icon = Icons.Rounded.IosShare,
                                    label = "Share",
                                    onClick = {
                                        showMoreMenu = false
                                        val shareText = buildString {
                                            append("${liveCollection.title} (${baseTracks.size} tracks)")
                                            liveCollection.spotifyPlaylistId?.let {
                                                append("\nhttps://open.spotify.com/playlist/$it")
                                            }
                                        }
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, shareText)
                                        }
                                        context.startActivity(Intent.createChooser(intent, "Share playlist"))
                                    }
                                )
                                GlassMenuActionRow(
                                    icon = Icons.Rounded.PushPin,
                                    label = if (isPinned) "Unpin" else "Pin",
                                    tint = if (isPinned) activeAccent else palette.textPrimary,
                                    onClick = {
                                        showMoreMenu = false
                                        onTogglePinCollection(liveCollection.id)
                                    }
                                )
                                if (liveCollection.isCustomEditable) {
                                    GlassMenuActionRow(
                                        icon = Icons.Rounded.Edit,
                                        label = "Rename",
                                        onClick = {
                                            showMoreMenu = false
                                            onRenamePlaylist(liveCollection)
                                        }
                                    )
                                    GlassMenuActionRow(
                                        icon = Icons.Rounded.SwapVert,
                                        label = if (reorderMode) "Done reordering" else "Reorder songs",
                                        tint = if (reorderMode) activeAccent else palette.textPrimary,
                                        onClick = {
                                            showMoreMenu = false
                                            reorderMode = !reorderMode
                                        }
                                    )
                                    GlassMenuActionRow(
                                        icon = Icons.Rounded.DeleteOutline,
                                        label = "Delete playlist",
                                        tint = AudraAccentYtRed,
                                        onClick = {
                                            showMoreMenu = false
                                            onDeletePlaylist(liveCollection)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Hero Artwork + Centered Metadata + Play/Shuffle Pills
            item {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                ) {
                    AudraArtwork(
                        spec = liveCollection.artwork,
                        modifier = Modifier
                            .size(LocalAudraLayout.current.collectionHeroArtSize)
                            .shadow(
                                elevation = if (isLight) 14.dp else 24.dp,
                                shape = RoundedCornerShape(18.dp),
                                spotColor = Color.Black.copy(alpha = if (isLight) 0.22f else 0.7f)
                            ),
                        cornerRadius = 18.dp
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Text(
                        text = liveCollection.title,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp
                        ),
                        color = palette.textPrimary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    val isAlbumArtistClickable = !liveCollection.isCustomEditable &&
                        liveCollection.type == com.audra.music.data.model.CollectionType.ALBUM &&
                        splitArtistCredits(liveCollection.subtitle.substringBefore("•").trim()).isNotEmpty()
                    Text(
                        text = if (liveCollection.isCustomEditable) "Private" else liveCollection.subtitle,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = if (isAlbumArtistClickable) FontWeight.Medium else FontWeight.Normal
                        ),
                        color = if (isAlbumArtistClickable) palette.textPrimary.copy(alpha = 0.88f) else palette.textSecondary,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = if (isAlbumArtistClickable) {
                            Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    onOpenArtist(liveCollection.subtitle.substringBefore("•").trim())
                                }
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        } else Modifier
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    val trackWord = if (baseTracks.size == 1) "Track" else "Tracks"
                    Text(
                        text = "${liveCollection.type.name.lowercase().replaceFirstChar { it.uppercase() }} · ${liveCollection.year} · ${baseTracks.size} $trackWord · $totalMin min",
                        style = MaterialTheme.typography.bodySmall,
                        color = AudraTextTertiary,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    // Play & Shuffle Full-Width Pill Buttons
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(CircleShape)
                                .background(primaryBtnBg)
                                .clickable { onPlayCollection(false) }
                        ) {
                            Icon(
                                Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = primaryBtnFg,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "Play",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = primaryBtnFg
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(CircleShape)
                                .background(palette.surfaceBg)
                                .border(0.75.dp, palette.borderColor, CircleShape)
                                .clickable { onPlayCollection(true) }
                        ) {
                            Icon(
                                Icons.Rounded.Shuffle,
                                contentDescription = null,
                                tint = palette.textPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "Shuffle",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )
                        }
                    }

                    // Inline Search-in-Playlist Bar
                    AnimatedVisibility(visible = searchOpen) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .padding(top = 14.dp)
                                .fillMaxWidth()
                                .height(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.surfaceBg)
                                .border(0.75.dp, palette.borderColor, RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = AudraTextTertiary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(modifier = Modifier.weight(1f)) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = "Search this playlist",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = AudraTextTertiary
                                    )
                                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary),
                                    cursorBrush = SolidColor(palette.textPrimary),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            if (searchQuery.isNotEmpty()) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear",
                                    tint = AudraTextTertiary,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clickable { searchQuery = "" }
                                )
                            }
                        }
                    }
                }
            }

            // Tracklist
            if (uiState.isLoadingCollection && baseTracks.isEmpty()) {
                items(7) {
                    AudraTrackRowSkeleton(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 2.dp),
                        artSize = 48.dp
                    )
                }
            } else if (displayedTracks.isEmpty()) {
                item {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 32.dp, vertical = 36.dp)
                    ) {
                        Text(
                            text = when {
                                searchQuery.isNotBlank() -> "No songs match \"$searchQuery\"."
                                liveCollection.isCustomEditable ->
                                    "This playlist is empty. Tap ⋮ on any song (or + in Now Playing) to add tracks."
                                else -> "No tracks found in this collection."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = AudraTextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else if (liveCollection.isCustomEditable && reorderMode) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "REORDER SONGS",
                            style = MaterialTheme.typography.labelSmall,
                            color = activeAccent,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "Done",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textPrimary,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(palette.chipBg)
                                .clickable { reorderMode = false }
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
                itemsIndexed(baseTracks, key = { idx, t -> "edit_${t.id}_$idx" }) { index, track ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(AudraSurfaceElevated.copy(alpha = 0.86f))
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        AudraArtwork(
                            spec = track.artwork,
                            modifier = Modifier.size(44.dp),
                            cornerRadius = 10.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = AudraTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = track.artist,
                                style = MaterialTheme.typography.bodySmall,
                                color = AudraTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            enabled = index > 0,
                            onClick = { onMoveTrack(liveCollection.id, index, index - 1) },
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowUpward,
                                contentDescription = "Move up",
                                tint = if (index > 0) activeAccent else AudraTextTertiary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            enabled = index < baseTracks.lastIndex,
                            onClick = { onMoveTrack(liveCollection.id, index, index + 1) },
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowDownward,
                                contentDescription = "Move down",
                                tint = if (index < baseTracks.lastIndex) activeAccent else AudraTextTertiary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = { onRemoveTrack(liveCollection.id, track.id) },
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Remove",
                                tint = AudraAccentYtRed,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            } else {
                itemsIndexed(displayedTracks, key = { idx, t -> "${t.id}_$idx" }) { _, track ->
                    PlaylistTrackRow(
                        track = track,
                        isActive = uiState.currentTrack.id == track.id,
                        isPlaying = uiState.isPlaying,
                        isInCustomPlaylist = liveCollection.isCustomEditable,
                        onPlay = { onPlayTrack(track, displayedTracks) },
                        onLike = { onToggleFavorite(track.id) },
                        onDislike = { onDislikeTrack(track) },
                        onShare = {
                            val link = track.youtubeVideoId?.let { "\nhttps://music.youtube.com/watch?v=$it" }.orEmpty()
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "${track.title} — ${track.artist}$link")
                            }
                            context.startActivity(Intent.createChooser(intent, "Share song"))
                        },
                        onAddToPlaylist = { onAddToPlaylistSheet(track) },
                        onRemoveFromThisPlaylist = { onRemoveTrack(liveCollection.id, track.id) },
                        onStartRadio = { onStartTrackRadio(track) },
                        onPlayNext = { onAddToQueueNext(track) },
                        onAddToQueue = { onAddToQueueEnd(track) },
                        onToggleDownload = { onToggleDownloadTrack(track) },
                        onOpenAlbum = { onOpenAlbumOrArtistSearch(track.album) },
                        onOpenArtist = { onOpenArtist(track.artist) },
                        onSongInfo = { trackInfoDialog = track }
                    )
                }
            }
        }
    }

    // Song Info Dialog
    trackInfoDialog?.let { t ->
        AlertDialog(
            onDismissRequest = { trackInfoDialog = null },
            containerColor = MenuGlassBg,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Song Info", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SongInfoRow("Title", t.title)
                    SongInfoRow("Artist", t.artist)
                    SongInfoRow("Album", t.album)
                    SongInfoRow("Duration", formatDuration(t.durationSec))
                    SongInfoRow("Format", t.format.compactSpec)
                    SongInfoRow("Bitrate", "${t.format.bitrateKbps} kbps")
                    SongInfoRow(
                        "Source",
                        when {
                            t.source == AudioSource.LOCAL -> "Local Device Storage"
                            t.isDownloaded -> "Offline Download (YouTube Music)"
                            else -> "YouTube Music Stream"
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { trackInfoDialog = null }) {
                    Text("Close", color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}

@Composable
private fun PlaylistTrackRow(
    track: Track,
    isActive: Boolean,
    isPlaying: Boolean,
    isInCustomPlaylist: Boolean,
    onPlay: () -> Unit,
    onLike: () -> Unit,
    onDislike: () -> Unit,
    onShare: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onRemoveFromThisPlaylist: () -> Unit,
    onStartRadio: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onToggleDownload: () -> Unit,
    onOpenAlbum: () -> Unit,
    onOpenArtist: () -> Unit,
    onSongInfo: () -> Unit
) {
    val palette = LocalAudraPalette.current
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay)
            .padding(start = 18.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)
    ) {
        Box(modifier = Modifier.size(48.dp)) {
            AudraArtwork(
                spec = track.artwork,
                modifier = Modifier.size(48.dp),
                cornerRadius = 9.dp
            )
            if (isActive) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .matchParentSize()
                        .clip(RoundedCornerShape(9.dp))
                        .background(Color.Black.copy(alpha = 0.5f))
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
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (isActive) {
                    if (palette.isLight) palette.textPrimary else track.artwork.accentColor
                } else palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = track.artist,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        // Duration right beside the 3-dot icon
        Text(
            text = formatDuration(track.durationSec),
            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
            color = AudraTextTertiary
        )

        // 3-Dot Track Menu
        Box {
            IconButton(
                onClick = { menuExpanded = true },
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Song options",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }

            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                shape = RoundedCornerShape(24.dp),
                containerColor = MenuGlassBg.copy(alpha = 0.98f),
                modifier = Modifier
                    .widthIn(min = 264.dp)
                    .border(0.75.dp, MenuGlassBorder, RoundedCornerShape(24.dp))
            ) {
                // Top 3 Quick Action Buttons: Like | Dislike | Share
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    QuickMenuIconButton(
                        icon = if (track.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        label = if (track.isFavorite) "Liked" else "Like",
                        tint = if (track.isFavorite) {
                            if (palette.isLight) Color(0xFFB45309) else AudraAccentGold
                        } else palette.textPrimary,
                        onClick = {
                            menuExpanded = false
                            onLike()
                        }
                    )
                    QuickMenuIconButton(
                        icon = Icons.Rounded.HeartBroken,
                        label = "Dislike",
                        tint = palette.textPrimary,
                        onClick = {
                            menuExpanded = false
                            onDislike()
                        }
                    )
                    QuickMenuIconButton(
                        icon = Icons.Rounded.IosShare,
                        label = "Share",
                        tint = palette.textPrimary,
                        onClick = {
                            menuExpanded = false
                            onShare()
                        }
                    )
                }

                HorizontalDivider(color = MenuDividerColor, thickness = 0.7.dp)

                // Playlist Actions
                GlassMenuActionRow(
                    icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                    label = "Add to playlist",
                    onClick = {
                        menuExpanded = false
                        onAddToPlaylist()
                    }
                )
                if (isInCustomPlaylist) {
                    GlassMenuActionRow(
                        icon = Icons.Rounded.PlaylistRemove,
                        label = "Remove from this playlist",
                        onClick = {
                            menuExpanded = false
                            onRemoveFromThisPlaylist()
                        }
                    )
                }

                HorizontalDivider(
                    color = MenuDividerColor,
                    thickness = 0.7.dp,
                    modifier = Modifier.padding(vertical = 4.dp)
                )

                // Playback & Offline Actions
                GlassMenuActionRow(
                    icon = Icons.Rounded.Radio,
                    label = "Start radio",
                    onClick = {
                        menuExpanded = false
                        onStartRadio()
                    }
                )
                GlassMenuActionRow(
                    icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                    label = "Play next",
                    onClick = {
                        menuExpanded = false
                        onPlayNext()
                    }
                )
                GlassMenuActionRow(
                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                    label = "Add to queue",
                    onClick = {
                        menuExpanded = false
                        onAddToQueue()
                    }
                )
                if (track.source != AudioSource.LOCAL) {
                    GlassMenuActionRow(
                        icon = if (track.isDownloaded) Icons.Rounded.DeleteOutline else Icons.Rounded.DownloadForOffline,
                        label = if (track.isDownloaded) "Remove from cache" else "Download",
                        onClick = {
                            menuExpanded = false
                            onToggleDownload()
                        }
                    )
                }

                HorizontalDivider(
                    color = MenuDividerColor,
                    thickness = 0.7.dp,
                    modifier = Modifier.padding(vertical = 4.dp)
                )

                // Metadata & Navigation Actions
                GlassMenuActionRow(
                    icon = Icons.Rounded.Album,
                    label = "Open album",
                    subtitle = track.album,
                    onClick = {
                        menuExpanded = false
                        onOpenAlbum()
                    }
                )
                GlassMenuActionRow(
                    icon = Icons.Rounded.Mic,
                    label = "Open artist",
                    subtitle = track.artist,
                    onClick = {
                        menuExpanded = false
                        onOpenArtist()
                    }
                )
                GlassMenuActionRow(
                    icon = Icons.Rounded.Info,
                    label = "Song Info",
                    onClick = {
                        menuExpanded = false
                        onSongInfo()
                    }
                )
            }
        }
    }
}

@Composable
private fun QuickMenuIconButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = LocalAudraPalette.current.textSecondary
        )
    }
}

@Composable
private fun GlassMenuActionRow(
    icon: ImageVector,
    label: String,
    subtitle: String? = null,
    tint: Color = Color.Unspecified,
    onClick: () -> Unit
) {
    val palette = LocalAudraPalette.current
    val resolvedTint = if (tint == Color.Unspecified) palette.textPrimary else tint
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 11.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = resolvedTint,
            modifier = Modifier.size(21.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                color = resolvedTint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SongInfoRow(label: String, value: String) {
    val palette = LocalAudraPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}
