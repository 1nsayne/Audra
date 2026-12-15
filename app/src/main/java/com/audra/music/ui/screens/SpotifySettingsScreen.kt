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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Link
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.audra.music.data.model.MusicCollection
import com.audra.music.ui.components.AudraArtwork
import com.audra.music.ui.components.AudraBackButton
import com.audra.music.ui.state.AudraUiState
import com.audra.music.ui.theme.AudraTextTertiary
import com.audra.music.ui.theme.LocalAudraPalette

private val SpBg: Color
    @Composable get() = LocalAudraPalette.current.baseBg
private val SpCardBg: Color
    @Composable get() = LocalAudraPalette.current.surfaceBg
private val SpInputBg: Color
    @Composable get() = LocalAudraPalette.current.chipBg
private val SpBorder: Color
    @Composable get() = LocalAudraPalette.current.borderColor
private val SpTextPrimary: Color
    @Composable get() = LocalAudraPalette.current.textPrimary
private val SpGray: Color
    @Composable get() = LocalAudraPalette.current.textSecondary
private val SpGreen: Color
    @Composable get() = if (LocalAudraPalette.current.isLight) Color(0xFF15803D) else Color(0xFF1DB954)

@Suppress("DEPRECATION")
@Composable
fun SpotifySettingsScreen(
    uiState: AudraUiState,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onImportLink: (String) -> Unit,
    onOpenSpotifyApp: () -> Unit,
    onRemovePlaylist: (MusicCollection) -> Unit,
    onOpenPlaylist: (MusicCollection) -> Unit
) {
    val palette = LocalAudraPalette.current
    var linkInput by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current
    val spotifyPlaylists = uiState.collections.filter { !it.spotifyPlaylistId.isNullOrBlank() }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SpBg)
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 10.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Header
        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                AudraBackButton(onClick = onBack)

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Spotify",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.7).sp
                    ),
                    color = SpTextPrimary
                )
            }
        }

        // Primary Paste-Link Import Card
        item {
            Column(modifier = Modifier.padding(horizontal = 18.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(SpCardBg)
                        .border(0.75.dp, SpBorder, RoundedCornerShape(22.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(SpInputBg)
                        ) {
                            SpotifyGlyphIcon(
                                modifier = Modifier.size(24.dp),
                                cutoutColor = SpInputBg
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Import Spotify Playlist",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = SpTextPrimary
                            )
                            Text(
                                text = "Paste any public playlist or album link",
                                style = MaterialTheme.typography.bodySmall,
                                color = SpGray
                            )
                        }
                    }

                    // Inline URL Input + Clear
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(SpInputBg)
                            .border(0.75.dp, SpBorder, RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = null,
                            tint = SpGray,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (linkInput.isEmpty()) {
                                Text(
                                    text = "https://open.spotify.com/playlist/...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AudraTextTertiary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = linkInput,
                                onValueChange = { linkInput = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = SpTextPrimary),
                                cursorBrush = SolidColor(SpGreen),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (linkInput.isNotEmpty()) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear",
                                tint = SpGray,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable { linkInput = "" }
                            )
                        }
                    }

                    // Action Buttons: Paste from Clipboard + Import
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(SpInputBg)
                                .border(0.75.dp, SpBorder, RoundedCornerShape(14.dp))
                                .clickable {
                                    val pasted = clipboard.getText()?.text?.trim().orEmpty()
                                    if (pasted.isNotEmpty()) {
                                        linkInput = pasted
                                    }
                                }
                                .padding(vertical = 12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentPaste,
                                contentDescription = null,
                                tint = SpTextPrimary,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Paste",
                                style = MaterialTheme.typography.labelLarge,
                                color = SpTextPrimary
                            )
                        }

                        val canImport = linkInput.trim().isNotEmpty()
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1.35f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (canImport) SpGreen else SpInputBg)
                                .clickable(enabled = canImport) {
                                    val url = linkInput.trim()
                                    linkInput = ""
                                    onImportLink(url)
                                }
                                .padding(vertical = 12.dp)
                        ) {
                            Text(
                                text = "Import Playlist",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = when {
                                    !canImport -> AudraTextTertiary
                                    palette.isLight -> Color.White
                                    else -> Color.Black
                                }
                            )
                        }
                    }
                }

                Text(
                    text = "Supports open.spotify.com and spotify.link URLs. Tracks play via YouTube Music with no Spotify login required.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SpGray,
                    modifier = Modifier.padding(start = 4.dp, top = 8.dp)
                )
            }
        }

        // Open Spotify App Card (Share -> Audra)
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(horizontal = 18.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(SpCardBg)
                    .border(0.75.dp, SpBorder, RoundedCornerShape(20.dp))
                    .clickable(onClick = onOpenSpotifyApp)
                    .padding(horizontal = 16.dp, vertical = 15.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = null,
                    tint = SpGreen,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Open Spotify app",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                        color = SpTextPrimary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Tap Share → Audra (or Copy link) on any playlist",
                        style = MaterialTheme.typography.bodySmall,
                        color = SpGray
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = SpGray,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Imported Spotify Playlists
        if (spotifyPlaylists.isNotEmpty()) {
            item {
                Text(
                    text = "IMPORTED PLAYLISTS (${spotifyPlaylists.size})",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.8.sp
                    ),
                    color = SpGray,
                    modifier = Modifier.padding(horizontal = 22.dp)
                )
            }

            items(spotifyPlaylists, key = { it.id }) { pl ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(horizontal = 18.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(SpCardBg)
                        .border(0.75.dp, SpBorder, RoundedCornerShape(18.dp))
                        .clickable { onOpenPlaylist(pl) }
                        .padding(12.dp)
                ) {
                    AudraArtwork(
                        spec = pl.artwork,
                        modifier = Modifier.size(52.dp),
                        cornerRadius = 11.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = pl.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = SpTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = pl.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = SpGray,
                            maxLines = 1
                        )
                    }
                    IconButton(
                        onClick = { onRemovePlaylist(pl) },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Remove playlist",
                            tint = SpGray,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = SpGray,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
