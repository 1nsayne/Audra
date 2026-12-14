package com.audra.music.data.integrations

import android.util.Base64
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
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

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
 * Real-time cross-device "Listen Together" session client over HTTPS streaming (`ntfy.sh`).
 * Room codes use cryptographic randomness (8 chars) and all room payloads are authenticated
 * and encrypted end-to-end with AES-256-GCM derived from the shared room code.
 */
class ListenTogetherClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build(),
    private val publishClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()
) {
    companion object {
        private const val CRYPTO_PREFIX = "lt_v1:"
        private const val GCM_TAG_BITS = 128
        private const val GCM_IV_BYTES = 12
        private val VIDEO_ID_REGEX = Regex("^[A-Za-z0-9_-]{11}$")
        private val ALLOWED_ARTWORK_HOSTS = setOf(
            "i.ytimg.com",
            "img.youtube.com",
            "lh3.googleusercontent.com",
            "yt3.googleusercontent.com",
            "yt3.ggpht.com",
            "i.scdn.co",
            "charts-images.scdn.co",
            "mosaic.scdn.co"
        )
    }

    private val secureRandom = SecureRandom()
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
        val safeHost = hostName.trim().take(40).ifBlank { "Host" }
        onPeerJoinedCallback = onPeerJoined
        onGuestSyncCallback = null

        _state.value = ListenTogetherState(
            isActive = true,
            isHost = true,
            roomCode = code,
            hostName = safeHost,
            peers = listOf("$safeHost (Host)"),
            statusText = "Hosting encrypted room • Share code to sync"
        )

        startListening(code, isHost = true)
        publishJson(
            code,
            JSONObject().apply {
                put("type", "HOST_OPEN")
                put("senderId", deviceId)
                put("senderName", safeHost)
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
        if (code.length < 6) return
        val safeGuest = guestName.trim().take(40).ifBlank { "Listener" }

        onGuestSyncCallback = onSyncReceived
        onPeerJoinedCallback = null

        _state.value = ListenTogetherState(
            isActive = true,
            isHost = false,
            roomCode = code,
            hostName = "Host",
            peers = listOf("$safeGuest (You)"),
            statusText = "Connecting to room $code..."
        )

        startListening(code, isHost = false)
        publishJson(
            code,
            JSONObject().apply {
                put("type", "JOIN")
                put("senderId", deviceId)
                put("senderName", safeGuest)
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

        val safeArt = sanitizeArtworkUrl(track.artwork.imageUri) ?: ""
        publishJson(
            st.roomCode,
            JSONObject().apply {
                put("type", "SYNC")
                put("senderId", deviceId)
                put("senderName", st.hostName)
                put("title", track.title.take(140))
                put("artist", track.artist.take(100))
                put("album", track.album.take(100))
                put("durationSec", track.durationSec.coerceIn(1, 36000))
                put("youtubeVideoId", track.youtubeVideoId?.takeIf { VIDEO_ID_REGEX.matches(it) } ?: "")
                put("artworkUrl", safeArt)
                put("isPlaying", isPlaying)
                put("positionSec", positionSec.coerceAtLeast(0))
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
            val topic = deriveTopicName(code)
            val url = "https://ntfy.sh/$topic/json?since=2m"

            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Audra/1.0 (Android Music Player)")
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
                        handleNtfyLine(code, line, isHost)
                    }
                }
            }.onFailure {
                if (isActive && _state.value.isActive) {
                    _state.update { it.copy(statusText = "Disconnected from room") }
                }
            }
        }
    }

    private fun handleNtfyLine(roomCode: String, line: String, isHost: Boolean) {
        runCatching {
            val envelope = JSONObject(line)
            if (envelope.optString("event") != "message") return
            val rawMsg = envelope.optString("message")
            if (rawMsg.isBlank()) return

            // Require authenticated AES-256-GCM room payload; discard any spoofed or plaintext frames
            val decryptedJson = decryptRoomPayload(roomCode, rawMsg) ?: return
            val msg = JSONObject(decryptedJson)
            val senderId = msg.optString("senderId")
            if (senderId == deviceId) return

            val senderName = msg.optString("senderName").trim().take(40).ifBlank { "Listener" }
            when (msg.optString("type")) {
                "JOIN" -> {
                    _state.update { cur ->
                        cur.copy(peers = (cur.peers + senderName).distinct().take(24))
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
                    val basePos = msg.optInt("positionSec", 0).coerceAtLeast(0)
                    val sentAt = msg.optLong("sentAtMs", System.currentTimeMillis())
                    val elapsedSec = if (isPlaying) {
                        ((System.currentTimeMillis() - sentAt) / 1000L).toInt().coerceIn(0, 120)
                    } else 0
                    val durSec = msg.optInt("durationSec", 210).coerceIn(1, 36000)
                    val expectedPos = (basePos + elapsedSec).coerceIn(0, durSec)
                    val title = msg.optString("title").trim().take(140)
                    if (title.isBlank()) return

                    val safeVideoId = msg.optString("youtubeVideoId")
                        .trim()
                        .takeIf { VIDEO_ID_REGEX.matches(it) }
                    val safeArtwork = sanitizeArtworkUrl(msg.optString("artworkUrl"))

                    _state.update { cur ->
                        cur.copy(
                            hostName = senderName,
                            peers = (listOf("$senderName (Host)") + cur.peers).distinct().take(24),
                            syncedTrackTitle = title,
                            statusText = if (isPlaying) "In sync with $senderName" else "Paused by $senderName"
                        )
                    }

                    onGuestSyncCallback?.invoke(
                        IncomingSyncEvent(
                            title = title,
                            artist = msg.optString("artist", "Unknown").trim().take(100),
                            album = msg.optString("album", "Listen Together").trim().take(100),
                            durationSec = durSec,
                            youtubeVideoId = safeVideoId,
                            artworkUrl = safeArtwork,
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
                val encrypted = encryptRoomPayload(code, payload.toString()) ?: return@runCatching
                val topic = deriveTopicName(code)
                val req = Request.Builder()
                    .url("https://ntfy.sh/$topic")
                    .header("User-Agent", "Audra/1.0 (Android Music Player)")
                    .post(encrypted.toRequestBody(plainType))
                    .build()
                publishClient.newCall(req).execute().close()
            }
        }
    }

    private fun deriveTopicName(code: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("audra-lt-topic:$code".toByteArray(Charsets.UTF_8))
        val hex = digest.take(12).joinToString("") { "%02x".format(it) }
        return "audra_lt_$hex"
    }

    private fun deriveRoomKey(code: String): SecretKeySpec {
        val keyBytes = MessageDigest.getInstance("SHA-256")
            .digest("audra-lt-key-v1:$code".toByteArray(Charsets.UTF_8))
        return SecretKeySpec(keyBytes, "AES")
    }

    private fun encryptRoomPayload(code: String, plaintext: String): String? {
        return runCatching {
            val iv = ByteArray(GCM_IV_BYTES).also { secureRandom.nextBytes(it) }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, deriveRoomKey(code), GCMParameterSpec(GCM_TAG_BITS, iv))
            val encrypted = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(iv.size + encrypted.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(encrypted, 0, combined, iv.size, encrypted.size)
            CRYPTO_PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP)
        }.getOrNull()
    }

    private fun decryptRoomPayload(code: String, encoded: String): String? {
        if (!encoded.startsWith(CRYPTO_PREFIX)) return null
        return runCatching {
            val raw = Base64.decode(encoded.removePrefix(CRYPTO_PREFIX), Base64.NO_WRAP)
            if (raw.size <= GCM_IV_BYTES) return null
            val iv = raw.copyOfRange(0, GCM_IV_BYTES)
            val ciphertext = raw.copyOfRange(GCM_IV_BYTES, raw.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, deriveRoomKey(code), GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        }.getOrNull()
    }

    private fun sanitizeArtworkUrl(raw: String?): String? {
        val clean = raw?.trim().orEmpty()
        if (clean.isBlank()) return null
        val url = clean.toHttpUrlOrNull() ?: return null
        if (url.scheme != "https") return null
        val host = url.host.lowercase()
        return if (host in ALLOWED_ARTWORK_HOSTS) url.toString() else null
    }

    private fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..8).map { chars[secureRandom.nextInt(chars.length)] }.joinToString("")
    }

    private fun normalizeCode(raw: String): String {
        return raw.uppercase().replace(Regex("[^A-Z0-9]"), "").take(12)
    }
}
