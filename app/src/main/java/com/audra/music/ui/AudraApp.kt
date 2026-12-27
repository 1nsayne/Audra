package com.audra.music.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.audra.music.data.history.RecapPeriod
import com.audra.music.data.model.AppThemeSurface
import com.audra.music.data.model.DownloadNetworkPolicy
import com.audra.music.data.model.KeepScreenOnMode
import com.audra.music.data.model.LibraryCategoryTab
import com.audra.music.data.model.MusicCollection
import com.audra.music.data.model.NavBarStyle
import com.audra.music.data.model.Track
import com.audra.music.data.network.NetworkConnectionState
import com.audra.music.ui.components.AppUpdateDialog
import com.audra.music.ui.components.AudraLaunchOverlay
import com.audra.music.ui.components.ConnectionStatusBanner
import com.audra.music.ui.components.FloatingMiniPlayer
import com.audra.music.ui.components.MinimizedUpdatePill
import com.audra.music.ui.screens.AboutScreen
import com.audra.music.ui.screens.AccountIntegrationsScreen
import com.audra.music.ui.screens.AppearanceScreen
import com.audra.music.ui.screens.ArtistPickerBottomSheet
import com.audra.music.ui.screens.ArtistScreen
import com.audra.music.ui.screens.AudioEngineBottomSheet
import com.audra.music.ui.screens.AudioOutputSheet
import com.audra.music.ui.screens.splitArtistCredits
import com.audra.music.ui.screens.CollectionDetailScreen
import com.audra.music.ui.screens.CreateOrRenamePlaylistDialog
import com.audra.music.ui.screens.CustomizeHomeSheet
import com.audra.music.ui.screens.DeletePlaylistConfirmDialog
import com.audra.music.ui.screens.DiscordRpcConnectDialog
import com.audra.music.ui.screens.DiscordSettingsScreen
import com.audra.music.ui.screens.DownloadNetworkPickerScreen
import com.audra.music.ui.screens.DownloadPermissionDialog
import com.audra.music.ui.screens.DownloadsScreen
import com.audra.music.ui.screens.EditProfileDialog
import com.audra.music.ui.screens.ExploreScreen
import com.audra.music.ui.screens.HistoryScreen
import com.audra.music.ui.screens.HomeScreen
import com.audra.music.ui.screens.LastFmConnectDialog
import com.audra.music.ui.screens.LibraryScreen
import com.audra.music.ui.screens.LocalOfflineHomeScreen
import com.audra.music.ui.screens.ListenBrainzConnectDialog
import com.audra.music.ui.screens.ListenTogetherScreen
import com.audra.music.ui.screens.MoodCategoryDetailScreen
import com.audra.music.ui.screens.MoodsAndGenresScreen
import com.audra.music.ui.screens.NowPlayingScreen
import com.audra.music.ui.screens.PatchNotesScreen
import com.audra.music.ui.screens.QueueBottomSheet
import com.audra.music.ui.screens.RecapScreen
import com.audra.music.ui.screens.SearchScreen
import com.audra.music.ui.screens.SettingsScreen
import com.audra.music.ui.screens.SettingsSubPage
import com.audra.music.ui.screens.SettingsSubPageHost
import com.audra.music.ui.screens.SleepTimerSheet
import com.audra.music.ui.screens.SpotifyImportPlaylistDialog
import com.audra.music.ui.screens.SpotifySettingsScreen
import com.audra.music.ui.screens.TrackActionsAndPlaylistSheet
import com.audra.music.ui.screens.YouTubeLoginScreen
import com.audra.music.ui.state.AudraViewModel
import com.audra.music.ui.theme.AudraAccentRose
import com.audra.music.ui.theme.AudraAccentViolet
import com.audra.music.ui.theme.AudraDynamicPalette
import com.audra.music.ui.theme.AudraGlassBorder
import com.audra.music.ui.theme.AudraObsidian
import com.audra.music.ui.theme.AudraPitchBlack
import com.audra.music.ui.theme.AudraSurfaceElevated
import com.audra.music.ui.theme.AudraTextPrimary
import com.audra.music.ui.theme.AudraTextSecondary
import com.audra.music.ui.theme.AudraTheme
import com.audra.music.ui.theme.AudraStrings
import com.audra.music.ui.theme.LocalAudraLayout
import com.audra.music.ui.theme.LocalAudraPalette

private enum class AudraTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    EXPLORE("Explore", Icons.Rounded.Explore),
    LIBRARY("Library", Icons.Rounded.LibraryMusic)
}

@Composable
fun AudraApp(
    viewModel: AudraViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var showLaunchSplash by rememberSaveable { mutableStateOf(true) }
    val isHomeContentReady = uiState.isInitialPrefsLoaded && (
        uiState.homeQuickPicks.isNotEmpty() ||
            uiState.exploreTracks.isNotEmpty() ||
            uiState.tracks.isNotEmpty() ||
            uiState.settings.localOnlyMode ||
            (!uiState.isLoadingExplore && !uiState.isSyncingYtAccount)
        )
    val latestHomeContentReady by rememberUpdatedState(isHomeContentReady)
    LaunchedEffect(showLaunchSplash) {
        if (!showLaunchSplash) return@LaunchedEffect
        val minDisplayMs = 950L
        val maxDisplayMs = 2_400L
        val startMs = System.currentTimeMillis()
        delay(minDisplayMs)
        while (!latestHomeContentReady && (System.currentTimeMillis() - startMs) < maxDisplayMs) {
            delay(80L)
        }
        delay(160L)
        showLaunchSplash = false
    }

    var activeTab by remember { mutableStateOf(AudraTab.HOME) }
    LaunchedEffect(uiState.isOfflineExperience) {
        if (uiState.isOfflineExperience && activeTab == AudraTab.EXPLORE) {
            activeTab = AudraTab.HOME
        }
    }
    var showSearch by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    var showRecap by remember { mutableStateOf(false) }
    var recapInitialPeriod by remember { mutableStateOf(RecapPeriod.ALL_TIME) }
    var showCustomizeHome by remember { mutableStateOf(false) }
    var showMoodsAndGenres by remember { mutableStateOf(false) }
    var activeCollection by remember { mutableStateOf<MusicCollection?>(null) }
    var showSettings by remember { mutableStateOf(false) }
    var activeSettingsSubPage by remember { mutableStateOf<SettingsSubPage?>(null) }
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showDownloadNetworkPicker by remember { mutableStateOf(false) }
    var showDownloads by remember { mutableStateOf(false) }
    var showAppearance by remember { mutableStateOf(false) }
    var appearanceInitialCategory by remember { mutableStateOf<com.audra.music.ui.screens.PersonalizeCategory?>(null) }
    var showAbout by remember { mutableStateOf(false) }
    var showPatchNotes by remember { mutableStateOf(false) }
    var showAccountIntegrations by remember { mutableStateOf(false) }
    var showDiscordSettings by remember { mutableStateOf(false) }
    var showSpotifySettings by remember { mutableStateOf(false) }
    var showListenTogether by remember { mutableStateOf(false) }
    var showYouTubeLogin by remember { mutableStateOf(false) }
    var showSpotifyImportDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current

    // Modal Bottom Sheets & Playlist Dialogs
    var showAudioEngineSheet by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var queueSheetInitialTab by remember { mutableStateOf(0) }
    var showOutputSheet by remember { mutableStateOf(false) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var actionSheetTrack by remember { mutableStateOf<Track?>(null) }
    var actionSheetQueueRemoval by remember { mutableStateOf<(() -> Unit)?>(null) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var initialTrackForNewPlaylist by remember { mutableStateOf<Track?>(null) }
    var playlistToRename by remember { mutableStateOf<MusicCollection?>(null) }
    var playlistToDelete by remember { mutableStateOf<MusicCollection?>(null) }
    var showLastFmDialog by remember { mutableStateOf(false) }
    var showListenBrainzDialog by remember { mutableStateOf(false) }
    var showDiscordRpcDialog by remember { mutableStateOf(false) }
    var artistPickerState by remember { mutableStateOf<Pair<List<String>, String?>?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    val requiredPermissions = remember {
        buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.READ_MEDIA_AUDIO)
                add(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                add(Manifest.permission.READ_EXTERNAL_STORAGE)
                if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
                    add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                }
            }
        }.toTypedArray()
    }

    val bluetoothPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.refreshAudioOutputs()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val audioGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            results[Manifest.permission.READ_MEDIA_AUDIO] == true
        } else if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
            results[Manifest.permission.READ_EXTERNAL_STORAGE] == true &&
                results[Manifest.permission.WRITE_EXTERNAL_STORAGE] == true
        } else {
            results[Manifest.permission.READ_EXTERNAL_STORAGE] == true
        }
        viewModel.onAudioPermissionResult(audioGranted)
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissSnackbar()
        }
    }

    // System back button hierarchy
    BackHandler(
        enabled = showYouTubeLogin ||
            uiState.isNowPlayingExpanded || showDiscordSettings || showSpotifySettings ||
            showListenTogether || showAccountIntegrations || showDownloads || showAppearance ||
            showDownloadNetworkPicker || activeSettingsSubPage != null || showPatchNotes ||
            showAbout || showSettings || showSearch || showHistory || showRecap || activeCollection != null ||
            uiState.activeArtistProfile != null ||
            uiState.activeMoodCategory != null || showMoodsAndGenres ||
            (activeTab == AudraTab.HOME && uiState.selectedHomeMood != null)
    ) {
        when {
            showYouTubeLogin -> showYouTubeLogin = false
            uiState.isNowPlayingExpanded && uiState.showLyricsInPlayer -> viewModel.toggleLyricsView()
            uiState.isNowPlayingExpanded -> viewModel.setNowPlayingExpanded(false)
            showDiscordSettings -> showDiscordSettings = false
            showSpotifySettings -> showSpotifySettings = false
            showListenTogether -> showListenTogether = false
            showAccountIntegrations -> showAccountIntegrations = false
            showDownloads -> showDownloads = false
            showAppearance -> showAppearance = false
            showDownloadNetworkPicker -> showDownloadNetworkPicker = false
            activeSettingsSubPage != null -> activeSettingsSubPage = null
            showPatchNotes -> showPatchNotes = false
            showAbout -> showAbout = false
            showSettings -> showSettings = false
            activeCollection != null -> activeCollection = null
            uiState.activeArtistProfile != null -> viewModel.closeArtist()
            showSearch -> showSearch = false
            showHistory -> showHistory = false
            showRecap -> showRecap = false
            uiState.activeMoodCategory != null -> viewModel.closeMoodGenreCategory()
            showMoodsAndGenres -> showMoodsAndGenres = false
            activeTab == AudraTab.HOME && uiState.selectedHomeMood != null -> viewModel.selectHomeMood(null)
        }
    }

    // Dynamic Artwork & Custom Appearance Palette (System, Light, Dark, AMOLED)
    val systemInDark = isSystemInDarkTheme()
    val themeSurface = uiState.settings.appThemeSurface
    val isLightTheme = themeSurface.isLightTheme(systemInDark)
    val baseBgColor = themeSurface.baseColor(systemInDark)
    val surfaceBgColor = themeSurface.surfaceColor(systemInDark)
    val elevatedBgColor = themeSurface.elevatedColor(systemInDark)

    val resolvedAccent = uiState.settings.appAccentStyle.resolveColor(uiState.settings.customAccentArgb)
    val accentTarget = resolvedAccent
        ?: if (uiState.settings.dynamicArtworkTheme) uiState.currentTrack.artwork.primaryColor else AudraAccentRose
    val animatedPrimary by animateColorAsState(
        targetValue = accentTarget,
        animationSpec = tween(600),
        label = "themePrimary"
    )
    val animatedSecondary by animateColorAsState(
        targetValue = if (resolvedAccent != null) {
            accentTarget
        } else if (uiState.settings.dynamicArtworkTheme) {
            uiState.currentTrack.artwork.secondaryColor
        } else AudraAccentViolet,
        animationSpec = tween(600),
        label = "themeSecondary"
    )

    val palette = AudraDynamicPalette(
        primaryGlow = animatedPrimary,
        secondaryGlow = animatedSecondary,
        deepTint = animatedSecondary.copy(alpha = if (isLightTheme) 0.14f else 0.28f),
        amoledPureBlack = !isLightTheme && themeSurface == AppThemeSurface.AMOLED,
        isLight = isLightTheme,
        baseBg = baseBgColor,
        surfaceBg = surfaceBgColor,
        elevatedBg = elevatedBgColor,
        textPrimary = if (isLightTheme) Color(0xFF111114) else Color(0xFFF6F7FB),
        textSecondary = if (isLightTheme) Color(0xFF63636A) else Color(0xFF9A9AA2),
        dividerColor = if (isLightTheme) Color(0xFFE3E3E8) else Color(0xFF26262A),
        chipBg = if (isLightTheme) Color(0xFFE6E6EC) else Color(0xFF1F1F24),
        borderColor = if (isLightTheme) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.12f)
    )

    // Keep Screen On (Off / Now Playing / Always) + System Bar Light/Dark Contrast
    val hostView = LocalView.current
    val shouldKeepScreenOn = when (uiState.settings.keepScreenOnMode) {
        KeepScreenOnMode.OFF -> false
        KeepScreenOnMode.NOW_PLAYING -> uiState.isNowPlayingExpanded
        KeepScreenOnMode.ALWAYS -> true
    }
    DisposableEffect(hostView, shouldKeepScreenOn) {
        hostView.keepScreenOn = shouldKeepScreenOn
        onDispose { hostView.keepScreenOn = false }
    }
    val useLightSystemBars = isLightTheme && !showYouTubeLogin
    val hideStatusBarNow = uiState.isNowPlayingExpanded && uiState.settings.extended.hideStatusBarInPlayer
    val highPerf = uiState.settings.extended.highPerformanceMode
    SideEffect {
        val window = (hostView.context as? Activity)?.window ?: return@SideEffect
        val insets = WindowInsetsControllerCompat(window, hostView)
        insets.isAppearanceLightStatusBars = useLightSystemBars
        insets.isAppearanceLightNavigationBars = useLightSystemBars
        if (hideStatusBarNow) {
            insets.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insets.hide(WindowInsetsCompat.Type.statusBars())
        } else {
            insets.show(WindowInsetsCompat.Type.statusBars())
        }
        val attrs = window.attributes
        val desiredHz = if (highPerf) 120f else 0f
        if (attrs.preferredRefreshRate != desiredHz) {
            attrs.preferredRefreshRate = desiredHz
            window.attributes = attrs
        }
    }

    AudraTheme(
        dynamicPalette = palette,
        fontStyle = uiState.settings.appFontStyle,
        uiDensity = uiState.settings.uiDensity
    ) {
        val layout = LocalAudraLayout.current
        val baseBg = baseBgColor
        // Space reserved at bottom of scrolling lists for Floating MiniPlayer + Glass Bottom Bar
        val bottomListInset = if (uiState.hasActiveTrack) 186.dp else 112.dp
        val openSingleArtist: (String, String?, String?) -> Unit = { name, browseId, artUrl ->
            activeCollection = null
            showSearch = false
            showHistory = false
            showDownloadNetworkPicker = false
            activeSettingsSubPage = null
            showSettings = false
            viewModel.openArtist(artistName = name, browseId = browseId, fallbackArtworkUrl = artUrl)
        }
        val openArtistCredits: (String, String?) -> Unit = { rawArtist, artUrl ->
            val credits = splitArtistCredits(rawArtist)
            when {
                credits.size == 1 -> openSingleArtist(credits.first(), null, artUrl)
                credits.size > 1 -> artistPickerState = credits to artUrl
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(baseBg)
        ) {
            val openCollectionAction: (MusicCollection) -> Unit = { col ->
                activeCollection = col
                viewModel.loadCollectionTracksIfNeeded(col)
            }

            // Preserve last non-null detail payloads briefly so exit crossfades never dereference null
            var lastCollection by remember { mutableStateOf(activeCollection) }
            if (activeCollection != null) lastCollection = activeCollection
            var lastArtistProfile by remember { mutableStateOf(uiState.activeArtistProfile) }
            if (uiState.activeArtistProfile != null) lastArtistProfile = uiState.activeArtistProfile
            var lastMoodCategory by remember { mutableStateOf(uiState.activeMoodCategory) }
            if (uiState.activeMoodCategory != null) lastMoodCategory = uiState.activeMoodCategory

            val routeKey = when {
                showDiscordSettings -> "discord"
                showSpotifySettings -> "spotify"
                showListenTogether -> "listen"
                showAccountIntegrations -> "account"
                showDownloads -> "downloads"
                showAppearance -> "appearance"
                showDownloadNetworkPicker -> "downloadNetwork"
                activeSettingsSubPage != null -> "settingsSub:${activeSettingsSubPage!!.name}"
                showPatchNotes -> "patch"
                showAbout -> "about"
                showSettings -> "settings"
                activeCollection != null -> "collection:${activeCollection!!.id}"
                uiState.activeArtistProfile != null -> "artist:${uiState.activeArtistProfile!!.browseId ?: uiState.activeArtistProfile!!.name}"
                showSearch -> "search"
                uiState.activeMoodCategory != null -> "moodCat:${uiState.activeMoodCategory!!.params}"
                showMoodsAndGenres -> "moods"
                activeTab == AudraTab.LIBRARY && showHistory -> "library:history"
                activeTab == AudraTab.HOME && uiState.isOfflineExperience -> "tab:HOME_OFFLINE"
                else -> "tab:${activeTab.name}"
            }

            // Primary Screen Content (centered with max-width on foldables & tablets)
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .then(
                        if (layout.contentMaxWidth != Dp.Unspecified) {
                            Modifier.widthIn(max = layout.contentMaxWidth)
                        } else Modifier
                    )
                    .fillMaxSize()
            ) {
            AnimatedContent(
                targetState = routeKey,
                transitionSpec = {
                    if (uiState.settings.pageTransitionsEnabled) {
                        (fadeIn(animationSpec = tween(190)) + slideInVertically(animationSpec = tween(200)) { it / 28 }) togetherWith
                            fadeOut(animationSpec = tween(130))
                    } else {
                        fadeIn(animationSpec = tween(0)) togetherWith fadeOut(animationSpec = tween(0))
                    }
                },
                label = "audraScreenRouter"
            ) { targetRoute ->
            when {
                targetRoute == "discord" -> {
                    DiscordSettingsScreen(
                        uiState = uiState,
                        bottomContentPadding = bottomListInset,
                        onBack = { showDiscordSettings = false },
                        onSignInDiscord = {
                            viewModel.startDiscordAppSignIn { authUrl ->
                                openExternalLink(context, authUrl, preferPackage = "com.discord")
                            }
                        },
                        onReopenDiscordAuthUrl = { authUrl ->
                            openExternalLink(context, authUrl, preferPackage = "com.discord")
                        },
                        onCancelDiscordAuth = viewModel::cancelDiscordAppSignIn,
                        onEnterToken = { showDiscordRpcDialog = true },
                        onDisconnectDiscord = viewModel::disconnectDiscordRpc,
                        onToggleEnabled = viewModel::toggleDiscordRpcEnabled,
                        onToggleLeadWithSong = { viewModel.updateDiscordOptions(leadWithSong = it) },
                        onToggleShowQuality = { viewModel.updateDiscordOptions(showAudioQuality = it) },
                        onToggleShowTimestamps = { viewModel.updateDiscordOptions(showTimestamps = it) }
                    )
                }

                targetRoute == "spotify" -> {
                    SpotifySettingsScreen(
                        uiState = uiState,
                        bottomContentPadding = bottomListInset,
                        onBack = { showSpotifySettings = false },
                        onImportLink = viewModel::importSpotifyPlaylistLink,
                        onOpenSpotifyApp = {
                            val launch = context.packageManager.getLaunchIntentForPackage("com.spotify.music")
                            if (launch != null) {
                                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                context.startActivity(launch)
                                viewModel.showToast("In Spotify, tap Share → Audra (or Copy link)")
                            } else {
                                openExternalLink(context, "https://open.spotify.com/")
                            }
                        },
                        onRemovePlaylist = viewModel::removeImportedSpotifyPlaylist,
                        onOpenPlaylist = { col ->
                            showSpotifySettings = false
                            showAccountIntegrations = false
                            showSettings = false
                            openCollectionAction(col)
                        }
                    )
                }

                targetRoute == "listen" -> {
                    ListenTogetherScreen(
                        state = uiState.listenTogether,
                        bottomContentPadding = bottomListInset,
                        onBack = { showListenTogether = false },
                        onCreateRoom = viewModel::createListenTogetherRoom,
                        onJoinRoom = viewModel::joinListenTogetherRoom,
                        onLeaveRoom = viewModel::leaveListenTogetherRoom,
                        onCopiedNotice = viewModel::showToast
                    )
                }

                targetRoute == "account" -> {
                    AccountIntegrationsScreen(
                        uiState = uiState,
                        bottomContentPadding = bottomListInset,
                        onBack = { showAccountIntegrations = false },
                        onSignInGoogleCloud = viewModel::startGoogleCloudSignIn,
                        onOpenEditProfile = { showEditProfileDialog = true },
                        onSyncCloudNow = viewModel::syncFavoritesWithConnect,
                        onSignOutGoogleCloud = viewModel::signOutAudraCloud,
                        onSignInYouTube = { showYouTubeLogin = true },
                        onSyncYouTube = viewModel::syncYouTubeLibrary,
                        onSignOutYouTube = viewModel::signOutYouTubeMusic,
                        onOpenSpotifySettings = { showSpotifySettings = true },
                        onOpenDiscordSettings = { showDiscordSettings = true },
                        onConfigureListenBrainz = { showListenBrainzDialog = true },
                        onToggleListenBrainz = viewModel::toggleListenBrainzEnabled,
                        onConfigureLastFm = { showLastFmDialog = true },
                        onToggleLastFm = viewModel::toggleLastFmEnabled,
                        onFlushScrobbles = viewModel::flushOfflineScrobbles
                    )
                }

                targetRoute == "downloads" -> {
                    DownloadsScreen(
                        uiState = uiState,
                        bottomContentPadding = bottomListInset,
                        onBack = { showDownloads = false },
                        onPlayTrack = { track, list, label ->
                            viewModel.playTrack(track, list, sourceLabel = label)
                        },
                        onPlayAll = { list, shuffle ->
                            if (list.isNotEmpty()) {
                                val ordered = if (shuffle) list.shuffled() else list
                                viewModel.playTrack(ordered.first(), ordered, sourceLabel = "Downloads")
                            }
                        },
                        onRemoveDownload = viewModel::removeDownloadedTrack,
                        onTrackMore = { actionSheetTrack = it },
                        onRescanDownloads = {
                            if (uiState.hasAudioPermission) viewModel.rescanDownloadsAndLocal()
                            else permissionLauncher.launch(requiredPermissions)
                        },
                        onRequestPermission = { permissionLauncher.launch(requiredPermissions) },
                        onPauseQueuedDownload = viewModel::pauseQueuedDownload,
                        onResumeQueuedDownload = viewModel::resumeQueuedDownload,
                        onPauseAllDownloads = viewModel::pauseAllDownloads,
                        onResumeAllDownloads = viewModel::resumeAllDownloads,
                        onCancelQueuedDownload = viewModel::cancelQueuedDownload,
                        onRemoveAllWaitingInQueue = viewModel::removeAllWaitingInQueue,
                        onRetryQueuedDownload = viewModel::retryQueuedDownload,
                        onRetryAllFailedDownloads = viewModel::retryAllFailedDownloads,
                        onClearDownloadQueue = viewModel::clearDownloadQueue
                    )
                }

                targetRoute == "appearance" -> {
                    AppearanceScreen(
                        uiState = uiState,
                        bottomContentPadding = bottomListInset,
                        initialCategory = appearanceInitialCategory,
                        onBack = {
                            showAppearance = false
                            appearanceInitialCategory = null
                        },
                        onToggleHomeSection = viewModel::toggleHomeSection,
                        onMoveHomeSection = viewModel::moveHomeSection,
                        onSetShowHomeMoodPills = viewModel::setShowHomeMoodPills,
                        onApplyHomePreset = viewModel::applyHomeLayoutPreset,
                        onResetHomeLayout = viewModel::resetHomeLayout,
                        onOpenAudioEngine = { showAudioEngineSheet = true },
                        onToggleBitPerfect = viewModel::toggleBitPerfect,
                        onToggleGapless = viewModel::toggleGapless,
                        onToggleLoudness = viewModel::toggleLoudnessNormalization,
                        onShowMessage = viewModel::showToast,
                        onUpdateSettings = viewModel::updateSettings
                    )
                }

                targetRoute == "patch" -> {
                    PatchNotesScreen(
                        bottomContentPadding = bottomListInset,
                        onBack = { showPatchNotes = false }
                    )
                }

                targetRoute == "about" -> {
                    AboutScreen(
                        bottomContentPadding = bottomListInset,
                        appUpdate = uiState.appUpdate,
                        onBack = { showAbout = false },
                        onOpenPatchNotes = { showPatchNotes = true },
                        onCheckForUpdates = { viewModel.checkForAppUpdate(userInitiated = true) },
                        onShowMessage = viewModel::showToast
                    )
                }

                targetRoute == "downloadNetwork" -> {
                    DownloadNetworkPickerScreen(
                        selectedPolicy = uiState.settings.downloadNetworkPolicy,
                        bottomContentPadding = bottomListInset,
                        onSelect = { policy ->
                            viewModel.updateSettings { it.copy(downloadNetworkPolicy = policy) }
                        },
                        onBack = { showDownloadNetworkPicker = false }
                    )
                }

                targetRoute.startsWith("settingsSub:") -> {
                    val page = activeSettingsSubPage
                        ?: runCatching { SettingsSubPage.valueOf(targetRoute.removePrefix("settingsSub:")) }.getOrNull()
                        ?: SettingsSubPage.PLAYBACK
                    SettingsSubPageHost(
                        page = page,
                        uiState = uiState,
                        bottomContentPadding = bottomListInset,
                        onBack = { activeSettingsSubPage = null },
                        onUpdateSettings = viewModel::updateSettings,
                        onToggleBitPerfect = viewModel::toggleBitPerfect,
                        onToggleGapless = viewModel::toggleGapless,
                        onToggleLoudness = viewModel::toggleLoudnessNormalization,
                        onSetCrossfadeSeconds = viewModel::setCrossfadeSeconds,
                        onOpenAudioEngine = { showAudioEngineSheet = true },
                        onOpenDownloadNetwork = { showDownloadNetworkPicker = true },
                        onOpenDownloadsQueue = { showDownloads = true },
                        onRescanLocal = {
                            if (uiState.hasAudioPermission) viewModel.rescanLocalLibrary()
                            else permissionLauncher.launch(requiredPermissions)
                        },
                        onClearSongCache = viewModel::clearSongCache,
                        onClearImageCache = viewModel::clearImageCache,
                        onOpenRecap = {
                            recapInitialPeriod = RecapPeriod.ALL_TIME
                            showRecap = true
                        },
                        onExportDataJson = viewModel::exportAppDataJson,
                        onImportDataJson = viewModel::importAppDataJson,
                        onResetListeningStats = viewModel::resetListeningStats,
                        onBuildDiagnosticLog = viewModel::buildDiagnosticLog,
                        onShowToast = viewModel::showToast,
                        onConnectPcLossless = viewModel::connectPcLosslessServer,
                        onDisconnectPcLossless = viewModel::disconnectPcLosslessServer,
                        onSignInJellyfin = viewModel::signInJellyfinAccount,
                        onSignOutJellyfin = viewModel::signOutJellyfinAccount,
                        onStartTidalOAuth = viewModel::startTidalOAuthSignIn,
                        onSignOutTidal = viewModel::signOutTidalAccount,
                        onTestSubsonicServer = viewModel::testSubsonicLosslessServer,
                        onDisconnectSubsonicServer = viewModel::disconnectSubsonicServer,
                        onPlayLosslessRadio = viewModel::playLosslessFlacRadio
                    )
                }

                targetRoute == "settings" -> {
                    SettingsScreen(
                        uiState = uiState,
                        bottomContentPadding = bottomListInset,
                        onBack = { showSettings = false },
                        onOpenAccountIntegrations = { showAccountIntegrations = true },
                        onOpenListenTogether = { showListenTogether = true },
                        onUpdateSettings = viewModel::updateSettings,
                        onOpenAppearance = { cat ->
                            appearanceInitialCategory = cat
                            showAppearance = true
                        },
                        onOpenEditProfile = { showEditProfileDialog = true },
                        onOpenSubPage = { activeSettingsSubPage = it },
                        onOpenAbout = { showAbout = true }
                    )
                }

                targetRoute.startsWith("collection:") -> {
                    val safeCollection = activeCollection ?: lastCollection
                    if (safeCollection != null) {
                    val col = uiState.collections.find { it.id == safeCollection.id }
                        ?: uiState.exploreNewReleases.find { it.id == safeCollection.id }
                        ?: uiState.exploreCharts.find { it.id == safeCollection.id }
                        ?: uiState.moodCategoryShelves.asSequence().flatMap { it.collections.asSequence() }.find { it.id == safeCollection.id }
                        ?: uiState.homeMoodShelves.asSequence().flatMap { it.collections.asSequence() }.find { it.id == safeCollection.id }
                        ?: uiState.activeArtistProfile?.albums?.find { it.id == safeCollection.id }
                        ?: uiState.activeArtistProfile?.singles?.find { it.id == safeCollection.id }
                        ?: uiState.searchResults.albums.find { it.id == safeCollection.id }
                        ?: uiState.searchResults.playlists.find { it.id == safeCollection.id }
                        ?: uiState.relatedContent.recommendedPlaylists.find {
                            it.id == safeCollection.id ||
                                (safeCollection.ytBrowseId != null && it.ytBrowseId == safeCollection.ytBrowseId)
                        }
                        ?: viewModel.resolveCachedArtistCollection(safeCollection.id)
                        ?: safeCollection
                    CollectionDetailScreen(
                        collection = col,
                        uiState = uiState,
                        bottomContentPadding = bottomListInset,
                        onBack = { activeCollection = null },
                        onPlayCollection = { shuffle -> viewModel.playCollection(col, shuffle) },
                        onPlayTrack = { track, queue -> viewModel.playTrack(track, queue, sourceLabel = col.title) },
                        onToggleFavorite = viewModel::toggleFavorite,
                        onDislikeTrack = viewModel::dislikeTrack,
                        onAddToPlaylistSheet = { actionSheetTrack = it },
                        onAddToQueueNext = viewModel::addToQueueNext,
                        onAddToQueueEnd = viewModel::addToQueueEnd,
                        onToggleDownloadTrack = viewModel::toggleDownload,
                        onStartTrackRadio = viewModel::startTrackRadio,
                        onOpenAlbumOrArtistSearch = { query ->
                            activeCollection = null
                            viewModel.submitSearch(query)
                            showSearch = true
                        },
                        onOpenArtist = { artist ->
                            openArtistCredits(artist, col.artwork.imageUri)
                        },
                        onPlayCollectionNext = viewModel::addCollectionToQueueNext,
                        onAddCollectionToQueue = viewModel::addCollectionToQueue,
                        onDownloadAllTracks = viewModel::downloadCollectionTracks,
                        onTogglePinCollection = viewModel::togglePinCollection,
                        onRenamePlaylist = { playlistToRename = it },
                        onDeletePlaylist = { playlistToDelete = it },
                        onMoveTrack = viewModel::moveTrackInCustomPlaylist,
                        onRemoveTrack = viewModel::removeTrackFromCustomPlaylist
                    )
                    }
                }

                targetRoute.startsWith("artist:") -> {
                    val artistProfile = uiState.activeArtistProfile ?: lastArtistProfile
                    if (artistProfile != null) {
                    ArtistScreen(
                        profile = artistProfile,
                        uiState = uiState,
                        bottomContentPadding = bottomListInset,
                        onBack = viewModel::closeArtist,
                        onPlayTrack = { track, queue ->
                            viewModel.playTrack(track, queue, sourceLabel = artistProfile.name)
                        },
                        onStartRadio = viewModel::startTrackRadio,
                        onExpandAllSongs = viewModel::expandAllArtistSongs,
                        onCollapseAllSongs = viewModel::collapseAllArtistSongs,
                        onOpenCollection = openCollectionAction,
                        onOpenRelatedArtist = { related ->
                            openSingleArtist(related.name, related.browseId, related.artwork.imageUri)
                        },
                        onTrackMore = { actionSheetTrack = it }
                    )
                    }
                }

                targetRoute == "search" -> {
                    SearchScreen(
                        uiState = uiState,
                        bottomContentPadding = bottomListInset,
                        onQueryChange = { viewModel.setSearchQuery(it) },
                        onSubmitSearch = viewModel::submitSearch,
                        onRetrySearch = viewModel::retrySearch,
                        onCategoryTabChange = viewModel::setSearchCategoryTab,
                        onRemoveRecent = viewModel::removeRecentSearch,
                        onClearRecent = viewModel::clearRecentSearches,
                        onPlayTrack = { track, _ ->
                            // Like YouTube Music & Spotify: tapping a searched song starts a smart genre/band Radio queue!
                            viewModel.playTrack(track, newQueue = null, startRadio = true)
                        },
                        onOpenCollection = { col ->
                            openCollectionAction(col)
                        },
                        onOpenArtist = { artist ->
                            openSingleArtist(artist.name, artist.browseId, artist.artwork.imageUri)
                        },
                        onOpenMoodCategory = { item ->
                            showSearch = false
                            viewModel.openMoodGenreCategory(item)
                        },
                        onToggleFavorite = viewModel::toggleFavorite,
                        onToggleDownload = viewModel::toggleDownload,
                        onAddToQueueNext = { actionSheetTrack = it },
                        onBack = { showSearch = false }
                    )
                }

                targetRoute.startsWith("moodCat:") -> {
                    val safeCategory = uiState.activeMoodCategory ?: lastMoodCategory
                    if (safeCategory != null) {
                    MoodCategoryDetailScreen(
                        category = safeCategory,
                        uiState = uiState,
                        bottomContentPadding = bottomListInset,
                        onBack = viewModel::closeMoodGenreCategory,
                        onOpenCollection = openCollectionAction,
                        onPlayTrack = { track, _ ->
                            viewModel.playTrack(track, newQueue = null, startRadio = true)
                        },
                        onPlayAllTracks = { list, label ->
                            list.firstOrNull()?.let { first ->
                                viewModel.playTrack(first, list, sourceLabel = label)
                            }
                        },
                        onTrackMore = { actionSheetTrack = it }
                    )
                    }
                }

                targetRoute == "moods" -> {
                    MoodsAndGenresScreen(
                        uiState = uiState,
                        bottomContentPadding = bottomListInset,
                        onBack = { showMoodsAndGenres = false },
                        onSelectCategory = viewModel::openMoodGenreCategory,
                        onRefresh = viewModel::refreshExploreTracks
                    )
                }

                targetRoute == "library:history" -> {
                    HistoryScreen(
                        uiState = uiState,
                        bottomContentPadding = bottomListInset,
                        onBack = { showHistory = false },
                        onOpenSearch = { showSearch = true },
                        onPlayTrack = { track, queue ->
                            viewModel.playTrack(track, queue, sourceLabel = "History")
                        },
                        onToggleFavorite = viewModel::toggleFavorite,
                        onTrackMore = { actionSheetTrack = it },
                        onClearHistory = viewModel::clearListeningHistory
                    )
                }

                targetRoute == "tab:HOME_OFFLINE" -> {
                    LocalOfflineHomeScreen(
                        uiState = uiState,
                        bottomContentPadding = bottomListInset,
                        onPlayTrack = { track, queue, label ->
                            viewModel.playTrack(track, queue, sourceLabel = label)
                        },
                        onOpenCollection = openCollectionAction,
                        onOpenArtist = { name, artUrl ->
                            openSingleArtist(name, null, artUrl)
                        },
                        onToggleFavorite = viewModel::toggleFavorite,
                        onTrackMore = { actionSheetTrack = it },
                        onOpenDownloads = { showDownloads = true },
                        onOpenLibraryFolders = {
                            viewModel.setLibraryCategoryTab(LibraryCategoryTab.FOLDERS)
                            activeTab = AudraTab.LIBRARY
                        },
                        onOpenLibraryPlaylists = {
                            viewModel.setLibraryCategoryTab(LibraryCategoryTab.PLAYLISTS)
                            activeTab = AudraTab.LIBRARY
                        },
                        onOpenSearch = { showSearch = true },
                        onOpenSettings = { showSettings = true },
                        onOpenRecap = { period ->
                            recapInitialPeriod = period
                            showRecap = true
                        },
                        onToggleLocalOnlyMode = viewModel::toggleLocalOnlyMode,
                        onRequestAudioPermission = { permissionLauncher.launch(requiredPermissions) },
                        onRescanLocal = viewModel::rescanLocalLibrary
                    )
                }

                else -> {
                    val displayedTab = when (targetRoute) {
                        "tab:EXPLORE" -> AudraTab.EXPLORE
                        "tab:LIBRARY" -> AudraTab.LIBRARY
                        else -> AudraTab.HOME
                    }
                    when (displayedTab) {
                        AudraTab.HOME -> HomeScreen(
                            uiState = uiState,
                            bottomContentPadding = bottomListInset,
                            onPlayTrack = { track -> viewModel.playTrack(track, newQueue = null, startRadio = true) },
                            onPlayTrackWithQueue = { track, queue, label ->
                                viewModel.playTrack(track, queue, sourceLabel = label)
                            },
                            onOpenCollection = openCollectionAction,
                            onPlayCollection = { col, shuffle -> viewModel.playCollection(col, shuffle) },
                            onToggleFavorite = viewModel::toggleFavorite,
                            onAddToQueueNext = { actionSheetTrack = it },
                            onRequestAudioPermission = { permissionLauncher.launch(requiredPermissions) },
                            onRescanLocal = viewModel::rescanLocalLibrary,
                            onSignInYouTube = { showYouTubeLogin = true },
                            onOpenSettings = { showSettings = true },
                            onOpenSearch = { showSearch = true },
                            onOpenOutput = { showOutputSheet = true },
                            onOpenDownloads = { showDownloads = true },
                            onOpenRecap = { period ->
                                recapInitialPeriod = period
                                showRecap = true
                            },
                            onOpenCustomizeHome = { showCustomizeHome = true },
                            onToggleLocalOnlyMode = viewModel::toggleLocalOnlyMode,
                            onSelectMood = { mood ->
                                viewModel.submitSearch(mood)
                                showSearch = true
                            },
                            onSelectHomeMood = viewModel::selectHomeMood,
                            onRefreshHome = { isLocal ->
                                viewModel.refreshHomeFeed(localTabActive = isLocal)
                            }
                        )

                        AudraTab.EXPLORE -> ExploreScreen(
                            uiState = uiState,
                            bottomContentPadding = bottomListInset,
                            onPlayTrack = { track, _ ->
                                viewModel.playTrack(track, newQueue = null, startRadio = true)
                            },
                            onPlayAllTrending = { list ->
                                list.firstOrNull()?.let { first ->
                                    val region = uiState.countryName.ifBlank { uiState.countryCode }
                                    viewModel.playTrack(first, list, sourceLabel = "Top 20 in $region")
                                }
                            },
                            onOpenCollection = openCollectionAction,
                            onToggleDownload = viewModel::toggleDownload,
                            onTrackMore = { actionSheetTrack = it },
                            onRefreshExplore = viewModel::refreshExploreTracks,
                            onSignInYouTube = { showYouTubeLogin = true },
                            onMoodClick = { mood ->
                                viewModel.submitSearch(mood)
                                showSearch = true
                            },
                            onOpenMoodsAndGenres = { showMoodsAndGenres = true },
                            onOpenMoodCategory = viewModel::openMoodGenreCategory,
                            onOpenSearch = { showSearch = true }
                        )

                        AudraTab.LIBRARY -> LibraryScreen(
                            uiState = uiState,
                            bottomContentPadding = bottomListInset,
                            onSelectSourceFilter = viewModel::setLibrarySourceFilter,
                            onSelectCategoryTab = viewModel::setLibraryCategoryTab,
                            onPlayTrack = { track, queue ->
                                val label = if (uiState.libraryCategoryTab == com.audra.music.data.model.LibraryCategoryTab.HISTORY) {
                                    "History"
                                } else "Library"
                                viewModel.playTrack(track, queue, sourceLabel = label)
                            },
                            onOpenCollection = openCollectionAction,
                            onToggleFavorite = viewModel::toggleFavorite,
                            onAddToQueueNext = { actionSheetTrack = it },
                            onCreatePlaylist = {
                                initialTrackForNewPlaylist = null
                                showCreatePlaylistDialog = true
                            },
                            onRequestAudioPermission = { permissionLauncher.launch(requiredPermissions) },
                            onRescanLibrary = viewModel::rescanLocalLibrary,
                            onOpenSearch = { showSearch = true },
                            onOpenHistory = { showHistory = true },
                            onClearHistory = viewModel::clearListeningHistory,
                            onOpenArtist = { name, artUrl ->
                                openSingleArtist(name, null, artUrl)
                            }
                        )
                    }
                }
            }
            }
            }

            // Floating Mini-Player + Floating Glass Navigation Bar Dock
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                baseBg.copy(alpha = 0.85f),
                                baseBg.copy(alpha = 0.98f)
                            )
                        )
                    )
                    .navigationBarsPadding()
                    .padding(bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(if (layout.isShortHeight) 6.dp else 10.dp)
            ) {
                val dockWidthMod = if (layout.bottomDockMaxWidth != Dp.Unspecified) {
                    Modifier.widthIn(max = layout.bottomDockMaxWidth)
                } else Modifier

                if (uiState.hasActiveTrack) {
                    FloatingMiniPlayer(
                        track = uiState.currentTrack,
                        isPlaying = uiState.isPlaying,
                        isResolvingStream = uiState.isResolvingStream,
                        progress = uiState.progress,
                        bitPerfectActive = uiState.audioEngine.bitPerfectEnabled,
                        remoteDeviceName = if (uiState.audraConnect.isControllingRemote) {
                            uiState.audraConnect.activeDeviceName ?: "Audra PC"
                        } else null,
                        showQualityBadge = uiState.settings.showBitrateBadges,
                        style = uiState.settings.miniPlayerStyle,
                        swipeGesturesEnabled = uiState.settings.swipeGesturesEnabled,
                        hapticFeedbackEnabled = uiState.settings.hapticFeedbackEnabled,
                        onExpand = { viewModel.setNowPlayingExpanded(true) },
                        onTogglePlayPause = viewModel::togglePlayPause,
                        onNext = viewModel::skipNext,
                        onPrevious = viewModel::skipPrevious,
                        modifier = dockWidthMod
                    )
                }

                val visibleTabs = remember(uiState.isOfflineExperience) {
                    if (uiState.isOfflineExperience) {
                        listOf(AudraTab.HOME, AudraTab.LIBRARY)
                    } else {
                        AudraTab.entries
                    }
                }
                AudraGlassBottomNav(
                    activeTab = if (activeTab in visibleTabs) activeTab else AudraTab.HOME,
                    visibleTabs = visibleTabs,
                    accentColor = animatedPrimary,
                    navBarStyle = uiState.settings.navBarStyle,
                    appLanguage = uiState.settings.extended.appLanguage,
                    onSelectTab = { tab ->
                        activeTab = tab
                        showSearch = false
                        showHistory = false
                        showRecap = false
                        showMoodsAndGenres = false
                        viewModel.closeMoodGenreCategory()
                        viewModel.closeArtist()
                        activeCollection = null
                        showDiscordSettings = false
                        showSpotifySettings = false
                        showListenTogether = false
                        showAccountIntegrations = false
                        showDownloads = false
                        showAppearance = false
                        showDownloadNetworkPicker = false
                        activeSettingsSubPage = null
                        showPatchNotes = false
                        showAbout = false
                        showSettings = false
                    },
                    modifier = dockWidthMod
                )
            }

            // Full-Screen Expandable Now Playing Sheet
            AnimatedVisibility(
                visible = uiState.isNowPlayingExpanded,
                enter = slideInVertically(
                    initialOffsetY = { it },
                    animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)
                ) + fadeIn(tween(220)),
                exit = slideOutVertically(
                    targetOffsetY = { it },
                    animationSpec = tween(260)
                ) + fadeOut(tween(180))
            ) {
                NowPlayingScreen(
                    uiState = uiState,
                    onCollapse = { viewModel.setNowPlayingExpanded(false) },
                    onTogglePlayPause = viewModel::togglePlayPause,
                    onSeek = viewModel::seekTo,
                    onSeekSeconds = viewModel::seekToSeconds,
                    onNext = viewModel::skipNext,
                    onPrevious = viewModel::skipPrevious,
                    onToggleShuffle = viewModel::toggleShuffle,
                    onCycleRepeat = viewModel::cycleRepeatMode,
                    onToggleFavorite = { viewModel.toggleFavorite(uiState.currentTrack.id) },
                    onToggleDownload = { viewModel.toggleDownloadById(uiState.currentTrack.id) },
                    onAddToPlaylist = { actionSheetTrack = uiState.currentTrack },
                    onToggleLyrics = {
                        queueSheetInitialTab = 1
                        showQueueSheet = true
                    },
                    onRetryLyrics = viewModel::retryFetchLyrics,
                    onOpenAudioEngine = { showAudioEngineSheet = true },
                    onOpenQueue = {
                        queueSheetInitialTab = 0
                        showQueueSheet = true
                    },
                    onOpenOutput = { showOutputSheet = true },
                    onOpenSleepTimer = { showSleepTimerSheet = true },
                    onOpenArtist = { rawArtist ->
                        openArtistCredits(rawArtist, uiState.currentTrack.artwork.imageUri)
                    }
                )
            }

            // Full-Screen Edge-to-Edge Spotify Wrapped–Style Audra Recap Overlay
            AnimatedVisibility(
                visible = showRecap,
                enter = slideInVertically(
                    initialOffsetY = { it / 3 },
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)
                ) + fadeIn(tween(220)),
                exit = slideOutVertically(
                    targetOffsetY = { it / 3 },
                    animationSpec = tween(220)
                ) + fadeOut(tween(180))
            ) {
                RecapScreen(
                    uiState = uiState,
                    initialPeriod = recapInitialPeriod,
                    onBack = { showRecap = false },
                    onPlayTrack = { track, queue, label ->
                        viewModel.playTrack(track, queue, sourceLabel = label)
                    },
                    onOpenArtist = { name, artUrl ->
                        showRecap = false
                        openSingleArtist(name, null, artUrl)
                    },
                    onShowMessage = viewModel::showToast
                )
            }

            // Full-Screen YouTube Music Sign-In WebView
            AnimatedVisibility(
                visible = showYouTubeLogin,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(tween(200)),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(tween(180))
            ) {
                YouTubeLoginScreen(
                    onLoginSuccess = { cookie ->
                        showYouTubeLogin = false
                        viewModel.onYouTubeLoginSuccess(cookie)
                    },
                    onDismiss = { showYouTubeLogin = false }
                )
            }

            // Non-overlapping Top Overlay Stack (Network Status + Minimized Update Pill + Snackbars)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(top = 8.dp)
            ) {
                val suppressRedundantOfflineBanner = uiState.isOfflineExperience &&
                    uiState.networkStatus.state == NetworkConnectionState.OFFLINE
                if (!suppressRedundantOfflineBanner) {
                    ConnectionStatusBanner(
                        networkStatus = uiState.networkStatus,
                        onDismiss = viewModel::dismissNetworkBanner
                    )
                }

                MinimizedUpdatePill(
                    state = uiState.appUpdate,
                    onExpandOrInstall = viewModel::expandOrInstallAppUpdate
                )

                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(horizontal = 20.dp)
                ) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = AudraSurfaceElevated,
                        contentColor = AudraTextPrimary,
                        shape = RoundedCornerShape(14.dp)
                    )
                }
            }

            // Smooth Animated Audra Logo Launch Loader
            AnimatedVisibility(
                visible = showLaunchSplash,
                exit = fadeOut(tween(360)) + scaleOut(targetScale = 1.05f, animationSpec = tween(360))
            ) {
                val launchStatus = when {
                    !uiState.isInitialPrefsLoaded -> "Opening Audra..."
                    !isHomeContentReady -> "Loading your music..."
                    else -> "Ready"
                }
                AudraLaunchOverlay(statusText = launchStatus)
            }
        }

        // Sound & Equalizer (with expandable Advanced DSP & Signal Path) Modal Sheet
        if (showAudioEngineSheet) {
            AudioEngineBottomSheet(
                track = uiState.currentTrack,
                engine = uiState.audioEngine,
                onDismiss = { showAudioEngineSheet = false },
                onToggleBitPerfect = viewModel::toggleBitPerfect,
                onToggleEq = viewModel::toggleEqEnabled,
                onSelectPreset = viewModel::selectEqPreset,
                onUpdateBand = viewModel::updateEqBand,
                onUpdateBands = viewModel::updateEqBands,
                onUpdatePreamp = viewModel::updatePreamp,
                onToggleLimiter = viewModel::togglePeakLimiter,
                onToggleLoudness = viewModel::toggleLoudnessNormalization,
                onToggleGapless = viewModel::toggleGapless,
                onToggleAutomix = viewModel::toggleAutomix,
                onCrossfadeChange = viewModel::setCrossfadeSeconds
            )
        }

        // Full-Screen YT Music Drawer (UP NEXT | LYRICS | RELATED)
        if (showQueueSheet) {
            QueueBottomSheet(
                uiState = uiState,
                initialTab = queueSheetInitialTab,
                onDismiss = { showQueueSheet = false },
                onTogglePlayPause = viewModel::togglePlayPause,
                onPlayFromUserQueue = viewModel::playFromUserQueue,
                onPlayFromContextQueue = viewModel::playFromContextQueue,
                onRemoveUserQueue = viewModel::removeFromUserQueue,
                onMoveUserQueue = viewModel::moveInUserQueue,
                onClearUserQueue = viewModel::clearUserQueue,
                onRemoveContextQueue = viewModel::removeFromContextQueue,
                onMoveContextQueue = viewModel::moveInContextQueue,
                onLoadMoreQueue = viewModel::loadMoreUpNext,
                onEnsureLyrics = { viewModel.ensureLyricsLoaded() },
                onSeekToSeconds = viewModel::seekToSeconds,
                onLoadRelated = { viewModel.loadRelatedForCurrentTrack() },
                onPlayRelatedTrack = { track, list, label ->
                    viewModel.playTrack(track, list, sourceLabel = label)
                },
                onAddRelatedToQueue = viewModel::addToQueueEnd,
                onQueueTrackMore = { track, removeAction ->
                    actionSheetQueueRemoval = removeAction
                    actionSheetTrack = track
                },
                onRelatedTrackMore = { track ->
                    actionSheetQueueRemoval = null
                    actionSheetTrack = track
                },
                onOpenRecommendedPlaylist = { playlist ->
                    showQueueSheet = false
                    viewModel.setNowPlayingExpanded(false)
                    activeCollection = playlist
                    viewModel.loadCollectionTracksIfNeeded(playlist)
                }
            )
        }

        // Audio Output & Audra Connect Sheet
        if (showOutputSheet) {
            AudioOutputSheet(
                detectedDevices = uiState.audioEngine.detectedDevices,
                activeDevice = uiState.audioEngine.activeOutputDevice,
                currentTrackFormat = if (uiState.hasActiveTrack) uiState.currentTrack.format else null,
                liveMixerSummary = uiState.audioEngine.liveMixerSummary,
                connectState = uiState.audraConnect,
                onDismiss = { showOutputSheet = false },
                onSelectOutput = viewModel::selectOutputDevice,
                onRequestBluetoothPermission = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        bluetoothPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                    }
                },
                onOpenAudraAccount = {
                    showOutputSheet = false
                    viewModel.setNowPlayingExpanded(false)
                    showAccountIntegrations = true
                },
                onTransferToConnectDevice = viewModel::transferPlaybackToConnectDevice,
                onPullToThisPhone = viewModel::pullPlaybackToThisPhone,
                onSetRemoteVolume = viewModel::setRemoteConnectVolume,
                onSyncFavorites = viewModel::syncFavoritesWithConnect
            )
        }

        // Customize Home Bottom Sheet
        if (showCustomizeHome) {
            CustomizeHomeSheet(
                settings = uiState.settings,
                onDismiss = { showCustomizeHome = false },
                onToggleSection = viewModel::toggleHomeSection,
                onMoveSection = viewModel::moveHomeSection,
                onSetShowMoodPills = viewModel::setShowHomeMoodPills,
                onApplyPreset = viewModel::applyHomeLayoutPreset,
                onReset = viewModel::resetHomeLayout
            )
        }

        // Sleep Timer Sheet
        if (showSleepTimerSheet) {
            SleepTimerSheet(
                remainingSec = uiState.sleepTimerRemainingSec,
                endOfTrack = uiState.sleepTimerEndOfTrack,
                selectedMinutes = uiState.settings.sleepTimerMinutes,
                onDismiss = { showSleepTimerSheet = false },
                onSelectMinutes = { mins -> viewModel.setSleepTimer(mins) },
                onSelectEndOfTrack = viewModel::setSleepTimerEndOfTrack,
                onExtendMinutes = viewModel::extendSleepTimer,
                onTurnOff = { viewModel.setSleepTimer(null) }
            )
        }

        // Track Actions & Add-to-Playlist Sheet (Full YouTube Music 3-dot menu)
        actionSheetTrack?.let { selectedTrack ->
            val liveTrack = uiState.tracks.find { it.id == selectedTrack.id } ?: selectedTrack
            val queueRemoveCallback = actionSheetQueueRemoval
            TrackActionsAndPlaylistSheet(
                track = liveTrack,
                customPlaylists = uiState.customPlaylists,
                showQualityBadge = uiState.settings.showBitrateBadges,
                onDismiss = {
                    actionSheetTrack = null
                    actionSheetQueueRemoval = null
                },
                onStartMix = { viewModel.startTrackRadio(liveTrack) },
                onPlayNext = { viewModel.addToQueueNext(liveTrack) },
                onAddToQueue = { viewModel.addToQueueEnd(liveTrack) },
                onToggleFavorite = { viewModel.toggleFavorite(liveTrack.id) },
                onToggleDownload = { viewModel.toggleDownload(liveTrack) },
                onToggleInPlaylist = { plId -> viewModel.toggleTrackInCustomPlaylist(plId, liveTrack) },
                onCreateNewPlaylistWithTrack = {
                    initialTrackForNewPlaylist = liveTrack
                    actionSheetTrack = null
                    actionSheetQueueRemoval = null
                    showCreatePlaylistDialog = true
                },
                onRemoveFromQueue = queueRemoveCallback,
                onOpenAlbum = {
                    showQueueSheet = false
                    viewModel.setNowPlayingExpanded(false)
                    viewModel.resolveAlbumForTrack(liveTrack) { albumCol ->
                        if (albumCol != null) {
                            activeCollection = albumCol
                        }
                    }
                },
                onOpenArtist = { rawArtist ->
                    showQueueSheet = false
                    openArtistCredits(rawArtist, liveTrack.artwork.imageUri)
                }
            )
        }

        // Multi-Artist Picker Sheet (for collaboration tracks)
        artistPickerState?.let { (artists, fallbackArt) ->
            ArtistPickerBottomSheet(
                artists = artists,
                onDismiss = { artistPickerState = null },
                onSelectArtist = { chosen ->
                    openSingleArtist(chosen, null, fallbackArt)
                }
            )
        }

        // Create New Custom Playlist Dialog
        if (showCreatePlaylistDialog) {
            CreateOrRenamePlaylistDialog(
                title = "New Playlist",
                confirmLabel = "Create",
                onDismiss = {
                    showCreatePlaylistDialog = false
                    initialTrackForNewPlaylist = null
                },
                onConfirm = { name, desc ->
                    viewModel.createCustomPlaylist(name, desc, initialTrackForNewPlaylist)
                    showCreatePlaylistDialog = false
                    initialTrackForNewPlaylist = null
                }
            )
        }

        // Rename Custom Playlist Dialog
        playlistToRename?.let { pl ->
            CreateOrRenamePlaylistDialog(
                title = "Edit Playlist",
                confirmLabel = "Save",
                initialName = pl.title,
                initialDescription = pl.description,
                onDismiss = { playlistToRename = null },
                onConfirm = { newName, newDesc ->
                    viewModel.renameCustomPlaylist(pl.id, newName, newDesc)
                    playlistToRename = null
                }
            )
        }

        // Delete Custom Playlist Confirm Dialog
        playlistToDelete?.let { pl ->
            DeletePlaylistConfirmDialog(
                playlistName = pl.title,
                onDismiss = { playlistToDelete = null },
                onConfirmDelete = {
                    viewModel.deleteCustomPlaylist(pl.id)
                    if (activeCollection?.id == pl.id) activeCollection = null
                    playlistToDelete = null
                }
            )
        }

        // Music & Audio Storage Permission Explanation Dialog before Downloading
        uiState.pendingDownloadPermissionTrack?.let { pendingTrack ->
            DownloadPermissionDialog(
                track = pendingTrack,
                onDismiss = viewModel::dismissPendingDownloadPermission,
                onAllow = { permissionLauncher.launch(requiredPermissions) }
            )
        }

        // Last.fm Scrobbling Dialog
        if (showLastFmDialog) {
            LastFmConnectDialog(
                connectedUsername = uiState.settings.lastFmUsername,
                onDismiss = { showLastFmDialog = false },
                onConnect = { user, pass, key, secret ->
                    showLastFmDialog = false
                    viewModel.connectLastFm(user, pass, key, secret)
                },
                onDisconnect = {
                    showLastFmDialog = false
                    viewModel.disconnectLastFm()
                }
            )
        }

        // ListenBrainz Dialog
        if (showListenBrainzDialog) {
            ListenBrainzConnectDialog(
                connectedUsername = uiState.settings.listenBrainzUsername,
                onDismiss = { showListenBrainzDialog = false },
                onConnect = { token ->
                    showListenBrainzDialog = false
                    viewModel.connectListenBrainz(token)
                },
                onDisconnect = {
                    showListenBrainzDialog = false
                    viewModel.disconnectListenBrainz()
                }
            )
        }

        // Import Spotify Public Playlist Dialog
        if (showSpotifyImportDialog) {
            SpotifyImportPlaylistDialog(
                onDismiss = { showSpotifyImportDialog = false },
                onImportLink = { url ->
                    showSpotifyImportDialog = false
                    viewModel.importSpotifyPlaylistLink(url)
                }
            )
        }

        // Discord Rich Presence Dialog
        if (showDiscordRpcDialog) {
            DiscordRpcConnectDialog(
                isConfigured = uiState.settings.discordTokenConfigured,
                statusText = uiState.settings.discordRpcStatus,
                onDismiss = { showDiscordRpcDialog = false },
                onConnect = { token ->
                    showDiscordRpcDialog = false
                    viewModel.connectDiscordRpc(token)
                },
                onDisconnect = {
                    showDiscordRpcDialog = false
                    viewModel.disconnectDiscordRpc()
                }
            )
        }

        // Edit Profile Dialog (Free Tier 256x256 JPEG <= 65KB synced live across Phone & Windows PC)
        val cloudAcctForEdit = uiState.settings.audraCloudAccount
        if (showEditProfileDialog && cloudAcctForEdit != null) {
            EditProfileDialog(
                account = cloudAcctForEdit,
                onDismiss = { showEditProfileDialog = false },
                onSave = { name, color, bytes, removePhoto, onDone ->
                    viewModel.updateAudraCloudProfile(name, color, bytes, removePhoto, onDone)
                }
            )
        }

        // In-App Update Popup (auto-pops when newer GitHub Release exists, supports Minimize)
        AppUpdateDialog(
            state = uiState.appUpdate,
            onStartDownload = viewModel::startAppUpdateDownload,
            onRetryUpdate = viewModel::retryAppUpdate,
            onMinimize = viewModel::minimizeAppUpdate,
            onCancelDownload = viewModel::cancelAppUpdateDownload,
            onInstallNow = viewModel::installDownloadedUpdate,
            onDismissLater = viewModel::dismissAppUpdateLater
        )
    }
}

@Composable
private fun AudraGlassBottomNav(
    activeTab: AudraTab,
    visibleTabs: List<AudraTab> = AudraTab.entries,
    accentColor: Color,
    navBarStyle: NavBarStyle = NavBarStyle.FLOATING_GLASS,
    appLanguage: String = "English",
    onSelectTab: (AudraTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val layout = LocalAudraLayout.current
    val palette = LocalAudraPalette.current
    val isLight = palette.isLight
    val isDocked = navBarStyle == NavBarStyle.DOCKED_BAR
    val isMinimal = navBarStyle == NavBarStyle.MINIMAL_ICONS
    val outerShape = if (isDocked) RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp) else RoundedCornerShape(32.dp)
    val barHeight = when {
        isMinimal -> if (layout.isShortHeight) 50.dp else 54.dp
        isDocked -> if (layout.isShortHeight) 56.dp else 62.dp
        else -> if (layout.isShortHeight) 58.dp else 64.dp
    }
    val navBg = when {
        isLight && isDocked -> Color(0xFAFFFFFF)
        isLight -> Color(0xF5FFFFFF)
        isDocked -> Color(0xFA0E1016)
        else -> Color(0xF212141E)
    }
    val navBorder = if (isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = if (isDocked) 0.10f else 0.13f)
    val activeIconColor = if (isLight) Color(0xFF111114) else Color.White
    val inactiveIconColor = if (isLight) Color(0xFF111114).copy(alpha = 0.48f) else Color.White.copy(alpha = 0.56f)

    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = if (isDocked) 0.dp else if (layout.isCompactWidth) 12.dp else 16.dp)
            .height(barHeight)
            .then(if (isDocked) Modifier else Modifier.shadow(if (isLight) 12.dp else 20.dp, outerShape))
            .clip(outerShape)
            .background(navBg)
            .border(
                width = if (isDocked) 0.6.dp else 0.85.dp,
                color = navBorder,
                shape = outerShape
            )
            .padding(horizontal = 6.dp, vertical = 5.dp)
    ) {
        visibleTabs.forEach { tab ->
            val selected = tab == activeTab
            val interactionSource = remember { MutableInteractionSource() }
            val activePillBg = when {
                isDocked -> Color.Transparent
                isLight -> Color.Black.copy(alpha = 0.08f)
                else -> Color.White.copy(alpha = 0.15f)
            }
            val activePillBorder = if (isLight) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.18f)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .weight(1f)
                    .height(barHeight - 10.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(if (selected) activePillBg else Color.Transparent)
                    .then(
                        if (selected && !isDocked) {
                            Modifier.border(0.75.dp, activePillBorder, RoundedCornerShape(26.dp))
                        } else Modifier
                    )
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = { onSelectTab(tab) }
                    )
            ) {
                Icon(
                    imageVector = tab.icon,
                    contentDescription = tab.label,
                    tint = if (selected) activeIconColor else inactiveIconColor,
                    modifier = Modifier.size(if (isMinimal) 24.dp else 22.dp)
                )
                if (isMinimal) {
                    if (selected) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Box(
                            modifier = Modifier
                                .size(4.5.dp)
                                .clip(CircleShape)
                                .background(accentColor)
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.height(2.dp))
                    val tabText = when (tab) {
                        AudraTab.HOME -> AudraStrings.tr(appLanguage, "home")
                        AudraTab.EXPLORE -> AudraStrings.tr(appLanguage, "explore")
                        AudraTab.LIBRARY -> AudraStrings.tr(appLanguage, "library")
                    }
                    Text(
                        text = tabText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (selected) activeIconColor else inactiveIconColor,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

private fun openExternalLink(context: Context, url: String, preferPackage: String? = null) {
    val uri = Uri.parse(url)
    if (!preferPackage.isNullOrBlank()) {
        val direct = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage(preferPackage)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launched = runCatching {
            context.startActivity(direct)
            true
        }.getOrDefault(false)
        if (launched) return
    }
    runCatching {
        val browser = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(browser)
    }
}
