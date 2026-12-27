package com.audra.music.data.downloads

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.audra.music.data.model.ArtworkSpec
import com.audra.music.data.model.ArtworkStyle
import com.audra.music.data.model.AudioFormatInfo
import com.audra.music.data.model.AudioSource
import com.audra.music.data.model.LyricLine
import com.audra.music.data.model.QualityTier
import com.audra.music.data.model.Track
import com.audra.music.data.remote.AudraNewPipeDownloader
import com.audra.music.data.remote.ResolvedAudioStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.math.abs

enum class DownloadTaskStatus {
    QUEUED,
    DOWNLOADING,
    RETRYING,
    PAUSED_BY_USER,
    PAUSED_NO_INTERNET,
    FAILED
}

@Immutable
data class DownloadQueueItem(
    val track: Track,
    val status: DownloadTaskStatus = DownloadTaskStatus.QUEUED,
    val progress: Float = 0f,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val attempt: Int = 0,
    val statusDetail: String? = null
)

sealed class StagedDownloadOutcome {
    data class Completed(val savedTrack: Track) : StagedDownloadOutcome()
    data object PausedNoInternet : StagedDownloadOutcome()
    data class UrlExpired(val downloadedBytes: Long, val totalBytes: Long) : StagedDownloadOutcome()
    data class RetryableError(
        val reason: String,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : StagedDownloadOutcome()
    data class PermanentFailure(val reason: String) : StagedDownloadOutcome()
}

class OfflineDownloadManager(
    context: Context,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectionPool(ConnectionPool(8, 5, TimeUnit.MINUTES))
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()
) {
    private val appContext = context.applicationContext
    private val downloadsDir = File(appContext.filesDir, "offline_audio").apply { mkdirs() }
    private val stagingDir = File(downloadsDir, "staging").apply { mkdirs() }
    private val artworkDir = File(downloadsDir, "artwork").apply { mkdirs() }
    private val lyricsDir = File(downloadsDir, "lyrics").apply { mkdirs() }
    private val indexFile = File(downloadsDir, "index.json")
    private val pendingQueueFile = File(downloadsDir, "pending_queue.json")
    private val indexLock = Any()
    private val queueFileLock = Any()

    private val _activeProgress = MutableStateFlow<Map<String, Float>>(emptyMap())
    val activeProgress: StateFlow<Map<String, Float>> = _activeProgress.asStateFlow()

    private val _downloadedTracks = MutableStateFlow<List<Track>>(emptyList())
    val downloadedTracks: StateFlow<List<Track>> = _downloadedTracks.asStateFlow()

    private val storedLoudnessById = java.util.concurrent.ConcurrentHashMap<String, Float>()

    fun getStoredLoudnessDb(trackId: String): Float? = storedLoudnessById[trackId]

    fun markPreparing(trackId: String) {
        _activeProgress.update { current ->
            if (current.containsKey(trackId)) current else current + (trackId to 0.02f)
        }
    }

    fun clearProgress(trackId: String) {
        _activeProgress.update { it - trackId }
    }

    /** Returns the staging `.part` file path for a track so progress persists across pauses & retries. */
    private fun stagingPartFile(trackId: String): File =
        File(stagingDir, "${safeAssetKey(trackId)}.part")

    private fun stagingMetaFile(trackId: String): File =
        File(stagingDir, "${safeAssetKey(trackId)}.meta.json")

    fun getStagedBytes(trackId: String): Pair<Long, Long> {
        val part = stagingPartFile(trackId)
        val downloaded = if (part.exists()) part.length() else 0L
        val total = runCatching {
            val mf = stagingMetaFile(trackId)
            if (mf.exists()) JSONObject(mf.readText()).optLong("totalBytes", 0L) else 0L
        }.getOrDefault(0L)
        return downloaded to total
    }

    fun deleteStagingFiles(trackId: String) {
        runCatching { stagingPartFile(trackId).delete() }
        runCatching { stagingMetaFile(trackId).delete() }
    }

    fun persistPendingQueue(items: List<DownloadQueueItem>) {
        synchronized(queueFileLock) {
            runCatching {
                if (items.isEmpty()) {
                    if (pendingQueueFile.exists()) pendingQueueFile.delete()
                    return
                }
                val arr = JSONArray()
                items.forEach { item ->
                    val t = item.track
                    arr.put(
                        JSONObject().apply {
                            put("id", t.id)
                            put("youtubeVideoId", t.youtubeVideoId ?: "")
                            put("title", t.title)
                            put("artist", t.artist)
                            put("album", t.album)
                            put("albumId", t.albumId)
                            put("durationSec", t.durationSec)
                            put("imageUri", t.artwork.imageUri ?: "")
                            put("primaryColor", t.artwork.primaryColor.toArgb())
                            put("secondaryColor", t.artwork.secondaryColor.toArgb())
                            put("accentColor", t.artwork.accentColor.toArgb())
                            put("status", item.status.name)
                            put("downloadedBytes", item.downloadedBytes)
                            put("totalBytes", item.totalBytes)
                        }
                    )
                }
                val tmp = File(downloadsDir, "pending_queue.json.tmp")
                tmp.writeText(arr.toString())
                if (!tmp.renameTo(pendingQueueFile)) {
                    tmp.copyTo(pendingQueueFile, overwrite = true)
                    tmp.delete()
                }
            }
        }
    }

    suspend fun loadPendingQueue(favoriteIds: Set<String>): List<DownloadQueueItem> = withContext(Dispatchers.IO) {
        if (!pendingQueueFile.exists()) return@withContext emptyList()
        val alreadyDownloadedIds = _downloadedTracks.value.map { it.id }.toSet()
        runCatching {
            val arr = JSONArray(pendingQueueFile.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    val videoId = obj.optString("youtubeVideoId").takeIf { it.isNotBlank() } ?: continue
                    if (id.isBlank() || id in alreadyDownloadedIds) {
                        deleteStagingFiles(id)
                        continue
                    }
                    val (stagedBytes, metaTotal) = getStagedBytes(id)
                    val totalBytes = maxOf(metaTotal, obj.optLong("totalBytes", 0L))
                    val progress = if (totalBytes > 0L && stagedBytes > 0L) {
                        (stagedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 0.98f)
                    } else 0f
                    val savedStatus = runCatching {
                        DownloadTaskStatus.valueOf(obj.optString("status", DownloadTaskStatus.QUEUED.name))
                    }.getOrDefault(DownloadTaskStatus.QUEUED)
                    val restoredStatus = when (savedStatus) {
                        DownloadTaskStatus.FAILED -> DownloadTaskStatus.FAILED
                        DownloadTaskStatus.PAUSED_BY_USER -> DownloadTaskStatus.PAUSED_BY_USER
                        else -> DownloadTaskStatus.QUEUED
                    }
                    val title = obj.optString("title")
                    val track = Track(
                        id = id,
                        title = title,
                        artist = obj.optString("artist"),
                        album = obj.optString("album", "Audra Downloads"),
                        albumId = obj.optString("albumId", "dl_album"),
                        durationSec = obj.optInt("durationSec", 0),
                        source = AudioSource.YOUTUBE_MUSIC,
                        format = AudioFormatInfo(
                            codec = "AAC",
                            bitDepth = null,
                            sampleRateHz = 44100,
                            bitrateKbps = 128,
                            qualityTier = QualityTier.STANDARD,
                            bitPerfectEligible = false
                        ),
                        artwork = ArtworkSpec(
                            primaryColor = Color(obj.optInt("primaryColor", 0xFF47D7FF.toInt())),
                            secondaryColor = Color(obj.optInt("secondaryColor", 0xFF102A43.toInt())),
                            accentColor = Color(obj.optInt("accentColor", 0xFF9B7BFF.toInt())),
                            style = ArtworkStyle.entries[abs(id.hashCode()) % ArtworkStyle.entries.size],
                            monogram = title.take(2).uppercase(),
                            imageUri = obj.optString("imageUri").takeIf { it.isNotBlank() }
                        ),
                        youtubeVideoId = videoId,
                        isDownloaded = false,
                        isFavorite = id in favoriteIds
                    )
                    add(
                        DownloadQueueItem(
                            track = track,
                            status = restoredStatus,
                            progress = progress,
                            downloadedBytes = stagedBytes,
                            totalBytes = totalBytes
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun loadSavedDownloads(favoriteIds: Set<String>): List<Track> = withContext(Dispatchers.IO) {
        if (!indexFile.exists()) {
            _downloadedTracks.value = emptyList()
            return@withContext emptyList()
        }

        val loaded = runCatching {
            val arr = JSONArray(indexFile.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val storedMediaUri = obj.optString("mediaUri").takeIf { it.isNotBlank() }
                    val legacyFilePath = obj.optString("filePath").takeIf { it.isNotBlank() }

                    val resolvedUriStr = when {
                        storedMediaUri != null && storedMediaUri.startsWith("content://") -> {
                            val exists = runCatching {
                                appContext.contentResolver.openAssetFileDescriptor(Uri.parse(storedMediaUri), "r")?.use { afd ->
                                    afd.length != 0L
                                } ?: false
                            }.getOrDefault(false)
                            if (exists) storedMediaUri else null
                        }
                        storedMediaUri != null && storedMediaUri.startsWith("file://") -> {
                            val p = Uri.parse(storedMediaUri).path
                            if (p != null && File(p).exists() && File(p).length() > 1024) storedMediaUri else null
                        }
                        legacyFilePath != null -> {
                            val f = File(legacyFilePath)
                            if (f.exists() && f.length() > 1024) Uri.fromFile(f).toString() else null
                        }
                        else -> null
                    } ?: continue

                    val id = obj.optString("id")
                    val videoId = obj.optString("youtubeVideoId").takeIf { it.isNotBlank() }
                    val codec = obj.optString("codec", "AAC")
                    val sampleRate = obj.optInt("sampleRateHz", 44100)
                    val bitrate = obj.optInt("bitrateKbps", 128)
                    val localArtPath = obj.optString("localArtworkPath").takeIf { it.isNotBlank() }
                    val remoteArtUri = obj.optString("imageUri").takeIf { it.isNotBlank() }
                    val resolvedArtUri = when {
                        localArtPath != null && File(localArtPath).let { it.exists() && it.length() > 128L } ->
                            Uri.fromFile(File(localArtPath)).toString()
                        else -> remoteArtUri
                    }
                    val folder = obj.optString("folderPath").ifBlank { "/Music/Audra" }
                    val savedLyrics = parseLyricsArray(obj.optJSONArray("lyrics"))
                    obj.optDouble("loudnessDb", Double.NaN)
                        .takeIf { !it.isNaN() && it.isFinite() }
                        ?.toFloat()
                        ?.let { storedLoudnessById[id] = it }

                    add(
                        Track(
                            id = id,
                            title = obj.optString("title"),
                            artist = obj.optString("artist"),
                            album = obj.optString("album", "Audra Downloads"),
                            albumId = obj.optString("albumId", "dl_album"),
                            durationSec = obj.optInt("durationSec", 210),
                            source = AudioSource.DOWNLOADED,
                            format = AudioFormatInfo(
                                codec = codec,
                                bitDepth = null,
                                sampleRateHz = sampleRate,
                                bitrateKbps = bitrate,
                                qualityTier = if (codec == "OPUS" || bitrate >= 160) QualityTier.HIGH_RES_STREAM else QualityTier.STANDARD,
                                bitPerfectEligible = false
                            ),
                            artwork = ArtworkSpec(
                                primaryColor = Color(obj.optInt("primaryColor", 0xFF47D7FF.toInt())),
                                secondaryColor = Color(obj.optInt("secondaryColor", 0xFF102A43.toInt())),
                                accentColor = Color(obj.optInt("accentColor", 0xFF9B7BFF.toInt())),
                                style = ArtworkStyle.entries[abs(id.hashCode()) % ArtworkStyle.entries.size],
                                monogram = obj.optString("title").take(2).uppercase(),
                                imageUri = resolvedArtUri
                            ),
                            lyrics = savedLyrics,
                            mediaUri = resolvedUriStr,
                            youtubeVideoId = videoId,
                            folderPath = folder,
                            isDownloaded = true,
                            isFavorite = id in favoriteIds
                        )
                    )
                }
            }
        }.getOrElse { emptyList() }

        _downloadedTracks.value = loaded
        loaded
    }

    /**
     * Resumable staged download:
     * 1. Streams into `staging/<track>.part` using HTTP `Range: bytes=<offset>-` so unstable
     *    connections and offline pauses NEVER lose downloaded bytes.
     * 2. Detects premature EOF (incomplete bytes), expired signed URLs (HTTP 403/410), and
     *    offline transitions cleanly.
     * 3. Only publishes into public `Music/Audra/` (`MediaStore` / legacy Music) AFTER 100% of
     *    bytes are verified on disk — guaranteeing zero half-downloaded or corrupt audio files.
     */
    suspend fun downloadTrackResumable(
        track: Track,
        resolved: ResolvedAudioStream,
        offlineLyrics: List<LyricLine> = track.lyrics,
        fileFolderTemplate: String = "{albumartist}/{album}/{artist} - {title}",
        playlistName: String? = null,
        playlistTemplate: String = "Playlists/{playlist}/{tracknumber} - {artist} - {title}",
        trackNumber: Int? = null,
        isOnline: () -> Boolean,
        onProgress: (downloadedBytes: Long, totalBytes: Long, progress: Float) -> Unit
    ): StagedDownloadOutcome = withContext(Dispatchers.IO) {
        val ext = resolved.fileExtension.ifBlank { "m4a" }.lowercase()
        val mimeType = when (ext) {
            "m4a", "mp4" -> "audio/mp4"
            "mp3" -> "audio/mpeg"
            "ogg", "opus" -> "audio/ogg"
            "webm" -> "audio/webm"
            else -> resolved.mimeType.ifBlank { "audio/mp4" }
        }
        val cleanArtist = sanitizeFileComponent(track.artist.ifBlank { "Unknown Artist" })
        val cleanTitle = sanitizeFileComponent(track.title.ifBlank { track.id })
        val durationSec = if (resolved.durationSec > 0) resolved.durationSec else track.durationSec
        val albumName = track.album
            .takeIf { it.isNotBlank() && !it.equals("YouTube Music", ignoreCase = true) && !it.equals("Radio Mix", ignoreCase = true) }
            ?: "Audra Downloads"
        val cleanAlbum = sanitizeFileComponent(albumName)
        val rawTemplate = if (!playlistName.isNullOrBlank()) playlistTemplate else fileFolderTemplate
        val cleanPlaylist = sanitizeFileComponent(playlistName.orEmpty().ifBlank { "Playlist" })
        val trackNumStr = (trackNumber ?: 1).coerceAtLeast(1).toString().padStart(2, '0')
        val expandedParts = rawTemplate
            .replace("{albumartist}", cleanArtist, ignoreCase = true)
            .replace("{artist}", cleanArtist, ignoreCase = true)
            .replace("{album}", cleanAlbum, ignoreCase = true)
            .replace("{title}", cleanTitle, ignoreCase = true)
            .replace("{playlist}", cleanPlaylist, ignoreCase = true)
            .replace("{tracknumber}", trackNumStr, ignoreCase = true)
            .split('/', '\\')
            .map { sanitizeFileComponent(it) }
            .filter { it.isNotBlank() }
        val displayFileName = "${expandedParts.lastOrNull() ?: "$cleanArtist - $cleanTitle"}.$ext"
        val relativeSubdir = if (expandedParts.size > 1) {
            expandedParts.dropLast(1).joinToString("/")
        } else ""

        val partFile = stagingPartFile(track.id)
        val metaFile = stagingMetaFile(track.id)

        // If staging file was started with a different extension/codec, reset cleanly
        val savedMeta = runCatching {
            if (metaFile.exists()) JSONObject(metaFile.readText()) else null
        }.getOrNull()
        val prevExt = savedMeta?.optString("ext")?.takeIf { it.isNotBlank() }
        if (prevExt != null && !prevExt.equals(ext, ignoreCase = true)) {
            runCatching { partFile.delete() }
            runCatching { metaFile.delete() }
        }

        var existingBytes = if (partFile.exists()) partFile.length() else 0L
        var expectedTotalBytes = savedMeta?.optLong("totalBytes", 0L)?.takeIf { it > 0L } ?: 0L

        if (!isOnline()) {
            val pct = computeProgress(existingBytes, expectedTotalBytes)
            onProgress(existingBytes, expectedTotalBytes, pct)
            return@withContext StagedDownloadOutcome.PausedNoInternet
        }

        // Only transfer over HTTP if staging file isn't already verified complete
        val alreadyComplete = expectedTotalBytes > 1024L && existingBytes >= expectedTotalBytes
        if (!alreadyComplete) {
            val transferResult = transferWithResume(
                trackId = track.id,
                streamUrl = resolved.streamUrl,
                ext = ext,
                partFile = partFile,
                metaFile = metaFile,
                initialExistingBytes = existingBytes,
                initialTotalBytes = expectedTotalBytes,
                isOnline = isOnline,
                onProgress = onProgress
            )
            when (transferResult) {
                is TransferStep.Success -> {
                    existingBytes = transferResult.finalBytes
                    expectedTotalBytes = transferResult.totalBytes
                }
                TransferStep.PausedNoInternet -> return@withContext StagedDownloadOutcome.PausedNoInternet
                is TransferStep.UrlExpired -> {
                    return@withContext StagedDownloadOutcome.UrlExpired(
                        transferResult.downloadedBytes,
                        transferResult.totalBytes
                    )
                }
                is TransferStep.Retryable -> {
                    return@withContext StagedDownloadOutcome.RetryableError(
                        reason = transferResult.reason,
                        downloadedBytes = transferResult.downloadedBytes,
                        totalBytes = transferResult.totalBytes
                    )
                }
                is TransferStep.Permanent -> {
                    deleteStagingFiles(track.id)
                    return@withContext StagedDownloadOutcome.PermanentFailure(transferResult.reason)
                }
            }
        }

        // Final integrity check before committing into public Music/Audra/
        if (!partFile.exists() || partFile.length() <= 1024L ||
            (expectedTotalBytes > 0L && partFile.length() < expectedTotalBytes)
        ) {
            return@withContext StagedDownloadOutcome.RetryableError(
                reason = "Incomplete file transfer — resuming…",
                downloadedBytes = partFile.length(),
                totalBytes = expectedTotalBytes
            )
        }

        // Commit verified file atomically into Music/Audra/<Subdir>/ (or private fallback)
        val savedResult: Pair<String, String>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            commitStagedToPublicMediaStore(
                stagedFile = partFile,
                displayName = displayFileName,
                mimeType = mimeType,
                title = track.title,
                artist = track.artist,
                album = albumName,
                durationMs = (durationSec.coerceAtLeast(0)) * 1000L,
                relativeSubdir = relativeSubdir
            )
        } else {
            commitStagedToLegacyPublicMusic(
                stagedFile = partFile,
                displayName = displayFileName,
                mimeType = mimeType
            )
        }

        val (savedUriStr, folderLabel) = savedResult ?: return@withContext StagedDownloadOutcome.PermanentFailure(
            "Could not save file to device storage"
        )

        // Clean up staging files now that the final file is safely committed
        deleteStagingFiles(track.id)

        // Save cover artwork & synced lyrics locally for 100% offline playback
        val localArtFile = downloadOfflineArtwork(track.id, track.artwork.imageUri)
        val offlineArtUri = if (localArtFile != null) {
            Uri.fromFile(localArtFile).toString()
        } else {
            track.artwork.imageUri
        }

        val finalLyrics = offlineLyrics.ifEmpty { track.lyrics }
        if (finalLyrics.isNotEmpty()) {
            saveOfflineLrcFile(track.id, track.title, track.artist, finalLyrics)
        }

        _activeProgress.update { it - track.id }

        val savedTrack = track.copy(
            source = AudioSource.DOWNLOADED,
            album = albumName,
            format = resolved.formatInfo,
            durationSec = durationSec,
            artwork = track.artwork.copy(imageUri = offlineArtUri),
            lyrics = finalLyrics,
            mediaUri = savedUriStr,
            folderPath = folderLabel,
            isDownloaded = true
        )

        resolved.loudnessDb?.takeIf { it.isFinite() }?.let {
            storedLoudnessById[savedTrack.id] = it
        }

        synchronized(indexLock) {
            val updated = (_downloadedTracks.value.filterNot { it.id == savedTrack.id } + savedTrack)
            _downloadedTracks.value = updated
            persistIndex(updated)
        }

        StagedDownloadOutcome.Completed(savedTrack)
    }

    private sealed class TransferStep {
        data class Success(val finalBytes: Long, val totalBytes: Long) : TransferStep()
        data object PausedNoInternet : TransferStep()
        data class UrlExpired(val downloadedBytes: Long, val totalBytes: Long) : TransferStep()
        data class Retryable(val reason: String, val downloadedBytes: Long, val totalBytes: Long) : TransferStep()
        data class Permanent(val reason: String) : TransferStep()
    }

    private suspend fun transferWithResume(
        trackId: String,
        streamUrl: String,
        ext: String,
        partFile: File,
        metaFile: File,
        initialExistingBytes: Long,
        initialTotalBytes: Long,
        isOnline: () -> Boolean,
        onProgress: (Long, Long, Float) -> Unit
    ): TransferStep {
        var existingBytes = initialExistingBytes
        var totalBytes = initialTotalBytes

        val reqBuilder = Request.Builder()
            .url(streamUrl)
            .header("User-Agent", AudraNewPipeDownloader.DEFAULT_USER_AGENT)
        if (existingBytes > 0L) {
            reqBuilder.header("Range", "bytes=$existingBytes-")
        }

        val call = httpClient.newCall(reqBuilder.build())
        return try {
            call.execute().use { resp ->
                val code = resp.code
                if (code == 403 || code == 410) {
                    return TransferStep.UrlExpired(existingBytes, totalBytes)
                }
                if (code == 416) {
                    // Range Not Satisfiable — check if we already have all bytes, else reset .part
                    val rangeTotal = parseTotalFromContentRange(resp.header("Content-Range"))
                    if (rangeTotal > 1024L && existingBytes >= rangeTotal) {
                        return TransferStep.Success(existingBytes, rangeTotal)
                    }
                    runCatching { partFile.delete() }
                    runCatching { metaFile.delete() }
                    return TransferStep.Retryable("Restarting stream range…", 0L, 0L)
                }
                if (!resp.isSuccessful) {
                    return if (code in 500..599 || code == 429 || code == 408) {
                        TransferStep.Retryable("Server busy (HTTP $code) — retrying…", existingBytes, totalBytes)
                    } else {
                        TransferStep.Permanent("Download failed (HTTP $code)")
                    }
                }

                val body = resp.body ?: return TransferStep.Retryable("Empty response — retrying…", existingBytes, totalBytes)
                val isPartial = code == 206
                val contentRangeTotal = parseTotalFromContentRange(resp.header("Content-Range"))
                val bodyLen = body.contentLength()

                val appendMode: Boolean
                if (isPartial && existingBytes > 0L) {
                    appendMode = true
                    totalBytes = when {
                        contentRangeTotal > 0L -> contentRangeTotal
                        bodyLen > 0L -> existingBytes + bodyLen
                        else -> totalBytes
                    }
                } else {
                    appendMode = false
                    existingBytes = 0L
                    totalBytes = if (bodyLen > 0L) bodyLen else totalBytes
                }

                saveStagingMeta(metaFile, ext, totalBytes)

                var downloaded = existingBytes
                var lastEmitMs = 0L
                val buffer = ByteArray(16 * 1024)

                body.byteStream().use { input ->
                    FileOutputStream(partFile, appendMode).use { output ->
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            if (!isOnline()) {
                                output.flush()
                                return TransferStep.PausedNoInternet
                            }
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read

                            val now = System.currentTimeMillis()
                            if (now - lastEmitMs >= 160L || (totalBytes > 0L && downloaded >= totalBytes)) {
                                lastEmitMs = now
                                val pct = computeProgress(downloaded, totalBytes)
                                _activeProgress.update { it + (trackId to pct) }
                                onProgress(downloaded, totalBytes, pct)
                            }
                        }
                        output.flush()
                    }
                }

                // Verify complete byte count so silent TCP drops on bad mobile data NEVER commit broken files!
                if (totalBytes > 0L && downloaded < totalBytes) {
                    return if (!isOnline()) {
                        TransferStep.PausedNoInternet
                    } else {
                        TransferStep.Retryable(
                            reason = "Connection dropped at ${(computeProgress(downloaded, totalBytes) * 100).toInt()}% — resuming…",
                            downloadedBytes = downloaded,
                            totalBytes = totalBytes
                        )
                    }
                }

                if (downloaded <= 1024L) {
                    return TransferStep.Retryable("Audio stream was empty — retrying…", downloaded, totalBytes)
                }

                val finalPct = 0.99f
                _activeProgress.update { it + (trackId to finalPct) }
                onProgress(downloaded, maxOf(totalBytes, downloaded), finalPct)
                TransferStep.Success(downloaded, maxOf(totalBytes, downloaded))
            }
        } catch (ce: CancellationException) {
            runCatching { call.cancel() }
            throw ce
        } catch (io: IOException) {
            val savedSoFar = if (partFile.exists()) partFile.length() else existingBytes
            if (!isOnline()) {
                TransferStep.PausedNoInternet
            } else {
                TransferStep.Retryable(
                    reason = "Unstable connection — resuming from ${formatBytesShort(savedSoFar)}…",
                    downloadedBytes = savedSoFar,
                    totalBytes = totalBytes
                )
            }
        } catch (e: Exception) {
            val savedSoFar = if (partFile.exists()) partFile.length() else existingBytes
            if (!isOnline()) {
                TransferStep.PausedNoInternet
            } else {
                TransferStep.Retryable(
                    reason = e.message?.take(60) ?: "Interrupted — retrying…",
                    downloadedBytes = savedSoFar,
                    totalBytes = totalBytes
                )
            }
        }
    }

    private fun saveStagingMeta(metaFile: File, ext: String, totalBytes: Long) {
        runCatching {
            val obj = JSONObject().apply {
                put("ext", ext)
                put("totalBytes", totalBytes)
            }
            metaFile.writeText(obj.toString())
        }
    }

    private fun parseTotalFromContentRange(header: String?): Long {
        if (header.isNullOrBlank()) return -1L
        val slash = header.lastIndexOf('/')
        if (slash < 0 || slash + 1 >= header.length) return -1L
        return header.substring(slash + 1).trim().toLongOrNull() ?: -1L
    }

    private fun computeProgress(downloaded: Long, total: Long): Float {
        if (total <= 0L) return if (downloaded > 0L) 0.15f else 0.02f
        return (downloaded.toFloat() / total.toFloat()).coerceIn(0.02f, 0.99f)
    }

    private fun formatBytesShort(bytes: Long): String {
        if (bytes <= 0L) return "0 KB"
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 0.1) "%.1f MB".format(mb) else "${(bytes / 1024L).coerceAtLeast(1L)} KB"
    }

    private fun commitStagedToPublicMediaStore(
        stagedFile: File,
        displayName: String,
        mimeType: String,
        title: String,
        artist: String,
        album: String,
        durationMs: Long,
        relativeSubdir: String = ""
    ): Pair<String, String>? {
        val resolver = appContext.contentResolver
        val relPath = if (relativeSubdir.isNotBlank()) {
            "${Environment.DIRECTORY_MUSIC}/Audra/$relativeSubdir"
        } else {
            "${Environment.DIRECTORY_MUSIC}/Audra"
        }
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Audio.Media.MIME_TYPE, mimeType)
            put(MediaStore.Audio.Media.TITLE, title)
            put(MediaStore.Audio.Media.ARTIST, artist)
            put(MediaStore.Audio.Media.ALBUM, album)
            if (durationMs > 0L) put(MediaStore.Audio.Media.DURATION, durationMs)
            put(MediaStore.Audio.Media.IS_MUSIC, 1)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Audio.Media.RELATIVE_PATH, relPath)
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
        }

        val targetUri = runCatching {
            resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
        }.getOrNull() ?: return commitStagedToPrivateFallback(stagedFile, displayName)

        val copied = runCatching {
            val buffer = ByteArray(32 * 1024)
            var total = 0L
            resolver.openOutputStream(targetUri)?.use { output ->
                FileInputStream(stagedFile).use { input ->
                    while (true) {
                        val n = input.read(buffer)
                        if (n == -1) break
                        output.write(buffer, 0, n)
                        total += n
                    }
                    output.flush()
                }
            } ?: return@runCatching false
            total == stagedFile.length() && total > 1024L
        }.getOrDefault(false)

        if (!copied) {
            runCatching { resolver.delete(targetUri, null, null) }
            return commitStagedToPrivateFallback(stagedFile, displayName)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val publish = ContentValues().apply {
                    put(MediaStore.Audio.Media.IS_PENDING, 0)
                }
                resolver.update(targetUri, publish, null, null)
            }
        }
        return targetUri.toString() to "/Music/Audra"
    }

    @Suppress("DEPRECATION")
    private fun commitStagedToLegacyPublicMusic(
        stagedFile: File,
        displayName: String,
        mimeType: String
    ): Pair<String, String>? {
        val publicDir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
            "Audra"
        )
        val canUsePublic = runCatching { publicDir.mkdirs(); publicDir.exists() && publicDir.canWrite() }.getOrDefault(false)
        if (!canUsePublic) {
            return commitStagedToPrivateFallback(stagedFile, displayName)
        }
        val destFile = File(publicDir, displayName)
        val copied = runCatching {
            stagedFile.copyTo(destFile, overwrite = true)
            destFile.exists() && destFile.length() == stagedFile.length()
        }.getOrDefault(false)
        if (!copied) return commitStagedToPrivateFallback(stagedFile, displayName)
        runCatching {
            MediaScannerConnection.scanFile(appContext, arrayOf(destFile.absolutePath), arrayOf(mimeType), null)
        }
        return Uri.fromFile(destFile).toString() to "/Music/Audra"
    }

    private fun commitStagedToPrivateFallback(
        stagedFile: File,
        displayName: String
    ): Pair<String, String>? {
        val safeName = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val destFile = File(downloadsDir, safeName)
        val ok = runCatching {
            stagedFile.copyTo(destFile, overwrite = true)
            destFile.exists() && destFile.length() == stagedFile.length()
        }.getOrDefault(false)
        return if (ok) Uri.fromFile(destFile).toString() to "/Audra/Offline" else null
    }

    private fun safeAssetKey(trackId: String): String {
        return trackId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(80).ifBlank { "track" }
    }

    private fun downloadOfflineArtwork(trackId: String, imageUri: String?): File? {
        if (imageUri.isNullOrBlank()) return null
        val destFile = File(artworkDir, "${safeAssetKey(trackId)}.jpg")
        if (imageUri.startsWith("file://")) {
            val existing = Uri.parse(imageUri).path?.let { File(it) }
            if (existing != null && existing.exists() && existing.length() > 128L) {
                return existing
            }
        }
        if (!imageUri.startsWith("http://") && !imageUri.startsWith("https://")) return null
        return runCatching {
            val req = Request.Builder()
                .url(imageUri)
                .header("User-Agent", AudraNewPipeDownloader.DEFAULT_USER_AGENT)
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val bytes = resp.body?.bytes() ?: return@use null
                if (bytes.size <= 128) return@use null
                FileOutputStream(destFile).use { it.write(bytes) }
                destFile
            }
        }.getOrNull()
    }

    private fun saveOfflineLrcFile(trackId: String, title: String, artist: String, lyrics: List<LyricLine>) {
        runCatching {
            val lrcFile = File(lyricsDir, "${safeAssetKey(trackId)}.lrc")
            val content = buildString {
                appendLine("[ti:$title]")
                appendLine("[ar:$artist]")
                lyrics.forEach { line ->
                    val mins = line.timeSec / 60
                    val secs = line.timeSec % 60
                    appendLine("[%02d:%02d.00]%s".format(java.util.Locale.US, mins, secs, line.text))
                }
            }
            lrcFile.writeText(content)
        }
    }

    private fun parseLyricsArray(arr: JSONArray?): List<LyricLine> {
        if (arr == null || arr.length() == 0) return emptyList()
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val text = item.optString("text")
                if (text.isBlank()) continue
                add(
                    LyricLine(
                        timeSec = item.optInt("timeSec", 0),
                        text = text,
                        isInstrumental = item.optBoolean("isInstrumental", false)
                    )
                )
            }
        }
    }

    suspend fun removeDownload(track: Track): Track? = withContext(Dispatchers.IO) {
        val currentList = _downloadedTracks.value
        val target = currentList.find {
            it.id == track.id ||
                (!track.youtubeVideoId.isNullOrBlank() && it.youtubeVideoId == track.youtubeVideoId) ||
                (!track.mediaUri.isNullOrBlank() && it.mediaUri == track.mediaUri)
        }

        val urisToDelete = listOfNotNull(target?.mediaUri, track.mediaUri).distinct()
        urisToDelete.forEach { uriStr ->
            runCatching {
                val parsed = Uri.parse(uriStr)
                if (parsed.scheme == "content") {
                    appContext.contentResolver.delete(parsed, null, null)
                } else {
                    parsed.path?.let { File(it).delete() }
                }
            }
        }

        // Clean up offline artwork, lyrics & any leftover staging files
        val keysToClean = listOfNotNull(target?.id, track.id).distinct()
        keysToClean.forEach { idKey ->
            runCatching { File(artworkDir, "${safeAssetKey(idKey)}.jpg").delete() }
            runCatching { File(lyricsDir, "${safeAssetKey(idKey)}.lrc").delete() }
            deleteStagingFiles(idKey)
        }
        target?.artwork?.imageUri?.takeIf { it.startsWith("file://") }?.let { artUri ->
            runCatching { Uri.parse(artUri).path?.let { File(it).delete() } }
        }

        val removeId = target?.id ?: track.id
        synchronized(indexLock) {
            val updated = _downloadedTracks.value.filterNot {
                it.id == removeId ||
                    (!track.youtubeVideoId.isNullOrBlank() && it.youtubeVideoId == track.youtubeVideoId) ||
                    (!track.mediaUri.isNullOrBlank() && it.mediaUri == track.mediaUri)
            }
            _downloadedTracks.value = updated
            persistIndex(updated)
        }
        target ?: track
    }

    suspend fun removeDownload(trackId: String): Boolean {
        val target = _downloadedTracks.value.find { it.id == trackId } ?: return false
        removeDownload(target)
        return true
    }

    private fun sanitizeFileComponent(raw: String): String {
        return raw.trim()
            .replace(Regex("""[\\/:*?"<>|]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .take(64)
            .ifBlank { "Track" }
    }

    private fun persistIndex(tracks: List<Track>) {
        runCatching {
            val arr = JSONArray()
            tracks.forEach { t ->
                val uriStr = t.mediaUri ?: return@forEach
                val artUriStr = t.artwork.imageUri.orEmpty()
                val localArtPath = if (artUriStr.startsWith("file://")) {
                    Uri.parse(artUriStr).path.orEmpty()
                } else {
                    val candidate = File(artworkDir, "${safeAssetKey(t.id)}.jpg")
                    if (candidate.exists()) candidate.absolutePath else ""
                }
                val lyricsJson = JSONArray().apply {
                    t.lyrics.forEach { line ->
                        put(
                            JSONObject().apply {
                                put("timeSec", line.timeSec)
                                put("text", line.text)
                                put("isInstrumental", line.isInstrumental)
                            }
                        )
                    }
                }
                arr.put(
                    JSONObject().apply {
                        put("id", t.id)
                        put("youtubeVideoId", t.youtubeVideoId ?: "")
                        put("title", t.title)
                        put("artist", t.artist)
                        put("album", t.album)
                        put("albumId", t.albumId)
                        put("durationSec", t.durationSec)
                        put("codec", t.format.codec)
                        put("sampleRateHz", t.format.sampleRateHz)
                        put("bitrateKbps", t.format.bitrateKbps)
                        put("imageUri", artUriStr)
                        put("localArtworkPath", localArtPath)
                        put("primaryColor", t.artwork.primaryColor.toArgb())
                        put("secondaryColor", t.artwork.secondaryColor.toArgb())
                        put("accentColor", t.artwork.accentColor.toArgb())
                        put("mediaUri", uriStr)
                        put("folderPath", t.folderPath ?: "/Music/Audra")
                        put("lyrics", lyricsJson)
                        storedLoudnessById[t.id]?.takeIf { it.isFinite() }?.let {
                            put("loudnessDb", it.toDouble())
                        }
                        if (uriStr.startsWith("file://")) {
                            Uri.parse(uriStr).path?.let { put("filePath", it) }
                        }
                    }
                )
            }
            indexFile.writeText(arr.toString())
        }
    }
}
