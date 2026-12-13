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
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.audra.music.data.model.AudioSource
import com.audra.music.data.model.CollectionType
import com.audra.music.data.model.LibraryCategoryTab
import com.audra.music.data.model.LibrarySourceFilter
import com.audra.music.data.model.MusicCollection
import com.audra.music.data.model.Track
import com.audra.music.ui.components.AudraArtwork
import com.audra.music.ui.components.AudraFilterChip
import com.audra.music.ui.components.TrackRow
import com.audra.music.ui.state.AudraUiState
import com.audra.music.ui.theme.AudraAccentCyan
import com.audra.music.ui.theme.AudraAccentGold
import com.audra.music.ui.theme.AudraGlassBorder
import com.audra.music.ui.theme.AudraSurfaceElevated
import com.audra.music.ui.theme.AudraTextPrimary
import com.audra.music.ui.theme.AudraTextSecondary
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
    onOpenSearch: () -> Unit = {}
) {
    val accent = LocalAudraPalette.current.primaryGlow

    val filteredTracks = uiState.tracks.filter { track ->
        when (uiState.librarySourceFilter) {
            LibrarySourceFilter.ALL -> true
            LibrarySourceFilter.LOCAL -> track.source == AudioSource.LOCAL
            LibrarySourceFilter.YOUTUBE_MUSIC -> track.source == AudioSource.YOUTUBE_MUSIC
            LibrarySourceFilter.DOWNLOADED -> track.isDownloaded
        }
    }

    val filteredCollections = uiState.collections.filter { col ->
        when (uiState.librarySourceFilter) {
            LibrarySourceFilter.ALL -> true
            LibrarySourceFilter.LOCAL -> col.source == AudioSource.LOCAL
            LibrarySourceFilter.YOUTUBE_MUSIC -> col.source == AudioSource.YOUTUBE_MUSIC
            LibrarySourceFilter.DOWNLOADED -> col.source == AudioSource.DOWNLOADED || col.source == AudioSource.LOCAL
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 16.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Library",
                        style = MaterialTheme.typography.displaySmall,
                        color = AudraTextPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (uiState.isDeviceLibraryLoaded) {
                            "${filteredTracks.size} tracks • ${uiState.localTrackCount} scanned from device"
                        } else {
                            "${filteredTracks.size} tracks • Sample catalog preview"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = AudraTextSecondary
                    )
                }
                if (uiState.hasAudioPermission) {
                    IconButton(onClick = onRescanLibrary) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Rescan local music",
                            tint = AudraAccentCyan
                        )
                    }
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF1A1A1E))
                        .border(0.85.dp, AudraGlassBorder, CircleShape)
                        .clickable(onClick = onOpenSearch)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Search",
                        tint = AudraTextPrimary,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }

        if (!uiState.hasAudioPermission) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(horizontal = 20.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(AudraSurfaceElevated)
                        .border(0.85.dp, AudraAccentCyan.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                        .clickable(onClick = onRequestAudioPermission)
                        .padding(14.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(AudraAccentCyan.copy(alpha = 0.16f))
                    ) {
                        Icon(Icons.Rounded.SdStorage, contentDescription = null, tint = AudraAccentCyan)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Scan Your Phone's Music",
                            style = MaterialTheme.typography.titleMedium,
                            color = AudraTextPrimary
                        )
                        Text(
                            text = "Tap to grant audio permission and load local FLAC, WAV & MP3 files.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AudraTextSecondary
                        )
                    }
                }
            }
        }

        // Source Filter Chips (All / Local Files / YouTube Music / Downloads)
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(LibrarySourceFilter.entries) { filter ->
                    AudraFilterChip(
                        label = filter.label,
                        selected = uiState.librarySourceFilter == filter,
                        accentColor = accent,
                        onClick = { onSelectSourceFilter(filter) }
                    )
                }
            }
        }

        // Category Underline Tabs (Songs / Albums / Playlists / Artists / Folders)
        item {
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
                                .background(if (selected) accent else Color.Transparent)
                        )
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
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(accent)
                                    .clickable { onPlayTrack(filteredTracks.first(), filteredTracks) }
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Play All", style = MaterialTheme.typography.labelLarge, color = Color.White)
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(AudraSurfaceElevated)
                                    .border(0.75.dp, AudraGlassBorder, RoundedCornerShape(14.dp))
                                    .clickable {
                                        val shuffled = filteredTracks.shuffled()
                                        onPlayTrack(shuffled.first(), shuffled)
                                    }
                            ) {
                                Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = AudraTextPrimary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Shuffle", style = MaterialTheme.typography.labelLarge, color = AudraTextPrimary)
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
                val albums = filteredCollections.filter { it.type == CollectionType.ALBUM }
                items(albums.chunked(2)) { pair ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                    ) {
                        pair.forEach { album ->
                            LibraryGridCollectionCard(
                                collection = album,
                                onClick = { onOpenCollection(album) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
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
                            .background(AudraAccentCyan.copy(alpha = 0.14f))
                            .border(0.85.dp, AudraAccentCyan.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                            .clickable(onClick = onCreatePlaylist)
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(AudraAccentCyan.copy(alpha = 0.22f))
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = AudraAccentCyan)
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
                            .background(AudraSurfaceElevated.copy(alpha = 0.85f))
                            .border(
                                0.75.dp,
                                if (playlist.isCustomEditable) AudraAccentCyan.copy(alpha = 0.35f) else AudraGlassBorder,
                                RoundedCornerShape(16.dp)
                            )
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
                            Text(
                                text = "CUSTOM",
                                style = MaterialTheme.typography.labelSmall,
                                color = AudraAccentCyan
                            )
                        }
                    }
                }
            }

            LibraryCategoryTab.ARTISTS -> {
                items(uiState.artists, key = { it.id }) { artist ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(horizontal = 20.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(AudraSurfaceElevated.copy(alpha = 0.7f))
                            .border(0.75.dp, AudraGlassBorder, RoundedCornerShape(16.dp))
                            .clickable {
                                uiState.collections.find {
                                    it.subtitle.contains(artist.name, ignoreCase = true)
                                }?.let(onOpenCollection)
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

            LibraryCategoryTab.FOLDERS -> {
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
                                val folderTracks = uiState.tracks.filter { it.folderPath == path }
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
                                .background(AudraAccentGold.copy(alpha = 0.16f))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Folder,
                                contentDescription = null,
                                tint = AudraAccentGold,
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
                                text = "$path • $count hi-res files",
                                style = MaterialTheme.typography.bodySmall,
                                color = AudraTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "FLAC/WAV",
                            style = MaterialTheme.typography.labelSmall,
                            color = AudraAccentCyan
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
                .height(160.dp),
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
