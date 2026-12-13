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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.audra.music.ui.theme.AudraAccentViolet
import com.audra.music.ui.theme.AudraObsidian
import com.audra.music.ui.theme.AudraSurface
import com.audra.music.ui.theme.AudraTextPrimary
import com.audra.music.ui.theme.AudraTextSecondary
import kotlinx.coroutines.delay

private const val TAG = "AudraDiscordLogin"
private const val DISCORD_LOGIN_URL = "https://discord.com/login"
private const val DISCORD_UA =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Mobile Safari/537.36"

/**
 * Installs JS interceptors on XHR, fetch, and auth responses so the moment Discord
 * logs in (SPA navigation without full page reload) or sends any authenticated API call,
 * the token is forwarded immediately to AudraDiscordBridge.
 */
private const val INSTALL_DISCORD_HOOKS_JS = """
(function() {
  try {
    if (window.__audraDiscordHooked) return;
    window.__audraDiscordHooked = true;

    function reportToken(raw) {
      try {
        if (!raw || typeof raw !== 'string') return;
        var clean = raw.trim().replace(/^"|"$/g, '');
        if (clean.length > 24 && !clean.startsWith('Bot ') && !clean.startsWith('Bearer ') && clean.indexOf('.') > 0) {
          if (window.AudraDiscordBridge) {
            window.AudraDiscordBridge.onToken(clean);
          }
        }
      } catch (e) {}
    }

    // 1. Intercept XMLHttpRequest.setRequestHeader for Authorization
    var origSetHeader = XMLHttpRequest.prototype.setRequestHeader;
    XMLHttpRequest.prototype.setRequestHeader = function(name, value) {
      try {
        if (name && name.toLowerCase() === 'authorization') {
          reportToken(value);
        }
      } catch (e) {}
      return origSetHeader.apply(this, arguments);
    };

    // 2. Intercept XMLHttpRequest auth login / mfa responses containing {"token": "..."}
    var origOpen = XMLHttpRequest.prototype.open;
    XMLHttpRequest.prototype.open = function(method, url) {
      this.__audraUrl = typeof url === 'string' ? url : '';
      return origOpen.apply(this, arguments);
    };
    var origSend = XMLHttpRequest.prototype.send;
    XMLHttpRequest.prototype.send = function() {
      try {
        this.addEventListener('load', function() {
          try {
            var u = this.__audraUrl || '';
            if (u.indexOf('/api/') !== -1 && this.responseText && this.responseText.indexOf('"token"') !== -1) {
              var parsed = JSON.parse(this.responseText);
              if (parsed && parsed.token) reportToken(parsed.token);
            }
          } catch (e) {}
        });
      } catch (e) {}
      return origSend.apply(this, arguments);
    };

    // 3. Intercept window.fetch headers and auth JSON responses
    if (window.fetch) {
      var origFetch = window.fetch;
      window.fetch = function(input, init) {
        try {
          if (init && init.headers) {
            var h = init.headers;
            if (typeof Headers !== 'undefined' && h instanceof Headers) {
              reportToken(h.get('authorization') || h.get('Authorization'));
            } else if (Array.isArray(h)) {
              for (var i = 0; i < h.length; i++) {
                if (h[i] && h[i][0] && String(h[i][0]).toLowerCase() === 'authorization') {
                  reportToken(h[i][1]);
                }
              }
            } else if (typeof h === 'object') {
              reportToken(h.Authorization || h.authorization);
            }
          }
        } catch (e) {}
        var p = origFetch.apply(this, arguments);
        try {
          var reqUrl = typeof input === 'string' ? input : (input && input.url ? input.url : '');
          if (reqUrl.indexOf('/api/') !== -1) {
            p.then(function(res) {
              try {
                if (res && res.clone) {
                  res.clone().text().then(function(txt) {
                    if (txt && txt.indexOf('"token"') !== -1) {
                      var j = JSON.parse(txt);
                      if (j && j.token) reportToken(j.token);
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
  } catch (e) {}
})();
"""

/**
 * Actively extracts Discord's user token from iframe localStorage, direct localStorage,
 * or Discord's webpack module cache (works even if already logged in on first visit).
 */
private const val EXTRACT_DISCORD_TOKEN_JS = """
(function() {
  try {
    function send(raw) {
      if (!raw || typeof raw !== 'string') return false;
      var clean = raw.trim().replace(/^"|"$/g, '');
      if (clean.length > 24 && !clean.startsWith('Bot ') && clean.indexOf('.') > 0) {
        if (window.AudraDiscordBridge) {
          window.AudraDiscordBridge.onToken(clean);
        }
        return true;
      }
      return false;
    }

    // Method A: Hidden iframe localStorage (bypasses Discord's delete window.localStorage)
    try {
      var iframe = document.createElement('iframe');
      iframe.style.display = 'none';
      (document.body || document.documentElement).appendChild(iframe);
      var t1 = iframe.contentWindow && iframe.contentWindow.localStorage
        ? iframe.contentWindow.localStorage.getItem('token')
        : null;
      iframe.remove();
      if (send(t1)) return 'ok_iframe';
    } catch (e) {}

    // Method B: Direct localStorage fallback
    try {
      if (window.localStorage) {
        var t2 = window.localStorage.getItem('token');
        if (send(t2)) return 'ok_ls';
      }
    } catch (e) {}

    // Method C: Discord webpack module cache getToken()
    try {
      if (window.webpackChunkdiscord_app) {
        var tokenFound = null;
        window.webpackChunkdiscord_app.push([
          [Math.random()],
          {},
          function(req) {
            if (!req || !req.c) return;
            for (var k in req.c) {
              var m = req.c[k];
              if (m && m.exports) {
                var exp = m.exports.default || m.exports;
                if (exp && typeof exp.getToken === 'function') {
                  var tk = exp.getToken();
                  if (tk && typeof tk === 'string' && tk.length > 24) {
                    tokenFound = tk;
                    break;
                  }
                }
              }
            }
          }
        ]);
        if (send(tokenFound)) return 'ok_webpack';
      }
    } catch (e) {}
  } catch (e) {}
  return '';
})();
"""

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun DiscordLoginScreen(
    onTokenCaptured: (String) -> Unit,
    onEnterTokenInstead: () -> Unit,
    onDismiss: () -> Unit
) {
    var progress by remember { mutableFloatStateOf(0.15f) }
    var captured by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("Sign in once — connects automatically") }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    // Poll every 1.2s for SPA login completion (Discord uses history.pushState, not full page reloads)
    LaunchedEffect(captured, webViewRef) {
        while (!captured) {
            delay(1200L)
            val wv = webViewRef ?: continue
            wv.evaluateJavascript(INSTALL_DISCORD_HOOKS_JS, null)
            wv.evaluateJavascript(EXTRACT_DISCORD_TOKEN_JS, null)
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
                    text = "Sign in with Discord",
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
                    .background(AudraAccentViolet.copy(alpha = 0.2f))
                    .clickable(onClick = onEnterTokenInstead)
                    .padding(horizontal = 11.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "Use Token",
                    style = MaterialTheme.typography.labelLarge,
                    color = AudraAccentViolet
                )
            }
        }

        if (progress < 1f) {
            LinearProgressIndicator(
                progress = { progress },
                color = AudraAccentViolet,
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
                    settings.userAgentString = DISCORD_UA

                    val handleToken: (String) -> Unit = { raw ->
                        val clean = raw.trim().trim('"')
                        if (!captured && clean.length > 24 && !clean.startsWith("Bot ") && clean.contains('.')) {
                            captured = true
                            Log.d(TAG, "Captured Discord session token (len=${clean.length})")
                            cm.flush()
                            post {
                                statusText = "Connected! Finishing..."
                                onTokenCaptured(clean)
                            }
                        }
                    }

                    addJavascriptInterface(
                        object {
                            @JavascriptInterface
                            fun onToken(token: String) {
                                handleToken(token)
                            }
                        },
                        "AudraDiscordBridge"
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
                            // Keep login inside WebView; block discord://, intent://, market:// redirects
                            if (url.startsWith("discord://") || url.startsWith("intent://") || url.startsWith("market://")) {
                                Log.d(TAG, "Blocked external deep-link redirect: $url")
                                return true
                            }
                            return false
                        }

                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            super.onPageStarted(view, url, favicon)
                            if (!captured && url != null && url.contains("discord.com")) {
                                view?.evaluateJavascript(INSTALL_DISCORD_HOOKS_JS, null)
                                if (url.contains("/channels/") || url.contains("/app")) {
                                    statusText = "Signed in! Capturing session..."
                                    view?.evaluateJavascript(EXTRACT_DISCORD_TOKEN_JS, null)
                                }
                            }
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            if (!captured && url != null && url.contains("discord.com")) {
                                view?.evaluateJavascript(INSTALL_DISCORD_HOOKS_JS, null)
                                view?.evaluateJavascript(EXTRACT_DISCORD_TOKEN_JS, null)
                            }
                        }

                        override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                            super.doUpdateVisitedHistory(view, url, isReload)
                            if (!captured && url != null && url.contains("discord.com")) {
                                view?.evaluateJavascript(INSTALL_DISCORD_HOOKS_JS, null)
                                if (url.contains("/channels/") || url.contains("/app")) {
                                    statusText = "Signed in! Capturing session..."
                                    view?.evaluateJavascript(EXTRACT_DISCORD_TOKEN_JS, null)
                                }
                            }
                        }
                    }

                    loadUrl(DISCORD_LOGIN_URL)
                }
            }
        )
    }
}
