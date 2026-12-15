package com.audra.music.data.history

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.audra.music.data.model.ArtworkSpec
import com.audra.music.data.model.ArtworkStyle
import com.audra.music.data.model.AudioFormatInfo
import com.audra.music.data.model.AudioSource
import com.audra.music.data.model.QualityTier
import com.audra.music.data.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class HistoryEntry(
    val track: Track,
    val lastPlayedMs: Long,
    val playCount: Int
)

class ListeningHistoryStore(context: Context) {

    private val file = File(context.filesDir, "listening_history.json")
    private val _entries = MutableStateFlow<List<HistoryEntry>>(emptyList())
    val entries: StateFlow<List<HistoryEntry>> = _entries.asStateFlow()

    suspend fun load(): List<HistoryEntry> = withContext(Dispatchers.IO) {
        if (!file.exists()) {
            _entries.value = emptyList()
            return@withContext emptyList()
        }
        val parsed = runCatching {
            val arr = JSONArray(file.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val trackObj = obj.optJSONObject("track") ?: continue
                    add(
                        HistoryEntry(
                            track = jsonToTrack(trackObj),
                            lastPlayedMs = obj.optLong("lastPlayedMs", System.currentTimeMillis()),
                            playCount = obj.optInt("playCount", 1)
                        )
                    )
                }
            }
        }.getOrElse { emptyList() }
        _entries.value = parsed
        parsed
    }

    suspend fun recordPlay(track: Track) = withContext(Dispatchers.IO) {
        // Skip placeholder demo tracks with neither local mediaUri nor YouTube videoId
        if (track.mediaUri.isNullOrBlank() && track.youtubeVideoId.isNullOrBlank()) return@withContext

        val current = _entries.value
        val existing = current.find { it.track.id == track.id }
        val updatedEntry = HistoryEntry(
            track = track,
            lastPlayedMs = System.currentTimeMillis(),
            playCount = (existing?.playCount ?: 0) + 1
        )
        val updated = (listOf(updatedEntry) + current.filterNot { it.track.id == track.id }).take(100)
        _entries.value = updated
        persist(updated)
    }

    suspend fun healTrackMetadata(updatedTracksById: Map<String, Track>) = withContext(Dispatchers.IO) {
        if (updatedTracksById.isEmpty()) return@withContext
        val current = _entries.value
        if (current.isEmpty()) return@withContext
        var changed = false
        val healed = current.map { entry ->
            val fresh = updatedTracksById[entry.track.id] ?: return@map entry
            val freshArt = fresh.artwork.imageUri
            val curArt = entry.track.artwork.imageUri
            val artImproved = !freshArt.isNullOrBlank() && freshArt != curArt
            val vidImproved = !fresh.youtubeVideoId.isNullOrBlank() && entry.track.youtubeVideoId.isNullOrBlank()
            if (artImproved || vidImproved) {
                changed = true
                entry.copy(
                    track = entry.track.copy(
                        youtubeVideoId = fresh.youtubeVideoId ?: entry.track.youtubeVideoId,
                        artwork = if (artImproved) {
                            entry.track.artwork.copy(imageUri = freshArt)
                        } else entry.track.artwork
                    )
                )
            } else entry
        }
        if (changed) {
            _entries.value = healed
            persist(healed)
        }
    }

    suspend fun updateTrackArtworkColors(
        trackId: String,
        primary: Color,
        secondary: Color,
        accent: Color
    ) = withContext(Dispatchers.IO) {
        val current = _entries.value
        val idx = current.indexOfFirst { it.track.id == trackId }
        if (idx < 0) return@withContext
        val existingArt = current[idx].track.artwork
        if (existingArt.primaryColor == primary &&
            existingArt.secondaryColor == secondary &&
            existingArt.accentColor == accent
        ) return@withContext
        val updated = current.toMutableList()
        updated[idx] = current[idx].copy(
            track = current[idx].track.copy(
                artwork = existingArt.copy(
                    primaryColor = primary,
                    secondaryColor = secondary,
                    accentColor = accent
                )
            )
        )
        _entries.value = updated
        persist(updated)
    }

    suspend fun removeTrack(trackId: String) = withContext(Dispatchers.IO) {
        val updated = _entries.value.filterNot { it.track.id == trackId }
        _entries.value = updated
        persist(updated)
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        _entries.value = emptyList()
        runCatching { if (file.exists()) file.delete() }
    }

    private fun persist(list: List<HistoryEntry>) {
        runCatching {
            val arr = JSONArray()
            list.forEach { entry ->
                arr.put(
                    JSONObject().apply {
                        put("lastPlayedMs", entry.lastPlayedMs)
                        put("playCount", entry.playCount)
                        put("track", trackToJson(entry.track))
                    }
                )
            }
            val tmp = File(file.parentFile, "listening_history.tmp")
            tmp.writeText(arr.toString())
            tmp.renameTo(file)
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
        put("primaryColor", t.artwork.primaryColor.toArgb())
        put("secondaryColor", t.artwork.secondaryColor.toArgb())
        put("accentColor", t.artwork.accentColor.toArgb())
        put("style", t.artwork.style.name)
        put("monogram", t.artwork.monogram)
        put("imageUri", t.artwork.imageUri ?: "")
        put("mediaUri", t.mediaUri ?: "")
        put("youtubeVideoId", t.youtubeVideoId ?: "")
        put("folderPath", t.folderPath ?: "")
        put("isDownloaded", t.isDownloaded)
        put("year", t.year)
    }

    private fun jsonToTrack(o: JSONObject): Track {
        val bitDepthRaw = o.optInt("bitDepth", -1)
        return Track(
            id = o.optString("id"),
            title = o.optString("title"),
            artist = o.optString("artist"),
            album = o.optString("album"),
            albumId = o.optString("albumId"),
            durationSec = o.optInt("durationSec", 180),
            source = runCatching { AudioSource.valueOf(o.optString("source")) }.getOrDefault(AudioSource.LOCAL),
            format = AudioFormatInfo(
                codec = o.optString("codec", "MP3"),
                bitDepth = bitDepthRaw.takeIf { it > 0 },
                sampleRateHz = o.optInt("sampleRateHz", 44100),
                bitrateKbps = o.optInt("bitrateKbps", 320),
                qualityTier = runCatching { QualityTier.valueOf(o.optString("qualityTier")) }.getOrDefault(QualityTier.STANDARD),
                bitPerfectEligible = bitDepthRaw > 0
            ),
            artwork = ArtworkSpec(
                primaryColor = Color(o.optInt("primaryColor", 0xFFFF3B6B.toInt())),
                secondaryColor = Color(o.optInt("secondaryColor", 0xFF311B6E.toInt())),
                accentColor = Color(o.optInt("accentColor", 0xFF47D7FF.toInt())),
                style = runCatching { ArtworkStyle.valueOf(o.optString("style")) }.getOrDefault(ArtworkStyle.ORBITAL_RINGS),
                monogram = o.optString("monogram", "AU"),
                imageUri = o.optString("imageUri").takeIf { it.isNotBlank() }
            ),
            mediaUri = o.optString("mediaUri").takeIf { it.isNotBlank() },
            youtubeVideoId = o.optString("youtubeVideoId").takeIf { it.isNotBlank() },
            folderPath = o.optString("folderPath").takeIf { it.isNotBlank() },
            isDownloaded = o.optBoolean("isDownloaded", false),
            year = o.optInt("year", 2025)
        )
    }
}
