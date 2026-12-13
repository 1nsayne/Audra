package com.audra.music.data.integrations

import com.audra.music.data.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * Real Discord Gateway v10 Rich Presence client ("Listening to Audra").
 * Connects via OkHttp WebSocket, manages OP 10/1 heartbeats, identifies with OP 2,
 * and broadcasts OP 3 Presence Updates with live track title, artist, audio format, and timestamps.
 */
class DiscordRpcClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(30, TimeUnit.SECONDS)
        .build()
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _status = MutableStateFlow("Disconnected")
    val status: StateFlow<String> = _status.asStateFlow()

    private var activeSocket: WebSocket? = null
    private var heartbeatJob: Job? = null
    private var lastSequence: Int? = null
    private var currentToken: String? = null
    private var enabled: Boolean = false
    private var leadWithSong: Boolean = true
    private var showAudioQuality: Boolean = true
    private var showTimestamps: Boolean = true
    private val lastPresenceState = AtomicReference<PresenceSnapshot?>(null)

    private data class PresenceSnapshot(
        val track: Track,
        val isPlaying: Boolean,
        val positionSec: Int
    )

    /**
     * Validates a Discord user token via GET /api/v10/users/@me and returns the user's
     * display name or username if valid, or null if rejected.
     */
    suspend fun fetchUsernameForToken(token: String): String? = withContext(Dispatchers.IO) {
        val clean = token.trim().trim('"')
        if (clean.length < 20) return@withContext null
        runCatching {
            val req = Request.Builder()
                .url("https://discord.com/api/v10/users/@me")
                .header("Authorization", clean)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Mobile Safari/537.36")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val json = JSONObject(resp.body?.string().orEmpty())
                val globalName = json.optString("global_name").takeIf { it.isNotBlank() && it != "null" }
                val username = json.optString("username").takeIf { it.isNotBlank() && it != "null" }
                globalName ?: username
            }
        }.getOrNull()
    }

    fun configure(enabled: Boolean, token: String?) {
        val cleanToken = token?.trim()?.trim('"')?.takeIf { it.isNotBlank() }
        val changed = this.enabled != enabled || this.currentToken != cleanToken
        this.enabled = enabled
        this.currentToken = cleanToken

        if (!enabled || cleanToken == null) {
            disconnect()
            return
        }
        if (changed || activeSocket == null) {
            connect(cleanToken)
        }
    }

    fun updateOptions(leadWithSong: Boolean, showAudioQuality: Boolean, showTimestamps: Boolean) {
        this.leadWithSong = leadWithSong
        this.showAudioQuality = showAudioQuality
        this.showTimestamps = showTimestamps
        lastPresenceState.get()?.let { sendPresence(it) }
    }

    fun updatePlayback(track: Track, isPlaying: Boolean, positionSec: Int) {
        if (track.mediaUri.isNullOrBlank() && track.youtubeVideoId.isNullOrBlank()) return
        val snapshot = PresenceSnapshot(track, isPlaying, positionSec)
        lastPresenceState.set(snapshot)
        if (!enabled || currentToken.isNullOrBlank()) return
        if (activeSocket == null) {
            connect(currentToken!!)
        } else {
            sendPresence(snapshot)
        }
    }

    private fun connect(token: String) {
        disconnect(updateStatus = false)
        _status.value = "Connecting..."

        val req = Request.Builder()
            .url("wss://gateway.discord.gg/?v=10&encoding=json")
            .build()

        activeSocket = httpClient.newWebSocket(req, object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                runCatching {
                    val payload = JSONObject(text)
                    val op = payload.optInt("op", -1)
                    if (!payload.isNull("s")) {
                        lastSequence = payload.optInt("s")
                    }
                    when (op) {
                        10 -> { // HELLO
                            val intervalMs = payload.optJSONObject("d")
                                ?.optLong("heartbeat_interval", 41250L)
                                ?: 41250L
                            startHeartbeat(webSocket, intervalMs)
                            sendIdentify(webSocket, token)
                        }
                        0 -> { // DISPATCH
                            val eventName = payload.optString("t")
                            if (eventName == "READY") {
                                val userObj = payload.optJSONObject("d")?.optJSONObject("user")
                                val handle = userObj?.optString("global_name")
                                    ?.takeIf { it.isNotBlank() && it != "null" }
                                    ?: userObj?.optString("username").orEmpty()
                                _status.value = if (handle.isNotBlank()) "Connected as $handle" else "Connected"
                                lastPresenceState.get()?.let { sendPresence(it) }
                            }
                        }
                        7 -> { // RECONNECT
                            if (enabled && !currentToken.isNullOrBlank()) {
                                connect(currentToken!!)
                            }
                        }
                        9 -> { // INVALID SESSION
                            _status.value = "Invalid token"
                            disconnect(updateStatus = false)
                        }
                    }
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                heartbeatJob?.cancel()
                activeSocket = null
                _status.value = if (enabled) "Offline (will retry)" else "Disconnected"
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                heartbeatJob?.cancel()
                activeSocket = null
                _status.value = if (code == 4004) "Invalid Discord token" else "Disconnected"
            }
        })
    }

    private fun startHeartbeat(webSocket: WebSocket, intervalMs: Long) {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            delay((intervalMs * 0.25).toLong().coerceAtLeast(1000L))
            while (isActive) {
                val hb = JSONObject().apply {
                    put("op", 1)
                    put("d", lastSequence ?: JSONObject.NULL)
                }
                webSocket.send(hb.toString())
                delay(intervalMs)
            }
        }
    }

    private fun sendIdentify(webSocket: WebSocket, token: String) {
        val identify = JSONObject().apply {
            put("op", 2)
            put(
                "d",
                JSONObject().apply {
                    put("token", token)
                    put("intents", 0)
                    put(
                        "properties",
                        JSONObject().apply {
                            put("os", "Android")
                            put("browser", "Discord Android")
                            put("device", "Audra")
                        }
                    )
                }
            )
        }
        webSocket.send(identify.toString())
    }

    private fun sendPresence(snapshot: PresenceSnapshot) {
        val ws = activeSocket ?: return
        val activities = JSONArray()

        if (snapshot.isPlaying) {
            val nowMs = System.currentTimeMillis()
            val startMs = nowMs - (snapshot.positionSec * 1000L)
            val endMs = startMs + (snapshot.track.durationSec.coerceAtLeast(1) * 1000L)

            val qualitySuffix = if (showAudioQuality) " • ${snapshot.track.format.compactSpec}" else ""
            val detailsLine = if (leadWithSong) snapshot.track.title else snapshot.track.artist
            val stateLine = if (leadWithSong) {
                "by ${snapshot.track.artist}$qualitySuffix"
            } else {
                "${snapshot.track.title}$qualitySuffix"
            }

            activities.put(
                JSONObject().apply {
                    put("name", "Audra")
                    put("type", 2) // LISTENING
                    put("details", detailsLine.take(128))
                    put("state", stateLine.take(128))
                    if (showTimestamps) {
                        put(
                            "timestamps",
                            JSONObject().apply {
                                put("start", startMs)
                                put("end", endMs)
                            }
                        )
                    }
                    put(
                        "assets",
                        JSONObject().apply {
                            put("large_text", snapshot.track.album.take(128))
                        }
                    )
                }
            )
        }

        val presence = JSONObject().apply {
            put("op", 3)
            put(
                "d",
                JSONObject().apply {
                    put("since", JSONObject.NULL)
                    put("activities", activities)
                    put("status", "online")
                    put("afk", false)
                }
            )
        }
        ws.send(presence.toString())
    }

    fun disconnect(updateStatus: Boolean = true) {
        heartbeatJob?.cancel()
        heartbeatJob = null
        runCatching { activeSocket?.close(1000, "Audra disconnect") }
        activeSocket = null
        if (updateStatus) {
            _status.value = "Disconnected"
        }
    }
}
