package com.audra.music.ui.state

import android.Manifest
import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.telephony.TelephonyManager
import android.webkit.CookieManager
import java.util.Locale
import java.util.TimeZone
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.audra.music.BuildConfig
import com.audra.music.data.downloads.DownloadQueueItem
import com.audra.music.data.downloads.DownloadTaskStatus
import com.audra.music.data.downloads.OfflineDownloadManager
import com.audra.music.data.downloads.QueuePrefetchCacheManager
import com.audra.music.data.downloads.StagedDownloadOutcome
import com.audra.music.data.update.AppUpdateInstallBus
import com.audra.music.data.update.AppUpdateInstallEvent
import com.audra.music.data.update.AppUpdateManager
import com.audra.music.data.update.AppUpdateState
import com.audra.music.data.update.AppUpdateStatus
import com.audra.music.data.update.InstallLaunchResult
import kotlinx.coroutines.CancellationException
import java.io.File
import com.audra.music.data.history.HistoryEntry
import com.audra.music.data.history.ListeningHistoryStore
import com.audra.music.data.history.PlayEvent
import com.audra.music.data.integrations.AudraCloudClient
import com.audra.music.data.integrations.AudraCloudListener
import com.audra.music.data.integrations.CloudAuthOutcome
import com.audra.music.data.integrations.CloudLibrarySnapshot
import com.audra.music.data.integrations.CloudSessionRecord
import com.audra.music.data.integrations.ConnectPlaylistWire
import com.audra.music.data.integrations.ConnectRemoteCommandEvent
import com.audra.music.data.integrations.ConnectRemoteStateEvent
import com.audra.music.data.integrations.ConnectTrackWire
import com.audra.music.data.integrations.ConnectTransferEvent
import com.audra.music.data.integrations.DiscordRemoteAuthClient
import com.audra.music.data.integrations.DiscordRpcClient
import com.audra.music.data.integrations.IncomingSyncEvent
import com.audra.music.data.integrations.ListenTogetherClient
import com.audra.music.data.integrations.LocalConnectSnapshot
import com.audra.music.data.integrations.ScrobbleCredentials
import com.audra.music.data.integrations.ScrobbleManager
import com.audra.music.data.local.LocalMusicRepository
import coil3.SingletonImageLoader
import com.audra.music.data.model.AppAccentStyle
import com.audra.music.data.model.AppFontStyle
import com.audra.music.data.model.AppThemeSurface
import com.audra.music.data.model.ArtworkCornerStyle
import com.audra.music.data.model.ArtworkSpec
import com.audra.music.data.model.ArtworkStyle
import com.audra.music.data.model.ArtistItem
import com.audra.music.data.model.ArtistProfile
import com.audra.music.data.model.AudraConnectState
import com.audra.music.data.model.AudioEngineState
import com.audra.music.data.model.AudioFormatInfo
import com.audra.music.data.model.AudioSource
import com.audra.music.data.model.AutomixPerformanceMode
import com.audra.music.data.model.CollectionType
import com.audra.music.data.model.DetectedAudioDevice
import com.audra.music.data.model.DownloadNetworkPolicy
import com.audra.music.data.model.ExtendedSettings
import com.audra.music.data.model.HomeLayoutPreset
import com.audra.music.data.model.HomeSectionId
import com.audra.music.data.model.KeepScreenOnMode
import com.audra.music.data.model.LibraryCategoryTab
import com.audra.music.data.model.LibraryFastScrollMode
import com.audra.music.data.model.LibrarySourceFilter
import com.audra.music.data.model.ListenTogetherState
import com.audra.music.data.model.LocalMusicLayoutMode
import com.audra.music.data.model.LyricsAlignment
import com.audra.music.data.model.LyricsHighlightStyle
import com.audra.music.data.model.LyricsTextSize
import com.audra.music.data.model.MiniPlayerStyle
import com.audra.music.data.model.MoodCategoryShelf
import com.audra.music.data.model.MoodGenreItem
import com.audra.music.data.model.MusicCollection
import com.audra.music.data.model.NavBarStyle
import com.audra.music.data.model.NowPlayingBgStyle
import com.audra.music.data.model.PlayButtonStyle
import com.audra.music.data.model.PlaybackTimeStyle
import com.audra.music.data.model.PlayerLayoutMode
import com.audra.music.data.model.PlayerParticleEffect
import com.audra.music.data.model.PlayerVisualStyle
import com.audra.music.data.model.ProgressBarStyle
import com.audra.music.data.model.QualityTier
import com.audra.music.data.model.RepeatMode
import com.audra.music.data.model.ReplayGainMode
import com.audra.music.data.model.SearchArtistResult
import com.audra.music.data.model.SearchCategoryTab
import com.audra.music.data.model.SearchResultsBundle
import com.audra.music.data.model.SettingsState
import com.audra.music.data.model.SpotifyAccountInfo
import com.audra.music.data.model.StreamQualityPreset
import com.audra.music.data.model.TonearmColorStyle
import com.audra.music.data.model.TonearmStyle
import com.audra.music.data.model.Track
import com.audra.music.data.model.TrackRelatedContent
import com.audra.music.data.model.UiDensity
import com.audra.music.data.model.VinylDeckFinish
import com.audra.music.data.model.YouTubeAccountInfo
import com.audra.music.data.network.NetworkConnectionState
import com.audra.music.data.network.NetworkStatus
import com.audra.music.data.network.NetworkStatusMonitor
import com.audra.music.data.player.PlaybackQueueStore
import com.audra.music.data.player.SavedPlaybackSession
import com.audra.music.data.playlists.CustomPlaylistStore
import com.audra.music.data.prefs.AudraPreferences
import com.audra.music.data.remote.AudraDeepLinkBus
import com.audra.music.data.remote.AudraDeepLinkEvent
import com.audra.music.data.remote.LosslessAudioClient
import com.audra.music.data.remote.LrclibClient
import com.audra.music.data.remote.SpotifyClient
import com.audra.music.data.remote.SpotifyOAuthPkce
import com.audra.music.data.remote.TidalOAuthPkce
import com.audra.music.data.remote.YouTubeMusicClient
import com.audra.music.data.repository.SampleCatalog
import com.audra.music.player.ArtworkPaletteExtractor
import com.audra.music.player.AudioOutputMonitor
import com.audra.music.player.AudraEngineBridge
import com.audra.music.player.AudraLoudnessAudioProcessor
import com.audra.music.player.AudraPlaybackService
import com.audra.music.player.DspConfig
import com.audra.music.player.TrackLoudnessAnalyzer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull

data class AudraUiState(
    val tracks: List<Track> = emptyList(),
    val collections: List<MusicCollection> = emptyList(),
    val pinnedCollectionIds: Set<String> = emptySet(),
    val customPlaylists: List<MusicCollection> = emptyList(),
    val artists: List<ArtistItem> = emptyList(),
    val localFolders: List<Pair<String, Int>> = emptyList(),
    val exploreTracks: List<Track> = emptyList(),
    val exploreNewReleases: List<MusicCollection> = emptyList(),
    val exploreCharts: List<MusicCollection> = emptyList(),
    val exploreMoodsAndGenres: List<MoodGenreItem> = emptyList(),
    val activeMoodCategory: MoodGenreItem? = null,
    val moodCategoryShelves: List<MoodCategoryShelf> = emptyList(),
    val moodCategoryTracks: List<Track> = emptyList(),
    val isLoadingMoodCategory: Boolean = false,
    val activeArtistProfile: ArtistProfile? = null,
    val isLoadingArtist: Boolean = false,
    val isShowingAllArtistSongs: Boolean = false,
    val isLoadingMoreArtistSongs: Boolean = false,
    val selectedHomeMood: MoodGenreItem? = null,
    val homeMoodShelves: List<MoodCategoryShelf> = emptyList(),
    val homeMoodTracks: List<Track> = emptyList(),
    val isLoadingHomeMood: Boolean = false,
    val homeQuickPicks: List<Track> = emptyList(),
    val isRefreshingHome: Boolean = false,
    val countryCode: String = "PH",
    val countryName: String = "",
    val isLoadingExplore: Boolean = false,
    val ytSearchResults: List<Track> = emptyList(),
    val searchResults: SearchResultsBundle = SearchResultsBundle(),
    val searchSuggestions: List<String> = emptyList(),
    val searchCategoryTab: SearchCategoryTab = SearchCategoryTab.ALL,
    val isSearchingYt: Boolean = false,
    val downloadedTracks: List<Track> = emptyList(),
    val downloadQueue: List<DownloadQueueItem> = emptyList(),
    val downloadProgress: Map<String, Float> = emptyMap(),
    val activeDownloadTracks: Map<String, Track> = emptyMap(),
    val pendingDownloadPermissionTrack: Track? = null,
    val prefetchedVideoIds: Set<String> = emptySet(),
    val isResolvingStream: Boolean = false,
    val isLoadingLyrics: Boolean = false,
    val currentTrack: Track = SampleCatalog.emptyTrack,
    val userQueue: List<Track> = emptyList(),
    val contextQueue: List<Track> = emptyList(),
    val queueSourceLabel: String = "Up Next",
    val isLoadingMoreQueue: Boolean = false,
    val queueLoadMoreCount: Int = 0,
    val queueHasMoreRelated: Boolean = true,
    val relatedContent: TrackRelatedContent = TrackRelatedContent(),
    val history: List<Track> = emptyList(),
    val historyEntries: List<HistoryEntry> = emptyList(),
    val playEvents: List<PlayEvent> = emptyList(),
    val isPlaying: Boolean = false,
    val positionSec: Int = 0,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val isNowPlayingExpanded: Boolean = false,
    val showLyricsInPlayer: Boolean = false,
    val librarySourceFilter: LibrarySourceFilter = LibrarySourceFilter.ALL,
    val libraryCategoryTab: LibraryCategoryTab = LibraryCategoryTab.SONGS,
    val searchQuery: String = "",
    val searchFilterSource: LibrarySourceFilter = LibrarySourceFilter.ALL,
    val recentSearches: List<String> = emptyList(),
    val audioEngine: AudioEngineState = AudioEngineState(),
    val settings: SettingsState = SettingsState(),
    val listenTogether: ListenTogetherState = ListenTogetherState(),
    val audraConnect: AudraConnectState = AudraConnectState(),
    val hasAudioPermission: Boolean = false,
    val isInitialPrefsLoaded: Boolean = false,
    val isScanningLocal: Boolean = false,
    val isDeviceLibraryLoaded: Boolean = false,
    val localTrackCount: Int = 0,
    val isSyncingYtAccount: Boolean = false,
    val isLoadingCollection: Boolean = false,
    val ytLikedCount: Int = 0,
    val ytPlaylistCount: Int = 0,
    val networkStatus: NetworkStatus = NetworkStatus(),
    val appUpdate: AppUpdateState = AppUpdateState(),
    val sleepTimerRemainingSec: Int? = null,
    val sleepTimerEndOfTrack: Boolean = false,
    val snackbarMessage: String? = null
) {
    val isSleepTimerActive: Boolean
        get() = sleepTimerRemainingSec != null || sleepTimerEndOfTrack

    val hasActiveTrack: Boolean
        get() = currentTrack.id.isNotBlank()

    /** True whenever Local-Only Mode is toggled ON or the device currently has no internet/data. */
    val isOfflineExperience: Boolean
        get() = settings.localOnlyMode || networkStatus.isOffline

    val canLoadMoreQueue: Boolean
        get() = hasActiveTrack &&
            !isOfflineExperience &&
            !isLoadingMoreQueue &&
            queueHasMoreRelated &&
            queueLoadMoreCount < 3

    val queue: List<Track>
        get() = (if (hasActiveTrack) listOf(currentTrack) else emptyList()) + userQueue + contextQueue

    val progress: Float
        get() = if (currentTrack.durationSec > 0) {
            (positionSec.toFloat() / currentTrack.durationSec.toFloat()).coerceIn(0f, 1f)
        } else 0f

    val activeLyricIndex: Int
        get() {
            val lyrics = currentTrack.lyrics
            if (lyrics.isEmpty()) return -1
            val idx = lyrics.indexOfLast { it.timeSec <= positionSec }
            return if (idx >= 0) idx else 0
        }

    val currentLyricText: String?
        get() {
            val idx = activeLyricIndex
            if (idx !in currentTrack.lyrics.indices) return null
            val line = currentTrack.lyrics[idx]
            if (line.isInstrumental) return null
            return line.text.trim().takeIf { it.isNotBlank() }
        }
}

class AudraViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val preferences = AudraPreferences(appContext)
    private val localRepository = LocalMusicRepository(appContext)
    private val ytMusicClient = YouTubeMusicClient()
    private val losslessClient = LosslessAudioClient()
    private val tidalOAuth = TidalOAuthPkce()
    private val spotifyClient = SpotifyClient(appContext)
    private val lrclibClient = LrclibClient(appContext)
    private val downloadManager = OfflineDownloadManager(appContext)
    private val queuePrefetchCache = QueuePrefetchCacheManager(appContext)
    private val customPlaylistStore = CustomPlaylistStore(appContext)
    private val historyStore = ListeningHistoryStore(appContext)
    private val playbackQueueStore = PlaybackQueueStore(appContext)
    private var saveQueueJob: Job? = null
    private val scrobbleManager = ScrobbleManager(appContext)
    private val discordRpc = DiscordRpcClient()
    private val discordRemoteAuth = DiscordRemoteAuthClient()
    private val spotifyOAuth = SpotifyOAuthPkce()
    private val listenTogetherClient = ListenTogetherClient()
    private val audraConnectClient = AudraCloudClient()
    @Volatile
    private var pendingTransferSeekMs: Long = -1L
    @Volatile
    private var pendingTransferPlayWhenReady: Boolean = true
    @Volatile
    private var latestPlaybackPositionMs: Long = 0L
    private var lastConnectBroadcastAtMs: Long = 0L
    private var lastRemoteStateTickAtMs: Long = 0L
    private var lastAutoLibrarySyncAtMs: Long = 0L
    private val outputMonitor = AudioOutputMonitor(appContext)
    private val networkMonitor = NetworkStatusMonitor(appContext)
    private val paletteExtractor = ArtworkPaletteExtractor(appContext)
    private val trackLoudnessAnalyzer = TrackLoudnessAnalyzer(appContext)
    private val appUpdateManager = AppUpdateManager(appContext)
    private val maxConcurrentDownloads = 5
    private val maxDownloadRetries = 8
    private val downloadQueueMap = LinkedHashMap<String, DownloadQueueItem>()
    private val activeDownloadJobs = mutableMapOf<String, Job>()
    private var pendingCollectionDownloadTracks: List<Track> = emptyList()
    private val sessionPlayedIds = mutableSetOf<String>()
    private var volumeFadeJob: Job? = null
    private var crossfadeTriggeredTrackId: String? = null
    private var updateDownloadJob: Job? = null
    private var updateInstallJob: Job? = null
    private var installResumeSafeguardJob: Job? = null
    private var waitingForInstallPermission: Boolean = false
    private var dismissedUpdateTag: String? = null

    private var savedLastFmSessionKey: String? = null
    private var savedLastFmApiKey: String? = null
    private var savedLastFmApiSecret: String? = null
    private var savedListenBrainzToken: String? = null
    private var savedDiscordToken: String? = null
    private var savedSpotifySpDc: String? = null
    private var savedSpotifyAccessToken: String? = null
    private var savedSpotifyRefreshToken: String? = null
    private var savedSpotifyClientId: String? = null
    private var cachedSpotifyPlaylists: List<MusicCollection> = emptyList()
    private var cachedSpotifyPlaylistTracksMap: MutableMap<String, List<Track>> = java.util.concurrent.ConcurrentHashMap()
    private val spotifyToYtVideoCache: MutableMap<String, String> = java.util.concurrent.ConcurrentHashMap()

    private var controller: MediaController? = null
    private var sleepTimerJob: Job? = null
    private var ytSearchJob: Job? = null
    private var ytSuggestJob: Job? = null
    private val searchResultsCache: MutableMap<String, SearchResultsBundle> = java.util.concurrent.ConcurrentHashMap()
    private val artistCollectionsCache: MutableMap<String, MusicCollection> = java.util.concurrent.ConcurrentHashMap()
    private val artistProfileCache: MutableMap<String, ArtistProfile> = java.util.concurrent.ConcurrentHashMap()
    private val relatedContentCache: MutableMap<String, TrackRelatedContent> = java.util.concurrent.ConcurrentHashMap()
    private val excludedForSong: MutableMap<String, MutableSet<String>> = mutableMapOf()
    private val radioReservePool: MutableList<Track> = mutableListOf()
    private val queueLoadMoreUsedPivots: MutableSet<String> = mutableSetOf()
    private val maxQueueLoadMoreBatches = 3
    private val queueLoadMoreBatchSize = 15
    private var relatedFetchJob: Job? = null
    private var queueRefillJob: Job? = null
    private var queueLoadMoreJob: Job? = null
    private var artistLoadJob: Job? = null
    private var artistAllSongsJob: Job? = null
    private var lyricsJob: Job? = null
    private var streamResolveJob: Job? = null
    private var autoplayJob: Job? = null
    private var fullContextList: List<Track> = emptyList()
    private val playbackBackStack: ArrayDeque<Track> = ArrayDeque()

    private fun pushToBackStack(track: Track) {
        if (track.id.isBlank()) return
        if (playbackBackStack.firstOrNull()?.id == track.id) return
        playbackBackStack.addFirst(track)
        while (playbackBackStack.size > 50) {
            playbackBackStack.removeLast()
        }
    }
    private var currentFavoriteIds: Set<String> = emptySet()
    private var currentPinnedCollectionIds: Set<String> = emptySet()
    private var cachedLocalTracks: List<Track> = emptyList()
    private var cachedLocalCollections: List<MusicCollection> = emptyList()
    private var cachedYtLikedTracks: List<Track> = emptyList()
    private var cachedYtPlaylists: List<MusicCollection> = emptyList()
    private var cachedYtPlaylistTracksMap: MutableMap<String, List<Track>> = java.util.concurrent.ConcurrentHashMap()
    private var cachedMoodCategoryMap: MutableMap<String, Pair<List<MoodCategoryShelf>, List<Track>>> = java.util.concurrent.ConcurrentHashMap()
    private var moodCategoryJob: Job? = null
    private var homeMoodJob: Job? = null
    private var homeRefreshJob: Job? = null
    private var homeRefreshCounter: Int = 0
    private var queuePrefetchJob: Job? = null
    private var bufferingSlowJob: Job? = null
    private var resolveSlowJob: Job? = null
    private var lastErrorRetryTrackId: String? = null

    private val _uiState = MutableStateFlow(
        AudraUiState(hasAudioPermission = checkAudioPermission())
    )
    val uiState: StateFlow<AudraUiState> = _uiState.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (audraConnectClient.state.value.isControllingRemote) return
            _uiState.update { it.copy(isPlaying = isPlaying) }
            val st = _uiState.value
            if (st.hasActiveTrack) {
                discordRpc.updatePlayback(st.currentTrack, isPlaying, st.positionSec)
                listenTogetherClient.broadcastSync(st.currentTrack, isPlaying, st.positionSec)
                broadcastLocalConnectState(forceRelay = true)
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                Player.STATE_BUFFERING -> {
                    val uriScheme = controller?.currentMediaItem?.localConfiguration?.uri?.scheme?.lowercase()
                    val isOnlineStream = uriScheme == "http" || uriScheme == "https"
                    if (isOnlineStream) {
                        bufferingSlowJob?.cancel()
                        bufferingSlowJob = viewModelScope.launch {
                            delay(2_600L)
                            if (controller?.playbackState == Player.STATE_BUFFERING) {
                                networkMonitor.reportSlowNetwork()
                            }
                        }
                    }
                }
                Player.STATE_READY -> {
                    bufferingSlowJob?.cancel()
                    val uriScheme = controller?.currentMediaItem?.localConfiguration?.uri?.scheme?.lowercase()
                    if (uriScheme == "http" || uriScheme == "https") {
                        networkMonitor.reportHealthyNetwork()
                    }
                    val seekTarget = pendingTransferSeekMs
                    if (seekTarget >= 0L) {
                        pendingTransferSeekMs = -1L
                        val shouldPlay = pendingTransferPlayWhenReady
                        controller?.let { mc ->
                            if (seekTarget > 1_000L) mc.seekTo(seekTarget)
                            if (shouldPlay) mc.play() else mc.pause()
                        }
                        _uiState.update { it.copy(positionSec = (seekTarget / 1000L).toInt(), isPlaying = shouldPlay) }
                        broadcastLocalConnectState(forceRelay = true)
                    }
                }
                Player.STATE_ENDED -> {
                    bufferingSlowJob?.cancel()
                    if (_uiState.value.sleepTimerEndOfTrack) {
                        sleepTimerJob?.cancel()
                        controller?.pause()
                        controller?.repeatMode = if (_uiState.value.repeatMode == RepeatMode.ONE) {
                            Player.REPEAT_MODE_ONE
                        } else {
                            Player.REPEAT_MODE_OFF
                        }
                        _uiState.update {
                            it.copy(
                                isPlaying = false,
                                sleepTimerRemainingSec = null,
                                sleepTimerEndOfTrack = false,
                                settings = it.settings.copy(sleepTimerMinutes = null),
                                snackbarMessage = "Sleep timer ended — playback paused"
                            )
                        }
                        return
                    }
                    advanceToNextTrack(fromAutoAdvance = true)
                }
                else -> {
                    bufferingSlowJob?.cancel()
                }
            }
        }

        override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
            val st = _uiState.value
            val cur = st.currentTrack
            val vid = cur.youtubeVideoId
            // If an online stream URL expired or dropped, retry once with a fresh URL before surfacing an error
            if (!vid.isNullOrBlank() && cur.mediaUri.isNullOrBlank() && lastErrorRetryTrackId != cur.id) {
                lastErrorRetryTrackId = cur.id
                ytMusicClient.invalidateStreamCache(vid)
                startPlaybackForTrack(cur, forceFreshStream = true)
                return
            }
            _uiState.update {
                it.copy(
                    isPlaying = false,
                    isResolvingStream = false,
                    snackbarMessage = "Playback error (${error.errorCodeName}) — checking next track"
                )
            }
        }
    }

    init {
        val (detectedCode, detectedName) = detectUserCountry()
        ytMusicClient.countryCode = detectedCode
        _uiState.update { it.copy(countryCode = detectedCode, countryName = detectedName) }
        loadPersistedStateAndScan()
        connectMediaController()
        observeNetworkStatus()
        observeOutputDevices()
        observeLiveEngineTelemetry()
        observeDownloads()
        observeCustomPlaylists()
        observeListeningHistory()
        observeIntegrations()
        observeAppUpdateInstallEvents()
        startPositionTicker()
        viewModelScope.launch { ytMusicClient.warmStreamSession() }
        viewModelScope.launch {
            delay(2_200L)
            checkForAppUpdate(userInitiated = false)
        }
        AudraEngineBridge.onSkipNextRequest = { viewModelScope.launch { skipNext() } }
        AudraEngineBridge.onSkipPreviousRequest = { viewModelScope.launch { skipPrevious() } }
        AudraEngineBridge.onToggleShuffleRequest = { viewModelScope.launch { toggleShuffle() } }
        AudraEngineBridge.onCycleRepeatRequest = { viewModelScope.launch { cycleRepeatMode() } }
    }

    private fun detectUserCountry(): Pair<String, String> {
        val tm = runCatching {
            appContext.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        }.getOrNull()
        val simOrNet = listOfNotNull(
            tm?.networkCountryIso?.trim()?.uppercase()?.takeIf { it.length == 2 },
            tm?.simCountryIso?.trim()?.uppercase()?.takeIf { it.length == 2 }
        ).firstOrNull()

        val tzCode = when (TimeZone.getDefault().id) {
            "Asia/Manila" -> "PH"
            "Asia/Tokyo" -> "JP"
            "Asia/Seoul" -> "KR"
            "Asia/Singapore" -> "SG"
            "Asia/Jakarta", "Asia/Makassar", "Asia/Jayapura" -> "ID"
            "Asia/Kuala_Lumpur" -> "MY"
            "Asia/Bangkok" -> "TH"
            "Asia/Ho_Chi_Minh" -> "VN"
            "Asia/Kolkata" -> "IN"
            "Australia/Sydney", "Australia/Melbourne" -> "AU"
            "Europe/London" -> "GB"
            "Europe/Paris" -> "FR"
            "Europe/Berlin" -> "DE"
            "America/Toronto", "America/Vancouver" -> "CA"
            else -> null
        }

        val code = simOrNet ?: tzCode ?: Locale.getDefault().country.uppercase().ifBlank { "US" }
        val display = Locale.Builder().setRegion(code).build().displayCountry.ifBlank { code }
        return code to display
    }

    private fun checkAudioPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(appContext, Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun loadPersistedStateAndScan() {
        viewModelScope.launch {
            preferences.migratePlaintextSecretsIfNeeded()
            val saved = preferences.stateFlow.first()
            currentFavoriteIds = saved.favoriteIds
            currentPinnedCollectionIds = saved.pinnedCollectionIds

            val restoredAccount = if (!saved.ytCookie.isNullOrBlank()) {
                ytMusicClient.authCookie = saved.ytCookie
                YouTubeAccountInfo(
                    name = saved.ytAccountName ?: "YouTube Music",
                    email = saved.ytAccountEmail.orEmpty(),
                    avatarUrl = saved.ytAccountAvatarUrl
                )
            } else null

            savedLastFmSessionKey = saved.lastFmSessionKey
            savedLastFmApiKey = saved.lastFmApiKey
            savedLastFmApiSecret = saved.lastFmApiSecret
            savedListenBrainzToken = saved.listenBrainzToken
            savedDiscordToken = saved.discordToken
            savedSpotifySpDc = saved.spotifySpDc
            savedSpotifyAccessToken = saved.spotifyAccessToken
            savedSpotifyRefreshToken = saved.spotifyRefreshToken
            savedSpotifyClientId = saved.spotifyClientId

            val restoredSpotify = if (!saved.spotifyUserName.isNullOrBlank() || !saved.spotifySpDc.isNullOrBlank() || !saved.spotifyAccessToken.isNullOrBlank() || !saved.spotifyRefreshToken.isNullOrBlank()) {
                SpotifyAccountInfo(
                    name = saved.spotifyUserName ?: "Spotify Connected",
                    avatarUrl = saved.spotifyAvatarUrl
                )
            } else null

            _uiState.update { state ->
                state.copy(
                    isInitialPrefsLoaded = true,
                    pinnedCollectionIds = saved.pinnedCollectionIds,
                    recentSearches = saved.recentSearches,
                    settings = state.settings.copy(
                        localOnlyMode = saved.localOnlyMode,
                        amoledPureBlack = saved.amoledPureBlack,
                        dynamicArtworkTheme = saved.dynamicArtworkTheme,
                        showBitrateBadges = saved.showBitrateBadges,
                        playerVisualStyle = runCatching { PlayerVisualStyle.valueOf(saved.playerVisualStyle) }.getOrDefault(PlayerVisualStyle.CLASSIC),
                        vinylDeckFinish = runCatching { VinylDeckFinish.valueOf(saved.vinylDeckFinish) }.getOrDefault(VinylDeckFinish.SILVER_STUDIO),
                        navBarStyle = runCatching { NavBarStyle.valueOf(saved.navBarStyle) }.getOrDefault(NavBarStyle.FLOATING_GLASS),
                        miniPlayerStyle = runCatching { MiniPlayerStyle.valueOf(saved.miniPlayerStyle) }.getOrDefault(MiniPlayerStyle.COLORED_GLASS),
                        progressBarStyle = ProgressBarStyle.fromSaved(saved.progressBarStyle),
                        nowPlayingBgStyle = NowPlayingBgStyle.fromSaved(saved.nowPlayingBgStyle),
                        showSourcePillInPlayer = saved.showSourcePillInPlayer,
                        showInlineLyricsInPlayer = saved.showInlineLyricsInPlayer,
                        appThemeSurface = AppThemeSurface.fromSaved(saved.appThemeSurface),
                        appFontStyle = AppFontStyle.fromSaved(saved.appFontStyle),
                        keepScreenOnMode = KeepScreenOnMode.fromSaved(saved.keepScreenOnMode),
                        wifiStreamingQuality = StreamQualityPreset.fromSaved(saved.wifiStreamingQuality, StreamQualityPreset.LOSSLESS),
                        cellularStreamingQuality = StreamQualityPreset.fromSaved(saved.cellularStreamingQuality, StreamQualityPreset.MEDIUM),
                        downloadNetworkPolicy = DownloadNetworkPolicy.fromSaved(saved.downloadNetworkPolicy),
                        ytStreamingQuality = StreamQualityPreset.fromSaved(saved.wifiStreamingQuality, StreamQualityPreset.LOSSLESS).label,
                        appAccentStyle = runCatching { AppAccentStyle.valueOf(saved.appAccentStyle) }.getOrDefault(AppAccentStyle.DYNAMIC),
                        customAccentArgb = saved.customAccentArgb,
                        artworkCornerStyle = ArtworkCornerStyle.fromSaved(saved.artworkCornerStyle),
                        uiDensity = UiDensity.fromSaved(saved.uiDensity),
                        playerLayoutMode = PlayerLayoutMode.fromSaved(saved.playerLayoutMode),
                        tonearmStyle = TonearmStyle.fromSaved(saved.tonearmStyle),
                        tonearmColor = TonearmColorStyle.fromSaved(saved.tonearmColor),
                        playbackTimeStyle = PlaybackTimeStyle.fromSaved(saved.playbackTimeStyle),
                        playButtonStyle = PlayButtonStyle.fromSaved(saved.playButtonStyle),
                        particleEffect = PlayerParticleEffect.fromSaved(saved.particleEffect),
                        smoothAlbumTransitions = saved.smoothAlbumTransitions,
                        animatedPlayButton = saved.animatedPlayButton,
                        rotatingCircularArt = saved.rotatingCircularArt,
                        hapticFeedbackEnabled = saved.hapticFeedbackEnabled,
                        swipeGesturesEnabled = saved.swipeGesturesEnabled,
                        pageTransitionsEnabled = saved.pageTransitionsEnabled,
                        lyricsTextSize = LyricsTextSize.fromSaved(saved.lyricsTextSize),
                        lyricsAlignment = LyricsAlignment.fromSaved(saved.lyricsAlignment),
                        lyricsHighlightStyle = LyricsHighlightStyle.fromSaved(saved.lyricsHighlightStyle),
                        lyricsAutoScroll = saved.lyricsAutoScroll,
                        lyricsShowTimestamps = saved.lyricsShowTimestamps,
                        lrclibSyncedLyrics = saved.lrclibSyncedLyrics,
                        nowPlayingAmbientGlow = saved.nowPlayingAmbientGlow,
                        vinylTonearmMotion = saved.vinylTonearmMotion,
                        homeSectionOrder = HomeSectionId.parseOrder(saved.homeSectionOrderCsv),
                        homeHiddenSections = HomeSectionId.parseHidden(saved.homeHiddenSectionsCsv),
                        showHomeMoodPills = saved.showHomeMoodPills,
                        ytMusicSignedIn = restoredAccount != null,
                        ytAccount = restoredAccount,
                        spotifyConnected = restoredSpotify != null,
                        spotifyAccount = restoredSpotify,
                        spotifyClientId = saved.spotifyClientId.orEmpty(),
                        lastFmScrobbling = saved.lastFmEnabled,
                        lastFmUsername = saved.lastFmUsername,
                        listenBrainzScrobbling = saved.listenBrainzEnabled,
                        listenBrainzUsername = saved.listenBrainzUsername,
                        discordRichPresence = saved.discordRpcEnabled,
                        discordTokenConfigured = !saved.discordToken.isNullOrBlank(),
                        discordLeadWithSong = saved.discordLeadWithSong,
                        discordShowAudioQuality = saved.discordShowAudioQuality,
                        discordShowTimestamps = saved.discordShowTimestamps,
                        extended = parseExtendedSettings(saved.extendedSettingsJson).let { ext ->
                            queuePrefetchCache.setMaxCacheLimitMb(ext.songCacheLimitMb)
                            ext.copy(hideSongStatus = !saved.showSourcePillInPlayer)
                        }
                    ),
                    audioEngine = state.audioEngine.copy(
                        bitPerfectEnabled = saved.bitPerfectEnabled,
                        eqEnabled = saved.eqEnabled,
                        peakLimiterEnabled = saved.peakLimiterEnabled,
                        loudnessNormalization = saved.loudnessNormalization,
                        gaplessPlayback = saved.gaplessPlayback,
                        crossfadeSeconds = saved.crossfadeSeconds,
                        automixEnabled = parseExtendedSettings(saved.extendedSettingsJson).automixEnabled,
                        preampDb = saved.preampDb,
                        activePreset = saved.activePreset,
                        eqBandsDb = saved.eqBandsDb
                    )
                )
            }

            pushDspToBridge()

            // Restore persistent Audra Cloud device ID & session (Spotify-style Email + Password)
            val deviceId = saved.connectDeviceId ?: audraConnectClient.myDeviceId.also { newId ->
                viewModelScope.launch { preferences.saveConnectDeviceId(newId) }
            }
            audraConnectClient.setPersistentDeviceId(deviceId)
            if (!saved.cloudAccessToken.isNullOrBlank() && !saved.cloudUserId.isNullOrBlank()) {
                val restoredCloud = CloudSessionRecord(
                    accessToken = saved.cloudAccessToken,
                    refreshToken = saved.cloudRefreshToken.orEmpty(),
                    expiresAtMs = saved.cloudExpiresAtMs,
                    userId = saved.cloudUserId,
                    email = saved.cloudEmail.orEmpty(),
                    displayName = saved.cloudDisplayName ?: saved.cloudEmail?.substringBefore("@").orEmpty().ifBlank { "Audra Listener" },
                    avatarColor = saved.cloudAvatarColor,
                    avatarUrl = saved.cloudAvatarUrl,
                    favoriteArtists = saved.cloudFavoriteArtistsCsv.split("\n").map { it.trim() }.filter { it.isNotBlank() }
                )
                _uiState.update { st ->
                    st.copy(settings = st.settings.copy(audraCloudAccount = restoredCloud.toAccountInfo()))
                }
                audraConnectClient.restoreSession(restoredCloud)
            }
            pushScrobbleCredentials()
            discordRpc.updateOptions(
                leadWithSong = saved.discordLeadWithSong,
                showAudioQuality = saved.discordShowAudioQuality,
                showTimestamps = saved.discordShowTimestamps
            )
            discordRpc.configure(saved.discordRpcEnabled, saved.discordToken)
            val flattenDownloads = !_uiState.value.settings.extended.fileFolderTemplate.contains("/")
            downloadManager.loadSavedDownloads(currentFavoriteIds, flattenToRoot = flattenDownloads)
            val restoredPendingDownloads = downloadManager.loadPendingQueue(currentFavoriteIds)
            if (restoredPendingDownloads.isNotEmpty() && checkAudioPermission()) {
                restorePendingDownloadQueue(restoredPendingDownloads)
            }
            customPlaylistStore.load()
            val savedSession = playbackQueueStore.load()
            if (savedSession != null) {
                val dlById = downloadManager.downloadedTracks.value.associateBy { it.id }
                fun hydrateTrack(t: Track, preserveSavedColors: Boolean = false): Track {
                    val base = dlById[t.id]?.let { mergeBestTrack(it, t) } ?: t
                    val finalArtwork = if (preserveSavedColors && base.artwork.imageUri == t.artwork.imageUri) {
                        base.artwork.copy(
                            primaryColor = t.artwork.primaryColor,
                            secondaryColor = t.artwork.secondaryColor,
                            accentColor = t.artwork.accentColor
                        )
                    } else base.artwork
                    return base.copy(
                        artwork = finalArtwork,
                        isFavorite = base.id in currentFavoriteIds
                    )
                }
                val restoredCurrent = savedSession.currentTrack?.let { hydrateTrack(it, preserveSavedColors = true) }
                val restoredUserQueue = savedSession.userQueue.map { hydrateTrack(it) }
                val restoredContextQueue = savedSession.contextQueue.map { hydrateTrack(it) }
                if (restoredCurrent != null) {
                    fullContextList = (listOf(restoredCurrent) + restoredContextQueue).distinctBy { it.id }
                }
                _uiState.update { state ->
                    state.copy(
                        currentTrack = if (!state.hasActiveTrack && restoredCurrent != null) restoredCurrent else state.currentTrack,
                        userQueue = if (state.userQueue.isEmpty()) restoredUserQueue else state.userQueue,
                        contextQueue = if (state.contextQueue.isEmpty()) restoredContextQueue else state.contextQueue,
                        queueSourceLabel = if (state.contextQueue.isEmpty()) savedSession.queueSourceLabel else state.queueSourceLabel,
                        shuffleEnabled = savedSession.shuffleEnabled,
                        repeatMode = savedSession.repeatMode,
                        positionSec = if (!state.isPlaying && state.positionSec == 0) savedSession.positionSec else state.positionSec
                    )
                }
                AudraEngineBridge.updatePlaybackModes(savedSession.shuffleEnabled, savedSession.repeatMode)
                if (restoredCurrent != null) {
                    refreshDynamicPaletteForCurrentTrack()
                    maybeFetchLyricsForCurrentTrack()
                }
                if (restoredCurrent != null && restoredUserQueue.isEmpty() && restoredContextQueue.isEmpty() && !saved.localOnlyMode) {
                    populateSmartRadio(
                        seedTrack = restoredCurrent,
                        replaceContext = false,
                        label = "${restoredCurrent.artist} Radio"
                    )
                } else if (restoredCurrent != null && (restoredUserQueue.isNotEmpty() || restoredContextQueue.isNotEmpty())) {
                    scheduleQueuePrefetch()
                }
            }
            historyStore.load()
            scrobbleManager.loadQueue()
            loadSavedSpotifyImports()
            if (restoredSpotify != null) {
                syncSpotifyLibraryInternal(silent = true)
            }

            if (checkAudioPermission()) {
                scanLocalLibraryInternal(silent = true)
            } else {
                rebuildMergedLibrary()
            }

            if (restoredAccount != null) {
                syncYouTubeLibraryInternal(silent = true)
            } else {
                refreshExploreTracks()
            }
        }
    }

    private fun observeDownloads() {
        viewModelScope.launch {
            queuePrefetchCache.cachedVideoIds.collectLatest { ids ->
                _uiState.update { it.copy(prefetchedVideoIds = ids) }
            }
        }
        viewModelScope.launch {
            downloadManager.downloadedTracks.collectLatest { downloads ->
                val downloadedIds = downloads.map { it.id }.toSet()
                val byId = downloads.associateBy { it.id }

                fun reconcileTrack(t: Track): Track {
                    val dl = byId[t.id]
                    if (dl != null) {
                        val keepColors = dl.artwork.imageUri == t.artwork.imageUri
                        return dl.copy(
                            lyrics = dl.lyrics.ifEmpty { t.lyrics },
                            isFavorite = t.id in currentFavoriteIds,
                            artwork = if (keepColors) {
                                dl.artwork.copy(
                                    primaryColor = t.artwork.primaryColor,
                                    secondaryColor = t.artwork.secondaryColor,
                                    accentColor = t.artwork.accentColor
                                )
                            } else dl.artwork
                        )
                    }
                    return if (t.source == AudioSource.DOWNLOADED || t.isDownloaded) {
                        t.copy(
                            isDownloaded = false,
                            source = if (!t.youtubeVideoId.isNullOrBlank()) AudioSource.YOUTUBE_MUSIC else t.source,
                            mediaUri = if (!t.youtubeVideoId.isNullOrBlank()) null else t.mediaUri
                        )
                    } else t
                }

                _uiState.update { state ->
                    state.copy(
                        downloadedTracks = downloads,
                        exploreTracks = state.exploreTracks.map { reconcileTrack(it) },
                        ytSearchResults = state.ytSearchResults.map { reconcileTrack(it) },
                        searchResults = state.searchResults.copy(
                            topResultTrack = state.searchResults.topResultTrack?.let { reconcileTrack(it) },
                            songs = state.searchResults.songs.map { reconcileTrack(it) },
                            videos = state.searchResults.videos.map { reconcileTrack(it) }
                        ),
                        userQueue = state.userQueue.map { reconcileTrack(it) },
                        contextQueue = state.contextQueue.map { reconcileTrack(it) },
                        currentTrack = if (state.hasActiveTrack) reconcileTrack(state.currentTrack) else state.currentTrack
                    )
                }
                rebuildMergedLibrary()
            }
        }
    }

    private fun observeCustomPlaylists() {
        viewModelScope.launch {
            customPlaylistStore.playlists.collectLatest { entities ->
                _uiState.update { it.copy(customPlaylists = entities.map { pl -> pl.toMusicCollection() }) }
                rebuildMergedLibrary()
            }
        }
    }

    private fun observeListeningHistory() {
        viewModelScope.launch {
            historyStore.playEvents.collectLatest { events ->
                _uiState.update { it.copy(playEvents = events) }
            }
        }
        viewModelScope.launch {
            historyStore.entries.collectLatest { entries ->
                val downloadedById = downloadManager.downloadedTracks.value.associateBy { it.id }
                val filteredEntries = entries
                    .filter { e -> !e.track.id.startsWith("trk_") }
                    .map { entry ->
                        val base = downloadedById[entry.track.id]?.let { dl ->
                            mergeBestTrack(dl, entry.track)
                        } ?: entry.track
                        val authoritativeArt = spotifyClient.getCachedTrackCover(
                            base.spotifyUri ?: base.id.takeIf { it.startsWith("sp_") }?.removePrefix("sp_")
                        )
                        val healed = if (!authoritativeArt.isNullOrBlank() && authoritativeArt != base.artwork.imageUri) {
                            base.copy(artwork = base.artwork.copy(imageUri = authoritativeArt))
                        } else base
                        entry.copy(track = healed.copy(isFavorite = healed.id in currentFavoriteIds))
                    }
                val tracks = filteredEntries.map { it.track }
                // Quietly heal any older Spotify history items whose cover wasn't yet fetched via oEmbed
                val uncachedSpotifyHistory = tracks.filter { t ->
                    val spKey = t.spotifyUri ?: t.id.takeIf { it.startsWith("sp_") }?.removePrefix("sp_")
                    !spKey.isNullOrBlank() && spotifyClient.getCachedTrackCover(spKey) == null
                }
                if (uncachedSpotifyHistory.isNotEmpty()) {
                    viewModelScope.launch {
                        val enriched = spotifyClient.enrichTracksWithOEmbedCovers(uncachedSpotifyHistory)
                        historyStore.healTrackMetadata(enriched.associateBy { it.id })
                    }
                }
                var justRestoredFromHistory: Track? = null
                _uiState.update { state ->
                    val restoredCurrent = if (!state.hasActiveTrack && tracks.isNotEmpty()) {
                        justRestoredFromHistory = tracks.first()
                        tracks.first()
                    } else state.currentTrack
                    state.copy(
                        history = tracks,
                        historyEntries = filteredEntries,
                        currentTrack = restoredCurrent
                    )
                }
                val seedTrack = justRestoredFromHistory
                val curState = _uiState.value
                if (seedTrack != null) {
                    refreshDynamicPaletteForCurrentTrack()
                }
                if (seedTrack != null &&
                    curState.userQueue.isEmpty() &&
                    curState.contextQueue.isEmpty() &&
                    !curState.settings.localOnlyMode
                ) {
                    populateSmartRadio(
                        seedTrack = seedTrack,
                        replaceContext = false,
                        label = "${seedTrack.artist} Radio"
                    )
                }
            }
        }
    }

    fun clearListeningHistory() {
        viewModelScope.launch {
            historyStore.clearAll()
            sessionPlayedIds.clear()
            if (_uiState.value.audraConnect.isPaired) {
                audraConnectClient.clearCloudRecents()
            }
            _uiState.update {
                it.copy(
                    history = emptyList(),
                    historyEntries = emptyList(),
                    snackbarMessage = "Listening history cleared"
                )
            }
        }
    }

    fun removeFromListeningHistory(trackId: String) {
        viewModelScope.launch {
            historyStore.removeTrack(trackId)
        }
    }

    private fun rebuildMergedLibrary() {
        val downloads = downloadManager.downloadedTracks.value
        val downloadedById = downloads.associateBy { it.id }
        val customEntities = customPlaylistStore.playlists.value
        val customCollections = customEntities.map { it.toMusicCollection() }
        val customTracks = customEntities.flatMap { it.tracks }
        val explore = _uiState.value.exploreTracks
        val hasRealLocal = cachedLocalTracks.isNotEmpty()
        val hasYtAccountData = cachedYtLikedTracks.isNotEmpty() || cachedYtPlaylists.isNotEmpty()

        val allPlaylistTracks = cachedYtPlaylistTracksMap.values.flatten() +
            cachedSpotifyPlaylistTracksMap.values.flatten()
        val hasSpotifyData = cachedSpotifyPlaylists.isNotEmpty()

        val mergedById = LinkedHashMap<String, Track>()
        fun absorb(candidate: Track) {
            val dlMatch = downloadedById[candidate.id]
            val normalized = when {
                dlMatch != null -> mergeBestTrack(dlMatch, candidate).copy(
                    lyrics = dlMatch.lyrics.ifEmpty { candidate.lyrics }
                )
                candidate.source == AudioSource.DOWNLOADED || candidate.isDownloaded -> candidate.copy(
                    isDownloaded = false,
                    source = if (!candidate.youtubeVideoId.isNullOrBlank()) AudioSource.YOUTUBE_MUSIC else AudioSource.LOCAL,
                    mediaUri = if (!candidate.youtubeVideoId.isNullOrBlank()) null else candidate.mediaUri
                )
                else -> candidate
            }
            val existing = mergedById[normalized.id]
            mergedById[normalized.id] = if (existing == null) normalized else mergeBestTrack(existing, normalized)
        }

        val downloadedUris = downloads.mapNotNull { it.mediaUri }.toSet()
        val downloadedNameKeys = downloads.map {
            "${it.artist.trim().lowercase()}|${it.title.trim().lowercase()}"
        }.toSet()
        if (hasRealLocal) {
            cachedLocalTracks
                .filterNot { localTrack ->
                    val uriDup = !localTrack.mediaUri.isNullOrBlank() && localTrack.mediaUri in downloadedUris
                    val nameDup = localTrack.folderPath?.lowercase()?.startsWith("/music/audra") == true &&
                        "${localTrack.artist.trim().lowercase()}|${localTrack.title.trim().lowercase()}" in downloadedNameKeys
                    uriDup || nameDup
                }
                .forEach { absorb(it) }
        }
        downloads.forEach { absorb(it) }
        if (customTracks.isNotEmpty()) {
            customTracks.forEach { absorb(it.copy(isFavorite = it.id in currentFavoriteIds)) }
        }
        if (cachedYtLikedTracks.isNotEmpty()) {
            cachedYtLikedTracks.forEach { absorb(it) }
        }
        if (explore.isNotEmpty()) {
            explore.forEach { absorb(it) }
        }
        if (allPlaylistTracks.isNotEmpty()) {
            allPlaylistTracks.forEach { absorb(it) }
        }
        val mergedTracks = mergedById.values.toList()

        val mergedCollections = buildList {
            if (customCollections.isNotEmpty()) {
                addAll(customCollections)
            }
            if (hasRealLocal) {
                addAll(
                    cachedLocalCollections.mapNotNull { col ->
                        val liveIds = col.trackIds.filter { it in mergedById }
                        if (liveIds.isEmpty()) null else col.copy(trackIds = liveIds)
                    }
                )
            }
            if (cachedYtLikedTracks.isNotEmpty()) {
                add(
                    MusicCollection(
                        id = "yt_liked_songs",
                        title = "YT Music Liked Songs",
                        subtitle = "${cachedYtLikedTracks.size} synced liked songs",
                        type = CollectionType.PLAYLIST,
                        source = AudioSource.YOUTUBE_MUSIC,
                        artwork = cachedYtLikedTracks.first().artwork,
                        trackIds = cachedYtLikedTracks.map { it.id },
                        description = "Synced live from your YouTube Music account."
                    )
                )
            }
            if (cachedYtPlaylists.isNotEmpty()) {
                addAll(
                    cachedYtPlaylists.map { pl ->
                        val loadedTracks = pl.ytBrowseId?.let { cachedYtPlaylistTracksMap[it] }
                        if (!loadedTracks.isNullOrEmpty()) {
                            pl.copy(trackIds = loadedTracks.map { it.id })
                        } else pl
                    }
                )
            }
            if (cachedSpotifyPlaylists.isNotEmpty()) {
                addAll(
                    cachedSpotifyPlaylists.map { pl ->
                        val loaded = pl.spotifyPlaylistId?.let { cachedSpotifyPlaylistTracksMap[it] }
                        if (!loaded.isNullOrEmpty()) pl.copy(trackIds = loaded.map { it.id }) else pl
                    }
                )
            }
            if (downloads.isNotEmpty()) {
                add(
                    MusicCollection(
                        id = "pl_offline_downloads",
                        title = "Offline Downloads",
                        subtitle = "${downloads.size} cached YouTube Music tracks",
                        type = CollectionType.PLAYLIST,
                        source = AudioSource.DOWNLOADED,
                        artwork = downloads.first().artwork,
                        trackIds = downloads.map { it.id },
                        description = "Saved on device for instant offline playback."
                    )
                )
            }
        }

        _uiState.update { state ->
            val currentStillExists = mergedById[state.currentTrack.id]?.let { fresh ->
                val merged = mergeBestTrack(state.currentTrack, fresh)
                val keepColors = merged.artwork.imageUri == state.currentTrack.artwork.imageUri
                merged.copy(
                    lyrics = state.currentTrack.lyrics.ifEmpty { merged.lyrics },
                    artwork = if (keepColors) {
                        merged.artwork.copy(
                            primaryColor = state.currentTrack.artwork.primaryColor,
                            secondaryColor = state.currentTrack.artwork.secondaryColor,
                            accentColor = state.currentTrack.artwork.accentColor
                        )
                    } else merged.artwork
                )
            }
            val orderedCollections = mergedCollections
                .sortedByDescending { it.id in currentPinnedCollectionIds }
            state.copy(
                tracks = mergedTracks,
                collections = orderedCollections,
                customPlaylists = customCollections,
                currentTrack = currentStillExists ?: state.currentTrack
            )
        }

        val healCandidates = mergedById.filterValues {
            isReliablePerTrackCover(it.artwork.imageUri) ||
                (it.id.startsWith("sp_") && !it.youtubeVideoId.isNullOrBlank())
        }
        if (healCandidates.isNotEmpty()) {
            viewModelScope.launch {
                historyStore.healTrackMetadata(healCandidates)
            }
        }
    }

    private fun isReliablePerTrackCover(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val low = url.lowercase()
        // Reject Spotify chart banners, 4-tile mosaics, and playlist-level covers (ab67706c / ab67706f)
        if (low.contains("charts-images.scdn.co")) return false
        if (low.contains("mosaic.scdn.co")) return false
        if (low.contains("ab67706c") || low.contains("ab67706f")) return false
        return true
    }

    private fun mergeBestTrack(a: Track, b: Track): Track {
        val aHasMedia = !a.mediaUri.isNullOrBlank()
        val bHasMedia = !b.mediaUri.isNullOrBlank()
        val base = if (!aHasMedia && bHasMedia) b else a
        val other = if (base === a) b else a

        val baseArt = base.artwork.imageUri
        val otherArt = other.artwork.imageUri
        val spKey = base.spotifyUri
            ?: other.spotifyUri
            ?: base.id.takeIf { it.startsWith("sp_") }?.removePrefix("sp_")
        val authoritativeSpCover = spotifyClient.getCachedTrackCover(spKey)
        val chosenArt = when {
            !authoritativeSpCover.isNullOrBlank() -> authoritativeSpCover
            isReliablePerTrackCover(baseArt) -> baseArt
            isReliablePerTrackCover(otherArt) -> otherArt
            !baseArt.isNullOrBlank() -> baseArt
            else -> otherArt
        }
        val chosenVid = base.youtubeVideoId?.takeIf { it.isNotBlank() }
            ?: other.youtubeVideoId?.takeIf { it.isNotBlank() }

        return base.copy(
            youtubeVideoId = chosenVid,
            isFavorite = base.isFavorite || other.isFavorite,
            isDownloaded = base.isDownloaded || other.isDownloaded,
            artwork = if (chosenArt != base.artwork.imageUri) {
                base.artwork.copy(imageUri = chosenArt)
            } else base.artwork
        )
    }

    // Custom Playlist CRUD & Reordering (with live bidirectional Audra Connect sync!)
    fun createCustomPlaylist(name: String, description: String = "", initialTrack: Track? = null) {
        viewModelScope.launch {
            val created = customPlaylistStore.createPlaylist(name, description, initialTrack)
            if (_uiState.value.audraConnect.isPaired) {
                audraConnectClient.sendPlaylistUpsert(
                    created.id, created.name, created.description, created.createdAtMs, created.tracks
                )
            }
            _uiState.update {
                it.copy(
                    snackbarMessage = if (initialTrack != null)
                        "Created \"${created.name}\" and added \"${initialTrack.title}\""
                    else
                        "Created playlist \"${created.name}\""
                )
            }
        }
    }

    fun renameCustomPlaylist(playlistId: String, newName: String, newDescription: String) {
        viewModelScope.launch {
            customPlaylistStore.renamePlaylist(playlistId, newName, newDescription)
            val updated = customPlaylistStore.playlists.value.find { it.id == playlistId }
            if (updated != null && _uiState.value.audraConnect.isPaired) {
                audraConnectClient.sendPlaylistUpsert(
                    updated.id, updated.name, updated.description, updated.createdAtMs, updated.tracks
                )
            }
            _uiState.update { it.copy(snackbarMessage = "Updated playlist \"$newName\"") }
        }
    }

    fun deleteCustomPlaylist(playlistId: String) {
        viewModelScope.launch {
            val title = customPlaylistStore.playlists.value.find { it.id == playlistId }?.name ?: "Playlist"
            customPlaylistStore.deletePlaylist(playlistId)
            if (_uiState.value.audraConnect.isPaired) {
                audraConnectClient.sendPlaylistDelete(playlistId)
            }
            _uiState.update { it.copy(snackbarMessage = "Deleted \"$title\"") }
        }
    }

    fun toggleTrackInCustomPlaylist(playlistId: String, track: Track) {
        viewModelScope.launch {
            val pl = customPlaylistStore.playlists.value.find { it.id == playlistId } ?: return@launch
            if (pl.tracks.any { it.id == track.id }) {
                customPlaylistStore.removeTrack(playlistId, track.id)
                _uiState.update { it.copy(snackbarMessage = "Removed \"${track.title}\" from \"${pl.name}\"") }
            } else {
                customPlaylistStore.addTrack(playlistId, track)
                _uiState.update { it.copy(snackbarMessage = "Added \"${track.title}\" to \"${pl.name}\"") }
            }
            val updated = customPlaylistStore.playlists.value.find { it.id == playlistId }
            if (updated != null && _uiState.value.audraConnect.isPaired) {
                audraConnectClient.sendPlaylistUpsert(
                    updated.id, updated.name, updated.description, updated.createdAtMs, updated.tracks
                )
            }
        }
    }

    fun removeTrackFromCustomPlaylist(playlistId: String, trackId: String) {
        viewModelScope.launch {
            customPlaylistStore.removeTrack(playlistId, trackId)
            val updated = customPlaylistStore.playlists.value.find { it.id == playlistId }
            if (updated != null && _uiState.value.audraConnect.isPaired) {
                audraConnectClient.sendPlaylistUpsert(
                    updated.id, updated.name, updated.description, updated.createdAtMs, updated.tracks
                )
            }
        }
    }

    fun moveTrackInCustomPlaylist(playlistId: String, fromIndex: Int, toIndex: Int) {
        viewModelScope.launch {
            customPlaylistStore.moveTrack(playlistId, fromIndex, toIndex)
            val updated = customPlaylistStore.playlists.value.find { it.id == playlistId }
            if (updated != null && _uiState.value.audraConnect.isPaired) {
                audraConnectClient.sendPlaylistUpsert(
                    updated.id, updated.name, updated.description, updated.createdAtMs, updated.tracks
                )
            }
        }
    }

    fun onYouTubeLoginSuccess(cookie: String) {
        ytMusicClient.authCookie = cookie
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncingYtAccount = true) }
            val profile = ytMusicClient.fetchAccountInfo(cookie)
                ?: run {
                    delay(650L)
                    ytMusicClient.fetchAccountInfo(cookie)
                }
                ?: YouTubeAccountInfo(name = "YouTube Music", email = "Connected")

            preferences.saveYouTubeAccount(
                cookie = cookie,
                name = profile.name,
                email = profile.email,
                avatarUrl = profile.avatarUrl
            )

            _uiState.update { state ->
                state.copy(
                    settings = state.settings.copy(
                        ytMusicSignedIn = true,
                        ytAccount = profile
                    ),
                    snackbarMessage = "Signed in as ${profile.name} — syncing library..."
                )
            }
            syncYouTubeLibraryInternal(silent = false)
        }
    }

    fun syncYouTubeLibrary() {
        viewModelScope.launch {
            syncYouTubeLibraryInternal(silent = false)
        }
    }

    private suspend fun syncYouTubeLibraryInternal(silent: Boolean) {
        val cookie = ytMusicClient.authCookie ?: return
        _uiState.update { it.copy(isSyncingYtAccount = true, isLoadingExplore = true) }
        coroutineScope {
            val likedDef = async { ytMusicClient.fetchLikedSongs(cookie) }
            val playlistsDef = async { ytMusicClient.fetchUserPlaylists(cookie) }
            val exploreDef = async { loadExploreDataInternal() }

            val liked = likedDef.await()
            val playlists = playlistsDef.await()
            exploreDef.await()

            cachedYtLikedTracks = liked
            cachedYtPlaylists = playlists

            _uiState.update { state ->
                state.copy(
                    isSyncingYtAccount = false,
                    isLoadingExplore = false,
                    ytLikedCount = liked.size,
                    ytPlaylistCount = playlists.size,
                    snackbarMessage = if (!silent) {
                        "Synced ${liked.size} liked songs & ${playlists.size} YouTube Music playlists"
                    } else null
                )
            }
            rebuildMergedLibrary()
        }
    }

    fun loadCollectionTracksIfNeeded(collection: MusicCollection) {
        val spId = collection.spotifyPlaylistId
        if (!spId.isNullOrBlank() && !cachedSpotifyPlaylistTracksMap.containsKey(spId)) {
            viewModelScope.launch {
                _uiState.update { it.copy(isLoadingCollection = true) }
                val token = ensureSpotifyAccessToken()
                val rawFetched = spotifyClient.fetchPlaylistTracks(spId, token)
                val fetched = if (collection.id.startsWith("chart_top20_")) {
                    enrichChartTracksWithYouTube(rawFetched.take(20), emptyList())
                } else {
                    spotifyClient.enrichTracksWithOEmbedCovers(rawFetched)
                }
                if (fetched.isNotEmpty()) {
                    cachedSpotifyPlaylistTracksMap[spId] = fetched
                    val ids = fetched.map { it.id }
                    _uiState.update { state ->
                        state.copy(
                            exploreCharts = state.exploreCharts.map {
                                if (it.id == collection.id || it.spotifyPlaylistId == spId) it.copy(trackIds = ids) else it
                            }
                        )
                    }
                    rebuildMergedLibrary()
                }
                _uiState.update { it.copy(isLoadingCollection = false) }
            }
            return
        }

        val browseId = collection.ytBrowseId ?: return
        val existingCached = cachedYtPlaylistTracksMap[browseId]
        if (!existingCached.isNullOrEmpty()) {
            val ids = existingCached.map { it.id }
            _uiState.update { state ->
                state.copy(
                    exploreNewReleases = state.exploreNewReleases.map {
                        if (it.ytBrowseId == browseId) it.copy(trackIds = ids) else it
                    },
                    exploreCharts = state.exploreCharts.map {
                        if (it.ytBrowseId == browseId) it.copy(trackIds = ids) else it
                    },
                    moodCategoryShelves = state.moodCategoryShelves.map { shelf ->
                        shelf.copy(collections = shelf.collections.map {
                            if (it.ytBrowseId == browseId) it.copy(trackIds = ids) else it
                        })
                    },
                    homeMoodShelves = state.homeMoodShelves.map { shelf ->
                        shelf.copy(collections = shelf.collections.map {
                            if (it.ytBrowseId == browseId) it.copy(trackIds = ids) else it
                        })
                    },
                    activeArtistProfile = state.activeArtistProfile?.let { prof ->
                        prof.copy(
                            albums = prof.albums.map { if (it.ytBrowseId == browseId) it.copy(trackIds = ids) else it },
                            singles = prof.singles.map { if (it.ytBrowseId == browseId) it.copy(trackIds = ids) else it }
                        )
                    },
                    searchResults = state.searchResults.copy(
                        albums = state.searchResults.albums.map {
                            if (it.ytBrowseId == browseId) it.copy(trackIds = ids) else it
                        },
                        playlists = state.searchResults.playlists.map {
                            if (it.ytBrowseId == browseId) it.copy(trackIds = ids) else it
                        }
                    ),
                    relatedContent = state.relatedContent.copy(
                        recommendedPlaylists = state.relatedContent.recommendedPlaylists.map {
                            if (it.ytBrowseId == browseId || it.id == collection.id) it.copy(trackIds = ids) else it
                        }
                    )
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingCollection = true) }
            val rawFetched = if (browseId.startsWith("UC")) {
                coroutineScope {
                    val topDef = async { ytMusicClient.fetchPlaylistTracks(browseId, ytMusicClient.authCookie) }
                    val moreDef = async { ytMusicClient.searchSongs(collection.title, limit = 18) }
                    val top = topDef.await()
                    val more = moreDef.await().filter { t ->
                        t.artist.contains(collection.title, ignoreCase = true) ||
                            collection.title.contains(t.artist, ignoreCase = true)
                    }.ifEmpty { moreDef.await().take(10) }
                    (top + more).distinctBy { it.youtubeVideoId ?: it.id }
                }
            } else {
                ytMusicClient.fetchPlaylistTracks(browseId, ytMusicClient.authCookie)
            }
            // If a recommended/community playlist returns 0 or 1 tracks (dead/restricted mix), supplement cleanly by title
            val fetched = if (rawFetched.size < 2 && collection.type != CollectionType.ALBUM && collection.title.isNotBlank()) {
                val query = collection.title.trim()
                val extra = ytMusicClient.searchSongs(query, limit = 18)
                (rawFetched + extra).distinctBy { it.youtubeVideoId ?: it.id }
            } else {
                rawFetched
            }
            if (fetched.isNotEmpty()) {
                cachedYtPlaylistTracksMap[browseId] = fetched
                val ids = fetched.map { it.id }
                val fallbackArt = fetched.firstOrNull { !it.artwork.imageUri.isNullOrBlank() }?.artwork?.imageUri
                fun MusicCollection.withLoadedTracks(): MusicCollection = copy(
                    trackIds = ids,
                    artwork = if (artwork.imageUri.isNullOrBlank() && fallbackArt != null) {
                        artwork.copy(imageUri = fallbackArt)
                    } else artwork
                )
                artistCollectionsCache[collection.id]?.let { existing ->
                    artistCollectionsCache[collection.id] = existing.withLoadedTracks()
                }
                relatedContentCache.keys.toList().forEach { key ->
                    relatedContentCache[key]?.let { rel ->
                        if (rel.recommendedPlaylists.any { it.ytBrowseId == browseId || it.id == collection.id }) {
                            relatedContentCache[key] = rel.copy(
                                recommendedPlaylists = rel.recommendedPlaylists.map {
                                    if (it.ytBrowseId == browseId || it.id == collection.id) it.withLoadedTracks() else it
                                }
                            )
                        }
                    }
                }
                _uiState.update { state ->
                    state.copy(
                        exploreNewReleases = state.exploreNewReleases.map {
                            if (it.ytBrowseId == browseId) it.withLoadedTracks() else it
                        },
                        exploreCharts = state.exploreCharts.map {
                            if (it.ytBrowseId == browseId) it.withLoadedTracks() else it
                        },
                        moodCategoryShelves = state.moodCategoryShelves.map { shelf ->
                            shelf.copy(collections = shelf.collections.map {
                                if (it.ytBrowseId == browseId) it.withLoadedTracks() else it
                            })
                        },
                        homeMoodShelves = state.homeMoodShelves.map { shelf ->
                            shelf.copy(collections = shelf.collections.map {
                                if (it.ytBrowseId == browseId) it.withLoadedTracks() else it
                            })
                        },
                        activeArtistProfile = state.activeArtistProfile?.let { prof ->
                            prof.copy(
                                albums = prof.albums.map { if (it.ytBrowseId == browseId) it.withLoadedTracks() else it },
                                singles = prof.singles.map { if (it.ytBrowseId == browseId) it.withLoadedTracks() else it }
                            )
                        },
                        searchResults = state.searchResults.copy(
                            albums = state.searchResults.albums.map {
                                if (it.ytBrowseId == browseId) it.withLoadedTracks() else it
                            },
                            playlists = state.searchResults.playlists.map {
                                if (it.ytBrowseId == browseId) it.withLoadedTracks() else it
                            }
                        ),
                        relatedContent = state.relatedContent.copy(
                            recommendedPlaylists = state.relatedContent.recommendedPlaylists.map {
                                if (it.ytBrowseId == browseId || it.id == collection.id) it.withLoadedTracks() else it
                            }
                        )
                    )
                }
                rebuildMergedLibrary()
            }
            _uiState.update { it.copy(isLoadingCollection = false) }
        }
    }

    // Spotify Sign-In (External Browser PKCE + Share), Sync & Public Playlist Import
    private suspend fun ensureSpotifyAccessToken(): String? {
        if (!savedSpotifyAccessToken.isNullOrBlank()) return savedSpotifyAccessToken
        val cid = savedSpotifyClientId
        val refresh = savedSpotifyRefreshToken
        if (!cid.isNullOrBlank() && !refresh.isNullOrBlank()) {
            val refreshed = spotifyOAuth.refreshAccessToken(cid, refresh)
            if (refreshed != null) {
                savedSpotifyAccessToken = refreshed.accessToken
                savedSpotifyRefreshToken = refreshed.refreshToken
                preferences.saveSpotifyAccount(
                    spDc = savedSpotifySpDc,
                    accessToken = refreshed.accessToken,
                    userName = _uiState.value.settings.spotifyAccount?.name,
                    avatarUrl = _uiState.value.settings.spotifyAccount?.avatarUrl,
                    refreshToken = refreshed.refreshToken
                )
                return refreshed.accessToken
            }
        }
        val spDc = savedSpotifySpDc ?: return null
        val fresh = spotifyClient.fetchAccessTokenFromSpDc(spDc)
        if (!fresh.isNullOrBlank()) {
            savedSpotifyAccessToken = fresh
        }
        return fresh
    }

    fun prepareSpotifyExternalBrowserAuth(clientIdInput: String): String {
        val cleanId = clientIdInput.trim()
        savedSpotifyClientId = cleanId
        viewModelScope.launch {
            preferences.saveSpotifyClientId(cleanId)
            _uiState.update { it.copy(settings = it.settings.copy(spotifyClientId = cleanId)) }
        }
        return spotifyOAuth.buildAuthorizeUrl(cleanId)
    }

    private fun handleSpotifyOAuthCallback(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(snackbarMessage = "Finishing Spotify sign-in...") }
            val result = spotifyOAuth.exchangeCallbackUri(uri, savedSpotifyClientId)
            result.onFailure { err ->
                _uiState.update {
                    it.copy(snackbarMessage = err.message ?: "Spotify sign-in failed")
                }
            }.onSuccess { tokens ->
                savedSpotifyAccessToken = tokens.accessToken
                savedSpotifyRefreshToken = tokens.refreshToken
                val profile = spotifyClient.fetchProfile(tokens.accessToken)
                    ?: SpotifyAccountInfo(name = "Spotify Connected")
                preferences.saveSpotifyAccount(
                    spDc = null,
                    accessToken = tokens.accessToken,
                    userName = profile.name,
                    avatarUrl = profile.avatarUrl,
                    refreshToken = tokens.refreshToken
                )
                _uiState.update {
                    it.copy(
                        settings = it.settings.copy(
                            spotifyConnected = true,
                            spotifyAccount = profile
                        ),
                        snackbarMessage = "Connected Spotify as ${profile.name}! Loading playlists..."
                    )
                }
                syncSpotifyLibraryInternal(silent = false)
            }
        }
    }

    fun startDiscordAppSignIn(onOpenAuthUrl: (String) -> Unit) {
        discordRemoteAuth.start(
            onAuthUrlReady = { url ->
                viewModelScope.launch {
                    onOpenAuthUrl(url)
                }
            },
            onTokenCaptured = { token ->
                connectDiscordRpc(token)
            },
            onError = { errMsg ->
                _uiState.update { it.copy(snackbarMessage = errMsg) }
            }
        )
    }

    fun cancelDiscordAppSignIn() {
        discordRemoteAuth.cancel()
    }

    private fun loadSavedSpotifyImports() {
        viewModelScope.launch {
            val imported = spotifyClient.loadSavedImportedPlaylists()
            if (imported.isNotEmpty()) {
                imported.forEach { item ->
                    item.collection.spotifyPlaylistId?.let { id ->
                        cachedSpotifyPlaylistTracksMap[id] = item.tracks
                    }
                }
                val importedCols = imported.map { it.collection }
                cachedSpotifyPlaylists = (importedCols + cachedSpotifyPlaylists).distinctBy { it.id }
                rebuildMergedLibrary()

                // Quietly resolve exact official per-track album covers via Spotify oEmbed (cached on disk)
                imported.forEach { item ->
                    val spId = item.collection.spotifyPlaylistId ?: return@forEach
                    val enriched = spotifyClient.enrichTracksWithOEmbedCovers(item.tracks)
                    cachedSpotifyPlaylistTracksMap[spId] = enriched
                }
                rebuildMergedLibrary()
            }
        }
    }

    fun onSpotifyLoginSuccess(spDc: String?, accessToken: String?) {
        savedSpotifySpDc = spDc
        savedSpotifyAccessToken = accessToken
        viewModelScope.launch {
            _uiState.update { it.copy(snackbarMessage = "Connecting Spotify & loading playlists...") }
            val token = ensureSpotifyAccessToken()
            val profile = token?.let { spotifyClient.fetchProfile(it) }
                ?: SpotifyAccountInfo(name = "Spotify Connected")

            preferences.saveSpotifyAccount(spDc, token, profile.name, profile.avatarUrl)
            _uiState.update {
                it.copy(
                    settings = it.settings.copy(
                        spotifyConnected = true,
                        spotifyAccount = profile
                    )
                )
            }
            syncSpotifyLibraryInternal(silent = false)
        }
    }

    fun syncSpotifyLibrary() {
        viewModelScope.launch { syncSpotifyLibraryInternal(silent = false) }
    }

    private suspend fun syncSpotifyLibraryInternal(silent: Boolean) {
        val token = ensureSpotifyAccessToken()
        if (token.isNullOrBlank()) {
            if (!silent) {
                _uiState.update { it.copy(snackbarMessage = "Spotify connected — paste any playlist link to import") }
            }
            return
        }
        val playlists = spotifyClient.fetchUserPlaylists(token)
        if (playlists.isNotEmpty()) {
            cachedSpotifyPlaylists = (playlists + cachedSpotifyPlaylists).distinctBy { it.id }
            _uiState.update { state ->
                val curAcc = state.settings.spotifyAccount ?: SpotifyAccountInfo(name = "Spotify")
                state.copy(
                    settings = state.settings.copy(
                        spotifyAccount = curAcc.copy(playlistCount = playlists.size)
                    ),
                    snackbarMessage = if (!silent) "Loaded ${playlists.size} Spotify playlists (playback via YouTube Music)" else null
                )
            }
            rebuildMergedLibrary()
        } else if (!silent) {
            _uiState.update { it.copy(snackbarMessage = "Connected Spotify! You can also paste any playlist link to import.") }
        }
    }

    fun importSpotifyPlaylistLink(rawUrl: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(snackbarMessage = "Loading Spotify playlist...") }
            val imported = spotifyClient.importPublicLink(rawUrl)
            if (imported == null) {
                _uiState.update { it.copy(snackbarMessage = "Could not read Spotify playlist link — check that it's public") }
                return@launch
            }
            imported.collection.spotifyPlaylistId?.let { id ->
                cachedSpotifyPlaylistTracksMap[id] = imported.tracks
            }
            cachedSpotifyPlaylists = (listOf(imported.collection) + cachedSpotifyPlaylists).distinctBy { it.id }
            rebuildMergedLibrary()
            _uiState.update {
                it.copy(snackbarMessage = "Imported \"${imported.collection.title}\" (${imported.tracks.size} tracks) into Library → Playlists")
            }

            // Enrich exact per-track covers in the background so every song displays its own real album art
            val spId = imported.collection.spotifyPlaylistId
            if (spId != null) {
                val enriched = spotifyClient.enrichTracksWithOEmbedCovers(imported.tracks)
                cachedSpotifyPlaylistTracksMap[spId] = enriched
                rebuildMergedLibrary()
            }
        }
    }

    fun removeImportedSpotifyPlaylist(collection: MusicCollection) {
        val spId = collection.spotifyPlaylistId ?: return
        spotifyClient.removeImportedPlaylist(spId)
        cachedSpotifyPlaylists = cachedSpotifyPlaylists.filterNot { it.id == collection.id || it.spotifyPlaylistId == spId }
        cachedSpotifyPlaylistTracksMap.remove(spId)
        rebuildMergedLibrary()
        _uiState.update { it.copy(snackbarMessage = "Removed \"${collection.title}\"") }
    }

    private fun expireDomainCookies(vararg urls: String) {
        runCatching {
            val cm = CookieManager.getInstance()
            for (url in urls) {
                val raw = cm.getCookie(url).orEmpty()
                raw.split(";").forEach { pair ->
                    val name = pair.substringBefore("=").trim()
                    if (name.isNotBlank()) {
                        cm.setCookie(url, "$name=; Max-Age=0; path=/")
                    }
                }
            }
            cm.flush()
        }
    }

    fun disconnectSpotify() {
        savedSpotifySpDc = null
        savedSpotifyAccessToken = null
        savedSpotifyRefreshToken = null
        cachedSpotifyPlaylists = emptyList()
        cachedSpotifyPlaylistTracksMap.clear()
        expireDomainCookies(
            "https://open.spotify.com",
            "https://spotify.com",
            "https://accounts.spotify.com"
        )
        viewModelScope.launch {
            preferences.clearSpotifyAccount()
            _uiState.update {
                it.copy(
                    settings = it.settings.copy(spotifyConnected = false, spotifyAccount = null),
                    snackbarMessage = "Disconnected Spotify"
                )
            }
            rebuildMergedLibrary()
        }
    }

    // Listen Together Room Management
    fun createListenTogetherRoom() {
        val displayName = _uiState.value.settings.ytAccount?.name
            ?: _uiState.value.settings.spotifyAccount?.name
            ?: "Audra Host"
        val code = listenTogetherClient.createRoom(displayName) {
            val st = _uiState.value
            listenTogetherClient.broadcastSync(st.currentTrack, st.isPlaying, st.positionSec)
        }
        val st = _uiState.value
        listenTogetherClient.broadcastSync(st.currentTrack, st.isPlaying, st.positionSec)
        _uiState.update { it.copy(snackbarMessage = "Room $code live! Share code with friends") }
    }

    fun joinListenTogetherRoom(code: String) {
        val guestName = _uiState.value.settings.ytAccount?.name ?: "Guest"
        listenTogetherClient.joinRoom(code, guestName) { sync ->
            handleIncomingListenTogetherSync(sync)
        }
        _uiState.update { it.copy(snackbarMessage = "Joining Listen Together room ${code.uppercase()}...") }
    }

    fun leaveListenTogetherRoom() {
        listenTogetherClient.leaveRoom()
        _uiState.update { it.copy(snackbarMessage = "Left Listen Together room") }
    }

    // =========================================================================
    // Audra Cloud Account & Spotify Connect–Style Live Sync (Phone <-> Windows PC)
    // =========================================================================

    fun signInAudraCloud(email: String, password: String, onResult: (CloudAuthOutcome) -> Unit) {
        viewModelScope.launch {
            val outcome = audraConnectClient.signIn(email, password)
            if (outcome.ok && outcome.session != null) {
                _uiState.update {
                    it.copy(
                        settings = it.settings.copy(audraCloudAccount = outcome.session.toAccountInfo()),
                        snackbarMessage = "Signed in as ${outcome.session.displayName} — syncing library!"
                    )
                }
                pushLocalLibraryToAudraCloud()
            }
            onResult(outcome)
        }
    }

    fun signUpAudraCloud(
        email: String,
        password: String,
        displayName: String,
        favoriteArtists: List<String>,
        onResult: (CloudAuthOutcome) -> Unit
    ) {
        viewModelScope.launch {
            val outcome = audraConnectClient.signUp(email, password, displayName, favoriteArtists)
            if (outcome.ok && !outcome.needsEmailConfirm && outcome.session != null) {
                _uiState.update {
                    it.copy(
                        settings = it.settings.copy(audraCloudAccount = outcome.session.toAccountInfo()),
                        snackbarMessage = "Welcome to Audra, ${outcome.session.displayName}!"
                    )
                }
                pushLocalLibraryToAudraCloud()
            }
            onResult(outcome)
        }
    }

    fun startGoogleCloudSignIn(
        onLaunchBrowser: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val (url, err) = audraConnectClient.startGoogleSignInUrl()
            if (!url.isNullOrBlank()) {
                onLaunchBrowser(url)
            } else {
                onError(err ?: "Could not start Google Sign-In.")
            }
        }
    }

    private fun handleAudraCloudOAuthCallback(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(snackbarMessage = "Finishing Google sign-in…") }
            val outcome = audraConnectClient.completeGoogleOAuthCallback(uri)
            if (outcome.ok && outcome.session != null) {
                _uiState.update {
                    it.copy(
                        settings = it.settings.copy(audraCloudAccount = outcome.session.toAccountInfo()),
                        snackbarMessage = "Signed in as ${outcome.session.displayName} with Google!"
                    )
                }
                pushLocalLibraryToAudraCloud()
            } else {
                _uiState.update {
                    it.copy(snackbarMessage = outcome.error ?: "Google sign-in failed")
                }
            }
        }
    }

    fun signOutAudraCloud() {
        audraConnectClient.signOut()
        viewModelScope.launch { preferences.clearCloudSession() }
        _uiState.update {
            it.copy(
                settings = it.settings.copy(audraCloudAccount = null),
                snackbarMessage = "Signed out of Audra Cloud"
            )
        }
    }

    fun updateAudraCloudProfile(
        displayName: String,
        avatarColor: String,
        newAvatarJpeg: ByteArray?,
        removePhoto: Boolean,
        onDone: (Boolean, String?) -> Unit
    ) {
        viewModelScope.launch {
            var nextAvatarUrl: String? = null
            var shouldUpdateAvatar = false
            if (newAvatarJpeg != null) {
                val (uploadedUrl, uploadErr) = audraConnectClient.uploadProfileAvatar(newAvatarJpeg)
                if (uploadedUrl == null) {
                    onDone(false, uploadErr ?: "Could not upload profile photo.")
                    return@launch
                }
                nextAvatarUrl = uploadedUrl
                shouldUpdateAvatar = true
            } else if (removePhoto) {
                audraConnectClient.removeProfileAvatar()
                nextAvatarUrl = null
                shouldUpdateAvatar = true
            }
            val (updatedSession, err) = audraConnectClient.updateProfile(
                displayName = displayName,
                avatarColor = avatarColor,
                avatarUrl = nextAvatarUrl,
                updateAvatarUrl = shouldUpdateAvatar
            )
            if (updatedSession != null) {
                _uiState.update { st ->
                    st.copy(
                        settings = st.settings.copy(audraCloudAccount = updatedSession.toAccountInfo()),
                        snackbarMessage = "Profile updated & synced to PC!"
                    )
                }
                onDone(true, null)
            } else {
                onDone(false, err ?: "Could not save profile.")
            }
        }
    }

    private fun pushLocalLibraryToAudraCloud() {
        val st = _uiState.value
        val favs = st.tracks.filter { it.isFavorite && !it.youtubeVideoId.isNullOrBlank() }
        val playlists = customPlaylistStore.playlists.value
        val recents = historyStore.entries.value.map { it.track }
            .filter { !it.youtubeVideoId.isNullOrBlank() }
            .take(50)
        audraConnectClient.pushFullCloudLibrary(favs, playlists, recents)
    }

    private var connectPullFallbackJob: Job? = null

    fun transferPlaybackToConnectDevice(targetDeviceId: String) {
        val st = _uiState.value
        if (!st.audraConnect.isPaired) return
        if (targetDeviceId == st.audraConnect.myDeviceId) {
            pullPlaybackToThisPhone()
            return
        }
        if (st.audraConnect.activeDeviceId == targetDeviceId) return

        // Local-only device audio files without a YouTube ID can't stream to PC
        if (st.hasActiveTrack && st.currentTrack.source == AudioSource.LOCAL && st.currentTrack.youtubeVideoId.isNullOrBlank()) {
            _uiState.update {
                it.copy(snackbarMessage = "Local phone files can't stream to PC — play an online track to switch output")
            }
            return
        }

        connectPullFallbackJob?.cancel()
        val snap = buildLocalConnectSnapshot(forceActive = true)
        val targetName = st.audraConnect.devices.find { it.deviceId == targetDeviceId }?.name ?: "Audra PC"
        // Switch activeDeviceId synchronously BEFORE pausing local audio so onIsPlayingChanged(false) never broadcasts back!
        audraConnectClient.transferPlaybackTo(targetDeviceId, snap)
        controller?.pause()
        _uiState.update {
            it.copy(
                isPlaying = snap.isPlaying,
                snackbarMessage = if (snap.track != null) "Switched playback to $targetName" else "Output set to $targetName"
            )
        }
    }

    fun pullPlaybackToThisPhone() {
        val st = _uiState.value
        val activeRemoteId = st.audraConnect.activeDeviceId
        if (!st.audraConnect.isPaired || activeRemoteId.isNullOrBlank() || activeRemoteId == st.audraConnect.myDeviceId) {
            audraConnectClient.setLocalAsActiveDevice()
            return
        }
        val peerOnline = st.audraConnect.devices.any { it.deviceId == activeRemoteId }
        if (!st.hasActiveTrack || !peerOnline) {
            audraConnectClient.setLocalAsActiveDevice()
            _uiState.update { it.copy(snackbarMessage = "Output switched to this phone") }
            return
        }
        audraConnectClient.requestPullPlayback(activeRemoteId)
        _uiState.update { it.copy(snackbarMessage = "Switching playback back to this phone…") }
        connectPullFallbackJob?.cancel()
        connectPullFallbackJob = viewModelScope.launch {
            delay(2_500L)
            val latest = _uiState.value
            if (audraConnectClient.state.value.isControllingRemote) {
                audraConnectClient.setLocalAsActiveDevice()
                if (latest.hasActiveTrack) {
                    pendingTransferSeekMs = latest.positionSec.toLong().coerceAtLeast(0L) * 1000L
                    pendingTransferPlayWhenReady = latest.isPlaying
                    playTrack(
                        track = latest.currentTrack,
                        newQueue = (listOf(latest.currentTrack) + latest.userQueue + latest.contextQueue).distinctBy { it.id },
                        sourceLabel = latest.queueSourceLabel,
                        bypassRemoteForward = true
                    )
                }
                _uiState.update { it.copy(snackbarMessage = "Switched playback to this phone") }
            }
        }
    }

    fun setRemoteConnectVolume(volumePercent: Int) {
        val remoteId = _uiState.value.audraConnect.activeDeviceId ?: return
        if (remoteId == _uiState.value.audraConnect.myDeviceId) return
        audraConnectClient.sendRemoteCommand(
            targetDeviceId = remoteId,
            action = "SET_VOLUME",
            volume = volumePercent.coerceIn(0, 100)
        )
    }

    fun syncFavoritesWithConnect() {
        val st = _uiState.value
        if (!st.audraConnect.isPaired) return
        pushLocalLibraryToAudraCloud()
        audraConnectClient.pullCloudLibraryAsync()
        _uiState.update {
            it.copy(
                snackbarMessage = "Synced your Likes, Playlists & History with Audra Cloud!"
            )
        }
    }

    private fun getLocalVolumePercent(): Int = runCatching {
        val am = appContext.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager
        val max = am.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val cur = am.getStreamVolume(android.media.AudioManager.STREAM_MUSIC)
        ((cur.toFloat() / max.toFloat()) * 100f).toInt().coerceIn(0, 100)
    }.getOrDefault(80)

    private fun setLocalVolumePercent(percent: Int) {
        runCatching {
            val am = appContext.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager
            val max = am.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val target = ((percent.coerceIn(0, 100) / 100f) * max).toInt().coerceIn(0, max)
            am.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, target, 0)
        }
    }

    private fun buildLocalConnectSnapshot(forceActive: Boolean = false): LocalConnectSnapshot {
        val st = _uiState.value
        val onMainThread = android.os.Looper.myLooper() == android.os.Looper.getMainLooper()
        val mc = if (onMainThread) controller else null
        val posMs = if (mc != null && mc.mediaItemCount > 0 && mc.currentPosition != C.TIME_UNSET && mc.currentPosition >= 0L) {
            latestPlaybackPositionMs = mc.currentPosition
            mc.currentPosition
        } else {
            latestPlaybackPositionMs.takeIf { it > 0L }
                ?: (st.positionSec.toLong().coerceAtLeast(0L) * 1000L)
        }
        val activeLocal = forceActive || !audraConnectClient.state.value.isControllingRemote
        val localPlaying = if (mc != null) mc.isPlaying else st.isPlaying
        val upcoming = (st.userQueue + st.contextQueue).distinctBy { it.id }.take(35)
        return LocalConnectSnapshot(
            isActivePlayer = activeLocal && st.hasActiveTrack,
            track = if (st.hasActiveTrack) st.currentTrack else null,
            isPlaying = if (activeLocal) localPlaying else false,
            positionMs = posMs,
            volume = getLocalVolumePercent(),
            shuffle = st.shuffleEnabled,
            repeatMode = st.repeatMode.name,
            queueLabel = st.queueSourceLabel,
            queue = upcoming
        )
    }

    private fun broadcastLocalConnectState(forceRelay: Boolean = false) {
        val cn = audraConnectClient.state.value
        if (!cn.isPaired || cn.isControllingRemote) return
        val st = _uiState.value
        if (!st.hasActiveTrack) return
        lastConnectBroadcastAtMs = System.currentTimeMillis()
        audraConnectClient.broadcastPlaybackState(buildLocalConnectSnapshot(forceActive = true), forceRelay = forceRelay)
    }

    private fun wireTrackToAudraTrack(wire: ConnectTrackWire): Track {
        val existing = _uiState.value.tracks.find {
            it.id == wire.id || (!wire.youtubeVideoId.isNullOrBlank() && it.youtubeVideoId == wire.youtubeVideoId)
        }
        if (existing != null) return existing
        val id = if (!wire.youtubeVideoId.isNullOrBlank()) "yt_${wire.youtubeVideoId}" else wire.id
        return Track(
            id = id,
            title = wire.title,
            artist = wire.artist,
            album = wire.album,
            albumId = "cn_alb_${kotlin.math.abs(wire.album.hashCode())}",
            durationSec = wire.durationSec.coerceIn(0, 36_000),
            source = AudioSource.YOUTUBE_MUSIC,
            format = AudioFormatInfo("OPUS", null, 48000, 160, QualityTier.HIGH_RES_STREAM, false),
            artwork = ArtworkSpec(
                primaryColor = androidx.compose.ui.graphics.Color(0xFF10B981),
                secondaryColor = androidx.compose.ui.graphics.Color(0xFF0A1F18),
                accentColor = androidx.compose.ui.graphics.Color(0xFF34D399),
                style = ArtworkStyle.ORBITAL_RINGS,
                monogram = wire.title.take(2).uppercase(),
                imageUri = wire.artworkUrl
            ),
            youtubeVideoId = wire.youtubeVideoId,
            isFavorite = id in currentFavoriteIds
        )
    }

    private fun handleIncomingConnectRemoteState(event: ConnectRemoteStateEvent) {
        viewModelScope.launch {
            val remoteTrack = event.track?.let { wireTrackToAudraTrack(it) }
            val elapsedMs = if (event.isPlaying) {
                (System.currentTimeMillis() - event.sentAtMs).coerceIn(0L, 15_000L)
            } else 0L
            val estSec = ((event.positionMs + elapsedMs) / 1000L).toInt()
                .coerceIn(0, remoteTrack?.durationSec?.takeIf { it > 0 } ?: 86_400)
            val remoteQueue = event.queue.map { wireTrackToAudraTrack(it) }
            lastRemoteStateTickAtMs = System.currentTimeMillis()

            // Make sure local phone player is paused while remote PC is active
            if (controller?.isPlaying == true) {
                controller?.pause()
            }

            val prevTrackId = _uiState.value.currentTrack.id
            _uiState.update { cur ->
                val keptTrack = if (remoteTrack != null && cur.currentTrack.id == remoteTrack.id) {
                    cur.currentTrack.copy(
                        durationSec = if (remoteTrack.durationSec > 0) remoteTrack.durationSec else cur.currentTrack.durationSec
                    )
                } else remoteTrack ?: cur.currentTrack
                cur.copy(
                    currentTrack = keptTrack,
                    isPlaying = event.isPlaying,
                    positionSec = estSec,
                    shuffleEnabled = event.shuffle,
                    repeatMode = runCatching { RepeatMode.valueOf(event.repeatMode) }.getOrDefault(cur.repeatMode),
                    queueSourceLabel = event.queueLabel.ifBlank { cur.queueSourceLabel },
                    userQueue = emptyList(),
                    contextQueue = if (remoteQueue.isNotEmpty()) remoteQueue else cur.contextQueue,
                    isResolvingStream = false
                )
            }
            if (remoteTrack != null && remoteTrack.id != prevTrackId) {
                refreshDynamicPaletteForCurrentTrack()
                maybeFetchLyricsForCurrentTrack(force = false)
            }
        }
    }

    private fun handleIncomingConnectTransfer(event: ConnectTransferEvent) {
        connectPullFallbackJob?.cancel()
        viewModelScope.launch {
            val myId = audraConnectClient.myDeviceId
            if (event.targetDeviceId != myId) {
                // Another device became active — pause local phone cleanly
                controller?.pause()
                _uiState.update { it.copy(isPlaying = event.isPlaying) }
                return@launch
            }
            val wire = event.track ?: return@launch
            val resolvedVid = wire.youtubeVideoId
                ?: findVerifiedYouTubeSearchMatch(wire.title, wire.artist, wire.durationSec)?.youtubeVideoId
            val targetTrack = wireTrackToAudraTrack(wire.copy(youtubeVideoId = resolvedVid))
            val targetQueue = event.queue.map { wireTrackToAudraTrack(it) }
            val fullList = (listOf(targetTrack) + targetQueue).distinctBy { it.id }

            val elapsedMs = if (event.isPlaying) {
                (System.currentTimeMillis() - event.sentAtMs).coerceIn(0L, 12_000L)
            } else 0L
            val maxDurMs = (targetTrack.durationSec.takeIf { it > 0 } ?: 86_400) * 1000L
            val resumePosMs = (event.positionMs + elapsedMs).coerceIn(0L, maxDurMs)

            pendingTransferSeekMs = resumePosMs
            pendingTransferPlayWhenReady = event.isPlaying

            _uiState.update {
                it.copy(
                    shuffleEnabled = event.shuffle,
                    repeatMode = runCatching { RepeatMode.valueOf(event.repeatMode) }.getOrDefault(it.repeatMode),
                    snackbarMessage = "Resumed from ${event.fromDeviceName}"
                )
            }
            audraConnectClient.setLocalAsActiveDevice()
            playTrack(
                track = targetTrack,
                newQueue = fullList,
                sourceLabel = event.queueLabel.ifBlank { "Audra Connect" },
                bypassRemoteForward = true
            )
        }
    }

    private fun handleIncomingConnectCommand(cmd: ConnectRemoteCommandEvent) {
        viewModelScope.launch {
            when (cmd.action.uppercase()) {
                "PLAY" -> {
                    if (controller?.isPlaying != true) togglePlayPause(bypassRemoteForward = true)
                }
                "PAUSE" -> {
                    if (controller?.isPlaying == true) togglePlayPause(bypassRemoteForward = true)
                }
                "TOGGLE_PLAY" -> togglePlayPause(bypassRemoteForward = true)
                "NEXT" -> advanceToNextTrack(fromAutoAdvance = false, bypassRemoteForward = true)
                "PREVIOUS" -> skipPrevious(bypassRemoteForward = true)
                "SEEK" -> seekToSeconds((cmd.positionMs / 1000L).toInt(), bypassRemoteForward = true)
                "SET_VOLUME" -> {
                    if (cmd.volume in 0..100) {
                        setLocalVolumePercent(cmd.volume)
                        broadcastLocalConnectState(forceRelay = true)
                    }
                }
                "SET_SHUFFLE" -> {
                    val desired = cmd.shuffle
                    if (desired != null && desired != _uiState.value.shuffleEnabled) {
                        toggleShuffle()
                        broadcastLocalConnectState(forceRelay = false)
                    }
                }
                "SET_REPEAT" -> {
                    val desired = cmd.repeatMode?.let { runCatching { RepeatMode.valueOf(it) }.getOrNull() }
                    if (desired != null && desired != _uiState.value.repeatMode) {
                        _uiState.update { it.copy(repeatMode = desired) }
                        controller?.repeatMode = if (desired == RepeatMode.ONE) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                        broadcastLocalConnectState(forceRelay = false)
                    }
                }
                "PLAY_TRACK" -> {
                    val wire = cmd.track ?: return@launch
                    val resolvedVid = wire.youtubeVideoId
                        ?: findVerifiedYouTubeSearchMatch(wire.title, wire.artist, wire.durationSec)?.youtubeVideoId
                    val track = wireTrackToAudraTrack(wire.copy(youtubeVideoId = resolvedVid))
                    val q = cmd.queue.map { wireTrackToAudraTrack(it) }
                    val list = if (q.isNotEmpty()) (listOf(track) + q).distinctBy { it.id } else null
                    audraConnectClient.setLocalAsActiveDevice()
                    playTrack(
                        track = track,
                        newQueue = list,
                        sourceLabel = cmd.queueLabel ?: "Audra Connect",
                        bypassRemoteForward = true
                    )
                }
                "ADD_TO_QUEUE" -> {
                    val wire = cmd.track ?: return@launch
                    addToQueueEnd(wireTrackToAudraTrack(wire))
                    broadcastLocalConnectState(forceRelay = false)
                }
            }
        }
    }

    fun showToast(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    private fun handleIncomingListenTogetherSync(sync: IncomingSyncEvent) {
        viewModelScope.launch {
            val cur = _uiState.value
            val sameTrack = (sync.youtubeVideoId != null && cur.currentTrack.youtubeVideoId == sync.youtubeVideoId) ||
                (cur.currentTrack.title.equals(sync.title, ignoreCase = true) && cur.currentTrack.artist.equals(sync.artist, ignoreCase = true))

            if (sameTrack) {
                val drift = kotlin.math.abs(cur.positionSec - sync.expectedPositionSec)
                if (drift > 2) {
                    seekToSeconds(sync.expectedPositionSec)
                }
                val mc = controller
                if (mc != null) {
                    if (sync.isPlaying && !mc.isPlaying) mc.play()
                    else if (!sync.isPlaying && mc.isPlaying) mc.pause()
                }
            } else {
                // Match track via videoId or search YouTube Music automatically
                val resolvedVid = sync.youtubeVideoId ?: ytMusicClient
                    .searchSongs("${sync.title} ${sync.artist}", limit = 1)
                    .firstOrNull()?.youtubeVideoId

                if (resolvedVid != null) {
                    val syncedTrack = Track(
                        id = "yt_$resolvedVid",
                        title = sync.title,
                        artist = sync.artist,
                        album = sync.album,
                        albumId = "lt_room",
                        durationSec = sync.durationSec,
                        source = AudioSource.YOUTUBE_MUSIC,
                        format = AudioFormatInfo("OPUS", null, 48000, 160, QualityTier.HIGH_RES_STREAM, false),
                        artwork = ArtworkSpec(
                            primaryColor = androidx.compose.ui.graphics.Color(0xFF47D7FF),
                            secondaryColor = androidx.compose.ui.graphics.Color(0xFF102A43),
                            accentColor = androidx.compose.ui.graphics.Color(0xFF9B7BFF),
                            style = ArtworkStyle.ORBITAL_RINGS,
                            monogram = sync.title.take(2).uppercase(),
                            imageUri = sync.artworkUrl
                        ),
                        youtubeVideoId = resolvedVid
                    )
                    playTrack(syncedTrack, listOf(syncedTrack))
                    delay(1200L)
                    if (sync.expectedPositionSec > 2) {
                        seekToSeconds(sync.expectedPositionSec)
                    }
                    if (!sync.isPlaying) {
                        controller?.pause()
                    }
                }
            }
        }
    }

    fun signOutYouTubeMusic() {
        ytMusicClient.authCookie = null
        cachedYtLikedTracks = emptyList()
        cachedYtPlaylists = emptyList()
        cachedYtPlaylistTracksMap.clear()

        expireDomainCookies(
            "https://music.youtube.com",
            "https://www.youtube.com",
            "https://m.youtube.com",
            "https://youtube.com",
            "https://accounts.google.com"
        )

        viewModelScope.launch {
            preferences.clearYouTubeAccount()
            _uiState.update { state ->
                state.copy(
                    settings = state.settings.copy(
                        ytMusicSignedIn = false,
                        ytAccount = null
                    ),
                    ytLikedCount = 0,
                    ytPlaylistCount = 0,
                    snackbarMessage = "Signed out of YouTube Music"
                )
            }
            rebuildMergedLibrary()
            refreshExploreTracks()
        }
    }

    fun refreshExploreTracks() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingExplore = true) }
            loadExploreDataInternal()
            _uiState.update { it.copy(isLoadingExplore = false) }
        }
    }

    /**
     * YouTube Music–style pull-to-refresh for Home:
     * Fetches fresh personalized Home recommendations, rotates taste-seeded Song Radio picks
     * from recent history/liked songs, refreshes active inline mood filters, and rotates fresh
     * tracks to the front of Quick Picks every single time the user pulls to refresh.
     */
    fun refreshHomeFeed(localTabActive: Boolean = false) {
        homeRefreshJob?.cancel()
        homeRefreshJob = viewModelScope.launch {
            _uiState.update { it.copy(isRefreshingHome = true) }
            val pullIndex = ++homeRefreshCounter
            val currentState = _uiState.value

            try {
                // Local-only mode or Local filter chip: rescan device storage & shuffle local picks
                if (localTabActive || currentState.settings.localOnlyMode) {
                    if (currentState.hasAudioPermission) {
                        scanLocalLibraryInternal(silent = true)
                    }
                    val shuffledLocal = cachedLocalTracks.shuffled()
                    if (shuffledLocal.isNotEmpty()) {
                        _uiState.update { it.copy(homeQuickPicks = shuffledLocal.take(20)) }
                    }
                    return@launch
                }

                // If an inline Home Mood pill is active, force-refresh that mood's live playlists & tracks
                val activeMood = currentState.selectedHomeMood
                if (activeMood != null) {
                    val (shelves, rawTracks) = coroutineScope {
                        val shelvesDef = async { ytMusicClient.fetchMoodGenreCategory(activeMood.browseId, activeMood.params) }
                        val moodQuery = when (pullIndex % 3) {
                            1 -> "${activeMood.title} best songs"
                            2 -> "${activeMood.title} mix hits"
                            else -> "${activeMood.title} popular hits"
                        }
                        val tracksDef = async { ytMusicClient.searchSongs(moodQuery, limit = 18) }
                        shelvesDef.await() to tracksDef.await()
                    }
                    val downloadedById = downloadManager.downloadedTracks.value.associateBy { it.id }
                    val enriched = rawTracks.shuffled().map { t ->
                        downloadedById[t.id] ?: t.copy(isFavorite = t.id in currentFavoriteIds)
                    }
                    if (shelves.isNotEmpty() || enriched.isNotEmpty()) {
                        cachedMoodCategoryMap[activeMood.params] = shelves to enriched
                        _uiState.update { st ->
                            if (st.selectedHomeMood?.params != activeMood.params) st
                            else st.copy(
                                homeMoodShelves = shelves.ifEmpty { st.homeMoodShelves },
                                homeMoodTracks = enriched.ifEmpty { st.homeMoodTracks }
                            )
                        }
                    }
                    return@launch
                }

                // Build diverse rotating seed tracks from the user's listening taste (history, liked, current, charts)
                val seedPool = buildList {
                    if (currentState.hasActiveTrack) add(currentState.currentTrack)
                    addAll(currentState.history.take(14))
                    addAll(cachedYtLikedTracks.take(16))
                    addAll(currentState.exploreTracks.take(12))
                }.mapNotNull { track ->
                    val vid = track.youtubeVideoId
                        ?: track.spotifyUri?.let { spotifyToYtVideoCache[it] }
                    if (!vid.isNullOrBlank()) vid else null
                }.distinct()

                val chosenSeeds = if (seedPool.isNotEmpty()) {
                    val firstIdx = (pullIndex * 2) % seedPool.size
                    val secondIdx = (firstIdx + 1) % seedPool.size
                    listOf(seedPool[firstIdx], seedPool[secondIdx]).distinct()
                } else emptyList()

                val cookie = ytMusicClient.authCookie
                val (ytHomePicks, radioPicks, freshReleases) = coroutineScope {
                    val homeDef = async {
                        if (!cookie.isNullOrBlank()) {
                            ytMusicClient.fetchHomeRecommendations(cookie, limit = 24)
                        } else {
                            ytMusicClient.fetchTrendingExplore()
                        }
                    }
                    val radioDefs = chosenSeeds.map { seedVid ->
                        async { ytMusicClient.fetchSongRadio(seedVid, limit = 14) }
                    }
                    val releasesDef = async { ytMusicClient.fetchCountryNewReleases() }

                    val homeList = homeDef.await()
                    val radioList = radioDefs.flatMap { it.await() }
                    val relList = releasesDef.await()
                    Triple(homeList, radioList, relList)
                }

                // If Explore wasn't loaded yet (e.g. opened offline then reconnected), refresh full Explore too
                if (_uiState.value.exploreTracks.isEmpty()) {
                    loadExploreDataInternal()
                }

                val downloadedById = downloadManager.downloadedTracks.value.associateBy { it.id }
                val previousFrontIds = _uiState.value.homeQuickPicks.take(8).map { it.id }.toSet()
                val combined = (radioPicks.shuffled() + ytHomePicks.shuffled() + _uiState.value.exploreTracks.shuffled())
                    .filter { !it.youtubeVideoId.isNullOrBlank() || !it.mediaUri.isNullOrBlank() }
                    .distinctBy { it.youtubeVideoId ?: it.id }
                    .map { t -> downloadedById[t.id] ?: t.copy(isFavorite = t.id in currentFavoriteIds) }

                // Put brand-new recommendations ahead of anything that was already at the top of Quick Picks
                val (brandNew, seenEarlier) = combined.partition { it.id !in previousFrontIds }
                val freshQuickPicks = (brandNew + seenEarlier).take(24)

                _uiState.update { st ->
                    val rotatedReleases = if (freshReleases.isNotEmpty()) {
                        val shift = pullIndex % freshReleases.size.coerceAtLeast(1)
                        freshReleases.drop(shift) + freshReleases.take(shift)
                    } else st.exploreNewReleases
                    st.copy(
                        homeQuickPicks = freshQuickPicks.ifEmpty { st.homeQuickPicks },
                        exploreNewReleases = rotatedReleases
                    )
                }
                if (freshQuickPicks.isNotEmpty()) {
                    rebuildMergedLibrary()
                }
            } finally {
                _uiState.update { it.copy(isRefreshingHome = false) }
            }
        }
    }

    private suspend fun loadExploreDataInternal() {
        val code = _uiState.value.countryCode.ifBlank { "US" }
        val countryName = _uiState.value.countryName.ifBlank { code }

        val (countryTop20, globalTop20, ytTop100Pair, curatedPlaylists, newReleases, moodsAndGenres) = coroutineScope {
            val countryTop20Def = async { spotifyClient.fetchCountryTopChart(code, countryName, limit = 20) }
            val globalTop20Def = async { spotifyClient.fetchGlobalTopChart(limit = 20) }
            val ytTop100Def = async { ytMusicClient.fetchCountryTopSongsCatalog(countryName, limit = 50) }
            val curatedDef = async { ytMusicClient.fetchCuratedCountryPlaylists(countryName, limit = 3) }
            val releasesDef = async { ytMusicClient.fetchCountryNewReleases() }
            val moodsDef = async { ytMusicClient.fetchMoodsAndGenres() }
            ExploreFetchBundle(
                countryTop20 = countryTop20Def.await(),
                globalTop20 = globalTop20Def.await(),
                ytTop100 = ytTop100Def.await(),
                curated = curatedDef.await(),
                releases = releasesDef.await(),
                moodsAndGenres = moodsDef.await()
            )
        }

        val (ytTop100Col, ytTop100Tracks) = ytTop100Pair
        val downloadedById = downloadManager.downloadedTracks.value.associateBy { it.id }

        // Cache official YouTube Top 100 Songs tracks if available
        if (ytTop100Col?.ytBrowseId != null && ytTop100Tracks.isNotEmpty()) {
            cachedYtPlaylistTracksMap[ytTop100Col.ytBrowseId] = ytTop100Tracks
        }

        // Build primary Top 20 Hits list for the user's country (real studio hits, never amateur covers!)
        val fallbackExplore = if (countryTop20 == null && ytTop100Tracks.isEmpty()) {
            ytMusicClient.fetchTrendingExplore().take(20)
        } else emptyList()
        val initialTop20Tracks = (countryTop20?.tracks ?: ytTop100Tracks.take(20).ifEmpty { fallbackExplore }).map { t ->
            downloadedById[t.id] ?: t.copy(isFavorite = t.id in currentFavoriteIds)
        }
        countryTop20?.collection?.spotifyPlaylistId?.let { spId ->
            cachedSpotifyPlaylistTracksMap[spId] = initialTop20Tracks
        }
        globalTop20?.let { g ->
            g.collection.spotifyPlaylistId?.let { spId ->
                if (!cachedSpotifyPlaylistTracksMap.containsKey(spId)) {
                    cachedSpotifyPlaylistTracksMap[spId] = g.tracks.map { t ->
                        downloadedById[t.id] ?: t.copy(isFavorite = t.id in currentFavoriteIds)
                    }
                }
            }
        }

        val primaryTop20Collection = countryTop20?.collection
            ?: ytTop100Col?.copy(
                id = "chart_top20_${code.lowercase()}",
                title = "Top 20 Hits — $countryName",
                subtitle = "Top 20 Songs · $countryName",
                description = "Today's Top 20 hit songs in $countryName.",
                trackIds = initialTop20Tracks.map { it.id }
            )

        val chartsList = buildList {
            if (primaryTop20Collection != null) add(primaryTop20Collection)
            if (globalTop20 != null && globalTop20.collection.id != primaryTop20Collection?.id) {
                add(globalTop20.collection)
            }
            if (ytTop100Col != null) add(ytTop100Col)
            addAll(curatedPlaylists)
        }.distinctBy { it.id }

        // Show Top 20 immediately so UI is instant
        _uiState.update {
            it.copy(
                exploreTracks = initialTop20Tracks.ifEmpty { it.exploreTracks },
                exploreNewReleases = newReleases.ifEmpty { it.exploreNewReleases },
                exploreCharts = chartsList.ifEmpty { it.exploreCharts },
                exploreMoodsAndGenres = moodsAndGenres.ifEmpty { it.exploreMoodsAndGenres }
            )
        }
        rebuildMergedLibrary()

        // Enrich Top 20 country tracks with individual high-res album art & pre-resolved YouTube videoIds
        if (countryTop20 != null && initialTop20Tracks.isNotEmpty()) {
            val enrichedTop20 = enrichChartTracksWithYouTube(initialTop20Tracks, ytTop100Tracks).map { t ->
                downloadedById[t.id] ?: t.copy(isFavorite = t.id in currentFavoriteIds)
            }
            countryTop20.collection.spotifyPlaylistId?.let { spId ->
                cachedSpotifyPlaylistTracksMap[spId] = enrichedTop20
            }
            _uiState.update { it.copy(exploreTracks = enrichedTop20) }
            rebuildMergedLibrary()
        }

        // Seed initial personalized Home Quick Picks quietly if none have been populated yet
        if (_uiState.value.homeQuickPicks.isEmpty() && !_uiState.value.settings.localOnlyMode) {
            viewModelScope.launch {
                val cookie = ytMusicClient.authCookie
                val personalized = if (!cookie.isNullOrBlank()) {
                    ytMusicClient.fetchHomeRecommendations(cookie, limit = 18)
                } else emptyList()
                val seedVid = _uiState.value.history.firstOrNull()?.youtubeVideoId
                    ?: _uiState.value.exploreTracks.firstOrNull()?.youtubeVideoId
                val radio = if (!seedVid.isNullOrBlank()) {
                    ytMusicClient.fetchSongRadio(seedVid, limit = 12)
                } else emptyList()
                val seeded = (personalized + radio + _uiState.value.exploreTracks)
                    .filter { !it.youtubeVideoId.isNullOrBlank() || !it.mediaUri.isNullOrBlank() }
                    .distinctBy { it.youtubeVideoId ?: it.id }
                    .map { t -> downloadedById[t.id] ?: t.copy(isFavorite = t.id in currentFavoriteIds) }
                    .take(24)
                if (seeded.isNotEmpty()) {
                    _uiState.update { st ->
                        if (st.homeQuickPicks.isEmpty()) st.copy(homeQuickPicks = seeded) else st
                    }
                }
            }
        }

        // Also enrich Global Top 20 artwork quietly in the background
        if (globalTop20 != null && globalTop20.collection.id != primaryTop20Collection?.id) {
            viewModelScope.launch {
                val enrichedGlobal = enrichChartTracksWithYouTube(globalTop20.tracks, emptyList()).map { t ->
                    downloadedById[t.id] ?: t.copy(isFavorite = t.id in currentFavoriteIds)
                }
                globalTop20.collection.spotifyPlaylistId?.let { spId ->
                    cachedSpotifyPlaylistTracksMap[spId] = enrichedGlobal
                }
                rebuildMergedLibrary()
            }
        }
    }

    private suspend fun enrichChartTracksWithYouTube(
        tracks: List<Track>,
        ytCatalog: List<Track>
    ): List<Track> = coroutineScope {
        // Step 1: Fetch exact authoritative per-track Spotify covers via oEmbed (keyed by unique Spotify track ID)
        val tracksWithExactCovers = spotifyClient.enrichTracksWithOEmbedCovers(tracks)

        val cleanCatalog = ytCatalog.filterNot { yt ->
            val lower = yt.title.lowercase()
            lower.contains("official video") ||
                lower.contains("lyric video") ||
                lower.contains("visualizer") ||
                lower.contains("(cover)")
        }

        val sem = Semaphore(permits = 4)
        tracksWithExactCovers.map { track ->
            async {
                if (!track.youtubeVideoId.isNullOrBlank() && isReliablePerTrackCover(track.artwork.imageUri)) {
                    return@async track
                }
                val ytMatch = findVerifiedCatalogMatch(track, cleanCatalog)
                    ?: sem.withPermit {
                        findVerifiedYouTubeSearchMatch(track.title, track.artist, track.durationSec)
                    }

                if (ytMatch?.youtubeVideoId != null) {
                    track.spotifyUri?.let { uri -> spotifyToYtVideoCache[uri] = ytMatch.youtubeVideoId }
                    // Prefer authoritative per-track Spotify cover when present; otherwise use verified YouTube cover
                    val chosenCover = if (isReliablePerTrackCover(track.artwork.imageUri)) {
                        track.artwork.imageUri
                    } else {
                        ytMatch.artwork.imageUri ?: track.artwork.imageUri
                    }
                    track.copy(
                        youtubeVideoId = ytMatch.youtubeVideoId,
                        artwork = track.artwork.copy(imageUri = chosenCover)
                    )
                } else {
                    track
                }
            }
        }.map { it.await() }
    }

    private fun findVerifiedCatalogMatch(track: Track, catalog: List<Track>): Track? {
        if (catalog.isEmpty()) return null
        val targetArtists = splitChartArtists(track.artist)
        var best: Track? = null
        var bestScore = Int.MIN_VALUE

        for (candidate in catalog) {
            val score = scoreYouTubeCandidate(
                targetTitle = track.title,
                targetArtists = targetArtists,
                expectedDurationSec = track.durationSec,
                candidate = candidate,
                rankBonus = 0,
                fromSongsTab = true
            )
            if (score > bestScore) {
                bestScore = score
                best = candidate
            }
        }
        return if (bestScore >= 85) best else null
    }

    private suspend fun findVerifiedYouTubeSearchMatch(
        title: String,
        artist: String,
        expectedDurationSec: Int = 0
    ): Track? {
        val targetArtists = splitChartArtists(artist)
        val primaryArtist = artist
            .split(Regex("""\s*,\s*|\s+&\s+|\s+(?:feat\.?|ft\.?|featuring)\s+""", RegexOption.IGNORE_CASE))
            .firstOrNull { it.isNotBlank() }
            ?.trim()
            ?: artist.trim()
        val fullArtistsQuery = artist
            .split(Regex("""\s*,\s*|\s+&\s+"""))
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString(" ")
            .ifBlank { primaryArtist }

        var bestTrack: Track? = null
        var bestScore = Int.MIN_VALUE
        val seenVideoIds = mutableSetOf<String>()

        fun evaluateBatch(candidates: List<Track>, fromSongsTab: Boolean) {
            for ((index, candidate) in candidates.withIndex()) {
                val vid = candidate.youtubeVideoId?.takeIf { it.isNotBlank() } ?: continue
                if (!seenVideoIds.add(vid)) continue
                val rankBonus = ((8 - index).coerceAtLeast(0)) * 2
                val score = scoreYouTubeCandidate(
                    targetTitle = title,
                    targetArtists = targetArtists,
                    expectedDurationSec = expectedDurationSec,
                    candidate = candidate,
                    rankBonus = rankBonus,
                    fromSongsTab = fromSongsTab
                )
                if (score > bestScore) {
                    bestScore = score
                    bestTrack = candidate
                }
            }
        }

        // Stage 1: Official YouTube Music Songs search (fast path — 1 call for 95%+ of tracks)
        val songsPrimary = ytMusicClient.searchSongs("$title $primaryArtist", limit = 8)
        evaluateBatch(songsPrimary, fromSongsTab = true)
        if (bestScore >= 115 && bestTrack != null) return bestTrack

        // Stage 2: Unfiltered YT Music search (captures Top Result card, Songs & Official Audio/Videos)
        val generalQuery = if (fullArtistsQuery.equals(primaryArtist, ignoreCase = true)) {
            "$title $primaryArtist"
        } else {
            "$title $fullArtistsQuery"
        }
        val general = ytMusicClient.searchGeneral(generalQuery, limit = 10)
        general.topResultTrack?.let { top ->
            evaluateBatch(listOf(top), fromSongsTab = !general.topResultIsVideo)
        }
        evaluateBatch(general.songs, fromSongsTab = true)
        evaluateBatch(general.videos, fromSongsTab = false)
        if (bestScore >= 105 && bestTrack != null) return bestTrack

        // Stage 3: Videos tab + standard YouTube fallback (for viral/indie/regional official audios)
        val videos = ytMusicClient.searchVideos("$title $primaryArtist", limit = 8)
        evaluateBatch(videos, fromSongsTab = false)
        if (bestScore < 85) {
            val ytFallback = ytMusicClient.searchYouTubeFallback("$title $primaryArtist official audio", limit = 8)
            evaluateBatch(ytFallback, fromSongsTab = false)
        }

        // Strict threshold: NEVER accept a different song by the same artist without a real title match
        return if (bestScore >= 75) bestTrack else null
    }

    private fun scoreYouTubeCandidate(
        targetTitle: String,
        targetArtists: List<String>,
        expectedDurationSec: Int,
        candidate: Track,
        rankBonus: Int,
        fromSongsTab: Boolean
    ): Int {
        val normTarget = normalizeChartKey(targetTitle)
        if (normTarget.isBlank()) return Int.MIN_VALUE
        val compactTarget = normTarget.replace(" ", "")

        val normCandTitle = normalizeChartKey(candidate.title)
        val rawCandAlpha = normalizeChartKeyPreservingParens(candidate.title)
        if (normCandTitle.isBlank() && rawCandAlpha.isBlank()) return Int.MIN_VALUE
        val compactCandTitle = normCandTitle.replace(" ", "")
        val compactRawCandTitle = rawCandAlpha.replace(" ", "")

        // 1. HARD REQUIREMENT: Candidate title MUST genuinely match the requested song title.
        // Prevents ever substituting a different song by the same artist!
        val titleScore = computeTitleMatchScore(
            normTarget = normTarget,
            compactTarget = compactTarget,
            normCand = normCandTitle,
            compactCand = compactCandTitle,
            rawCandAlpha = rawCandAlpha,
            compactRawCand = compactRawCandTitle
        )
        if (titleScore <= 0) return Int.MIN_VALUE

        // 2. HARD REQUIREMENT: Verify artist credit (checks ALL co-artists against both candidate artist & video title)
        val artistScore = computeArtistMatchScore(
            targetArtists = targetArtists,
            candArtistRaw = candidate.artist,
            candTitleRaw = candidate.title
        )
        if (targetArtists.isNotEmpty() && artistScore <= 0) return Int.MIN_VALUE

        // 3. Duration sanity check (when Spotify / caller supplies expected duration)
        var durationScore = 0
        if (expectedDurationSec in 30..900 && candidate.durationSec > 0) {
            val diff = kotlin.math.abs(candidate.durationSec - expectedDurationSec)
            // Hard reject nonstop playlists / full albums / ultra-short clips
            if ((candidate.durationSec > expectedDurationSec * 2 && diff > 90) ||
                (candidate.durationSec < expectedDurationSec / 2 && diff > 45)
            ) {
                return Int.MIN_VALUE
            }
            durationScore = when {
                diff <= 5 -> 24
                diff <= 14 -> 12
                diff <= 25 -> 4
                diff > 45 -> -32
                else -> 0
            }
        }

        // 4. Variant & hygiene scoring (prefer official studio audio over covers, karaoke, live, sped up, remixes)
        val targetLower = targetTitle.lowercase()
        val candLower = "${candidate.title} ${candidate.artist}".lowercase()
        var variantScore = if (fromSongsTab) 14 else 0
        if (candLower.contains("official audio")) variantScore += 12

        val wantsInstrumental = targetLower.contains("instrumental") || targetLower.contains("karaoke")
        val wantsCover = targetLower.contains("cover")
        val wantsSpedSlowed = targetLower.contains("sped up") || targetLower.contains("slowed") || targetLower.contains("nightcore")
        val wantsRemix = targetLower.contains("remix") || targetLower.contains("mashup")
        val wantsLive = targetLower.contains("live")

        if (!wantsInstrumental && (candLower.contains("instrumental") || candLower.contains("karaoke") || candLower.contains("8d audio"))) {
            variantScore -= 65
        }
        if (!wantsCover && (candLower.contains("(cover)") || candLower.contains(" cover") || candLower.contains("acoustic cover") || candLower.contains("piano cover"))) {
            variantScore -= 60
        }
        if (!wantsSpedSlowed && (candLower.contains("sped up") || candLower.contains("slowed") || candLower.contains("nightcore"))) {
            variantScore -= 55
        }
        if (!wantsRemix && (candLower.contains("remix") || candLower.contains("mashup") || candLower.contains("bootleg"))) {
            variantScore -= 48
        }
        if (!wantsLive && (candLower.contains("live performance") || candLower.contains("live at ") || candLower.contains("(live)") || candLower.contains("[live]"))) {
            variantScore -= 38
        }
        if (candLower.contains("lyrics") || candLower.contains("lyric video") || candLower.contains("tiktok")) {
            variantScore -= 14
        }
        if (candLower.contains("nonstop") || candLower.contains("best songs playlist") || candLower.contains("full album")) {
            return Int.MIN_VALUE
        }

        return titleScore + artistScore + durationScore + variantScore + rankBonus
    }

    private fun computeTitleMatchScore(
        normTarget: String,
        compactTarget: String,
        normCand: String,
        compactCand: String,
        rawCandAlpha: String,
        compactRawCand: String
    ): Int {
        // Exact match (handles "Weng Weng", "Weng-Weng", "Wengweng" identically!)
        if (normCand == normTarget ||
            rawCandAlpha == normTarget ||
            (compactTarget.length >= 3 && (compactCand == compactTarget || compactRawCand == compactTarget))
        ) {
            return 76
        }

        // Whole-word phrase containment (e.g. "Uncle Dags - WENG-WENG (feat. Gaspari) [Official Audio]")
        val paddedCand = " $normCand "
        val paddedRawCand = " $rawCandAlpha "
        val paddedTarget = " $normTarget "
        if (normTarget.length >= 2 && (paddedCand.contains(paddedTarget) || paddedRawCand.contains(paddedTarget))) {
            return 58
        }

        // Space-insensitive containment for joined/split titles >= 5 chars (e.g. "wengweng" inside "uncledagswengweng")
        if (compactTarget.length >= 5 && (compactCand.contains(compactTarget) || compactRawCand.contains(compactTarget))) {
            return 52
        }

        // Reverse whole-word containment ONLY when candidate covers most of the target title (e.g. missing subtitle)
        if (normCand.length >= 4 && paddedTarget.contains(" $normCand ") &&
            normCand.length.toFloat() / normTarget.length.coerceAtLeast(1) >= 0.55f
        ) {
            return 44
        }

        // Strict token coverage fallback (requires >= 65% of target words to match whole words in candidate)
        val rawTokens = normTarget.split(" ").filter { it.isNotBlank() }
        val sigTokens = rawTokens.filter { it.length >= 2 }.ifEmpty { rawTokens }
        if (sigTokens.isEmpty()) return 0
        val candWords = (normCand.split(" ") + rawCandAlpha.split(" ")).filter { it.isNotBlank() }.toSet()
        val matchedCount = sigTokens.count { it in candWords }
        val coverage = matchedCount.toFloat() / sigTokens.size.toFloat()
        return if (matchedCount >= 1 && (sigTokens.size == 1 && matchedCount == 1 || coverage >= 0.65f)) {
            (coverage * 46f).toInt()
        } else {
            0
        }
    }

    private fun computeArtistMatchScore(
        targetArtists: List<String>,
        candArtistRaw: String,
        candTitleRaw: String
    ): Int {
        if (targetArtists.isEmpty()) return 20
        val normCandArtist = normalizeChartKeyPreservingParens(candArtistRaw)
        val compactCandArtist = normCandArtist.replace(" ", "")
        val paddedCandArtist = " $normCandArtist "

        val normCandTitle = normalizeChartKeyPreservingParens(candTitleRaw)
        val compactCandTitle = normCandTitle.replace(" ", "")
        val paddedCandTitle = " $normCandTitle "

        fun matchesIn(artistNorm: String, paddedHaystack: String, compactHaystack: String): Boolean {
            if (artistNorm.isBlank()) return false
            if (paddedHaystack.contains(" $artistNorm ")) return true
            val compactArtist = artistNorm.replace(" ", "")
            if (compactArtist.length >= 4 && compactHaystack.contains(compactArtist)) return true
            return false
        }

        var matchedInArtistCount = 0
        var primaryInArtist = false
        var primaryInTitle = false
        var anyInTitle = false

        targetArtists.forEachIndexed { idx, ta ->
            val inArt = matchesIn(ta, paddedCandArtist, compactCandArtist)
            val inTitle = matchesIn(ta, paddedCandTitle, compactCandTitle)
            if (inArt) {
                matchedInArtistCount++
                if (idx == 0) primaryInArtist = true
            }
            if (inTitle) {
                anyInTitle = true
                if (idx == 0) primaryInTitle = true
            }
        }

        if (primaryInArtist) {
            return 58 + ((matchedInArtistCount - 1).coerceAtLeast(0) * 10)
        }
        if (matchedInArtistCount > 0) {
            // Featured / co-artist matched in candidate artist (e.g. Spotify "Uncle Dags, Gaspari" vs YT "gaspari & Uncle Dags")
            val bonus = if (primaryInTitle) 10 else 0
            return 48 + ((matchedInArtistCount - 1).coerceAtLeast(0) * 8) + bonus
        }
        if (primaryInTitle || anyInTitle) {
            // Official video uploaded by label channel (e.g. "Uncle Dags - WENG-WENG" on "GREENHOUSE RECORDS")
            return if (primaryInTitle) 40 else 32
        }

        // Last-chance multi-word token overlap for slightly stylized artist names (require >= 60% of primary artist words)
        val primaryTokens = targetArtists.first().split(" ").filter { it.length >= 2 }
        if (primaryTokens.isNotEmpty()) {
            val haystackWords = (normCandArtist.split(" ") + normCandTitle.split(" ")).filter { it.isNotBlank() }.toSet()
            val hits = primaryTokens.count { it in haystackWords }
            if (hits.toFloat() / primaryTokens.size >= 0.6f) {
                return 24
            }
        }

        return 0
    }

    private fun splitChartArtists(raw: String): List<String> {
        return raw
            .split(Regex("""\s*,\s*|\s+&\s+|\s+[xX×]\s+|\s+(?:feat\.?|ft\.?|featuring)\s+|•|·""", RegexOption.IGNORE_CASE))
            .map { normalizeChartKeyPreservingParens(it) }
            .filter { it.isNotBlank() }
            .distinct()
    }

    private fun normalizeChartKey(raw: String): String {
        val stripped = raw
            .lowercase()
            .replace(Regex("""\([^)]*\)"""), " ")
            .replace(Regex("""\[[^\]]*]"""), " ")
            .replace(Regex("""[^a-z0-9]+"""), " ")
            .trim()
        return stripped.ifBlank { normalizeChartKeyPreservingParens(raw) }
    }

    private fun normalizeChartKeyPreservingParens(raw: String): String {
        return raw
            .lowercase()
            .replace(Regex("""[^a-z0-9]+"""), " ")
            .trim()
    }

    fun openMoodGenreCategory(item: MoodGenreItem) {
        moodCategoryJob?.cancel()
        val cached = cachedMoodCategoryMap[item.params]
        if (cached != null) {
            _uiState.update {
                it.copy(
                    activeMoodCategory = item,
                    moodCategoryShelves = cached.first,
                    moodCategoryTracks = cached.second,
                    isLoadingMoodCategory = false
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                activeMoodCategory = item,
                moodCategoryShelves = emptyList(),
                moodCategoryTracks = emptyList(),
                isLoadingMoodCategory = true
            )
        }

        moodCategoryJob = viewModelScope.launch {
            val (shelves, rawTracks) = coroutineScope {
                val shelvesDef = async { ytMusicClient.fetchMoodGenreCategory(item.browseId, item.params) }
                val tracksDef = async { ytMusicClient.searchSongs("${item.title} popular hits", limit = 12) }
                shelvesDef.await() to tracksDef.await()
            }
            val downloadedById = downloadManager.downloadedTracks.value.associateBy { it.id }
            val enrichedTracks = rawTracks.map { t ->
                downloadedById[t.id] ?: t.copy(isFavorite = t.id in currentFavoriteIds)
            }
            if (shelves.isNotEmpty() || enrichedTracks.isNotEmpty()) {
                cachedMoodCategoryMap[item.params] = shelves to enrichedTracks
            }
            _uiState.update { state ->
                if (state.activeMoodCategory?.params != item.params) state
                else state.copy(
                    moodCategoryShelves = shelves,
                    moodCategoryTracks = enrichedTracks,
                    isLoadingMoodCategory = false
                )
            }
        }
    }

    fun closeMoodGenreCategory() {
        moodCategoryJob?.cancel()
        _uiState.update {
            it.copy(
                activeMoodCategory = null,
                isLoadingMoodCategory = false
            )
        }
    }

    fun selectHomeMood(item: MoodGenreItem?) {
        homeMoodJob?.cancel()
        if (item == null || _uiState.value.selectedHomeMood?.params == item.params) {
            _uiState.update {
                it.copy(
                    selectedHomeMood = null,
                    homeMoodShelves = emptyList(),
                    homeMoodTracks = emptyList(),
                    isLoadingHomeMood = false
                )
            }
            return
        }

        val cached = cachedMoodCategoryMap[item.params]
        if (cached != null) {
            _uiState.update {
                it.copy(
                    selectedHomeMood = item,
                    homeMoodShelves = cached.first,
                    homeMoodTracks = cached.second,
                    isLoadingHomeMood = false
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                selectedHomeMood = item,
                homeMoodShelves = emptyList(),
                homeMoodTracks = emptyList(),
                isLoadingHomeMood = true
            )
        }

        homeMoodJob = viewModelScope.launch {
            val (shelves, rawTracks) = coroutineScope {
                val shelvesDef = async { ytMusicClient.fetchMoodGenreCategory(item.browseId, item.params) }
                val tracksDef = async { ytMusicClient.searchSongs("${item.title} popular hits", limit = 16) }
                shelvesDef.await() to tracksDef.await()
            }
            val downloadedById = downloadManager.downloadedTracks.value.associateBy { it.id }
            val enrichedTracks = rawTracks.map { t ->
                downloadedById[t.id] ?: t.copy(isFavorite = t.id in currentFavoriteIds)
            }
            if (shelves.isNotEmpty() || enrichedTracks.isNotEmpty()) {
                cachedMoodCategoryMap[item.params] = shelves to enrichedTracks
            }
            _uiState.update { state ->
                if (state.selectedHomeMood?.params != item.params) state
                else state.copy(
                    homeMoodShelves = shelves,
                    homeMoodTracks = enrichedTracks,
                    isLoadingHomeMood = false
                )
            }
        }
    }

    private data class ExploreFetchBundle(
        val countryTop20: com.audra.music.data.remote.SpotifyImportedPlaylist?,
        val globalTop20: com.audra.music.data.remote.SpotifyImportedPlaylist?,
        val ytTop100: Pair<MusicCollection?, List<Track>>,
        val curated: List<MusicCollection>,
        val releases: List<MusicCollection>,
        val moodsAndGenres: List<MoodGenreItem>
    )

    private fun connectMediaController() {
        viewModelScope.launch {
            runCatching {
                val token = SessionToken(
                    appContext,
                    ComponentName(appContext, AudraPlaybackService::class.java)
                )
                val mc = MediaController.Builder(appContext, token).buildAsync().await()
                controller = mc
                mc.addListener(playerListener)
                // Sync repeat mode (keep ExoPlayer repeat OFF unless RepeatMode.ONE is chosen so
                // Audra's 2-tier queue engine controls every track transition cleanly).
                mc.repeatMode = if (_uiState.value.repeatMode == RepeatMode.ONE && !_uiState.value.sleepTimerEndOfTrack) {
                    Player.REPEAT_MODE_ONE
                } else {
                    Player.REPEAT_MODE_OFF
                }

                val activeItem = mc.currentMediaItem
                val activeId = activeItem?.mediaId
                if (activeId != null) {
                    _uiState.update { state ->
                        val found = (if (state.currentTrack.id == activeId) state.currentTrack else null)
                            ?: state.userQueue.find { it.id == activeId }
                            ?: state.contextQueue.find { it.id == activeId }
                            ?: state.history.find { it.id == activeId }
                            ?: state.tracks.find { it.id == activeId }
                            ?: state.exploreTracks.find { it.id == activeId }
                        val safePosSec = mc.currentPosition.let { raw ->
                            if (raw != C.TIME_UNSET && raw in 0L..86_400_000L) (raw / 1000L).toInt() else 0
                        }
                        state.copy(
                            currentTrack = found ?: state.currentTrack,
                            isPlaying = mc.isPlaying,
                            positionSec = safePosSec
                        )
                    }
                    val postState = _uiState.value
                    if (postState.hasActiveTrack) {
                        refreshDynamicPaletteForCurrentTrack()
                    }
                    if (postState.hasActiveTrack &&
                        postState.userQueue.isEmpty() &&
                        postState.contextQueue.isEmpty() &&
                        !postState.settings.localOnlyMode &&
                        autoplayJob?.isActive != true
                    ) {
                        populateSmartRadio(
                            seedTrack = postState.currentTrack,
                            replaceContext = false,
                            label = "${postState.currentTrack.artist} Radio"
                        )
                    }
                }
            }
        }
    }

    private fun observeNetworkStatus() {
        var previousState: NetworkConnectionState? = null
        viewModelScope.launch {
            networkMonitor.status.collectLatest { netStatus ->
                val prev = previousState
                previousState = netStatus.state
                _uiState.update { it.copy(networkStatus = netStatus) }

                // Reconcile downloads with both connectivity and Download Network Policy (Wi-Fi Only / Data Only / Both)
                reconcileDownloadsWithNetworkPolicy(announceResume = prev != null)

                // Automatically recover when internet comes back after being offline
                if (prev == NetworkConnectionState.OFFLINE && netStatus.state == NetworkConnectionState.CONNECTED) {
                    val st = _uiState.value
                    if (st.exploreTracks.isEmpty() && !st.settings.localOnlyMode) {
                        refreshExploreTracks()
                    }
                    if (st.hasActiveTrack) {
                        scheduleQueuePrefetch()
                    }
                    viewModelScope.launch {
                        runCatching { scrobbleManager.flushQueue() }
                    }
                }
            }
        }
    }

    fun dismissNetworkBanner() {
        networkMonitor.dismissBanner()
    }

    private fun observeOutputDevices() {
        viewModelScope.launch {
            outputMonitor.devices.collectLatest { devices ->
                val preferred = outputMonitor.preferredDevice(devices)
                AudraEngineBridge.updateActiveOutputDevice(preferred)
                _uiState.update { state ->
                    val bitPerfectAllowed = preferred.supportsBitPerfect && state.audioEngine.bitPerfectEnabled
                    state.copy(
                        audioEngine = state.audioEngine.copy(
                            detectedDevices = devices,
                            activeOutputDevice = preferred,
                            bitPerfectEnabled = bitPerfectAllowed
                        )
                    )
                }
                pushDspToBridge()
            }
        }
    }

    fun refreshAudioOutputs() {
        outputMonitor.refresh()
    }

    private fun observeLiveEngineTelemetry() {
        viewModelScope.launch {
            AudraEngineBridge.dspAttached.collectLatest { attached ->
                _uiState.update { it.copy(audioEngine = it.audioEngine.copy(dspHardwareAttached = attached)) }
            }
        }
        viewModelScope.launch {
            AudraEngineBridge.liveFormat.collectLatest { liveFmt ->
                if (liveFmt != null) {
                    _uiState.update { state ->
                        state.copy(currentTrack = state.currentTrack.copy(format = liveFmt))
                    }
                }
            }
        }
        viewModelScope.launch {
            AudraEngineBridge.liveCodecDetail.collectLatest { detail ->
                _uiState.update { it.copy(audioEngine = it.audioEngine.copy(liveCodecDetail = detail)) }
            }
        }
        viewModelScope.launch {
            AudraEngineBridge.liveMixerSummary.collectLatest { summary ->
                _uiState.update { it.copy(audioEngine = it.audioEngine.copy(liveMixerSummary = summary)) }
            }
        }
    }

    private fun observeIntegrations() {
        viewModelScope.launch {
            scrobbleManager.pendingCount.collectLatest { count ->
                _uiState.update { it.copy(settings = it.settings.copy(pendingScrobbleCount = count)) }
            }
        }
        viewModelScope.launch {
            discordRpc.status.collectLatest { status ->
                _uiState.update { it.copy(settings = it.settings.copy(discordRpcStatus = status)) }
            }
        }
        viewModelScope.launch {
            discordRemoteAuth.state.collectLatest { ra ->
                _uiState.update {
                    it.copy(
                        settings = it.settings.copy(
                            discordRemoteAuthActive = ra.active,
                            discordRemoteAuthStatus = ra.statusText,
                            discordRemoteAuthUrl = ra.authUrl
                        )
                    )
                }
            }
        }
        viewModelScope.launch {
            AudraDeepLinkBus.events.collect { event ->
                when (event) {
                    is AudraDeepLinkEvent.SpotifyOAuthCallback -> handleSpotifyOAuthCallback(event.uri)
                    is AudraDeepLinkEvent.TidalOAuthCallback -> handleTidalOAuthCallback(event.uri)
                    is AudraDeepLinkEvent.AudraCloudOAuthCallback -> handleAudraCloudOAuthCallback(event.uri)
                    is AudraDeepLinkEvent.SharedSpotifyLink -> importSpotifyPlaylistLink(event.url)
                }
            }
        }
        viewModelScope.launch {
            listenTogetherClient.state.collectLatest { ltState ->
                _uiState.update { it.copy(listenTogether = ltState) }
            }
        }
        audraConnectClient.setListener(object : AudraCloudListener {
            override fun onSessionUpdated(session: CloudSessionRecord?) {
                viewModelScope.launch {
                    if (session != null) {
                        preferences.saveCloudSession(
                            accessToken = session.accessToken,
                            refreshToken = session.refreshToken,
                            expiresAtMs = session.expiresAtMs,
                            userId = session.userId,
                            email = session.email,
                            displayName = session.displayName,
                            avatarColor = session.avatarColor,
                            avatarUrl = session.avatarUrl,
                            favoriteArtists = session.favoriteArtists
                        )
                        _uiState.update { st ->
                            st.copy(settings = st.settings.copy(audraCloudAccount = session.toAccountInfo()))
                        }
                    } else {
                        preferences.clearCloudSession()
                        _uiState.update { st ->
                            st.copy(settings = st.settings.copy(audraCloudAccount = null))
                        }
                    }
                }
            }

            override fun onCloudLibraryLoaded(bundle: CloudLibrarySnapshot) {
                viewModelScope.launch {
                    if (bundle.liked.isNotEmpty()) {
                        val imported = bundle.liked.map { wireTrackToAudraTrack(it).copy(isFavorite = true) }
                        val mergedFavIds = (currentFavoriteIds + imported.map { it.id }).toSet()
                        currentFavoriteIds = mergedFavIds
                        preferences.saveFavorites(mergedFavIds)
                        _uiState.update { st ->
                            val merged = (st.tracks + imported).distinctBy { it.id }
                                .map { if (it.id in mergedFavIds) it.copy(isFavorite = true) else it }
                            st.copy(tracks = merged)
                        }
                    }
                    for (pl in bundle.playlists) {
                        val mappedTracks = pl.tracks.map { wireTrackToAudraTrack(it) }
                        customPlaylistStore.upsertSyncedPlaylist(
                            id = pl.id,
                            name = pl.name,
                            description = pl.description,
                            tracks = mappedTracks,
                            createdAtMs = pl.createdAtMs,
                            replaceTracks = false
                        )
                        if (mappedTracks.isNotEmpty()) {
                            _uiState.update { st ->
                                st.copy(tracks = (st.tracks + mappedTracks).distinctBy { it.id })
                            }
                        }
                    }
                    if (bundle.recents.isNotEmpty()) {
                        val existingTopIds = historyStore.entries.value.take(20).map { it.track.id }.toSet()
                        val imported = bundle.recents.map { wireTrackToAudraTrack(it) }
                        for (t in imported.reversed()) {
                            if (t.id !in existingTopIds) historyStore.recordPlay(t)
                        }
                    }
                }
            }

            override fun onRemoteStateUpdate(event: ConnectRemoteStateEvent) {
                handleIncomingConnectRemoteState(event)
            }

            override fun onTransferReceived(event: ConnectTransferEvent) {
                handleIncomingConnectTransfer(event)
            }

            override fun onPullRequested(requesterDeviceId: String, requesterName: String) {
                viewModelScope.launch {
                    val snap = buildLocalConnectSnapshot(forceActive = true)
                    // Switch activeDeviceId synchronously BEFORE pausing so onIsPlayingChanged(false) never bounces back
                    audraConnectClient.transferPlaybackTo(requesterDeviceId, snap)
                    controller?.pause()
                    _uiState.update {
                        it.copy(
                            isPlaying = snap.isPlaying,
                            snackbarMessage = "Transferred playback to $requesterName"
                        )
                    }
                }
            }

            override fun onRemoteCommand(cmd: ConnectRemoteCommandEvent) {
                handleIncomingConnectCommand(cmd)
            }

            override fun onLikeDelta(track: ConnectTrackWire, isLiked: Boolean) {
                viewModelScope.launch {
                    val mapped = wireTrackToAudraTrack(track).copy(isFavorite = isLiked)
                    val updatedSet = currentFavoriteIds.toMutableSet().apply {
                        if (isLiked) add(mapped.id) else remove(mapped.id)
                    }
                    currentFavoriteIds = updatedSet
                    preferences.saveFavorites(updatedSet)
                    _uiState.update { st ->
                        val hasTrack = st.tracks.any { it.id == mapped.id }
                        val baseList = if (hasTrack || !isLiked) st.tracks else listOf(mapped) + st.tracks
                        st.copy(
                            tracks = baseList.map { if (it.id == mapped.id) it.copy(isFavorite = isLiked) else it },
                            exploreTracks = st.exploreTracks.map { if (it.id == mapped.id) it.copy(isFavorite = isLiked) else it },
                            ytSearchResults = st.ytSearchResults.map { if (it.id == mapped.id) it.copy(isFavorite = isLiked) else it },
                            currentTrack = if (st.currentTrack.id == mapped.id) st.currentTrack.copy(isFavorite = isLiked) else st.currentTrack
                        )
                    }
                }
            }

            override fun onPlaylistSynced(playlist: ConnectPlaylistWire, replaceTracks: Boolean) {
                viewModelScope.launch {
                    val mappedTracks = playlist.tracks.map { wireTrackToAudraTrack(it) }
                    customPlaylistStore.upsertSyncedPlaylist(
                        id = playlist.id,
                        name = playlist.name,
                        description = playlist.description,
                        tracks = mappedTracks,
                        createdAtMs = playlist.createdAtMs,
                        replaceTracks = replaceTracks
                    )
                    if (mappedTracks.isNotEmpty()) {
                        _uiState.update { st ->
                            st.copy(tracks = (st.tracks + mappedTracks).distinctBy { it.id })
                        }
                    }
                }
            }

            override fun onPlaylistDeleted(playlistId: String) {
                viewModelScope.launch {
                    customPlaylistStore.deletePlaylist(playlistId)
                }
            }

            override fun onRecentsSynced(tracks: List<ConnectTrackWire>) {
                viewModelScope.launch {
                    val existingTopIds = historyStore.entries.value.take(15).map { it.track.id }.toSet()
                    val imported = tracks.map { wireTrackToAudraTrack(it) }
                    for (t in imported.reversed()) {
                        if (t.id !in existingTopIds) {
                            historyStore.recordPlay(t)
                        }
                    }
                }
            }

            override fun provideLocalPlaybackSnapshot(): LocalConnectSnapshot = buildLocalConnectSnapshot()
        })
        viewModelScope.launch {
            audraConnectClient.state.collectLatest { cnState ->
                _uiState.update { it.copy(audraConnect = cnState) }
            }
        }
    }

    private fun pushScrobbleCredentials() {
        val s = _uiState.value.settings
        scrobbleManager.updateCredentials(
            ScrobbleCredentials(
                lastFmEnabled = s.lastFmScrobbling,
                lastFmSessionKey = savedLastFmSessionKey,
                lastFmApiKey = savedLastFmApiKey,
                lastFmApiSecret = savedLastFmApiSecret,
                listenBrainzEnabled = s.listenBrainzScrobbling,
                listenBrainzToken = savedListenBrainzToken
            )
        )
    }

    fun connectLastFm(username: String, password: String, apiKey: String, apiSecret: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(snackbarMessage = "Signing into Last.fm...") }
            val result = scrobbleManager.lastFmClient.authenticateMobileSession(username, password, apiKey, apiSecret)
            if (result.success && !result.sessionKey.isNullOrBlank()) {
                savedLastFmSessionKey = result.sessionKey
                savedLastFmApiKey = apiKey.trim()
                savedLastFmApiSecret = apiSecret.trim()
                preferences.saveLastFm(true, result.username, result.sessionKey, savedLastFmApiKey, savedLastFmApiSecret)
                _uiState.update {
                    it.copy(
                        settings = it.settings.copy(
                            lastFmScrobbling = true,
                            lastFmUsername = result.username
                        ),
                        snackbarMessage = "Connected Last.fm as ${result.username}"
                    )
                }
                pushScrobbleCredentials()
                scrobbleManager.flushQueue()
            } else {
                _uiState.update {
                    it.copy(snackbarMessage = "Last.fm sign-in failed: ${result.errorMessage}")
                }
            }
        }
    }

    fun disconnectLastFm() {
        savedLastFmSessionKey = null
        savedLastFmApiKey = null
        savedLastFmApiSecret = null
        viewModelScope.launch {
            preferences.saveLastFm(false, null, null, null, null)
            _uiState.update {
                it.copy(
                    settings = it.settings.copy(lastFmScrobbling = false, lastFmUsername = null),
                    snackbarMessage = "Disconnected Last.fm"
                )
            }
            pushScrobbleCredentials()
        }
    }

    fun toggleLastFmEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setLastFmEnabled(enabled)
            _uiState.update { it.copy(settings = it.settings.copy(lastFmScrobbling = enabled)) }
            pushScrobbleCredentials()
        }
    }

    fun connectListenBrainz(token: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(snackbarMessage = "Verifying ListenBrainz token...") }
            val result = scrobbleManager.listenBrainzClient.validateToken(token)
            if (result.valid) {
                savedListenBrainzToken = token.trim()
                preferences.saveListenBrainz(true, savedListenBrainzToken, result.username)
                _uiState.update {
                    it.copy(
                        settings = it.settings.copy(
                            listenBrainzScrobbling = true,
                            listenBrainzUsername = result.username
                        ),
                        snackbarMessage = "Connected ListenBrainz as ${result.username}"
                    )
                }
                pushScrobbleCredentials()
                scrobbleManager.flushQueue()
            } else {
                _uiState.update {
                    it.copy(snackbarMessage = "ListenBrainz error: ${result.errorMessage}")
                }
            }
        }
    }

    fun disconnectListenBrainz() {
        savedListenBrainzToken = null
        viewModelScope.launch {
            preferences.saveListenBrainz(false, null, null)
            _uiState.update {
                it.copy(
                    settings = it.settings.copy(listenBrainzScrobbling = false, listenBrainzUsername = null),
                    snackbarMessage = "Disconnected ListenBrainz"
                )
            }
            pushScrobbleCredentials()
        }
    }

    fun toggleListenBrainzEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setListenBrainzEnabled(enabled)
            _uiState.update { it.copy(settings = it.settings.copy(listenBrainzScrobbling = enabled)) }
            pushScrobbleCredentials()
        }
    }

    fun flushOfflineScrobbles() {
        viewModelScope.launch {
            val flushed = scrobbleManager.flushQueue()
            val remaining = scrobbleManager.pendingCount.value
            _uiState.update {
                it.copy(
                    snackbarMessage = when {
                        flushed > 0 && remaining == 0 -> "Submitted $flushed queued scrobbles"
                        flushed > 0 -> "Submitted $flushed scrobbles ($remaining still queued)"
                        remaining > 0 -> "Could not reach scrobble servers ($remaining kept offline)"
                        else -> "No pending offline scrobbles"
                    }
                )
            }
        }
    }

    fun connectDiscordRpc(token: String) {
        val clean = token.trim().trim('"')
        viewModelScope.launch {
            _uiState.update { it.copy(snackbarMessage = "Verifying Discord session...") }
            val username = discordRpc.fetchUsernameForToken(clean)
            if (username == null) {
                _uiState.update {
                    it.copy(snackbarMessage = "Could not verify Discord token — please try signing in again")
                }
                return@launch
            }
            savedDiscordToken = clean
            preferences.saveDiscordRpc(true, savedDiscordToken)
            _uiState.update {
                it.copy(
                    settings = it.settings.copy(
                        discordRichPresence = true,
                        discordTokenConfigured = true,
                        discordRpcStatus = "Connected as $username"
                    ),
                    snackbarMessage = "Connected Discord as $username"
                )
            }
            discordRpc.configure(true, savedDiscordToken)
            val st = _uiState.value
            discordRpc.updatePlayback(st.currentTrack, st.isPlaying, st.positionSec)
        }
    }

    fun disconnectDiscordRpc() {
        savedDiscordToken = null
        discordRpc.configure(false, null)
        viewModelScope.launch {
            preferences.saveDiscordRpc(false, null)
            _uiState.update {
                it.copy(
                    settings = it.settings.copy(
                        discordRichPresence = false,
                        discordTokenConfigured = false
                    ),
                    snackbarMessage = "Disconnected Discord Rich Presence"
                )
            }
        }
    }

    fun toggleDiscordRpcEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setDiscordRpcEnabled(enabled)
            _uiState.update { it.copy(settings = it.settings.copy(discordRichPresence = enabled)) }
            discordRpc.configure(enabled, savedDiscordToken)
            if (enabled) {
                val st = _uiState.value
                discordRpc.updatePlayback(st.currentTrack, st.isPlaying, st.positionSec)
            }
        }
    }

    fun updateDiscordOptions(
        leadWithSong: Boolean = _uiState.value.settings.discordLeadWithSong,
        showAudioQuality: Boolean = _uiState.value.settings.discordShowAudioQuality,
        showTimestamps: Boolean = _uiState.value.settings.discordShowTimestamps
    ) {
        _uiState.update {
            it.copy(
                settings = it.settings.copy(
                    discordLeadWithSong = leadWithSong,
                    discordShowAudioQuality = showAudioQuality,
                    discordShowTimestamps = showTimestamps
                )
            )
        }
        discordRpc.updateOptions(leadWithSong, showAudioQuality, showTimestamps)
        viewModelScope.launch {
            preferences.saveDiscordOptions(leadWithSong, showAudioQuality, showTimestamps)
        }
    }

    private fun startPositionTicker() {
        viewModelScope.launch {
            while (true) {
                delay(350L)
                val curUi = _uiState.value
                // While controlling a paired Windows PC remotely, smoothly advance displayed progress
                if (curUi.audraConnect.isControllingRemote) {
                    if (curUi.isPlaying && curUi.hasActiveTrack) {
                        val now = System.currentTimeMillis()
                        if (now - lastRemoteStateTickAtMs >= 1_000L) {
                            lastRemoteStateTickAtMs = now
                            val maxDur = curUi.currentTrack.durationSec.takeIf { it > 0 } ?: 86_400
                            _uiState.update { st ->
                                if (st.audraConnect.isControllingRemote && st.isPlaying) {
                                    st.copy(positionSec = (st.positionSec + 1).coerceAtMost(maxDur))
                                } else st
                            }
                        }
                    }
                    continue
                }
                val mc = controller
                if (mc != null && mc.mediaItemCount > 0) {
                    val activeMediaId = mc.currentMediaItem?.mediaId
                    val rawPosMs = mc.currentPosition
                    if (rawPosMs != C.TIME_UNSET && rawPosMs in 0L..86_400_000L) {
                        latestPlaybackPositionMs = rawPosMs
                    }
                    val rawDurMs = mc.duration
                    val playbackReady = mc.playbackState == Player.STATE_READY || mc.playbackState == Player.STATE_ENDED
                    val validDurSec = if (
                        playbackReady &&
                        rawDurMs != C.TIME_UNSET &&
                        rawDurMs in 1_000L..86_400_000L
                    ) {
                        (rawDurMs / 1000L).toInt()
                    } else 0
                    val validPosSec = if (
                        rawPosMs != C.TIME_UNSET &&
                        rawPosMs in 0L..86_400_000L
                    ) {
                        (rawPosMs / 1000L).toInt()
                    } else 0
                    val playing = mc.isPlaying
                    var latestPosForScrobble = 0
                    _uiState.update { state ->
                        // Ignore stale controller ticks while a different track is still resolving on unstable internet
                        if (activeMediaId != null && state.currentTrack.id.isNotBlank() && activeMediaId != state.currentTrack.id) {
                            return@update state
                        }
                        val fixedCurrent = if (validDurSec > 0 && state.currentTrack.durationSec != validDurSec) {
                            state.currentTrack.copy(durationSec = validDurSec)
                        } else if (state.currentTrack.durationSec < 0 || state.currentTrack.durationSec > 86_400) {
                            state.currentTrack.copy(durationSec = 0)
                        } else state.currentTrack
                        val maxCap = fixedCurrent.durationSec.takeIf { it in 1..86_400 } ?: 86_400
                        val clampedPos = if (state.isResolvingStream && !playing) 0 else validPosSec.coerceIn(0, maxCap)
                        latestPosForScrobble = clampedPos
                        if (state.positionSec == clampedPos && state.isPlaying == playing && fixedCurrent == state.currentTrack) {
                            state
                        } else {
                            state.copy(
                                currentTrack = fixedCurrent,
                                positionSec = clampedPos,
                                isPlaying = playing
                            )
                        }
                    }
                    if (playing) {
                        scrobbleManager.onPlaybackProgress(_uiState.value.currentTrack, latestPosForScrobble)
                        // Crossfade / Automix smooth transition near track end (when Repeat != ONE)
                        val curState = _uiState.value
                        val cfSec = if (curState.settings.extended.automixEnabled) 4 else curState.audioEngine.crossfadeSeconds
                        val durSec = curState.currentTrack.durationSec
                        if (cfSec > 0 &&
                            durSec > 15 &&
                            curState.repeatMode != RepeatMode.ONE &&
                            (curState.userQueue.isNotEmpty() || curState.contextQueue.isNotEmpty())
                        ) {
                            val remainingSec = durSec - latestPosForScrobble
                            if (remainingSec in 1..cfSec && curState.sleepTimerRemainingSec == null) {
                                val fadeRatio = (remainingSec.toFloat() / cfSec.toFloat()).coerceIn(0.08f, 1f)
                                mc.volume = fadeRatio
                                if (remainingSec <= 1 && crossfadeTriggeredTrackId != curState.currentTrack.id) {
                                    crossfadeTriggeredTrackId = curState.currentTrack.id
                                    advanceToNextTrack(fromAutoAdvance = true)
                                }
                            } else if (curState.sleepTimerRemainingSec == null && volumeFadeJob?.isActive != true && mc.volume < 0.99f) {
                                mc.volume = 1f
                            }
                        }
                        val now = System.currentTimeMillis()
                        val cn = audraConnectClient.state.value
                        if (cn.isPaired && !cn.isControllingRemote && now - lastConnectBroadcastAtMs >= 5_000L) {
                            broadcastLocalConnectState(forceRelay = false)
                        }
                    }
                }
            }
        }
    }

    fun onAudioPermissionResult(granted: Boolean) {
        val pendingDownload = _uiState.value.pendingDownloadPermissionTrack
        val effectiveGranted = granted && checkAudioPermission()
        _uiState.update {
            it.copy(
                hasAudioPermission = effectiveGranted,
                pendingDownloadPermissionTrack = null
            )
        }
        if (effectiveGranted) {
            rescanLocalLibrary()
            if (pendingCollectionDownloadTracks.isNotEmpty()) {
                val bulk = pendingCollectionDownloadTracks
                pendingCollectionDownloadTracks = emptyList()
                enqueueTracksForDownload(bulk)
            } else if (pendingDownload != null) {
                enqueueTracksForDownload(listOf(pendingDownload))
            }
        } else {
            pendingCollectionDownloadTracks = emptyList()
            _uiState.update {
                it.copy(
                    snackbarMessage = if (pendingDownload != null) {
                        "Allow Music & Audio permission in Settings to save downloads to your phone"
                    } else {
                        "Audio permission denied — YouTube Music streaming still works!"
                    }
                )
            }
        }
    }

    fun dismissPendingDownloadPermission() {
        _uiState.update { it.copy(pendingDownloadPermissionTrack = null) }
    }

    fun rescanLocalLibrary() {
        viewModelScope.launch {
            val flattenDownloads = !_uiState.value.settings.extended.fileFolderTemplate.contains("/")
            downloadManager.loadSavedDownloads(currentFavoriteIds, flattenToRoot = flattenDownloads)
            scanLocalLibraryInternal(silent = false)
        }
    }

    fun rescanDownloadsAndLocal() {
        viewModelScope.launch {
            _uiState.update { it.copy(isScanningLocal = true) }
            try {
                val flattenDownloads = !_uiState.value.settings.extended.fileFolderTemplate.contains("/")
                downloadManager.loadSavedDownloads(currentFavoriteIds, flattenToRoot = flattenDownloads)
                if (checkAudioPermission()) {
                    scanLocalLibraryInternal(silent = true)
                } else {
                    rebuildMergedLibrary()
                }
                val dlCount = downloadManager.downloadedTracks.value.size
                val localCount = cachedLocalTracks.size
                _uiState.update {
                    it.copy(
                        isScanningLocal = false,
                        snackbarMessage = "Scanned Music/Audra · $dlCount downloads, $localCount local songs"
                    )
                }
            } catch (_: Throwable) {
                _uiState.update { it.copy(isScanningLocal = false) }
            }
        }
    }

    private suspend fun scanLocalLibraryInternal(silent: Boolean) {
        _uiState.update { it.copy(isScanningLocal = true) }
        val ext = _uiState.value.settings.extended
        val result = localRepository.scanDeviceLibrary(
            favoriteIds = currentFavoriteIds,
            filterNonMusicAudio = ext.filterNonMusicAudio,
            ignoreShortAudioSec = ext.ignoreShortAudioSec,
            skipNomediaFolders = ext.skipNomediaFolders
        )
        cachedLocalTracks = result.tracks
        cachedLocalCollections = result.collections

        if (result.tracks.isNotEmpty()) {
            _uiState.update { state ->
                state.copy(
                    artists = result.artists,
                    localFolders = result.folders,
                    currentTrack = if (state.hasActiveTrack) state.currentTrack else result.tracks.first(),
                    contextQueue = if (state.hasActiveTrack || state.contextQueue.isNotEmpty()) state.contextQueue else result.tracks.drop(1),
                    isScanningLocal = false,
                    isDeviceLibraryLoaded = true,
                    localTrackCount = result.tracks.size,
                    settings = state.settings.copy(
                        localScanFolders = result.folders.map { it.first }.take(6).ifEmpty { state.settings.localScanFolders }
                    ),
                    snackbarMessage = if (!silent) "Scanned ${result.tracks.size} local audio tracks" else null
                )
            }
            rebuildMergedLibrary()
            refreshDynamicPaletteForCurrentTrack()
        } else {
            _uiState.update { state ->
                state.copy(
                    artists = emptyList(),
                    localFolders = emptyList(),
                    isScanningLocal = false,
                    isDeviceLibraryLoaded = false,
                    localTrackCount = 0,
                    snackbarMessage = if (!silent) "No local audio files found — try YouTube Music in Explore/Search!" else null
                )
            }
            rebuildMergedLibrary()
        }
    }

    private fun refreshDynamicPaletteForCurrentTrack() {
        val track = _uiState.value.currentTrack
        val artUri = track.artwork.imageUri ?: return
        viewModelScope.launch {
            val extracted = paletteExtractor.extract(artUri) ?: return@launch
            var updatedActive = false
            _uiState.update { state ->
                if (state.currentTrack.id != track.id) state
                else {
                    updatedActive = true
                    state.copy(
                        currentTrack = state.currentTrack.copy(
                            artwork = state.currentTrack.artwork.copy(
                                primaryColor = extracted.primary,
                                secondaryColor = extracted.secondary,
                                accentColor = extracted.accent
                            )
                        )
                    )
                }
            }
            if (updatedActive) {
                persistPlaybackQueue()
                historyStore.updateTrackArtworkColors(
                    trackId = track.id,
                    primary = extracted.primary,
                    secondary = extracted.secondary,
                    accent = extracted.accent
                )
            }
        }
    }

    fun retryFetchLyrics() {
        maybeFetchLyricsForCurrentTrack(force = true)
    }

    fun ensureLyricsLoaded(force: Boolean = false) {
        maybeFetchLyricsForCurrentTrack(force = force)
    }

    private fun maybeFetchLyricsForCurrentTrack(force: Boolean = false) {
        val state = _uiState.value
        val track = state.currentTrack
        if (!state.settings.lrclibSyncedLyrics && !force) return
        if (track.lyrics.isNotEmpty() && !force) return

        lyricsJob?.cancel()
        lyricsJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingLyrics = true) }
            val fetched = lrclibClient.fetchSyncedLyrics(
                trackId = track.id,
                title = track.title,
                artist = track.artist,
                album = track.album,
                durationSec = track.durationSec
            )
            _uiState.update { cur ->
                if (cur.currentTrack.id != track.id) {
                    cur.copy(isLoadingLyrics = false)
                } else {
                    val updatedCurrent = cur.currentTrack.copy(lyrics = fetched)
                    cur.copy(
                        currentTrack = updatedCurrent,
                        tracks = cur.tracks.map { if (it.id == track.id) it.copy(lyrics = fetched) else it },
                        isLoadingLyrics = false
                    )
                }
            }
        }
    }

    fun playTrack(
        track: Track,
        newQueue: List<Track>? = null,
        expandPlayer: Boolean = false,
        sourceLabel: String? = null,
        startRadio: Boolean = false,
        bypassRemoteForward: Boolean = false
    ) {
        if (track.id.isBlank()) return
        val state = _uiState.value
        val offlineCopy = downloadManager.downloadedTracks.value.find { it.id == track.id }
        val libraryCopy = state.tracks.find { it.id == track.id }
        val resolvedTrack = when {
            offlineCopy != null -> mergeBestTrack(offlineCopy, track)
            libraryCopy != null -> mergeBestTrack(track, libraryCopy)
            else -> track
        }

        // Spotify Connect remote control: forward whenever user explicitly selected an online PC output
        val remoteSelectedAndOnline = state.audraConnect.isControllingRemote &&
            state.audraConnect.devices.any { it.deviceId == state.audraConnect.activeDeviceId }
        if (!bypassRemoteForward && remoteSelectedAndOnline && !resolvedTrack.youtubeVideoId.isNullOrBlank()) {
            val remoteId = state.audraConnect.activeDeviceId!!
            val upcoming = if (newQueue != null) {
                val idx = newQueue.indexOfFirst { it.id == resolvedTrack.id }
                if (idx >= 0) newQueue.drop(idx + 1) else newQueue.filterNot { it.id == resolvedTrack.id }
            } else emptyList()
            audraConnectClient.sendRemoteCommand(
                targetDeviceId = remoteId,
                action = "PLAY_TRACK",
                track = resolvedTrack,
                queue = upcoming.take(35),
                queueLabel = sourceLabel ?: resolvedTrack.album.ifBlank { "Audra Connect" }
            )
            _uiState.update {
                it.copy(
                    currentTrack = resolvedTrack,
                    isPlaying = true,
                    positionSec = 0,
                    isNowPlayingExpanded = if (expandPlayer) true else it.isNowPlayingExpanded
                )
            }
            refreshDynamicPaletteForCurrentTrack()
            return
        }
        if (!bypassRemoteForward && state.audraConnect.isPaired) {
            audraConnectClient.setLocalAsActiveDevice()
        }

        val updatedContextQueue: List<Track>
        val updatedLabel: String
        if (startRadio) {
            fullContextList = listOf(resolvedTrack)
            updatedContextQueue = emptyList()
            updatedLabel = "${resolvedTrack.title} Radio"
        } else if (newQueue != null) {
            fullContextList = newQueue
            val idx = newQueue.indexOfFirst { it.id == resolvedTrack.id }
            updatedContextQueue = if (idx >= 0) newQueue.drop(idx + 1) else newQueue.filterNot { it.id == resolvedTrack.id }
            updatedLabel = sourceLabel ?: resolvedTrack.album.ifBlank { "Up Next" }
        } else {
            updatedContextQueue = state.contextQueue.filterNot { it.id == resolvedTrack.id }
            updatedLabel = sourceLabel ?: state.queueSourceLabel
        }

        val updatedHistory = if (state.hasActiveTrack && state.currentTrack.id != resolvedTrack.id) {
            pushToBackStack(state.currentTrack)
            (listOf(state.currentTrack) + state.history).distinctBy { it.id }.take(30)
        } else state.history

        _uiState.update {
            it.copy(
                currentTrack = resolvedTrack,
                contextQueue = updatedContextQueue,
                queueSourceLabel = updatedLabel,
                history = updatedHistory,
                positionSec = 0,
                isNowPlayingExpanded = if (expandPlayer) true else it.isNowPlayingExpanded
            )
        }

        startPlaybackForTrack(resolvedTrack)
        persistPlaybackQueue()
        if (_uiState.value.audraConnect.isPaired) {
            broadcastLocalConnectState(forceRelay = true)
        }

        // Populate smart YouTube Music RDAMVM song radio (same band hits + related bands in same genre/era!)
        val shouldSeedRadio = startRadio ||
            (updatedContextQueue.isEmpty() && state.userQueue.isEmpty() && !_uiState.value.isOfflineExperience)
        if (shouldSeedRadio && !_uiState.value.isOfflineExperience) {
            populateSmartRadio(
                seedTrack = resolvedTrack,
                replaceContext = startRadio,
                label = if (startRadio) "${resolvedTrack.title} Radio" else "${resolvedTrack.artist} Radio"
            )
        } else if (updatedContextQueue.isEmpty() && state.userQueue.isEmpty() && _uiState.value.isOfflineExperience) {
            // In Local / Offline mode, seed remaining playable offline tracks cleanly as Up Next
            val offlineRest = state.tracks
                .filter { it.isPlayableOffline && it.id != resolvedTrack.id }
                .distinctBy { it.id }
            if (offlineRest.isNotEmpty()) {
                val ordered = if (state.shuffleEnabled) offlineRest.shuffled() else offlineRest
                fullContextList = listOf(resolvedTrack) + ordered
                _uiState.update { cur ->
                    if (cur.currentTrack.id != resolvedTrack.id) cur
                    else cur.copy(
                        contextQueue = ordered,
                        queueSourceLabel = "Offline Library"
                    )
                }
                persistPlaybackQueue()
            }
        }
    }

    private fun isExcludedForSeed(seedTrackId: String, track: Track): Boolean {
        val excluded = excludedForSong[seedTrackId] ?: return false
        return track.id in excluded || (!track.youtubeVideoId.isNullOrBlank() && track.youtubeVideoId in excluded)
    }

    private fun recordExcludedForCurrentSong(removed: Track) {
        val seedId = _uiState.value.currentTrack.id
        if (seedId.isBlank()) return
        val set = excludedForSong.getOrPut(seedId) { mutableSetOf() }
        set.add(removed.id)
        removed.youtubeVideoId?.takeIf { it.isNotBlank() }?.let { set.add(it) }

        fullContextList = fullContextList.filterNot {
            it.id == removed.id || (!removed.youtubeVideoId.isNullOrBlank() && it.youtubeVideoId == removed.youtubeVideoId)
        }
        radioReservePool.removeAll {
            it.id == removed.id || (!removed.youtubeVideoId.isNullOrBlank() && it.youtubeVideoId == removed.youtubeVideoId)
        }

        // Also filter removed track out of currently shown Related content for this song
        _uiState.update { st ->
            val rel = st.relatedContent
            if (rel.seedTrackId != seedId) st
            else {
                val filtered = rel.copy(
                    relatedMusic = rel.relatedMusic.filterNot { isExcludedForSeed(seedId, it) },
                    musicYouMightLike = rel.musicYouMightLike.filterNot { isExcludedForSeed(seedId, it) },
                    otherPerformances = rel.otherPerformances.filterNot { isExcludedForSeed(seedId, it) }
                )
                relatedContentCache[seedId] = filtered
                st.copy(relatedContent = filtered)
            }
        }
    }

    private fun recommendReplacementForRemoved(seedTrack: Track) {
        if (_uiState.value.settings.localOnlyMode || seedTrack.id.isBlank()) return
        val seedId = seedTrack.id

        fun existingIds(): Set<String> {
            val st = _uiState.value
            val ids = mutableSetOf(st.currentTrack.id)
            st.currentTrack.youtubeVideoId?.let { ids.add(it) }
            (st.userQueue + st.contextQueue).forEach { t ->
                ids.add(t.id)
                t.youtubeVideoId?.let { ids.add(it) }
            }
            return ids
        }

        fun pickFromReserve(): Track? {
            val occupied = existingIds()
            val iter = radioReservePool.iterator()
            while (iter.hasNext()) {
                val cand = iter.next()
                iter.remove()
                val dup = cand.id in occupied || (!cand.youtubeVideoId.isNullOrBlank() && cand.youtubeVideoId in occupied)
                if (!dup && !isExcludedForSeed(seedId, cand)) {
                    return cand
                }
            }
            return null
        }

        val immediate = pickFromReserve()
        if (immediate != null) {
            val dlById = downloadManager.downloadedTracks.value.associateBy { it.id }
            val ready = dlById[immediate.id] ?: immediate.copy(isFavorite = immediate.id in currentFavoriteIds)
            _uiState.update { st ->
                if (st.currentTrack.id != seedId) st
                else {
                    val updatedContext = st.contextQueue + ready
                    fullContextList = listOf(st.currentTrack) + updatedContext
                    st.copy(contextQueue = updatedContext)
                }
            }
            persistPlaybackQueue()
            scheduleQueuePrefetch()
        }

        // Refill reserve pool in background (and append a replacement if reserve was empty)
        if (immediate == null || radioReservePool.size < 6) {
            val needsImmediateAppend = immediate == null
            queueRefillJob?.cancel()
            queueRefillJob = viewModelScope.launch {
                val st = _uiState.value
                val pivot = st.contextQueue.lastOrNull { !it.youtubeVideoId.isNullOrBlank() } ?: seedTrack
                val pivotVideoId = pivot.youtubeVideoId
                    ?: pivot.spotifyUri?.let { spotifyToYtVideoCache[it] }
                    ?: findVerifiedYouTubeSearchMatch(pivot.title, pivot.artist, pivot.durationSec)?.youtubeVideoId

                val fetched = buildList {
                    if (!pivotVideoId.isNullOrBlank()) {
                        addAll(ytMusicClient.fetchSongRadio(pivotVideoId, limit = 30))
                    }
                    if (size < 8 && seedTrack.artist.isNotBlank()) {
                        addAll(ytMusicClient.searchSongs("${seedTrack.artist} similar songs", limit = 15))
                    }
                }
                if (fetched.isEmpty()) return@launch

                val occupied = existingIds()
                val dlById = downloadManager.downloadedTracks.value.associateBy { it.id }
                val seen = mutableSetOf<String>()
                val fresh = fetched.filter { t ->
                    val key = t.youtubeVideoId ?: t.id
                    val dup = t.id in occupied || (!t.youtubeVideoId.isNullOrBlank() && t.youtubeVideoId in occupied)
                    !dup && !isExcludedForSeed(seedId, t) && seen.add(key)
                }.map { t -> dlById[t.id] ?: t.copy(isFavorite = t.id in currentFavoriteIds) }

                if (fresh.isEmpty()) return@launch
                if (_uiState.value.currentTrack.id != seedId) return@launch

                val toAppend = if (needsImmediateAppend) fresh.first() else null
                val remainingPool = if (needsImmediateAppend) fresh.drop(1) else fresh
                radioReservePool.addAll(remainingPool)

                if (toAppend != null) {
                    _uiState.update { cur ->
                        if (cur.currentTrack.id != seedId) cur
                        else {
                            val updatedContext = cur.contextQueue + toAppend
                            fullContextList = listOf(cur.currentTrack) + updatedContext
                            cur.copy(contextQueue = updatedContext)
                        }
                    }
                    persistPlaybackQueue()
                    scheduleQueuePrefetch()
                }
            }
        }
    }

    /**
     * Loads additional related songs into Up Next when the user scrolls near the bottom.
     * Loads up to 3 batches per song session; stops immediately if no more related music is available.
     */
    fun loadMoreUpNext() {
        val state = _uiState.value
        if (!state.canLoadMoreQueue) return
        if (autoplayJob?.isActive == true) return
        val seedTrack = state.currentTrack
        val seedId = seedTrack.id
        if (seedId.isBlank()) return

        queueLoadMoreJob?.cancel()
        _uiState.update { it.copy(isLoadingMoreQueue = true) }

        queueLoadMoreJob = viewModelScope.launch {
            try {
                fun buildOccupiedKeys(): Pair<Set<String>, Set<String>> {
                    val st = _uiState.value
                    val idSet = mutableSetOf(st.currentTrack.id)
                    st.currentTrack.youtubeVideoId?.takeIf { it.isNotBlank() }?.let { idSet.add(it) }
                    val titleArtistSet = mutableSetOf(
                        "${st.currentTrack.title.trim().lowercase()}|${st.currentTrack.artist.trim().lowercase()}"
                    )
                    (st.userQueue + st.contextQueue).forEach { t ->
                        idSet.add(t.id)
                        t.youtubeVideoId?.takeIf { it.isNotBlank() }?.let { idSet.add(it) }
                        titleArtistSet.add("${t.title.trim().lowercase()}|${t.artist.trim().lowercase()}")
                    }
                    return idSet to titleArtistSet
                }

                val (occupiedIds, occupiedTitleArtist) = buildOccupiedKeys()
                val seenIds = occupiedIds.toMutableSet()
                val seenTitleArtist = occupiedTitleArtist.toMutableSet()
                val dlById = downloadManager.downloadedTracks.value.associateBy { it.id }

                fun filterUnique(candidates: List<Track>): List<Track> = candidates.mapNotNull { cand ->
                    if (isExcludedForSeed(seedId, cand)) return@mapNotNull null
                    val vid = cand.youtubeVideoId?.takeIf { it.isNotBlank() }
                    val taKey = "${cand.title.trim().lowercase()}|${cand.artist.trim().lowercase()}"
                    if (cand.id in seenIds || (vid != null && vid in seenIds) || taKey in seenTitleArtist) {
                        return@mapNotNull null
                    }
                    seenIds.add(cand.id)
                    if (vid != null) seenIds.add(vid)
                    seenTitleArtist.add(taKey)
                    dlById[cand.id] ?: cand.copy(isFavorite = cand.id in currentFavoriteIds)
                }

                // 1. Pull first from already-fetched reserve pool
                val fromReserve = mutableListOf<Track>()
                val iter = radioReservePool.iterator()
                while (iter.hasNext() && fromReserve.size < queueLoadMoreBatchSize) {
                    val cand = iter.next()
                    iter.remove()
                    val filtered = filterUnique(listOf(cand))
                    if (filtered.isNotEmpty()) fromReserve.add(filtered.first())
                }

                val fetchedFresh = mutableListOf<Track>()
                val extraReserve = mutableListOf<Track>()

                // 2. If reserve didn't fill a full batch, fetch fresh related radio from an unused tail pivot
                if (fromReserve.size < queueLoadMoreBatchSize) {
                    val curState = _uiState.value
                    val pivotCandidates = (curState.contextQueue.asReversed() + seedTrack)
                        .filter { it.id !in queueLoadMoreUsedPivots }
                    val pivot = pivotCandidates.firstOrNull { !it.youtubeVideoId.isNullOrBlank() }
                        ?: pivotCandidates.firstOrNull()

                    if (pivot != null) {
                        queueLoadMoreUsedPivots.add(pivot.id)
                        val pivotVideoId = pivot.youtubeVideoId
                            ?: pivot.spotifyUri?.let { spotifyToYtVideoCache[it] }
                            ?: findVerifiedYouTubeSearchMatch(pivot.title, pivot.artist, pivot.durationSec)?.youtubeVideoId

                        if (!pivotVideoId.isNullOrBlank()) {
                            val radioRaw = ytMusicClient.fetchSongRadio(pivotVideoId, limit = 30)
                            val radioFiltered = filterUnique(radioRaw)
                            val needed = (queueLoadMoreBatchSize - fromReserve.size).coerceAtLeast(0)
                            fetchedFresh.addAll(radioFiltered.take(needed))
                            extraReserve.addAll(radioFiltered.drop(needed))

                            // Fallback to YT Music's Related tab endpoint if radio loop yielded very few new tracks
                            if (fromReserve.size + fetchedFresh.size < 4) {
                                val excludedIds = excludedForSong[seedId].orEmpty()
                                val related = ytMusicClient.fetchTrackRelated(
                                    videoId = pivotVideoId,
                                    trackTitle = pivot.title,
                                    artistName = pivot.artist,
                                    seedTrackId = seedId,
                                    excludedVideoIds = excludedIds
                                )
                                val relFiltered = filterUnique(related.relatedMusic + related.musicYouMightLike)
                                val stillNeeded = (queueLoadMoreBatchSize - fromReserve.size - fetchedFresh.size).coerceAtLeast(0)
                                fetchedFresh.addAll(relFiltered.take(stillNeeded))
                                extraReserve.addAll(relFiltered.drop(stillNeeded))
                            }
                        }
                    }
                }

                if (_uiState.value.currentTrack.id != seedId) return@launch

                val batchToAdd = fromReserve + fetchedFresh
                if (extraReserve.isNotEmpty()) {
                    radioReservePool.addAll(extraReserve)
                }

                if (batchToAdd.isEmpty()) {
                    // No more related music available — stop loading permanently for this song
                    _uiState.update { cur ->
                        if (cur.currentTrack.id != seedId) cur
                        else cur.copy(
                            isLoadingMoreQueue = false,
                            queueHasMoreRelated = false
                        )
                    }
                } else {
                    _uiState.update { cur ->
                        if (cur.currentTrack.id != seedId) cur
                        else {
                            val updatedContext = cur.contextQueue + batchToAdd
                            val nextLoadCount = cur.queueLoadMoreCount + 1
                            fullContextList = listOf(cur.currentTrack) + updatedContext
                            cur.copy(
                                contextQueue = updatedContext,
                                isLoadingMoreQueue = false,
                                queueLoadMoreCount = nextLoadCount,
                                queueHasMoreRelated = nextLoadCount < maxQueueLoadMoreBatches
                            )
                        }
                    }
                    persistPlaybackQueue()
                    scheduleQueuePrefetch()
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                _uiState.update { cur ->
                    if (cur.currentTrack.id != seedId) cur
                    else cur.copy(isLoadingMoreQueue = false)
                }
            }
        }
    }

    /**
     * Loads the YouTube Music "Related" tab content (Related Music, Music you might like,
     * Recommended Playlists, Other performances) for the currently playing song.
     */
    fun loadRelatedForCurrentTrack(forceRefresh: Boolean = false) {
        val track = _uiState.value.currentTrack
        if (!_uiState.value.hasActiveTrack || track.id.isBlank()) return
        if (_uiState.value.settings.localOnlyMode) {
            _uiState.update {
                it.copy(relatedContent = TrackRelatedContent(seedTrackId = track.id, isLoading = false))
            }
            return
        }

        val seedId = track.id
        if (!forceRefresh) {
            val cached = relatedContentCache[seedId]
            if (cached != null && !cached.isEmpty) {
                val filtered = cached.copy(
                    relatedMusic = cached.relatedMusic.filterNot { isExcludedForSeed(seedId, it) },
                    musicYouMightLike = cached.musicYouMightLike.filterNot { isExcludedForSeed(seedId, it) },
                    otherPerformances = cached.otherPerformances.filterNot { isExcludedForSeed(seedId, it) },
                    isLoading = false
                )
                _uiState.update { it.copy(relatedContent = filtered) }
                return
            }
        }

        relatedFetchJob?.cancel()
        _uiState.update {
            it.copy(
                relatedContent = TrackRelatedContent(
                    seedTrackId = seedId,
                    isLoading = true
                )
            )
        }

        relatedFetchJob = viewModelScope.launch {
            val videoId = track.youtubeVideoId
                ?: track.spotifyUri?.let { spotifyToYtVideoCache[it] }
                ?: findVerifiedYouTubeSearchMatch(track.title, track.artist, track.durationSec)?.youtubeVideoId

            val excludedIds = excludedForSong[seedId].orEmpty()
            val raw = ytMusicClient.fetchTrackRelated(
                videoId = videoId,
                trackTitle = track.title,
                artistName = track.artist,
                seedTrackId = seedId,
                excludedVideoIds = excludedIds
            )

            val dlById = downloadManager.downloadedTracks.value.associateBy { it.id }
            fun hydrate(list: List<Track>): List<Track> = list
                .filterNot { isExcludedForSeed(seedId, it) }
                .map { t -> dlById[t.id] ?: t.copy(isFavorite = t.id in currentFavoriteIds) }

            val hydrated = raw.copy(
                relatedMusic = hydrate(raw.relatedMusic),
                musicYouMightLike = hydrate(raw.musicYouMightLike),
                otherPerformances = hydrate(raw.otherPerformances),
                isLoading = false
            )
            relatedContentCache[seedId] = hydrated

            // Enrich reserve pool with related tracks so queue replacements feel super relevant
            if (_uiState.value.currentTrack.id == seedId) {
                val poolIds = radioReservePool.map { it.id }.toSet()
                (hydrated.relatedMusic + hydrated.musicYouMightLike).forEach { t ->
                    if (t.id !in poolIds && !isExcludedForSeed(seedId, t)) {
                        radioReservePool.add(t)
                    }
                }
                _uiState.update { it.copy(relatedContent = hydrated) }
            }
        }
    }

    /**
     * Uses YouTube Music's real Song Radio (`RDAMVM<videoId>`) recommendation engine so queueing
     * automatically pulls popular tracks by the same artist/band AND related artists in the same genre & era.
     */
    private fun populateSmartRadio(seedTrack: Track, replaceContext: Boolean, label: String) {
        autoplayJob?.cancel()
        autoplayJob = viewModelScope.launch {
            val seedVideoId = seedTrack.youtubeVideoId
                ?: seedTrack.spotifyUri?.let { spotifyToYtVideoCache[it] }
                ?: findVerifiedYouTubeSearchMatch(seedTrack.title, seedTrack.artist, seedTrack.durationSec)?.youtubeVideoId

            val rawRadio = if (!seedVideoId.isNullOrBlank()) {
                ytMusicClient.fetchSongRadio(seedVideoId, limit = 40)
            } else emptyList()

            val downloadedById = downloadManager.downloadedTracks.value.associateBy { it.id }
            val dontRepeat = _uiState.value.settings.extended.dontRepeatInSession
            val recentIds = (_uiState.value.history.take(8).map { it.id } + seedTrack.id).toSet() +
                if (dontRepeat) sessionPlayedIds else emptySet()
            val enriched = rawRadio
                .filterNot {
                    it.id in recentIds ||
                        (dontRepeat && it.youtubeVideoId != null && it.youtubeVideoId in sessionPlayedIds) ||
                        (seedVideoId != null && it.youtubeVideoId == seedVideoId) ||
                        isExcludedForSeed(seedTrack.id, it)
                }
                .map { t -> downloadedById[t.id] ?: t.copy(isFavorite = t.id in currentFavoriteIds) }

            if (enriched.isNotEmpty()) {
                val primaryBatch = enriched.take(20)
                val reserveBatch = enriched.drop(20)
                if (replaceContext) {
                    radioReservePool.clear()
                }
                radioReservePool.addAll(reserveBatch)

                _uiState.update { cur ->
                    if (cur.currentTrack.id != seedTrack.id && !replaceContext) return@update cur
                    val newContext = if (replaceContext || cur.contextQueue.isEmpty()) {
                        primaryBatch
                    } else {
                        val existingIds = cur.contextQueue.map { it.id }.toSet()
                        cur.contextQueue + primaryBatch.filterNot { it.id in existingIds }
                    }
                    fullContextList = listOf(seedTrack) + newContext
                    cur.copy(
                        contextQueue = newContext,
                        queueSourceLabel = if (replaceContext || cur.contextQueue.isEmpty()) label else cur.queueSourceLabel
                    )
                }
                persistPlaybackQueue()
                scheduleQueuePrefetch()
            }
        }
    }

    private fun persistPlaybackQueue() {
        saveQueueJob?.cancel()
        saveQueueJob = viewModelScope.launch {
            delay(120L)
            val st = _uiState.value
            if (!st.hasActiveTrack) return@launch
            playbackQueueStore.save(
                SavedPlaybackSession(
                    currentTrack = st.currentTrack,
                    userQueue = st.userQueue,
                    contextQueue = st.contextQueue,
                    queueSourceLabel = st.queueSourceLabel,
                    shuffleEnabled = st.shuffleEnabled,
                    repeatMode = st.repeatMode,
                    positionSec = st.positionSec
                )
            )
        }
    }

    private fun startPlaybackForTrack(resolvedTrack: Track, forceFreshStream: Boolean = false) {
        sessionPlayedIds.add(resolvedTrack.id)
        resolvedTrack.youtubeVideoId?.let { sessionPlayedIds.add(it) }
        crossfadeTriggeredTrackId = null
        if (!forceFreshStream) {
            lastErrorRetryTrackId = null
            queueLoadMoreJob?.cancel()
            queueLoadMoreUsedPivots.clear()
            _uiState.update {
                it.copy(
                    isLoadingMoreQueue = false,
                    queueLoadMoreCount = 0,
                    queueHasMoreRelated = true
                )
            }
        }
        streamResolveJob?.cancel()
        resolveSlowJob?.cancel()
        bufferingSlowJob?.cancel()
        refreshDynamicPaletteForCurrentTrack()
        maybeFetchLyricsForCurrentTrack()
        viewModelScope.launch {
            historyStore.recordPlay(resolvedTrack)
            scrobbleManager.onTrackStarted(resolvedTrack)
            if (_uiState.value.audraConnect.isPaired && !resolvedTrack.youtubeVideoId.isNullOrBlank()) {
                audraConnectClient.sendRecentTrack(resolvedTrack)
            }
        }
        discordRpc.updatePlayback(resolvedTrack, true, 0)

        val mc = controller ?: return
        val fadeInMs = _uiState.value.settings.extended.fadeOnPlayPauseMs.coerceIn(0, 1000)
        val cfFadeInMs = if (_uiState.value.settings.extended.automixEnabled) 900 else (_uiState.value.audioEngine.crossfadeSeconds * 250).coerceAtMost(1200)
        val effectiveFadeIn = maxOf(fadeInMs, cfFadeInMs)
        if (effectiveFadeIn > 0) {
            rampControllerVolume(mc, from = 0.08f, to = 1f, durationMs = effectiveFadeIn.toLong())
        } else {
            volumeFadeJob?.cancel()
            mc.volume = 1f
        }
        mc.repeatMode = if (_uiState.value.repeatMode == RepeatMode.ONE && !_uiState.value.sleepTimerEndOfTrack) {
            Player.REPEAT_MODE_ONE
        } else {
            Player.REPEAT_MODE_OFF
        }

        // Case 1: Local, Offline-Downloaded, or Direct Lossless HTTP Stream (FLAC / OpenSubsonic / Radio Paradise)
        if (!resolvedTrack.mediaUri.isNullOrBlank()) {
            val mediaUri = resolvedTrack.mediaUri
            val isRemoteStream = mediaUri.startsWith("http://", ignoreCase = true) ||
                mediaUri.startsWith("https://", ignoreCase = true)
            val knownLoudnessDb = if (isRemoteStream) null else {
                downloadManager.getStoredLoudnessDb(resolvedTrack.id)
                    ?: trackLoudnessAnalyzer.getCachedLoudnessDb(mediaUri)
            }
            val normActive = _uiState.value.audioEngine.let { it.loudnessNormalization && !it.bitPerfectEnabled }

            if (isRemoteStream || knownLoudnessDb != null || !normActive) {
                _uiState.update { it.copy(isResolvingStream = false) }
                mc.setMediaItem(resolvedTrack.toMediaItem(mediaUri, knownLoudnessDb))
                mc.prepare()
                mc.play()
                listenTogetherClient.broadcastSync(resolvedTrack, true, 0)
                scheduleQueuePrefetch()
            } else {
                streamResolveJob = viewModelScope.launch {
                    val scannedDb = withTimeoutOrNull(420L) {
                        trackLoudnessAnalyzer.measureOrGetLoudnessDb(mediaUri, resolvedTrack.durationSec)
                    }
                    _uiState.update { it.copy(isResolvingStream = false) }
                    mc.setMediaItem(resolvedTrack.toMediaItem(mediaUri, scannedDb))
                    mc.prepare()
                    mc.play()
                    listenTogetherClient.broadcastSync(resolvedTrack, true, 0)
                    scheduleQueuePrefetch()
                    if (scannedDb == null) {
                        viewModelScope.launch {
                            val lateDb = trackLoudnessAnalyzer.measureOrGetLoudnessDb(mediaUri, resolvedTrack.durationSec)
                            if (lateDb != null && _uiState.value.currentTrack.id == resolvedTrack.id) {
                                AudraEngineBridge.deliverLateLoudnessDb(lateDb)
                            }
                        }
                    }
                }
            }
            return
        }

        // Case 2: Pre-cached Queue Track on disk (0ms instant playback — works with ZERO internet!)
        val directVideoId = resolvedTrack.youtubeVideoId ?: resolvedTrack.spotifyUri?.let { spotifyToYtVideoCache[it] }
        if (!forceFreshStream && !directVideoId.isNullOrBlank()) {
            val preCached = queuePrefetchCache.getCachedAudio(directVideoId)
            if (preCached != null) {
                val enriched = resolvedTrack.copy(
                    youtubeVideoId = directVideoId,
                    format = preCached.formatInfo,
                    durationSec = if (preCached.durationSec > 0) preCached.durationSec else resolvedTrack.durationSec
                )
                _uiState.update { cur ->
                    if (cur.currentTrack.id == enriched.id) {
                        cur.copy(
                            isResolvingStream = false,
                            currentTrack = enriched.preservingLiveMetadataFrom(cur.currentTrack)
                        )
                    } else cur.copy(isResolvingStream = false)
                }
                val preCachedLoudness = preCached.loudnessDb
                    ?: trackLoudnessAnalyzer.getCachedLoudnessDb(preCached.fileUri)
                mc.setMediaItem(enriched.toMediaItem(preCached.fileUri, preCachedLoudness))
                mc.prepare()
                mc.play()
                listenTogetherClient.broadcastSync(enriched, true, 0)
                scheduleQueuePrefetch()
                if (preCachedLoudness == null && _uiState.value.audioEngine.let { it.loudnessNormalization && !it.bitPerfectEnabled }) {
                    viewModelScope.launch {
                        val lateDb = trackLoudnessAnalyzer.measureOrGetLoudnessDb(preCached.fileUri, enriched.durationSec)
                        if (lateDb != null && _uiState.value.currentTrack.id == enriched.id) {
                            AudraEngineBridge.deliverLateLoudnessDb(lateDb)
                        }
                    }
                }
                return
            }
        }

        // Case 3: Live YouTube Music OR Spotify Track (fast ~150ms direct resolver + TTL cache!)
        if (!directVideoId.isNullOrBlank() || !resolvedTrack.spotifyUri.isNullOrBlank()) {
            streamResolveJob = viewModelScope.launch {
                val cachedUrlHit = !forceFreshStream && directVideoId != null &&
                    ytMusicClient.getCachedAudioStream(directVideoId) != null
                if (!cachedUrlHit) {
                    _uiState.update { it.copy(isResolvingStream = true) }
                    resolveSlowJob?.cancel()
                    resolveSlowJob = viewModelScope.launch {
                        delay(2_400L)
                        if (_uiState.value.isResolvingStream) {
                            networkMonitor.reportSlowNetwork()
                        }
                    }
                }

                var matchedArtworkUri: String? = null
                val videoId = directVideoId ?: run {
                    val match = findVerifiedYouTubeSearchMatch(resolvedTrack.title, resolvedTrack.artist, resolvedTrack.durationSec)
                    matchedArtworkUri = match?.artwork?.imageUri
                    match?.youtubeVideoId?.also { foundVid ->
                        resolvedTrack.spotifyUri?.let { spotifyToYtVideoCache[it] = foundVid }
                    }
                }
                val spKey = resolvedTrack.spotifyUri
                    ?: resolvedTrack.id.takeIf { it.startsWith("sp_") }?.removePrefix("sp_")
                val exactArtworkUri = when {
                    !spKey.isNullOrBlank() ->
                        spotifyClient.fetchTrackCoverUrl(spKey)
                            ?: matchedArtworkUri
                            ?: resolvedTrack.artwork.imageUri
                    isReliablePerTrackCover(resolvedTrack.artwork.imageUri) -> resolvedTrack.artwork.imageUri
                    else -> matchedArtworkUri ?: resolvedTrack.artwork.imageUri
                }
                if (videoId.isNullOrBlank()) {
                    resolveSlowJob?.cancel()
                    _uiState.update {
                        it.copy(
                            isResolvingStream = false,
                            snackbarMessage = "Could not match \"${resolvedTrack.title}\" on YouTube Music"
                        )
                    }
                    return@launch
                }

                // Check disk pre-cache again if Spotify URI just resolved to a videoId
                if (!forceFreshStream) {
                    val preCached = queuePrefetchCache.getCachedAudio(videoId)
                    if (preCached != null) {
                        resolveSlowJob?.cancel()
                        val enriched = resolvedTrack.copy(
                            youtubeVideoId = videoId,
                            format = preCached.formatInfo,
                            durationSec = if (preCached.durationSec > 0) preCached.durationSec else resolvedTrack.durationSec,
                            artwork = if (exactArtworkUri != resolvedTrack.artwork.imageUri) {
                                resolvedTrack.artwork.copy(imageUri = exactArtworkUri)
                            } else resolvedTrack.artwork
                        )
                        if (exactArtworkUri != resolvedTrack.artwork.imageUri) {
                            historyStore.healTrackMetadata(mapOf(enriched.id to enriched))
                        }
                        _uiState.update { cur ->
                            if (cur.currentTrack.id == enriched.id) {
                                cur.copy(
                                    isResolvingStream = false,
                                    currentTrack = enriched.preservingLiveMetadataFrom(cur.currentTrack)
                                )
                            } else cur.copy(isResolvingStream = false)
                        }
                        if (exactArtworkUri != resolvedTrack.artwork.imageUri) {
                            refreshDynamicPaletteForCurrentTrack()
                        }
                        val preCachedLoudness = preCached.loudnessDb
                            ?: trackLoudnessAnalyzer.getCachedLoudnessDb(preCached.fileUri)
                        mc.setMediaItem(enriched.toMediaItem(preCached.fileUri, preCachedLoudness))
                        mc.prepare()
                        mc.play()
                        listenTogetherClient.broadcastSync(enriched, true, 0)
                        scheduleQueuePrefetch()
                        if (preCachedLoudness == null && _uiState.value.audioEngine.let { it.loudnessNormalization && !it.bitPerfectEnabled }) {
                            viewModelScope.launch {
                                val lateDb = trackLoudnessAnalyzer.measureOrGetLoudnessDb(preCached.fileUri, enriched.durationSec)
                                if (lateDb != null && _uiState.value.currentTrack.id == enriched.id) {
                                    AudraEngineBridge.deliverLateLoudnessDb(lateDb)
                                }
                            }
                        }
                        return@launch
                    }
                }

                val activeMaxBitrate = activeStreamingMaxBitrateKbps()
                val extStream = _uiState.value.settings.extended
                val connectedLosslessUpgrade = if (
                    extStream.losslessAudioEnabled &&
                    activeMaxBitrate == Int.MAX_VALUE &&
                    (extStream.pcLosslessEnabled || extStream.jellyfinEnabled || extStream.subsonicEnabled)
                ) {
                    withTimeoutOrNull(2_400L) {
                        losslessClient.resolveFirstConnectedLosslessMatch(
                            ext = extStream,
                            title = resolvedTrack.title,
                            artist = resolvedTrack.artist
                        )
                    }
                } else null
                val stream = connectedLosslessUpgrade ?: ytMusicClient.resolveAudioStream(
                    videoId = videoId,
                    forceRefresh = forceFreshStream,
                    skipFastPath = forceFreshStream,
                    maxBitrateKbps = activeMaxBitrate
                )
                resolveSlowJob?.cancel()
                _uiState.update { it.copy(isResolvingStream = false) }
                if (stream == null) {
                    _uiState.update {
                        it.copy(snackbarMessage = "No connection — couldn't load \"${resolvedTrack.title}\"")
                    }
                    return@launch
                }
                networkMonitor.reportHealthyNetwork()

                val enriched = resolvedTrack.copy(
                    youtubeVideoId = videoId,
                    format = stream.formatInfo,
                    durationSec = if (stream.durationSec in 1..86_400) stream.durationSec else resolvedTrack.durationSec.coerceIn(0, 86_400),
                    artwork = if (exactArtworkUri != resolvedTrack.artwork.imageUri) {
                        resolvedTrack.artwork.copy(imageUri = exactArtworkUri)
                    } else resolvedTrack.artwork
                )
                if (exactArtworkUri != resolvedTrack.artwork.imageUri) {
                    historyStore.healTrackMetadata(mapOf(enriched.id to enriched))
                }
                _uiState.update { cur ->
                    if (cur.currentTrack.id == enriched.id) {
                        cur.copy(currentTrack = enriched.preservingLiveMetadataFrom(cur.currentTrack))
                    } else cur
                }
                if (exactArtworkUri != resolvedTrack.artwork.imageUri) {
                    refreshDynamicPaletteForCurrentTrack()
                }

                mc.repeatMode = if (_uiState.value.repeatMode == RepeatMode.ONE && !_uiState.value.sleepTimerEndOfTrack) {
                    Player.REPEAT_MODE_ONE
                } else {
                    Player.REPEAT_MODE_OFF
                }
                mc.setMediaItem(enriched.toMediaItem(stream.streamUrl, stream.loudnessDb))
                mc.prepare()
                mc.play()
                listenTogetherClient.broadcastSync(enriched, true, 0)
                scheduleQueuePrefetch()
            }
            return
        }

        mc.pause()
        _uiState.update {
            it.copy(
                isPlaying = false,
                snackbarMessage = "Search any song in Search/Explore or grant Local Music access to play!"
            )
        }
    }

    private fun Track.preservingLiveMetadataFrom(current: Track): Track {
        val keepColors = artwork.imageUri == current.artwork.imageUri
        return copy(
            lyrics = current.lyrics.ifEmpty { lyrics },
            artwork = if (keepColors) {
                artwork.copy(
                    primaryColor = current.artwork.primaryColor,
                    secondaryColor = current.artwork.secondaryColor,
                    accentColor = current.artwork.accentColor
                )
            } else artwork
        )
    }

    /**
     * Spotify-style background queue pre-loader:
     * Once a track is playing, automatically buffers full audio on disk for the next 5 songs
     * in the queue so skips are 0ms instant and up to 5 upcoming songs play seamlessly even
     * with no internet or unstable signal.
     */
    private fun scheduleQueuePrefetch() {
        persistPlaybackQueue()
        if (_uiState.value.settings.localOnlyMode) return
        queuePrefetchJob?.cancel()
        queuePrefetchJob = viewModelScope.launch {
            // Brief head start so the currently starting song gets 100% bandwidth first
            delay(550L)

            val st = _uiState.value
            val upcoming5 = (st.userQueue + st.contextQueue)
                .distinctBy { it.id }
                .take(5)
            val targets = buildList {
                addAll(upcoming5)
                if (st.hasActiveTrack && st.currentTrack.mediaUri.isNullOrBlank()) {
                    add(st.currentTrack)
                }
            }.distinctBy { it.id }

            if (targets.isEmpty()) return@launch

            suspend fun cacheSingle(track: Track) {
                if (!track.mediaUri.isNullOrBlank()) return
                val vid = track.youtubeVideoId
                    ?: track.spotifyUri?.let { spotifyToYtVideoCache[it] }
                    ?: if (!track.spotifyUri.isNullOrBlank()) {
                        findVerifiedYouTubeSearchMatch(track.title, track.artist, track.durationSec)
                            ?.youtubeVideoId?.also { found ->
                                spotifyToYtVideoCache[track.spotifyUri] = found
                            }
                    } else null

                if (vid.isNullOrBlank()) return
                if (queuePrefetchCache.isCached(vid)) return
                val stream = ytMusicClient.resolveAudioStream(vid) ?: return
                queuePrefetchCache.prefetch(vid, stream)
            }

            // Priority 1: Pre-cache the immediate next song first so Next is instant right away
            cacheSingle(targets.first())

            // Priority 2: Pre-cache remaining up-to-5 queue songs (2 concurrent workers)
            val rest = targets.drop(1)
            if (rest.isNotEmpty()) {
                val sem = Semaphore(permits = 2)
                coroutineScope {
                    rest.forEach { t ->
                        launch {
                            sem.withPermit { cacheSingle(t) }
                        }
                    }
                }
            }
        }
    }

    fun playCollection(collection: MusicCollection, shuffle: Boolean = false) {
        val state = _uiState.value
        val rawTracks = collection.trackIds.mapNotNull { id -> state.tracks.find { it.id == id } }
        val collectionTracks = if (state.isOfflineExperience) {
            rawTracks.filter { it.isPlayableOffline }
        } else rawTracks
        if (collectionTracks.isNotEmpty()) {
            val effectiveShuffle = if (shuffle) true else if (state.settings.extended.playResetsShuffle) false else state.shuffleEnabled
            val ordered = if (effectiveShuffle) collectionTracks.shuffled() else collectionTracks
            _uiState.update { it.copy(shuffleEnabled = effectiveShuffle) }
            AudraEngineBridge.updatePlaybackModes(effectiveShuffle, _uiState.value.repeatMode)
            playTrack(ordered.first(), ordered, sourceLabel = collection.title)
            return
        }
        if (state.isOfflineExperience) {
            _uiState.update { it.copy(snackbarMessage = "No offline playable songs in \"${collection.title}\"") }
            return
        }

        // Lazy-load YouTube or Spotify playlist tracks and immediately start playing
        val ytId = collection.ytBrowseId
        val spId = collection.spotifyPlaylistId
        if (ytId.isNullOrBlank() && spId.isNullOrBlank()) return

        viewModelScope.launch {
            _uiState.update { it.copy(snackbarMessage = "Loading \"${collection.title}\"...") }
            val fetched = when {
                !spId.isNullOrBlank() -> cachedSpotifyPlaylistTracksMap[spId]
                    ?: spotifyClient.fetchPlaylistTracks(spId, ensureSpotifyAccessToken()).also {
                        if (it.isNotEmpty()) cachedSpotifyPlaylistTracksMap[spId] = it
                    }
                !ytId.isNullOrBlank() -> cachedYtPlaylistTracksMap[ytId]
                    ?: ytMusicClient.fetchPlaylistTracks(ytId, ytMusicClient.authCookie).also {
                        if (it.isNotEmpty()) cachedYtPlaylistTracksMap[ytId] = it
                    }
                else -> emptyList()
            }
            if (fetched.isEmpty()) {
                _uiState.update { it.copy(snackbarMessage = "No playable tracks found in \"${collection.title}\"") }
                return@launch
            }
            rebuildMergedLibrary()
            val effectiveShuffle = if (shuffle) true else if (_uiState.value.settings.extended.playResetsShuffle) false else _uiState.value.shuffleEnabled
            val ordered = if (effectiveShuffle) fetched.shuffled() else fetched
            _uiState.update { it.copy(shuffleEnabled = effectiveShuffle) }
            AudraEngineBridge.updatePlaybackModes(effectiveShuffle, _uiState.value.repeatMode)
            playTrack(ordered.first(), ordered, sourceLabel = collection.title)
        }
    }

    /** Tap a song inside "Next in queue" (Spotify / YT Music behavior: pops skipped items before it). */
    fun playFromUserQueue(index: Int) {
        val state = _uiState.value
        if (index !in state.userQueue.indices) return
        val chosen = state.userQueue[index]
        val remainingUser = state.userQueue.drop(index + 1)
        val updatedHistory = if (state.hasActiveTrack && state.currentTrack.id != chosen.id) {
            pushToBackStack(state.currentTrack)
            (listOf(state.currentTrack) + state.history).distinctBy { it.id }.take(30)
        } else state.history

        _uiState.update {
            it.copy(
                currentTrack = chosen,
                userQueue = remainingUser,
                history = updatedHistory,
                positionSec = 0
            )
        }
        startPlaybackForTrack(chosen)
        persistPlaybackQueue()
    }

    /** Tap a song inside "Next from ..." context queue. */
    fun playFromContextQueue(index: Int) {
        val state = _uiState.value
        if (index !in state.contextQueue.indices) return
        val chosen = state.contextQueue[index]
        val remainingContext = state.contextQueue.drop(index + 1)
        val updatedHistory = if (state.hasActiveTrack && state.currentTrack.id != chosen.id) {
            pushToBackStack(state.currentTrack)
            (listOf(state.currentTrack) + state.history).distinctBy { it.id }.take(30)
        } else state.history

        _uiState.update {
            it.copy(
                currentTrack = chosen,
                contextQueue = remainingContext,
                history = updatedHistory,
                positionSec = 0
            )
        }
        startPlaybackForTrack(chosen)
        persistPlaybackQueue()
    }

    private fun rampControllerVolume(
        mc: MediaController,
        from: Float,
        to: Float,
        durationMs: Long,
        onFinished: (() -> Unit)? = null
    ) {
        volumeFadeJob?.cancel()
        if (durationMs <= 40L) {
            mc.volume = to.coerceIn(0f, 1f)
            onFinished?.invoke()
            return
        }
        volumeFadeJob = viewModelScope.launch {
            val steps = (durationMs / 35L).toInt().coerceIn(3, 30)
            val stepMs = durationMs / steps
            mc.volume = from.coerceIn(0f, 1f)
            for (i in 1..steps) {
                delay(stepMs)
                val frac = i.toFloat() / steps.toFloat()
                mc.volume = (from + (to - from) * frac).coerceIn(0f, 1f)
            }
            onFinished?.invoke()
        }
    }

    fun togglePlayPause(bypassRemoteForward: Boolean = false) {
        val state = _uiState.value
        if (!state.hasActiveTrack) return
        if (!bypassRemoteForward && state.audraConnect.isControllingRemote) {
            val remoteId = state.audraConnect.activeDeviceId ?: return
            val nextPlaying = !state.isPlaying
            audraConnectClient.sendRemoteCommand(
                targetDeviceId = remoteId,
                action = if (nextPlaying) "PLAY" else "PAUSE"
            )
            _uiState.update { it.copy(isPlaying = nextPlaying) }
            return
        }
        val mc = controller ?: return
        if (state.isResolvingStream) {
            streamResolveJob?.cancel()
            resolveSlowJob?.cancel()
            mc.pause()
            _uiState.update { it.copy(isResolvingStream = false, isPlaying = false) }
            return
        }
        val startingOrResuming = mc.mediaItemCount == 0 || (!mc.isPlaying && !mc.playWhenReady)
        if (startingOrResuming && audraConnectClient.state.value.isPaired) {
            audraConnectClient.setLocalAsActiveDevice()
        }
        val fadeMs = state.settings.extended.fadeOnPlayPauseMs.coerceIn(0, 1000).toLong()
        if (mc.mediaItemCount == 0) {
            startPlaybackForTrack(state.currentTrack)
        } else if (mc.isPlaying || mc.playWhenReady) {
            if (fadeMs > 0L) {
                _uiState.update { it.copy(isPlaying = false) }
                rampControllerVolume(mc, from = mc.volume.coerceIn(0.1f, 1f), to = 0.02f, durationMs = fadeMs) {
                    mc.pause()
                    mc.volume = 1f
                }
            } else {
                volumeFadeJob?.cancel()
                mc.pause()
                _uiState.update { it.copy(isPlaying = false) }
            }
        } else {
            if (fadeMs > 0L) {
                mc.volume = 0.05f
                mc.play()
                rampControllerVolume(mc, from = 0.05f, to = 1f, durationMs = fadeMs)
            } else {
                volumeFadeJob?.cancel()
                mc.volume = 1f
                mc.play()
            }
        }

        // If user reopened Audra and pressed Play on a song with no queue yet, immediately build a queue!
        if (startingOrResuming && state.userQueue.isEmpty() && state.contextQueue.isEmpty()) {
            if (!state.settings.localOnlyMode) {
                if (autoplayJob?.isActive != true) {
                    populateSmartRadio(
                        seedTrack = state.currentTrack,
                        replaceContext = false,
                        label = "${state.currentTrack.artist} Radio"
                    )
                }
            } else {
                val localNext = state.tracks.filterNot { it.id == state.currentTrack.id }
                if (localNext.isNotEmpty()) {
                    fullContextList = listOf(state.currentTrack) + localNext
                    _uiState.update {
                        it.copy(
                            contextQueue = if (it.shuffleEnabled) localNext.shuffled() else localNext,
                            queueSourceLabel = "Library"
                        )
                    }
                    persistPlaybackQueue()
                }
            }
        }
    }

    fun seekTo(fraction: Float) {
        val state = _uiState.value
        val targetSec = (fraction.coerceIn(0f, 1f) * state.currentTrack.durationSec).toInt()
        seekToSeconds(targetSec)
    }

    fun seekToSeconds(seconds: Int, bypassRemoteForward: Boolean = false) {
        val clamped = seconds.coerceIn(0, _uiState.value.currentTrack.durationSec.coerceAtLeast(1))
        if (!bypassRemoteForward && _uiState.value.audraConnect.isControllingRemote) {
            val remoteId = _uiState.value.audraConnect.activeDeviceId ?: return
            audraConnectClient.sendRemoteCommand(
                targetDeviceId = remoteId,
                action = "SEEK",
                positionMs = clamped * 1000L
            )
            _uiState.update { it.copy(positionSec = clamped) }
            return
        }
        val mc = controller
        if (mc != null && mc.mediaItemCount > 0) {
            mc.seekTo(clamped * 1000L)
        }
        _uiState.update { it.copy(positionSec = clamped) }
        val st = _uiState.value
        if (st.hasActiveTrack) {
            discordRpc.updatePlayback(st.currentTrack, st.isPlaying, clamped)
            listenTogetherClient.broadcastSync(st.currentTrack, st.isPlaying, clamped)
            broadcastLocalConnectState(forceRelay = false)
        }
    }

    fun skipNext() {
        advanceToNextTrack(fromAutoAdvance = false)
    }

    private fun advanceToNextTrack(fromAutoAdvance: Boolean, bypassRemoteForward: Boolean = false) {
        val state = _uiState.value
        if (!state.hasActiveTrack) return
        if (!bypassRemoteForward && !fromAutoAdvance && state.audraConnect.isControllingRemote) {
            val remoteId = state.audraConnect.activeDeviceId ?: return
            audraConnectClient.sendRemoteCommand(targetDeviceId = remoteId, action = "NEXT")
            return
        }

        // Repeat One on natural finish
        if (fromAutoAdvance && state.repeatMode == RepeatMode.ONE) {
            seekToSeconds(0)
            controller?.play()
            return
        }

        // 1. Always play manually queued "Next in queue" tracks FIRST in exact FIFO order (like Spotify & YT Music!)
        if (state.userQueue.isNotEmpty()) {
            val next = state.userQueue.first()
            val remainingUser = state.userQueue.drop(1)
            if (state.currentTrack.id != next.id) pushToBackStack(state.currentTrack)
            val updatedHistory = (listOf(state.currentTrack) + state.history).distinctBy { it.id }.take(30)
            _uiState.update {
                it.copy(
                    currentTrack = next,
                    userQueue = remainingUser,
                    history = updatedHistory,
                    positionSec = 0
                )
            }
            startPlaybackForTrack(next)
            persistPlaybackQueue()
            return
        }

        // 2. Otherwise advance cleanly through the top of "Up Next" context queue
        //    (contextQueue is already shuffled when shuffle is toggled ON, so UP NEXT order matches Next 1:1)
        if (state.contextQueue.isNotEmpty()) {
            val next = state.contextQueue.first()
            val remainingContext = state.contextQueue.drop(1)
            if (state.currentTrack.id != next.id) pushToBackStack(state.currentTrack)
            val updatedHistory = (listOf(state.currentTrack) + state.history).distinctBy { it.id }.take(30)
            _uiState.update {
                it.copy(
                    currentTrack = next,
                    contextQueue = remainingContext,
                    history = updatedHistory,
                    positionSec = 0
                )
            }
            startPlaybackForTrack(next)
            persistPlaybackQueue()
            // Keep endless radio flowing when reaching the final 2 songs of context (when Repeat is OFF)
            if (remainingContext.size <= 2 && state.repeatMode == RepeatMode.OFF && !state.settings.localOnlyMode) {
                populateSmartRadio(
                    seedTrack = next,
                    replaceContext = false,
                    label = "${next.artist} Radio"
                )
            }
            return
        }

        // 3. If Repeat ALL is enabled (or user manually pressed Next with a multi-track context), wrap around cleanly
        if ((state.repeatMode == RepeatMode.ALL || !fromAutoAdvance) && fullContextList.size > 1) {
            val wrapped = if (state.shuffleEnabled) fullContextList.shuffled() else fullContextList
            val nextIdx = if (wrapped.first().id == state.currentTrack.id && wrapped.size > 1) 1 else 0
            val next = wrapped[nextIdx]
            val rest = wrapped.toMutableList().apply { removeAt(nextIdx) }
            if (state.currentTrack.id != next.id) pushToBackStack(state.currentTrack)
            val updatedHistory = (listOf(state.currentTrack) + state.history).distinctBy { it.id }.take(30)
            _uiState.update {
                it.copy(
                    currentTrack = next,
                    contextQueue = rest,
                    history = updatedHistory,
                    positionSec = 0
                )
            }
            startPlaybackForTrack(next)
            persistPlaybackQueue()
            return
        }

        // 3b. Honor "Continue to next album" when an album/collection finishes before AutoPlay radio
        if (state.settings.extended.continueToNextAlbum && state.repeatMode == RepeatMode.OFF && state.collections.size > 1) {
            val curColIdx = state.collections.indexOfFirst { it.title.equals(state.queueSourceLabel, ignoreCase = true) }
            if (curColIdx >= 0) {
                val nextCol = state.collections[(curColIdx + 1) % state.collections.size]
                if (nextCol.trackIds.isNotEmpty()) {
                    _uiState.update { it.copy(snackbarMessage = "Continuing to \"${nextCol.title}\"") }
                    playCollection(nextCol, shuffle = state.shuffleEnabled && !state.settings.extended.playResetsShuffle)
                    return
                }
            }
        }

        // 4. Safety net: if both queues are empty (e.g. reopened app or finished last song),
        // fetch live Song Radio right now and jump straight to the next related track!
        if (!state.settings.localOnlyMode && (!fromAutoAdvance || state.repeatMode == RepeatMode.OFF)) {
            val seed = state.currentTrack
            autoplayJob?.cancel()
            _uiState.update { it.copy(isResolvingStream = true) }
            autoplayJob = viewModelScope.launch {
                val seedVideoId = seed.youtubeVideoId
                    ?: seed.spotifyUri?.let { spotifyToYtVideoCache[it] }
                    ?: findVerifiedYouTubeSearchMatch(seed.title, seed.artist, seed.durationSec)?.youtubeVideoId
                val rawRadio = if (!seedVideoId.isNullOrBlank()) {
                    ytMusicClient.fetchSongRadio(seedVideoId, limit = 25)
                } else emptyList()
                val downloadedById = downloadManager.downloadedTracks.value.associateBy { it.id }
                val candidates = rawRadio
                    .filterNot { it.id == seed.id || (seedVideoId != null && it.youtubeVideoId == seedVideoId) }
                    .map { t -> downloadedById[t.id] ?: t.copy(isFavorite = t.id in currentFavoriteIds) }
                    .ifEmpty {
                        (state.exploreTracks + state.tracks + state.history)
                            .distinctBy { it.id }
                            .filterNot { it.id == seed.id }
                    }
                if (candidates.isNotEmpty()) {
                    val ordered = if (_uiState.value.shuffleEnabled) candidates.shuffled() else candidates
                    val next = ordered.first()
                    val remaining = ordered.drop(1)
                    fullContextList = listOf(next) + remaining
                    if (seed.id != next.id) pushToBackStack(seed)
                    val updatedHistory = (listOf(seed) + _uiState.value.history).distinctBy { it.id }.take(30)
                    _uiState.update {
                        it.copy(
                            currentTrack = next,
                            contextQueue = remaining,
                            queueSourceLabel = "${seed.artist} Radio",
                            history = updatedHistory,
                            positionSec = 0
                        )
                    }
                    startPlaybackForTrack(next)
                    persistPlaybackQueue()
                } else {
                    _uiState.update { it.copy(isResolvingStream = false) }
                }
            }
            return
        }

        // 5. Offline / local-only fallback: pick another available song from library or history
        val offlineFallback = (state.tracks + state.history)
            .distinctBy { it.id }
            .filterNot { it.id == state.currentTrack.id }
        if (!fromAutoAdvance && offlineFallback.isNotEmpty()) {
            val ordered = if (state.shuffleEnabled) offlineFallback.shuffled() else offlineFallback
            val next = ordered.first()
            fullContextList = ordered
            if (state.currentTrack.id != next.id) pushToBackStack(state.currentTrack)
            val updatedHistory = (listOf(state.currentTrack) + state.history).distinctBy { it.id }.take(30)
            _uiState.update {
                it.copy(
                    currentTrack = next,
                    contextQueue = ordered.drop(1),
                    queueSourceLabel = "Library",
                    history = updatedHistory,
                    positionSec = 0
                )
            }
            startPlaybackForTrack(next)
            persistPlaybackQueue()
            return
        }

        // End of queue with Repeat OFF
        controller?.pause()
        _uiState.update { it.copy(isPlaying = false, positionSec = 0) }
    }

    fun skipPrevious(bypassRemoteForward: Boolean = false) {
        val state = _uiState.value
        if (!state.hasActiveTrack) return
        if (!bypassRemoteForward && state.audraConnect.isControllingRemote) {
            val remoteId = state.audraConnect.activeDeviceId ?: return
            audraConnectClient.sendRemoteCommand(targetDeviceId = remoteId, action = "PREVIOUS")
            return
        }
        val mc = controller
        if (mc != null && mc.currentPosition > 4000L) {
            mc.seekTo(0L)
            _uiState.update { it.copy(positionSec = 0) }
            return
        }

        // Pop from the dedicated session back stack (never from historyStore's auto-updated history)
        // so repeated Previous/Next presses never ping-pong or duplicate tracks in the queue.
        var prev: Track? = null
        while (playbackBackStack.isNotEmpty()) {
            val candidate = playbackBackStack.removeFirst()
            if (candidate.id != state.currentTrack.id) {
                prev = candidate
                break
            }
        }

        if (prev != null) {
            val outgoing = state.currentTrack
            val updatedUserQueue = if (state.userQueue.isNotEmpty()) {
                listOf(outgoing) + state.userQueue.filterNot { it.id == outgoing.id || it.id == prev.id }
            } else {
                state.userQueue
            }
            val updatedContextQueue = if (state.userQueue.isEmpty()) {
                listOf(outgoing) + state.contextQueue.filterNot { it.id == outgoing.id || it.id == prev.id }
            } else {
                state.contextQueue.filterNot { it.id == outgoing.id || it.id == prev.id }
            }
            _uiState.update {
                it.copy(
                    currentTrack = prev,
                    userQueue = updatedUserQueue,
                    contextQueue = updatedContextQueue,
                    positionSec = 0
                )
            }
            startPlaybackForTrack(prev)
            persistPlaybackQueue()
        } else {
            seekToSeconds(0)
            mc?.play()
        }
    }

    fun toggleShuffle() {
        val next = !_uiState.value.shuffleEnabled
        _uiState.update { state ->
            val updatedContext = if (next && state.contextQueue.size > 1) {
                state.contextQueue.shuffled()
            } else {
                state.contextQueue
            }
            state.copy(shuffleEnabled = next, contextQueue = updatedContext)
        }
        AudraEngineBridge.updatePlaybackModes(next, _uiState.value.repeatMode)
        persistPlaybackQueue()
    }

    fun cycleRepeatMode() {
        val next = when (_uiState.value.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        controller?.repeatMode = if (next == RepeatMode.ONE && !_uiState.value.sleepTimerEndOfTrack) {
            Player.REPEAT_MODE_ONE
        } else {
            Player.REPEAT_MODE_OFF
        }
        _uiState.update { it.copy(repeatMode = next) }
        AudraEngineBridge.updatePlaybackModes(_uiState.value.shuffleEnabled, next)
        persistPlaybackQueue()
    }

    fun toggleFavorite(trackId: String) {
        val updatedSet = currentFavoriteIds.toMutableSet().apply {
            if (!add(trackId)) remove(trackId)
        }
        currentFavoriteIds = updatedSet

        _uiState.update { state ->
            state.copy(
                tracks = state.tracks.map { if (it.id == trackId) it.copy(isFavorite = trackId in updatedSet) else it },
                exploreTracks = state.exploreTracks.map { if (it.id == trackId) it.copy(isFavorite = trackId in updatedSet) else it },
                ytSearchResults = state.ytSearchResults.map { if (it.id == trackId) it.copy(isFavorite = trackId in updatedSet) else it },
                userQueue = state.userQueue.map { if (it.id == trackId) it.copy(isFavorite = trackId in updatedSet) else it },
                contextQueue = state.contextQueue.map { if (it.id == trackId) it.copy(isFavorite = trackId in updatedSet) else it },
                currentTrack = if (state.currentTrack.id == trackId) {
                    state.currentTrack.copy(isFavorite = trackId in updatedSet)
                } else state.currentTrack
            )
        }
        viewModelScope.launch { preferences.saveFavorites(updatedSet) }
        val st = _uiState.value
        val targetTrack = st.tracks.find { it.id == trackId }
            ?: st.exploreTracks.find { it.id == trackId }
            ?: st.homeQuickPicks.find { it.id == trackId }
            ?: st.ytSearchResults.find { it.id == trackId }
            ?: st.searchResults.songs.find { it.id == trackId }
            ?: st.searchResults.videos.find { it.id == trackId }
            ?: st.activeArtistProfile?.topSongs?.find { it.id == trackId }
            ?: st.relatedContent.relatedMusic.find { it.id == trackId }
            ?: st.userQueue.find { it.id == trackId }
            ?: st.contextQueue.find { it.id == trackId }
            ?: st.currentTrack.takeIf { it.id == trackId }
        val isNowLiked = trackId in updatedSet
        if (st.audraConnect.isPaired && targetTrack != null && !targetTrack.youtubeVideoId.isNullOrBlank()) {
            audraConnectClient.sendLikeDelta(targetTrack, isNowLiked)
        }
        if (isNowLiked && st.settings.extended.downloadLikedSongs && targetTrack != null &&
            targetTrack.source != AudioSource.LOCAL && !targetTrack.isDownloaded &&
            downloadQueueMap[targetTrack.id] == null
        ) {
            toggleDownload(targetTrack)
        }
    }

    fun removeDownloadedTrack(track: Track) {
        viewModelScope.launch {
            val removed = downloadManager.removeDownload(track)
            val removedUris = listOfNotNull(removed?.mediaUri, track.mediaUri).toSet()
            if (removedUris.isNotEmpty()) {
                val removedLocalIds = cachedLocalTracks
                    .filter { !it.mediaUri.isNullOrBlank() && it.mediaUri in removedUris }
                    .map { it.id }
                    .toSet()
                if (removedLocalIds.isNotEmpty()) {
                    cachedLocalTracks = cachedLocalTracks.filterNot { it.id in removedLocalIds }
                    cachedLocalCollections = cachedLocalCollections.mapNotNull { col ->
                        val remainingIds = col.trackIds.filterNot { it in removedLocalIds }
                        if (remainingIds.isEmpty()) null else col.copy(trackIds = remainingIds)
                    }
                }
            }
            rebuildMergedLibrary()
            _uiState.update {
                it.copy(snackbarMessage = "Deleted \"${track.title}\" from Downloads")
            }
        }
    }

    fun toggleDownload(track: Track) {
        if (track.source == AudioSource.LOCAL && !track.isDownloaded) return

        val existingInQueue = downloadQueueMap[track.id]
        if (existingInQueue != null) {
            when (existingInQueue.status) {
                DownloadTaskStatus.FAILED -> retryQueuedDownload(track.id)
                DownloadTaskStatus.PAUSED_BY_USER -> resumeQueuedDownload(track.id)
                DownloadTaskStatus.PAUSED_NO_INTERNET -> _uiState.update {
                    it.copy(snackbarMessage = "\"${track.title}\" is ${downloadNetworkBlockReason().lowercase()}")
                }
                DownloadTaskStatus.QUEUED -> _uiState.update {
                    it.copy(snackbarMessage = "\"${track.title}\" is already waiting in the download queue")
                }
                else -> _uiState.update {
                    it.copy(snackbarMessage = "\"${track.title}\" is already downloading")
                }
            }
            return
        }

        if (track.isDownloaded || track.source == AudioSource.DOWNLOADED) {
            removeDownloadedTrack(track)
            return
        }

        // Require Music & Audio storage access before saving files into Music/Audra
        val hasPerm = checkAudioPermission()
        if (!hasPerm) {
            _uiState.update {
                it.copy(
                    hasAudioPermission = false,
                    pendingDownloadPermissionTrack = track
                )
            }
            return
        }

        enqueueTracksForDownload(listOf(track))
    }

    private fun isDownloadNetworkAllowed(): Boolean {
        val net = networkMonitor.status.value
        if (net.state == NetworkConnectionState.OFFLINE) return false
        return when (_uiState.value.settings.downloadNetworkPolicy) {
            DownloadNetworkPolicy.WIFI_AND_DATA -> true
            DownloadNetworkPolicy.WIFI_ONLY -> net.isOnWifi
            DownloadNetworkPolicy.DATA_ONLY -> net.isOnCellular
        }
    }

    private fun downloadNetworkBlockReason(): String {
        val net = networkMonitor.status.value
        if (net.state == NetworkConnectionState.OFFLINE) return "Paused — waiting for internet"
        return when (_uiState.value.settings.downloadNetworkPolicy) {
            DownloadNetworkPolicy.WIFI_ONLY -> "Paused — waiting for Wi-Fi"
            DownloadNetworkPolicy.DATA_ONLY -> "Paused — waiting for Mobile Data"
            DownloadNetworkPolicy.WIFI_AND_DATA -> "Paused — waiting for internet"
        }
    }

    private fun restorePendingDownloadQueue(restored: List<DownloadQueueItem>) {
        val allowed = isDownloadNetworkAllowed()
        val blockReason = downloadNetworkBlockReason()
        for (item in restored) {
            if (downloadQueueMap.containsKey(item.track.id)) continue
            val initialStatus = when {
                item.status == DownloadTaskStatus.FAILED -> DownloadTaskStatus.FAILED
                item.status == DownloadTaskStatus.PAUSED_BY_USER -> DownloadTaskStatus.PAUSED_BY_USER
                !allowed -> DownloadTaskStatus.PAUSED_NO_INTERNET
                else -> DownloadTaskStatus.QUEUED
            }
            downloadQueueMap[item.track.id] = item.copy(
                status = initialStatus,
                statusDetail = when (initialStatus) {
                    DownloadTaskStatus.PAUSED_BY_USER -> "Paused"
                    DownloadTaskStatus.PAUSED_NO_INTERNET -> blockReason
                    else -> item.statusDetail
                }
            )
        }
        syncDownloadQueueUi(persist = false)
        if (allowed) {
            pumpDownloadQueue()
        }
    }

    private fun enqueueTracksForDownload(tracks: List<Track>) {
        val allowed = isDownloadNetworkAllowed()
        val blockReason = downloadNetworkBlockReason()
        val addedTracks = mutableListOf<Track>()
        for (track in tracks) {
            if (track.source == AudioSource.LOCAL || track.isDownloaded) continue
            val isDirectDownloadableHttp = track.mediaUri?.let {
                (it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)) &&
                    !track.id.startsWith("rp_flac_")
            } == true
            if (track.youtubeVideoId.isNullOrBlank() && !isDirectDownloadableHttp) continue
            if (downloadQueueMap.containsKey(track.id)) continue

            val (stagedBytes, stagedTotal) = downloadManager.getStagedBytes(track.id)
            val initProgress = if (stagedTotal > 0L && stagedBytes > 0L) {
                (stagedBytes.toFloat() / stagedTotal.toFloat()).coerceIn(0.02f, 0.98f)
            } else 0f
            downloadQueueMap[track.id] = DownloadQueueItem(
                track = track,
                status = if (allowed) DownloadTaskStatus.QUEUED else DownloadTaskStatus.PAUSED_NO_INTERNET,
                progress = initProgress,
                downloadedBytes = stagedBytes,
                totalBytes = stagedTotal,
                statusDetail = if (allowed) null else blockReason
            )
            addedTracks.add(track)
        }

        if (addedTracks.isEmpty()) {
            if (tracks.size == 1 && tracks.first().id.startsWith("rp_flac_")) {
                _uiState.update { it.copy(snackbarMessage = "Live lossless radio streams cannot be downloaded") }
            } else if (tracks.size == 1 && tracks.first().youtubeVideoId.isNullOrBlank()) {
                _uiState.update { it.copy(snackbarMessage = "Search a song or lossless FLAC track to download offline") }
            }
            return
        }

        syncDownloadQueueUi(persist = true)

        val message = when {
            !allowed -> if (addedTracks.size == 1) {
                "$blockReason — \"${addedTracks.first().title}\" queued"
            } else {
                "$blockReason — ${addedTracks.size} songs queued"
            }
            addedTracks.size == 1 -> {
                if (activeDownloadJobs.size >= maxConcurrentDownloads) {
                    "Added \"${addedTracks.first().title}\" to download queue"
                } else {
                    "Downloading \"${addedTracks.first().title}\" to Music/Audra…"
                }
            }
            else -> "Queued ${addedTracks.size} songs (downloading up to $maxConcurrentDownloads at a time)"
        }
        _uiState.update { it.copy(snackbarMessage = message) }

        if (allowed) {
            pumpDownloadQueue()
        }
    }

    private fun syncDownloadQueueUi(persist: Boolean) {
        val ordered = downloadQueueMap.values.toList()
        val progressMap = ordered
            .filter { it.status != DownloadTaskStatus.FAILED }
            .associate { item ->
                val floor = if (item.status == DownloadTaskStatus.QUEUED) 0.01f else 0.02f
                item.track.id to item.progress.coerceAtLeast(floor)
            }
        val trackMap = ordered.associate { it.track.id to it.track }
        _uiState.update {
            it.copy(
                downloadQueue = ordered,
                downloadProgress = progressMap,
                activeDownloadTracks = trackMap
            )
        }
        if (persist) {
            viewModelScope.launch {
                downloadManager.persistPendingQueue(ordered)
            }
        }
    }

    private fun reconcileDownloadsWithNetworkPolicy(announceResume: Boolean) {
        if (!isDownloadNetworkAllowed()) {
            pauseDownloadsForNetworkPolicy()
        } else {
            resumeDownloadsAfterNetworkPolicyReady(announceResume)
        }
    }

    private fun pauseDownloadsForNetworkPolicy() {
        if (downloadQueueMap.isEmpty() && activeDownloadJobs.isEmpty()) return
        val reason = downloadNetworkBlockReason()
        val runningJobs = activeDownloadJobs.values.toList()
        activeDownloadJobs.clear()
        runningJobs.forEach { it.cancel() }

        var changed = false
        for (key in downloadQueueMap.keys.toList()) {
            val cur = downloadQueueMap[key] ?: continue
            if (cur.status in setOf(
                    DownloadTaskStatus.DOWNLOADING,
                    DownloadTaskStatus.RETRYING,
                    DownloadTaskStatus.QUEUED,
                    DownloadTaskStatus.PAUSED_NO_INTERNET
                )
            ) {
                if (cur.status != DownloadTaskStatus.PAUSED_NO_INTERNET || cur.statusDetail != reason) {
                    downloadQueueMap[key] = cur.copy(
                        status = DownloadTaskStatus.PAUSED_NO_INTERNET,
                        statusDetail = reason
                    )
                    changed = true
                }
            }
        }
        if (changed) {
            syncDownloadQueueUi(persist = true)
        }
    }

    private fun resumeDownloadsAfterNetworkPolicyReady(announce: Boolean) {
        var resumedCount = 0
        for (key in downloadQueueMap.keys.toList()) {
            val cur = downloadQueueMap[key] ?: continue
            if (cur.status == DownloadTaskStatus.PAUSED_NO_INTERNET) {
                downloadQueueMap[key] = cur.copy(
                    status = DownloadTaskStatus.QUEUED,
                    attempt = 0,
                    statusDetail = null
                )
                resumedCount++
            }
        }
        if (resumedCount > 0) {
            syncDownloadQueueUi(persist = true)
            if (announce) {
                _uiState.update {
                    it.copy(
                        snackbarMessage = if (resumedCount == 1) {
                            "Resuming download"
                        } else {
                            "Resuming $resumedCount downloads"
                        }
                    )
                }
            }
            pumpDownloadQueue()
        }
    }

    private fun pumpDownloadQueue() {
        if (!isDownloadNetworkAllowed()) {
            pauseDownloadsForNetworkPolicy()
            return
        }

        while (activeDownloadJobs.size < maxConcurrentDownloads) {
            val next = downloadQueueMap.values.firstOrNull {
                it.status == DownloadTaskStatus.QUEUED && !activeDownloadJobs.containsKey(it.track.id)
            } ?: break

            val trackId = next.track.id
            downloadQueueMap[trackId] = next.copy(
                status = DownloadTaskStatus.DOWNLOADING,
                progress = next.progress.coerceAtLeast(0.02f),
                statusDetail = if (next.downloadedBytes > 0L) "Resuming…" else "Preparing…"
            )
            syncDownloadQueueUi(persist = false)

            activeDownloadJobs[trackId] = viewModelScope.launch {
                runDownloadWorker(trackId)
            }
        }
    }

    private suspend fun runDownloadWorker(trackId: String) {
        val initialItem = downloadQueueMap[trackId] ?: return
        val track = initialItem.track
        val videoId = track.youtubeVideoId
        val directHttpUri = track.mediaUri?.takeIf {
            (it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)) &&
                !track.id.startsWith("rp_flac_")
        }
        if (videoId.isNullOrBlank() && directHttpUri.isNullOrBlank()) {
            downloadQueueMap.remove(trackId)
            activeDownloadJobs.remove(trackId)
            syncDownloadQueueUi(persist = true)
            pumpDownloadQueue()
            return
        }

        val backoffMs = longArrayOf(1_500L, 3_000L, 5_000L, 8_000L, 12_000L, 15_000L, 20_000L, 25_000L)

        // Fetch synced lyrics once in parallel (never blocks or fails audio download)
        val lyricsDeferred = viewModelScope.async {
            if (track.lyrics.isNotEmpty()) track.lyrics
            else runCatching {
                withTimeoutOrNull(4_500L) {
                    lrclibClient.fetchSyncedLyrics(
                        trackId = track.id,
                        title = track.title,
                        artist = track.artist,
                        album = track.album,
                        durationSec = track.durationSec
                    )
                }.orEmpty()
            }.getOrDefault(emptyList())
        }

        var cachedStream: com.audra.music.data.remote.ResolvedAudioStream? = null
        var forceRefreshUrl = false

        try {
            for (attempt in 1..maxDownloadRetries) {
                if (!isDownloadNetworkAllowed()) {
                    markItemPausedOffline(trackId)
                    return
                }

                if (cachedStream == null || forceRefreshUrl) {
                    updateQueueItem(trackId) {
                        it.copy(
                            status = DownloadTaskStatus.DOWNLOADING,
                            attempt = attempt,
                            statusDetail = if (forceRefreshUrl) "Refreshing link…" else if (it.downloadedBytes > 0L) "Resuming…" else "Preparing…"
                        )
                    }
                    val extDlCfg = _uiState.value.settings.extended
                    val dlQuality = extDlCfg.downloadQuality
                    val dlMaxBitrate = when (dlQuality) {
                        "Normal" -> 128
                        "High" -> 256
                        else -> Int.MAX_VALUE
                    }
                    cachedStream = if (!directHttpUri.isNullOrBlank()) {
                        val extStr = when (track.format.codec.uppercase()) {
                            "FLAC" -> "flac"
                            "WAV" -> "wav"
                            "OPUS" -> "webm"
                            "MP3" -> "mp3"
                            else -> if (directHttpUri.contains(".flac", ignoreCase = true)) "flac" else "m4a"
                        }
                        val mimeStr = when (extStr) {
                            "flac" -> "audio/flac"
                            "wav" -> "audio/wav"
                            "webm" -> "audio/webm"
                            "mp3" -> "audio/mpeg"
                            else -> "audio/mp4"
                        }
                        com.audra.music.data.remote.ResolvedAudioStream(
                            streamUrl = directHttpUri,
                            mimeType = mimeStr,
                            fileExtension = extStr,
                            formatInfo = track.format,
                            durationSec = track.durationSec
                        )
                    } else {
                        val connectedLosslessDl = if (
                            dlQuality == "Lossless" &&
                            extDlCfg.losslessAudioEnabled &&
                            (extDlCfg.pcLosslessEnabled || extDlCfg.jellyfinEnabled || extDlCfg.subsonicEnabled)
                        ) {
                            withTimeoutOrNull(3_200L) {
                                losslessClient.resolveFirstConnectedLosslessMatch(
                                    ext = extDlCfg,
                                    title = track.title,
                                    artist = track.artist
                                )
                            }
                        } else null

                        // Stash-style strict lossless mode: if Lossy fallback is OFF and no lossless source
                        // can serve FLAC, keep the download paused as "Waiting for lossless" instead of saving lossy.
                        if (connectedLosslessDl == null && dlQuality == "Lossless" && !extDlCfg.lossyFallbackEnabled) {
                            activeDownloadJobs.remove(trackId)
                            downloadQueueMap[trackId]?.let { cur ->
                                downloadQueueMap[trackId] = cur.copy(
                                    status = DownloadTaskStatus.PAUSED_BY_USER,
                                    statusDetail = "Waiting for lossless · Turn on Lossy fallback for OPUS/AAC"
                                )
                            }
                            syncDownloadQueueUi(persist = true)
                            _uiState.update {
                                it.copy(snackbarMessage = "\"${track.title}\" waiting for lossless (Lossy fallback is off)")
                            }
                            pumpDownloadQueue()
                            return
                        }

                        connectedLosslessDl ?: ytMusicClient.resolveAudioStream(
                            videoId = videoId!!,
                            forceRefresh = forceRefreshUrl,
                            preferM4a = !(dlQuality == "Lossless" && extDlCfg.losslessAudioEnabled && extDlCfg.losslessPreferOpusDownloads),
                            maxBitrateKbps = dlMaxBitrate
                        )
                    }
                    forceRefreshUrl = false
                }

                val stream = cachedStream
                if (stream == null) {
                    if (!isDownloadNetworkAllowed()) {
                        markItemPausedOffline(trackId)
                        return
                    }
                    if (attempt >= maxDownloadRetries) {
                        markItemFailed(trackId, "Could not resolve audio stream — tap Retry")
                        return
                    }
                    val waitMs = backoffMs[(attempt - 1).coerceIn(0, backoffMs.lastIndex)]
                    updateQueueItem(trackId) {
                        it.copy(
                            status = DownloadTaskStatus.RETRYING,
                            attempt = attempt,
                            statusDetail = "Unstable internet • Retry $attempt/$maxDownloadRetries…"
                        )
                    }
                    delay(waitMs)
                    continue
                }

                val offlineLyrics = if (lyricsDeferred.isCompleted) {
                    runCatching { lyricsDeferred.await() }.getOrDefault(track.lyrics)
                } else {
                    track.lyrics
                }

                updateQueueItem(trackId) {
                    it.copy(
                        status = DownloadTaskStatus.DOWNLOADING,
                        attempt = attempt,
                        statusDetail = null
                    )
                }

                val extDl = _uiState.value.settings.extended
                val outcome = downloadManager.downloadTrackResumable(
                    track = track,
                    resolved = stream,
                    offlineLyrics = offlineLyrics,
                    fileFolderTemplate = extDl.fileFolderTemplate,
                    playlistTemplate = extDl.playlistTemplate,
                    isOnline = { isDownloadNetworkAllowed() },
                    onProgress = { dlBytes, totBytes, pct ->
                        viewModelScope.launch {
                            updateQueueItem(trackId) { cur ->
                                if (cur.status == DownloadTaskStatus.PAUSED_NO_INTERNET ||
                                    cur.status == DownloadTaskStatus.PAUSED_BY_USER
                                ) cur
                                else cur.copy(
                                    status = DownloadTaskStatus.DOWNLOADING,
                                    downloadedBytes = dlBytes,
                                    totalBytes = totBytes,
                                    progress = pct,
                                    statusDetail = null
                                )
                            }
                        }
                    }
                )

                when (outcome) {
                    is StagedDownloadOutcome.Completed -> {
                        val saved = outcome.savedTrack
                        downloadQueueMap.remove(trackId)
                        activeDownloadJobs.remove(trackId)
                        syncDownloadQueueUi(persist = true)
                        if (downloadQueueMap.isEmpty()) {
                            val extrasNote = if (saved.lyrics.isNotEmpty()) " + lyrics" else ""
                            _uiState.update {
                                it.copy(snackbarMessage = "Saved \"${saved.title}\" to Music/Audra (${saved.format.compactSpec}$extrasNote)")
                            }
                        }
                        pumpDownloadQueue()
                        return
                    }

                    StagedDownloadOutcome.PausedNoInternet -> {
                        markItemPausedOffline(trackId)
                        return
                    }

                    is StagedDownloadOutcome.UrlExpired -> {
                        forceRefreshUrl = true
                        cachedStream = null
                        updateQueueItem(trackId) {
                            it.copy(
                                status = DownloadTaskStatus.RETRYING,
                                attempt = attempt,
                                downloadedBytes = outcome.downloadedBytes,
                                totalBytes = outcome.totalBytes,
                                statusDetail = "Refreshing expired link…"
                            )
                        }
                        delay(900L)
                    }

                    is StagedDownloadOutcome.RetryableError -> {
                        if (!isDownloadNetworkAllowed()) {
                            markItemPausedOffline(trackId)
                            return
                        }
                        if (attempt >= maxDownloadRetries) {
                            markItemFailed(trackId, "Unstable internet — tap Retry to resume")
                            return
                        }
                        val waitMs = backoffMs[(attempt - 1).coerceIn(0, backoffMs.lastIndex)]
                        if (attempt >= 3) {
                            forceRefreshUrl = true
                            cachedStream = null
                        }
                        updateQueueItem(trackId) {
                            it.copy(
                                status = DownloadTaskStatus.RETRYING,
                                attempt = attempt,
                                downloadedBytes = outcome.downloadedBytes,
                                totalBytes = outcome.totalBytes,
                                statusDetail = "${outcome.reason} ($attempt/$maxDownloadRetries)"
                            )
                        }
                        delay(waitMs)
                    }

                    is StagedDownloadOutcome.PermanentFailure -> {
                        markItemFailed(trackId, outcome.reason)
                        return
                    }
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } finally {
            lyricsDeferred.cancel()
            activeDownloadJobs.remove(trackId)
            downloadManager.clearProgress(trackId)
        }
    }

    private fun updateQueueItem(trackId: String, transform: (DownloadQueueItem) -> DownloadQueueItem) {
        val current = downloadQueueMap[trackId] ?: return
        downloadQueueMap[trackId] = transform(current)
        syncDownloadQueueUi(persist = false)
    }

    private fun markItemPausedOffline(trackId: String) {
        activeDownloadJobs.remove(trackId)
        val cur = downloadQueueMap[trackId] ?: return
        if (cur.status == DownloadTaskStatus.PAUSED_BY_USER) return
        downloadQueueMap[trackId] = cur.copy(
            status = DownloadTaskStatus.PAUSED_NO_INTERNET,
            statusDetail = downloadNetworkBlockReason()
        )
        syncDownloadQueueUi(persist = true)
    }

    private fun markItemFailed(trackId: String, reason: String) {
        activeDownloadJobs.remove(trackId)
        val cur = downloadQueueMap[trackId] ?: return
        downloadQueueMap[trackId] = cur.copy(
            status = DownloadTaskStatus.FAILED,
            statusDetail = reason
        )
        syncDownloadQueueUi(persist = true)
        pumpDownloadQueue()
    }

    fun pauseQueuedDownload(trackId: String) {
        activeDownloadJobs.remove(trackId)?.cancel()
        val cur = downloadQueueMap[trackId] ?: return
        downloadQueueMap[trackId] = cur.copy(
            status = DownloadTaskStatus.PAUSED_BY_USER,
            statusDetail = "Paused"
        )
        syncDownloadQueueUi(persist = true)
        pumpDownloadQueue()
    }

    fun resumeQueuedDownload(trackId: String) {
        val cur = downloadQueueMap[trackId] ?: return
        val allowed = isDownloadNetworkAllowed()
        val blockReason = downloadNetworkBlockReason()
        downloadQueueMap[trackId] = cur.copy(
            status = if (allowed) DownloadTaskStatus.QUEUED else DownloadTaskStatus.PAUSED_NO_INTERNET,
            attempt = 0,
            statusDetail = if (allowed) null else blockReason
        )
        syncDownloadQueueUi(persist = true)
        if (allowed) {
            pumpDownloadQueue()
        } else {
            _uiState.update { it.copy(snackbarMessage = "$blockReason — will resume automatically") }
        }
    }

    fun pauseAllDownloads() {
        if (downloadQueueMap.isEmpty()) return
        val runningJobs = activeDownloadJobs.values.toList()
        activeDownloadJobs.clear()
        runningJobs.forEach { it.cancel() }

        var count = 0
        for (key in downloadQueueMap.keys.toList()) {
            val cur = downloadQueueMap[key] ?: continue
            if (cur.status != DownloadTaskStatus.PAUSED_BY_USER && cur.status != DownloadTaskStatus.FAILED) {
                downloadQueueMap[key] = cur.copy(
                    status = DownloadTaskStatus.PAUSED_BY_USER,
                    statusDetail = "Paused"
                )
                count++
            }
        }
        if (count > 0) {
            syncDownloadQueueUi(persist = true)
            _uiState.update { it.copy(snackbarMessage = "Paused $count download${if (count == 1) "" else "s"}") }
        }
    }

    fun resumeAllDownloads() {
        val allowed = isDownloadNetworkAllowed()
        val blockReason = downloadNetworkBlockReason()
        var count = 0
        for (key in downloadQueueMap.keys.toList()) {
            val cur = downloadQueueMap[key] ?: continue
            if (cur.status == DownloadTaskStatus.PAUSED_BY_USER || cur.status == DownloadTaskStatus.FAILED) {
                downloadQueueMap[key] = cur.copy(
                    status = if (allowed) DownloadTaskStatus.QUEUED else DownloadTaskStatus.PAUSED_NO_INTERNET,
                    attempt = 0,
                    statusDetail = if (allowed) null else blockReason
                )
                count++
            }
        }
        if (count > 0) {
            syncDownloadQueueUi(persist = true)
            if (allowed) {
                pumpDownloadQueue()
                _uiState.update { it.copy(snackbarMessage = "Resuming $count download${if (count == 1) "" else "s"}") }
            } else {
                _uiState.update { it.copy(snackbarMessage = "$blockReason — will resume automatically") }
            }
        }
    }

    fun cancelQueuedDownload(trackId: String) {
        activeDownloadJobs.remove(trackId)?.cancel()
        downloadQueueMap.remove(trackId)
        downloadManager.clearProgress(trackId)
        viewModelScope.launch {
            downloadManager.deleteStagingFiles(trackId)
        }
        syncDownloadQueueUi(persist = true)
        pumpDownloadQueue()
    }

    fun removeAllWaitingInQueue() {
        val waitingIds = downloadQueueMap.values
            .filter { it.status == DownloadTaskStatus.QUEUED }
            .map { it.track.id }
        if (waitingIds.isEmpty()) return
        waitingIds.forEach { id ->
            downloadQueueMap.remove(id)
            downloadManager.clearProgress(id)
        }
        viewModelScope.launch {
            waitingIds.forEach { downloadManager.deleteStagingFiles(it) }
        }
        syncDownloadQueueUi(persist = true)
        _uiState.update {
            it.copy(snackbarMessage = "Removed ${waitingIds.size} song${if (waitingIds.size == 1) "" else "s"} from queue")
        }
    }

    fun retryQueuedDownload(trackId: String) {
        resumeQueuedDownload(trackId)
    }

    fun retryAllFailedDownloads() {
        val allowed = isDownloadNetworkAllowed()
        val blockReason = downloadNetworkBlockReason()
        var count = 0
        for (key in downloadQueueMap.keys.toList()) {
            val cur = downloadQueueMap[key] ?: continue
            if (cur.status == DownloadTaskStatus.FAILED) {
                downloadQueueMap[key] = cur.copy(
                    status = if (allowed) DownloadTaskStatus.QUEUED else DownloadTaskStatus.PAUSED_NO_INTERNET,
                    attempt = 0,
                    statusDetail = if (allowed) null else blockReason
                )
                count++
            }
        }
        if (count > 0) {
            syncDownloadQueueUi(persist = true)
            if (allowed) {
                pumpDownloadQueue()
            } else {
                _uiState.update { it.copy(snackbarMessage = "$blockReason — $count downloads will resume automatically") }
            }
        }
    }

    fun clearDownloadQueue() {
        val ids = downloadQueueMap.keys.toList()
        activeDownloadJobs.values.forEach { it.cancel() }
        activeDownloadJobs.clear()
        downloadQueueMap.clear()
        ids.forEach { id ->
            downloadManager.clearProgress(id)
        }
        viewModelScope.launch {
            ids.forEach { downloadManager.deleteStagingFiles(it) }
        }
        syncDownloadQueueUi(persist = true)
        _uiState.update { it.copy(snackbarMessage = "Removed all songs in download queue") }
    }

    fun toggleDownloadById(trackId: String) {
        val state = _uiState.value
        val target = state.tracks.find { it.id == trackId }
            ?: state.exploreTracks.find { it.id == trackId }
            ?: state.ytSearchResults.find { it.id == trackId }
            ?: if (state.currentTrack.id == trackId) state.currentTrack else null
        if (target != null) toggleDownload(target)
    }

    fun setNowPlayingExpanded(expanded: Boolean) {
        _uiState.update {
            it.copy(
                isNowPlayingExpanded = expanded,
                showLyricsInPlayer = if (!expanded) false else it.showLyricsInPlayer
            )
        }
        if (expanded) maybeFetchLyricsForCurrentTrack()
    }

    fun toggleLyricsView() {
        val next = !_uiState.value.showLyricsInPlayer
        _uiState.update { it.copy(showLyricsInPlayer = next) }
        if (next) maybeFetchLyricsForCurrentTrack()
    }

    fun removeFromUserQueue(index: Int) {
        val current = _uiState.value
        val removed = current.userQueue.getOrNull(index) ?: return
        recordExcludedForCurrentSong(removed)
        _uiState.update { state ->
            if (index !in state.userQueue.indices) state
            else state.copy(userQueue = state.userQueue.toMutableList().apply { removeAt(index) })
        }
        persistPlaybackQueue()
        scheduleQueuePrefetch()
        if (_uiState.value.hasActiveTrack && _uiState.value.contextQueue.size < 12) {
            recommendReplacementForRemoved(_uiState.value.currentTrack)
        }
    }

    fun moveInUserQueue(fromIndex: Int, toIndex: Int) {
        _uiState.update { state ->
            if (fromIndex !in state.userQueue.indices || toIndex !in state.userQueue.indices) state
            else state.copy(
                userQueue = state.userQueue.toMutableList().apply {
                    val item = removeAt(fromIndex)
                    add(toIndex, item)
                }
            )
        }
        persistPlaybackQueue()
        scheduleQueuePrefetch()
    }

    fun clearUserQueue() {
        val cleared = _uiState.value.userQueue
        cleared.forEach { recordExcludedForCurrentSong(it) }
        _uiState.update {
            it.copy(
                userQueue = emptyList(),
                snackbarMessage = "Cleared queued songs"
            )
        }
        persistPlaybackQueue()
        scheduleQueuePrefetch()
    }

    fun removeFromContextQueue(index: Int) {
        val current = _uiState.value
        val removed = current.contextQueue.getOrNull(index) ?: return
        recordExcludedForCurrentSong(removed)
        _uiState.update { state ->
            if (index !in state.contextQueue.indices) state
            else state.copy(contextQueue = state.contextQueue.toMutableList().apply { removeAt(index) })
        }
        persistPlaybackQueue()
        scheduleQueuePrefetch()
        if (_uiState.value.hasActiveTrack) {
            recommendReplacementForRemoved(_uiState.value.currentTrack)
        }
    }

    fun moveInContextQueue(fromIndex: Int, toIndex: Int) {
        _uiState.update { state ->
            if (fromIndex !in state.contextQueue.indices || toIndex !in state.contextQueue.indices) state
            else state.copy(
                contextQueue = state.contextQueue.toMutableList().apply {
                    val item = removeAt(fromIndex)
                    add(toIndex, item)
                }
            )
        }
        scheduleQueuePrefetch()
    }

    fun removeFromQueue(trackId: String) {
        _uiState.update { state ->
            state.copy(
                userQueue = state.userQueue.filterNot { it.id == trackId },
                contextQueue = state.contextQueue.filterNot { it.id == trackId }
            )
        }
        scheduleQueuePrefetch()
    }

    private fun Track.matchesTrack(other: Track): Boolean {
        if (id == other.id) return true
        val aVid = youtubeVideoId?.takeIf { it.isNotBlank() }
        val bVid = other.youtubeVideoId?.takeIf { it.isNotBlank() }
        return aVid != null && bVid != null && aVid == bVid
    }

    /** "Play next" — inserts at the very top of Next in Queue without ever duplicating an existing track. */
    fun addToQueueNext(track: Track) {
        val state = _uiState.value
        if (!state.hasActiveTrack) {
            playTrack(track)
            return
        }
        if (state.currentTrack.matchesTrack(track)) {
            _uiState.update { it.copy(snackbarMessage = "\"${track.title}\" is already playing") }
            return
        }
        if (state.userQueue.firstOrNull()?.matchesTrack(track) == true) {
            _uiState.update { it.copy(snackbarMessage = "\"${track.title}\" is already playing next") }
            return
        }
        val alreadyInUserQueue = state.userQueue.any { it.matchesTrack(track) }
        _uiState.update {
            it.copy(
                userQueue = listOf(track) + it.userQueue.filterNot { q -> q.matchesTrack(track) },
                contextQueue = it.contextQueue.filterNot { q -> q.matchesTrack(track) },
                snackbarMessage = if (alreadyInUserQueue) {
                    "Moved \"${track.title}\" to play next"
                } else {
                    "Playing \"${track.title}\" next"
                }
            )
        }
        persistPlaybackQueue()
        scheduleQueuePrefetch()
    }

    /** "Add to queue" — appends to the end of Next in Queue, preventing duplicate tracks in the queue. */
    fun addToQueueEnd(track: Track) {
        val state = _uiState.value
        if (!state.hasActiveTrack) {
            playTrack(track)
            return
        }
        if (state.currentTrack.matchesTrack(track)) {
            _uiState.update { it.copy(snackbarMessage = "\"${track.title}\" is already playing") }
            return
        }
        if (state.userQueue.any { it.matchesTrack(track) }) {
            _uiState.update { it.copy(snackbarMessage = "\"${track.title}\" is already in queue") }
            return
        }
        _uiState.update {
            it.copy(
                userQueue = it.userQueue + track,
                contextQueue = it.contextQueue.filterNot { q -> q.matchesTrack(track) },
                snackbarMessage = "Added \"${track.title}\" to queue"
            )
        }
        persistPlaybackQueue()
        scheduleQueuePrefetch()
    }

    fun addCollectionToQueueNext(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        val state = _uiState.value
        if (!state.hasActiveTrack) {
            playTrack(tracks.first(), tracks)
            return
        }
        val uniqueNew = buildList<Track> {
            for (t in tracks) {
                if (state.currentTrack.matchesTrack(t)) continue
                if (state.userQueue.any { it.matchesTrack(t) }) continue
                if (any { it.matchesTrack(t) }) continue
                add(t)
            }
        }
        if (uniqueNew.isEmpty()) {
            _uiState.update { it.copy(snackbarMessage = "All tracks are already in queue") }
            return
        }
        _uiState.update { cur ->
            cur.copy(
                userQueue = uniqueNew + cur.userQueue,
                contextQueue = cur.contextQueue.filterNot { c -> uniqueNew.any { it.matchesTrack(c) } },
                snackbarMessage = "Playing ${uniqueNew.size} ${if (uniqueNew.size == 1) "track" else "tracks"} next"
            )
        }
        persistPlaybackQueue()
        scheduleQueuePrefetch()
    }

    fun addCollectionToQueue(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        val state = _uiState.value
        if (!state.hasActiveTrack) {
            playTrack(tracks.first(), tracks)
            return
        }
        val uniqueNew = buildList<Track> {
            for (t in tracks) {
                if (state.currentTrack.matchesTrack(t)) continue
                if (state.userQueue.any { it.matchesTrack(t) }) continue
                if (any { it.matchesTrack(t) }) continue
                add(t)
            }
        }
        if (uniqueNew.isEmpty()) {
            _uiState.update { it.copy(snackbarMessage = "All tracks are already in queue") }
            return
        }
        _uiState.update { cur ->
            cur.copy(
                userQueue = cur.userQueue + uniqueNew,
                contextQueue = cur.contextQueue.filterNot { c -> uniqueNew.any { it.matchesTrack(c) } },
                snackbarMessage = "Added ${uniqueNew.size} ${if (uniqueNew.size == 1) "track" else "tracks"} to queue"
            )
        }
        persistPlaybackQueue()
        scheduleQueuePrefetch()
    }

    fun downloadCollectionTracks(tracks: List<Track>) {
        val eligible = tracks.filter {
            it.source != AudioSource.LOCAL &&
                !it.isDownloaded &&
                !it.youtubeVideoId.isNullOrBlank() &&
                !downloadQueueMap.containsKey(it.id)
        }
        if (eligible.isEmpty()) {
            _uiState.update { it.copy(snackbarMessage = "All streamable tracks are already offline or queued") }
            return
        }
        if (!checkAudioPermission()) {
            pendingCollectionDownloadTracks = eligible
            _uiState.update {
                it.copy(
                    hasAudioPermission = false,
                    pendingDownloadPermissionTrack = eligible.first()
                )
            }
            return
        }
        enqueueTracksForDownload(eligible)
    }

    fun togglePinCollection(collectionId: String) {
        val updated = currentPinnedCollectionIds.toMutableSet().apply {
            if (!add(collectionId)) remove(collectionId)
        }
        currentPinnedCollectionIds = updated
        val pinnedNow = collectionId in updated
        _uiState.update {
            it.copy(
                pinnedCollectionIds = updated,
                snackbarMessage = if (pinnedNow) "Pinned playlist" else "Unpinned playlist"
            )
        }
        viewModelScope.launch { preferences.savePinnedCollections(updated) }
        rebuildMergedLibrary()
    }

    fun resolveAlbumForTrack(track: Track, onResolved: (MusicCollection?) -> Unit) {
        val albumTitle = track.album.trim()
        val isGenericAlbum = albumTitle.isBlank() ||
            albumTitle.equals("YouTube Music", ignoreCase = true) ||
            albumTitle.equals("Radio Mix", ignoreCase = true) ||
            albumTitle.equals("Audra Downloads", ignoreCase = true)
        if (isGenericAlbum) {
            _uiState.update { it.copy(snackbarMessage = "No album info available for \"${track.title}\"") }
            onResolved(null)
            return
        }

        val state = _uiState.value
        val existing = state.collections.firstOrNull {
            it.type == CollectionType.ALBUM &&
                (it.id == track.albumId || it.title.equals(albumTitle, ignoreCase = true))
        }
        if (existing != null) {
            onResolved(existing)
            return
        }

        if (state.settings.localOnlyMode) {
            _uiState.update { it.copy(snackbarMessage = "Album \"$albumTitle\" not found in local library") }
            onResolved(null)
            return
        }

        viewModelScope.launch {
            val found = ytMusicClient.searchAlbums("$albumTitle ${track.artist}", limit = 4)
                .firstOrNull { it.title.equals(albumTitle, ignoreCase = true) }
                ?: ytMusicClient.searchAlbums("$albumTitle ${track.artist}", limit = 4).firstOrNull()
            if (found != null) {
                loadCollectionTracksIfNeeded(found)
                onResolved(found)
            } else {
                _uiState.update { it.copy(snackbarMessage = "Couldn't find album \"$albumTitle\"") }
                onResolved(null)
            }
        }
    }

    fun startTrackRadio(track: Track) {
        _uiState.update { it.copy(snackbarMessage = "Starting ${track.artist} & related genre radio...") }
        playTrack(track, newQueue = null, startRadio = true)
    }

    fun dislikeTrack(track: Track) {
        if (track.id in currentFavoriteIds) {
            toggleFavorite(track.id)
        }
        _uiState.update { it.copy(snackbarMessage = "Marked \"${track.title}\" as disliked") }
    }

    // Library & Search filters + Live YouTube Music Search
    fun setLibrarySourceFilter(filter: LibrarySourceFilter) {
        _uiState.update { it.copy(librarySourceFilter = filter) }
    }

    fun setLibraryCategoryTab(tab: LibraryCategoryTab) {
        _uiState.update { it.copy(libraryCategoryTab = tab) }
    }

    fun setSearchQuery(query: String, immediate: Boolean = false, forceRefresh: Boolean = false) {
        val previousTrimmed = _uiState.value.searchQuery.trim()
        val trimmed = query.trim()
        _uiState.update { it.copy(searchQuery = query) }

        // Don't cancel an in-flight search if keyboard only added/removed trailing whitespace
        if (!immediate && !forceRefresh && trimmed.isNotEmpty() && trimmed == previousTrimmed) {
            return
        }

        ytSearchJob?.cancel()
        ytSuggestJob?.cancel()

        if (trimmed.isEmpty()) {
            _uiState.update {
                it.copy(
                    ytSearchResults = emptyList(),
                    searchResults = SearchResultsBundle(),
                    searchSuggestions = emptyList(),
                    isSearchingYt = false
                )
            }
            return
        }

        // Ultra-fast live autocomplete suggestions while typing
        if (!immediate && !_uiState.value.isOfflineExperience) {
            ytSuggestJob = viewModelScope.launch {
                delay(120L)
                val suggestions = ytMusicClient.fetchSearchSuggestions(trimmed)
                _uiState.update { state ->
                    if (state.searchQuery.trim() == trimmed) state.copy(searchSuggestions = suggestions)
                    else state
                }
            }
        } else {
            _uiState.update { it.copy(searchSuggestions = emptyList()) }
        }

        if (trimmed.length < 2 && !immediate) return

        val tab = _uiState.value.searchCategoryTab
        if (tab == SearchCategoryTab.LIBRARY || _uiState.value.isOfflineExperience) {
            _uiState.update { it.copy(isSearchingYt = false) }
            if (immediate) recordRecentSearch(trimmed)
            return
        }

        val cacheKey = "${tab.name}:${trimmed.lowercase()}"
        if (forceRefresh) {
            searchResultsCache.remove(cacheKey)
        } else {
            val cached = searchResultsCache[cacheKey]
            if (cached != null) {
                _uiState.update {
                    it.copy(
                        searchResults = cached,
                        ytSearchResults = cached.songs.ifEmpty { cached.videos },
                        isSearchingYt = false
                    )
                }
                if (immediate) recordRecentSearch(trimmed)
                return
            }
        }

        ytSearchJob = viewModelScope.launch {
            if (!immediate) delay(240L)
            _uiState.update {
                it.copy(
                    isSearchingYt = true,
                    searchResults = if (immediate || forceRefresh) SearchResultsBundle() else it.searchResults
                )
            }

            val downloadedById = downloadManager.downloadedTracks.value.associateBy { it.id }
            fun Track.enrichSingle(): Track =
                downloadedById[id] ?: copy(isFavorite = id in currentFavoriteIds)
            fun List<Track>.enrich(): List<Track> = map { it.enrichSingle() }

            val bundle = coroutineScope {
                when (tab) {
                    SearchCategoryTab.ALL -> {
                        val generalDef = async { ytMusicClient.searchGeneral(trimmed, limit = 16) }
                        val songsDef = async { ytMusicClient.searchSongs(trimmed, limit = 15) }
                        val videosDef = async { ytMusicClient.searchVideos(trimmed, limit = 12) }
                        val artistsDef = async { ytMusicClient.searchArtists(trimmed, limit = 6) }
                        val albumsDef = async { ytMusicClient.searchAlbums(trimmed, limit = 8) }
                        val playlistsDef = async { ytMusicClient.searchCommunityPlaylists(trimmed, limit = 8) }
                        val extSearch = _uiState.value.settings.extended
                        val losslessDef = async {
                            if (!extSearch.losslessAudioEnabled) emptyList()
                            else {
                                val pc = if (extSearch.pcLosslessEnabled && extSearch.pcLosslessUrl.isNotBlank()) {
                                    withTimeoutOrNull(2_000L) {
                                        losslessClient.searchPcLossless(extSearch.pcLosslessUrl, extSearch.pcLosslessToken, trimmed, limit = 4)
                                    }.orEmpty()
                                } else emptyList()
                                val jf = if (extSearch.jellyfinEnabled && extSearch.jellyfinServerUrl.isNotBlank() && extSearch.jellyfinAccessToken.isNotBlank()) {
                                    withTimeoutOrNull(2_500L) {
                                        losslessClient.searchJellyfinLossless(
                                            extSearch.jellyfinServerUrl,
                                            extSearch.jellyfinUserId,
                                            extSearch.jellyfinAccessToken,
                                            trimmed,
                                            limit = 4
                                        )
                                    }.orEmpty()
                                } else emptyList()
                                val sub = if (extSearch.subsonicEnabled && extSearch.subsonicServerUrl.isNotBlank()) {
                                    withTimeoutOrNull(2_500L) {
                                        losslessClient.searchSubsonicLossless(
                                            extSearch.subsonicServerUrl,
                                            extSearch.subsonicUsername,
                                            extSearch.subsonicPassword,
                                            trimmed,
                                            limit = 4
                                        )
                                    }.orEmpty()
                                } else emptyList()
                                val ia = if (extSearch.losslessInternetArchiveEnabled) {
                                    withTimeoutOrNull(3_200L) {
                                        losslessClient.searchInternetArchiveFlac(trimmed, limit = 3)
                                    }.orEmpty()
                                } else emptyList()
                                (pc + jf + sub + ia).take(6)
                            }
                        }

                        val general = generalDef.await()
                        val losslessHits = losslessDef.await()
                        val songs = (general.songs + songsDef.await() + losslessHits)
                            .distinctBy { it.youtubeVideoId ?: it.id }
                            .enrich()
                        val songVidIds = songs.mapNotNull { it.youtubeVideoId }.toSet()
                        var videos = (general.videos + videosDef.await())
                            .distinctBy { it.youtubeVideoId ?: it.id }
                            .filterNot { it.youtubeVideoId in songVidIds }
                            .enrich()
                        var usedFallback = false

                        // If YT Music returned no songs or videos (unofficial upload, remix, or regional block),
                        // fall back seamlessly to standard YouTube video search!
                        if (songs.isEmpty() && videos.isEmpty()) {
                            videos = ytMusicClient.searchYouTubeFallback(trimmed, limit = 18).enrich()
                            usedFallback = videos.isNotEmpty()
                        } else if (songs.isEmpty() && videos.isNotEmpty()) {
                            usedFallback = true
                        }

                        val mergedArtists = (general.artists + artistsDef.await())
                            .distinctBy { it.browseId }
                            .take(10)
                        val mergedAlbums = (general.albums + albumsDef.await())
                            .distinctBy { it.ytBrowseId ?: it.id }
                            .take(12)
                        val mergedPlaylists = (general.playlists + playlistsDef.await())
                            .distinctBy { it.ytBrowseId ?: it.id }
                            .take(12)

                        SearchResultsBundle(
                            topResultTrack = general.topResultTrack?.enrichSingle(),
                            topResultIsVideo = general.topResultIsVideo,
                            songs = songs,
                            videos = videos,
                            albums = mergedAlbums,
                            playlists = mergedPlaylists,
                            artists = mergedArtists,
                            usedVideoFallback = usedFallback
                        )
                    }
                    SearchCategoryTab.SONGS -> {
                        val generalDef = async { ytMusicClient.searchGeneral(trimmed, limit = 12) }
                        val songsDef = async { ytMusicClient.searchSongs(trimmed, limit = 25) }
                        val extSearch = _uiState.value.settings.extended
                        val losslessDef = async {
                            if (!extSearch.losslessAudioEnabled) emptyList()
                            else {
                                val pc = if (extSearch.pcLosslessEnabled && extSearch.pcLosslessUrl.isNotBlank()) {
                                    withTimeoutOrNull(2_000L) {
                                        losslessClient.searchPcLossless(extSearch.pcLosslessUrl, extSearch.pcLosslessToken, trimmed, limit = 5)
                                    }.orEmpty()
                                } else emptyList()
                                val jf = if (extSearch.jellyfinEnabled && extSearch.jellyfinServerUrl.isNotBlank() && extSearch.jellyfinAccessToken.isNotBlank()) {
                                    withTimeoutOrNull(2_500L) {
                                        losslessClient.searchJellyfinLossless(
                                            extSearch.jellyfinServerUrl,
                                            extSearch.jellyfinUserId,
                                            extSearch.jellyfinAccessToken,
                                            trimmed,
                                            limit = 5
                                        )
                                    }.orEmpty()
                                } else emptyList()
                                val sub = if (extSearch.subsonicEnabled && extSearch.subsonicServerUrl.isNotBlank()) {
                                    withTimeoutOrNull(2_500L) {
                                        losslessClient.searchSubsonicLossless(
                                            extSearch.subsonicServerUrl,
                                            extSearch.subsonicUsername,
                                            extSearch.subsonicPassword,
                                            trimmed,
                                            limit = 5
                                        )
                                    }.orEmpty()
                                } else emptyList()
                                val ia = if (extSearch.losslessInternetArchiveEnabled) {
                                    withTimeoutOrNull(3_200L) {
                                        losslessClient.searchInternetArchiveFlac(trimmed, limit = 4)
                                    }.orEmpty()
                                } else emptyList()
                                (pc + jf + sub + ia).take(8)
                            }
                        }
                        val general = generalDef.await()
                        val losslessHits = losslessDef.await()
                        val songs = (general.songs + songsDef.await() + losslessHits)
                            .distinctBy { it.youtubeVideoId ?: it.id }
                            .enrich()
                        val songVidIds = songs.mapNotNull { it.youtubeVideoId }.toSet()

                        // Honor Content Preferences -> Prefer music-only version
                        var fallbackVideos = emptyList<Track>()
                        var usedFallback = false
                        val preferMusicOnly = _uiState.value.settings.extended.preferMusicOnly
                        if (songs.size < 3 || !preferMusicOnly) {
                            val ytmVids = (general.videos + ytMusicClient.searchVideos(trimmed, limit = 16))
                                .distinctBy { it.youtubeVideoId ?: it.id }
                                .filterNot { it.youtubeVideoId in songVidIds }
                                .enrich()
                            fallbackVideos = if (ytmVids.isNotEmpty()) {
                                ytmVids
                            } else {
                                ytMusicClient.searchYouTubeFallback(trimmed, limit = 18)
                                    .filterNot { it.youtubeVideoId in songVidIds }
                                    .enrich()
                            }
                            usedFallback = fallbackVideos.isNotEmpty()
                        }
                        SearchResultsBundle(
                            songs = songs,
                            videos = fallbackVideos,
                            usedVideoFallback = usedFallback
                        )
                    }
                    SearchCategoryTab.VIDEOS -> {
                        val ytmVids = ytMusicClient.searchVideos(trimmed, limit = 25).enrich()
                        val videos = if (ytmVids.size < 5) {
                            (ytmVids + ytMusicClient.searchYouTubeFallback(trimmed, limit = 25).enrich())
                                .distinctBy { it.youtubeVideoId ?: it.id }
                        } else ytmVids
                        SearchResultsBundle(videos = videos)
                    }
                    SearchCategoryTab.ALBUMS -> {
                        SearchResultsBundle(albums = ytMusicClient.searchAlbums(trimmed, limit = 20))
                    }
                    SearchCategoryTab.PLAYLISTS -> {
                        SearchResultsBundle(playlists = ytMusicClient.searchCommunityPlaylists(trimmed, limit = 20))
                    }
                    SearchCategoryTab.ARTISTS -> {
                        SearchResultsBundle(artists = ytMusicClient.searchArtists(trimmed, limit = 14))
                    }
                    SearchCategoryTab.LIBRARY -> SearchResultsBundle()
                }
            }

            if (!bundle.isEmpty) {
                searchResultsCache[cacheKey] = bundle
                if (immediate || trimmed.length >= 3) {
                    recordRecentSearch(trimmed)
                }
            }

            _uiState.update { state ->
                if (state.searchQuery.trim() != trimmed || state.searchCategoryTab != tab) state
                else state.copy(
                    searchResults = bundle,
                    ytSearchResults = bundle.songs.ifEmpty { bundle.videos },
                    isSearchingYt = false
                )
            }
        }
    }

    fun submitSearch(query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        setSearchQuery(clean, immediate = true)
    }

    fun retrySearch() {
        val clean = _uiState.value.searchQuery.trim()
        if (clean.isEmpty()) return
        setSearchQuery(clean, immediate = true, forceRefresh = true)
    }

    fun setSearchCategoryTab(tab: SearchCategoryTab) {
        if (_uiState.value.searchCategoryTab == tab) return
        _uiState.update { it.copy(searchCategoryTab = tab) }
        val q = _uiState.value.searchQuery.trim()
        if (q.isNotEmpty()) {
            setSearchQuery(q, immediate = true)
        }
    }

    fun setSearchFilterSource(filter: LibrarySourceFilter) {
        _uiState.update { it.copy(searchFilterSource = filter) }
    }

    private fun recordRecentSearch(query: String) {
        val clean = query.trim()
        if (clean.length < 2) return
        val updated = (listOf(clean) + _uiState.value.recentSearches.filterNot {
            it.equals(clean, ignoreCase = true)
        }).take(10)
        _uiState.update { it.copy(recentSearches = updated) }
        viewModelScope.launch { preferences.saveRecentSearches(updated) }
    }

    fun removeRecentSearch(query: String) {
        val updated = _uiState.value.recentSearches.filterNot { it.equals(query, ignoreCase = true) }
        _uiState.update { it.copy(recentSearches = updated) }
        viewModelScope.launch { preferences.saveRecentSearches(updated) }
    }

    fun clearRecentSearches() {
        _uiState.update { it.copy(recentSearches = emptyList()) }
        viewModelScope.launch { preferences.saveRecentSearches(emptyList()) }
    }

    fun buildArtistCollection(artist: SearchArtistResult): MusicCollection {
        return artistCollectionsCache[artist.id] ?: MusicCollection(
            id = artist.id,
            title = artist.name,
            subtitle = artist.subtitle,
            type = CollectionType.PLAYLIST,
            source = AudioSource.YOUTUBE_MUSIC,
            artwork = artist.artwork,
            trackIds = cachedYtPlaylistTracksMap[artist.browseId]?.map { it.id }.orEmpty(),
            description = "Top songs by ${artist.name}",
            ytBrowseId = artist.browseId
        ).also { artistCollectionsCache[artist.id] = it }
    }

    fun resolveCachedArtistCollection(collectionId: String): MusicCollection? = artistCollectionsCache[collectionId]

    fun openArtist(
        artistName: String,
        browseId: String? = null,
        fallbackArtworkUrl: String? = null
    ) {
        val cleanName = artistName.trim()
        if (cleanName.isBlank() && browseId.isNullOrBlank()) return
        artistLoadJob?.cancel()
        artistAllSongsJob?.cancel()

        val cacheKey = browseId?.takeIf { it.isNotBlank() } ?: cleanName.lowercase()
        val offlineExperience = _uiState.value.isOfflineExperience
        val offlineMatches = (cachedLocalTracks + downloadManager.downloadedTracks.value)
            .distinctBy { it.id }
            .filter { t ->
                t.artist.contains(cleanName, ignoreCase = true) ||
                    cleanName.contains(t.artist, ignoreCase = true)
            }
        val localMatches = offlineMatches
        val cached = artistProfileCache[cacheKey]
        if (cached != null && !offlineExperience) {
            _uiState.update {
                it.copy(
                    activeArtistProfile = cached,
                    isLoadingArtist = false,
                    isShowingAllArtistSongs = false,
                    isLoadingMoreArtistSongs = false,
                    isNowPlayingExpanded = false
                )
            }
            if (!cached.hasLoadedAllSongs) {
                fetchAllSongsForActiveArtist(cached, localMatches, showLoadingIndicator = false)
            }
            return
        }

        // Show artist shell immediately (collapsing Now Playing cleanly like YouTube Music)
        val offlineAlbums = if (offlineExperience) {
            _uiState.value.collections.filter { col ->
                col.type == CollectionType.ALBUM &&
                    col.trackIds.any { id -> localMatches.any { it.id == id } }
            }
        } else emptyList()
        val initialProfile = ArtistProfile(
            name = cleanName.ifBlank { "Artist" },
            browseId = browseId,
            subtitle = if (localMatches.isNotEmpty()) {
                "${localMatches.size} offline song${if (localMatches.size == 1) "" else "s"}"
            } else "Artist",
            bannerUrl = fallbackArtworkUrl ?: localMatches.firstOrNull()?.artwork?.imageUri,
            avatarUrl = fallbackArtworkUrl ?: localMatches.firstOrNull()?.artwork?.imageUri,
            topSongs = localMatches,
            albums = offlineAlbums,
            hasLoadedAllSongs = offlineExperience
        )
        _uiState.update {
            it.copy(
                activeArtistProfile = initialProfile,
                isLoadingArtist = !offlineExperience,
                isShowingAllArtistSongs = false,
                isLoadingMoreArtistSongs = false,
                isNowPlayingExpanded = false
            )
        }

        if (offlineExperience) return

        artistLoadJob = viewModelScope.launch {
            val fetched = ytMusicClient.fetchArtistProfile(
                artistName = cleanName,
                browseId = browseId,
                fallbackArtworkUrl = fallbackArtworkUrl
            )
            val downloadedById = downloadManager.downloadedTracks.value.associateBy { it.id }
            val finalProfile = if (fetched != null) {
                val mergedSongs = (fetched.topSongs.map { t ->
                    downloadedById[t.id] ?: t.copy(isFavorite = t.id in currentFavoriteIds)
                } + localMatches).distinctBy { it.id }
                fetched.copy(topSongs = mergedSongs)
            } else {
                initialProfile.copy(hasLoadedAllSongs = true)
            }
            artistProfileCache[cacheKey] = finalProfile
            finalProfile.browseId?.let { artistProfileCache[it] = finalProfile }
            artistProfileCache[finalProfile.name.lowercase()] = finalProfile

            var stillActive = false
            _uiState.update { state ->
                val active = state.activeArtistProfile
                val stillMatching = active != null && (
                    (browseId != null && active.browseId == browseId) ||
                        active.name.equals(cleanName, ignoreCase = true)
                    )
                stillActive = stillMatching
                if (!stillMatching) state
                else state.copy(
                    activeArtistProfile = finalProfile,
                    isLoadingArtist = false
                )
            }

            // Stage 2: immediately preload the full official song catalog so "Show all", Play & Shuffle have every song!
            if (stillActive && !finalProfile.hasLoadedAllSongs) {
                fetchAllSongsForActiveArtist(
                    profile = finalProfile,
                    localMatches = localMatches,
                    showLoadingIndicator = _uiState.value.isShowingAllArtistSongs
                )
            }
        }
    }

    fun expandAllArtistSongs() {
        val profile = _uiState.value.activeArtistProfile ?: return
        val needsMore = !profile.hasLoadedAllSongs && !_uiState.value.settings.localOnlyMode
        _uiState.update {
            it.copy(
                isShowingAllArtistSongs = true,
                isLoadingMoreArtistSongs = needsMore
            )
        }
        if (needsMore && artistAllSongsJob?.isActive != true) {
            val localMatches = cachedLocalTracks.filter { t ->
                t.artist.contains(profile.name, ignoreCase = true) ||
                    profile.name.contains(t.artist, ignoreCase = true)
            }
            fetchAllSongsForActiveArtist(
                profile = profile,
                localMatches = localMatches,
                showLoadingIndicator = true
            )
        }
    }

    fun collapseAllArtistSongs() {
        _uiState.update { it.copy(isShowingAllArtistSongs = false) }
    }

    private fun fetchAllSongsForActiveArtist(
        profile: ArtistProfile,
        localMatches: List<Track>,
        showLoadingIndicator: Boolean
    ) {
        artistAllSongsJob?.cancel()
        if (showLoadingIndicator) {
            _uiState.update { it.copy(isLoadingMoreArtistSongs = true) }
        }
        artistAllSongsJob = viewModelScope.launch {
            val allRemoteSongs = ytMusicClient.fetchArtistAllSongs(
                artistName = profile.name,
                allSongsBrowseId = profile.allSongsBrowseId,
                allSongsParams = profile.allSongsParams,
                existingSongs = profile.topSongs,
                albums = profile.albums,
                singles = profile.singles,
                limit = 200
            )
            val downloadedById = downloadManager.downloadedTracks.value.associateBy { it.id }
            val mergedAll = (allRemoteSongs.map { t ->
                downloadedById[t.id] ?: t.copy(isFavorite = t.id in currentFavoriteIds)
            } + localMatches).distinctBy { it.youtubeVideoId ?: it.id }

            val updatedProfile = profile.copy(
                topSongs = if (mergedAll.isNotEmpty()) mergedAll else profile.topSongs,
                hasLoadedAllSongs = true
            )
            updatedProfile.browseId?.let { artistProfileCache[it] = updatedProfile }
            artistProfileCache[updatedProfile.name.lowercase()] = updatedProfile

            _uiState.update { state ->
                val active = state.activeArtistProfile
                val stillMatching = active != null && (
                    (updatedProfile.browseId != null && active.browseId == updatedProfile.browseId) ||
                        active.name.equals(updatedProfile.name, ignoreCase = true)
                    )
                if (!stillMatching) state
                else state.copy(
                    activeArtistProfile = updatedProfile,
                    isLoadingMoreArtistSongs = false
                )
            }
        }
    }

    fun closeArtist() {
        artistLoadJob?.cancel()
        artistAllSongsJob?.cancel()
        _uiState.update {
            it.copy(
                activeArtistProfile = null,
                isLoadingArtist = false,
                isShowingAllArtistSongs = false,
                isLoadingMoreArtistSongs = false
            )
        }
    }

    // Real Audiophile DSP & EQ Controls
    fun toggleBitPerfect(enabled: Boolean) {
        _uiState.update { state ->
            state.copy(
                audioEngine = state.audioEngine.copy(
                    bitPerfectEnabled = enabled,
                    eqEnabled = if (enabled) false else state.audioEngine.eqEnabled
                ),
                snackbarMessage = if (enabled) {
                    "Direct mode on — DSP bypassed with safe volume control"
                } else {
                    "Direct mode off — DSP restored"
                }
            )
        }
        persistEngine()

        // Smooth click-free & shock-free volume dip across DSP bypass transition
        val mc = controller
        if (mc != null && mc.isPlaying) {
            val startVol = mc.volume.coerceIn(0.15f, 1f)
            rampControllerVolume(mc, from = startVol, to = 0.18f, durationMs = 140L) {
                pushDspToBridge()
                volumeFadeJob = viewModelScope.launch {
                    delay(65L)
                    rampControllerVolume(mc, from = 0.18f, to = 1f, durationMs = 340L)
                }
            }
        } else {
            pushDspToBridge()
        }
    }

    fun toggleEqEnabled(enabled: Boolean) {
        _uiState.update { state ->
            state.copy(
                audioEngine = state.audioEngine.copy(
                    eqEnabled = enabled,
                    bitPerfectEnabled = if (enabled) false else state.audioEngine.bitPerfectEnabled
                )
            )
        }
        pushDspToBridge()
        persistEngine()
    }

    fun selectEqPreset(presetName: String) {
        val preset = SampleCatalog.eqPresets.find { it.name == presetName } ?: return
        _uiState.update { state ->
            state.copy(
                audioEngine = state.audioEngine.copy(
                    activePreset = preset.name,
                    eqBandsDb = preset.bandsDb,
                    eqEnabled = true,
                    bitPerfectEnabled = false
                )
            )
        }
        pushDspToBridge()
        persistEngine()
    }

    fun updateEqBand(index: Int, valueDb: Float) {
        _uiState.update { state ->
            val bands = state.audioEngine.eqBandsDb.toMutableList()
            if (index in bands.indices) {
                bands[index] = valueDb.coerceIn(-12f, 12f)
            }
            state.copy(
                audioEngine = state.audioEngine.copy(
                    activePreset = "Custom",
                    eqBandsDb = bands,
                    eqEnabled = true,
                    bitPerfectEnabled = false
                )
            )
        }
        pushDspToBridge()
        persistEngine()
    }

    fun updateEqBands(bandsDb: List<Float>) {
        if (bandsDb.size != 10) return
        val clamped = bandsDb.map { it.coerceIn(-12f, 12f) }
        _uiState.update { state ->
            state.copy(
                audioEngine = state.audioEngine.copy(
                    activePreset = "Custom",
                    eqBandsDb = clamped,
                    eqEnabled = true,
                    bitPerfectEnabled = false
                )
            )
        }
        pushDspToBridge()
        persistEngine()
    }

    fun updatePreamp(db: Float) {
        _uiState.update { state ->
            state.copy(audioEngine = state.audioEngine.copy(preampDb = db.coerceIn(-12f, 6f)))
        }
        pushDspToBridge()
        persistEngine()
    }

    fun togglePeakLimiter(enabled: Boolean) {
        _uiState.update { it.copy(audioEngine = it.audioEngine.copy(peakLimiterEnabled = enabled)) }
        pushDspToBridge()
        persistEngine()
    }

    fun toggleLoudnessNormalization(enabled: Boolean) {
        _uiState.update { it.copy(audioEngine = it.audioEngine.copy(loudnessNormalization = enabled)) }
        pushDspToBridge()
        persistEngine()
    }

    fun toggleGapless(enabled: Boolean) {
        _uiState.update { it.copy(audioEngine = it.audioEngine.copy(gaplessPlayback = enabled)) }
        persistEngine()
    }

    fun toggleAutomix(enabled: Boolean) {
        _uiState.update {
            it.copy(
                audioEngine = it.audioEngine.copy(automixEnabled = enabled),
                settings = it.settings.copy(extended = it.settings.extended.copy(automixEnabled = enabled))
            )
        }
        viewModelScope.launch {
            preferences.saveExtendedSettingsJson(serializeExtendedSettings(_uiState.value.settings.extended))
        }
    }

    fun setCrossfadeSeconds(seconds: Int) {
        _uiState.update { it.copy(audioEngine = it.audioEngine.copy(crossfadeSeconds = seconds.coerceIn(0, 12))) }
        persistEngine()
    }

    fun selectOutputDevice(device: DetectedAudioDevice) {
        AudraEngineBridge.updateActiveOutputDevice(device)
        _uiState.update { state ->
            state.copy(
                audioEngine = state.audioEngine.copy(
                    activeOutputDevice = device,
                    bitPerfectEnabled = device.supportsBitPerfect && state.audioEngine.bitPerfectEnabled
                )
            )
        }
        pushDspToBridge()
    }

    private fun pushDspToBridge() {
        val st = _uiState.value
        val e = st.audioEngine
        val ext = st.settings.extended
        AudraEngineBridge.updateDspConfig(
            DspConfig(
                bitPerfectEnabled = e.bitPerfectEnabled,
                eqEnabled = e.eqEnabled,
                peakLimiterEnabled = e.peakLimiterEnabled,
                loudnessNormalization = e.loudnessNormalization,
                replayGainMode = ext.replayGainMode.name,
                skipSilence = ext.skipSilence,
                spatialAudio = ext.spatialAudio,
                stopMusicOnCloseFromRecents = ext.stopMusicOnCloseFromRecents,
                fadeOnPlayPauseMs = ext.fadeOnPlayPauseMs,
                preampDb = e.preampDb,
                eqBandsDb = e.eqBandsDb
            )
        )
    }

    private fun persistEngine() {
        val e = _uiState.value.audioEngine
        viewModelScope.launch {
            preferences.saveAudioEngine(
                bitPerfect = e.bitPerfectEnabled,
                eqEnabled = e.eqEnabled,
                peakLimiter = e.peakLimiterEnabled,
                loudnessNorm = e.loudnessNormalization,
                gapless = e.gaplessPlayback,
                crossfadeSec = e.crossfadeSeconds,
                preampDb = e.preampDb,
                preset = e.activePreset,
                bandsDb = e.eqBandsDb
            )
        }
    }

    fun toggleLocalOnlyMode() {
        updateSettings { it.copy(localOnlyMode = !it.localOnlyMode) }
    }

    private fun persistCurrentHomeLayout(s: SettingsState) {
        viewModelScope.launch {
            preferences.saveHomeLayout(
                sectionOrderCsv = HomeSectionId.serializeOrder(s.homeSectionOrder),
                hiddenSectionsCsv = HomeSectionId.serializeHidden(s.homeHiddenSections),
                showMoodPills = s.showHomeMoodPills
            )
        }
    }

    fun toggleHomeSection(section: HomeSectionId) {
        var updatedSettings: SettingsState? = null
        _uiState.update { state ->
            val currentHidden = state.settings.homeHiddenSections
            val nextHidden = if (section in currentHidden) currentHidden - section else currentHidden + section
            // Always keep at least 1 section visible so Home is never blank
            val safeHidden = if (nextHidden.size >= HomeSectionId.entries.size) currentHidden else nextHidden
            val s = state.settings.copy(homeHiddenSections = safeHidden)
            updatedSettings = s
            state.copy(
                settings = s,
                snackbarMessage = if (safeHidden == currentHidden && section !in currentHidden) {
                    "Keep at least one section visible on Home"
                } else state.snackbarMessage
            )
        }
        updatedSettings?.let { persistCurrentHomeLayout(it) }
    }

    fun moveHomeSection(section: HomeSectionId, delta: Int) {
        var updatedSettings: SettingsState? = null
        _uiState.update { state ->
            val list = state.settings.homeSectionOrder.toMutableList()
            val idx = list.indexOf(section)
            val target = idx + delta
            if (idx !in list.indices || target !in list.indices) return@update state
            val item = list.removeAt(idx)
            list.add(target, item)
            val s = state.settings.copy(homeSectionOrder = list)
            updatedSettings = s
            state.copy(settings = s)
        }
        updatedSettings?.let { persistCurrentHomeLayout(it) }
    }

    fun setShowHomeMoodPills(show: Boolean) {
        var updatedSettings: SettingsState? = null
        _uiState.update { state ->
            val s = state.settings.copy(showHomeMoodPills = show)
            updatedSettings = s
            state.copy(settings = s)
        }
        updatedSettings?.let { persistCurrentHomeLayout(it) }
    }

    fun applyHomeLayoutPreset(preset: HomeLayoutPreset) {
        var updatedSettings: SettingsState? = null
        _uiState.update { state ->
            val s = state.settings.copy(
                homeSectionOrder = preset.order,
                homeHiddenSections = preset.hidden,
                showHomeMoodPills = preset.showMoodPills
            )
            updatedSettings = s
            state.copy(
                settings = s,
                snackbarMessage = "Home layout: ${preset.label}"
            )
        }
        updatedSettings?.let { persistCurrentHomeLayout(it) }
    }

    fun resetHomeLayout() {
        applyHomeLayoutPreset(HomeLayoutPreset.BALANCED)
    }

    fun updateSettings(transform: (SettingsState) -> SettingsState) {
        val prev = _uiState.value.settings
        val prevLocalOnly = prev.localOnlyMode
        val prevInlineLyrics = prev.showInlineLyricsInPlayer
        val prevDownloadPolicy = prev.downloadNetworkPolicy
        val prevExt = prev.extended
        _uiState.update { state ->
            val rawNext = transform(state.settings)
            // Keep showSourcePillInPlayer & extended.hideSongStatus strictly synchronized
            val syncedShowSource = when {
                rawNext.extended.hideSongStatus != prevExt.hideSongStatus -> !rawNext.extended.hideSongStatus
                rawNext.showSourcePillInPlayer != prev.showSourcePillInPlayer -> rawNext.showSourcePillInPlayer
                else -> rawNext.showSourcePillInPlayer
            }
            val fixedNext = rawNext.copy(
                showSourcePillInPlayer = syncedShowSource,
                extended = rawNext.extended.copy(hideSongStatus = !syncedShowSource)
            )
            state.copy(
                settings = fixedNext,
                audioEngine = state.audioEngine.copy(automixEnabled = fixedNext.extended.automixEnabled)
            )
        }
        val s = _uiState.value.settings
        val ext = s.extended
        if (s.localOnlyMode != prevLocalOnly) {
            _uiState.update {
                it.copy(
                    librarySourceFilter = LibrarySourceFilter.ALL,
                    searchFilterSource = if (s.localOnlyMode) LibrarySourceFilter.LOCAL else LibrarySourceFilter.ALL,
                    snackbarMessage = if (s.localOnlyMode) "Local & Offline Mode enabled" else "Online & Local Mode enabled"
                )
            }
        }
        if (s.downloadNetworkPolicy != prevDownloadPolicy) {
            reconcileDownloadsWithNetworkPolicy(announceResume = true)
        }
        if (s.showInlineLyricsInPlayer && !prevInlineLyrics && _uiState.value.hasActiveTrack && _uiState.value.currentTrack.lyrics.isEmpty()) {
            maybeFetchLyricsForCurrentTrack()
        }
        if (ext.replayGainMode != prevExt.replayGainMode ||
            ext.skipSilence != prevExt.skipSilence ||
            ext.spatialAudio != prevExt.spatialAudio ||
            ext.stopMusicOnCloseFromRecents != prevExt.stopMusicOnCloseFromRecents ||
            ext.fadeOnPlayPauseMs != prevExt.fadeOnPlayPauseMs
        ) {
            pushDspToBridge()
        }
        if (ext.songCacheLimitMb != prevExt.songCacheLimitMb) {
            viewModelScope.launch(Dispatchers.IO) {
                queuePrefetchCache.setMaxCacheLimitMb(ext.songCacheLimitMb)
            }
        }
        if ((ext.filterNonMusicAudio != prevExt.filterNonMusicAudio ||
                ext.ignoreShortAudioSec != prevExt.ignoreShortAudioSec ||
                ext.skipNomediaFolders != prevExt.skipNomediaFolders) && checkAudioPermission()
        ) {
            viewModelScope.launch { scanLocalLibraryInternal(silent = true) }
        }
        viewModelScope.launch {
            preferences.saveAppearance(
                localOnly = s.localOnlyMode,
                amoled = s.amoledPureBlack,
                dynamicTheme = s.dynamicArtworkTheme,
                showBadges = s.showBitrateBadges,
                playerVisualStyle = s.playerVisualStyle.name,
                vinylDeckFinish = s.vinylDeckFinish.name,
                navBarStyle = s.navBarStyle.name,
                miniPlayerStyle = s.miniPlayerStyle.name,
                progressBarStyle = s.progressBarStyle.name,
                nowPlayingBgStyle = s.nowPlayingBgStyle.name,
                showSourcePillInPlayer = s.showSourcePillInPlayer,
                showInlineLyricsInPlayer = s.showInlineLyricsInPlayer,
                appThemeSurface = s.appThemeSurface.name,
                appFontStyle = s.appFontStyle.name,
                keepScreenOnMode = s.keepScreenOnMode.name,
                wifiStreamingQuality = s.wifiStreamingQuality.name,
                cellularStreamingQuality = s.cellularStreamingQuality.name,
                downloadNetworkPolicy = s.downloadNetworkPolicy.name,
                appAccentStyle = s.appAccentStyle.name,
                customAccentArgb = s.customAccentArgb,
                artworkCornerStyle = s.artworkCornerStyle.name,
                uiDensity = s.uiDensity.name,
                playerLayoutMode = s.playerLayoutMode.name,
                tonearmStyle = s.tonearmStyle.name,
                tonearmColor = s.tonearmColor.name,
                playbackTimeStyle = s.playbackTimeStyle.name,
                playButtonStyle = s.playButtonStyle.name,
                particleEffect = s.particleEffect.name,
                smoothAlbumTransitions = s.smoothAlbumTransitions,
                animatedPlayButton = s.animatedPlayButton,
                rotatingCircularArt = s.rotatingCircularArt,
                hapticFeedbackEnabled = s.hapticFeedbackEnabled,
                swipeGesturesEnabled = s.swipeGesturesEnabled,
                pageTransitionsEnabled = s.pageTransitionsEnabled,
                lyricsTextSize = s.lyricsTextSize.name,
                lyricsAlignment = s.lyricsAlignment.name,
                lyricsHighlightStyle = s.lyricsHighlightStyle.name,
                lyricsAutoScroll = s.lyricsAutoScroll,
                lyricsShowTimestamps = s.lyricsShowTimestamps,
                lrclibSyncedLyrics = s.lrclibSyncedLyrics,
                nowPlayingAmbientGlow = s.nowPlayingAmbientGlow,
                vinylTonearmMotion = s.vinylTonearmMotion
            )
            preferences.saveExtendedSettingsJson(serializeExtendedSettings(s.extended))
        }
    }

    fun clearSongCache() {
        viewModelScope.launch {
            val freedBytes = withContext(Dispatchers.IO) {
                var total = queuePrefetchCache.clearAll()
                listOf("media_cache", "exoplayer", "audio_cache").forEach { name ->
                    val dir = File(appContext.cacheDir, name)
                    if (dir.exists()) {
                        total += deleteDirContentsAndMeasure(dir)
                    }
                }
                total
            }
            val mb = String.format(Locale.US, "%.1f", freedBytes / (1024.0 * 1024.0))
            _uiState.update {
                it.copy(
                    prefetchedVideoIds = emptySet(),
                    snackbarMessage = if (freedBytes > 0L) "Cleared $mb MB of song cache" else "Song cache is already clean"
                )
            }
        }
    }

    fun clearImageCache() {
        viewModelScope.launch {
            val freedBytes = withContext(Dispatchers.IO) {
                runCatching {
                    val loader = SingletonImageLoader.get(appContext)
                    loader.memoryCache?.clear()
                    loader.diskCache?.clear()
                }
                var total = 0L
                listOf("image_cache", "coil3_disk_cache", "coil_cache").forEach { name ->
                    val dir = File(appContext.cacheDir, name)
                    if (dir.exists()) total += deleteDirContentsAndMeasure(dir)
                }
                total
            }
            val mb = String.format(Locale.US, "%.1f", freedBytes / (1024.0 * 1024.0))
            _uiState.update {
                it.copy(snackbarMessage = if (freedBytes > 0L) "Cleared $mb MB of image cache" else "Image cache cleared")
            }
        }
    }

    private fun deleteDirContentsAndMeasure(dir: File): Long {
        var bytes = 0L
        dir.walkBottomUp().forEach { f ->
            if (f != dir && f.isFile) {
                val len = f.length()
                if (f.delete()) bytes += len
            }
        }
        return bytes
    }

    fun resetListeningStats() {
        clearListeningHistory()
    }

    fun exportAppDataJson(): String {
        val st = _uiState.value
        val s = st.settings
        val e = st.audioEngine
        val root = JSONObject().apply {
            put("app", "Audra")
            put("version", BuildConfig.VERSION_NAME)
            put("exportedAtMs", System.currentTimeMillis())
            put(
                "coreSettings",
                JSONObject().apply {
                    put("appThemeSurface", s.appThemeSurface.name)
                    put("appAccentStyle", s.appAccentStyle.name)
                    put("customAccentArgb", s.customAccentArgb)
                    put("wifiStreamingQuality", s.wifiStreamingQuality.name)
                    put("cellularStreamingQuality", s.cellularStreamingQuality.name)
                    put("downloadNetworkPolicy", s.downloadNetworkPolicy.name)
                    put("playerVisualStyle", s.playerVisualStyle.name)
                    put("lrclibSyncedLyrics", s.lrclibSyncedLyrics)
                    put("showBitrateBadges", s.showBitrateBadges)
                    put("showSourcePillInPlayer", s.showSourcePillInPlayer)
                }
            )
            put(
                "audioEngine",
                JSONObject().apply {
                    put("eqEnabled", e.eqEnabled)
                    put("activePreset", e.activePreset)
                    put("loudnessNormalization", e.loudnessNormalization)
                    put("gaplessPlayback", e.gaplessPlayback)
                    put("crossfadeSeconds", e.crossfadeSeconds)
                    put("eqBandsDb", JSONArray(e.eqBandsDb))
                }
            )
            put("extendedSettings", JSONObject(serializeExtendedSettings(s.extended)))
            put("favoriteIds", JSONArray(currentFavoriteIds.toList()))
            val playlistsArr = JSONArray()
            customPlaylistStore.playlists.value.forEach { pl ->
                val tracksArr = JSONArray()
                pl.tracks.forEach { t ->
                    tracksArr.put(
                        JSONObject().apply {
                            put("id", t.id)
                            put("title", t.title)
                            put("artist", t.artist)
                            put("album", t.album)
                            put("durationSec", t.durationSec)
                            put("youtubeVideoId", t.youtubeVideoId ?: JSONObject.NULL)
                            put("artworkUrl", t.artwork.imageUri ?: JSONObject.NULL)
                        }
                    )
                }
                playlistsArr.put(
                    JSONObject().apply {
                        put("id", pl.id)
                        put("name", pl.name)
                        put("description", pl.description)
                        put("createdAtMs", pl.createdAtMs)
                        put("tracks", tracksArr)
                    }
                )
            }
            put("playlists", playlistsArr)
            val historyArr = JSONArray()
            historyStore.entries.value.take(100).forEach { entry ->
                historyArr.put(
                    JSONObject().apply {
                        put("id", entry.track.id)
                        put("title", entry.track.title)
                        put("artist", entry.track.artist)
                        put("youtubeVideoId", entry.track.youtubeVideoId ?: JSONObject.NULL)
                        put("lastPlayedMs", entry.lastPlayedMs)
                        put("playCount", entry.playCount)
                    }
                )
            }
            put("recentHistory", historyArr)
        }
        return root.toString(2)
    }

    fun importAppDataJson(rawJson: String) {
        viewModelScope.launch {
            runCatching {
                val root = JSONObject(rawJson)
                var importedSettings = false
                var importedFavCount = 0
                var importedPlaylistCount = 0
                var importedHistoryCount = 0

                root.optJSONObject("coreSettings")?.let { core ->
                    updateSettings { cur ->
                        cur.copy(
                            appThemeSurface = AppThemeSurface.fromSaved(core.optString("appThemeSurface", cur.appThemeSurface.name)),
                            appAccentStyle = runCatching { AppAccentStyle.valueOf(core.optString("appAccentStyle", cur.appAccentStyle.name)) }.getOrDefault(cur.appAccentStyle),
                            customAccentArgb = core.optLong("customAccentArgb", cur.customAccentArgb),
                            wifiStreamingQuality = StreamQualityPreset.fromSaved(core.optString("wifiStreamingQuality"), cur.wifiStreamingQuality),
                            cellularStreamingQuality = StreamQualityPreset.fromSaved(core.optString("cellularStreamingQuality"), cur.cellularStreamingQuality),
                            downloadNetworkPolicy = DownloadNetworkPolicy.fromSaved(core.optString("downloadNetworkPolicy")),
                            lrclibSyncedLyrics = core.optBoolean("lrclibSyncedLyrics", cur.lrclibSyncedLyrics),
                            showBitrateBadges = core.optBoolean("showBitrateBadges", cur.showBitrateBadges),
                            showSourcePillInPlayer = core.optBoolean("showSourcePillInPlayer", cur.showSourcePillInPlayer)
                        )
                    }
                    importedSettings = true
                }

                root.optJSONObject("audioEngine")?.let { eng ->
                    val bandsArr = eng.optJSONArray("eqBandsDb")
                    val bands = if (bandsArr != null && bandsArr.length() == 10) {
                        List(10) { i -> bandsArr.optDouble(i, 0.0).toFloat().coerceIn(-12f, 12f) }
                    } else _uiState.value.audioEngine.eqBandsDb
                    _uiState.update { st ->
                        st.copy(
                            audioEngine = st.audioEngine.copy(
                                eqEnabled = eng.optBoolean("eqEnabled", st.audioEngine.eqEnabled),
                                activePreset = eng.optString("activePreset", st.audioEngine.activePreset),
                                loudnessNormalization = eng.optBoolean("loudnessNormalization", st.audioEngine.loudnessNormalization),
                                gaplessPlayback = eng.optBoolean("gaplessPlayback", st.audioEngine.gaplessPlayback),
                                crossfadeSeconds = eng.optInt("crossfadeSeconds", st.audioEngine.crossfadeSeconds).coerceIn(0, 12),
                                eqBandsDb = bands
                            )
                        )
                    }
                    pushDspToBridge()
                    persistEngine()
                    importedSettings = true
                }

                root.optJSONObject("extendedSettings")?.let { extObj ->
                    val parsed = parseExtendedSettings(extObj.toString())
                    updateSettings {
                        it.copy(
                            showSourcePillInPlayer = !parsed.hideSongStatus,
                            extended = parsed
                        )
                    }
                    importedSettings = true
                }

                root.optJSONArray("favoriteIds")?.let { favArr ->
                    val merged = currentFavoriteIds.toMutableSet()
                    for (i in 0 until favArr.length()) {
                        val id = favArr.optString(i).trim()
                        if (id.isNotBlank() && merged.add(id)) importedFavCount++
                    }
                    if (importedFavCount > 0) {
                        currentFavoriteIds = merged
                        preferences.saveFavorites(merged)
                        _uiState.update { st ->
                            st.copy(tracks = st.tracks.map { if (it.id in merged) it.copy(isFavorite = true) else it })
                        }
                    }
                }

                root.optJSONArray("playlists")?.let { plArr ->
                    for (i in 0 until plArr.length()) {
                        val obj = plArr.optJSONObject(i) ?: continue
                        val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                        val name = obj.optString("name").takeIf { it.isNotBlank() } ?: continue
                        val desc = obj.optString("description").orEmpty()
                        val createdAt = obj.optLong("createdAtMs", System.currentTimeMillis())
                        val tracksJson = obj.optJSONArray("tracks")
                        val tracks = buildList {
                            if (tracksJson != null) {
                                for (j in 0 until tracksJson.length()) {
                                    val t = tracksJson.optJSONObject(j) ?: continue
                                    val vid = t.optString("youtubeVideoId").takeIf { it.isNotBlank() && it != "null" }
                                    val tid = t.optString("id").takeIf { it.isNotBlank() } ?: vid?.let { "yt_$it" } ?: continue
                                    val art = t.optString("artworkUrl").takeIf { it.startsWith("http") }
                                    add(
                                        wireTrackToAudraTrack(
                                            ConnectTrackWire(
                                                id = tid,
                                                title = t.optString("title", "Unknown Track"),
                                                artist = t.optString("artist", "Unknown Artist"),
                                                album = t.optString("album", "Audra"),
                                                durationSec = t.optInt("durationSec", 0),
                                                youtubeVideoId = vid,
                                                artworkUrl = art
                                            )
                                        )
                                    )
                                }
                            }
                        }
                        customPlaylistStore.upsertSyncedPlaylist(
                            id = id,
                            name = name,
                            description = desc,
                            tracks = tracks,
                            createdAtMs = createdAt,
                            replaceTracks = false
                        )
                        importedPlaylistCount++
                    }
                }

                root.optJSONArray("recentHistory")?.let { histArr ->
                    for (i in (histArr.length() - 1) downTo 0) {
                        val h = histArr.optJSONObject(i) ?: continue
                        val vid = h.optString("youtubeVideoId").takeIf { it.isNotBlank() && it != "null" }
                        val tid = h.optString("id").takeIf { it.isNotBlank() } ?: vid?.let { "yt_$it" } ?: continue
                        val t = wireTrackToAudraTrack(
                            ConnectTrackWire(
                                id = tid,
                                title = h.optString("title", "Unknown Track"),
                                artist = h.optString("artist", "Unknown Artist"),
                                album = "Audra",
                                durationSec = 0,
                                youtubeVideoId = vid,
                                artworkUrl = null
                            )
                        )
                        historyStore.recordPlay(t)
                        importedHistoryCount++
                    }
                }

                val summary = buildList {
                    if (importedSettings) add("settings")
                    if (importedFavCount > 0) add("$importedFavCount likes")
                    if (importedPlaylistCount > 0) add("$importedPlaylistCount playlists")
                    if (importedHistoryCount > 0) add("$importedHistoryCount plays")
                }.joinToString(", ").ifBlank { "backup" }
                _uiState.update { it.copy(snackbarMessage = "Imported $summary successfully!") }
            }.onFailure {
                _uiState.update { it.copy(snackbarMessage = "Invalid Audra backup JSON file") }
            }
        }
    }

    fun buildDiagnosticLog(): String {
        val st = _uiState.value
        val eng = st.audioEngine
        val ext = st.settings.extended
        val connect = st.audraConnect
        return buildString {
            appendLine("=== Audra Diagnostic Report (Privacy-Safe) ===")
            appendLine("Generated: ${java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US).format(java.util.Date())}")
            appendLine("App Version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) [${BuildConfig.VERSION_CHANNEL}]")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} • Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("App Mode: ${if (st.settings.localOnlyMode) "Local Only" else "Online & Local"}")
            appendLine("Network: WiFi=${st.networkStatus.isOnWifi}, Cellular=${st.networkStatus.isOnCellular}, Online=${!st.networkStatus.isOffline}")
            appendLine("Audio Output: ${eng.activeOutputDevice.name} (BitPerfectEligible=${eng.activeOutputDevice.supportsBitPerfect}, Codec=${eng.activeOutputDevice.codecSpecLabel ?: "default"})")
            appendLine("DSP: BitPerfect=${eng.bitPerfectEnabled}, EQ=${eng.eqEnabled} (${eng.activePreset}), Loudness=${eng.loudnessNormalization}, Gapless=${eng.gaplessPlayback}, Crossfade=${eng.crossfadeSeconds}s")
            appendLine("Extended: ReplayGain=${ext.replayGainMode.name}, Spatial=${ext.spatialAudio}, SkipSilence=${ext.skipSilence}, HighPerf=${ext.highPerformanceMode}, Lang=${ext.appLanguage}")
            appendLine("Library: TotalTracks=${st.tracks.size}, Local=${st.localTrackCount}, Downloads=${st.downloadedTracks.size}, Playlists=${st.customPlaylists.size}, Likes=${currentFavoriteIds.size}")
            appendLine("Cloud Sync: SignedIn=${st.settings.audraCloudAccount != null}, RelayConnected=${connect.relayConnected}, PeerDevices=${connect.devices.size}")
            appendLine("(No access tokens, cookies, emails, or passwords are included in this report.)")
        }
    }

    private fun parseExtendedSettings(raw: String): ExtendedSettings {
        if (raw.isBlank()) return ExtendedSettings()
        return runCatching {
            val j = JSONObject(raw)
            val d = ExtendedSettings()
            val migratedFlat = j.optBoolean("downloadPathFlatV2", false)
            val savedFileTemplate = j.optString("fileFolderTemplate", d.fileFolderTemplate)
            val savedPlaylistTemplate = j.optString("playlistTemplate", d.playlistTemplate)
            val resolvedFileTemplate = if (!migratedFlat && savedFileTemplate == "{albumartist}/{album}/{artist} - {title}") {
                d.fileFolderTemplate
            } else savedFileTemplate
            val resolvedPlaylistTemplate = if (!migratedFlat && savedPlaylistTemplate == "Playlists/{playlist}/{tracknumber} - {artist} - {title}") {
                d.playlistTemplate
            } else savedPlaylistTemplate
            ExtendedSettings(
                downloadQuality = j.optString("downloadQuality", d.downloadQuality),
                losslessAudioEnabled = j.optBoolean("losslessAudioEnabled", d.losslessAudioEnabled),
                lossyFallbackEnabled = j.optBoolean("lossyFallbackEnabled", d.lossyFallbackEnabled),
                losslessPreferOpusDownloads = j.optBoolean("losslessPreferOpusDownloads", d.losslessPreferOpusDownloads),
                losslessInternetArchiveEnabled = j.optBoolean("losslessInternetArchiveEnabled", d.losslessInternetArchiveEnabled),
                pcLosslessEnabled = j.optBoolean("pcLosslessEnabled", d.pcLosslessEnabled),
                pcLosslessUrl = j.optString("pcLosslessUrl", d.pcLosslessUrl),
                pcLosslessToken = j.optString("pcLosslessToken", d.pcLosslessToken),
                pcLosslessServerName = j.optString("pcLosslessServerName", d.pcLosslessServerName),
                jellyfinEnabled = j.optBoolean("jellyfinEnabled", d.jellyfinEnabled),
                jellyfinServerUrl = j.optString("jellyfinServerUrl", d.jellyfinServerUrl),
                jellyfinUserId = j.optString("jellyfinUserId", d.jellyfinUserId),
                jellyfinUserName = j.optString("jellyfinUserName", d.jellyfinUserName),
                jellyfinAccessToken = j.optString("jellyfinAccessToken", d.jellyfinAccessToken),
                tidalClientId = j.optString("tidalClientId", d.tidalClientId),
                tidalAccessToken = j.optString("tidalAccessToken", d.tidalAccessToken),
                tidalRefreshToken = j.optString("tidalRefreshToken", d.tidalRefreshToken),
                tidalUserName = j.optString("tidalUserName", d.tidalUserName),
                subsonicEnabled = j.optBoolean("subsonicEnabled", d.subsonicEnabled),
                subsonicServerUrl = j.optString("subsonicServerUrl", d.subsonicServerUrl),
                subsonicUsername = j.optString("subsonicUsername", d.subsonicUsername),
                subsonicPassword = j.optString("subsonicPassword", d.subsonicPassword),
                fileFolderTemplate = resolvedFileTemplate,
                playlistTemplate = resolvedPlaylistTemplate,
                keepPlaylistsUpdated = j.optBoolean("keepPlaylistsUpdated", d.keepPlaylistsUpdated),
                downloadLikedSongs = j.optBoolean("downloadLikedSongs", d.downloadLikedSongs),
                replayGainMode = runCatching { ReplayGainMode.valueOf(j.optString("replayGainMode", d.replayGainMode.name)) }.getOrDefault(d.replayGainMode),
                playResetsShuffle = j.optBoolean("playResetsShuffle", d.playResetsShuffle),
                continueToNextAlbum = j.optBoolean("continueToNextAlbum", d.continueToNextAlbum),
                fadeOnPlayPauseMs = j.optInt("fadeOnPlayPauseMs", d.fadeOnPlayPauseMs),
                automixEnabled = j.optBoolean("automixEnabled", d.automixEnabled),
                automixPerformance = runCatching { AutomixPerformanceMode.valueOf(j.optString("automixPerformance", d.automixPerformance.name)) }.getOrDefault(d.automixPerformance),
                skipSilence = j.optBoolean("skipSilence", d.skipSilence),
                fadeOutBeforePausing = j.optBoolean("fadeOutBeforePausing", d.fadeOutBeforePausing),
                spatialAudio = j.optBoolean("spatialAudio", d.spatialAudio),
                preferMusicOnly = j.optBoolean("preferMusicOnly", d.preferMusicOnly),
                hideVideosFromHome = j.optBoolean("hideVideosFromHome", d.hideVideosFromHome),
                squareVideoThumbnails = j.optBoolean("squareVideoThumbnails", d.squareVideoThumbnails),
                reduceAnimation = j.optBoolean("reduceAnimation", d.reduceAnimation),
                reduceDynamicBlur = j.optBoolean("reduceDynamicBlur", d.reduceDynamicBlur),
                disableBlendEffects = j.optBoolean("disableBlendEffects", d.disableBlendEffects),
                fullScreenCovers = j.optBoolean("fullScreenCovers", d.fullScreenCovers),
                artworkMeshBackground = j.optBoolean("artworkMeshBackground", d.artworkMeshBackground),
                blurUnfocusedLyrics = j.optBoolean("blurUnfocusedLyrics", d.blurUnfocusedLyrics),
                autoRomanizeLyrics = j.optBoolean("autoRomanizeLyrics", d.autoRomanizeLyrics),
                highPerformanceMode = j.optBoolean("highPerformanceMode", d.highPerformanceMode),
                localMusicLayout = runCatching { LocalMusicLayoutMode.valueOf(j.optString("localMusicLayout", d.localMusicLayout.name)) }.getOrDefault(d.localMusicLayout),
                libraryFastScroll = runCatching { LibraryFastScrollMode.valueOf(j.optString("libraryFastScroll", d.libraryFastScroll.name)) }.getOrDefault(d.libraryFastScroll),
                filterNonMusicAudio = j.optBoolean("filterNonMusicAudio", d.filterNonMusicAudio),
                ignoreShortAudioSec = j.optInt("ignoreShortAudioSec", d.ignoreShortAudioSec),
                skipNomediaFolders = j.optBoolean("skipNomediaFolders", d.skipNomediaFolders),
                showCachedSongsFolder = j.optBoolean("showCachedSongsFolder", d.showCachedSongsFolder),
                songCacheLimitMb = j.optInt("songCacheLimitMb", d.songCacheLimitMb),
                workOutGenres = j.optBoolean("workOutGenres", d.workOutGenres),
                playNextOnSwipe = j.optBoolean("playNextOnSwipe", d.playNextOnSwipe),
                dontRepeatInSession = j.optBoolean("dontRepeatInSession", d.dontRepeatInSession),
                stopMusicOnCloseFromRecents = j.optBoolean("stopMusicOnCloseFromRecents", d.stopMusicOnCloseFromRecents),
                hideStatusBarInPlayer = j.optBoolean("hideStatusBarInPlayer", d.hideStatusBarInPlayer),
                showQueueHistory = j.optBoolean("showQueueHistory", d.showQueueHistory),
                hideSongStatus = j.optBoolean("hideSongStatus", d.hideSongStatus),
                appLanguage = j.optString("appLanguage", d.appLanguage)
            )
        }.getOrDefault(ExtendedSettings())
    }

    private fun serializeExtendedSettings(ext: ExtendedSettings): String = JSONObject().apply {
        put("downloadPathFlatV2", true)
        put("downloadQuality", ext.downloadQuality)
        put("losslessAudioEnabled", ext.losslessAudioEnabled)
        put("lossyFallbackEnabled", ext.lossyFallbackEnabled)
        put("losslessPreferOpusDownloads", ext.losslessPreferOpusDownloads)
        put("losslessInternetArchiveEnabled", ext.losslessInternetArchiveEnabled)
        put("pcLosslessEnabled", ext.pcLosslessEnabled)
        put("pcLosslessUrl", ext.pcLosslessUrl)
        put("pcLosslessToken", ext.pcLosslessToken)
        put("pcLosslessServerName", ext.pcLosslessServerName)
        put("jellyfinEnabled", ext.jellyfinEnabled)
        put("jellyfinServerUrl", ext.jellyfinServerUrl)
        put("jellyfinUserId", ext.jellyfinUserId)
        put("jellyfinUserName", ext.jellyfinUserName)
        put("jellyfinAccessToken", ext.jellyfinAccessToken)
        put("tidalClientId", ext.tidalClientId)
        put("tidalAccessToken", ext.tidalAccessToken)
        put("tidalRefreshToken", ext.tidalRefreshToken)
        put("tidalUserName", ext.tidalUserName)
        put("subsonicEnabled", ext.subsonicEnabled)
        put("subsonicServerUrl", ext.subsonicServerUrl)
        put("subsonicUsername", ext.subsonicUsername)
        put("subsonicPassword", ext.subsonicPassword)
        put("fileFolderTemplate", ext.fileFolderTemplate)
        put("playlistTemplate", ext.playlistTemplate)
        put("keepPlaylistsUpdated", ext.keepPlaylistsUpdated)
        put("downloadLikedSongs", ext.downloadLikedSongs)
        put("replayGainMode", ext.replayGainMode.name)
        put("playResetsShuffle", ext.playResetsShuffle)
        put("continueToNextAlbum", ext.continueToNextAlbum)
        put("fadeOnPlayPauseMs", ext.fadeOnPlayPauseMs)
        put("automixEnabled", ext.automixEnabled)
        put("automixPerformance", ext.automixPerformance.name)
        put("skipSilence", ext.skipSilence)
        put("fadeOutBeforePausing", ext.fadeOutBeforePausing)
        put("spatialAudio", ext.spatialAudio)
        put("preferMusicOnly", ext.preferMusicOnly)
        put("hideVideosFromHome", ext.hideVideosFromHome)
        put("squareVideoThumbnails", ext.squareVideoThumbnails)
        put("reduceAnimation", ext.reduceAnimation)
        put("reduceDynamicBlur", ext.reduceDynamicBlur)
        put("disableBlendEffects", ext.disableBlendEffects)
        put("fullScreenCovers", ext.fullScreenCovers)
        put("artworkMeshBackground", ext.artworkMeshBackground)
        put("blurUnfocusedLyrics", ext.blurUnfocusedLyrics)
        put("autoRomanizeLyrics", ext.autoRomanizeLyrics)
        put("highPerformanceMode", ext.highPerformanceMode)
        put("localMusicLayout", ext.localMusicLayout.name)
        put("libraryFastScroll", ext.libraryFastScroll.name)
        put("filterNonMusicAudio", ext.filterNonMusicAudio)
        put("ignoreShortAudioSec", ext.ignoreShortAudioSec)
        put("skipNomediaFolders", ext.skipNomediaFolders)
        put("showCachedSongsFolder", ext.showCachedSongsFolder)
        put("songCacheLimitMb", ext.songCacheLimitMb)
        put("workOutGenres", ext.workOutGenres)
        put("playNextOnSwipe", ext.playNextOnSwipe)
        put("dontRepeatInSession", ext.dontRepeatInSession)
        put("stopMusicOnCloseFromRecents", ext.stopMusicOnCloseFromRecents)
        put("hideStatusBarInPlayer", ext.hideStatusBarInPlayer)
        put("showQueueHistory", ext.showQueueHistory)
        put("hideSongStatus", ext.hideSongStatus)
        put("appLanguage", ext.appLanguage)
    }.toString()

    fun connectPcLosslessServer(
        serverUrl: String,
        pinToken: String,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            val res = losslessClient.testPcLosslessServer(serverUrl, pinToken)
            res.onSuccess { ping ->
                updateSettings {
                    it.copy(
                        extended = it.extended.copy(
                            pcLosslessEnabled = true,
                            pcLosslessUrl = ping.serverUrl,
                            pcLosslessToken = pinToken.trim(),
                            pcLosslessServerName = ping.serverName,
                            losslessAudioEnabled = true
                        )
                    )
                }
                onResult(true, "Connected to ${ping.serverName} (${ping.losslessTracks} FLAC / ${ping.totalTracks} tracks)")
            }.onFailure { err ->
                onResult(false, err.message ?: "Could not connect to Audra PC")
            }
        }
    }

    fun disconnectPcLosslessServer() {
        updateSettings {
            it.copy(
                extended = it.extended.copy(
                    pcLosslessEnabled = false,
                    pcLosslessToken = "",
                    pcLosslessServerName = ""
                )
            )
        }
        _uiState.update { it.copy(snackbarMessage = "Disconnected Audra PC Lossless Server") }
    }

    fun signInJellyfinAccount(
        serverUrl: String,
        username: String,
        password: String,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            val res = losslessClient.authenticateJellyfin(serverUrl, username, password)
            res.onSuccess { auth ->
                // Stores ONLY the minted AccessToken — password is discarded immediately!
                updateSettings {
                    it.copy(
                        extended = it.extended.copy(
                            jellyfinEnabled = true,
                            jellyfinServerUrl = auth.serverUrl,
                            jellyfinUserId = auth.userId,
                            jellyfinUserName = auth.userName,
                            jellyfinAccessToken = auth.accessToken,
                            losslessAudioEnabled = true
                        )
                    )
                }
                onResult(true, "Connected Jellyfin as ${auth.userName} (token stored, password discarded)")
            }.onFailure { err ->
                onResult(false, err.message ?: "Jellyfin sign-in failed")
            }
        }
    }

    fun signOutJellyfinAccount() {
        updateSettings {
            it.copy(
                extended = it.extended.copy(
                    jellyfinEnabled = false,
                    jellyfinUserId = "",
                    jellyfinUserName = "",
                    jellyfinAccessToken = ""
                )
            )
        }
        _uiState.update { it.copy(snackbarMessage = "Signed out of Jellyfin") }
    }

    fun startTidalOAuthSignIn(clientId: String) {
        val cleanId = clientId.trim()
        updateSettings { it.copy(extended = it.extended.copy(tidalClientId = cleanId)) }
        val res = tidalOAuth.launchBrowserSignIn(appContext, cleanId)
        res.onFailure { err ->
            _uiState.update { it.copy(snackbarMessage = err.message ?: "Could not open TIDAL sign-in") }
        }
    }

    private fun handleTidalOAuthCallback(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(snackbarMessage = "Finishing TIDAL sign-in…") }
            val fallbackId = _uiState.value.settings.extended.tidalClientId
            val res = tidalOAuth.exchangeCallbackUri(uri, fallbackId)
            res.onSuccess { tokens ->
                updateSettings {
                    it.copy(
                        extended = it.extended.copy(
                            tidalAccessToken = tokens.accessToken,
                            tidalRefreshToken = tokens.refreshToken,
                            tidalUserName = tokens.displayName,
                            losslessAudioEnabled = true
                        )
                    )
                }
                _uiState.update { it.copy(snackbarMessage = "Connected TIDAL account as ${tokens.displayName}!") }
            }.onFailure { err ->
                _uiState.update { it.copy(snackbarMessage = err.message ?: "TIDAL sign-in failed") }
            }
        }
    }

    fun signOutTidalAccount() {
        updateSettings {
            it.copy(
                extended = it.extended.copy(
                    tidalAccessToken = "",
                    tidalRefreshToken = "",
                    tidalUserName = ""
                )
            )
        }
        _uiState.update { it.copy(snackbarMessage = "Disconnected TIDAL account") }
    }

    fun disconnectSubsonicServer() {
        updateSettings {
            it.copy(
                extended = it.extended.copy(
                    subsonicEnabled = false,
                    subsonicPassword = ""
                )
            )
        }
        _uiState.update { it.copy(snackbarMessage = "Disconnected Navidrome / OpenSubsonic") }
    }

    fun testSubsonicLosslessServer(
        serverUrl: String,
        username: String,
        password: String,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            val res = losslessClient.testSubsonicConnection(serverUrl, username, password)
            res.onSuccess { info ->
                updateSettings {
                    it.copy(
                        extended = it.extended.copy(
                            subsonicEnabled = true,
                            subsonicServerUrl = serverUrl.trim(),
                            subsonicUsername = username.trim(),
                            subsonicPassword = password,
                            losslessAudioEnabled = true
                        )
                    )
                }
                onResult(true, "Connected to $info (Lossless FLAC active)")
            }.onFailure { err ->
                onResult(false, err.message ?: "Connection failed")
            }
        }
    }

    fun playLosslessFlacRadio(channelIndex: Int = 0) {
        viewModelScope.launch {
            _uiState.update { it.copy(snackbarMessage = "Connecting to 16-bit / 44.1 kHz FLAC stream…") }
            val radioTrack = losslessClient.buildRadioParadiseTrack(channelIndex)
            playTrack(radioTrack, listOf(radioTrack), sourceLabel = "Lossless FLAC Radio")
        }
    }

    private fun startSleepCountdownLoop() {
        sleepTimerJob?.cancel()
        sleepTimerJob = viewModelScope.launch {
            while (true) {
                delay(1_000L)
                val currentRemaining = _uiState.value.sleepTimerRemainingSec ?: break
                val nextRemaining = currentRemaining - 1
                if (nextRemaining <= 0) {
                    controller?.pause()
                    controller?.volume = 1f
                    _uiState.update {
                        it.copy(
                            isPlaying = false,
                            sleepTimerRemainingSec = null,
                            sleepTimerEndOfTrack = false,
                            settings = it.settings.copy(sleepTimerMinutes = null),
                            snackbarMessage = "Sleep timer ended — playback paused"
                        )
                    }
                    break
                } else {
                    if (_uiState.value.settings.extended.fadeOutBeforePausing && nextRemaining in 1..30) {
                        controller?.volume = (nextRemaining / 30f).coerceIn(0.05f, 1f)
                    }
                    _uiState.update { it.copy(sleepTimerRemainingSec = nextRemaining) }
                }
            }
        }
    }

    fun setSleepTimer(minutes: Int?) {
        sleepTimerJob?.cancel()
        controller?.repeatMode = if (_uiState.value.repeatMode == RepeatMode.ONE) {
            Player.REPEAT_MODE_ONE
        } else {
            Player.REPEAT_MODE_OFF
        }
        if (minutes != null && minutes > 0) {
            val totalSec = minutes * 60
            val label = if (minutes == 60) "1 hour" else "$minutes min"
            _uiState.update { state ->
                state.copy(
                    sleepTimerRemainingSec = totalSec,
                    sleepTimerEndOfTrack = false,
                    settings = state.settings.copy(sleepTimerMinutes = minutes),
                    snackbarMessage = "Sleep timer set for $label"
                )
            }
            startSleepCountdownLoop()
        } else {
            _uiState.update { state ->
                state.copy(
                    sleepTimerRemainingSec = null,
                    sleepTimerEndOfTrack = false,
                    settings = state.settings.copy(sleepTimerMinutes = null),
                    snackbarMessage = "Sleep timer turned off"
                )
            }
        }
    }

    fun setSleepTimerEndOfTrack() {
        sleepTimerJob?.cancel()
        controller?.repeatMode = Player.REPEAT_MODE_OFF
        _uiState.update { state ->
            state.copy(
                sleepTimerRemainingSec = null,
                sleepTimerEndOfTrack = true,
                settings = state.settings.copy(sleepTimerMinutes = null),
                snackbarMessage = "Playback will pause after this song"
            )
        }
    }

    fun extendSleepTimer(extraMinutes: Int = 5) {
        val current = _uiState.value.sleepTimerRemainingSec ?: return
        val updated = (current + extraMinutes * 60).coerceAtMost(24 * 3600)
        _uiState.update { state ->
            state.copy(
                sleepTimerRemainingSec = updated,
                settings = state.settings.copy(sleepTimerMinutes = null),
                snackbarMessage = "Added +$extraMinutes min to sleep timer"
            )
        }
        if (sleepTimerJob?.isActive != true) {
            startSleepCountdownLoop()
        }
    }

    fun dismissSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    private fun activeStreamingMaxBitrateKbps(): Int {
        val st = _uiState.value
        val preset = if (st.networkStatus.isOnCellular && !st.networkStatus.isOnWifi) {
            st.settings.cellularStreamingQuality
        } else {
            st.settings.wifiStreamingQuality
        }
        return preset.maxBitrateKbps
    }

    // ─── In-App Self-Updater (GitHub Releases + PackageInstaller Session) ─────

    private fun observeAppUpdateInstallEvents() {
        viewModelScope.launch {
            AppUpdateInstallBus.events.collect { event ->
                when (event) {
                    AppUpdateInstallEvent.ConfirmationLaunched -> {
                        installResumeSafeguardJob?.cancel()
                    }

                    AppUpdateInstallEvent.Succeeded -> {
                        installResumeSafeguardJob?.cancel()
                        waitingForInstallPermission = false
                        _uiState.update { st ->
                            st.copy(
                                appUpdate = AppUpdateState(status = AppUpdateStatus.IDLE),
                                snackbarMessage = "Audra updated successfully"
                            )
                        }
                    }

                    AppUpdateInstallEvent.Cancelled -> {
                        installResumeSafeguardJob?.cancel()
                        waitingForInstallPermission = false
                        _uiState.update { st ->
                            val upd = st.appUpdate
                            if (upd.info == null) return@update st
                            st.copy(
                                appUpdate = upd.copy(
                                    status = AppUpdateStatus.READY_TO_INSTALL,
                                    isDialogVisible = true,
                                    isMinimized = false,
                                    errorMessage = null
                                ),
                                snackbarMessage = "Update cancelled — tap Install now whenever you're ready"
                            )
                        }
                    }

                    is AppUpdateInstallEvent.Failed -> {
                        installResumeSafeguardJob?.cancel()
                        waitingForInstallPermission = false
                        _uiState.update { st ->
                            val upd = st.appUpdate
                            st.copy(
                                appUpdate = upd.copy(
                                    status = AppUpdateStatus.ERROR,
                                    isDialogVisible = true,
                                    isMinimized = false,
                                    downloadedApkPath = if (event.shouldRedownload) null else upd.downloadedApkPath,
                                    errorMessage = event.message,
                                    isSignatureConflict = event.isSignatureConflict,
                                    shouldRedownload = event.shouldRedownload
                                )
                            )
                        }
                    }

                    AppUpdateInstallEvent.AppResumed -> {
                        val upd = _uiState.value.appUpdate
                        val targetVersion = upd.info?.latestVersion

                        // If the installed app already matches or exceeds the target version, clear all prompts & cache
                        if (targetVersion != null && !appUpdateManager.isUpdateStillNeeded(targetVersion)) {
                            installResumeSafeguardJob?.cancel()
                            waitingForInstallPermission = false
                            appUpdateManager.clearCachedUpdates()
                            _uiState.update { st ->
                                st.copy(appUpdate = AppUpdateState(status = AppUpdateStatus.IDLE))
                            }
                            return@collect
                        }

                        // Seamlessly continue install as soon as the user returns after granting permission
                        if (waitingForInstallPermission && appUpdateManager.canRequestPackageInstalls()) {
                            waitingForInstallPermission = false
                            installDownloadedUpdate()
                            return@collect
                        }

                        // Safeguard for OEMs that drop STATUS_FAILURE_ABORTED when user presses Back on the install prompt
                        if (upd.status == AppUpdateStatus.INSTALLING) {
                            installResumeSafeguardJob?.cancel()
                            installResumeSafeguardJob = viewModelScope.launch {
                                delay(1_600L)
                                val latestUpd = _uiState.value.appUpdate
                                if (latestUpd.status != AppUpdateStatus.INSTALLING) return@launch
                                val ver = latestUpd.info?.latestVersion
                                if (ver != null && !appUpdateManager.isUpdateStillNeeded(ver)) {
                                    appUpdateManager.clearCachedUpdates()
                                    _uiState.update { st ->
                                        st.copy(appUpdate = AppUpdateState(status = AppUpdateStatus.IDLE))
                                    }
                                } else {
                                    _uiState.update { st ->
                                        st.copy(
                                            appUpdate = st.appUpdate.copy(
                                                status = AppUpdateStatus.READY_TO_INSTALL,
                                                isDialogVisible = true,
                                                isMinimized = false,
                                                errorMessage = null
                                            ),
                                            snackbarMessage = "Install wasn't completed — tap Install now to try again"
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    fun checkForAppUpdate(userInitiated: Boolean = false) {
        val currentState = _uiState.value.appUpdate
        if (!userInitiated && _uiState.value.settings.localOnlyMode) return

        // If a previously held update state is already satisfied by the installed app, clear it immediately
        val heldTarget = currentState.info?.latestVersion
        if (heldTarget != null && !appUpdateManager.isUpdateStillNeeded(heldTarget)) {
            appUpdateManager.clearCachedUpdates()
            _uiState.update { it.copy(appUpdate = AppUpdateState(status = AppUpdateStatus.IDLE)) }
        }

        val freshState = _uiState.value.appUpdate
        // If already downloading / verifying / installing, surface the dialog on manual tap without disrupting work
        if (freshState.status == AppUpdateStatus.DOWNLOADING ||
            freshState.status == AppUpdateStatus.VERIFYING ||
            freshState.status == AppUpdateStatus.INSTALLING
        ) {
            if (userInitiated) {
                _uiState.update {
                    it.copy(appUpdate = it.appUpdate.copy(isDialogVisible = true, isMinimized = false))
                }
            }
            return
        }
        if (freshState.status == AppUpdateStatus.READY_TO_INSTALL && freshState.info != null) {
            val cachedPath = freshState.downloadedApkPath
            val stillValid = !cachedPath.isNullOrBlank() &&
                File(cachedPath).exists() &&
                appUpdateManager.isUpdateStillNeeded(freshState.info.latestVersion)
            if (stillValid) {
                if (userInitiated) {
                    _uiState.update {
                        it.copy(appUpdate = it.appUpdate.copy(isDialogVisible = true, isMinimized = false))
                    }
                }
                return
            }
        }
        if (freshState.status == AppUpdateStatus.CHECKING) return

        viewModelScope.launch {
            if (userInitiated) {
                _uiState.update {
                    it.copy(
                        appUpdate = it.appUpdate.copy(
                            status = AppUpdateStatus.CHECKING,
                            errorMessage = null,
                            isSignatureConflict = false,
                            shouldRedownload = false
                        )
                    )
                }
            }

            val latest = appUpdateManager.checkForUpdate()
            if (latest == null) {
                val installedVer = appUpdateManager.getInstalledVersionName()
                _uiState.update { st ->
                    st.copy(
                        appUpdate = AppUpdateState(status = AppUpdateStatus.IDLE),
                        snackbarMessage = if (userInitiated) {
                            "You're on the latest version (v$installedVer)"
                        } else st.snackbarMessage
                    )
                }
                return@launch
            }

            val cachedApk = appUpdateManager.getCachedApkFile(latest)
            val shouldShowDialog = userInitiated || latest.tagName != dismissedUpdateTag
            _uiState.update { st ->
                val prev = st.appUpdate
                st.copy(
                    appUpdate = AppUpdateState(
                        status = if (cachedApk != null) AppUpdateStatus.READY_TO_INSTALL else AppUpdateStatus.AVAILABLE,
                        info = latest,
                        isDialogVisible = shouldShowDialog,
                        isMinimized = if (shouldShowDialog) false else prev.isMinimized,
                        downloadedBytes = cachedApk?.length() ?: 0L,
                        totalBytes = latest.apkSizeBytes,
                        progress = if (cachedApk != null) 1f else 0f,
                        downloadedApkPath = cachedApk?.absolutePath,
                        errorMessage = null,
                        isSignatureConflict = false,
                        shouldRedownload = false
                    )
                )
            }
        }
    }

    fun retryAppUpdate() {
        val upd = _uiState.value.appUpdate
        val cachedPath = upd.downloadedApkPath
        if (!upd.shouldRedownload && !cachedPath.isNullOrBlank() && File(cachedPath).exists()) {
            installDownloadedUpdate()
        } else {
            appUpdateManager.clearCachedUpdates()
            startAppUpdateDownload()
        }
    }

    fun startAppUpdateDownload() {
        val info = _uiState.value.appUpdate.info ?: return
        if (!appUpdateManager.isUpdateStillNeeded(info.latestVersion)) {
            appUpdateManager.clearCachedUpdates()
            _uiState.update {
                it.copy(
                    appUpdate = AppUpdateState(status = AppUpdateStatus.IDLE),
                    snackbarMessage = "You're already on v${appUpdateManager.getInstalledVersionName()}"
                )
            }
            return
        }
        if (_uiState.value.appUpdate.status == AppUpdateStatus.DOWNLOADING ||
            _uiState.value.appUpdate.status == AppUpdateStatus.VERIFYING ||
            _uiState.value.appUpdate.status == AppUpdateStatus.INSTALLING
        ) return

        updateDownloadJob?.cancel()
        _uiState.update { st ->
            st.copy(
                appUpdate = st.appUpdate.copy(
                    status = AppUpdateStatus.DOWNLOADING,
                    downloadedBytes = 0L,
                    totalBytes = info.apkSizeBytes,
                    progress = 0f,
                    errorMessage = null,
                    isSignatureConflict = false,
                    shouldRedownload = false
                )
            )
        }

        updateDownloadJob = viewModelScope.launch {
            try {
                val apkFile = appUpdateManager.downloadUpdateApk(
                    info = info,
                    onProgress = { downloaded, total, fraction ->
                        _uiState.update { st ->
                            st.copy(
                                appUpdate = st.appUpdate.copy(
                                    status = AppUpdateStatus.DOWNLOADING,
                                    downloadedBytes = downloaded,
                                    totalBytes = total,
                                    progress = fraction
                                )
                            )
                        }
                    },
                    onVerifying = {
                        _uiState.update { st ->
                            st.copy(
                                appUpdate = st.appUpdate.copy(
                                    status = AppUpdateStatus.VERIFYING,
                                    progress = 1f
                                )
                            )
                        }
                    }
                )

                val wasMinimized = _uiState.value.appUpdate.let { it.isMinimized || !it.isDialogVisible }
                _uiState.update { st ->
                    st.copy(
                        appUpdate = st.appUpdate.copy(
                            status = AppUpdateStatus.READY_TO_INSTALL,
                            downloadedBytes = apkFile.length(),
                            totalBytes = apkFile.length(),
                            progress = 1f,
                            downloadedApkPath = apkFile.absolutePath,
                            errorMessage = null,
                            isSignatureConflict = false,
                            shouldRedownload = false
                        ),
                        snackbarMessage = if (wasMinimized) {
                            "Audra v${info.latestVersion} is ready — tap the pill to install"
                        } else st.snackbarMessage
                    )
                }

                // If user kept the update popup open, launch Android's installer right away
                if (!wasMinimized) {
                    installDownloadedUpdate()
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                val friendlyError = e.message?.takeIf { it.isNotBlank() }
                    ?: "Download interrupted. Check your connection and try again."
                _uiState.update { st ->
                    st.copy(
                        appUpdate = st.appUpdate.copy(
                            status = AppUpdateStatus.ERROR,
                            errorMessage = friendlyError,
                            isSignatureConflict = false,
                            shouldRedownload = true
                        )
                    )
                }
            }
        }
    }

    fun minimizeAppUpdate() {
        _uiState.update { st ->
            st.copy(
                appUpdate = st.appUpdate.copy(
                    isDialogVisible = false,
                    isMinimized = true
                )
            )
        }
    }

    fun expandOrInstallAppUpdate() {
        val upd = _uiState.value.appUpdate
        if (upd.status == AppUpdateStatus.READY_TO_INSTALL && !upd.downloadedApkPath.isNullOrBlank()) {
            installDownloadedUpdate()
        } else {
            _uiState.update { st ->
                st.copy(
                    appUpdate = st.appUpdate.copy(
                        isDialogVisible = true,
                        isMinimized = false
                    )
                )
            }
        }
    }

    fun dismissAppUpdateLater() {
        dismissedUpdateTag = _uiState.value.appUpdate.info?.tagName
        _uiState.update { st ->
            st.copy(
                appUpdate = st.appUpdate.copy(
                    isDialogVisible = false,
                    isMinimized = false
                )
            )
        }
    }

    fun cancelAppUpdateDownload() {
        updateDownloadJob?.cancel()
        updateDownloadJob = null
        _uiState.update { st ->
            st.copy(
                appUpdate = st.appUpdate.copy(
                    status = AppUpdateStatus.AVAILABLE,
                    isDialogVisible = false,
                    isMinimized = false,
                    downloadedBytes = 0L,
                    progress = 0f,
                    errorMessage = null,
                    isSignatureConflict = false,
                    shouldRedownload = false
                ),
                snackbarMessage = "Update download cancelled"
            )
        }
    }

    fun installDownloadedUpdate() {
        val currentUpd = _uiState.value.appUpdate
        if (currentUpd.status == AppUpdateStatus.INSTALLING) return

        val path = currentUpd.downloadedApkPath
        if (path.isNullOrBlank() || !File(path).exists()) {
            startAppUpdateDownload()
            return
        }

        updateInstallJob?.cancel()
        installResumeSafeguardJob?.cancel()
        _uiState.update { st ->
            st.copy(
                appUpdate = st.appUpdate.copy(
                    status = AppUpdateStatus.INSTALLING,
                    isDialogVisible = true,
                    isMinimized = false,
                    errorMessage = null,
                    isSignatureConflict = false,
                    shouldRedownload = false
                )
            )
        }

        val expectedVersion = currentUpd.info?.latestVersion
        updateInstallJob = viewModelScope.launch {
            when (val result = appUpdateManager.installApk(File(path), expectedVersion)) {
                InstallLaunchResult.SessionCommitted -> {
                    // Wait for AppUpdateInstallReceiver to surface Android's confirm dialog & real outcome
                }

                InstallLaunchResult.AlreadyUpToDate -> {
                    waitingForInstallPermission = false
                    _uiState.update { st ->
                        st.copy(
                            appUpdate = AppUpdateState(status = AppUpdateStatus.IDLE),
                            snackbarMessage = "You're already on the latest version (v${appUpdateManager.getInstalledVersionName()})"
                        )
                    }
                }

                InstallLaunchResult.NeedsInstallPermission -> {
                    waitingForInstallPermission = true
                    _uiState.update { st ->
                        st.copy(
                            appUpdate = st.appUpdate.copy(
                                status = AppUpdateStatus.READY_TO_INSTALL,
                                isDialogVisible = true,
                                isMinimized = false,
                                errorMessage = null
                            ),
                            snackbarMessage = "Allow 'Install unknown apps' for Audra — install will continue when you return"
                        )
                    }
                }

                is InstallLaunchResult.Failed -> {
                    waitingForInstallPermission = false
                    _uiState.update { st ->
                        st.copy(
                            appUpdate = st.appUpdate.copy(
                                status = AppUpdateStatus.ERROR,
                                downloadedApkPath = if (result.shouldRedownload) null else path,
                                isDialogVisible = true,
                                isMinimized = false,
                                errorMessage = result.reason,
                                isSignatureConflict = result.isSignatureConflict,
                                shouldRedownload = result.shouldRedownload
                            )
                        )
                    }
                }
            }
        }
    }

    private fun Track.toMediaItem(uriString: String, loudnessDb: Float? = null): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .apply {
                artwork.imageUri?.let { setArtworkUri(Uri.parse(it)) }
                if (loudnessDb != null && loudnessDb.isFinite()) {
                    setExtras(
                        Bundle().apply {
                            putFloat(AudraLoudnessAudioProcessor.EXTRA_LOUDNESS_DB, loudnessDb)
                        }
                    )
                }
            }
            .build()

        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(Uri.parse(uriString))
            .setMediaMetadata(metadata)
            .build()
    }

    override fun onCleared() {
        sleepTimerJob?.cancel()
        ytSearchJob?.cancel()
        ytSuggestJob?.cancel()
        lyricsJob?.cancel()
        streamResolveJob?.cancel()
        autoplayJob?.cancel()
        moodCategoryJob?.cancel()
        homeMoodJob?.cancel()
        queuePrefetchJob?.cancel()
        bufferingSlowJob?.cancel()
        resolveSlowJob?.cancel()
        updateDownloadJob?.cancel()
        artistLoadJob?.cancel()
        artistAllSongsJob?.cancel()
        saveQueueJob?.cancel()
        AudraEngineBridge.onSkipNextRequest = null
        AudraEngineBridge.onSkipPreviousRequest = null
        AudraEngineBridge.onToggleShuffleRequest = null
        AudraEngineBridge.onCycleRepeatRequest = null
        listenTogetherClient.leaveRoom()
        audraConnectClient.setListener(null)
        discordRemoteAuth.cancel()
        discordRpc.disconnect()
        networkMonitor.release()
        outputMonitor.release()
        controller?.removeListener(playerListener)
        controller?.release()
        controller = null
        super.onCleared()
    }
}
