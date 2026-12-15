package com.audra.music.data.remote

import android.content.Context
import android.util.Log
import androidx.compose.ui.graphics.Color
import com.audra.music.data.model.ArtworkSpec
import com.audra.music.data.model.ArtworkStyle
import com.audra.music.data.model.AudioFormatInfo
import com.audra.music.data.model.AudioSource
import com.audra.music.data.model.CollectionType
import com.audra.music.data.model.MusicCollection
import com.audra.music.data.model.QualityTier
import com.audra.music.data.model.SpotifyAccountInfo
import com.audra.music.data.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.abs

data class SpotifyImportedPlaylist(
    val collection: MusicCollection,
    val tracks: List<Track>
)

class SpotifyClient(
    context: Context,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
) {
    companion object {
        private const val TAG = "AudraSpotify"
        private const val SPOTIFY_GREEN = 0xFF1DB954.toInt()
        private const val SPOTIFY_DARK = 0xFF0A2E1A.toInt()
        private const val SPOTIFY_ACCENT = 0xFF6EF3A5.toInt()
        private const val DESKTOP_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36"

        const val GLOBAL_TOP_50_PLAYLIST_ID = "37i9dQZEVXbMDoHDwVN2tF"

        private val COUNTRY_TOP_50_IDS = mapOf(
            "PH" to "37i9dQZEVXbNBz9cRCSFkY",
            "US" to "37i9dQZEVXbLRQDuF5jeBp",
            "GB" to "37i9dQZEVXbLnolsZ8PSNw",
            "JP" to "37i9dQZEVXbKXQ4mDTEBXq",
            "KR" to "37i9dQZEVXbNxXF4SkHj9F",
            "SG" to "37i9dQZEVXbK4gjvS1FjPY",
            "ID" to "37i9dQZEVXbObFQZ3JLcXt",
            "MY" to "37i9dQZEVXbJlfUljuZExa",
            "AU" to "37i9dQZEVXbJPcfkRz0wJ0",
            "CA" to "37i9dQZEVXbKj23U1GF4IR",
            "IN" to "37i9dQZEVXbLZ52XmnySJg",
            "TH" to "37i9dQZEVXbMnz8KIWsvf9",
            "VN" to "37i9dQZEVXbLdGSmz6xilI",
            "DE" to "37i9dQZEVXbJiZcmkrIHGU",
            "FR" to "37i9dQZEVXbIPWwFssbupI"
        )
    }

    /**
     * Fetches the official daily Top [limit] hit songs chart for [countryCode] (e.g. "PH" -> Philippines),
     * falling back to Global if the country has no dedicated chart.
     */
    suspend fun fetchCountryTopChart(
        countryCode: String,
        countryName: String,
        limit: Int = 20
    ): SpotifyImportedPlaylist? = withContext(Dispatchers.IO) {
        val code = countryCode.trim().uppercase()
        val playlistId = COUNTRY_TOP_50_IDS[code] ?: GLOBAL_TOP_50_PLAYLIST_ID
        val isCountryMatch = COUNTRY_TOP_50_IDS.containsKey(code)
        val regionLabel = if (isCountryMatch) countryName.ifBlank { code } else "Global"
        fetchNamedTopChart(
            playlistId = playlistId,
            collectionId = "chart_top${limit}_${if (isCountryMatch) code.lowercase() else "global"}",
            title = "Top $limit Hits — $regionLabel",
            subtitle = "Daily Top $limit Songs · $regionLabel",
            description = "Today's Top $limit most-played music hits in $regionLabel, updated daily.",
            primaryColor = Color(0xFFFF4D6D),
            secondaryColor = Color(0xFF1F1020),
            accentColor = Color(0xFFFF8FA3),
            limit = limit
        )
    }

    suspend fun fetchGlobalTopChart(limit: Int = 20): SpotifyImportedPlaylist? = withContext(Dispatchers.IO) {
        fetchNamedTopChart(
            playlistId = GLOBAL_TOP_50_PLAYLIST_ID,
            collectionId = "chart_top${limit}_global",
            title = "Top $limit Hits — Global",
            subtitle = "Daily Top $limit Songs · Worldwide",
            description = "Today's Top $limit biggest songs worldwide, updated daily.",
            primaryColor = Color(0xFF38BDF8),
            secondaryColor = Color(0xFF0C1E2E),
            accentColor = Color(0xFF7DD3FC),
            limit = limit
        )
    }

    private fun fetchNamedTopChart(
        playlistId: String,
        collectionId: String,
        title: String,
        subtitle: String,
        description: String,
        primaryColor: Color,
        secondaryColor: Color,
        accentColor: Color,
        limit: Int
    ): SpotifyImportedPlaylist? {
        val raw = importFromEmbed("playlist", playlistId) ?: return null
        val topTracks = raw.tracks.take(limit).mapIndexed { index, track ->
            track.copy(
                album = title,
                albumId = collectionId,
                trackNumber = index + 1
            )
        }
        if (topTracks.isEmpty()) return null
        val collection = raw.collection.copy(
            id = collectionId,
            title = title,
            subtitle = subtitle,
            description = description,
            artwork = raw.collection.artwork.copy(
                primaryColor = primaryColor,
                secondaryColor = secondaryColor,
                accentColor = accentColor,
                monogram = "$limit"
            ),
            trackIds = topTracks.map { it.id },
            spotifyPlaylistId = playlistId
        )
        return SpotifyImportedPlaylist(collection = collection, tracks = topTracks)
    }

    private val importedFile = File(context.filesDir, "spotify_imported_urls.json")
    private val trackCoversFile = File(context.filesDir, "spotify_track_covers.json")
    private val trackCoverCache = ConcurrentHashMap<String, String>()
    private val coverCacheLock = Any()

    init {
        loadTrackCoverCache()
    }

    private fun loadTrackCoverCache() {
        runCatching {
            if (!trackCoversFile.exists()) return
            val obj = JSONObject(trackCoversFile.readText())
            val keys = obj.keys()
            while (keys.hasNext()) {
                val id = keys.next()
                val url = obj.optString(id).takeIf { it.startsWith("https://") }
                if (url != null) trackCoverCache[id] = url
            }
        }
    }

    private fun persistTrackCoverCache() {
        synchronized(coverCacheLock) {
            runCatching {
                val obj = JSONObject()
                trackCoverCache.entries.take(500).forEach { (k, v) -> obj.put(k, v) }
                trackCoversFile.writeText(obj.toString())
            }
        }
    }

    fun getCachedTrackCover(spotifyUriOrId: String?): String? {
        val id = extractSpotifyTrackId(spotifyUriOrId) ?: return null
        return trackCoverCache[id]
    }

    private fun extractSpotifyTrackId(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val candidate = raw.substringAfterLast(':').substringAfterLast('/').substringBefore('?').trim()
        return candidate.takeIf { it.matches(Regex("[a-zA-Z0-9]{15,30}")) }
    }

    /**
     * Fetches the exact official per-track album cover from Spotify's public oEmbed endpoint,
     * keyed strictly by the unique Spotify Track ID (zero auth required, 100% track-accurate).
     */
    suspend fun fetchTrackCoverUrl(spotifyUriOrId: String?): String? = withContext(Dispatchers.IO) {
        val trackId = extractSpotifyTrackId(spotifyUriOrId) ?: return@withContext null
        trackCoverCache[trackId]?.let { return@withContext it }

        runCatching {
            val req = Request.Builder()
                .url("https://open.spotify.com/oembed?url=https://open.spotify.com/track/$trackId")
                .header("User-Agent", DESKTOP_UA)
                .header("Accept", "application/json")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@use null
                val thumb = JSONObject(body)
                    .optString("thumbnail_url")
                    .trim()
                    .takeIf { it.startsWith("https://") }
                if (thumb != null) {
                    trackCoverCache[trackId] = thumb
                }
                thumb
            }
        }.getOrNull()
    }

    /**
     * Populates exact individual song covers for Spotify-imported playlist tracks in parallel
     * via Spotify's oEmbed endpoint (with persistent disk caching so repeat loads are instant).
     */
    suspend fun enrichTracksWithOEmbedCovers(tracks: List<Track>): List<Track> = coroutineScope {
        if (tracks.isEmpty()) return@coroutineScope tracks
        val sem = Semaphore(permits = 6)
        var fetchedAny = false
        val updated = tracks.map { track ->
            async {
                val trackId = extractSpotifyTrackId(track.spotifyUri ?: track.id.removePrefix("sp_"))
                    ?: return@async track
                val cached = trackCoverCache[trackId]
                val cover = cached ?: sem.withPermit {
                    fetchTrackCoverUrl(trackId)?.also { fetchedAny = true }
                }
                if (!cover.isNullOrBlank() && cover != track.artwork.imageUri) {
                    track.copy(artwork = track.artwork.copy(imageUri = cover))
                } else {
                    track
                }
            }
        }.map { it.await() }
        if (fetchedAny) {
            withContext(Dispatchers.IO) { persistTrackCoverCache() }
        }
        updated
    }

    suspend fun fetchAccessTokenFromSpDc(spDc: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("https://open.spotify.com/get_access_token?reason=transport&productType=web_player")
                .header("Cookie", "sp_dc=$spDc")
                .header("User-Agent", DESKTOP_UA)
                .header("Accept", "application/json")
                .header("Referer", "https://open.spotify.com/")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    Log.w(TAG, "fetchAccessTokenFromSpDc HTTP ${resp.code}")
                    return@use null
                }
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@use null
                val json = JSONObject(body)
                if (json.optBoolean("isAnonymous", false)) return@use null
                json.optString("accessToken").takeIf { it.isNotBlank() }
            }
        }.getOrNull()
    }

    suspend fun fetchProfile(accessToken: String): SpotifyAccountInfo? = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("https://api.spotify.com/v1/me")
                .header("Authorization", "Bearer $accessToken")
                .header("User-Agent", DESKTOP_UA)
                .header("Accept", "application/json")
                .header("Origin", "https://open.spotify.com")
                .header("Referer", "https://open.spotify.com/")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    Log.w(TAG, "fetchProfile HTTP ${resp.code}")
                    return@use null
                }
                val json = JSONObject(resp.body?.string().orEmpty())
                val name = json.optString("display_name").ifBlank { json.optString("id", "Spotify User") }
                val images = json.optJSONArray("images")
                val avatar = images?.optJSONObject(0)?.optString("url")?.takeIf { it.isNotBlank() }
                SpotifyAccountInfo(name = name, avatarUrl = avatar)
            }
        }.getOrElse { e ->
            Log.w(TAG, "fetchProfile failed", e)
            null
        }
    }

    suspend fun fetchUserPlaylists(accessToken: String): List<MusicCollection> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("https://api.spotify.com/v1/me/playlists?limit=50")
                .header("Authorization", "Bearer $accessToken")
                .header("User-Agent", DESKTOP_UA)
                .header("Accept", "application/json")
                .header("Origin", "https://open.spotify.com")
                .header("Referer", "https://open.spotify.com/")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    Log.w(TAG, "fetchUserPlaylists HTTP ${resp.code}")
                    return@use emptyList()
                }
                val items = JSONObject(resp.body?.string().orEmpty()).optJSONArray("items") ?: return@use emptyList()
                buildList {
                    for (i in 0 until items.length()) {
                        val obj = items.optJSONObject(i) ?: continue
                        val plId = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                        val name = obj.optString("name", "Spotify Playlist")
                        val count = obj.optJSONObject("tracks")?.optInt("total", 0) ?: 0
                        val coverUrl = obj.optJSONArray("images")?.optJSONObject(0)?.optString("url")?.takeIf { it.isNotBlank() }
                        add(
                            MusicCollection(
                                id = "sp_pl_$plId",
                                title = name,
                                subtitle = "$count tracks • Spotify",
                                type = CollectionType.PLAYLIST,
                                source = AudioSource.YOUTUBE_MUSIC,
                                artwork = ArtworkSpec(
                                    primaryColor = Color(SPOTIFY_GREEN),
                                    secondaryColor = Color(SPOTIFY_DARK),
                                    accentColor = Color(SPOTIFY_ACCENT),
                                    style = ArtworkStyle.entries[abs(plId.hashCode()) % ArtworkStyle.entries.size],
                                    monogram = name.take(2).uppercase(),
                                    imageUri = coverUrl
                                ),
                                trackIds = emptyList(),
                                description = "Synced from Spotify • Playback matched via YouTube Music",
                                spotifyPlaylistId = plId
                            )
                        )
                    }
                }
            }
        }.getOrElse { e ->
            Log.w(TAG, "fetchUserPlaylists failed", e)
            emptyList()
        }
    }

    suspend fun fetchPlaylistTracks(playlistId: String, accessToken: String?): List<Track> = withContext(Dispatchers.IO) {
        // 1) Try official Web API if bearer token is available
        if (!accessToken.isNullOrBlank()) {
            val apiTracks = runCatching {
                val req = Request.Builder()
                    .url("https://api.spotify.com/v1/playlists/$playlistId/tracks?limit=60")
                    .header("Authorization", "Bearer $accessToken")
                    .header("User-Agent", DESKTOP_UA)
                    .header("Accept", "application/json")
                    .header("Origin", "https://open.spotify.com")
                    .header("Referer", "https://open.spotify.com/")
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use emptyList()
                    val items = JSONObject(resp.body?.string().orEmpty()).optJSONArray("items") ?: return@use emptyList()
                    buildList {
                        for (i in 0 until items.length()) {
                            val t = items.optJSONObject(i)?.optJSONObject("track") ?: continue
                            val trackId = t.optString("id").takeIf { it.isNotBlank() } ?: continue
                            val title = t.optString("name").takeIf { it.isNotBlank() } ?: continue
                            val artistsArr = t.optJSONArray("artists")
                            val artist = buildString {
                                if (artistsArr != null) {
                                    for (a in 0 until artistsArr.length()) {
                                        if (a > 0) append(", ")
                                        append(artistsArr.optJSONObject(a)?.optString("name").orEmpty())
                                    }
                                }
                            }.ifBlank { "Spotify Artist" }
                            val albumObj = t.optJSONObject("album")
                            val albumName = albumObj?.optString("name").orEmpty().ifBlank { "Spotify" }
                            val cover = albumObj?.optJSONArray("images")?.optJSONObject(0)?.optString("url")?.takeIf { it.isNotBlank() }
                            if (cover != null) trackCoverCache[trackId] = cover
                            val durSec = (t.optLong("duration_ms", 200_000L) / 1000L).toInt().coerceAtLeast(1)

                            add(
                                Track(
                                    id = "sp_$trackId",
                                    title = title,
                                    artist = artist,
                                    album = albumName,
                                    albumId = "sp_pl_$playlistId",
                                    durationSec = durSec,
                                    source = AudioSource.YOUTUBE_MUSIC,
                                    format = AudioFormatInfo("OPUS", null, 48000, 160, QualityTier.HIGH_RES_STREAM, false),
                                    artwork = ArtworkSpec(
                                        primaryColor = Color(SPOTIFY_GREEN),
                                        secondaryColor = Color(SPOTIFY_DARK),
                                        accentColor = Color(SPOTIFY_ACCENT),
                                        style = ArtworkStyle.entries[abs(trackId.hashCode()) % ArtworkStyle.entries.size],
                                        monogram = title.take(2).uppercase(),
                                        imageUri = cover
                                    ),
                                    spotifyUri = "spotify:track:$trackId",
                                    trackNumber = i + 1
                                )
                            )
                        }
                    }
                }
            }.getOrElse { emptyList() }
            if (apiTracks.isNotEmpty()) return@withContext apiTracks
        }

        // 2) Fallback: Spotify public embed JSON (works without API keys or login!)
        importFromEmbed("playlist", playlistId)?.tracks.orEmpty()
    }

    /**
     * Imports any public Spotify playlist or album from a link (including spotify.link
     * short links and full Share text copied from the Spotify mobile app).
     */
    suspend fun importPublicLink(rawInput: String): SpotifyImportedPlaylist? = withContext(Dispatchers.IO) {
        val cleaned = rawInput.trim()
        val urlInText = Regex("""https://\S+""").find(cleaned)?.value ?: cleaned

        // Strictly validate short-link host (exact HTTPS match) before following any redirect
        val parsedInput = urlInText.toHttpUrlOrNull()
        val isAllowedShortLink = parsedInput != null &&
            parsedInput.scheme == "https" &&
            parsedInput.host.lowercase() in setOf("spotify.link", "spoti.fi")

        val resolvedUrl = if (isAllowedShortLink) {
            runCatching {
                val noDowngradeClient = httpClient.newBuilder()
                    .followSslRedirects(false)
                    .build()
                val req = Request.Builder()
                    .url(parsedInput!!)
                    .header("User-Agent", DESKTOP_UA)
                    .build()
                noDowngradeClient.newCall(req).execute().use { resp ->
                    val finalUrl = resp.request.url
                    if (finalUrl.scheme == "https" && finalUrl.host.equals("open.spotify.com", ignoreCase = true)) {
                        finalUrl.toString()
                    } else {
                        ""
                    }
                }
            }.getOrDefault("")
        } else {
            urlInText
        }

        val match = Regex("""(?:https://open\.spotify\.com/(?:intl-[a-z-]+/)?|spotify:)(playlist|album)[/:]([a-zA-Z0-9]{15,30})""")
            .find(resolvedUrl)
        val type = match?.groupValues?.getOrNull(1) ?: "playlist"
        val id = match?.groupValues?.getOrNull(2)
            ?: cleaned.takeIf { it.matches(Regex("[a-zA-Z0-9]{22}")) }
            ?: return@withContext null

        val imported = importFromEmbed(type, id)
        if (imported != null) {
            saveImportedLink("$type:$id")
        }
        imported
    }

    fun removeImportedPlaylist(spotifyPlaylistId: String) {
        runCatching {
            if (!importedFile.exists()) return
            val arr = JSONArray(importedFile.readText())
            val out = JSONArray()
            for (i in 0 until arr.length()) {
                val entry = arr.optString(i)
                if (!entry.endsWith(":$spotifyPlaylistId")) {
                    out.put(entry)
                }
            }
            importedFile.writeText(out.toString())
        }
    }

    suspend fun loadSavedImportedPlaylists(): List<SpotifyImportedPlaylist> = withContext(Dispatchers.IO) {
        if (!importedFile.exists()) return@withContext emptyList()
        val entries = runCatching {
            val arr = JSONArray(importedFile.readText())
            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.contains(":") } }
        }.getOrElse { emptyList() }

        entries.mapNotNull { entry ->
            val parts = entry.split(":")
            if (parts.size == 2) importFromEmbed(parts[0], parts[1]) else null
        }
    }

    private fun saveImportedLink(key: String) {
        runCatching {
            val existing = if (importedFile.exists()) {
                val arr = JSONArray(importedFile.readText())
                (0 until arr.length()).map { arr.optString(it) }.toMutableList()
            } else mutableListOf()
            if (key !in existing) {
                existing.add(0, key)
                val out = JSONArray()
                existing.take(20).forEach { out.put(it) }
                importedFile.writeText(out.toString())
            }
        }
    }

    private fun importFromEmbed(type: String, id: String): SpotifyImportedPlaylist? {
        return runCatching {
            val req = Request.Builder()
                .url("https://open.spotify.com/embed/$type/$id")
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36")
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val html = resp.body?.string().orEmpty()
                val marker = html.indexOf("__NEXT_DATA__")
                if (marker < 0) return@use null
                val jsonStart = html.indexOf('>', marker) + 1
                val jsonEnd = html.indexOf("</script>", jsonStart)
                if (jsonStart <= 0 || jsonEnd <= jsonStart) return@use null

                val root = JSONObject(html.substring(jsonStart, jsonEnd))
                val entity = root.optJSONObject("props")
                    ?.optJSONObject("pageProps")
                    ?.optJSONObject("state")
                    ?.optJSONObject("data")
                    ?.optJSONObject("entity")
                    ?: return@use null

                val name = entity.optString("name", "Spotify Playlist")
                val coverUrl = entity.optJSONObject("coverArt")
                    ?.optJSONArray("sources")
                    ?.optJSONObject(0)
                    ?.optString("url")
                    ?.takeIf { it.isNotBlank() }

                val trackList = entity.optJSONArray("trackList") ?: JSONArray()
                val tracks = buildList {
                    for (i in 0 until trackList.length()) {
                        val t = trackList.optJSONObject(i) ?: continue
                        val uri = t.optString("uri").ifBlank { "spotify:track:${id}_$i" }
                        val trackId = uri.substringAfterLast(':')
                        val title = t.optString("title").takeIf { it.isNotBlank() } ?: continue
                        val artist = t.optString("subtitle", "Spotify Artist")
                            .replace('\u00A0', ' ')
                            .trim()
                        val durSec = (t.optLong("duration", 200_000L) / 1000L).toInt().coerceAtLeast(1)

                        val perTrackCover = when {
                            type == "album" -> coverUrl
                            else -> trackCoverCache[trackId]
                        }

                        add(
                            Track(
                                id = "sp_$trackId",
                                title = title,
                                artist = artist,
                                album = name,
                                albumId = "sp_${type}_$id",
                                durationSec = durSec,
                                source = AudioSource.YOUTUBE_MUSIC,
                                format = AudioFormatInfo("OPUS", null, 48000, 160, QualityTier.HIGH_RES_STREAM, false),
                                artwork = ArtworkSpec(
                                    primaryColor = Color(SPOTIFY_GREEN),
                                    secondaryColor = Color(SPOTIFY_DARK),
                                    accentColor = Color(SPOTIFY_ACCENT),
                                    style = ArtworkStyle.entries[abs(trackId.hashCode()) % ArtworkStyle.entries.size],
                                    monogram = title.take(2).uppercase(),
                                    imageUri = perTrackCover
                                ),
                                spotifyUri = uri,
                                trackNumber = i + 1
                            )
                        )
                    }
                }

                if (tracks.isEmpty()) return@use null

                val collection = MusicCollection(
                    id = "sp_${type}_$id",
                    title = name,
                    subtitle = "${tracks.size} tracks • Spotify",
                    type = if (type == "album") CollectionType.ALBUM else CollectionType.PLAYLIST,
                    source = AudioSource.YOUTUBE_MUSIC,
                    artwork = ArtworkSpec(
                        primaryColor = Color(SPOTIFY_GREEN),
                        secondaryColor = Color(SPOTIFY_DARK),
                        accentColor = Color(SPOTIFY_ACCENT),
                        style = ArtworkStyle.entries[abs(id.hashCode()) % ArtworkStyle.entries.size],
                        monogram = name.take(2).uppercase(),
                        imageUri = coverUrl
                    ),
                    trackIds = tracks.map { it.id },
                    description = "Loaded from Spotify • Playback uses YouTube Music",
                    spotifyPlaylistId = id
                )

                SpotifyImportedPlaylist(collection = collection, tracks = tracks)
            }
        }.getOrElse { e ->
            Log.w(TAG, "importFromEmbed($type/$id) failed", e)
            null
        }
    }
}
