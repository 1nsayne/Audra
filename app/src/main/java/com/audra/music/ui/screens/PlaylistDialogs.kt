package com.audra.music.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.ThumbUpOffAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.audra.music.data.model.AudioSource
import com.audra.music.data.model.MusicCollection
import com.audra.music.data.model.Track
import com.audra.music.ui.components.AudraArtwork
import com.audra.music.ui.components.QualityBadge
import com.audra.music.ui.components.formatDuration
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
    onStartMix: () -> Unit = {},
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit = {},
    onToggleFavorite: () -> Unit,
    onToggleDownload: () -> Unit,
    onToggleInPlaylist: (String) -> Unit,
    onCreateNewPlaylistWithTrack: () -> Unit,
    onRemoveFromQueue: (() -> Unit)? = null,
    onOpenAlbum: (() -> Unit)? = null,
    onOpenArtist: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val palette = LocalAudraPalette.current
    val savedGreen = if (palette.isLight) Color(0xFF137A37) else AudraAccentEmerald
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    // Sub-views right inside the sheet: "MENU", "PLAYLISTS", "CREDITS"
    var activeSubView by remember(track.id) { mutableStateOf("MENU") }

    val hasAlbum = track.album.isNotBlank() &&
        !track.album.equals("YouTube Music", ignoreCase = true) &&
        !track.album.equals("Radio Mix", ignoreCase = true) &&
        !track.album.equals("Audra Downloads", ignoreCase = true)

    fun shareTrack() {
        val shareText = buildString {
            append("${track.title} — ${track.artist}")
            if (!track.youtubeVideoId.isNullOrBlank()) {
                append("\nhttps://music.youtube.com/watch?v=${track.youtubeVideoId}")
            }
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, track.title)
            putExtra(Intent.EXTRA_TEXT, shareText)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Share song"))
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.elevatedBg,
        contentColor = AudraTextPrimary,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 18.dp)
        ) {
            // Track preview header strip
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 6.dp)
            ) {
                if (activeSubView != "MENU") {
                    IconButton(
                        onClick = { activeSubView = "MENU" },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = AudraTextPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                }
                AudraArtwork(
                    spec = track.artwork,
                    modifier = Modifier.size(48.dp),
                    cornerRadius = 8.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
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
                            style = MaterialTheme.typography.bodySmall,
                            color = AudraTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (showQualityBadge) {
                            QualityBadge(format = track.format, compact = true)
                        }
                    }
                }
            }

            HorizontalDivider(
                color = AudraGlassBorder,
                thickness = 0.6.dp,
                modifier = Modifier.padding(top = 10.dp, bottom = 4.dp)
            )

            when (activeSubView) {
                "MENU" -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                    ) {
                        YtMenuActionRow(
                            icon = Icons.Rounded.Sensors,
                            label = "Start mix",
                            onClick = {
                                onStartMix()
                                onDismiss()
                            }
                        )
                        YtMenuActionRow(
                            icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                            label = "Play next",
                            onClick = {
                                onPlayNext()
                                onDismiss()
                            }
                        )
                        YtMenuActionRow(
                            icon = Icons.AutoMirrored.Rounded.QueueMusic,
                            label = "Add to queue",
                            onClick = {
                                onAddToQueue()
                                onDismiss()
                            }
                        )
                        YtMenuActionRow(
                            icon = if (track.isFavorite) Icons.Rounded.ThumbUp else Icons.Rounded.ThumbUpOffAlt,
                            label = if (track.isFavorite) "Remove from liked songs" else "Add to liked songs",
                            iconTint = if (track.isFavorite) AudraAccentRose else AudraTextPrimary,
                            onClick = {
                                onToggleFavorite()
                                onDismiss()
                            }
                        )
                        if (track.source != AudioSource.LOCAL) {
                            YtMenuActionRow(
                                icon = if (track.isDownloaded) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                                label = if (track.isDownloaded) "Remove download" else "Download",
                                iconTint = if (track.isDownloaded) savedGreen else AudraTextPrimary,
                                onClick = {
                                    onToggleDownload()
                                    onDismiss()
                                }
                            )
                        }
                        YtMenuActionRow(
                            icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                            label = "Save to playlist",
                            showChevron = true,
                            onClick = { activeSubView = "PLAYLISTS" }
                        )
                        if (onRemoveFromQueue != null) {
                            YtMenuActionRow(
                                icon = Icons.Rounded.RemoveCircleOutline,
                                label = "Remove from queue",
                                onClick = {
                                    onRemoveFromQueue()
                                    onDismiss()
                                }
                            )
                        }
                        if (hasAlbum && onOpenAlbum != null) {
                            YtMenuActionRow(
                                icon = Icons.Rounded.Album,
                                label = "Go to album",
                                onClick = {
                                    onDismiss()
                                    onOpenAlbum()
                                }
                            )
                        }
                        if (splitArtistCredits(track.artist).isNotEmpty()) {
                            YtMenuActionRow(
                                icon = Icons.Rounded.Person,
                                label = "Go to artist",
                                onClick = {
                                    onDismiss()
                                    onOpenArtist(track.artist)
                                }
                            )
                        }
                        YtMenuActionRow(
                            icon = Icons.Rounded.Groups,
                            label = "View song credits",
                            showChevron = true,
                            onClick = { activeSubView = "CREDITS" }
                        )
                        YtMenuActionRow(
                            icon = Icons.Rounded.Share,
                            label = "Share",
                            onClick = {
                                shareTrack()
                                onDismiss()
                            }
                        )
                    }
                }

                "PLAYLISTS" -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Save to playlist",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = AudraTextPrimary
                            )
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
                                    text = "New playlist",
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
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(palette.surfaceBg)
                                    .border(0.75.dp, AudraGlassBorder, RoundedCornerShape(14.dp))
                                    .clickable(onClick = onCreateNewPlaylistWithTrack)
                                    .padding(vertical = 22.dp, horizontal = 16.dp)
                            ) {
                                Text(
                                    text = "No playlists yet — tap + New playlist to create one.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AudraTextSecondary
                                )
                            }
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height((customPlaylists.size * 68).coerceAtMost(300).dp)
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
                                            cornerRadius = 8.dp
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

                "CREDITS" -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "Song credits",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = AudraTextPrimary
                        )
                        SongCreditRow(label = "Title", value = track.title)
                        SongCreditRow(label = "Performed by", value = track.artist)
                        if (hasAlbum) {
                            SongCreditRow(label = "Album", value = track.album)
                        }
                        if (track.durationSec > 0) {
                            SongCreditRow(label = "Duration", value = formatDuration(track.durationSec))
                        }
                        SongCreditRow(
                            label = "Audio quality",
                            value = track.format.compactSpec.ifBlank { track.format.codec }
                        )
                        SongCreditRow(label = "Source", value = track.source.label)
                        if (track.lyrics.isNotEmpty()) {
                            SongCreditRow(label = "Synced lyrics", value = "LRCLIB")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun YtMenuActionRow(
    icon: ImageVector,
    label: String,
    iconTint: Color = AudraTextPrimary,
    showChevron: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 13.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = iconTint.copy(alpha = 0.90f),
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(18.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Normal
            ),
            color = AudraTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (showChevron) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = AudraTextTertiary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun SongCreditRow(
    label: String,
    value: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = AudraTextTertiary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = AudraTextPrimary
        )
    }
}
