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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.audra.music.data.model.AudioSource
import com.audra.music.data.model.LibrarySourceFilter
import com.audra.music.data.model.MusicCollection
import com.audra.music.data.model.Track
import com.audra.music.data.repository.SampleCatalog
import com.audra.music.ui.components.AudraArtwork
import com.audra.music.ui.components.AudraFilterChip
import com.audra.music.ui.components.AudraTrackRowSkeleton
import com.audra.music.ui.components.QualityBadge
import com.audra.music.ui.components.TrackRow
import com.audra.music.ui.state.AudraUiState
import com.audra.music.ui.theme.AudraAccentCyan
import com.audra.music.ui.theme.AudraGlassBorder
import com.audra.music.ui.theme.AudraSurfaceElevated
import com.audra.music.ui.theme.AudraTextPrimary
import com.audra.music.ui.theme.AudraTextSecondary
import com.audra.music.ui.theme.AudraTextTertiary
import com.audra.music.ui.theme.LocalAudraPalette

@Composable
fun SearchScreen(
    uiState: AudraUiState,
    bottomContentPadding: Dp,
    onQueryChange: (String) -> Unit,
    onSourceFilterChange: (LibrarySourceFilter) -> Unit,
    onClearRecent: () -> Unit,
    onPlayTrack: (Track, List<Track>?) -> Unit,
    onOpenCollection: (MusicCollection) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleDownload: (Track) -> Unit,
    onAddToQueueNext: (Track) -> Unit,
    onBack: () -> Unit = {}
) {
    val accent = LocalAudraPalette.current.primaryGlow
    val q = uiState.searchQuery.trim()

    val matchedTracks = uiState.tracks.filter { track ->
        val sourceOk = when (uiState.searchFilterSource) {
            LibrarySourceFilter.ALL -> true
            LibrarySourceFilter.LOCAL -> track.source == AudioSource.LOCAL
            LibrarySourceFilter.YOUTUBE_MUSIC -> track.source == AudioSource.YOUTUBE_MUSIC
            LibrarySourceFilter.DOWNLOADED -> track.isDownloaded
        }
        sourceOk && (q.isEmpty() ||
            track.title.contains(q, ignoreCase = true) ||
            track.artist.contains(q, ignoreCase = true) ||
            track.album.contains(q, ignoreCase = true) ||
            track.format.codec.contains(q, ignoreCase = true))
    }

    val matchedCollections = uiState.collections.filter { col ->
        q.isNotEmpty() && (col.title.contains(q, ignoreCase = true) || col.subtitle.contains(q, ignoreCase = true))
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 16.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF161618))
                        .border(0.8.dp, AudraGlassBorder, CircleShape)
                        .clickable(onClick = onBack)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Back",
                        tint = AudraTextPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Search",
                    style = MaterialTheme.typography.displaySmall,
                    color = AudraTextPrimary
                )
            }
        }

        // Glass Pill Search Bar
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(AudraSurfaceElevated)
                    .border(0.85.dp, AudraGlassBorder, RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search",
                    tint = AudraTextSecondary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (uiState.searchQuery.isEmpty()) {
                        Text(
                            text = "Songs, artists, FLAC, YouTube Music...",
                            style = MaterialTheme.typography.bodyLarge,
                            color = AudraTextTertiary
                        )
                    }
                    BasicTextField(
                        value = uiState.searchQuery,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = AudraTextPrimary),
                        cursorBrush = SolidColor(accent),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (uiState.searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { onQueryChange("") },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear",
                            tint = AudraTextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Source Filter Scope
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(LibrarySourceFilter.entries) { filter ->
                    AudraFilterChip(
                        label = filter.label,
                        selected = uiState.searchFilterSource == filter,
                        accentColor = accent,
                        onClick = { onSourceFilterChange(filter) }
                    )
                }
            }
        }

        if (q.isEmpty()) {
            // Recent Searches
            if (uiState.recentSearches.isNotEmpty()) {
                item {
                    Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Recent Searches",
                                style = MaterialTheme.typography.titleMedium,
                                color = AudraTextPrimary
                            )
                            Text(
                                text = "Clear",
                                style = MaterialTheme.typography.labelLarge,
                                color = accent,
                                modifier = Modifier.clickable(onClick = onClearRecent)
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(uiState.recentSearches) { recent ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.07f))
                                        .border(0.75.dp, AudraGlassBorder, CircleShape)
                                        .clickable { onQueryChange(recent) }
                                        .padding(horizontal = 12.dp, vertical = 7.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.History,
                                        contentDescription = null,
                                        tint = AudraTextSecondary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = recent,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AudraTextPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Browse Categories
            item {
                Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                    SectionHeader(title = "Browse Categories")
                    Spacer(modifier = Modifier.height(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SampleCatalog.moodsAndGenres.chunked(2).forEach { pair ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                pair.forEach { mood ->
                                    MoodTile(
                                        mood = mood,
                                        onClick = { onQueryChange(mood.title.substringBefore(" ")) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Matching Collections
            if (matchedCollections.isNotEmpty()) {
                item {
                    Column {
                        SectionHeader(
                            title = "Albums & Playlists",
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            items(matchedCollections, key = { it.id }) { col ->
                                CollectionSquareCard(collection = col, onClick = { onOpenCollection(col) })
                            }
                        }
                    }
                }
            }

            // Live YouTube Music Search Results
            if (uiState.searchFilterSource == LibrarySourceFilter.ALL || uiState.searchFilterSource == LibrarySourceFilter.YOUTUBE_MUSIC) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                    ) {
                        SectionHeader(
                            title = "YouTube Music (${uiState.ytSearchResults.size})",
                            subtitle = "Live streaming & offline download"
                        )
                        if (uiState.isSearchingYt) {
                            CircularProgressIndicator(
                                color = AudraAccentCyan,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                if (uiState.isSearchingYt && uiState.ytSearchResults.isEmpty()) {
                    items(5) {
                        AudraTrackRowSkeleton(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp),
                            artSize = 48.dp
                        )
                    }
                }

                items(uiState.ytSearchResults, key = { "ytsearch_${it.id}" }) { track ->
                    val dlProgress = uiState.downloadProgress[track.id]
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(AudraSurfaceElevated.copy(alpha = 0.72f))
                            .clickable { onPlayTrack(track, uiState.ytSearchResults) }
                            .padding(10.dp)
                    ) {
                        AudraArtwork(
                            spec = track.artwork,
                            modifier = Modifier.size(48.dp),
                            cornerRadius = 10.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = AudraTextPrimary,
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
                                QualityBadge(format = track.format, compact = true)
                            }
                        }
                        if (dlProgress != null) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(38.dp)) {
                                CircularProgressIndicator(
                                    progress = { dlProgress },
                                    color = AudraAccentCyan,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        } else {
                            IconButton(
                                onClick = { onToggleDownload(track) },
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(
                                    imageVector = if (track.isDownloaded) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                                    contentDescription = "Download offline",
                                    tint = if (track.isDownloaded) AudraAccentCyan else AudraTextSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = { onAddToQueueNext(track) },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Track options",
                                tint = AudraTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Matching Library / Local Tracks
            item {
                SectionHeader(
                    title = "In Your Library (${matchedTracks.size})",
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }

            if (matchedTracks.isEmpty() && uiState.ytSearchResults.isEmpty() && !uiState.isSearchingYt) {
                item {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp)
                    ) {
                        Text(
                            text = "No matches for \"$q\" in ${uiState.searchFilterSource.label}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = AudraTextSecondary
                        )
                    }
                }
            } else {
                items(matchedTracks, key = { "lib_${it.id}" }) { track ->
                    TrackRow(
                        track = track,
                        isActive = uiState.currentTrack.id == track.id,
                        isPlaying = uiState.isPlaying,
                        showQualityBadge = uiState.settings.showBitrateBadges,
                        onClick = { onPlayTrack(track, matchedTracks) },
                        onFavoriteClick = { onToggleFavorite(track.id) },
                        onMoreClick = { onAddToQueueNext(track) },
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }
            }
        }
    }
}
