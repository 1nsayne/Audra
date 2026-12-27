package com.audra.music.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.audra.music.ui.components.AudraBackButton
import com.audra.music.ui.state.AudraUiState
import com.audra.music.ui.theme.AudraAccentYtRed
import com.audra.music.ui.theme.LocalAudraPalette

private val SubBg: Color
    @Composable get() = LocalAudraPalette.current.baseBg
private val SubCardBg: Color
    @Composable get() = LocalAudraPalette.current.surfaceBg
private val SubChipBg: Color
    @Composable get() = LocalAudraPalette.current.chipBg
private val SubDivider: Color
    @Composable get() = LocalAudraPalette.current.dividerColor
private val SubBorder: Color
    @Composable get() = LocalAudraPalette.current.borderColor
private val SubTextPrimary: Color
    @Composable get() = LocalAudraPalette.current.textPrimary
private val SubGray: Color
    @Composable get() = LocalAudraPalette.current.textSecondary

@Composable
fun AccountIntegrationsScreen(
    uiState: AudraUiState,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onSignInGoogleCloud: (onLaunchBrowser: (String) -> Unit, onError: (String) -> Unit) -> Unit,
    onOpenEditProfile: () -> Unit = {},
    onSyncCloudNow: () -> Unit,
    onSignOutGoogleCloud: () -> Unit,
    onSignInYouTube: () -> Unit,
    onSyncYouTube: () -> Unit,
    onSignOutYouTube: () -> Unit,
    onOpenSpotifySettings: () -> Unit,
    onOpenDiscordSettings: () -> Unit,
    onConfigureListenBrainz: () -> Unit,
    onToggleListenBrainz: (Boolean) -> Unit,
    onConfigureLastFm: () -> Unit,
    onToggleLastFm: (Boolean) -> Unit,
    onFlushScrobbles: () -> Unit
) {
    val context = LocalContext.current
    val settings = uiState.settings
    val cloudAcct = settings.audraCloudAccount
    val ytAccount = settings.ytAccount
    val connect = uiState.audraConnect
    val onlinePc = connect.devices.firstOrNull()
    val accentGreen = LocalAudraPalette.current.primaryGlow
    var googleBusy by remember { mutableStateOf(false) }
    var googleErr by remember { mutableStateOf<String?>(null) }
    var showSignOutConfirm by remember { mutableStateOf(false) }

    if (showSignOutConfirm && cloudAcct != null) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            containerColor = SubCardBg,
            titleContentColor = SubTextPrimary,
            textContentColor = SubGray,
            title = { Text("Sign out of Google?", fontWeight = FontWeight.Bold) },
            text = {
                Text("This stops live Phone ↔ PC playback switching and cloud sync for ${cloudAcct.email} on this phone.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSignOutConfirm = false
                        onSignOutGoogleCloud()
                    }
                ) {
                    Text("Sign out", color = AudraAccentYtRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirm = false }) {
                    Text("Cancel", color = SubTextPrimary)
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SubBg)
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 8.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Top Circular Back + Bold Title (unified 18dp margin, AudraBackButton, 32sp bold)
        item {
            Column(modifier = Modifier.padding(horizontal = 18.dp)) {
                AudraBackButton(onClick = onBack)

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Account & integrations",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.6).sp
                    ),
                    color = SubTextPrimary
                )
            }
        }

        // Primary Google Account Card (Audra Cloud Sync + Automatic PC <-> Mobile Playback!)
        item {
            Column(
                modifier = Modifier
                    .padding(horizontal = 18.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(SubCardBg)
                    .border(
                        width = if (cloudAcct != null) 1.dp else 0.75.dp,
                        color = if (cloudAcct != null) accentGreen.copy(alpha = 0.4f) else SubBorder,
                        shape = RoundedCornerShape(20.dp)
                    )
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (cloudAcct != null && !cloudAcct.avatarUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = cloudAcct.avatarUrl,
                            contentDescription = cloudAcct.displayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                        )
                    } else if (cloudAcct != null) {
                        val badgeBg = runCatching {
                            Color(android.graphics.Color.parseColor(cloudAcct.avatarColor))
                        }.getOrDefault(accentGreen)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(badgeBg)
                        ) {
                            Text(
                                text = cloudAcct.displayName.take(1).uppercase(),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black),
                                color = Color.Black
                            )
                        }
                    } else {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(SubChipBg)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PersonOutline,
                                contentDescription = null,
                                tint = SubGray,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = cloudAcct?.displayName ?: "Sign in with Google",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = SubTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        if (cloudAcct != null) {
                            Text(
                                text = cloudAcct.email,
                                style = MaterialTheme.typography.bodySmall,
                                color = SubGray,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CloudDone,
                                    contentDescription = null,
                                    tint = if (connect.relayConnected) accentGreen else SubGray,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = when {
                                        onlinePc != null -> "Auto-sync live • ${onlinePc.name} online"
                                        connect.relayConnected -> "Auto-sync live • Open Audra Desktop to switch sound"
                                        else -> "Connecting to Audra Cloud…"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (connect.relayConnected) accentGreen else SubGray,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            Text(
                                text = "Sync Likes, Playlists & automatic PC ↔ Mobile playback",
                                style = MaterialTheme.typography.bodySmall,
                                color = SubGray
                            )
                        }
                    }

                    if (cloudAcct != null) {
                        IconButton(
                            onClick = onSyncCloudNow,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Sync now",
                                tint = accentGreen,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = { showSignOutConfirm = true },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = "Sign out",
                                tint = AudraAccentYtRed,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                if (cloudAcct != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .clip(RoundedCornerShape(50))
                            .background(SubChipBg)
                            .border(0.75.dp, SubBorder, RoundedCornerShape(50))
                            .clickable(onClick = onOpenEditProfile)
                            .padding(horizontal = 16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            tint = SubTextPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Edit profile & photo",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = SubTextPrimary
                        )
                    }
                }

                if (cloudAcct == null) {
                    if (!googleErr.isNullOrBlank()) {
                        Text(
                            text = googleErr!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFF87171)
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White)
                            .border(1.dp, SubBorder, RoundedCornerShape(50))
                            .clickable(enabled = !googleBusy) {
                                googleErr = null
                                googleBusy = true
                                onSignInGoogleCloud(
                                    { authUrl ->
                                        googleBusy = false
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse(authUrl)).apply {
                                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                }
                                            )
                                        }.onFailure {
                                            googleErr = "Could not open browser for Google Sign-In."
                                        }
                                    },
                                    { err ->
                                        googleBusy = false
                                        googleErr = err
                                    }
                                )
                            }
                            .padding(horizontal = 16.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFF3F4F6))
                        ) {
                            Text(
                                text = "G",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Black),
                                color = Color(0xFF4285F4)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = if (googleBusy) "Opening Google…" else "Continue with Google",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.Black
                        )
                    }
                }
            }
        }

        // YOUTUBE MUSIC LIBRARY (Optional personal YouTube Music mixes)
        item {
            Column(modifier = Modifier.padding(horizontal = 18.dp)) {
                Text(
                    text = "YOUTUBE MUSIC",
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
                        .border(0.75.dp, SubBorder, RoundedCornerShape(20.dp))
                        .clickable(enabled = !settings.ytMusicSignedIn, onClick = onSignInYouTube)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    if (settings.ytMusicSignedIn && ytAccount != null && !ytAccount.avatarUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = ytAccount.avatarUrl,
                            contentDescription = ytAccount.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                        )
                    } else {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(AudraAccentYtRed.copy(alpha = 0.16f))
                        ) {
                            Text(
                                text = "YT",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Black),
                                color = AudraAccentYtRed
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (settings.ytMusicSignedIn && ytAccount != null) ytAccount.name else "YouTube Music Library",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                            color = SubTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (settings.ytMusicSignedIn && ytAccount != null) {
                                "${uiState.ytLikedCount} liked • ${uiState.ytPlaylistCount} playlists synced"
                            } else {
                                "Optional — import your personal YouTube Music mixes"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = SubGray,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (settings.ytMusicSignedIn && ytAccount != null) {
                        if (uiState.isSyncingYtAccount) {
                            CircularProgressIndicator(
                                color = SubTextPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            IconButton(
                                onClick = onSyncYouTube,
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Sync YouTube library",
                                    tint = SubGray,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = onSignOutYouTube,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = "Sign out YouTube",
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
            }
        }

        // SPOTIFY Section (opens dedicated Spotify screen)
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

                val spotifyCount = uiState.collections.count { !it.spotifyPlaylistId.isNullOrBlank() }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(SubCardBg)
                        .border(0.75.dp, SubBorder, RoundedCornerShape(20.dp))
                        .clickable(onClick = onOpenSpotifySettings)
                        .padding(horizontal = 16.dp, vertical = 15.dp)
                ) {
                    SpotifyGlyphIcon(modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Spotify",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                            color = SubTextPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (spotifyCount > 0) "$spotifyCount playlists imported" else "Paste playlist or album link",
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

                Text(
                    text = "Paste a Spotify link or share from the Spotify app. Playback uses YouTube Music.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SubGray,
                    modifier = Modifier.padding(start = 4.dp, top = 8.dp)
                )
            }
        }

        // RICH PRESENCE Section (opens dedicated Discord screen)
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
                        .border(0.75.dp, SubBorder, RoundedCornerShape(20.dp))
                        .clickable(onClick = onOpenDiscordSettings)
                        .padding(horizontal = 16.dp, vertical = 15.dp)
                ) {
                    DiscordGlyphIcon(modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Discord",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                            color = SubTextPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (settings.discordTokenConfigured) settings.discordRpcStatus else "Tap to connect",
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
                        .border(0.75.dp, SubBorder, RoundedCornerShape(20.dp))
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
                            tint = SubTextPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ListenBrainz",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                                color = SubTextPrimary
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
                            tint = SubTextPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Last.fm",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                                color = SubTextPrimary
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
                                tint = SubTextPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Pending offline scrobbles",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                                    color = SubTextPrimary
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
internal fun SpotifyGlyphIcon(
    modifier: Modifier = Modifier,
    glyphColor: Color = LocalAudraPalette.current.textPrimary,
    cutoutColor: Color = LocalAudraPalette.current.surfaceBg
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        drawCircle(color = glyphColor, radius = w * 0.48f, center = Offset(w * 0.5f, h * 0.5f))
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
                color = cutoutColor,
                style = Stroke(width = w * strokeFrac, cap = StrokeCap.Round)
            )
        }
    }
}

@Composable
internal fun DiscordGlyphIcon(
    modifier: Modifier = Modifier,
    glyphColor: Color = LocalAudraPalette.current.textPrimary,
    cutoutColor: Color = LocalAudraPalette.current.surfaceBg
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Clean monochrome controller/visor glyph matching Discord's silhouette
        drawRoundRect(
            color = glyphColor,
            topLeft = Offset(w * 0.08f, h * 0.20f),
            size = Size(w * 0.84f, h * 0.60f),
            cornerRadius = CornerRadius(w * 0.26f, w * 0.26f)
        )
        drawCircle(
            color = cutoutColor,
            radius = w * 0.095f,
            center = Offset(w * 0.36f, h * 0.50f)
        )
        drawCircle(
            color = cutoutColor,
            radius = w * 0.095f,
            center = Offset(w * 0.64f, h * 0.50f)
        )
    }
}
