package com.audra.music.player

import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Bit-transparent passthrough Media3 [BaseAudioProcessor] that analyzes the exact
 * decoded PCM audio stream in real time (32 logarithmic FFT frequency bands + bass/mid/high
 * energy & beat punch) with zero modification to audio samples and zero Android permissions.
 */
@OptIn(UnstableApi::class)
class AudraSpectrumAudioProcessor : BaseAudioProcessor() {

    companion object {
        const val BAND_COUNT = 32
        private const val FFT_SIZE = 512
        private const val FFT_BITS = 9 // 2^9 = 512
        private const val HOP_FRAMES = 768 // ~16ms at 48kHz (~62 Hz analysis rate)
        // Compensates for Android AudioTrack output buffer latency so visuals hit right on the beat
        private const val AUDIO_PIPELINE_DELAY_MS = 115L
    }

    private val sampleRing = FloatArray(FFT_SIZE)
    private var ringWritePos = 0
    private var framesSinceLastFft = 0

    private val hannWindow = FloatArray(FFT_SIZE) { i ->
        (0.5 * (1.0 - cos(2.0 * PI * i / (FFT_SIZE - 1)))).toFloat()
    }
    private val bitRev = IntArray(FFT_SIZE) { i ->
        var x = i
        var rev = 0
        for (b in 0 until FFT_BITS) {
            rev = (rev shl 1) or (x and 1)
            x = x ushr 1
        }
        rev
    }
    private val cosTable = FloatArray(FFT_SIZE / 2) { i ->
        cos(-2.0 * PI * i / FFT_SIZE).toFloat()
    }
    private val sinTable = FloatArray(FFT_SIZE / 2) { i ->
        sin(-2.0 * PI * i / FFT_SIZE).toFloat()
    }

    private val fftReal = FloatArray(FFT_SIZE)
    private val fftImag = FloatArray(FFT_SIZE)
    private val magnitudes = FloatArray(FFT_SIZE / 2)
    private val bandStartBin = IntArray(BAND_COUNT)
    private val bandEndBin = IntArray(BAND_COUNT)
    private val bandValues = FloatArray(BAND_COUNT)

    private var activeSampleRate = 48_000
    private var activeChannels = 2
    private var activeEncoding = C.ENCODING_PCM_16BIT

    // Adaptive gain & beat tracking state (auto-balances loud rock and soft acoustic songs)
    private var runningPeakCeiling = 0.28f
    private var smoothedBassAvg = 0f

    init {
        rebuildLogBandBins(activeSampleRate)
    }

    private fun rebuildLogBandBins(sampleRate: Int) {
        val sr = sampleRate.coerceIn(16_000, 192_000)
        val nyquist = sr * 0.5f
        val binHz = sr.toFloat() / FFT_SIZE.toFloat()
        val minHz = 38f
        val maxHz = nyquist.coerceAtMost(15_500f).coerceAtLeast(4_000f)
        val ratio = (maxHz / minHz).toDouble()
        val maxBin = (FFT_SIZE / 2) - 1

        for (b in 0 until BAND_COUNT) {
            val f0 = (minHz * ratio.pow(b.toDouble() / BAND_COUNT)).toFloat()
            val f1 = (minHz * ratio.pow((b + 1).toDouble() / BAND_COUNT)).toFloat()
            val s = (f0 / binHz).toInt().coerceIn(1, maxBin)
            val e = (f1 / binHz).toInt().coerceIn(s, maxBin)
            bandStartBin[b] = s
            bandEndBin[b] = e
        }
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        val enc = inputAudioFormat.encoding
        if (enc != C.ENCODING_PCM_16BIT &&
            enc != C.ENCODING_PCM_24BIT &&
            enc != C.ENCODING_PCM_24BIT_BIG_ENDIAN &&
            enc != C.ENCODING_PCM_32BIT &&
            enc != C.ENCODING_PCM_32BIT_BIG_ENDIAN &&
            enc != C.ENCODING_PCM_FLOAT
        ) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        activeSampleRate = if (inputAudioFormat.sampleRate > 0) inputAudioFormat.sampleRate else 48_000
        activeChannels = inputAudioFormat.channelCount.coerceAtLeast(1)
        activeEncoding = enc
        rebuildLogBandBins(activeSampleRate)
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return

        // Non-destructively tap samples before copying verbatim to output (24-bit/32-bit Hi-Res safe!)
        val startPos = inputBuffer.position()
        val endPos = inputBuffer.limit()
        val channels = activeChannels

        when (activeEncoding) {
            C.ENCODING_PCM_FLOAT -> {
                val frameBytes = channels * 4
                var pos = startPos
                while (pos + frameBytes <= endPos) {
                    var mono = 0f
                    for (c in 0 until channels) {
                        mono += inputBuffer.getFloat(pos + c * 4)
                    }
                    pushMonoSample(mono / channels)
                    pos += frameBytes
                }
            }
            C.ENCODING_PCM_16BIT -> {
                val frameBytes = channels * 2
                var pos = startPos
                val invScale = 1f / 32768f
                while (pos + frameBytes <= endPos) {
                    var mono = 0f
                    for (c in 0 until channels) {
                        mono += inputBuffer.getShort(pos + c * 2).toFloat() * invScale
                    }
                    pushMonoSample(mono / channels)
                    pos += frameBytes
                }
            }
            C.ENCODING_PCM_24BIT -> {
                val frameBytes = channels * 3
                var pos = startPos
                val inv24 = 1f / 8388608f
                while (pos + frameBytes <= endPos) {
                    var mono = 0f
                    for (c in 0 until channels) {
                        val o = pos + c * 3
                        val raw = (inputBuffer.get(o).toInt() and 0xFF) or
                            ((inputBuffer.get(o + 1).toInt() and 0xFF) shl 8) or
                            (inputBuffer.get(o + 2).toInt() shl 16)
                        mono += raw.toFloat() * inv24
                    }
                    pushMonoSample(mono / channels)
                    pos += frameBytes
                }
            }
            C.ENCODING_PCM_24BIT_BIG_ENDIAN -> {
                val frameBytes = channels * 3
                var pos = startPos
                val inv24 = 1f / 8388608f
                while (pos + frameBytes <= endPos) {
                    var mono = 0f
                    for (c in 0 until channels) {
                        val o = pos + c * 3
                        val raw = (inputBuffer.get(o).toInt() shl 16) or
                            ((inputBuffer.get(o + 1).toInt() and 0xFF) shl 8) or
                            (inputBuffer.get(o + 2).toInt() and 0xFF)
                        mono += raw.toFloat() * inv24
                    }
                    pushMonoSample(mono / channels)
                    pos += frameBytes
                }
            }
            C.ENCODING_PCM_32BIT -> {
                val frameBytes = channels * 4
                var pos = startPos
                val inv32 = 1.0 / 2147483648.0
                while (pos + frameBytes <= endPos) {
                    var mono = 0f
                    for (c in 0 until channels) {
                        mono += (inputBuffer.getInt(pos + c * 4).toDouble() * inv32).toFloat()
                    }
                    pushMonoSample(mono / channels)
                    pos += frameBytes
                }
            }
            C.ENCODING_PCM_32BIT_BIG_ENDIAN -> {
                val frameBytes = channels * 4
                var pos = startPos
                val inv32 = 1.0 / 2147483648.0
                while (pos + frameBytes <= endPos) {
                    var mono = 0f
                    for (c in 0 until channels) {
                        val o = pos + c * 4
                        val raw = (inputBuffer.get(o).toInt() shl 24) or
                            ((inputBuffer.get(o + 1).toInt() and 0xFF) shl 16) or
                            ((inputBuffer.get(o + 2).toInt() and 0xFF) shl 8) or
                            (inputBuffer.get(o + 3).toInt() and 0xFF)
                        mono += (raw.toDouble() * inv32).toFloat()
                    }
                    pushMonoSample(mono / channels)
                    pos += frameBytes
                }
            }
        }

        // Restore cursor and perform exact bit-transparent passthrough copy
        inputBuffer.position(startPos)
        val output = replaceOutputBuffer(remaining)
        output.put(inputBuffer)
        output.flip()
    }

    private fun pushMonoSample(sample: Float) {
        sampleRing[ringWritePos] = sample.coerceIn(-1.5f, 1.5f)
        ringWritePos = (ringWritePos + 1) and (FFT_SIZE - 1)
        framesSinceLastFft++
        if (framesSinceLastFft >= HOP_FRAMES) {
            framesSinceLastFft = 0
            computeAndPublishSpectrum()
        }
    }

    private fun computeAndPublishSpectrum() {
        // Gather Hann-windowed samples in chronological order with bit-reversal permutation
        var sumSq = 0f
        var readIdx = ringWritePos
        for (i in 0 until FFT_SIZE) {
            val raw = sampleRing[readIdx]
            sumSq += raw * raw
            val rev = bitRev[i]
            fftReal[rev] = raw * hannWindow[i]
            fftImag[rev] = 0f
            readIdx = (readIdx + 1) and (FFT_SIZE - 1)
        }
        val rms = sqrt(sumSq / FFT_SIZE).coerceIn(0f, 1f)

        // Iterative in-place Radix-2 Cooley-Tukey FFT (zero allocations)
        var size = 2
        while (size <= FFT_SIZE) {
            val half = size ushr 1
            val tableStep = FFT_SIZE / size
            var i = 0
            while (i < FFT_SIZE) {
                var k = 0
                for (j in i until i + half) {
                    val cosW = cosTable[k]
                    val sinW = sinTable[k]
                    val l = j + half
                    val tRe = fftReal[l] * cosW - fftImag[l] * sinW
                    val tIm = fftReal[l] * sinW + fftImag[l] * cosW
                    fftReal[l] = fftReal[j] - tRe
                    fftImag[l] = fftImag[j] - tIm
                    fftReal[j] += tRe
                    fftImag[j] += tIm
                    k += tableStep
                }
                i += size
            }
            size = size shl 1
        }

        val normFactor = 2.0f / FFT_SIZE.toFloat()
        for (k in 1 until FFT_SIZE / 2) {
            val re = fftReal[k]
            val im = fftImag[k]
            magnitudes[k] = sqrt(re * re + im * im) * normFactor
        }

        // Aggregate 32 logarithmic bands with perceptual pink-noise tilt + adaptive ceiling
        var frameMax = 0f
        for (b in 0 until BAND_COUNT) {
            val s = bandStartBin[b]
            val e = bandEndBin[b]
            var peakMag = 0f
            var avgMag = 0f
            var count = 0
            for (bin in s..e) {
                val m = magnitudes[bin]
                if (m > peakMag) peakMag = m
                avgMag += m
                count++
            }
            val combined = if (count > 0) (peakMag * 0.65f + (avgMag / count) * 0.35f) else 0f
            // Perceptual high-frequency tilt so vocals, guitars & cymbals stay vivid alongside bass
            val tilt = 1f + (b.toFloat() / BAND_COUNT.toFloat()).pow(1.25f) * 3.2f
            val logScaled = (ln(1f + combined * tilt * 34f) / ln(35f)).coerceIn(0f, 1.5f)
            bandValues[b] = logScaled
            if (logScaled > frameMax) frameMax = logScaled
        }

        // Smooth dynamic Auto-Gain Ceiling (fast attack, gentle slow release)
        if (frameMax > runningPeakCeiling) {
            runningPeakCeiling = runningPeakCeiling * 0.72f + frameMax * 0.28f
        } else {
            runningPeakCeiling = (runningPeakCeiling * 0.994f).coerceAtLeast(0.24f)
        }
        val gainScale = (1f / runningPeakCeiling.coerceAtLeast(0.24f)).coerceIn(0.65f, 3.4f)

        var bassSum = 0f
        var midSum = 0f
        var highSum = 0f
        for (b in 0 until BAND_COUNT) {
            val v = (bandValues[b] * gainScale).coerceIn(0f, 1f)
            // Soft noise gate so quiet intros stay clean
            val gated = if (v < 0.045f) 0f else ((v - 0.045f) / 0.955f).pow(1.08f)
            bandValues[b] = gated
            when {
                b < 5 -> bassSum += gated
                b < 18 -> midSum += gated
                else -> highSum += gated
            }
        }

        val bassEnergy = (bassSum / 5f).coerceIn(0f, 1f)
        val midEnergy = (midSum / 13f).coerceIn(0f, 1f)
        val highEnergy = (highSum / 14f).coerceIn(0f, 1f)

        // Real-time kick / bass transient detector (positive spectral flux)
        val flux = (bassEnergy - smoothedBassAvg).coerceAtLeast(0f)
        smoothedBassAvg = smoothedBassAvg * 0.84f + bassEnergy * 0.16f
        val beatPunch = (flux * 2.8f + bassEnergy * 0.35f).coerceIn(0f, 1f)

        val playAtMs = SystemClock.elapsedRealtime() + AudraEngineBridge.visualizerLatencyMs
        AudraEngineBridge.publishSpectrumFrame(
            playAtMs = playAtMs,
            bands = bandValues,
            bass = bassEnergy,
            mid = midEnergy,
            high = highEnergy,
            beatPunch = beatPunch,
            rms = (rms * 3.2f).coerceIn(0f, 1f)
        )
    }

    override fun onFlush() {
        sampleRing.fill(0f)
        ringWritePos = 0
        framesSinceLastFft = 0
        smoothedBassAvg = 0f
        AudraEngineBridge.clearSpectrum()
    }

    override fun onReset() {
        sampleRing.fill(0f)
        ringWritePos = 0
        framesSinceLastFft = 0
        runningPeakCeiling = 0.28f
        smoothedBassAvg = 0f
        AudraEngineBridge.clearSpectrum()
    }
}
