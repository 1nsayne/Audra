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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SwapVert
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.audra.music.data.model.MusicCollection
import com.audra.music.data.model.Track
import com.audra.music.ui.components.AudraArtwork
import com.audra.music.ui.components.QualityBadge
import com.audra.music.ui.components.SourcePill
import com.audra.music.ui.components.TrackRow
import com.audra.music.ui.state.AudraUiState
import com.audra.music.ui.theme.AudraAccentCyan
import com.audra.music.ui.theme.AudraAccentYtRed
import com.audra.music.ui.theme.AudraObsidian
import com.audra.music.ui.theme.AudraSurfaceElevated
import com.audra.music.ui.theme.AudraTextPrimary
import com.audra.music.ui.theme.AudraTextSecondary
import com.audra.music.ui.theme.AudraTextTertiary

@Composable
fun CollectionDetailScreen(
    collection: MusicCollection,
    uiState: AudraUiState,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onPlayCollection: (Boolean) -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddToQueueNext: (Track) -> Unit,
    onRenamePlaylist: (MusicCollection) -> Unit = {},
    onDeletePlaylist: (MusicCollection) -> Unit = {},
    onMoveTrack: (String, Int, Int) -> Unit = { _, _, _ -> },
    onRemoveTrack: (String, String) -> Unit = { _, _ -> }
) {
    val liveCollection = uiState.collections.find { it.id == collection.id } ?: collection
    val tracks = liveCollection.trackIds.mapNotNull { id -> uiState.tracks.find { it.id == id } }
    val primary = liveCollection.artwork.primaryColor
    var reorderMode by remember(liveCollection.id) { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        primary.copy(alpha = 0.42f),
                        collection.artwork.secondaryColor.copy(alpha = 0.25f),
                        AudraObsidian,
                        AudraObsidian
                    )
                )
            )
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(top = 8.dp, bottom = bottomContentPadding)
        ) {
            // Top Nav Row
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.3f))
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    if (liveCollection.isCustomEditable) {
                        IconButton(
                            onClick = { reorderMode = !reorderMode },
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    if (reorderMode) AudraAccentCyan.copy(alpha = 0.28f)
                                    else Color.Black.copy(alpha = 0.3f)
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapVert,
                                contentDescription = "Reorder tracks",
                                tint = if (reorderMode) AudraAccentCyan else Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        IconButton(
                            onClick = { onRenamePlaylist(liveCollection) },
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.3f))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Rename playlist",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        IconButton(
                            onClick = { onDeletePlaylist(liveCollection) },
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.3f))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete playlist",
                                tint = AudraAccentYtRed,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    } else {
                        SourcePill(source = liveCollection.source, extraText = "${liveCollection.year}")
                    }
                }
            }

            // Hero Artwork + Metadata
            item {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 14.dp)
                ) {
                    AudraArtwork(
                        spec = liveCollection.artwork,
                        modifier = Modifier
                            .size(216.dp)
                            .shadow(28.dp, RoundedCornerShape(24.dp), spotColor = primary.copy(alpha = 0.6f)),
                        cornerRadius = 24.dp
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Text(
                        text = liveCollection.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = AudraTextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(
                        text = liveCollection.subtitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = primary.copy(alpha = 0.95f),
                        textAlign = TextAlign.Center
                    )
                    if (liveCollection.description.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = liveCollection.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = AudraTextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                    tracks.firstOrNull()?.let { first ->
                        Spacer(modifier = Modifier.height(10.dp))
                        QualityBadge(format = first.format, compact = false)
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Play & Shuffle Pills
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(15.dp))
                                .background(Color.White)
                                .clickable { onPlayCollection(false) }
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.Black, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Play", style = MaterialTheme.typography.labelLarge, color = Color.Black)
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(15.dp))
                                .background(Color.White.copy(alpha = 0.13f))
                                .border(0.8.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(15.dp))
                                .clickable { onPlayCollection(true) }
                        ) {
                            Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Shuffle", style = MaterialTheme.typography.labelLarge, color = Color.White)
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }

            // Tracklist
            if (uiState.isLoadingCollection && tracks.isEmpty()) {
                item {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp)
                    ) {
                        CircularProgressIndicator(color = primary, strokeWidth = 2.5.dp)
                    }
                }
            } else if (tracks.isEmpty()) {
                item {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 32.dp, vertical = 36.dp)
                    ) {
                        Text(
                            text = if (liveCollection.isCustomEditable) {
                                "This playlist is empty. Tap ⋮ on any Local or YouTube Music song (or + in Now Playing) to add tracks."
                            } else {
                                "No tracks found in this collection."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = AudraTextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else if (liveCollection.isCustomEditable && reorderMode) {
                item {
                    Text(
                        text = "REORDER & EDIT MODE — Tap arrows to move or × to remove",
                        style = MaterialTheme.typography.labelSmall,
                        color = AudraAccentCyan,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                    )
                }
                itemsIndexed(tracks, key = { idx, t -> "edit_${t.id}_$idx" }) { index, track ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(AudraSurfaceElevated.copy(alpha = 0.86f))
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        AudraArtwork(
                            spec = track.artwork,
                            modifier = Modifier.size(44.dp),
                            cornerRadius = 10.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = AudraTextPrimary,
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
                        IconButton(
                            enabled = index > 0,
                            onClick = { onMoveTrack(liveCollection.id, index, index - 1) },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowUpward,
                                contentDescription = "Move up",
                                tint = if (index > 0) AudraAccentCyan else AudraTextTertiary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            enabled = index < tracks.lastIndex,
                            onClick = { onMoveTrack(liveCollection.id, index, index + 1) },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowDownward,
                                contentDescription = "Move down",
                                tint = if (index < tracks.lastIndex) AudraAccentCyan else AudraTextTertiary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = { onRemoveTrack(liveCollection.id, track.id) },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Remove",
                                tint = AudraAccentYtRed,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            } else {
                itemsIndexed(tracks, key = { idx, t -> "${t.id}_$idx" }) { index, track ->
                    TrackRow(
                        track = track,
                        isActive = uiState.currentTrack.id == track.id,
                        isPlaying = uiState.isPlaying,
                        showQualityBadge = uiState.settings.showBitrateBadges,
                        trackIndex = index + 1,
                        onClick = { onPlayTrack(track, tracks) },
                        onFavoriteClick = { onToggleFavorite(track.id) },
                        onMoreClick = { onAddToQueueNext(track) },
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }
            }
        }
    }
}
