package com.audra.music.data.integrations

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.security.MessageDigest
import java.util.TreeMap
import java.util.concurrent.TimeUnit

data class LastFmAuthResult(
    val success: Boolean,
    val username: String? = null,
    val sessionKey: String? = null,
    val errorMessage: String? = null
)

class LastFmClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    private val endpoint = "https://ws.audioscrobbler.com/2.0/"

    suspend fun authenticateMobileSession(
        username: String,
        password: String,
        apiKey: String,
        apiSecret: String
    ): LastFmAuthResult = withContext(Dispatchers.IO) {
        val cleanUser = username.trim()
        val cleanKey = apiKey.trim()
        val cleanSecret = apiSecret.trim()
        if (cleanUser.isEmpty() || password.isEmpty() || cleanKey.isEmpty() || cleanSecret.isEmpty()) {
            return@withContext LastFmAuthResult(false, errorMessage = "All Last.fm fields are required")
        }

        runCatching {
            val params = TreeMap<String, String>().apply {
                put("api_key", cleanKey)
                put("method", "auth.getMobileSession")
                put("password", password)
                put("username", cleanUser)
            }
            val sig = buildSignature(params, cleanSecret)

            val form = FormBody.Builder().apply {
                params.forEach { (k, v) -> add(k, v) }
                add("api_sig", sig)
                add("format", "json")
            }.build()

            val req = Request.Builder()
                .url(endpoint)
                .header("User-Agent", "Audra/0.4.0 (Android Music Player)")
                .post(form)
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                val json = if (body.isNotBlank()) JSONObject(body) else JSONObject()
                val session = json.optJSONObject("session")
                if (resp.isSuccessful && session != null) {
                    LastFmAuthResult(
                        success = true,
                        username = session.optString("name", cleanUser),
                        sessionKey = session.optString("key")
                    )
                } else {
                    val msg = json.optString("message").ifBlank { "HTTP ${resp.code}" }
                    LastFmAuthResult(false, errorMessage = msg)
                }
            }
        }.getOrElse { e ->
            LastFmAuthResult(false, errorMessage = e.message ?: "Network error")
        }
    }

    suspend fun updateNowPlaying(
        artist: String,
        track: String,
        album: String,
        durationSec: Int,
        apiKey: String,
        apiSecret: String,
        sessionKey: String
    ): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val params = TreeMap<String, String>().apply {
                put("api_key", apiKey)
                put("artist", artist)
                put("method", "track.updateNowPlaying")
                put("sk", sessionKey)
                put("track", track)
                if (album.isNotBlank() && album != "Singles" && album != "YouTube Music") {
                    put("album", album)
                }
                if (durationSec > 0) {
                    put("duration", durationSec.toString())
                }
            }
            val sig = buildSignature(params, apiSecret)
            val form = FormBody.Builder().apply {
                params.forEach { (k, v) -> add(k, v) }
                add("api_sig", sig)
                add("format", "json")
            }.build()

            val req = Request.Builder()
                .url(endpoint)
                .header("User-Agent", "Audra/0.4.0 (Android Music Player)")
                .post(form)
                .build()

            httpClient.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

    suspend fun scrobble(
        artist: String,
        track: String,
        album: String,
        durationSec: Int,
        timestampSec: Long,
        apiKey: String,
        apiSecret: String,
        sessionKey: String
    ): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val params = TreeMap<String, String>().apply {
                put("api_key", apiKey)
                put("artist", artist)
                put("method", "track.scrobble")
                put("sk", sessionKey)
                put("timestamp", timestampSec.toString())
                put("track", track)
                if (album.isNotBlank() && album != "Singles" && album != "YouTube Music") {
                    put("album", album)
                }
                if (durationSec > 0) {
                    put("duration", durationSec.toString())
                }
            }
            val sig = buildSignature(params, apiSecret)
            val form = FormBody.Builder().apply {
                params.forEach { (k, v) -> add(k, v) }
                add("api_sig", sig)
                add("format", "json")
            }.build()

            val req = Request.Builder()
                .url(endpoint)
                .header("User-Agent", "Audra/0.4.0 (Android Music Player)")
                .post(form)
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use false
                val body = resp.body?.string().orEmpty()
                !body.contains("\"error\":")
            }
        }.getOrDefault(false)
    }

    private fun buildSignature(sortedParams: TreeMap<String, String>, secret: String): String {
        val sb = StringBuilder()
        sortedParams.forEach { (k, v) -> sb.append(k).append(v) }
        sb.append(secret)
        val digest = MessageDigest.getInstance("MD5").digest(sb.toString().toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
