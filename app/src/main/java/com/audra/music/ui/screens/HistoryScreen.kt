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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.audra.music.data.history.HistoryEntry
import com.audra.music.data.model.Track
import com.audra.music.ui.components.TrackRow
import com.audra.music.ui.state.AudraUiState
import com.audra.music.ui.theme.AudraGlassBorder
import com.audra.music.ui.theme.AudraSurface
import com.audra.music.ui.theme.AudraSurfaceElevated
import com.audra.music.ui.theme.AudraTextPrimary
import com.audra.music.ui.theme.AudraTextSecondary
import com.audra.music.ui.theme.AudraTextTertiary
import com.audra.music.ui.theme.LocalAudraPalette
import java.util.Calendar

data class HistoryDateGroup(
    val title: String,
    val tracks: List<Track>
)

/**
 * Groups persisted listening history entries into YouTube Music–style date buckets:
 * Today, Yesterday, This week, and Earlier.
 */
fun groupHistoryEntriesByDate(
    entries: List<HistoryEntry>,
    fallbackTracks: List<Track> = emptyList()
): List<HistoryDateGroup> {
    if (entries.isEmpty()) {
        return if (fallbackTracks.isEmpty()) emptyList()
        else listOf(HistoryDateGroup("Recently played", fallbackTracks))
    }

    val cal = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val startOfToday = cal.timeInMillis
    val startOfYesterday = startOfToday - 24L * 60L * 60L * 1000L
    val startOfWeek = startOfToday - 6L * 24L * 60L * 60L * 1000L

    val today = mutableListOf<Track>()
    val yesterday = mutableListOf<Track>()
    val thisWeek = mutableListOf<Track>()
    val earlier = mutableListOf<Track>()

    entries.forEach { entry ->
        when {
            entry.lastPlayedMs >= startOfToday -> today.add(entry.track)
            entry.lastPlayedMs >= startOfYesterday -> yesterday.add(entry.track)
            entry.lastPlayedMs >= startOfWeek -> thisWeek.add(entry.track)
            else -> earlier.add(entry.track)
        }
    }

    return buildList {
        if (today.isNotEmpty()) add(HistoryDateGroup("Today", today))
        if (yesterday.isNotEmpty()) add(HistoryDateGroup("Yesterday", yesterday))
        if (thisWeek.isNotEmpty()) add(HistoryDateGroup("This week", thisWeek))
        if (earlier.isNotEmpty()) add(HistoryDateGroup("Earlier", earlier))
    }
}

@Composable
fun HistoryScreen(
    uiState: AudraUiState,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onOpenSearch: () -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onTrackMore: (Track) -> Unit,
    onClearHistory: () -> Unit
) {
    val accent = LocalAudraPalette.current.primaryGlow
    var showClearConfirm by remember { mutableStateOf(false) }

    val groups = remember(uiState.historyEntries, uiState.history) {
        groupHistoryEntriesByDate(uiState.historyEntries, uiState.history)
    }
    val allHistoryTracks = remember(groups) {
        groups.flatMap { it.tracks }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = AudraSurface,
            titleContentColor = AudraTextPrimary,
            textContentColor = AudraTextSecondary,
            title = { Text("Clear listening history?") },
            text = { Text("This removes your recently played songs from Audra's local history.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        onClearHistory()
                    }
                ) {
                    Text("Clear", color = Color(0xFFFF6B7A), fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("Cancel", color = AudraTextSecondary)
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 12.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // YouTube Music–style top header: Back + History + Clear + Search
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
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = AudraTextPrimary,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "History",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = AudraTextPrimary
                    )
                    if (allHistoryTracks.isNotEmpty()) {
                        Text(
                            text = "${allHistoryTracks.size} recently played",
                            style = MaterialTheme.typography.bodySmall,
                            color = AudraTextSecondary
                        )
                    }
                }
                if (allHistoryTracks.isNotEmpty()) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable { showClearConfirm = true }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Clear history",
                            tint = AudraTextSecondary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                }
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
            }
        }

        if (allHistoryTracks.isEmpty()) {
            item {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 32.dp, vertical = 72.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(AudraSurfaceElevated)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = AudraTextSecondary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "No listening history yet",
                        style = MaterialTheme.typography.titleMedium,
                        color = AudraTextPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Songs you play will show up here, organized by day just like YouTube Music.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AudraTextSecondary
                    )
                }
            }
        } else {
            // Play All / Shuffle bar
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(accent)
                            .clickable { onPlayTrack(allHistoryTracks.first(), allHistoryTracks) }
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Play All", style = MaterialTheme.typography.labelLarge, color = Color.White)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(AudraSurfaceElevated)
                            .border(0.75.dp, AudraGlassBorder, RoundedCornerShape(14.dp))
                            .clickable {
                                val shuffled = allHistoryTracks.shuffled()
                                onPlayTrack(shuffled.first(), shuffled)
                            }
                    ) {
                        Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = AudraTextPrimary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Shuffle", style = MaterialTheme.typography.labelLarge, color = AudraTextPrimary)
                    }
                }
            }

            // Date-grouped sections: Today / Yesterday / This week / Earlier
            groups.forEach { group ->
                item(key = "hist_hdr_${group.title}") {
                    Text(
                        text = group.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = AudraTextPrimary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 2.dp)
                    )
                }
                items(
                    items = group.tracks,
                    key = { t -> "hist_${group.title}_${t.id}" }
                ) { track ->
                    TrackRow(
                        track = track,
                        isActive = uiState.currentTrack.id == track.id,
                        isPlaying = uiState.isPlaying,
                        showQualityBadge = uiState.settings.showBitrateBadges,
                        onClick = { onPlayTrack(track, allHistoryTracks) },
                        onFavoriteClick = { onToggleFavorite(track.id) },
                        onMoreClick = { onTrackMore(track) },
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }
            }
        }
    }
}
