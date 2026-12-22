package com.audra.music.data.downloads

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import kotlin.math.abs

class OfflineDownloadManager(
    context: Context,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()
) {
    private val appContext = context.applicationContext
    private val downloadsDir = File(appContext.filesDir, "offline_audio").apply { mkdirs() }
    private val artworkDir = File(downloadsDir, "artwork").apply { mkdirs() }
    private val lyricsDir = File(downloadsDir, "lyrics").apply { mkdirs() }
    private val indexFile = File(downloadsDir, "index.json")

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
     * Downloads the audio stream directly into the phone's public Music library (`Music/Audra/`)
     * via Android MediaStore (API 29+) or public Music folder + MediaScanner (API 26–28) so
     * downloaded songs appear as real music files in the phone's Files & Music apps,
     * while also saving a local offline copy of the cover artwork (music logo/icon),
     * full title/artist/album metadata, and synced lyrics for 100% offline playback.
     */
    suspend fun downloadTrack(
        track: Track,
        resolved: ResolvedAudioStream,
        offlineLyrics: List<LyricLine> = track.lyrics
    ): Track? = withContext(Dispatchers.IO) {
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
        val displayFileName = "$cleanArtist - $cleanTitle.$ext"
        val durationSec = if (resolved.durationSec > 0) resolved.durationSec else track.durationSec
        val albumName = track.album
            .takeIf { it.isNotBlank() && !it.equals("YouTube Music", ignoreCase = true) && !it.equals("Radio Mix", ignoreCase = true) }
            ?: "Audra Downloads"

        _activeProgress.update { it + (track.id to 0.04f) }

        val savedResult: Pair<String, String>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            downloadToPublicMediaStore(
                trackId = track.id,
                streamUrl = resolved.streamUrl,
                displayName = displayFileName,
                mimeType = mimeType,
                title = track.title,
                artist = track.artist,
                album = albumName,
                durationMs = (durationSec.coerceAtLeast(0)) * 1000L
            )
        } else {
            downloadToLegacyPublicMusic(
                trackId = track.id,
                streamUrl = resolved.streamUrl,
                displayName = displayFileName,
                mimeType = mimeType
            )
        }

        val (savedUriStr, folderLabel) = savedResult ?: run {
            _activeProgress.update { it - track.id }
            return@withContext null
        }

        // Save cover artwork (music logo/icon) locally so it works 100% offline
        val localArtFile = downloadOfflineArtwork(track.id, track.artwork.imageUri)
        val offlineArtUri = if (localArtFile != null) {
            Uri.fromFile(localArtFile).toString()
        } else {
            track.artwork.imageUri
        }

        // Save synced lyrics locally (.lrc + JSON index) so lyrics work 100% offline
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
        val updated = (_downloadedTracks.value.filterNot { it.id == savedTrack.id } + savedTrack)
        _downloadedTracks.value = updated
        persistIndex(updated)
        savedTrack
    }

    private fun downloadToPublicMediaStore(
        trackId: String,
        streamUrl: String,
        displayName: String,
        mimeType: String,
        title: String,
        artist: String,
        album: String,
        durationMs: Long
    ): Pair<String, String>? {
        val resolver = appContext.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Audio.Media.MIME_TYPE, mimeType)
            put(MediaStore.Audio.Media.TITLE, title)
            put(MediaStore.Audio.Media.ARTIST, artist)
            put(MediaStore.Audio.Media.ALBUM, album)
            if (durationMs > 0L) put(MediaStore.Audio.Media.DURATION, durationMs)
            put(MediaStore.Audio.Media.IS_MUSIC, 1)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/Audra")
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
        }

        val targetUri = runCatching {
            resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
        }.getOrNull() ?: return downloadToPrivateFallback(trackId, streamUrl, displayName)

        var totalWritten = 0L
        val success = runCatching {
            val req = Request.Builder()
                .url(streamUrl)
                .header("User-Agent", AudraNewPipeDownloader.DEFAULT_USER_AGENT)
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use false
                val body = resp.body ?: return@use false
                val totalBytes = body.contentLength()
                val buffer = ByteArray(16 * 1024)

                resolver.openOutputStream(targetUri)?.use { output ->
                    body.byteStream().use { input ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            totalWritten += read
                            if (totalBytes > 0L) {
                                val pct = (totalWritten.toFloat() / totalBytes.toFloat()).coerceIn(0.05f, 0.99f)
                                _activeProgress.update { it + (trackId to pct) }
                            }
                        }
                        output.flush()
                    }
                } ?: return@use false
                totalWritten > 1024L
            }
        }.getOrDefault(false)

        if (!success) {
            runCatching { resolver.delete(targetUri, null, null) }
            return null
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
    private fun downloadToLegacyPublicMusic(
        trackId: String,
        streamUrl: String,
        displayName: String,
        mimeType: String
    ): Pair<String, String>? {
        val publicDir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
            "Audra"
        )
        val canUsePublic = runCatching { publicDir.mkdirs(); publicDir.exists() && publicDir.canWrite() }.getOrDefault(false)
        if (!canUsePublic) {
            return downloadToPrivateFallback(trackId, streamUrl, displayName)
        }
        val destFile = File(publicDir, displayName)
        val partFile = File(publicDir, "$displayName.part")
        val ok = streamUrlToFile(trackId, streamUrl, partFile, destFile)
        if (!ok) return null
        runCatching {
            MediaScannerConnection.scanFile(appContext, arrayOf(destFile.absolutePath), arrayOf(mimeType), null)
        }
        return Uri.fromFile(destFile).toString() to "/Music/Audra"
    }

    private fun downloadToPrivateFallback(
        trackId: String,
        streamUrl: String,
        displayName: String
    ): Pair<String, String>? {
        val safeName = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val destFile = File(downloadsDir, safeName)
        val partFile = File(downloadsDir, "$safeName.part")
        val ok = streamUrlToFile(trackId, streamUrl, partFile, destFile)
        return if (ok) Uri.fromFile(destFile).toString() to "/Audra/Offline" else null
    }

    private fun streamUrlToFile(
        trackId: String,
        streamUrl: String,
        tempFile: File,
        destFile: File
    ): Boolean {
        return runCatching {
            val req = Request.Builder()
                .url(streamUrl)
                .header("User-Agent", AudraNewPipeDownloader.DEFAULT_USER_AGENT)
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use false
                val body = resp.body ?: return@use false
                val totalBytes = body.contentLength()
                var copied = 0L
                val buffer = ByteArray(16 * 1024)

                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            copied += read
                            if (totalBytes > 0L) {
                                val pct = (copied.toFloat() / totalBytes.toFloat()).coerceIn(0.05f, 0.99f)
                                _activeProgress.update { it + (trackId to pct) }
                            }
                        }
                        output.flush()
                    }
                }
                if (tempFile.length() > 1024L) {
                    if (destFile.exists()) destFile.delete()
                    if (!tempFile.renameTo(destFile)) {
                        tempFile.copyTo(destFile, overwrite = true)
                        tempFile.delete()
                    }
                    true
                } else {
                    tempFile.delete()
                    false
                }
            }
        }.getOrElse {
            runCatching { tempFile.delete() }
            false
        }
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

        // Clean up offline artwork & offline lyrics files
        val keysToClean = listOfNotNull(target?.id, track.id).distinct()
        keysToClean.forEach { idKey ->
            runCatching { File(artworkDir, "${safeAssetKey(idKey)}.jpg").delete() }
            runCatching { File(lyricsDir, "${safeAssetKey(idKey)}.lrc").delete() }
        }
        target?.artwork?.imageUri?.takeIf { it.startsWith("file://") }?.let { artUri ->
            runCatching { Uri.parse(artUri).path?.let { File(it).delete() } }
        }

        val removeId = target?.id ?: track.id
        val updated = currentList.filterNot {
            it.id == removeId ||
                (!track.youtubeVideoId.isNullOrBlank() && it.youtubeVideoId == track.youtubeVideoId) ||
                (!track.mediaUri.isNullOrBlank() && it.mediaUri == track.mediaUri)
        }
        _downloadedTracks.value = updated
        persistIndex(updated)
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
