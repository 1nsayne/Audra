package com.audra.music.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headset
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.audra.music.R
import com.audra.music.data.model.SettingsState
import com.audra.music.ui.state.AudraUiState
import com.audra.music.ui.theme.AudraAccentYtRed

private val SettingsBg = Color(0xFF000000)
private val SettingsCardBg = Color(0xFF161618)
private val SettingsDivider = Color(0xFF26262A)
private val SettingsSearchBg = Color(0xFF18181A)
private val SettingsPillTrack = Color(0xFF232327)
private val SettingsPillActive = Color(0xFF6B6B72)
private val SettingsLabelGray = Color(0xFF8E8E93)
private val SettingsSwitchGreen = Color(0xFF34C759)
private val SettingsSwitchOff = Color(0xFF39393E)

@Composable
fun SettingsScreen(
    uiState: AudraUiState,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onOpenAudioEngine: () -> Unit,
    onToggleBitPerfect: (Boolean) -> Unit,
    onToggleGapless: (Boolean) -> Unit,
    onToggleLoudness: (Boolean) -> Unit,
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
    val engine = uiState.audioEngine
    var searchQuery by remember { mutableStateOf("") }
    val q = searchQuery.trim().lowercase()

    fun matches(vararg keywords: String): Boolean {
        if (q.isEmpty()) return true
        return keywords.any { it.lowercase().contains(q) }
    }

    val qualityOptions = listOf("Opus 256k", "AAC 128k", "Data Saver")

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SettingsBg)
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 10.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Circular Back Button + Large Bold Title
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
                    text = "Settings",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.7).sp
                    ),
                    color = Color.White
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Search Settings Input
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(SettingsSearchBg)
                        .padding(horizontal = 14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = SettingsLabelGray,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Search settings",
                                style = MaterialTheme.typography.bodyLarge,
                                color = SettingsLabelGray
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.White),
                            cursorBrush = SolidColor(Color.White),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear",
                            tint = SettingsLabelGray,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { searchQuery = "" }
                        )
                    }
                }
            }
        }

        // App Mode Segmented Pill Card (Online & Local vs Local only)
        if (matches("app mode", "online", "local only", "offline", "streaming")) {
            item {
                Column(
                    modifier = Modifier
                        .padding(horizontal = 18.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(SettingsCardBg)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "App mode",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Choose between online streaming with local music, or local files only",
                                style = MaterialTheme.typography.bodySmall,
                                color = SettingsLabelGray
                            )
                        }
                    }

                    // 2-Segment Pill Control
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .clip(CircleShape)
                            .background(SettingsPillTrack)
                            .padding(3.dp)
                    ) {
                        SegmentedModePill(
                            label = "Online & Local",
                            selected = !settings.localOnlyMode,
                            onClick = { onUpdateSettings { it.copy(localOnlyMode = false) } },
                            modifier = Modifier.weight(1f)
                        )
                        SegmentedModePill(
                            label = "Local only",
                            selected = settings.localOnlyMode,
                            onClick = { onUpdateSettings { it.copy(localOnlyMode = true) } },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Account & Integrations Card
        val showAccountCard = matches(
            "account", "google", "youtube", "integrations",
            "last.fm", "listenbrainz", "scrobble", "discord", "rich presence"
        )
        if (showAccountCard) {
            item {
                SettingsCardContainer(sectionLabel = "ACCOUNT & INTEGRATIONS") {
                    val account = settings.ytAccount

                    if (matches("account", "google", "youtube", "sign in", "sync")) {
                        if (settings.ytMusicSignedIn && account != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp)
                            ) {
                                if (!account.avatarUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = account.avatarUrl,
                                        contentDescription = account.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.PersonOutline,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = account.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${uiState.ytLikedCount} liked • ${uiState.ytPlaylistCount} playlists",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SettingsLabelGray
                                    )
                                }
                                if (uiState.isSyncingYtAccount) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    IconButton(
                                        onClick = onSyncYouTube,
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = "Sync",
                                            tint = SettingsLabelGray,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = onSignOutYouTube,
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                                        contentDescription = "Sign out",
                                        tint = AudraAccentYtRed,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        } else {
                            SettingsNavRow(
                                icon = Icons.Rounded.PersonOutline,
                                title = "YouTube Music account",
                                subtitle = "Not signed in",
                                onClick = onSignInYouTube
                            )
                        }
                        SettingsRowDivider()
                    }

                    if (matches("last.fm", "scrobble", "integrations")) {
                        SettingsSwitchRow(
                            icon = Icons.Rounded.Radio,
                            title = "Last.fm Scrobbling",
                            subtitle = settings.lastFmUsername?.let { "Connected as $it" }
                                ?: "Tap to connect account • Offline queue ready",
                            checked = settings.lastFmScrobbling,
                            onRowClick = onConfigureLastFm,
                            onCheckedChange = { enabled ->
                                if (enabled && settings.lastFmUsername == null) onConfigureLastFm()
                                else onToggleLastFm(enabled)
                            }
                        )
                        SettingsRowDivider()
                    }

                    if (matches("listenbrainz", "scrobble", "integrations")) {
                        SettingsSwitchRow(
                            icon = Icons.Rounded.Sync,
                            title = "ListenBrainz",
                            subtitle = settings.listenBrainzUsername?.let { "Connected as $it" }
                                ?: "Tap to link ListenBrainz user token",
                            checked = settings.listenBrainzScrobbling,
                            onRowClick = onConfigureListenBrainz,
                            onCheckedChange = { enabled ->
                                if (enabled && settings.listenBrainzUsername == null) onConfigureListenBrainz()
                                else onToggleListenBrainz(enabled)
                            }
                        )
                        if (settings.pendingScrobbleCount > 0) {
                            SettingsRowDivider()
                            SettingsNavRow(
                                icon = Icons.Rounded.CloudQueue,
                                title = "Pending offline scrobbles",
                                subtitle = "Tap to sync queued listens now",
                                trailingValue = "${settings.pendingScrobbleCount}",
                                onClick = onFlushScrobbles
                            )
                        }
                        SettingsRowDivider()
                    }

                    if (matches("discord", "rich presence", "rpc", "integrations")) {
                        SettingsSwitchRow(
                            icon = Icons.Rounded.Headset,
                            title = "Discord Rich Presence",
                            subtitle = if (settings.discordTokenConfigured) settings.discordRpcStatus
                            else "Show \"Listening to Audra\" on Discord",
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

        // AUDIO QUALITY Card (Matches reference screenshot structure!)
        val showAudioCard = matches(
            "audio", "quality", "eq", "equalizer", "bit-perfect", "dac",
            "gapless", "loudness", "wifi", "streaming", "download", "lossless"
        )
        if (showAudioCard) {
            item {
                SettingsCardContainer(sectionLabel = "AUDIO QUALITY") {
                    if (matches("audio", "eq", "equalizer", "pipeline", "dsp", "dac")) {
                        SettingsNavRow(
                            icon = Icons.Rounded.Equalizer,
                            title = "Audio Engine & 10-Band EQ",
                            subtitle = "Live signal pipeline, presets & peak limiter",
                            trailingValue = if (engine.bitPerfectEnabled) "Bit-Perfect" else engine.activePreset,
                            onClick = onOpenAudioEngine
                        )
                        SettingsRowDivider()
                    }

                    if (matches("bit-perfect", "dac", "usb", "exclusive", "audio")) {
                        SettingsSwitchRow(
                            icon = Icons.Rounded.Usb,
                            title = "Bit-Perfect USB Output",
                            subtitle = if (engine.activeOutputDevice.supportsBitPerfect) {
                                "Bypass DSP for pure PCM to ${engine.activeOutputDevice.name}"
                            } else {
                                "Exclusive DAC output stays Bit-Perfect when USB DAC connects"
                            },
                            badgeText = if (engine.bitPerfectEnabled) "IN USE" else null,
                            checked = engine.bitPerfectEnabled,
                            enabled = engine.activeOutputDevice.supportsBitPerfect,
                            onCheckedChange = onToggleBitPerfect
                        )
                        SettingsRowDivider()
                    }

                    if (matches("gapless", "audio", "playback")) {
                        SettingsSwitchRow(
                            icon = Icons.Rounded.AutoAwesome,
                            title = "Gapless Playback",
                            subtitle = "Zero silence between continuous album tracks",
                            checked = engine.gaplessPlayback,
                            onCheckedChange = onToggleGapless
                        )
                        SettingsRowDivider()
                    }

                    if (matches("loudness", "normalization", "replaygain", "audio")) {
                        SettingsSwitchRow(
                            icon = Icons.Rounded.GraphicEq,
                            title = "Loudness Normalization",
                            subtitle = "Match volume across Local FLAC & YouTube Music",
                            checked = engine.loudnessNormalization,
                            onCheckedChange = onToggleLoudness
                        )
                        SettingsRowDivider()
                    }

                    if (matches("wifi", "streaming", "quality", "opus", "lossless")) {
                        SettingsNavRow(
                            icon = Icons.Rounded.Wifi,
                            title = "On Wi-Fi",
                            badgeText = if (!settings.localOnlyMode) "IN USE" else null,
                            trailingValue = settings.ytStreamingQuality,
                            onClick = {
                                val nextIdx = (qualityOptions.indexOf(settings.ytStreamingQuality) + 1) % qualityOptions.size
                                onUpdateSettings { it.copy(ytStreamingQuality = qualityOptions[nextIdx]) }
                            }
                        )
                        SettingsRowDivider()
                    }

                    if (matches("download", "offline", "quality")) {
                        SettingsNavRow(
                            icon = Icons.Rounded.CloudDownload,
                            title = "Offline Downloads",
                            trailingValue = settings.offlineDownloadQuality,
                            onClick = {
                                val nextIdx = (qualityOptions.indexOf(settings.offlineDownloadQuality) + 1) % qualityOptions.size
                                onUpdateSettings { it.copy(offlineDownloadQuality = qualityOptions[nextIdx]) }
                            }
                        )
                    }
                }
            }
        }

        // LOCAL LIBRARY Card
        if (matches("local", "library", "folder", "rescan", "flac", "storage")) {
            item {
                SettingsCardContainer(sectionLabel = "LOCAL LIBRARY") {
                    SettingsNavRow(
                        icon = Icons.Rounded.FolderOpen,
                        title = "Rescan device audio",
                        subtitle = if (uiState.isDeviceLibraryLoaded) {
                            settings.localScanFolders.joinToString(" • ")
                        } else {
                            "Scan MediaStore for FLAC, WAV, ALAC & MP3"
                        },
                        trailingValue = if (uiState.isDeviceLibraryLoaded) "${uiState.localTrackCount}" else "Scan",
                        onClick = onRescanLibrary
                    )
                }
            }
        }

        // APPEARANCE & LYRICS Card
        if (matches("appearance", "amoled", "black", "theme", "dynamic", "badge", "lyrics", "lrclib")) {
            item {
                SettingsCardContainer(sectionLabel = "APPEARANCE & LYRICS") {
                    if (matches("amoled", "black", "dark", "appearance")) {
                        SettingsSwitchRow(
                            icon = Icons.Rounded.DarkMode,
                            title = "AMOLED Pitch Black",
                            subtitle = "Pure #000000 background for OLED displays",
                            checked = settings.amoledPureBlack,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(amoledPureBlack = v) } }
                        )
                        SettingsRowDivider()
                    }
                    if (matches("dynamic", "theme", "palette", "color", "appearance")) {
                        SettingsSwitchRow(
                            icon = Icons.Rounded.Palette,
                            title = "Dynamic Artwork Palette",
                            subtitle = "Adapt Now Playing & accents to album art",
                            checked = settings.dynamicArtworkTheme,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(dynamicArtworkTheme = v) } }
                        )
                        SettingsRowDivider()
                    }
                    if (matches("badge", "hi-res", "bitrate", "codec", "appearance")) {
                        SettingsSwitchRow(
                            icon = Icons.Rounded.GraphicEq,
                            title = "Hi-Res Format Badges",
                            subtitle = "Show codec, bit-depth & sample rate pills",
                            checked = settings.showBitrateBadges,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(showBitrateBadges = v) } }
                        )
                        SettingsRowDivider()
                    }
                    if (matches("lyrics", "lrclib", "synced")) {
                        SettingsSwitchRow(
                            icon = Icons.Rounded.Lyrics,
                            title = "LRCLIB Synced Lyrics",
                            subtitle = "Auto-fetch time-synced lyrics & cache offline",
                            checked = settings.lrclibSyncedLyrics,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(lrclibSyncedLyrics = v) } }
                        )
                    }
                }
            }
        }

        // ABOUT Card
        if (matches("about", "audra", "version")) {
            item {
                SettingsCardContainer(sectionLabel = "ABOUT") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.audra_logo),
                            contentDescription = "Audra",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Audra",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White
                            )
                            Text(
                                text = "Version 0.4.0 • Local Hi-Res & YouTube Music",
                                style = MaterialTheme.typography.bodySmall,
                                color = SettingsLabelGray
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SegmentedModePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        targetValue = if (selected) SettingsPillActive else Color.Transparent,
        animationSpec = tween(180),
        label = "segBg"
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .clip(CircleShape)
            .background(bg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (selected) Color.White else Color(0xFFD1D1D6)
        )
    }
}

@Composable
private fun SettingsCardContainer(
    sectionLabel: String? = null,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .padding(horizontal = 18.dp)
            .fillMaxWidth()
    ) {
        if (sectionLabel != null) {
            Text(
                text = sectionLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.8.sp
                ),
                color = SettingsLabelGray,
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(SettingsCardBg)
        ) {
            content()
        }
    }
}

@Composable
private fun SettingsRowDivider() {
    HorizontalDivider(
        color = SettingsDivider,
        thickness = 0.6.dp,
        modifier = Modifier.padding(start = 52.dp, end = 16.dp)
    )
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    badgeText: String? = null,
    trailingValue: String? = null,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (badgeText != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    SettingsInlineBadge(text = badgeText)
                }
            }
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = SettingsLabelGray,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (!trailingValue.isNullOrBlank()) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = trailingValue,
                style = MaterialTheme.typography.bodyMedium,
                color = SettingsLabelGray
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = SettingsLabelGray,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    badgeText: String? = null,
    checked: Boolean,
    enabled: Boolean = true,
    onRowClick: (() -> Unit)? = null,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onRowClick != null) Modifier.clickable(onClick = onRowClick)
                else Modifier.clickable(enabled = enabled) { onCheckedChange(!checked) }
            )
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) Color.White else SettingsLabelGray,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                    color = if (enabled) Color.White else SettingsLabelGray
                )
                if (badgeText != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    SettingsInlineBadge(text = badgeText)
                }
            }
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = SettingsLabelGray
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        AudraIosSwitch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun SettingsInlineBadge(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xFF2C2C30))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.5.sp
            ),
            color = Color(0xFFD1D1D6)
        )
    }
}

@Composable
private fun AudraIosSwitch(
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    val trackColor by animateColorAsState(
        targetValue = when {
            !enabled -> Color(0xFF28282C)
            checked -> SettingsSwitchGreen
            else -> SettingsSwitchOff
        },
        animationSpec = tween(180),
        label = "iosSwitchTrack"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 21.dp else 2.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "iosSwitchThumb"
    )

    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = Modifier
            .width(50.dp)
            .height(30.dp)
            .clip(CircleShape)
            .background(trackColor)
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onCheckedChange(!checked) }
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(26.dp)
                .clip(CircleShape)
                .background(if (enabled) Color.White else Color(0xFF8E8E93))
        )
    }
}
