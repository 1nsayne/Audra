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
 * Dual-stage real-time loudness normalizer + soft-knee peak limiter implemented as a
 * zero-allocation Media3 [BaseAudioProcessor].
 *
 * Works across both local audio files (`.mp3`, `.flac`, `.wav`, `.m4a`, `.opus`, `.ogg`, `.alac`
 * across 8-bit, 16-bit, 24-bit, 32-bit PCM and Float32) and streaming / offline-cached tracks:
 * - Bit-transparent passthrough (preserving exact original PCM encoding) when disabled and
 *   settled at unity gain (1.0x).
 * - Uses YouTube Music `loudnessDb` or embedded local ReplayGain / Opus R128 metadata hints
 *   when present for instant initial leveling, then continuously tracks ~20ms sub-block RMS
 *   with a silence gate and asymmetric attack/release so quiet local or streamed tracks match
 *   louder songs smoothly without pumping intros/fadeouts or clipping peaks.
 */
@OptIn(UnstableApi::class)
class AudraLoudnessAudioProcessor : BaseAudioProcessor() {

    companion object {
        const val EXTRA_LOUDNESS_DB = "audra_loudness_db"

        private const val TARGET_RMS = 0.22f               // ~ -13.1 dBFS RMS / ~ -10.5 LUFS
        private const val SILENCE_GATE_RMS = 0.012f        // ~ -38 dBFS (freeze gain during silence)
        private const val MIN_GAIN_DB = -2.85f
        private const val MAX_GAIN_DB = 11.0f
        private const val MIN_GAIN = 0.72f                 // ~ -2.85 dB max cut so loud tracks stay loud
        private const val MAX_GAIN = 3.55f                 // +11.0 dB max clean boost for quiet songs
        private const val YOUTUBE_TARGET_OFFSET_DB = 3.5f  // Target ~ -10.5 LUFS relative to YT -14 LUFS
        private const val REPLAYGAIN_TARGET_OFFSET_DB = 7.5f // Target ~ -10.5 LUFS relative to RG -18 LUFS
        private const val R128_TARGET_OFFSET_DB = 12.5f    // Target ~ -10.5 LUFS relative to R128 -23 LUFS
        private const val SOFT_KNEE_THRESHOLD = 0.85f
        private const val KNEE_HEADROOM = 0.135f           // Hard ceiling = 0.85 + 0.135 = 0.985
        private const val FAST_LOCK_BLOCKS = 75            // ~1.5s of audible audio

        private const val INV_INT8 = 1f / 128f
        private const val INV_INT16 = 1f / 32768f
        private const val INV_INT24 = 1f / 8388608f
        private const val INV_INT32 = 1.0 / 2147483648.0
    }

    @Volatile private var normalizationEnabled: Boolean = false
    @Volatile private var pendingInitialGainDb: Float? = null
    @Volatile private var trackGeneration: Int = 0

    private var appliedGeneration: Int = -1
    private var activeSampleRate: Int = 48_000
    private var activeChannels: Int = 2
    private var activeEncoding: Int = C.ENCODING_PCM_FLOAT
    private var activeBytesPerSample: Int = 4

    private var currentGain: Float = 1.0f
    private var targetGain: Float = 1.0f
    private var smoothedRms: Float = TARGET_RMS
    private var activeAudibleBlocks: Int = 0

    fun setEnabled(enabled: Boolean) {
        normalizationEnabled = enabled
    }

    /**
     * Called on media item transitions. Accepts YouTube Music's `loudnessDb` hint (relative to
     * -14 LUFS) when available, or `null` for local / offline files (which may subsequently supply
     * a ReplayGain / R128 hint from container metadata or converge automatically via RMS tracking).
     */
    fun onTrackChanged(youtubeLoudnessDbHint: Float?) {
        pendingInitialGainDb = youtubeLoudnessDbHint
            ?.takeIf { it.isFinite() }
            ?.let { (YOUTUBE_TARGET_OFFSET_DB - it).coerceIn(MIN_GAIN_DB, MAX_GAIN_DB) }
        trackGeneration++
    }

    /**
     * Applies an embedded local ReplayGain (`REPLAYGAIN_TRACK_GAIN`, ref -18 LUFS) or Opus R128
     * (`R128_TRACK_GAIN`, ref -23 LUFS) metadata hint if no YouTube loudness hint is already active
     * for the current track.
     */
    fun onReplayGainHint(gainDb: Float?, isR128: Boolean = false) {
        val valid = gainDb?.takeIf { it.isFinite() } ?: return
        if (pendingInitialGainDb != null) return
        val offset = if (isR128) R128_TARGET_OFFSET_DB else REPLAYGAIN_TARGET_OFFSET_DB
        pendingInitialGainDb = (valid + offset).coerceIn(MIN_GAIN_DB, MAX_GAIN_DB)
        trackGeneration++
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

        val gen = trackGeneration
        if (appliedGeneration != gen) {
            appliedGeneration = gen
            seedFromGainDb(pendingInitialGainDb)
        }

        val enabled = normalizationEnabled
        if (!enabled && abs(currentGain - 1.0f) < 0.001f) {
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

        var frameOffset = 0
        while (frameOffset < totalFrames) {
            val framesInBlock = minOf(blockFrames, totalFrames - frameOffset)
            val blockStartByte = startPos + frameOffset * frameBytes
            val sampleCount = framesInBlock * channels

            // 1. Measure sub-block RMS across all channels for any supported PCM encoding
            val sumSq = measureBlockSumSq(inputBuffer, blockStartByte, sampleCount, encoding)
            val blockRms = if (sampleCount > 0) sqrt(sumSq / sampleCount).toFloat() else 0f

            // 2. Update target gain when audible (freeze during silence/intros/fadeouts)
            if (enabled && blockRms >= SILENCE_GATE_RMS) {
                val isFastLock = activeAudibleBlocks < FAST_LOCK_BLOCKS
                val isRisingLoudness = blockRms > smoothedRms
                val rmsAlpha = when {
                    isFastLock && isRisingLoudness -> 0.18f
                    isFastLock -> 0.16f
                    isRisingLoudness -> 0.10f
                    else -> 0.025f
                }
                smoothedRms = smoothedRms * (1f - rmsAlpha) + blockRms * rmsAlpha
                val desiredGain = (TARGET_RMS / smoothedRms.coerceAtLeast(0.02f)).coerceIn(MIN_GAIN, MAX_GAIN)
                val gainAlpha = when {
                    desiredGain < targetGain -> 0.22f
                    isFastLock -> 0.18f
                    else -> 0.025f
                }
                targetGain += (desiredGain - targetGain) * gainAlpha
                activeAudibleBlocks++
            }

            // 3. Apply smoothly ramped gain + soft-knee peak limiting in the original PCM format
            val startGain = currentGain
            val endGain = if (enabled) targetGain else 1.0f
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

    private fun seedFromGainDb(initialGainDb: Float?) {
        activeAudibleBlocks = 0
        if (initialGainDb != null && initialGainDb.isFinite()) {
            val gainDb = initialGainDb.coerceIn(MIN_GAIN_DB, MAX_GAIN_DB)
            val initialGain = 10.0.pow(gainDb.toDouble() / 20.0).toFloat().coerceIn(MIN_GAIN, MAX_GAIN)
            currentGain = if (normalizationEnabled) initialGain else 1.0f
            targetGain = initialGain
            smoothedRms = (TARGET_RMS / initialGain).coerceIn(0.02f, 0.9f)
        } else {
            currentGain = 1.0f
            targetGain = 1.0f
            smoothedRms = TARGET_RMS
        }
    }

    override fun onFlush() {
        seedFromGainDb(pendingInitialGainDb)
        appliedGeneration = trackGeneration
    }

    override fun onReset() {
        seedFromGainDb(pendingInitialGainDb)
        appliedGeneration = trackGeneration
    }
}
