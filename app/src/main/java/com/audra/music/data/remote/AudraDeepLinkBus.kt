package com.audra.music.data.remote

import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

sealed interface AudraDeepLinkEvent {
    data class SpotifyOAuthCallback(val uri: Uri) : AudraDeepLinkEvent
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
        if (intent.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val shared = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
            if (shared.contains("spotify.com") || shared.contains("spotify:")) {
                _events.tryEmit(AudraDeepLinkEvent.SharedSpotifyLink(shared))
            }
        }
    }
}
