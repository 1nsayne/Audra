package com.audra.music.data.downloads

import android.content.Context
import android.net.Uri
import android.util.Log
import com.audra.music.data.model.AudioFormatInfo
import com.audra.music.data.model.QualityTier
import com.audra.music.data.remote.AudraNewPipeDownloader
import com.audra.music.data.remote.ResolvedAudioStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.Collections
import java.util.concurrent.TimeUnit

data class PrefetchedAudioFile(
    val fileUri: String,
    val formatInfo: AudioFormatInfo,
    val durationSec: Int,
    val loudnessDb: Float? = null
)

/**
 * Spotify-style background queue audio pre-cache (bounded LRU disk cache in `cacheDir`).
 * Pre-downloads full audio for the next 5 queued songs while a track is playing so:
 *  - Skipping to the next song starts in 0ms with zero rebuffering
 *  - Up to 5 upcoming songs keep playing smoothly even with no internet or unstable signal
 */
class QueuePrefetchCacheManager(
    context: Context,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectionPool(ConnectionPool(6, 5, TimeUnit.MINUTES))
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
) {
    companion object {
        private const val TAG = "AudraQueueCache"
        private const val MIN_VALID_AUDIO_BYTES = 16L * 1024L
    }

    @Volatile
    private var maxCacheBytes: Long = 512L * 1024L * 1024L
    @Volatile
    private var maxCachedTracks: Int = 80

    fun setMaxCacheLimitMb(limitMb: Int) {
        val clamped = limitMb.coerceIn(128, 2048)
        maxCacheBytes = clamped.toLong() * 1024L * 1024L
        maxCachedTracks = (clamped / 6).coerceIn(20, 320)
        evictIfNeeded("")
        refreshCachedIndex()
    }

    private val cacheDir = File(context.cacheDir, "audra_queue_prefetch").apply { mkdirs() }
    private val inFlightKeys = Collections.synchronizedSet(mutableSetOf<String>())

    private val _cachedVideoIds = MutableStateFlow<Set<String>>(emptySet())
    val cachedVideoIds: StateFlow<Set<String>> = _cachedVideoIds.asStateFlow()

    init {
        refreshCachedIndex()
    }

    private fun safeKey(videoId: String): String =
        videoId.replace(Regex("[^a-zA-Z0-9_-]"), "_")

    fun isCached(videoId: String): Boolean = videoId in _cachedVideoIds.value

    fun clearAll(): Long {
        var freedBytes = 0L
        cacheDir.listFiles()?.forEach { f ->
            if (f.isFile) {
                val len = f.length()
                if (f.delete()) freedBytes += len
            }
        }
        _cachedVideoIds.value = emptySet()
        return freedBytes
    }

    fun getCachedAudio(videoId: String): PrefetchedAudioFile? {
        val key = safeKey(videoId)
        val metaFile = File(cacheDir, "$key.meta")
        val audioFile = listOf("webm", "m4a", "mp3", "opus")
            .map { File(cacheDir, "$key.$it") }
            .firstOrNull { it.exists() && it.length() >= MIN_VALID_AUDIO_BYTES }
            ?: return null

        // Touch for LRU recency
        val now = System.currentTimeMillis()
        audioFile.setLastModified(now)
        if (metaFile.exists()) metaFile.setLastModified(now)

        val meta = runCatching {
            if (metaFile.exists()) JSONObject(metaFile.readText()) else null
        }.getOrNull()

        val isWebm = audioFile.extension.equals("webm", ignoreCase = true)
        val codec = meta?.optString("codec")?.takeIf { it.isNotBlank() } ?: if (isWebm) "OPUS" else "AAC"
        val sampleRate = meta?.optInt("sampleRateHz", if (isWebm) 48000 else 44100) ?: 48000
        val bitrate = meta?.optInt("bitrateKbps", 140) ?: 140
        val duration = meta?.optInt("durationSec", 0) ?: 0
        val loudnessDb = meta?.optDouble("loudnessDb", Double.NaN)
            ?.takeIf { !it.isNaN() && it.isFinite() }
            ?.toFloat()

        return PrefetchedAudioFile(
            fileUri = Uri.fromFile(audioFile).toString(),
            formatInfo = AudioFormatInfo(
                codec = codec,
                bitDepth = null,
                sampleRateHz = sampleRate,
                bitrateKbps = bitrate,
                qualityTier = if (codec == "OPUS" || bitrate >= 160) QualityTier.HIGH_RES_STREAM else QualityTier.STANDARD,
                bitPerfectEligible = false
            ),
            durationSec = duration,
            loudnessDb = loudnessDb
        )
    }

    suspend fun prefetch(videoId: String, stream: ResolvedAudioStream): Boolean = withContext(Dispatchers.IO) {
        if (stream.mimeType.contains("mpegURL", ignoreCase = true)) return@withContext false
        if (getCachedAudio(videoId) != null) return@withContext true

        val key = safeKey(videoId)
        if (!inFlightKeys.add(key)) return@withContext false

        val ext = stream.fileExtension.ifBlank { "m4a" }
        val destFile = File(cacheDir, "$key.$ext")
        val partFile = File(cacheDir, "$key.part")
        val metaFile = File(cacheDir, "$key.meta")

        try {
            val req = Request.Builder()
                .url(stream.streamUrl)
                .header("User-Agent", AudraNewPipeDownloader.DEFAULT_USER_AGENT)
                .build()

            val ok = httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use false
                val body = resp.body ?: return@use false
                val buffer = ByteArray(32 * 1024)
                body.byteStream().use { input ->
                    FileOutputStream(partFile).use { output ->
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val n = input.read(buffer)
                            if (n == -1) break
                            output.write(buffer, 0, n)
                        }
                    }
                }
                if (partFile.length() >= MIN_VALID_AUDIO_BYTES) {
                    if (destFile.exists()) destFile.delete()
                    val renamed = partFile.renameTo(destFile)
                    if (renamed) {
                        val meta = JSONObject().apply {
                            put("videoId", videoId)
                            put("codec", stream.formatInfo.codec)
                            put("sampleRateHz", stream.formatInfo.sampleRateHz)
                            put("bitrateKbps", stream.formatInfo.bitrateKbps)
                            put("durationSec", stream.durationSec)
                            stream.loudnessDb?.takeIf { it.isFinite() }?.let {
                                put("loudnessDb", it.toDouble())
                            }
                        }
                        metaFile.writeText(meta.toString())
                    }
                    renamed
                } else {
                    partFile.delete()
                    false
                }
            }

            if (ok) {
                Log.d(TAG, "Pre-cached queue track $videoId (${destFile.length() / 1024} KB)")
                evictIfNeeded(keepKey = key)
                refreshCachedIndex()
            }
            ok
        } catch (t: Throwable) {
            partFile.delete()
            false
        } finally {
            inFlightKeys.remove(key)
        }
    }

    private fun evictIfNeeded(keepKey: String) {
        val audioFiles = cacheDir.listFiles()
            ?.filter { it.isFile && it.extension in setOf("webm", "m4a", "mp3", "opus") }
            ?.sortedBy { it.lastModified() }
            ?.toMutableList()
            ?: return

        var totalBytes = audioFiles.sumOf { it.length() }
        val iter = audioFiles.iterator()
        while (iter.hasNext() && (audioFiles.size > maxCachedTracks || totalBytes > maxCacheBytes)) {
            val oldest = iter.next()
            if (oldest.nameWithoutExtension == keepKey) continue
            totalBytes -= oldest.length()
            val meta = File(cacheDir, "${oldest.nameWithoutExtension}.meta")
            oldest.delete()
            meta.delete()
            iter.remove()
        }
    }

    private fun refreshCachedIndex() {
        val ids = cacheDir.listFiles()
            ?.filter { it.isFile && it.extension in setOf("webm", "m4a", "mp3", "opus") && it.length() >= MIN_VALID_AUDIO_BYTES }
            ?.map { f ->
                val metaFile = File(cacheDir, "${f.nameWithoutExtension}.meta")
                runCatching {
                    if (metaFile.exists()) JSONObject(metaFile.readText()).optString("videoId").takeIf { it.isNotBlank() }
                    else null
                }.getOrNull() ?: f.nameWithoutExtension
            }
            ?.toSet()
            ?: emptySet()
        _cachedVideoIds.value = ids
    }
}
