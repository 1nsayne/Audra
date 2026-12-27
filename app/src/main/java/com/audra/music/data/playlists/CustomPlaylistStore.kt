package com.audra.music.data.playlists

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.audra.music.data.model.ArtworkSpec
import com.audra.music.data.model.ArtworkStyle
import com.audra.music.data.model.AudioFormatInfo
import com.audra.music.data.model.AudioSource
import com.audra.music.data.model.CollectionType
import com.audra.music.data.model.MusicCollection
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
import java.util.UUID
import kotlin.math.abs

data class CustomPlaylistEntity(
    val id: String,
    val name: String,
    val description: String,
    val tracks: List<Track>,
    val createdAtMs: Long = System.currentTimeMillis()
) {
    fun toMusicCollection(): MusicCollection {
        val defaultArt = ArtworkSpec(
            primaryColor = Color(0xFFFF3B6B),
            secondaryColor = Color(0xFF311B6E),
            accentColor = Color(0xFF47D7FF),
            style = ArtworkStyle.entries[abs(id.hashCode()) % ArtworkStyle.entries.size],
            monogram = name.take(2).uppercase().ifBlank { "PL" }
        )
        val art = tracks.firstOrNull { !it.artwork.imageUri.isNullOrBlank() }?.artwork
            ?: tracks.firstOrNull()?.artwork
            ?: defaultArt
        val hasLocal = tracks.any { it.source == AudioSource.LOCAL }
        val hasYt = tracks.any { it.source == AudioSource.YOUTUBE_MUSIC || it.source == AudioSource.DOWNLOADED }
        val source = when {
            hasLocal && !hasYt -> AudioSource.LOCAL
            hasYt && !hasLocal -> AudioSource.YOUTUBE_MUSIC
            else -> AudioSource.LOCAL
        }
        val subtitle = buildString {
            append("${tracks.size} ")
            append(if (tracks.size == 1) "track" else "tracks")
            append(" • Custom Playlist")
        }
        return MusicCollection(
            id = id,
            title = name,
            subtitle = subtitle,
            type = CollectionType.PLAYLIST,
            source = source,
            artwork = art,
            trackIds = tracks.map { it.id },
            description = description.ifBlank { "Custom Audra playlist mixing Local & YouTube Music" },
            isCustomEditable = true
        )
    }
}

class CustomPlaylistStore(context: Context) {

    private val file = File(context.filesDir, "custom_playlists.json")
    private val _playlists = MutableStateFlow<List<CustomPlaylistEntity>>(emptyList())
    val playlists: StateFlow<List<CustomPlaylistEntity>> = _playlists.asStateFlow()

    suspend fun load(): List<CustomPlaylistEntity> = withContext(Dispatchers.IO) {
        if (!file.exists()) {
            _playlists.value = emptyList()
            return@withContext emptyList()
        }
        val parsed = runCatching {
            val arr = JSONArray(file.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val tracksArr = obj.optJSONArray("tracks") ?: JSONArray()
                    val tracks = buildList {
                        for (t in 0 until tracksArr.length()) {
                            tracksArr.optJSONObject(t)?.let { jsonToTrack(it) }?.let { add(it) }
                        }
                    }
                    add(
                        CustomPlaylistEntity(
                            id = obj.optString("id"),
                            name = obj.optString("name", "Untitled Playlist"),
                            description = obj.optString("description", ""),
                            tracks = tracks,
                            createdAtMs = obj.optLong("createdAtMs", System.currentTimeMillis())
                        )
                    )
                }
            }
        }.getOrElse { emptyList() }
        _playlists.value = parsed
        parsed
    }

    suspend fun createPlaylist(
        name: String,
        description: String = "",
        initialTrack: Track? = null
    ): CustomPlaylistEntity = withContext(Dispatchers.IO) {
        val entity = CustomPlaylistEntity(
            id = "custom_pl_${UUID.randomUUID().toString().take(8)}",
            name = name.trim().ifBlank { "My Playlist" },
            description = description.trim(),
            tracks = listOfNotNull(initialTrack)
        )
        val updated = listOf(entity) + _playlists.value
        _playlists.value = updated
        persist(updated)
        entity
    }

    suspend fun renamePlaylist(
        playlistId: String,
        newName: String,
        newDescription: String
    ) = withContext(Dispatchers.IO) {
        val cleanName = newName.trim()
        if (cleanName.isBlank()) return@withContext
        val updated = _playlists.value.map {
            if (it.id == playlistId) it.copy(name = cleanName, description = newDescription.trim()) else it
        }
        _playlists.value = updated
        persist(updated)
    }

    suspend fun deletePlaylist(playlistId: String) = withContext(Dispatchers.IO) {
        val updated = _playlists.value.filterNot { it.id == playlistId }
        _playlists.value = updated
        persist(updated)
    }

    /**
     * Merges a synced custom playlist from Audra Desktop cleanly by ID (or case-insensitive name).
     * When [replaceTracks] is false (chunked full-library sync), appends unique tracks non-destructively.
     */
    suspend fun upsertSyncedPlaylist(
        id: String,
        name: String,
        description: String,
        tracks: List<Track>,
        createdAtMs: Long,
        replaceTracks: Boolean
    ): CustomPlaylistEntity = withContext(Dispatchers.IO) {
        val cleanName = name.trim().ifBlank { "Synced Playlist" }
        val existing = _playlists.value.find {
            it.id == id || it.name.equals(cleanName, ignoreCase = true)
        }
        val mergedEntity = if (existing != null) {
            val combinedTracks = if (replaceTracks) {
                tracks.distinctBy { it.youtubeVideoId ?: it.id }
            } else {
                (existing.tracks + tracks).distinctBy { it.youtubeVideoId ?: it.id }
            }
            existing.copy(
                name = cleanName,
                description = description.ifBlank { existing.description },
                tracks = combinedTracks
            )
        } else {
            CustomPlaylistEntity(
                id = id.ifBlank { "custom_pl_${UUID.randomUUID().toString().take(8)}" },
                name = cleanName,
                description = description.trim(),
                tracks = tracks.distinctBy { it.youtubeVideoId ?: it.id },
                createdAtMs = if (createdAtMs > 0L) createdAtMs else System.currentTimeMillis()
            )
        }
        val updated = if (existing != null) {
            _playlists.value.map { if (it.id == existing.id) mergedEntity else it }
        } else {
            listOf(mergedEntity) + _playlists.value
        }
        _playlists.value = updated
        persist(updated)
        mergedEntity
    }

    suspend fun addTrack(playlistId: String, track: Track): Boolean = withContext(Dispatchers.IO) {
        var added = false
        val updated = _playlists.value.map { pl ->
            if (pl.id == playlistId) {
                if (pl.tracks.any { it.id == track.id }) {
                    pl
                } else {
                    added = true
                    pl.copy(tracks = pl.tracks + track)
                }
            } else pl
        }
        if (added) {
            _playlists.value = updated
            persist(updated)
        }
        added
    }

    suspend fun removeTrack(playlistId: String, trackId: String) = withContext(Dispatchers.IO) {
        val updated = _playlists.value.map { pl ->
            if (pl.id == playlistId) pl.copy(tracks = pl.tracks.filterNot { it.id == trackId }) else pl
        }
        _playlists.value = updated
        persist(updated)
    }

    suspend fun moveTrack(playlistId: String, fromIndex: Int, toIndex: Int) = withContext(Dispatchers.IO) {
        val updated = _playlists.value.map { pl ->
            if (pl.id == playlistId && fromIndex in pl.tracks.indices && toIndex in pl.tracks.indices && fromIndex != toIndex) {
                val mutable = pl.tracks.toMutableList()
                val item = mutable.removeAt(fromIndex)
                mutable.add(toIndex, item)
                pl.copy(tracks = mutable)
            } else pl
        }
        _playlists.value = updated
        persist(updated)
    }

    private fun persist(list: List<CustomPlaylistEntity>) {
        runCatching {
            val arr = JSONArray()
            list.forEach { pl ->
                val tracksArr = JSONArray()
                pl.tracks.forEach { tracksArr.put(trackToJson(it)) }
                arr.put(
                    JSONObject().apply {
                        put("id", pl.id)
                        put("name", pl.name)
                        put("description", pl.description)
                        put("createdAtMs", pl.createdAtMs)
                        put("tracks", tracksArr)
                    }
                )
            }
            val tmp = File(file.parentFile, "custom_playlists.tmp")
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
