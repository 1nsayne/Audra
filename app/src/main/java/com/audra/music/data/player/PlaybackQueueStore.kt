package com.audra.music.data.player

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.audra.music.data.model.ArtworkSpec
import com.audra.music.data.model.ArtworkStyle
import com.audra.music.data.model.AudioFormatInfo
import com.audra.music.data.model.AudioSource
import com.audra.music.data.model.QualityTier
import com.audra.music.data.model.RepeatMode
import com.audra.music.data.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class SavedPlaybackSession(
    val currentTrack: Track? = null,
    val userQueue: List<Track> = emptyList(),
    val contextQueue: List<Track> = emptyList(),
    val queueSourceLabel: String = "Up Next",
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val positionSec: Int = 0
)

/**
 * Persists the active playback track, 2-tier queue (userQueue + contextQueue), shuffle,
 * and repeat mode to internal storage so closing & reopening Audra never loses the queue
 * or breaks Next/Previous controls.
 */
class PlaybackQueueStore(context: Context) {

    private val file = File(context.filesDir, "playback_queue.json")

    suspend fun load(): SavedPlaybackSession? = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext null
        runCatching {
            val root = JSONObject(file.readText())
            val current = root.optJSONObject("currentTrack")?.let { jsonToTrack(it) }
            val userQueue = parseTrackArray(root.optJSONArray("userQueue"))
            val contextQueue = parseTrackArray(root.optJSONArray("contextQueue"))
            val label = root.optString("queueSourceLabel").ifBlank { "Up Next" }
            val shuffle = root.optBoolean("shuffleEnabled", false)
            val repeat = runCatching {
                RepeatMode.valueOf(root.optString("repeatMode", RepeatMode.OFF.name))
            }.getOrDefault(RepeatMode.OFF)
            val position = root.optInt("positionSec", 0).coerceAtLeast(0)

            SavedPlaybackSession(
                currentTrack = current,
                userQueue = userQueue,
                contextQueue = contextQueue,
                queueSourceLabel = label,
                shuffleEnabled = shuffle,
                repeatMode = repeat,
                positionSec = position
            )
        }.getOrNull()
    }

    suspend fun save(session: SavedPlaybackSession) = withContext(Dispatchers.IO) {
        runCatching {
            val root = JSONObject().apply {
                session.currentTrack?.takeIf { it.id.isNotBlank() }?.let {
                    put("currentTrack", trackToJson(it))
                }
                put("userQueue", tracksToJsonArray(session.userQueue.take(50)))
                put("contextQueue", tracksToJsonArray(session.contextQueue.take(60)))
                put("queueSourceLabel", session.queueSourceLabel)
                put("shuffleEnabled", session.shuffleEnabled)
                put("repeatMode", session.repeatMode.name)
                put("positionSec", session.positionSec.coerceAtLeast(0))
            }
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(root.toString())
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
        }
    }

    private fun tracksToJsonArray(tracks: List<Track>): JSONArray {
        val arr = JSONArray()
        tracks.forEach { t ->
            if (t.id.isNotBlank()) arr.put(trackToJson(t))
        }
        return arr
    }

    private fun parseTrackArray(arr: JSONArray?): List<Track> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val t = runCatching { jsonToTrack(obj) }.getOrNull() ?: continue
                if (t.id.isNotBlank()) add(t)
            }
        }
    }

    private fun trackToJson(t: Track): JSONObject = JSONObject().apply {
        put("id", t.id)
        put("title", t.title)
        put("artist", t.artist)
        put("album", t.album)
        put("albumId", t.albumId)
        put("durationSec", t.durationSec)
        put("source", t.source.name)
        put("codec", t.format.codec)
        put("bitDepth", t.format.bitDepth ?: -1)
        put("sampleRateHz", t.format.sampleRateHz)
        put("bitrateKbps", t.format.bitrateKbps)
        put("qualityTier", t.format.qualityTier.name)
        put("bitPerfectEligible", t.format.bitPerfectEligible)
        put("primaryColor", t.artwork.primaryColor.toArgb())
        put("secondaryColor", t.artwork.secondaryColor.toArgb())
        put("accentColor", t.artwork.accentColor.toArgb())
        put("artworkStyle", t.artwork.style.name)
        put("monogram", t.artwork.monogram)
        put("imageUri", t.artwork.imageUri ?: "")
        put("mediaUri", t.mediaUri ?: "")
        put("youtubeVideoId", t.youtubeVideoId ?: "")
        put("spotifyUri", t.spotifyUri ?: "")
        put("isDownloaded", t.isDownloaded)
    }

    private fun jsonToTrack(o: JSONObject): Track {
        val bitDepthRaw = o.optInt("bitDepth", -1)
        return Track(
            id = o.optString("id"),
            title = o.optString("title"),
            artist = o.optString("artist"),
            album = o.optString("album"),
            albumId = o.optString("albumId"),
            durationSec = o.optInt("durationSec", 210),
            source = runCatching { AudioSource.valueOf(o.optString("source")) }
                .getOrDefault(AudioSource.YOUTUBE_MUSIC),
            format = AudioFormatInfo(
                codec = o.optString("codec", "OPUS"),
                bitDepth = if (bitDepthRaw > 0) bitDepthRaw else null,
                sampleRateHz = o.optInt("sampleRateHz", 48000),
                bitrateKbps = o.optInt("bitrateKbps", 160),
                qualityTier = runCatching { QualityTier.valueOf(o.optString("qualityTier")) }
                    .getOrDefault(QualityTier.HIGH_RES_STREAM),
                bitPerfectEligible = o.optBoolean("bitPerfectEligible", false)
            ),
            artwork = ArtworkSpec(
                primaryColor = Color(o.optInt("primaryColor", 0xFF3E4554.toInt())),
                secondaryColor = Color(o.optInt("secondaryColor", 0xFF1A1E28.toInt())),
                accentColor = Color(o.optInt("accentColor", 0xFF8AA8FF.toInt())),
                style = runCatching { ArtworkStyle.valueOf(o.optString("artworkStyle")) }
                    .getOrDefault(ArtworkStyle.ORBITAL_RINGS),
                monogram = o.optString("monogram", "AU"),
                imageUri = o.optString("imageUri").takeIf { it.isNotBlank() }
            ),
            mediaUri = o.optString("mediaUri").takeIf { it.isNotBlank() },
            youtubeVideoId = o.optString("youtubeVideoId").takeIf { it.isNotBlank() },
            spotifyUri = o.optString("spotifyUri").takeIf { it.isNotBlank() },
            isDownloaded = o.optBoolean("isDownloaded", false),
            isFavorite = false
        )
    }
}
