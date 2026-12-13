package com.audra.music.data.integrations

import com.audra.music.data.model.ListenTogetherState
import com.audra.music.data.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.random.Random

data class IncomingSyncEvent(
    val title: String,
    val artist: String,
    val album: String,
    val durationSec: Int,
    val youtubeVideoId: String?,
    val artworkUrl: String?,
    val isPlaying: Boolean,
    val expectedPositionSec: Int
)

/**
 * Real-time cross-device "Listen Together" session client using HTTPS streaming over ntfy.sh.
 * Host publishes playback state (track, play/pause, seek, timestamp); guests receive events in real time
 * and automatically compensate for network latency to stay locked in time.
 */
class ListenTogetherClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS) // Streaming NDJSON connection
        .build(),
    private val publishClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val deviceId = UUID.randomUUID().toString().take(8)
    private val plainType = "text/plain; charset=utf-8".toMediaType()

    private val _state = MutableStateFlow(ListenTogetherState())
    val state: StateFlow<ListenTogetherState> = _state.asStateFlow()

    private var streamJob: Job? = null
    private var activeCall: Call? = null
    private var onGuestSyncCallback: ((IncomingSyncEvent) -> Unit)? = null
    private var onPeerJoinedCallback: (() -> Unit)? = null

    fun createRoom(
        hostName: String,
        onPeerJoined: () -> Unit
    ): String {
        leaveRoom()
        val code = generateRoomCode()
        onPeerJoinedCallback = onPeerJoined
        onGuestSyncCallback = null

        _state.value = ListenTogetherState(
            isActive = true,
            isHost = true,
            roomCode = code,
            hostName = hostName,
            peers = listOf("$hostName (Host)"),
            statusText = "Hosting room • Share code to sync"
        )

        startListening(code, isHost = true)
        publishJson(
            code,
            JSONObject().apply {
                put("type", "HOST_OPEN")
                put("senderId", deviceId)
                put("senderName", hostName)
                put("sentAtMs", System.currentTimeMillis())
            }
        )
        return code
    }

    fun joinRoom(
        rawCode: String,
        guestName: String,
        onSyncReceived: (IncomingSyncEvent) -> Unit
    ) {
        leaveRoom()
        val code = normalizeCode(rawCode)
        if (code.length < 4) return

        onGuestSyncCallback = onSyncReceived
        onPeerJoinedCallback = null

        _state.value = ListenTogetherState(
            isActive = true,
            isHost = false,
            roomCode = code,
            hostName = "Host",
            peers = listOf("$guestName (You)"),
            statusText = "Connecting to room $code..."
        )

        startListening(code, isHost = false)
        publishJson(
            code,
            JSONObject().apply {
                put("type", "JOIN")
                put("senderId", deviceId)
                put("senderName", guestName)
                put("sentAtMs", System.currentTimeMillis())
            }
        )
    }

    fun broadcastSync(track: Track, isPlaying: Boolean, positionSec: Int) {
        val st = _state.value
        if (!st.isActive || !st.isHost || st.roomCode.isBlank()) return
        if (track.mediaUri.isNullOrBlank() && track.youtubeVideoId.isNullOrBlank()) return

        _state.update {
            it.copy(
                syncedTrackTitle = track.title,
                statusText = if (isPlaying) "Broadcasting • ${track.title}" else "Paused • ${track.title}"
            )
        }

        publishJson(
            st.roomCode,
            JSONObject().apply {
                put("type", "SYNC")
                put("senderId", deviceId)
                put("senderName", st.hostName)
                put("title", track.title)
                put("artist", track.artist)
                put("album", track.album)
                put("durationSec", track.durationSec)
                put("youtubeVideoId", track.youtubeVideoId ?: "")
                put("artworkUrl", track.artwork.imageUri ?: "")
                put("isPlaying", isPlaying)
                put("positionSec", positionSec)
                put("sentAtMs", System.currentTimeMillis())
            }
        )
    }

    fun leaveRoom() {
        val prev = _state.value
        if (prev.isActive && prev.roomCode.isNotBlank()) {
            publishJson(
                prev.roomCode,
                JSONObject().apply {
                    put("type", "LEAVE")
                    put("senderId", deviceId)
                    put("senderName", prev.hostName)
                }
            )
        }
        activeCall?.cancel()
        activeCall = null
        streamJob?.cancel()
        streamJob = null
        onGuestSyncCallback = null
        onPeerJoinedCallback = null
        _state.value = ListenTogetherState()
    }

    private fun startListening(code: String, isHost: Boolean) {
        streamJob = scope.launch {
            val topic = "audra_lt_${code.lowercase()}"
            val url = "https://ntfy.sh/$topic/json?since=2m"

            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Audra/0.4.0 (Android Music Player)")
                .get()
                .build()

            runCatching {
                val call = httpClient.newCall(req)
                activeCall = call
                call.execute().use { resp ->
                    if (!resp.isSuccessful) {
                        _state.update { it.copy(statusText = "Connection error (HTTP ${resp.code})") }
                        return@use
                    }
                    _state.update {
                        it.copy(
                            statusText = if (isHost) "Hosting room • Live" else "Connected • Waiting for host"
                        )
                    }
                    val reader = BufferedReader(InputStreamReader(resp.body!!.byteStream()))
                    while (isActive) {
                        val line = reader.readLine() ?: break
                        if (line.isBlank()) continue
                        handleNtfyLine(line, isHost)
                    }
                }
            }.onFailure {
                if (isActive && _state.value.isActive) {
                    _state.update { it.copy(statusText = "Disconnected from room") }
                }
            }
        }
    }

    private fun handleNtfyLine(line: String, isHost: Boolean) {
        runCatching {
            val envelope = JSONObject(line)
            if (envelope.optString("event") != "message") return
            val rawMsg = envelope.optString("message")
            if (rawMsg.isBlank()) return
            val msg = JSONObject(rawMsg)
            val senderId = msg.optString("senderId")
            if (senderId == deviceId) return // Ignore our own echoes

            val senderName = msg.optString("senderName").ifBlank { "Listener" }
            when (msg.optString("type")) {
                "JOIN" -> {
                    _state.update { cur ->
                        cur.copy(peers = (cur.peers + senderName).distinct())
                    }
                    if (isHost) {
                        onPeerJoinedCallback?.invoke()
                    }
                }
                "LEAVE" -> {
                    _state.update { cur ->
                        cur.copy(peers = cur.peers.filterNot { it == senderName })
                    }
                }
                "SYNC" -> {
                    if (isHost) return
                    val isPlaying = msg.optBoolean("isPlaying", false)
                    val basePos = msg.optInt("positionSec", 0)
                    val sentAt = msg.optLong("sentAtMs", System.currentTimeMillis())
                    val elapsedSec = if (isPlaying) {
                        ((System.currentTimeMillis() - sentAt) / 1000L).toInt().coerceIn(0, 120)
                    } else 0
                    val durSec = msg.optInt("durationSec", 210)
                    val expectedPos = (basePos + elapsedSec).coerceIn(0, durSec.coerceAtLeast(1))
                    val title = msg.optString("title")

                    _state.update { cur ->
                        cur.copy(
                            hostName = senderName,
                            peers = (listOf("$senderName (Host)") + cur.peers).distinct(),
                            syncedTrackTitle = title,
                            statusText = if (isPlaying) "In sync with $senderName" else "Paused by $senderName"
                        )
                    }

                    onGuestSyncCallback?.invoke(
                        IncomingSyncEvent(
                            title = title,
                            artist = msg.optString("artist", "Unknown"),
                            album = msg.optString("album", "Listen Together"),
                            durationSec = durSec,
                            youtubeVideoId = msg.optString("youtubeVideoId").takeIf { it.isNotBlank() },
                            artworkUrl = msg.optString("artworkUrl").takeIf { it.isNotBlank() },
                            isPlaying = isPlaying,
                            expectedPositionSec = expectedPos
                        )
                    )
                }
            }
        }
    }

    private fun publishJson(code: String, payload: JSONObject) {
        scope.launch {
            runCatching {
                val topic = "audra_lt_${code.lowercase()}"
                val req = Request.Builder()
                    .url("https://ntfy.sh/$topic")
                    .header("User-Agent", "Audra/0.4.0 (Android Music Player)")
                    .post(payload.toString().toRequestBody(plainType))
                    .build()
                publishClient.newCall(req).execute().close()
            }
        }
    }

    private fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..6).map { chars[Random.nextInt(chars.length)] }.joinToString("")
    }

    private fun normalizeCode(raw: String): String {
        return raw.uppercase().replace(Regex("[^A-Z0-9]"), "").take(8)
    }
}
