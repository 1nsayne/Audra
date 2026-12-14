package com.audra.music.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Message
import android.view.View
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.audra.music.R
import com.audra.music.data.remote.YouTubeAuthHelper
import com.audra.music.ui.theme.AudraAccentYtRed
import com.audra.music.ui.theme.AudraObsidian
import com.audra.music.ui.theme.AudraSurface
import com.audra.music.ui.theme.AudraTextPrimary
import com.audra.music.ui.theme.AudraTextSecondary
import kotlinx.coroutines.delay

private const val YT_LOGIN_URL =
    "https://accounts.google.com/AccountChooser?service=youtube&hl=en&continue=https%3A%2F%2Fmusic.youtube.com%2F"

private val GOOGLE_REGIONAL_HOST_REGEX =
    Regex("""^(?:[a-z0-9-]+\.)*google(?:\.[a-z]{2,3}){1,2}$""")

private val ALLOWED_YT_AUTH_SUFFIXES = listOf(
    "youtube.com",
    "youtu.be",
    "gstatic.com",
    "googleapis.com",
    "googleusercontent.com",
    "g.co",
    "recaptcha.net",
    "withgoogle.com"
)

private fun isAllowedAuthUrl(rawUrl: String?): Boolean {
    if (rawUrl.isNullOrBlank()) return false
    val uri = runCatching { Uri.parse(rawUrl) }.getOrNull() ?: return false
    if (!uri.scheme.equals("https", ignoreCase = true)) return false
    val host = uri.host?.lowercase() ?: return false
    if (GOOGLE_REGIONAL_HOST_REGEX.matches(host)) return true
    return ALLOWED_YT_AUTH_SUFFIXES.any { suffix ->
        host == suffix || host.endsWith(".$suffix")
    }
}

private fun isYouTubeDestinationHost(rawUrl: String?): Boolean {
    if (rawUrl.isNullOrBlank()) return false
    val uri = runCatching { Uri.parse(rawUrl) }.getOrNull() ?: return false
    if (!uri.scheme.equals("https", ignoreCase = true)) return false
    val host = uri.host?.lowercase() ?: return false
    return host == "music.youtube.com" ||
        host == "m.youtube.com" ||
        host == "www.youtube.com" ||
        host == "youtube.com"
}

/**
 * Uses the device's real Chromium WebView user agent with only the `; wv` marker removed
 * so Client Hints match the device and Google Sign-In never blocks login as an unsafe browser.
 */
private fun buildSeamlessGoogleUserAgent(context: Context): String {
    val defaultUa = runCatching { WebSettings.getDefaultUserAgent(context) }.getOrNull().orEmpty()
    if (defaultUa.isNotBlank()) {
        val cleaned = defaultUa
            .replace("; wv)", ")")
            .replace(Regex("""\s*Version/\d+\.\d+"""), "")
            .replace(Regex("""\s{2,}"""), " ")
            .trim()
        if (cleaned.isNotBlank()) return cleaned
    }
    return "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Mobile Safari/537.36"
}

private fun collectMergedYouTubeCookies(cm: CookieManager): String {
    cm.flush()
    return YouTubeAuthHelper.mergeCookies(
        cm.getCookie("https://youtube.com"),
        cm.getCookie("https://www.youtube.com"),
        cm.getCookie("https://m.youtube.com"),
        cm.getCookie("https://music.youtube.com")
    )
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubeLoginScreen(
    onLoginSuccess: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var progress by remember { mutableFloatStateOf(0.12f) }
    var captured by remember { mutableStateOf(false) }
    var isCompleting by remember { mutableStateOf(false) }
    var canGoBack by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var statusText by remember { mutableStateOf("Sign in with your Google account") }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    // Allow stepping back inside Google Sign-In steps (e.g. wrong account or 2FA)
    BackHandler(enabled = canGoBack && !isCompleting) {
        webViewRef?.goBack()
    }

    // Background cookie watcher: catches SPA & SetSID completions automatically within ~500ms
    LaunchedEffect(captured) {
        val cm = CookieManager.getInstance()
        var pendingDetectTicks = 0
        while (!captured) {
            delay(500L)
            val currentUrl = webViewRef?.url
            val onYouTube = isYouTubeDestinationHost(currentUrl)
            val merged = collectMergedYouTubeCookies(cm)
            if (YouTubeAuthHelper.isValidAuthCookie(merged) && (onYouTube || pendingDetectTicks >= 2)) {
                isCompleting = true
                statusText = "Connecting your Google account..."
                // Give Set-Cookie headers a brief beat to finish writing across YouTube subdomains
                delay(450L)
                val finalCookies = collectMergedYouTubeCookies(cm).ifBlank { merged }
                if (!captured) {
                    captured = true
                    onLoginSuccess(finalCookies)
                }
                break
            } else if (YouTubeAuthHelper.isValidAuthCookie(merged)) {
                pendingDetectTicks++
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
        // Sleek minimal Google Sign-In header bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .background(AudraSurface)
                .padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            IconButton(
                onClick = {
                    if (canGoBack && !isCompleting) webViewRef?.goBack() else onDismiss()
                }
            ) {
                Icon(
                    imageVector = if (canGoBack && !isCompleting) Icons.AutoMirrored.Rounded.ArrowBack else Icons.Rounded.Close,
                    contentDescription = if (canGoBack) "Back" else "Close",
                    tint = AudraTextPrimary
                )
            }

            Spacer(modifier = Modifier.width(4.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Sign in with Google",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = AudraTextPrimary
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = AudraTextSecondary,
                    maxLines = 1
                )
            }

            if (!isCompleting) {
                IconButton(
                    onClick = {
                        loadError = null
                        statusText = "Reloading Google Sign-In..."
                        webViewRef?.loadUrl(YT_LOGIN_URL)
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Reload",
                        tint = AudraTextSecondary
                    )
                }
            }
        }

        if (progress < 1f && !isCompleting && loadError == null) {
            LinearProgressIndicator(
                progress = { progress },
                color = AudraAccentYtRed,
                trackColor = AudraSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
            )
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context ->
                    val cookieManager = CookieManager.getInstance()
                    cookieManager.setAcceptCookie(true)

                    WebView(context).apply {
                        webViewRef = this
                        setBackgroundColor(android.graphics.Color.parseColor("#0B0C10"))
                        importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_YES
                        cookieManager.setAcceptThirdPartyCookies(this, true)

                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.setGeolocationEnabled(false)
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        settings.setSupportMultipleWindows(true)
                        settings.javaScriptCanOpenWindowsAutomatically = true
                        settings.userAgentString = buildSeamlessGoogleUserAgent(context)

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                progress = (newProgress / 100f).coerceIn(0.05f, 1f)
                            }

                            // Keep 2FA / account-help popups smoothly inside this same WebView
                            override fun onCreateWindow(
                                view: WebView?,
                                isDialog: Boolean,
                                isUserGesture: Boolean,
                                resultMsg: Message?
                            ): Boolean {
                                val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                                val temp = WebView(context).apply {
                                    webViewClient = object : WebViewClient() {
                                        override fun shouldOverrideUrlLoading(
                                            w: WebView?,
                                            req: WebResourceRequest?
                                        ): Boolean {
                                            val target = req?.url?.toString()
                                            if (isAllowedAuthUrl(target) && target != null) {
                                                view?.loadUrl(target)
                                            }
                                            w?.destroy()
                                            return true
                                        }
                                    }
                                }
                                transport.webView = temp
                                resultMsg.sendToTarget()
                                return true
                            }
                        }

                        webViewClient = object : WebViewClient() {
                            private fun inspectNavigation(url: String?) {
                                canGoBack = this@apply.canGoBack()
                                if (captured || url.isNullOrBlank()) return
                                if (isYouTubeDestinationHost(url)) {
                                    // Hide YouTube Music web UI immediately once valid auth cookies exist;
                                    // leave visible if Google shows a Brand Account picker or consent screen.
                                    val merged = collectMergedYouTubeCookies(cookieManager)
                                    if (YouTubeAuthHelper.isValidAuthCookie(merged)) {
                                        isCompleting = true
                                        statusText = "Connecting your Google account..."
                                    }
                                } else if (url.contains("accounts.google")) {
                                    statusText = "Sign in with your Google account"
                                }
                            }

                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                super.onPageStarted(view, url, favicon)
                                loadError = null
                                inspectNavigation(url)
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                inspectNavigation(url)
                            }

                            override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                                super.doUpdateVisitedHistory(view, url, isReload)
                                inspectNavigation(url)
                            }

                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val target = request?.url?.toString()
                                if (!isAllowedAuthUrl(target)) {
                                    return true // Block non-HTTPS or non-Google/YouTube redirects
                                }
                                inspectNavigation(target)
                                return false
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?
                            ) {
                                super.onReceivedError(view, request, error)
                                if (request?.isForMainFrame == true && !isCompleting) {
                                    loadError = error?.description?.toString()
                                        ?.takeIf { it.isNotBlank() }
                                        ?: "Check your internet connection and try again."
                                }
                            }
                        }

                        loadUrl(YT_LOGIN_URL)
                    }
                }
            )

            // Clean dark network-error recovery overlay (replaces ugly white WebView error screen)
            androidx.compose.animation.AnimatedVisibility(
                visible = loadError != null && !isCompleting,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(AudraObsidian)
                        .padding(32.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.08f))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WifiOff,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Text(
                            text = "Couldn't load Google Sign-In",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        Text(
                            text = loadError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = AudraTextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White)
                                .clickable {
                                    loadError = null
                                    statusText = "Reconnecting to Google..."
                                    webViewRef?.loadUrl(YT_LOGIN_URL)
                                }
                                .padding(horizontal = 24.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = "Try again",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.Black
                            )
                        }
                    }
                }
            }

            // Seamless dark "Connecting your Google account..." transition overlay (hides YouTube web flash!)
            androidx.compose.animation.AnimatedVisibility(
                visible = isCompleting,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(AudraObsidian)
                        .padding(32.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.audra_logo),
                            contentDescription = "Audra",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .border(0.75.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
                        )
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = "Connecting your Google account...",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 16.sp
                            ),
                            color = Color.White
                        )
                        Text(
                            text = "Syncing your YouTube Music playlists & Liked Songs",
                            style = MaterialTheme.typography.bodySmall,
                            color = AudraTextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}
