package com.audra.music.data.remote

import android.util.Log
import androidx.compose.ui.graphics.Color
import com.audra.music.data.model.ArtistProfile
import com.audra.music.data.model.ArtworkSpec
import com.audra.music.data.model.ArtworkStyle
import com.audra.music.data.model.AudioFormatInfo
import com.audra.music.data.model.AudioSource
import com.audra.music.data.model.CollectionType
import com.audra.music.data.model.MoodCategoryShelf
import com.audra.music.data.model.MoodGenreItem
import com.audra.music.data.model.MusicCollection
import com.audra.music.data.model.QualityTier
import com.audra.music.data.model.SearchArtistResult
import com.audra.music.data.model.SearchResultsBundle
import com.audra.music.data.model.Track
import com.audra.music.data.model.TrackRelatedContent
import com.audra.music.data.model.YouTubeAccountInfo
import com.audra.music.data.remote.YouTubeAuthHelper.applyYouTubeMusicAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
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
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs

data class ResolvedAudioStream(
    val streamUrl: String,
    val mimeType: String,
    val fileExtension: String,
    val formatInfo: AudioFormatInfo,
    val durationSec: Int,
    val loudnessDb: Float? = null
)

class YouTubeMusicClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectionPool(ConnectionPool(8, 5, TimeUnit.MINUTES))
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
) {
    companion object {
        private const val TAG = "AudraYTMusic"
        private const val WEB_REMIX_CLIENT_VERSION = "1.20260401.01.00"
        private const val YT_WEB_CLIENT_VERSION = "2.20260401.01.00"
        private const val YT_ANDROID_CLIENT_VERSION = "20.10.38"
        private const val WEB_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/135.0.0.0 Safari/537.36"
        private const val STREAM_CACHE_TTL_MS = 45L * 60L * 1000L
        private const val VISITOR_DATA_TTL_MS = 30L * 60L * 1000L
        private const val VISIONOS_CLIENT_NAME = "VISIONOS"
        private const val VISIONOS_CLIENT_VERSION = "1.04"
        private const val VISIONOS_DEVICE_MODEL = "RealityDevice17,1"
        private const val VISIONOS_OS_VERSION = "26.6.0.23O770"
        private const val VISIONOS_USER_AGENT =
            "com.google.ios.youtube/1.04 (RealityDevice17,1; U; CPU OS 26_6_0 like Mac OS X; en_US)"
        private const val TOKEN_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
        private val newPipeInitialized = AtomicBoolean(false)
    }

    private data class CachedStreamEntry(
        val stream: ResolvedAudioStream,
        val cachedAtMs: Long
    )

    private val streamCache = ConcurrentHashMap<String, CachedStreamEntry>()
    private val visitorDataLock = Any()
    @Volatile
    private var cachedVisionOsVisitorData: String? = null
    @Volatile
    private var cachedVisionOsVisitorAtMs: Long = 0L
    @Volatile
    private var cachedWebRemixVisitorData: String? = null

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    @Volatile
    var authCookie: String? = null
    @Volatile
    var countryCode: String = Locale.getDefault().country.ifBlank { "US" }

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

    private fun Request.Builder.applyYtMusicHeaders(useAuth: Boolean = true): Request.Builder {
        header("User-Agent", WEB_USER_AGENT)
        header("Origin", "https://music.youtube.com")
        header("Referer", "https://music.youtube.com/")
        header("Accept-Language", "en-US,en;q=0.9")
        header("X-YouTube-Client-Name", "67")
        header("X-YouTube-Client-Version", WEB_REMIX_CLIENT_VERSION)
        cachedWebRemixVisitorData?.takeIf { it.isNotBlank() }?.let {
            header("X-Goog-Visitor-Id", it)
        }
        val cookie = authCookie?.takeIf { useAuth && it.isNotBlank() }
        if (cookie != null) {
            applyYouTubeMusicAuth(cookie)
        } else {
            // Bypass regional EU/carrier consent gates for anonymous requests
            header("Cookie", "SOCS=CAI")
        }
        return this
    }

    private fun captureVisitorData(root: JSONObject?) {
        val vd = root?.optJSONObject("responseContext")?.optString("visitorData")?.trim()
        if (!vd.isNullOrBlank()) {
            cachedWebRemixVisitorData = vd
        }
    }

    private fun hasAnySearchRenderers(root: JSONObject): Boolean {
        val list = mutableListOf<JSONObject>()
        collectRenderers(root, "musicResponsiveListItemRenderer", list)
        if (list.isNotEmpty()) return true
        collectRenderers(root, "musicCardShelfRenderer", list)
        return list.isNotEmpty()
    }

    /**
     * Resilient YouTube Music search call that survives:
     * 1) Stale/expired Google auth cookies (automatic anonymous retry)
     * 2) Regional consent gates (SOCS=CAI cookie + Accept-Language)
     * 3) Countries/carriers where YT Music catalog is restricted (automatic gl=US fallback)
     */
    private fun executeYtMusicSearchJson(query: String, params: String? = null): JSONObject? {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return null

        fun perform(useAuth: Boolean, glOverride: String?): JSONObject? = runCatching {
            val payload = JSONObject().apply {
                put("context", webRemixContext(glOverride))
                put("query", trimmed)
                if (!params.isNullOrBlank()) put("params", params)
            }
            val req = Request.Builder()
                .url("https://music.youtube.com/youtubei/v1/search?prettyPrint=false")
                .applyYtMusicHeaders(useAuth = useAuth)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    Log.w(TAG, "YTM search HTTP ${resp.code} (auth=$useAuth, gl=${glOverride ?: countryCode}) for '$trimmed'")
                    return@use null
                }
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@use null
                val json = JSONObject(body)
                captureVisitorData(json)
                json
            }
        }.getOrElse { e ->
            Log.w(TAG, "YTM search error (auth=$useAuth, gl=${glOverride ?: countryCode}) for '$trimmed'", e)
            null
        }

        val hasAuth = !authCookie.isNullOrBlank()
        val primary = perform(useAuth = hasAuth, glOverride = null)
        if (primary != null && hasAnySearchRenderers(primary)) return primary

        // Retry anonymously if user had a potentially stale/rate-limited cookie
        if (hasAuth) {
            val anon = perform(useAuth = false, glOverride = null)
            if (anon != null && hasAnySearchRenderers(anon)) return anon
        }

        // Retry with US catalog if local country returned empty or blocked YT Music
        val currentGl = countryCode.uppercase().ifBlank { "US" }
        if (currentGl != "US") {
            val usFallback = perform(useAuth = false, glOverride = "US")
            if (usFallback != null && hasAnySearchRenderers(usFallback)) return usFallback
        }

        return primary
    }

    suspend fun fetchSearchSuggestions(input: String): List<String> = withContext(Dispatchers.IO) {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()

        fun requestYtMusicSuggestions(useAuth: Boolean): List<String> = runCatching {
            val payload = JSONObject().apply {
                put("context", webRemixContext())
                put("input", trimmed)
            }
            val req = Request.Builder()
                .url("https://music.youtube.com/youtubei/v1/music/get_search_suggestions?prettyPrint=false")
                .applyYtMusicHeaders(useAuth = useAuth)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@use emptyList()
                val root = JSONObject(body)
                captureVisitorData(root)
                val renderers = mutableListOf<JSONObject>()
                collectRenderers(root, "searchSuggestionRenderer", renderers)
                val out = mutableListOf<String>()
                for (r in renderers) {
                    val text = extractRunsText(r.optJSONObject("suggestion"))
                    if (text.isNotBlank() && out.none { it.equals(text, ignoreCase = true) }) {
                        out.add(text)
                    }
                    if (out.size >= 8) break
                }
                out
            }
        }.getOrElse { emptyList() }

        val hasAuth = !authCookie.isNullOrBlank()
        val ytmPrimary = requestYtMusicSuggestions(useAuth = hasAuth)
        if (ytmPrimary.isNotEmpty()) return@withContext ytmPrimary

        if (hasAuth) {
            val ytmAnon = requestYtMusicSuggestions(useAuth = false)
            if (ytmAnon.isNotEmpty()) return@withContext ytmAnon
        }

        // Ultra-fast public YouTube autocomplete fallback (works even if music.youtube.com is blocked)
        runCatching {
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            val req = Request.Builder()
                .url("https://suggestqueries-clients6.youtube.com/complete/search?client=firefox&ds=yt&q=$encoded")
                .header("User-Agent", WEB_USER_AGENT)
                .header("Accept-Language", "en-US,en;q=0.9")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@use emptyList()
                val arr = JSONArray(body)
                val items = arr.optJSONArray(1) ?: return@use emptyList()
                val out = mutableListOf<String>()
                for (i in 0 until items.length()) {
                    val text = items.optString(i).trim()
                    if (text.isNotBlank() && out.none { it.equals(text, ignoreCase = true) }) {
                        out.add(text)
                    }
                    if (out.size >= 8) break
                }
                out
            }
        }.getOrElse { emptyList() }
    }

    /**
     * Unfiltered YouTube Music search (exact same endpoint as the YT Music "All" tab).
     * Captures the Top Result card (musicCardShelfRenderer) plus Songs, Videos, Artists,
     * Albums, and Playlists using structural endpoint/video-type detection so it works
     * consistently across all phones, locales, and languages.
     */
    suspend fun searchGeneral(query: String, limit: Int = 20): SearchResultsBundle =
        withContext(Dispatchers.IO) {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) return@withContext SearchResultsBundle()
            val root = executeYtMusicSearchJson(trimmed, params = null) ?: return@withContext SearchResultsBundle()

            var topResultTrack: Track? = null
            var topResultIsVideo = false
            val songs = mutableListOf<Track>()
            val videos = mutableListOf<Track>()
            val artists = mutableListOf<SearchArtistResult>()
            val albums = mutableListOf<MusicCollection>()
            val playlists = mutableListOf<MusicCollection>()
            val seenVideoIds = mutableSetOf<String>()
            val seenArtistIds = mutableSetOf<String>()
            val seenCollectionIds = mutableSetOf<String>()

            fun addPlayable(track: Track, isVideo: Boolean) {
                val vid = track.youtubeVideoId ?: track.id
                if (!seenVideoIds.add(vid)) return
                if (isVideo) {
                    if (videos.size < limit) videos.add(track)
                } else {
                    if (songs.size < limit) songs.add(track)
                }
            }

            // 1. Parse Top Result card (musicCardShelfRenderer) + any nested sub-tracks
            val cardShelves = mutableListOf<JSONObject>()
            collectRenderers(root, "musicCardShelfRenderer", cardShelves)
            for (card in cardShelves) {
                val parsedTop = parseCardShelfTopResult(card)
                if (parsedTop != null) {
                    val (track, isVideo) = parsedTop
                    if (topResultTrack == null) {
                        topResultTrack = track
                        topResultIsVideo = isVideo
                    }
                    addPlayable(track, isVideo)
                } else {
                    // Top result might be an Artist, Album, or Playlist
                    val navBrowse = card.optJSONObject("title")
                        ?.optJSONArray("runs")
                        ?.optJSONObject(0)
                        ?.optJSONObject("navigationEndpoint")
                        ?.optJSONObject("browseEndpoint")
                        ?: card.optJSONObject("onTap")?.optJSONObject("browseEndpoint")
                    val browseId = navBrowse?.optString("browseId")?.trim().orEmpty()
                    val title = extractRunsText(card.optJSONObject("title"))
                    val subtitle = extractRunsText(card.optJSONObject("subtitle"))
                    val thumb = extractBestThumbnail(card)
                    if (browseId.isNotBlank() && title.isNotBlank()) {
                        val pageType = navBrowse
                            ?.optJSONObject("browseEndpointContextSupportedConfigs")
                            ?.optJSONObject("browseEndpointContextMusicConfig")
                            ?.optString("pageType").orEmpty()
                        val seed = paletteSeeds[abs(browseId.hashCode()) % paletteSeeds.size]
                        when {
                            pageType.contains("ARTIST", ignoreCase = true) || browseId.startsWith("UC") -> {
                                if (seenArtistIds.add(browseId)) {
                                    artists.add(
                                        SearchArtistResult(
                                            id = "yt_art_$browseId",
                                            name = title,
                                            subtitle = subtitle.ifBlank { "Artist" },
                                            browseId = browseId,
                                            artwork = ArtworkSpec(
                                                primaryColor = seed.first,
                                                secondaryColor = seed.second,
                                                accentColor = seed.third,
                                                style = ArtworkStyle.ORBITAL_RINGS,
                                                monogram = title.take(2).uppercase(),
                                                imageUri = thumb
                                            )
                                        )
                                    )
                                }
                            }
                            pageType.contains("ALBUM", ignoreCase = true) || browseId.startsWith("MPREb") || browseId.startsWith("OLAK") -> {
                                if (seenCollectionIds.add(browseId)) {
                                    albums.add(
                                        MusicCollection(
                                            id = "yt_salb_$browseId",
                                            title = title,
                                            subtitle = subtitle.ifBlank { "Album" },
                                            type = CollectionType.ALBUM,
                                            source = AudioSource.YOUTUBE_MUSIC,
                                            artwork = ArtworkSpec(
                                                primaryColor = seed.first,
                                                secondaryColor = seed.second,
                                                accentColor = seed.third,
                                                style = ArtworkStyle.entries[abs(title.hashCode()) % ArtworkStyle.entries.size],
                                                monogram = title.take(2).uppercase(),
                                                imageUri = thumb
                                            ),
                                            trackIds = emptyList(),
                                            description = subtitle,
                                            ytBrowseId = browseId
                                        )
                                    )
                                }
                            }
                            pageType.contains("PLAYLIST", ignoreCase = true) || browseId.startsWith("VL") || browseId.startsWith("PL") -> {
                                if (seenCollectionIds.add(browseId)) {
                                    playlists.add(
                                        MusicCollection(
                                            id = "yt_spl_$browseId",
                                            title = title,
                                            subtitle = subtitle.ifBlank { "Playlist" },
                                            type = CollectionType.PLAYLIST,
                                            source = AudioSource.YOUTUBE_MUSIC,
                                            artwork = ArtworkSpec(
                                                primaryColor = seed.first,
                                                secondaryColor = seed.second,
                                                accentColor = seed.third,
                                                style = ArtworkStyle.entries[abs(title.hashCode()) % ArtworkStyle.entries.size],
                                                monogram = title.take(2).uppercase(),
                                                imageUri = thumb
                                            ),
                                            trackIds = emptyList(),
                                            description = subtitle,
                                            ytBrowseId = browseId
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                // Parse nested songs/videos shown inside the Top Result card's contents array
                val nestedItems = mutableListOf<JSONObject>()
                collectRenderers(card.optJSONArray("contents"), "musicResponsiveListItemRenderer", nestedItems)
                for (item in nestedItems) {
                    val t = parseMusicListItem(item) ?: continue
                    addPlayable(t, isVideoListItem(item))
                }
            }

            // 2. Parse all musicShelfRenderer shelves structurally (works in every language!)
            val shelves = mutableListOf<JSONObject>()
            collectRenderers(root, "musicShelfRenderer", shelves)
            for (shelf in shelves) {
                val shelfTitle = extractRunsText(shelf.optJSONObject("title")).lowercase(Locale.US)
                val shelfIsVideos = shelfTitle.contains("video")
                val items = mutableListOf<JSONObject>()
                collectRenderers(shelf.optJSONArray("contents"), "musicResponsiveListItemRenderer", items)
                for (item in items) {
                    val videoId = extractVideoId(item)
                    if (!videoId.isNullOrBlank()) {
                        val track = parseMusicListItem(item) ?: continue
                        val isVideo = shelfIsVideos || isVideoListItem(item)
                        addPlayable(track, isVideo)
                        continue
                    }

                    val browseEp = item.optJSONObject("navigationEndpoint")?.optJSONObject("browseEndpoint")
                    val browseId = browseEp?.optString("browseId")?.trim().orEmpty()
                    if (browseId.isBlank()) continue
                    val pageType = browseEp
                        ?.optJSONObject("browseEndpointContextSupportedConfigs")
                        ?.optJSONObject("browseEndpointContextMusicConfig")
                        ?.optString("pageType").orEmpty()
                    val cols = item.optJSONArray("flexColumns") ?: continue
                    val title = extractRunsText(
                        cols.optJSONObject(0)
                            ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                            ?.optJSONObject("text")
                    ).ifBlank { continue }
                    val subtitle = extractRunsText(
                        cols.optJSONObject(1)
                            ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                            ?.optJSONObject("text")
                    )
                    val thumb = extractBestThumbnail(item)
                    val seed = paletteSeeds[abs(browseId.hashCode()) % paletteSeeds.size]

                    when {
                        pageType.contains("ARTIST", ignoreCase = true) || browseId.startsWith("UC") -> {
                            if (artists.size < 8 && seenArtistIds.add(browseId)) {
                                artists.add(
                                    SearchArtistResult(
                                        id = "yt_art_$browseId",
                                        name = title,
                                        subtitle = subtitle.ifBlank { "Artist" },
                                        browseId = browseId,
                                        artwork = ArtworkSpec(
                                            primaryColor = seed.first,
                                            secondaryColor = seed.second,
                                            accentColor = seed.third,
                                            style = ArtworkStyle.ORBITAL_RINGS,
                                            monogram = title.take(2).uppercase(),
                                            imageUri = thumb
                                        )
                                    )
                                )
                            }
                        }
                        pageType.contains("ALBUM", ignoreCase = true) || browseId.startsWith("MPREb") || browseId.startsWith("OLAK") -> {
                            if (albums.size < 10 && seenCollectionIds.add(browseId)) {
                                albums.add(
                                    MusicCollection(
                                        id = "yt_salb_$browseId",
                                        title = title,
                                        subtitle = subtitle.ifBlank { "Album" },
                                        type = CollectionType.ALBUM,
                                        source = AudioSource.YOUTUBE_MUSIC,
                                        artwork = ArtworkSpec(
                                            primaryColor = seed.first,
                                            secondaryColor = seed.second,
                                            accentColor = seed.third,
                                            style = ArtworkStyle.entries[abs(title.hashCode()) % ArtworkStyle.entries.size],
                                            monogram = title.take(2).uppercase(),
                                            imageUri = thumb
                                        ),
                                        trackIds = emptyList(),
                                        description = subtitle,
                                        ytBrowseId = browseId
                                    )
                                )
                            }
                        }
                        pageType.contains("PLAYLIST", ignoreCase = true) || browseId.startsWith("VL") || browseId.startsWith("PL") || browseId.startsWith("RDCLAK") -> {
                            if (playlists.size < 10 && seenCollectionIds.add(browseId)) {
                                playlists.add(
                                    MusicCollection(
                                        id = "yt_spl_$browseId",
                                        title = title,
                                        subtitle = subtitle.ifBlank { "Playlist" },
                                        type = CollectionType.PLAYLIST,
                                        source = AudioSource.YOUTUBE_MUSIC,
                                        artwork = ArtworkSpec(
                                            primaryColor = seed.first,
                                            secondaryColor = seed.second,
                                            accentColor = seed.third,
                                            style = ArtworkStyle.entries[abs(title.hashCode()) % ArtworkStyle.entries.size],
                                            monogram = title.take(2).uppercase(),
                                            imageUri = thumb
                                        ),
                                        trackIds = emptyList(),
                                        description = subtitle,
                                        ytBrowseId = browseId
                                    )
                                )
                            }
                        }
                    }
                }
            }

            SearchResultsBundle(
                topResultTrack = topResultTrack,
                topResultIsVideo = topResultIsVideo,
                songs = songs,
                videos = videos,
                albums = albums,
                playlists = playlists,
                artists = artists
            )
        }

    /**
     * Regular YouTube search fallback (www.youtube.com/youtubei/v1/search with WEB + ANDROID clients).
     * Guarantees playable audio/video results even when:
     * - A track is YouTube-only (covers, remixes, lyrics videos, slowed/reverb, live clips, indie uploads)
     * - music.youtube.com is geo-blocked, restricted, or rate-limited on a user's carrier/country/device
     */
    suspend fun searchYouTubeFallback(query: String, limit: Int = 20): List<Track> =
        withContext(Dispatchers.IO) {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) return@withContext emptyList()

            fun queryStandardYouTube(useAndroid: Boolean, glOverride: String?): List<Track> = runCatching {
                val gl = (glOverride ?: countryCode).uppercase().ifBlank { "US" }
                val clientObj = JSONObject().apply {
                    if (useAndroid) {
                        put("clientName", "ANDROID")
                        put("clientVersion", YT_ANDROID_CLIENT_VERSION)
                        put("androidSdkVersion", 34)
                    } else {
                        put("clientName", "WEB")
                        put("clientVersion", YT_WEB_CLIENT_VERSION)
                    }
                    put("hl", "en")
                    put("gl", gl)
                }
                val payload = JSONObject().apply {
                    put("context", JSONObject().put("client", clientObj))
                    put("query", trimmed)
                    // Filter strictly to playable Videos (skips channels/shorts/playlists)
                    put("params", "EgIQAQ%3D%3D")
                }
                val reqBuilder = Request.Builder()
                    .url("https://www.youtube.com/youtubei/v1/search?prettyPrint=false")
                    .header("Accept-Language", "en-US,en;q=0.9")
                    .header("Cookie", "SOCS=CAI")
                    .post(payload.toString().toRequestBody(jsonMediaType))
                if (useAndroid) {
                    reqBuilder
                        .header("User-Agent", "com.google.android.youtube/$YT_ANDROID_CLIENT_VERSION (Linux; U; Android 14) gzip")
                        .header("X-YouTube-Client-Name", "3")
                        .header("X-YouTube-Client-Version", YT_ANDROID_CLIENT_VERSION)
                } else {
                    reqBuilder
                        .header("User-Agent", WEB_USER_AGENT)
                        .header("Origin", "https://www.youtube.com")
                        .header("Referer", "https://www.youtube.com/")
                        .header("X-YouTube-Client-Name", "1")
                        .header("X-YouTube-Client-Version", YT_WEB_CLIENT_VERSION)
                }

                httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                    if (!resp.isSuccessful) return@use emptyList()
                    val body = resp.body?.string().orEmpty()
                    if (body.isBlank()) return@use emptyList()
                    parseStandardYouTubeVideos(JSONObject(body), limit)
                }
            }.getOrElse { e ->
                Log.w(TAG, "Standard YouTube fallback search failed (android=$useAndroid) for '$trimmed'", e)
                emptyList()
            }

            val webLocal = queryStandardYouTube(useAndroid = false, glOverride = null)
            if (webLocal.isNotEmpty()) return@withContext webLocal

            val androidLocal = queryStandardYouTube(useAndroid = true, glOverride = null)
            if (androidLocal.isNotEmpty()) return@withContext androidLocal

            val currentGl = countryCode.uppercase().ifBlank { "US" }
            if (currentGl != "US") {
                val webUs = queryStandardYouTube(useAndroid = false, glOverride = "US")
                if (webUs.isNotEmpty()) return@withContext webUs
            }

            emptyList()
        }

    private fun parseStandardYouTubeVideos(root: JSONObject, limit: Int): List<Track> {
        val out = mutableListOf<Track>()
        val seen = mutableSetOf<String>()
        val renderers = mutableListOf<JSONObject>()
        collectRenderers(root, "videoRenderer", renderers)
        collectRenderers(root, "compactVideoRenderer", renderers)

        for (v in renderers) {
            if (out.size >= limit) break
            val videoId = v.optString("videoId").trim()
            if (videoId.length < 6 || !seen.add(videoId)) continue

            val title = extractRunsText(v.optJSONObject("title"))
                .ifBlank { v.optJSONObject("title")?.optString("simpleText").orEmpty().trim() }
            if (title.isBlank()) continue

            // Skip active livestreams (no lengthText) or ultra-long (>2h) non-music streams
            val lengthText = v.optJSONObject("lengthText")?.optString("simpleText")?.trim()
                ?: extractRunsText(v.optJSONObject("lengthText"))
            val durationSec = parseDurationToSeconds(lengthText) ?: continue
            if (durationSec <= 15 || durationSec > 7200) continue

            val channelName = extractRunsText(v.optJSONObject("ownerText"))
                .ifBlank { extractRunsText(v.optJSONObject("longBylineText")) }
                .ifBlank { extractRunsText(v.optJSONObject("shortBylineText")) }
                .removeSuffix(" - Topic")
                .trim()
                .ifBlank { "YouTube" }

            val thumbUrl = extractBestThumbnail(v)
                ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
            val seed = paletteSeeds[abs(videoId.hashCode()) % paletteSeeds.size]
            val style = ArtworkStyle.entries[abs(videoId.hashCode()) % ArtworkStyle.entries.size]

            out.add(
                Track(
                    id = "yt_$videoId",
                    title = title,
                    artist = channelName,
                    album = "YouTube Video",
                    albumId = "yt_alb_video",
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
            )
        }
        return out
    }

    private fun parseCardShelfTopResult(card: JSONObject): Pair<Track, Boolean>? {
        val watchEp = card.optJSONObject("title")
            ?.optJSONArray("runs")
            ?.optJSONObject(0)
            ?.optJSONObject("navigationEndpoint")
            ?.optJSONObject("watchEndpoint")
            ?: card.optJSONObject("onTap")?.optJSONObject("watchEndpoint")
            ?: card.optJSONObject("thumbnailOverlay")
                ?.optJSONObject("musicItemThumbnailOverlayRenderer")
                ?.optJSONObject("content")
                ?.optJSONObject("musicPlayButtonRenderer")
                ?.optJSONObject("playNavigationEndpoint")
                ?.optJSONObject("watchEndpoint")

        val videoId = watchEp?.optString("videoId")?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val title = extractRunsText(card.optJSONObject("title")).ifBlank { return null }
        val subtitleRuns = card.optJSONObject("subtitle")?.optJSONArray("runs")

        var isVideo = false
        val videoType = watchEp
            .optJSONObject("watchEndpointMusicSupportedConfigs")
            ?.optJSONObject("watchEndpointMusicConfig")
            ?.optString("musicVideoType").orEmpty()
        if (videoType.contains("OMV", ignoreCase = true) || videoType.contains("UGC", ignoreCase = true)) {
            isVideo = true
        }

        val parsedSubtitle = parseSubtitleRuns(subtitleRuns)
        if (parsedSubtitle.hasVideoMarker) isVideo = true

        val durationSec = parsedSubtitle.durationSec ?: 210
        val artist = parsedSubtitle.artist ?: "YouTube Music"
        val album = parsedSubtitle.album ?: if (isVideo) "YouTube Video" else "YouTube Music"
        val thumbUrl = extractBestThumbnail(card) ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
        val seed = paletteSeeds[abs(videoId.hashCode()) % paletteSeeds.size]
        val style = ArtworkStyle.entries[abs(videoId.hashCode()) % ArtworkStyle.entries.size]

        val track = Track(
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
        return track to isVideo
    }

    private fun isVideoListItem(item: JSONObject): Boolean {
        val watchEp = item.optJSONObject("overlay")
            ?.optJSONObject("musicItemThumbnailOverlayRenderer")
            ?.optJSONObject("content")
            ?.optJSONObject("musicPlayButtonRenderer")
            ?.optJSONObject("playNavigationEndpoint")
            ?.optJSONObject("watchEndpoint")
            ?: item.optJSONArray("flexColumns")
                ?.optJSONObject(0)
                ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                ?.optJSONObject("text")
                ?.optJSONArray("runs")
                ?.optJSONObject(0)
                ?.optJSONObject("navigationEndpoint")
                ?.optJSONObject("watchEndpoint")
        val videoType = watchEp
            ?.optJSONObject("watchEndpointMusicSupportedConfigs")
            ?.optJSONObject("watchEndpointMusicConfig")
            ?.optString("musicVideoType").orEmpty()
        if (videoType.contains("ATV", ignoreCase = true)) return false
        if (videoType.contains("UGC", ignoreCase = true) || videoType.contains("OMV", ignoreCase = true)) return true

        val subtitleText = extractRunsText(
            item.optJSONArray("flexColumns")
                ?.optJSONObject(1)
                ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                ?.optJSONObject("text")
        )
        return subtitleText.startsWith("Video", ignoreCase = true) ||
            subtitleText.contains("views", ignoreCase = true)
    }

    private data class ParsedSubtitleRuns(
        val artist: String?,
        val album: String?,
        val durationSec: Int?,
        val hasVideoMarker: Boolean
    )

    /**
     * Parses YouTube Music subtitle `runs` by splitting only on bullet separators (`•` / `·`)
     * so multi-artist credits like `gaspari & Uncle Dags` or `Baloy, Uncle Dags, Mhot & Batang Kamagong`
     * stay intact instead of losing co-artists into the album slot.
     */
    private fun parseSubtitleRuns(subtitleRuns: JSONArray?): ParsedSubtitleRuns {
        if (subtitleRuns == null || subtitleRuns.length() == 0) {
            return ParsedSubtitleRuns(null, null, null, false)
        }

        data class Segment(
            val text: String,
            val hasArtistLink: Boolean,
            val hasAlbumLink: Boolean
        )

        val segments = mutableListOf<Segment>()
        val buf = StringBuilder()
        var segArtist = false
        var segAlbum = false
        var hasVideoMarker = false

        fun flushSegment() {
            val text = buf.toString().trim()
            if (text.isNotEmpty()) {
                segments.add(Segment(text, segArtist, segAlbum))
            }
            buf.clear()
            segArtist = false
            segAlbum = false
        }

        for (i in 0 until subtitleRuns.length()) {
            val run = subtitleRuns.optJSONObject(i) ?: continue
            val rawText = run.optString("text")
            val trimmed = rawText.trim()
            if (trimmed == "•" || trimmed == "·") {
                flushSegment()
                continue
            }
            if (trimmed.equals("Video", ignoreCase = true)) {
                hasVideoMarker = true
            }
            val pageType = run.optJSONObject("navigationEndpoint")
                ?.optJSONObject("browseEndpoint")
                ?.optJSONObject("browseEndpointContextSupportedConfigs")
                ?.optJSONObject("browseEndpointContextMusicConfig")
                ?.optString("pageType").orEmpty()
            if (pageType.contains("ARTIST", ignoreCase = true) ||
                pageType.contains("USER_CHANNEL", ignoreCase = true)
            ) {
                segArtist = true
            } else if (pageType.contains("ALBUM", ignoreCase = true)) {
                segAlbum = true
            }
            buf.append(rawText)
        }
        flushSegment()

        val durationRegex = Regex("""^\d{1,2}:\d{2}(:\d{2})?$""")
        var durationSec: Int? = null
        val meaningful = mutableListOf<Segment>()

        for (seg in segments) {
            val t = seg.text
            when {
                isNoiseSubtitleToken(t) -> continue
                durationRegex.matches(t) -> durationSec = parseDurationToSeconds(t)
                t.contains("plays", ignoreCase = true) || t.contains("views", ignoreCase = true) -> continue
                t.matches(Regex("""^\d{4}$""")) -> continue
                else -> meaningful.add(seg)
            }
        }

        val artistSeg = meaningful.firstOrNull { it.hasArtistLink }
            ?: meaningful.firstOrNull { !it.hasAlbumLink }
            ?: meaningful.firstOrNull()
        val albumSeg = meaningful.firstOrNull { it.hasAlbumLink && it !== artistSeg }
            ?: meaningful.firstOrNull { it !== artistSeg }

        return ParsedSubtitleRuns(
            artist = artistSeg?.text?.takeIf { it.isNotBlank() },
            album = albumSeg?.text?.takeIf { it.isNotBlank() },
            durationSec = durationSec,
            hasVideoMarker = hasVideoMarker
        )
    }

    private fun isNoiseSubtitleToken(token: String): Boolean {
        val t = token.trim()
        return t.isEmpty() ||
            t == "•" || t == "·" || t == "&" || t == "," || t == "-" ||
            t.equals("Song", ignoreCase = true) ||
            t.equals("Video", ignoreCase = true) ||
            t.equals("Episode", ignoreCase = true) ||
            t.equals("Single", ignoreCase = true) ||
            t.equals("EP", ignoreCase = true) ||
            t.equals("Album", ignoreCase = true)
    }

    suspend fun searchSongs(query: String, limit: Int = 20): List<Track> =
        searchTracksWithParams(query, "EgWKAQIIAWoKEAkQBRAKEAMQBA%3D%3D", limit)

    suspend fun searchVideos(query: String, limit: Int = 20): List<Track> =
        searchTracksWithParams(query, "EgWKAQIQAWoKEAkQBRAKEAMQBA%3D%3D", limit)

    private suspend fun searchTracksWithParams(query: String, params: String, limit: Int): List<Track> =
        withContext(Dispatchers.IO) {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) return@withContext emptyList()
            val root = executeYtMusicSearchJson(trimmed, params = params) ?: return@withContext emptyList()
            parseSearchSongsResponse(root, limit)
        }

    suspend fun searchAlbums(query: String, limit: Int = 16): List<MusicCollection> = withContext(Dispatchers.IO) {
        searchCollectionsWithParams(
            query = query,
            params = "EgWKAQIYAWoKEAkQBRAKEAMQBA%3D%3D",
            idPrefix = "yt_salb_",
            defaultType = CollectionType.ALBUM,
            limit = limit
        )
    }

    suspend fun searchCommunityPlaylists(query: String, limit: Int = 16): List<MusicCollection> = withContext(Dispatchers.IO) {
        val community = searchCollectionsWithParams(
            query = query,
            params = "EgeKAQQoAEABagwQDhAKEAMQBRAJEAQ%3D",
            idPrefix = "yt_spl_",
            defaultType = CollectionType.PLAYLIST,
            limit = limit
        )
        if (community.isNotEmpty()) community
        else searchCollectionsWithParams(
            query = query,
            params = "EgeKAQQoADgBagwQDhAKEAMQBRAJEAQ%3D",
            idPrefix = "yt_spl_",
            defaultType = CollectionType.PLAYLIST,
            limit = limit
        )
    }

    suspend fun searchArtists(query: String, limit: Int = 10): List<SearchArtistResult> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()
        val root = executeYtMusicSearchJson(trimmed, params = "EgWKAQIgAWoKEAkQBRAKEAMQBA%3D%3D")
            ?: return@withContext emptyList()
        val renderers = mutableListOf<JSONObject>()
        collectRenderers(root, "musicResponsiveListItemRenderer", renderers)

        val out = mutableListOf<SearchArtistResult>()
        val seen = mutableSetOf<String>()
        for (item in renderers) {
            if (out.size >= limit) break
            val browseId = item.optJSONObject("navigationEndpoint")
                ?.optJSONObject("browseEndpoint")
                ?.optString("browseId")
                ?.takeIf { it.isNotBlank() } ?: continue
            if (!seen.add(browseId)) continue

            val cols = item.optJSONArray("flexColumns") ?: continue
            val name = extractRunsText(
                cols.optJSONObject(0)
                    ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                    ?.optJSONObject("text")
            ).ifBlank { continue }
            val subtitle = extractRunsText(
                cols.optJSONObject(1)
                    ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                    ?.optJSONObject("text")
            ).ifBlank { "Artist" }
            val thumb = extractBestThumbnail(item)
            val seed = paletteSeeds[abs(browseId.hashCode()) % paletteSeeds.size]
            out.add(
                SearchArtistResult(
                    id = "yt_art_$browseId",
                    name = name,
                    subtitle = subtitle,
                    browseId = browseId,
                    artwork = ArtworkSpec(
                        primaryColor = seed.first,
                        secondaryColor = seed.second,
                        accentColor = seed.third,
                        style = ArtworkStyle.ORBITAL_RINGS,
                        monogram = name.take(2).uppercase(),
                        imageUri = thumb
                    )
                )
            )
        }
        out
    }

    /**
     * Fetches a full YouTube Music–style Artist Page (banner, monthly listeners, bio,
     * Top Songs, Albums, Singles & EPs, and Fans Might Also Like).
     */
    suspend fun fetchArtistProfile(
        artistName: String,
        browseId: String? = null,
        fallbackArtworkUrl: String? = null
    ): ArtistProfile? = withContext(Dispatchers.IO) {
        val cleanName = artistName.trim()
        if (cleanName.isBlank() && browseId.isNullOrBlank()) return@withContext null

        val matchedArtist = if (browseId.isNullOrBlank()) {
            val candidates = searchArtists(cleanName, limit = 6)
            val normTarget = cleanName.lowercase().replace(Regex("[^a-z0-9]+"), "")
            candidates.firstOrNull { cand ->
                cand.browseId.startsWith("UC") &&
                    cand.name.lowercase().replace(Regex("[^a-z0-9]+"), "") == normTarget
            } ?: candidates.firstOrNull { cand ->
                cand.browseId.startsWith("UC") && (
                    cand.name.contains(cleanName, ignoreCase = true) ||
                        cleanName.contains(cand.name, ignoreCase = true)
                    )
            } ?: candidates.firstOrNull { it.browseId.startsWith("UC") }
        } else null

        val targetBrowseId = browseId?.takeIf { it.isNotBlank() } ?: matchedArtist?.browseId
        val root = targetBrowseId?.let { browseWithParams(it, null) }

        if (root != null) {
            val headers = mutableListOf<JSONObject>()
            collectRenderers(root, "musicImmersiveHeaderRenderer", headers)
            if (headers.isEmpty()) collectRenderers(root, "musicVisualHeaderRenderer", headers)
            if (headers.isEmpty()) collectRenderers(root, "musicHeaderRenderer", headers)
            val header = headers.firstOrNull()

            val resolvedName = header?.let { extractRunsText(it.optJSONObject("title")) }
                ?.takeIf { it.isNotBlank() }
                ?: matchedArtist?.name
                ?: cleanName
            val monthly = header?.let { extractRunsText(it.optJSONObject("monthlyListenerCount")) }
                ?.takeIf { it.isNotBlank() }
                ?: matchedArtist?.subtitle?.takeIf { it.isNotBlank() }
                ?: "Artist"
            val description = header?.let { extractRunsText(it.optJSONObject("description")) }.orEmpty()

            val rawHeaderThumb = header?.let { extractBestThumbnail(it) }
            val bannerUrl = rawHeaderThumb
                ?.replace(Regex("""=w\d+-h\d+"""), "=w1080-h608")
                ?: matchedArtist?.artwork?.imageUri
                ?: fallbackArtworkUrl
            val avatarUrl = matchedArtist?.artwork?.imageUri
                ?: rawHeaderThumb
                ?: fallbackArtworkUrl

            // Parse Top Songs shelf + its official "See all" browseEndpoint (VLOLAK5uy_... / MPADUC...)
            val songShelves = mutableListOf<JSONObject>()
            collectRenderers(root, "musicShelfRenderer", songShelves)
            val topSongs = mutableListOf<Track>()
            val seenVids = mutableSetOf<String>()
            var allSongsBrowseId: String? = null
            var allSongsParams: String? = null

            for (shelf in songShelves) {
                val shelfTitle = extractRunsText(shelf.optJSONObject("title")).lowercase()
                if (shelfTitle.isNotBlank() && !shelfTitle.contains("song")) continue

                // Extract the full songs browse endpoint from bottomEndpoint, header title link, or moreContentButton
                val ep = extractShelfBrowseEndpoint(shelf)
                if (ep != null) {
                    allSongsBrowseId = ep.first
                    allSongsParams = ep.second
                }

                val items = mutableListOf<JSONObject>()
                collectRenderers(shelf, "musicResponsiveListItemRenderer", items)
                for (item in items) {
                    val track = parseMusicListItem(item, defaultArtist = resolvedName) ?: continue
                    val vid = track.youtubeVideoId ?: continue
                    if (seenVids.add(vid)) topSongs.add(track)
                }
                if (topSongs.isNotEmpty() || allSongsBrowseId != null) break
            }

            // Parse Albums, Singles & EPs, and Fans Might Also Like carousels
            val carousels = mutableListOf<JSONObject>()
            collectRenderers(root, "musicCarouselShelfRenderer", carousels)
            val albums = mutableListOf<MusicCollection>()
            val singles = mutableListOf<MusicCollection>()
            val relatedArtists = mutableListOf<SearchArtistResult>()

            for (carousel in carousels) {
                val title = extractRunsText(
                    carousel.optJSONObject("header")
                        ?.optJSONObject("musicCarouselShelfBasicHeaderRenderer")
                        ?.optJSONObject("title")
                ).lowercase()
                val contents = carousel.optJSONArray("contents") ?: continue
                when {
                    title.contains("album") -> {
                        albums.addAll(
                            parseTwoRowCollectionsFromArray(contents, idPrefix = "yt_art_alb_", limit = 16)
                                .map { it.copy(type = CollectionType.ALBUM) }
                        )
                    }
                    title.contains("single") || title.contains("ep") -> {
                        singles.addAll(
                            parseTwoRowCollectionsFromArray(contents, idPrefix = "yt_art_sgl_", limit = 20)
                                .map { it.copy(type = CollectionType.ALBUM) }
                        )
                    }
                    title.contains("fan") || title.contains("similar") || title.contains("related") -> {
                        relatedArtists.addAll(parseTwoRowArtistsFromArray(contents, limit = 12))
                    }
                }
            }

            return@withContext ArtistProfile(
                name = resolvedName,
                browseId = targetBrowseId,
                subtitle = monthly,
                description = description,
                bannerUrl = bannerUrl ?: topSongs.firstOrNull()?.artwork?.imageUri,
                avatarUrl = avatarUrl ?: topSongs.firstOrNull()?.artwork?.imageUri,
                topSongs = topSongs,
                allSongsBrowseId = allSongsBrowseId,
                allSongsParams = allSongsParams,
                hasLoadedAllSongs = false,
                albums = albums.distinctBy { it.ytBrowseId ?: it.id },
                singles = singles.distinctBy { it.ytBrowseId ?: it.id },
                relatedArtists = relatedArtists.distinctBy { it.browseId }
            )
        }

        // Fallback for indie or offline-only artists without a YouTube Music channel page
        if (cleanName.isBlank()) return@withContext null
        val fallbackSongs = searchSongs(cleanName, limit = 30).filter { t ->
            artistCreditMatches(t.artist, cleanName)
        }.ifEmpty { searchSongs(cleanName, limit = 15) }
        val fallbackAlbums = searchAlbums(cleanName, limit = 10)
        val art = fallbackSongs.firstOrNull()?.artwork?.imageUri ?: fallbackArtworkUrl

        ArtistProfile(
            name = cleanName,
            browseId = targetBrowseId,
            subtitle = "Artist",
            bannerUrl = art,
            avatarUrl = art,
            topSongs = fallbackSongs,
            hasLoadedAllSongs = false,
            albums = fallbackAlbums
        )
    }

    /**
     * Fetches the artist's complete song catalog (following the official YouTube Music "Songs"
     * browseEndpoint + continuation pages, then supplementing from their Albums/Singles and
     * artist-verified Song search when needed).
     */
    suspend fun fetchArtistAllSongs(
        artistName: String,
        allSongsBrowseId: String?,
        allSongsParams: String?,
        existingSongs: List<Track> = emptyList(),
        albums: List<MusicCollection> = emptyList(),
        singles: List<MusicCollection> = emptyList(),
        limit: Int = 200
    ): List<Track> = withContext(Dispatchers.IO) {
        val cleanName = artistName.trim()
        val combined = mutableListOf<Track>()
        val seenVids = mutableSetOf<String>()

        fun appendTracks(tracks: List<Track>) {
            for (t in tracks) {
                if (combined.size >= limit) break
                val vid = t.youtubeVideoId ?: t.id
                if (seenVids.add(vid)) {
                    combined.add(t)
                }
            }
        }

        // 1. Official YouTube Music "All Songs" endpoint (e.g. VLOLAK5uy_... or MPADUC...) + continuations
        if (!allSongsBrowseId.isNullOrBlank()) {
            val resolvedId = if (
                allSongsBrowseId.startsWith("PL") ||
                allSongsBrowseId.startsWith("RD") ||
                allSongsBrowseId.startsWith("OL")
            ) {
                "VL$allSongsBrowseId"
            } else {
                allSongsBrowseId
            }

            var pageRoot = browseWithParams(resolvedId, allSongsParams)
            val visitedTokens = mutableSetOf<String>()
            var pageCount = 0

            while (pageRoot != null && combined.size < limit && pageCount < 5) {
                pageCount++
                val pageTracks = parseSearchSongsResponse(
                    root = pageRoot,
                    limit = limit - combined.size,
                    fallbackCoverUri = null,
                    defaultArtist = cleanName.ifBlank { null }
                )
                appendTracks(pageTracks)

                val nextToken = extractNextContinuationToken(pageRoot)
                if (nextToken.isNullOrBlank() || !visitedTokens.add(nextToken)) break
                pageRoot = browseContinuation(nextToken)
            }
            Log.d(TAG, "fetchArtistAllSongs($cleanName, $resolvedId) -> ${combined.size} tracks across $pageCount pages")
        }

        // Preserve any initial topSongs that weren't in the browse endpoint (keeps rank order)
        appendTracks(existingSongs)

        // 2. Supplement from the artist's Albums & Singles if the official Songs playlist was absent or sparse
        if (combined.size < 25 && (albums.isNotEmpty() || singles.isNotEmpty())) {
            val discography = (albums + singles).mapNotNull { it.ytBrowseId }.distinct().take(8)
            for (colBrowseId in discography) {
                if (combined.size >= limit) break
                val colTracks = fetchPlaylistTracks(colBrowseId, authCookie, limit = 30)
                    .map { t ->
                        if (t.artist.equals("YouTube Music", ignoreCase = true) && cleanName.isNotBlank()) {
                            t.copy(artist = cleanName)
                        } else t
                    }
                appendTracks(colTracks)
            }
        }

        // 3. Artist-verified Song search supplement for indie artists with no official Songs playlist
        if (combined.size < 30 && cleanName.isNotBlank()) {
            val searched = searchSongs(cleanName, limit = 45).filter { t ->
                artistCreditMatches(t.artist, cleanName)
            }
            appendTracks(searched)
        }

        combined
    }

    private fun extractShelfBrowseEndpoint(shelf: JSONObject): Pair<String, String?>? {
        val candidates = mutableListOf<JSONObject>()
        shelf.optJSONObject("bottomEndpoint")?.optJSONObject("browseEndpoint")?.let { candidates.add(it) }
        shelf.optJSONObject("moreContentButton")
            ?.optJSONObject("buttonRenderer")
            ?.optJSONObject("navigationEndpoint")
            ?.optJSONObject("browseEndpoint")
            ?.let { candidates.add(it) }
        val titleRuns = shelf.optJSONObject("title")?.optJSONArray("runs")
        if (titleRuns != null) {
            for (i in 0 until titleRuns.length()) {
                titleRuns.optJSONObject(i)
                    ?.optJSONObject("navigationEndpoint")
                    ?.optJSONObject("browseEndpoint")
                    ?.let { candidates.add(it) }
            }
        }
        for (ep in candidates) {
            val bId = ep.optString("browseId").trim()
            if (bId.isNotBlank()) {
                val params = ep.optString("params").trim().takeIf { it.isNotBlank() }
                return bId to params
            }
        }
        return null
    }

    private fun extractNextContinuationToken(root: JSONObject): String? {
        // Scope strictly to song-list containers so we never follow "Related playlists / Suggestions" continuations
        val songContainers = mutableListOf<JSONObject>()
        collectRenderers(root, "musicPlaylistShelfRenderer", songContainers)
        collectRenderers(root, "musicPlaylistShelfContinuation", songContainers)
        collectRenderers(root, "musicShelfRenderer", songContainers)
        collectRenderers(root, "musicShelfContinuation", songContainers)
        collectRenderers(root, "appendContinuationItemsAction", songContainers)

        for (container in songContainers) {
            val nextData = mutableListOf<JSONObject>()
            collectRenderers(container, "nextContinuationData", nextData)
            for (node in nextData) {
                val tok = node.optString("continuation").trim()
                if (tok.isNotBlank()) return tok
            }
            val cmdData = mutableListOf<JSONObject>()
            collectRenderers(container, "continuationCommand", cmdData)
            for (node in cmdData) {
                val tok = node.optString("token").trim()
                if (tok.isNotBlank()) return tok
            }
        }
        return null
    }

    private fun browseContinuation(token: String): JSONObject? {
        return runCatching {
            val payload = JSONObject().apply {
                put("context", webRemixContext())
                put("continuation", token)
            }
            val req = Request.Builder()
                .url("https://music.youtube.com/youtubei/v1/browse?prettyPrint=false")
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36")
                .header("Origin", "https://music.youtube.com")
                .header("Referer", "https://music.youtube.com/")
                .header("X-YouTube-Client-Name", "67")
                .header("X-YouTube-Client-Version", "1.20250101.01.00")
                .applyYouTubeMusicAuth(authCookie)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) null else JSONObject(body)
            }
        }.getOrNull()
    }

    private fun artistCreditMatches(trackArtist: String, targetArtist: String): Boolean {
        val targetNorm = targetArtist.trim().lowercase().replace(Regex("[^a-z0-9]+"), "")
        if (targetNorm.isBlank()) return false
        val credits = trackArtist
            .split(Regex("""\s*(?:,|•|\bfeat\.?\b|\bft\.?\b|\bfeaturing\b|&|×|\bx\b)\s*""", RegexOption.IGNORE_CASE))
            .map { it.trim().lowercase().replace(Regex("[^a-z0-9]+"), "") }
            .filter { it.isNotBlank() }
        if (credits.any { it == targetNorm }) return true
        if (targetNorm.length >= 5) {
            return credits.any { it.contains(targetNorm) || targetNorm.contains(it) && it.length >= 4 }
        }
        return false
    }

    private fun parseTwoRowArtistsFromArray(
        arr: JSONArray?,
        limit: Int
    ): List<SearchArtistResult> {
        if (arr == null) return emptyList()
        val out = mutableListOf<SearchArtistResult>()
        val seen = mutableSetOf<String>()
        for (i in 0 until arr.length()) {
            if (out.size >= limit) break
            val item = arr.optJSONObject(i)?.optJSONObject("musicTwoRowItemRenderer") ?: continue
            val browseId = item.optJSONObject("navigationEndpoint")
                ?.optJSONObject("browseEndpoint")
                ?.optString("browseId")
                ?.takeIf { it.startsWith("UC") } ?: continue
            if (!seen.add(browseId)) continue
            val name = extractRunsText(item.optJSONObject("title")).ifBlank { continue }
            val subtitle = extractRunsText(item.optJSONObject("subtitle")).ifBlank { "Artist" }
            val thumb = extractBestThumbnail(item)
            val seed = paletteSeeds[abs(browseId.hashCode()) % paletteSeeds.size]
            out.add(
                SearchArtistResult(
                    id = "yt_art_$browseId",
                    name = name,
                    subtitle = subtitle,
                    browseId = browseId,
                    artwork = ArtworkSpec(
                        primaryColor = seed.first,
                        secondaryColor = seed.second,
                        accentColor = seed.third,
                        style = ArtworkStyle.ORBITAL_RINGS,
                        monogram = name.take(2).uppercase(),
                        imageUri = thumb
                    )
                )
            )
        }
        return out
    }

    private fun searchCollectionsWithParams(
        query: String,
        params: String,
        idPrefix: String,
        defaultType: CollectionType,
        limit: Int
    ): List<MusicCollection> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        val root = executeYtMusicSearchJson(trimmed, params = params) ?: return emptyList()
        val renderers = mutableListOf<JSONObject>()
        collectRenderers(root, "musicResponsiveListItemRenderer", renderers)

        val out = mutableListOf<MusicCollection>()
        val seen = mutableSetOf<String>()
        for (item in renderers) {
            if (out.size >= limit) break
            val browseId = item.optJSONObject("navigationEndpoint")
                ?.optJSONObject("browseEndpoint")
                ?.optString("browseId")
                ?.takeIf { it.isNotBlank() } ?: continue
            if (!seen.add(browseId)) continue

            val cols = item.optJSONArray("flexColumns") ?: continue
            val title = extractRunsText(
                cols.optJSONObject(0)
                    ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                    ?.optJSONObject("text")
            ).ifBlank { continue }
            val subtitle = extractRunsText(
                cols.optJSONObject(1)
                    ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                    ?.optJSONObject("text")
            ).ifBlank { if (defaultType == CollectionType.ALBUM) "Album" else "Playlist" }

            val thumb = extractBestThumbnail(item)
            val seed = paletteSeeds[abs(browseId.hashCode()) % paletteSeeds.size]
            val style = ArtworkStyle.entries[abs(title.hashCode()) % ArtworkStyle.entries.size]

            out.add(
                MusicCollection(
                    id = "$idPrefix$browseId",
                    title = title,
                    subtitle = subtitle,
                    type = if (browseId.startsWith("MPREb")) CollectionType.ALBUM else defaultType,
                    source = AudioSource.YOUTUBE_MUSIC,
                    artwork = ArtworkSpec(
                        primaryColor = seed.first,
                        secondaryColor = seed.second,
                        accentColor = seed.third,
                        style = style,
                        monogram = title.take(2).uppercase(),
                        imageUri = thumb
                    ),
                    trackIds = emptyList(),
                    description = subtitle,
                    ytBrowseId = browseId
                )
            )
        }
        return out
    }

    /**
     * Fetches YouTube Music's real Song Radio ("Up Next" / RDAMVM<videoId>) recommendations:
     * popular songs from the same artist/band AND similar bands/artists in the exact same genre & era.
     */
    suspend fun fetchSongRadio(videoId: String, limit: Int = 25): List<Track> = withContext(Dispatchers.IO) {
        val cleanId = videoId.trim()
        if (cleanId.isBlank()) return@withContext emptyList()

        runCatching {
            val payload = JSONObject().apply {
                put("context", webRemixContext())
                put("videoId", cleanId)
                put("playlistId", "RDAMVM$cleanId")
                put("isAudioOnly", true)
                put("enablePersistentPlaylistPanel", true)
            }

            val req = Request.Builder()
                .url("https://music.youtube.com/youtubei/v1/next?prettyPrint=false")
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36")
                .header("Origin", "https://music.youtube.com")
                .header("Referer", "https://music.youtube.com/")
                .header("X-YouTube-Client-Name", "67")
                .header("X-YouTube-Client-Version", "1.20250101.01.00")
                .applyYouTubeMusicAuth(authCookie)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@use emptyList()

                val renderers = mutableListOf<JSONObject>()
                collectRenderers(JSONObject(body), "playlistPanelVideoRenderer", renderers)

                val results = mutableListOf<Track>()
                val seenIds = mutableSetOf(cleanId)
                for (r in renderers) {
                    if (results.size >= limit) break
                    val track = parsePlaylistPanelItem(r) ?: continue
                    val vid = track.youtubeVideoId ?: continue
                    if (seenIds.add(vid)) {
                        results.add(track)
                    }
                }
                Log.d(TAG, "fetchSongRadio($cleanId) -> ${results.size} related tracks")
                results
            }
        }.getOrElse { e ->
            Log.w(TAG, "fetchSongRadio failed for '$cleanId'", e)
            emptyList()
        }
    }

    /**
     * Fetches YouTube Music's real "Related" tab (`youtubei/v1/next` -> `MPTRt_...` `browse`)
     * for a track, returning all 4 sections:
     *  - Related Music
     *  - Music you might like
     *  - Recommended Playlists
     *  - Other performances (live, acoustic, covers, alternate versions)
     * Falls back cleanly to targeted searches when YouTube Music omits a shelf for niche/local tracks.
     */
    suspend fun fetchTrackRelated(
        videoId: String?,
        trackTitle: String,
        artistName: String,
        seedTrackId: String,
        excludedVideoIds: Set<String> = emptySet()
    ): TrackRelatedContent = withContext(Dispatchers.IO) {
        val cleanId = videoId?.trim().orEmpty()
        val blockedIds = excludedVideoIds.toMutableSet().apply {
            if (cleanId.isNotBlank()) add(cleanId)
        }

        val relatedSongs = mutableListOf<Track>()
        val mightLikeSongs = mutableListOf<Track>()
        val playlists = mutableListOf<MusicCollection>()
        val otherPerformances = mutableListOf<Track>()
        val radioPool = mutableListOf<Track>()

        if (cleanId.isNotBlank()) {
            // 1. Query youtubei/v1/next to get the Related tab browseId (MPTRt_...) + radio tracks
            var relatedBrowseId: String? = null
            runCatching {
                val nextPayload = JSONObject().apply {
                    put("context", webRemixContext())
                    put("videoId", cleanId)
                    put("playlistId", "RDAMVM$cleanId")
                    put("isAudioOnly", true)
                    put("enablePersistentPlaylistPanel", true)
                }
                val nextReq = Request.Builder()
                    .url("https://music.youtube.com/youtubei/v1/next?prettyPrint=false")
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36")
                    .header("Origin", "https://music.youtube.com")
                    .header("Referer", "https://music.youtube.com/")
                    .header("X-YouTube-Client-Name", "67")
                    .header("X-YouTube-Client-Version", "1.20250101.01.00")
                    .applyYouTubeMusicAuth(authCookie)
                    .post(nextPayload.toString().toRequestBody(jsonMediaType))
                    .build()

                httpClient.newCall(nextReq).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val body = resp.body?.string().orEmpty()
                    if (body.isBlank()) return@use
                    val root = JSONObject(body)

                    // Extract Related tab browseId (MPTRt_...)
                    val tabs = mutableListOf<JSONObject>()
                    collectRenderers(root, "tabRenderer", tabs)
                    for (tab in tabs) {
                        val bId = tab.optJSONObject("endpoint")
                            ?.optJSONObject("browseEndpoint")
                            ?.optString("browseId")
                            ?.takeIf { it.isNotBlank() }
                        val tabTitle = tab.optString("title").lowercase()
                        if (bId != null && (bId.startsWith("MPTRt_") || tabTitle.contains("related"))) {
                            relatedBrowseId = bId
                            break
                        }
                    }

                    // Also capture radio tracks from this response to enrich fallback pools for free
                    val panelRenderers = mutableListOf<JSONObject>()
                    collectRenderers(root, "playlistPanelVideoRenderer", panelRenderers)
                    val seenRadio = blockedIds.toMutableSet()
                    for (r in panelRenderers) {
                        val t = parsePlaylistPanelItem(r) ?: continue
                        val vid = t.youtubeVideoId ?: continue
                        if (seenRadio.add(vid)) radioPool.add(t)
                    }
                }
            }

            // 2. Browse the official YouTube Music Related endpoint (MPTRt_...)
            val browseId = relatedBrowseId
            if (!browseId.isNullOrBlank()) {
                runCatching {
                    val browsePayload = JSONObject().apply {
                        put("context", webRemixContext())
                        put("browseId", browseId)
                    }
                    val browseReq = Request.Builder()
                        .url("https://music.youtube.com/youtubei/v1/browse?prettyPrint=false")
                        .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36")
                        .header("Origin", "https://music.youtube.com")
                        .header("Referer", "https://music.youtube.com/")
                        .header("X-YouTube-Client-Name", "67")
                        .header("X-YouTube-Client-Version", "1.20250101.01.00")
                        .applyYouTubeMusicAuth(authCookie)
                        .post(browsePayload.toString().toRequestBody(jsonMediaType))
                        .build()

                    httpClient.newCall(browseReq).execute().use { resp ->
                        if (!resp.isSuccessful) return@use
                        val body = resp.body?.string().orEmpty()
                        if (body.isBlank()) return@use
                        val root = JSONObject(body)

                        val carousels = mutableListOf<JSONObject>()
                        collectRenderers(root, "musicCarouselShelfRenderer", carousels)
                        val listShelves = mutableListOf<JSONObject>()
                        collectRenderers(root, "musicShelfRenderer", listShelves)

                        fun absorbShelf(headingRaw: String, shelfObj: JSONObject) {
                            val heading = headingRaw.lowercase()
                            val contentsArr = shelfObj.optJSONArray("contents") ?: return

                            if (heading.contains("playlist") || heading.contains("featured on")) {
                                val cols = parseTwoRowCollectionsFromArray(contentsArr, "yt_rel_pl_", 12)
                                cols.forEach { c ->
                                    val normId = c.ytBrowseId?.removePrefix("VL").orEmpty()
                                    val isPlayableCollection = normId.isNotBlank() &&
                                        !normId.startsWith("UC") &&
                                        !normId.startsWith("FEmusic_") &&
                                        !normId.startsWith("MPAD")
                                    if (isPlayableCollection && playlists.none { it.ytBrowseId?.removePrefix("VL") == normId }) {
                                        playlists.add(c)
                                    }
                                }
                                return
                            }

                            val shelfTracks = mutableListOf<Track>()
                            for (i in 0 until contentsArr.length()) {
                                val itemWrapper = contentsArr.optJSONObject(i) ?: continue
                                val listItem = itemWrapper.optJSONObject("musicResponsiveListItemRenderer")
                                if (listItem != null) {
                                    val t = parseMusicListItem(listItem)
                                    if (t != null && t.youtubeVideoId != null && t.youtubeVideoId !in blockedIds) {
                                        shelfTracks.add(t)
                                    }
                                }
                            }
                            if (shelfTracks.isEmpty()) {
                                val twoRow = parseTwoRowSongs(shelfObj, 14)
                                twoRow.forEach { t ->
                                    if (t.youtubeVideoId != null && t.youtubeVideoId !in blockedIds) {
                                        shelfTracks.add(t)
                                    }
                                }
                            }

                            if (shelfTracks.isEmpty()) return

                            when {
                                heading.contains("other performance") ||
                                    heading.contains("other version") ||
                                    heading.contains("live") -> {
                                    shelfTracks.forEach { t ->
                                        if (otherPerformances.none { it.youtubeVideoId == t.youtubeVideoId }) {
                                            otherPerformances.add(t)
                                        }
                                    }
                                }
                                heading.contains("you might also like") ||
                                    heading.contains("might like") -> {
                                    shelfTracks.forEach { t ->
                                        if (mightLikeSongs.none { it.youtubeVideoId == t.youtubeVideoId }) {
                                            mightLikeSongs.add(t)
                                        }
                                    }
                                }
                                else -> {
                                    shelfTracks.forEach { t ->
                                        if (relatedSongs.none { it.youtubeVideoId == t.youtubeVideoId }) {
                                            relatedSongs.add(t)
                                        }
                                    }
                                }
                            }
                        }

                        for (c in carousels) {
                            val heading = extractRunsText(
                                c.optJSONObject("header")
                                    ?.optJSONObject("musicCarouselShelfBasicHeaderRenderer")
                                    ?.optJSONObject("title")
                            )
                            absorbShelf(heading, c)
                        }
                        for (s in listShelves) {
                            val heading = extractRunsText(s.optJSONObject("title"))
                            absorbShelf(heading, s)
                        }
                    }
                }
            }
        }

        // 3. Smart fallbacks so all 4 sections stay richly populated even for indie / OPM / local tracks
        val usedVideoIds = blockedIds.toMutableSet()
        relatedSongs.mapNotNullTo(usedVideoIds) { it.youtubeVideoId }
        mightLikeSongs.mapNotNullTo(usedVideoIds) { it.youtubeVideoId }

        if (relatedSongs.size < 6) {
            val fromRadio = radioPool.filter { it.youtubeVideoId != null && usedVideoIds.add(it.youtubeVideoId) }
            relatedSongs.addAll(fromRadio.take(10 - relatedSongs.size))
        }
        if (relatedSongs.size < 4 && artistName.isNotBlank()) {
            val searched = searchSongs("$artistName $trackTitle", limit = 10)
                .filter { it.youtubeVideoId != null && usedVideoIds.add(it.youtubeVideoId) }
            relatedSongs.addAll(searched.take(8))
        }

        if (mightLikeSongs.size < 6) {
            val moreRadio = radioPool.filter { it.youtubeVideoId != null && usedVideoIds.add(it.youtubeVideoId) }
            mightLikeSongs.addAll(moreRadio.take(10 - mightLikeSongs.size))
        }
        if (mightLikeSongs.size < 6 && artistName.isNotBlank()) {
            val artistSimilar = searchSongs("$artistName songs", limit = 12)
                .filter { it.youtubeVideoId != null && usedVideoIds.add(it.youtubeVideoId) }
            mightLikeSongs.addAll(artistSimilar.take(10 - mightLikeSongs.size))
        }

        if (playlists.size < 4) {
            val plQuery = artistName.ifBlank { trackTitle }
            if (plQuery.isNotBlank()) {
                val foundPl = searchCommunityPlaylists(plQuery, limit = 10)
                foundPl.forEach { col ->
                    val normId = col.ytBrowseId?.removePrefix("VL").orEmpty()
                    if (normId.isNotBlank() && playlists.none { it.ytBrowseId?.removePrefix("VL") == normId }) {
                        playlists.add(col)
                    }
                }
            }
        }

        if (otherPerformances.size < 3 && trackTitle.isNotBlank()) {
            val perfQuery = buildString {
                append(trackTitle.substringBefore("(").substringBefore("[").trim())
                if (artistName.isNotBlank()) {
                    append(" ")
                    append(artistName.substringBefore(",").substringBefore("&").trim())
                }
                append(" live acoustic cover")
            }
            val perfSeen = blockedIds.toMutableSet().apply {
                otherPerformances.mapNotNullTo(this) { it.youtubeVideoId }
            }
            val foundPerf = searchVideos(perfQuery, limit = 10)
                .filter { it.youtubeVideoId != null && perfSeen.add(it.youtubeVideoId) }
            otherPerformances.addAll(foundPerf.take(8))
        }

        TrackRelatedContent(
            seedTrackId = seedTrackId,
            relatedMusic = relatedSongs.take(12),
            musicYouMightLike = mightLikeSongs.take(12),
            recommendedPlaylists = playlists.take(10),
            otherPerformances = otherPerformances.take(10),
            isLoading = false
        )
    }

    private fun parsePlaylistPanelItem(r: JSONObject): Track? {
        val videoId = r.optString("videoId").takeIf { it.isNotBlank() } ?: return null
        val title = extractRunsText(r.optJSONObject("title")).ifBlank { return null }

        val bylineObj = r.optJSONObject("longBylineText") ?: r.optJSONObject("shortBylineText")
        val bylineText = extractRunsText(bylineObj)
        val parts = bylineText.split("•").map { it.trim() }.filter { it.isNotBlank() }
        val artist = parts.getOrNull(0)?.takeIf { it.isNotBlank() } ?: "YouTube Music"
        val album = parts.getOrNull(1)
            ?.takeIf { !it.matches(Regex("""\d{4}""")) && !it.contains("plays", ignoreCase = true) && !it.contains("views", ignoreCase = true) }
            ?: "Radio Mix"

        val durText = extractRunsText(r.optJSONObject("lengthText"))
        val durationSec = parseDurationToSeconds(durText) ?: 210

        val thumbs = r.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
        val rawThumb = if (thumbs != null && thumbs.length() > 0) {
            thumbs.optJSONObject(thumbs.length() - 1)?.optString("url").orEmpty()
        } else ""
        val thumbUrl = rawThumb.takeIf { it.isNotBlank() }
            ?.replace(Regex("""=w\d+-h\d+"""), "=w544-h544")

        val seed = paletteSeeds[abs(videoId.hashCode()) % paletteSeeds.size]
        val style = ArtworkStyle.entries[abs(title.hashCode()) % ArtworkStyle.entries.size]

        return Track(
            id = "yt_$videoId",
            title = title,
            artist = artist,
            album = album,
            albumId = "yt_radio_$videoId",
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
            youtubeVideoId = videoId
        )
    }

    suspend fun fetchTrendingExplore(): List<Track> = withContext(Dispatchers.IO) {
        // 1) Live YouTube Music Explore charts/trending endpoint (localized via detected device country!)
        val exploreTracks = fetchBrowseExploreTrending()
        if (exploreTracks.isNotEmpty()) return@withContext exploreTracks

        // 2) Fallback: first country chart playlist tracks
        val firstChartBrowseId = fetchCountryCharts().firstOrNull()?.ytBrowseId
        if (!firstChartBrowseId.isNullOrBlank()) {
            val chartTracks = fetchPlaylistTracks(firstChartBrowseId, authCookie)
            if (chartTracks.isNotEmpty()) return@withContext chartTracks
        }

        // 3) Fallback: personalized home picks if signed in
        val cookie = authCookie
        if (!cookie.isNullOrBlank()) {
            val personalized = fetchHomeRecommendations(cookie)
            if (personalized.isNotEmpty()) return@withContext personalized
        }

        emptyList()
    }

    /**
     * Fetches country-localized New Releases (singles, albums, and RELEASED mix)
     * from YouTube Music's `FEmusic_new_releases` endpoint for [countryCode].
     */
    suspend fun fetchCountryNewReleases(): List<MusicCollection> = withContext(Dispatchers.IO) {
        fetchBrowseTwoRowCollections(
            browseId = "FEmusic_new_releases",
            idPrefix = "yt_nr_",
            defaultType = CollectionType.ALBUM,
            limit = 16
        )
    }

    /**
     * Fetches official YouTube Charts "Top 100 Songs <Country>" (pure songs chart, NOT Music Videos)
     * plus clean local hit playlists so charts never contain random amateur covers or vlog videos.
     */
    suspend fun fetchCountryTopSongsCatalog(
        countryName: String,
        limit: Int = 50
    ): Pair<MusicCollection?, List<Track>> = withContext(Dispatchers.IO) {
        val code = countryCode.trim().uppercase()
        val label = countryName.ifBlank { code }

        val knownBrowseId = when (code) {
            "PH" -> "VLPL4fGSI1pDJn4TGgtEDLeFOonvba_jrsdc"
            "US" -> "VLPL4fGSI1pDJn6O1LS0XSdF3RyO0Rq_LDeI"
            "KR" -> "VLPL4fGSI1pDJn6jXS_Tv_N9B8Z0HTRVJE0m"
            else -> null
        }

        val discovered = searchPlaylists("Top 100 Songs $label", limit = 6)
        val bestMatch = discovered.firstOrNull { col ->
            col.title.contains("Top 100 Songs", ignoreCase = true) &&
                !col.title.contains("Music Video", ignoreCase = true) &&
                (col.title.contains(label, ignoreCase = true) || knownBrowseId == null)
        }

        val browseId = knownBrowseId ?: bestMatch?.ytBrowseId ?: return@withContext (null to emptyList())
        val tracks = fetchPlaylistTracks(browseId, authCookie, limit = limit)
        if (tracks.isEmpty()) return@withContext (null to emptyList())

        val seed = paletteSeeds[abs(browseId.hashCode()) % paletteSeeds.size]
        val thumb = bestMatch?.artwork?.imageUri ?: tracks.firstOrNull()?.artwork?.imageUri
        val collection = MusicCollection(
            id = "yt_top100_${code.lowercase()}",
            title = "Top 100 Songs — $label",
            subtitle = "YouTube Charts · $label",
            type = CollectionType.PLAYLIST,
            source = AudioSource.YOUTUBE_MUSIC,
            artwork = ArtworkSpec(
                primaryColor = seed.first,
                secondaryColor = seed.second,
                accentColor = seed.third,
                style = ArtworkStyle.ORBITAL_RINGS,
                monogram = code.take(2),
                imageUri = thumb
            ),
            trackIds = tracks.map { it.id },
            description = "Official YouTube Charts Top Songs in $label.",
            ytBrowseId = browseId
        )
        collection to tracks
    }

    /**
     * Searches official YouTube Music playlists (excluding Music Video charts) for curated country hits.
     */
    suspend fun fetchCuratedCountryPlaylists(countryName: String, limit: Int = 3): List<MusicCollection> =
        withContext(Dispatchers.IO) {
            val code = countryCode.trim().uppercase()
            val query = when (code) {
                "PH" -> "OPM Bests"
                else -> "$countryName Top Hits"
            }
            searchPlaylists(query, limit = 8)
                .filterNot { col ->
                    col.title.contains("Music Video", ignoreCase = true) ||
                        col.title.contains("Top 100 Songs", ignoreCase = true) ||
                        col.title.contains("Christmas", ignoreCase = true)
                }
                .take(limit)
        }

    private fun searchPlaylists(query: String, limit: Int = 6): List<MusicCollection> {
        return runCatching {
            val payload = JSONObject().apply {
                put("context", webRemixContext())
                put("query", query)
                put("params", "EgeKAQQoADgBagwQDhAKEAMQBRAJEAQ%3D")
            }
            val req = Request.Builder()
                .url("https://music.youtube.com/youtubei/v1/search?prettyPrint=false")
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36")
                .header("Origin", "https://music.youtube.com")
                .header("Referer", "https://music.youtube.com/")
                .header("X-YouTube-Client-Name", "67")
                .header("X-YouTube-Client-Version", "1.20250101.01.00")
                .applyYouTubeMusicAuth(authCookie)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@use emptyList()

                val renderers = mutableListOf<JSONObject>()
                collectRenderers(JSONObject(body), "musicResponsiveListItemRenderer", renderers)

                val out = mutableListOf<MusicCollection>()
                val seen = mutableSetOf<String>()
                for (item in renderers) {
                    if (out.size >= limit) break
                    val browseId = item.optJSONObject("navigationEndpoint")
                        ?.optJSONObject("browseEndpoint")
                        ?.optString("browseId")
                        ?.takeIf { it.isNotBlank() } ?: continue
                    if (!seen.add(browseId)) continue

                    val cols = item.optJSONArray("flexColumns") ?: continue
                    val title = extractRunsText(
                        cols.optJSONObject(0)
                            ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                            ?.optJSONObject("text")
                    ).ifBlank { continue }
                    val subtitle = extractRunsText(
                        cols.optJSONObject(1)
                            ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                            ?.optJSONObject("text")
                    ).ifBlank { "YouTube Music Playlist" }

                    val thumb = extractBestThumbnail(item)
                    val seed = paletteSeeds[abs(browseId.hashCode()) % paletteSeeds.size]
                    val style = ArtworkStyle.entries[abs(title.hashCode()) % ArtworkStyle.entries.size]

                    out.add(
                        MusicCollection(
                            id = "yt_curated_$browseId",
                            title = title,
                            subtitle = subtitle,
                            type = CollectionType.PLAYLIST,
                            source = AudioSource.YOUTUBE_MUSIC,
                            artwork = ArtworkSpec(
                                primaryColor = seed.first,
                                secondaryColor = seed.second,
                                accentColor = seed.third,
                                style = style,
                                monogram = title.take(2).uppercase(),
                                imageUri = thumb
                            ),
                            trackIds = emptyList(),
                            description = subtitle,
                            ytBrowseId = browseId
                        )
                    )
                }
                out
            }
        }.getOrElse { e ->
            Log.w(TAG, "searchPlaylists($query) failed", e)
            emptyList()
        }
    }

    /**
     * Fetches country-localized official Top Charts fallback from YouTube Music.
     */
    suspend fun fetchCountryCharts(): List<MusicCollection> = withContext(Dispatchers.IO) {
        fetchBrowseTwoRowCollections(
            browseId = "FEmusic_charts",
            idPrefix = "yt_chart_",
            defaultType = CollectionType.PLAYLIST,
            limit = 8
        )
    }

    /**
     * Fetches live country-localized Moods & moments and Genres from YouTube Music's
     * `FEmusic_moods_and_genres` endpoint (including local genres like OPM in PH).
     */
    suspend fun fetchMoodsAndGenres(): List<MoodGenreItem> = withContext(Dispatchers.IO) {
        runCatching {
            val root = browseWithParams("FEmusic_moods_and_genres", null) ?: return@runCatching emptyList()
            val grids = mutableListOf<JSONObject>()
            collectRenderers(root, "gridRenderer", grids)

            val out = mutableListOf<MoodGenreItem>()
            val seen = mutableSetOf<String>()
            for (grid in grids) {
                val sectionTitle = extractRunsText(
                    grid.optJSONObject("header")
                        ?.optJSONObject("gridHeaderRenderer")
                        ?.optJSONObject("title")
                ).ifBlank { "Moods & genres" }

                val items = grid.optJSONArray("items") ?: continue
                for (i in 0 until items.length()) {
                    val btn = items.optJSONObject(i)
                        ?.optJSONObject("musicNavigationButtonRenderer") ?: continue
                    val label = extractRunsText(btn.optJSONObject("buttonText")).ifBlank { continue }
                    val ep = btn.optJSONObject("clickCommand")?.optJSONObject("browseEndpoint") ?: continue
                    val browseId = ep.optString("browseId").takeIf { it.isNotBlank() } ?: continue
                    val params = ep.optString("params").takeIf { it.isNotBlank() } ?: continue
                    if (!seen.add(params)) continue

                    val rawColor = btn.optJSONObject("solid")?.optLong("leftStripeColor", 0L) ?: 0L
                    val color = if (rawColor != 0L) {
                        Color(rawColor.toInt())
                    } else {
                        paletteSeeds[abs(label.hashCode()) % paletteSeeds.size].first
                    }

                    out.add(
                        MoodGenreItem(
                            id = "mg_$params",
                            title = label,
                            section = sectionTitle,
                            stripeColor = color,
                            browseId = browseId,
                            params = params
                        )
                    )
                }
            }
            Log.d(TAG, "fetchMoodsAndGenres(gl=$countryCode) -> ${out.size}")
            out
        }.getOrElse { e ->
            Log.w(TAG, "fetchMoodsAndGenres failed", e)
            emptyList()
        }
    }

    /**
     * Fetches curated playlist shelves (Spotlight, Featured playlists, Community playlists)
     * for a specific YouTube Music Mood or Genre category.
     */
    suspend fun fetchMoodGenreCategory(
        browseId: String,
        params: String
    ): List<MoodCategoryShelf> = withContext(Dispatchers.IO) {
        runCatching {
            val root = browseWithParams(browseId, params) ?: return@runCatching emptyList()
            val shelves = mutableListOf<MoodCategoryShelf>()

            val grids = mutableListOf<JSONObject>()
            collectRenderers(root, "gridRenderer", grids)
            for (grid in grids) {
                val title = extractRunsText(
                    grid.optJSONObject("header")
                        ?.optJSONObject("gridHeaderRenderer")
                        ?.optJSONObject("title")
                ).ifBlank { "Spotlight" }
                val items = parseTwoRowCollectionsFromArray(
                    grid.optJSONArray("items"),
                    idPrefix = "yt_mg_",
                    limit = 12
                )
                if (items.isNotEmpty()) {
                    shelves.add(MoodCategoryShelf(title = title, collections = items))
                }
            }

            val carousels = mutableListOf<JSONObject>()
            collectRenderers(root, "musicCarouselShelfRenderer", carousels)
            for (carousel in carousels) {
                val title = extractRunsText(
                    carousel.optJSONObject("header")
                        ?.optJSONObject("musicCarouselShelfBasicHeaderRenderer")
                        ?.optJSONObject("title")
                ).ifBlank { "Featured playlists" }
                val items = parseTwoRowCollectionsFromArray(
                    carousel.optJSONArray("contents"),
                    idPrefix = "yt_mg_",
                    limit = 16
                )
                if (items.isNotEmpty()) {
                    shelves.add(MoodCategoryShelf(title = title, collections = items))
                }
            }

            Log.d(TAG, "fetchMoodGenreCategory($params) -> ${shelves.size} shelves")
            shelves
        }.getOrElse { e ->
            Log.w(TAG, "fetchMoodGenreCategory failed", e)
            emptyList()
        }
    }

    private fun browseWithParams(browseId: String, params: String?): JSONObject? {
        return runCatching {
            val payload = JSONObject().apply {
                put("context", webRemixContext())
                put("browseId", browseId)
                if (!params.isNullOrBlank()) put("params", params)
            }
            val req = Request.Builder()
                .url("https://music.youtube.com/youtubei/v1/browse?prettyPrint=false")
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36")
                .header("Origin", "https://music.youtube.com")
                .header("Referer", "https://music.youtube.com/")
                .header("X-YouTube-Client-Name", "67")
                .header("X-YouTube-Client-Version", "1.20250101.01.00")
                .applyYouTubeMusicAuth(authCookie)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) null else JSONObject(body)
            }
        }.getOrNull()
    }

    private fun parseTwoRowCollectionsFromArray(
        arr: JSONArray?,
        idPrefix: String,
        limit: Int
    ): List<MusicCollection> {
        if (arr == null) return emptyList()
        val out = mutableListOf<MusicCollection>()
        val seen = mutableSetOf<String>()
        for (i in 0 until arr.length()) {
            if (out.size >= limit) break
            val item = arr.optJSONObject(i)?.optJSONObject("musicTwoRowItemRenderer") ?: continue
            val nav = item.optJSONObject("navigationEndpoint")
            val browseIdFromNav = nav?.optJSONObject("browseEndpoint")?.optString("browseId")?.takeIf { it.isNotBlank() }
            val watchPlFromNav = nav?.optJSONObject("watchPlaylistEndpoint")?.optString("playlistId")?.takeIf { it.isNotBlank() }
                ?: nav?.optJSONObject("watchEndpoint")?.optString("playlistId")?.takeIf { it.isNotBlank() }
            val overlayPlId = item.optJSONObject("thumbnailOverlay")
                ?.optJSONObject("musicItemThumbnailOverlayRenderer")
                ?.optJSONObject("content")
                ?.optJSONObject("musicPlayButtonRenderer")
                ?.optJSONObject("playNavigationEndpoint")
                ?.let { ep ->
                    ep.optJSONObject("watchPlaylistEndpoint")?.optString("playlistId")?.takeIf { it.isNotBlank() }
                        ?: ep.optJSONObject("watchEndpoint")?.optString("playlistId")?.takeIf { it.isNotBlank() }
                }
            val colBrowseId = browseIdFromNav
                ?: watchPlFromNav?.let { if (it.startsWith("VL")) it else "VL$it" }
                ?: overlayPlId?.let { if (it.startsWith("VL")) it else "VL$it" }
                ?: continue
            val normKey = colBrowseId.removePrefix("VL")
            if (!seen.add(normKey)) continue

            val title = extractRunsText(item.optJSONObject("title")).ifBlank { continue }
            val subtitle = extractRunsText(item.optJSONObject("subtitle")).ifBlank { "YouTube Music" }
            val thumb = extractBestThumbnail(item)
            val seed = paletteSeeds[abs(colBrowseId.hashCode()) % paletteSeeds.size]
            val style = ArtworkStyle.entries[abs(title.hashCode()) % ArtworkStyle.entries.size]

            out.add(
                MusicCollection(
                    id = "$idPrefix$colBrowseId",
                    title = title,
                    subtitle = subtitle,
                    type = if (colBrowseId.startsWith("MPREb")) CollectionType.ALBUM else CollectionType.PLAYLIST,
                    source = AudioSource.YOUTUBE_MUSIC,
                    artwork = ArtworkSpec(
                        primaryColor = seed.first,
                        secondaryColor = seed.second,
                        accentColor = seed.third,
                        style = style,
                        monogram = title.take(2).uppercase(),
                        imageUri = thumb
                    ),
                    trackIds = emptyList(),
                    description = subtitle,
                    ytBrowseId = colBrowseId
                )
            )
        }
        return out
    }

    private fun fetchBrowseTwoRowCollections(
        browseId: String,
        idPrefix: String,
        defaultType: CollectionType,
        limit: Int
    ): List<MusicCollection> {
        return runCatching {
            val payload = JSONObject().apply {
                put("context", webRemixContext())
                put("browseId", browseId)
            }
            val req = Request.Builder()
                .url("https://music.youtube.com/youtubei/v1/browse?prettyPrint=false")
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36")
                .header("Origin", "https://music.youtube.com")
                .header("Referer", "https://music.youtube.com/")
                .header("X-YouTube-Client-Name", "67")
                .header("X-YouTube-Client-Version", "1.20250101.01.00")
                .applyYouTubeMusicAuth(authCookie)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@use emptyList()

                val renderers = mutableListOf<JSONObject>()
                collectRenderers(JSONObject(body), "musicTwoRowItemRenderer", renderers)

                val out = mutableListOf<MusicCollection>()
                val seen = mutableSetOf<String>()
                for (item in renderers) {
                    if (out.size >= limit) break
                    val colBrowseId = item.optJSONObject("navigationEndpoint")
                        ?.optJSONObject("browseEndpoint")
                        ?.optString("browseId")
                        ?.takeIf { it.isNotBlank() } ?: continue
                    if (!seen.add(colBrowseId)) continue

                    val title = extractRunsText(item.optJSONObject("title")).ifBlank { continue }
                    val subtitle = extractRunsText(item.optJSONObject("subtitle")).ifBlank { "YouTube Music" }
                    val thumb = extractBestThumbnail(item)
                    val seed = paletteSeeds[abs(colBrowseId.hashCode()) % paletteSeeds.size]
                    val style = ArtworkStyle.entries[abs(title.hashCode()) % ArtworkStyle.entries.size]

                    out.add(
                        MusicCollection(
                            id = "$idPrefix$colBrowseId",
                            title = title,
                            subtitle = subtitle,
                            type = if (colBrowseId.startsWith("MPREb")) CollectionType.ALBUM else defaultType,
                            source = AudioSource.YOUTUBE_MUSIC,
                            artwork = ArtworkSpec(
                                primaryColor = seed.first,
                                secondaryColor = seed.second,
                                accentColor = seed.third,
                                style = style,
                                monogram = title.take(2).uppercase(),
                                imageUri = thumb
                            ),
                            trackIds = emptyList(),
                            description = subtitle,
                            ytBrowseId = colBrowseId
                        )
                    )
                }
                Log.d(TAG, "fetchBrowseTwoRowCollections($browseId, gl=$countryCode) -> ${out.size}")
                out
            }
        }.getOrElse { e ->
            Log.w(TAG, "fetchBrowseTwoRowCollections($browseId) failed", e)
            emptyList()
        }
    }

    private fun fetchBrowseExploreTrending(): List<Track> {
        return runCatching {
            val payload = JSONObject().apply {
                put("context", webRemixContext())
                put("browseId", "FEmusic_explore")
            }
            val req = Request.Builder()
                .url("https://music.youtube.com/youtubei/v1/browse?prettyPrint=false")
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36")
                .header("Origin", "https://music.youtube.com")
                .header("Referer", "https://music.youtube.com/")
                .header("X-YouTube-Client-Name", "67")
                .header("X-YouTube-Client-Version", "1.20250101.01.00")
                .applyYouTubeMusicAuth(authCookie)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@use emptyList()
                val root = JSONObject(body)

                val results = mutableListOf<Track>()
                val seen = mutableSetOf<String>()

                val listRenderers = mutableListOf<JSONObject>()
                collectRenderers(root, "musicResponsiveListItemRenderer", listRenderers)
                for (item in listRenderers) {
                    if (results.size >= 20) break
                    val track = parseMusicListItem(item) ?: continue
                    val vid = track.youtubeVideoId ?: continue
                    if (seen.add(vid)) results.add(track)
                }

                if (results.size < 16) {
                    val twoRowRenderers = mutableListOf<JSONObject>()
                    collectRenderers(root, "musicTwoRowItemRenderer", twoRowRenderers)
                    for (item in twoRowRenderers) {
                        if (results.size >= 20) break
                        val vid = item.optJSONObject("navigationEndpoint")
                            ?.optJSONObject("watchEndpoint")
                            ?.optString("videoId")
                            ?.takeIf { it.isNotBlank() } ?: continue
                        if (!seen.add(vid)) continue

                        val title = extractRunsText(item.optJSONObject("title")).ifBlank { continue }
                        val subText = extractRunsText(item.optJSONObject("subtitle"))
                        val artist = subText.split("•")
                            .map { it.trim() }
                            .firstOrNull { it.isNotBlank() && !it.contains("views", ignoreCase = true) && !it.contains("plays", ignoreCase = true) }
                            ?: "YouTube Music"
                        val thumb = extractBestThumbnail(item)
                        val seed = paletteSeeds[abs(vid.hashCode()) % paletteSeeds.size]
                        val style = ArtworkStyle.entries[abs(title.hashCode()) % ArtworkStyle.entries.size]

                        results.add(
                            Track(
                                id = "yt_$vid",
                                title = title,
                                artist = artist,
                                album = "Trending",
                                albumId = "yt_trending",
                                durationSec = 210,
                                source = AudioSource.YOUTUBE_MUSIC,
                                format = AudioFormatInfo("OPUS", null, 48000, 160, QualityTier.HIGH_RES_STREAM, false),
                                artwork = ArtworkSpec(
                                    primaryColor = seed.first,
                                    secondaryColor = seed.second,
                                    accentColor = seed.third,
                                    style = style,
                                    monogram = title.take(2).uppercase(),
                                    imageUri = thumb
                                ),
                                youtubeVideoId = vid
                            )
                        )
                    }
                }
                Log.d(TAG, "fetchBrowseExploreTrending -> ${results.size} tracks")
                results
            }
        }.getOrElse { e ->
            Log.w(TAG, "fetchBrowseExploreTrending failed", e)
            emptyList()
        }
    }

    suspend fun fetchAccountInfo(cookie: String): YouTubeAccountInfo? = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().put("context", webRemixContext())
            val req = Request.Builder()
                .url("https://music.youtube.com/youtubei/v1/account/account_menu?prettyPrint=false")
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36")
                .header("Origin", "https://music.youtube.com")
                .header("Referer", "https://music.youtube.com/")
                .header("X-YouTube-Client-Name", "67")
                .header("X-YouTube-Client-Version", "1.20250101.01.00")
                .applyYouTubeMusicAuth(cookie)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@use null
                val headers = mutableListOf<JSONObject>()
                collectRenderers(JSONObject(body), "activeAccountHeaderRenderer", headers)
                val header = headers.firstOrNull() ?: return@use null
                val name = extractRunsText(header.optJSONObject("accountName"))
                    .ifBlank { "YouTube Music User" }
                val handle = extractRunsText(header.optJSONObject("channelHandle"))
                val email = extractRunsText(header.optJSONObject("email")).ifBlank { handle }
                val thumbs = header.optJSONObject("accountPhoto")?.optJSONArray("thumbnails")
                val avatarUrl = thumbs?.optJSONObject((thumbs.length() - 1).coerceAtLeast(0))
                    ?.optString("url")
                    ?.takeIf { it.isNotBlank() }

                YouTubeAccountInfo(name = name, email = email, avatarUrl = avatarUrl)
            }
        }.getOrElse { e ->
            Log.w(TAG, "fetchAccountInfo failed", e)
            null
        }
    }

    suspend fun fetchLikedSongs(cookie: String, limit: Int = 50): List<Track> = withContext(Dispatchers.IO) {
        val root = browseAuthenticated("FEmusic_liked_videos", cookie) ?: return@withContext emptyList()
        parseSearchSongsResponse(root, limit).map { it.copy(isFavorite = true) }
    }

    suspend fun fetchHomeRecommendations(cookie: String, limit: Int = 18): List<Track> = withContext(Dispatchers.IO) {
        val root = browseAuthenticated("FEmusic_home", cookie) ?: return@withContext emptyList()
        val tracks = parseSearchSongsResponse(root, limit)
        if (tracks.isNotEmpty()) return@withContext tracks
        parseTwoRowSongs(root, limit)
    }

    suspend fun fetchUserPlaylists(cookie: String): List<MusicCollection> = withContext(Dispatchers.IO) {
        val root = browseAuthenticated("FEmusic_liked_playlists", cookie) ?: return@withContext emptyList()
        val renderers = mutableListOf<JSONObject>()
        collectRenderers(root, "musicTwoRowItemRenderer", renderers)

        val out = mutableListOf<MusicCollection>()
        for (item in renderers) {
            val browseId = item.optJSONObject("navigationEndpoint")
                ?.optJSONObject("browseEndpoint")
                ?.optString("browseId")
                ?.takeIf { it.isNotBlank() } ?: continue
            // Skip "New playlist" or non-playlist tiles
            if (browseId == "FEplaylist_aggregation" || browseId == "FEmusic_liked_videos") continue

            val title = extractRunsText(item.optJSONObject("title")).ifBlank { continue }
            val subtitle = extractRunsText(item.optJSONObject("subtitle")).ifBlank { "YouTube Music Playlist" }
            val thumbs = item.optJSONObject("thumbnailRenderer")
                ?.optJSONObject("musicThumbnailRenderer")
                ?.optJSONObject("thumbnail")
                ?.optJSONArray("thumbnails")
            val thumbUrl = thumbs?.optJSONObject((thumbs.length() - 1).coerceAtLeast(0))
                ?.optString("url")
                ?.replace(Regex("""=w\d+-h\d+"""), "=w544-h544")
                ?.takeIf { it.isNotBlank() }

            val seed = paletteSeeds[abs(browseId.hashCode()) % paletteSeeds.size]
            val style = ArtworkStyle.entries[abs(browseId.hashCode()) % ArtworkStyle.entries.size]

            if (out.none { it.ytBrowseId == browseId }) {
                out.add(
                    MusicCollection(
                        id = "yt_pl_$browseId",
                        title = title,
                        subtitle = subtitle,
                        type = CollectionType.PLAYLIST,
                        source = AudioSource.YOUTUBE_MUSIC,
                        artwork = ArtworkSpec(
                            primaryColor = seed.first,
                            secondaryColor = seed.second,
                            accentColor = seed.third,
                            style = style,
                            monogram = title.take(2).uppercase(),
                            imageUri = thumbUrl
                        ),
                        trackIds = emptyList(),
                        description = "Synced from your YouTube Music library",
                        ytBrowseId = browseId
                    )
                )
            }
        }
        out
    }

    suspend fun fetchPlaylistTracks(browseId: String, cookie: String?, limit: Int = 60): List<Track> = withContext(Dispatchers.IO) {
        val rawPlaylistId = browseId.removePrefix("VL")
        val resolvedId = if (browseId.startsWith("PL") || browseId.startsWith("RD") || browseId.startsWith("OL")) {
            "VL$browseId"
        } else browseId

        val collected = mutableListOf<Track>()
        val seenVideoIds = mutableSetOf<String>()

        fun absorbTracks(list: List<Track>) {
            for (t in list) {
                if (collected.size >= limit) break
                val key = t.youtubeVideoId?.takeIf { it.isNotBlank() } ?: t.id
                if (seenVideoIds.add(key)) collected.add(t)
            }
        }

        val root = browseAuthenticated(resolvedId, cookie)
        if (root != null) {
            // Only Albums omit per-track thumbnails and share the header cover; Playlists must NEVER inherit a single playlist cover onto songs!
            val isAlbumBrowse = browseId.startsWith("MPREb_") || browseId.startsWith("OLAK5uy_") || resolvedId.startsWith("VLOLAK5uy_")
            val fallbackCover = if (isAlbumBrowse) extractHeaderThumbnail(root) else null
            absorbTracks(parseSearchSongsResponse(root, limit, fallbackCoverUri = fallbackCover))
            if (collected.size < 2) {
                val panelRenderers = mutableListOf<JSONObject>()
                collectRenderers(root, "playlistPanelVideoRenderer", panelRenderers)
                absorbTracks(panelRenderers.mapNotNull { parsePlaylistPanelItem(it) })
            }
            if (collected.size < 2) {
                absorbTracks(parseTwoRowSongs(root, limit))
            }
        }

        // Fallback for YouTube Music Mixes / Radios / Recommended playlists (RDCLAK..., RD..., PL..., OLAK...)
        // whose tracks are served via youtubei/v1/next playlist panel rather than browse shelves
        val looksLikePlaylist = rawPlaylistId.startsWith("RD") ||
            rawPlaylistId.startsWith("PL") ||
            rawPlaylistId.startsWith("OLAK") ||
            rawPlaylistId.startsWith("LM") ||
            rawPlaylistId.startsWith("LL")
        if (collected.size < 2 && looksLikePlaylist) {
            absorbTracks(fetchPlaylistViaNextEndpoint(rawPlaylistId, cookie, limit))
        }

        collected
    }

    private fun fetchPlaylistViaNextEndpoint(playlistId: String, cookie: String?, limit: Int): List<Track> {
        return runCatching {
            val payload = JSONObject().apply {
                put("context", webRemixContext())
                put("playlistId", playlistId)
                put("isAudioOnly", true)
                put("enablePersistentPlaylistPanel", true)
            }
            val req = Request.Builder()
                .url("https://music.youtube.com/youtubei/v1/next?prettyPrint=false")
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36")
                .header("Origin", "https://music.youtube.com")
                .header("Referer", "https://music.youtube.com/")
                .header("X-YouTube-Client-Name", "67")
                .header("X-YouTube-Client-Version", "1.20250101.01.00")
                .applyYouTubeMusicAuth(cookie)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@use emptyList()
                val root = JSONObject(body)
                val panelRenderers = mutableListOf<JSONObject>()
                collectRenderers(root, "playlistPanelVideoRenderer", panelRenderers)
                val out = mutableListOf<Track>()
                val seen = mutableSetOf<String>()
                for (r in panelRenderers) {
                    if (out.size >= limit) break
                    val t = parsePlaylistPanelItem(r) ?: continue
                    val vid = t.youtubeVideoId ?: t.id
                    if (seen.add(vid)) out.add(t)
                }
                out
            }
        }.getOrDefault(emptyList())
    }

    private fun extractHeaderThumbnail(root: JSONObject): String? {
        val headers = mutableListOf<JSONObject>()
        collectRenderers(root, "musicResponsiveHeaderRenderer", headers)
        if (headers.isEmpty()) collectRenderers(root, "musicDetailHeaderRenderer", headers)
        if (headers.isEmpty()) collectRenderers(root, "musicImmersiveHeaderRenderer", headers)
        return headers.firstOrNull()?.let { extractBestThumbnail(it) }
    }

    private fun browseAuthenticated(browseId: String, cookie: String?): JSONObject? {
        return runCatching {
            val payload = JSONObject().apply {
                put("context", webRemixContext())
                put("browseId", browseId)
            }
            val req = Request.Builder()
                .url("https://music.youtube.com/youtubei/v1/browse?prettyPrint=false")
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36")
                .header("Origin", "https://music.youtube.com")
                .header("Referer", "https://music.youtube.com/")
                .header("X-YouTube-Client-Name", "67")
                .header("X-YouTube-Client-Version", "1.20250101.01.00")
                .applyYouTubeMusicAuth(cookie)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) null else JSONObject(body)
            }
        }.getOrElse { e ->
            Log.w(TAG, "browse($browseId) failed", e)
            null
        }
    }

    private fun parseTwoRowSongs(root: JSONObject, limit: Int): List<Track> {
        val renderers = mutableListOf<JSONObject>()
        collectRenderers(root, "musicTwoRowItemRenderer", renderers)
        val out = mutableListOf<Track>()
        for (item in renderers) {
            if (out.size >= limit) break
            val videoId = item.optJSONObject("navigationEndpoint")
                ?.optJSONObject("watchEndpoint")
                ?.optString("videoId")
                ?.takeIf { it.isNotBlank() } ?: continue
            val title = extractRunsText(item.optJSONObject("title")).ifBlank { continue }
            val subtitle = extractRunsText(item.optJSONObject("subtitle"))
            val artist = subtitle.split("•").firstOrNull()?.trim().orEmpty().ifBlank { "YouTube Music" }
            val thumbs = item.optJSONObject("thumbnailRenderer")
                ?.optJSONObject("musicThumbnailRenderer")
                ?.optJSONObject("thumbnail")
                ?.optJSONArray("thumbnails")
            val thumbUrl = thumbs?.optJSONObject((thumbs.length() - 1).coerceAtLeast(0))
                ?.optString("url")
                ?.replace(Regex("""=w\d+-h\d+"""), "=w544-h544")
                ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
            val seed = paletteSeeds[abs(videoId.hashCode()) % paletteSeeds.size]
            val style = ArtworkStyle.entries[abs(videoId.hashCode()) % ArtworkStyle.entries.size]

            if (out.none { it.youtubeVideoId == videoId }) {
                out.add(
                    Track(
                        id = "yt_$videoId",
                        title = title,
                        artist = artist,
                        album = "YouTube Music",
                        albumId = "yt_home",
                        durationSec = 210,
                        source = AudioSource.YOUTUBE_MUSIC,
                        format = AudioFormatInfo("OPUS", null, 48000, 160, QualityTier.HIGH_RES_STREAM, false),
                        artwork = ArtworkSpec(seed.first, seed.second, seed.third, style, title.take(2).uppercase(), thumbUrl),
                        youtubeVideoId = videoId
                    )
                )
            }
        }
        return out
    }

    fun getCachedAudioStream(videoId: String): ResolvedAudioStream? {
        val entry = streamCache[videoId] ?: return null
        return if (System.currentTimeMillis() - entry.cachedAtMs < STREAM_CACHE_TTL_MS) {
            entry.stream
        } else {
            streamCache.remove(videoId)
            null
        }
    }

    fun invalidateStreamCache(videoId: String) {
        streamCache.remove(videoId)
    }

    /**
     * Pre-warms the cached VISIONOS visitorData token at app launch so the very first
     * track tap resolves in a single ~240ms round-trip.
     */
    suspend fun warmStreamSession() = withContext(Dispatchers.IO) {
        getOrFetchVisionOsVisitorData(forceRefresh = false)
    }

    /**
     * Ultra-fast audio stream resolver:
     * 1) Instant 0ms in-memory TTL cache hit
     * 2) Direct InnerTube VISIONOS `/youtubei/v1/player` (~240ms, full HTTP 200 + 206 seekable)
     * 3) Automatic NewPipeExtractor fallback for age-gated or retry cases
     */
    suspend fun resolveAudioStream(
        videoId: String,
        forceRefresh: Boolean = false,
        skipFastPath: Boolean = false,
        preferM4a: Boolean = false,
        maxBitrateKbps: Int = Int.MAX_VALUE
    ): ResolvedAudioStream? = withContext(Dispatchers.IO) {
        val isCappedQuality = maxBitrateKbps < 200
        if (!forceRefresh && !isCappedQuality) {
            val cached = getCachedAudioStream(videoId)
            if (cached != null && (!preferM4a || cached.fileExtension.equals("m4a", ignoreCase = true))) {
                return@withContext cached
            }
        } else if (forceRefresh) {
            streamCache.remove(videoId)
            cachedVisionOsVisitorData = null
        }

        // Fast path: direct InnerTube VISIONOS player API (~240–300ms, full HTTP 200 stream!)
        if (!skipFastPath) {
            val fastResolved = resolveDirectVisionOsPlayer(
                videoId = videoId,
                preferM4a = preferM4a,
                maxBitrateKbps = maxBitrateKbps
            )
            if (fastResolved != null) {
                if (!preferM4a && !isCappedQuality) {
                    streamCache[videoId] = CachedStreamEntry(fastResolved, System.currentTimeMillis())
                }
                return@withContext fastResolved
            }
        }

        // Fallback: NewPipeExtractor v0.27.1 (handles signature deciphering & edge cases)
        ensureNewPipeInitialized()
        val fallbackResolved = runCatching {
            val url = "https://www.youtube.com/watch?v=$videoId"
            val info = StreamInfo.getInfo(ServiceList.YouTube, url)
            val durationSec = info.duration.toInt().coerceAtLeast(0)

            val progressiveAudio = info.audioStreams
                .filter { it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP && it.isUrl && !it.content.isNullOrBlank() }
                .sortedWith(
                    compareByDescending<org.schabi.newpipe.extractor.stream.AudioStream> {
                        val mime = it.format?.mimeType?.lowercase().orEmpty()
                        val isMp4 = mime.contains("mp4") || mime.contains("m4a")
                        val isOpus = mime.contains("opus") || mime.contains("webm")
                        val codecBoost = if (preferM4a) {
                            if (isMp4) 500 else if (isOpus) 10 else 0
                        } else {
                            if (isOpus) 25 else if (isMp4) 20 else 0
                        }
                        it.averageBitrate + codecBoost
                    }
                )

            val chosen = progressiveAudio.firstOrNull()
            if (chosen != null) {
                val mime = chosen.format?.mimeType ?: "audio/mp4"
                val isOpus = mime.contains("webm", ignoreCase = true) ||
                    chosen.codec.orEmpty().contains("opus", ignoreCase = true)
                val codec = if (isOpus) "OPUS" else "AAC"
                val ext = if (isOpus) "webm" else "m4a"
                val kbps = chosen.averageBitrate.takeIf { it > 0 } ?: 128

                Log.i(TAG, "Resolved $videoId via NewPipe -> $codec ${kbps}kbps ($mime)")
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
                        bitPerfectEligible = false,
                        sourceOrigin = "YouTube"
                    ),
                    durationSec = durationSec
                )
            }

            val hlsUrl = info.hlsUrl
            if (!hlsUrl.isNullOrBlank()) {
                Log.i(TAG, "Resolved $videoId via HLS fallback")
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

        if (fallbackResolved != null) {
            streamCache[videoId] = CachedStreamEntry(fallbackResolved, System.currentTimeMillis())
        }
        fallbackResolved
    }

    private fun randomInnerTubeToken(length: Int): String {
        val rnd = java.security.SecureRandom()
        val sb = StringBuilder(length)
        repeat(length) {
            sb.append(TOKEN_CHARS[rnd.nextInt(TOKEN_CHARS.length)])
        }
        return sb.toString()
    }

    private fun visionOsClientJson(visitorData: String?): JSONObject {
        return JSONObject().apply {
            put("clientName", VISIONOS_CLIENT_NAME)
            put("clientVersion", VISIONOS_CLIENT_VERSION)
            put("clientScreen", "WATCH")
            put("platform", "MOBILE")
            put("deviceMake", "Apple")
            put("deviceModel", VISIONOS_DEVICE_MODEL)
            put("osName", "visionOS")
            put("osVersion", VISIONOS_OS_VERSION)
            put("hl", "en")
            put("gl", countryCode.uppercase().ifBlank { "US" })
            put("utcOffsetMinutes", 0)
            if (!visitorData.isNullOrBlank()) {
                put("visitorData", visitorData)
            }
        }
    }

    private fun getOrFetchVisionOsVisitorData(forceRefresh: Boolean): String? {
        val now = System.currentTimeMillis()
        val existing = cachedVisionOsVisitorData
        if (!forceRefresh && !existing.isNullOrBlank() && (now - cachedVisionOsVisitorAtMs) < VISITOR_DATA_TTL_MS) {
            return existing
        }
        synchronized(visitorDataLock) {
            val current = cachedVisionOsVisitorData
            val nowLocked = System.currentTimeMillis()
            if (!forceRefresh && !current.isNullOrBlank() && (nowLocked - cachedVisionOsVisitorAtMs) < VISITOR_DATA_TTL_MS) {
                return current
            }
            return runCatching {
                val payload = JSONObject().put(
                    "context",
                    JSONObject().put("client", visionOsClientJson(visitorData = null))
                )
                val req = Request.Builder()
                    .url("https://www.youtube.com/youtubei/v1/visitor_id?prettyPrint=false")
                    .header("User-Agent", VISIONOS_USER_AGENT)
                    .header("X-Goog-Api-Format-Version", "2")
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val body = resp.body?.string().orEmpty()
                    if (body.isBlank()) return@use null
                    val vd = JSONObject(body)
                        .optJSONObject("responseContext")
                        ?.optString("visitorData")
                        ?.takeIf { it.isNotBlank() }
                    if (vd != null) {
                        cachedVisionOsVisitorData = vd
                        cachedVisionOsVisitorAtMs = System.currentTimeMillis()
                    }
                    vd
                }
            }.getOrNull()
        }
    }

    private fun resolveDirectVisionOsPlayer(
        videoId: String,
        preferM4a: Boolean = false,
        maxBitrateKbps: Int = Int.MAX_VALUE
    ): ResolvedAudioStream? {
        return runCatching {
            val t0 = System.currentTimeMillis()
            val visitorData = getOrFetchVisionOsVisitorData(forceRefresh = false)
            val payload = JSONObject().apply {
                put("videoId", videoId)
                put("cpn", randomInnerTubeToken(16))
                put("contentCheckOk", true)
                put("racyCheckOk", true)
                put("context", JSONObject().put("client", visionOsClientJson(visitorData)))
            }

            val tParam = randomInnerTubeToken(12)
            val req = Request.Builder()
                .url("https://www.youtube.com/youtubei/v1/player?prettyPrint=false&t=$tParam&id=$videoId")
                .header("User-Agent", VISIONOS_USER_AGENT)
                .header("X-Goog-Api-Format-Version", "2")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@use null
                val root = JSONObject(body)
                val status = root.optJSONObject("playabilityStatus")?.optString("status")
                if (status != "OK") return@use null

                val durationSec = root.optJSONObject("videoDetails")
                    ?.optString("lengthSeconds")
                    ?.toIntOrNull()
                    ?: 0
                val loudnessDb = root.optJSONObject("playerConfig")
                    ?.optJSONObject("audioConfig")
                    ?.optDouble("loudnessDb", Double.NaN)
                    ?.takeIf { !it.isNaN() && it.isFinite() }
                    ?.toFloat()
                val streamingData = root.optJSONObject("streamingData") ?: return@use null
                val adaptive = streamingData.optJSONArray("adaptiveFormats")

                var bestUrl: String? = null
                var bestMime = "audio/mp4"
                var bestBitrate = -1
                var bestScore = -1
                var bestSampleRate = 48000

                if (adaptive != null) {
                    for (i in 0 until adaptive.length()) {
                        val fmt = adaptive.optJSONObject(i) ?: continue
                        val mime = fmt.optString("mimeType")
                        if (!mime.startsWith("audio/", ignoreCase = true)) continue
                        val url = fmt.optString("url")
                        if (url.isBlank()) continue
                        val bitrate = fmt.optInt("averageBitrate", fmt.optInt("bitrate", 128000))
                        val kbpsVal = bitrate / 1000
                        val isOpus = mime.contains("opus", ignoreCase = true) || mime.contains("webm", ignoreCase = true)
                        val isMp4 = mime.contains("mp4", ignoreCase = true) || mime.contains("m4a", ignoreCase = true)
                        // Respect Wi-Fi / Mobile Data quality cap (Low ~64k, Medium ~160k, High/Lossless max)
                        val capBonus = if (maxBitrateKbps < Int.MAX_VALUE) {
                            if (kbpsVal <= maxBitrateKbps) 1_000_000 else -500_000
                        } else 0
                        // Prefer M4A (AAC) for device Music folder downloads so every stock music player recognizes it;
                        // prefer Opus 160k for live streaming.
                        val codecBonus = if (preferM4a) {
                            if (isMp4) 500_000 else if (isOpus) 10_000 else 0
                        } else {
                            if (isOpus) 22_000 else 10_000
                        }
                        val score = capBonus + bitrate + codecBonus
                        if (score > bestScore) {
                            bestScore = score
                            bestUrl = url
                            bestMime = mime.substringBefore(";").trim()
                            bestBitrate = bitrate
                            bestSampleRate = fmt.optString("audioSampleRate").toIntOrNull()
                                ?: if (isOpus) 48000 else 44100
                        }
                    }
                }

                if (!bestUrl.isNullOrBlank()) {
                    val isOpus = bestMime.contains("webm", ignoreCase = true) || bestMime.contains("opus", ignoreCase = true)
                    val codec = if (isOpus) "OPUS" else "AAC"
                    val ext = if (isOpus) "webm" else "m4a"
                    val kbps = (bestBitrate / 1000).coerceAtLeast(96)
                    val elapsed = System.currentTimeMillis() - t0
                    Log.i(TAG, "Fast-resolved $videoId via VISIONOS in ${elapsed}ms -> $codec ${kbps}kbps ($bestMime)")
                    return@use ResolvedAudioStream(
                        streamUrl = bestUrl,
                        mimeType = bestMime,
                        fileExtension = ext,
                        formatInfo = AudioFormatInfo(
                            codec = codec,
                            bitDepth = null,
                            sampleRateHz = bestSampleRate,
                            bitrateKbps = kbps,
                            qualityTier = if (isOpus || kbps >= 160) QualityTier.HIGH_RES_STREAM else QualityTier.STANDARD,
                            bitPerfectEligible = false,
                            sourceOrigin = "YouTube"
                        ),
                        durationSec = durationSec,
                        loudnessDb = loudnessDb
                    )
                }

                val hlsUrl = streamingData.optString("hlsManifestUrl").takeIf { it.isNotBlank() }
                if (hlsUrl != null) {
                    return@use ResolvedAudioStream(
                        streamUrl = hlsUrl,
                        mimeType = "application/x-mpegURL",
                        fileExtension = "m4a",
                        formatInfo = AudioFormatInfo("AAC HLS", null, 44100, 128, QualityTier.STANDARD, false),
                        durationSec = durationSec,
                        loudnessDb = loudnessDb
                    )
                }
                null
            }
        }.getOrNull()
    }

    private fun parseSearchSongsResponse(
        root: JSONObject,
        limit: Int,
        fallbackCoverUri: String? = null,
        defaultArtist: String? = null
    ): List<Track> {
        val results = mutableListOf<Track>()
        val renderers = mutableListOf<JSONObject>()
        collectRenderers(root, "musicResponsiveListItemRenderer", renderers)

        for (item in renderers) {
            if (results.size >= limit) break
            val track = parseMusicListItem(item, fallbackCoverUri, defaultArtist) ?: continue
            if (results.none { it.youtubeVideoId == track.youtubeVideoId }) {
                results.add(track)
            }
        }
        return results
    }

    private fun parseMusicListItem(
        item: JSONObject,
        fallbackCoverUri: String? = null,
        defaultArtist: String? = null
    ): Track? {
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

        val parsedSubtitle = parseSubtitleRuns(subtitleRuns)

        // Check flexColumns[2..N] for Album name (artist all-songs playlists often place play count in col 2 and album in col 3)
        var extraAlbumText: String? = null
        for (colIdx in 2 until flexColumns.length()) {
            val candidate = extractRunsText(
                flexColumns.optJSONObject(colIdx)
                    ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                    ?.optJSONObject("text")
            )
            if (
                candidate.isNotBlank() &&
                !candidate.contains("plays", ignoreCase = true) &&
                !candidate.contains("views", ignoreCase = true) &&
                !candidate.matches(Regex("""\d{1,2}:\d{2}(:\d{2})?"""))
            ) {
                extraAlbumText = candidate
                break
            }
        }

        // Check fixedColumns[0] for track duration (used on playlist & artist all-songs rows)
        val fixedDurationText = item.optJSONArray("fixedColumns")
            ?.optJSONObject(0)
            ?.optJSONObject("musicResponsiveListItemFixedColumnRenderer")
            ?.optJSONObject("text")
            ?.let { extractRunsText(it) }
            ?.takeIf { it.matches(Regex("""\d{1,2}:\d{2}(:\d{2})?""")) }

        val durationSec = parsedSubtitle.durationSec ?: parseDurationToSeconds(fixedDurationText) ?: 210
        val artist = parsedSubtitle.artist ?: defaultArtist ?: "YouTube Music"
        val album = parsedSubtitle.album ?: extraAlbumText ?: "YouTube Music"

        val thumbUrl = extractBestThumbnail(item)
            ?: fallbackCoverUri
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

        val navVid = item.optJSONObject("navigationEndpoint")
            ?.optJSONObject("watchEndpoint")
            ?.optString("videoId")
        if (!navVid.isNullOrBlank()) return navVid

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
        if (!flex0.isNullOrBlank()) return flex0

        val menuItems = item.optJSONObject("menu")
            ?.optJSONObject("menuRenderer")
            ?.optJSONArray("items")
        if (menuItems != null) {
            for (i in 0 until menuItems.length()) {
                val m = menuItems.optJSONObject(i) ?: continue
                val vid = m.optJSONObject("menuNavigationItemRenderer")
                    ?.optJSONObject("navigationEndpoint")
                    ?.optJSONObject("watchEndpoint")
                    ?.optString("videoId")
                    ?.takeIf { it.isNotBlank() }
                    ?: m.optJSONObject("menuServiceItemRenderer")
                        ?.optJSONObject("serviceEndpoint")
                        ?.optJSONObject("queueAddEndpoint")
                        ?.optJSONObject("queueTarget")
                        ?.optString("videoId")
                        ?.takeIf { it.isNotBlank() }
                if (!vid.isNullOrBlank()) return vid
            }
        }
        return null
    }

    private fun extractBestThumbnail(item: JSONObject): String? {
        val candidates = listOfNotNull(
            item.optJSONObject("thumbnailRenderer")
                ?.optJSONObject("musicThumbnailRenderer")
                ?.optJSONObject("thumbnail")
                ?.optJSONArray("thumbnails"),
            item.optJSONObject("thumbnail")
                ?.optJSONObject("musicThumbnailRenderer")
                ?.optJSONObject("thumbnail")
                ?.optJSONArray("thumbnails"),
            item.optJSONObject("thumbnailRenderer")
                ?.optJSONObject("croppedSquareThumbnailRenderer")
                ?.optJSONObject("thumbnail")
                ?.optJSONArray("thumbnails"),
            item.optJSONObject("thumbnail")
                ?.optJSONObject("croppedSquareThumbnailRenderer")
                ?.optJSONObject("thumbnail")
                ?.optJSONArray("thumbnails"),
            item.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
        )
        val thumbs = candidates.firstOrNull { it.length() > 0 } ?: return null
        val rawUrl = thumbs.optJSONObject(thumbs.length() - 1)?.optString("url").orEmpty().trim()
        if (rawUrl.isBlank()) return null
        val normalized = if (rawUrl.startsWith("//")) "https:$rawUrl" else rawUrl
        return normalized.replace(Regex("""=w\d+-h\d+"""), "=w544-h544")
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

    private fun webRemixContext(glOverride: String? = null): JSONObject = JSONObject().put(
        "client",
        JSONObject().apply {
            put("clientName", "WEB_REMIX")
            put("clientVersion", WEB_REMIX_CLIENT_VERSION)
            put("hl", "en")
            put("gl", (glOverride ?: countryCode).uppercase().ifBlank { "US" })
            cachedWebRemixVisitorData?.takeIf { it.isNotBlank() }?.let {
                put("visitorData", it)
            }
        }
    )
}
