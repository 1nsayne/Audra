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
import kotlin.math.log10
import kotlin.math.sqrt

/**
 * Fast, offline multi-point loudness analyzer with a persistent on-disk JSON cache.
 *
 * Measures a local or offline audio file (`.mp3`, `.flac`, `.wav`, `.m4a`, `.opus`, `.ogg`,
 * `.aac`, `.alac`) across 4 representative slices of the song's main body (20%, 40%, 60%, 80%),
 * applies ITU-R BS.1770-style silence & upper-energy gating, and outputs a single constant
 * YouTube-equivalent `loudnessDb` (relative to -14 LUFS).
 *
 * Results are cached on disk (`loudness_cache.json`) so every subsequent play is 0ms instant
 * and 100% rock-steady from start to finish.
 */
class TrackLoudnessAnalyzer(context: Context) {

    companion object {
        private const val TAG = "AudraLoudnessScan"
        private const val CACHE_FILE_NAME = "loudness_cache.json"
        private const val MAX_CACHE_ENTRIES = 2500
        private const val REFERENCE_MINUS_14_LUFS_RMS = 0.167
        private const val SILENCE_BLOCK_RMS = 0.015f
        private const val MAX_SCAN_WALL_MS = 1_600L
        private const val SAMPLE_WINDOW_US = 450_000L // ~450ms decoded per sample point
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
        if (prev == null || kotlin.math.abs(prev - clamped) > 0.05f) {
            persistCacheToDisk()
        }
    }

    suspend fun measureOrGetLoudnessDb(
        mediaUri: String,
        hintDurationSec: Int = 0
    ): Float? = withContext(Dispatchers.IO) {
        getCachedLoudnessDb(mediaUri)?.let { return@withContext it }
        val measured = runCatching {
            scanFileLoudnessDb(mediaUri, hintDurationSec)
        }.onFailure { e ->
            Log.d(TAG, "Loudness scan skipped for $mediaUri: ${e.message}")
        }.getOrNull()

        if (measured != null && measured.isFinite()) {
            cacheLoudnessDb(mediaUri, measured)
        }
        measured
    }

    private fun scanFileLoudnessDb(mediaUri: String, hintDurationSec: Int): Float? {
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
            val durationUs = runCatching {
                if (trackFormat.containsKey(MediaFormat.KEY_DURATION)) {
                    trackFormat.getLong(MediaFormat.KEY_DURATION)
                } else 0L
            }.getOrDefault(0L).takeIf { it > 0L } ?: (hintDurationSec.coerceAtLeast(10) * 1_000_000L)

            val samplePointsUs = if (durationUs >= 16_000_000L) {
                longArrayOf(
                    (durationUs * 0.20).toLong(),
                    (durationUs * 0.40).toLong(),
                    (durationUs * 0.60).toLong(),
                    (durationUs * 0.80).toLong()
                )
            } else if (durationUs >= 6_000_000L) {
                longArrayOf(
                    (durationUs * 0.25).toLong(),
                    (durationUs * 0.55).toLong()
                )
            } else {
                longArrayOf(0L)
            }

            val blockRmsValues = ArrayList<Float>(128)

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
                    val firstPts = extractor.sampleTime.coerceAtLeast(0L)
                    var reads = 0
                    while (reads < 24 && System.currentTimeMillis() - startWallMs <= MAX_SCAN_WALL_MS) {
                        buf.clear()
                        val size = extractor.readSampleData(buf, 0)
                        if (size <= 0) break
                        buf.limit(size)
                        collectBlockRms(buf, pcmEncoding, blockRmsValues)
                        val pts = extractor.sampleTime
                        if (!extractor.advance()) break
                        reads++
                        if (pts - firstPts >= SAMPLE_WINDOW_US) break
                    }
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

                    var windowStartPts = -1L
                    var inputDone = false
                    var iterations = 0

                    while (iterations < 90 && System.currentTimeMillis() - startWallMs <= MAX_SCAN_WALL_MS) {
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
                            }
                            outIdx >= 0 -> {
                                val outBuf = codec.getOutputBuffer(outIdx)
                                if (outBuf != null && bufferInfo.size > 0) {
                                    val slice = outBuf.duplicate().order(ByteOrder.nativeOrder())
                                    slice.position(bufferInfo.offset)
                                    slice.limit(bufferInfo.offset + bufferInfo.size)
                                    collectBlockRms(slice, outputPcmEncoding, blockRmsValues)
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
                }
            }

            if (blockRmsValues.isEmpty()) return null
            val audible = blockRmsValues.filter { it >= SILENCE_BLOCK_RMS }.sorted()
            val pool = if (audible.size >= 4) audible else blockRmsValues.sorted()
            if (pool.isEmpty()) return null

            // Upper-70% gated energy (ignores quiet silences/breaths, represents true song body loudness)
            val startIdx = (pool.size * 0.30).toInt().coerceIn(0, pool.lastIndex)
            var sumSq = 0.0
            var count = 0
            for (i in startIdx until pool.size) {
                val r = pool[i].toDouble()
                sumSq += r * r
                count++
            }
            if (count == 0) return null
            val gatedRms = sqrt(sumSq / count).coerceAtLeast(0.01)
            val loudnessDb = (20.0 * log10(gatedRms / REFERENCE_MINUS_14_LUFS_RMS))
                .toFloat()
                .coerceIn(-18f, 10f)
            return loudnessDb
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun collectBlockRms(buf: ByteBuffer, pcmEncoding: Int, out: MutableList<Float>) {
        val remaining = buf.remaining()
        if (remaining <= 0) return
        val start = buf.position()
        val end = buf.limit()

        var sumSq = 0.0
        var count = 0

        when (pcmEncoding) {
            AudioFormat.ENCODING_PCM_FLOAT -> {
                var pos = start
                while (pos + 4 <= end) {
                    val s = buf.getFloat(pos)
                    sumSq += (s * s).toDouble()
                    count++
                    pos += 4
                }
            }
            AudioFormat.ENCODING_PCM_24BIT_PACKED -> {
                val inv24 = 1f / 8388608f
                var pos = start
                while (pos + 3 <= end) {
                    val raw = (buf.get(pos).toInt() and 0xFF) or
                        ((buf.get(pos + 1).toInt() and 0xFF) shl 8) or
                        (buf.get(pos + 2).toInt() shl 16)
                    val s = raw.toFloat() * inv24
                    sumSq += (s * s).toDouble()
                    count++
                    pos += 3
                }
            }
            AudioFormat.ENCODING_PCM_32BIT -> {
                val inv32 = 1.0 / 2147483648.0
                var pos = start
                while (pos + 4 <= end) {
                    val s = buf.getInt(pos).toDouble() * inv32
                    sumSq += s * s
                    count++
                    pos += 4
                }
            }
            AudioFormat.ENCODING_PCM_8BIT -> {
                val inv8 = 1f / 128f
                var pos = start
                while (pos < end) {
                    val s = ((buf.get(pos).toInt() and 0xFF) - 128) * inv8
                    sumSq += (s * s).toDouble()
                    count++
                    pos += 1
                }
            }
            else -> {
                val inv16 = 1f / 32768f
                var pos = start
                while (pos + 2 <= end) {
                    val s = buf.getShort(pos).toFloat() * inv16
                    sumSq += (s * s).toDouble()
                    count++
                    pos += 2
                }
            }
        }

        if (count > 0) {
            out.add(sqrt(sumSq / count).toFloat())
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
