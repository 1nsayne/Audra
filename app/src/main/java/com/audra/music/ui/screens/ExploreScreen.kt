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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Nightlight
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.audra.music.data.model.AudioSource
import com.audra.music.data.model.GenreMood
import com.audra.music.data.model.MoodGenreItem
import com.audra.music.data.model.MusicCollection
import com.audra.music.data.model.Track
import com.audra.music.data.repository.SampleCatalog
import com.audra.music.ui.components.AnimatedEqualizerBars
import com.audra.music.ui.components.AudraArtwork
import com.audra.music.ui.components.AudraShelfSkeletonRow
import com.audra.music.ui.components.AudraShimmerBox
import com.audra.music.ui.components.AudraTrackRowSkeleton
import com.audra.music.ui.state.AudraUiState
import com.audra.music.ui.theme.AudraAccentCyan
import com.audra.music.ui.theme.AudraGlassBorder
import com.audra.music.ui.theme.AudraTextPrimary
import com.audra.music.ui.theme.AudraTextSecondary
import com.audra.music.ui.theme.LocalAudraLayout
import com.audra.music.ui.theme.LocalAudraPalette

private val ExpSurface: Color
    @Composable get() = LocalAudraPalette.current.surfaceBg
private val ExpSubtleGray: Color
    @Composable get() = LocalAudraPalette.current.textSecondary

private data class YtGenreStrip(
    val label: String,
    val query: String,
    val stripeColor: Color
)

private val YtMusicMoodStrips = listOf(
    YtGenreStrip("OPM Rock", "OPM rock bands classics", Color(0xFFFF4D6D)),
    YtGenreStrip("Pop Hits", "top pop hits 2026", Color(0xFF38BDF8)),
    YtGenreStrip("R&B & Soul", "r&b soul chill", Color(0xFFA855F7)),
    YtGenreStrip("Hip-Hop", "hip hop rap hits", Color(0xFFF59E0B)),
    YtGenreStrip("Chill", "chill vibes acoustic", Color(0xFF10B981)),
    YtGenreStrip("Indie", "indie alternative rock", Color(0xFFEC4899)),
    YtGenreStrip("K-Pop", "kpop top hits", Color(0xFF6366F1)),
    YtGenreStrip("Workout", "workout hype music", Color(0xFFEF4444)),
    YtGenreStrip("Lo-Fi Focus", "lofi beats study focus", Color(0xFF14B8A6)),
    YtGenreStrip("2000s Throwback", "2000s rock pop throwback", Color(0xFFF97316)),
    YtGenreStrip("Late Night", "late night drive songs", Color(0xFF8B5CF6)),
    YtGenreStrip("Acoustic", "acoustic covers unplugged", Color(0xFF22C55E))
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    uiState: AudraUiState,
    bottomContentPadding: Dp,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onPlayAllTrending: (List<Track>) -> Unit = { list -> list.firstOrNull()?.let { onPlayTrack(it, list) } },
    onOpenCollection: (MusicCollection) -> Unit,
    onToggleDownload: (Track) -> Unit,
    onTrackMore: (Track) -> Unit = {},
    onRefreshExplore: () -> Unit,
    onSignInYouTube: () -> Unit,
    onMoodClick: (String) -> Unit,
    onOpenMoodsAndGenres: () -> Unit = {},
    onOpenMoodCategory: (MoodGenreItem) -> Unit = {},
    onOpenSearch: () -> Unit = {}
) {
    val ytTracks = uiState.exploreTracks
    val palette = LocalAudraPalette.current
    val layout = LocalAudraLayout.current
    val countryLabel = uiState.countryName.ifBlank { uiState.countryCode }
    val pullRefreshState = rememberPullToRefreshState()

    PullToRefreshBox(
        isRefreshing = uiState.isLoadingExplore,
        onRefresh = onRefreshExplore,
        state = pullRefreshState,
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = pullRefreshState,
                isRefreshing = uiState.isLoadingExplore,
                containerColor = ExpSurface,
                color = AudraTextPrimary,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
            )
        },
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(top = 12.dp, bottom = bottomContentPadding),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
        // 1. Clean Top Header (matching Home & Library)
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
            ) {
                Text(
                    text = "Explore",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 25.sp,
                        letterSpacing = (-0.5).sp
                    ),
                    color = AudraTextPrimary,
                    modifier = Modifier.weight(1f)
                )

                if (uiState.isLoadingExplore) {
                    CircularProgressIndicator(
                        color = AudraTextPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(18.dp)
                    )
                } else {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onRefreshExplore)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh explore",
                            tint = AudraTextPrimary.copy(alpha = 0.85f),
                            modifier = Modifier.size(21.dp)
                        )
                    }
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

        // 2. YouTube Music Signature 3-Tile Action Row (Country-localized New releases | Top charts | Moods & genres)
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
            ) {
                ExploreShortcutCard(
                    icon = Icons.Rounded.NewReleases,
                    label = "New\nreleases",
                    subtitle = countryLabel,
                    tint = Color(0xFF38BDF8),
                    onClick = {
                        val firstRelease = uiState.exploreNewReleases.firstOrNull()
                        if (firstRelease != null) onOpenCollection(firstRelease)
                        else onMoodClick("new music releases $countryLabel")
                    },
                    modifier = Modifier.weight(1f)
                )
                ExploreShortcutCard(
                    icon = Icons.AutoMirrored.Rounded.TrendingUp,
                    label = "Top\ncharts",
                    subtitle = "Top 20 · $countryLabel",
                    tint = Color(0xFFFF4D6D),
                    onClick = {
                        val firstChart = uiState.exploreCharts.firstOrNull()
                        if (firstChart != null) onOpenCollection(firstChart)
                        else onMoodClick("top 20 hits $countryLabel")
                    },
                    modifier = Modifier.weight(1f)
                )
                ExploreShortcutCard(
                    icon = Icons.Rounded.Mood,
                    label = "Moods &\ngenres",
                    subtitle = if (uiState.exploreMoodsAndGenres.isNotEmpty()) "${uiState.exploreMoodsAndGenres.size} vibes" else "Browse",
                    tint = Color(0xFF1DB954),
                    onClick = onOpenMoodsAndGenres,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 3. Compact YouTube Music Connect Prompt (only if not signed in)
        if (!uiState.settings.ytMusicSignedIn) {
            item {
                val signInBg = if (palette.isLight) Color(0xFF111114) else Color.White
                val signInFg = if (palette.isLight) Color.White else Color.Black
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(horizontal = 18.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(ExpSurface)
                        .border(0.75.dp, AudraGlassBorder, RoundedCornerShape(14.dp))
                        .clickable(onClick = onSignInYouTube)
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = Color(0xFFE11D48),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Personalize Explore",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = AudraTextPrimary
                        )
                        Text(
                            text = "Sign in to sync YouTube Music picks & Liked Songs",
                            style = MaterialTheme.typography.bodySmall,
                            color = ExpSubtleGray,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(signInBg)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Sign in",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = signInFg
                        )
                    }
                }
            }
        }

        // 4. YouTube Music Signature Numbered "Top 20" Swipeable 4-Song Columns (#1 - #20)
        if (uiState.isLoadingExplore && ytTracks.isEmpty()) {
            item {
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(horizontal = 18.dp)
                ) {
                    AudraShimmerBox(
                        modifier = Modifier
                            .width(172.dp)
                            .height(20.dp),
                        shape = RoundedCornerShape(6.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    repeat(4) { AudraTrackRowSkeleton() }
                }
            }
            item {
                AudraShelfSkeletonRow(cardSize = 152.dp, count = 3)
            }
            item {
                AudraShelfSkeletonRow(cardSize = 152.dp, count = 3)
            }
        } else if (ytTracks.isNotEmpty()) {
            item {
                val pages = remember(ytTracks) { ytTracks.take(20).chunked(4) }
                Column {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp)
                    ) {
                        Column {
                            Text(
                                text = "TOP 20 HITS · ${countryLabel.uppercase()}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.5.sp,
                                    letterSpacing = 0.8.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = ExpSubtleGray
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Top 20 in $countryLabel",
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 21.sp
                                ),
                                color = AudraTextPrimary
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .border(0.75.dp, AudraGlassBorder, CircleShape)
                                .clickable { onPlayAllTrending(ytTracks) }
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "Play all",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = AudraTextPrimary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        itemsIndexed(pages) { pageIdx, pageTracks ->
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.width(layout.wideColumnCardWidth)
                            ) {
                                pageTracks.forEachIndexed { rowIdx, track ->
                                    val rank = pageIdx * 4 + rowIdx + 1
                                    val isActive = uiState.currentTrack.id == track.id && uiState.hasActiveTrack
                                    val dlProgress = uiState.downloadProgress[track.id]

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { onPlayTrack(track, ytTracks) }
                                            .padding(vertical = 4.dp)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.width(26.dp)
                                        ) {
                                            val activeGreen = if (palette.isLight) Color(0xFF137A37) else Color(0xFF1DB954)
                                            if (isActive) {
                                                AnimatedEqualizerBars(
                                                    isPlaying = uiState.isPlaying,
                                                    color = activeGreen,
                                                    maxHeight = 14.dp
                                                )
                                            } else {
                                                Text(
                                                    text = "$rank",
                                                    style = MaterialTheme.typography.titleMedium.copy(
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 15.sp,
                                                        fontFeatureSettings = "tnum"
                                                    ),
                                                    color = if (rank <= 3) AudraTextPrimary else ExpSubtleGray
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.width(8.dp))

                                        AudraArtwork(
                                            spec = track.artwork,
                                            modifier = Modifier.size(50.dp),
                                            cornerRadius = 8.dp,
                                            showGlassRim = false
                                        )

                                        Spacer(modifier = Modifier.width(12.dp))

                                        val dlTint = if (palette.isLight) Color(0xFF0284C7) else AudraAccentCyan
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = track.title,
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontSize = 15.sp,
                                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold
                                                ),
                                                color = if (isActive) {
                                                    if (palette.isLight) Color(0xFF137A37) else Color(0xFF1DB954)
                                                } else AudraTextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                if (track.isDownloaded) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.DownloadDone,
                                                        contentDescription = "Offline",
                                                        tint = dlTint,
                                                        modifier = Modifier.size(13.dp)
                                                    )
                                                }
                                                Text(
                                                    text = track.artist,
                                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                                    color = ExpSubtleGray,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }

                                        if (dlProgress != null) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                CircularProgressIndicator(
                                                    progress = { dlProgress },
                                                    color = dlTint,
                                                    strokeWidth = 2.dp,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }

                                        IconButton(
                                            onClick = { onTrackMore(track) },
                                            modifier = Modifier.size(40.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.MoreVert,
                                                contentDescription = "More",
                                                tint = ExpSubtleGray,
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

        // 4b. Country-Localized Top Charts Carousel (e.g. Trending 20 Philippines, Top 100 Philippines)
        if (uiState.exploreCharts.isNotEmpty()) {
            item {
                Column {
                    Column(modifier = Modifier.padding(horizontal = 18.dp)) {
                        Text(
                            text = "CHARTS · ${countryLabel.uppercase()}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.5.sp,
                                letterSpacing = 0.8.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = ExpSubtleGray
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Top charts",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 21.sp
                            ),
                            color = AudraTextPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(uiState.exploreCharts, key = { it.id }) { chart ->
                            CollectionSquareCard(
                                collection = chart,
                                onClick = { onOpenCollection(chart) }
                            )
                        }
                    }
                }
            }
        }

        // 4c. Country-Localized New Releases Carousel (Singles, Albums & RELEASED in your country)
        if (uiState.exploreNewReleases.isNotEmpty()) {
            item {
                Column {
                    Column(modifier = Modifier.padding(horizontal = 18.dp)) {
                        Text(
                            text = "NEW IN ${countryLabel.uppercase()}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.5.sp,
                                letterSpacing = 0.8.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = ExpSubtleGray
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "New releases",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 21.sp
                            ),
                            color = AudraTextPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(uiState.exploreNewReleases, key = { it.id }) { release ->
                            CollectionSquareCard(
                                collection = release,
                                onClick = { onOpenCollection(release) }
                            )
                        }
                    }
                }
            }
        }

        // 5. YouTube Music Signature Left-Stripe "Moods & genres" 3-Row Horizontal Strip (Live Country-Localized!)
        item {
            val liveMoods = remember(uiState.exploreMoodsAndGenres, uiState.countryCode) {
                prioritizeMoodGenreItems(uiState.exploreMoodsAndGenres, uiState.countryCode).take(15)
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
                        text = "Moods & genres",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 21.sp
                        ),
                        color = AudraTextPrimary
                    )
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .border(0.75.dp, AudraGlassBorder, CircleShape)
                            .clickable(onClick = onOpenMoodsAndGenres)
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "See all",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = AudraTextPrimary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                if (liveMoods.isNotEmpty()) {
                    val liveColumns = remember(liveMoods) { liveMoods.chunked(3) }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(liveColumns) { colItems ->
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.width(168.dp)
                            ) {
                                colItems.forEach { item ->
                                    MoodStripeTile(
                                        title = item.title,
                                        stripeColor = item.stripeColor,
                                        onClick = { onOpenMoodCategory(item) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                } else {
                    val stripColumns = remember { YtMusicMoodStrips.chunked(3) }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(stripColumns) { colItems ->
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.width(168.dp)
                            ) {
                                colItems.forEach { strip ->
                                    MoodStripeTile(
                                        title = strip.label,
                                        stripeColor = strip.stripeColor,
                                        onClick = { onMoodClick(strip.query) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 6. Spotify-Style "Browse all" Editorial Gradient Cards
        item {
            Column(modifier = Modifier.padding(horizontal = 18.dp)) {
                Text(
                    text = "Browse all",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 21.sp
                    ),
                    color = AudraTextPrimary
                )
                Spacer(modifier = Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val cols = layout.gridColumns
                    SampleCatalog.moodsAndGenres.chunked(cols).forEach { rowItems ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            rowItems.forEach { mood ->
                                MoodTile(
                                    mood = mood,
                                    onClick = {
                                        if (mood.id == "g_8") {
                                            val firstChart = uiState.exploreCharts.firstOrNull()
                                            if (firstChart != null) onOpenCollection(firstChart)
                                            else onMoodClick("top 20 hits $countryLabel")
                                        } else {
                                            val matchKey = when (mood.id) {
                                                "g_1" -> "opm"
                                                "g_2" -> "pop"
                                                "g_3" -> "rock"
                                                "g_4" -> "hip-hop"
                                                "g_5" -> "r&b"
                                                "g_6" -> "focus"
                                                "g_7" -> "dance"
                                                else -> mood.title.lowercase()
                                            }
                                            val liveMatch = uiState.exploreMoodsAndGenres.firstOrNull {
                                                it.title.equals(matchKey, ignoreCase = true)
                                            } ?: uiState.exploreMoodsAndGenres.firstOrNull {
                                                it.title.contains(matchKey, ignoreCase = true)
                                            }
                                            if (liveMatch != null) onOpenMoodCategory(liveMatch)
                                            else onMoodClick(mood.title)
                                        }
                                    },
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

        // 7. Artists Carousel (only shown when real artists exist)
        if (uiState.artists.isNotEmpty()) {
            item {
                Column {
                    Text(
                        text = "Artists in your library",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 21.sp
                        ),
                        color = AudraTextPrimary,
                        modifier = Modifier.padding(horizontal = 18.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(uiState.artists, key = { it.id }) { artist ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(102.dp)
                                    .clickable {
                                        val match = uiState.collections.find {
                                            it.subtitle.contains(artist.name, ignoreCase = true)
                                        }
                                        if (match != null) onOpenCollection(match)
                                        else onMoodClick(artist.name)
                                    }
                            ) {
                                AudraArtwork(
                                    spec = artist.artwork,
                                    modifier = Modifier.size(92.dp),
                                    shape = CircleShape,
                                    showGlassRim = false
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = artist.name,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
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
    }
}

@Composable
private fun ExploreShortcutCard(
    icon: ImageVector,
    label: String,
    subtitle: String = "",
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        verticalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .height(98.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(ExpSurface)
            .border(0.5.dp, AudraGlassBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(21.dp)
        )
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.5.sp,
                    lineHeight = 16.sp
                ),
                color = AudraTextPrimary,
                maxLines = 2
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                    color = ExpSubtleGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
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
    val tileIcon = when (mood.id) {
        "g_1" -> Icons.Rounded.MusicNote
        "g_2" -> Icons.Rounded.GraphicEq
        "g_3" -> Icons.Rounded.Album
        "g_4" -> Icons.Rounded.Headphones
        "g_5" -> Icons.Rounded.Nightlight
        "g_6" -> Icons.Rounded.AutoAwesome
        "g_7" -> Icons.Rounded.Equalizer
        else -> Icons.Rounded.LocalFireDepartment
    }

    Box(
        modifier = modifier
            .height(102.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(mood.startColor, mood.endColor)
                )
            )
            .clickable(onClick = onClick)
    ) {
        // Signature Spotify tilted cover badge tucked into bottom-right corner
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 12.dp, y = 10.dp)
                .size(66.dp)
                .graphicsLayer { rotationZ = 22f }
                .shadow(10.dp, RoundedCornerShape(10.dp))
                .clip(RoundedCornerShape(10.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.28f),
                            Color.Black.copy(alpha = 0.56f)
                        )
                    )
                )
                .border(0.8.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(10.dp))
        ) {
            Icon(
                imageVector = tileIcon,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.92f),
                modifier = Modifier.size(30.dp)
            )
        }

        // Bold top-left title + crisp subtitle
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 13.dp, top = 12.dp, end = 48.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = mood.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp,
                    letterSpacing = (-0.3).sp
                ),
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = mood.subtitle,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = Color.White.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
