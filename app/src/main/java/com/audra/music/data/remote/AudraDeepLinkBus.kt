package com.audra.music.data.remote

import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

sealed interface AudraDeepLinkEvent {
    data class SpotifyOAuthCallback(val uri: Uri) : AudraDeepLinkEvent
    data class TidalOAuthCallback(val uri: Uri) : AudraDeepLinkEvent
    data class AudraCloudOAuthCallback(val uri: Uri) : AudraDeepLinkEvent
    data class SharedSpotifyLink(val url: String) : AudraDeepLinkEvent
}

object AudraDeepLinkBus {
    private val _events = MutableSharedFlow<AudraDeepLinkEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<AudraDeepLinkEvent> = _events.asSharedFlow()

    fun handleIntent(intent: Intent?) {
        if (intent == null) return
        val data = intent.data
        if (data != null && data.scheme == "audra" && data.host == "spotify-callback") {
            _events.tryEmit(AudraDeepLinkEvent.SpotifyOAuthCallback(data))
            return
        }
        if (data != null && data.scheme == "audra" && data.host == "tidal-callback") {
            _events.tryEmit(AudraDeepLinkEvent.TidalOAuthCallback(data))
            return
        }
        if (data != null && data.scheme == "audra" && data.host == "auth-callback") {
            _events.tryEmit(AudraDeepLinkEvent.AudraCloudOAuthCallback(data))
            return
        }
        if (intent.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val shared = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty().trim()
            val validSpotifyShare = Regex(
                """(?:https://(?:open\.spotify\.com/(?:intl-[a-z-]+/)?(?:playlist|album)/|spotify\.link/|spoti\.fi/)\S+|spotify:(?:playlist|album):[a-zA-Z0-9]+)"""
            ).containsMatchIn(shared)
            if (validSpotifyShare) {
                _events.tryEmit(AudraDeepLinkEvent.SharedSpotifyLink(shared))
            }
        }
    }
}
