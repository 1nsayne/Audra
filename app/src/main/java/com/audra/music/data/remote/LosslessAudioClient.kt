package com.audra.music.data.remote

import android.util.Log
import androidx.compose.ui.graphics.Color
import com.audra.music.data.model.ArtworkSpec
import com.audra.music.data.model.ArtworkStyle
import com.audra.music.data.model.AudioFormatInfo
import com.audra.music.data.model.AudioSource
import com.audra.music.data.model.QualityTier
import com.audra.music.data.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * Legal, free Lossless Audio client supporting:
 * 1) OpenSubsonic / Navidrome / Jellyfin personal lossless servers (true 16-bit/24-bit FLAC/WAV/ALAC)
 * 2) Internet Archive (`archive.org`) public legal FLAC catalog (direct `.flac` streaming & downloads)
 * 3) Radio Paradise official free legal 16-bit / 44.1 kHz Ogg-FLAC live mixes
 */
class LosslessAudioClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()
) {
    companion object {
        private const val TAG = "AudraLossless"
        private const val SUBSONIC_API_VERSION = "1.16.1"
        private const val SUBSONIC_CLIENT_NAME = "Audra"
        private val SALT_CHARS = "abcdefghijklmnopqrstuvwxyz0123456789"
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }

    data class JellyfinAuthResult(
        val serverUrl: String,
        val accessToken: String,
        val userId: String,
        val userName: String,
        val serverName: String
    )

    data class PcLosslessPingResult(
        val serverUrl: String,
        val serverName: String,
        val totalTracks: Int,
        val losslessTracks: Int
    )

    data class RadioParadiseChannel(
        val chanId: Int,
        val id: String,
        val name: String,
        val subtitle: String,
        val streamUrl: String
    )

    val radioParadiseChannels: List<RadioParadiseChannel> = listOf(
        RadioParadiseChannel(
            chanId = 0,
            id = "rp_flac_main",
            name = "Radio Paradise — Main Mix",
            subtitle = "Eclectic lossless CD-quality FLAC radio",
            streamUrl = "https://stream.radioparadise.com/flac"
        ),
        RadioParadiseChannel(
            chanId = 1,
            id = "rp_flac_mellow",
            name = "Radio Paradise — Mellow Mix",
            subtitle = "Warm acoustic & chilled FLAC stream",
            streamUrl = "https://stream.radioparadise.com/mellow-flac"
        ),
        RadioParadiseChannel(
            chanId = 2,
            id = "rp_flac_rock",
            name = "Radio Paradise — Rock Mix",
            subtitle = "Guitar-forward lossless FLAC radio",
            streamUrl = "https://stream.radioparadise.com/rock-flac"
        ),
        RadioParadiseChannel(
            chanId = 3,
            id = "rp_flac_global",
            name = "Radio Paradise — Global Mix",
            subtitle = "World & global grooves in lossless FLAC",
            streamUrl = "https://stream.radioparadise.com/global-flac"
        )
    )

    // -------------------------------------------------------------------------
    // 1. OpenSubsonic / Navidrome / Jellyfin (Personal Lossless FLAC Server)
    // -------------------------------------------------------------------------

    private fun normalizeServerBase(rawUrl: String): String {
        val trimmed = rawUrl.trim().trimEnd('/')
        if (trimmed.isBlank()) return ""
        return if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) trimmed else "https://$trimmed"
    }

    private fun buildSubsonicAuthQuery(username: String, password: String): String {
        val rnd = SecureRandom()
        val salt = buildString(10) {
            repeat(10) { append(SALT_CHARS[rnd.nextInt(SALT_CHARS.length)]) }
        }
        val token = md5Hex(password + salt)
        val u = URLEncoder.encode(username.trim(), "UTF-8")
        return "u=$u&t=$token&s=$salt&v=$SUBSONIC_API_VERSION&c=$SUBSONIC_CLIENT_NAME&f=json"
    }

    private fun md5Hex(input: String): String {
        val bytes = MessageDigest.getInstance("MD5").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    suspend fun testSubsonicConnection(
        serverUrl: String,
        username: String,
        password: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val base = normalizeServerBase(serverUrl)
        if (base.isBlank() || username.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Enter server URL and username"))
        }
        runCatching {
            val url = "$base/rest/ping.view?${buildSubsonicAuthQuery(username, password)}"
            val req = Request.Builder().url(url).get().build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code} from server")
                val body = resp.body?.string().orEmpty()
                val root = JSONObject(body).optJSONObject("subsonic-response")
                    ?: error("Not a valid OpenSubsonic / Navidrome response")
                val status = root.optString("status")
                if (!status.equals("ok", ignoreCase = true)) {
                    val errMsg = root.optJSONObject("error")?.optString("message").orEmpty()
                        .ifBlank { "Authentication failed" }
                    error(errMsg)
                }
                val serverType = root.optString("type").ifBlank { "OpenSubsonic" }
                val serverVer = root.optString("serverVersion")
                    .ifBlank { root.optString("version", SUBSONIC_API_VERSION) }
                "$serverType $serverVer".trim()
            }
        }
    }

    suspend fun searchSubsonicLossless(
        serverUrl: String,
        username: String,
        password: String,
        query: String,
        limit: Int = 8
    ): List<Track> = withContext(Dispatchers.IO) {
        val base = normalizeServerBase(serverUrl)
        val q = query.trim()
        if (base.isBlank() || username.isBlank() || q.isBlank()) return@withContext emptyList()
        runCatching {
            val encodedQ = URLEncoder.encode(q, "UTF-8")
            val auth = buildSubsonicAuthQuery(username, password)
            val url = "$base/rest/search3.view?query=$encodedQ&songCount=$limit&albumCount=0&artistCount=0&$auth"
            val req = Request.Builder().url(url).get().build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val body = resp.body?.string().orEmpty()
                val songs = JSONObject(body)
                    .optJSONObject("subsonic-response")
                    ?.optJSONObject("searchResult3")
                    ?.optJSONArray("song")
                    ?: return@use emptyList()
                parseSubsonicSongs(base, username, password, songs)
            }
        }.getOrElse { e ->
            Log.w(TAG, "OpenSubsonic search failed: ${e.message}")
            emptyList()
        }
    }

    suspend fun findBestSubsonicMatch(
        serverUrl: String,
        username: String,
        password: String,
        title: String,
        artist: String
    ): ResolvedAudioStream? = withContext(Dispatchers.IO) {
        val cleanTitle = title.trim()
        val cleanArtist = artist.trim()
        if (cleanTitle.isBlank()) return@withContext null
        val candidates = searchSubsonicLossless(
            serverUrl = serverUrl,
            username = username,
            password = password,
            query = "$cleanTitle $cleanArtist".trim(),
            limit = 6
        )
        if (candidates.isEmpty()) return@withContext null

        val normTargetTitle = normalizeForMatch(cleanTitle)
        val normTargetArtist = normalizeForMatch(cleanArtist)

        val match = candidates.firstOrNull { c ->
            val ct = normalizeForMatch(c.title)
            val ca = normalizeForMatch(c.artist)
            val titleOk = ct == normTargetTitle || ct.contains(normTargetTitle) || normTargetTitle.contains(ct)
            val artistOk = normTargetArtist.isBlank() || ca.contains(normTargetArtist) || normTargetArtist.contains(ca)
            titleOk && artistOk && c.format.qualityTier in setOf(QualityTier.LOSSLESS, QualityTier.HI_RES_LOSSLESS)
        } ?: return@withContext null

        val uri = match.mediaUri ?: return@withContext null
        val ext = when (match.format.codec.uppercase()) {
            "FLAC" -> "flac"
            "WAV" -> "wav"
            "ALAC" -> "m4a"
            else -> "flac"
        }
        val mime = when (ext) {
            "wav" -> "audio/wav"
            "m4a" -> "audio/mp4"
            else -> "audio/flac"
        }
        ResolvedAudioStream(
            streamUrl = uri,
            mimeType = mime,
            fileExtension = ext,
            formatInfo = match.format,
            durationSec = match.durationSec
        )
    }

    private fun parseSubsonicSongs(
        base: String,
        username: String,
        password: String,
        songs: JSONArray
    ): List<Track> = buildList {
        for (i in 0 until songs.length()) {
            val s = songs.optJSONObject(i) ?: continue
            val songId = s.optString("id").takeIf { it.isNotBlank() } ?: continue
            val title = s.optString("title").ifBlank { continue }
            val artist = s.optString("artist").ifBlank { "Unknown Artist" }
            val album = s.optString("album").ifBlank { "Lossless Library" }
            val duration = s.optInt("duration", 0).coerceAtLeast(1)
            val suffix = s.optString("suffix", "flac").lowercase()
            val contentType = s.optString("contentType", "").lowercase()
            val bitRate = s.optInt("bitRate", 1000).coerceAtLeast(128)
            val bitDepth = s.optInt("bitDepth", 0).takeIf { it > 0 }
            val sampleRate = s.optInt("samplingRate", 0).takeIf { it > 0 } ?: 44100
            val coverArtId = s.optString("coverArt").takeIf { it.isNotBlank() }

            val codec = when {
                suffix == "flac" || contentType.contains("flac") -> "FLAC"
                suffix == "wav" || contentType.contains("wav") -> "WAV"
                suffix == "alac" -> "ALAC"
                suffix == "opus" -> "OPUS"
                suffix == "m4a" || suffix == "aac" -> "AAC"
                else -> suffix.uppercase().ifBlank { "FLAC" }
            }
            val isLossless = codec in setOf("FLAC", "WAV", "ALAC")
            val effectiveBitDepth = bitDepth ?: if (isLossless) 16 else null
            val isHiRes = isLossless && ((effectiveBitDepth ?: 16) >= 24 || sampleRate > 48000)
            val tier = when {
                isHiRes -> QualityTier.HI_RES_LOSSLESS
                isLossless -> QualityTier.LOSSLESS
                bitRate >= 160 -> QualityTier.HIGH_RES_STREAM
                else -> QualityTier.STANDARD
            }

            // format=raw requests the untouched bit-exact source file (zero server transcoding)
            val authStream = buildSubsonicAuthQuery(username, password)
            val encodedId = URLEncoder.encode(songId, "UTF-8")
            val streamUrl = "$base/rest/stream.view?id=$encodedId&format=raw&$authStream"
            val coverUrl = coverArtId?.let {
                val encCover = URLEncoder.encode(it, "UTF-8")
                "$base/rest/getCoverArt.view?id=$encCover&size=600&${buildSubsonicAuthQuery(username, password)}"
            }

            val trackId = "subsonic_$songId"
            add(
                Track(
                    id = trackId,
                    title = title,
                    artist = artist,
                    album = album,
                    albumId = "sub_alb_${abs(album.hashCode())}",
                    durationSec = duration,
                    source = AudioSource.YOUTUBE_MUSIC,
                    format = AudioFormatInfo(
                        codec = codec,
                        bitDepth = effectiveBitDepth,
                        sampleRateHz = sampleRate,
                        bitrateKbps = bitRate,
                        qualityTier = tier,
                        bitPerfectEligible = isLossless,
                        sourceOrigin = "Navidrome"
                    ),
                    artwork = ArtworkSpec(
                        primaryColor = Color(0xFFF59E0B),
                        secondaryColor = Color(0xFF1F2937),
                        accentColor = Color(0xFF38BDF8),
                        style = ArtworkStyle.entries[abs(trackId.hashCode()) % ArtworkStyle.entries.size],
                        monogram = title.take(2).uppercase().ifBlank { "FL" },
                        imageUri = coverUrl
                    ),
                    mediaUri = streamUrl,
                    folderPath = "/Music/Audra",
                    isDownloaded = false
                )
            )
        }
    }

    // -------------------------------------------------------------------------
    // 2. Internet Archive (`archive.org`) — Free Legal FLAC Catalog
    // -------------------------------------------------------------------------

    suspend fun searchInternetArchiveFlac(query: String, limit: Int = 5): List<Track> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.length < 2) return@withContext emptyList()
        runCatching {
            val safeQ = q.replace("\"", "").replace("(", "").replace(")", "")
            val lucene = "mediatype:audio AND format:\"Flac\" AND ($safeQ)"
            val encoded = URLEncoder.encode(lucene, "UTF-8")
            val searchUrl = "https://archive.org/advancedsearch.php?q=$encoded" +
                "&fl[]=identifier&fl[]=title&fl[]=creator&sort[]=downloads+desc&rows=4&output=json"
            val req = Request.Builder()
                .url(searchUrl)
                .header("User-Agent", "AudraMusic/1.3 (Open Lossless Client)")
                .get()
                .build()

            val docs = httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                JSONObject(resp.body?.string().orEmpty())
                    .optJSONObject("response")
                    ?.optJSONArray("docs")
            } ?: return@withContext emptyList()

            val results = mutableListOf<Track>()
            for (i in 0 until docs.length()) {
                if (results.size >= limit) break
                val doc = docs.optJSONObject(i) ?: continue
                val identifier = doc.optString("identifier").takeIf { it.isNotBlank() } ?: continue
                val itemTitle = doc.optString("title").ifBlank { identifier }
                val rawCreator = doc.opt("creator")
                val itemArtist = when (rawCreator) {
                    is JSONArray -> rawCreator.optString(0).ifBlank { "Internet Archive" }
                    is String -> rawCreator.ifBlank { "Internet Archive" }
                    else -> "Internet Archive"
                }

                val metaReq = Request.Builder()
                    .url("https://archive.org/metadata/${URLEncoder.encode(identifier, "UTF-8")}")
                    .header("User-Agent", "AudraMusic/1.3 (Open Lossless Client)")
                    .get()
                    .build()

                val files = runCatching {
                    httpClient.newCall(metaReq).execute().use { r ->
                        if (!r.isSuccessful) return@use null
                        JSONObject(r.body?.string().orEmpty()).optJSONArray("files")
                    }
                }.getOrNull() ?: continue

                // Prefer track-level `.flac` files with reasonable song duration (30s..20m)
                var addedForItem = 0
                for (fIdx in 0 until files.length()) {
                    if (results.size >= limit || addedForItem >= 2) break
                    val f = files.optJSONObject(fIdx) ?: continue
                    val fileName = f.optString("name")
                    if (!fileName.endsWith(".flac", ignoreCase = true)) continue
                    val sizeBytes = f.optString("size").toLongOrNull() ?: 0L
                    if (sizeBytes < 200_000L) continue
                    val lenSec = parseArchiveLengthSec(f.optString("length"))
                    if (lenSec in 1..25) continue

                    val trackTitle = f.optString("title").takeIf { it.isNotBlank() }
                        ?: fileName.substringAfterLast('/').substringBeforeLast('.').replace('_', ' ').trim()
                    val trackArtist = f.optString("artist").takeIf { it.isNotBlank() }
                        ?: f.optString("creator").takeIf { it.isNotBlank() }
                        ?: itemArtist
                    val trackAlbum = f.optString("album").takeIf { it.isNotBlank() } ?: itemTitle
                    val encodedPath = fileName.split("/").joinToString("/") { seg ->
                        URLEncoder.encode(seg, "UTF-8").replace("+", "%20")
                    }
                    val streamUrl = "https://archive.org/download/${URLEncoder.encode(identifier, "UTF-8")}/$encodedPath"
                    val thumbUrl = "https://archive.org/services/img/${URLEncoder.encode(identifier, "UTF-8")}"
                    val kbps = if (lenSec > 0 && sizeBytes > 0L) {
                        ((sizeBytes * 8L) / (lenSec * 1000L)).toInt().coerceIn(500, 4800)
                    } else 950
                    val isHiRes = kbps >= 1800
                    val trackId = "ia_flac_${abs((identifier + "_" + fileName).hashCode())}"

                    results.add(
                        Track(
                            id = trackId,
                            title = trackTitle,
                            artist = trackArtist,
                            album = trackAlbum,
                            albumId = "ia_alb_${abs(identifier.hashCode())}",
                            durationSec = if (lenSec > 0) lenSec else 210,
                            source = AudioSource.YOUTUBE_MUSIC,
                            format = AudioFormatInfo(
                                codec = "FLAC",
                                bitDepth = if (isHiRes) 24 else 16,
                                sampleRateHz = if (isHiRes) 96000 else 44100,
                                bitrateKbps = kbps,
                                qualityTier = if (isHiRes) QualityTier.HI_RES_LOSSLESS else QualityTier.LOSSLESS,
                                bitPerfectEligible = true,
                                sourceOrigin = "Archive"
                            ),
                            artwork = ArtworkSpec(
                                primaryColor = Color(0xFFF59E0B),
                                secondaryColor = Color(0xFF18181B),
                                accentColor = Color(0xFF2CE69B),
                                style = ArtworkStyle.entries[abs(trackId.hashCode()) % ArtworkStyle.entries.size],
                                monogram = trackTitle.take(2).uppercase().ifBlank { "FL" },
                                imageUri = thumbUrl
                            ),
                            mediaUri = streamUrl,
                            folderPath = "/Music/Audra",
                            isDownloaded = false
                        )
                    )
                    addedForItem++
                }
            }
            results
        }.getOrElse { e ->
            Log.w(TAG, "Internet Archive FLAC search failed: ${e.message}")
            emptyList()
        }
    }

    private fun parseArchiveLengthSec(raw: String): Int {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return 0
        if (trimmed.contains(':')) {
            val parts = trimmed.split(':').mapNotNull { it.toDoubleOrNull()?.toInt() }
            return when (parts.size) {
                2 -> parts[0] * 60 + parts[1]
                3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
                else -> 0
            }
        }
        return trimmed.toDoubleOrNull()?.toInt() ?: 0
    }

    // -------------------------------------------------------------------------
    // 3. Radio Paradise — Official Free Legal 16-bit / 44.1 kHz FLAC Live Radio
    // -------------------------------------------------------------------------

    suspend fun buildRadioParadiseTrack(channelIndex: Int = 0): Track = withContext(Dispatchers.IO) {
        val ch = radioParadiseChannels.getOrElse(channelIndex) { radioParadiseChannels.first() }
        var nowTitle = ch.name
        var nowArtist = "Radio Paradise · Live 16-bit FLAC"
        var nowAlbum = ch.subtitle
        var coverUrl: String? = null

        runCatching {
            val req = Request.Builder()
                .url("https://api.radioparadise.com/api/now_playing?chan=${ch.chanId}")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use
                val obj = JSONObject(resp.body?.string().orEmpty())
                val t = obj.optString("title").takeIf { it.isNotBlank() }
                val a = obj.optString("artist").takeIf { it.isNotBlank() }
                val alb = obj.optString("album").takeIf { it.isNotBlank() }
                val cov = obj.optString("cover").takeIf { it.isNotBlank() }
                if (t != null) nowTitle = "$t (${ch.name.substringAfter("— ").trim()})"
                if (a != null) nowArtist = "$a · Radio Paradise FLAC"
                if (alb != null) nowAlbum = alb
                if (cov != null) coverUrl = cov
            }
        }

        Track(
            id = ch.id,
            title = nowTitle,
            artist = nowArtist,
            album = nowAlbum,
            albumId = "rp_flac_radio",
            durationSec = 0,
            source = AudioSource.YOUTUBE_MUSIC,
            format = AudioFormatInfo(
                codec = "FLAC",
                bitDepth = 16,
                sampleRateHz = 44100,
                bitrateKbps = 920,
                qualityTier = QualityTier.LOSSLESS,
                bitPerfectEligible = true,
                sourceOrigin = "Radio Paradise"
            ),
            artwork = ArtworkSpec(
                primaryColor = Color(0xFF0EA5E9),
                secondaryColor = Color(0xFF0F172A),
                accentColor = Color(0xFFFBBF24),
                style = ArtworkStyle.entries.first(),
                monogram = "RP",
                imageUri = coverUrl
            ),
            mediaUri = ch.streamUrl,
            isDownloaded = false
        )
    }

    // -------------------------------------------------------------------------
    // 4. Jellyfin Account (Official Token Auth — stores AccessToken ONLY, never password!)
    // -------------------------------------------------------------------------

    private fun jellyfinAuthHeader(token: String? = null): String {
        val base = "MediaBrowser Client=\"Audra\", Device=\"Android\", DeviceId=\"audra-android-lossless\", Version=\"1.3.6\""
        return if (!token.isNullOrBlank()) "$base, Token=\"$token\"" else base
    }

    suspend fun authenticateJellyfin(
        rawServerUrl: String,
        username: String,
        password: String
    ): Result<JellyfinAuthResult> = withContext(Dispatchers.IO) {
        val base = normalizeServerBase(rawServerUrl)
        if (base.isBlank() || username.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Enter Jellyfin server URL and username"))
        }
        runCatching {
            val payload = JSONObject().apply {
                put("Username", username.trim())
                put("Pw", password)
            }
            val req = Request.Builder()
                .url("$base/Users/AuthenticateByName")
                .header("X-Emby-Authorization", jellyfinAuthHeader())
                .header("Accept", "application/json")
                .post(payload.toString().toRequestBody(JSON_MEDIA))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("Jellyfin login failed (HTTP ${resp.code})")
                val root = JSONObject(resp.body?.string().orEmpty())
                val token = root.optString("AccessToken").takeIf { it.isNotBlank() }
                    ?: error("Jellyfin did not return an AccessToken")
                val userObj = root.optJSONObject("User")
                val userId = userObj?.optString("Id").orEmpty().ifBlank { error("Missing Jellyfin User Id") }
                val userName = userObj?.optString("Name").orEmpty().ifBlank { username.trim() }
                val serverName = root.optString("ServerId").takeIf { it.isNotBlank() }?.let { "Jellyfin Server" } ?: "Jellyfin"
                JellyfinAuthResult(
                    serverUrl = base,
                    accessToken = token,
                    userId = userId,
                    userName = userName,
                    serverName = serverName
                )
            }
        }
    }

    suspend fun searchJellyfinLossless(
        serverUrl: String,
        userId: String,
        accessToken: String,
        query: String,
        limit: Int = 6
    ): List<Track> = withContext(Dispatchers.IO) {
        val base = normalizeServerBase(serverUrl)
        val q = query.trim()
        if (base.isBlank() || userId.isBlank() || accessToken.isBlank() || q.isBlank()) return@withContext emptyList()
        runCatching {
            val encQ = URLEncoder.encode(q, "UTF-8")
            val url = "$base/Users/${URLEncoder.encode(userId, "UTF-8")}/Items" +
                "?searchTerm=$encQ&IncludeItemTypes=Audio&Recursive=true&Fields=MediaSources&Limit=$limit"
            val req = Request.Builder()
                .url(url)
                .header("X-Emby-Authorization", jellyfinAuthHeader(accessToken))
                .header("Accept", "application/json")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val items = JSONObject(resp.body?.string().orEmpty()).optJSONArray("Items") ?: return@use emptyList()
                buildList {
                    for (i in 0 until items.length()) {
                        val item = items.optJSONObject(i) ?: continue
                        val id = item.optString("Id").takeIf { it.isNotBlank() } ?: continue
                        val title = item.optString("Name").takeIf { it.isNotBlank() } ?: continue
                        val artistsArr = item.optJSONArray("Artists")
                        val artist = artistsArr?.optString(0)?.takeIf { it.isNotBlank() }
                            ?: item.optString("AlbumArtist").ifBlank { "Unknown Artist" }
                        val album = item.optString("Album").ifBlank { "Jellyfin Library" }
                        val ticks = item.optLong("RunTimeTicks", 0L)
                        val durSec = if (ticks > 0L) (ticks / 10_000_000L).toInt().coerceAtLeast(1) else 200

                        val mediaSource = item.optJSONArray("MediaSources")?.optJSONObject(0)
                        val container = mediaSource?.optString("Container").orEmpty().lowercase()
                        val audioStream = mediaSource?.optJSONArray("MediaStreams")?.let { streams ->
                            (0 until streams.length()).mapNotNull { streams.optJSONObject(it) }
                                .firstOrNull { it.optString("Type").equals("Audio", ignoreCase = true) }
                        }
                        val rawCodec = audioStream?.optString("Codec").orEmpty().ifBlank { container }.lowercase()
                        val codec = when {
                            rawCodec.contains("flac") -> "FLAC"
                            rawCodec.contains("alac") -> "ALAC"
                            rawCodec.contains("wav") || rawCodec.contains("pcm") -> "WAV"
                            rawCodec.contains("opus") -> "OPUS"
                            rawCodec.contains("aac") || container == "m4a" -> "AAC"
                            rawCodec.contains("mp3") -> "MP3"
                            else -> rawCodec.uppercase().ifBlank { "FLAC" }
                        }
                        val isLossless = codec in setOf("FLAC", "WAV", "ALAC")
                        val bitDepth = audioStream?.optInt("BitDepth", 0)?.takeIf { it > 0 }
                            ?: if (isLossless) 16 else null
                        val sampleRate = audioStream?.optInt("SampleRate", 0)?.takeIf { it > 0 } ?: 44100
                        val bitrateBps = mediaSource?.optInt("Bitrate", 0)
                            ?.takeIf { it > 0 }
                            ?: audioStream?.optInt("BitRate", 0)
                            ?: if (isLossless) 1_000_000 else 256_000
                        val kbps = (bitrateBps / 1000).coerceAtLeast(96)
                        val isHiRes = isLossless && ((bitDepth ?: 16) >= 24 || sampleRate > 48000)
                        val tier = when {
                            isHiRes -> QualityTier.HI_RES_LOSSLESS
                            isLossless -> QualityTier.LOSSLESS
                            kbps >= 160 -> QualityTier.HIGH_RES_STREAM
                            else -> QualityTier.STANDARD
                        }

                        val encToken = URLEncoder.encode(accessToken, "UTF-8")
                        val streamUrl = "$base/Audio/${URLEncoder.encode(id, "UTF-8")}/stream?static=true&api_key=$encToken"
                        val coverUrl = "$base/Items/${URLEncoder.encode(id, "UTF-8")}/Images/Primary?maxWidth=600&api_key=$encToken"
                        val trackId = "jf_$id"

                        add(
                            Track(
                                id = trackId,
                                title = title,
                                artist = artist,
                                album = album,
                                albumId = "jf_alb_${abs(album.hashCode())}",
                                durationSec = durSec,
                                source = AudioSource.YOUTUBE_MUSIC,
                                format = AudioFormatInfo(
                                    codec = codec,
                                    bitDepth = bitDepth,
                                    sampleRateHz = sampleRate,
                                    bitrateKbps = kbps,
                                    qualityTier = tier,
                                    bitPerfectEligible = isLossless,
                                    sourceOrigin = "Jellyfin"
                                ),
                                artwork = ArtworkSpec(
                                    primaryColor = Color(0xFF8B5CF6),
                                    secondaryColor = Color(0xFF1E1B4B),
                                    accentColor = Color(0xFF38BDF8),
                                    style = ArtworkStyle.entries[abs(trackId.hashCode()) % ArtworkStyle.entries.size],
                                    monogram = title.take(2).uppercase().ifBlank { "JF" },
                                    imageUri = coverUrl
                                ),
                                mediaUri = streamUrl,
                                folderPath = "/Music/Audra",
                                isDownloaded = false
                            )
                        )
                    }
                }
            }
        }.getOrElse { e ->
            Log.w(TAG, "Jellyfin search failed: ${e.message}")
            emptyList()
        }
    }

    suspend fun findBestJellyfinMatch(
        serverUrl: String,
        userId: String,
        accessToken: String,
        title: String,
        artist: String
    ): ResolvedAudioStream? = withContext(Dispatchers.IO) {
        val candidates = searchJellyfinLossless(serverUrl, userId, accessToken, "$title $artist".trim(), limit = 6)
        if (candidates.isEmpty()) return@withContext null
        val normTargetTitle = normalizeForMatch(title)
        val normTargetArtist = normalizeForMatch(artist)
        val match = candidates.firstOrNull { c ->
            val ct = normalizeForMatch(c.title)
            val ca = normalizeForMatch(c.artist)
            val titleOk = ct == normTargetTitle || ct.contains(normTargetTitle) || normTargetTitle.contains(ct)
            val artistOk = normTargetArtist.isBlank() || ca.contains(normTargetArtist) || normTargetArtist.contains(ca)
            titleOk && artistOk && c.format.qualityTier in setOf(QualityTier.LOSSLESS, QualityTier.HI_RES_LOSSLESS)
        } ?: return@withContext null
        val uri = match.mediaUri ?: return@withContext null
        val ext = when (match.format.codec.uppercase()) {
            "FLAC" -> "flac"
            "WAV" -> "wav"
            "ALAC" -> "m4a"
            else -> "flac"
        }
        val mime = when (ext) {
            "wav" -> "audio/wav"
            "m4a" -> "audio/mp4"
            else -> "audio/flac"
        }
        ResolvedAudioStream(
            streamUrl = uri,
            mimeType = mime,
            fileExtension = ext,
            formatInfo = match.format,
            durationSec = match.durationSec
        )
    }

    // -------------------------------------------------------------------------
    // 5. Audra Desktop Built-In Wi-Fi Lossless Server (PC <-> Phone LAN FLAC)
    // -------------------------------------------------------------------------

    suspend fun testPcLosslessServer(
        rawServerUrl: String,
        pinToken: String
    ): Result<PcLosslessPingResult> = withContext(Dispatchers.IO) {
        val base = normalizeServerBase(rawServerUrl)
        if (base.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Enter your PC's Audra Lossless URL (e.g. http://192.168.1.5:45330)"))
        }
        runCatching {
            val url = "$base/api/ping?token=${URLEncoder.encode(pinToken.trim(), "UTF-8")}"
            val req = Request.Builder().url(url).get().build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.code == 401 || resp.code == 403) error("Invalid PIN token — check Audra Desktop Settings")
                if (!resp.isSuccessful) error("PC server unreachable (HTTP ${resp.code})")
                val obj = JSONObject(resp.body?.string().orEmpty())
                if (!obj.optBoolean("ok", false)) error(obj.optString("error", "Not an Audra PC Lossless Server"))
                PcLosslessPingResult(
                    serverUrl = base,
                    serverName = obj.optString("name", "Audra PC Lossless"),
                    totalTracks = obj.optInt("totalTracks", 0),
                    losslessTracks = obj.optInt("losslessTracks", 0)
                )
            }
        }
    }

    suspend fun searchPcLossless(
        rawServerUrl: String,
        pinToken: String,
        query: String,
        limit: Int = 6
    ): List<Track> = withContext(Dispatchers.IO) {
        val base = normalizeServerBase(rawServerUrl)
        val q = query.trim()
        if (base.isBlank() || q.isBlank()) return@withContext emptyList()
        runCatching {
            val url = "$base/api/search?q=${URLEncoder.encode(q, "UTF-8")}&limit=$limit&token=${URLEncoder.encode(pinToken.trim(), "UTF-8")}"
            val req = Request.Builder().url(url).get().build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("tracks") ?: return@use emptyList()
                buildList {
                    for (i in 0 until arr.length()) {
                        val t = arr.optJSONObject(i) ?: continue
                        val id = t.optString("id").takeIf { it.isNotBlank() } ?: continue
                        val title = t.optString("title").takeIf { it.isNotBlank() } ?: continue
                        val artist = t.optString("artist").ifBlank { "Unknown Artist" }
                        val album = t.optString("album").ifBlank { "PC Lossless Library" }
                        val dur = t.optInt("durationSec", 200).coerceAtLeast(1)
                        val codec = t.optString("codec", "FLAC").uppercase()
                        val isLossless = codec in setOf("FLAC", "WAV", "ALAC")
                        val bitDepth = t.optInt("bitDepth", 0).takeIf { it > 0 } ?: if (isLossless) 16 else null
                        val sampleRate = t.optInt("sampleRateHz", 44100).coerceAtLeast(44100)
                        val kbps = t.optInt("bitrateKbps", if (isLossless) 1000 else 256).coerceAtLeast(96)
                        val isHiRes = isLossless && ((bitDepth ?: 16) >= 24 || sampleRate > 48000)
                        val tier = when {
                            isHiRes -> QualityTier.HI_RES_LOSSLESS
                            isLossless -> QualityTier.LOSSLESS
                            kbps >= 160 -> QualityTier.HIGH_RES_STREAM
                            else -> QualityTier.STANDARD
                        }
                        val relStream = t.optString("streamPath").ifBlank { "/api/stream?id=${URLEncoder.encode(id, "UTF-8")}&token=${URLEncoder.encode(pinToken.trim(), "UTF-8")}" }
                        val fullStreamUrl = if (relStream.startsWith("http")) relStream else "$base$relStream"
                        val trackId = "pc_lossless_${abs(id.hashCode())}"

                        add(
                            Track(
                                id = trackId,
                                title = title,
                                artist = artist,
                                album = album,
                                albumId = "pc_alb_${abs(album.hashCode())}",
                                durationSec = dur,
                                source = AudioSource.YOUTUBE_MUSIC,
                                format = AudioFormatInfo(
                                    codec = codec,
                                    bitDepth = bitDepth,
                                    sampleRateHz = sampleRate,
                                    bitrateKbps = kbps,
                                    qualityTier = tier,
                                    bitPerfectEligible = isLossless,
                                    sourceOrigin = "PC Lossless"
                                ),
                                artwork = ArtworkSpec(
                                    primaryColor = Color(0xFF10B981),
                                    secondaryColor = Color(0xFF064E3B),
                                    accentColor = Color(0xFF34D399),
                                    style = ArtworkStyle.entries[abs(trackId.hashCode()) % ArtworkStyle.entries.size],
                                    monogram = title.take(2).uppercase().ifBlank { "PC" },
                                    imageUri = null
                                ),
                                mediaUri = fullStreamUrl,
                                folderPath = "/Music/Audra",
                                isDownloaded = false
                            )
                        )
                    }
                }
            }
        }.getOrElse { emptyList() }
    }

    suspend fun findBestPcLosslessMatch(
        rawServerUrl: String,
        pinToken: String,
        title: String,
        artist: String
    ): ResolvedAudioStream? = withContext(Dispatchers.IO) {
        val candidates = searchPcLossless(rawServerUrl, pinToken, "$title $artist".trim(), limit = 6)
        if (candidates.isEmpty()) return@withContext null
        val normTargetTitle = normalizeForMatch(title)
        val normTargetArtist = normalizeForMatch(artist)
        val match = candidates.firstOrNull { c ->
            val ct = normalizeForMatch(c.title)
            val ca = normalizeForMatch(c.artist)
            val titleOk = ct == normTargetTitle || ct.contains(normTargetTitle) || normTargetTitle.contains(ct)
            val artistOk = normTargetArtist.isBlank() || ca.contains(normTargetArtist) || normTargetArtist.contains(ca)
            titleOk && artistOk && c.format.qualityTier in setOf(QualityTier.LOSSLESS, QualityTier.HI_RES_LOSSLESS)
        } ?: return@withContext null
        val uri = match.mediaUri ?: return@withContext null
        val ext = when (match.format.codec.uppercase()) {
            "FLAC" -> "flac"
            "WAV" -> "wav"
            "ALAC" -> "m4a"
            else -> "flac"
        }
        val mime = when (ext) {
            "wav" -> "audio/wav"
            "m4a" -> "audio/mp4"
            else -> "audio/flac"
        }
        ResolvedAudioStream(
            streamUrl = uri,
            mimeType = mime,
            fileExtension = ext,
            formatInfo = match.format,
            durationSec = match.durationSec
        )
    }

    /**
     * Stash-style Lossless Source Priority Chain:
     * Queries connected lossless sources in order and returns the FIRST bit-exact lossless match:
     *   1) Audra PC Wi-Fi Lossless Server
     *   2) Connected Jellyfin Account (token-only)
     *   3) Connected Navidrome / OpenSubsonic Account
     */
    suspend fun resolveFirstConnectedLosslessMatch(
        ext: com.audra.music.data.model.ExtendedSettings,
        title: String,
        artist: String
    ): ResolvedAudioStream? {
        if (!ext.losslessAudioEnabled) return null
        if (ext.pcLosslessEnabled && ext.pcLosslessUrl.isNotBlank()) {
            val pc = findBestPcLosslessMatch(ext.pcLosslessUrl, ext.pcLosslessToken, title, artist)
            if (pc != null) return pc
        }
        if (ext.jellyfinEnabled && ext.jellyfinServerUrl.isNotBlank() && ext.jellyfinAccessToken.isNotBlank() && ext.jellyfinUserId.isNotBlank()) {
            val jf = findBestJellyfinMatch(ext.jellyfinServerUrl, ext.jellyfinUserId, ext.jellyfinAccessToken, title, artist)
            if (jf != null) return jf
        }
        if (ext.subsonicEnabled && ext.subsonicServerUrl.isNotBlank() && ext.subsonicUsername.isNotBlank()) {
            val sub = findBestSubsonicMatch(ext.subsonicServerUrl, ext.subsonicUsername, ext.subsonicPassword, title, artist)
            if (sub != null) return sub
        }
        return null
    }

    private fun normalizeForMatch(raw: String): String {
        return raw.lowercase()
            .replace(Regex("""\([^)]*\)|\[[^]]*]"""), " ")
            .replace(Regex("""[^a-z0-9\s]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }
}
