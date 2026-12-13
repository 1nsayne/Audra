package com.audra.music.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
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
import com.audra.music.data.remote.YouTubeAuthHelper
import com.audra.music.ui.theme.AudraAccentCyan
import com.audra.music.ui.theme.AudraAccentYtRed
import com.audra.music.ui.theme.AudraObsidian
import com.audra.music.ui.theme.AudraSurface
import com.audra.music.ui.theme.AudraTextPrimary
import com.audra.music.ui.theme.AudraTextSecondary

private const val YT_LOGIN_URL =
    "https://accounts.google.com/ServiceLogin?ltmpl=music&service=youtube&passive=true&continue=https%3A%2F%2Fmusic.youtube.com%2F"

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubeLoginScreen(
    onLoginSuccess: (String) -> Unit,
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
        // Header bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .background(AudraSurface)
                .padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = AudraTextPrimary
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Sign in with Google",
                    style = MaterialTheme.typography.titleMedium,
                    color = AudraTextPrimary
                )
                Text(
                    text = "Connect YouTube Music to Audra",
                    style = MaterialTheme.typography.bodySmall,
                    color = AudraTextSecondary
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(AudraAccentCyan.copy(alpha = 0.16f))
                    .clickable {
                        val cm = CookieManager.getInstance()
                        cm.flush()
                        val merged = YouTubeAuthHelper.mergeCookies(
                            cm.getCookie("https://youtube.com"),
                            cm.getCookie("https://www.youtube.com"),
                            cm.getCookie("https://music.youtube.com")
                        )
                        if (YouTubeAuthHelper.isValidAuthCookie(merged)) {
                            captured = true
                            onLoginSuccess(merged)
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "Done",
                    style = MaterialTheme.typography.labelLarge,
                    color = AudraAccentCyan
                )
            }
        }

        if (progress < 1f) {
            LinearProgressIndicator(
                progress = { progress },
                color = AudraAccentYtRed,
                trackColor = AudraSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
            )
        }

        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                val cookieManager = CookieManager.getInstance()
                cookieManager.setAcceptCookie(true)

                WebView(context).apply {
                    cookieManager.setAcceptThirdPartyCookies(this, true)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.databaseEnabled = true
                    // Remove WebView "wv" token so Google Sign-In allows login cleanly
                    settings.userAgentString =
                        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.6778.135 Mobile Safari/537.36"

                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            progress = (newProgress / 100f).coerceIn(0.05f, 1f)
                        }
                    }

                    webViewClient = object : WebViewClient() {
                        private fun checkAuthCookies(currentUrl: String?) {
                            if (captured || currentUrl.isNullOrBlank()) return
                            if (currentUrl.contains("music.youtube.com") || currentUrl.contains("m.youtube.com") || currentUrl.contains("www.youtube.com")) {
                                cookieManager.flush()
                                val ytMusicCookies = cookieManager.getCookie("https://music.youtube.com")
                                val ytCookies = cookieManager.getCookie("https://www.youtube.com")
                                val baseCookies = cookieManager.getCookie("https://youtube.com")
                                val merged = YouTubeAuthHelper.mergeCookies(baseCookies, ytCookies, ytMusicCookies)
                                if (YouTubeAuthHelper.isValidAuthCookie(merged)) {
                                    captured = true
                                    onLoginSuccess(merged)
                                }
                            }
                        }

                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            super.onPageStarted(view, url, favicon)
                            checkAuthCookies(url)
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            checkAuthCookies(url)
                        }

                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            checkAuthCookies(request?.url?.toString())
                            return false
                        }
                    }

                    loadUrl(YT_LOGIN_URL)
                }
            }
        )
    }
}
