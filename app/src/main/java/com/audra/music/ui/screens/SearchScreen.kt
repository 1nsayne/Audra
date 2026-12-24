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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.audra.music.data.model.AudioSource
import com.audra.music.data.model.MoodGenreItem
import com.audra.music.data.model.MusicCollection
import com.audra.music.data.model.SearchArtistResult
import com.audra.music.data.model.SearchCategoryTab
import com.audra.music.data.model.Track
import com.audra.music.data.repository.SampleCatalog
import com.audra.music.ui.components.AnimatedEqualizerBars
import com.audra.music.ui.components.AudraArtwork
import com.audra.music.ui.components.AudraBackButton
import com.audra.music.ui.components.AudraShelfSkeletonRow
import com.audra.music.ui.components.AudraTrackRowSkeleton
import com.audra.music.ui.components.TrackRow
import com.audra.music.ui.components.formatDuration
import com.audra.music.ui.state.AudraUiState
import com.audra.music.ui.theme.AudraAccentCyan
import com.audra.music.ui.theme.AudraGlassBorder
import com.audra.music.ui.theme.AudraTextPrimary
import com.audra.music.ui.theme.AudraTextSecondary
import com.audra.music.ui.theme.AudraTextTertiary
import com.audra.music.ui.theme.LocalAudraPalette

private val SearchPillBg: Color
    @Composable get() = LocalAudraPalette.current.surfaceBg
private val SearchSubtleGray: Color
    @Composable get() = LocalAudraPalette.current.textSecondary

@Composable
fun SearchScreen(
    uiState: AudraUiState,
    bottomContentPadding: Dp,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: (String) -> Unit,
    onRetrySearch: () -> Unit = {},
    onCategoryTabChange: (SearchCategoryTab) -> Unit,
    onRemoveRecent: (String) -> Unit,
    onClearRecent: () -> Unit,
    onPlayTrack: (Track, List<Track>?) -> Unit,
    onOpenCollection: (MusicCollection) -> Unit,
    onOpenArtist: (SearchArtistResult) -> Unit,
    onOpenMoodCategory: (MoodGenreItem) -> Unit = {},
    onToggleFavorite: (String) -> Unit,
    onToggleDownload: (Track) -> Unit,
    onAddToQueueNext: (Track) -> Unit,
    onBack: () -> Unit = {}
) {
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var showSuggestions by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (uiState.searchQuery.isBlank()) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    val q = uiState.searchQuery.trim()
    val isOfflineUi = uiState.isOfflineExperience
    val tab = if (isOfflineUi) SearchCategoryTab.LIBRARY else uiState.searchCategoryTab
    val res = uiState.searchResults
    val topResult = if (tab == SearchCategoryTab.ALL) res.topResultTrack else null
    val songsForTab = remember(res.songs, topResult, tab) {
        if (tab == SearchCategoryTab.ALL && topResult != null) {
            res.songs.filterNot { it.id == topResult.id }
        } else res.songs
    }
    val videosForTab = remember(res.videos, topResult, tab) {
        if (tab == SearchCategoryTab.ALL && topResult != null) {
            res.videos.filterNot { it.id == topResult.id }
        } else res.videos
    }

    val playableOfflinePool = remember(uiState.tracks, uiState.downloadedTracks, isOfflineUi) {
        if (isOfflineUi) {
            (uiState.tracks.filter { it.isPlayableOffline } + uiState.downloadedTracks).distinctBy { it.id }
        } else {
            uiState.tracks
        }
    }
    val playableOfflineIds = remember(playableOfflinePool) { playableOfflinePool.map { it.id }.toSet() }

    val matchedLibraryTracks = remember(playableOfflinePool, q) {
        if (q.isEmpty()) emptyList()
        else playableOfflinePool.filter { track ->
            track.title.contains(q, ignoreCase = true) ||
                track.artist.contains(q, ignoreCase = true) ||
                track.album.contains(q, ignoreCase = true) ||
                track.format.codec.contains(q, ignoreCase = true)
        }.take(25)
    }

    val matchedLibraryCollections = remember(uiState.collections, playableOfflineIds, isOfflineUi, q) {
        if (q.isEmpty()) emptyList()
        else uiState.collections.filter { col ->
            val offlineOk = !isOfflineUi ||
                col.source == AudioSource.LOCAL ||
                col.source == AudioSource.DOWNLOADED ||
                col.trackIds.any { it in playableOfflineIds }
            offlineOk && (col.title.contains(q, ignoreCase = true) || col.subtitle.contains(q, ignoreCase = true))
        }.take(10)
    }

    fun triggerSubmit(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        showSuggestions = false
        keyboardController?.hide()
        focusManager.clearFocus()
        onSubmitSearch(clean)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 10.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Compact Inline Back + Search Pill Bar
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                AudraBackButton(
                    onClick = {
                        keyboardController?.hide()
                        onBack()
                    }
                )

                Spacer(modifier = Modifier.width(10.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .clip(RoundedCornerShape(23.dp))
                        .background(SearchPillBg)
                        .border(0.75.dp, AudraGlassBorder, RoundedCornerShape(23.dp))
                        .padding(horizontal = 14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = SearchSubtleGray,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(9.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (uiState.searchQuery.isEmpty()) {
                            Text(
                                text = if (isOfflineUi) {
                                    "Search offline songs, albums, artists..."
                                } else {
                                    "Search songs, artists, albums, videos..."
                                },
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.5.sp),
                                color = AudraTextTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = uiState.searchQuery,
                            onValueChange = { next ->
                                showSuggestions = next.isNotBlank()
                                onQueryChange(next)
                            },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = AudraTextPrimary,
                                fontSize = 15.sp
                            ),
                            cursorBrush = SolidColor(AudraTextPrimary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = { triggerSubmit(uiState.searchQuery) }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                        )
                    }
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                showSuggestions = false
                                onQueryChange("")
                                runCatching { focusRequester.requestFocus() }
                            },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear",
                                tint = SearchSubtleGray,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // 2. Search Category Pills + Slim Live Loading Bar (hidden in Offline Mode)
        if (q.isNotEmpty() && !isOfflineUi) {
            if (uiState.isSearchingYt) {
                item(key = "search_progress_bar") {
                    LinearProgressIndicator(
                        color = AudraTextPrimary,
                        trackColor = AudraGlassBorder.copy(alpha = 0.35f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp)
                            .height(2.dp)
                            .clip(CircleShape)
                    )
                }
            }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(SearchCategoryTab.entries) { cat ->
                        val selected = tab == cat
                        val selBg = if (LocalAudraPalette.current.isLight) Color(0xFF111114) else Color.White
                        val selText = if (LocalAudraPalette.current.isLight) Color.White else Color.Black
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .height(33.dp)
                                .clip(CircleShape)
                                .background(if (selected) selBg else SearchPillBg)
                                .border(
                                    width = if (selected) 0.dp else 0.6.dp,
                                    color = if (selected) Color.Transparent else AudraGlassBorder,
                                    shape = CircleShape
                                )
                                .clickable {
                                    showSuggestions = false
                                    keyboardController?.hide()
                                    onCategoryTabChange(cat)
                                }
                                .padding(horizontal = 14.dp)
                        ) {
                            Text(
                                text = cat.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 13.sp
                                ),
                                color = if (selected) selText else AudraTextPrimary
                            )
                        }
                    }
                }
            }
        }

        // 3. Live Autocomplete Suggestions Dropdown (while actively typing)
        if (showSuggestions && uiState.searchSuggestions.isNotEmpty() && q.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SearchPillBg)
                        .border(0.6.dp, AudraGlassBorder, RoundedCornerShape(14.dp))
                ) {
                    uiState.searchSuggestions.take(4).forEach { suggestion ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { triggerSubmit(suggestion) }
                                .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = SearchSubtleGray,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = suggestion,
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.5.sp),
                                color = AudraTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    onQueryChange(suggestion)
                                    showSuggestions = true
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NorthWest,
                                    contentDescription = "Fill query",
                                    tint = SearchSubtleGray,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Empty Query State: Recent Searches + Trending Quick Chips + Browse All
        if (q.isEmpty()) {
            if (uiState.recentSearches.isNotEmpty()) {
                item {
                    Column(modifier = Modifier.padding(horizontal = 18.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Recent searches",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp
                                ),
                                color = AudraTextPrimary
                            )
                            Text(
                                text = "Clear all",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = SearchSubtleGray,
                                modifier = Modifier.clickable(onClick = onClearRecent)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        uiState.recentSearches.forEach { recent ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { triggerSubmit(recent) }
                                    .padding(vertical = 8.dp, horizontal = 2.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(SearchPillBg)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.History,
                                        contentDescription = null,
                                        tint = SearchSubtleGray,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = recent,
                                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                                    color = AudraTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { onRemoveRecent(recent) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Remove",
                                        tint = SearchSubtleGray,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!isOfflineUi && uiState.exploreTracks.isNotEmpty()) {
                item {
                    val quickTerms = remember(uiState.exploreTracks) {
                        uiState.exploreTracks.take(8).map { it.artist.substringBefore(",").trim() }
                            .filter { it.isNotBlank() }
                            .distinct()
                            .take(6)
                    }
                    if (quickTerms.isNotEmpty()) {
                        Column {
                            Text(
                                text = "Popular in ${uiState.countryName.ifBlank { uiState.countryCode }}",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp
                                ),
                                color = AudraTextPrimary,
                                modifier = Modifier.padding(horizontal = 18.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 18.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(quickTerms) { term ->
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(SearchPillBg)
                                            .border(0.6.dp, AudraGlassBorder, CircleShape)
                                            .clickable { triggerSubmit(term) }
                                            .padding(horizontal = 14.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = term,
                                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                            color = AudraTextPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (isOfflineUi && playableOfflinePool.isNotEmpty()) {
                item {
                    val offlineQuickArtists = remember(playableOfflinePool) {
                        playableOfflinePool.map { it.artist.substringBefore(",").trim() }
                            .filter { it.isNotBlank() && !it.equals("Unknown Artist", ignoreCase = true) }
                            .distinct()
                            .take(8)
                    }
                    if (offlineQuickArtists.isNotEmpty()) {
                        Column {
                            Text(
                                text = "Your offline artists",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp
                                ),
                                color = AudraTextPrimary,
                                modifier = Modifier.padding(horizontal = 18.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 18.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(offlineQuickArtists) { term ->
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(SearchPillBg)
                                            .border(0.6.dp, AudraGlassBorder, CircleShape)
                                            .clickable { triggerSubmit(term) }
                                            .padding(horizontal = 14.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = term,
                                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                            color = AudraTextPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Browse All Categories (online only)
            if (!isOfflineUi) {
            item {
                Column(modifier = Modifier.padding(horizontal = 18.dp)) {
                    Text(
                        text = "Browse all",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        ),
                        color = AudraTextPrimary
                    )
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
                                        onClick = {
                                            keyboardController?.hide()
                                            if (mood.id == "g_8") {
                                                val chart = uiState.exploreCharts.firstOrNull()
                                                if (chart != null) onOpenCollection(chart)
                                                else triggerSubmit("top 20 hits")
                                            } else {
                                                val key = when (mood.id) {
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
                                                    it.title.equals(key, ignoreCase = true)
                                                } ?: uiState.exploreMoodsAndGenres.firstOrNull {
                                                    it.title.contains(key, ignoreCase = true)
                                                }
                                                if (liveMatch != null) onOpenMoodCategory(liveMatch)
                                                else triggerSubmit(mood.title)
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            }
        } else {
            // 5. Loading Shimmer Skeletons
            if (uiState.isSearchingYt && res.isEmpty && tab != SearchCategoryTab.LIBRARY) {
                items(6) {
                    AudraTrackRowSkeleton(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 2.dp),
                        artSize = 50.dp
                    )
                }
                if (tab == SearchCategoryTab.ALL) {
                    item { AudraShelfSkeletonRow(cardSize = 148.dp, count = 3) }
                }
            } else {
                // TOP RESULT HERO CARD (YouTube Music–style exact top match on ALL tab)
                if (topResult != null) {
                    item(key = "sr_top_header") {
                        SearchSectionHeader(title = "Top result")
                    }
                    item(key = "sr_top_${topResult.id}") {
                        SearchTopResultCard(
                            track = topResult,
                            isVideo = res.topResultIsVideo,
                            isActive = uiState.currentTrack.id == topResult.id && uiState.hasActiveTrack,
                            isPlaying = uiState.isPlaying,
                            dlProgress = uiState.downloadProgress[topResult.id],
                            onClick = {
                                showSuggestions = false
                                keyboardController?.hide()
                                onPlayTrack(topResult, res.songs.ifEmpty { listOf(topResult) })
                            },
                            onDownload = { onToggleDownload(topResult) },
                            onMore = { onAddToQueueNext(topResult) }
                        )
                    }
                }

                // SONGS (on ALL or SONGS tab, deduplicating Top Result on ALL)
                val showSongs = (tab == SearchCategoryTab.ALL || tab == SearchCategoryTab.SONGS) && songsForTab.isNotEmpty()
                if (showSongs) {
                    val displayedSongs = if (tab == SearchCategoryTab.ALL) songsForTab.take(6) else songsForTab
                    item {
                        SearchSectionHeader(
                            title = "Songs",
                            actionLabel = if (tab == SearchCategoryTab.ALL && songsForTab.size > 6) "See all" else null,
                            onAction = { onCategoryTabChange(SearchCategoryTab.SONGS) }
                        )
                    }
                    items(displayedSongs, key = { "sr_song_${it.id}" }) { track ->
                        SearchPlayableRow(
                            track = track,
                            isActive = uiState.currentTrack.id == track.id && uiState.hasActiveTrack,
                            isPlaying = uiState.isPlaying,
                            dlProgress = uiState.downloadProgress[track.id],
                            badge = null,
                            onClick = {
                                showSuggestions = false
                                keyboardController?.hide()
                                onPlayTrack(track, res.songs)
                            },
                            onDownload = { onToggleDownload(track) },
                            onMore = { onAddToQueueNext(track) }
                        )
                    }
                }

                // VIDEOS (on VIDEOS tab, ALWAYS on ALL when available, and automatically on SONGS when songs are empty/sparse!)
                val showVideos = videosForTab.isNotEmpty() && (
                    tab == SearchCategoryTab.VIDEOS ||
                        tab == SearchCategoryTab.ALL ||
                        (tab == SearchCategoryTab.SONGS && res.usedVideoFallback)
                    )
                if (showVideos) {
                    val displayedVideos = if (tab == SearchCategoryTab.ALL && songsForTab.isNotEmpty()) {
                        videosForTab.take(5)
                    } else videosForTab
                    val videoHeaderTitle = when {
                        tab == SearchCategoryTab.SONGS && res.songs.isEmpty() -> "Videos & YouTube Audio"
                        tab == SearchCategoryTab.SONGS -> "More from YouTube Videos"
                        res.songs.isEmpty() && tab == SearchCategoryTab.ALL -> "Videos & YouTube Audio"
                        else -> "Videos & Live"
                    }
                    item {
                        Column {
                            SearchSectionHeader(
                                title = videoHeaderTitle,
                                actionLabel = if (tab != SearchCategoryTab.VIDEOS && videosForTab.size > displayedVideos.size) "See all" else null,
                                onAction = { onCategoryTabChange(SearchCategoryTab.VIDEOS) }
                            )
                            if (res.songs.isEmpty() && res.usedVideoFallback && tab != SearchCategoryTab.VIDEOS) {
                                Text(
                                    text = "No official songs matched — showing playable YouTube videos",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                    color = SearchSubtleGray,
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    items(displayedVideos, key = { "sr_vid_${it.id}" }) { track ->
                        SearchPlayableRow(
                            track = track,
                            isActive = uiState.currentTrack.id == track.id && uiState.hasActiveTrack,
                            isPlaying = uiState.isPlaying,
                            dlProgress = uiState.downloadProgress[track.id],
                            badge = "VIDEO",
                            onClick = {
                                showSuggestions = false
                                keyboardController?.hide()
                                onPlayTrack(track, res.videos)
                            },
                            onDownload = { onToggleDownload(track) },
                            onMore = { onAddToQueueNext(track) }
                        )
                    }
                }

                // ARTISTS (carousel on ALL, full list on ARTISTS)
                if ((tab == SearchCategoryTab.ALL || tab == SearchCategoryTab.ARTISTS) && res.artists.isNotEmpty()) {
                    item {
                        SearchSectionHeader(
                            title = "Artists",
                            actionLabel = if (tab == SearchCategoryTab.ALL && res.artists.size > 4) "See all" else null,
                            onAction = { onCategoryTabChange(SearchCategoryTab.ARTISTS) }
                        )
                    }
                    if (tab == SearchCategoryTab.ALL) {
                        item {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 18.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                items(res.artists, key = { it.id }) { artist ->
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .width(104.dp)
                                            .clickable {
                                                keyboardController?.hide()
                                                onOpenArtist(artist)
                                            }
                                    ) {
                                        AudraArtwork(
                                            spec = artist.artwork,
                                            modifier = Modifier.size(92.dp),
                                            shape = CircleShape,
                                            showGlassRim = false
                                        )
                                        Spacer(modifier = Modifier.height(7.dp))
                                        Text(
                                            text = artist.name,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 13.5.sp
                                            ),
                                            color = AudraTextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = artist.subtitle.removePrefix("Artist • ").removePrefix("Artist · "),
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                                            color = SearchSubtleGray,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        items(res.artists, key = { "artlist_${it.id}" }) { artist ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        keyboardController?.hide()
                                        onOpenArtist(artist)
                                    }
                                    .padding(horizontal = 18.dp, vertical = 6.dp)
                            ) {
                                AudraArtwork(
                                    spec = artist.artwork,
                                    modifier = Modifier.size(54.dp),
                                    shape = CircleShape,
                                    showGlassRim = false
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = artist.name,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = AudraTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = artist.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SearchSubtleGray,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = SearchSubtleGray,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                // ALBUMS (carousel on ALL, full list on ALBUMS)
                if ((tab == SearchCategoryTab.ALL || tab == SearchCategoryTab.ALBUMS) && res.albums.isNotEmpty()) {
                    item {
                        SearchSectionHeader(
                            title = "Albums",
                            actionLabel = if (tab == SearchCategoryTab.ALL && res.albums.size > 4) "See all" else null,
                            onAction = { onCategoryTabChange(SearchCategoryTab.ALBUMS) }
                        )
                    }
                    if (tab == SearchCategoryTab.ALL) {
                        item {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 18.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(res.albums, key = { it.id }) { col ->
                                    CollectionSquareCard(
                                        collection = col,
                                        onClick = {
                                            keyboardController?.hide()
                                            onOpenCollection(col)
                                        }
                                    )
                                }
                            }
                        }
                    } else {
                        items(res.albums, key = { "alblist_${it.id}" }) { col ->
                            SearchCollectionRow(
                                collection = col,
                                onClick = {
                                    keyboardController?.hide()
                                    onOpenCollection(col)
                                }
                            )
                        }
                    }
                }

                // PLAYLISTS (carousel on ALL, full list on PLAYLISTS)
                if ((tab == SearchCategoryTab.ALL || tab == SearchCategoryTab.PLAYLISTS) && res.playlists.isNotEmpty()) {
                    item {
                        SearchSectionHeader(
                            title = "Playlists",
                            actionLabel = if (tab == SearchCategoryTab.ALL && res.playlists.size > 4) "See all" else null,
                            onAction = { onCategoryTabChange(SearchCategoryTab.PLAYLISTS) }
                        )
                    }
                    if (tab == SearchCategoryTab.ALL) {
                        item {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 18.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(res.playlists, key = { it.id }) { col ->
                                    CollectionSquareCard(
                                        collection = col,
                                        onClick = {
                                            keyboardController?.hide()
                                            onOpenCollection(col)
                                        }
                                    )
                                }
                            }
                        }
                    } else {
                        items(res.playlists, key = { "pllist_${it.id}" }) { col ->
                            SearchCollectionRow(
                                collection = col,
                                onClick = {
                                    keyboardController?.hide()
                                    onOpenCollection(col)
                                }
                            )
                        }
                    }
                }

                // IN YOUR LIBRARY (shown on ALL when matching, or exclusively on LIBRARY tab)
                val showLibrary = tab == SearchCategoryTab.LIBRARY ||
                    (tab == SearchCategoryTab.ALL && (matchedLibraryTracks.isNotEmpty() || matchedLibraryCollections.isNotEmpty()))
                if (showLibrary) {
                    if (matchedLibraryCollections.isNotEmpty()) {
                        item {
                            SearchSectionHeader(title = "Your playlists & albums")
                        }
                        item {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 18.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(matchedLibraryCollections, key = { "libcol_${it.id}" }) { col ->
                                    CollectionSquareCard(
                                        collection = col,
                                        onClick = {
                                            keyboardController?.hide()
                                            onOpenCollection(col)
                                        }
                                    )
                                }
                            }
                        }
                    }
                    if (matchedLibraryTracks.isNotEmpty()) {
                        item {
                            SearchSectionHeader(title = "In your library (${matchedLibraryTracks.size})")
                        }
                        items(matchedLibraryTracks, key = { "lib_${it.id}" }) { track ->
                            TrackRow(
                                track = track,
                                isActive = uiState.currentTrack.id == track.id && uiState.hasActiveTrack,
                                isPlaying = uiState.isPlaying,
                                showQualityBadge = uiState.settings.showBitrateBadges,
                                onClick = {
                                    keyboardController?.hide()
                                    onPlayTrack(track, matchedLibraryTracks)
                                },
                                onFavoriteClick = { onToggleFavorite(track.id) },
                                onMoreClick = { onAddToQueueNext(track) },
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )
                        }
                    }
                }

                // Clean Empty State (with Retry + quick jump to Videos tab!)
                val noResults = when (tab) {
                    SearchCategoryTab.ALL -> res.isEmpty && matchedLibraryTracks.isEmpty() && matchedLibraryCollections.isEmpty()
                    SearchCategoryTab.SONGS -> res.songs.isEmpty() && res.videos.isEmpty()
                    SearchCategoryTab.VIDEOS -> res.videos.isEmpty()
                    SearchCategoryTab.ALBUMS -> res.albums.isEmpty()
                    SearchCategoryTab.PLAYLISTS -> res.playlists.isEmpty()
                    SearchCategoryTab.ARTISTS -> res.artists.isEmpty()
                    SearchCategoryTab.LIBRARY -> matchedLibraryTracks.isEmpty() && matchedLibraryCollections.isEmpty()
                }
                if (noResults && !uiState.isSearchingYt) {
                    item {
                        val palette = LocalAudraPalette.current
                        val primaryBtnBg = if (palette.isLight) Color(0xFF111114) else Color.White
                        val primaryBtnFg = if (palette.isLight) Color.White else Color.Black
                        val emptyLabel = if (tab == SearchCategoryTab.ALL) {
                            "No results found for \"$q\""
                        } else {
                            "No ${tab.label.lowercase()} found for \"$q\""
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 28.dp, vertical = 38.dp)
                        ) {
                            Text(
                                text = emptyLabel,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = AudraTextPrimary
                            )
                            if (!isOfflineUi) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(SearchPillBg)
                                            .border(0.75.dp, AudraGlassBorder, CircleShape)
                                            .clickable {
                                                showSuggestions = false
                                                onRetrySearch()
                                            }
                                            .padding(horizontal = 16.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = "Retry search",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = AudraTextPrimary
                                        )
                                    }
                                    if (tab != SearchCategoryTab.VIDEOS) {
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(primaryBtnBg)
                                                .clickable {
                                                    showSuggestions = false
                                                    onCategoryTabChange(SearchCategoryTab.VIDEOS)
                                                }
                                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                        ) {
                                            Text(
                                                text = "Search Videos",
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                color = primaryBtnFg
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

@Composable
private fun SearchSectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            ),
            color = AudraTextPrimary
        )
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .border(0.75.dp, AudraGlassBorder, CircleShape)
                    .clickable(onClick = onAction)
                    .padding(horizontal = 11.dp, vertical = 4.dp)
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
private fun SearchTopResultCard(
    track: Track,
    isVideo: Boolean,
    isActive: Boolean,
    isPlaying: Boolean,
    dlProgress: Float?,
    onClick: () -> Unit,
    onDownload: () -> Unit,
    onMore: () -> Unit
) {
    val palette = LocalAudraPalette.current
    val activeGreen = if (palette.isLight) Color(0xFF137A37) else Color(0xFF1DB954)
    val dlTint = if (palette.isLight) Color(0xFF0284C7) else AudraAccentCyan
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(SearchPillBg)
            .border(0.75.dp, AudraGlassBorder, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = 6.dp, top = 12.dp, bottom = 12.dp)
    ) {
        Box(modifier = Modifier.size(64.dp)) {
            AudraArtwork(
                spec = track.artwork,
                modifier = Modifier.size(64.dp),
                cornerRadius = 10.dp,
                showGlassRim = false
            )
            if (isActive) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .matchParentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.Black.copy(alpha = 0.55f))
                ) {
                    AnimatedEqualizerBars(
                        isPlaying = isPlaying,
                        color = Color(0xFF1DB954),
                        maxHeight = 16.dp
                    )
                }
            }
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = if (isActive) activeGreen else AudraTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (isVideo) "VIDEO" else "SONG",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = AudraTextPrimary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(palette.chipBg)
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                )
                Text(
                    text = buildString {
                        append(track.artist)
                        if (track.durationSec > 0) {
                            append(" · ")
                            append(formatDuration(track.durationSec))
                        }
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = AudraTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (dlProgress != null) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(38.dp)) {
                CircularProgressIndicator(
                    progress = { dlProgress },
                    color = dlTint,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp)
                )
            }
        } else {
            IconButton(
                onClick = onDownload,
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    imageVector = if (track.isDownloaded) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                    contentDescription = "Download offline",
                    tint = if (track.isDownloaded) dlTint else SearchSubtleGray,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
        IconButton(
            onClick = onMore,
            modifier = Modifier.size(38.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = "More",
                tint = SearchSubtleGray,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
private fun SearchPlayableRow(
    track: Track,
    isActive: Boolean,
    isPlaying: Boolean,
    dlProgress: Float?,
    badge: String?,
    onClick: () -> Unit,
    onDownload: () -> Unit,
    onMore: () -> Unit
) {
    val palette = LocalAudraPalette.current
    val activeGreen = if (palette.isLight) Color(0xFF137A37) else Color(0xFF1DB954)
    val dlTint = if (palette.isLight) Color(0xFF0284C7) else AudraAccentCyan
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 18.dp, end = 8.dp, top = 5.dp, bottom = 5.dp)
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
                        .background(Color.Black.copy(alpha = 0.55f))
                ) {
                    AnimatedEqualizerBars(
                        isPlaying = isPlaying,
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
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold
                ),
                color = if (isActive) activeGreen else AudraTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!badge.isNullOrBlank()) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = AudraTextPrimary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(palette.chipBg)
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
                Text(
                    text = track.artist,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = AudraTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }
        }
        if (track.durationSec > 0) {
            Text(
                text = formatDuration(track.durationSec),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                color = SearchSubtleGray,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
        if (dlProgress != null) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(38.dp)) {
                CircularProgressIndicator(
                    progress = { dlProgress },
                    color = dlTint,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp)
                )
            }
        } else {
            IconButton(
                onClick = onDownload,
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    imageVector = if (track.isDownloaded) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                    contentDescription = "Download offline",
                    tint = if (track.isDownloaded) dlTint else SearchSubtleGray,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        IconButton(
            onClick = onMore,
            modifier = Modifier.size(38.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = "More",
                tint = SearchSubtleGray,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
private fun SearchCollectionRow(
    collection: MusicCollection,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 6.dp)
    ) {
        AudraArtwork(
            spec = collection.artwork,
            modifier = Modifier.size(56.dp),
            cornerRadius = 8.dp,
            showGlassRim = false
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = collection.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp
                ),
                color = AudraTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = collection.subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = SearchSubtleGray,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = SearchSubtleGray,
            modifier = Modifier.size(20.dp)
        )
    }
}
