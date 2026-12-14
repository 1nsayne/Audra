package com.audra.music.data.remote

import okhttp3.Request
import java.security.MessageDigest

object YouTubeAuthHelper {

    const val YT_MUSIC_ORIGIN = "https://music.youtube.com"

    fun extractSapisid(cookie: String?): String? {
        if (cookie.isNullOrBlank()) return null
        val map = parseCookieMap(cookie)
        return map["SAPISID"]
            ?: map["__Secure-3PAPISID"]
            ?: map["__Secure-1PAPISID"]
    }

    fun isValidAuthCookie(cookie: String?): Boolean {
        if (cookie.isNullOrBlank()) return false
        val map = parseCookieMap(cookie)
        val hasSapisid = !map["SAPISID"].isNullOrBlank() ||
            !map["__Secure-3PAPISID"].isNullOrBlank() ||
            !map["__Secure-1PAPISID"].isNullOrBlank()
        val hasSession = !map["SID"].isNullOrBlank() ||
            !map["__Secure-3PSID"].isNullOrBlank() ||
            !map["__Secure-1PSID"].isNullOrBlank() ||
            !map["LOGIN_INFO"].isNullOrBlank()
        return hasSapisid && hasSession
    }

    fun buildSapisidHash(cookie: String, origin: String = YT_MUSIC_ORIGIN): String? {
        val sapisid = extractSapisid(cookie) ?: return null
        val unixSec = System.currentTimeMillis() / 1000L
        val payload = "$unixSec $sapisid $origin"
        val digest = MessageDigest.getInstance("SHA-1").digest(payload.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }
        return "SAPISIDHASH ${unixSec}_$hex"
    }

    fun Request.Builder.applyYouTubeMusicAuth(cookie: String?): Request.Builder {
        if (cookie.isNullOrBlank()) return this
        header("Cookie", cookie)
        header("X-Origin", YT_MUSIC_ORIGIN)
        header("X-Goog-AuthUser", "0")
        buildSapisidHash(cookie)?.let { hash ->
            header("Authorization", hash)
        }
        return this
    }

    fun mergeCookies(vararg cookieStrings: String?): String {
        val merged = linkedMapOf<String, String>()
        for (raw in cookieStrings) {
            if (raw.isNullOrBlank()) continue
            parseCookieMap(raw).forEach { (k, v) -> merged[k] = v }
        }
        return merged.entries.joinToString("; ") { "${it.key}=${it.value}" }
    }

    private fun parseCookieMap(cookie: String): Map<String, String> {
        val out = linkedMapOf<String, String>()
        cookie.split(";").forEach { part ->
            val trimmed = part.trim()
            val eqIdx = trimmed.indexOf('=')
            if (eqIdx > 0) {
                val k = trimmed.substring(0, eqIdx).trim()
                val v = trimmed.substring(eqIdx + 1).trim()
                if (k.isNotEmpty()) out[k] = v
            }
        }
        return out
    }
}
