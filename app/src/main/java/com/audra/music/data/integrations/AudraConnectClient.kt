package com.audra.music.data.integrations

import android.os.Build
import android.util.Base64
import android.util.Log
import com.audra.music.data.model.AudraConnectDevice
import com.audra.music.data.model.AudraConnectState
import com.audra.music.data.model.ConnectDeviceType
import com.audra.music.data.model.ConnectTransportMode
import com.audra.music.data.model.Track
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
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
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Collections
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class ConnectTrackWire(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationSec: Int,
    val youtubeVideoId: String?,
    val artworkUrl: String?
)

data class ConnectPlaylistWire(
    val id: String,
    val name: String,
    val description: String,
    val createdAtMs: Long,
    val tracks: List<ConnectTrackWire>
)

data class ConnectRemoteStateEvent(
    val activeDeviceId: String,
    val activeDeviceName: String,
    val track: ConnectTrackWire?,
    val isPlaying: Boolean,
    val positionMs: Long,
    val volume: Int,
    val shuffle: Boolean,
    val repeatMode: String,
    val queueLabel: String,
    val queue: List<ConnectTrackWire>,
    val sentAtMs: Long
)

data class ConnectTransferEvent(
    val fromDeviceId: String,
    val fromDeviceName: String,
    val targetDeviceId: String,
    val track: ConnectTrackWire?,
    val isPlaying: Boolean,
    val positionMs: Long,
    val shuffle: Boolean,
    val repeatMode: String,
    val queueLabel: String,
    val queue: List<ConnectTrackWire>,
    val sentAtMs: Long
)

data class ConnectRemoteCommandEvent(
    val fromDeviceId: String,
    val fromDeviceName: String,
    val action: String,
    val positionMs: Long = 0L,
    val volume: Int = -1,
    val shuffle: Boolean? = null,
    val repeatMode: String? = null,
    val track: ConnectTrackWire? = null,
    val queue: List<ConnectTrackWire> = emptyList(),
    val queueLabel: String? = null
)

interface AudraConnectListener {
    fun onRemoteStateUpdate(event: ConnectRemoteStateEvent)
    fun onTransferReceived(event: ConnectTransferEvent)
    fun onPullRequested(requesterDeviceId: String, requesterName: String)
    fun onRemoteCommand(cmd: ConnectRemoteCommandEvent)
    fun onFavoritesSynced(tracks: List<ConnectTrackWire>)
    fun onLikeDelta(track: ConnectTrackWire, isLiked: Boolean)
    fun onPlaylistSynced(playlist: ConnectPlaylistWire, replaceTracks: Boolean)
    fun onPlaylistDeleted(playlistId: String)
    fun onRecentsSynced(tracks: List<ConnectTrackWire>)
    fun onLibrarySyncRequested()
    fun onAccountLoginRequested(requesterDeviceId: String, requesterName: String)
    fun onLanHostDiscovered(host: String, port: Int)
    fun provideLocalPlaybackSnapshot(): LocalConnectSnapshot
}

data class LocalConnectSnapshot(
    val isActivePlayer: Boolean,
    val track: Track?,
    val isPlaying: Boolean,
    val positionMs: Long,
    val volume: Int,
    val shuffle: Boolean,
    val repeatMode: String,
    val queueLabel: String,
    val queue: List<Track>
)

/**
 * Audra Connect — Spotify Connect–style seamless device switching & live remote control
 * between Audra Android and Audra Desktop (Windows).
 *
 * Hybrid end-to-end AES-256-GCM encrypted transport (`audra_connect_v1`):
 *  1) Direct LAN TCP (`port 47922`) + UDP beacon discovery (`port 47921`) -> <20ms latency on same Wi-Fi
 *  2) HTTPS encrypted relay (`ntfy.sh`) -> automatic fallback when phone is on Mobile Data / away from home
 *  3) Compatible with Android's `cleartextTrafficPermitted="false"` security policy.
 */
class AudraConnectClient(
    private val streamHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build(),
    private val publishHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()
) {
    companion object {
        private const val TAG = "AudraConnect"
        private const val FRAME_PREFIX = "ac1:"
        private const val GCM_TAG_BITS = 128
        private const val GCM_IV_BYTES = 12
        const val DEFAULT_LAN_PORT = 47922
        const val DISCOVERY_UDP_PORT = 47921
        private const val HEARTBEAT_INTERVAL_MS = 10_000L
        private const val PEER_STALE_MS = 38_000L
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

    private val coroutineErrorHandler = CoroutineExceptionHandler { _, throwable ->
        Log.e(TAG, "AudraConnect background error: ${throwable.message}", throwable)
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + coroutineErrorHandler)
    private val secureRandom = SecureRandom()
    private val plainType = "text/plain; charset=utf-8".toMediaType()

    @Volatile
    var myDeviceId: String = "and_" + UUID.randomUUID().toString().take(8)
        private set

    val myDeviceName: String = buildString {
        val brand = Build.MANUFACTURER?.trim().orEmpty()
        val model = Build.MODEL?.trim().orEmpty()
        if (model.startsWith(brand, ignoreCase = true) && model.isNotBlank()) {
            append(model)
        } else {
            if (brand.isNotBlank()) append(brand.replaceFirstChar { it.uppercase() }).append(' ')
            append(model.ifBlank { "Android Phone" })
        }
    }.take(36)

    private val _state = MutableStateFlow(
        AudraConnectState(myDeviceId = myDeviceId, myDeviceName = myDeviceName)
    )
    val state: StateFlow<AudraConnectState> = _state.asStateFlow()

    private val peersById = ConcurrentHashMap<String, AudraConnectDevice>()
    private val pendingRelayChunks = ConcurrentHashMap<String, MutableMap<Int, String>>()
    private val seenMsgIds: MutableSet<String> = Collections.synchronizedSet(object : LinkedHashSet<String>() {
        override fun add(element: String): Boolean {
            if (size >= 250) {
                val it = iterator()
                if (it.hasNext()) {
                    it.next()
                    it.remove()
                }
            }
            return super.add(element)
        }
    })

    @Volatile
    private var listener: AudraConnectListener? = null
    @Volatile
    private var activePairCode: String = ""
    @Volatile
    private var targetLanHost: String? = null
    @Volatile
    private var targetLanPort: Int = DEFAULT_LAN_PORT
    @Volatile
    private var lanSocket: Socket? = null
    @Volatile
    private var lanWriter: BufferedWriter? = null
    private val lanWriteLock = Any()

    private var relayJob: Job? = null
    private var relayCall: Call? = null
    private var lanJob: Job? = null
    private var udpJob: Job? = null
    private var heartbeatJob: Job? = null

    fun setListener(l: AudraConnectListener?) {
        listener = l
    }

    fun setPersistentDeviceId(id: String) {
        if (id.isNotBlank()) {
            myDeviceId = id
            _state.update { it.copy(myDeviceId = id) }
        }
    }

    fun generatePairCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..8).map { chars[secureRandom.nextInt(chars.length)] }.joinToString("")
    }

    fun normalizePairCode(raw: String): String {
        val trimmed = raw.trim()
        // Support pasting full QR deep link `audra://connect?code=XXXX&host=192.168.1.5&port=47922`
        val codeFromUri = Regex("""[?&]code=([A-Za-z0-9-]+)""", RegexOption.IGNORE_CASE)
            .find(trimmed)?.groupValues?.getOrNull(1)
        val candidate = codeFromUri ?: trimmed
        return candidate.uppercase().replace(Regex("[^A-Z0-9]"), "").take(8)
    }

    fun extractLanHint(raw: String): Pair<String, Int>? {
        val host = Regex("""[?&]host=([0-9.]+)""", RegexOption.IGNORE_CASE)
            .find(raw.trim())?.groupValues?.getOrNull(1) ?: return null
        val port = Regex("""[?&]port=(\d+)""", RegexOption.IGNORE_CASE)
            .find(raw.trim())?.groupValues?.getOrNull(1)?.toIntOrNull() ?: DEFAULT_LAN_PORT
        return host to port
    }

    fun startPairing(
        rawCode: String,
        lanHostHint: String? = null,
        lanPortHint: Int = DEFAULT_LAN_PORT
    ): String? {
        val code = normalizePairCode(rawCode)
        if (code.length < 6) return null
        val parsedHint = extractLanHint(rawCode)
        val resolvedHost = parsedHint?.first ?: lanHostHint?.trim()?.takeIf { it.isNotBlank() }
        val resolvedPort = parsedHint?.second ?: lanPortHint

        stopConnections(clearPeers = true)
        activePairCode = code
        targetLanHost = resolvedHost
        targetLanPort = resolvedPort

        _state.value = AudraConnectState(
            isPaired = true,
            pairCode = code,
            myDeviceId = myDeviceId,
            myDeviceName = myDeviceName,
            transport = ConnectTransportMode.OFFLINE,
            statusText = "Connecting to Audra Connect..."
        )

        startRelayListener(code)
        startUdpDiscovery(code)
        if (!resolvedHost.isNullOrBlank()) {
            connectLanTcp(code, resolvedHost, resolvedPort)
        }
        startHeartbeatLoop(code)
        sendHello(code)
        return code
    }

    fun disconnectAndUnpair() {
        val code = activePairCode
        if (code.isNotBlank()) {
            sendEnvelope(
                code = code,
                type = "BYE",
                forceRelay = true,
                payload = JSONObject()
            )
        }
        stopConnections(clearPeers = true)
        activePairCode = ""
        targetLanHost = null
        _state.value = AudraConnectState(
            isPaired = false,
            pairCode = "",
            myDeviceId = myDeviceId,
            myDeviceName = myDeviceName,
            statusText = "Not paired with Audra PC"
        )
    }

    fun setLocalAsActiveDevice() {
        _state.update {
            it.copy(
                activeDeviceId = myDeviceId,
                activeDeviceName = myDeviceName
            )
        }
    }

    fun broadcastPlaybackState(snapshot: LocalConnectSnapshot, forceRelay: Boolean = false) {
        val code = activePairCode
        if (code.isBlank()) return
        if (snapshot.isActivePlayer) {
            _state.update {
                it.copy(activeDeviceId = myDeviceId, activeDeviceName = myDeviceName)
            }
        }
        val payload = JSONObject().apply {
            put("activeDeviceId", if (snapshot.isActivePlayer) myDeviceId else (_state.value.activeDeviceId ?: myDeviceId))
            put("activeDeviceName", if (snapshot.isActivePlayer) myDeviceName else (_state.value.activeDeviceName ?: myDeviceName))
            snapshot.track?.let { put("track", trackToJson(it)) }
            put("isPlaying", snapshot.isPlaying)
            put("positionMs", snapshot.positionMs.coerceAtLeast(0L))
            put("volume", snapshot.volume.coerceIn(0, 100))
            put("shuffle", snapshot.shuffle)
            put("repeatMode", snapshot.repeatMode)
            put("queueLabel", snapshot.queueLabel.take(80))
            put("queue", JSONArray().apply {
                snapshot.queue.take(35).forEach { put(trackToJson(it)) }
            })
        }
        sendEnvelope(code, "STATE_UPDATE", payload, forceRelay = forceRelay)
    }

    fun transferPlaybackTo(targetDeviceId: String, snapshot: LocalConnectSnapshot) {
        val code = activePairCode
        if (code.isBlank() || targetDeviceId.isBlank()) return
        val targetPeer = peersById[targetDeviceId]
        val payload = JSONObject().apply {
            put("targetDeviceId", targetDeviceId)
            snapshot.track?.let { put("track", trackToJson(it)) }
            put("isPlaying", snapshot.isPlaying)
            put("positionMs", snapshot.positionMs.coerceAtLeast(0L))
            put("shuffle", snapshot.shuffle)
            put("repeatMode", snapshot.repeatMode)
            put("queueLabel", snapshot.queueLabel.take(80))
            put("queue", JSONArray().apply {
                snapshot.queue.take(35).forEach { put(trackToJson(it)) }
            })
        }
        // Optimistically switch active device indicator to the target peer
        _state.update {
            it.copy(
                activeDeviceId = targetDeviceId,
                activeDeviceName = targetPeer?.name ?: "Audra PC",
                remoteIsPlaying = snapshot.isPlaying,
                remoteVolume = targetPeer?.volume ?: it.remoteVolume
            )
        }
        sendEnvelope(code, "TRANSFER_PLAYBACK", payload, forceRelay = true)
    }

    fun requestPullPlayback(fromDeviceId: String? = null) {
        val code = activePairCode
        if (code.isBlank()) return
        val payload = JSONObject().apply {
            put("targetDeviceId", myDeviceId)
            if (!fromDeviceId.isNullOrBlank()) put("fromDeviceId", fromDeviceId)
        }
        sendEnvelope(code, "PULL_REQUEST", payload, forceRelay = true)
    }

    fun sendRemoteCommand(
        targetDeviceId: String,
        action: String,
        positionMs: Long = 0L,
        volume: Int = -1,
        shuffle: Boolean? = null,
        repeatMode: String? = null,
        track: Track? = null,
        queue: List<Track> = emptyList(),
        queueLabel: String? = null
    ) {
        val code = activePairCode
        if (code.isBlank() || targetDeviceId.isBlank()) return
        val payload = JSONObject().apply {
            put("targetDeviceId", targetDeviceId)
            put("action", action)
            if (action == "SEEK") put("positionMs", positionMs.coerceAtLeast(0L))
            if (action == "SET_VOLUME" && volume in 0..100) put("volume", volume)
            shuffle?.let { put("shuffle", it) }
            repeatMode?.let { put("repeatMode", it) }
            track?.let { put("track", trackToJson(it)) }
            if (queue.isNotEmpty()) {
                put("queue", JSONArray().apply {
                    queue.take(35).forEach { put(trackToJson(it)) }
                })
            }
            if (!queueLabel.isNullOrBlank()) put("queueLabel", queueLabel.take(80))
        }
        if (action == "SET_VOLUME" && volume in 0..100) {
            _state.update { it.copy(remoteVolume = volume) }
        }
        val critical = action in setOf("PLAY_TRACK", "TOGGLE_PLAY", "PLAY", "PAUSE", "NEXT", "PREVIOUS")
        sendEnvelope(code, "REMOTE_CMD", payload, forceRelay = critical)
    }

    fun sendFavoritesSync(tracks: List<Track>) {
        val code = activePairCode
        if (code.isBlank() || tracks.isEmpty()) return
        val online = tracks.filter { !it.youtubeVideoId.isNullOrBlank() }.take(150)
        val chunkSize = if (isLanSocketHealthy()) 40 else 8
        scope.launch(Dispatchers.IO) {
            online.chunked(chunkSize).forEach { chunk ->
                val payload = JSONObject().apply {
                    put("tracks", JSONArray().apply { chunk.forEach { put(trackToJson(it)) } })
                }
                sendEnvelope(code, "LIBRARY_SYNC", payload, forceRelay = !isLanSocketHealthy())
                if (!isLanSocketHealthy()) delay(180L)
            }
        }
    }

    fun sendLikeDelta(track: Track, isLiked: Boolean) {
        val code = activePairCode
        if (code.isBlank() || track.youtubeVideoId.isNullOrBlank()) return
        val payload = JSONObject().apply {
            put("track", trackToJson(track))
            put("isLiked", isLiked)
        }
        sendEnvelope(code, "LIKE_DELTA", payload, forceRelay = true)
    }

    fun sendPlaylistUpsert(
        id: String,
        name: String,
        description: String,
        createdAtMs: Long,
        tracks: List<Track>
    ) {
        val code = activePairCode
        if (code.isBlank()) return
        val online = tracks.filter { !it.youtubeVideoId.isNullOrBlank() }.take(80)
        val chunkSize = if (isLanSocketHealthy()) 40 else 8
        scope.launch(Dispatchers.IO) {
            if (online.isEmpty()) {
                val payload = JSONObject().apply {
                    put("action", "UPSERT")
                    put("id", id)
                    put("name", name.take(80))
                    put("description", description.take(160))
                    put("createdAtMs", createdAtMs)
                    put("replaceTracks", true)
                    put("tracks", JSONArray())
                }
                sendEnvelope(code, "PLAYLIST_DELTA", payload, forceRelay = true)
                return@launch
            }
            online.chunked(chunkSize).forEachIndexed { idx, chunk ->
                val payload = JSONObject().apply {
                    put("action", "UPSERT")
                    put("id", id)
                    put("name", name.take(80))
                    put("description", description.take(160))
                    put("createdAtMs", createdAtMs)
                    put("replaceTracks", idx == 0)
                    put("tracks", JSONArray().apply { chunk.forEach { put(trackToJson(it)) } })
                }
                sendEnvelope(code, "PLAYLIST_DELTA", payload, forceRelay = true)
                if (!isLanSocketHealthy()) delay(180L)
            }
        }
    }

    fun sendPlaylistDelete(playlistId: String) {
        val code = activePairCode
        if (code.isBlank() || playlistId.isBlank()) return
        val payload = JSONObject().apply {
            put("action", "DELETE")
            put("playlistId", playlistId)
        }
        sendEnvelope(code, "PLAYLIST_DELTA", payload, forceRelay = true)
    }

    fun sendRecentTrack(track: Track) {
        val code = activePairCode
        if (code.isBlank() || track.youtubeVideoId.isNullOrBlank()) return
        val payload = JSONObject().apply {
            put("tracks", JSONArray().apply { put(trackToJson(track)) })
        }
        sendEnvelope(code, "RECENTS_SYNC", payload, forceRelay = !isLanSocketHealthy())
    }

    fun requestFullLibrarySync() {
        val code = activePairCode
        if (code.isBlank()) return
        sendEnvelope(code, "LIBRARY_SYNC_REQUEST", JSONObject(), forceRelay = true)
    }

    fun sendFullLibrarySync(
        likedTracks: List<Track>,
        playlists: List<com.audra.music.data.playlists.CustomPlaylistEntity>,
        recentTracks: List<Track>
    ) {
        val code = activePairCode
        if (code.isBlank()) return
        val lan = isLanSocketHealthy()
        val chunkSize = if (lan) 35 else 8
        scope.launch(Dispatchers.IO) {
            // 1) Liked songs (chunked for relay safety)
            likedTracks.filter { !it.youtubeVideoId.isNullOrBlank() }.take(150).chunked(chunkSize).forEach { chunk ->
                val payload = JSONObject().apply {
                    put("tracks", JSONArray().apply { chunk.forEach { put(trackToJson(it)) } })
                }
                sendEnvelope(code, "LIBRARY_SYNC", payload, forceRelay = !lan)
                if (!lan) delay(200L)
            }
            // 2) Custom playlists (non-destructive merge on peer)
            playlists.take(25).forEach { pl ->
                val online = pl.tracks.filter { !it.youtubeVideoId.isNullOrBlank() }.take(80)
                if (online.isEmpty()) {
                    val payload = JSONObject().apply {
                        put("action", "UPSERT")
                        put("id", pl.id)
                        put("name", pl.name.take(80))
                        put("description", pl.description.take(160))
                        put("createdAtMs", pl.createdAtMs)
                        put("replaceTracks", false)
                        put("tracks", JSONArray())
                    }
                    sendEnvelope(code, "PLAYLIST_DELTA", payload, forceRelay = !lan)
                    if (!lan) delay(160L)
                } else {
                    online.chunked(chunkSize).forEach { chunk ->
                        val payload = JSONObject().apply {
                            put("action", "UPSERT")
                            put("id", pl.id)
                            put("name", pl.name.take(80))
                            put("description", pl.description.take(160))
                            put("createdAtMs", pl.createdAtMs)
                            put("replaceTracks", false)
                            put("tracks", JSONArray().apply { chunk.forEach { put(trackToJson(it)) } })
                        }
                        sendEnvelope(code, "PLAYLIST_DELTA", payload, forceRelay = !lan)
                        if (!lan) delay(200L)
                    }
                }
            }
            // 3) Recent history tracks
            recentTracks.filter { !it.youtubeVideoId.isNullOrBlank() }.take(35).chunked(chunkSize).forEach { chunk ->
                val payload = JSONObject().apply {
                    put("tracks", JSONArray().apply { chunk.forEach { put(trackToJson(it)) } })
                }
                sendEnvelope(code, "RECENTS_SYNC", payload, forceRelay = !lan)
                if (!lan) delay(180L)
            }
        }
    }

    /**
     * Compacts YouTube auth cookies to only the essential SAPISIDHASH + session keys
     * so the AES-256-GCM encrypted frame fits smoothly over both LAN TCP and HTTPS relay.
     */
    private fun compactYouTubeAuthCookie(rawCookie: String): String {
        val allowedKeys = setOf(
            "SAPISID",
            "__Secure-3PAPISID",
            "__Secure-1PAPISID",
            "SID",
            "__Secure-3PSID",
            "__Secure-1PSID",
            "__Secure-1PSIDTS",
            "__Secure-3PSIDTS",
            "HSID",
            "SSID",
            "APISID",
            "LOGIN_INFO",
            "SIDCC",
            "__Secure-1PSIDCC",
            "__Secure-3PSIDCC",
            "VISITOR_INFO1_LIVE",
            "SOCS",
            "PREF"
        )
        val kept = linkedMapOf<String, String>()
        rawCookie.split(";").forEach { part ->
            val trimmed = part.trim()
            val eq = trimmed.indexOf('=')
            if (eq > 0) {
                val k = trimmed.substring(0, eq).trim()
                val v = trimmed.substring(eq + 1).trim()
                if (k in allowedKeys && v.isNotEmpty()) {
                    kept[k] = v
                }
            }
        }
        val hasSapisid = kept.containsKey("SAPISID") ||
            kept.containsKey("__Secure-3PAPISID") ||
            kept.containsKey("__Secure-1PAPISID")
        val hasSession = kept.containsKey("SID") ||
            kept.containsKey("__Secure-3PSID") ||
            kept.containsKey("__Secure-1PSID") ||
            kept.containsKey("LOGIN_INFO")
        if (!hasSapisid || !hasSession) return rawCookie.trim()
        return kept.entries.joinToString("; ") { "${it.key}=${it.value}" }
    }

    fun sendAccountSync(
        targetDeviceId: String?,
        ytCookie: String?,
        ytName: String?,
        ytEmail: String?,
        ytAvatarUrl: String?,
        spotifySpDc: String? = null,
        spotifyName: String? = null,
        spotifyAvatarUrl: String? = null
    ) {
        val code = activePairCode
        if (code.isBlank()) return
        val payload = JSONObject().apply {
            if (!targetDeviceId.isNullOrBlank()) put("targetDeviceId", targetDeviceId)
            if (!ytCookie.isNullOrBlank()) {
                put(
                    "youtube",
                    JSONObject().apply {
                        put("cookie", compactYouTubeAuthCookie(ytCookie))
                        put("name", (ytName ?: "YouTube Music").take(80))
                        put("email", (ytEmail ?: "").take(120))
                        if (!ytAvatarUrl.isNullOrBlank()) put("avatarUrl", ytAvatarUrl.take(400))
                    }
                )
            }
            if (!spotifySpDc.isNullOrBlank()) {
                put(
                    "spotify",
                    JSONObject().apply {
                        put("spDc", spotifySpDc.trim())
                        put("name", (spotifyName ?: "Spotify User").take(80))
                        if (!spotifyAvatarUrl.isNullOrBlank()) put("avatarUrl", spotifyAvatarUrl.take(400))
                    }
                )
            }
        }
        scope.launch {
            // Give a freshly scanned QR LAN TCP socket up to 1.2s to finish connecting
            // so ACCOUNT_SYNC lands instantaneously over LAN Wi-Fi as well as Cloud Relay.
            if (!targetLanHost.isNullOrBlank() && !isLanSocketHealthy()) {
                repeat(12) {
                    if (isLanSocketHealthy() || activePairCode != code) return@repeat
                    delay(100L)
                }
            }
            sendEnvelopeNow(code, "ACCOUNT_SYNC", payload, forceRelay = true)
        }
    }

    fun sendAccountLoginDenied(targetDeviceId: String?) {
        val code = activePairCode
        if (code.isBlank()) return
        val payload = JSONObject().apply {
            if (!targetDeviceId.isNullOrBlank()) put("targetDeviceId", targetDeviceId)
        }
        sendEnvelope(code, "ACCOUNT_LOGIN_DENIED", payload, forceRelay = true)
    }

    private fun sendHello(code: String) {
        val snap = runCatching { listener?.provideLocalPlaybackSnapshot() }.getOrNull()
        val payload = JSONObject().apply {
            put("isActivePlayer", snap?.isActivePlayer ?: false)
            put("volume", snap?.volume ?: 80)
            snap?.track?.let {
                put("nowPlayingTitle", it.title.take(120))
                put("nowPlayingArtist", it.artist.take(90))
            }
        }
        sendEnvelope(code, "HELLO", payload, forceRelay = true)
    }

    private fun startHeartbeatLoop(code: String) {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (isActive && activePairCode == code) {
                delay(HEARTBEAT_INTERVAL_MS)
                runCatching {
                    pruneStalePeers()
                    val snap = listener?.provideLocalPlaybackSnapshot()
                    val payload = JSONObject().apply {
                        put("isActivePlayer", snap?.isActivePlayer ?: false)
                        put("volume", snap?.volume ?: 80)
                        snap?.track?.let {
                            put("nowPlayingTitle", it.title.take(120))
                            put("nowPlayingArtist", it.artist.take(90))
                        }
                    }
                    // Heartbeats go via LAN when connected, or relay every 20s to stay discoverable anywhere
                    sendEnvelope(code, "HEARTBEAT", payload, forceRelay = !isLanSocketHealthy())
                }.onFailure { e ->
                    Log.w(TAG, "Heartbeat tick error: ${e.message}")
                }
            }
        }
    }

    private fun startUdpDiscovery(code: String) {
        udpJob?.cancel()
        val expectedFp = deriveLanFingerprint(code)
        udpJob = scope.launch {
            // 1) Actively send a broadcast discovery probe so Windows PC replies immediately
            launch {
                repeat(4) { attempt ->
                    if (!isActive || activePairCode != code || isLanSocketHealthy()) return@launch
                    runCatching {
                        DatagramSocket().use { sock ->
                            sock.broadcast = true
                            val probe = JSONObject().apply {
                                put("magic", "AUDRA_DISCOVER")
                                put("fp", expectedFp)
                                put("deviceId", myDeviceId)
                                put("name", myDeviceName)
                            }.toString().toByteArray(Charsets.UTF_8)
                            val packet = DatagramPacket(
                                probe,
                                probe.size,
                                InetAddress.getByName("255.255.255.255"),
                                DISCOVERY_UDP_PORT
                            )
                            sock.send(packet)
                        }
                    }
                    delay(if (attempt == 0) 1_500L else 5_000L)
                }
            }

            // 2) Listen for Windows PC UDP beacons
            var socket: DatagramSocket? = null
            runCatching {
                socket = DatagramSocket(null).apply {
                    reuseAddress = true
                    broadcast = true
                    soTimeout = 4_000
                    bind(InetSocketAddress(DISCOVERY_UDP_PORT))
                }
                val buf = ByteArray(1024)
                while (isActive && activePairCode == code) {
                    val packet = DatagramPacket(buf, buf.size)
                    try {
                        socket!!.receive(packet)
                        val text = String(packet.data, 0, packet.length, Charsets.UTF_8).trim()
                        val json = JSONObject(text)
                        if (json.optString("magic") == "AUDRA_CONNECT" &&
                            json.optString("fp") == expectedFp
                        ) {
                            val host = packet.address.hostAddress ?: continue
                            val port = json.optInt("port", DEFAULT_LAN_PORT)
                            if (host != targetLanHost || !isLanSocketHealthy()) {
                                targetLanHost = host
                                targetLanPort = port
                                listener?.onLanHostDiscovered(host, port)
                                connectLanTcp(code, host, port)
                            }
                        }
                    } catch (_: java.net.SocketTimeoutException) {
                        // Normal receive poll timeout
                    } catch (_: Throwable) {
                        delay(1_000L)
                    }
                }
            }.onFailure { e ->
                Log.d(TAG, "UDP discovery listener unavailable (using direct/relay): ${e.message}")
            }
            runCatching { socket?.close() }
        }
    }

    private fun connectLanTcp(code: String, host: String, port: Int) {
        if (lanJob?.isActive == true && isLanSocketHealthy() && targetLanHost == host) return
        lanJob?.cancel()
        lanJob = scope.launch {
            var backoffMs = 1_500L
            while (isActive && activePairCode == code && targetLanHost == host) {
                var sock: Socket? = null
                try {
                    sock = Socket()
                    sock.connect(InetSocketAddress(host, port), 3_500)
                    sock.tcpNoDelay = true
                    sock.keepAlive = true
                    val writer = BufferedWriter(OutputStreamWriter(sock.getOutputStream(), Charsets.UTF_8))
                    val reader = BufferedReader(InputStreamReader(sock.getInputStream(), Charsets.UTF_8))
                    synchronized(lanWriteLock) {
                        lanSocket = sock
                        lanWriter = writer
                    }
                    backoffMs = 1_500L
                    updateTransportState(lan = true)
                    sendHello(code)

                    while (isActive && activePairCode == code) {
                        val line = reader.readLine() ?: break
                        if (line.isBlank()) continue
                        handleEncryptedFrame(code, line.trim(), ConnectTransportMode.LAN_WIFI)
                    }
                } catch (e: Throwable) {
                    Log.d(TAG, "LAN TCP disconnected ($host:$port): ${e.message}")
                } finally {
                    synchronized(lanWriteLock) {
                        if (lanSocket === sock) {
                            lanSocket = null
                            lanWriter = null
                        }
                    }
                    runCatching { sock?.close() }
                    updateTransportState(lan = false)
                }
                delay(backoffMs)
                backoffMs = (backoffMs * 2).coerceAtMost(20_000L)
            }
        }
    }

    private fun startRelayListener(code: String) {
        relayJob?.cancel()
        relayJob = scope.launch {
            var backoffMs = 2_000L
            while (isActive && activePairCode == code) {
                val topic = deriveRelayTopic(code)
                val url = "https://ntfy.sh/$topic/json?since=30s"
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "AudraConnect/1.0 (Android)")
                    .get()
                    .build()
                runCatching {
                    val call = streamHttpClient.newCall(req)
                    relayCall = call
                    call.execute().use { resp ->
                        if (!resp.isSuccessful) {
                            updateTransportState(relay = false)
                            return@use
                        }
                        backoffMs = 2_000L
                        updateTransportState(relay = true)
                        val reader = BufferedReader(InputStreamReader(resp.body!!.byteStream(), Charsets.UTF_8))
                        while (isActive && activePairCode == code) {
                            val line = reader.readLine() ?: break
                            if (line.isBlank()) continue
                            val envelope = runCatching { JSONObject(line) }.getOrNull() ?: continue
                            if (envelope.optString("event") != "message") continue
                            val rawMsg = envelope.optString("message")
                            if (rawMsg.isNotBlank()) {
                                handleEncryptedFrame(code, rawMsg.trim(), ConnectTransportMode.RELAY)
                            }
                        }
                    }
                }.onFailure {
                    updateTransportState(relay = false)
                }
                delay(backoffMs)
                backoffMs = (backoffMs * 2).coerceAtMost(15_000L)
            }
        }
    }

    private fun isLanSocketHealthy(): Boolean {
        val s = lanSocket
        return s != null && s.isConnected && !s.isClosed
    }

    private fun sendEnvelope(
        code: String,
        type: String,
        payload: JSONObject,
        forceRelay: Boolean = false
    ) {
        scope.launch {
            sendEnvelopeNow(code, type, payload, forceRelay)
        }
    }

    private suspend fun sendEnvelopeNow(
        code: String,
        type: String,
        payload: JSONObject,
        forceRelay: Boolean = false
    ) {
        runCatching {
            val msgId = UUID.randomUUID().toString().replace("-", "").take(12)
            seenMsgIds.add(msgId)
            val full = JSONObject(payload.toString()).apply {
                put("v", 1)
                put("msgId", msgId)
                put("type", type)
                put("senderId", myDeviceId)
                put("senderName", myDeviceName)
                put("deviceType", "ANDROID")
                put("sentAtMs", System.currentTimeMillis())
            }
            val encrypted = encryptFrame(code, full.toString()) ?: return

            var sentViaLan = false
            if (isLanSocketHealthy()) {
                sentViaLan = runCatching {
                    synchronized(lanWriteLock) {
                        val w = lanWriter ?: return@runCatching false
                        w.write(encrypted)
                        w.write("\n")
                        w.flush()
                        true
                    }
                }.getOrDefault(false)
            }

            if (!sentViaLan || forceRelay) {
                val topic = deriveRelayTopic(code)
                val relayPayloads = if (encrypted.length > 2_600) {
                    val partId = UUID.randomUUID().toString().replace("-", "").take(8)
                    val slices = encrypted.chunked(2_200)
                    slices.mapIndexed { idx, slice -> "ac1p:$partId:${idx + 1}/${slices.size}:$slice" }
                } else {
                    listOf(encrypted)
                }
                for ((idx, bodyText) in relayPayloads.withIndex()) {
                    var delivered = false
                    for (attempt in 0 until 3) {
                        val statusCode = runCatching {
                            val req = Request.Builder()
                                .url("https://ntfy.sh/$topic")
                                .header("User-Agent", "AudraConnect/1.0 (Android)")
                                .post(bodyText.toRequestBody(plainType))
                                .build()
                            publishHttpClient.newCall(req).execute().use { it.code }
                        }.getOrDefault(0)
                        if (statusCode in 200..299) {
                            delivered = true
                            break
                        }
                        if (attempt < 2) {
                            delay(if (statusCode == 429) 700L * (attempt + 1) else 350L * (attempt + 1))
                        }
                    }
                    if (!delivered) {
                        Log.w(TAG, "Relay delivery failed for $type chunk ${idx + 1}/${relayPayloads.size}")
                    }
                    if (idx + 1 < relayPayloads.size) delay(150L)
                }
            }
        }.onFailure { e ->
            Log.w(TAG, "sendEnvelopeNow($type) error: ${e.message}")
        }
    }

    private fun reassembleFrameIfNeeded(rawFrame: String): String? {
        if (!rawFrame.startsWith("ac1p:")) return rawFrame
        // Format: ac1p:<partId>:<1-based-index>/<total>:<slice>
        val firstColon = rawFrame.indexOf(':', 5)
        if (firstColon <= 5) return null
        val secondColon = rawFrame.indexOf(':', firstColon + 1)
        if (secondColon <= firstColon + 1) return null
        val partId = rawFrame.substring(5, firstColon)
        val frac = rawFrame.substring(firstColon + 1, secondColon).split("/")
        if (frac.size != 2) return null
        val idx = frac[0].toIntOrNull() ?: return null
        val total = frac[1].toIntOrNull() ?: return null
        if (idx < 1 || total < 1 || total > 24 || idx > total) return null
        val slice = rawFrame.substring(secondColon + 1)
        val bucket = pendingRelayChunks.computeIfAbsent(partId) { ConcurrentHashMap() }
        bucket[idx] = slice
        if (bucket.size < total) return null
        pendingRelayChunks.remove(partId)
        val combined = buildString {
            for (i in 1..total) {
                append(bucket[i] ?: return null)
            }
        }
        return combined
    }

    private fun handleEncryptedFrame(
        code: String,
        frame: String,
        transport: ConnectTransportMode
    ) {
        runCatching {
            val assembled = reassembleFrameIfNeeded(frame) ?: return
            handleEncryptedFrameUnsafe(code, assembled, transport)
        }.onFailure { e ->
            Log.w(TAG, "Ignored malformed/failed frame: ${e.message}")
        }
    }

    private fun handleEncryptedFrameUnsafe(
        code: String,
        frame: String,
        transport: ConnectTransportMode
    ) {
        val plaintext = decryptFrame(code, frame) ?: return
        val msg = runCatching { JSONObject(plaintext) }.getOrNull() ?: return
        val senderId = msg.optString("senderId").trim()
        if (senderId.isBlank() || senderId == myDeviceId) return

        val msgId = msg.optString("msgId").trim()
        if (msgId.isNotBlank() && !seenMsgIds.add(msgId)) return

        val senderName = msg.optString("senderName", "Audra PC").trim().take(40).ifBlank { "Audra PC" }
        val devType = when (msg.optString("deviceType").uppercase()) {
            "ANDROID" -> ConnectDeviceType.ANDROID
            "WINDOWS" -> ConnectDeviceType.WINDOWS
            else -> ConnectDeviceType.DESKTOP
        }
        val lanHost = msg.optString("lanHost").trim().takeIf { it.isNotBlank() }
        val lanPort = msg.optInt("lanPort", DEFAULT_LAN_PORT)
        val now = System.currentTimeMillis()

        if (!lanHost.isNullOrBlank() && transport == ConnectTransportMode.RELAY && !isLanSocketHealthy()) {
            targetLanHost = lanHost
            targetLanPort = lanPort
            listener?.onLanHostDiscovered(lanHost, lanPort)
            connectLanTcp(code, lanHost, lanPort)
        }

        val type = msg.optString("type")
        if (type == "BYE") {
            peersById.remove(senderId)
            publishPeersState()
            return
        }

        val prevPeer = peersById[senderId]
        val peer = AudraConnectDevice(
            deviceId = senderId,
            name = senderName,
            type = devType,
            isActivePlayer = msg.optBoolean("isActivePlayer", prevPeer?.isActivePlayer ?: false),
            transport = if (transport == ConnectTransportMode.LAN_WIFI || prevPeer?.transport == ConnectTransportMode.LAN_WIFI && isLanSocketHealthy()) {
                ConnectTransportMode.LAN_WIFI
            } else transport,
            lanHost = lanHost ?: prevPeer?.lanHost,
            lanPort = lanPort,
            volume = msg.optInt("volume", prevPeer?.volume ?: 80).coerceIn(0, 100),
            nowPlayingTitle = msg.optString("nowPlayingTitle").takeIf { it.isNotBlank() }
                ?: msg.optJSONObject("track")?.optString("title")?.takeIf { it.isNotBlank() }
                ?: prevPeer?.nowPlayingTitle,
            nowPlayingArtist = msg.optString("nowPlayingArtist").takeIf { it.isNotBlank() }
                ?: msg.optJSONObject("track")?.optString("artist")?.takeIf { it.isNotBlank() }
                ?: prevPeer?.nowPlayingArtist,
            lastSeenMs = now
        )
        peersById[senderId] = peer
        publishPeersState()

        when (type) {
            "HELLO" -> {
                // Reply with our presence & current state so the peer sees us immediately
                val snap = listener?.provideLocalPlaybackSnapshot()
                if (snap != null) {
                    val reply = JSONObject().apply {
                        put("isActivePlayer", snap.isActivePlayer)
                        put("volume", snap.volume)
                        snap.track?.let {
                            put("nowPlayingTitle", it.title.take(120))
                            put("nowPlayingArtist", it.artist.take(90))
                        }
                    }
                    sendEnvelope(code, "HEARTBEAT", reply, forceRelay = !isLanSocketHealthy())
                    if (snap.isActivePlayer && snap.track != null) {
                        broadcastPlaybackState(snap, forceRelay = true)
                    }
                }
                // Auto-converge full library (Likes + Playlists + Recents) when peer comes online
                listener?.onLibrarySyncRequested()
                requestFullLibrarySync()
            }
            "STATE_UPDATE" -> {
                val activeId = msg.optString("activeDeviceId").ifBlank { senderId }
                val activeName = msg.optString("activeDeviceName").ifBlank { senderName }
                val track = parseTrackWire(msg.optJSONObject("track"))
                val isPlaying = msg.optBoolean("isPlaying", false)
                val positionMs = msg.optLong("positionMs", 0L).coerceAtLeast(0L)
                val vol = msg.optInt("volume", peer.volume).coerceIn(0, 100)
                val sentAt = msg.optLong("sentAtMs", now)
                peersById[senderId] = peer.copy(
                    isActivePlayer = activeId == senderId,
                    volume = vol,
                    nowPlayingTitle = track?.title ?: peer.nowPlayingTitle,
                    nowPlayingArtist = track?.artist ?: peer.nowPlayingArtist
                )
                _state.update { cur ->
                    cur.copy(
                        devices = peersById.values.sortedByDescending { it.lastSeenMs },
                        activeDeviceId = activeId,
                        activeDeviceName = activeName,
                        remoteIsPlaying = if (activeId != myDeviceId) isPlaying else cur.remoteIsPlaying,
                        remoteVolume = if (activeId != myDeviceId) vol else cur.remoteVolume
                    )
                }
                if (activeId != myDeviceId) {
                    listener?.onRemoteStateUpdate(
                        ConnectRemoteStateEvent(
                            activeDeviceId = activeId,
                            activeDeviceName = activeName,
                            track = track,
                            isPlaying = isPlaying,
                            positionMs = positionMs,
                            volume = vol,
                            shuffle = msg.optBoolean("shuffle", false),
                            repeatMode = msg.optString("repeatMode", "OFF"),
                            queueLabel = msg.optString("queueLabel", "Audra Connect"),
                            queue = parseTrackWireArray(msg.optJSONArray("queue")),
                            sentAtMs = sentAt
                        )
                    )
                }
            }
            "TRANSFER_PLAYBACK" -> {
                val targetId = msg.optString("targetDeviceId").trim()
                val transfer = ConnectTransferEvent(
                    fromDeviceId = senderId,
                    fromDeviceName = senderName,
                    targetDeviceId = targetId,
                    track = parseTrackWire(msg.optJSONObject("track")),
                    isPlaying = msg.optBoolean("isPlaying", true),
                    positionMs = msg.optLong("positionMs", 0L).coerceAtLeast(0L),
                    shuffle = msg.optBoolean("shuffle", false),
                    repeatMode = msg.optString("repeatMode", "OFF"),
                    queueLabel = msg.optString("queueLabel", "Audra Connect"),
                    queue = parseTrackWireArray(msg.optJSONArray("queue")),
                    sentAtMs = msg.optLong("sentAtMs", now)
                )
                if (targetId == myDeviceId) {
                    _state.update {
                        it.copy(activeDeviceId = myDeviceId, activeDeviceName = myDeviceName)
                    }
                } else if (targetId.isNotBlank()) {
                    _state.update {
                        it.copy(
                            activeDeviceId = targetId,
                            activeDeviceName = peersById[targetId]?.name ?: senderName,
                            remoteIsPlaying = transfer.isPlaying
                        )
                    }
                }
                listener?.onTransferReceived(transfer)
            }
            "PULL_REQUEST" -> {
                val requesterId = msg.optString("targetDeviceId").ifBlank { senderId }
                listener?.onPullRequested(requesterId, senderName)
            }
            "REMOTE_CMD" -> {
                val targetId = msg.optString("targetDeviceId").trim()
                if (targetId.isNotBlank() && targetId != myDeviceId) return
                val action = msg.optString("action").trim()
                if (action.isBlank()) return
                listener?.onRemoteCommand(
                    ConnectRemoteCommandEvent(
                        fromDeviceId = senderId,
                        fromDeviceName = senderName,
                        action = action,
                        positionMs = msg.optLong("positionMs", 0L),
                        volume = msg.optInt("volume", -1),
                        shuffle = if (msg.has("shuffle")) msg.optBoolean("shuffle") else null,
                        repeatMode = msg.optString("repeatMode").takeIf { it.isNotBlank() },
                        track = parseTrackWire(msg.optJSONObject("track")),
                        queue = parseTrackWireArray(msg.optJSONArray("queue")),
                        queueLabel = msg.optString("queueLabel").takeIf { it.isNotBlank() }
                    )
                )
            }
            "LIBRARY_SYNC" -> {
                val tracks = parseTrackWireArray(msg.optJSONArray("tracks"))
                if (tracks.isNotEmpty()) {
                    listener?.onFavoritesSynced(tracks)
                }
            }
            "LIKE_DELTA" -> {
                val track = parseTrackWire(msg.optJSONObject("track"))
                if (track != null) {
                    listener?.onLikeDelta(track, msg.optBoolean("isLiked", true))
                }
            }
            "PLAYLIST_DELTA" -> {
                val action = msg.optString("action").uppercase()
                if (action == "DELETE") {
                    val pid = msg.optString("playlistId").trim()
                    if (pid.isNotBlank()) listener?.onPlaylistDeleted(pid)
                } else {
                    val pid = msg.optString("id").trim()
                    val name = msg.optString("name").trim()
                    if (pid.isNotBlank() && name.isNotBlank()) {
                        listener?.onPlaylistSynced(
                            playlist = ConnectPlaylistWire(
                                id = pid,
                                name = name,
                                description = msg.optString("description", ""),
                                createdAtMs = msg.optLong("createdAtMs", System.currentTimeMillis()),
                                tracks = parseTrackWireArray(msg.optJSONArray("tracks"))
                            ),
                            replaceTracks = msg.optBoolean("replaceTracks", false)
                        )
                    }
                }
            }
            "RECENTS_SYNC" -> {
                val tracks = parseTrackWireArray(msg.optJSONArray("tracks"))
                if (tracks.isNotEmpty()) {
                    listener?.onRecentsSynced(tracks)
                }
            }
            "LIBRARY_SYNC_REQUEST" -> {
                listener?.onLibrarySyncRequested()
            }
            "ACCOUNT_LOGIN_REQUEST" -> {
                val reqId = msg.optString("requesterDeviceId").ifBlank { senderId }
                val reqName = msg.optString("requesterName").ifBlank { senderName }
                listener?.onAccountLoginRequested(reqId, reqName)
            }
        }
    }

    private fun pruneStalePeers() {
        val cutoff = System.currentTimeMillis() - PEER_STALE_MS
        var removed = false
        val it = peersById.entries.iterator()
        while (it.hasNext()) {
            val entry = it.next()
            if (entry.value.lastSeenMs < cutoff) {
                it.remove()
                removed = true
            }
        }
        if (removed) publishPeersState()
    }

    private fun updateTransportState(lan: Boolean? = null, relay: Boolean? = null) {
        _state.update { cur ->
            val nextLan = lan ?: cur.lanConnected
            val nextRelay = relay ?: cur.relayConnected
            val mode = when {
                nextLan -> ConnectTransportMode.LAN_WIFI
                nextRelay -> ConnectTransportMode.RELAY
                else -> ConnectTransportMode.OFFLINE
            }
            val peerCount = peersById.size
            val status = when {
                !cur.isPaired -> "Not paired with Audra PC"
                nextLan && peerCount > 0 -> "Connected over Local Wi-Fi ($peerCount device${if (peerCount == 1) "" else "s"})"
                nextLan -> "Local Wi-Fi direct link ready"
                nextRelay && peerCount > 0 -> "Connected via Cloud Relay ($peerCount device${if (peerCount == 1) "" else "s"})"
                nextRelay -> "Listening for paired PC..."
                else -> "Reconnecting..."
            }
            cur.copy(
                lanConnected = nextLan,
                relayConnected = nextRelay,
                transport = mode,
                statusText = status
            )
        }
    }

    private fun publishPeersState() {
        val list = peersById.values.sortedByDescending { it.lastSeenMs }
        _state.update { cur ->
            val mode = when {
                cur.lanConnected -> ConnectTransportMode.LAN_WIFI
                cur.relayConnected -> ConnectTransportMode.RELAY
                else -> ConnectTransportMode.OFFLINE
            }
            val status = when {
                !cur.isPaired -> "Not paired with Audra PC"
                list.isNotEmpty() -> "Connected via ${mode.label} • ${list.first().name}"
                cur.lanConnected -> "Local Wi-Fi ready • Waiting for PC"
                cur.relayConnected -> "Ready • Open Audra PC with code ${cur.formattedPairCode}"
                else -> "Connecting..."
            }
            cur.copy(devices = list, statusText = status)
        }
    }

    private fun stopConnections(clearPeers: Boolean) {
        heartbeatJob?.cancel()
        heartbeatJob = null
        udpJob?.cancel()
        udpJob = null
        lanJob?.cancel()
        lanJob = null
        relayCall?.cancel()
        relayCall = null
        relayJob?.cancel()
        relayJob = null
        synchronized(lanWriteLock) {
            runCatching { lanSocket?.close() }
            lanSocket = null
            lanWriter = null
        }
        if (clearPeers) {
            peersById.clear()
        }
    }

    private fun trackToJson(track: Track): JSONObject = JSONObject().apply {
        put("id", track.id.take(80))
        put("title", track.title.take(140))
        put("artist", track.artist.take(100))
        put("album", track.album.take(100))
        put("durationSec", track.durationSec.coerceIn(0, 36_000))
        put("youtubeVideoId", track.youtubeVideoId?.takeIf { VIDEO_ID_REGEX.matches(it) } ?: "")
        put("artworkUrl", sanitizeArtworkUrl(track.artwork.imageUri) ?: "")
    }

    private fun parseTrackWire(obj: JSONObject?): ConnectTrackWire? {
        if (obj == null) return null
        val title = obj.optString("title").trim().take(140)
        if (title.isBlank()) return null
        val vid = obj.optString("youtubeVideoId").trim().takeIf { VIDEO_ID_REGEX.matches(it) }
        val id = obj.optString("id").trim().ifBlank {
            if (vid != null) "yt_$vid" else "cn_${title.hashCode()}"
        }
        return ConnectTrackWire(
            id = id,
            title = title,
            artist = obj.optString("artist", "Unknown Artist").trim().take(100),
            album = obj.optString("album", "Audra Connect").trim().take(100),
            durationSec = obj.optInt("durationSec", 210).coerceIn(0, 36_000),
            youtubeVideoId = vid,
            artworkUrl = sanitizeArtworkUrl(obj.optString("artworkUrl"))
        )
    }

    private fun parseTrackWireArray(arr: JSONArray?): List<ConnectTrackWire> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length().coerceAtMost(50)) {
                parseTrackWire(arr.optJSONObject(i))?.let { add(it) }
            }
        }
    }

    private fun sanitizeArtworkUrl(raw: String?): String? {
        val clean = raw?.trim().orEmpty()
        if (clean.isBlank()) return null
        val url = clean.toHttpUrlOrNull() ?: return null
        if (url.scheme != "https") return null
        return if (url.host.lowercase() in ALLOWED_ARTWORK_HOSTS) url.toString() else null
    }

    private fun deriveRelayTopic(code: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("audra-connect-topic-v1:$code".toByteArray(Charsets.UTF_8))
        return "audra_cn_" + digest.take(12).joinToString("") { "%02x".format(it) }
    }

    private fun deriveLanFingerprint(code: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("audra-connect-lan-v1:$code".toByteArray(Charsets.UTF_8))
        return digest.take(8).joinToString("") { "%02x".format(it) }
    }

    private fun deriveAesKey(code: String): SecretKeySpec {
        val keyBytes = MessageDigest.getInstance("SHA-256")
            .digest("audra-connect-key-v1:$code".toByteArray(Charsets.UTF_8))
        return SecretKeySpec(keyBytes, "AES")
    }

    private fun encryptFrame(code: String, plaintext: String): String? {
        return runCatching {
            val iv = ByteArray(GCM_IV_BYTES).also { secureRandom.nextBytes(it) }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, deriveAesKey(code), GCMParameterSpec(GCM_TAG_BITS, iv))
            val encrypted = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(iv.size + encrypted.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(encrypted, 0, combined, iv.size, encrypted.size)
            FRAME_PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP)
        }.getOrNull()
    }

    private fun decryptFrame(code: String, frame: String): String? {
        if (!frame.startsWith(FRAME_PREFIX)) return null
        return runCatching {
            val raw = Base64.decode(frame.removePrefix(FRAME_PREFIX), Base64.NO_WRAP)
            if (raw.size <= GCM_IV_BYTES + 16) return null
            val iv = raw.copyOfRange(0, GCM_IV_BYTES)
            val cipherBytes = raw.copyOfRange(GCM_IV_BYTES, raw.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, deriveAesKey(code), GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        }.getOrNull()
    }
}
