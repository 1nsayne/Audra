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
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stream
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.audra.music.data.model.AudioSource
import com.audra.music.data.model.GenreMood
import com.audra.music.data.model.MusicCollection
import com.audra.music.data.model.Track
import com.audra.music.data.repository.SampleCatalog
import com.audra.music.ui.components.AudraArtwork
import com.audra.music.ui.components.QualityBadge
import com.audra.music.ui.theme.AudraAccentCyan
import com.audra.music.ui.theme.AudraAccentYtRed
import com.audra.music.ui.theme.AudraGlassBorder
import com.audra.music.ui.theme.AudraSurfaceElevated
import com.audra.music.ui.theme.AudraTextPrimary
import com.audra.music.ui.theme.AudraTextSecondary

@Composable
fun ExploreScreen(
    uiState: com.audra.music.ui.state.AudraUiState,
    bottomContentPadding: Dp,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onOpenCollection: (MusicCollection) -> Unit,
    onToggleDownload: (Track) -> Unit,
    onTrackMore: (Track) -> Unit = {},
    onRefreshExplore: () -> Unit,
    onSignInYouTube: () -> Unit,
    onMoodClick: (String) -> Unit,
    onOpenSearch: () -> Unit = {}
) {
    val ytTracks = uiState.exploreTracks.ifEmpty {
        uiState.tracks.filter { it.source != AudioSource.LOCAL }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 16.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Explore",
                        style = MaterialTheme.typography.displaySmall,
                        color = AudraTextPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "YouTube Music streams, offline cache & studio picks",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AudraTextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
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

        // YouTube Music Account / Discovery Banner
        item {
            val ytAccount = uiState.settings.ytAccount
            val isSignedIn = uiState.settings.ytMusicSignedIn && ytAccount != null
            Box(
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xFF42101B),
                                Color(0xFF1A1228),
                                Color(0xFF101828)
                            )
                        )
                    )
                    .border(0.8.dp, AudraAccentYtRed.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
                    .clickable(enabled = !isSignedIn, onClick = onSignInYouTube)
                    .padding(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(AudraAccentYtRed.copy(alpha = 0.2f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Stream,
                            contentDescription = null,
                            tint = AudraAccentYtRed,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isSignedIn) "YouTube Music • ${ytAccount!!.name}" else "Sign in to YouTube Music",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (isSignedIn) {
                                "${uiState.ytLikedCount} liked songs & ${uiState.ytPlaylistCount} playlists synced with Audra"
                            } else {
                                "Tap to sign in and sync your Liked Songs, Playlists & personalized picks."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = AudraTextSecondary
                        )
                    }
                    if (!isSignedIn) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Sign In",
                            style = MaterialTheme.typography.labelLarge,
                            color = AudraAccentYtRed
                        )
                    }
                }
            }
        }

        // Moods & Genres Grid
        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                SectionHeader(title = "Moods & Genres")
                Spacer(modifier = Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SampleCatalog.moodsAndGenres.chunked(2).forEach { rowItems ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            rowItems.forEach { mood ->
                                MoodTile(
                                    mood = mood,
                                    onClick = { onMoodClick(mood.title) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Trending YouTube Music Streams with Offline Download toggle
        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SectionHeader(
                        title = "YouTube Music • Live & Offline",
                        subtitle = "Tap any song to stream or download for offline playback",
                        modifier = Modifier.weight(1f)
                    )
                    if (uiState.isLoadingExplore) {
                        CircularProgressIndicator(
                            color = AudraAccentCyan,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        IconButton(onClick = onRefreshExplore) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh explore",
                                tint = AudraAccentCyan
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ytTracks.forEach { track ->
                        val dlProgress = uiState.downloadProgress[track.id]
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(AudraSurfaceElevated.copy(alpha = 0.85f))
                                .border(0.75.dp, AudraGlassBorder, RoundedCornerShape(16.dp))
                                .clickable { onPlayTrack(track, ytTracks) }
                                .padding(10.dp)
                        ) {
                            AudraArtwork(
                                spec = track.artwork,
                                modifier = Modifier.size(54.dp),
                                cornerRadius = 12.dp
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
                                Spacer(modifier = Modifier.height(3.dp))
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
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    CircularProgressIndicator(
                                        progress = { dlProgress },
                                        color = AudraAccentCyan,
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            } else {
                                IconButton(onClick = { onToggleDownload(track) }) {
                                    Icon(
                                        imageVector = if (track.isDownloaded) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                                        contentDescription = "Download",
                                        tint = if (track.isDownloaded) AudraAccentCyan else AudraTextSecondary
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onTrackMore(track) },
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
            }
        }

        // Featured Artists Carousel
        item {
            Column {
                SectionHeader(
                    title = "Featured Artists",
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(uiState.artists, key = { it.id }) { artist ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(104.dp)
                                .clickable {
                                    uiState.collections.find {
                                        it.subtitle.contains(artist.name, ignoreCase = true)
                                    }?.let(onOpenCollection)
                                }
                        ) {
                            AudraArtwork(
                                spec = artist.artwork,
                                modifier = Modifier.size(92.dp),
                                shape = CircleShape
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = artist.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = AudraTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = artist.monthlyListeners.removeSuffix(" monthly listeners"),
                                style = MaterialTheme.typography.bodySmall,
                                color = AudraTextSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MoodTile(
    mood: GenreMood,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(78.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.linearGradient(listOf(mood.startColor, mood.endColor))
            )
            .border(0.75.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Column(
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxSize()
        ) {
            Text(
                text = mood.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = mood.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.8f),
                maxLines = 1
            )
        }
    }
}
