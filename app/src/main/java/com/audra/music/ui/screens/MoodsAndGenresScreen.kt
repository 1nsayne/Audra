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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.audra.music.data.model.MoodGenreItem
import com.audra.music.data.model.MusicCollection
import com.audra.music.data.model.Track
import com.audra.music.ui.components.AnimatedEqualizerBars
import com.audra.music.ui.components.AudraArtwork
import com.audra.music.ui.components.AudraShelfSkeletonRow
import com.audra.music.ui.components.AudraShimmerBox
import com.audra.music.ui.components.AudraTrackRowSkeleton
import com.audra.music.ui.state.AudraUiState
import com.audra.music.ui.theme.LocalAudraLayout
import com.audra.music.ui.theme.LocalAudraPalette
import com.audra.music.ui.theme.AudraAccentCyan
import com.audra.music.ui.theme.AudraObsidian
import com.audra.music.ui.theme.AudraTextPrimary

private val MoodCardSurface: Color
    @Composable get() = LocalAudraPalette.current.surfaceBg
private val MoodSubtleGray: Color
    @Composable get() = LocalAudraPalette.current.textSecondary

private enum class MoodFilterTab(val label: String) {
    ALL("All"),
    MOODS("Moods & moments"),
    GENRES("Genres")
}

internal fun prioritizeMoodGenreItems(
    items: List<MoodGenreItem>,
    countryCode: String
): List<MoodGenreItem> {
    val priorityOrder = buildList {
        if (countryCode.equals("PH", ignoreCase = true)) add("opm")
        addAll(
            listOf(
                "pop", "rock", "chill", "r&b", "hip-hop", "indie", "k-pop",
                "workout", "focus", "romance", "feel good", "party", "sad",
                "folk", "dance", "energize", "commute", "sleep", "j-pop", "jazz"
            )
        )
    }
    return items.sortedBy { item ->
        val lower = item.title.lowercase()
        val idx = priorityOrder.indexOfFirst { key -> lower.contains(key) }
        if (idx >= 0) idx else 100
    }
}

@Composable
fun MoodsAndGenresScreen(
    uiState: AudraUiState,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onSelectCategory: (MoodGenreItem) -> Unit,
    onRefresh: () -> Unit
) {
    var selectedFilter by remember { mutableStateOf(MoodFilterTab.ALL) }
    val countryLabel = uiState.countryName.ifBlank { uiState.countryCode }

    val moods = remember(uiState.exploreMoodsAndGenres) {
        uiState.exploreMoodsAndGenres.filter {
            it.section.contains("mood", ignoreCase = true) ||
                it.section.contains("moment", ignoreCase = true)
        }
    }
    val genres = remember(uiState.exploreMoodsAndGenres, uiState.countryCode) {
        val raw = uiState.exploreMoodsAndGenres.filter {
            !it.section.contains("mood", ignoreCase = true) &&
                !it.section.contains("moment", ignoreCase = true)
        }
        prioritizeMoodGenreItems(raw, uiState.countryCode)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 10.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        // Header
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable(onClick = onBack)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Back",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Moods & genres",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 23.sp,
                            letterSpacing = (-0.4).sp
                        ),
                        color = Color.White
                    )
                    Text(
                        text = countryLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                        color = MoodSubtleGray
                    )
                }

                if (uiState.isLoadingExplore) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onRefresh)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh",
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // Filter Pills
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(MoodFilterTab.entries) { tab ->
                    val active = selectedFilter == tab
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (active) Color.White else MoodCardSurface)
                            .clickable { selectedFilter = tab }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 13.sp
                            ),
                            color = if (active) Color.Black else Color.White
                        )
                    }
                }
            }
        }

        if (uiState.exploreMoodsAndGenres.isEmpty() && uiState.isLoadingExplore) {
            item {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(horizontal = 18.dp)
                ) {
                    repeat(6) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            AudraShimmerBox(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp),
                                shape = RoundedCornerShape(10.dp)
                            )
                            AudraShimmerBox(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp),
                                shape = RoundedCornerShape(10.dp)
                            )
                        }
                    }
                }
            }
        }

        // Moods & moments 2-column grid
        if ((selectedFilter == MoodFilterTab.ALL || selectedFilter == MoodFilterTab.MOODS) && moods.isNotEmpty()) {
            item {
                MoodGenreGridSection(
                    title = "Moods & moments",
                    items = moods,
                    onSelect = onSelectCategory
                )
            }
        }

        // Genres 2-column grid
        if ((selectedFilter == MoodFilterTab.ALL || selectedFilter == MoodFilterTab.GENRES) && genres.isNotEmpty()) {
            item {
                MoodGenreGridSection(
                    title = "Genres",
                    items = genres,
                    onSelect = onSelectCategory
                )
            }
        }
    }
}

@Composable
private fun MoodGenreGridSection(
    title: String,
    items: List<MoodGenreItem>,
    onSelect: (MoodGenreItem) -> Unit
) {
    Column(modifier = Modifier.padding(horizontal = 18.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp
            ),
            color = Color.White
        )
        Spacer(modifier = Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val cols = LocalAudraLayout.current.gridColumns
            items.chunked(cols).forEach { rowItems ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    rowItems.forEach { item ->
                        MoodStripeTile(
                            title = item.title,
                            stripeColor = item.stripeColor,
                            onClick = { onSelect(item) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(cols - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
internal fun MoodStripeTile(
    title: String,
    stripeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MoodCardSurface)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .width(5.dp)
                .fillMaxHeight()
                .background(stripeColor)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp
            ),
            color = AudraTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(end = 10.dp)
        )
    }
}

@Composable
fun MoodCategoryDetailScreen(
    category: MoodGenreItem,
    uiState: AudraUiState,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onOpenCollection: (MusicCollection) -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onPlayAllTracks: (List<Track>, String) -> Unit,
    onTrackMore: (Track) -> Unit
) {
    val countryLabel = uiState.countryName.ifBlank { uiState.countryCode }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        category.stripeColor.copy(alpha = 0.28f),
                        Color(0xFF141418),
                        AudraObsidian
                    )
                )
            )
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(top = 10.dp, bottom = bottomContentPadding),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // Top bar + big category header
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.35f))
                            .clickable(onClick = onBack)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "Back",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(5.dp)
                                .height(30.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(category.stripeColor)
                        )
                        Column {
                            Text(
                                text = "${category.section.uppercase()} · ${countryLabel.uppercase()}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.5.sp,
                                    letterSpacing = 0.8.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = Color.White.copy(alpha = 0.72f)
                            )
                            Text(
                                text = category.title,
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 28.sp,
                                    letterSpacing = (-0.6).sp
                                ),
                                color = Color.White
                            )
                        }
                    }
                }
            }

            if (uiState.isLoadingMoodCategory && uiState.moodCategoryShelves.isEmpty() && uiState.moodCategoryTracks.isEmpty()) {
                item {
                    AudraShelfSkeletonRow(cardSize = 152.dp, count = 3)
                }
                item {
                    AudraShelfSkeletonRow(cardSize = 152.dp, count = 3)
                }
                item {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 18.dp)
                    ) {
                        AudraShimmerBox(
                            modifier = Modifier
                                .width(150.dp)
                                .height(19.dp),
                            shape = RoundedCornerShape(6.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        repeat(4) { AudraTrackRowSkeleton() }
                    }
                }
            }

            // Curated YouTube Music Shelves (Spotlight, Featured playlists, Community playlists)
            items(uiState.moodCategoryShelves, key = { "${category.params}_${it.title}" }) { shelf ->
                Column {
                    Text(
                        text = shelf.title,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        ),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 18.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(shelf.collections, key = { it.id }) { col ->
                            CollectionSquareCard(
                                collection = col,
                                onClick = { onOpenCollection(col) }
                            )
                        }
                    }
                }
            }

            // Quick Playable Songs in this Mood/Genre
            if (uiState.moodCategoryTracks.isNotEmpty()) {
                item {
                    val pages = remember(uiState.moodCategoryTracks) {
                        uiState.moodCategoryTracks.take(12).chunked(4)
                    }
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp)
                        ) {
                            Text(
                                text = "Popular in ${category.title}",
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 20.sp
                                ),
                                color = Color.White
                            )
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .border(0.75.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                                    .clickable {
                                        onPlayAllTracks(uiState.moodCategoryTracks, category.title)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = "Play all",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = Color.White
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        val colWidth = LocalAudraLayout.current.wideColumnCardWidth
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 18.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            itemsIndexed(pages) { _, pageTracks ->
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.width(colWidth)
                                ) {
                                    pageTracks.forEach { track ->
                                        val isActive = uiState.currentTrack.id == track.id && uiState.hasActiveTrack
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { onPlayTrack(track, uiState.moodCategoryTracks) }
                                                .padding(vertical = 4.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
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
                                                            .size(50.dp)
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .background(Color.Black.copy(alpha = 0.55f))
                                                    ) {
                                                        AnimatedEqualizerBars(
                                                            isPlaying = uiState.isPlaying,
                                                            color = Color(0xFF1DB954),
                                                            maxHeight = 14.dp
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
                                                        fontWeight = FontWeight.SemiBold
                                                    ),
                                                    color = if (isActive) Color(0xFF1DB954) else Color.White,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                ) {
                                                    if (track.isDownloaded) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.DownloadDone,
                                                            contentDescription = "Offline",
                                                            tint = AudraAccentCyan,
                                                            modifier = Modifier.size(13.dp)
                                                        )
                                                    }
                                                    Text(
                                                        text = track.artist,
                                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                                        color = MoodSubtleGray,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            IconButton(
                                                onClick = { onTrackMore(track) },
                                                modifier = Modifier.size(34.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.MoreVert,
                                                    contentDescription = "More",
                                                    tint = MoodSubtleGray,
                                                    modifier = Modifier.size(19.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
