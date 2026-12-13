package com.audra.music.data.downloads

import android.content.Context
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.audra.music.data.model.ArtworkSpec
import com.audra.music.data.model.ArtworkStyle
import com.audra.music.data.model.AudioFormatInfo
import com.audra.music.data.model.AudioSource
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
    private val downloadsDir = File(context.filesDir, "offline_audio").apply { mkdirs() }
    private val indexFile = File(downloadsDir, "index.json")

    private val _activeProgress = MutableStateFlow<Map<String, Float>>(emptyMap())
    val activeProgress: StateFlow<Map<String, Float>> = _activeProgress.asStateFlow()

    private val _downloadedTracks = MutableStateFlow<List<Track>>(emptyList())
    val downloadedTracks: StateFlow<List<Track>> = _downloadedTracks.asStateFlow()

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
                    val filePath = obj.optString("filePath")
                    val audioFile = File(filePath)
                    if (!audioFile.exists() || audioFile.length() < 1024) continue

                    val id = obj.optString("id")
                    val videoId = obj.optString("youtubeVideoId").takeIf { it.isNotBlank() }
                    val codec = obj.optString("codec", "OPUS")
                    val sampleRate = obj.optInt("sampleRateHz", 48000)
                    val bitrate = obj.optInt("bitrateKbps", 160)
                    val artUri = obj.optString("imageUri").takeIf { it.isNotBlank() }

                    add(
                        Track(
                            id = id,
                            title = obj.optString("title"),
                            artist = obj.optString("artist"),
                            album = obj.optString("album", "Offline Downloads"),
                            albumId = obj.optString("albumId", "dl_album"),
                            durationSec = obj.optInt("durationSec", 210),
                            source = AudioSource.DOWNLOADED,
                            format = AudioFormatInfo(
                                codec = codec,
                                bitDepth = null,
                                sampleRateHz = sampleRate,
                                bitrateKbps = bitrate,
                                qualityTier = QualityTier.HIGH_RES_STREAM,
                                bitPerfectEligible = false
                            ),
                            artwork = ArtworkSpec(
                                primaryColor = Color(obj.optInt("primaryColor", 0xFF47D7FF.toInt())),
                                secondaryColor = Color(obj.optInt("secondaryColor", 0xFF102A43.toInt())),
                                accentColor = Color(obj.optInt("accentColor", 0xFF9B7BFF.toInt())),
                                style = ArtworkStyle.entries[abs(id.hashCode()) % ArtworkStyle.entries.size],
                                monogram = obj.optString("title").take(2).uppercase(),
                                imageUri = artUri
                            ),
                            mediaUri = Uri.fromFile(audioFile).toString(),
                            youtubeVideoId = videoId,
                            folderPath = "/Audra/Offline",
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

    suspend fun downloadTrack(track: Track, resolved: ResolvedAudioStream): Track? = withContext(Dispatchers.IO) {
        val key = track.youtubeVideoId ?: track.id
        val safeName = key.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val destFile = File(downloadsDir, "$safeName.${resolved.fileExtension}")
        val tempFile = File(downloadsDir, "$safeName.part")

        _activeProgress.update { it + (track.id to 0.02f) }

        val downloadedOk = runCatching {
            val req = Request.Builder()
                .url(resolved.streamUrl)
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
                            if (totalBytes > 0) {
                                val pct = (copied.toFloat() / totalBytes.toFloat()).coerceIn(0.05f, 0.99f)
                                _activeProgress.update { it + (track.id to pct) }
                            }
                        }
                    }
                }
                if (tempFile.length() > 1024) {
                    if (destFile.exists()) destFile.delete()
                    tempFile.renameTo(destFile)
                } else {
                    tempFile.delete()
                    false
                }
            }
        }.getOrElse {
            tempFile.delete()
            false
        }

        _activeProgress.update { it - track.id }
        if (!downloadedOk) return@withContext null

        val savedTrack = track.copy(
            source = AudioSource.DOWNLOADED,
            format = resolved.formatInfo,
            durationSec = if (resolved.durationSec > 0) resolved.durationSec else track.durationSec,
            mediaUri = Uri.fromFile(destFile).toString(),
            folderPath = "/Audra/Offline",
            isDownloaded = true
        )

        val updated = (_downloadedTracks.value.filterNot { it.id == savedTrack.id } + savedTrack)
        _downloadedTracks.value = updated
        persistIndex(updated)
        savedTrack
    }

    suspend fun removeDownload(trackId: String): Boolean = withContext(Dispatchers.IO) {
        val target = _downloadedTracks.value.find { it.id == trackId } ?: return@withContext false
        target.mediaUri?.let { uriStr ->
            runCatching {
                val path = Uri.parse(uriStr).path
                if (path != null) File(path).delete()
            }
        }
        val updated = _downloadedTracks.value.filterNot { it.id == trackId }
        _downloadedTracks.value = updated
        persistIndex(updated)
        true
    }

    private fun persistIndex(tracks: List<Track>) {
        runCatching {
            val arr = JSONArray()
            tracks.forEach { t ->
                val path = t.mediaUri?.let { Uri.parse(it).path } ?: return@forEach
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
                        put("imageUri", t.artwork.imageUri ?: "")
                        put("primaryColor", t.artwork.primaryColor.toArgb())
                        put("secondaryColor", t.artwork.secondaryColor.toArgb())
                        put("accentColor", t.artwork.accentColor.toArgb())
                        put("filePath", path)
                    }
                )
            }
            indexFile.writeText(arr.toString())
        }
    }
}
