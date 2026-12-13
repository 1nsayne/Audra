package com.audra.music.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stream
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.audra.music.R
import com.audra.music.data.model.SettingsState
import com.audra.music.ui.state.AudraUiState
import com.audra.music.ui.theme.AudraAccentCyan
import com.audra.music.ui.theme.AudraAccentGold
import com.audra.music.ui.theme.AudraAccentRose
import com.audra.music.ui.theme.AudraAccentViolet
import com.audra.music.ui.theme.AudraAccentYtRed
import com.audra.music.ui.theme.AudraGlassBorder
import com.audra.music.ui.theme.AudraSurfaceElevated
import com.audra.music.ui.theme.AudraTextPrimary
import com.audra.music.ui.theme.AudraTextSecondary

@Composable
fun SettingsScreen(
    uiState: AudraUiState,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onOpenAudioEngine: () -> Unit,
    onRescanLibrary: () -> Unit,
    onSignInYouTube: () -> Unit,
    onSyncYouTube: () -> Unit,
    onSignOutYouTube: () -> Unit,
    onConfigureLastFm: () -> Unit,
    onToggleLastFm: (Boolean) -> Unit,
    onConfigureListenBrainz: () -> Unit,
    onToggleListenBrainz: (Boolean) -> Unit,
    onFlushScrobbles: () -> Unit,
    onConfigureDiscordRpc: () -> Unit,
    onToggleDiscordRpc: (Boolean) -> Unit,
    onUpdateSettings: ((SettingsState) -> SettingsState) -> Unit
) {
    val settings = uiState.settings

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 8.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Header
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = AudraTextPrimary
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    color = AudraTextPrimary
                )
            }
        }

        // Brand Identity Banner
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(AudraSurfaceElevated)
                    .border(0.8.dp, AudraGlassBorder, RoundedCornerShape(22.dp))
                    .padding(16.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.audra_logo),
                    contentDescription = "Audra Logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(0.75.dp, AudraGlassBorder, RoundedCornerShape(14.dp))
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Audra Music",
                        style = MaterialTheme.typography.titleLarge,
                        color = AudraTextPrimary
                    )
                    Text(
                        text = "v0.4.0  •  Local Hi-Res, YT Music, Scrobbling & RPC",
                        style = MaterialTheme.typography.bodySmall,
                        color = AudraTextSecondary
                    )
                }
            }
        }

        // Audio Engine Group
        item {
            SettingsGroup(
                title = "Audio Engine & DSP",
                icon = Icons.Rounded.Equalizer,
                accent = AudraAccentCyan
            ) {
                SettingsActionRow(
                    title = "Signal Pipeline, Bit-Perfect & 10-Band EQ",
                    subtitle = if (uiState.audioEngine.bitPerfectEnabled)
                        "Bit-Perfect Active • ${uiState.audioEngine.activeOutputDevice.name}"
                    else
                        "Float32 DSP • ${uiState.audioEngine.activeOutputDevice.name}",
                    onClick = onOpenAudioEngine
                )
            }
        }

        // Appearance Group
        item {
            SettingsGroup(
                title = "Appearance & Liquid Glass",
                icon = Icons.Rounded.Palette,
                accent = AudraAccentRose
            ) {
                SettingsToggleRow(
                    title = "AMOLED Pitch Black",
                    subtitle = "Pure #000000 background for OLED panels",
                    checked = settings.amoledPureBlack,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(amoledPureBlack = v) } }
                )
                SettingsToggleRow(
                    title = "Dynamic Artwork Palette",
                    subtitle = "Morph ambient accents to match current album cover",
                    checked = settings.dynamicArtworkTheme,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(dynamicArtworkTheme = v) } }
                )
                SettingsToggleRow(
                    title = "Hi-Res Format Badges",
                    subtitle = "Show FLAC / bit-depth / sample rate pills on track rows",
                    checked = settings.showBitrateBadges,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(showBitrateBadges = v) } }
                )
            }
        }

        // Local Music Library Group
        item {
            SettingsGroup(
                title = "Local Music Library",
                icon = Icons.Rounded.Folder,
                accent = AudraAccentGold
            ) {
                SettingsActionRow(
                    title = "Rescan Device Audio Library",
                    subtitle = if (uiState.isDeviceLibraryLoaded)
                        "${uiState.localTrackCount} tracks found in ${settings.localScanFolders.joinToString(" • ")}"
                    else
                        "Tap to scan MediaStore for FLAC, WAV, ALAC & MP3",
                    onClick = onRescanLibrary
                )
            }
        }

        // YouTube Music & Downloads Group
        item {
            SettingsGroup(
                title = "YouTube Music & Offline Cache",
                icon = Icons.Rounded.Stream,
                accent = AudraAccentYtRed
            ) {
                val account = settings.ytAccount
                if (settings.ytMusicSignedIn && account != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp)
                    ) {
                        if (!account.avatarUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = account.avatarUrl,
                                contentDescription = account.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .border(1.dp, AudraAccentYtRed.copy(alpha = 0.6f), CircleShape)
                            )
                        } else {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(AudraAccentYtRed.copy(alpha = 0.2f))
                            ) {
                                Icon(Icons.Rounded.AccountCircle, contentDescription = null, tint = AudraAccentYtRed)
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(account.name, style = MaterialTheme.typography.titleMedium, color = AudraTextPrimary)
                            Text(
                                text = buildString {
                                    if (account.email.isNotBlank()) append("${account.email} • ")
                                    append("${uiState.ytLikedCount} liked • ${uiState.ytPlaylistCount} playlists")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = AudraTextSecondary
                            )
                        }
                        if (uiState.isSyncingYtAccount) {
                            CircularProgressIndicator(
                                color = AudraAccentCyan,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            IconButton(onClick = onSyncYouTube) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Sync library",
                                    tint = AudraAccentCyan
                                )
                            }
                        }
                        IconButton(onClick = onSignOutYouTube) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = "Sign out",
                                tint = AudraAccentYtRed
                            )
                        }
                    }
                } else {
                    SettingsActionRow(
                        title = "Sign in to YouTube Music",
                        subtitle = "Sync your Liked Songs, Playlists & personalized recommendations",
                        onClick = onSignInYouTube
                    )
                }
                SettingsActionRow(
                    title = "Streaming Quality",
                    subtitle = settings.ytStreamingQuality,
                    onClick = { }
                )
                SettingsActionRow(
                    title = "Offline Download Quality",
                    subtitle = settings.offlineDownloadQuality,
                    onClick = { }
                )
            }
        }

        // Lyrics & Scrobbling Integrations
        item {
            SettingsGroup(
                title = "Lyrics, Scrobbling & Discord RPC",
                icon = Icons.Rounded.CloudSync,
                accent = AudraAccentViolet
            ) {
                SettingsToggleRow(
                    title = "LRCLIB Synced Lyrics",
                    subtitle = "Fetch time-synced lyrics when embedded LRC is absent",
                    checked = settings.lrclibSyncedLyrics,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(lrclibSyncedLyrics = v) } }
                )
                SettingsConfigurableToggleRow(
                    title = "Last.fm Scrobbling",
                    subtitle = if (settings.lastFmUsername != null) {
                        "Connected as ${settings.lastFmUsername} • Tap to edit or disconnect"
                    } else {
                        "Tap to connect Last.fm account (offline queue ready)"
                    },
                    checked = settings.lastFmScrobbling,
                    onRowClick = onConfigureLastFm,
                    onCheckedChange = { enabled ->
                        if (enabled && settings.lastFmUsername == null) onConfigureLastFm()
                        else onToggleLastFm(enabled)
                    }
                )
                SettingsConfigurableToggleRow(
                    title = "ListenBrainz Scrobbling",
                    subtitle = if (settings.listenBrainzUsername != null) {
                        "Connected as ${settings.listenBrainzUsername} • Tap to update token"
                    } else {
                        "Tap to connect ListenBrainz user token"
                    },
                    checked = settings.listenBrainzScrobbling,
                    onRowClick = onConfigureListenBrainz,
                    onCheckedChange = { enabled ->
                        if (enabled && settings.listenBrainzUsername == null) onConfigureListenBrainz()
                        else onToggleListenBrainz(enabled)
                    }
                )
                if (settings.pendingScrobbleCount > 0) {
                    SettingsActionRow(
                        title = "Flush Offline Scrobble Queue",
                        subtitle = "${settings.pendingScrobbleCount} queued listens waiting to sync",
                        onClick = onFlushScrobbles
                    )
                }
                SettingsConfigurableToggleRow(
                    title = "Discord Rich Presence",
                    subtitle = if (settings.discordTokenConfigured) {
                        "${settings.discordRpcStatus} • Tap to update or disconnect"
                    } else {
                        "Show \"Listening to Audra\" on Discord • Tap to connect"
                    },
                    checked = settings.discordRichPresence,
                    onRowClick = onConfigureDiscordRpc,
                    onCheckedChange = { enabled ->
                        if (enabled && !settings.discordTokenConfigured) onConfigureDiscordRpc()
                        else onToggleDiscordRpc(enabled)
                    }
                )
            }
        }
    }
}

@Composable
private fun SettingsGroup(
    title: String,
    icon: ImageVector,
    accent: Color,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(bottom = 10.dp, start = 4.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f))
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = accent
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(AudraSurfaceElevated)
                .border(0.75.dp, AudraGlassBorder, RoundedCornerShape(20.dp))
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = AudraTextPrimary)
            Spacer(modifier = Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = AudraTextSecondary)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = AudraAccentCyan
            )
        )
    }
}

@Composable
private fun SettingsConfigurableToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onRowClick: () -> Unit,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onRowClick)
            .padding(vertical = 10.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = AudraTextPrimary)
            Spacer(modifier = Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = AudraTextSecondary)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = AudraAccentCyan
            )
        )
    }
}

@Composable
private fun SettingsActionRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = AudraTextPrimary)
            Spacer(modifier = Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = AudraTextSecondary)
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = AudraTextSecondary
        )
    }
}
