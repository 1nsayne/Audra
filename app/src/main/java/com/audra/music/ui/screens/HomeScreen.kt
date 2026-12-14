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
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import coil3.compose.AsyncImage
import com.audra.music.R
import com.audra.music.data.model.MusicCollection
import com.audra.music.data.model.Track
import com.audra.music.ui.components.AnimatedEqualizerBars
import com.audra.music.ui.components.AudraArtwork
import com.audra.music.ui.components.QualityBadge
import com.audra.music.ui.components.SourcePill
import com.audra.music.ui.components.TrackRow
import com.audra.music.ui.state.AudraUiState
import com.audra.music.ui.theme.AudraAccentYtRed
import com.audra.music.ui.theme.AudraGlassBorder
import com.audra.music.ui.theme.AudraSurfaceElevated
import com.audra.music.ui.theme.AudraTextPrimary
import com.audra.music.ui.theme.AudraTextSecondary
import java.util.Calendar

@Composable
fun HomeScreen(
    uiState: AudraUiState,
    bottomContentPadding: Dp,
    onPlayTrack: (Track) -> Unit,
    onOpenCollection: (MusicCollection) -> Unit,
    onPlayCollection: (MusicCollection, Boolean) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddToQueueNext: (Track) -> Unit,
    onRequestAudioPermission: () -> Unit,
    onSignInYouTube: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSearch: () -> Unit = {}
) {
    val featuredCollection = uiState.collections.firstOrNull()
    val jumpBackItems = uiState.collections.take(6)
    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "Good Morning"
            in 12..16 -> "Good Afternoon"
            in 17..21 -> "Good Evening"
            else -> "Late Night"
        }
    }
    val quickPicks = remember(uiState.history, uiState.exploreTracks, uiState.tracks) {
        (uiState.exploreTracks + uiState.tracks)
            .filter { !it.mediaUri.isNullOrBlank() || !it.youtubeVideoId.isNullOrBlank() }
            .distinctBy { it.id }
            .ifEmpty { uiState.tracks }
            .take(8)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 12.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        // Brand Header
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.audra_logo),
                    contentDescription = "Audra",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .border(0.8.dp, AudraGlassBorder, RoundedCornerShape(11.dp))
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Audra",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = AudraTextPrimary
                    )
                    Text(
                        text = uiState.settings.ytAccount?.let { "$greeting, ${it.name}" } ?: "$greeting • Listen Now",
                        style = MaterialTheme.typography.bodySmall,
                        color = AudraTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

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
                        tint = AudraTextPrimary,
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
                                color = AudraTextPrimary
                            )
                        }
                        else -> {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = "Settings & Profile",
                                tint = AudraTextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // Sign in with Google card when no YouTube Music account is connected
        if (!uiState.settings.ytMusicSignedIn) {
            item {
                Column(
                    modifier = Modifier
                        .padding(horizontal = 20.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color(0xFF1A1D2B),
                                    Color(0xFF221628),
                                    Color(0xFF171A24)
                                )
                            )
                        )
                        .border(0.85.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(20.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.10f))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountCircle,
                                contentDescription = null,
                                tint = AudraTextPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "No Connected Account",
                                style = MaterialTheme.typography.titleMedium,
                                color = AudraTextPrimary
                            )
                            Text(
                                text = "Sign in with Google to sync your YouTube Music playlists, Liked Songs & recommendations.",
                                style = MaterialTheme.typography.bodySmall,
                                color = AudraTextSecondary
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(Color.White)
                            .clickable(onClick = onSignInYouTube)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF4285F4))
                        ) {
                            Text(
                                text = "G",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = Color.White
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Sign in with Google",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = Color(0xFF111318)
                        )
                    }
                }
            }
        }

        // Jump Back In — 2x3 Glass Quick Grid
        if (!uiState.hasAudioPermission) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(horizontal = 20.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(AudraSurfaceElevated.copy(alpha = 0.92f))
                        .border(0.85.dp, Color(0xFF47D7FF).copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                        .clickable(onClick = onRequestAudioPermission)
                        .padding(14.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Connect Your Local Music",
                            style = MaterialTheme.typography.titleMedium,
                            color = AudraTextPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Grant audio access to scan and play songs stored on your phone with Media3.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AudraTextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Allow",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFF47D7FF)
                    )
                }
            }
        }

        if (jumpBackItems.isNotEmpty()) {
            item {
                Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                    Text(
                        text = "Jump Back In",
                        style = MaterialTheme.typography.titleLarge,
                        color = AudraTextPrimary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        jumpBackItems.chunked(2).forEach { pair ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                pair.forEach { col ->
                                    QuickGridTile(
                                        collection = col,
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
        }

        // Recently Played (real persistent listening history!)
        if (uiState.history.isNotEmpty()) {
            item {
                Column {
                    SectionHeader(
                        title = "Recently Played",
                        subtitle = "Pick up right where you left off",
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(uiState.history.take(12), key = { "hist_${it.id}" }) { track ->
                            val isActive = uiState.currentTrack.id == track.id
                            Column(
                                modifier = Modifier
                                    .width(124.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onPlayTrack(track) }
                            ) {
                                Box(modifier = Modifier.size(124.dp)) {
                                    AudraArtwork(
                                        spec = track.artwork,
                                        modifier = Modifier.size(124.dp),
                                        cornerRadius = 15.dp
                                    )
                                    if (isActive) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .matchParentSize()
                                                .clip(RoundedCornerShape(15.dp))
                                                .background(Color.Black.copy(alpha = 0.42f))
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
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (isActive) track.artwork.accentColor else AudraTextPrimary,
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
                        }
                    }
                }
            }
        }

        // Apple Music-Style Featured Hi-Res Spotlight Hero Card
        val featuredSample = featuredCollection?.trackIds?.firstOrNull()?.let { id ->
            uiState.tracks.find { it.id == id }
        } ?: uiState.tracks.firstOrNull() ?: uiState.exploreTracks.firstOrNull()
        if (featuredCollection != null && featuredSample != null) {
            item {
                Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                    Text(
                        text = "Hi-Res Spotlight",
                        style = MaterialTheme.typography.titleLarge,
                        color = AudraTextPrimary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    FeaturedHeroCard(
                        collection = featuredCollection,
                        sampleTrack = featuredSample,
                        onOpen = { onOpenCollection(featuredCollection) },
                        onPlay = { onPlayCollection(featuredCollection, false) },
                        onShuffle = { onPlayCollection(featuredCollection, true) }
                    )
                }
            }
        }

        // Studio Masters & Albums Carousel
        if (uiState.collections.isNotEmpty()) {
            item {
                Column {
                    SectionHeader(
                        title = "Albums & Playlists",
                        subtitle = "Local Library + YouTube Music & Spotify",
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(uiState.collections, key = { it.id }) { collection ->
                            CollectionSquareCard(
                                collection = collection,
                                onClick = { onOpenCollection(collection) }
                            )
                        }
                    }
                }
            }
        }

        // Quick Picks Track List
        item {
            Column {
                SectionHeader(
                    title = "Quick Picks",
                    subtitle = if (uiState.settings.ytMusicSignedIn) "Personalized from your library & YouTube Music"
                    else "Ready for hi-res playback",
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Column(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    quickPicks.forEach { track ->
                        TrackRow(
                            track = track,
                            isActive = uiState.currentTrack.id == track.id,
                            isPlaying = uiState.isPlaying,
                            showQualityBadge = uiState.settings.showBitrateBadges,
                            onClick = { onPlayTrack(track) },
                            onFavoriteClick = { onToggleFavorite(track.id) },
                            onMoreClick = { onAddToQueueNext(track) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickGridTile(
    collection: MusicCollection,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .height(58.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(AudraSurfaceElevated.copy(alpha = 0.86f))
            .border(0.75.dp, AudraGlassBorder, RoundedCornerShape(13.dp))
            .clickable(onClick = onClick)
    ) {
        AudraArtwork(
            spec = collection.artwork,
            modifier = Modifier.size(58.dp),
            cornerRadius = 12.dp,
            showGlassRim = false
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = collection.title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = AudraTextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(end = 10.dp)
        )
    }
}

@Composable
private fun FeaturedHeroCard(
    collection: MusicCollection,
    sampleTrack: Track,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    onShuffle: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        collection.artwork.primaryColor.copy(alpha = 0.48f),
                        collection.artwork.secondaryColor.copy(alpha = 0.72f),
                        Color(0xFF10121B)
                    )
                )
            )
            .border(0.85.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(24.dp))
            .clickable(onClick = onOpen)
            .padding(18.dp)
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                SourcePill(source = collection.source, extraText = "24-BIT MASTER")
                QualityBadge(format = sampleTrack.format, compact = true)
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                AudraArtwork(
                    spec = collection.artwork,
                    modifier = Modifier.size(106.dp),
                    cornerRadius = 18.dp
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = collection.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = collection.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = collection.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.65f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White)
                        .clickable(onClick = onPlay)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = Color.Black,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Play",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.Black
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.14f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
                        .clickable(onClick = onShuffle)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Shuffle",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White
                    )
                }
            }
        }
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
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        AudraArtwork(
            spec = collection.artwork,
            modifier = Modifier.size(152.dp),
            cornerRadius = 16.dp
        )
        Spacer(modifier = Modifier.height(9.dp))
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
