package com.audra.music.ui.state

import android.Manifest
import android.app.Application
import android.content.ComponentName
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.audra.music.data.local.LocalMusicRepository
import com.audra.music.data.model.ArtistItem
import com.audra.music.data.model.AudioEngineState
import com.audra.music.data.model.AudioSource
import com.audra.music.data.model.DetectedAudioDevice
import com.audra.music.data.model.LibraryCategoryTab
import com.audra.music.data.model.LibrarySourceFilter
import com.audra.music.data.model.MusicCollection
import com.audra.music.data.model.RepeatMode
import com.audra.music.data.model.SettingsState
import com.audra.music.data.model.Track
import com.audra.music.data.prefs.AudraPreferences
import com.audra.music.data.repository.SampleCatalog
import com.audra.music.player.ArtworkPaletteExtractor
import com.audra.music.player.AudioOutputMonitor
import com.audra.music.player.AudraEngineBridge
import com.audra.music.player.AudraPlaybackService
import com.audra.music.player.DspConfig
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch

data class AudraUiState(
    val tracks: List<Track> = SampleCatalog.tracks,
    val collections: List<MusicCollection> = SampleCatalog.collections,
    val artists: List<ArtistItem> = SampleCatalog.artists,
    val localFolders: List<Pair<String, Int>> = SampleCatalog.folders,
    val currentTrack: Track = SampleCatalog.tracks.first(),
    val queue: List<Track> = SampleCatalog.tracks,
    val history: List<Track> = emptyList(),
    val isPlaying: Boolean = false,
    val positionSec: Int = 0,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.ALL,
    val isNowPlayingExpanded: Boolean = false,
    val showLyricsInPlayer: Boolean = false,
    val librarySourceFilter: LibrarySourceFilter = LibrarySourceFilter.ALL,
    val libraryCategoryTab: LibraryCategoryTab = LibraryCategoryTab.SONGS,
    val searchQuery: String = "",
    val searchFilterSource: LibrarySourceFilter = LibrarySourceFilter.ALL,
    val recentSearches: List<String> = listOf("FLAC", "Acoustic", "Studio"),
    val audioEngine: AudioEngineState = AudioEngineState(),
    val settings: SettingsState = SettingsState(),
    val hasAudioPermission: Boolean = false,
    val isScanningLocal: Boolean = false,
    val isDeviceLibraryLoaded: Boolean = false,
    val localTrackCount: Int = 0,
    val snackbarMessage: String? = null
) {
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
}

class AudraViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val preferences = AudraPreferences(appContext)
    private val localRepository = LocalMusicRepository(appContext)
    private val outputMonitor = AudioOutputMonitor(appContext)
    private val paletteExtractor = ArtworkPaletteExtractor(appContext)

    private var controller: MediaController? = null
    private var sleepTimerJob: Job? = null
    private var currentFavoriteIds: Set<String> = emptySet()

    private val _uiState = MutableStateFlow(
        AudraUiState(hasAudioPermission = checkAudioPermission())
    )
    val uiState: StateFlow<AudraUiState> = _uiState.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _uiState.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val mediaId = mediaItem?.mediaId ?: return
            _uiState.update { state ->
                val matched = state.queue.find { it.id == mediaId }
                    ?: state.tracks.find { it.id == mediaId }
                    ?: return@update state
                val updatedHistory = if (state.currentTrack.id != matched.id) {
                    (listOf(state.currentTrack) + state.history).distinctBy { it.id }.take(20)
                } else state.history
                state.copy(
                    currentTrack = matched,
                    history = updatedHistory,
                    positionSec = 0
                )
            }
            refreshDynamicPaletteForCurrentTrack()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _uiState.update { it.copy(shuffleEnabled = shuffleModeEnabled) }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            val mapped = when (repeatMode) {
                Player.REPEAT_MODE_ONE -> RepeatMode.ONE
                Player.REPEAT_MODE_ALL -> RepeatMode.ALL
                else -> RepeatMode.OFF
            }
            _uiState.update { it.copy(repeatMode = mapped) }
        }
    }

    init {
        loadPersistedStateAndScan()
        connectMediaController()
        observeOutputDevices()
        observeLiveEngineTelemetry()
        startPositionTicker()
    }

    private fun checkAudioPermission(): Boolean {
        val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        return ContextCompat.checkSelfPermission(appContext, perm) == PackageManager.PERMISSION_GRANTED
    }

    private fun loadPersistedStateAndScan() {
        viewModelScope.launch {
            val saved = preferences.stateFlow.first()
            currentFavoriteIds = saved.favoriteIds

            _uiState.update { state ->
                state.copy(
                    settings = state.settings.copy(
                        amoledPureBlack = saved.amoledPureBlack,
                        dynamicArtworkTheme = saved.dynamicArtworkTheme,
                        showBitrateBadges = saved.showBitrateBadges
                    ),
                    audioEngine = state.audioEngine.copy(
                        bitPerfectEnabled = saved.bitPerfectEnabled,
                        eqEnabled = saved.eqEnabled,
                        peakLimiterEnabled = saved.peakLimiterEnabled,
                        loudnessNormalization = saved.loudnessNormalization,
                        gaplessPlayback = saved.gaplessPlayback,
                        crossfadeSeconds = saved.crossfadeSeconds,
                        preampDb = saved.preampDb,
                        activePreset = saved.activePreset,
                        eqBandsDb = saved.eqBandsDb
                    )
                )
            }

            pushDspToBridge()

            if (checkAudioPermission()) {
                scanLocalLibraryInternal(silent = true)
            }
        }
    }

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
                mc.repeatMode = Player.REPEAT_MODE_ALL

                // Sync if playback was already active in background service
                val activeId = mc.currentMediaItem?.mediaId
                if (activeId != null) {
                    _uiState.update { state ->
                        val found = state.tracks.find { it.id == activeId }
                        state.copy(
                            currentTrack = found ?: state.currentTrack,
                            isPlaying = mc.isPlaying,
                            positionSec = (mc.currentPosition / 1000L).toInt().coerceAtLeast(0)
                        )
                    }
                }
            }
        }
    }

    private fun observeOutputDevices() {
        viewModelScope.launch {
            outputMonitor.devices.collectLatest { devices ->
                val preferred = outputMonitor.preferredDevice(devices)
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
                        val updatedCurrent = state.currentTrack.copy(format = liveFmt)
                        state.copy(currentTrack = updatedCurrent)
                    }
                }
            }
        }
        viewModelScope.launch {
            AudraEngineBridge.liveCodecDetail.collectLatest { detail ->
                _uiState.update { it.copy(audioEngine = it.audioEngine.copy(liveCodecDetail = detail)) }
            }
        }
    }

    private fun startPositionTicker() {
        viewModelScope.launch {
            while (true) {
                delay(350L)
                val mc = controller
                if (mc != null && mc.mediaItemCount > 0) {
                    val posSec = (mc.currentPosition / 1000L).toInt().coerceAtLeast(0)
                    val durSec = (mc.duration / 1000L).toInt()
                    _uiState.update { state ->
                        val fixedCurrent = if (durSec > 0 && state.currentTrack.durationSec != durSec) {
                            state.currentTrack.copy(durationSec = durSec)
                        } else state.currentTrack
                        if (state.positionSec == posSec && state.isPlaying == mc.isPlaying && fixedCurrent == state.currentTrack) {
                            state
                        } else {
                            state.copy(
                                currentTrack = fixedCurrent,
                                positionSec = posSec,
                                isPlaying = mc.isPlaying
                            )
                        }
                    }
                } else {
                    // Fallback simulation only for demo tracks with no real audio URI
                    _uiState.update { state ->
                        if (!state.isPlaying || state.currentTrack.mediaUri != null) {
                            state
                        } else {
                            val nextPos = state.positionSec + 1
                            if (nextPos >= state.currentTrack.durationSec) {
                                state.copy(positionSec = 0)
                            } else {
                                state.copy(positionSec = nextPos)
                            }
                        }
                    }
                }
            }
        }
    }

    fun onAudioPermissionResult(granted: Boolean) {
        _uiState.update { it.copy(hasAudioPermission = granted) }
        if (granted) {
            rescanLocalLibrary()
        } else {
            _uiState.update {
                it.copy(snackbarMessage = "Audio permission denied — showing sample catalog")
            }
        }
    }

    fun rescanLocalLibrary() {
        viewModelScope.launch {
            scanLocalLibraryInternal(silent = false)
        }
    }

    private suspend fun scanLocalLibraryInternal(silent: Boolean) {
        _uiState.update { it.copy(isScanningLocal = true) }
        val result = localRepository.scanDeviceLibrary(currentFavoriteIds)
        if (result.tracks.isNotEmpty()) {
            val ytDemoTracks = SampleCatalog.tracks.filter { it.source != AudioSource.LOCAL }
            val mergedTracks = result.tracks + ytDemoTracks
            val ytCollections = SampleCatalog.collections.filter { it.source != AudioSource.LOCAL }
            val mergedCollections = result.collections + ytCollections

            _uiState.update { state ->
                val currentIsReal = state.currentTrack.mediaUri != null &&
                    result.tracks.any { it.id == state.currentTrack.id }
                val nextCurrent = if (currentIsReal) state.currentTrack else result.tracks.first()
                state.copy(
                    tracks = mergedTracks,
                    collections = mergedCollections,
                    artists = result.artists.ifEmpty { SampleCatalog.artists },
                    localFolders = result.folders,
                    currentTrack = nextCurrent,
                    queue = if (currentIsReal) state.queue else result.tracks,
                    isScanningLocal = false,
                    isDeviceLibraryLoaded = true,
                    localTrackCount = result.tracks.size,
                    settings = state.settings.copy(
                        localScanFolders = result.folders.map { it.first }.take(6).ifEmpty { state.settings.localScanFolders }
                    ),
                    snackbarMessage = if (!silent) "Scanned ${result.tracks.size} local audio tracks" else null
                )
            }
            refreshDynamicPaletteForCurrentTrack()
        } else {
            _uiState.update { state ->
                state.copy(
                    isScanningLocal = false,
                    isDeviceLibraryLoaded = false,
                    localTrackCount = 0,
                    snackbarMessage = if (!silent) "No local audio files found on device yet" else null
                )
            }
        }
    }

    private fun refreshDynamicPaletteForCurrentTrack() {
        val track = _uiState.value.currentTrack
        val artUri = track.artwork.imageUri ?: return
        viewModelScope.launch {
            val extracted = paletteExtractor.extract(artUri) ?: return@launch
            _uiState.update { state ->
                if (state.currentTrack.id != track.id) state
                else state.copy(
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
    }

    fun playTrack(track: Track, newQueue: List<Track>? = null, expandPlayer: Boolean = false) {
        val state = _uiState.value
        val resolvedTrack = state.tracks.find { it.id == track.id } ?: track
        val targetQueue = (newQueue ?: state.queue).ifEmpty { listOf(resolvedTrack) }
        val playableQueue = targetQueue.filter { !it.mediaUri.isNullOrBlank() }

        val updatedHistory = if (state.currentTrack.id != resolvedTrack.id) {
            (listOf(state.currentTrack) + state.history).distinctBy { it.id }.take(20)
        } else state.history

        _uiState.update {
            it.copy(
                currentTrack = resolvedTrack,
                queue = targetQueue,
                history = updatedHistory,
                positionSec = 0,
                isNowPlayingExpanded = if (expandPlayer) true else it.isNowPlayingExpanded
            )
        }
        refreshDynamicPaletteForCurrentTrack()

        val mc = controller
        if (resolvedTrack.mediaUri != null && mc != null) {
            val items = playableQueue.map { it.toMediaItem() }
            val startIdx = playableQueue.indexOfFirst { it.id == resolvedTrack.id }.coerceAtLeast(0)
            mc.setMediaItems(items, startIdx, 0L)
            mc.prepare()
            mc.play()
        } else if (resolvedTrack.mediaUri == null) {
            mc?.pause()
            _uiState.update {
                it.copy(
                    isPlaying = true,
                    snackbarMessage = if (resolvedTrack.source == AudioSource.YOUTUBE_MUSIC)
                        "YouTube Music streaming is coming in Phase 3 — previewing UI"
                    else
                        "Grant storage access in Library to play your device's local audio"
                )
            }
        }
    }

    fun playCollection(collection: MusicCollection, shuffle: Boolean = false) {
        val state = _uiState.value
        val collectionTracks = collection.trackIds.mapNotNull { id -> state.tracks.find { it.id == id } }
        if (collectionTracks.isEmpty()) return
        val ordered = if (shuffle) collectionTracks.shuffled() else collectionTracks
        _uiState.update { it.copy(shuffleEnabled = shuffle) }
        controller?.shuffleModeEnabled = shuffle
        playTrack(ordered.first(), ordered)
    }

    fun togglePlayPause() {
        val state = _uiState.value
        val mc = controller
        if (state.currentTrack.mediaUri != null && mc != null) {
            if (mc.mediaItemCount == 0) {
                playTrack(state.currentTrack, state.queue)
            } else if (mc.isPlaying) {
                mc.pause()
            } else {
                mc.play()
            }
        } else {
            _uiState.update { it.copy(isPlaying = !it.isPlaying) }
        }
    }

    fun seekTo(fraction: Float) {
        val state = _uiState.value
        val targetSec = (fraction.coerceIn(0f, 1f) * state.currentTrack.durationSec).toInt()
        seekToSeconds(targetSec)
    }

    fun seekToSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(0, _uiState.value.currentTrack.durationSec.coerceAtLeast(1))
        val mc = controller
        if (_uiState.value.currentTrack.mediaUri != null && mc != null && mc.mediaItemCount > 0) {
            mc.seekTo(clamped * 1000L)
        }
        _uiState.update { it.copy(positionSec = clamped) }
    }

    fun skipNext() {
        val mc = controller
        if (_uiState.value.currentTrack.mediaUri != null && mc != null && mc.mediaItemCount > 0) {
            if (mc.hasNextMediaItem()) {
                mc.seekToNextMediaItem()
                mc.play()
            } else {
                mc.seekTo(0, 0L)
                mc.play()
            }
            return
        }
        val state = _uiState.value
        val idx = state.queue.indexOfFirst { it.id == state.currentTrack.id }
        val next = state.queue.getOrNull((idx + 1) % state.queue.size.coerceAtLeast(1)) ?: return
        playTrack(next, state.queue)
    }

    fun skipPrevious() {
        val mc = controller
        if (_uiState.value.currentTrack.mediaUri != null && mc != null && mc.mediaItemCount > 0) {
            if (mc.currentPosition > 4000L) {
                mc.seekTo(0L)
            } else if (mc.hasPreviousMediaItem()) {
                mc.seekToPreviousMediaItem()
                mc.play()
            } else {
                mc.seekTo(0L)
            }
            return
        }
        val state = _uiState.value
        if (state.positionSec > 4) {
            _uiState.update { it.copy(positionSec = 0) }
        } else {
            val idx = state.queue.indexOfFirst { it.id == state.currentTrack.id }
            val prevIdx = if (idx <= 0) state.queue.lastIndex else idx - 1
            state.queue.getOrNull(prevIdx)?.let { playTrack(it, state.queue) }
        }
    }

    fun toggleShuffle() {
        val next = !_uiState.value.shuffleEnabled
        controller?.shuffleModeEnabled = next
        _uiState.update { it.copy(shuffleEnabled = next) }
    }

    fun cycleRepeatMode() {
        val next = when (_uiState.value.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        controller?.repeatMode = when (next) {
            RepeatMode.OFF -> Player.REPEAT_MODE_OFF
            RepeatMode.ALL -> Player.REPEAT_MODE_ALL
            RepeatMode.ONE -> Player.REPEAT_MODE_ONE
        }
        _uiState.update { it.copy(repeatMode = next) }
    }

    fun toggleFavorite(trackId: String) {
        val updatedSet = currentFavoriteIds.toMutableSet().apply {
            if (!add(trackId)) remove(trackId)
        }
        currentFavoriteIds = updatedSet

        _uiState.update { state ->
            val updatedTracks = state.tracks.map {
                if (it.id == trackId) it.copy(isFavorite = trackId in updatedSet) else it
            }
            val updatedQueue = state.queue.map {
                if (it.id == trackId) it.copy(isFavorite = trackId in updatedSet) else it
            }
            val updatedCurrent = if (state.currentTrack.id == trackId) {
                state.currentTrack.copy(isFavorite = trackId in updatedSet)
            } else state.currentTrack
            state.copy(
                tracks = updatedTracks,
                queue = updatedQueue,
                currentTrack = updatedCurrent
            )
        }
        viewModelScope.launch { preferences.saveFavorites(updatedSet) }
    }

    fun toggleDownload(trackId: String) {
        _uiState.update { state ->
            val target = state.tracks.find { it.id == trackId } ?: return@update state
            val newDownloaded = !target.isDownloaded
            val updatedTracks = state.tracks.map {
                if (it.id == trackId) {
                    it.copy(
                        isDownloaded = newDownloaded,
                        source = if (it.source == AudioSource.LOCAL) AudioSource.LOCAL
                        else if (newDownloaded) AudioSource.DOWNLOADED else AudioSource.YOUTUBE_MUSIC
                    )
                } else it
            }
            val updatedCurrent = updatedTracks.find { it.id == state.currentTrack.id } ?: state.currentTrack
            state.copy(
                tracks = updatedTracks,
                currentTrack = updatedCurrent,
                snackbarMessage = if (newDownloaded) "Queued \"${target.title}\" for offline cache"
                else "Removed offline cache for \"${target.title}\""
            )
        }
    }

    fun setNowPlayingExpanded(expanded: Boolean) {
        _uiState.update {
            it.copy(
                isNowPlayingExpanded = expanded,
                showLyricsInPlayer = if (!expanded) false else it.showLyricsInPlayer
            )
        }
    }

    fun toggleLyricsView() {
        _uiState.update { it.copy(showLyricsInPlayer = !it.showLyricsInPlayer) }
    }

    fun removeFromQueue(trackId: String) {
        val state = _uiState.value
        if (trackId == state.currentTrack.id) return
        val mc = controller
        if (mc != null && mc.mediaItemCount > 0) {
            for (i in 0 until mc.mediaItemCount) {
                if (mc.getMediaItemAt(i).mediaId == trackId) {
                    mc.removeMediaItem(i)
                    break
                }
            }
        }
        _uiState.update { it.copy(queue = it.queue.filterNot { t -> t.id == trackId }) }
    }

    fun addToQueueNext(track: Track) {
        val state = _uiState.value
        val currentIdx = state.queue.indexOfFirst { it.id == state.currentTrack.id }.coerceAtLeast(0)
        val mutable = state.queue.filterNot { it.id == track.id }.toMutableList()
        val insertAt = (currentIdx + 1).coerceAtMost(mutable.size)
        mutable.add(insertAt, track)

        val mc = controller
        if (track.mediaUri != null && mc != null && mc.mediaItemCount > 0) {
            val nextPlayerIdx = (mc.currentMediaItemIndex + 1).coerceAtMost(mc.mediaItemCount)
            mc.addMediaItem(nextPlayerIdx, track.toMediaItem())
        }

        _uiState.update {
            it.copy(
                queue = mutable,
                snackbarMessage = "Queued \"${track.title}\" to play next"
            )
        }
    }

    // Library & Search filters
    fun setLibrarySourceFilter(filter: LibrarySourceFilter) {
        _uiState.update { it.copy(librarySourceFilter = filter) }
    }

    fun setLibraryCategoryTab(tab: LibraryCategoryTab) {
        _uiState.update { it.copy(libraryCategoryTab = tab) }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun setSearchFilterSource(filter: LibrarySourceFilter) {
        _uiState.update { it.copy(searchFilterSource = filter) }
    }

    fun clearRecentSearches() {
        _uiState.update { it.copy(recentSearches = emptyList()) }
    }

    // Real Audiophile DSP & EQ Controls
    fun toggleBitPerfect(enabled: Boolean) {
        _uiState.update { state ->
            state.copy(
                audioEngine = state.audioEngine.copy(
                    bitPerfectEnabled = enabled,
                    eqEnabled = if (enabled) false else state.audioEngine.eqEnabled
                )
            )
        }
        pushDspToBridge()
        persistEngine()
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
        persistEngine()
    }

    fun toggleGapless(enabled: Boolean) {
        _uiState.update { it.copy(audioEngine = it.audioEngine.copy(gaplessPlayback = enabled)) }
        persistEngine()
    }

    fun toggleAutomix(enabled: Boolean) {
        _uiState.update { it.copy(audioEngine = it.audioEngine.copy(automixEnabled = enabled)) }
    }

    fun setCrossfadeSeconds(seconds: Int) {
        _uiState.update { it.copy(audioEngine = it.audioEngine.copy(crossfadeSeconds = seconds.coerceIn(0, 12))) }
        persistEngine()
    }

    fun selectOutputDevice(device: DetectedAudioDevice) {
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
        val e = _uiState.value.audioEngine
        AudraEngineBridge.updateDspConfig(
            DspConfig(
                bitPerfectEnabled = e.bitPerfectEnabled,
                eqEnabled = e.eqEnabled,
                peakLimiterEnabled = e.peakLimiterEnabled,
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

    // Settings
    fun updateSettings(transform: (SettingsState) -> SettingsState) {
        _uiState.update { it.copy(settings = transform(it.settings)) }
        val s = _uiState.value.settings
        viewModelScope.launch {
            preferences.saveAppearance(
                amoled = s.amoledPureBlack,
                dynamicTheme = s.dynamicArtworkTheme,
                showBadges = s.showBitrateBadges
            )
        }
    }

    fun setSleepTimer(minutes: Int?) {
        sleepTimerJob?.cancel()
        if (minutes != null) {
            sleepTimerJob = viewModelScope.launch {
                delay(minutes * 60_000L)
                controller?.pause()
                _uiState.update {
                    it.copy(
                        isPlaying = false,
                        settings = it.settings.copy(sleepTimerMinutes = null),
                        snackbarMessage = "Sleep timer ended — playback paused"
                    )
                }
            }
        }
        _uiState.update { state ->
            state.copy(
                settings = state.settings.copy(sleepTimerMinutes = minutes),
                snackbarMessage = if (minutes != null) "Sleep timer set for $minutes min" else "Sleep timer turned off"
            )
        }
    }

    fun dismissSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    private fun Track.toMediaItem(): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .apply {
                artwork.imageUri?.let { setArtworkUri(Uri.parse(it)) }
            }
            .build()

        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(Uri.parse(mediaUri!!))
            .setMediaMetadata(metadata)
            .build()
    }

    override fun onCleared() {
        sleepTimerJob?.cancel()
        outputMonitor.release()
        controller?.removeListener(playerListener)
        controller?.release()
        controller = null
        super.onCleared()
    }
}
