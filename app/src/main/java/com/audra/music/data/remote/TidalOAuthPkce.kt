package com.audra.music.data.remote

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

data class TidalOAuthResult(
    val accessToken: String,
    val refreshToken: String,
    val expiresInSec: Long,
    val displayName: String,
    val countryCode: String
)

/**
 * Official TIDAL Developer Platform OAuth 2.1 + PKCE sign-in helper.
 * Uses documented endpoints (`login.tidal.com/authorize`, `auth.tidal.com/v1/oauth2/token`,
 * `openapi.tidal.com/v2/users/me`). Stores OAuth tokens only — never passwords.
 */
class TidalOAuthPkce(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
) {
    companion object {
        const val REDIRECT_URI = "audra://tidal-callback"
        private const val AUTHORIZE_URL = "https://login.tidal.com/authorize"
        private const val TOKEN_URL = "https://auth.tidal.com/v1/oauth2/token"
        private const val USER_ME_URL = "https://openapi.tidal.com/v2/users/me"
        private const val SCOPES = "user.read playlists.read collection.read"
    }

    @Volatile
    private var pendingVerifier: String? = null

    @Volatile
    private var pendingState: String? = null

    @Volatile
    private var pendingClientId: String? = null

    fun launchBrowserSignIn(context: Context, rawClientId: String): Result<Unit> {
        val clientId = rawClientId.trim()
        if (clientId.length < 8) {
            return Result.failure(
                IllegalArgumentException("Enter your TIDAL Client ID from developer.tidal.com first")
            )
        }
        return runCatching {
            val verifier = generateRandomUrlSafe(64)
            val challenge = sha256Base64Url(verifier)
            val state = generateRandomUrlSafe(24)
            pendingVerifier = verifier
            pendingState = state
            pendingClientId = clientId

            val authUri = Uri.parse(AUTHORIZE_URL).buildUpon()
                .appendQueryParameter("response_type", "code")
                .appendQueryParameter("client_id", clientId)
                .appendQueryParameter("redirect_uri", REDIRECT_URI)
                .appendQueryParameter("scope", SCOPES)
                .appendQueryParameter("code_challenge_method", "S256")
                .appendQueryParameter("code_challenge", challenge)
                .appendQueryParameter("state", state)
                .build()

            val intent = Intent(Intent.ACTION_VIEW, authUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    suspend fun exchangeCallbackUri(uri: Uri, fallbackClientId: String): Result<TidalOAuthResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val err = uri.getQueryParameter("error")
                if (!err.isNullOrBlank()) {
                    val desc = uri.getQueryParameter("error_description").orEmpty()
                    error("TIDAL sign-in cancelled: ${desc.ifBlank { err }}")
                }
                val code = uri.getQueryParameter("code").orEmpty()
                if (code.isBlank()) error("Missing authorization code from TIDAL")

                val returnedState = uri.getQueryParameter("state")
                if (!pendingState.isNullOrBlank() && returnedState != pendingState) {
                    error("OAuth state mismatch — please try signing in again")
                }

                val verifier = pendingVerifier ?: error("PKCE verifier expired — please try signing in again")
                val clientId = (pendingClientId ?: fallbackClientId).trim()
                if (clientId.isBlank()) error("Missing TIDAL Client ID")

                pendingVerifier = null
                pendingState = null

                val form = FormBody.Builder()
                    .add("grant_type", "authorization_code")
                    .add("client_id", clientId)
                    .add("code", code)
                    .add("redirect_uri", REDIRECT_URI)
                    .add("code_verifier", verifier)
                    .build()

                val tokenReq = Request.Builder()
                    .url(TOKEN_URL)
                    .post(form)
                    .build()

                val tokenJson = httpClient.newCall(tokenReq).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        val msg = runCatching {
                            JSONObject(body).optString("error_description")
                                .ifBlank { JSONObject(body).optString("error") }
                        }.getOrDefault("")
                        error(msg.ifBlank { "TIDAL token exchange failed (HTTP ${resp.code})" })
                    }
                    JSONObject(body)
                }

                val accessToken = tokenJson.optString("access_token")
                if (accessToken.isBlank()) error("Empty access token from TIDAL")
                val refreshToken = tokenJson.optString("refresh_token")
                val expiresIn = tokenJson.optLong("expires_in", 3600L)

                var displayName = "TIDAL Member"
                var countryCode = "US"
                runCatching {
                    val meReq = Request.Builder()
                        .url(USER_ME_URL)
                        .header("Authorization", "Bearer $accessToken")
                        .header("Accept", "application/vnd.api+json")
                        .get()
                        .build()
                    httpClient.newCall(meReq).execute().use { r ->
                        if (r.isSuccessful) {
                            val attrs = JSONObject(r.body?.string().orEmpty())
                                .optJSONObject("data")
                                ?.optJSONObject("attributes")
                            if (attrs != null) {
                                displayName = attrs.optString("username")
                                    .ifBlank { attrs.optString("firstName") }
                                    .ifBlank { attrs.optString("email").substringBefore("@") }
                                    .ifBlank { displayName }
                                countryCode = attrs.optString("country").ifBlank { countryCode }
                            }
                        }
                    }
                }

                TidalOAuthResult(
                    accessToken = accessToken,
                    refreshToken = refreshToken,
                    expiresInSec = expiresIn,
                    displayName = displayName,
                    countryCode = countryCode
                )
            }
        }

    private fun generateRandomUrlSafe(byteCount: Int): String {
        val bytes = ByteArray(byteCount)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    private fun sha256Base64Url(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.US_ASCII))
        return Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }
}
