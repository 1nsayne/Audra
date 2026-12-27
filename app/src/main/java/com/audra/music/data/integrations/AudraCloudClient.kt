package com.audra.music.data.integrations

import android.net.Uri
import android.os.Build
import android.util.Base64
import android.util.Log
import com.audra.music.data.model.AudraCloudAccountInfo
import com.audra.music.data.model.AudraConnectDevice
import com.audra.music.data.model.AudraConnectState
import com.audra.music.data.model.ConnectDeviceType
import com.audra.music.data.model.ConnectTransportMode
import com.audra.music.data.model.Track
import com.audra.music.data.playlists.CustomPlaylistEntity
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
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Collections
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

data class CloudSessionRecord(
    val accessToken: String,
    val refreshToken: String,
    val expiresAtMs: Long,
    val userId: String,
    val email: String,
    val displayName: String,
    val avatarColor: String,
    val avatarUrl: String? = null,
    val favoriteArtists: List<String>
) {
    fun toAccountInfo(): AudraCloudAccountInfo = AudraCloudAccountInfo(
        userId = userId,
        email = email,
        displayName = displayName,
        avatarColor = avatarColor,
        avatarUrl = avatarUrl,
        favoriteArtists = favoriteArtists
    )
}

data class CloudAuthOutcome(
    val ok: Boolean,
    val needsEmailConfirm: Boolean = false,
    val message: String? = null,
    val error: String? = null,
    val session: CloudSessionRecord? = null
)

data class CloudLibrarySnapshot(
    val liked: List<ConnectTrackWire>,
    val playlists: List<ConnectPlaylistWire>,
    val recents: List<ConnectTrackWire>
)

interface AudraCloudListener {
    fun onSessionUpdated(session: CloudSessionRecord?)
    fun onCloudLibraryLoaded(bundle: CloudLibrarySnapshot)
    fun onRemoteStateUpdate(event: ConnectRemoteStateEvent)
    fun onTransferReceived(event: ConnectTransferEvent)
    fun onPullRequested(requesterDeviceId: String, requesterName: String)
    fun onRemoteCommand(cmd: ConnectRemoteCommandEvent)
    fun onLikeDelta(track: ConnectTrackWire, isLiked: Boolean)
    fun onPlaylistSynced(playlist: ConnectPlaylistWire, replaceTracks: Boolean)
    fun onPlaylistDeleted(playlistId: String)
    fun onRecentsSynced(tracks: List<ConnectTrackWire>)
    fun provideLocalPlaybackSnapshot(): LocalConnectSnapshot
}

/**
 * Spotify-style Audra Cloud Account + Postgres Library Sync + Private Supabase Realtime Connect.
 * Speaks the exact same Supabase REST + Realtime Phoenix v1.0.0 private channel protocol as
 * Audra Desktop (`desktop/electron/supabaseCloud.ts`). Zero extra Gradle dependencies.
 */
class AudraCloudClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()
) {
    companion object {
        private const val TAG = "AudraCloud"
        const val SUPABASE_URL = "https://fnqkaoiuouaiurcyweav.supabase.co"
        const val SUPABASE_PUBLISHABLE_KEY = "sb_publishable_PEw6vnWWAkuWxkgfkjJ7yw_xexSmvOD"
        private const val REALTIME_WS_URL =
            "wss://fnqkaoiuouaiurcyweav.supabase.co/realtime/v1/websocket?apikey=$SUPABASE_PUBLISHABLE_KEY&vsn=1.0.0"

        private const val HEARTBEAT_INTERVAL_MS = 25_000L
        private const val TOKEN_REFRESH_MARGIN_MS = 5 * 60 * 1000L
        private const val PLAYBACK_DB_THROTTLE_MS = 4_500L
        const val ANDROID_OAUTH_REDIRECT = "audra://auth-callback"
        private val VIDEO_ID_REGEX = Regex("^[A-Za-z0-9_-]{11}$")
        private val AVATAR_COLORS = listOf("#1ED760", "#38BDF8", "#A78BFA", "#FB7185", "#F59E0B", "#2DD4BF")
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

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val errorHandler = CoroutineExceptionHandler { _, throwable ->
        Log.e(TAG, "AudraCloud background error: ${throwable.message}", throwable)
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + errorHandler)

    @Volatile
    var myDeviceId: String = "and_" + UUID.randomUUID().toString().replace("-", "").take(10)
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
        AudraConnectState(
            myDeviceId = myDeviceId,
            myDeviceName = myDeviceName,
            statusText = "Sign in to sync across Phone & PC"
        )
    )
    val state: StateFlow<AudraConnectState> = _state.asStateFlow()

    @Volatile
    private var listener: AudraCloudListener? = null
    @Volatile
    private var session: CloudSessionRecord? = null
    @Volatile
    private var webSocket: WebSocket? = null
    @Volatile
    private var channelJoined: Boolean = false
    @Volatile
    private var stopped: Boolean = false
    @Volatile
    private var lastPlaybackDbWriteAtMs: Long = 0L
    @Volatile
    private var localClaimGraceUntilMs: Long = 0L
    @Volatile
    private var lastPeerAnnounceAtMs: Long = 0L
    @Volatile
    private var lastTrackedPresenceKey: String = ""
    @Volatile
    private var lastRemoteVolSentAtMs: Long = 0L
    @Volatile
    private var pendingPkceVerifier: String? = null
    private val secureRandom = SecureRandom()

    private val refCounter = AtomicInteger(1)
    @Volatile
    private var joinRef: String = "1"
    private var heartbeatJob: Job? = null
    private var reconnectJob: Job? = null
    private var refreshJob: Job? = null
    private var reconnectAttempt = 0

    private val peersById = ConcurrentHashMap<String, AudraConnectDevice>()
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

    fun setListener(l: AudraCloudListener?) {
        listener = l
    }

    fun setPersistentDeviceId(id: String) {
        if (id.isNotBlank()) {
            myDeviceId = id
            _state.update { it.copy(myDeviceId = id) }
        }
    }

    fun currentSession(): CloudSessionRecord? = session

    // =========================================================================
    // Auth: Spotify-Style Email + Password Sign Up / Log In / Restore / Sign Out
    // =========================================================================

    suspend fun signUp(
        rawEmail: String,
        password: String,
        rawDisplayName: String,
        favoriteArtists: List<String> = emptyList()
    ): CloudAuthOutcome = withContext(Dispatchers.IO) {
        val email = rawEmail.trim().lowercase()
        val displayName = rawDisplayName.trim().take(40).ifBlank { email.substringBefore("@").ifBlank { "Audra Listener" } }
        if (email.isBlank() || !email.contains("@")) {
            return@withContext CloudAuthOutcome(ok = false, error = "Enter a valid email address.")
        }
        if (password.length < 6) {
            return@withContext CloudAuthOutcome(ok = false, error = "Password must be at least 6 characters.")
        }
        val cleanArtists = favoriteArtists.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(10)
        val avatarColor = AVATAR_COLORS[kotlin.math.abs(email.hashCode()) % AVATAR_COLORS.size]

        runCatching {
            val bodyJson = JSONObject().apply {
                put("email", email)
                put("password", password)
                put(
                    "data",
                    JSONObject().apply {
                        put("display_name", displayName)
                        put("avatar_color", avatarColor)
                        put("favorite_artists", JSONArray(cleanArtists))
                    }
                )
            }
            val req = Request.Builder()
                .url("$SUPABASE_URL/auth/v1/signup")
                .header("apikey", SUPABASE_PUBLISHABLE_KEY)
                .post(bodyJson.toString().toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = runCatching { JSONObject(raw) }.getOrNull()
                if (!resp.isSuccessful) {
                    return@withContext CloudAuthOutcome(
                        ok = false,
                        error = extractAuthError(json, "Could not create account.")
                    )
                }
                val accessToken = json?.optString("access_token").orEmpty()
                val refreshToken = json?.optString("refresh_token").orEmpty()
                val userObj = json?.optJSONObject("user") ?: json
                val userId = userObj?.optString("id").orEmpty()

                if (accessToken.isBlank() || userId.isBlank()) {
                    return@withContext CloudAuthOutcome(
                        ok = true,
                        needsEmailConfirm = true,
                        message = "Account created for $email! Check your email inbox to confirm, then log in."
                    )
                }

                val expiresInSec = json?.optLong("expires_in", 3600L) ?: 3600L
                val rec = CloudSessionRecord(
                    accessToken = accessToken,
                    refreshToken = refreshToken,
                    expiresAtMs = System.currentTimeMillis() + expiresInSec * 1000L,
                    userId = userId,
                    email = email,
                    displayName = displayName,
                    avatarColor = avatarColor,
                    favoriteArtists = cleanArtists
                )
                activateSession(rec, upsertProfile = true)
                CloudAuthOutcome(ok = true, session = rec)
            }
        }.getOrElse { e ->
            CloudAuthOutcome(ok = false, error = e.message ?: "Network error while creating account.")
        }
    }

    suspend fun signIn(rawEmail: String, password: String): CloudAuthOutcome = withContext(Dispatchers.IO) {
        val email = rawEmail.trim().lowercase()
        if (email.isBlank() || !email.contains("@")) {
            return@withContext CloudAuthOutcome(ok = false, error = "Enter a valid email address.")
        }
        if (password.isBlank()) {
            return@withContext CloudAuthOutcome(ok = false, error = "Enter your password.")
        }

        runCatching {
            val bodyJson = JSONObject().apply {
                put("email", email)
                put("password", password)
            }
            val req = Request.Builder()
                .url("$SUPABASE_URL/auth/v1/token?grant_type=password")
                .header("apikey", SUPABASE_PUBLISHABLE_KEY)
                .post(bodyJson.toString().toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = runCatching { JSONObject(raw) }.getOrNull()
                if (!resp.isSuccessful || json == null || json.optString("access_token").isBlank()) {
                    return@withContext CloudAuthOutcome(
                        ok = false,
                        error = extractAuthError(json, "Incorrect email or password.")
                    )
                }
                val userObj = json.optJSONObject("user")
                val userId = userObj?.optString("id").orEmpty()
                if (userId.isBlank()) {
                    return@withContext CloudAuthOutcome(ok = false, error = "Invalid session response.")
                }
                val meta = userObj?.optJSONObject("user_metadata")
                val fallbackName = meta?.optString("display_name")?.takeIf { it.isNotBlank() }
                    ?: email.substringBefore("@").ifBlank { "Audra Listener" }
                val fallbackColor = meta?.optString("avatar_color")?.takeIf { it.isNotBlank() }
                    ?: AVATAR_COLORS[0]
                val fallbackArtists = buildList {
                    val arr = meta?.optJSONArray("favorite_artists")
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            arr.optString(i).trim().takeIf { it.isNotBlank() }?.let { add(it) }
                        }
                    }
                }
                val expiresInSec = json.optLong("expires_in", 3600L)
                var rec = CloudSessionRecord(
                    accessToken = json.optString("access_token"),
                    refreshToken = json.optString("refresh_token"),
                    expiresAtMs = System.currentTimeMillis() + expiresInSec * 1000L,
                    userId = userId,
                    email = userObj?.optString("email")?.takeIf { it.isNotBlank() } ?: email,
                    displayName = fallbackName,
                    avatarColor = fallbackColor,
                    favoriteArtists = fallbackArtists
                )
                session = rec
                val dbProf = fetchProfileFromDb()
                val needUpsert = dbProf == null
                if (dbProf != null) {
                    val dbAvatar = dbProf.optString("avatar_url").takeIf { it.startsWith("https://") }
                    rec = rec.copy(
                        displayName = dbProf.optString("display_name").takeIf { it.isNotBlank() } ?: rec.displayName,
                        avatarColor = dbProf.optString("avatar_color").takeIf { it.isNotBlank() } ?: rec.avatarColor,
                        avatarUrl = dbAvatar ?: rec.avatarUrl,
                        favoriteArtists = parseStringArray(dbProf.optJSONArray("favorite_artists")).ifEmpty { rec.favoriteArtists }
                    )
                }
                activateSession(rec, upsertProfile = needUpsert)
                CloudAuthOutcome(ok = true, session = rec)
            }
        }.getOrElse { e ->
            CloudAuthOutcome(ok = false, error = e.message ?: "Network error while signing in.")
        }
    }

    suspend fun startGoogleSignInUrl(): Pair<String?, String?> = withContext(Dispatchers.IO) {
        runCatching {
            val settingsReq = Request.Builder()
                .url("$SUPABASE_URL/auth/v1/settings")
                .header("apikey", SUPABASE_PUBLISHABLE_KEY)
                .get()
                .build()
            httpClient.newCall(settingsReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val json = runCatching { JSONObject(resp.body?.string().orEmpty()) }.getOrNull()
                    val googleEnabled = json?.optJSONObject("external")?.optBoolean("google", true) ?: true
                    if (!googleEnabled) {
                        return@withContext null to "Google Sign-In isn't turned on in Supabase yet. Enable Google under Supabase Dashboard → Authentication → Providers → Google."
                    }
                }
            }
        }
        val bytes = ByteArray(32).also { secureRandom.nextBytes(it) }
        val verifier = Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        val digest = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.UTF_8))
        val challenge = Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        pendingPkceVerifier = verifier
        val url = "$SUPABASE_URL/auth/v1/authorize" +
            "?provider=google" +
            "&redirect_to=${URLEncoder.encode(ANDROID_OAUTH_REDIRECT, "UTF-8")}" +
            "&code_challenge=${URLEncoder.encode(challenge, "UTF-8")}" +
            "&code_challenge_method=s256" +
            "&prompt=select_account"
        url to null
    }

    suspend fun completeGoogleOAuthCallback(uri: Uri): CloudAuthOutcome = withContext(Dispatchers.IO) {
        val errDesc = uri.getQueryParameter("error_description") ?: uri.getQueryParameter("error")
        if (!errDesc.isNullOrBlank()) {
            return@withContext CloudAuthOutcome(ok = false, error = errDesc)
        }
        val code = uri.getQueryParameter("code")?.trim().orEmpty()
        val verifier = pendingPkceVerifier
        if (code.isBlank() || verifier.isNullOrBlank()) {
            return@withContext CloudAuthOutcome(
                ok = false,
                error = "Google sign-in session expired or missing callback code. Try again."
            )
        }
        pendingPkceVerifier = null

        runCatching {
            val bodyJson = JSONObject().apply {
                put("auth_code", code)
                put("code_verifier", verifier)
            }
            val req = Request.Builder()
                .url("$SUPABASE_URL/auth/v1/token?grant_type=pkce")
                .header("apikey", SUPABASE_PUBLISHABLE_KEY)
                .post(bodyJson.toString().toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = runCatching { JSONObject(raw) }.getOrNull()
                if (!resp.isSuccessful || json == null || json.optString("access_token").isBlank()) {
                    return@withContext CloudAuthOutcome(
                        ok = false,
                        error = extractAuthError(json, "Could not complete Google sign-in.")
                    )
                }
                val userObj = json.optJSONObject("user")
                val userId = userObj?.optString("id").orEmpty()
                if (userId.isBlank()) {
                    return@withContext CloudAuthOutcome(ok = false, error = "Invalid Google session response.")
                }
                val meta = userObj?.optJSONObject("user_metadata")
                val email = userObj?.optString("email").orEmpty().lowercase()
                val displayName = listOf("full_name", "name", "display_name")
                    .firstNotNullOfOrNull { meta?.optString(it)?.takeIf { s -> s.isNotBlank() } }
                    ?: email.substringBefore("@").ifBlank { "Audra Listener" }
                val avatarColor = meta?.optString("avatar_color")?.takeIf { it.isNotBlank() }
                    ?: AVATAR_COLORS[kotlin.math.abs(email.hashCode()) % AVATAR_COLORS.size]
                val avatarUrl = listOf("avatar_url", "picture")
                    .firstNotNullOfOrNull { meta?.optString(it)?.takeIf { s -> s.startsWith("https://") } }
                val expiresInSec = json.optLong("expires_in", 3600L)
                var rec = CloudSessionRecord(
                    accessToken = json.optString("access_token"),
                    refreshToken = json.optString("refresh_token"),
                    expiresAtMs = System.currentTimeMillis() + expiresInSec * 1000L,
                    userId = userId,
                    email = email,
                    displayName = displayName.take(40),
                    avatarColor = avatarColor,
                    avatarUrl = avatarUrl,
                    favoriteArtists = emptyList()
                )
                session = rec
                val dbProf = fetchProfileFromDb()
                val needUpsert = dbProf == null
                if (dbProf != null) {
                    val dbAvatar = dbProf.optString("avatar_url").takeIf { it.startsWith("https://") }
                    rec = rec.copy(
                        displayName = dbProf.optString("display_name").takeIf { it.isNotBlank() } ?: rec.displayName,
                        avatarColor = dbProf.optString("avatar_color").takeIf { it.isNotBlank() } ?: rec.avatarColor,
                        avatarUrl = dbAvatar ?: rec.avatarUrl,
                        favoriteArtists = parseStringArray(dbProf.optJSONArray("favorite_artists"))
                    )
                }
                activateSession(rec, upsertProfile = needUpsert || (!rec.avatarUrl.isNullOrBlank() && dbProf?.optString("avatar_url").isNullOrBlank()))
                CloudAuthOutcome(ok = true, session = rec)
            }
        }.getOrElse { e ->
            CloudAuthOutcome(ok = false, error = e.message ?: "Network error finishing Google sign-in.")
        }
    }

    fun restoreSession(saved: CloudSessionRecord) {
        scope.launch {
            session = saved
            val tok = ensureValidAccessToken()
            if (tok.isNullOrBlank()) {
                session = null
                listener?.onSessionUpdated(null)
                publishConnectState()
                return@launch
            }
            var cur = session ?: return@launch
            val dbProf = fetchProfileFromDb()
            if (dbProf != null) {
                val hasAvatarKey = dbProf.has("avatar_url")
                val dbAvatar = dbProf.optString("avatar_url").takeIf { it.startsWith("https://") }
                cur = cur.copy(
                    displayName = dbProf.optString("display_name").takeIf { it.isNotBlank() } ?: cur.displayName,
                    avatarColor = dbProf.optString("avatar_color").takeIf { it.isNotBlank() } ?: cur.avatarColor,
                    avatarUrl = if (hasAvatarKey) dbAvatar else cur.avatarUrl,
                    favoriteArtists = parseStringArray(dbProf.optJSONArray("favorite_artists")).ifEmpty { cur.favoriteArtists }
                )
            }
            activateSession(cur, upsertProfile = false)
        }
    }

    suspend fun uploadProfileAvatar(jpegBytes: ByteArray): Pair<String?, String?> = withContext(Dispatchers.IO) {
        val tok = ensureValidAccessToken()
            ?: return@withContext null to "Sign in with Google first to upload a profile picture."
        val uid = session?.userId ?: return@withContext null to "Not signed in."
        if (jpegBytes.isEmpty()) return@withContext null to "Image data is empty."
        if (jpegBytes.size > 95 * 1024) {
            return@withContext null to "Compressed image is still too large (${jpegBytes.size / 1024} KB). Max is 95 KB."
        }
        val storagePath = "$uid/avatar.jpg"
        runCatching {
            val req = Request.Builder()
                .url("$SUPABASE_URL/storage/v1/object/audra-avatars/$storagePath")
                .header("apikey", SUPABASE_PUBLISHABLE_KEY)
                .header("Authorization", "Bearer $tok")
                .header("x-upsert", "true")
                .header("cache-control", "3600")
                .post(jpegBytes.toRequestBody("image/jpeg".toMediaType()))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    val msg = if (body.contains("Payload too large", true)) {
                        "Image exceeds the 100 KB limit."
                    } else {
                        "Upload failed (HTTP ${resp.code})."
                    }
                    return@withContext null to msg
                }
                val publicUrl = "$SUPABASE_URL/storage/v1/object/public/audra-avatars/$storagePath?v=${System.currentTimeMillis()}"
                publicUrl to null
            }
        }.getOrElse { e ->
            null to (e.message ?: "Network error uploading profile picture.")
        }
    }

    suspend fun removeProfileAvatar(): Boolean = withContext(Dispatchers.IO) {
        val tok = ensureValidAccessToken() ?: return@withContext false
        val uid = session?.userId ?: return@withContext false
        runCatching {
            val req = Request.Builder()
                .url("$SUPABASE_URL/storage/v1/object/audra-avatars/$uid/avatar.jpg")
                .header("apikey", SUPABASE_PUBLISHABLE_KEY)
                .header("Authorization", "Bearer $tok")
                .delete()
                .build()
            httpClient.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

    suspend fun updateProfile(
        displayName: String,
        avatarColor: String,
        avatarUrl: String?,
        updateAvatarUrl: Boolean
    ): Pair<CloudSessionRecord?, String?> = withContext(Dispatchers.IO) {
        val cur = session ?: return@withContext null to "Sign in first to edit your profile."
        val cleanName = displayName.trim().take(40).ifBlank { cur.displayName }
        val cleanColor = if (Regex("^#[0-9A-Fa-f]{6}$").matches(avatarColor.trim())) avatarColor.trim() else cur.avatarColor
        val nextAvatar = if (updateAvatarUrl) {
            avatarUrl?.takeIf { it.startsWith("https://") && it.length <= 512 }
        } else cur.avatarUrl
        val updated = cur.copy(displayName = cleanName, avatarColor = cleanColor, avatarUrl = nextAvatar)
        val saved = upsertProfileToDb(updated)
        if (!saved) {
            return@withContext null to "Could not save profile to Audra Cloud."
        }
        session = updated
        listener?.onSessionUpdated(updated)
        sendBroadcastEvent(
            "PROFILE_UPDATED",
            JSONObject().apply {
                put("displayName", cleanName)
                put("avatarColor", cleanColor)
                put("avatarUrl", nextAvatar ?: JSONObject.NULL)
            }
        )
        updated to null
    }

    fun signOut() {
        val oldToken = session?.accessToken
        if (channelJoined) {
            sendBroadcastEvent("BYE", JSONObject())
        }
        disconnectRealtime()
        refreshJob?.cancel()
        peersById.clear()
        session = null
        _state.value = AudraConnectState(
            isPaired = false,
            pairCode = "",
            myDeviceId = myDeviceId,
            myDeviceName = myDeviceName,
            activeDeviceId = myDeviceId,
            activeDeviceName = myDeviceName,
            statusText = "Sign in to sync across Phone & PC"
        )
        listener?.onSessionUpdated(null)
        if (!oldToken.isNullOrBlank()) {
            scope.launch {
                runCatching {
                    val req = Request.Builder()
                        .url("$SUPABASE_URL/auth/v1/logout")
                        .header("apikey", SUPABASE_PUBLISHABLE_KEY)
                        .header("Authorization", "Bearer $oldToken")
                        .post("".toRequestBody(jsonMediaType))
                        .build()
                    httpClient.newCall(req).execute().close()
                }
            }
        }
    }

    private suspend fun activateSession(rec: CloudSessionRecord, upsertProfile: Boolean) {
        session = rec
        stopped = false
        if (upsertProfile) {
            upsertProfileToDb(rec)
        }
        listener?.onSessionUpdated(rec)
        publishConnectState()
        scheduleTokenRefresh()
        connectRealtime()
        pullLibraryAndPlaybackOnJoin()
    }

    // =========================================================================
    // Cloud Library Sync (Postgres) + Live Deltas (Realtime Broadcast)
    // =========================================================================

    fun pullCloudLibraryAsync() {
        scope.launch {
            pullFullCloudLibrary()?.let { listener?.onCloudLibraryLoaded(it) }
        }
    }

    suspend fun pullFullCloudLibrary(): CloudLibrarySnapshot? = withContext(Dispatchers.IO) {
        val tok = ensureValidAccessToken() ?: return@withContext null
        val uid = session?.userId ?: return@withContext null
        val likedArr = restGetArray("/rest/v1/audra_liked_tracks?user_id=eq.$uid&order=liked_at.desc&limit=300", tok)
        val plArr = restGetArray("/rest/v1/audra_playlists?user_id=eq.$uid&order=updated_at.desc&limit=50", tok)
        val recArr = restGetArray("/rest/v1/audra_recent_tracks?user_id=eq.$uid&order=played_at.desc&limit=60", tok)

        val liked = buildList {
            if (likedArr != null) {
                for (i in 0 until likedArr.length()) {
                    rowToTrackWire(likedArr.optJSONObject(i))?.let { add(it) }
                }
            }
        }
        val playlists = buildList {
            if (plArr != null) {
                for (i in 0 until plArr.length()) {
                    val row = plArr.optJSONObject(i) ?: continue
                    val id = row.optString("id").trim()
                    val name = row.optString("name").trim()
                    if (id.isBlank() || name.isBlank()) continue
                    add(
                        ConnectPlaylistWire(
                            id = id,
                            name = name,
                            description = row.optString("description", ""),
                            createdAtMs = row.optLong("created_at_ms", System.currentTimeMillis()),
                            tracks = parseTrackWireArray(row.optJSONArray("tracks"))
                        )
                    )
                }
            }
        }
        val recents = buildList {
            if (recArr != null) {
                for (i in 0 until recArr.length()) {
                    rowToTrackWire(recArr.optJSONObject(i))?.let { add(it) }
                }
            }
        }
        CloudLibrarySnapshot(liked = liked, playlists = playlists, recents = recents)
    }

    suspend fun clearCloudRecents(): Boolean = withContext(Dispatchers.IO) {
        val tok = ensureValidAccessToken() ?: return@withContext false
        val uid = session?.userId ?: return@withContext false
        runCatching {
            val req = Request.Builder()
                .url("$SUPABASE_URL/rest/v1/audra_recent_tracks?user_id=eq.$uid")
                .header("apikey", SUPABASE_PUBLISHABLE_KEY)
                .header("Authorization", "Bearer $tok")
                .delete()
                .build()
            httpClient.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

    fun pushFullCloudLibrary(
        likedTracks: List<Track>,
        playlists: List<CustomPlaylistEntity>,
        recentTracks: List<Track>
    ) {
        val cur = session ?: return
        scope.launch {
            val tok = ensureValidAccessToken() ?: return@launch
            val uid = cur.userId

            val likedRows = JSONArray()
            likedTracks.filter { !it.youtubeVideoId.isNullOrBlank() }.take(200).forEach { t ->
                likedRows.put(
                    JSONObject().apply {
                        put("user_id", uid)
                        put("track_id", t.id.take(80))
                        put("title", t.title.take(140))
                        put("artist", t.artist.take(100))
                        put("album", t.album.take(100))
                        put("duration_sec", t.durationSec.coerceIn(0, 36_000))
                        put("youtube_video_id", t.youtubeVideoId)
                        put("artwork_url", sanitizeArtworkUrl(t.artwork.imageUri) ?: JSONObject.NULL)
                    }
                )
            }
            if (likedRows.length() > 0) {
                restPost(
                    "/rest/v1/audra_liked_tracks?on_conflict=user_id,track_id",
                    likedRows.toString(),
                    tok,
                    "resolution=merge-duplicates,return=minimal"
                )
            }

            val plRows = JSONArray()
            playlists.take(40).forEach { pl ->
                val online = pl.tracks.filter { !it.youtubeVideoId.isNullOrBlank() }.take(120)
                plRows.put(
                    JSONObject().apply {
                        put("user_id", uid)
                        put("id", pl.id.take(80))
                        put("name", pl.name.take(80))
                        put("description", pl.description.take(160))
                        put("tracks", JSONArray().apply { online.forEach { put(trackToJson(it)) } })
                        put("created_at_ms", pl.createdAtMs)
                    }
                )
            }
            if (plRows.length() > 0) {
                restPost(
                    "/rest/v1/audra_playlists?on_conflict=user_id,id",
                    plRows.toString(),
                    tok,
                    "resolution=merge-duplicates,return=minimal"
                )
            }

            val recRows = JSONArray()
            recentTracks.filter { !it.youtubeVideoId.isNullOrBlank() }.take(50).forEach { t ->
                recRows.put(
                    JSONObject().apply {
                        put("user_id", uid)
                        put("track_id", t.id.take(80))
                        put("title", t.title.take(140))
                        put("artist", t.artist.take(100))
                        put("album", t.album.take(100))
                        put("duration_sec", t.durationSec.coerceIn(0, 36_000))
                        put("youtube_video_id", t.youtubeVideoId)
                        put("artwork_url", sanitizeArtworkUrl(t.artwork.imageUri) ?: JSONObject.NULL)
                    }
                )
            }
            if (recRows.length() > 0) {
                restPost(
                    "/rest/v1/audra_recent_tracks?on_conflict=user_id,track_id",
                    recRows.toString(),
                    tok,
                    "resolution=merge-duplicates,return=minimal"
                )
            }
        }
    }

    fun sendLikeDelta(track: Track, isLiked: Boolean) {
        val cur = session ?: return
        if (track.youtubeVideoId.isNullOrBlank()) return
        sendBroadcastEvent(
            "LIKE_DELTA",
            JSONObject().apply {
                put("track", trackToJson(track))
                put("isLiked", isLiked)
            }
        )
        scope.launch {
            val tok = ensureValidAccessToken() ?: return@launch
            if (isLiked) {
                val row = JSONObject().apply {
                    put("user_id", cur.userId)
                    put("track_id", track.id.take(80))
                    put("title", track.title.take(140))
                    put("artist", track.artist.take(100))
                    put("album", track.album.take(100))
                    put("duration_sec", track.durationSec.coerceIn(0, 36_000))
                    put("youtube_video_id", track.youtubeVideoId)
                    put("artwork_url", sanitizeArtworkUrl(track.artwork.imageUri) ?: JSONObject.NULL)
                }
                restPost(
                    "/rest/v1/audra_liked_tracks?on_conflict=user_id,track_id",
                    row.toString(),
                    tok,
                    "resolution=merge-duplicates,return=minimal"
                )
            } else {
                val encId = URLEncoder.encode(track.id, "UTF-8")
                restDelete("/rest/v1/audra_liked_tracks?user_id=eq.${cur.userId}&track_id=eq.$encId", tok)
            }
        }
    }

    fun sendPlaylistUpsert(
        id: String,
        name: String,
        description: String,
        createdAtMs: Long,
        tracks: List<Track>
    ) {
        val cur = session ?: return
        val online = tracks.filter { !it.youtubeVideoId.isNullOrBlank() }.take(120)
        val tracksArr = JSONArray().apply { online.forEach { put(trackToJson(it)) } }
        sendBroadcastEvent(
            "PLAYLIST_DELTA",
            JSONObject().apply {
                put("action", "UPSERT")
                put("id", id)
                put("name", name.take(80))
                put("description", description.take(160))
                put("createdAtMs", createdAtMs)
                put("replaceTracks", true)
                put("tracks", tracksArr)
            }
        )
        scope.launch {
            val tok = ensureValidAccessToken() ?: return@launch
            val row = JSONObject().apply {
                put("user_id", cur.userId)
                put("id", id.take(80))
                put("name", name.take(80))
                put("description", description.take(160))
                put("tracks", tracksArr)
                put("created_at_ms", createdAtMs)
            }
            restPost(
                "/rest/v1/audra_playlists?on_conflict=user_id,id",
                row.toString(),
                tok,
                "resolution=merge-duplicates,return=minimal"
            )
        }
    }

    fun sendPlaylistDelete(playlistId: String) {
        val cur = session ?: return
        if (playlistId.isBlank()) return
        sendBroadcastEvent(
            "PLAYLIST_DELTA",
            JSONObject().apply {
                put("action", "DELETE")
                put("playlistId", playlistId)
            }
        )
        scope.launch {
            val tok = ensureValidAccessToken() ?: return@launch
            val encId = URLEncoder.encode(playlistId, "UTF-8")
            restDelete("/rest/v1/audra_playlists?user_id=eq.${cur.userId}&id=eq.$encId", tok)
        }
    }

    fun sendRecentTrack(track: Track) {
        val cur = session ?: return
        if (track.youtubeVideoId.isNullOrBlank()) return
        sendBroadcastEvent(
            "RECENTS_SYNC",
            JSONObject().apply {
                put("tracks", JSONArray().apply { put(trackToJson(track)) })
            }
        )
        scope.launch {
            val tok = ensureValidAccessToken() ?: return@launch
            val row = JSONObject().apply {
                put("user_id", cur.userId)
                put("track_id", track.id.take(80))
                put("title", track.title.take(140))
                put("artist", track.artist.take(100))
                put("album", track.album.take(100))
                put("duration_sec", track.durationSec.coerceIn(0, 36_000))
                put("youtube_video_id", track.youtubeVideoId)
                put("artwork_url", sanitizeArtworkUrl(track.artwork.imageUri) ?: JSONObject.NULL)
            }
            restPost(
                "/rest/v1/audra_recent_tracks?on_conflict=user_id,track_id",
                row.toString(),
                tok,
                "resolution=merge-duplicates,return=minimal"
            )
        }
    }

    // =========================================================================
    // Spotify Connect–Style Live Playback Sync & Seamless Device Switching
    // =========================================================================

    fun setLocalAsActiveDevice() {
        localClaimGraceUntilMs = System.currentTimeMillis() + 3_500L
        _state.update {
            it.copy(activeDeviceId = myDeviceId, activeDeviceName = myDeviceName)
        }
        maybeTrackPresence(force = false)
    }

    fun broadcastPlaybackState(snapshot: LocalConnectSnapshot, forceRelay: Boolean = false) {
        if (session == null) return
        // Never let a periodic tick or late pause callback steal activeDeviceId from a remote player.
        val curActive = _state.value.activeDeviceId
        if (!curActive.isNullOrBlank() && curActive != myDeviceId) return
        if (!snapshot.isActivePlayer || snapshot.track == null) return

        if (curActive.isNullOrBlank()) {
            _state.update { it.copy(activeDeviceId = myDeviceId, activeDeviceName = myDeviceName) }
        }
        val sentAtMs = System.currentTimeMillis()
        val payload = JSONObject().apply {
            put("activeDeviceId", myDeviceId)
            put("activeDeviceName", myDeviceName)
            put("track", trackToJson(snapshot.track))
            put("isPlaying", snapshot.isPlaying)
            put("positionMs", snapshot.positionMs.coerceAtLeast(0L))
            put("volume", snapshot.volume.coerceIn(0, 100))
            put("shuffle", snapshot.shuffle)
            put("repeatMode", snapshot.repeatMode)
            put("queueLabel", snapshot.queueLabel.take(80))
            put("queue", JSONArray().apply { snapshot.queue.take(35).forEach { put(trackToJson(it)) } })
            put("sentAtMs", sentAtMs)
        }
        sendBroadcastEvent("STATE_UPDATE", payload)
        maybeTrackPresence(force = false)

        if (forceRelay || sentAtMs - lastPlaybackDbWriteAtMs >= PLAYBACK_DB_THROTTLE_MS) {
            lastPlaybackDbWriteAtMs = sentAtMs
            scope.launch {
                upsertPlaybackStateToDb(snapshot, sentAtMs)
            }
        }
    }

    fun transferPlaybackTo(targetDeviceId: String, snapshot: LocalConnectSnapshot) {
        if (session == null || targetDeviceId.isBlank()) return
        val targetPeer = peersById[targetDeviceId]
        localClaimGraceUntilMs = 0L
        val payload = JSONObject().apply {
            put("targetDeviceId", targetDeviceId)
            snapshot.track?.let { put("track", trackToJson(it)) }
            put("isPlaying", snapshot.isPlaying)
            put("positionMs", snapshot.positionMs.coerceAtLeast(0L))
            put("shuffle", snapshot.shuffle)
            put("repeatMode", snapshot.repeatMode)
            put("queueLabel", snapshot.queueLabel.take(80))
            put("queue", JSONArray().apply { snapshot.queue.take(35).forEach { put(trackToJson(it)) } })
        }
        _state.update {
            it.copy(
                activeDeviceId = targetDeviceId,
                activeDeviceName = targetPeer?.name ?: "Audra PC",
                remoteIsPlaying = snapshot.isPlaying,
                remoteVolume = targetPeer?.volume ?: it.remoteVolume
            )
        }
        sendBroadcastEvent("TRANSFER_PLAYBACK", payload)
        maybeTrackPresence(force = false)
    }

    fun requestPullPlayback(fromDeviceId: String? = null) {
        if (session == null) return
        sendBroadcastEvent(
            "PULL_REQUEST",
            JSONObject().apply {
                put("targetDeviceId", myDeviceId)
                if (!fromDeviceId.isNullOrBlank()) put("fromDeviceId", fromDeviceId)
            }
        )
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
        if (session == null || targetDeviceId.isBlank()) return
        val payload = JSONObject().apply {
            put("targetDeviceId", targetDeviceId)
            put("action", action)
            if (action == "SEEK") put("positionMs", positionMs.coerceAtLeast(0L))
            if (action == "SET_VOLUME" && volume in 0..100) put("volume", volume)
            shuffle?.let { put("shuffle", it) }
            repeatMode?.let { put("repeatMode", it) }
            track?.let { put("track", trackToJson(it)) }
            if (queue.isNotEmpty()) {
                put("queue", JSONArray().apply { queue.take(35).forEach { put(trackToJson(it)) } })
            }
            if (!queueLabel.isNullOrBlank()) put("queueLabel", queueLabel.take(80))
        }
        if (action == "SET_VOLUME" && volume in 0..100) {
            lastRemoteVolSentAtMs = System.currentTimeMillis()
            _state.update { it.copy(remoteVolume = volume) }
        }
        sendBroadcastEvent("REMOTE_CMD", payload)
    }

    fun shutdown() {
        stopped = true
        if (channelJoined) sendBroadcastEvent("BYE", JSONObject())
        disconnectRealtime()
        refreshJob?.cancel()
    }

    // =========================================================================
    // Supabase Realtime WebSocket (Phoenix v1.0.0 — Private Broadcast & Presence)
    // =========================================================================

    private fun channelTopic(): String = "realtime:audra-sync:${session?.userId.orEmpty()}"

    private suspend fun pullLibraryAndPlaybackOnJoin() {
        pullFullCloudLibrary()?.let { listener?.onCloudLibraryLoaded(it) }
        val tok = ensureValidAccessToken() ?: return
        val uid = session?.userId ?: return
        val rows = restGetArray("/rest/v1/audra_playback_state?user_id=eq.$uid&limit=1", tok)
        val row = rows?.optJSONObject(0) ?: return
        val activeId = row.optString("active_device_id").trim()
        val sentAtMs = row.optLong("sent_at_ms", 0L)
        val track = parseTrackWire(row.optJSONObject("track"))
        val isPlaying = row.optBoolean("is_playing", false)
        val localSnap = runCatching { listener?.provideLocalPlaybackSnapshot() }.getOrNull()
        val localPlaying = localSnap?.isActivePlayer == true && localSnap.isPlaying
        if (activeId.isNotBlank() &&
            activeId != myDeviceId &&
            track != null &&
            isPlaying &&
            !localPlaying &&
            System.currentTimeMillis() >= localClaimGraceUntilMs &&
            System.currentTimeMillis() - sentAtMs < 3 * 60 * 1000L
        ) {
            val activeName = row.optString("active_device_name", "Audra PC")
            val vol = row.optInt("volume", 80).coerceIn(0, 100)
            _state.update {
                it.copy(
                    activeDeviceId = activeId,
                    activeDeviceName = activeName,
                    remoteIsPlaying = isPlaying,
                    remoteVolume = vol
                )
            }
            listener?.onRemoteStateUpdate(
                ConnectRemoteStateEvent(
                    activeDeviceId = activeId,
                    activeDeviceName = activeName,
                    track = track,
                    isPlaying = isPlaying,
                    positionMs = row.optLong("position_ms", 0L).coerceAtLeast(0L),
                    volume = vol,
                    shuffle = row.optBoolean("shuffle", false),
                    repeatMode = row.optString("repeat_mode", "OFF"),
                    queueLabel = row.optString("queue_label", "Audra Connect"),
                    queue = parseTrackWireArray(row.optJSONArray("queue")),
                    sentAtMs = sentAtMs
                )
            )
        }
    }

    private fun connectRealtime() {
        val cur = session ?: return
        if (stopped) return
        disconnectRealtime(clearReconnect = false)

        val topic = channelTopic()
        val req = Request.Builder()
            .url(REALTIME_WS_URL)
            .header("User-Agent", "AudraCloud/1.0 (Android)")
            .build()

        val ws = httpClient.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(wsInstance: WebSocket, response: Response) {
                if (webSocket !== wsInstance) return
                reconnectAttempt = 0
                val jRef = refCounter.getAndIncrement().toString()
                joinRef = jRef
                val joinMsg = JSONObject().apply {
                    put("topic", topic)
                    put("event", "phx_join")
                    put("ref", jRef)
                    put("join_ref", jRef)
                    put(
                        "payload",
                        JSONObject().apply {
                            put(
                                "config",
                                JSONObject().apply {
                                    put(
                                        "broadcast",
                                        JSONObject().apply {
                                            put("ack", false)
                                            put("self", false)
                                        }
                                    )
                                    put(
                                        "presence",
                                        JSONObject().apply {
                                            put("enabled", true)
                                            put("key", myDeviceId)
                                        }
                                    )
                                    put("private", true)
                                }
                            )
                            put("access_token", session?.accessToken ?: cur.accessToken)
                        }
                    )
                }
                wsInstance.send(joinMsg.toString())
                startHeartbeat()
            }

            override fun onMessage(wsInstance: WebSocket, text: String) {
                if (webSocket !== wsInstance) return
                runCatching {
                    handleWsFrame(JSONObject(text))
                }.onFailure { e ->
                    Log.w(TAG, "Realtime frame parse error: ${e.message}")
                }
            }

            override fun onFailure(wsInstance: WebSocket, t: Throwable, response: Response?) {
                if (webSocket !== wsInstance) return
                Log.d(TAG, "Realtime socket failure: ${t.message}")
                channelJoined = false
                heartbeatJob?.cancel()
                publishConnectState()
                scheduleRealtimeReconnect()
            }

            override fun onClosed(wsInstance: WebSocket, code: Int, reason: String) {
                if (webSocket !== wsInstance) return
                channelJoined = false
                heartbeatJob?.cancel()
                publishConnectState()
                if (!stopped && session != null) {
                    scheduleRealtimeReconnect()
                }
            }
        })
        webSocket = ws
    }

    private fun disconnectRealtime(clearReconnect: Boolean = true) {
        if (clearReconnect) {
            reconnectJob?.cancel()
            reconnectJob = null
        }
        heartbeatJob?.cancel()
        heartbeatJob = null
        channelJoined = false
        val old = webSocket
        webSocket = null
        runCatching { old?.close(1000, "closed") }
    }

    private fun scheduleRealtimeReconnect() {
        if (stopped || session == null) return
        reconnectJob?.cancel()
        val delays = longArrayOf(1_500L, 3_000L, 5_000L, 10_000L)
        val waitMs = delays[reconnectAttempt.coerceAtMost(delays.lastIndex)]
        reconnectAttempt++
        reconnectJob = scope.launch {
            delay(waitMs)
            if (stopped || session == null) return@launch
            ensureValidAccessToken()
            connectRealtime()
        }
    }

    private fun startHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (isActive && session != null && !stopped) {
                delay(HEARTBEAT_INTERVAL_MS)
                val hb = JSONObject().apply {
                    put("topic", "phoenix")
                    put("event", "heartbeat")
                    put("payload", JSONObject())
                    put("ref", refCounter.getAndIncrement().toString())
                }
                runCatching { webSocket?.send(hb.toString()) }
            }
        }
    }

    private fun maybeTrackPresence(force: Boolean = false) {
        if (!channelJoined || session == null) return
        val curActive = _state.value.activeDeviceId
        val snap = runCatching { listener?.provideLocalPlaybackSnapshot() }.getOrNull()
        val isActive = (curActive.isNullOrBlank() || curActive == myDeviceId) &&
            snap?.isActivePlayer == true &&
            snap.isPlaying &&
            snap.track != null
        val key = if (isActive) "1|${snap?.track?.id.orEmpty()}" else "0|"
        if (!force && key == lastTrackedPresenceKey) return
        lastTrackedPresenceKey = key
        trackPresence(isActive, snap)
    }

    private fun trackPresence(isActive: Boolean? = null, providedSnap: LocalConnectSnapshot? = null) {
        if (!channelJoined || session == null) return
        val snap = providedSnap ?: runCatching { listener?.provideLocalPlaybackSnapshot() }.getOrNull()
        val curActive = _state.value.activeDeviceId
        val activeFlag = isActive ?: ((curActive.isNullOrBlank() || curActive == myDeviceId) &&
            snap?.isActivePlayer == true &&
            snap.isPlaying &&
            snap.track != null)
        val msg = JSONObject().apply {
            put("topic", channelTopic())
            put("event", "presence")
            put("ref", refCounter.getAndIncrement().toString())
            put("join_ref", joinRef)
            put(
                "payload",
                JSONObject().apply {
                    put("type", "presence")
                    put("event", "track")
                    put(
                        "payload",
                        JSONObject().apply {
                            put("deviceId", myDeviceId)
                            put("name", myDeviceName)
                            put("type", "ANDROID")
                            put("isActivePlayer", activeFlag)
                            put("volume", snap?.volume ?: 80)
                            put("nowPlayingTitle", if (activeFlag) snap?.track?.title?.take(120) ?: "" else "")
                            put("nowPlayingArtist", if (activeFlag) snap?.track?.artist?.take(90) ?: "" else "")
                            put("updatedAtMs", System.currentTimeMillis())
                        }
                    )
                }
            )
        }
        runCatching { webSocket?.send(msg.toString()) }
    }

    private fun sendBroadcastEvent(type: String, data: JSONObject) {
        if (!channelJoined || session == null) return
        val msgId = UUID.randomUUID().toString().replace("-", "").take(12)
        seenMsgIds.add(msgId)
        val body = JSONObject(data.toString()).apply {
            put("v", 2)
            put("msgId", msgId)
            put("type", type)
            put("senderId", myDeviceId)
            put("senderName", myDeviceName)
            put("deviceType", "ANDROID")
            put("sentAtMs", System.currentTimeMillis())
        }
        val frame = JSONObject().apply {
            put("topic", channelTopic())
            put("event", "broadcast")
            put("ref", refCounter.getAndIncrement().toString())
            put("join_ref", joinRef)
            put(
                "payload",
                JSONObject().apply {
                    put("type", "broadcast")
                    put("event", "audra_event")
                    put("payload", body)
                }
            )
        }
        runCatching { webSocket?.send(frame.toString()) }
    }

    private fun handleWsFrame(frame: JSONObject) {
        val event = frame.optString("event")
        val payload = frame.optJSONObject("payload")

        if (event == "phx_reply" && frame.optString("ref") == joinRef) {
            if (payload?.optString("status") == "ok") {
                channelJoined = true
                lastTrackedPresenceKey = ""
                maybeTrackPresence(force = true)
                val curActive = _state.value.activeDeviceId
                val snap = runCatching { listener?.provideLocalPlaybackSnapshot() }.getOrNull()
                if ((curActive.isNullOrBlank() || curActive == myDeviceId) &&
                    snap?.isActivePlayer == true &&
                    snap.isPlaying &&
                    snap.track != null
                ) {
                    broadcastPlaybackState(snap, forceRelay = false)
                } else {
                    sendBroadcastEvent(
                        "HELLO",
                        JSONObject().apply {
                            put("isActivePlayer", false)
                            put("volume", snap?.volume ?: 80)
                        }
                    )
                }
                publishConnectState()
            } else {
                val reason = payload?.optJSONObject("response")?.optString("reason").orEmpty()
                if (reason.contains("expired", true) || reason.contains("jwt", true) || reason.contains("unauthorized", true)) {
                    scope.launch {
                        if (refreshSessionToken()) connectRealtime()
                    }
                }
            }
            return
        }

        if (event == "presence_state" && payload != null) {
            peersById.clear()
            val keys = payload.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val meta = payload.optJSONObject(key)?.optJSONArray("metas")?.optJSONObject(0)
                absorbPresenceMeta(key, meta)
            }
            publishConnectState()
            return
        }

        if (event == "presence_diff" && payload != null) {
            // Phoenix Presence puts a device in BOTH `leaves` and `joins` whenever it updates presence metadata!
            // A key in `leaves` is ONLY an actual disconnect if it is NOT also in `joins`.
            val joinKeys = mutableSetOf<String>()
            payload.optJSONObject("joins")?.let { joins ->
                val keys = joins.keys()
                while (keys.hasNext()) joinKeys.add(keys.next())
            }
            val leaveKeys = mutableSetOf<String>()
            payload.optJSONObject("leaves")?.let { leaves ->
                val keys = leaves.keys()
                while (keys.hasNext()) leaveKeys.add(keys.next())
            }

            for (key in leaveKeys) {
                if (key in joinKeys) continue
                peersById.remove(key)
                if (_state.value.activeDeviceId == key) {
                    _state.update {
                        it.copy(
                            activeDeviceId = myDeviceId,
                            activeDeviceName = myDeviceName,
                            remoteIsPlaying = false
                        )
                    }
                }
            }

            var brandNewRemoteJoined = false
            payload.optJSONObject("joins")?.let { joins ->
                for (key in joinKeys) {
                    val alreadyKnown = peersById.containsKey(key) || (key in leaveKeys)
                    if (key != myDeviceId && !alreadyKnown) {
                        brandNewRemoteJoined = true
                    }
                    val meta = joins.optJSONObject(key)?.optJSONArray("metas")?.optJSONObject(0)
                    absorbPresenceMeta(key, meta)
                }
            }
            publishConnectState()

            val now = System.currentTimeMillis()
            val curActive = _state.value.activeDeviceId
            if (brandNewRemoteJoined &&
                now - lastPeerAnnounceAtMs >= 1_500L &&
                (curActive.isNullOrBlank() || curActive == myDeviceId)
            ) {
                val snap = runCatching { listener?.provideLocalPlaybackSnapshot() }.getOrNull()
                if (snap?.isActivePlayer == true && snap.isPlaying && snap.track != null) {
                    lastPeerAnnounceAtMs = now
                    broadcastPlaybackState(snap, forceRelay = false)
                }
            }
            return
        }

        if (event == "broadcast" && payload?.optString("event") == "audra_event") {
            payload.optJSONObject("payload")?.let { handleAudraBroadcast(it) }
            return
        }

        if (event == "phx_error" || event == "phx_close") {
            channelJoined = false
            publishConnectState()
            scheduleRealtimeReconnect()
        }
    }

    private fun absorbPresenceMeta(key: String, meta: JSONObject?) {
        val devId = meta?.optString("deviceId")?.takeIf { it.isNotBlank() } ?: key
        if (devId.isBlank() || devId == myDeviceId) return
        val devType = when (meta?.optString("type")?.uppercase()) {
            "ANDROID" -> ConnectDeviceType.ANDROID
            "WINDOWS" -> ConnectDeviceType.WINDOWS
            else -> ConnectDeviceType.DESKTOP
        }
        peersById[devId] = AudraConnectDevice(
            deviceId = devId,
            name = meta?.optString("name")?.takeIf { it.isNotBlank() }?.take(40) ?: "Audra Desktop",
            type = devType,
            isActivePlayer = meta?.optBoolean("isActivePlayer", false) ?: false,
            transport = ConnectTransportMode.RELAY,
            lanHost = null,
            lanPort = 0,
            volume = (meta?.optInt("volume", 80) ?: 80).coerceIn(0, 100),
            nowPlayingTitle = meta?.optString("nowPlayingTitle")?.takeIf { it.isNotBlank() },
            nowPlayingArtist = meta?.optString("nowPlayingArtist")?.takeIf { it.isNotBlank() },
            lastSeenMs = System.currentTimeMillis()
        )
    }

    private fun handleAudraBroadcast(msg: JSONObject) {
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
        val type = msg.optString("type")
        val now = System.currentTimeMillis()

        if (type == "BYE") {
            peersById.remove(senderId)
            if (_state.value.activeDeviceId == senderId) {
                _state.update { it.copy(activeDeviceId = myDeviceId, activeDeviceName = myDeviceName) }
            }
            publishConnectState()
            return
        }

        val prev = peersById[senderId]
        val peer = AudraConnectDevice(
            deviceId = senderId,
            name = senderName,
            type = devType,
            isActivePlayer = msg.optBoolean("isActivePlayer", prev?.isActivePlayer ?: false),
            transport = ConnectTransportMode.RELAY,
            lanHost = null,
            lanPort = 0,
            volume = msg.optInt("volume", prev?.volume ?: 80).coerceIn(0, 100),
            nowPlayingTitle = msg.optString("nowPlayingTitle").takeIf { it.isNotBlank() }
                ?: msg.optJSONObject("track")?.optString("title")?.takeIf { it.isNotBlank() }
                ?: prev?.nowPlayingTitle,
            nowPlayingArtist = msg.optString("nowPlayingArtist").takeIf { it.isNotBlank() }
                ?: msg.optJSONObject("track")?.optString("artist")?.takeIf { it.isNotBlank() }
                ?: prev?.nowPlayingArtist,
            lastSeenMs = now
        )
        peersById[senderId] = peer
        publishConnectState()

        when (type) {
            "HELLO" -> {
                val curActive = _state.value.activeDeviceId
                if (now - lastPeerAnnounceAtMs >= 1_500L &&
                    (curActive.isNullOrBlank() || curActive == myDeviceId)
                ) {
                    val snap = runCatching { listener?.provideLocalPlaybackSnapshot() }.getOrNull()
                    if (snap?.isActivePlayer == true && snap.isPlaying && snap.track != null) {
                        lastPeerAnnounceAtMs = now
                        broadcastPlaybackState(snap, forceRelay = false)
                    }
                }
            }
            "STATE_UPDATE" -> {
                val activeId = msg.optString("activeDeviceId").ifBlank { senderId }
                val activeName = msg.optString("activeDeviceName").ifBlank { senderName }
                val track = parseTrackWire(msg.optJSONObject("track"))
                val isPlaying = msg.optBoolean("isPlaying", false)
                val positionMs = msg.optLong("positionMs", 0L).coerceAtLeast(0L)
                val vol = msg.optInt("volume", peer.volume).coerceIn(0, 100)
                val sentAt = msg.optLong("sentAtMs", now)
                val alreadyActiveRemote = _state.value.activeDeviceId == activeId

                peersById[senderId] = peer.copy(
                    isActivePlayer = activeId == senderId && isPlaying,
                    volume = vol,
                    nowPlayingTitle = track?.title ?: peer.nowPlayingTitle,
                    nowPlayingArtist = track?.artist ?: peer.nowPlayingArtist
                )

                if (activeId == myDeviceId) {
                    publishConnectState()
                    return
                }

                // Ignore in-flight STATE_UPDATEs right after we explicitly started local play / took over
                if (now < localClaimGraceUntilMs && !alreadyActiveRemote) {
                    publishConnectState()
                    return
                }

                // Never let a paused remote device hijack activeDeviceId unless it was ALREADY our active remote device
                if (!isPlaying && !alreadyActiveRemote) {
                    publishConnectState()
                    return
                }

                if (track == null && !alreadyActiveRemote) {
                    publishConnectState()
                    return
                }

                val keepLocalVol = now - lastRemoteVolSentAtMs < 700L
                _state.update { cur ->
                    cur.copy(
                        devices = peersById.values.sortedByDescending { it.lastSeenMs },
                        activeDeviceId = activeId,
                        activeDeviceName = activeName,
                        remoteIsPlaying = isPlaying,
                        remoteVolume = if (keepLocalVol) cur.remoteVolume else vol
                    )
                }
                maybeTrackPresence(force = false)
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
                    localClaimGraceUntilMs = now + 3_500L
                    _state.update { it.copy(activeDeviceId = myDeviceId, activeDeviceName = myDeviceName) }
                } else if (targetId.isNotBlank()) {
                    localClaimGraceUntilMs = 0L
                    _state.update {
                        it.copy(
                            activeDeviceId = targetId,
                            activeDeviceName = peersById[targetId]?.name ?: senderName,
                            remoteIsPlaying = transfer.isPlaying
                        )
                    }
                }
                maybeTrackPresence(force = false)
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
            "LIKE_DELTA" -> {
                val track = parseTrackWire(msg.optJSONObject("track"))
                if (track != null) listener?.onLikeDelta(track, msg.optBoolean("isLiked", true))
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
                if (tracks.isNotEmpty()) listener?.onRecentsSynced(tracks)
            }
            "PROFILE_UPDATED" -> {
                val cur = session ?: return
                val nextName = msg.optString("displayName").trim().take(40).ifBlank { cur.displayName }
                val rawColor = msg.optString("avatarColor").trim()
                val nextColor = if (Regex("^#[0-9A-Fa-f]{6}$").matches(rawColor)) rawColor else cur.avatarColor
                val nextAvatar = when {
                    msg.isNull("avatarUrl") -> null
                    msg.has("avatarUrl") -> msg.optString("avatarUrl").takeIf { it.startsWith("https://") && it.length <= 512 }
                    else -> cur.avatarUrl
                }
                val updated = cur.copy(displayName = nextName, avatarColor = nextColor, avatarUrl = nextAvatar)
                session = updated
                listener?.onSessionUpdated(updated)
            }
        }
    }

    // =========================================================================
    // Token Refresh, PostgREST & Mapping Helpers
    // =========================================================================

    private fun scheduleTokenRefresh() {
        refreshJob?.cancel()
        val cur = session ?: return
        refreshJob = scope.launch {
            while (isActive && session != null && !stopped) {
                val waitMs = ((session?.expiresAtMs ?: 0L) - System.currentTimeMillis() - TOKEN_REFRESH_MARGIN_MS)
                    .coerceAtLeast(30_000L)
                delay(waitMs)
                if (refreshSessionToken() && channelJoined) {
                    val freshTok = session?.accessToken ?: continue
                    val refreshFrame = JSONObject().apply {
                        put("topic", channelTopic())
                        put("event", "access_token")
                        put("ref", refCounter.getAndIncrement().toString())
                        put("join_ref", joinRef)
                        put("payload", JSONObject().apply { put("access_token", freshTok) })
                    }
                    runCatching { webSocket?.send(refreshFrame.toString()) }
                }
            }
        }
    }

    private suspend fun ensureValidAccessToken(): String? {
        val cur = session ?: return null
        if (System.currentTimeMillis() < cur.expiresAtMs - 60_000L) {
            return cur.accessToken
        }
        return if (refreshSessionToken()) session?.accessToken else null
    }

    private suspend fun refreshSessionToken(): Boolean = withContext(Dispatchers.IO) {
        val cur = session ?: return@withContext false
        if (cur.refreshToken.isBlank()) return@withContext false
        runCatching {
            val req = Request.Builder()
                .url("$SUPABASE_URL/auth/v1/token?grant_type=refresh_token")
                .header("apikey", SUPABASE_PUBLISHABLE_KEY)
                .post(JSONObject().apply { put("refresh_token", cur.refreshToken) }.toString().toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext false
                val json = JSONObject(resp.body?.string().orEmpty())
                val newAccess = json.optString("access_token")
                if (newAccess.isBlank()) return@withContext false
                val newRefresh = json.optString("refresh_token").ifBlank { cur.refreshToken }
                val exp = System.currentTimeMillis() + json.optLong("expires_in", 3600L) * 1000L
                val updated = cur.copy(accessToken = newAccess, refreshToken = newRefresh, expiresAtMs = exp)
                session = updated
                listener?.onSessionUpdated(updated)
                true
            }
        }.getOrDefault(false)
    }

    private suspend fun fetchProfileFromDb(): JSONObject? {
        val tok = ensureValidAccessToken() ?: return null
        val uid = session?.userId ?: return null
        val arr = restGetArray("/rest/v1/audra_profiles?user_id=eq.$uid&limit=1", tok)
        return arr?.optJSONObject(0)
    }

    private suspend fun upsertProfileToDb(rec: CloudSessionRecord): Boolean {
        val tok = ensureValidAccessToken() ?: return false
        val row = JSONObject().apply {
            put("user_id", rec.userId)
            put("display_name", rec.displayName)
            put("avatar_color", rec.avatarColor)
            put("avatar_url", rec.avatarUrl ?: JSONObject.NULL)
            put("favorite_artists", JSONArray(rec.favoriteArtists))
        }
        return restPost(
            "/rest/v1/audra_profiles?on_conflict=user_id",
            row.toString(),
            tok,
            "resolution=merge-duplicates,return=minimal"
        )
    }

    private suspend fun upsertPlaybackStateToDb(snapshot: LocalConnectSnapshot, sentAtMs: Long) {
        val tok = ensureValidAccessToken() ?: return
        val uid = session?.userId ?: return
        val row = JSONObject().apply {
            put("user_id", uid)
            put("active_device_id", myDeviceId)
            put("active_device_name", myDeviceName)
            put("active_device_type", "ANDROID")
            put("track", snapshot.track?.let { trackToJson(it) } ?: JSONObject.NULL)
            put("is_playing", snapshot.isPlaying)
            put("position_ms", snapshot.positionMs.coerceAtLeast(0L))
            put("volume", snapshot.volume.coerceIn(0, 100))
            put("shuffle", snapshot.shuffle)
            put("repeat_mode", snapshot.repeatMode)
            put("queue_label", snapshot.queueLabel.take(80))
            put("queue", JSONArray().apply { snapshot.queue.take(35).forEach { put(trackToJson(it)) } })
            put("sent_at_ms", sentAtMs)
        }
        restPost(
            "/rest/v1/audra_playback_state?on_conflict=user_id",
            row.toString(),
            tok,
            "resolution=merge-duplicates,return=minimal"
        )
    }

    private suspend fun restGetArray(path: String, token: String): JSONArray? = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("$SUPABASE_URL$path")
                .header("apikey", SUPABASE_PUBLISHABLE_KEY)
                .header("Authorization", "Bearer $token")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                JSONArray(resp.body?.string().orEmpty())
            }
        }.getOrNull()
    }

    private suspend fun restPost(path: String, body: String, token: String, prefer: String): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url("$SUPABASE_URL$path")
                    .header("apikey", SUPABASE_PUBLISHABLE_KEY)
                    .header("Authorization", "Bearer $token")
                    .header("Prefer", prefer)
                    .post(body.toRequestBody(jsonMediaType))
                    .build()
                httpClient.newCall(req).execute().use { it.isSuccessful }
            }.getOrDefault(false)
        }

    private suspend fun restDelete(path: String, token: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("$SUPABASE_URL$path")
                .header("apikey", SUPABASE_PUBLISHABLE_KEY)
                .header("Authorization", "Bearer $token")
                .delete()
                .build()
            httpClient.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

    private fun publishConnectState() {
        val signedIn = session != null
        val devices = peersById.values.sortedByDescending { it.lastSeenMs }
        val mode = if (signedIn && channelJoined) ConnectTransportMode.RELAY else ConnectTransportMode.OFFLINE
        val status = when {
            !signedIn -> "Sign in to sync across Phone & PC"
            channelJoined && devices.isNotEmpty() -> "Audra Cloud Live • ${devices.first().name}"
            channelJoined -> "Audra Cloud Live • Open Audra Desktop to connect"
            else -> "Connecting to Audra Cloud…"
        }
        _state.update { cur ->
            cur.copy(
                isPaired = signedIn,
                pairCode = if (signedIn) session?.email.orEmpty() else "",
                transport = mode,
                lanConnected = false,
                relayConnected = signedIn && channelJoined,
                devices = devices,
                statusText = status
            )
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

    private fun rowToTrackWire(row: JSONObject?): ConnectTrackWire? {
        if (row == null) return null
        val title = row.optString("title").trim().take(140)
        if (title.isBlank()) return null
        val vid = row.optString("youtube_video_id").trim().takeIf { VIDEO_ID_REGEX.matches(it) }
        val id = row.optString("track_id").trim().ifBlank { if (vid != null) "yt_$vid" else "cn_${title.hashCode()}" }
        return ConnectTrackWire(
            id = id,
            title = title,
            artist = row.optString("artist", "Unknown Artist").trim().take(100),
            album = row.optString("album", "Audra").trim().take(100),
            durationSec = row.optInt("duration_sec", 210).coerceIn(0, 36_000),
            youtubeVideoId = vid,
            artworkUrl = sanitizeArtworkUrl(row.optString("artwork_url"))
        )
    }

    private fun parseTrackWire(obj: JSONObject?): ConnectTrackWire? {
        if (obj == null) return null
        val title = obj.optString("title").trim().take(140)
        if (title.isBlank()) return null
        val vid = obj.optString("youtubeVideoId").trim().takeIf { VIDEO_ID_REGEX.matches(it) }
        val id = obj.optString("id").trim().ifBlank { if (vid != null) "yt_$vid" else "cn_${title.hashCode()}" }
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
            for (i in 0 until arr.length().coerceAtMost(120)) {
                parseTrackWire(arr.optJSONObject(i))?.let { add(it) }
            }
        }
    }

    private fun parseStringArray(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                arr.optString(i).trim().takeIf { it.isNotBlank() }?.let { add(it) }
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

    private fun extractAuthError(json: JSONObject?, fallback: String): String {
        val raw = listOf("msg", "error_description", "message", "error")
            .firstNotNullOfOrNull { json?.optString(it)?.takeIf { s -> s.isNotBlank() } }
            .orEmpty()
        if (raw.isBlank()) return fallback
        return when {
            raw.contains("Invalid login credentials", true) -> "Incorrect email or password."
            raw.contains("Email not confirmed", true) -> "Please confirm your email inbox link before logging in."
            raw.contains("User already registered", true) -> "An account with this email already exists — try logging in."
            else -> raw
        }
    }
}
