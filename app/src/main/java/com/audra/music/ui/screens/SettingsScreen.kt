package com.audra.music.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.audra.music.BuildConfig
import com.audra.music.R
import com.audra.music.data.AudraAppInfo
import com.audra.music.data.model.DownloadNetworkPolicy
import com.audra.music.data.model.SettingsState
import com.audra.music.data.model.StreamQualityPreset
import com.audra.music.ui.components.AudraBackButton
import com.audra.music.ui.state.AudraUiState
import com.audra.music.ui.theme.LocalAudraPalette

private val SettingsBg: Color
    @Composable get() = LocalAudraPalette.current.baseBg
private val SettingsCardBg: Color
    @Composable get() = LocalAudraPalette.current.surfaceBg
private val SettingsCardBorder: Color
    @Composable get() = LocalAudraPalette.current.borderColor
private val SettingsDivider: Color
    @Composable get() = LocalAudraPalette.current.dividerColor
private val SettingsPillTrack: Color
    @Composable get() = LocalAudraPalette.current.elevatedBg
private val SettingsPillActive: Color
    @Composable get() = if (LocalAudraPalette.current.isLight) Color(0xFF111114) else Color.White
private val SettingsPillActiveText: Color
    @Composable get() = if (LocalAudraPalette.current.isLight) Color.White else Color.Black
private val SettingsTextPrimary: Color
    @Composable get() = LocalAudraPalette.current.textPrimary
private val SettingsLabelGray: Color
    @Composable get() = LocalAudraPalette.current.textSecondary
private val SettingsSwitchGreen = Color(0xFF34C759)
private val SettingsSwitchOff: Color
    @Composable get() = if (LocalAudraPalette.current.isLight) Color(0xFFD1D1D6) else Color(0xFF39393E)

@Composable
fun SettingsScreen(
    uiState: AudraUiState,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onOpenAccountIntegrations: () -> Unit,
    onOpenDesktopSync: () -> Unit = {},
    onOpenListenTogether: () -> Unit,
    onOpenAudioEngine: () -> Unit,
    onToggleBitPerfect: (Boolean) -> Unit,
    onToggleGapless: (Boolean) -> Unit,
    onToggleLoudness: (Boolean) -> Unit,
    onRescanLibrary: () -> Unit,
    onUpdateSettings: ((SettingsState) -> SettingsState) -> Unit,
    onOpenDownloads: () -> Unit = {},
    onOpenAppearance: (PersonalizeCategory?) -> Unit = {},
    onOpenAbout: () -> Unit = {}
) {
    val settings = uiState.settings
    val engine = uiState.audioEngine
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val haptic = LocalHapticFeedback.current
    var searchQuery by remember { mutableStateOf("") }
    var activeQualityTarget by remember { mutableStateOf<String?>(null) } // "WIFI", "DATA", "DOWNLOAD_NETWORK"
    val q = searchQuery.trim().lowercase()

    BackHandler(enabled = activeQualityTarget != null) {
        activeQualityTarget = null
    }

    if (activeQualityTarget == "DOWNLOAD_NETWORK") {
        DownloadNetworkPickerScreen(
            selectedPolicy = settings.downloadNetworkPolicy,
            bottomContentPadding = bottomContentPadding,
            onSelect = { policy ->
                onUpdateSettings { it.copy(downloadNetworkPolicy = policy) }
            },
            onBack = { activeQualityTarget = null }
        )
        return
    }

    if (activeQualityTarget != null) {
        val isWifiPicker = activeQualityTarget == "WIFI"
        StreamQualityPickerScreen(
            title = if (isWifiPicker) "On Wi-Fi" else "On Mobile Data",
            footerNote = if (isWifiPicker) {
                "Controls streaming bitrate while connected to Wi-Fi."
            } else {
                "Controls streaming bitrate while using Mobile Data."
            },
            selectedPreset = if (isWifiPicker) settings.wifiStreamingQuality else settings.cellularStreamingQuality,
            bottomContentPadding = bottomContentPadding,
            onSelect = { preset ->
                onUpdateSettings {
                    if (isWifiPicker) {
                        it.copy(
                            wifiStreamingQuality = preset,
                            ytStreamingQuality = preset.label
                        )
                    } else {
                        it.copy(cellularStreamingQuality = preset)
                    }
                }
            },
            onBack = { activeQualityTarget = null }
        )
        return
    }

    fun matches(vararg keywords: String): Boolean {
        if (q.isEmpty()) return true
        return keywords.any { it.lowercase().contains(q) }
    }

    // Precompute matching sections & rows cleanly so zero orphan dividers ever appear and empty search state works!
    val showAppMode = matches("app mode", "online", "local only", "offline", "streaming")
    val showAccountRow = matches(
        "account", "google", "youtube", "spotify", "integrations",
        "last.fm", "listenbrainz", "scrobble", "discord", "rich presence"
    )
    val showDesktopSyncRow = matches(
        "devices", "desktop", "windows", "pc", "connect", "qr", "scan", "sync", "handoff", "switch"
    )
    val showListenTogetherRow = matches("listen together", "room", "code", "share", "sync", "friends")

    val matchedPersonalizeShortcuts = remember(q) {
        if (q.isEmpty()) emptyList()
        else PersonalizeCategory.entries.filter { cat ->
            cat.title.lowercase().contains(q) ||
                cat.subtitle.lowercase().contains(q) ||
                cat.searchKeywords.any { it.contains(q) }
        }
    }
    val showPersonalizeHubRow = q.isEmpty() || matches(
        "personalize", "appearance", "customize", "theme", "color", "style", "player"
    )

    val audioRows = buildList<@Composable () -> Unit> {
        if (matches("audio", "sound", "eq", "equalizer", "pipeline", "dsp", "bass", "vocal", "treble")) {
            add {
                SettingsNavRow(
                    icon = Icons.Rounded.Equalizer,
                    title = "Sound & Equalizer",
                    subtitle = "10-band EQ, bass & vocal controls, and DSP presets",
                    trailingValue = when {
                        engine.bitPerfectEnabled -> "Bit-Perfect"
                        !engine.eqEnabled -> "Off"
                        else -> engine.activePreset
                    },
                    onClick = onOpenAudioEngine
                )
            }
        }
        if (matches("bit-perfect", "direct", "dac", "usb", "exclusive", "lhdc", "lhdcv5", "ldac", "bluetooth", "hi-res", "audio")) {
            add {
                SettingsSwitchRow(
                    icon = Icons.Rounded.Usb,
                    title = "Bit-Perfect / Direct Mode",
                    subtitle = if (engine.activeOutputDevice.supportsBitPerfect) {
                        val codecInfo = engine.activeOutputDevice.codecSpecLabel?.let { " ($it)" } ?: ""
                        "Bypass DSP for pure Hi-Res PCM to ${engine.activeOutputDevice.name}$codecInfo"
                    } else {
                        "Available with a USB-C DAC or Hi-Res Bluetooth (LHDCv5 / LDAC / aptX)"
                    },
                    badgeText = if (engine.bitPerfectEnabled) "IN USE" else null,
                    checked = engine.bitPerfectEnabled,
                    enabled = engine.activeOutputDevice.supportsBitPerfect,
                    onCheckedChange = onToggleBitPerfect
                )
            }
        }
        if (matches("gapless", "audio", "playback", "silence")) {
            add {
                SettingsSwitchRow(
                    icon = Icons.Rounded.AutoAwesome,
                    title = "Gapless Playback",
                    subtitle = "Zero silence between continuous album tracks",
                    checked = engine.gaplessPlayback,
                    onCheckedChange = onToggleGapless
                )
            }
        }
        if (matches("loudness", "normalization", "normalize", "volume", "level", "quiet", "loud", "replaygain", "audio")) {
            add {
                SettingsSwitchRow(
                    icon = Icons.Rounded.GraphicEq,
                    title = "Normalize Volume",
                    subtitle = if (engine.bitPerfectEnabled) {
                        "Paused while Bit-Perfect / Direct Mode is active"
                    } else {
                        "Keep local files (.mp3, .flac, .wav) and streams at a steady volume"
                    },
                    checked = engine.loudnessNormalization,
                    onCheckedChange = onToggleLoudness
                )
            }
        }
    }

    val libraryStreamRows = buildList<@Composable () -> Unit> {
        if (matches("wifi", "wi-fi", "streaming", "quality", "opus", "lossless")) {
            add {
                SettingsNavRow(
                    icon = Icons.Rounded.Wifi,
                    title = "Streaming on Wi-Fi",
                    badgeText = if (!settings.localOnlyMode && uiState.networkStatus.isOnWifi) "IN USE" else null,
                    trailingValue = settings.wifiStreamingQuality.label,
                    onClick = { activeQualityTarget = "WIFI" }
                )
            }
        }
        if (matches("data", "mobile", "cellular", "streaming", "quality", "opus", "lossless")) {
            add {
                SettingsNavRow(
                    icon = Icons.Rounded.SignalCellularAlt,
                    title = "Streaming on Mobile Data",
                    badgeText = if (!settings.localOnlyMode && uiState.networkStatus.isOnCellular) "IN USE" else null,
                    trailingValue = settings.cellularStreamingQuality.label,
                    onClick = { activeQualityTarget = "DATA" }
                )
            }
        }
        if (matches("download", "wifi", "wi-fi", "data", "mobile", "cellular", "network", "offline")) {
            add {
                SettingsNavRow(
                    icon = Icons.Rounded.Download,
                    title = "Download Network",
                    subtitle = settings.downloadNetworkPolicy.subtitle,
                    trailingValue = settings.downloadNetworkPolicy.label,
                    onClick = { activeQualityTarget = "DOWNLOAD_NETWORK" }
                )
            }
        }
        if (matches("download", "offline", "saved", "storage", "queue")) {
            val downloadedCount = uiState.downloadedTracks.size
            val activeDlCount = uiState.downloadProgress.size
            add {
                SettingsNavRow(
                    icon = Icons.Rounded.CloudDownload,
                    title = "Offline Downloads",
                    subtitle = when {
                        activeDlCount > 0 -> "Downloading $activeDlCount ${if (activeDlCount == 1) "song" else "songs"} to Music/Audra…"
                        downloadedCount > 0 -> "$downloadedCount ${if (downloadedCount == 1) "song" else "songs"} saved in Music/Audra"
                        else -> "Saved to Music/Audra on your phone"
                    },
                    badgeText = if (activeDlCount > 0) "ACTIVE" else null,
                    trailingValue = if (activeDlCount > 0) "$activeDlCount" else "$downloadedCount",
                    onClick = onOpenDownloads
                )
            }
        }
        if (matches("local", "library", "folder", "rescan", "scan", "storage", "flac", "mp3", "wav", "device", "files")) {
            add {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !uiState.isScanningLocal) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onRescanLibrary()
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = null,
                        tint = SettingsTextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Local Music Library",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                            color = SettingsTextPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = when {
                                uiState.isScanningLocal -> "Scanning device storage for audio files…"
                                uiState.localTrackCount > 0 -> "${uiState.localTrackCount} local songs · Tap to rescan folders"
                                else -> "Tap to scan FLAC, WAV, MP3 & AAC folders"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = SettingsLabelGray
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    if (uiState.isScanningLocal) {
                        CircularProgressIndicator(
                            color = SettingsTextPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Text(
                            text = "Rescan",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = LocalAudraPalette.current.primaryGlow
                        )
                    }
                }
            }
        }
    }

    val showAbout = matches(
        "about", "audra", "version", "patch", "changelog", "notes", "update",
        "eljan", "1nsayne", "developer", "github", "coffee", "kape", "donate", "support", "email"
    )

    val nothingMatched = q.isNotEmpty() &&
        !showAppMode &&
        !showAccountRow &&
        !showDesktopSyncRow &&
        !showListenTogetherRow &&
        !showPersonalizeHubRow &&
        matchedPersonalizeShortcuts.isEmpty() &&
        audioRows.isEmpty() &&
        libraryStreamRows.isEmpty() &&
        !showAbout

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SettingsBg)
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 8.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Unified Header: AudraBackButton + 32sp Bold Title + Bordered Search Bar
        item {
            Column(modifier = Modifier.padding(horizontal = 18.dp)) {
                AudraBackButton(onClick = onBack)

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.6).sp
                    ),
                    color = SettingsTextPrimary
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(SettingsCardBg)
                        .border(0.75.dp, SettingsCardBorder, RoundedCornerShape(14.dp))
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
                                text = "Search settings, tonearm, lyrics, EQ…",
                                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 14.5.sp),
                                color = SettingsLabelGray,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = SettingsTextPrimary,
                                fontSize = 15.sp
                            ),
                            cursorBrush = SolidColor(SettingsTextPrimary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    keyboardController?.hide()
                                    focusManager.clearFocus()
                                }
                            ),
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

        // Empty Search State
        if (nothingMatched) {
            item {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 32.dp)
                ) {
                    Text(
                        text = "No settings matching \"${searchQuery.trim()}\"",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = SettingsTextPrimary
                    )
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(SettingsCardBg)
                            .border(0.75.dp, SettingsCardBorder, CircleShape)
                            .clickable { searchQuery = "" }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "Clear search",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = SettingsTextPrimary
                        )
                    }
                }
            }
        }

        // 1. App Mode Card
        if (showAppMode) {
            item {
                Column(
                    modifier = Modifier
                        .padding(horizontal = 18.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(SettingsCardBg)
                        .border(0.75.dp, SettingsCardBorder, RoundedCornerShape(20.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = SettingsTextPrimary,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "App mode",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = SettingsTextPrimary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Choose between online streaming with local music, or local files only",
                                style = MaterialTheme.typography.bodySmall,
                                color = SettingsLabelGray
                            )
                        }
                    }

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
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onUpdateSettings { it.copy(localOnlyMode = false) }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        SegmentedModePill(
                            label = "Local only",
                            selected = settings.localOnlyMode,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onUpdateSettings { it.copy(localOnlyMode = true) }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 2. Account & Integrations + Devices & Desktop Sync + Listen Together
        if (showAccountRow || showDesktopSyncRow || showListenTogetherRow) {
            item {
                val accountSubtitle = when {
                    settings.ytMusicSignedIn && settings.ytAccount != null -> settings.ytAccount.name
                    settings.spotifyConnected && settings.spotifyAccount != null -> "Spotify • ${settings.spotifyAccount.name}"
                    settings.lastFmUsername != null || settings.listenBrainzUsername != null || settings.discordTokenConfigured -> "Integrations connected"
                    else -> "Not signed in"
                }
                val cloudAcct = settings.audraCloudAccount
                val connectPc = uiState.audraConnect.devices.firstOrNull()
                val desktopSubtitle = when {
                    cloudAcct != null && connectPc != null ->
                        "${cloudAcct.displayName} • Connected to ${connectPc.name}"
                    cloudAcct != null ->
                        "${cloudAcct.email} • Cloud sync & live PC playback active"
                    else ->
                        "Log in to sync Likes, Playlists & live playback across Phone & PC"
                }
                SettingsCardContainer {
                    if (showAccountRow) {
                        SettingsNavRow(
                            icon = Icons.Rounded.PersonOutline,
                            title = "Account & integrations",
                            subtitle = accountSubtitle,
                            onClick = onOpenAccountIntegrations
                        )
                    }
                    if (showAccountRow && (showDesktopSyncRow || showListenTogetherRow)) {
                        SettingsRowDivider()
                    }
                    if (showDesktopSyncRow) {
                        SettingsNavRow(
                            icon = Icons.Rounded.Devices,
                            title = "Audra Account & Devices",
                            subtitle = desktopSubtitle,
                            badgeText = when {
                                connectPc != null -> "LIVE"
                                cloudAcct != null -> "SYNCED"
                                else -> null
                            },
                            onClick = onOpenDesktopSync
                        )
                    }
                    if (showDesktopSyncRow && showListenTogetherRow) {
                        SettingsRowDivider()
                    }
                    if (showListenTogetherRow) {
                        SettingsNavRow(
                            icon = Icons.Rounded.Groups,
                            title = "Listen together",
                            subtitle = if (uiState.listenTogether.isActive) {
                                "Active room ${uiState.listenTogether.roomCode} • ${uiState.listenTogether.peers.size} listening"
                            } else {
                                "Share a code and play the same music, in time"
                            },
                            badgeText = if (uiState.listenTogether.isActive) "LIVE" else null,
                            onClick = onOpenListenTogether
                        )
                    }
                }
            }
        }

        // 3. PERSONALIZE (Clean entry to the 9-Category Hub + Direct Search Deep-Links!)
        if (showPersonalizeHubRow || matchedPersonalizeShortcuts.isNotEmpty()) {
            item {
                SettingsCardContainer(sectionLabel = "PERSONALIZE") {
                    val rows = buildList<@Composable () -> Unit> {
                        if (showPersonalizeHubRow) {
                            add {
                                SettingsNavRow(
                                    icon = Icons.Rounded.Palette,
                                    title = "Personalize",
                                    subtitle = "${settings.appThemeSurface.label} • ${settings.playerVisualStyle.label} • ${settings.playerLayoutMode.label}",
                                    onClick = { onOpenAppearance(null) }
                                )
                            }
                        }
                        matchedPersonalizeShortcuts.forEach { cat ->
                            add {
                                SettingsNavRow(
                                    icon = cat.icon,
                                    title = cat.title,
                                    subtitle = cat.subtitle,
                                    trailingValue = "Open",
                                    onClick = { onOpenAppearance(cat) }
                                )
                            }
                        }
                    }
                    rows.forEachIndexed { idx, row ->
                        row()
                        if (idx < rows.lastIndex) SettingsRowDivider()
                    }
                }
            }
        }

        // 4. PLAYBACK & AUDIO (Clean 4-row DSP & playback section — zero dangling dividers!)
        if (audioRows.isNotEmpty()) {
            item {
                SettingsCardContainer(sectionLabel = "PLAYBACK & AUDIO") {
                    audioRows.forEachIndexed { idx, row ->
                        row()
                        if (idx < audioRows.lastIndex) SettingsRowDivider()
                    }
                }
            }
        }

        // 5. STREAMING & LIBRARY (Streaming quality, download policy, offline downloads, local folder scan)
        if (libraryStreamRows.isNotEmpty()) {
            item {
                SettingsCardContainer(sectionLabel = "STREAMING & LIBRARY") {
                    libraryStreamRows.forEachIndexed { idx, row ->
                        row()
                        if (idx < libraryStreamRows.lastIndex) SettingsRowDivider()
                    }
                }
            }
        }

        // 6. ABOUT
        if (showAbout) {
            item {
                SettingsCardContainer(sectionLabel = "ABOUT") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenAbout)
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.audra_logo),
                            contentDescription = AudraAppInfo.APP_NAME,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "About ${AudraAppInfo.APP_NAME}",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = SettingsTextPrimary
                            )
                            val aboutSubtitle = remember {
                                val channel = BuildConfig.VERSION_CHANNEL.replaceFirstChar { it.uppercaseChar() }
                                val codename = BuildConfig.VERSION_CODENAME.takeIf { it.isNotBlank() }?.let { " \"$it\"" }.orEmpty()
                                "v${BuildConfig.VERSION_NAME}$codename • $channel"
                            }
                            Text(
                                text = aboutSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = SettingsLabelGray,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Open About",
                            tint = SettingsLabelGray,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StreamQualityPickerScreen(
    title: String,
    footerNote: String,
    selectedPreset: StreamQualityPreset,
    bottomContentPadding: Dp,
    onSelect: (StreamQualityPreset) -> Unit,
    onBack: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SettingsBg)
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 8.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 18.dp)) {
                AudraBackButton(onClick = onBack)
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.6).sp
                    ),
                    color = SettingsTextPrimary
                )
            }
        }

        item {
            SettingsCardContainer(sectionLabel = "AUDIO QUALITY") {
                StreamQualityPreset.entries.forEachIndexed { idx, preset ->
                    val selected = preset == selectedPreset
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(preset)
                            }
                            .padding(horizontal = 16.dp, vertical = 15.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 15.5.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = SettingsTextPrimary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = preset.subtitle,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 18.sp),
                                color = SettingsLabelGray
                            )
                        }
                        if (selected) {
                            Spacer(modifier = Modifier.width(12.dp))
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selected",
                                tint = LocalAudraPalette.current.primaryGlow,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    if (idx < StreamQualityPreset.entries.lastIndex) {
                        HorizontalDivider(color = SettingsDivider, thickness = 0.6.dp, modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }
            }
        }

        item {
            Text(
                text = footerNote,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                color = SettingsLabelGray,
                modifier = Modifier.padding(horizontal = 22.dp)
            )
        }
    }
}

@Composable
private fun DownloadNetworkPickerScreen(
    selectedPolicy: DownloadNetworkPolicy,
    bottomContentPadding: Dp,
    onSelect: (DownloadNetworkPolicy) -> Unit,
    onBack: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SettingsBg)
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 8.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 18.dp)) {
                AudraBackButton(onClick = onBack)
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Download Network",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.6).sp
                    ),
                    color = SettingsTextPrimary
                )
            }
        }

        item {
            SettingsCardContainer(sectionLabel = "ALLOWED NETWORKS") {
                DownloadNetworkPolicy.entries.forEachIndexed { idx, policy ->
                    val selected = policy == selectedPolicy
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(policy)
                            }
                            .padding(horizontal = 16.dp, vertical = 15.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = policy.label,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 15.5.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = SettingsTextPrimary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = policy.subtitle,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 18.sp),
                                color = SettingsLabelGray
                            )
                        }
                        if (selected) {
                            Spacer(modifier = Modifier.width(12.dp))
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selected",
                                tint = LocalAudraPalette.current.primaryGlow,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    if (idx < DownloadNetworkPolicy.entries.lastIndex) {
                        HorizontalDivider(color = SettingsDivider, thickness = 0.6.dp, modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }
            }
        }

        item {
            Text(
                text = "Active downloads pause automatically when your connection doesn't match and resume with saved progress when eligible.",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 18.sp),
                color = SettingsLabelGray,
                modifier = Modifier.padding(horizontal = 22.dp)
            )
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
            color = if (selected) SettingsPillActiveText else SettingsLabelGray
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
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.85.sp
                ),
                color = SettingsLabelGray,
                modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(SettingsCardBg)
                .border(0.75.dp, SettingsCardBorder, RoundedCornerShape(20.dp))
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
            tint = SettingsTextPrimary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                    color = SettingsTextPrimary,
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
    val haptic = LocalHapticFeedback.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onRowClick != null) Modifier.clickable(onClick = onRowClick)
                else Modifier.clickable(enabled = enabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCheckedChange(!checked)
                }
            )
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) SettingsTextPrimary else SettingsLabelGray,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                    color = if (enabled) SettingsTextPrimary else SettingsLabelGray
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
            .background(LocalAudraPalette.current.elevatedBg)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.5.sp
            ),
            color = SettingsTextPrimary.copy(alpha = 0.78f)
        )
    }
}

@Composable
internal fun AudraIosSwitch(
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    val isLight = LocalAudraPalette.current.isLight
    val haptic = LocalHapticFeedback.current
    val disabledTrack = if (isLight) Color(0xFFE5E5EA) else Color(0xFF28282C)
    val disabledThumb = if (isLight) Color(0xFFB5B5BE) else Color(0xFF74747A)

    val trackColor by animateColorAsState(
        targetValue = when {
            !enabled -> disabledTrack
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
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCheckedChange(!checked)
            }
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(26.dp)
                .clip(CircleShape)
                .background(if (enabled) Color.White else disabledThumb)
        )
    }
}
