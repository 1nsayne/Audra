package com.audra.music.data.local

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.compose.ui.graphics.Color
import com.audra.music.data.model.ArtistItem
import com.audra.music.data.model.ArtworkSpec
import com.audra.music.data.model.ArtworkStyle
import com.audra.music.data.model.AudioFormatInfo
import com.audra.music.data.model.AudioSource
import com.audra.music.data.model.CollectionType
import com.audra.music.data.model.LyricLine
import com.audra.music.data.model.MusicCollection
import com.audra.music.data.model.QualityTier
import com.audra.music.data.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs

data class LocalScanResult(
    val tracks: List<Track>,
    val collections: List<MusicCollection>,
    val artists: List<ArtistItem>,
    val folders: List<Pair<String, Int>>
)

class LocalMusicRepository(private val context: Context) {

    private val paletteSeeds = listOf(
        Triple(Color(0xFFFF3B6B), Color(0xFF5D2BFF), Color(0xFFFFB86C)),
        Triple(Color(0xFF00C6FF), Color(0xFF0052D4), Color(0xFF6EF3D6)),
        Triple(Color(0xFFF5A623), Color(0xFF9B2C2C), Color(0xFFFFE082)),
        Triple(Color(0xFF2CE69B), Color(0xFF0B4F6C), Color(0xFFA2FFDF)),
        Triple(Color(0xFF9B7BFF), Color(0xFF281C59), Color(0xFFE0C3FC)),
        Triple(Color(0xFFFF6B4A), Color(0xFF6D1B4D), Color(0xFFFFD166))
    )

    private val nonMusicPathRegex = Regex(
        "(^|/)(ringtones?|notifications?|alarms?|whatsapp\\s*audio|voice\\s*notes?|call\\s*recordings?|recordings?|podcasts?|audiobooks?|telegram\\s*audio)(/|$)",
        RegexOption.IGNORE_CASE
    )
    private val nonMusicFileRegex = Regex(
        "^(ptt-|aud-\\d{8}-wa|call_|voice[\\s_-]?note|ringtone|notification|alarm)",
        RegexOption.IGNORE_CASE
    )

    suspend fun scanDeviceLibrary(
        favoriteIds: Set<String>,
        filterNonMusicAudio: Boolean = true,
        ignoreShortAudioSec: Int = 30,
        skipNomediaFolders: Boolean = true
    ): LocalScanResult = withContext(Dispatchers.IO) {
        val tracks = mutableListOf<Track>()

        val collectionUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.MIME_TYPE)
            add(MediaStore.Audio.Media.TRACK)
            add(MediaStore.Audio.Media.YEAR)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.Audio.Media.BITRATE)
            }
            @Suppress("DEPRECATION")
            add(MediaStore.Audio.Media.DATA)
        }.toTypedArray()

        val minDurationMs = (ignoreShortAudioSec.coerceAtLeast(0) * 1000L).coerceAtLeast(1000L)
        val selection = if (filterNonMusicAudio) {
            "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= $minDurationMs"
        } else {
            "${MediaStore.Audio.Media.DURATION} >= $minDurationMs"
        }
        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"

        try {
            context.contentResolver.query(
                collectionUri,
                projection,
                selection,
                null,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val trackCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
                val yearCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.YEAR)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val displayCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else -1
                val bitrateCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.BITRATE)
                } else -1
                @Suppress("DEPRECATION")
                val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)

                val albumArtBase = Uri.parse("content://media/external/audio/albumart")

                while (cursor.moveToNext()) {
                    val mediaId = cursor.getLong(idCol)
                    val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() } ?: "Untitled Track"
                    val rawArtist = cursor.getString(artistCol)?.takeIf { it.isNotBlank() && it != "<unknown>" }
                        ?: "Unknown Artist"
                    val rawAlbum = cursor.getString(albumCol)?.takeIf { it.isNotBlank() && it != "<unknown>" }
                        ?: "Singles"
                    val albumLongId = cursor.getLong(albumIdCol)
                    val durationMs = cursor.getLong(durationCol).coerceAtLeast(1000L)
                    val durationSec = (durationMs / 1000L).toInt()
                    val mime = cursor.getString(mimeCol) ?: "audio/mpeg"
                    val displayName = cursor.getString(displayCol) ?: ""
                    val sizeBytes = cursor.getLong(sizeCol)
                    val trackNum = cursor.getInt(trackCol).let { if (it > 1000) it % 1000 else it }.coerceAtLeast(1)
                    val year = cursor.getInt(yearCol).takeIf { it > 1900 } ?: 2025

                    val rawBitrateBps = if (bitrateCol >= 0) cursor.getInt(bitrateCol) else 0
                    val estimatedKbps = if (rawBitrateBps > 0) {
                        rawBitrateBps / 1000
                    } else if (sizeBytes > 0 && durationMs > 0) {
                        ((sizeBytes * 8L) / durationMs).toInt().coerceIn(64, 9600)
                    } else 320

                    val filePath = if (dataCol >= 0) cursor.getString(dataCol) else null
                    val folder = when {
                        relPathCol >= 0 && !cursor.getString(relPathCol).isNullOrBlank() ->
                            "/" + cursor.getString(relPathCol).trim('/')
                        !filePath.isNullOrBlank() ->
                            File(filePath).parent?.replace("/storage/emulated/0", "") ?: "/Music"
                        else -> "/Music"
                    }
                    if (filterNonMusicAudio && (nonMusicPathRegex.containsMatchIn(folder) || nonMusicFileRegex.containsMatchIn(displayName))) {
                        continue
                    }
                    if (skipNomediaFolders && !filePath.isNullOrBlank()) {
                        val parentDir = File(filePath).parentFile
                        if (parentDir != null && File(parentDir, ".nomedia").exists()) continue
                    }

                    // Normalize any nested Music/Audra subfolder under /Music/Audra for clean folder browsing
                    val normalizedFolder = folder.trimEnd('/').lowercase()
                    val displayFolder = if (normalizedFolder == "/music/audra" || normalizedFolder.startsWith("/music/audra/")) {
                        "/Music/Audra"
                    } else folder

                    // Parse "Artist - Title" fallback from filename when tags are missing
                    val baseDisplayName = displayName.substringBeforeLast('.')
                    val sepIdx = baseDisplayName.indexOf(" - ")
                    val resolvedArtist = if (rawArtist == "Unknown Artist" && sepIdx > 0 && sepIdx + 3 < baseDisplayName.length) {
                        baseDisplayName.substring(0, sepIdx).trim().ifBlank { rawArtist }
                    } else rawArtist
                    val resolvedTitle = if (sepIdx > 0 && sepIdx + 3 < baseDisplayName.length &&
                        (title == "Untitled Track" || title.equals(baseDisplayName, ignoreCase = true))
                    ) {
                        baseDisplayName.substring(sepIdx + 3).trim().ifBlank { title }
                    } else title

                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        mediaId
                    )
                    val artUri = resolvePerTrackLocalArtwork(
                        contentUri = contentUri,
                        mediaId = mediaId,
                        sizeBytes = sizeBytes,
                        rawAlbum = rawAlbum,
                        albumArtBase = albumArtBase,
                        albumLongId = albumLongId
                    )

                    val seedIdx = abs(rawAlbum.hashCode()) % paletteSeeds.size
                    val seed = paletteSeeds[seedIdx]
                    val style = ArtworkStyle.entries[abs(albumLongId.hashCode()) % ArtworkStyle.entries.size]
                    val monogram = resolvedTitle.split(" ").take(2).mapNotNull { it.firstOrNull()?.uppercaseChar() }
                        .joinToString("").ifEmpty { "AU" }

                    val format = buildFormatInfo(mime, displayName, estimatedKbps)
                    val lrcLyrics = filePath?.let { loadSidecarLrc(it) } ?: emptyList()

                    val trackId = "local_$mediaId"
                    tracks.add(
                        Track(
                            id = trackId,
                            title = resolvedTitle,
                            artist = resolvedArtist,
                            album = rawAlbum,
                            albumId = "album_$albumLongId",
                            durationSec = durationSec,
                            source = AudioSource.LOCAL,
                            format = format,
                            artwork = ArtworkSpec(
                                primaryColor = seed.first,
                                secondaryColor = seed.second,
                                accentColor = seed.third,
                                style = style,
                                monogram = monogram,
                                imageUri = artUri
                            ),
                            mediaUri = contentUri.toString(),
                            folderPath = displayFolder,
                            isDownloaded = true,
                            isFavorite = trackId in favoriteIds,
                            trackNumber = trackNum,
                            year = year,
                            lyrics = lrcLyrics
                        )
                    )
                }
            }
        } catch (_: SecurityException) {
            return@withContext LocalScanResult(emptyList(), emptyList(), emptyList(), emptyList())
        }

        // Build real Albums (skip generic folder/bucket names like "Audra", "Downloads", "Singles")
        val genericAlbumBuckets = setOf(
            "audra", "audra downloads", "singles", "download", "downloads",
            "music", "audio", "songs", "unknown", "<unknown>"
        )
        val albumCollections = tracks
            .filter { it.album.trim().lowercase() !in genericAlbumBuckets }
            .groupBy { it.albumId }
            .map { (albumId, albumTracks) ->
                val first = albumTracks.first()
                MusicCollection(
                    id = albumId,
                    title = first.album,
                    subtitle = "${first.artist} • ${first.format.codec}",
                    type = CollectionType.ALBUM,
                    source = AudioSource.LOCAL,
                    artwork = first.artwork,
                    trackIds = albumTracks.sortedBy { it.trackNumber }.map { it.id },
                    year = first.year,
                    description = "${albumTracks.size} local tracks • ${first.format.compactSpec}"
                )
            }
            .sortedByDescending { it.trackIds.size }

        // Build Smart Local Playlists (Favorites + Hi-Res Lossless)
        val smartPlaylists = buildList {
            val hiRes = tracks.filter {
                it.format.qualityTier == QualityTier.HI_RES_LOSSLESS || it.format.qualityTier == QualityTier.LOSSLESS
            }
            if (hiRes.isNotEmpty()) {
                add(
                    MusicCollection(
                        id = "pl_local_lossless",
                        title = "Local Lossless Masters",
                        subtitle = "${hiRes.size} FLAC / WAV / ALAC tracks",
                        type = CollectionType.MIX,
                        source = AudioSource.LOCAL,
                        artwork = hiRes.firstOrNull { !it.artwork.imageUri.isNullOrBlank() }?.artwork ?: hiRes.first().artwork,
                        trackIds = hiRes.map { it.id },
                        description = "Bit-perfect eligible lossless audio discovered on your device."
                    )
                )
            }
            val favs = tracks.filter { it.isFavorite }
            if (favs.isNotEmpty()) {
                add(
                    MusicCollection(
                        id = "pl_favorites",
                        title = "Liked Songs",
                        subtitle = "${favs.size} favorite tracks",
                        type = CollectionType.PLAYLIST,
                        source = AudioSource.LOCAL,
                        artwork = favs.firstOrNull { !it.artwork.imageUri.isNullOrBlank() }?.artwork ?: favs.first().artwork,
                        trackIds = favs.map { it.id },
                        description = "Your starred tracks in Audra."
                    )
                )
            }
        }

        val artists = tracks
            .groupBy { it.artist }
            .map { (artistName, artistTracks) ->
                ArtistItem(
                    id = "artist_${abs(artistName.hashCode())}",
                    name = artistName,
                    monthlyListeners = "${artistTracks.map { it.album }.distinct().size} albums on device",
                    trackCount = artistTracks.size,
                    artwork = artistTracks.first().artwork
                )
            }
            .sortedByDescending { it.trackCount }

        val folders = tracks
            .groupBy { it.folderPath ?: "/Music" }
            .map { (path, list) -> path to list.size }
            .sortedByDescending { it.second }

        LocalScanResult(
            tracks = tracks,
            collections = smartPlaylists + albumCollections,
            artists = artists,
            folders = folders
        )
    }

    private fun buildFormatInfo(mime: String, displayName: String, bitrateKbps: Int): AudioFormatInfo {
        val lowerName = displayName.lowercase()
        val lowerMime = mime.lowercase()

        val codec = when {
            lowerMime.contains("flac") || lowerName.endsWith(".flac") -> "FLAC"
            lowerMime.contains("wav") || lowerMime.contains("x-wav") || lowerName.endsWith(".wav") -> "WAV"
            lowerMime.contains("alac") || lowerName.endsWith(".alac") -> "ALAC"
            lowerMime.contains("opus") || lowerName.endsWith(".opus") -> "OPUS"
            lowerMime.contains("ogg") || lowerMime.contains("vorbis") || lowerName.endsWith(".ogg") -> "OGG"
            lowerMime.contains("mp4") || lowerMime.contains("aac") || lowerName.endsWith(".m4a") ->
                if (bitrateKbps > 650) "ALAC" else "AAC"
            else -> "MP3"
        }

        val isLossless = codec in setOf("FLAC", "WAV", "ALAC")
        val isHiRes = isLossless && bitrateKbps >= 1600
        val bitDepth = when {
            isHiRes -> 24
            isLossless -> 16
            else -> null
        }
        val sampleRate = when {
            isHiRes && bitrateKbps >= 3800 -> 192000
            isHiRes -> 96000
            codec == "OPUS" -> 48000
            else -> 44100
        }
        val tier = when {
            isHiRes -> QualityTier.HI_RES_LOSSLESS
            isLossless -> QualityTier.LOSSLESS
            bitrateKbps >= 256 -> QualityTier.HIGH_RES_STREAM
            else -> QualityTier.STANDARD
        }

        return AudioFormatInfo(
            codec = codec,
            bitDepth = bitDepth,
            sampleRateHz = sampleRate,
            bitrateKbps = bitrateKbps,
            qualityTier = tier,
            bitPerfectEligible = isLossless
        )
    }

    private val localArtCacheDir: File by lazy {
        File(context.cacheDir, "local_art").apply { mkdirs() }
    }

    private fun resolvePerTrackLocalArtwork(
        contentUri: Uri,
        mediaId: Long,
        sizeBytes: Long,
        rawAlbum: String,
        albumArtBase: Uri,
        albumLongId: Long
    ): String? {
        val cachedArt = File(localArtCacheDir, "local_${mediaId}_${sizeBytes}.jpg")
        if (cachedArt.exists() && cachedArt.length() > 128L) {
            return Uri.fromFile(cachedArt).toString()
        }

        // Extract THIS exact audio file's embedded ID3/FLAC/MP4 cover so unrelated files in /Download never share one cover!
        val embeddedBytes = runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, contentUri)
                retriever.embeddedPicture
            } finally {
                runCatching { retriever.release() }
            }
        }.getOrNull()

        if (embeddedBytes != null && embeddedBytes.size > 128) {
            val saved = runCatching {
                cachedArt.writeBytes(embeddedBytes)
                true
            }.getOrDefault(false)
            if (saved) return Uri.fromFile(cachedArt).toString()
        }

        // Only fall back to MediaStore album-level art for genuine album tags,
        // never generic folders like Download/Music/Singles where Android shares one ALBUM_ID across unrelated songs.
        val normAlbum = rawAlbum.trim().lowercase()
        val isGenericBucket = normAlbum.isBlank() ||
            normAlbum in setOf(
                "singles", "download", "downloads", "music", "audio", "songs",
                "unknown", "<unknown>", "recordings", "snaptube", "telegram",
                "whatsapp audio", "bluetooth", "media", "mp3", "audra", "audra downloads"
            )
        return if (!isGenericBucket && albumLongId > 0L) {
            ContentUris.withAppendedId(albumArtBase, albumLongId).toString()
        } else {
            null
        }
    }

    private fun loadSidecarLrc(audioFilePath: String): List<LyricLine> {
        return try {
            val audioFile = File(audioFilePath)
            val lrcFile = File(audioFile.parentFile, "${audioFile.nameWithoutExtension}.lrc")
            if (!lrcFile.exists() || !lrcFile.canRead()) return emptyList()
            val regex = Regex("""\[(\d{1,2}):(\d{2})(?:\.\d{1,3})?](.*)""")
            lrcFile.readLines().mapNotNull { raw ->
                val match = regex.find(raw.trim()) ?: return@mapNotNull null
                val mins = match.groupValues[1].toIntOrNull() ?: return@mapNotNull null
                val secs = match.groupValues[2].toIntOrNull() ?: return@mapNotNull null
                val text = match.groupValues[3].trim()
                if (text.isEmpty()) null else LyricLine(timeSec = mins * 60 + secs, text = text)
            }.sortedBy { it.timeSec }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
