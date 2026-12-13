package com.audra.music.data.integrations

import android.util.Base64
import android.util.Log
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
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.spec.MGF1ParameterSpec
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.spec.OAEPParameterSpec
import javax.crypto.spec.PSource

data class DiscordRemoteAuthState(
    val active: Boolean = false,
    val authUrl: String? = null,
    val statusText: String = "",
    val error: String? = null
)

/**
 * Implements Discord's official Remote Auth v2 WebSocket handshake
 * (`wss://remote-auth-gateway.discord.gg/?v=2`).
 *
 * Generates an ephemeral RSA-2048 keypair, completes `nonce_proof`, receives a
 * `https://discord.com/ra/<fingerprint>` link that opens directly inside the user's
 * installed Discord Android app ("Yes, log me in"), and decrypts the returned session token.
 */
class DiscordRemoteAuthClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()
) {
    companion object {
        private const val TAG = "AudraDiscordRA"
        private const val RA_WS_URL = "wss://remote-auth-gateway.discord.gg/?v=2"
        private const val RA_LOGIN_URL = "https://discord.com/api/v9/users/@me/remote-auth/login"
        private const val ORIGIN = "https://discord.com"
        private const val UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(DiscordRemoteAuthState())
    val state: StateFlow<DiscordRemoteAuthState> = _state.asStateFlow()

    private var webSocket: WebSocket? = null
    private var heartbeatJob: Job? = null
    private var keyPair: KeyPair? = null

    fun start(
        onAuthUrlReady: (String) -> Unit,
        onTokenCaptured: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        cancel()
        _state.value = DiscordRemoteAuthState(
            active = true,
            statusText = "Connecting to Discord..."
        )

        scope.launch {
            val kp = runCatching {
                KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
            }.getOrElse { e ->
                Log.e(TAG, "RSA keygen failed", e)
                fail("Could not initialize Discord handshake", onError)
                return@launch
            }
            keyPair = kp
            val spkiBase64 = Base64.encodeToString(kp.public.encoded, Base64.NO_WRAP)

            val req = Request.Builder()
                .url(RA_WS_URL)
                .header("Origin", ORIGIN)
                .header("User-Agent", UA)
                .build()

            webSocket = httpClient.newWebSocket(req, object : WebSocketListener() {
                override fun onMessage(webSocket: WebSocket, text: String) {
                    runCatching {
                        val json = JSONObject(text)
                        val op = json.optString("op")
                        Log.d(TAG, "RA op=$op")
                        when (op) {
                            "hello" -> {
                                val intervalMs = json.optLong("heartbeat_interval", 41250L)
                                startHeartbeat(webSocket, intervalMs)
                                val initMsg = JSONObject().apply {
                                    put("op", "init")
                                    put("encoded_public_key", spkiBase64)
                                }
                                webSocket.send(initMsg.toString())
                            }

                            "nonce_proof" -> {
                                val encNonce = json.optString("encrypted_nonce")
                                val decrypted = decryptOaepSha256(kp, encNonce)
                                val hash = MessageDigest.getInstance("SHA-256").digest(decrypted)
                                val proof = Base64.encodeToString(
                                    hash,
                                    Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP
                                )
                                val resp = JSONObject().apply {
                                    put("op", "nonce_proof")
                                    put("proof", proof)
                                }
                                webSocket.send(resp.toString())
                            }

                            "pending_remote_init" -> {
                                val fp = json.optString("fingerprint")
                                if (fp.isNotBlank()) {
                                    val url = "https://discord.com/ra/$fp"
                                    Log.d(TAG, "Remote Auth URL ready: $url")
                                    _state.value = DiscordRemoteAuthState(
                                        active = true,
                                        authUrl = url,
                                        statusText = "Tap \"Yes, log me in\" in Discord, then return to Audra"
                                    )
                                    onAuthUrlReady(url)
                                }
                            }

                            "pending_ticket" -> {
                                _state.value = _state.value.copy(
                                    statusText = "Waiting for you to confirm in Discord..."
                                )
                            }

                            "pending_login" -> {
                                val ticket = json.optString("ticket")
                                if (ticket.isNotBlank()) {
                                    _state.value = _state.value.copy(
                                        statusText = "Finishing Discord connection..."
                                    )
                                    scope.launch {
                                        exchangeTicketForToken(kp, ticket, onTokenCaptured, onError)
                                    }
                                }
                            }

                            "cancel" -> {
                                fail("Sign-in cancelled in Discord", onError)
                            }
                        }
                    }.onFailure { e ->
                        Log.e(TAG, "Remote Auth error", e)
                        fail("Discord handshake failed: ${e.message}", onError)
                    }
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    Log.w(TAG, "RA WebSocket failure: ${t.message}")
                    if (_state.value.active) {
                        fail("Lost connection to Discord — please try again", onError)
                    }
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    heartbeatJob?.cancel()
                    if (_state.value.active && code != 1000) {
                        fail("Discord login timed out — tap to try again", onError)
                    }
                }
            })
        }
    }

    private fun startHeartbeat(ws: WebSocket, intervalMs: Long) {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (isActive) {
                delay(intervalMs)
                ws.send("""{"op":"heartbeat"}""")
            }
        }
    }

    private fun exchangeTicketForToken(
        kp: KeyPair,
        ticket: String,
        onTokenCaptured: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        runCatching {
            val bodyJson = JSONObject().apply { put("ticket", ticket) }.toString()
            val req = Request.Builder()
                .url(RA_LOGIN_URL)
                .post(bodyJson.toRequestBody("application/json".toMediaType()))
                .header("Origin", ORIGIN)
                .header("Referer", "https://discord.com/login")
                .header("User-Agent", UA)
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    Log.w(TAG, "remote-auth/login HTTP ${resp.code}: $raw")
                    fail("Discord rejected login ticket (HTTP ${resp.code})", onError)
                    return
                }
                val encToken = JSONObject(raw).optString("encrypted_token")
                if (encToken.isBlank()) {
                    fail("Discord did not return a session token", onError)
                    return
                }
                val tokenBytes = decryptOaepSha256(kp, encToken)
                val token = String(tokenBytes, Charsets.UTF_8).trim()
                if (token.length < 24) {
                    fail("Received invalid Discord token", onError)
                    return
                }
                Log.d(TAG, "Successfully decrypted Discord Remote Auth token!")
                cancel()
                onTokenCaptured(token)
            }
        }.onFailure { e ->
            Log.e(TAG, "exchangeTicketForToken failed", e)
            fail("Could not complete Discord sign-in", onError)
        }
    }

    private fun decryptOaepSha256(kp: KeyPair, base64Ciphertext: String): ByteArray {
        val encrypted = Base64.decode(base64Ciphertext, Base64.DEFAULT)
        val cipher = Cipher.getInstance("RSA/ECB/OAEPPadding")
        val spec = OAEPParameterSpec(
            "SHA-256",
            "MGF1",
            MGF1ParameterSpec.SHA256,
            PSource.PSpecified.DEFAULT
        )
        cipher.init(Cipher.DECRYPT_MODE, kp.private, spec)
        return cipher.doFinal(encrypted)
    }

    private fun fail(message: String, onError: (String) -> Unit) {
        heartbeatJob?.cancel()
        heartbeatJob = null
        runCatching { webSocket?.close(1000, "failed") }
        webSocket = null
        _state.value = DiscordRemoteAuthState(active = false, error = message)
        onError(message)
    }

    fun cancel() {
        heartbeatJob?.cancel()
        heartbeatJob = null
        runCatching { webSocket?.close(1000, "done") }
        webSocket = null
        keyPair = null
        _state.value = DiscordRemoteAuthState(active = false)
    }
}
