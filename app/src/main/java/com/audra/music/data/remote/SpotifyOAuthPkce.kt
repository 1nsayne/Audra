package com.audra.music.data.remote

import android.net.Uri
import android.util.Base64
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

data class SpotifyPkceTokens(
    val accessToken: String,
    val refreshToken: String?,
    val expiresInSec: Int
)

/**
 * Official Spotify OAuth 2.0 Authorization Code with PKCE flow for Android.
 * Opens in the user's real external browser (Chrome / Spotify app) and returns
 * automatically to Audra via `audra://spotify-callback`.
 */
class SpotifyOAuthPkce(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    companion object {
        private const val TAG = "AudraSpotifyPKCE"
        const val REDIRECT_URI = "audra://spotify-callback"
        private const val AUTH_ENDPOINT = "https://accounts.spotify.com/authorize"
        private const val TOKEN_ENDPOINT = "https://accounts.spotify.com/api/token"
        private const val SCOPES =
            "playlist-read-private playlist-read-collaborative user-library-read user-read-private"
    }

    @Volatile
    private var pendingVerifier: String? = null

    @Volatile
    private var pendingState: String? = null

    @Volatile
    private var pendingClientId: String? = null

    fun buildAuthorizeUrl(clientId: String): String {
        val cleanId = clientId.trim()
        val verifier = generateRandomUrlSafe(64)
        val state = generateRandomUrlSafe(18)
        val digest = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
        val challenge = Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)

        pendingVerifier = verifier
        pendingState = state
        pendingClientId = cleanId

        return Uri.parse(AUTH_ENDPOINT).buildUpon()
            .appendQueryParameter("client_id", cleanId)
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("redirect_uri", REDIRECT_URI)
            .appendQueryParameter("code_challenge_method", "S256")
            .appendQueryParameter("code_challenge", challenge)
            .appendQueryParameter("state", state)
            .appendQueryParameter("scope", SCOPES)
            .build()
            .toString()
    }

    suspend fun exchangeCallbackUri(uri: Uri, fallbackClientId: String?): Result<SpotifyPkceTokens> =
        withContext(Dispatchers.IO) {
            val error = uri.getQueryParameter("error")
            if (!error.isNullOrBlank()) {
                return@withContext Result.failure(IllegalStateException("Spotify declined access ($error)"))
            }
            val code = uri.getQueryParameter("code")
                ?: return@withContext Result.failure(IllegalStateException("Missing Spotify authorization code"))
            val state = uri.getQueryParameter("state")
            val expectedState = pendingState
                ?: return@withContext Result.failure(IllegalStateException("PKCE session expired — please tap Sign In again"))
            if (state.isNullOrBlank() || state != expectedState) {
                return@withContext Result.failure(IllegalStateException("Spotify state mismatch — please try again"))
            }
            val verifier = pendingVerifier
                ?: return@withContext Result.failure(IllegalStateException("PKCE session expired — please tap Sign In again"))
            val clientId = (pendingClientId ?: fallbackClientId)?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: return@withContext Result.failure(IllegalStateException("Missing Spotify Client ID"))

            pendingVerifier = null
            pendingState = null

            runCatching {
                val form = FormBody.Builder()
                    .add("client_id", clientId)
                    .add("grant_type", "authorization_code")
                    .add("code", code)
                    .add("redirect_uri", REDIRECT_URI)
                    .add("code_verifier", verifier)
                    .build()

                val req = Request.Builder()
                    .url(TOKEN_ENDPOINT)
                    .post(form)
                    .header("Accept", "application/json")
                    .build()

                httpClient.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        Log.w(TAG, "Token exchange failed with HTTP ${resp.code}")
                        val desc = runCatching {
                            JSONObject(raw).optString("error_description").ifBlank {
                                JSONObject(raw).optString("error")
                            }
                        }.getOrNull().orEmpty()
                        error(desc.ifBlank { "Spotify token exchange failed (HTTP ${resp.code})" })
                    }
                    val json = JSONObject(raw)
                    val access = json.optString("access_token")
                    if (access.isBlank()) error("Spotify returned empty access token")
                    SpotifyPkceTokens(
                        accessToken = access,
                        refreshToken = json.optString("refresh_token").takeIf { it.isNotBlank() },
                        expiresInSec = json.optInt("expires_in", 3600)
                    )
                }
            }
        }

    suspend fun refreshAccessToken(clientId: String, refreshToken: String): SpotifyPkceTokens? =
        withContext(Dispatchers.IO) {
            runCatching {
                val form = FormBody.Builder()
                    .add("client_id", clientId.trim())
                    .add("grant_type", "refresh_token")
                    .add("refresh_token", refreshToken.trim())
                    .build()

                val req = Request.Builder()
                    .url(TOKEN_ENDPOINT)
                    .post(form)
                    .header("Accept", "application/json")
                    .build()

                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val json = JSONObject(resp.body?.string().orEmpty())
                    val access = json.optString("access_token").takeIf { it.isNotBlank() } ?: return@use null
                    SpotifyPkceTokens(
                        accessToken = access,
                        refreshToken = json.optString("refresh_token").takeIf { it.isNotBlank() } ?: refreshToken,
                        expiresInSec = json.optInt("expires_in", 3600)
                    )
                }
            }.getOrNull()
        }

    private fun generateRandomUrlSafe(byteCount: Int): String {
        val bytes = ByteArray(byteCount)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
    }
}
