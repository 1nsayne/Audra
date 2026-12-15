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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Shuffle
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.audra.music.data.model.ArtistProfile
import com.audra.music.data.model.MusicCollection
import com.audra.music.data.model.SearchArtistResult
import com.audra.music.data.model.Track
import com.audra.music.ui.components.AnimatedEqualizerBars
import com.audra.music.ui.components.AudraArtwork
import com.audra.music.ui.components.AudraBackButton
import com.audra.music.ui.components.AudraShelfSkeletonRow
import com.audra.music.ui.components.AudraTrackRowSkeleton
import com.audra.music.ui.state.AudraUiState
import com.audra.music.ui.theme.LocalAudraPalette

private val ArtistTextPrimary: Color
    @Composable get() = LocalAudraPalette.current.textPrimary
private val ArtistSubtleGray: Color
    @Composable get() = LocalAudraPalette.current.textSecondary
private val ArtistCardBg: Color
    @Composable get() = LocalAudraPalette.current.surfaceBg
private val ArtistPillBg: Color
    @Composable get() = LocalAudraPalette.current.chipBg
private val ArtistDivider: Color
    @Composable get() = LocalAudraPalette.current.dividerColor

private val GENERIC_ARTIST_LABELS = setOf(
    "youtube music", "unknown artist", "unknown", "spotify artist", "song", "artist", "various artists"
)

/**
 * Splits multi-artist credits ("RAPROJECT SIX, MADAM SAUCE", "Uncle Dags & Fern.",
 * "Artist A feat. Artist B") into clean clickable artist names, matching YouTube Music behavior.
 */
fun splitArtistCredits(raw: String): List<String> {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return emptyList()
    val parts = trimmed
        .split(Regex("""\s*(?:,|•|\bfeat\.?\b|\bft\.?\b|\bfeaturing\b|&)\s*""", RegexOption.IGNORE_CASE))
        .map { it.trim().trimEnd(')', ']', '.').trimStart('(', '[') }
        .filter { it.isNotBlank() && it.lowercase() !in GENERIC_ARTIST_LABELS }
        .distinctBy { it.lowercase() }
    return if (parts.isNotEmpty()) parts
    else if (trimmed.lowercase() !in GENERIC_ARTIST_LABELS) listOf(trimmed)
    else emptyList()
}

@Composable
fun ArtistScreen(
    profile: ArtistProfile,
    uiState: AudraUiState,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onStartRadio: (Track) -> Unit,
    onExpandAllSongs: () -> Unit,
    onCollapseAllSongs: () -> Unit,
    onOpenCollection: (MusicCollection) -> Unit,
    onOpenRelatedArtist: (SearchArtistResult) -> Unit,
    onTrackMore: (Track) -> Unit
) {
    val palette = LocalAudraPalette.current
    val baseBg = palette.baseBg
    val isLoading = uiState.isLoadingArtist
    val showAllSongs = uiState.isShowingAllArtistSongs
    val isLoadingMoreSongs = uiState.isLoadingMoreArtistSongs
    var bioExpanded by remember(profile.name, profile.browseId) { mutableStateOf(false) }

    val initialPreviewCount = 5
    val displayedSongs = if (showAllSongs) profile.topSongs else profile.topSongs.take(initialPreviewCount)
    val canShowMore = profile.topSongs.size > initialPreviewCount ||
        (!profile.hasLoadedAllSongs && !uiState.settings.localOnlyMode) ||
        !profile.allSongsBrowseId.isNullOrBlank()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(baseBg)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomContentPadding)
        ) {
            // 1. YouTube Music–style Full-Bleed Artist Hero Banner
            item {
                val heroImage = profile.bannerUrl ?: profile.avatarUrl
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                        .background(if (palette.isLight) Color(0xFFE6E6EC) else Color(0xFF16161A))
                ) {
                    if (!heroImage.isNullOrBlank()) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(heroImage)
                                .crossfade(220)
                                .build(),
                            contentDescription = profile.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    // Top subtle scrim for status bar & back button legibility over hero artwork
                    if (!heroImage.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(100.dp)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color.Black.copy(alpha = 0.54f), Color.Transparent)
                                    )
                                )
                        )
                    }

                    // Smooth bottom fade into active theme background (Light / Dark / AMOLED)
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(195.dp)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        baseBg.copy(alpha = 0.80f),
                                        baseBg
                                    )
                                )
                            )
                    )

                    // Back Button
                    if (!heroImage.isNullOrBlank()) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .statusBarsPadding()
                                .padding(start = 14.dp, top = 10.dp)
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.48f))
                                .clickable(onClick = onBack)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = "Back",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .statusBarsPadding()
                                .padding(start = 14.dp, top = 10.dp)
                        ) {
                            AudraBackButton(onClick = onBack)
                        }
                    }

                    // Artist Title & Monthly Audience
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = profile.name,
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 34.sp,
                                letterSpacing = (-0.8).sp
                            ),
                            color = ArtistTextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (profile.subtitle.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = profile.subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ArtistSubtleGray,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // 2. YouTube Music Action Pills (Play | Shuffle | Radio)
            item {
                val hasSongs = profile.topSongs.isNotEmpty()
                val primaryFill = if (palette.isLight) Color(0xFF111114) else Color.White
                val primaryContent = if (palette.isLight) Color.White else Color.Black
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(CircleShape)
                            .background(if (hasSongs) primaryFill else primaryFill.copy(alpha = 0.25f))
                            .clickable(enabled = hasSongs) {
                                profile.topSongs.firstOrNull()?.let { first ->
                                    onPlayTrack(first, profile.topSongs)
                                }
                            }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Play",
                            tint = primaryContent,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Play",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = primaryContent
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(CircleShape)
                            .background(ArtistPillBg)
                            .border(0.75.dp, palette.borderColor, CircleShape)
                            .clickable(enabled = hasSongs) {
                                val shuffled = profile.topSongs.shuffled()
                                shuffled.firstOrNull()?.let { first ->
                                    onPlayTrack(first, shuffled)
                                }
                            }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = "Shuffle",
                            tint = ArtistTextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Shuffle",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = ArtistTextPrimary
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .height(42.dp)
                            .clip(CircleShape)
                            .background(ArtistPillBg)
                            .border(0.75.dp, palette.borderColor, CircleShape)
                            .clickable(enabled = hasSongs) {
                                profile.topSongs.firstOrNull()?.let { first -> onStartRadio(first) }
                            }
                            .padding(horizontal = 16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Radio,
                            contentDescription = "Radio",
                            tint = ArtistTextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Radio",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = ArtistTextPrimary
                        )
                    }
                }
            }

            // 3. Loading Shimmer State
            if (isLoading && profile.topSongs.isEmpty()) {
                item {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                    ) {
                        repeat(5) { AudraTrackRowSkeleton() }
                    }
                }
                item {
                    Spacer(modifier = Modifier.height(14.dp))
                    AudraShelfSkeletonRow(cardSize = 146.dp, count = 3)
                }
            }

            // 4. Top Songs
            if (profile.topSongs.isNotEmpty()) {
                item {
                    Text(
                        text = "Top songs",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        ),
                        color = ArtistTextPrimary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 6.dp)
                    )
                }

                itemsIndexed(
                    items = displayedSongs,
                    key = { idx, t -> "art_song_${t.id}_$idx" }
                ) { _, track ->
                    val isActive = uiState.currentTrack.id == track.id && uiState.hasActiveTrack
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPlayTrack(track, profile.topSongs) }
                            .padding(start = 18.dp, end = 6.dp, top = 7.dp, bottom = 7.dp)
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
                                    fontSize = 15.sp,
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold
                                ),
                                color = if (isActive) {
                                    if (palette.isLight) Color(0xFF137A37) else Color(0xFF1DB954)
                                } else ArtistTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            val secondary = buildString {
                                append(track.artist)
                                if (track.album.isNotBlank() && !track.album.equals("YouTube Music", ignoreCase = true)) {
                                    append(" • ")
                                    append(track.album)
                                }
                            }
                            Text(
                                text = secondary,
                                style = MaterialTheme.typography.bodySmall,
                                color = ArtistSubtleGray,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { onTrackMore(track) },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "More options",
                                tint = ArtistSubtleGray,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }

                // "Show all" / "Show less" Pill Directly Below Songs (YouTube Music style)
                if (showAllSongs && isLoadingMoreSongs) {
                    item(key = "artist_songs_loading") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 12.dp)
                        ) {
                            CircularProgressIndicator(
                                color = ArtistTextPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Loading all songs…",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = ArtistSubtleGray
                            )
                        }
                    }
                } else if (canShowMore && (!showAllSongs || profile.topSongs.size > initialPreviewCount)) {
                    item(key = "artist_songs_toggle") {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 10.dp)
                                .height(40.dp)
                                .clip(CircleShape)
                                .background(ArtistPillBg)
                                .border(0.75.dp, palette.borderColor, CircleShape)
                                .clickable {
                                    if (showAllSongs) onCollapseAllSongs() else onExpandAllSongs()
                                }
                        ) {
                            Text(
                                text = if (showAllSongs) "Show less" else "Show all",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = ArtistTextPrimary
                            )
                        }
                    }
                }
            }

            // 5. Albums Shelf
            if (profile.albums.isNotEmpty()) {
                item {
                    ArtistCollectionShelf(
                        title = "Albums",
                        collections = profile.albums,
                        onOpenCollection = onOpenCollection
                    )
                }
            }

            // 6. Singles & EPs Shelf
            if (profile.singles.isNotEmpty()) {
                item {
                    ArtistCollectionShelf(
                        title = "Singles & EPs",
                        collections = profile.singles,
                        onOpenCollection = onOpenCollection
                    )
                }
            }

            // 7. Fans Might Also Like (Circular Clickable Artists!)
            if (profile.relatedArtists.isNotEmpty()) {
                item {
                    Column(modifier = Modifier.padding(top = 24.dp)) {
                        Text(
                            text = "Fans might also like",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp
                            ),
                            color = ArtistTextPrimary,
                            modifier = Modifier.padding(horizontal = 18.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 18.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            items(profile.relatedArtists, key = { it.browseId }) { related ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .width(106.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onOpenRelatedArtist(related) }
                                        .padding(vertical = 4.dp)
                                ) {
                                    AudraArtwork(
                                        spec = related.artwork,
                                        shape = CircleShape,
                                        showGlassRim = false,
                                        modifier = Modifier.size(98.dp)
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = related.name,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp
                                        ),
                                        color = ArtistTextPrimary,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 8. About Bio Card
            if (profile.description.isNotBlank()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp)
                            .padding(top = 26.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(ArtistCardBg)
                            .border(0.75.dp, palette.borderColor, RoundedCornerShape(16.dp))
                            .clickable { bioExpanded = !bioExpanded }
                            .padding(16.dp)
                    ) {
                        Text(
                            text = "About",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = ArtistTextPrimary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = profile.description,
                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                            color = ArtistSubtleGray,
                            maxLines = if (bioExpanded) Int.MAX_VALUE else 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtistCollectionShelf(
    title: String,
    collections: List<MusicCollection>,
    onOpenCollection: (MusicCollection) -> Unit
) {
    Column(modifier = Modifier.padding(top = 24.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp
            ),
            color = ArtistTextPrimary,
            modifier = Modifier.padding(horizontal = 18.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(collections, key = { it.id }) { col ->
                Column(
                    modifier = Modifier
                        .width(146.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onOpenCollection(col) }
                ) {
                    AudraArtwork(
                        spec = col.artwork,
                        modifier = Modifier.size(146.dp),
                        cornerRadius = 8.dp,
                        showGlassRim = false
                    )
                    Spacer(modifier = Modifier.height(7.dp))
                    Text(
                        text = col.title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        ),
                        color = ArtistTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = col.subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = ArtistSubtleGray,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Clean YouTube Music–style sheet shown when tapping a multi-artist track
 * (e.g. "RAPROJECT SIX, MADAM SAUCE") so the user can choose which artist to open.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtistPickerBottomSheet(
    artists: List<String>,
    onDismiss: () -> Unit,
    onSelectArtist: (String) -> Unit
) {
    val palette = LocalAudraPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.elevatedBg,
        contentColor = palette.textPrimary,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Go to artist",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(ArtistCardBg)
                    .border(0.75.dp, palette.borderColor, RoundedCornerShape(16.dp))
            ) {
                artists.forEachIndexed { idx, artistName ->
                    if (idx > 0) {
                        HorizontalDivider(
                            color = ArtistDivider,
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onDismiss()
                                onSelectArtist(artistName)
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(ArtistPillBg)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = palette.textPrimary.copy(alpha = 0.85f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = artistName,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = ArtistSubtleGray,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}
