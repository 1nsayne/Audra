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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Schedule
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.audra.music.ui.components.AudraArtwork
import com.audra.music.ui.components.AudraBackButton
import com.audra.music.ui.components.formatDuration
import com.audra.music.ui.state.AudraUiState
import com.audra.music.ui.theme.AudraAccentYtRed
import com.audra.music.ui.theme.LocalAudraPalette

private val DcBg: Color
    @Composable get() = LocalAudraPalette.current.baseBg
private val DcCardBg: Color
    @Composable get() = LocalAudraPalette.current.surfaceBg
private val DcChipBg: Color
    @Composable get() = LocalAudraPalette.current.chipBg
private val DcDivider: Color
    @Composable get() = LocalAudraPalette.current.dividerColor
private val DcBorder: Color
    @Composable get() = LocalAudraPalette.current.borderColor
private val DcTextPrimary: Color
    @Composable get() = LocalAudraPalette.current.textPrimary
private val DcGray: Color
    @Composable get() = LocalAudraPalette.current.textSecondary

@Composable
fun DiscordSettingsScreen(
    uiState: AudraUiState,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onSignInDiscord: () -> Unit,
    onReopenDiscordAuthUrl: (String) -> Unit,
    onCancelDiscordAuth: () -> Unit,
    onEnterToken: () -> Unit,
    onDisconnectDiscord: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onToggleLeadWithSong: (Boolean) -> Unit,
    onToggleShowQuality: (Boolean) -> Unit,
    onToggleShowTimestamps: (Boolean) -> Unit
) {
    val settings = uiState.settings
    val connected = settings.discordTokenConfigured
    val track = uiState.currentTrack

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(DcBg)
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
                    text = "Discord",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.7).sp
                    ),
                    color = DcTextPrimary
                )
            }
        }

        // Hero Sign-In Card (launches Discord app via official Remote Auth!)
        item {
            Column(
                modifier = Modifier.padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(DcCardBg)
                        .border(0.75.dp, DcBorder, RoundedCornerShape(20.dp))
                        .clickable(enabled = !connected && !settings.discordRemoteAuthActive, onClick = onSignInDiscord)
                        .padding(horizontal = 16.dp, vertical = 16.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(DcChipBg)
                    ) {
                        if (settings.discordRemoteAuthActive) {
                            CircularProgressIndicator(
                                color = Color(0xFF5865F2),
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(24.dp)
                            )
                        } else {
                            DiscordGlyphIcon(
                                modifier = Modifier.size(26.dp),
                                cutoutColor = DcChipBg
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                connected -> settings.discordRpcStatus
                                settings.discordRemoteAuthActive -> "Waiting for Discord..."
                                else -> "Not connected"
                            },
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = DcTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = when {
                                connected -> "Discord Rich Presence ready"
                                settings.discordRemoteAuthActive -> settings.discordRemoteAuthStatus
                                else -> "Tap to authorize with Discord app"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = DcGray
                        )
                    }
                    if (connected) {
                        IconButton(
                            onClick = onDisconnectDiscord,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = "Disconnect",
                                tint = AudraAccentYtRed,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    } else if (!settings.discordRemoteAuthActive) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = DcGray,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                if (settings.discordRemoteAuthActive) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val url = settings.discordRemoteAuthUrl
                        if (!url.isNullOrBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0xFF5865F2))
                                    .clickable { onReopenDiscordAuthUrl(url) }
                                    .padding(vertical = 11.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Open Discord",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                            }
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(DcChipBg)
                                .border(0.75.dp, DcBorder, RoundedCornerShape(14.dp))
                                .clickable(onClick = onCancelDiscordAuth)
                                .padding(vertical = 11.dp)
                        ) {
                            Text(
                                text = "Cancel",
                                style = MaterialTheme.typography.labelLarge,
                                color = DcTextPrimary
                            )
                        }
                    }
                }
            }
        }

        // Enter a token instead card + caption
        item {
            Column(modifier = Modifier.padding(horizontal = 18.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(DcCardBg)
                        .border(0.75.dp, DcBorder, RoundedCornerShape(20.dp))
                        .clickable(onClick = onEnterToken)
                        .padding(horizontal = 16.dp, vertical = 15.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Key,
                        contentDescription = null,
                        tint = DcTextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Enter a token instead",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                            color = DcTextPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Use this if the login page does not load",
                            style = MaterialTheme.typography.bodySmall,
                            color = DcGray
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = DcGray,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Text(
                    text = "Signing in opens your Discord app to approve access in one tap. Nothing is typed into Audra.",
                    style = MaterialTheme.typography.bodySmall,
                    color = DcGray,
                    modifier = Modifier.padding(start = 4.dp, top = 8.dp)
                )
            }
        }

        // RICH PRESENCE Toggles Card
        item {
            Column(modifier = Modifier.padding(horizontal = 18.dp)) {
                Text(
                    text = "RICH PRESENCE",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.8.sp
                    ),
                    color = DcGray,
                    modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(DcCardBg)
                        .border(0.75.dp, DcBorder, RoundedCornerShape(20.dp))
                ) {
                    // Show what I am playing
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = connected) { onToggleEnabled(!settings.discordRichPresence) }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        DiscordGlyphIcon(modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Show what I am playing",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                                color = if (connected) DcTextPrimary else DcGray
                            )
                            Text(
                                text = if (connected) settings.discordRpcStatus else "Connect an account first",
                                style = MaterialTheme.typography.bodySmall,
                                color = DcGray
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        AudraIosSwitch(
                            checked = settings.discordRichPresence,
                            enabled = connected,
                            onCheckedChange = onToggleEnabled
                        )
                    }

                    HorizontalDivider(color = DcDivider, thickness = 0.6.dp, modifier = Modifier.padding(start = 52.dp, end = 16.dp))

                    DiscordOptionToggleRow(
                        icon = Icons.Rounded.LocalOffer,
                        title = "Lead with the song",
                        subtitle = "Puts the title on the bold line instead of the artist",
                        checked = settings.discordLeadWithSong,
                        onCheckedChange = onToggleLeadWithSong
                    )

                    HorizontalDivider(color = DcDivider, thickness = 0.6.dp, modifier = Modifier.padding(start = 52.dp, end = 16.dp))

                    DiscordOptionToggleRow(
                        icon = Icons.Rounded.GraphicEq,
                        title = "Show audio quality",
                        subtitle = "Hi-Res, lossless and codec specs on the presence card",
                        checked = settings.discordShowAudioQuality,
                        onCheckedChange = onToggleShowQuality
                    )

                    HorizontalDivider(color = DcDivider, thickness = 0.6.dp, modifier = Modifier.padding(start = 52.dp, end = 16.dp))

                    DiscordOptionToggleRow(
                        icon = Icons.Rounded.Schedule,
                        title = "Show live timestamps",
                        subtitle = "Display live progress bar and remaining time on Discord",
                        checked = settings.discordShowTimestamps,
                        onCheckedChange = onToggleShowTimestamps
                    )
                }

                Text(
                    text = "The card updates when the track, position or playback state changes. It clears when playback stops.",
                    style = MaterialTheme.typography.bodySmall,
                    color = DcGray,
                    modifier = Modifier.padding(start = 4.dp, top = 8.dp)
                )
            }
        }

        // LIVE PREVIEW Card
        item {
            Column(modifier = Modifier.padding(horizontal = 18.dp)) {
                Text(
                    text = "PREVIEW",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.8.sp
                    ),
                    color = DcGray,
                    modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                )

                val qualitySuffix = if (settings.discordShowAudioQuality) " • ${track.format.compactSpec}" else ""
                val line1 = if (settings.discordLeadWithSong) track.title else track.artist
                val line2 = if (settings.discordLeadWithSong) "by ${track.artist}$qualitySuffix" else "${track.title}$qualitySuffix"

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(DcCardBg)
                        .border(0.75.dp, DcBorder, RoundedCornerShape(20.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "LISTENING TO AUDRA",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        ),
                        color = DcGray
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AudraArtwork(
                            spec = track.artwork,
                            modifier = Modifier.size(64.dp),
                            cornerRadius = 12.dp
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = line1,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = DcTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = line2,
                                style = MaterialTheme.typography.bodySmall,
                                color = DcTextPrimary.copy(alpha = 0.82f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = track.album,
                                style = MaterialTheme.typography.bodySmall,
                                color = DcGray,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (settings.discordShowTimestamps) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(DcChipBg)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(uiState.progress.coerceIn(0.08f, 1f))
                                        .height(4.dp)
                                        .clip(CircleShape)
                                        .background(DcTextPrimary)
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = formatDuration(uiState.positionSec),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = DcGray
                                )
                                Text(
                                    text = formatDuration(track.durationSec),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = DcGray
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
private fun DiscordOptionToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = DcTextPrimary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                color = DcTextPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = DcGray
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        AudraIosSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
