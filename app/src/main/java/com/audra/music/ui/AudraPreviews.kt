package com.audra.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.audra.music.data.repository.SampleCatalog
import com.audra.music.ui.screens.HomeScreen
import com.audra.music.ui.screens.LibraryScreen
import com.audra.music.ui.screens.NowPlayingScreen
import com.audra.music.ui.state.AudraUiState
import com.audra.music.ui.theme.AudraDynamicPalette
import com.audra.music.ui.theme.AudraObsidian
import com.audra.music.ui.theme.AudraTheme

@Preview(name = "Home", showBackground = true, widthDp = 412, heightDp = 915)
@Composable
fun HomeScreenPreview() {
    val state = AudraUiState()
    AudraTheme(
        dynamicPalette = AudraDynamicPalette(
            primaryGlow = state.currentTrack.artwork.primaryColor,
            secondaryGlow = state.currentTrack.artwork.secondaryColor
        )
    ) {
        Box(modifier = Modifier.fillMaxSize().background(AudraObsidian)) {
            HomeScreen(
                uiState = state,
                bottomContentPadding = 160.dp,
                onPlayTrack = {},
                onOpenCollection = {},
                onPlayCollection = { _, _ -> },
                onToggleFavorite = {},
                onAddToQueueNext = {},
                onRequestAudioPermission = {},
                onSignInYouTube = {},
                onOpenSettings = {}
            )
        }
    }
}

@Preview(name = "Now Playing", showBackground = true, widthDp = 412, heightDp = 915)
@Composable
fun NowPlayingPreview() {
    val state = AudraUiState(isNowPlayingExpanded = true, showLyricsInPlayer = false)
    AudraTheme {
        NowPlayingScreen(
            uiState = state,
            onCollapse = {},
            onTogglePlayPause = {},
            onSeek = {},
            onSeekSeconds = {},
            onNext = {},
            onPrevious = {},
            onToggleShuffle = {},
            onCycleRepeat = {},
            onToggleFavorite = {},
            onToggleDownload = {},
            onToggleLyrics = {},
            onRetryLyrics = {},
            onOpenAudioEngine = {},
            onOpenQueue = {},
            onOpenOutput = {}
        )
    }
}

@Preview(name = "Synced Lyrics", showBackground = true, widthDp = 412, heightDp = 915)
@Composable
fun SyncedLyricsPreview() {
    val state = AudraUiState(
        currentTrack = SampleCatalog.tracks.first(),
        positionSec = 50,
        isNowPlayingExpanded = true,
        showLyricsInPlayer = true
    )
    AudraTheme {
        NowPlayingScreen(
            uiState = state,
            onCollapse = {},
            onTogglePlayPause = {},
            onSeek = {},
            onSeekSeconds = {},
            onNext = {},
            onPrevious = {},
            onToggleShuffle = {},
            onCycleRepeat = {},
            onToggleFavorite = {},
            onToggleDownload = {},
            onToggleLyrics = {},
            onRetryLyrics = {},
            onOpenAudioEngine = {},
            onOpenQueue = {},
            onOpenOutput = {}
        )
    }
}

@Preview(name = "Library", showBackground = true, widthDp = 412, heightDp = 915)
@Composable
fun LibraryScreenPreview() {
    val state = AudraUiState()
    AudraTheme {
        Box(modifier = Modifier.fillMaxSize().background(AudraObsidian)) {
            LibraryScreen(
                uiState = state,
                bottomContentPadding = 160.dp,
                onSelectSourceFilter = {},
                onSelectCategoryTab = {},
                onPlayTrack = { _, _ -> },
                onOpenCollection = {},
                onToggleFavorite = {},
                onAddToQueueNext = {},
                onCreatePlaylist = {},
                onRequestAudioPermission = {},
                onRescanLibrary = {}
            )
        }
    }
}
