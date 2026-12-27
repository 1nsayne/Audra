package com.audra.music.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.audra.music.R
import com.audra.music.data.history.RecapAnalytics
import com.audra.music.data.history.RecapPeriod
import com.audra.music.data.model.ArtworkSpec
import com.audra.music.data.model.AudioSource
import com.audra.music.data.model.CollectionType
import com.audra.music.data.model.HomeSectionId
import com.audra.music.data.model.MusicCollection
import com.audra.music.data.model.Track
import com.audra.music.ui.components.AnimatedEqualizerBars
import com.audra.music.ui.components.AudraArtwork
import com.audra.music.ui.components.TrackRow
import com.audra.music.ui.state.AudraUiState
import com.audra.music.ui.theme.AudraTextPrimary
import com.audra.music.ui.theme.AudraTextSecondary
import com.audra.music.ui.theme.LocalAudraLayout
import com.audra.music.ui.theme.LocalAudraPalette

private enum class OfflineHomeFilter(val label: String) {
    ALL("All"),
    LOCAL("Local Files"),
    DOWNLOADED("Downloaded"),
    HI_RES("Hi-Res"),
    FAVORITES("Favorites")
}

private enum class OfflineTrackSort(val label: String) {
    DEFAULT("Default"),
    TITLE("A–Z"),
    ARTIST("Artist"),
    HI_RES("Hi-Res first")
}

private data class OfflineArtistGroup(
    val name: String,
    val artwork: ArtworkSpec,
    val trackCount: Int,
    val tracks: List<Track>
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocalOfflineHomeScreen(
    uiState: AudraUiState,
    bottomContentPadding: Dp,
    onPlayTrack: (Track, List<Track>, String) -> Unit,
    onOpenCollection: (MusicCollection) -> Unit,
    onOpenArtist: (String, String?) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onTrackMore: (Track) -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenLibraryFolders: () -> Unit,
    onOpenLibraryPlaylists: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenRecap: (RecapPeriod) -> Unit = {},
    onToggleLocalOnlyMode: () -> Unit,
    onRequestAudioPermission: () -> Unit,
    onRescanLocal: () -> Unit
) {
    val palette = LocalAudraPalette.current
    val layout = LocalAudraLayout.current
    val isLight = palette.isLight
    val surfaceBg = palette.surfaceBg
    val chipBg = palette.chipBg
    val borderCol = palette.borderColor
    val primaryBtnBg = if (isLight) Color(0xFF111114) else Color.White
    val primaryBtnFg = if (isLight) Color.White else Color(0xFF0B0B0E)
    val hiResAccent = if (isLight) Color(0xFFB45309) else Color(0xFFFBBF24)
    val offlineAmber = if (isLight) Color(0xFFD97706) else Color(0xFFFBBF24)
    val localEmerald = if (isLight) Color(0xFF059669) else Color(0xFF34D399)

    var activeFilter by remember { mutableStateOf(OfflineHomeFilter.ALL) }
    var trackSort by remember { mutableStateOf(OfflineTrackSort.DEFAULT) }

    // Strictly playable offline tracks ONLY (local device files + Music/Audra downloads)
    val playableTracks = remember(uiState.tracks, uiState.downloadedTracks) {
        (uiState.tracks.filter { it.isPlayableOffline } + uiState.downloadedTracks)
            .distinctBy { it.id }
    }
    val localOnlyTracks = remember(playableTracks) {
        playableTracks.filter { it.source == AudioSource.LOCAL }
    }
    val downloadedTracks = remember(playableTracks) {
        playableTracks.filter { it.source == AudioSource.DOWNLOADED || it.isDownloaded }
    }
    val hiResTracks = remember(playableTracks) {
        playableTracks.filter { it.isHiResAudio }
    }
    val favoriteOfflineTracks = remember(playableTracks) {
        playableTracks.filter { it.isFavorite }
    }

    val totalDurationLabel = remember(playableTracks) {
        val totalSec = playableTracks.sumOf { it.durationSec.coerceAtLeast(0) }
        val hrs = totalSec / 3600
        val mins = (totalSec % 3600) / 60
        when {
            hrs > 0 -> "${hrs}h ${mins}m"
            mins > 0 -> "${mins} min"
            else -> "Ready"
        }
    }

    // Playable offline recent history
    val recentOfflineTracks = remember(uiState.history, playableTracks) {
        val playableById = playableTracks.associateBy { it.id }
        uiState.history.mapNotNull { h ->
            playableById[h.id] ?: h.takeIf { it.isPlayableOffline }
        }.distinctBy { it.id }.take(12)
    }

    // Playable offline albums (collections containing at least 1 playable offline track)
    val offlineAlbums = remember(uiState.collections, playableTracks) {
        val playableIds = playableTracks.map { it.id }.toSet()
        uiState.collections.filter { col ->
            col.type == CollectionType.ALBUM &&
                (col.source == AudioSource.LOCAL || col.source == AudioSource.DOWNLOADED ||
                    col.trackIds.any { it in playableIds })
        }.take(16)
    }

    // Playable offline playlists (custom playlists or mixes that contain offline playable tracks)
    val offlinePlaylists = remember(uiState.collections, playableTracks) {
        val playableIds = playableTracks.map { it.id }.toSet()
        uiState.collections.filter { col ->
            col.type != CollectionType.ALBUM &&
                col.trackIds.any { it in playableIds }
        }
    }

    // Offline artists derived cleanly from playable tracks
    val offlineArtists = remember(playableTracks) {
        playableTracks
            .filter { it.artist.isNotBlank() && !it.artist.equals("Unknown Artist", ignoreCase = true) }
            .groupBy { it.artist.trim() }
            .entries
            .sortedByDescending { it.value.size }
            .take(16)
            .map { (name, tracks) ->
                OfflineArtistGroup(
                    name = name,
                    artwork = tracks.first().artwork,
                    trackCount = tracks.size,
                    tracks = tracks
                )
            }
    }

    // Filtered + sorted tracks for the browseable Songs section
    val filteredTracks = remember(
        playableTracks, localOnlyTracks, downloadedTracks, hiResTracks, favoriteOfflineTracks,
        activeFilter, trackSort
    ) {
        val base = when (activeFilter) {
            OfflineHomeFilter.ALL -> playableTracks
            OfflineHomeFilter.LOCAL -> localOnlyTracks
            OfflineHomeFilter.DOWNLOADED -> downloadedTracks
            OfflineHomeFilter.HI_RES -> hiResTracks
            OfflineHomeFilter.FAVORITES -> favoriteOfflineTracks
        }
        when (trackSort) {
            OfflineTrackSort.DEFAULT -> base
            OfflineTrackSort.TITLE -> base.sortedBy { it.title.lowercase() }
            OfflineTrackSort.ARTIST -> base.sortedBy { it.artist.lowercase() }
            OfflineTrackSort.HI_RES -> base.sortedWith(
                compareByDescending<Track> { it.isHiResAudio }
                    .thenByDescending { it.format.sampleRateHz }
                    .thenBy { it.title.lowercase() }
            )
        }
    }

    val availableFilters = remember(hiResTracks.size, favoriteOfflineTracks.size, downloadedTracks.size, localOnlyTracks.size) {
        buildList {
            add(OfflineHomeFilter.ALL)
            if (localOnlyTracks.isNotEmpty()) add(OfflineHomeFilter.LOCAL)
            if (downloadedTracks.isNotEmpty()) add(OfflineHomeFilter.DOWNLOADED)
            if (hiResTracks.isNotEmpty()) add(OfflineHomeFilter.HI_RES)
            if (favoriteOfflineTracks.isNotEmpty()) add(OfflineHomeFilter.FAVORITES)
        }
    }

    // Reset filter if it becomes empty
    if (activeFilter !in availableFilters) {
        activeFilter = OfflineHomeFilter.ALL
    }

    val isManualLocalMode = uiState.settings.localOnlyMode
    val isNoData = uiState.networkStatus.isOffline

    val spinTransition = rememberInfiniteTransition(label = "offlineRescanSpin")
    val spinAngle by spinTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "offlineRescanAngle"
    )

    val pullRefreshState = rememberPullToRefreshState()

    PullToRefreshBox(
        isRefreshing = uiState.isScanningLocal,
        onRefresh = onRescanLocal,
        state = pullRefreshState,
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = pullRefreshState,
                isRefreshing = uiState.isScanningLocal,
                containerColor = surfaceBg,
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
            // ── 1. Clean Studio Top Header with Mode Pill + Rescan + Search + Settings ──
            item(key = "offline_header") {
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
                            fontSize = 24.sp,
                            letterSpacing = (-0.5).sp
                        ),
                        color = AudraTextPrimary
                    )
                    Spacer(modifier = Modifier.width(9.dp))

                    // Calm Mode Status Pill (1-tap return to Online when data is available!)
                    val pillAccent = if (isNoData && !isManualLocalMode) offlineAmber else localEmerald
                    val pillLabel = when {
                        isManualLocalMode && !isNoData -> "Local · Tap for online"
                        isManualLocalMode -> "Local Mode"
                        else -> "Offline"
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .height(28.dp)
                            .clip(CircleShape)
                            .background(pillAccent.copy(alpha = if (isLight) 0.12f else 0.15f))
                            .border(0.75.dp, pillAccent.copy(alpha = 0.38f), CircleShape)
                            .then(
                                if (isManualLocalMode && !isNoData) {
                                    Modifier.clickable(onClick = onToggleLocalOnlyMode)
                                } else Modifier
                            )
                            .padding(horizontal = 9.dp)
                    ) {
                        Icon(
                            imageVector = if (isNoData && !isManualLocalMode) Icons.Rounded.WifiOff else Icons.Rounded.SdStorage,
                            contentDescription = null,
                            tint = pillAccent,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = pillLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp
                            ),
                            color = pillAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    if (uiState.hasAudioPermission) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .clickable(enabled = !uiState.isScanningLocal, onClick = onRescanLocal)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Rescan offline music",
                                tint = AudraTextPrimary.copy(alpha = 0.85f),
                                modifier = Modifier
                                    .size(20.dp)
                                    .rotate(if (uiState.isScanningLocal) spinAngle else 0f)
                            )
                        }
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onOpenSearch)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search offline library",
                            tint = AudraTextPrimary,
                            modifier = Modifier.size(21.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    val signedInAccount = uiState.settings.ytAccount.takeIf { uiState.settings.ytMusicSignedIn }
                    val avatarUrl = signedInAccount?.avatarUrl
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(chipBg)
                            .border(0.85.dp, borderCol, CircleShape)
                            .clickable(onClick = onOpenSettings)
                    ) {
                        when {
                            !avatarUrl.isNullOrBlank() -> {
                                AsyncImage(
                                    model = avatarUrl,
                                    contentDescription = "Settings",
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
                                    contentDescription = "Settings",
                                    tint = AudraTextPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // ── 2. Hero Offline Studio Card (Clean Apple Music / Oto Matte Aesthetic) ──
            item(key = "offline_hero_card") {
                val heroGradient = if (isLight) {
                    Brush.linearGradient(
                        colors = listOf(Color(0xFFFFFFFF), Color(0xFFF5F5F8))
                    )
                } else {
                    Brush.linearGradient(
                        colors = listOf(
                            surfaceBg,
                            palette.elevatedBg.copy(alpha = 0.92f)
                        )
                    )
                }

                Column(
                    modifier = Modifier
                        .padding(horizontal = 18.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(heroGradient)
                        .border(0.85.dp, borderCol, RoundedCornerShape(22.dp))
                        .padding(horizontal = 18.dp, vertical = 18.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (isNoData && !isManualLocalMode) "NO DATA · OFFLINE PLAYER" else "OFFLINE STUDIO",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.1.sp
                            ),
                            color = AudraTextSecondary
                        )
                        if (hiResTracks.isNotEmpty()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(hiResAccent.copy(alpha = if (isLight) 0.12f else 0.16f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = null,
                                    tint = hiResAccent,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "${hiResTracks.size} Hi-Res",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.5.sp
                                    ),
                                    color = hiResAccent
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = if (playableTracks.isNotEmpty()) {
                            "${playableTracks.size} ${if (playableTracks.size == 1) "song" else "songs"} ready"
                        } else {
                            "Your offline music space"
                        },
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = 23.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.4).sp
                        ),
                        color = AudraTextPrimary
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = if (playableTracks.isNotEmpty()) {
                            buildList {
                                add(totalDurationLabel)
                                if (localOnlyTracks.isNotEmpty()) add("${localOnlyTracks.size} local")
                                if (downloadedTracks.isNotEmpty()) add("${downloadedTracks.size} downloaded")
                            }.joinToString(" · ")
                        } else if (!uiState.hasAudioPermission) {
                            "Grant Music & Audio access to play local FLAC, WAV & MP3 files offline."
                        } else {
                            "Add local audio files to your phone or download tracks when online."
                        },
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 13.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = AudraTextSecondary
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    if (playableTracks.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(CircleShape)
                                    .background(primaryBtnBg)
                                    .clickable {
                                        val shuffled = playableTracks.shuffled()
                                        onPlayTrack(shuffled.first(), shuffled, "Offline Shuffle")
                                    }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shuffle,
                                    contentDescription = null,
                                    tint = primaryBtnFg,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(7.dp))
                                Text(
                                    text = "Shuffle all",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = primaryBtnFg
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(CircleShape)
                                    .background(chipBg)
                                    .border(0.75.dp, borderCol, CircleShape)
                                    .clickable {
                                        onPlayTrack(playableTracks.first(), playableTracks, "Offline Library")
                                    }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = AudraTextPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Play all",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = AudraTextPrimary
                                )
                            }
                        }
                    } else if (!uiState.hasAudioPermission) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .clip(CircleShape)
                                .background(primaryBtnBg)
                                .clickable(onClick = onRequestAudioPermission)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SdStorage,
                                contentDescription = null,
                                tint = primaryBtnFg,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Scan device music",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = primaryBtnFg
                            )
                        }
                    }
                }
            }

            // ── 3. Audio Permission Banner (if user has downloaded tracks but hasn't scanned local storage yet) ──
            if (!uiState.hasAudioPermission && playableTracks.isNotEmpty()) {
                item(key = "offline_perm_card") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(horizontal = 18.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(surfaceBg)
                            .border(0.75.dp, borderCol, RoundedCornerShape(16.dp))
                            .clickable(onClick = onRequestAudioPermission)
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(chipBg)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SdStorage,
                                contentDescription = null,
                                tint = AudraTextPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Include phone audio files",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = AudraTextPrimary
                            )
                            Text(
                                text = "Grant access to scan FLAC, WAV & MP3 folders",
                                style = MaterialTheme.typography.bodySmall,
                                color = AudraTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(primaryBtnBg)
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "Allow",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = primaryBtnFg
                            )
                        }
                    }
                }
            }

            // ── 4. 2x2 Quick-Access Studio Bento Tiles (Apple Music / Oto Signature Grid) ──
            if (playableTracks.isNotEmpty() || uiState.localFolders.isNotEmpty()) {
                item(key = "offline_quick_bento") {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(horizontal = 18.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OfflineQuickTile(
                                icon = Icons.Rounded.DownloadDone,
                                title = "Downloads",
                                subtitle = "${downloadedTracks.size} saved",
                                active = activeFilter == OfflineHomeFilter.DOWNLOADED,
                                onClick = onOpenDownloads,
                                modifier = Modifier.weight(1f)
                            )
                            OfflineQuickTile(
                                icon = Icons.Rounded.Favorite,
                                title = "Favorites",
                                subtitle = "${favoriteOfflineTracks.size} liked",
                                active = activeFilter == OfflineHomeFilter.FAVORITES,
                                onClick = {
                                    if (favoriteOfflineTracks.isNotEmpty()) {
                                        activeFilter = if (activeFilter == OfflineHomeFilter.FAVORITES) {
                                            OfflineHomeFilter.ALL
                                        } else OfflineHomeFilter.FAVORITES
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (hiResTracks.isNotEmpty()) {
                                OfflineQuickTile(
                                    icon = Icons.Rounded.GraphicEq,
                                    title = "Hi-Res Audio",
                                    subtitle = "${hiResTracks.size} lossless",
                                    accentTint = hiResAccent,
                                    active = activeFilter == OfflineHomeFilter.HI_RES,
                                    onClick = {
                                        activeFilter = if (activeFilter == OfflineHomeFilter.HI_RES) {
                                            OfflineHomeFilter.ALL
                                        } else OfflineHomeFilter.HI_RES
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                OfflineQuickTile(
                                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                                    title = "Playlists",
                                    subtitle = "${offlinePlaylists.size} offline",
                                    active = false,
                                    onClick = onOpenLibraryPlaylists,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            OfflineQuickTile(
                                icon = Icons.Rounded.Folder,
                                title = "Folders",
                                subtitle = "${uiState.localFolders.size} on device",
                                active = false,
                                onClick = onOpenLibraryFolders,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // ── 4b. Scheduled Slim Audra Recap Banner (weekly, monthly & December year-end) ──
            if (HomeSectionId.RECAP_CARD !in uiState.settings.homeHiddenSections) {
                val recapPrompt = RecapAnalytics.activeRecapPrompt()
                if (recapPrompt != null) {
                    item(key = "offline_recap_card") {
                        HomeRecapBannerCard(
                            label = recapPrompt.label,
                            onOpenRecap = { onOpenRecap(recapPrompt.initialPeriod) },
                            modifier = Modifier.padding(horizontal = 18.dp)
                        )
                    }
                }
            }

            // ── 5. Pure Offline Filter Pill Strip (Zero Online Moods) ──
            if (availableFilters.size > 1) {
                item(key = "offline_filter_pills") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(availableFilters) { filter ->
                            val selected = filter == activeFilter
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .height(34.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) primaryBtnBg else chipBg)
                                    .border(
                                        width = if (selected) 0.dp else 0.6.dp,
                                        color = if (selected) Color.Transparent else borderCol,
                                        shape = CircleShape
                                    )
                                    .clickable { activeFilter = filter }
                                    .padding(horizontal = 15.dp)
                            ) {
                                Text(
                                    text = filter.label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 13.sp
                                    ),
                                    color = if (selected) primaryBtnFg else AudraTextPrimary
                                )
                            }
                        }
                    }
                }
            }

            // ── 6. Recently Played Offline (Horizontal Editorial Square Cards) ──
            if (activeFilter == OfflineHomeFilter.ALL && recentOfflineTracks.isNotEmpty()) {
                item(key = "offline_recent_shelf") {
                    Column {
                        OfflineSectionHeader(
                            eyebrow = "CONTINUE LISTENING",
                            title = "Recently played",
                            actionLabel = "Play all",
                            onAction = {
                                onPlayTrack(recentOfflineTracks.first(), recentOfflineTracks, "Recently Played Offline")
                            }
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 18.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(recentOfflineTracks, key = { "off_rec_${it.id}" }) { track ->
                                OfflineSquareTrackCard(
                                    track = track,
                                    isActive = uiState.hasActiveTrack && uiState.currentTrack.id == track.id,
                                    isPlaying = uiState.isPlaying,
                                    cardSize = 136.dp,
                                    onClick = { onPlayTrack(track, recentOfflineTracks, "Recently Played Offline") }
                                )
                            }
                        }
                    }
                }
            }

            // ── 7. Hi-Res & Lossless Studio Masters Shelf ──
            if (hiResTracks.isNotEmpty() && (activeFilter == OfflineHomeFilter.ALL || activeFilter == OfflineHomeFilter.HI_RES)) {
                item(key = "offline_hires_shelf") {
                    val pages = remember(hiResTracks) { hiResTracks.take(12).chunked(3) }
                    Column {
                        OfflineSectionHeader(
                            eyebrow = "LOSSLESS & HI-RES",
                            title = "Studio quality files",
                            actionLabel = "Play all",
                            onAction = {
                                onPlayTrack(hiResTracks.first(), hiResTracks, "Hi-Res Audio")
                            }
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 18.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(pages) { pageTracks ->
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier
                                        .width(layout.wideColumnCardWidth)
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(surfaceBg)
                                        .border(0.7.dp, borderCol, RoundedCornerShape(18.dp))
                                        .padding(vertical = 6.dp)
                                ) {
                                    pageTracks.forEach { track ->
                                        OfflineCompactTrackRow(
                                            track = track,
                                            isActive = uiState.hasActiveTrack && uiState.currentTrack.id == track.id,
                                            isPlaying = uiState.isPlaying,
                                            specHighlight = hiResAccent,
                                            onClick = { onPlayTrack(track, hiResTracks, "Hi-Res Audio") },
                                            onMore = { onTrackMore(track) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ── 8. Downloaded for Offline Shelf ──
            if (downloadedTracks.isNotEmpty() && activeFilter == OfflineHomeFilter.ALL) {
                item(key = "offline_downloaded_shelf") {
                    Column {
                        OfflineSectionHeader(
                            eyebrow = "SAVED TO MUSIC/AUDRA",
                            title = "Downloaded",
                            actionLabel = "Manage",
                            onAction = onOpenDownloads
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 18.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(downloadedTracks.take(12), key = { "off_dl_${it.id}" }) { track ->
                                OfflineSquareTrackCard(
                                    track = track,
                                    isActive = uiState.hasActiveTrack && uiState.currentTrack.id == track.id,
                                    isPlaying = uiState.isPlaying,
                                    cardSize = 136.dp,
                                    onClick = { onPlayTrack(track, downloadedTracks, "Downloads") }
                                )
                            }
                        }
                    }
                }
            }

            // ── 9. Your Offline Albums Shelf ──
            if (offlineAlbums.isNotEmpty() && (activeFilter == OfflineHomeFilter.ALL || activeFilter == OfflineHomeFilter.LOCAL)) {
                item(key = "offline_albums_shelf") {
                    Column {
                        OfflineSectionHeader(
                            eyebrow = "ON THIS DEVICE",
                            title = "Albums"
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 18.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(offlineAlbums, key = { "off_alb_${it.id}" }) { album ->
                                Column(
                                    modifier = Modifier
                                        .width(144.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onOpenCollection(album) }
                                ) {
                                    AudraArtwork(
                                        spec = album.artwork,
                                        modifier = Modifier.size(144.dp),
                                        cornerRadius = 14.dp
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = album.title,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.5.sp
                                        ),
                                        color = AudraTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${album.trackIds.size} tracks",
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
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

            // ── 10. Offline Artists Row (Circular Avatars) ──
            if (offlineArtists.isNotEmpty() && activeFilter == OfflineHomeFilter.ALL) {
                item(key = "offline_artists_shelf") {
                    Column {
                        OfflineSectionHeader(
                            eyebrow = "YOUR ARTISTS",
                            title = "Offline artists"
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 18.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            items(offlineArtists, key = { "off_art_${it.name}" }) { artist ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .width(84.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onOpenArtist(artist.name, artist.artwork.imageUri) }
                                ) {
                                    AudraArtwork(
                                        spec = artist.artwork,
                                        modifier = Modifier.size(76.dp),
                                        shape = CircleShape
                                    )
                                    Spacer(modifier = Modifier.height(7.dp))
                                    Text(
                                        text = artist.name,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp
                                        ),
                                        color = AudraTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = "${artist.trackCount} ${if (artist.trackCount == 1) "song" else "songs"}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                        color = AudraTextSecondary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ── 11. Device Folders Card (Clean Bordered Studio List) ──
            if (uiState.localFolders.isNotEmpty() && (activeFilter == OfflineHomeFilter.ALL || activeFilter == OfflineHomeFilter.LOCAL)) {
                item(key = "offline_folders_card") {
                    val topFolders = remember(uiState.localFolders) { uiState.localFolders.take(5) }
                    Column {
                        OfflineSectionHeader(
                            eyebrow = "DEVICE STORAGE",
                            title = "Folders",
                            actionLabel = if (uiState.localFolders.size > 5) "See all" else null,
                            onAction = if (uiState.localFolders.size > 5) onOpenLibraryFolders else null
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Column(
                            modifier = Modifier
                                .padding(horizontal = 18.dp)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(surfaceBg)
                                .border(0.75.dp, borderCol, RoundedCornerShape(18.dp))
                        ) {
                            topFolders.forEachIndexed { idx, (folderPath, count) ->
                                val folderName = folderPath.trimEnd('/', '\\').substringAfterLast('/').ifBlank { folderPath }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            val folderTracks = playableTracks.filter { it.folderPath == folderPath }
                                            if (folderTracks.isNotEmpty()) {
                                                onPlayTrack(folderTracks.first(), folderTracks, folderName)
                                            }
                                        }
                                        .padding(horizontal = 14.dp, vertical = 12.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(chipBg)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Folder,
                                            contentDescription = null,
                                            tint = AudraTextPrimary.copy(alpha = 0.86f),
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = folderName,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 14.sp
                                            ),
                                            color = AudraTextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "$count ${if (count == 1) "track" else "tracks"} · $folderPath",
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                            color = AudraTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Play folder",
                                        tint = AudraTextSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                if (idx < topFolders.lastIndex) {
                                    HorizontalDivider(
                                        color = palette.dividerColor,
                                        thickness = 0.6.dp,
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ── 12. Browse All Playable Offline Tracks (with inline sort chips) ──
            if (filteredTracks.isNotEmpty()) {
                item(key = "offline_songs_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OfflineSectionHeader(
                            eyebrow = "${filteredTracks.size} ${if (filteredTracks.size == 1) "TRACK" else "TRACKS"}",
                            title = when (activeFilter) {
                                OfflineHomeFilter.ALL -> "All offline songs"
                                OfflineHomeFilter.LOCAL -> "Local files"
                                OfflineHomeFilter.DOWNLOADED -> "Downloaded songs"
                                OfflineHomeFilter.HI_RES -> "Hi-Res & lossless"
                                OfflineHomeFilter.FAVORITES -> "Offline favorites"
                            },
                            actionLabel = "Play",
                            onAction = {
                                onPlayTrack(filteredTracks.first(), filteredTracks, activeFilter.label)
                            }
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 18.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(OfflineTrackSort.entries) { sortOption ->
                                val selected = sortOption == trackSort
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .height(30.dp)
                                        .clip(CircleShape)
                                        .background(if (selected) primaryBtnBg else chipBg)
                                        .clickable { trackSort = sortOption }
                                        .padding(horizontal = 12.dp)
                                ) {
                                    Text(
                                        text = sortOption.label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 11.5.sp
                                        ),
                                        color = if (selected) primaryBtnFg else AudraTextSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                items(
                    items = filteredTracks,
                    key = { "off_song_${it.id}" }
                ) { track ->
                    TrackRow(
                        track = track,
                        isActive = uiState.hasActiveTrack && uiState.currentTrack.id == track.id,
                        isPlaying = uiState.isPlaying,
                        showQualityBadge = uiState.settings.showBitrateBadges,
                        onClick = { onPlayTrack(track, filteredTracks, activeFilter.label) },
                        onFavoriteClick = { onToggleFavorite(track.id) },
                        onMoreClick = { onTrackMore(track) },
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }
            } else if (uiState.hasAudioPermission) {
                item(key = "offline_empty_state") {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 32.dp, vertical = 32.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .background(chipBg)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Headphones,
                                contentDescription = null,
                                tint = AudraTextSecondary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Text(
                            text = "No offline tracks found",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = AudraTextPrimary
                        )
                        Text(
                            text = "Place FLAC, WAV, or MP3 files on your device or download songs while connected to listen without data.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AudraTextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OfflineQuickTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    active: Boolean,
    onClick: () -> Unit,
    accentTint: Color? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalAudraPalette.current
    val tileBg = if (active) {
        if (palette.isLight) Color(0xFF111114) else Color.White
    } else palette.surfaceBg
    val primaryFg = if (active) {
        if (palette.isLight) Color.White else Color(0xFF0B0B0E)
    } else AudraTextPrimary
    val secondaryFg = if (active) {
        primaryFg.copy(alpha = 0.72f)
    } else AudraTextSecondary
    val iconBoxBg = if (active) {
        primaryFg.copy(alpha = 0.14f)
    } else (accentTint?.copy(alpha = if (palette.isLight) 0.12f else 0.16f) ?: palette.chipBg)
    val iconColor = if (active) primaryFg else (accentTint ?: AudraTextPrimary)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(tileBg)
            .border(
                width = 0.75.dp,
                color = if (active) Color.Transparent else palette.borderColor,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 12.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(iconBoxBg)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.5.sp
                ),
                color = primaryFg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.5.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = secondaryFg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun OfflineSectionHeader(
    eyebrow: String,
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val palette = LocalAudraPalette.current
    Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = eyebrow,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.9.sp
                ),
                color = AudraTextSecondary,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    letterSpacing = (-0.3).sp
                ),
                color = AudraTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(palette.chipBg)
                    .border(0.65.dp, palette.borderColor, CircleShape)
                    .clickable(onClick = onAction)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    ),
                    color = AudraTextPrimary
                )
            }
        }
    }
}

@Composable
private fun OfflineSquareTrackCard(
    track: Track,
    isActive: Boolean,
    isPlaying: Boolean,
    cardSize: Dp,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(cardSize)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.size(cardSize)) {
            AudraArtwork(
                spec = track.artwork,
                modifier = Modifier.size(cardSize),
                cornerRadius = 14.dp
            )
            if (isActive) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .matchParentSize()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black.copy(alpha = 0.45f))
                ) {
                    AnimatedEqualizerBars(isPlaying = isPlaying, color = Color.White)
                }
            }
            if (track.isHiResAudio) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(7.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.68f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = track.format.codec,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.4.sp
                        ),
                        color = Color(0xFFFBBF24)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(7.dp))
        Text(
            text = track.title,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                fontSize = 13.5.sp
            ),
            color = AudraTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = track.artist,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
            color = AudraTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun OfflineCompactTrackRow(
    track: Track,
    isActive: Boolean,
    isPlaying: Boolean,
    specHighlight: Color,
    onClick: () -> Unit,
    onMore: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 10.dp, end = 4.dp, top = 7.dp, bottom = 7.dp)
    ) {
        Box(modifier = Modifier.size(46.dp)) {
            AudraArtwork(
                spec = track.artwork,
                modifier = Modifier.size(46.dp),
                cornerRadius = 9.dp
            )
            if (isActive) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .matchParentSize()
                        .clip(RoundedCornerShape(9.dp))
                        .background(Color.Black.copy(alpha = 0.46f))
                ) {
                    AnimatedEqualizerBars(isPlaying = isPlaying, color = Color.White)
                }
            }
        }
        Spacer(modifier = Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                    fontSize = 14.sp
                ),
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
                    text = track.format.compactSpec,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = specHighlight,
                    maxLines = 1
                )
                Text(
                    text = "· ${track.artist}",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = AudraTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }
        }
        IconButton(
            onClick = onMore,
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = "Options",
                tint = AudraTextSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
