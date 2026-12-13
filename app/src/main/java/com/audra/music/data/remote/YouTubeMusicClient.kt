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
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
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
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
) {
    companion object {
        private const val TAG = "AudraYTMusic"
        private val newPipeInitialized = AtomicBoolean(false)
    }

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val paletteSeeds = listOf(
        Triple(Color(0xFFFF3B6B), Color(0xFF5D2BFF), Color(0xFFFFB86C)),
        Triple(Color(0xFF00C6FF), Color(0xFF0052D4), Color(0xFF6EF3D6)),
        Triple(Color(0xFF9B7BFF), Color(0xFF281C59), Color(0xFFE0C3FC)),
        Triple(Color(0xFF2CE69B), Color(0xFF0B4F6C), Color(0xFFA2FFDF)),
        Triple(Color(0xFFFF6B4A), Color(0xFF6D1B4D), Color(0xFFFFD166))
    )

    private fun ensureNewPipeInitialized() {
        if (newPipeInitialized.compareAndSet(false, true)) {
            NewPipe.init(
                AudraNewPipeDownloader(httpClient),
                Localization.DEFAULT,
                ContentCountry.DEFAULT
            )
        }
    }

    suspend fun searchSongs(query: String, limit: Int = 18): List<Track> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()

        runCatching {
            val payload = JSONObject().apply {
                put("context", webRemixContext())
                put("query", trimmed)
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
        }.getOrElse { e ->
            Log.w(TAG, "Search failed for '$query'", e)
            emptyList()
        }
    }

    suspend fun fetchTrendingExplore(): List<Track> = withContext(Dispatchers.IO) {
        val queries = listOf("top hits 2026 official audio", "chill synthwave lo-fi")
        val combined = mutableListOf<Track>()
        for (q in queries) {
            combined.addAll(searchSongs(q, limit = 8))
        }
        combined.distinctBy { it.youtubeVideoId ?: it.id }.take(14)
    }

    /**
     * Resolves a verified, deciphered YouTube audio stream via NewPipeExtractor v0.27.1
     * (handles signature deciphering, n-parameter transforms, and client fallback automatically).
     */
    suspend fun resolveAudioStream(videoId: String): ResolvedAudioStream? = withContext(Dispatchers.IO) {
        ensureNewPipeInitialized()

        runCatching {
            val url = "https://www.youtube.com/watch?v=$videoId"
            val info = StreamInfo.getInfo(ServiceList.YouTube, url)
            val durationSec = info.duration.toInt().coerceAtLeast(0)

            val progressiveAudio = info.audioStreams
                .filter { it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP && it.isUrl && !it.content.isNullOrBlank() }
                .sortedWith(
                    compareByDescending<org.schabi.newpipe.extractor.stream.AudioStream> {
                        val mime = it.format?.mimeType?.lowercase().orEmpty()
                        val codecBoost = if (mime.contains("mp4") || mime.contains("m4a")) 25 else if (mime.contains("opus") || mime.contains("webm")) 20 else 0
                        it.averageBitrate + codecBoost
                    }
                )

            // Pick the first stream whose URL verifies HTTP 200/206 on YouTube CDN
            val chosen = progressiveAudio.firstOrNull { stream ->
                verifyStreamReachable(stream.content)
            } ?: progressiveAudio.firstOrNull()

            if (chosen != null) {
                val mime = chosen.format?.mimeType ?: "audio/mp4"
                val isOpus = mime.contains("webm", ignoreCase = true) ||
                    chosen.codec.orEmpty().contains("opus", ignoreCase = true)
                val codec = if (isOpus) "OPUS" else "AAC"
                val ext = if (isOpus) "webm" else "m4a"
                val kbps = chosen.averageBitrate.takeIf { it > 0 } ?: 128

                Log.i(TAG, "Resolved $videoId -> $codec ${kbps}kbps ($mime)")
                return@runCatching ResolvedAudioStream(
                    streamUrl = chosen.content,
                    mimeType = mime,
                    fileExtension = ext,
                    formatInfo = AudioFormatInfo(
                        codec = codec,
                        bitDepth = null,
                        sampleRateHz = if (isOpus) 48000 else 44100,
                        bitrateKbps = kbps,
                        qualityTier = if (isOpus || kbps >= 160) QualityTier.HIGH_RES_STREAM else QualityTier.STANDARD,
                        bitPerfectEligible = false
                    ),
                    durationSec = durationSec
                )
            }

            // Fallback to HLS audio manifest if progressive streams are unavailable
            val hlsUrl = info.hlsUrl
            if (!hlsUrl.isNullOrBlank()) {
                Log.i(TAG, "Resolved $videoId via HLS manifest fallback")
                return@runCatching ResolvedAudioStream(
                    streamUrl = hlsUrl,
                    mimeType = "application/x-mpegURL",
                    fileExtension = "m4a",
                    formatInfo = AudioFormatInfo(
                        codec = "AAC HLS",
                        bitDepth = null,
                        sampleRateHz = 44100,
                        bitrateKbps = 128,
                        qualityTier = QualityTier.STANDARD,
                        bitPerfectEligible = false
                    ),
                    durationSec = durationSec
                )
            }

            null
        }.getOrElse { e ->
            Log.e(TAG, "NewPipeExtractor failed for $videoId", e)
            null
        }
    }

    private fun verifyStreamReachable(streamUrl: String): Boolean {
        return runCatching {
            val req = Request.Builder()
                .url(streamUrl)
                .header("User-Agent", AudraNewPipeDownloader.DEFAULT_USER_AGENT)
                .header("Range", "bytes=0-1023")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                resp.code == 200 || resp.code == 206
            }
        }.getOrDefault(false)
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
}
