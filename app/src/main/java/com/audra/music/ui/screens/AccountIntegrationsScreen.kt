package com.audra.music.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.audra.music.ui.state.AudraUiState
import com.audra.music.ui.theme.AudraAccentYtRed

private val SubBg = Color(0xFF000000)
private val SubCardBg = Color(0xFF161618)
private val SubDivider = Color(0xFF26262A)
private val SubGray = Color(0xFF8E8E93)

@Composable
fun AccountIntegrationsScreen(
    uiState: AudraUiState,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onSignInYouTube: () -> Unit,
    onSyncYouTube: () -> Unit,
    onSignOutYouTube: () -> Unit,
    onConnectSpotify: () -> Unit,
    onImportSpotifyLink: () -> Unit,
    onSyncSpotify: () -> Unit,
    onDisconnectSpotify: () -> Unit,
    onConfigureDiscordRpc: () -> Unit,
    onToggleDiscordRpc: (Boolean) -> Unit,
    onConfigureListenBrainz: () -> Unit,
    onToggleListenBrainz: (Boolean) -> Unit,
    onConfigureLastFm: () -> Unit,
    onToggleLastFm: (Boolean) -> Unit,
    onFlushScrobbles: () -> Unit
) {
    val settings = uiState.settings
    val account = settings.ytAccount

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SubBg)
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 10.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        // Top Circular Back + Bold Title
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
                    text = "Account & integrations",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.6).sp
                    ),
                    color = Color.White
                )
            }
        }

        // Google / YouTube Music Hero Account Card
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(horizontal = 18.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(SubCardBg)
                    .clickable(enabled = !settings.ytMusicSignedIn, onClick = onSignInYouTube)
                    .padding(horizontal = 16.dp, vertical = 16.dp)
            ) {
                if (settings.ytMusicSignedIn && account != null && !account.avatarUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = account.avatarUrl,
                        contentDescription = account.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                    )
                } else {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF252529))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PersonOutline,
                            contentDescription = null,
                            tint = Color(0xFFA0A0A8),
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (settings.ytMusicSignedIn && account != null) account.name else "Not signed in",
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
                        text = if (settings.ytMusicSignedIn && account != null) {
                            "${uiState.ytLikedCount} liked • ${uiState.ytPlaylistCount} playlists synced"
                        } else {
                            "Tap to sign in with Google"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = SubGray,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (settings.ytMusicSignedIn && account != null) {
                    if (uiState.isSyncingYtAccount) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        IconButton(
                            onClick = onSyncYouTube,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Sync library",
                                tint = SubGray,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onSignOutYouTube,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = "Sign out",
                            tint = AudraAccentYtRed,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = SubGray,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // SPOTIFY Section (matches reference screenshot!)
        item {
            Column(modifier = Modifier.padding(horizontal = 18.dp)) {
                Text(
                    text = "SPOTIFY",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.8.sp
                    ),
                    color = SubGray,
                    modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(SubCardBg)
                ) {
                    val spAcc = settings.spotifyAccount
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !settings.spotifyConnected, onClick = onConnectSpotify)
                            .padding(horizontal = 16.dp, vertical = 15.dp)
                    ) {
                        SpotifyGlyphIcon(modifier = Modifier.size(24.dp))
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Spotify",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (settings.spotifyConnected && spAcc != null) {
                                    if (spAcc.playlistCount > 0) "${spAcc.name} • ${spAcc.playlistCount} playlists" else spAcc.name
                                } else {
                                    "Tap to connect"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = SubGray
                            )
                        }
                        if (settings.spotifyConnected) {
                            IconButton(
                                onClick = onSyncSpotify,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Sync Spotify",
                                    tint = SubGray,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            IconButton(
                                onClick = onDisconnectSpotify,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                                    contentDescription = "Disconnect Spotify",
                                    tint = AudraAccentYtRed,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = SubGray,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    HorizontalDivider(
                        color = SubDivider,
                        thickness = 0.6.dp,
                        modifier = Modifier.padding(start = 52.dp, end = 16.dp)
                    )

                    // Direct Import Public Spotify Playlist URL Row
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onImportSpotifyLink)
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(21.dp)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Import playlist by link",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                                color = Color.White
                            )
                            Text(
                                text = "Paste any public Spotify playlist or album URL",
                                style = MaterialTheme.typography.bodySmall,
                                color = SubGray
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = SubGray,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Text(
                    text = "Sign in to load your playlists. Playback uses YouTube Music.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SubGray,
                    modifier = Modifier.padding(start = 4.dp, top = 8.dp)
                )
            }
        }

        // RICH PRESENCE Section (Discord)
        item {
            Column(modifier = Modifier.padding(horizontal = 18.dp)) {
                Text(
                    text = "RICH PRESENCE",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.8.sp
                    ),
                    color = SubGray,
                    modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(SubCardBg)
                        .clickable(onClick = onConfigureDiscordRpc)
                        .padding(horizontal = 16.dp, vertical = 15.dp)
                ) {
                    DiscordGlyphIcon(modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Discord",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (settings.discordTokenConfigured) settings.discordRpcStatus else "Tap to connect",
                            style = MaterialTheme.typography.bodySmall,
                            color = SubGray
                        )
                    }
                    if (settings.discordTokenConfigured) {
                        AudraIosSwitch(
                            checked = settings.discordRichPresence,
                            onCheckedChange = onToggleDiscordRpc
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = SubGray,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Text(
                    text = "Show what you are playing on your Discord profile.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SubGray,
                    modifier = Modifier.padding(start = 4.dp, top = 8.dp)
                )
            }
        }

        // SCROBBLING Section (ListenBrainz & Last.fm)
        item {
            Column(modifier = Modifier.padding(horizontal = 18.dp)) {
                Text(
                    text = "SCROBBLING",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.8.sp
                    ),
                    color = SubGray,
                    modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(SubCardBg)
                ) {
                    // ListenBrainz Row
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onConfigureListenBrainz)
                            .padding(horizontal = 16.dp, vertical = 15.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudQueue,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ListenBrainz",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = settings.listenBrainzUsername?.let { "Connected as $it" }
                                    ?: "Enter a token to enable",
                                style = MaterialTheme.typography.bodySmall,
                                color = SubGray
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        AudraIosSwitch(
                            checked = settings.listenBrainzScrobbling,
                            onCheckedChange = { enabled ->
                                if (enabled && settings.listenBrainzUsername == null) onConfigureListenBrainz()
                                else onToggleListenBrainz(enabled)
                            }
                        )
                    }

                    HorizontalDivider(
                        color = SubDivider,
                        thickness = 0.6.dp,
                        modifier = Modifier.padding(start = 52.dp, end = 16.dp)
                    )

                    // Last.fm Row
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onConfigureLastFm)
                            .padding(horizontal = 16.dp, vertical = 15.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Radio,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Last.fm",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = settings.lastFmUsername?.let { "Connected as $it" }
                                    ?: "Tap to connect account",
                                style = MaterialTheme.typography.bodySmall,
                                color = SubGray
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        AudraIosSwitch(
                            checked = settings.lastFmScrobbling,
                            onCheckedChange = { enabled ->
                                if (enabled && settings.lastFmUsername == null) onConfigureLastFm()
                                else onToggleLastFm(enabled)
                            }
                        )
                    }

                    if (settings.pendingScrobbleCount > 0) {
                        HorizontalDivider(
                            color = SubDivider,
                            thickness = 0.6.dp,
                            modifier = Modifier.padding(start = 52.dp, end = 16.dp)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onFlushScrobbles)
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Sync,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Pending offline scrobbles",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                                    color = Color.White
                                )
                                Text(
                                    text = "${settings.pendingScrobbleCount} listens queued • Tap to sync now",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SubGray
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = SubGray,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                Text(
                    text = "Scrobble your listens to Last.fm and ListenBrainz.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SubGray,
                    modifier = Modifier.padding(start = 4.dp, top = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun SpotifyGlyphIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        drawCircle(color = Color.White, radius = w * 0.48f, center = Offset(w * 0.5f, h * 0.5f))
        val arcs = listOf(
            Triple(0.35f, 0.25f, 0.085f),
            Triple(0.50f, 0.29f, 0.075f),
            Triple(0.64f, 0.33f, 0.068f)
        )
        arcs.forEach { (yFrac, xPad, strokeFrac) ->
            val path = Path().apply {
                moveTo(w * xPad, h * yFrac)
                quadraticTo(w * 0.5f, h * (yFrac - 0.11f), w * (1f - xPad), h * (yFrac + 0.03f))
            }
            drawPath(
                path = path,
                color = SubCardBg,
                style = Stroke(width = w * strokeFrac, cap = StrokeCap.Round)
            )
        }
    }
}

@Composable
private fun DiscordGlyphIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Clean monochrome controller/visor glyph matching Discord's silhouette
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(w * 0.08f, h * 0.20f),
            size = Size(w * 0.84f, h * 0.60f),
            cornerRadius = CornerRadius(w * 0.26f, w * 0.26f)
        )
        drawCircle(
            color = SubCardBg,
            radius = w * 0.095f,
            center = Offset(w * 0.36f, h * 0.50f)
        )
        drawCircle(
            color = SubCardBg,
            radius = w * 0.095f,
            center = Offset(w * 0.64f, h * 0.50f)
        )
    }
}
