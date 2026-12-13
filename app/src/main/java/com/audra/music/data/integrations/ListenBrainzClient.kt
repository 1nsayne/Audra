package com.audra.music.data.integrations

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class ListenBrainzAuthResult(
    val valid: Boolean,
    val username: String? = null,
    val errorMessage: String? = null
)

class ListenBrainzClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    private val jsonType = "application/json; charset=utf-8".toMediaType()

    suspend fun validateToken(token: String): ListenBrainzAuthResult = withContext(Dispatchers.IO) {
        val clean = token.trim()
        if (clean.isEmpty()) {
            return@withContext ListenBrainzAuthResult(false, errorMessage = "User token cannot be empty")
        }
        runCatching {
            val req = Request.Builder()
                .url("https://api.listenbrainz.org/1/validate-token")
                .header("Authorization", "Token $clean")
                .header("User-Agent", "Audra/0.4.0 (Android Music Player)")
                .get()
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                val json = if (body.isNotBlank()) JSONObject(body) else JSONObject()
                if (resp.isSuccessful && json.optBoolean("valid", false)) {
                    ListenBrainzAuthResult(
                        valid = true,
                        username = json.optString("user_name").takeIf { it.isNotBlank() } ?: "ListenBrainz User"
                    )
                } else {
                    ListenBrainzAuthResult(
                        valid = false,
                        errorMessage = json.optString("message").ifBlank { "Invalid ListenBrainz token" }
                    )
                }
            }
        }.getOrElse { e ->
            ListenBrainzAuthResult(false, errorMessage = e.message ?: "Network error")
        }
    }

    suspend fun submitPlayingNow(
        token: String,
        artist: String,
        track: String,
        album: String,
        durationSec: Int
    ): Boolean = withContext(Dispatchers.IO) {
        submitPayload(
            token = token,
            listenType = "playing_now",
            artist = artist,
            track = track,
            album = album,
            durationSec = durationSec,
            timestampSec = null
        )
    }

    suspend fun submitListen(
        token: String,
        artist: String,
        track: String,
        album: String,
        durationSec: Int,
        timestampSec: Long
    ): Boolean = withContext(Dispatchers.IO) {
        submitPayload(
            token = token,
            listenType = "single",
            artist = artist,
            track = track,
            album = album,
            durationSec = durationSec,
            timestampSec = timestampSec
        )
    }

    private fun submitPayload(
        token: String,
        listenType: String,
        artist: String,
        track: String,
        album: String,
        durationSec: Int,
        timestampSec: Long?
    ): Boolean {
        return runCatching {
            val trackMeta = JSONObject().apply {
                put("artist_name", artist)
                put("track_name", track)
                if (album.isNotBlank() && album != "Singles" && album != "YouTube Music") {
                    put("release_name", album)
                }
                put(
                    "additional_info",
                    JSONObject().apply {
                        put("media_player", "Audra")
                        put("submission_client", "Audra Android")
                        if (durationSec > 0) put("duration", durationSec)
                    }
                )
            }
            val item = JSONObject().apply {
                if (timestampSec != null) put("listened_at", timestampSec)
                put("track_metadata", trackMeta)
            }
            val payload = JSONObject().apply {
                put("listen_type", listenType)
                put("payload", JSONArray().put(item))
            }

            val req = Request.Builder()
                .url("https://api.listenbrainz.org/1/submit-listens")
                .header("Authorization", "Token ${token.trim()}")
                .header("User-Agent", "Audra/0.4.0 (Android Music Player)")
                .post(payload.toString().toRequestBody(jsonType))
                .build()

            httpClient.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }
}
