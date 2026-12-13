package com.audra.music.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.audra.music.data.model.AudioEngineState
import com.audra.music.data.model.AudioSource
import com.audra.music.data.model.LibraryCategoryTab
import com.audra.music.data.model.LibrarySourceFilter
import com.audra.music.data.model.MusicCollection
import com.audra.music.data.model.OutputRoute
import com.audra.music.data.model.RepeatMode
import com.audra.music.data.model.SettingsState
import com.audra.music.data.model.Track
import com.audra.music.data.repository.SampleCatalog
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AudraUiState(
    val tracks: List<Track> = SampleCatalog.tracks,
    val collections: List<MusicCollection> = SampleCatalog.collections,
    val currentTrack: Track = SampleCatalog.tracks.first(),
    val queue: List<Track> = SampleCatalog.tracks,
    val history: List<Track> = SampleCatalog.tracks.takeLast(3),
    val isPlaying: Boolean = true,
    val positionSec: Int = 48,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.ALL,
    val isNowPlayingExpanded: Boolean = false,
    val showLyricsInPlayer: Boolean = false,
    val librarySourceFilter: LibrarySourceFilter = LibrarySourceFilter.ALL,
    val libraryCategoryTab: LibraryCategoryTab = LibraryCategoryTab.SONGS,
    val searchQuery: String = "",
    val searchFilterSource: LibrarySourceFilter = LibrarySourceFilter.ALL,
    val recentSearches: List<String> = listOf("Kaelen Voss", "FLAC 192kHz", "Solstice Drift", "Nyx Mercer"),
    val audioEngine: AudioEngineState = AudioEngineState(),
    val settings: SettingsState = SettingsState(),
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

class AudraViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(AudraUiState())
    val uiState: StateFlow<AudraUiState> = _uiState.asStateFlow()

    init {
        // Lightweight simulated playback clock for interactive UI preview.
        // Replaced by Media3 ExoPlayer position stream in Phase 2.
        viewModelScope.launch {
            while (true) {
                delay(1000L)
                _uiState.update { state ->
                    if (!state.isPlaying) {
                        state
                    } else {
                        val nextPos = state.positionSec + 1
                        if (nextPos >= state.currentTrack.durationSec) {
                            advanceTrackLocked(state, automatic = true)
                        } else {
                            state.copy(positionSec = nextPos)
                        }
                    }
                }
            }
        }
    }

    fun playTrack(track: Track, newQueue: List<Track>? = null, expandPlayer: Boolean = false) {
        _uiState.update { state ->
            val resolvedTrack = state.tracks.find { it.id == track.id } ?: track
            val updatedHistory = if (state.currentTrack.id != resolvedTrack.id) {
                (listOf(state.currentTrack) + state.history).distinctBy { it.id }.take(12)
            } else state.history
            state.copy(
                currentTrack = resolvedTrack,
                queue = newQueue ?: state.queue,
                history = updatedHistory,
                isPlaying = true,
                positionSec = 0,
                isNowPlayingExpanded = if (expandPlayer) true else state.isNowPlayingExpanded
            )
        }
    }

    fun playCollection(collection: MusicCollection, shuffle: Boolean = false) {
        val state = _uiState.value
        val collectionTracks = collection.trackIds.mapNotNull { id -> state.tracks.find { it.id == id } }
        if (collectionTracks.isEmpty()) return
        val ordered = if (shuffle) collectionTracks.shuffled() else collectionTracks
        _uiState.update {
            it.copy(
                currentTrack = ordered.first(),
                queue = ordered,
                shuffleEnabled = shuffle,
                isPlaying = true,
                positionSec = 0
            )
        }
    }

    fun togglePlayPause() {
        _uiState.update { it.copy(isPlaying = !it.isPlaying) }
    }

    fun seekTo(fraction: Float) {
        _uiState.update { state ->
            val target = (fraction.coerceIn(0f, 1f) * state.currentTrack.durationSec).toInt()
            state.copy(positionSec = target)
        }
    }

    fun seekToSeconds(seconds: Int) {
        _uiState.update { state ->
            state.copy(
                positionSec = seconds.coerceIn(0, state.currentTrack.durationSec),
                isPlaying = true
            )
        }
    }

    fun skipNext() {
        _uiState.update { state -> advanceTrackLocked(state, automatic = false) }
    }

    fun skipPrevious() {
        _uiState.update { state ->
            if (state.positionSec > 4) {
                state.copy(positionSec = 0)
            } else {
                val idx = state.queue.indexOfFirst { it.id == state.currentTrack.id }
                val prevIdx = if (idx <= 0) state.queue.lastIndex else idx - 1
                val prevTrack = state.queue.getOrNull(prevIdx) ?: state.currentTrack
                state.copy(currentTrack = prevTrack, positionSec = 0, isPlaying = true)
            }
        }
    }

    private fun advanceTrackLocked(state: AudraUiState, automatic: Boolean): AudraUiState {
        if (automatic && state.repeatMode == RepeatMode.ONE) {
            return state.copy(positionSec = 0, isPlaying = true)
        }
        val queue = state.queue
        if (queue.isEmpty()) return state.copy(positionSec = 0, isPlaying = false)
        val idx = queue.indexOfFirst { it.id == state.currentTrack.id }
        val nextTrack = when {
            state.shuffleEnabled && queue.size > 1 -> queue.filter { it.id != state.currentTrack.id }.random()
            idx in 0 until queue.lastIndex -> queue[idx + 1]
            state.repeatMode == RepeatMode.ALL || !automatic -> queue.first()
            else -> return state.copy(positionSec = state.currentTrack.durationSec, isPlaying = false)
        }
        val updatedHistory = (listOf(state.currentTrack) + state.history).distinctBy { it.id }.take(12)
        return state.copy(
            currentTrack = nextTrack,
            history = updatedHistory,
            positionSec = 0,
            isPlaying = true
        )
    }

    fun toggleShuffle() {
        _uiState.update { it.copy(shuffleEnabled = !it.shuffleEnabled) }
    }

    fun cycleRepeatMode() {
        _uiState.update { state ->
            val next = when (state.repeatMode) {
                RepeatMode.OFF -> RepeatMode.ALL
                RepeatMode.ALL -> RepeatMode.ONE
                RepeatMode.ONE -> RepeatMode.OFF
            }
            state.copy(repeatMode = next)
        }
    }

    fun toggleFavorite(trackId: String) {
        _uiState.update { state ->
            val updatedTracks = state.tracks.map {
                if (it.id == trackId) it.copy(isFavorite = !it.isFavorite) else it
            }
            val updatedQueue = state.queue.map {
                if (it.id == trackId) it.copy(isFavorite = !it.isFavorite) else it
            }
            val updatedCurrent = if (state.currentTrack.id == trackId) {
                state.currentTrack.copy(isFavorite = !state.currentTrack.isFavorite)
            } else state.currentTrack
            state.copy(
                tracks = updatedTracks,
                queue = updatedQueue,
                currentTrack = updatedCurrent
            )
        }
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
                snackbarMessage = if (newDownloaded) "Cached \"${target.title}\" for offline playback"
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
        _uiState.update { state ->
            if (trackId == state.currentTrack.id) return@update state
            state.copy(queue = state.queue.filterNot { it.id == trackId })
        }
    }

    fun addToQueueNext(track: Track) {
        _uiState.update { state ->
            val currentIdx = state.queue.indexOfFirst { it.id == state.currentTrack.id }.coerceAtLeast(0)
            val mutable = state.queue.filterNot { it.id == track.id }.toMutableList()
            val insertAt = (currentIdx + 1).coerceAtMost(mutable.size)
            mutable.add(insertAt, track)
            state.copy(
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

    // Audiophile Engine & EQ Controls
    fun toggleBitPerfect(enabled: Boolean) {
        _uiState.update { state ->
            state.copy(
                audioEngine = state.audioEngine.copy(
                    bitPerfectEnabled = enabled,
                    eqEnabled = if (enabled) false else state.audioEngine.eqEnabled
                )
            )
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
    }

    fun updatePreamp(db: Float) {
        _uiState.update { state ->
            state.copy(audioEngine = state.audioEngine.copy(preampDb = db.coerceIn(-12f, 6f)))
        }
    }

    fun togglePeakLimiter(enabled: Boolean) {
        _uiState.update { it.copy(audioEngine = it.audioEngine.copy(peakLimiterEnabled = enabled)) }
    }

    fun toggleLoudnessNormalization(enabled: Boolean) {
        _uiState.update { it.copy(audioEngine = it.audioEngine.copy(loudnessNormalization = enabled)) }
    }

    fun toggleGapless(enabled: Boolean) {
        _uiState.update { it.copy(audioEngine = it.audioEngine.copy(gaplessPlayback = enabled)) }
    }

    fun toggleAutomix(enabled: Boolean) {
        _uiState.update { it.copy(audioEngine = it.audioEngine.copy(automixEnabled = enabled)) }
    }

    fun setCrossfadeSeconds(seconds: Int) {
        _uiState.update { it.copy(audioEngine = it.audioEngine.copy(crossfadeSeconds = seconds.coerceIn(0, 12))) }
    }

    fun selectOutputRoute(route: OutputRoute) {
        _uiState.update { state ->
            state.copy(
                audioEngine = state.audioEngine.copy(
                    outputRoute = route,
                    bitPerfectEnabled = route.supportsBitPerfect && state.audioEngine.bitPerfectEnabled
                )
            )
        }
    }

    // Settings
    fun updateSettings(transform: (SettingsState) -> SettingsState) {
        _uiState.update { it.copy(settings = transform(it.settings)) }
    }

    fun setSleepTimer(minutes: Int?) {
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
}
