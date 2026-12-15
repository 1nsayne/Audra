package com.audra.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.audra.music.data.model.AudioSource
import com.audra.music.data.model.MusicCollection
import com.audra.music.data.model.Track
import com.audra.music.ui.components.AudraArtwork
import com.audra.music.ui.components.QualityBadge
import com.audra.music.ui.theme.AudraAccentCyan
import com.audra.music.ui.theme.AudraAccentEmerald
import com.audra.music.ui.theme.AudraAccentRose
import com.audra.music.ui.theme.AudraAccentYtRed
import com.audra.music.ui.theme.AudraGlassBorder
import com.audra.music.ui.theme.AudraSurface
import com.audra.music.ui.theme.AudraSurfaceElevated
import com.audra.music.ui.theme.AudraTextPrimary
import com.audra.music.ui.theme.AudraTextSecondary
import com.audra.music.ui.theme.AudraTextTertiary
import com.audra.music.ui.theme.LocalAudraPalette

@Composable
fun CreateOrRenamePlaylistDialog(
    title: String,
    confirmLabel: String,
    initialName: String = "",
    initialDescription: String = "",
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    var description by remember(initialDescription) { mutableStateOf(initialDescription) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AudraSurfaceElevated,
        titleContentColor = AudraTextPrimary,
        textContentColor = AudraTextSecondary,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(text = title, style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Playlist name") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AudraTextPrimary,
                        unfocusedBorderColor = AudraGlassBorder,
                        focusedTextColor = AudraTextPrimary,
                        unfocusedTextColor = AudraTextPrimary,
                        focusedLabelColor = AudraTextPrimary,
                        unfocusedLabelColor = AudraTextSecondary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (optional)") },
                    maxLines = 2,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AudraTextPrimary,
                        unfocusedBorderColor = AudraGlassBorder,
                        focusedTextColor = AudraTextPrimary,
                        unfocusedTextColor = AudraTextPrimary,
                        focusedLabelColor = AudraTextPrimary,
                        unfocusedLabelColor = AudraTextSecondary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.trim().isNotEmpty(),
                onClick = { onConfirm(name.trim(), description.trim()) }
            ) {
                Text(
                    text = confirmLabel,
                    color = if (name.trim().isNotEmpty()) AudraTextPrimary else AudraTextTertiary,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = AudraTextSecondary)
            }
        }
    )
}

@Composable
fun DeletePlaylistConfirmDialog(
    playlistName: String,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AudraSurfaceElevated,
        titleContentColor = AudraTextPrimary,
        textContentColor = AudraTextSecondary,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Delete Playlist?", style = MaterialTheme.typography.titleLarge) },
        text = {
            Text(
                text = "Remove \"$playlistName\" from Audra? Your local files and downloaded songs won't be deleted.",
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirmDelete) {
                Text("Delete", color = AudraAccentYtRed, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = AudraTextSecondary)
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackActionsAndPlaylistSheet(
    track: Track,
    customPlaylists: List<MusicCollection>,
    showQualityBadge: Boolean = true,
    onDismiss: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit = {},
    onToggleFavorite: () -> Unit,
    onToggleDownload: () -> Unit,
    onToggleInPlaylist: (String) -> Unit,
    onCreateNewPlaylistWithTrack: () -> Unit,
    onOpenArtist: (String) -> Unit = {}
) {
    val palette = LocalAudraPalette.current
    val savedGreen = if (palette.isLight) Color(0xFF137A37) else AudraAccentEmerald
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.elevatedBg,
        contentColor = AudraTextPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Track preview strip
            Row(verticalAlignment = Alignment.CenterVertically) {
                AudraArtwork(
                    spec = track.artwork,
                    modifier = Modifier.size(52.dp),
                    cornerRadius = 12.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium,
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
                            text = track.artist,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = AudraTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .clip(RoundedCornerShape(4.dp))
                                .clickable {
                                    onDismiss()
                                    onOpenArtist(track.artist)
                                }
                        )
                        if (showQualityBadge) {
                            QualityBadge(format = track.format, compact = true)
                        }
                    }
                }
            }

            // Quick Actions Row
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                SheetQuickActionChip(
                    icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                    label = "Play Next",
                    accent = AudraTextPrimary,
                    onClick = {
                        onPlayNext()
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                )
                SheetQuickActionChip(
                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                    label = "Queue",
                    accent = AudraTextPrimary,
                    onClick = {
                        onAddToQueue()
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                )
                SheetQuickActionChip(
                    icon = if (track.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    label = if (track.isFavorite) "Liked" else "Like",
                    accent = if (track.isFavorite) AudraAccentRose else AudraTextPrimary,
                    onClick = onToggleFavorite,
                    modifier = Modifier.weight(1f)
                )
                if (track.source != AudioSource.LOCAL) {
                    SheetQuickActionChip(
                        icon = if (track.isDownloaded) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                        label = if (track.isDownloaded) "Saved" else "Download",
                        accent = if (track.isDownloaded) savedGreen else AudraTextPrimary,
                        onClick = {
                            onToggleDownload()
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Go to Artist Row (YouTube Music style)
            if (splitArtistCredits(track.artist).isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.surfaceBg)
                        .border(0.75.dp, AudraGlassBorder, RoundedCornerShape(14.dp))
                        .clickable {
                            onDismiss()
                            onOpenArtist(track.artist)
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = AudraTextPrimary.copy(alpha = 0.85f),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Go to artist",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = AudraTextPrimary
                        )
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = AudraTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = AudraTextTertiary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            HorizontalDivider(color = AudraGlassBorder)

            // Add to Custom Playlist Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                        contentDescription = null,
                        tint = AudraTextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Add to Playlist",
                        style = MaterialTheme.typography.titleMedium,
                        color = AudraTextPrimary
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(palette.chipBg)
                        .border(0.75.dp, AudraGlassBorder, CircleShape)
                        .clickable(onClick = onCreateNewPlaylistWithTrack)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = AudraTextPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "New Playlist",
                        style = MaterialTheme.typography.labelLarge,
                        color = AudraTextPrimary
                    )
                }
            }

            if (customPlaylists.isEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(AudraSurfaceElevated)
                        .border(0.75.dp, AudraGlassBorder, RoundedCornerShape(16.dp))
                        .clickable(onClick = onCreateNewPlaylistWithTrack)
                        .padding(vertical = 22.dp, horizontal = 16.dp)
                ) {
                    Text(
                        text = "No custom playlists yet — tap + New Playlist to create your first one.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AudraTextSecondary
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height((customPlaylists.size * 68).coerceAtMost(280).dp)
                ) {
                    items(customPlaylists, key = { it.id }) { pl ->
                        val contains = track.id in pl.trackIds
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (contains) savedGreen.copy(alpha = 0.12f)
                                    else palette.surfaceBg
                                )
                                .border(
                                    0.75.dp,
                                    if (contains) savedGreen.copy(alpha = 0.45f) else AudraGlassBorder,
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable { onToggleInPlaylist(pl.id) }
                                .padding(10.dp)
                        ) {
                            AudraArtwork(
                                spec = pl.artwork,
                                modifier = Modifier.size(44.dp),
                                cornerRadius = 10.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = pl.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = AudraTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${pl.trackIds.size} ${if (pl.trackIds.size == 1) "track" else "tracks"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AudraTextSecondary
                                )
                            }
                            if (contains) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "In playlist",
                                    tint = savedGreen
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Add",
                                    tint = AudraTextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetQuickActionChip(
    icon: ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(AudraSurfaceElevated)
            .border(0.75.dp, AudraGlassBorder, RoundedCornerShape(13.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp)
    ) {
        Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(17.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = AudraTextPrimary,
            maxLines = 1
        )
    }
}
