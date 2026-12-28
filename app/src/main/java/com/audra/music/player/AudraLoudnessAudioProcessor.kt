package com.audra.music.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Studio-clean constant per-track loudness normalizer + distortion-free linked-channel
 * envelope peak limiter implemented as a zero-allocation Media3 [BaseAudioProcessor].
 *
 * Audio quality guarantees:
 * - **Zero waveshaping / zero harmonic distortion:** Never applies nonlinear `tanh()` clipping.
 *   Peak protection uses pure linear gain scaling driven by a linked-channel envelope follower
 *   with instant attack and smooth musical release (~120ms), preserving exact waveform fidelity.
 * - **Zero mid-song pumping:** Locks ONE constant gain per track from YouTube `loudnessDb`,
 *   embedded ReplayGain/R128 metadata, or pre-scanned local loudness (`TrackLoudnessAnalyzer`).
 * - **Clean headroom:** Targets `-13.5 LUFS` (capped at `-4.0 dB` to `+6.0 dB`) with a `-1.0 dBFS`
 *   ceiling so downstream EQ boosts and phone speakers stay crisp and punchy without distorting.
 * - **All PCM formats supported:** Handles 8/16/24/32-bit LE/BE and Float32 with bit-transparent
 *   passthrough when disabled.
 */
@OptIn(UnstableApi::class)
class AudraLoudnessAudioProcessor : BaseAudioProcessor() {

    companion object {
        const val EXTRA_LOUDNESS_DB = "audra_loudness_db"

        private const val TARGET_RMS = 0.175f                // ~ -15.1 dBFS RMS / ~ -13.5 LUFS
        private const val CALIBRATION_AUDIBLE_RMS = 0.045f   // Ignore quiet intros during fallback calibration
        private const val CALIBRATION_BLOCKS = 60            // ~1.2s of active audio for 1-shot lock
        private const val MIN_GAIN_DB = -4.0f
        private const val MAX_GAIN_DB = 6.0f
        private const val MIN_GAIN = 0.631f                  // -4.0 dB max cut for overly hot masters
        private const val MAX_GAIN = 1.995f                  // +6.0 dB max clean boost (no overdrive/sabog)
        private const val YOUTUBE_TARGET_OFFSET_DB = 0.5f    // Target -13.5 LUFS relative to YT -14 LUFS
        private const val REPLAYGAIN_TARGET_OFFSET_DB = 4.5f // Target -13.5 LUFS relative to RG -18 LUFS
        private const val R128_TARGET_OFFSET_DB = 9.5f       // Target -13.5 LUFS relative to R128 -23 LUFS

        private const val LIMITER_CEILING = 0.891f           // -1.0 dBFS clean headroom for downstream EQ
        private const val LIMITER_RELEASE_SEC = 0.12f        // 120ms smooth musical release (zero distortion)
        private const val RAMP_DURATION_SEC = 0.36f          // 360ms smooth click-free ramp on toggle / bypass

        private const val INV_INT8 = 1f / 128f
        private const val INV_INT16 = 1f / 32768f
        private const val INV_INT24 = 1f / 8388608f
        private const val INV_INT32 = 1.0 / 2147483648.0
    }

    @Volatile private var normalizationEnabled: Boolean = false
    @Volatile private var pendingLockedGainDb: Float? = null
    @Volatile private var trackGeneration: Int = 0
    @Volatile private var lateHintGeneration: Int = 0
    @Volatile private var pendingLateGainDb: Float? = null

    private var appliedTrackGeneration: Int = -1
    private var appliedLateGeneration: Int = 0
    private var activeSampleRate: Int = 48_000
    private var activeChannels: Int = 2
    private var activeEncoding: Int = C.ENCODING_PCM_FLOAT
    private var activeBytesPerSample: Int = 4

    private var currentGain: Float = 1.0f
    private var lockedTrackGain: Float = 1.0f
    private var gainLocked: Boolean = false

    // Clean linked-channel envelope limiter state (1.0f = transparent, <1.0f = linear gain reduction)
    private var limiterGain: Float = 1.0f
    private var limiterReleaseCoeff: Float = 0.0002f
    private var frameScratch = FloatArray(8)

    // Zero-allocation fixed buffer for rare fallback 1-shot calibration when no metadata/scan exists
    private val calibRmsBuffer = FloatArray(CALIBRATION_BLOCKS)
    private var calibCount: Int = 0

    fun setEnabled(enabled: Boolean) {
        normalizationEnabled = enabled
    }

    fun onTrackChanged(youtubeLoudnessDbHint: Float?) {
        pendingLateGainDb = null
        pendingLockedGainDb = youtubeLoudnessDbHint
            ?.takeIf { it.isFinite() }
            ?.let { (YOUTUBE_TARGET_OFFSET_DB - it).coerceIn(MIN_GAIN_DB, MAX_GAIN_DB) }
        trackGeneration++
    }

    fun onReplayGainHint(gainDb: Float?, isR128: Boolean = false) {
        val valid = gainDb?.takeIf { it.isFinite() } ?: return
        if (pendingLockedGainDb != null) return
        val offset = if (isR128) R128_TARGET_OFFSET_DB else REPLAYGAIN_TARGET_OFFSET_DB
        val resolvedGainDb = (valid + offset).coerceIn(MIN_GAIN_DB, MAX_GAIN_DB)
        pendingLockedGainDb = resolvedGainDb
        pendingLateGainDb = resolvedGainDb
        lateHintGeneration++
    }

    fun onLateLoudnessDbHint(loudnessDb: Float?) {
        val valid = loudnessDb?.takeIf { it.isFinite() } ?: return
        if (pendingLockedGainDb != null) return
        val resolvedGainDb = (YOUTUBE_TARGET_OFFSET_DB - valid).coerceIn(MIN_GAIN_DB, MAX_GAIN_DB)
        pendingLockedGainDb = resolvedGainDb
        pendingLateGainDb = resolvedGainDb
        lateHintGeneration++
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        val enc = inputAudioFormat.encoding
        val bps = bytesPerSampleFor(enc)
        if (bps <= 0) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        activeSampleRate = if (inputAudioFormat.sampleRate > 0) inputAudioFormat.sampleRate else 48_000
        activeChannels = inputAudioFormat.channelCount.coerceAtLeast(1)
        activeEncoding = enc
        activeBytesPerSample = bps
        if (frameScratch.size < activeChannels) {
            frameScratch = FloatArray(activeChannels)
        }
        // Per-frame exponential release coefficient for ~120ms smooth recovery
        limiterReleaseCoeff = (1.0 - exp(-1.0 / (activeSampleRate * LIMITER_RELEASE_SEC))).toFloat()
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return

        val tGen = trackGeneration
        if (appliedTrackGeneration != tGen) {
            appliedTrackGeneration = tGen
            appliedLateGeneration = lateHintGeneration
            seedForNewTrack(pendingLockedGainDb)
        } else {
            val lGen = lateHintGeneration
            if (appliedLateGeneration != lGen) {
                appliedLateGeneration = lGen
                pendingLateGainDb?.let { lateDb ->
                    lockedTrackGain = dbToLinearGain(lateDb)
                    gainLocked = true
                }
            }
        }

        val enabled = normalizationEnabled
        // Bit-transparent passthrough when disabled and settled at unity gain
        if (!enabled && abs(currentGain - 1.0f) < 0.0005f && limiterGain >= 0.9995f) {
            val output = replaceOutputBuffer(remaining)
            output.put(inputBuffer)
            output.flip()
            return
        }

        val channels = activeChannels
        val encoding = activeEncoding
        val frameBytes = channels * activeBytesPerSample
        val totalFrames = remaining / frameBytes
        if (totalFrames <= 0) {
            val output = replaceOutputBuffer(remaining)
            output.put(inputBuffer)
            output.flip()
            return
        }

        val startPos = inputBuffer.position()
        val endPos = inputBuffer.limit()
        val output = replaceOutputBuffer(remaining)
        val blockFrames = (activeSampleRate / 50).coerceIn(256, 2048)
        val maxGainDeltaPerFrame = 1.5f / (activeSampleRate * RAMP_DURATION_SEC).coerceAtLeast(1f)

        var frameOffset = 0
        while (frameOffset < totalFrames) {
            val framesInBlock = minOf(blockFrames, totalFrames - frameOffset)
            val blockStartByte = startPos + frameOffset * frameBytes

            // Rare 1-shot fallback calibration ONLY if no metadata/scan gain was supplied
            if (enabled && !gainLocked) {
                val sampleCount = framesInBlock * channels
                val sumSq = measureBlockSumSq(inputBuffer, blockStartByte, sampleCount, encoding)
                val blockRms = if (sampleCount > 0) sqrt(sumSq / sampleCount).toFloat() else 0f
                if (blockRms >= CALIBRATION_AUDIBLE_RMS) {
                    calibRmsBuffer[calibCount++] = blockRms
                    if (calibCount >= CALIBRATION_BLOCKS) {
                        calibRmsBuffer.sort(0, calibCount)
                        val p75Rms = calibRmsBuffer[(calibCount * 3) / 4].coerceAtLeast(0.03f)
                        lockedTrackGain = (TARGET_RMS / p75Rms).coerceIn(MIN_GAIN, MAX_GAIN)
                        gainLocked = true
                    }
                }
            }

            val blockTargetGain = if (enabled) lockedTrackGain else 1.0f
            val startGain = currentGain
            val maxStepThisBlock = maxGainDeltaPerFrame * framesInBlock
            val endGain = when {
                abs(blockTargetGain - startGain) <= maxStepThisBlock -> blockTargetGain
                blockTargetGain > startGain -> startGain + maxStepThisBlock
                else -> startGain - maxStepThisBlock
            }
            val gainStep = (endGain - startGain) / framesInBlock.toFloat()

            processBlockClean(
                inputBuffer = inputBuffer,
                output = output,
                blockStartByte = blockStartByte,
                framesInBlock = framesInBlock,
                channels = channels,
                encoding = encoding,
                startGain = startGain,
                gainStep = gainStep,
                applyLimiter = enabled
            )

            currentGain = endGain
            frameOffset += framesInBlock
        }

        // Copy any trailing partial frame bytes verbatim
        val processedBytes = totalFrames * frameBytes
        if (processedBytes < remaining) {
            for (i in (startPos + processedBytes) until endPos) {
                output.put(inputBuffer.get(i))
            }
        }

        inputBuffer.position(endPos)
        output.flip()
    }

    private fun measureBlockSumSq(
        inputBuffer: ByteBuffer,
        blockStartByte: Int,
        sampleCount: Int,
        encoding: Int
    ): Double {
        var sumSq = 0.0
        var pos = blockStartByte
        when (encoding) {
            C.ENCODING_PCM_FLOAT -> {
                for (i in 0 until sampleCount) {
                    val s = inputBuffer.getFloat(pos)
                    sumSq += (s * s).toDouble()
                    pos += 4
                }
            }
            C.ENCODING_PCM_16BIT -> {
                for (i in 0 until sampleCount) {
                    val s = inputBuffer.getShort(pos).toFloat() * INV_INT16
                    sumSq += (s * s).toDouble()
                    pos += 2
                }
            }
            C.ENCODING_PCM_24BIT -> {
                for (i in 0 until sampleCount) {
                    val raw = (inputBuffer.get(pos).toInt() and 0xFF) or
                        ((inputBuffer.get(pos + 1).toInt() and 0xFF) shl 8) or
                        (inputBuffer.get(pos + 2).toInt() shl 16)
                    val s = raw.toFloat() * INV_INT24
                    sumSq += (s * s).toDouble()
                    pos += 3
                }
            }
            C.ENCODING_PCM_24BIT_BIG_ENDIAN -> {
                for (i in 0 until sampleCount) {
                    val raw = (inputBuffer.get(pos).toInt() shl 16) or
                        ((inputBuffer.get(pos + 1).toInt() and 0xFF) shl 8) or
                        (inputBuffer.get(pos + 2).toInt() and 0xFF)
                    val s = raw.toFloat() * INV_INT24
                    sumSq += (s * s).toDouble()
                    pos += 3
                }
            }
            C.ENCODING_PCM_32BIT -> {
                for (i in 0 until sampleCount) {
                    val s = (inputBuffer.getInt(pos).toDouble() * INV_INT32).toFloat()
                    sumSq += (s * s).toDouble()
                    pos += 4
                }
            }
            C.ENCODING_PCM_32BIT_BIG_ENDIAN -> {
                for (i in 0 until sampleCount) {
                    val raw = (inputBuffer.get(pos).toInt() shl 24) or
                        ((inputBuffer.get(pos + 1).toInt() and 0xFF) shl 16) or
                        ((inputBuffer.get(pos + 2).toInt() and 0xFF) shl 8) or
                        (inputBuffer.get(pos + 3).toInt() and 0xFF)
                    val s = (raw.toDouble() * INV_INT32).toFloat()
                    sumSq += (s * s).toDouble()
                    pos += 4
                }
            }
            C.ENCODING_PCM_8BIT -> {
                for (i in 0 until sampleCount) {
                    val s = ((inputBuffer.get(pos).toInt() and 0xFF) - 128) * INV_INT8
                    sumSq += (s * s).toDouble()
                    pos += 1
                }
            }
        }
        return sumSq
    }

    /**
     * Applies pure linear per-track gain + linked-channel envelope peak protection.
     * Every channel in a frame is scaled by the exact same scalar so waveform shape stays
     * completely clean (zero harmonic waveshaping / zero "sabog" distortion).
     */
    private fun processBlockClean(
        inputBuffer: ByteBuffer,
        output: ByteBuffer,
        blockStartByte: Int,
        framesInBlock: Int,
        channels: Int,
        encoding: Int,
        startGain: Float,
        gainStep: Float,
        applyLimiter: Boolean
    ) {
        var g = startGain
        var lim = limiterGain
        val rel = limiterReleaseCoeff
        val scratch = frameScratch
        var pos = blockStartByte

        for (f in 0 until framesInBlock) {
            g += gainStep

            // 1. Read all channels of this frame into float [-1, 1] and find linked peak
            var framePeak = 0f
            when (encoding) {
                C.ENCODING_PCM_FLOAT -> {
                    for (c in 0 until channels) {
                        val s = inputBuffer.getFloat(pos)
                        scratch[c] = s
                        val a = abs(s)
                        if (a > framePeak) framePeak = a
                        pos += 4
                    }
                }
                C.ENCODING_PCM_16BIT -> {
                    for (c in 0 until channels) {
                        val s = inputBuffer.getShort(pos).toFloat() * INV_INT16
                        scratch[c] = s
                        val a = abs(s)
                        if (a > framePeak) framePeak = a
                        pos += 2
                    }
                }
                C.ENCODING_PCM_24BIT -> {
                    for (c in 0 until channels) {
                        val raw = (inputBuffer.get(pos).toInt() and 0xFF) or
                            ((inputBuffer.get(pos + 1).toInt() and 0xFF) shl 8) or
                            (inputBuffer.get(pos + 2).toInt() shl 16)
                        val s = raw.toFloat() * INV_INT24
                        scratch[c] = s
                        val a = abs(s)
                        if (a > framePeak) framePeak = a
                        pos += 3
                    }
                }
                C.ENCODING_PCM_24BIT_BIG_ENDIAN -> {
                    for (c in 0 until channels) {
                        val raw = (inputBuffer.get(pos).toInt() shl 16) or
                            ((inputBuffer.get(pos + 1).toInt() and 0xFF) shl 8) or
                            (inputBuffer.get(pos + 2).toInt() and 0xFF)
                        val s = raw.toFloat() * INV_INT24
                        scratch[c] = s
                        val a = abs(s)
                        if (a > framePeak) framePeak = a
                        pos += 3
                    }
                }
                C.ENCODING_PCM_32BIT -> {
                    for (c in 0 until channels) {
                        val s = (inputBuffer.getInt(pos).toDouble() * INV_INT32).toFloat()
                        scratch[c] = s
                        val a = abs(s)
                        if (a > framePeak) framePeak = a
                        pos += 4
                    }
                }
                C.ENCODING_PCM_32BIT_BIG_ENDIAN -> {
                    for (c in 0 until channels) {
                        val raw = (inputBuffer.get(pos).toInt() shl 24) or
                            ((inputBuffer.get(pos + 1).toInt() and 0xFF) shl 16) or
                            ((inputBuffer.get(pos + 2).toInt() and 0xFF) shl 8) or
                            (inputBuffer.get(pos + 3).toInt() and 0xFF)
                        val s = (raw.toDouble() * INV_INT32).toFloat()
                        scratch[c] = s
                        val a = abs(s)
                        if (a > framePeak) framePeak = a
                        pos += 4
                    }
                }
                C.ENCODING_PCM_8BIT -> {
                    for (c in 0 until channels) {
                        val s = ((inputBuffer.get(pos).toInt() and 0xFF) - 128) * INV_INT8
                        scratch[c] = s
                        val a = abs(s)
                        if (a > framePeak) framePeak = a
                        pos += 1
                    }
                }
            }

            // 2. Clean linked-channel envelope gain reduction (instant attack, 120ms smooth release)
            if (applyLimiter) {
                val predictedPeak = framePeak * g
                if (predictedPeak > LIMITER_CEILING) {
                    val safeLim = LIMITER_CEILING / predictedPeak
                    if (safeLim < lim) {
                        lim = safeLim
                    } else {
                        lim += (safeLim - lim) * rel
                    }
                } else if (lim < 1.0f) {
                    lim += (1.0f - lim) * rel
                    if (lim > 0.9995f) lim = 1.0f
                }
            } else if (lim < 1.0f) {
                lim += (1.0f - lim) * rel
                if (lim > 0.9995f) lim = 1.0f
            }

            val totalGain = g * lim

            // 3. Write pure linearly scaled samples back in the original PCM encoding
            when (encoding) {
                C.ENCODING_PCM_FLOAT -> {
                    for (c in 0 until channels) {
                        output.putFloat((scratch[c] * totalGain).coerceIn(-0.995f, 0.995f))
                    }
                }
                C.ENCODING_PCM_16BIT -> {
                    for (c in 0 until channels) {
                        val v = (scratch[c] * totalGain).coerceIn(-0.995f, 0.995f)
                        output.putShort((v * 32767f).toInt().coerceIn(-32768, 32767).toShort())
                    }
                }
                C.ENCODING_PCM_24BIT -> {
                    for (c in 0 until channels) {
                        val v = (scratch[c] * totalGain).coerceIn(-0.995f, 0.995f)
                        val q = (v.toDouble() * 8388607.0).toInt().coerceIn(-8388608, 8388607)
                        output.put((q and 0xFF).toByte())
                        output.put(((q ushr 8) and 0xFF).toByte())
                        output.put(((q ushr 16) and 0xFF).toByte())
                    }
                }
                C.ENCODING_PCM_24BIT_BIG_ENDIAN -> {
                    for (c in 0 until channels) {
                        val v = (scratch[c] * totalGain).coerceIn(-0.995f, 0.995f)
                        val q = (v.toDouble() * 8388607.0).toInt().coerceIn(-8388608, 8388607)
                        output.put(((q ushr 16) and 0xFF).toByte())
                        output.put(((q ushr 8) and 0xFF).toByte())
                        output.put((q and 0xFF).toByte())
                    }
                }
                C.ENCODING_PCM_32BIT -> {
                    for (c in 0 until channels) {
                        val v = (scratch[c] * totalGain).coerceIn(-0.995f, 0.995f)
                        val q = (v.toDouble() * 2147483647.0)
                            .coerceIn(-2147483648.0, 2147483647.0)
                            .toInt()
                        output.putInt(q)
                    }
                }
                C.ENCODING_PCM_32BIT_BIG_ENDIAN -> {
                    for (c in 0 until channels) {
                        val v = (scratch[c] * totalGain).coerceIn(-0.995f, 0.995f)
                        val q = (v.toDouble() * 2147483647.0)
                            .coerceIn(-2147483648.0, 2147483647.0)
                            .toInt()
                        output.put(((q ushr 24) and 0xFF).toByte())
                        output.put(((q ushr 16) and 0xFF).toByte())
                        output.put(((q ushr 8) and 0xFF).toByte())
                        output.put((q and 0xFF).toByte())
                    }
                }
                C.ENCODING_PCM_8BIT -> {
                    for (c in 0 until channels) {
                        val v = (scratch[c] * totalGain).coerceIn(-0.995f, 0.995f)
                        output.put(((v * 127f).toInt() + 128).coerceIn(0, 255).toByte())
                    }
                }
            }
        }

        limiterGain = lim
    }

    private fun bytesPerSampleFor(encoding: Int): Int = when (encoding) {
        C.ENCODING_PCM_8BIT -> 1
        C.ENCODING_PCM_16BIT -> 2
        C.ENCODING_PCM_24BIT, C.ENCODING_PCM_24BIT_BIG_ENDIAN -> 3
        C.ENCODING_PCM_32BIT, C.ENCODING_PCM_32BIT_BIG_ENDIAN, C.ENCODING_PCM_FLOAT -> 4
        else -> 0
    }

    private fun dbToLinearGain(gainDb: Float): Float {
        val clamped = gainDb.coerceIn(MIN_GAIN_DB, MAX_GAIN_DB)
        return 10.0.pow(clamped.toDouble() / 20.0).toFloat().coerceIn(MIN_GAIN, MAX_GAIN)
    }

    private fun seedForNewTrack(initialGainDb: Float?) {
        calibCount = 0
        limiterGain = 1.0f
        if (initialGainDb != null && initialGainDb.isFinite()) {
            val g = dbToLinearGain(initialGainDb)
            lockedTrackGain = g
            currentGain = if (normalizationEnabled) g else 1.0f
            gainLocked = true
        } else {
            lockedTrackGain = 1.0f
            currentGain = 1.0f
            gainLocked = false
        }
    }

    override fun onFlush() {
        limiterGain = 1.0f
        if (appliedTrackGeneration != trackGeneration) {
            seedForNewTrack(pendingLockedGainDb)
            appliedTrackGeneration = trackGeneration
            appliedLateGeneration = lateHintGeneration
        } else {
            currentGain = if (normalizationEnabled) lockedTrackGain else 1.0f
        }
    }

    override fun onReset() {
        seedForNewTrack(pendingLockedGainDb)
        appliedTrackGeneration = trackGeneration
        appliedLateGeneration = lateHintGeneration
    }
}
