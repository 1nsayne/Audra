package com.audra.music.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.WebChromeClient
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

private const val SPOTIFY_LOGIN_URL =
    "https://accounts.spotify.com/en/login?continue=https%3A%2F%2Fopen.spotify.com%2F"

private val SpotifyGreen = Color(0xFF1DB954)

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SpotifyLoginScreen(
    onLoginSuccess: (spDc: String?, accessToken: String?) -> Unit,
    onImportLinkInstead: () -> Unit,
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
                    text = "Connect Spotify",
                    style = MaterialTheme.typography.titleMedium,
                    color = AudraTextPrimary
                )
                Text(
                    text = "Load playlists • Playback uses YouTube Music",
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
                    cm.setAcceptThirdPartyCookies(this, true)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.userAgentString =
                        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.6778.135 Mobile Safari/537.36"

                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            progress = (newProgress / 100f).coerceIn(0.05f, 1f)
                        }
                    }

                    webViewClient = object : WebViewClient() {
                        private fun inspectSpotifySession(view: WebView?, url: String?) {
                            if (captured || url.isNullOrBlank()) return
                            if (url.contains("open.spotify.com")) {
                                cm.flush()
                                val cookies = cm.getCookie("https://open.spotify.com").orEmpty()
                                val spDc = cookies.split(";")
                                    .map { it.trim() }
                                    .firstOrNull { it.startsWith("sp_dc=") }
                                    ?.substringAfter("sp_dc=")
                                    ?.takeIf { it.isNotBlank() }

                                // Read embedded web player session token if present on page
                                view?.evaluateJavascript(
                                    "(function(){try{var s=document.getElementById('session');return s?JSON.parse(s.textContent).accessToken:'';}catch(e){return '';}})()"
                                ) { rawToken ->
                                    if (captured) return@evaluateJavascript
                                    val token = rawToken?.trim('"')?.takeIf { it.isNotBlank() && it != "null" }
                                    if (!spDc.isNullOrBlank() || !token.isNullOrBlank()) {
                                        captured = true
                                        onLoginSuccess(spDc, token)
                                    }
                                }
                            }
                        }

                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            super.onPageStarted(view, url, favicon)
                            inspectSpotifySession(view, url)
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            inspectSpotifySession(view, url)
                        }
                    }

                    loadUrl(SPOTIFY_LOGIN_URL)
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
