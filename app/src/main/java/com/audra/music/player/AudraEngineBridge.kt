package com.audra.music.player

import com.audra.music.data.model.AudioFormatInfo
import com.audra.music.data.model.RepeatMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * In-process bridge sharing live DSP configuration and real decoded Media3 format
 * telemetry between [AudraPlaybackService] and [com.audra.music.ui.state.AudraViewModel].
 */
object AudraEngineBridge {

    private val _dspConfig = MutableStateFlow(DspConfig())
    val dspConfig: StateFlow<DspConfig> = _dspConfig.asStateFlow()

    private val _dspAttached = MutableStateFlow(false)
    val dspAttached: StateFlow<Boolean> = _dspAttached.asStateFlow()

    private val _liveFormat = MutableStateFlow<AudioFormatInfo?>(null)
    val liveFormat: StateFlow<AudioFormatInfo?> = _liveFormat.asStateFlow()

    private val _liveCodecDetail = MutableStateFlow<String?>(null)
    val liveCodecDetail: StateFlow<String?> = _liveCodecDetail.asStateFlow()

    private val _shuffleEnabled = MutableStateFlow(false)
    val shuffleEnabled: StateFlow<Boolean> = _shuffleEnabled.asStateFlow()

    private val _repeatMode = MutableStateFlow(RepeatMode.OFF)
    val repeatMode: StateFlow<RepeatMode> = _repeatMode.asStateFlow()

    @Volatile
    var onSkipNextRequest: (() -> Unit)? = null

    @Volatile
    var onSkipPreviousRequest: (() -> Unit)? = null

    @Volatile
    var onToggleShuffleRequest: (() -> Unit)? = null

    @Volatile
    var onCycleRepeatRequest: (() -> Unit)? = null

    fun requestSkipNext() {
        onSkipNextRequest?.invoke()
    }

    fun requestSkipPrevious() {
        onSkipPreviousRequest?.invoke()
    }

    fun requestToggleShuffle(): Boolean {
        val handler = onToggleShuffleRequest
        return if (handler != null) {
            handler.invoke()
            true
        } else false
    }

    fun requestCycleRepeat(): Boolean {
        val handler = onCycleRepeatRequest
        return if (handler != null) {
            handler.invoke()
            true
        } else false
    }

    fun updatePlaybackModes(shuffle: Boolean, repeat: RepeatMode) {
        _shuffleEnabled.value = shuffle
        _repeatMode.value = repeat
    }

    fun updateDspConfig(config: DspConfig) {
        _dspConfig.value = config
    }

    internal fun setDspAttached(attached: Boolean) {
        _dspAttached.value = attached
    }

    internal fun setLiveFormat(format: AudioFormatInfo?, detail: String?) {
        _liveFormat.value = format
        _liveCodecDetail.value = detail
    }
}
