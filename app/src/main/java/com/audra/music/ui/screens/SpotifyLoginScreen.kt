package com.audra.music.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.util.Log
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.audra.music.ui.theme.AudraGlassBorder
import com.audra.music.ui.theme.AudraObsidian
import com.audra.music.ui.theme.AudraSurface
import com.audra.music.ui.theme.AudraSurfaceElevated
import com.audra.music.ui.theme.AudraTextPrimary
import com.audra.music.ui.theme.AudraTextSecondary
import com.audra.music.ui.theme.AudraTextTertiary
import kotlinx.coroutines.delay

private const val TAG = "AudraSpotifyLogin"
private const val SPOTIFY_LOGIN_URL =
    "https://accounts.spotify.com/en/login?continue=https%3A%2F%2Fopen.spotify.com%2F"
private const val SPOTIFY_WEB_PLAYER_URL = "https://open.spotify.com/"

private const val SPOTIFY_MOBILE_UA =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Mobile Safari/537.36"
private const val SPOTIFY_DESKTOP_UA =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36"

private val SpotifyGreen = Color(0xFF1DB954)

/**
 * Hooks Spotify Web Player's fetch/XHR calls and page config scripts so Audra captures
 * the Web Player's live TOTP-authorized Bearer access token automatically.
 */
private const val INSTALL_SPOTIFY_HOOKS_JS = """
(function() {
  try {
    function reportBearer(raw) {
      if (!raw || typeof raw !== 'string') return;
      var t = raw.trim();
      if (t.toLowerCase().indexOf('bearer ') === 0) {
        t = t.substring(7).trim();
      }
      if (t.length > 40 && window.AudraSpotifyBridge) {
        window.AudraSpotifyBridge.onAccessToken(t);
      }
    }

    // Check embedded <script id="session"> if present
    try {
      var s = document.getElementById('session');
      if (s && s.textContent) {
        var parsed = JSON.parse(s.textContent);
        if (parsed && parsed.accessToken && parsed.isAnonymous === false) {
          reportBearer(parsed.accessToken);
        }
      }
    } catch (e) {}

    if (window.__audraSpotifyHooked) return;
    window.__audraSpotifyHooked = true;

    // 1. Intercept window.fetch headers and token JSON responses
    if (window.fetch) {
      var origFetch = window.fetch;
      window.fetch = function(input, init) {
        try {
          if (init && init.headers) {
            var h = init.headers;
            if (typeof Headers !== 'undefined' && h instanceof Headers) {
              reportBearer(h.get('authorization') || h.get('Authorization'));
            } else if (Array.isArray(h)) {
              for (var i = 0; i < h.length; i++) {
                if (h[i] && h[i][0] && String(h[i][0]).toLowerCase() === 'authorization') {
                  reportBearer(h[i][1]);
                }
              }
            } else if (typeof h === 'object') {
              reportBearer(h.Authorization || h.authorization);
            }
          }
          if (input && typeof input === 'object' && input.headers && typeof input.headers.get === 'function') {
            reportBearer(input.headers.get('authorization') || input.headers.get('Authorization'));
          }
        } catch (e) {}

        var p = origFetch.apply(this, arguments);
        try {
          var reqUrl = typeof input === 'string' ? input : (input && input.url ? input.url : '');
          if (reqUrl.indexOf('token') !== -1 || reqUrl.indexOf('spotify.com') !== -1) {
            p.then(function(res) {
              try {
                if (res && res.clone && reqUrl.indexOf('token') !== -1) {
                  res.clone().text().then(function(txt) {
                    if (txt && txt.indexOf('accessToken') !== -1) {
                      var j = JSON.parse(txt);
                      if (j && j.accessToken && j.isAnonymous !== true) {
                        reportBearer(j.accessToken);
                      }
                    }
                  }).catch(function(){});
                }
              } catch (e) {}
            }).catch(function(){});
          }
        } catch (e) {}
        return p;
      };
    }

    // 2. Intercept XMLHttpRequest Authorization header
    var origSetHeader = XMLHttpRequest.prototype.setRequestHeader;
    XMLHttpRequest.prototype.setRequestHeader = function(name, value) {
      try {
        if (name && name.toLowerCase() === 'authorization') {
          reportBearer(value);
        }
      } catch (e) {}
      return origSetHeader.apply(this, arguments);
    };
  } catch (e) {}
})();
"""

private fun extractSpDcCookie(cm: CookieManager): String? {
    val urls = listOf(
        "https://open.spotify.com",
        "https://spotify.com",
        "https://accounts.spotify.com"
    )
    for (url in urls) {
        val raw = cm.getCookie(url).orEmpty()
        val spDc = raw.split(";")
            .map { it.trim() }
            .firstOrNull { it.startsWith("sp_dc=") }
            ?.substringAfter("sp_dc=")
            ?.takeIf { it.length > 20 }
        if (spDc != null) return spDc
    }
    return null
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SpotifyLoginScreen(
    onLoginSuccess: (spDc: String?, accessToken: String?) -> Unit,
    onImportLinkInstead: () -> Unit,
    onDismiss: () -> Unit
) {
    var progress by remember { mutableFloatStateOf(0.15f) }
    var captured by remember { mutableStateOf(false) }
    var foundSpDc by remember { mutableStateOf<String?>(null) }
    var foundAccessToken by remember { mutableStateOf<String?>(null) }
    var bootedDesktopPlayer by remember { mutableStateOf(false) }
    var spDcSeenTicks by remember { mutableStateOf(0) }
    var statusText by remember { mutableStateOf("Sign in once • Playback uses YouTube Music") }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    fun tryFinalize(spDc: String?, token: String?) {
        if (captured) return
        if (!spDc.isNullOrBlank() && !token.isNullOrBlank()) {
            captured = true
            statusText = "Connected! Loading playlists..."
            Log.d(TAG, "Captured both sp_dc and live Spotify Bearer token!")
            onLoginSuccess(spDc, token)
        }
    }

    // Periodic poll for sp_dc cookie & Web Player Bearer token
    LaunchedEffect(captured, webViewRef) {
        val cm = CookieManager.getInstance()
        while (!captured) {
            delay(1000L)
            val wv = webViewRef ?: continue
            cm.flush()
            val spDc = extractSpDcCookie(cm)
            if (spDc != null) {
                foundSpDc = spDc
                spDcSeenTicks++
                if (!bootedDesktopPlayer) {
                    bootedDesktopPlayer = true
                    statusText = "Signed in! Loading your Spotify playlists..."
                    Log.d(TAG, "sp_dc detected — switching to Desktop Web Player to capture Bearer token")
                    wv.settings.userAgentString = SPOTIFY_DESKTOP_UA
                    wv.loadUrl(SPOTIFY_WEB_PLAYER_URL)
                } else {
                    wv.evaluateJavascript(INSTALL_SPOTIFY_HOOKS_JS, null)
                }
                if (foundAccessToken != null) {
                    tryFinalize(spDc, foundAccessToken)
                } else if (spDcSeenTicks >= 8) {
                    // Graceful fallback if Web Player took too long to issue API calls
                    captured = true
                    Log.w(TAG, "Timeout waiting for Web Player Bearer token; proceeding with sp_dc")
                    onLoginSuccess(spDc, null)
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.stopLoading()
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AudraObsidian)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .background(AudraSurface)
                .padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = AudraTextPrimary)
            }
            Spacer(modifier = Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Connect Spotify",
                    style = MaterialTheme.typography.titleMedium,
                    color = AudraTextPrimary
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = AudraTextSecondary
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(SpotifyGreen.copy(alpha = 0.18f))
                    .clickable(onClick = onImportLinkInstead)
                    .padding(horizontal = 11.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "Paste Link",
                    style = MaterialTheme.typography.labelLarge,
                    color = SpotifyGreen
                )
            }
        }

        if (progress < 1f) {
            LinearProgressIndicator(
                progress = { progress },
                color = SpotifyGreen,
                trackColor = AudraSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
            )
        }

        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                val cm = CookieManager.getInstance()
                cm.setAcceptCookie(true)

                WebView(context).apply {
                    webViewRef = this
                    cm.setAcceptThirdPartyCookies(this, true)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.databaseEnabled = true
                    settings.javaScriptCanOpenWindowsAutomatically = true
                    settings.setSupportMultipleWindows(false)
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    settings.userAgentString = SPOTIFY_MOBILE_UA

                    addJavascriptInterface(
                        object {
                            @JavascriptInterface
                            fun onAccessToken(token: String) {
                                val clean = token.trim()
                                if (clean.length > 40) {
                                    post {
                                        foundAccessToken = clean
                                        cm.flush()
                                        val spDc = foundSpDc ?: extractSpDcCookie(cm)
                                        if (spDc != null) {
                                            foundSpDc = spDc
                                            tryFinalize(spDc, clean)
                                        }
                                    }
                                }
                            }
                        },
                        "AudraSpotifyBridge"
                    )

                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            progress = (newProgress / 100f).coerceIn(0.05f, 1f)
                        }
                    }

                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            val url = request?.url?.toString().orEmpty()
                            // Never let Spotify kick out of WebView to spotify:// or intent://
                            if (url.startsWith("spotify://") || url.startsWith("intent://") || url.startsWith("market://")) {
                                Log.d(TAG, "Blocked external Spotify redirect: $url")
                                return true
                            }
                            if (url.contains("open.spotify.com") && !bootedDesktopPlayer) {
                                cm.flush()
                                val spDc = extractSpDcCookie(cm)
                                if (spDc != null) {
                                    foundSpDc = spDc
                                    bootedDesktopPlayer = true
                                    statusText = "Signed in! Loading your Spotify playlists..."
                                    view?.settings?.userAgentString = SPOTIFY_DESKTOP_UA
                                    view?.loadUrl(SPOTIFY_WEB_PLAYER_URL)
                                    return true
                                }
                            }
                            return false
                        }

                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            super.onPageStarted(view, url, favicon)
                            if (url != null && url.contains("open.spotify.com")) {
                                view?.evaluateJavascript(INSTALL_SPOTIFY_HOOKS_JS, null)
                            }
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            if (url != null && url.contains("open.spotify.com")) {
                                view?.evaluateJavascript(INSTALL_SPOTIFY_HOOKS_JS, null)
                            }
                            cm.flush()
                            val spDc = extractSpDcCookie(cm)
                            if (spDc != null) {
                                foundSpDc = spDc
                                if (!bootedDesktopPlayer && (url == null || !url.contains("accounts.google.com"))) {
                                    bootedDesktopPlayer = true
                                    statusText = "Signed in! Loading your Spotify playlists..."
                                    view?.settings?.userAgentString = SPOTIFY_DESKTOP_UA
                                    view?.loadUrl(SPOTIFY_WEB_PLAYER_URL)
                                } else {
                                    tryFinalize(spDc, foundAccessToken)
                                }
                            }
                        }

                        override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                            super.doUpdateVisitedHistory(view, url, isReload)
                            if (url != null && url.contains("open.spotify.com")) {
                                view?.evaluateJavascript(INSTALL_SPOTIFY_HOOKS_JS, null)
                            }
                        }
                    }

                    // If user is already signed in from an earlier session, jump right into Web Player
                    val existingSpDc = extractSpDcCookie(cm)
                    if (existingSpDc != null) {
                        foundSpDc = existingSpDc
                        bootedDesktopPlayer = true
                        statusText = "Session found! Loading playlists..."
                        settings.userAgentString = SPOTIFY_DESKTOP_UA
                        loadUrl(SPOTIFY_WEB_PLAYER_URL)
                    } else {
                        loadUrl(SPOTIFY_LOGIN_URL)
                    }
                }
            }
        )
    }
}

@Composable
fun SpotifyImportPlaylistDialog(
    onDismiss: () -> Unit,
    onImportLink: (String) -> Unit
) {
    var link by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AudraSurfaceElevated,
        titleContentColor = AudraTextPrimary,
        textContentColor = AudraTextSecondary,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Import Spotify Playlist", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Paste any public Spotify playlist or album link (e.g. https://open.spotify.com/playlist/...). Audra loads all tracks and plays them via YouTube Music.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = link,
                    onValueChange = { link = it },
                    label = { Text("Spotify playlist or album URL") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SpotifyGreen,
                        unfocusedBorderColor = AudraGlassBorder,
                        focusedTextColor = AudraTextPrimary,
                        unfocusedTextColor = AudraTextPrimary,
                        focusedLabelColor = SpotifyGreen,
                        unfocusedLabelColor = AudraTextSecondary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val ready = link.trim().isNotEmpty()
            TextButton(
                enabled = ready,
                onClick = { onImportLink(link.trim()) }
            ) {
                Text(
                    "Import",
                    color = if (ready) SpotifyGreen else AudraTextTertiary,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = AudraTextSecondary)
            }
        }
    )
}
