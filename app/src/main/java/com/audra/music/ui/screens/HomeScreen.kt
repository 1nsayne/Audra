package com.audra.music.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.audra.music.R
import com.audra.music.data.model.AudioSource
import com.audra.music.data.model.MusicCollection
import com.audra.music.data.model.Track
import com.audra.music.ui.components.AnimatedEqualizerBars
import com.audra.music.ui.components.AudraArtwork
import com.audra.music.ui.state.AudraUiState
import com.audra.music.ui.theme.AudraGlassBorder
import com.audra.music.ui.theme.AudraTextPrimary
import com.audra.music.ui.theme.AudraTextSecondary

private enum class HomeFilterChip(val label: String) {
    ALL("All"),
    MUSIC("Music"),
    PLAYLISTS("Playlists"),
    LOCAL("Local")
}

private val HomeMoodChips = listOf("Relax", "Energize", "Focus", "Workout", "Late Night")
private val HomeTileSurface = Color(0xFF1F2024)
private val HomeChipSurface = Color(0xFF1C1D21)
private val HomeSubtleGray = Color(0xFF9A9AA2)

@Composable
fun HomeScreen(
    uiState: AudraUiState,
    bottomContentPadding: Dp,
    onPlayTrack: (Track) -> Unit,
    onPlayTrackWithQueue: (Track, List<Track>, String) -> Unit = { t, _, _ -> onPlayTrack(t) },
    onOpenCollection: (MusicCollection) -> Unit,
    onPlayCollection: (MusicCollection, Boolean) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddToQueueNext: (Track) -> Unit,
    onRequestAudioPermission: () -> Unit,
    onSignInYouTube: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSearch: () -> Unit = {},
    onSelectMood: (String) -> Unit = {}
) {
    var selectedChip by remember { mutableStateOf(HomeFilterChip.ALL) }

    val filteredCollections = remember(uiState.collections, selectedChip) {
        when (selectedChip) {
            HomeFilterChip.LOCAL -> uiState.collections.filter { it.source == AudioSource.LOCAL }
            else -> uiState.collections
        }
    }

    val spotifyGridItems = remember(filteredCollections) { filteredCollections.take(8) }

    val quickPicks = remember(uiState.exploreTracks, uiState.tracks, selectedChip) {
        val pool = when (selectedChip) {
            HomeFilterChip.LOCAL -> uiState.tracks.filter { it.source == AudioSource.LOCAL }
            else -> (uiState.exploreTracks + uiState.tracks)
        }
        pool.filter { !it.mediaUri.isNullOrBlank() || !it.youtubeVideoId.isNullOrBlank() }
            .distinctBy { it.id }
            .take(16)
    }

    val listenAgainTracks = remember(uiState.history, selectedChip) {
        when (selectedChip) {
            HomeFilterChip.LOCAL -> uiState.history.filter { it.source == AudioSource.LOCAL }
            else -> uiState.history
        }.take(12)
    }

    val accountNameUpper = uiState.settings.ytAccount?.name?.uppercase()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 10.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        // 1. Clean Top Header: Brand Logo + Wordmark on left | Borderless Search + Compact Profile Avatar on right
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.audra_logo),
                    contentDescription = "Audra",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(9.dp))
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Audra",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 23.sp,
                        letterSpacing = (-0.5).sp
                    ),
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )

                val signedInAccount = uiState.settings.ytAccount.takeIf { uiState.settings.ytMusicSignedIn }
                val avatarUrl = signedInAccount?.avatarUrl

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onOpenSearch)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Search",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF1A1A1E))
                        .border(
                            width = 0.85.dp,
                            color = if (!avatarUrl.isNullOrBlank()) Color.White.copy(alpha = 0.22f) else AudraGlassBorder,
                            shape = CircleShape
                        )
                        .clickable(onClick = onOpenSettings)
                ) {
                    when {
                        !avatarUrl.isNullOrBlank() -> {
                            AsyncImage(
                                model = avatarUrl,
                                contentDescription = "Settings & Profile",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        signedInAccount != null && signedInAccount.name.isNotBlank() -> {
                            Text(
                                text = signedInAccount.name.take(1).uppercase(),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                        else -> {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = "Settings & Profile",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // 2. Spotify + YouTube Music Filter & Mood Pill Strip
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(HomeFilterChip.entries) { chip ->
                    val selected = chip == selectedChip
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .height(34.dp)
                            .clip(CircleShape)
                            .background(if (selected) Color.White else HomeChipSurface)
                            .border(
                                width = if (selected) 0.dp else 0.6.dp,
                                color = if (selected) Color.Transparent else Color.White.copy(alpha = 0.08f),
                                shape = CircleShape
                            )
                            .clickable { selectedChip = chip }
                            .padding(horizontal = 15.dp)
                    ) {
                        Text(
                            text = chip.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 13.sp
                            ),
                            color = if (selected) Color.Black else Color.White
                        )
                    }
                }
                items(HomeMoodChips) { mood ->
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .height(34.dp)
                            .clip(CircleShape)
                            .background(HomeChipSurface)
                            .border(0.6.dp, Color.White.copy(alpha = 0.08f), CircleShape)
                            .clickable { onSelectMood(mood) }
                            .padding(horizontal = 15.dp)
                    ) {
                        Text(
                            text = mood,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.sp
                            ),
                            color = Color.White
                        )
                    }
                }
            }
        }

        // 3. Compact Account / Local Music Setup Prompts (only shown when needed)
        if (!uiState.settings.ytMusicSignedIn) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(horizontal = 18.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(Color(0xFF1A1D28), Color(0xFF211726))
                            )
                        )
                        .border(0.75.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
                        .clickable(onClick = onSignInYouTube)
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccountCircle,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Connect YouTube Music",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White
                        )
                        Text(
                            text = "Sync playlists, Liked Songs & picks",
                            style = MaterialTheme.typography.bodySmall,
                            color = HomeSubtleGray,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White)
                            .padding(horizontal = 13.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = "Sign in",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.Black
                        )
                    }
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
                        .clip(RoundedCornerShape(14.dp))
                        .background(HomeTileSurface)
                        .clickable(onClick = onRequestAudioPermission)
                        .padding(horizontal = 14.dp, vertical = 11.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Allow local music access",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White
                        )
                        Text(
                            text = "Play FLAC, WAV & MP3 stored on your phone",
                            style = MaterialTheme.typography.bodySmall,
                            color = HomeSubtleGray
                        )
                    }
                    Text(
                        text = "Allow",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFF1DB954)
                    )
                }
            }
        }

        // 4. Spotify-Style Compact 2-Column Shortcut Grid (sits right at top under filter pills!)
        if (spotifyGridItems.isNotEmpty() && selectedChip != HomeFilterChip.MUSIC) {
            item {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 18.dp)
                ) {
                    spotifyGridItems.chunked(2).forEach { pair ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            pair.forEach { col ->
                                SpotifyShortcutTile(
                                    collection = col,
                                    isActive = col.trackIds.contains(uiState.currentTrack.id) && uiState.hasActiveTrack,
                                    isPlaying = uiState.isPlaying,
                                    onClick = { onOpenCollection(col) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // 5. YouTube Music-Style "Listen again" Carousel (from real listening history)
        if (listenAgainTracks.isNotEmpty() && selectedChip != HomeFilterChip.PLAYLISTS) {
            item {
                Column {
                    YtMusicSectionHeader(
                        eyebrow = accountNameUpper ?: "RECENTLY PLAYED",
                        title = "Listen again",
                        actionLabel = "Play all",
                        onActionClick = {
                            onPlayTrackWithQueue(listenAgainTracks.first(), listenAgainTracks, "Listen again")
                        },
                        modifier = Modifier.padding(horizontal = 18.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(listenAgainTracks, key = { "la_${it.id}" }) { track ->
                            val isActive = uiState.currentTrack.id == track.id && uiState.hasActiveTrack
                            Column(
                                modifier = Modifier
                                    .width(116.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        onPlayTrackWithQueue(track, listenAgainTracks, "Listen again")
                                    }
                            ) {
                                Box(modifier = Modifier.size(116.dp)) {
                                    AudraArtwork(
                                        spec = track.artwork,
                                        modifier = Modifier.size(116.dp),
                                        cornerRadius = 10.dp,
                                        showGlassRim = false
                                    )
                                    if (isActive) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .matchParentSize()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(Color.Black.copy(alpha = 0.45f))
                                        ) {
                                            AnimatedEqualizerBars(
                                                isPlaying = uiState.isPlaying,
                                                color = Color.White,
                                                maxHeight = 20.dp
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(7.dp))
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp
                                    ),
                                    color = if (isActive) track.artwork.accentColor else Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = track.artist,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                    color = HomeSubtleGray,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // 6. YouTube Music Signature "Quick picks" — Horizontally Swipeable 4-Song Columns!
        if (quickPicks.isNotEmpty() && selectedChip != HomeFilterChip.PLAYLISTS) {
            item {
                val pages = remember(quickPicks) { quickPicks.chunked(4) }
                Column {
                    YtMusicSectionHeader(
                        eyebrow = "START RADIO FROM A SONG",
                        title = "Quick picks",
                        actionLabel = "Play all",
                        onActionClick = {
                            onPlayTrackWithQueue(quickPicks.first(), quickPicks, "Quick picks")
                        },
                        modifier = Modifier.padding(horizontal = 18.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(pages) { pageTracks ->
                            Column(
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.width(314.dp)
                            ) {
                                pageTracks.forEach { track ->
                                    QuickPickCompactRow(
                                        track = track,
                                        isActive = uiState.currentTrack.id == track.id && uiState.hasActiveTrack,
                                        isPlaying = uiState.isPlaying,
                                        onPlay = {
                                            // "START RADIO FROM A SONG" — starts real genre/band Radio!
                                            onPlayTrack(track)
                                        },
                                        onMore = { onAddToQueueNext(track) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 7. Spotify-Style Editorial "Your playlists & albums" Large Square Carousel
        if (filteredCollections.isNotEmpty() && selectedChip != HomeFilterChip.MUSIC) {
            item {
                Column {
                    YtMusicSectionHeader(
                        eyebrow = "JUMP BACK INTO",
                        title = "Your playlists & albums",
                        modifier = Modifier.padding(horizontal = 18.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(filteredCollections, key = { "ed_${it.id}" }) { collection ->
                            SpotifyEditorialCard(
                                collection = collection,
                                onOpen = { onOpenCollection(collection) },
                                onQuickPlay = { onPlayCollection(collection, false) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun YtMusicSectionHeader(
    eyebrow: String? = null,
    title: String,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.weight(1f)) {
            if (!eyebrow.isNullOrBlank()) {
                Text(
                    text = eyebrow,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                        letterSpacing = 0.8.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = HomeSubtleGray
                )
                Spacer(modifier = Modifier.height(2.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 21.sp,
                    letterSpacing = (-0.3).sp
                ),
                color = Color.White
            )
        }
        if (!actionLabel.isNullOrBlank() && onActionClick != null) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .border(0.75.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun SpotifyShortcutTile(
    collection: MusicCollection,
    isActive: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .height(54.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(HomeTileSurface)
            .clickable(onClick = onClick)
    ) {
        AudraArtwork(
            spec = collection.artwork,
            modifier = Modifier.size(54.dp),
            cornerRadius = 0.dp,
            showGlassRim = false
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = collection.title,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                lineHeight = 16.sp
            ),
            color = if (isActive) Color(0xFF1DB954) else Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
        )
        if (isActive) {
            AnimatedEqualizerBars(
                isPlaying = isPlaying,
                color = Color(0xFF1DB954),
                maxHeight = 14.dp,
                modifier = Modifier.padding(end = 10.dp)
            )
        }
    }
}

@Composable
private fun QuickPickCompactRow(
    track: Track,
    isActive: Boolean,
    isPlaying: Boolean,
    onPlay: () -> Unit,
    onMore: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onPlay)
            .padding(vertical = 5.dp)
    ) {
        Box(modifier = Modifier.size(50.dp)) {
            AudraArtwork(
                spec = track.artwork,
                modifier = Modifier.size(50.dp),
                cornerRadius = 8.dp,
                showGlassRim = false
            )
            if (isActive) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .matchParentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.5f))
                ) {
                    AnimatedEqualizerBars(isPlaying = isPlaying, color = Color.White, maxHeight = 16.dp)
                }
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = if (isActive) track.artwork.accentColor else Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = track.artist,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = HomeSubtleGray,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(
            onClick = onMore,
            modifier = Modifier.size(34.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = "More",
                tint = HomeSubtleGray,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
private fun SpotifyEditorialCard(
    collection: MusicCollection,
    onOpen: () -> Unit,
    onQuickPlay: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(154.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onOpen)
    ) {
        Box(modifier = Modifier.size(154.dp)) {
            AudraArtwork(
                spec = collection.artwork,
                modifier = Modifier.size(154.dp),
                cornerRadius = 10.dp,
                showGlassRim = false
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.72f))
                    .clickable(onClick = onQuickPlay)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Play ${collection.title}",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = collection.title,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp
            ),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = collection.subtitle,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
            color = HomeSubtleGray,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun CollectionSquareCard(
    collection: MusicCollection,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .width(152.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        AudraArtwork(
            spec = collection.artwork,
            modifier = Modifier.size(152.dp),
            cornerRadius = 12.dp,
            showGlassRim = false
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = collection.title,
            style = MaterialTheme.typography.titleMedium,
            color = AudraTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = collection.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = AudraTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = AudraTextPrimary
        )
        if (subtitle != null) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = AudraTextSecondary
            )
        }
    }
}
