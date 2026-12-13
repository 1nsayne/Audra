package com.audra.music.data.remote

import android.content.Context
import com.audra.music.data.model.LyricLine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

class LrclibClient(
    context: Context,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()
) {
    private val cacheDir = File(context.filesDir, "lyrics_cache").apply { mkdirs() }
    private val lrcLineRegex = Regex("""\[(\d{1,2}):(\d{2})(?:\.\d{1,3})?](.*)""")

    suspend fun fetchSyncedLyrics(
        trackId: String,
        title: String,
        artist: String,
        album: String,
        durationSec: Int
    ): List<LyricLine> = withContext(Dispatchers.IO) {
        val safeKey = trackId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val cachedFile = File(cacheDir, "$safeKey.lrc")
        if (cachedFile.exists()) {
            val cached = parseLrc(cachedFile.readText())
            if (cached.isNotEmpty()) return@withContext cached
        }

        val cleanTitle = cleanQueryText(title)
        val cleanArtist = cleanQueryText(artist)

        // 1) Try exact match endpoint /api/get
        val exactLrc = runCatching {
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
                .header("User-Agent", "Audra/0.3.0 (Android Music Player)")
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@use null
                val json = JSONObject(body)
                json.optString("syncedLyrics").takeIf { it.isNotBlank() && it != "null" }
                    ?: json.optString("plainLyrics").takeIf { it.isNotBlank() && it != "null" }
            }
        }.getOrNull()

        val resolvedText = exactLrc ?: searchFallback(cleanTitle, cleanArtist, durationSec)
        if (resolvedText.isNullOrBlank()) return@withContext emptyList()

        val parsed = parseLrc(resolvedText).ifEmpty {
            // Convert plain unsynced lines into evenly spaced readable lines
            val rawLines = resolvedText.lines().map { it.trim() }.filter { it.isNotBlank() }
            if (rawLines.isEmpty()) emptyList()
            else {
                val step = ((durationSec.coerceAtLeast(60)).toFloat() / rawLines.size).coerceAtLeast(2f)
                rawLines.mapIndexed { idx, line ->
                    LyricLine(timeSec = (idx * step).toInt(), text = line)
                }
            }
        }

        if (parsed.isNotEmpty()) {
            runCatching {
                val serialized = parsed.joinToString("\n") { line ->
                    val m = line.timeSec / 60
                    val s = line.timeSec % 60
                    "[%02d:%02d.00]%s".format(m, s, line.text)
                }
                cachedFile.writeText(serialized)
            }
        }

        parsed
    }

    private fun searchFallback(title: String, artist: String, durationSec: Int): String? {
        return runCatching {
            val query = "$title $artist".trim()
            val url = "https://lrclib.net/api/search".toHttpUrl().newBuilder()
                .addQueryParameter("q", query)
                .build()

            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Audra/0.3.0 (Android Music Player)")
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@use null
                val arr = JSONArray(body)
                if (arr.length() == 0) return@use null

                var bestSynced: String? = null
                var bestDiff = Int.MAX_VALUE
                var firstPlain: String? = null

                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val synced = obj.optString("syncedLyrics").takeIf { it.isNotBlank() && it != "null" }
                    val plain = obj.optString("plainLyrics").takeIf { it.isNotBlank() && it != "null" }
                    if (firstPlain == null && plain != null) firstPlain = plain
                    if (synced != null) {
                        val d = obj.optDouble("duration", 0.0).toInt()
                        val diff = if (durationSec > 0 && d > 0) kotlin.math.abs(d - durationSec) else 0
                        if (diff < bestDiff) {
                            bestDiff = diff
                            bestSynced = synced
                        }
                    }
                }
                bestSynced ?: firstPlain
            }
        }.getOrNull()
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

    private fun cleanQueryText(raw: String): String {
        return raw
            .replace(Regex("""\s*[\[(](Official|Lyrics|Audio|Video|HD|HQ|Visualizer|Remastered|Explicit).*?[\])]""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s*-\s*Topic$""", RegexOption.IGNORE_CASE), "")
            .trim()
    }
}
