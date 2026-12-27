package com.audra.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.audra.music.data.model.AudioSource
import com.audra.music.data.model.CollectionType
import com.audra.music.data.model.LibraryCategoryTab
import com.audra.music.data.model.LibrarySourceFilter
import com.audra.music.data.model.LocalMusicLayoutMode
import com.audra.music.data.model.MusicCollection
import com.audra.music.data.model.Track
import com.audra.music.ui.theme.AudraStrings
import com.audra.music.ui.components.AudraArtwork
import com.audra.music.ui.components.AudraFilterChip
import com.audra.music.ui.components.TrackRow
import com.audra.music.ui.state.AudraUiState
import com.audra.music.ui.theme.AudraAccentCyan
import com.audra.music.ui.theme.AudraAccentGold
import com.audra.music.ui.theme.AudraGlassBorder
import com.audra.music.ui.theme.AudraSurface
import com.audra.music.ui.theme.AudraSurfaceElevated
import com.audra.music.ui.theme.AudraTextPrimary
import com.audra.music.ui.theme.AudraTextSecondary
import com.audra.music.ui.theme.LocalAudraLayout
import com.audra.music.ui.theme.LocalAudraPalette

@Composable
fun LibraryScreen(
    uiState: AudraUiState,
    bottomContentPadding: Dp,
    onSelectSourceFilter: (LibrarySourceFilter) -> Unit,
    onSelectCategoryTab: (LibraryCategoryTab) -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onOpenCollection: (MusicCollection) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddToQueueNext: (Track) -> Unit,
    onCreatePlaylist: () -> Unit,
    onRequestAudioPermission: () -> Unit,
    onRescanLibrary: () -> Unit,
    onOpenSearch: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onClearHistory: () -> Unit = {},
    onOpenArtist: (String, String?) -> Unit = { _, _ -> }
) {
    val palette = LocalAudraPalette.current
    val accent = palette.primaryGlow
    val primaryBtnBg = if (palette.isLight) Color(0xFF111114) else Color.White
    val primaryBtnFg = if (palette.isLight) Color.White else Color.Black
    val destructiveRed = if (palette.isLight) Color(0xFFDC2626) else Color(0xFFFF6B7A)
    val layout = LocalAudraLayout.current
    var showClearHistoryDialog by remember { mutableStateOf(false) }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            containerColor = palette.elevatedBg,
            titleContentColor = AudraTextPrimary,
            textContentColor = AudraTextSecondary,
            title = { Text("Clear listening history?") },
            text = { Text("This removes your recently played songs from Audra's local history.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearHistoryDialog = false
                        onClearHistory()
                    }
                ) {
                    Text("Clear", color = destructiveRed, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text("Cancel", color = AudraTextSecondary)
                }
            }
        )
    }

    val isOfflineUi = uiState.isOfflineExperience
    val visibleSourceFilters = remember(isOfflineUi) {
        if (isOfflineUi) {
            listOf(LibrarySourceFilter.ALL, LibrarySourceFilter.LOCAL, LibrarySourceFilter.DOWNLOADED)
        } else {
            LibrarySourceFilter.entries
        }
    }
    val effectiveSourceFilter = if (uiState.librarySourceFilter in visibleSourceFilters) {
        uiState.librarySourceFilter
    } else {
        LibrarySourceFilter.ALL
    }

    val playableBaseTracks = remember(uiState.tracks, uiState.downloadedTracks, isOfflineUi) {
        if (isOfflineUi) {
            (uiState.tracks.filter { it.isPlayableOffline } + uiState.downloadedTracks).distinctBy { it.id }
        } else {
            uiState.tracks
        }
    }
    val playableTrackIds = remember(playableBaseTracks) {
        playableBaseTracks.map { it.id }.toSet()
    }

    val filteredTracks = playableBaseTracks.filter { track ->
        when (effectiveSourceFilter) {
            LibrarySourceFilter.ALL -> true
            LibrarySourceFilter.LOCAL -> track.source == AudioSource.LOCAL ||
                (track.source == AudioSource.DOWNLOADED && !track.mediaUri.isNullOrBlank())
            LibrarySourceFilter.YOUTUBE_MUSIC -> track.source == AudioSource.YOUTUBE_MUSIC
            LibrarySourceFilter.DOWNLOADED -> track.isDownloaded || track.source == AudioSource.DOWNLOADED
        }
    }

    val filteredCollections = uiState.collections.filter { col ->
        val offlineOk = !isOfflineUi ||
            col.source == AudioSource.LOCAL ||
            col.source == AudioSource.DOWNLOADED ||
            col.trackIds.any { it in playableTrackIds }
        offlineOk && when (effectiveSourceFilter) {
            LibrarySourceFilter.ALL -> true
            LibrarySourceFilter.LOCAL -> col.source == AudioSource.LOCAL
            LibrarySourceFilter.YOUTUBE_MUSIC -> col.source == AudioSource.YOUTUBE_MUSIC
            LibrarySourceFilter.DOWNLOADED -> col.source == AudioSource.DOWNLOADED || col.source == AudioSource.LOCAL
        }
    }

    val visibleArtists = remember(uiState.artists, playableBaseTracks, isOfflineUi) {
        if (!isOfflineUi) {
            uiState.artists
        } else {
            val offlineNames = playableBaseTracks
                .filter { it.artist.isNotBlank() }
                .groupBy { it.artist.trim().lowercase() }
            uiState.artists.filter { it.name.trim().lowercase() in offlineNames }
                .ifEmpty {
                    playableBaseTracks
                        .filter { it.artist.isNotBlank() }
                        .groupBy { it.artist.trim() }
                        .entries
                        .sortedByDescending { it.value.size }
                        .map { (name, list) ->
                            com.audra.music.data.model.ArtistItem(
                                id = "off_artist_${name.lowercase()}",
                                name = name,
                                monthlyListeners = "Offline",
                                trackCount = list.size,
                                artwork = list.first().artwork
                            )
                        }
                }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 12.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Unified Top Header (matches Home & Explore metrics)
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = AudraStrings.tr(uiState.settings.extended.appLanguage, "library"),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 25.sp,
                            letterSpacing = (-0.5).sp
                        ),
                        color = AudraTextPrimary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = when {
                            isOfflineUi -> "Offline · ${filteredTracks.size} playable tracks"
                            uiState.isDeviceLibraryLoaded -> "${filteredTracks.size} tracks • ${uiState.localTrackCount} scanned from device"
                            else -> "${filteredTracks.size} tracks in your library"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = AudraTextSecondary
                    )
                }
                if (uiState.hasAudioPermission) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onRescanLibrary)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Rescan local music",
                            tint = AudraTextPrimary.copy(alpha = 0.85f),
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(2.dp))
                }
                // YouTube Music–style History clock icon next to Search
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onOpenHistory)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = "History",
                        tint = AudraTextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onOpenSearch)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Search",
                        tint = AudraTextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        if (!uiState.hasAudioPermission) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(horizontal = 18.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(AudraSurface)
                        .border(0.75.dp, AudraGlassBorder, RoundedCornerShape(16.dp))
                        .clickable(onClick = onRequestAudioPermission)
                        .padding(14.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(palette.chipBg)
                    ) {
                        Icon(
                            Icons.Rounded.SdStorage,
                            contentDescription = null,
                            tint = AudraTextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Scan your phone's music",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = AudraTextPrimary
                        )
                        Text(
                            text = "Grant audio access to load local FLAC, WAV & MP3 files.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AudraTextSecondary,
                            maxLines = 2
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(primaryBtnBg)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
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

        // Source Filter Chips (hides YouTube Music automatically in Local / Offline Mode)
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(visibleSourceFilters) { filter ->
                    AudraFilterChip(
                        label = if (isOfflineUi && filter == LibrarySourceFilter.ALL) "All Offline" else filter.label,
                        selected = effectiveSourceFilter == filter,
                        accentColor = accent,
                        onClick = { onSelectSourceFilter(filter) }
                    )
                }
            }
        }

        // Category Layout: honors Local Music -> Layout (Tabs vs Menu pills)
        item {
            if (uiState.settings.extended.localMusicLayout == LocalMusicLayoutMode.MENU) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(LibraryCategoryTab.entries) { tab ->
                        val selected = uiState.libraryCategoryTab == tab
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) accent.copy(alpha = 0.18f) else AudraSurfaceElevated)
                                .border(
                                    width = if (selected) 1.dp else 0.6.dp,
                                    color = if (selected) accent else AudraGlassBorder,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { onSelectCategoryTab(tab) }
                                .padding(horizontal = 14.dp, vertical = 9.dp)
                        ) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (selected) accent else AudraTextPrimary
                            )
                        }
                    }
                }
            } else {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    items(LibraryCategoryTab.entries) { tab ->
                        val selected = uiState.libraryCategoryTab == tab
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clickable { onSelectCategoryTab(tab) }
                                .padding(vertical = 4.dp)
                        ) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (selected) AudraTextPrimary else AudraTextSecondary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .width(28.dp)
                                    .height(2.5.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) AudraTextPrimary else Color.Transparent)
                            )
                        }
                    }
                }
            }
        }

        when (uiState.libraryCategoryTab) {
            LibraryCategoryTab.SONGS -> {
                if (filteredTracks.isNotEmpty()) {
                    item {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(CircleShape)
                                    .background(primaryBtnBg)
                                    .clickable { onPlayTrack(filteredTracks.first(), filteredTracks) }
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = primaryBtnFg, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Play All", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = primaryBtnFg)
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(CircleShape)
                                    .background(AudraSurface)
                                    .border(0.75.dp, AudraGlassBorder, CircleShape)
                                    .clickable {
                                        val shuffled = filteredTracks.shuffled()
                                        onPlayTrack(shuffled.first(), shuffled)
                                    }
                            ) {
                                Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = AudraTextPrimary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Shuffle", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = AudraTextPrimary)
                            }
                        }
                    }

                    items(filteredTracks, key = { it.id }) { track ->
                        TrackRow(
                            track = track,
                            isActive = uiState.currentTrack.id == track.id,
                            isPlaying = uiState.isPlaying,
                            showQualityBadge = uiState.settings.showBitrateBadges,
                            onClick = { onPlayTrack(track, filteredTracks) },
                            onFavoriteClick = { onToggleFavorite(track.id) },
                            onMoreClick = { onAddToQueueNext(track) },
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }
                }
            }

            LibraryCategoryTab.ALBUMS -> {
                val cols = layout.gridColumns
                val albums = filteredCollections.filter { it.type == CollectionType.ALBUM }
                items(albums.chunked(cols)) { rowAlbums ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                    ) {
                        rowAlbums.forEach { album ->
                            LibraryGridCollectionCard(
                                collection = album,
                                onClick = { onOpenCollection(album) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(cols - rowAlbums.size) { Spacer(modifier = Modifier.weight(1f)) }
                    }
                }
            }

            LibraryCategoryTab.PLAYLISTS -> {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(horizontal = 20.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(AudraSurface)
                            .border(0.75.dp, AudraGlassBorder, RoundedCornerShape(16.dp))
                            .clickable(onClick = onCreatePlaylist)
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(palette.chipBg)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = AudraTextPrimary)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Create New Playlist", style = MaterialTheme.typography.titleMedium, color = AudraTextPrimary)
                            Text(
                                "Mix Local Hi-Res & YouTube Music tracks",
                                style = MaterialTheme.typography.bodySmall,
                                color = AudraTextSecondary
                            )
                        }
                    }
                }

                val playlists = filteredCollections.filter { it.type != CollectionType.ALBUM }
                items(playlists, key = { it.id }) { playlist ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(horizontal = 20.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(AudraSurface)
                            .border(0.75.dp, AudraGlassBorder, RoundedCornerShape(16.dp))
                            .clickable { onOpenCollection(playlist) }
                            .padding(10.dp)
                    ) {
                        AudraArtwork(
                            spec = playlist.artwork,
                            modifier = Modifier.size(62.dp),
                            cornerRadius = 12.dp
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(playlist.title, style = MaterialTheme.typography.titleMedium, color = AudraTextPrimary)
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                if (playlist.isCustomEditable) playlist.subtitle
                                else "${playlist.type.label} • ${playlist.trackIds.size} tracks • ${playlist.source.shortLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = AudraTextSecondary
                            )
                        }
                        if (playlist.isCustomEditable) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(palette.chipBg)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "Custom",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    color = AudraTextSecondary
                                )
                            }
                        }
                    }
                }
            }

            LibraryCategoryTab.ARTISTS -> {
                items(visibleArtists, key = { it.id }) { artist ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(horizontal = 20.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(AudraSurfaceElevated.copy(alpha = 0.7f))
                            .border(0.75.dp, AudraGlassBorder, RoundedCornerShape(16.dp))
                            .clickable {
                                onOpenArtist(artist.name, artist.artwork.imageUri)
                            }
                            .padding(12.dp)
                    ) {
                        AudraArtwork(
                            spec = artist.artwork,
                            modifier = Modifier.size(54.dp),
                            shape = CircleShape
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(artist.name, style = MaterialTheme.typography.titleMedium, color = AudraTextPrimary)
                            Text(
                                "${artist.trackCount} tracks in Audra • ${artist.monthlyListeners}",
                                style = MaterialTheme.typography.bodySmall,
                                color = AudraTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            LibraryCategoryTab.HISTORY -> {
                val filteredHistoryEntries = uiState.historyEntries.filter { entry ->
                    (!isOfflineUi || entry.track.isPlayableOffline) &&
                        when (effectiveSourceFilter) {
                            LibrarySourceFilter.ALL -> true
                            LibrarySourceFilter.LOCAL -> entry.track.source == AudioSource.LOCAL
                            LibrarySourceFilter.YOUTUBE_MUSIC -> entry.track.source == AudioSource.YOUTUBE_MUSIC
                            LibrarySourceFilter.DOWNLOADED -> entry.track.isDownloaded || entry.track.source == AudioSource.DOWNLOADED
                        }
                }
                val filteredHistoryFallback = uiState.history.filter { track ->
                    (!isOfflineUi || track.isPlayableOffline) &&
                        when (effectiveSourceFilter) {
                            LibrarySourceFilter.ALL -> true
                            LibrarySourceFilter.LOCAL -> track.source == AudioSource.LOCAL
                            LibrarySourceFilter.YOUTUBE_MUSIC -> track.source == AudioSource.YOUTUBE_MUSIC
                            LibrarySourceFilter.DOWNLOADED -> track.isDownloaded || track.source == AudioSource.DOWNLOADED
                        }
                }
                val historyGroups = groupHistoryEntriesByDate(filteredHistoryEntries, filteredHistoryFallback)
                val allHistoryTracks = historyGroups.flatMap { it.tracks }

                if (allHistoryTracks.isEmpty()) {
                    item {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 32.dp, vertical = 48.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(AudraSurfaceElevated)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.History,
                                    contentDescription = null,
                                    tint = AudraTextSecondary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "No listening history yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = AudraTextPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Songs you play will appear here grouped by day.",
                                style = MaterialTheme.typography.bodySmall,
                                color = AudraTextSecondary
                            )
                        }
                    }
                } else {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(CircleShape)
                                    .background(primaryBtnBg)
                                    .clickable { onPlayTrack(allHistoryTracks.first(), allHistoryTracks) }
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = primaryBtnFg, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Play All", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = primaryBtnFg)
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(CircleShape)
                                    .background(AudraSurface)
                                    .border(0.75.dp, AudraGlassBorder, CircleShape)
                                    .clickable {
                                        val shuffled = allHistoryTracks.shuffled()
                                        onPlayTrack(shuffled.first(), shuffled)
                                    }
                            ) {
                                Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = AudraTextPrimary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Shuffle", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = AudraTextPrimary)
                            }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(AudraSurface)
                                    .border(0.75.dp, AudraGlassBorder, CircleShape)
                                    .clickable { showClearHistoryDialog = true }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Clear history",
                                    tint = AudraTextSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    historyGroups.forEach { group ->
                        item(key = "lib_hist_hdr_${group.title}") {
                            Text(
                                text = group.title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = AudraTextPrimary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 20.dp, end = 20.dp, top = 4.dp)
                            )
                        }
                        items(
                            items = group.tracks,
                            key = { t -> "lib_hist_${group.title}_${t.id}" }
                        ) { track ->
                            TrackRow(
                                track = track,
                                isActive = uiState.currentTrack.id == track.id,
                                isPlaying = uiState.isPlaying,
                                showQualityBadge = uiState.settings.showBitrateBadges,
                                onClick = { onPlayTrack(track, allHistoryTracks) },
                                onFavoriteClick = { onToggleFavorite(track.id) },
                                onMoreClick = { onAddToQueueNext(track) },
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )
                        }
                    }
                }
            }

            LibraryCategoryTab.FOLDERS -> {
                if (uiState.settings.extended.showCachedSongsFolder && uiState.prefetchedVideoIds.isNotEmpty()) {
                    item(key = "cached_songs_smart_folder") {
                        val cachedTracks = uiState.tracks.filter {
                            !it.youtubeVideoId.isNullOrBlank() && it.youtubeVideoId in uiState.prefetchedVideoIds
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .padding(horizontal = 20.dp)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(accent.copy(alpha = 0.12f))
                                .border(0.75.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                                .clickable {
                                    if (cachedTracks.isNotEmpty()) {
                                        onPlayTrack(cachedTracks.first(), cachedTracks)
                                    }
                                }
                                .padding(14.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(accent.copy(alpha = 0.2f))
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Folder,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = AudraStrings.tr(uiState.settings.extended.appLanguage, "cachedSongs"),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = AudraTextPrimary
                                )
                                Text(
                                    text = "${uiState.prefetchedVideoIds.size} cached audio streams on disk",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AudraTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "CACHE",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = accent
                            )
                        }
                    }
                }
                items(uiState.localFolders) { (path, count) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(horizontal = 20.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(AudraSurfaceElevated.copy(alpha = 0.85f))
                            .border(0.75.dp, AudraGlassBorder, RoundedCornerShape(16.dp))
                            .clickable {
                                val targetPath = path.trimEnd('/')
                                val folderTracks = uiState.tracks.filter {
                                    val tf = it.folderPath?.trimEnd('/').orEmpty()
                                    tf.equals(targetPath, ignoreCase = true) ||
                                        tf.startsWith("$targetPath/", ignoreCase = true)
                                }
                                if (folderTracks.isNotEmpty()) {
                                    onPlayTrack(folderTracks.first(), folderTracks)
                                }
                            }
                            .padding(14.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.chipBg)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Folder,
                                contentDescription = null,
                                tint = AudraTextPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = path.substringAfterLast('/'),
                                style = MaterialTheme.typography.titleMedium,
                                color = AudraTextPrimary
                            )
                            Text(
                                text = "$path • $count audio files",
                                style = MaterialTheme.typography.bodySmall,
                                color = AudraTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "LOCAL",
                            style = MaterialTheme.typography.labelSmall,
                            color = AudraTextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryGridCollectionCard(
    collection: MusicCollection,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        AudraArtwork(
            spec = collection.artwork,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
            cornerRadius = 16.dp
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = collection.title,
            style = MaterialTheme.typography.titleMedium,
            color = AudraTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = collection.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = AudraTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
