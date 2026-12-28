package com.audra.music.data.remote

import android.content.Context
import com.audra.music.data.model.LyricLine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class LrclibClient(
    context: Context,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()
) {
    private val cacheDir = File(context.filesDir, "lyrics_cache").apply { mkdirs() }
    private val lrcLineRegex = Regex("""\[(\d{1,2}):(\d{2})(?:\.\d{1,3})?](.*)""")
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    suspend fun fetchSyncedLyrics(
        trackId: String,
        title: String,
        artist: String,
        album: String,
        durationSec: Int,
        youtubeVideoId: String? = null
    ): List<LyricLine> = withContext(Dispatchers.IO) {
        val safeKey = trackId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val cachedFile = File(cacheDir, "$safeKey.lrc")
        if (cachedFile.exists()) {
            val cached = parseLrc(cachedFile.readText())
            if (cached.isNotEmpty()) return@withContext cached
        }

        val cleanTitle = cleanQueryText(title, artist)
        val cleanArtist = cleanPrimaryArtist(artist)
        var bestPlain: String? = null

        // 1) LRCLIB exact /api/get + multi-variant /api/search (prefers synced LRC)
        val lrcResult = fetchFromLrclib(cleanTitle, cleanArtist, title, artist, album, durationSec)
        if (lrcResult.first.isNotEmpty()) {
            cacheLyrics(cachedFile, lrcResult.first)
            return@withContext lrcResult.first
        }
        if (!lrcResult.second.isNullOrBlank()) {
            bestPlain = lrcResult.second
        }

        // 2) YouTube Music native Musixmatch / LyricFind lyrics (timed synced via ANDROID_MUSIC, plain via WEB_REMIX)
        val vid = youtubeVideoId?.takeIf { it.length >= 8 }
        if (vid != null) {
            val ytm = fetchFromYouTubeMusic(vid)
            if (ytm.first.isNotEmpty()) {
                cacheLyrics(cachedFile, ytm.first)
                return@withContext ytm.first
            }
            if (!ytm.second.isNullOrBlank()) {
                bestPlain = ytm.second
            }
        }

        // 3) Return plain lyrics from LRCLIB or YouTube Music if found
        if (!bestPlain.isNullOrBlank()) {
            val plainLines = plainTextToLines(bestPlain, durationSec)
            if (plainLines.isNotEmpty()) {
                cacheLyrics(cachedFile, plainLines)
                return@withContext plainLines
            }
        }

        // 4) Lyrics.ovh public REST fallback for classic / older songs
        val ovhPlain = fetchFromLyricsOvh(cleanTitle, cleanArtist)
        if (!ovhPlain.isNullOrBlank()) {
            val plainLines = plainTextToLines(ovhPlain, durationSec)
            if (plainLines.isNotEmpty()) {
                cacheLyrics(cachedFile, plainLines)
                return@withContext plainLines
            }
        }

        emptyList()
    }

    private fun isVerifiedLrclibItem(
        obj: JSONObject,
        cleanTitle: String,
        cleanArtist: String,
        rawTitle: String,
        rawArtist: String,
        durationSec: Int
    ): Boolean {
        val norm = { s: String -> s.lowercase().replace(Regex("[^a-z0-9]"), "") }
        val targetTitle = norm(cleanTitle)
        val itemTitle = norm(obj.optString("trackName", obj.optString("name")))
        if (targetTitle.isBlank() || itemTitle.isBlank()) return false

        val exactTitle = itemTitle == targetTitle
        val titleOk = exactTitle || itemTitle.contains(targetTitle) || targetTitle.contains(itemTitle)
        if (!titleOk) return false

        val itemArtistNorm = norm(obj.optString("artistName"))
        val cleanArtistNorm = norm(cleanArtist)
        val itemCombined = "${obj.optString("artistName")} ${obj.optString("trackName")}".lowercase().replace("'", "").replace("’", "")

        var artistOk = cleanArtistNorm.length >= 3 && itemArtistNorm.length >= 3 &&
            (itemArtistNorm.contains(cleanArtistNorm) || cleanArtistNorm.contains(itemArtistNorm))

        if (!artistOk) {
            val stop = setOf("feat", "ft", "featuring", "official", "audio", "video", "lyric", "lyrics", "topic", "vevo", "music", "records", "prod", "remix", "version", "edit", "radio", "live", "the", "and", "with")
            val titleWords = cleanTitle.lowercase().replace("'", "").replace("’", "").split(Regex("[^a-z0-9]+")).filter { it.isNotBlank() }.toSet()
            val artistTokens = "$rawArtist $rawTitle".lowercase().replace("'", "").replace("’", "")
                .split(Regex("[^a-z0-9]+"))
                .filter { it.length >= 3 && it !in stop && it !in titleWords }
            artistOk = artistTokens.any { itemCombined.contains(it) }
        }

        val itemDur = obj.optDouble("duration", 0.0).toInt()
        val durationTightOk = durationSec > 0 && itemDur > 0 && kotlin.math.abs(itemDur - durationSec) <= 8

        if (artistOk) {
            if (durationSec > 0 && itemDur > 0 && kotlin.math.abs(itemDur - durationSec) > 65) return false
            return true
        }
        return exactTitle && durationTightOk
    }

    private fun fetchFromLrclib(
        cleanTitle: String,
        cleanArtist: String,
        rawTitle: String,
        rawArtist: String,
        album: String,
        durationSec: Int
    ): Pair<List<LyricLine>, String?> {
        var plainFallback: String? = null

        // A) Exact match endpoint /api/get
        val exact = runCatching {
            val url = "https://lrclib.net/api/get".toHttpUrl().newBuilder()
                .addQueryParameter("track_name", cleanTitle)
                .addQueryParameter("artist_name", cleanArtist)
                .apply {
                    if (album.isNotBlank() && album != "Singles" && album != "YouTube Music") {
                        addQueryParameter("album_name", cleanQueryText(album))
                    }
                    if (durationSec > 0) {
                        addQueryParameter("duration", durationSec.toString())
                    }
                }
                .build()

            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Audra/1.3 (Android Music Player)")
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@use null
                JSONObject(body)
            }
        }.getOrNull()

        if (exact != null) {
            val synced = exact.optString("syncedLyrics").takeIf { it.isNotBlank() && it != "null" }
            if (synced != null) {
                val parsed = parseLrc(synced)
                if (parsed.isNotEmpty()) return parsed to null
            }
            val plain = exact.optString("plainLyrics").takeIf { it.isNotBlank() && it != "null" }
            if (plain != null) plainFallback = plain
        }

        // B) Multi-variant /api/search (handles Filipino apostrophes like Sa'yo/Sayo, features & Topic channels)
        val queries = linkedSetOf(
            "$cleanTitle $cleanArtist".trim(),
            "${cleanTitle.replace("'", "").replace("’", "")} $cleanArtist".trim()
        ).apply {
            if (cleanTitle.length >= 4) add(cleanTitle)
        }

        for (q in queries) {
            if (q.isBlank()) continue
            val arr = runCatching {
                val url = "https://lrclib.net/api/search".toHttpUrl().newBuilder()
                    .addQueryParameter("q", q)
                    .build()
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "Audra/1.3 (Android Music Player)")
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val body = resp.body?.string().orEmpty()
                    if (body.isBlank()) return@use null
                    JSONArray(body)
                }
            }.getOrNull() ?: continue

            var bestSynced: String? = null
            var bestDiff = Int.MAX_VALUE
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                if (!isVerifiedLrclibItem(obj, cleanTitle, cleanArtist, rawTitle, rawArtist, durationSec)) {
                    continue
                }
                val synced = obj.optString("syncedLyrics").takeIf { it.isNotBlank() && it != "null" }
                val plain = obj.optString("plainLyrics").takeIf { it.isNotBlank() && it != "null" }
                if (plainFallback == null && plain != null) plainFallback = plain
                if (synced != null) {
                    val d = obj.optDouble("duration", 0.0).toInt()
                    val diff = if (durationSec > 0 && d > 0) kotlin.math.abs(d - durationSec) else 0
                    if (diff < bestDiff) {
                        bestDiff = diff
                        bestSynced = synced
                    }
                }
            }
            if (bestSynced != null) {
                val parsed = parseLrc(bestSynced)
                if (parsed.isNotEmpty()) return parsed to null
            }
        }

        return emptyList<LyricLine>() to plainFallback
    }

    private fun fetchFromYouTubeMusic(videoId: String): Pair<List<LyricLine>, String?> {
        return runCatching {
            val nextBody = JSONObject().apply {
                put("videoId", videoId)
                put("context", JSONObject().apply {
                    put("client", JSONObject().apply {
                        put("clientName", "WEB_REMIX")
                        put("clientVersion", "1.20250421.01.00")
                        put("hl", "en")
                        put("gl", "PH")
                    })
                })
            }
            val nextReq = Request.Builder()
                .url("https://music.youtube.com/youtubei/v1/next?prettyPrint=false")
                .header("Origin", "https://music.youtube.com")
                .header("X-YouTube-Client-Name", "67")
                .header("X-YouTube-Client-Version", "1.20250421.01.00")
                .post(nextBody.toString().toRequestBody(jsonMedia))
                .build()

            val browseId = httpClient.newCall(nextReq).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val raw = resp.body?.string().orEmpty()
                Regex(""""browseId"\s*:\s*"(MPLYt[^"]+)"""").find(raw)?.groupValues?.get(1)
            } ?: return@runCatching emptyList<LyricLine>() to null

            // 1) Try ANDROID_MUSIC browse for millisecond-synced timedLyricsData (Musixmatch / LyricFind)
            val androidBody = JSONObject().apply {
                put("browseId", browseId)
                put("context", JSONObject().apply {
                    put("client", JSONObject().apply {
                        put("clientName", "ANDROID_MUSIC")
                        put("clientVersion", "7.27.52")
                        put("androidSdkVersion", 34)
                        put("hl", "en")
                        put("gl", "PH")
                    })
                })
            }
            val androidReq = Request.Builder()
                .url("https://music.youtube.com/youtubei/v1/browse?prettyPrint=false")
                .header("User-Agent", "com.google.android.apps.youtube.music/7.27.52 (Linux; U; Android 14)")
                .post(androidBody.toString().toRequestBody(jsonMedia))
                .build()

            val timedLines = httpClient.newCall(androidReq).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val raw = resp.body?.string().orEmpty()
                if (!raw.contains("timedLyricsData")) return@use emptyList()
                val arr = findJsonArrayRecursive(JSONObject(raw), "timedLyricsData") ?: return@use emptyList()
                buildList {
                    for (i in 0 until arr.length()) {
                        val row = arr.optJSONObject(i) ?: continue
                        val text = row.optString("lyricLine").trim()
                        val startMs = row.optJSONObject("cueRange")?.optString("startTimeMilliseconds")?.toLongOrNull()
                        if (text.isNotEmpty() && text != "♪" && startMs != null) {
                            add(LyricLine(timeSec = (startMs / 1000L).toInt().coerceAtLeast(0), text = text))
                        }
                    }
                }.sortedBy { it.timeSec }
            }
            if (timedLines.isNotEmpty()) return@runCatching timedLines to null

            // 2) Fallback: WEB_REMIX plain lyrics shelf
            val webBody = JSONObject().apply {
                put("browseId", browseId)
                put("context", JSONObject().apply {
                    put("client", JSONObject().apply {
                        put("clientName", "WEB_REMIX")
                        put("clientVersion", "1.20250421.01.00")
                        put("hl", "en")
                        put("gl", "PH")
                    })
                })
            }
            val webReq = Request.Builder()
                .url("https://music.youtube.com/youtubei/v1/browse?prettyPrint=false")
                .header("Origin", "https://music.youtube.com")
                .header("X-YouTube-Client-Name", "67")
                .header("X-YouTube-Client-Version", "1.20250421.01.00")
                .post(webBody.toString().toRequestBody(jsonMedia))
                .build()

            val plain = httpClient.newCall(webReq).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val raw = resp.body?.string().orEmpty()
                val shelf = findJsonObjectRecursive(JSONObject(raw), "musicDescriptionShelfRenderer") ?: return@use null
                val runs = shelf.optJSONObject("description")?.optJSONArray("runs") ?: return@use null
                buildString {
                    for (i in 0 until runs.length()) {
                        append(runs.optJSONObject(i)?.optString("text").orEmpty())
                    }
                }.trim().takeIf { it.length > 20 }
            }
            emptyList<LyricLine>() to plain
        }.getOrDefault(emptyList<LyricLine>() to null)
    }

    private fun fetchFromLyricsOvh(title: String, artist: String): String? {
        if (title.isBlank() || artist.isBlank()) return null
        return runCatching {
            val encA = URLEncoder.encode(artist, "UTF-8").replace("+", "%20")
            val encT = URLEncoder.encode(title, "UTF-8").replace("+", "%20")
            val req = Request.Builder()
                .url("https://api.lyrics.ovh/v1/$encA/$encT")
                .header("User-Agent", "Audra/1.3 (Android Music Player)")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@use null
                JSONObject(body).optString("lyrics").trim().takeIf { it.length > 20 }
            }
        }.getOrNull()
    }

    private fun findJsonArrayRecursive(node: Any?, key: String): JSONArray? {
        when (node) {
            is JSONObject -> {
                if (node.has(key)) node.optJSONArray(key)?.let { return it }
                val keys = node.keys()
                while (keys.hasNext()) {
                    findJsonArrayRecursive(node.opt(keys.next()), key)?.let { return it }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    findJsonArrayRecursive(node.opt(i), key)?.let { return it }
                }
            }
        }
        return null
    }

    private fun findJsonObjectRecursive(node: Any?, key: String): JSONObject? {
        when (node) {
            is JSONObject -> {
                if (node.has(key)) node.optJSONObject(key)?.let { return it }
                val keys = node.keys()
                while (keys.hasNext()) {
                    findJsonObjectRecursive(node.opt(keys.next()), key)?.let { return it }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    findJsonObjectRecursive(node.opt(i), key)?.let { return it }
                }
            }
        }
        return null
    }

    private fun plainTextToLines(raw: String, durationSec: Int): List<LyricLine> {
        val rawLines = raw
            .replace(Regex("^Paroles de la chanson[^\\n]*\\n+", RegexOption.IGNORE_CASE), "")
            .lines()
            .map { it.trim() }
            .filter { it.isNotBlank() && !Regex("""^\[(verse|chorus|bridge|intro|outro|pre-chorus|hook|refrain)""", RegexOption.IGNORE_CASE).containsMatchIn(it) }
        if (rawLines.isEmpty()) return emptyList()
        val step = ((durationSec.coerceAtLeast(60)).toFloat() / rawLines.size).coerceAtLeast(2f)
        return rawLines.mapIndexed { idx, line ->
            LyricLine(timeSec = (idx * step).toInt(), text = line)
        }
    }

    private fun cacheLyrics(cachedFile: File, lines: List<LyricLine>) {
        runCatching {
            val serialized = lines.joinToString("\n") { line ->
                val m = line.timeSec / 60
                val s = line.timeSec % 60
                "[%02d:%02d.00]%s".format(m, s, line.text)
            }
            cachedFile.writeText(serialized)
        }
    }

    private fun parseLrc(raw: String): List<LyricLine> {
        return raw.lines().mapNotNull { line ->
            val match = lrcLineRegex.find(line.trim()) ?: return@mapNotNull null
            val mins = match.groupValues[1].toIntOrNull() ?: return@mapNotNull null
            val secs = match.groupValues[2].toIntOrNull() ?: return@mapNotNull null
            val text = match.groupValues[3].trim()
            if (text.isEmpty()) {
                LyricLine(timeSec = mins * 60 + secs, text = "Instrumental", isInstrumental = true)
            } else {
                LyricLine(timeSec = mins * 60 + secs, text = text)
            }
        }.sortedBy { it.timeSec }
    }

    private fun cleanPrimaryArtist(raw: String): String {
        return raw
            .replace(Regex("""\s*-\s*Topic$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s*VEVO$""", RegexOption.IGNORE_CASE), "")
            .split(Regex("""\s*,\s*|\s*&\s*|\s+(?:feat\.?|ft\.?|x)\s+""", RegexOption.IGNORE_CASE))
            .firstOrNull()
            ?.trim()
            ?: raw.trim()
    }

    private fun cleanQueryText(raw: String, artistHint: String = ""): String {
        var s = raw.trim()
        val prim = cleanPrimaryArtist(artistHint)
        if (prim.length >= 2) {
            s = s.replace(Regex("^${Regex.escape(prim)}\\s*[-–—:]\\s*", RegexOption.IGNORE_CASE), "")
        }
        return s
            .replace(Regex("""\s*[\[(][^)\]]*(?:Official|Lyrics|Audio|Video|MV|HD|HQ|Visualizer|Remaster|Explicit|feat\.?|ft\.?|prod\.?|Radio\s*Edit)[^)\]]*[\])]""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s*\b(?:feat\.?|ft\.?|featuring)\s+[^-–—|]+$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s*-\s*Topic$""", RegexOption.IGNORE_CASE), "")
            .trim()
            .ifBlank { raw.trim() }
    }
}
