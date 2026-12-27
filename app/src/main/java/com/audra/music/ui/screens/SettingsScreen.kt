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
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.Wifi
import coil3.compose.AsyncImage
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
import com.audra.music.ui.theme.AudraStrings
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
    onOpenListenTogether: () -> Unit,
    onUpdateSettings: ((SettingsState) -> SettingsState) -> Unit,
    onOpenAppearance: (PersonalizeCategory?) -> Unit = {},
    onOpenEditProfile: () -> Unit = {},
    onOpenSubPage: (SettingsSubPage) -> Unit = {},
    onOpenAbout: () -> Unit = {}
) {
    val settings = uiState.settings
    val engine = uiState.audioEngine
    val lang = settings.extended.appLanguage
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val haptic = LocalHapticFeedback.current
    var searchQuery by remember { mutableStateOf("") }
    var activeQualityTarget by remember { mutableStateOf<String?>(null) } // "WIFI", "DATA"
    val q = searchQuery.trim().lowercase()

    BackHandler(enabled = activeQualityTarget != null) {
        activeQualityTarget = null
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
        "account", "profile", "edit profile", "avatar", "photo", "name", "google", "youtube", "spotify",
        "integrations", "devices", "desktop", "pc", "sync", "last.fm", "listenbrainz", "scrobble", "discord", "rich presence"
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

    val streamingQuickRows = buildList<@Composable () -> Unit> {
        if (matches("wifi", "wi-fi", "streaming", "quality", "opus", "lossless")) {
            add {
                SettingsNavRow(
                    icon = Icons.Rounded.Wifi,
                    title = "On Wi-Fi",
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
                    title = "On mobile data",
                    badgeText = if (!settings.localOnlyMode && uiState.networkStatus.isOnCellular) "IN USE" else null,
                    trailingValue = settings.cellularStreamingQuality.label,
                    onClick = { activeQualityTarget = "DATA" }
                )
            }
        }
        if (matches("lossless", "flac", "hi-res", "hires", "opus", "navidrome", "subsonic", "jellyfin", "tidal", "pc", "archive", "radio", "streaming", "download", "quality", "fallback")) {
            val extLoss = settings.extended
            val connectedAccounts = buildList {
                if (extLoss.pcLosslessEnabled && extLoss.pcLosslessUrl.isNotBlank()) add("PC FLAC")
                if (extLoss.jellyfinEnabled && extLoss.jellyfinAccessToken.isNotBlank()) add("Jellyfin")
                if (extLoss.tidalAccessToken.isNotBlank()) add("TIDAL")
                if (extLoss.subsonicEnabled && extLoss.subsonicServerUrl.isNotBlank()) add("Navidrome")
            }
            add {
                SettingsNavRow(
                    icon = Icons.Rounded.GraphicEq,
                    title = "Lossless sources & quality",
                    subtitle = when {
                        !extLoss.losslessAudioEnabled -> "Off · Using standard compressed streams"
                        connectedAccounts.isNotEmpty() ->
                            "Connected: ${connectedAccounts.joinToString(" · ")}"
                        else -> "Connect existing accounts (PC FLAC, Jellyfin, TIDAL, Navidrome)"
                    },
                    badgeText = if (extLoss.losslessAudioEnabled) "FLAC" else null,
                    onClick = { onOpenSubPage(SettingsSubPage.LOSSLESS) }
                )
            }
        }
    }

    val categoryRows = buildList<@Composable () -> Unit> {
        if (matches("download", "offline", "quality", "wi-fi", "wifi", "template", "playlist", "liked", "saved")) {
            val dlCount = uiState.downloadedTracks.size
            val activeDlCount = uiState.downloadProgress.size
            add {
                SettingsNavRow(
                    icon = Icons.Rounded.CloudDownload,
                    title = AudraStrings.tr(lang, "downloads"),
                    subtitle = when {
                        activeDlCount > 0 -> "Downloading $activeDlCount songs • ${settings.extended.downloadQuality}"
                        dlCount > 0 -> "$dlCount saved • ${settings.extended.downloadQuality} • ${settings.downloadNetworkPolicy.label}"
                        else -> "${settings.extended.downloadQuality} • ${settings.downloadNetworkPolicy.label}"
                    },
                    badgeText = if (activeDlCount > 0) "ACTIVE" else null,
                    onClick = { onOpenSubPage(SettingsSubPage.DOWNLOADS) }
                )
            }
        }
        if (matches("playback", "audio", "sound", "eq", "equalizer", "bit-perfect", "direct", "dac", "loudness", "normalize", "replaygain", "shuffle", "crossfade", "fade", "automix", "skip silence", "spatial", "gapless")) {
            add {
                SettingsNavRow(
                    icon = Icons.Rounded.PlayCircleOutline,
                    title = AudraStrings.tr(lang, "playback"),
                    subtitle = buildList {
                        if (engine.bitPerfectEnabled) add("Bit-Perfect")
                        if (engine.loudnessNormalization) add("Normalized")
                        if (engine.crossfadeSeconds > 0) add("Crossfade ${engine.crossfadeSeconds}s")
                        add(if (engine.eqEnabled) "EQ: ${engine.activePreset}" else "EQ Off")
                    }.joinToString(" • "),
                    onClick = { onOpenSubPage(SettingsSubPage.PLAYBACK) }
                )
            }
        }
        if (matches("content", "preferences", "music-only", "video", "videos", "thumbnail", "square", "home")) {
            add {
                SettingsNavRow(
                    icon = Icons.Rounded.VideocamOff,
                    title = AudraStrings.tr(lang, "content"),
                    subtitle = if (settings.extended.preferMusicOnly) "Prefer music-only audio" else "Show music videos & audio",
                    onClick = { onOpenSubPage(SettingsSubPage.CONTENT) }
                )
            }
        }
        if (q.isEmpty() || matches("appearance", "personalize", "customize", "theme", "color", "accent", "style", "player", "tonearm", "lyrics", "visualizer", "blur", "romanize", "home")) {
            add {
                SettingsNavRow(
                    icon = Icons.Rounded.Palette,
                    title = AudraStrings.tr(lang, "appearance"),
                    subtitle = "${settings.appThemeSurface.label} • ${settings.playerVisualStyle.label} • ${settings.playerLayoutMode.label}",
                    onClick = { onOpenAppearance(null) }
                )
            }
        }
        if (matches("performance", "refresh", "fps", "hz", "animation", "speed", "battery")) {
            add {
                SettingsNavRow(
                    icon = Icons.Rounded.Speed,
                    title = AudraStrings.tr(lang, "performance"),
                    subtitle = if (settings.extended.highPerformanceMode) "High performance mode enabled" else "Balanced animations & battery",
                    onClick = { onOpenSubPage(SettingsSubPage.PERFORMANCE) }
                )
            }
        }
        if (matches("local", "library", "folder", "rescan", "scan", "flac", "mp3", "wav", "nomedia", "short", "fast scroll", "alphabet")) {
            add {
                SettingsNavRow(
                    icon = Icons.Rounded.LibraryMusic,
                    title = AudraStrings.tr(lang, "localMusic"),
                    subtitle = when {
                        uiState.isScanningLocal -> "Scanning device storage…"
                        uiState.localTrackCount > 0 -> "${uiState.localTrackCount} local songs • ${settings.extended.localMusicLayout.label}"
                        else -> "Scan folders, layout & audio filters"
                    },
                    onClick = { onOpenSubPage(SettingsSubPage.LOCAL_MUSIC) }
                )
            }
        }
        if (matches("storage", "cache", "clear", "song cache", "image cache", "mb", "gb", "space", "disk")) {
            add {
                SettingsNavRow(
                    icon = Icons.Rounded.Storage,
                    title = AudraStrings.tr(lang, "storage"),
                    subtitle = "Song cache limit ${settings.extended.songCacheLimitMb} MB • Clear caches",
                    onClick = { onOpenSubPage(SettingsSubPage.STORAGE) }
                )
            }
        }
        if (matches("data", "your data", "recap", "replay", "genre", "export", "import", "backup", "json", "reset", "stats", "history")) {
            add {
                SettingsNavRow(
                    icon = Icons.Rounded.Inventory2,
                    title = AudraStrings.tr(lang, "yourData"),
                    subtitle = "Audra Recap, JSON export/import & stats",
                    onClick = { onOpenSubPage(SettingsSubPage.YOUR_DATA) }
                )
            }
        }
        if (matches("misc", "miscellaneous", "swipe", "repeat", "session", "recents", "status bar", "queue history", "hide song status", "total duration", "nerds", "stats for nerds")) {
            add {
                SettingsNavRow(
                    icon = Icons.Rounded.MoreHoriz,
                    title = AudraStrings.tr(lang, "misc"),
                    subtitle = "Swipe actions, status bar, queue history & nerds stats",
                    onClick = { onOpenSubPage(SettingsSubPage.MISC) }
                )
            }
        }
        if (matches("diagnostics", "diagnostic", "log", "bug", "debug", "report", "share")) {
            add {
                SettingsNavRow(
                    icon = Icons.Rounded.Memory,
                    title = AudraStrings.tr(lang, "diagnostics"),
                    subtitle = "Export privacy-safe audio & sync log",
                    onClick = { onOpenSubPage(SettingsSubPage.DIAGNOSTICS) }
                )
            }
        }
        if (matches("language", "english", "filipino", "español", "locale", "translate")) {
            add {
                SettingsNavRow(
                    icon = Icons.Rounded.Language,
                    title = AudraStrings.tr(lang, "language"),
                    trailingValue = settings.extended.appLanguage,
                    onClick = { onOpenSubPage(SettingsSubPage.LANGUAGE) }
                )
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
        !showListenTogetherRow &&
        streamingQuickRows.isEmpty() &&
        categoryRows.isEmpty() &&
        matchedPersonalizeShortcuts.isEmpty() &&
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
                    text = AudraStrings.tr(lang, "settings"),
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
                                text = AudraStrings.tr(lang, "searchSettings"),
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

        // 2. Account & Integrations (+ Edit Profile when signed in) + Listen Together
        if (showAccountRow || showListenTogetherRow) {
            item {
                val cloudAcct = settings.audraCloudAccount
                val connectPc = uiState.audraConnect.devices.firstOrNull()
                val accountSubtitle = when {
                    cloudAcct != null && connectPc != null ->
                        "${cloudAcct.email} • Connected to ${connectPc.name}"
                    cloudAcct != null ->
                        "${cloudAcct.email} • Auto-syncing with Audra Desktop"
                    settings.ytMusicSignedIn && settings.ytAccount != null -> settings.ytAccount.name
                    settings.spotifyConnected && settings.spotifyAccount != null -> "Spotify • ${settings.spotifyAccount.name}"
                    settings.lastFmUsername != null || settings.listenBrainzUsername != null || settings.discordTokenConfigured -> "Integrations connected"
                    else -> "Sign in with Google to sync Phone & PC"
                }
                SettingsCardContainer {
                    if (showAccountRow) {
                        if (cloudAcct != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onOpenAccountIntegrations)
                                    .padding(horizontal = 16.dp, vertical = 14.dp)
                            ) {
                                val primaryAccent = LocalAudraPalette.current.primaryGlow
                                val badgeBg = runCatching {
                                    Color(android.graphics.Color.parseColor(cloudAcct.avatarColor))
                                }.getOrDefault(primaryAccent)
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(badgeBg)
                                ) {
                                    if (!cloudAcct.avatarUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = cloudAcct.avatarUrl,
                                            contentDescription = cloudAcct.displayName,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Text(
                                            text = cloudAcct.displayName.take(1).uppercase(),
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black),
                                            color = Color.Black
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = cloudAcct.displayName,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = SettingsTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = accountSubtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SettingsLabelGray,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(LocalAudraPalette.current.chipBg)
                                        .border(0.75.dp, SettingsCardBorder, CircleShape)
                                        .clickable(onClick = onOpenEditProfile)
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Edit profile",
                                        tint = SettingsTextPrimary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "Edit",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = SettingsTextPrimary
                                    )
                                }
                            }
                        } else {
                            SettingsNavRow(
                                icon = Icons.Rounded.PersonOutline,
                                title = "Account & integrations",
                                subtitle = accountSubtitle,
                                onClick = onOpenAccountIntegrations
                            )
                        }
                    }
                    if (showAccountRow && showListenTogetherRow) {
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

        // 3. STREAMING QUALITY QUICK ROWS (On Wi-Fi / On Mobile Data)
        if (streamingQuickRows.isNotEmpty()) {
            item {
                SettingsCardContainer(sectionLabel = "AUDIO QUALITY") {
                    streamingQuickRows.forEachIndexed { idx, row ->
                        row()
                        if (idx < streamingQuickRows.lastIndex) SettingsRowDivider()
                    }
                }
            }
        }

        // 4. ALL SETTINGS CATEGORIES (Downloads, Playback, Content, Appearance, Performance, Local Music, Storage, Your Data, Misc, Diagnostics, Language)
        if (categoryRows.isNotEmpty()) {
            item {
                SettingsCardContainer(sectionLabel = "PREFERENCES") {
                    categoryRows.forEachIndexed { idx, row ->
                        row()
                        if (idx < categoryRows.lastIndex) SettingsRowDivider()
                    }
                }
            }
        }

        // 5. DIRECT APPEARANCE SEARCH DEEP-LINKS (only visible while searching specific appearance sub-items)
        if (matchedPersonalizeShortcuts.isNotEmpty()) {
            item {
                SettingsCardContainer(sectionLabel = "APPEARANCE MATCHES") {
                    matchedPersonalizeShortcuts.forEachIndexed { idx, cat ->
                        SettingsNavRow(
                            icon = cat.icon,
                            title = cat.title,
                            subtitle = cat.subtitle,
                            trailingValue = "Open",
                            onClick = { onOpenAppearance(cat) }
                        )
                        if (idx < matchedPersonalizeShortcuts.lastIndex) SettingsRowDivider()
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
internal fun DownloadNetworkPickerScreen(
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
