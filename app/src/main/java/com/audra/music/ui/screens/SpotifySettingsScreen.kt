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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.audra.music.data.model.MusicCollection
import com.audra.music.ui.components.AudraArtwork
import com.audra.music.ui.state.AudraUiState
import com.audra.music.ui.theme.AudraAccentYtRed

private val SpBg = Color(0xFF000000)
private val SpCardBg = Color(0xFF161618)
private val SpGray = Color(0xFF8E8E93)

@Composable
fun SpotifySettingsScreen(
    uiState: AudraUiState,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onSignInSpotify: () -> Unit,
    onImportLink: () -> Unit,
    onSyncSpotify: () -> Unit,
    onDisconnectSpotify: () -> Unit,
    onOpenPlaylist: (MusicCollection) -> Unit
) {
    val settings = uiState.settings
    val spAcc = settings.spotifyAccount
    val connected = settings.spotifyConnected && spAcc != null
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
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF141416))
                        .border(0.75.dp, Color(0xFF28282C), CircleShape)
                        .clickable(onClick = onBack)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Back",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Spotify",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.7).sp
                    ),
                    color = Color.White
                )
            }
        }

        // Hero Spotify Account Card
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(horizontal = 18.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(SpCardBg)
                    .clickable(enabled = !connected, onClick = onSignInSpotify)
                    .padding(horizontal = 16.dp, vertical = 16.dp)
            ) {
                if (connected && !spAcc!!.avatarUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = spAcc.avatarUrl,
                        contentDescription = spAcc.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                    )
                } else {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF252529))
                    ) {
                        SpotifyGlyphIcon(modifier = Modifier.size(26.dp))
                    }
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (connected) spAcc!!.name else "Not connected",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (connected) "${spotifyPlaylists.size} playlists loaded" else "Tap to sign in with Spotify",
                        style = MaterialTheme.typography.bodySmall,
                        color = SpGray
                    )
                }

                if (connected) {
                    IconButton(onClick = onSyncSpotify, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Sync Spotify",
                            tint = SpGray,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = onDisconnectSpotify, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = "Disconnect Spotify",
                            tint = AudraAccentYtRed,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = SpGray,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // Import by Link Card + Caption
        item {
            Column(modifier = Modifier.padding(horizontal = 18.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(SpCardBg)
                        .clickable(onClick = onImportLink)
                        .padding(horizontal = 16.dp, vertical = 15.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Link,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Import playlist by link",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Paste any public Spotify playlist or album URL",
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

                Text(
                    text = "Signing in opens Spotify's login page. Playback uses YouTube Music.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SpGray,
                    modifier = Modifier.padding(start = 4.dp, top = 8.dp)
                )
            }
        }

        // Synced & Imported Spotify Playlists
        if (spotifyPlaylists.isNotEmpty()) {
            item {
                Text(
                    text = "LOADED PLAYLISTS (${spotifyPlaylists.size})",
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
                            color = Color.White,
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
