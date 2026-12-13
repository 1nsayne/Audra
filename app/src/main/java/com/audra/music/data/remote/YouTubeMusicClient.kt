package com.audra.music.data.remote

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
import java.util.concurrent.TimeUnit
import kotlin.math.abs

data class ResolvedAudioStream(
    val streamUrl: String,
    val mimeType: String,
    val fileExtension: String,
    val formatInfo: AudioFormatInfo,
    val durationSec: Int
)

class YouTubeMusicClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .build()
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val paletteSeeds = listOf(
        Triple(Color(0xFFFF3B6B), Color(0xFF5D2BFF), Color(0xFFFFB86C)),
        Triple(Color(0xFF00C6FF), Color(0xFF0052D4), Color(0xFF6EF3D6)),
        Triple(Color(0xFF9B7BFF), Color(0xFF281C59), Color(0xFFE0C3FC)),
        Triple(Color(0xFF2CE69B), Color(0xFF0B4F6C), Color(0xFFA2FFDF)),
        Triple(Color(0xFFFF6B4A), Color(0xFF6D1B4D), Color(0xFFFFD166))
    )

    suspend fun searchSongs(query: String, limit: Int = 18): List<Track> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()

        runCatching {
            val payload = JSONObject().apply {
                put("context", webRemixContext())
                put("query", trimmed)
                // InnerTube filter params for YouTube Music "Songs"
                put("params", "EgWKAQIIAWoKEAkQBRAKEAMQBA%3D%3D")
            }

            val req = Request.Builder()
                .url("https://music.youtube.com/youtubei/v1/search?prettyPrint=false")
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36")
                .header("Origin", "https://music.youtube.com")
                .header("Referer", "https://music.youtube.com/")
                .header("X-YouTube-Client-Name", "67")
                .header("X-YouTube-Client-Version", "1.20250101.01.00")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@use emptyList()
                parseSearchSongsResponse(JSONObject(body), limit)
            }
        }.getOrElse { emptyList() }
    }

    suspend fun fetchTrendingExplore(): List<Track> = withContext(Dispatchers.IO) {
        val queries = listOf("top hits 2026 official audio", "chill synthwave lo-fi hi-res")
        val combined = mutableListOf<Track>()
        for (q in queries) {
            combined.addAll(searchSongs(q, limit = 8))
        }
        combined.distinctBy { it.youtubeVideoId ?: it.id }.take(14)
    }

    suspend fun resolveAudioStream(videoId: String): ResolvedAudioStream? = withContext(Dispatchers.IO) {
        val clients = listOf(
            PlayerClientSpec(
                clientName = "ANDROID_VR",
                clientVersion = "1.60.19",
                clientHeaderId = "28",
                userAgent = "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
                extraFields = mapOf("deviceMake" to "Oculus", "deviceModel" to "Quest 3", "osName" to "Android", "osVersion" to "12L")
            ),
            PlayerClientSpec(
                clientName = "IOS",
                clientVersion = "20.10.4",
                clientHeaderId = "5",
                userAgent = "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)",
                extraFields = mapOf("deviceMake" to "Apple", "deviceModel" to "iPhone16,2", "osName" to "iPhone", "osVersion" to "18.3.2.22D82")
            ),
            PlayerClientSpec(
                clientName = "ANDROID_MUSIC",
                clientVersion = "7.29.52",
                clientHeaderId = "21",
                userAgent = "com.google.android.apps.youtube.music/7.29.52 (Linux; U; Android 14) gzip",
                extraFields = mapOf("osName" to "Android", "osVersion" to "14", "androidSdkVersion" to 34)
            )
        )

        for (spec in clients) {
            val resolved = tryResolveWithClient(videoId, spec)
            if (resolved != null) return@withContext resolved
        }
        null
    }

    private fun tryResolveWithClient(videoId: String, spec: PlayerClientSpec): ResolvedAudioStream? {
        return runCatching {
            val clientObj = JSONObject().apply {
                put("clientName", spec.clientName)
                put("clientVersion", spec.clientVersion)
                put("hl", "en")
                put("gl", "US")
                spec.extraFields.forEach { (k, v) -> put(k, v) }
            }

            val payload = JSONObject().apply {
                put("context", JSONObject().put("client", clientObj))
                put("videoId", videoId)
                put("contentCheckOk", true)
                put("racyCheckOk", true)
            }

            val req = Request.Builder()
                .url("https://youtubei.googleapis.com/youtubei/v1/player?prettyPrint=false")
                .header("User-Agent", spec.userAgent)
                .header("X-YouTube-Client-Name", spec.clientHeaderId)
                .header("X-YouTube-Client-Version", spec.clientVersion)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@use null

                val root = JSONObject(body)
                val streamingData = root.optJSONObject("streamingData") ?: return@use null
                val adaptive = streamingData.optJSONArray("adaptiveFormats") ?: return@use null
                val videoLengthSec = root.optJSONObject("videoDetails")
                    ?.optString("lengthSeconds")
                    ?.toIntOrNull() ?: 0

                val audioFormats = mutableListOf<JSONObject>()
                for (i in 0 until adaptive.length()) {
                    val fmt = adaptive.optJSONObject(i) ?: continue
                    val mime = fmt.optString("mimeType")
                    val directUrl = fmt.optString("url")
                    if (mime.startsWith("audio/") && directUrl.isNotBlank()) {
                        audioFormats.add(fmt)
                    }
                }
                if (audioFormats.isEmpty()) return@use null

                // Prefer highest-bitrate Opus/WebM, falling back to highest-bitrate M4A/AAC
                val best = audioFormats.maxByOrNull { fmt ->
                    val mime = fmt.optString("mimeType").lowercase()
                    val bitrate = fmt.optInt("averageBitrate", fmt.optInt("bitrate", 0))
                    val opusBonus = if (mime.contains("opus") || mime.contains("webm")) 40_000 else 0
                    bitrate + opusBonus
                } ?: return@use null

                val url = best.optString("url")
                val mime = best.optString("mimeType").substringBefore(";")
                val bitrateBps = best.optInt("averageBitrate", best.optInt("bitrate", 160_000))
                val sampleRate = best.optString("audioSampleRate").toIntOrNull() ?: 48000
                val isOpus = mime.contains("webm", ignoreCase = true) || best.optString("mimeType").contains("opus", ignoreCase = true)
                val codec = if (isOpus) "OPUS" else "AAC"
                val ext = if (isOpus) "webm" else "m4a"
                val kbps = (bitrateBps / 1000).coerceAtLeast(64)

                ResolvedAudioStream(
                    streamUrl = url,
                    mimeType = mime,
                    fileExtension = ext,
                    formatInfo = AudioFormatInfo(
                        codec = codec,
                        bitDepth = null,
                        sampleRateHz = sampleRate,
                        bitrateKbps = kbps,
                        qualityTier = if (isOpus || kbps >= 160) QualityTier.HIGH_RES_STREAM else QualityTier.STANDARD,
                        bitPerfectEligible = false
                    ),
                    durationSec = videoLengthSec
                )
            }
        }.getOrNull()
    }

    private fun parseSearchSongsResponse(root: JSONObject, limit: Int): List<Track> {
        val results = mutableListOf<Track>()
        val renderers = mutableListOf<JSONObject>()
        collectRenderers(root, "musicResponsiveListItemRenderer", renderers)

        for (item in renderers) {
            if (results.size >= limit) break
            val track = parseMusicListItem(item) ?: continue
            if (results.none { it.youtubeVideoId == track.youtubeVideoId }) {
                results.add(track)
            }
        }
        return results
    }

    private fun parseMusicListItem(item: JSONObject): Track? {
        val videoId = extractVideoId(item) ?: return null
        val flexColumns = item.optJSONArray("flexColumns") ?: return null

        val title = extractRunsText(
            flexColumns.optJSONObject(0)
                ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                ?.optJSONObject("text")
        ).ifBlank { return null }

        val subtitleRuns = flexColumns.optJSONObject(1)
            ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
            ?.optJSONObject("text")
            ?.optJSONArray("runs")

        val parts = mutableListOf<String>()
        if (subtitleRuns != null) {
            for (i in 0 until subtitleRuns.length()) {
                val text = subtitleRuns.optJSONObject(i)?.optString("text")?.trim().orEmpty()
                if (text.isNotBlank() && text != "•" && text != " & " && !text.equals("Song", ignoreCase = true)) {
                    parts.add(text)
                }
            }
        }

        val durationPart = parts.lastOrNull { it.matches(Regex("""\d{1,2}:\d{2}(:\d{2})?""")) }
        val durationSec = parseDurationToSeconds(durationPart) ?: 210
        val cleanParts = parts.filterNot { it == durationPart || it.contains("plays", ignoreCase = true) }
        val artist = cleanParts.firstOrNull() ?: "YouTube Music"
        val album = cleanParts.getOrNull(1) ?: "YouTube Music"

        val thumbUrl = extractBestThumbnail(item)
            ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"

        val seed = paletteSeeds[abs(videoId.hashCode()) % paletteSeeds.size]
        val style = ArtworkStyle.entries[abs(videoId.hashCode()) % ArtworkStyle.entries.size]

        return Track(
            id = "yt_$videoId",
            title = title,
            artist = artist,
            album = album,
            albumId = "yt_alb_${abs(album.hashCode())}",
            durationSec = durationSec,
            source = AudioSource.YOUTUBE_MUSIC,
            format = AudioFormatInfo(
                codec = "OPUS",
                bitDepth = null,
                sampleRateHz = 48000,
                bitrateKbps = 160,
                qualityTier = QualityTier.HIGH_RES_STREAM,
                bitPerfectEligible = false
            ),
            artwork = ArtworkSpec(
                primaryColor = seed.first,
                secondaryColor = seed.second,
                accentColor = seed.third,
                style = style,
                monogram = title.take(2).uppercase(),
                imageUri = thumbUrl
            ),
            mediaUri = null,
            youtubeVideoId = videoId,
            isDownloaded = false,
            isFavorite = false
        )
    }

    private fun extractVideoId(item: JSONObject): String? {
        item.optJSONObject("playlistItemData")?.optString("videoId")?.takeIf { it.isNotBlank() }?.let { return it }

        val overlayVid = item.optJSONObject("overlay")
            ?.optJSONObject("musicItemThumbnailOverlayRenderer")
            ?.optJSONObject("content")
            ?.optJSONObject("musicPlayButtonRenderer")
            ?.optJSONObject("playNavigationEndpoint")
            ?.optJSONObject("watchEndpoint")
            ?.optString("videoId")
        if (!overlayVid.isNullOrBlank()) return overlayVid

        val flex0 = item.optJSONArray("flexColumns")
            ?.optJSONObject(0)
            ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
            ?.optJSONObject("text")
            ?.optJSONArray("runs")
            ?.optJSONObject(0)
            ?.optJSONObject("navigationEndpoint")
            ?.optJSONObject("watchEndpoint")
            ?.optString("videoId")
        return flex0?.takeIf { it.isNotBlank() }
    }

    private fun extractBestThumbnail(item: JSONObject): String? {
        val thumbs = item.optJSONObject("thumbnail")
            ?.optJSONObject("musicThumbnailRenderer")
            ?.optJSONObject("thumbnail")
            ?.optJSONArray("thumbnails")
            ?: return null
        if (thumbs.length() == 0) return null
        val url = thumbs.optJSONObject(thumbs.length() - 1)?.optString("url").orEmpty()
        if (url.isBlank()) return null
        // Upgrade Google thumbnail size parameter to sharp 544x544 square artwork
        return url.replace(Regex("""=w\d+-h\d+"""), "=w544-h544")
    }

    private fun extractRunsText(obj: JSONObject?): String {
        val runs = obj?.optJSONArray("runs") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until runs.length()) {
            sb.append(runs.optJSONObject(i)?.optString("text").orEmpty())
        }
        return sb.toString().trim()
    }

    private fun parseDurationToSeconds(text: String?): Int? {
        if (text.isNullOrBlank()) return null
        val segs = text.split(":").mapNotNull { it.toIntOrNull() }
        return when (segs.size) {
            2 -> segs[0] * 60 + segs[1]
            3 -> segs[0] * 3600 + segs[1] * 60 + segs[2]
            else -> null
        }
    }

    private fun collectRenderers(node: Any?, key: String, out: MutableList<JSONObject>) {
        when (node) {
            is JSONObject -> {
                if (node.has(key)) {
                    node.optJSONObject(key)?.let { out.add(it) }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    if (k != key) collectRenderers(node.opt(k), key, out)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectRenderers(node.opt(i), key, out)
                }
            }
        }
    }

    private fun webRemixContext(): JSONObject = JSONObject().put(
        "client",
        JSONObject().apply {
            put("clientName", "WEB_REMIX")
            put("clientVersion", "1.20250101.01.00")
            put("hl", "en")
            put("gl", "US")
        }
    )

    private data class PlayerClientSpec(
        val clientName: String,
        val clientVersion: String,
        val clientHeaderId: String,
        val userAgent: String,
        val extraFields: Map<String, Any>
    )
}
