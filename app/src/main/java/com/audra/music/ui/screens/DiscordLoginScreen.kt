package com.audra.music.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.audra.music.ui.theme.AudraAccentViolet
import com.audra.music.ui.theme.AudraObsidian
import com.audra.music.ui.theme.AudraSurface
import com.audra.music.ui.theme.AudraTextPrimary
import com.audra.music.ui.theme.AudraTextSecondary

private const val DISCORD_LOGIN_URL = "https://discord.com/login"

private const val EXTRACT_TOKEN_JS = """
(function() {
  try {
    var iframe = document.createElement('iframe');
    iframe.style.display = 'none';
    document.body.appendChild(iframe);
    var token = iframe.contentWindow.localStorage.getItem('token');
    iframe.remove();
    if (token) {
      token = token.replace(/^"|"$/g, '');
      if (token.length > 20 && window.AudraDiscordBridge) {
        window.AudraDiscordBridge.onToken(token);
      }
    }
  } catch (e) {}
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
                    text = "Connects automatically once signed in",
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
                    cm.setAcceptThirdPartyCookies(this, true)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.userAgentString =
                        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.6778.135 Mobile Safari/537.36"

                    val handleToken: (String) -> Unit = { raw ->
                        val clean = raw.trim().trim('"')
                        if (!captured && clean.length > 20 && !clean.startsWith("Bot ")) {
                            captured = true
                            post { onTokenCaptured(clean) }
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
                        override fun shouldInterceptRequest(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): WebResourceResponse? {
                            if (!captured && request != null) {
                                val url = request.url.toString()
                                if (url.contains("discord.com/api/")) {
                                    val auth = request.requestHeaders["Authorization"]
                                        ?: request.requestHeaders["authorization"]
                                    if (!auth.isNullOrBlank() && auth.length > 20) {
                                        handleToken(auth)
                                    }
                                }
                            }
                            return super.shouldInterceptRequest(view, request)
                        }

                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            super.onPageStarted(view, url, favicon)
                            if (!captured && url != null && (url.contains("/channels/") || url.contains("/app"))) {
                                view?.evaluateJavascript(EXTRACT_TOKEN_JS, null)
                            }
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            if (!captured && url != null && url.contains("discord.com")) {
                                view?.evaluateJavascript(EXTRACT_TOKEN_JS, null)
                            }
                        }
                    }

                    loadUrl(DISCORD_LOGIN_URL)
                }
            }
        )
    }
}
