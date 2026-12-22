package com.audra.music.player

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Build
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.tan

/**
 * Pure-Kotlin **EBU R128 / ITU-R BS.1770-4** loudness analyzer with a persistent on-disk cache.
 *
 * Uses the exact same perceptual loudness standard as `ffmpeg-normalize`, Spotify, Apple Music,
 * and YouTube Music — without bundling FFmpeg or re-encoding any files:
 * 1. Exact sample-rate-adaptive **K-weighting** (Stage 1 pre-filter +4 dB high-shelf @ 1681.97 Hz
 *    + Stage 2 RLB high-pass @ 38.14 Hz) so bass-heavy and vocal/acoustic tracks match human hearing.
 * 2. Official **2-stage EBU R128 gating** (-70 LUFS absolute gate + -10 LU relative gate) over
 *    400ms K-weighted blocks sampled across 5 points of the song's body (15%–85%).
 * 3. **Peak-aware headroom guard** (ReplayGain-style clipping prevention) so quiet tracks are
 *    never boosted past clean distortion-free headroom.
 * 4. Outputs a single constant YouTube-compatible `loudnessDb` (Integrated LUFS + 14.0) cached
 *    permanently in `loudness_cache_v3_r128.json` for 0ms instant lookup on future plays.
 */
class TrackLoudnessAnalyzer(context: Context) {

    companion object {
        private const val TAG = "AudraR128Scan"
        private const val CACHE_FILE_NAME = "loudness_cache_v3_r128.json"
        private const val MAX_CACHE_ENTRIES = 2500
        private const val MAX_SCAN_WALL_MS = 1_800L
        private const val SAMPLE_WINDOW_US = 460_000L // ~460ms decoded per point (warmup + 400ms ITU block)
        private const val ABSOLUTE_GATE_LUFS = -70.0
        private const val RELATIVE_GATE_OFFSET_LU = 10.0
        private const val YOUTUBE_LUFS_REFERENCE = -14.0
        private const val TARGET_OFFSET_DB = 0.5f // Matches AudraLoudnessAudioProcessor (-13.5 LUFS target)
    }

    private val appContext = context.applicationContext
    private val cacheFile = File(appContext.filesDir, CACHE_FILE_NAME)
    private val memoryCache = ConcurrentHashMap<String, Float>()
    private val writeLock = Any()

    init {
        loadCacheFromDisk()
    }

    fun getCachedLoudnessDb(mediaUri: String?): Float? {
        if (mediaUri.isNullOrBlank()) return null
        return memoryCache[mediaUri]?.takeIf { it.isFinite() }
    }

    fun cacheLoudnessDb(mediaUri: String?, loudnessDb: Float?) {
        if (mediaUri.isNullOrBlank() || loudnessDb == null || !loudnessDb.isFinite()) return
        val clamped = loudnessDb.coerceIn(-20f, 12f)
        val prev = memoryCache.put(mediaUri, clamped)
        if (prev == null || abs(prev - clamped) > 0.05f) {
            persistCacheToDisk()
        }
    }

    suspend fun measureOrGetLoudnessDb(
        mediaUri: String,
        hintDurationSec: Int = 0
    ): Float? = withContext(Dispatchers.IO) {
        getCachedLoudnessDb(mediaUri)?.let { return@withContext it }
        val measured = runCatching {
            scanFileR128LoudnessDb(mediaUri, hintDurationSec)
        }.onFailure { e ->
            Log.d(TAG, "R128 scan skipped for $mediaUri: ${e.message}")
        }.getOrNull()

        if (measured != null && measured.isFinite()) {
            cacheLoudnessDb(mediaUri, measured)
        }
        measured
    }

    private fun scanFileR128LoudnessDb(mediaUri: String, hintDurationSec: Int): Float? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        val startWallMs = System.currentTimeMillis()

        try {
            val uri = Uri.parse(mediaUri)
            if (uri.scheme.equals("file", ignoreCase = true) && !uri.path.isNullOrBlank()) {
                extractor.setDataSource(uri.path!!)
            } else {
                extractor.setDataSource(appContext, uri, null)
            }

            var audioTrackIndex = -1
            var trackFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/", ignoreCase = true)) {
                    audioTrackIndex = i
                    trackFormat = fmt
                    break
                }
            }
            if (audioTrackIndex < 0 || trackFormat == null) return null

            extractor.selectTrack(audioTrackIndex)
            val mime = trackFormat.getString(MediaFormat.KEY_MIME).orEmpty()
            var sampleRate = runCatching {
                if (trackFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                    trackFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                } else 44_100
            }.getOrDefault(44_100).coerceIn(8_000, 384_000)

            var channels = runCatching {
                if (trackFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                    trackFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                } else 2
            }.getOrDefault(2).coerceIn(1, 8)

            val durationUs = runCatching {
                if (trackFormat.containsKey(MediaFormat.KEY_DURATION)) {
                    trackFormat.getLong(MediaFormat.KEY_DURATION)
                } else 0L
            }.getOrDefault(0L).takeIf { it > 0L } ?: (hintDurationSec.coerceAtLeast(10) * 1_000_000L)

            val samplePointsUs = when {
                durationUs >= 22_000_000L -> longArrayOf(
                    (durationUs * 0.15).toLong(),
                    (durationUs * 0.32).toLong(),
                    (durationUs * 0.50).toLong(),
                    (durationUs * 0.68).toLong(),
                    (durationUs * 0.85).toLong()
                )
                durationUs >= 8_000_000L -> longArrayOf(
                    (durationUs * 0.25).toLong(),
                    (durationUs * 0.55).toLong(),
                    (durationUs * 0.80).toLong()
                )
                else -> longArrayOf(0L)
            }

            val accumulator = R128BlockAccumulator(sampleRate, channels)

            if (mime.equals(MediaFormat.MIMETYPE_AUDIO_RAW, ignoreCase = true)) {
                val pcmEncoding = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
                    trackFormat.containsKey(MediaFormat.KEY_PCM_ENCODING)
                ) {
                    trackFormat.getInteger(MediaFormat.KEY_PCM_ENCODING)
                } else {
                    AudioFormat.ENCODING_PCM_16BIT
                }
                val buf = ByteBuffer.allocate(65536).order(ByteOrder.LITTLE_ENDIAN)
                for (seekUs in samplePointsUs) {
                    if (System.currentTimeMillis() - startWallMs > MAX_SCAN_WALL_MS) break
                    extractor.seekTo(seekUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                    accumulator.resetForNewWindow()
                    val firstPts = extractor.sampleTime.coerceAtLeast(0L)
                    var reads = 0
                    while (reads < 28 && System.currentTimeMillis() - startWallMs <= MAX_SCAN_WALL_MS) {
                        buf.clear()
                        val size = extractor.readSampleData(buf, 0)
                        if (size <= 0) break
                        buf.limit(size)
                        accumulator.feedPcm(buf, pcmEncoding)
                        val pts = extractor.sampleTime
                        if (!extractor.advance()) break
                        reads++
                        if (pts - firstPts >= SAMPLE_WINDOW_US) break
                    }
                    accumulator.flushPartialWindow()
                }
            } else {
                codec = MediaCodec.createDecoderByType(mime)
                codec.configure(trackFormat, null, null, 0)
                codec.start()

                val bufferInfo = MediaCodec.BufferInfo()
                var outputPcmEncoding = AudioFormat.ENCODING_PCM_16BIT

                for (seekUs in samplePointsUs) {
                    if (System.currentTimeMillis() - startWallMs > MAX_SCAN_WALL_MS) break
                    extractor.seekTo(seekUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                    codec.flush()
                    accumulator.resetForNewWindow()

                    var windowStartPts = -1L
                    var inputDone = false
                    var iterations = 0

                    while (iterations < 100 && System.currentTimeMillis() - startWallMs <= MAX_SCAN_WALL_MS) {
                        iterations++
                        if (!inputDone) {
                            val inIdx = codec.dequeueInputBuffer(5_000L)
                            if (inIdx >= 0) {
                                val inBuf = codec.getInputBuffer(inIdx)
                                if (inBuf != null) {
                                    val sampleSize = extractor.readSampleData(inBuf, 0)
                                    if (sampleSize < 0) {
                                        codec.queueInputBuffer(
                                            inIdx, 0, 0, 0L,
                                            MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                        )
                                        inputDone = true
                                    } else {
                                        val pts = extractor.sampleTime.coerceAtLeast(0L)
                                        if (windowStartPts < 0L) windowStartPts = pts
                                        codec.queueInputBuffer(inIdx, 0, sampleSize, pts, 0)
                                        extractor.advance()
                                        if (pts - windowStartPts >= SAMPLE_WINDOW_US) {
                                            inputDone = true
                                        }
                                    }
                                }
                            }
                        }

                        val outIdx = codec.dequeueOutputBuffer(bufferInfo, 5_000L)
                        when {
                            outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                                val outFmt = codec.outputFormat
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
                                    outFmt.containsKey(MediaFormat.KEY_PCM_ENCODING)
                                ) {
                                    outputPcmEncoding = outFmt.getInteger(MediaFormat.KEY_PCM_ENCODING)
                                }
                                val newSr = runCatching {
                                    if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                                        outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                                    } else sampleRate
                                }.getOrDefault(sampleRate)
                                val newCh = runCatching {
                                    if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                                        outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                                    } else channels
                                }.getOrDefault(channels)
                                if (newSr != sampleRate || newCh != channels) {
                                    sampleRate = newSr.coerceIn(8_000, 384_000)
                                    channels = newCh.coerceIn(1, 8)
                                    accumulator.reconfigure(sampleRate, channels)
                                }
                            }
                            outIdx >= 0 -> {
                                val outBuf = codec.getOutputBuffer(outIdx)
                                if (outBuf != null && bufferInfo.size > 0) {
                                    val slice = outBuf.duplicate().order(ByteOrder.nativeOrder())
                                    slice.position(bufferInfo.offset)
                                    slice.limit(bufferInfo.offset + bufferInfo.size)
                                    accumulator.feedPcm(slice, outputPcmEncoding)
                                }
                                codec.releaseOutputBuffer(outIdx, false)
                                if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                    break
                                }
                                if (windowStartPts >= 0L &&
                                    bufferInfo.presentationTimeUs - windowStartPts >= SAMPLE_WINDOW_US
                                ) {
                                    break
                                }
                            }
                            outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                                if (inputDone) break
                            }
                        }
                    }
                    accumulator.flushPartialWindow()
                }
            }

            val integratedLufs = accumulator.computeIntegratedLufs() ?: return null
            // Convert true EBU R128 LUFS directly into YouTube's loudnessDb scale (LUFS - (-14))
            val r128LoudnessDb = (integratedLufs - YOUTUBE_LUFS_REFERENCE)
                .toFloat()
                .coerceIn(-18f, 10f)

            // Peak-aware ReplayGain-style clipping guard: keep headroom clean so audio never distorts
            val measuredPeak = accumulator.maxSamplePeak.coerceIn(0.05f, 1.5f)
            val peakHeadroomDb = (20.0 * log10(1.02 / measuredPeak.toDouble())).toFloat()
            val minSafeLoudnessDb = TARGET_OFFSET_DB - peakHeadroomDb
            return maxOf(r128LoudnessDb, minSafeLoudnessDb).coerceIn(-18f, 10f)
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    /**
     * ITU-R BS.1770-4 K-weighted 400ms block energy accumulator + 2-stage EBU R128 gating.
     */
    private class R128BlockAccumulator(
        initialSampleRate: Int,
        initialChannels: Int
    ) {
        private var sampleRate = initialSampleRate
        private var channels = initialChannels
        private var blockFramesTarget = (initialSampleRate * 0.4).toInt().coerceAtLeast(1024)
        private var warmupFramesTarget = (initialSampleRate * 0.04).toInt().coerceAtLeast(128)

        // Stage 1 (pre-filter high-shelf) & Stage 2 (RLB high-pass) biquad coefficients
        private var s1b0 = 1.0; private var s1b1 = 0.0; private var s1b2 = 0.0
        private var s1a1 = 0.0; private var s1a2 = 0.0
        private var s2b0 = 1.0; private var s2b1 = 0.0; private var s2b2 = 0.0
        private var s2a1 = 0.0; private var s2a2 = 0.0

        // Per-channel Direct Form II Transposed filter states (zero allocations per sample)
        private var s1z1 = DoubleArray(initialChannels)
        private var s1z2 = DoubleArray(initialChannels)
        private var s2z1 = DoubleArray(initialChannels)
        private var s2z2 = DoubleArray(initialChannels)

        private var chEnergySum = DoubleArray(initialChannels)
        private var framesInBlock = 0
        private var warmupFramesLeft = 0

        // Completed ITU-R BS.1770 400ms weighted block energies (z_block)
        private val blockEnergies = ArrayList<Double>(32)
        var maxSamplePeak: Float = 0f
            private set

        init {
            computeKWeightingCoefficients(initialSampleRate)
        }

        fun reconfigure(newSampleRate: Int, newChannels: Int) {
            sampleRate = newSampleRate
            channels = newChannels
            blockFramesTarget = (newSampleRate * 0.4).toInt().coerceAtLeast(1024)
            warmupFramesTarget = (newSampleRate * 0.04).toInt().coerceAtLeast(128)
            s1z1 = DoubleArray(newChannels)
            s1z2 = DoubleArray(newChannels)
            s2z1 = DoubleArray(newChannels)
            s2z2 = DoubleArray(newChannels)
            chEnergySum = DoubleArray(newChannels)
            computeKWeightingCoefficients(newSampleRate)
            resetForNewWindow()
        }

        fun resetForNewWindow() {
            s1z1.fill(0.0)
            s1z2.fill(0.0)
            s2z1.fill(0.0)
            s2z2.fill(0.0)
            chEnergySum.fill(0.0)
            framesInBlock = 0
            warmupFramesLeft = warmupFramesTarget
        }

        /**
         * Exact bilinear-transformed ITU-R BS.1770-4 K-weighting coefficients for any sample rate
         * (44.1 kHz, 48 kHz, 88.2 kHz, 96 kHz, 192 kHz, etc.).
         */
        private fun computeKWeightingCoefficients(fs: Int) {
            val sr = fs.toDouble().coerceAtLeast(8000.0)

            // Stage 1: Acoustic head-related pre-filter (+4 dB high-shelf @ 1681.97 Hz)
            val f0Pre = 1681.974450955533
            val gDb = 3.999843853973347
            val qPre = 0.7071752369554196
            val kPre = tan(PI * f0Pre / sr)
            val vh = 10.0.pow(gDb / 20.0)
            val vb = vh.pow(0.4996667741545416)
            val a0Pre = 1.0 + kPre / qPre + kPre * kPre
            s1b0 = (vh + vb * kPre / qPre + kPre * kPre) / a0Pre
            s1b1 = 2.0 * (kPre * kPre - vh) / a0Pre
            s1b2 = (vh - vb * kPre / qPre + kPre * kPre) / a0Pre
            s1a1 = 2.0 * (kPre * kPre - 1.0) / a0Pre
            s1a2 = (1.0 - kPre / qPre + kPre * kPre) / a0Pre

            // Stage 2: RLB weighting high-pass filter (~38.14 Hz)
            val f0Rlb = 38.13547087602444
            val qRlb = 0.5003270373238773
            val kRlb = tan(PI * f0Rlb / sr)
            val a0Rlb = 1.0 + kRlb / qRlb + kRlb * kRlb
            s2b0 = 1.0 / a0Rlb
            s2b1 = -2.0 / a0Rlb
            s2b2 = 1.0 / a0Rlb
            s2a1 = 2.0 * (kRlb * kRlb - 1.0) / a0Rlb
            s2a2 = (1.0 - kRlb / qRlb + kRlb * kRlb) / a0Rlb
        }

        fun feedPcm(buf: ByteBuffer, pcmEncoding: Int) {
            val ch = channels
            val start = buf.position()
            val end = buf.limit()
            val bytesPerSample = when (pcmEncoding) {
                AudioFormat.ENCODING_PCM_8BIT -> 1
                AudioFormat.ENCODING_PCM_24BIT_PACKED -> 3
                AudioFormat.ENCODING_PCM_32BIT, AudioFormat.ENCODING_PCM_FLOAT -> 4
                else -> 2
            }
            val frameBytes = ch * bytesPerSample
            if (frameBytes <= 0 || end - start < frameBytes) return

            val inv8 = 1.0 / 128.0
            val inv16 = 1.0 / 32768.0
            val inv24 = 1.0 / 8388608.0
            val inv32 = 1.0 / 2147483648.0

            var pos = start
            while (pos + frameBytes <= end) {
                val isWarmup = warmupFramesLeft > 0
                if (isWarmup) warmupFramesLeft--

                for (c in 0 until ch) {
                    val sample = when (pcmEncoding) {
                        AudioFormat.ENCODING_PCM_FLOAT -> {
                            val v = buf.getFloat(pos).toDouble()
                            pos += 4
                            v
                        }
                        AudioFormat.ENCODING_PCM_24BIT_PACKED -> {
                            val raw = (buf.get(pos).toInt() and 0xFF) or
                                ((buf.get(pos + 1).toInt() and 0xFF) shl 8) or
                                (buf.get(pos + 2).toInt() shl 16)
                            pos += 3
                            raw.toDouble() * inv24
                        }
                        AudioFormat.ENCODING_PCM_32BIT -> {
                            val v = buf.getInt(pos).toDouble() * inv32
                            pos += 4
                            v
                        }
                        AudioFormat.ENCODING_PCM_8BIT -> {
                            val v = ((buf.get(pos).toInt() and 0xFF) - 128) * inv8
                            pos += 1
                            v
                        }
                        else -> {
                            val v = buf.getShort(pos).toDouble() * inv16
                            pos += 2
                            v
                        }
                    }

                    val a = abs(sample).toFloat()
                    if (a > maxSamplePeak) maxSamplePeak = a

                    // Stage 1: High-shelf pre-filter (Direct Form II Transposed)
                    val y1 = s1b0 * sample + s1z1[c]
                    s1z1[c] = s1b1 * sample - s1a1 * y1 + s1z2[c]
                    s1z2[c] = s1b2 * sample - s1a2 * y1

                    // Stage 2: RLB high-pass filter (Direct Form II Transposed)
                    val y2 = s2b0 * y1 + s2z1[c]
                    s2z1[c] = s2b1 * y1 - s2a1 * y2 + s2z2[c]
                    s2z2[c] = s2b2 * y1 - s2a2 * y2

                    if (!isWarmup) {
                        chEnergySum[c] += y2 * y2
                    }
                }

                if (!isWarmup) {
                    framesInBlock++
                    if (framesInBlock >= blockFramesTarget) {
                        commitBlock()
                    }
                }
            }
        }

        fun flushPartialWindow() {
            // Accept partial trailing window if at least 200ms of K-weighted audio was measured
            if (framesInBlock >= blockFramesTarget / 2) {
                commitBlock()
            } else {
                chEnergySum.fill(0.0)
                framesInBlock = 0
            }
        }

        private fun commitBlock() {
            val n = framesInBlock.toDouble()
            if (n <= 0.0) return
            // ITU-R BS.1770-4 channel weighting (mono scaled x2 so dual-mono stereo & mono read identically;
            // stereo L/R = 1.0 each; surround Ls/Rs = 1.41; LFE ch index 3 excluded)
            var zBlock = 0.0
            if (channels == 1) {
                zBlock = 2.0 * (chEnergySum[0] / n)
            } else {
                for (c in 0 until channels) {
                    val weight = when {
                        channels >= 6 && c == 3 -> 0.0  // LFE excluded per BS.1770-4
                        channels >= 5 && (c == 4 || c == 5) -> 1.41
                        else -> 1.0
                    }
                    zBlock += weight * (chEnergySum[c] / n)
                }
            }
            if (zBlock > 1e-12 && zBlock.isFinite()) {
                blockEnergies.add(zBlock)
            }
            chEnergySum.fill(0.0)
            framesInBlock = 0
        }

        /**
         * Official 2-stage EBU R128 gating:
         *  1. Absolute gate at -70 LUFS
         *  2. Relative gate at (ungated_LUFS - 10 LU)
         */
        fun computeIntegratedLufs(): Double? {
            if (blockEnergies.isEmpty()) return null

            // Stage 1: Absolute gate > -70 LUFS
            val aboveAbs = blockEnergies.filter { z ->
                (-0.691 + 10.0 * log10(z)) > ABSOLUTE_GATE_LUFS
            }
            if (aboveAbs.isEmpty()) return null

            val meanAbs = aboveAbs.sum() / aboveAbs.size
            val ungatedLufs = -0.691 + 10.0 * log10(meanAbs)
            val relativeThreshold = ungatedLufs - RELATIVE_GATE_OFFSET_LU

            // Stage 2: Relative gate > (ungatedLufs - 10 LU)
            val aboveRel = aboveAbs.filter { z ->
                (-0.691 + 10.0 * log10(z)) > relativeThreshold
            }
            val finalBlocks = if (aboveRel.isNotEmpty()) aboveRel else aboveAbs
            val meanFinal = finalBlocks.sum() / finalBlocks.size
            if (meanFinal <= 1e-12) return null

            return -0.691 + 10.0 * log10(meanFinal)
        }
    }

    private fun loadCacheFromDisk() {
        runCatching {
            if (!cacheFile.exists()) return
            val json = JSONObject(cacheFile.readText())
            val keys = json.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = json.optDouble(k, Double.NaN)
                if (!v.isNaN() && v.isFinite()) {
                    memoryCache[k] = v.toFloat()
                }
            }
        }
    }

    private fun persistCacheToDisk() {
        synchronized(writeLock) {
            runCatching {
                val entries = memoryCache.entries.toList().takeLast(MAX_CACHE_ENTRIES)
                val obj = JSONObject()
                for ((k, v) in entries) {
                    obj.put(k, v.toDouble())
                }
                val tmp = File(appContext.filesDir, "$CACHE_FILE_NAME.tmp")
                tmp.writeText(obj.toString())
                if (!tmp.renameTo(cacheFile)) {
                    tmp.copyTo(cacheFile, overwrite = true)
                    tmp.delete()
                }
            }
        }
    }
}
