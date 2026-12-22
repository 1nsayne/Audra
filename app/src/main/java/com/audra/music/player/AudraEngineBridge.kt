package com.audra.music.player

import android.os.SystemClock
import com.audra.music.data.model.AudioFormatInfo
import com.audra.music.data.model.DetectedAudioDevice
import com.audra.music.data.model.OutputDeviceKind
import com.audra.music.data.model.RepeatMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SpectrumReadout(
    val hasLiveAudio: Boolean = false,
    val bass: Float = 0f,
    val mid: Float = 0f,
    val high: Float = 0f,
    val beatPunch: Float = 0f,
    val rms: Float = 0f
)

private class SpectrumRingSlot {
    @Volatile var playAtMs: Long = 0L
    val bands = FloatArray(AudraSpectrumAudioProcessor.BAND_COUNT)
    @Volatile var bass: Float = 0f
    @Volatile var mid: Float = 0f
    @Volatile var high: Float = 0f
    @Volatile var beatPunch: Float = 0f
    @Volatile var rms: Float = 0f
}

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

    private val _activeOutputDevice = MutableStateFlow<DetectedAudioDevice?>(null)
    val activeOutputDevice: StateFlow<DetectedAudioDevice?> = _activeOutputDevice.asStateFlow()

    private val _liveMixerSummary = MutableStateFlow<String?>(null)
    val liveMixerSummary: StateFlow<String?> = _liveMixerSummary.asStateFlow()

    @Volatile var visualizerLatencyMs: Long = 115L
        private set

    private val _shuffleEnabled = MutableStateFlow(false)
    val shuffleEnabled: StateFlow<Boolean> = _shuffleEnabled.asStateFlow()

    private val _repeatMode = MutableStateFlow(RepeatMode.OFF)
    val repeatMode: StateFlow<RepeatMode> = _repeatMode.asStateFlow()

    // Lock-free preallocated ring buffer for latency-compensated real-time FFT spectrum frames
    private const val SPECTRUM_RING_CAPACITY = 24
    private val spectrumRing = Array(SPECTRUM_RING_CAPACITY) { SpectrumRingSlot() }
    private val spectrumLock = Any()
    private var spectrumWriteIndex = 0
    @Volatile private var lastSpectrumPublishMs = 0L

    internal fun publishSpectrumFrame(
        playAtMs: Long,
        bands: FloatArray,
        bass: Float,
        mid: Float,
        high: Float,
        beatPunch: Float,
        rms: Float
    ) {
        val now = SystemClock.elapsedRealtime()
        synchronized(spectrumLock) {
            val slot = spectrumRing[spectrumWriteIndex]
            slot.playAtMs = playAtMs
            val count = minOf(bands.size, slot.bands.size)
            System.arraycopy(bands, 0, slot.bands, 0, count)
            slot.bass = bass
            slot.mid = mid
            slot.high = high
            slot.beatPunch = beatPunch
            slot.rms = rms
            spectrumWriteIndex = (spectrumWriteIndex + 1) % SPECTRUM_RING_CAPACITY
            lastSpectrumPublishMs = now
        }
    }

    internal fun clearSpectrum() {
        synchronized(spectrumLock) {
            for (slot in spectrumRing) {
                slot.playAtMs = 0L
                slot.bands.fill(0f)
                slot.bass = 0f
                slot.mid = 0f
                slot.high = 0f
                slot.beatPunch = 0f
                slot.rms = 0f
            }
            lastSpectrumPublishMs = 0L
        }
    }

    /**
     * Reads the latency-aligned live spectrum frame closest to [nowMs] into [outBands]
     * with zero array allocations per UI frame.
     */
    fun readSpectrumAt(nowMs: Long, outBands: FloatArray): SpectrumReadout {
        val lastPub = lastSpectrumPublishMs
        if (lastPub == 0L || (nowMs - lastPub) > 750L) {
            return SpectrumReadout(hasLiveAudio = false)
        }
        synchronized(spectrumLock) {
            var bestDueSlot: SpectrumRingSlot? = null
            var bestDueTime = Long.MIN_VALUE
            var earliestFutureSlot: SpectrumRingSlot? = null
            var earliestFutureTime = Long.MAX_VALUE

            for (slot in spectrumRing) {
                val t = slot.playAtMs
                if (t <= 0L) continue
                if (t <= nowMs && t > bestDueTime) {
                    bestDueTime = t
                    bestDueSlot = slot
                } else if (t > nowMs && t < earliestFutureTime) {
                    earliestFutureTime = t
                    earliestFutureSlot = slot
                }
            }

            val chosen = bestDueSlot ?: earliestFutureSlot ?: return SpectrumReadout(hasLiveAudio = false)
            val count = minOf(outBands.size, chosen.bands.size)
            System.arraycopy(chosen.bands, 0, outBands, 0, count)
            return SpectrumReadout(
                hasLiveAudio = true,
                bass = chosen.bass,
                mid = chosen.mid,
                high = chosen.high,
                beatPunch = chosen.beatPunch,
                rms = chosen.rms
            )
        }
    }

    @Volatile
    var onSkipNextRequest: (() -> Unit)? = null

    @Volatile
    var onSkipPreviousRequest: (() -> Unit)? = null

    @Volatile
    var onToggleShuffleRequest: (() -> Unit)? = null

    @Volatile
    var onCycleRepeatRequest: (() -> Unit)? = null

    @Volatile
    var onLateLoudnessDb: ((Float) -> Unit)? = null

    fun deliverLateLoudnessDb(loudnessDb: Float) {
        if (loudnessDb.isFinite()) {
            onLateLoudnessDb?.invoke(loudnessDb)
        }
    }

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

    fun updateActiveOutputDevice(device: DetectedAudioDevice) {
        _activeOutputDevice.value = device
        visualizerLatencyMs = when {
            device.kind == OutputDeviceKind.BLUETOOTH && device.isLowLatency -> 145L
            device.kind == OutputDeviceKind.BLUETOOTH && device.isHiResWireless -> 205L
            device.kind == OutputDeviceKind.BLUETOOTH -> 245L
            device.kind == OutputDeviceKind.USB_DAC -> 95L
            else -> 115L
        }
    }

    internal fun setLiveMixerSummary(summary: String?) {
        _liveMixerSummary.value = summary
    }
}
