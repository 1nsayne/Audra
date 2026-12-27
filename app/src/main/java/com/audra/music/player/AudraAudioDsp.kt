package com.audra.music.player

import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import android.os.Build

/**
 * Real hardware audio DSP attached to ExoPlayer's audioSessionId.
 * - API 28+: Uses Android [DynamicsProcessing] with a true 10-band EQ (31Hz..16kHz),
 *   Input Preamp Gain, and Peak Limiter (anti-clipping).
 * - API 26-27: Falls back gracefully to Android [Equalizer].
 * - Automatically bypasses DSP when Bit-Perfect mode is enabled.
 */
class AudraAudioDsp {

    private val cutoffFrequenciesHz = floatArrayOf(
        45f, 90f, 180f, 360f, 720f, 1450f, 2900f, 5800f, 11600f, 20000f
    )

    private var currentSessionId: Int = -1
    private var dynamicsProcessing: DynamicsProcessing? = null
    private var legacyEqualizer: Equalizer? = null
    private var spatialVirtualizer: Virtualizer? = null

    val isAttached: Boolean
        get() = dynamicsProcessing != null || legacyEqualizer != null

    fun attachToSession(sessionId: Int, config: DspConfig) {
        if (sessionId <= 0) return
        if (sessionId == currentSessionId && isAttached) {
            applyConfig(config)
            return
        }
        release()
        currentSessionId = sessionId

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                val cfg = DynamicsProcessing.Config.Builder(
                    DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                    2,
                    true,  // preEqInUse
                    10,    // 10-band Pre-EQ
                    false, // mbcInUse
                    0,
                    false, // postEqInUse
                    0,
                    true   // limiterInUse
                ).build()

                val dp = DynamicsProcessing(0, sessionId, cfg)
                for (i in 0 until 10) {
                    val band = DynamicsProcessing.EqBand(true, cutoffFrequenciesHz[i], 0f)
                    dp.setPreEqBandAllChannelsTo(i, band)
                }
                dynamicsProcessing = dp
            }
        }

        if (dynamicsProcessing == null) {
            runCatching {
                legacyEqualizer = Equalizer(0, sessionId)
            }
        }

        @Suppress("DEPRECATION")
        runCatching {
            spatialVirtualizer = Virtualizer(0, sessionId)
        }

        applyConfig(config)
    }

    @Suppress("DEPRECATION")
    private fun applySpatialVirtualizer(config: DspConfig) {
        val virt = spatialVirtualizer ?: return
        runCatching {
            val active = !config.bitPerfectEnabled && config.spatialAudio
            virt.enabled = active
            if (active && virt.strengthSupported) {
                virt.setStrength(650.toShort())
            }
        }
    }

    fun applyConfig(config: DspConfig) {
        applySpatialVirtualizer(config)
        val shouldProcess = !config.bitPerfectEnabled && (config.eqEnabled || config.peakLimiterEnabled || config.preampDb != 0f)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val dp = dynamicsProcessing
            if (dp != null) {
                runCatching {
                    dp.enabled = shouldProcess
                    if (shouldProcess) {
                        val maxPositiveEqDb = if (config.eqEnabled) {
                            config.eqBandsDb.maxOrNull()?.coerceAtLeast(0f) ?: 0f
                        } else 0f
                        // Auto-reserve clean headroom proportional to positive EQ boosts so bass/treble never clip
                        val eqHeadroomCompensation = -(maxPositiveEqDb * 0.45f)
                        val effectivePreampDb = (config.preampDb + eqHeadroomCompensation).coerceIn(-12f, 6f)
                        dp.setInputGainAllChannelsTo(effectivePreampDb)
                        for (i in 0 until 10) {
                            val gain = if (config.eqEnabled) {
                                config.eqBandsDb.getOrElse(i) { 0f }.coerceIn(-12f, 12f)
                            } else 0f
                            dp.setPreEqBandAllChannelsTo(
                                i,
                                DynamicsProcessing.EqBand(true, cutoffFrequenciesHz[i], gain)
                            )
                        }
                        val limiter = DynamicsProcessing.Limiter(
                            /* inUse = */ true,
                            /* enabled = */ config.peakLimiterEnabled,
                            /* linkGroup = */ 0,
                            /* attackTime = */ 2.0f,
                            /* releaseTime = */ 100.0f,
                            /* ratio = */ 10.0f,
                            /* threshold = */ -0.3f,
                            /* postGain = */ 0.0f
                        )
                        dp.setLimiterAllChannelsTo(limiter)
                    }
                }
                return
            }
        }

        val eq = legacyEqualizer ?: return
        runCatching {
            val active = !config.bitPerfectEnabled && config.eqEnabled
            eq.enabled = active
            if (active) {
                val bandCount = eq.numberOfBands.toInt().coerceAtLeast(1)
                val range = eq.bandLevelRange
                val minMb = range[0].toInt()
                val maxMb = range[1].toInt()
                for (b in 0 until bandCount) {
                    val srcIdx = ((b.toFloat() / bandCount) * config.eqBandsDb.size)
                        .toInt()
                        .coerceIn(0, config.eqBandsDb.lastIndex)
                    val mb = (config.eqBandsDb[srcIdx] * 100f).toInt().coerceIn(minMb, maxMb)
                    eq.setBandLevel(b.toShort(), mb.toShort())
                }
            }
        }
    }

    fun release() {
        runCatching { dynamicsProcessing?.release() }
        runCatching { legacyEqualizer?.release() }
        runCatching { spatialVirtualizer?.release() }
        dynamicsProcessing = null
        legacyEqualizer = null
        spatialVirtualizer = null
        currentSessionId = -1
    }
}

data class DspConfig(
    val bitPerfectEnabled: Boolean = false,
    val eqEnabled: Boolean = true,
    val peakLimiterEnabled: Boolean = true,
    val loudnessNormalization: Boolean = true,
    val replayGainMode: String = "OFF",
    val skipSilence: Boolean = false,
    val spatialAudio: Boolean = false,
    val stopMusicOnCloseFromRecents: Boolean = true,
    val fadeOnPlayPauseMs: Int = 0,
    val preampDb: Float = 0f,
    val eqBandsDb: List<Float> = listOf(1.5f, 1.0f, 0.4f, 0.0f, -0.3f, 0.2f, 1.0f, 1.8f, 2.2f, 1.6f)
)
