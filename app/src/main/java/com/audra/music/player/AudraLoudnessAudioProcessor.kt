package com.audra.music.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Constant per-track loudness normalizer + transparent soft-knee peak limiter implemented as a
 * zero-allocation Media3 [BaseAudioProcessor].
 *
 * Key design guarantee (no dynamic AGC pumping):
 * - Computes and **locks ONE fixed gain per track** so volume stays 100% rock-steady throughout
 *   the entire song (never rising on quiet verses and dropping on loud choruses).
 * - Uses YouTube Music `loudnessDb`, pre-scanned local file loudness (`TrackLoudnessAnalyzer`),
 *   or embedded ReplayGain / Opus R128 metadata to lock the exact gain from sample #0.
 * - If a track ever starts without metadata, runs a single short 1-shot calibration window and
 *   locks permanently for the rest of the song.
 * - Supports all local & streaming PCM encodings (8/16/24/32-bit LE/BE and Float32) with
 *   bit-transparent passthrough when disabled.
 */
@OptIn(UnstableApi::class)
class AudraLoudnessAudioProcessor : BaseAudioProcessor() {

    companion object {
        const val EXTRA_LOUDNESS_DB = "audra_loudness_db"

        private const val TARGET_RMS = 0.25f                 // ~ -12 dBFS RMS / ~ -10.5 LUFS
        private const val CALIBRATION_AUDIBLE_RMS = 0.045f   // Ignore silent/whisper intros during fallback calibration
        private const val CALIBRATION_BLOCKS = 60            // ~1.2s of active audio for 1-shot lock
        private const val MIN_GAIN_DB = -3.0f
        private const val MAX_GAIN_DB = 11.0f
        private const val MIN_GAIN = 0.708f                  // -3.0 dB max cut so loud tracks stay punchy
        private const val MAX_GAIN = 3.55f                   // +11.0 dB max boost for quiet tracks
        private const val YOUTUBE_TARGET_OFFSET_DB = 3.5f    // Target ~ -10.5 LUFS relative to YT -14 LUFS
        private const val REPLAYGAIN_TARGET_OFFSET_DB = 7.5f // Target ~ -10.5 LUFS relative to RG -18 LUFS
        private const val R128_TARGET_OFFSET_DB = 12.5f      // Target ~ -10.5 LUFS relative to R128 -23 LUFS
        private const val SOFT_KNEE_THRESHOLD = 0.88f
        private const val KNEE_HEADROOM = 0.105f             // Hard ceiling = 0.88 + 0.105 = 0.985
        private const val RAMP_DURATION_SEC = 0.14f          // Smooth click-free 140ms transition on toggle / late hint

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

    // Zero-allocation fixed buffer for rare fallback 1-shot calibration when no metadata/scan exists
    private val calibRmsBuffer = FloatArray(CALIBRATION_BLOCKS)
    private var calibCount: Int = 0

    fun setEnabled(enabled: Boolean) {
        normalizationEnabled = enabled
    }

    /**
     * Called on media item transitions. Accepts YouTube / pre-scanned `loudnessDb` (relative to
     * -14 LUFS) when available, immediately locking a single constant gain for the whole song.
     */
    fun onTrackChanged(youtubeLoudnessDbHint: Float?) {
        pendingLateGainDb = null
        pendingLockedGainDb = youtubeLoudnessDbHint
            ?.takeIf { it.isFinite() }
            ?.let { (YOUTUBE_TARGET_OFFSET_DB - it).coerceIn(MIN_GAIN_DB, MAX_GAIN_DB) }
        trackGeneration++
    }

    /**
     * Applies an embedded local ReplayGain (`REPLAYGAIN_TRACK_GAIN`, ref -18 LUFS) or Opus R128
     * (`R128_TRACK_GAIN`, ref -23 LUFS) metadata hint if no track gain was already provided,
     * locking one constant gain for the rest of the song.
     */
    fun onReplayGainHint(gainDb: Float?, isR128: Boolean = false) {
        val valid = gainDb?.takeIf { it.isFinite() } ?: return
        if (pendingLockedGainDb != null) return
        val offset = if (isR128) R128_TARGET_OFFSET_DB else REPLAYGAIN_TARGET_OFFSET_DB
        val resolvedGainDb = (valid + offset).coerceIn(MIN_GAIN_DB, MAX_GAIN_DB)
        pendingLockedGainDb = resolvedGainDb
        pendingLateGainDb = resolvedGainDb
        lateHintGeneration++
    }

    /**
     * Applies a background-scanned local track `loudnessDb` (relative to -14 LUFS) if playback
     * started before the first-time scan completed, smoothly ramping once and locking permanently.
     */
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
        val desiredGain = if (enabled) lockedTrackGain else 1.0f

        // Bit-transparent passthrough when disabled and already settled at unity gain
        if (!enabled && abs(currentGain - 1.0f) < 0.0005f) {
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
        val maxGainDeltaPerFrame = 2.0f / (activeSampleRate * RAMP_DURATION_SEC).coerceAtLeast(1f)

        var frameOffset = 0
        while (frameOffset < totalFrames) {
            val framesInBlock = minOf(blockFrames, totalFrames - frameOffset)
            val blockStartByte = startPos + frameOffset * frameBytes

            // Rare 1-shot fallback calibration ONLY when no metadata/pre-scan gain was provided.
            // Once CALIBRATION_BLOCKS audible blocks are collected, locks permanently for the song.
            if (enabled && !gainLocked) {
                val sampleCount = framesInBlock * channels
                val sumSq = measureBlockSumSq(inputBuffer, blockStartByte, sampleCount, encoding)
                val blockRms = if (sampleCount > 0) sqrt(sumSq / sampleCount).toFloat() else 0f
                if (blockRms >= CALIBRATION_AUDIBLE_RMS) {
                    calibRmsBuffer[calibCount++] = blockRms
                    if (calibCount >= CALIBRATION_BLOCKS) {
                        calibRmsBuffer.sort(0, calibCount)
                        // 75th percentile represents the song's true body loudness without quiet-intro bias
                        val p75Rms = calibRmsBuffer[(calibCount * 3) / 4].coerceAtLeast(0.03f)
                        lockedTrackGain = (TARGET_RMS / p75Rms).coerceIn(MIN_GAIN, MAX_GAIN)
                        gainLocked = true
                    }
                }
            }

            // Target gain is strictly constant once locked (only ramps smoothly on toggle or 1-time lock)
            val blockTargetGain = if (enabled) lockedTrackGain else 1.0f
            val startGain = currentGain
            val maxStepThisBlock = maxGainDeltaPerFrame * framesInBlock
            val endGain = when {
                abs(blockTargetGain - startGain) <= maxStepThisBlock -> blockTargetGain
                blockTargetGain > startGain -> startGain + maxStepThisBlock
                else -> startGain - maxStepThisBlock
            }
            val gainStep = (endGain - startGain) / framesInBlock.toFloat()

            processBlock(
                inputBuffer = inputBuffer,
                output = output,
                blockStartByte = blockStartByte,
                framesInBlock = framesInBlock,
                channels = channels,
                encoding = encoding,
                startGain = startGain,
                gainStep = gainStep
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

    private fun processBlock(
        inputBuffer: ByteBuffer,
        output: ByteBuffer,
        blockStartByte: Int,
        framesInBlock: Int,
        channels: Int,
        encoding: Int,
        startGain: Float,
        gainStep: Float
    ) {
        var g = startGain
        var pos = blockStartByte
        when (encoding) {
            C.ENCODING_PCM_FLOAT -> {
                for (f in 0 until framesInBlock) {
                    g += gainStep
                    for (c in 0 until channels) {
                        val processed = softLimit(inputBuffer.getFloat(pos) * g)
                        output.putFloat(processed)
                        pos += 4
                    }
                }
            }
            C.ENCODING_PCM_16BIT -> {
                for (f in 0 until framesInBlock) {
                    g += gainStep
                    for (c in 0 until channels) {
                        val sample = inputBuffer.getShort(pos).toFloat() * INV_INT16
                        val processed = softLimit(sample * g)
                        val pcm16 = (processed * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                        output.putShort(pcm16)
                        pos += 2
                    }
                }
            }
            C.ENCODING_PCM_24BIT -> {
                for (f in 0 until framesInBlock) {
                    g += gainStep
                    for (c in 0 until channels) {
                        val raw = (inputBuffer.get(pos).toInt() and 0xFF) or
                            ((inputBuffer.get(pos + 1).toInt() and 0xFF) shl 8) or
                            (inputBuffer.get(pos + 2).toInt() shl 16)
                        val processed = softLimit(raw.toFloat() * INV_INT24 * g)
                        val q = (processed.toDouble() * 8388607.0).toInt().coerceIn(-8388608, 8388607)
                        output.put((q and 0xFF).toByte())
                        output.put(((q ushr 8) and 0xFF).toByte())
                        output.put(((q ushr 16) and 0xFF).toByte())
                        pos += 3
                    }
                }
            }
            C.ENCODING_PCM_24BIT_BIG_ENDIAN -> {
                for (f in 0 until framesInBlock) {
                    g += gainStep
                    for (c in 0 until channels) {
                        val raw = (inputBuffer.get(pos).toInt() shl 16) or
                            ((inputBuffer.get(pos + 1).toInt() and 0xFF) shl 8) or
                            (inputBuffer.get(pos + 2).toInt() and 0xFF)
                        val processed = softLimit(raw.toFloat() * INV_INT24 * g)
                        val q = (processed.toDouble() * 8388607.0).toInt().coerceIn(-8388608, 8388607)
                        output.put(((q ushr 16) and 0xFF).toByte())
                        output.put(((q ushr 8) and 0xFF).toByte())
                        output.put((q and 0xFF).toByte())
                        pos += 3
                    }
                }
            }
            C.ENCODING_PCM_32BIT -> {
                for (f in 0 until framesInBlock) {
                    g += gainStep
                    for (c in 0 until channels) {
                        val sample = (inputBuffer.getInt(pos).toDouble() * INV_INT32).toFloat()
                        val processed = softLimit(sample * g)
                        val q = (processed.toDouble() * 2147483647.0)
                            .coerceIn(-2147483648.0, 2147483647.0)
                            .toInt()
                        output.putInt(q)
                        pos += 4
                    }
                }
            }
            C.ENCODING_PCM_32BIT_BIG_ENDIAN -> {
                for (f in 0 until framesInBlock) {
                    g += gainStep
                    for (c in 0 until channels) {
                        val raw = (inputBuffer.get(pos).toInt() shl 24) or
                            ((inputBuffer.get(pos + 1).toInt() and 0xFF) shl 16) or
                            ((inputBuffer.get(pos + 2).toInt() and 0xFF) shl 8) or
                            (inputBuffer.get(pos + 3).toInt() and 0xFF)
                        val sample = (raw.toDouble() * INV_INT32).toFloat()
                        val processed = softLimit(sample * g)
                        val q = (processed.toDouble() * 2147483647.0)
                            .coerceIn(-2147483648.0, 2147483647.0)
                            .toInt()
                        output.put(((q ushr 24) and 0xFF).toByte())
                        output.put(((q ushr 16) and 0xFF).toByte())
                        output.put(((q ushr 8) and 0xFF).toByte())
                        output.put((q and 0xFF).toByte())
                        pos += 4
                    }
                }
            }
            C.ENCODING_PCM_8BIT -> {
                for (f in 0 until framesInBlock) {
                    g += gainStep
                    for (c in 0 until channels) {
                        val sample = ((inputBuffer.get(pos).toInt() and 0xFF) - 128) * INV_INT8
                        val processed = softLimit(sample * g)
                        val q = ((processed * 127f).toInt() + 128).coerceIn(0, 255).toByte()
                        output.put(q)
                        pos += 1
                    }
                }
            }
        }
    }

    private fun bytesPerSampleFor(encoding: Int): Int = when (encoding) {
        C.ENCODING_PCM_8BIT -> 1
        C.ENCODING_PCM_16BIT -> 2
        C.ENCODING_PCM_24BIT, C.ENCODING_PCM_24BIT_BIG_ENDIAN -> 3
        C.ENCODING_PCM_32BIT, C.ENCODING_PCM_32BIT_BIG_ENDIAN, C.ENCODING_PCM_FLOAT -> 4
        else -> 0
    }

    private fun softLimit(x: Float): Float {
        val ax = abs(x)
        if (ax <= SOFT_KNEE_THRESHOLD) return x
        val excess = (ax - SOFT_KNEE_THRESHOLD) / KNEE_HEADROOM
        return sign(x) * (SOFT_KNEE_THRESHOLD + KNEE_HEADROOM * tanh(excess.toDouble()).toFloat())
    }

    private fun dbToLinearGain(gainDb: Float): Float {
        val clamped = gainDb.coerceIn(MIN_GAIN_DB, MAX_GAIN_DB)
        return 10.0.pow(clamped.toDouble() / 20.0).toFloat().coerceIn(MIN_GAIN, MAX_GAIN)
    }

    private fun seedForNewTrack(initialGainDb: Float?) {
        calibCount = 0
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
        // On seek within the same song, preserve the already-locked gain!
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
