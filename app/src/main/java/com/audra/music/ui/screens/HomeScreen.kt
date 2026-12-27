package com.audra.music.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SpeakerGroup
import androidx.compose.material.icons.rounded.Tune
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
import com.audra.music.data.history.RecapAnalytics
import com.audra.music.data.history.RecapPeriod
import com.audra.music.data.model.AudioSource
import com.audra.music.data.model.CollectionType
import com.audra.music.data.model.HomeSectionId
import com.audra.music.data.model.MoodGenreItem
import com.audra.music.data.model.MusicCollection
import com.audra.music.data.model.Track
import com.audra.music.ui.components.AnimatedEqualizerBars
import com.audra.music.ui.components.AudraArtwork
import com.audra.music.ui.components.AudraShelfSkeletonRow
import com.audra.music.ui.components.AudraShimmerBox
import com.audra.music.ui.components.AudraTrackRowSkeleton
import com.audra.music.ui.state.AudraUiState
import com.audra.music.ui.theme.AudraGlassBorder
import com.audra.music.ui.theme.AudraTextPrimary
import com.audra.music.ui.theme.AudraTextSecondary
import com.audra.music.ui.theme.LocalAudraLayout
import com.audra.music.ui.theme.LocalAudraPalette

private enum class HomeFilterChip(val label: String) {
    ALL("All"),
    MUSIC("Music"),
    PLAYLISTS("Playlists"),
    LOCAL("Local")
}

private val HomeMoodPriority = listOf(
    "chill", "energize", "focus", "workout", "feel good", "romance", "party", "commute", "sad", "sleep"
)
private val HomeFallbackMoodChips = listOf("Chill", "Energize", "Focus", "Workout", "Party", "Sleep")
private val HomeTileSurface: Color
    @Composable get() = LocalAudraPalette.current.surfaceBg
private val HomeChipSurface: Color
    @Composable get() = LocalAudraPalette.current.chipBg
private val HomeSubtleGray: Color
    @Composable get() = LocalAudraPalette.current.textSecondary
private val HomeSelectedPillBg: Color
    @Composable get() = if (LocalAudraPalette.current.isLight) Color(0xFF111114) else Color.White
private val HomeSelectedPillText: Color
    @Composable get() = if (LocalAudraPalette.current.isLight) Color.White else Color.Black

@OptIn(ExperimentalMaterial3Api::class)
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
    onRescanLocal: () -> Unit = {},
    onSignInYouTube: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSearch: () -> Unit = {},
    onOpenOutput: () -> Unit = {},
    onOpenDownloads: () -> Unit = {},
    onOpenRecap: (RecapPeriod) -> Unit = {},
    onOpenCustomizeHome: () -> Unit = {},
    onToggleLocalOnlyMode: () -> Unit = {},
    onSelectMood: (String) -> Unit = {},
    onSelectHomeMood: (MoodGenreItem?) -> Unit = {},
    onRefreshHome: (Boolean) -> Unit = {}
) {
    var selectedChip by remember { mutableStateOf(HomeFilterChip.ALL) }
    val layout = LocalAudraLayout.current
    val activeMood = uiState.selectedHomeMood
    val countryLabel = uiState.countryName.ifBlank { uiState.countryCode }

    val liveHomeMoods = remember(uiState.exploreMoodsAndGenres) {
        val moodItems = uiState.exploreMoodsAndGenres.filter {
            it.section.contains("mood", ignoreCase = true) ||
                it.section.contains("moment", ignoreCase = true)
        }.filterNot { it.title.contains("hanukkah", ignoreCase = true) }

        moodItems.sortedBy { item ->
            val lower = item.title.lowercase()
            val idx = HomeMoodPriority.indexOfFirst { lower.contains(it) }
            if (idx >= 0) idx else 50
        }.take(8)
    }

    val allCollections = uiState.collections
    val playlistCollections = remember(allCollections) {
        allCollections.filter {
            it.type == CollectionType.PLAYLIST || it.type == CollectionType.MIX
        }
    }
    val localCollections = remember(allCollections) {
        allCollections.filter { it.source == AudioSource.LOCAL }
    }
    val localTracks = remember(uiState.tracks) {
        uiState.tracks.filter { it.source == AudioSource.LOCAL }
    }
    val downloadedTracks = remember(uiState.tracks) {
        uiState.tracks.filter { it.source == AudioSource.DOWNLOADED }
    }

    val spotifyGridItems = remember(allCollections, playlistCollections, localCollections, selectedChip) {
        when (selectedChip) {
            HomeFilterChip.PLAYLISTS -> playlistCollections.take(8)
            HomeFilterChip.LOCAL -> localCollections.take(6)
            else -> allCollections.take(6)
        }
    }

    val quickPicks = remember(uiState.homeQuickPicks, uiState.exploreTracks, uiState.tracks, localTracks, selectedChip) {
        val pool = when (selectedChip) {
            HomeFilterChip.LOCAL -> localTracks
            HomeFilterChip.MUSIC -> (uiState.homeQuickPicks + uiState.exploreTracks + uiState.tracks)
            else -> (uiState.homeQuickPicks + uiState.exploreTracks + uiState.tracks)
        }
        val limit = if (selectedChip == HomeFilterChip.MUSIC) 20 else 16
        pool.filter { !it.mediaUri.isNullOrBlank() || !it.youtubeVideoId.isNullOrBlank() }
            .distinctBy { it.id }
            .take(limit)
    }

    val listenAgainTracks = remember(uiState.history, selectedChip) {
        when (selectedChip) {
            HomeFilterChip.LOCAL -> uiState.history.filter { it.source == AudioSource.LOCAL }
            else -> uiState.history
        }.take(12)
    }

    val accountNameUpper = uiState.settings.ytAccount?.name?.uppercase()
    val pullRefreshState = rememberPullToRefreshState()

    PullToRefreshBox(
        isRefreshing = uiState.isRefreshingHome,
        onRefresh = { onRefreshHome(selectedChip == HomeFilterChip.LOCAL) },
        state = pullRefreshState,
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = pullRefreshState,
                isRefreshing = uiState.isRefreshingHome,
                containerColor = HomeTileSurface,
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
                        fontSize = 25.sp,
                        letterSpacing = (-0.5).sp
                    ),
                    color = AudraTextPrimary,
                    modifier = Modifier.weight(1f)
                )

                val cloudAccount = uiState.settings.audraCloudAccount
                val signedInAccount = uiState.settings.ytAccount.takeIf { uiState.settings.ytMusicSignedIn }
                val avatarUrl = cloudAccount?.avatarUrl ?: signedInAccount?.avatarUrl
                val connectRemoteActive = uiState.audraConnect.isControllingRemote
                val connectPeerOnline = uiState.audraConnect.devices.isNotEmpty() || connectRemoteActive

                // Active-only Download progress pill (appears ONLY while songs are downloading)
                val isDownloadingNow = uiState.downloadProgress.isNotEmpty()
                val avgDownloadProgress = remember(uiState.downloadProgress) {
                    if (uiState.downloadProgress.isEmpty()) 0f
                    else uiState.downloadProgress.values.average().toFloat().coerceIn(0f, 1f)
                }
                AnimatedVisibility(
                    visible = isDownloadingNow,
                    enter = fadeIn() + scaleIn(initialScale = 0.85f),
                    exit = fadeOut() + scaleOut(targetScale = 0.85f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .height(34.dp)
                            .clip(CircleShape)
                            .background(HomeChipSurface)
                            .border(0.75.dp, AudraGlassBorder, CircleShape)
                            .clickable(onClick = onOpenDownloads)
                            .padding(horizontal = 10.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(18.dp)
                        ) {
                            CircularProgressIndicator(
                                progress = { avgDownloadProgress.coerceAtLeast(0.08f) },
                                color = AudraTextPrimary,
                                trackColor = AudraTextPrimary.copy(alpha = 0.18f),
                                strokeWidth = 2.dp,
                                modifier = Modifier.fillMaxSize()
                            )
                            Icon(
                                imageVector = Icons.Rounded.ArrowDownward,
                                contentDescription = "Active downloads",
                                tint = AudraTextPrimary,
                                modifier = Modifier.size(10.dp)
                            )
                        }
                        Text(
                            text = "${(avgDownloadProgress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = AudraTextPrimary
                        )
                    }
                }

                // Top Speaker Icon -> Output to PC or Mobile
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onOpenOutput)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SpeakerGroup,
                        contentDescription = "Output to PC or Mobile",
                        tint = if (connectRemoteActive) Color(0xFF1ED760) else AudraTextPrimary,
                        modifier = Modifier.size(21.dp)
                    )
                    if (connectPeerOnline) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 7.dp, end = 7.dp)
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1ED760))
                        )
                    }
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(42.dp)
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

                Spacer(modifier = Modifier.width(4.dp))

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(HomeChipSurface)
                        .border(
                            width = 0.85.dp,
                            color = AudraGlassBorder,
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
                        cloudAccount != null && cloudAccount.displayName.isNotBlank() -> {
                            val badgeBg = runCatching {
                                Color(android.graphics.Color.parseColor(cloudAccount.avatarColor))
                            }.getOrDefault(Color(0xFF1ED760))
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(badgeBg)
                            ) {
                                Text(
                                    text = cloudAccount.displayName.take(1).uppercase(),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Black),
                                    color = Color.Black
                                )
                            }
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

        // 2. Spotify + YouTube Music Filter & Live Mood Pill Strip (toggleable via Customize Home)
        if (uiState.settings.showHomeMoodPills) {
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(HomeFilterChip.entries) { chip ->
                        val selected = activeMood == null && chip == selectedChip
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .height(34.dp)
                                .clip(CircleShape)
                                .background(if (selected) HomeSelectedPillBg else HomeChipSurface)
                                .border(
                                    width = if (selected) 0.dp else 0.6.dp,
                                    color = if (selected) Color.Transparent else AudraGlassBorder,
                                    shape = CircleShape
                                )
                                .clickable {
                                    selectedChip = chip
                                    if (activeMood != null) onSelectHomeMood(null)
                                }
                                .padding(horizontal = 15.dp)
                        ) {
                            Text(
                                text = chip.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 13.sp
                                ),
                                color = if (selected) HomeSelectedPillText else AudraTextPrimary
                            )
                        }
                    }
                    if (liveHomeMoods.isNotEmpty()) {
                        items(liveHomeMoods, key = { it.id }) { moodItem ->
                            val selected = activeMood?.params == moodItem.params
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .height(34.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) HomeSelectedPillBg else HomeChipSurface)
                                    .border(
                                        width = if (selected) 0.dp else 0.6.dp,
                                        color = if (selected) Color.Transparent else AudraGlassBorder,
                                        shape = CircleShape
                                    )
                                    .clickable { onSelectHomeMood(moodItem) }
                                    .padding(horizontal = 14.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(moodItem.stripeColor)
                                )
                                Text(
                                    text = moodItem.title,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 13.sp
                                    ),
                                    color = if (selected) HomeSelectedPillText else AudraTextPrimary
                                )
                            }
                        }
                    } else {
                        items(HomeFallbackMoodChips) { mood ->
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .height(34.dp)
                                    .clip(CircleShape)
                                    .background(HomeChipSurface)
                                    .border(0.6.dp, AudraGlassBorder, CircleShape)
                                    .clickable { onSelectMood(mood) }
                                    .padding(horizontal = 15.dp)
                            ) {
                                Text(
                                    text = mood,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 13.sp
                                    ),
                                    color = AudraTextPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Inline Live Mood Feed when a Mood Pill is Selected on Home (just like YouTube Music!)
        if (activeMood != null) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(horizontal = 18.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(HomeTileSurface)
                        .border(0.75.dp, AudraGlassBorder, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 11.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(26.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(activeMood.stripeColor)
                    )
                    Spacer(modifier = Modifier.width(11.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${activeMood.title} vibe",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = AudraTextPrimary
                        )
                        Text(
                            text = "Curated playlists & picks · $countryLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = HomeSubtleGray
                        )
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(HomeChipSurface)
                            .clickable { onSelectHomeMood(null) }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear mood filter",
                            tint = AudraTextPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (uiState.isLoadingHomeMood && uiState.homeMoodTracks.isEmpty() && uiState.homeMoodShelves.isEmpty()) {
                item {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 18.dp)
                    ) {
                        AudraShimmerBox(
                            modifier = Modifier
                                .width(160.dp)
                                .height(19.dp),
                            shape = RoundedCornerShape(6.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        repeat(4) { AudraTrackRowSkeleton() }
                    }
                }
                item {
                    AudraShelfSkeletonRow(cardSize = 154.dp, count = 3)
                }
            }

            if (uiState.homeMoodTracks.isNotEmpty()) {
                item {
                    val moodPages = remember(uiState.homeMoodTracks) {
                        uiState.homeMoodTracks.take(16).chunked(4)
                    }
                    Column {
                        YtMusicSectionHeader(
                            eyebrow = "START RADIO · ${activeMood.title.uppercase()}",
                            title = "Quick picks for ${activeMood.title}",
                            actionLabel = "Play all",
                            onActionClick = {
                                onPlayTrackWithQueue(
                                    uiState.homeMoodTracks.first(),
                                    uiState.homeMoodTracks,
                                    activeMood.title
                                )
                            },
                            modifier = Modifier.padding(horizontal = 18.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 18.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            items(moodPages) { pageTracks ->
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.width(layout.wideColumnCardWidth)
                                ) {
                                    pageTracks.forEach { track ->
                                        QuickPickCompactRow(
                                            track = track,
                                            isActive = uiState.currentTrack.id == track.id && uiState.hasActiveTrack,
                                            isPlaying = uiState.isPlaying,
                                            onPlay = { onPlayTrack(track) },
                                            onMore = { onAddToQueueNext(track) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            items(uiState.homeMoodShelves, key = { "hm_${activeMood.params}_${it.title}" }) { shelf ->
                Column {
                    YtMusicSectionHeader(
                        eyebrow = activeMood.title.uppercase(),
                        title = shelf.title,
                        modifier = Modifier.padding(horizontal = 18.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(shelf.collections, key = { "hmc_${it.id}" }) { collection ->
                            SpotifyEditorialCard(
                                collection = collection,
                                onOpen = { onOpenCollection(collection) },
                                onQuickPlay = { onPlayCollection(collection, false) }
                            )
                        }
                    }
                }
            }
        } else {
            // 3b. Compact Account / Local Music Setup Prompts (only shown when relevant)
            if (!uiState.settings.ytMusicSignedIn && selectedChip != HomeFilterChip.LOCAL) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(horizontal = 18.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(HomeTileSurface)
                            .border(0.75.dp, AudraGlassBorder, RoundedCornerShape(16.dp))
                            .clickable(onClick = onSignInYouTube)
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(HomeChipSurface)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountCircle,
                                contentDescription = null,
                                tint = AudraTextPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Connect YouTube Music",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = AudraTextPrimary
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
                                .background(HomeSelectedPillBg)
                                .padding(horizontal = 13.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = "Sign in",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = HomeSelectedPillText
                            )
                        }
                    }
                }
            }

            if (!uiState.hasAudioPermission && (selectedChip == HomeFilterChip.ALL || selectedChip == HomeFilterChip.LOCAL)) {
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
                            tint = AudraTextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Allow local music access",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = AudraTextPrimary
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

            // Local Mode Status & Empty-State Card (never a blank screen!)
            if (selectedChip == HomeFilterChip.LOCAL && uiState.hasAudioPermission) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(horizontal = 18.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(HomeTileSurface)
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            tint = Color(0xFF38BDF8),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (localTracks.isNotEmpty()) "${localTracks.size} local songs on device" else "No local audio files found",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = AudraTextPrimary
                            )
                            Text(
                                text = if (localTracks.isNotEmpty()) {
                                    "${uiState.localFolders.size} folders · FLAC, WAV, MP3"
                                } else {
                                    "Add FLAC, WAV, or MP3 files to Music or Downloads"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = HomeSubtleGray
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .border(0.75.dp, AudraGlassBorder, CircleShape)
                                .clickable(onClick = onRescanLocal)
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Rescan",
                                    tint = AudraTextPrimary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Scan",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = AudraTextPrimary
                                )
                            }
                        }
                    }
                }
            }

            // 4..9. User-Customizable Ordered Home Sections (toggled & reordered live via Customize Home!)
            val activeSections = uiState.settings.homeSectionOrder.filterNot {
                it in uiState.settings.homeHiddenSections
            }

            activeSections.forEach { section ->
                when (section) {
                    HomeSectionId.RECAP_CARD -> {
                        val recapPrompt = RecapAnalytics.activeRecapPrompt()
                        if (recapPrompt != null) {
                            item(key = "home_recap_card") {
                                HomeRecapBannerCard(
                                    label = recapPrompt.label,
                                    onOpenRecap = { onOpenRecap(recapPrompt.initialPeriod) },
                                    modifier = Modifier.padding(horizontal = 18.dp)
                                )
                            }
                        }
                    }

                    HomeSectionId.SHORTCUT_GRID -> {
                        if (spotifyGridItems.isNotEmpty() && selectedChip != HomeFilterChip.MUSIC) {
                            item(key = "home_shortcut_grid") {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(horizontal = 18.dp)
                                ) {
                                    val cols = layout.gridColumns
                                    spotifyGridItems.chunked(cols).forEach { rowItems ->
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            rowItems.forEach { col ->
                                                SpotifyShortcutTile(
                                                    collection = col,
                                                    isActive = col.trackIds.contains(uiState.currentTrack.id) && uiState.hasActiveTrack,
                                                    isPlaying = uiState.isPlaying,
                                                    onClick = { onOpenCollection(col) },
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
                    }

                    HomeSectionId.LISTEN_AGAIN -> {
                        if (listenAgainTracks.isNotEmpty() && selectedChip != HomeFilterChip.PLAYLISTS) {
                            item(key = "home_listen_again") {
                                Column {
                                    YtMusicSectionHeader(
                                        eyebrow = if (selectedChip == HomeFilterChip.LOCAL) "ON THIS DEVICE" else (accountNameUpper ?: "RECENTLY PLAYED"),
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
                                                    color = if (isActive) track.artwork.accentColor else AudraTextPrimary,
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
                    }

                    HomeSectionId.QUICK_PICKS -> {
                        if (uiState.isLoadingExplore && quickPicks.isEmpty() && selectedChip != HomeFilterChip.PLAYLISTS && selectedChip != HomeFilterChip.LOCAL) {
                            item(key = "home_qp_loading") {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 18.dp)
                                ) {
                                    AudraShimmerBox(
                                        modifier = Modifier
                                            .width(136.dp)
                                            .height(19.dp),
                                        shape = RoundedCornerShape(6.dp)
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    repeat(4) { AudraTrackRowSkeleton() }
                                }
                            }
                        } else if (quickPicks.isNotEmpty() && selectedChip != HomeFilterChip.PLAYLISTS) {
                            item(key = "home_quick_picks") {
                                val pages = remember(quickPicks) { quickPicks.chunked(4) }
                                val isLocalTab = selectedChip == HomeFilterChip.LOCAL
                                Column {
                                    YtMusicSectionHeader(
                                        eyebrow = if (isLocalTab) "ON THIS DEVICE" else "START RADIO FROM A SONG",
                                        title = if (isLocalTab) "Local songs" else "Quick picks",
                                        actionLabel = "Play all",
                                        onActionClick = {
                                            onPlayTrackWithQueue(
                                                quickPicks.first(),
                                                quickPicks,
                                                if (isLocalTab) "Local songs" else "Quick picks"
                                            )
                                        },
                                        modifier = Modifier.padding(horizontal = 18.dp)
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 18.dp),
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        items(pages, key = { page -> "qp_${page.joinToString("_") { it.id }}" }) { pageTracks ->
                                            Column(
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                                modifier = Modifier.width(layout.wideColumnCardWidth)
                                            ) {
                                                pageTracks.forEach { track ->
                                                    QuickPickCompactRow(
                                                        track = track,
                                                        isActive = uiState.currentTrack.id == track.id && uiState.hasActiveTrack,
                                                        isPlaying = uiState.isPlaying,
                                                        onPlay = {
                                                            if (isLocalTab) onPlayTrackWithQueue(track, quickPicks, "Local songs")
                                                            else onPlayTrack(track)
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

                        if (selectedChip == HomeFilterChip.LOCAL && downloadedTracks.isNotEmpty()) {
                            item(key = "home_local_downloads") {
                                val dlPages = remember(downloadedTracks) { downloadedTracks.take(16).chunked(4) }
                                Column {
                                    YtMusicSectionHeader(
                                        eyebrow = "CACHED FOR OFFLINE",
                                        title = "Downloaded songs",
                                        actionLabel = "Play all",
                                        onActionClick = {
                                            onPlayTrackWithQueue(downloadedTracks.first(), downloadedTracks, "Offline Downloads")
                                        },
                                        modifier = Modifier.padding(horizontal = 18.dp)
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 18.dp),
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        items(dlPages) { pageTracks ->
                                            Column(
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                                modifier = Modifier.width(layout.wideColumnCardWidth)
                                            ) {
                                                pageTracks.forEach { track ->
                                                    QuickPickCompactRow(
                                                        track = track,
                                                        isActive = uiState.currentTrack.id == track.id && uiState.hasActiveTrack,
                                                        isPlaying = uiState.isPlaying,
                                                        onPlay = { onPlayTrackWithQueue(track, downloadedTracks, "Offline Downloads") },
                                                        onMore = { onAddToQueueNext(track) }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HomeSectionId.YOUR_LIBRARY -> {
                        val editorialItems = when (selectedChip) {
                            HomeFilterChip.PLAYLISTS -> playlistCollections
                            HomeFilterChip.LOCAL -> localCollections
                            HomeFilterChip.ALL -> allCollections
                            HomeFilterChip.MUSIC -> emptyList()
                        }
                        if (editorialItems.isNotEmpty()) {
                            item(key = "home_your_library") {
                                Column {
                                    YtMusicSectionHeader(
                                        eyebrow = when (selectedChip) {
                                            HomeFilterChip.PLAYLISTS -> "YOUR LIBRARY"
                                            HomeFilterChip.LOCAL -> "STORED ON DEVICE"
                                            else -> "JUMP BACK INTO"
                                        },
                                        title = when (selectedChip) {
                                            HomeFilterChip.PLAYLISTS -> "Your playlists"
                                            HomeFilterChip.LOCAL -> "Local albums & mixes"
                                            else -> "Your playlists & albums"
                                        },
                                        modifier = Modifier.padding(horizontal = 18.dp)
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 18.dp),
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        items(editorialItems, key = { "ed_${it.id}" }) { collection ->
                                            SpotifyEditorialCard(
                                                collection = collection,
                                                onOpen = { onOpenCollection(collection) },
                                                onQuickPlay = { onPlayCollection(collection, false) }
                                            )
                                        }
                                    }
                                }
                            }
                        } else if (selectedChip == HomeFilterChip.PLAYLISTS) {
                            item(key = "home_empty_playlists") {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .padding(horizontal = 18.dp)
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(HomeTileSurface)
                                        .padding(14.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LibraryMusic,
                                        contentDescription = null,
                                        tint = Color(0xFF1DB954),
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "No personal playlists yet",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = AudraTextPrimary
                                        )
                                        Text(
                                            text = "Create one in Library, sync YouTube Music, or paste a Spotify link",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = HomeSubtleGray
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HomeSectionId.TOP_CHARTS -> {
                        if (uiState.exploreCharts.isNotEmpty() && selectedChip != HomeFilterChip.LOCAL) {
                            item(key = "home_top_charts") {
                                Column {
                                    YtMusicSectionHeader(
                                        eyebrow = "TOP HITS · ${countryLabel.uppercase()}",
                                        title = if (selectedChip == HomeFilterChip.PLAYLISTS) "Featured charts & mixes" else "Top charts",
                                        modifier = Modifier.padding(horizontal = 18.dp)
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 18.dp),
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        items(uiState.exploreCharts, key = { "hc_${it.id}" }) { chart ->
                                            SpotifyEditorialCard(
                                                collection = chart,
                                                onOpen = { onOpenCollection(chart) },
                                                onQuickPlay = { onPlayCollection(chart, false) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HomeSectionId.NEW_RELEASES -> {
                        if (uiState.exploreNewReleases.isNotEmpty() && (selectedChip == HomeFilterChip.MUSIC || selectedChip == HomeFilterChip.ALL)) {
                            item(key = "home_new_releases") {
                                Column {
                                    YtMusicSectionHeader(
                                        eyebrow = "NEW IN ${countryLabel.uppercase()}",
                                        title = "New releases",
                                        modifier = Modifier.padding(horizontal = 18.dp)
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 18.dp),
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        items(uiState.exploreNewReleases.take(10), key = { "hnr_${it.id}" }) { release ->
                                            SpotifyEditorialCard(
                                                collection = release,
                                                onOpen = { onOpenCollection(release) },
                                                onQuickPlay = { onPlayCollection(release, false) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Friendly bottom Customize Home button so users can rearrange anytime
            item(key = "home_customize_footer") {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(HomeChipSurface)
                            .border(0.75.dp, AudraGlassBorder, CircleShape)
                            .clickable(onClick = onOpenCustomizeHome)
                            .padding(horizontal = 16.dp, vertical = 9.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = AudraTextPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Customize Home",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = AudraTextPrimary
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
                color = AudraTextPrimary
            )
        }
        if (!actionLabel.isNullOrBlank() && onActionClick != null) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .border(0.75.dp, AudraGlassBorder, CircleShape)
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = AudraTextPrimary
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
    val palette = LocalAudraPalette.current
    val activeGreen = if (palette.isLight) Color(0xFF137A37) else Color(0xFF1DB954)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .height(54.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(HomeTileSurface)
            .border(0.5.dp, AudraGlassBorder, RoundedCornerShape(8.dp))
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
            color = if (isActive) activeGreen else AudraTextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
        )
        if (isActive) {
            AnimatedEqualizerBars(
                isPlaying = isPlaying,
                color = activeGreen,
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
    val palette = LocalAudraPalette.current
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
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold
                ),
                color = if (isActive) {
                    if (palette.isLight) AudraTextPrimary else track.artwork.accentColor
                } else AudraTextPrimary,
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
            modifier = Modifier.size(40.dp)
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
    val cardSize = LocalAudraLayout.current.shelfCardSize
    Column(
        modifier = Modifier
            .width(cardSize)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onOpen)
    ) {
        Box(modifier = Modifier.size(cardSize)) {
            AudraArtwork(
                spec = collection.artwork,
                modifier = Modifier.size(cardSize),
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
            color = AudraTextPrimary,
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
    val cardSize = LocalAudraLayout.current.shelfCardSize
    Column(
        modifier = modifier
            .width(cardSize)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        AudraArtwork(
            spec = collection.artwork,
            modifier = Modifier.size(cardSize),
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
