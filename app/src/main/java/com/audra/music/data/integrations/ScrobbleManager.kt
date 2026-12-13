package com.audra.music.data.integrations

import android.content.Context
import com.audra.music.data.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class PendingScrobble(
    val id: String,
    val artist: String,
    val title: String,
    val album: String,
    val durationSec: Int,
    val timestampSec: Long,
    val sendToLastFm: Boolean,
    val sendToListenBrainz: Boolean
)

data class ScrobbleCredentials(
    val lastFmEnabled: Boolean = false,
    val lastFmSessionKey: String? = null,
    val lastFmApiKey: String? = null,
    val lastFmApiSecret: String? = null,
    val listenBrainzEnabled: Boolean = false,
    val listenBrainzToken: String? = null
) {
    val lastFmReady: Boolean
        get() = lastFmEnabled && !lastFmSessionKey.isNullOrBlank() && !lastFmApiKey.isNullOrBlank() && !lastFmApiSecret.isNullOrBlank()

    val listenBrainzReady: Boolean
        get() = listenBrainzEnabled && !listenBrainzToken.isNullOrBlank()

    val anyReady: Boolean
        get() = lastFmReady || listenBrainzReady
}

class ScrobbleManager(
    context: Context,
    val lastFmClient: LastFmClient = LastFmClient(),
    val listenBrainzClient: ListenBrainzClient = ListenBrainzClient()
) {
    private val queueFile = File(context.filesDir, "scrobble_queue.json")
    private val _pendingCount = MutableStateFlow(0)
    val pendingCount: StateFlow<Int> = _pendingCount.asStateFlow()

    @Volatile
    private var credentials = ScrobbleCredentials()

    private var activeTrackId: String? = null
    private var activeStartTimestampSec: Long = 0L
    private var activeScrobbled: Boolean = false
    private val queue = mutableListOf<PendingScrobble>()

    fun updateCredentials(newCreds: ScrobbleCredentials) {
        credentials = newCreds
    }

    suspend fun loadQueue() = withContext(Dispatchers.IO) {
        if (!queueFile.exists()) {
            _pendingCount.value = 0
            return@withContext
        }
        runCatching {
            val arr = JSONArray(queueFile.readText())
            queue.clear()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                queue.add(
                    PendingScrobble(
                        id = o.optString("id"),
                        artist = o.optString("artist"),
                        title = o.optString("title"),
                        album = o.optString("album"),
                        durationSec = o.optInt("durationSec", 0),
                        timestampSec = o.optLong("timestampSec", 0L),
                        sendToLastFm = o.optBoolean("sendToLastFm", false),
                        sendToListenBrainz = o.optBoolean("sendToListenBrainz", false)
                    )
                )
            }
            _pendingCount.value = queue.size
        }
    }

    suspend fun onTrackStarted(track: Track) {
        if (track.mediaUri.isNullOrBlank() && track.youtubeVideoId.isNullOrBlank()) return
        activeTrackId = track.id
        activeStartTimestampSec = System.currentTimeMillis() / 1000L
        activeScrobbled = false

        val creds = credentials
        if (!creds.anyReady) return

        if (creds.lastFmReady) {
            lastFmClient.updateNowPlaying(
                artist = track.artist,
                track = track.title,
                album = track.album,
                durationSec = track.durationSec,
                apiKey = creds.lastFmApiKey!!,
                apiSecret = creds.lastFmApiSecret!!,
                sessionKey = creds.lastFmSessionKey!!
            )
        }
        if (creds.listenBrainzReady) {
            listenBrainzClient.submitPlayingNow(
                token = creds.listenBrainzToken!!,
                artist = track.artist,
                track = track.title,
                album = track.album,
                durationSec = track.durationSec
            )
        }

        // Opportunistically flush any offline-queued scrobbles
        if (queue.isNotEmpty()) {
            flushQueue()
        }
    }

    suspend fun onPlaybackProgress(track: Track, positionSec: Int) {
        val creds = credentials
        if (!creds.anyReady) return
        if (track.id != activeTrackId || activeScrobbled) return
        if (track.durationSec < 30) return

        // Official Last.fm / ListenBrainz threshold: 50% of duration or 240s, whichever comes first
        val thresholdSec = minOf(track.durationSec / 2, 240).coerceAtLeast(20)
        if (positionSec < thresholdSec) return

        activeScrobbled = true
        val item = PendingScrobble(
            id = "${track.id}_$activeStartTimestampSec",
            artist = track.artist,
            title = track.title,
            album = track.album,
            durationSec = track.durationSec,
            timestampSec = activeStartTimestampSec,
            sendToLastFm = creds.lastFmReady,
            sendToListenBrainz = creds.listenBrainzReady
        )
        submitOrQueue(item)
    }

    private suspend fun submitOrQueue(item: PendingScrobble) = withContext(Dispatchers.IO) {
        val creds = credentials
        var remainLastFm = item.sendToLastFm
        var remainLb = item.sendToListenBrainz

        if (remainLastFm && creds.lastFmReady) {
            val ok = lastFmClient.scrobble(
                artist = item.artist,
                track = item.title,
                album = item.album,
                durationSec = item.durationSec,
                timestampSec = item.timestampSec,
                apiKey = creds.lastFmApiKey!!,
                apiSecret = creds.lastFmApiSecret!!,
                sessionKey = creds.lastFmSessionKey!!
            )
            if (ok) remainLastFm = false
        }

        if (remainLb && creds.listenBrainzReady) {
            val ok = listenBrainzClient.submitListen(
                token = creds.listenBrainzToken!!,
                artist = item.artist,
                track = item.title,
                album = item.album,
                durationSec = item.durationSec,
                timestampSec = item.timestampSec
            )
            if (ok) remainLb = false
        }

        if (remainLastFm || remainLb) {
            synchronized(queue) {
                queue.add(item.copy(sendToLastFm = remainLastFm, sendToListenBrainz = remainLb))
                persistQueueLocked()
            }
        }
    }

    suspend fun flushQueue(): Int = withContext(Dispatchers.IO) {
        val creds = credentials
        if (!creds.anyReady) return@withContext 0
        val snapshot = synchronized(queue) { queue.toList() }
        if (snapshot.isEmpty()) return@withContext 0

        var flushed = 0
        val remaining = mutableListOf<PendingScrobble>()

        for (item in snapshot) {
            var needLastFm = item.sendToLastFm
            var needLb = item.sendToListenBrainz

            if (needLastFm && creds.lastFmReady) {
                val ok = lastFmClient.scrobble(
                    artist = item.artist,
                    track = item.title,
                    album = item.album,
                    durationSec = item.durationSec,
                    timestampSec = item.timestampSec,
                    apiKey = creds.lastFmApiKey!!,
                    apiSecret = creds.lastFmApiSecret!!,
                    sessionKey = creds.lastFmSessionKey!!
                )
                if (ok) needLastFm = false
            }

            if (needLb && creds.listenBrainzReady) {
                val ok = listenBrainzClient.submitListen(
                    token = creds.listenBrainzToken!!,
                    artist = item.artist,
                    track = item.title,
                    album = item.album,
                    durationSec = item.durationSec,
                    timestampSec = item.timestampSec
                )
                if (ok) needLb = false
            }

            if (needLastFm || needLb) {
                remaining.add(item.copy(sendToLastFm = needLastFm, sendToListenBrainz = needLb))
            } else {
                flushed++
            }
        }

        synchronized(queue) {
            queue.clear()
            queue.addAll(remaining)
            persistQueueLocked()
        }
        flushed
    }

    private fun persistQueueLocked() {
        _pendingCount.value = queue.size
        runCatching {
            val arr = JSONArray()
            queue.forEach { item ->
                arr.put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("artist", item.artist)
                        put("title", item.title)
                        put("album", item.album)
                        put("durationSec", item.durationSec)
                        put("timestampSec", item.timestampSec)
                        put("sendToLastFm", item.sendToLastFm)
                        put("sendToListenBrainz", item.sendToListenBrainz)
                    }
                )
            }
            queueFile.writeText(arr.toString())
        }
    }
}
