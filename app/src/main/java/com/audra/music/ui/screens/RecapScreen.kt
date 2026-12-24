package com.audra.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.audra.music.data.history.RecapAnalytics
import com.audra.music.data.history.RecapCardTheme
import com.audra.music.data.history.RecapPeriod
import com.audra.music.data.history.RecapSummary
import com.audra.music.data.model.Track
import com.audra.music.ui.components.AnimatedEqualizerBars
import com.audra.music.ui.components.AudraArtwork
import com.audra.music.ui.components.AudraBackButton
import com.audra.music.ui.state.AudraUiState
import com.audra.music.ui.theme.AudraTextPrimary
import com.audra.music.ui.theme.AudraTextSecondary
import com.audra.music.ui.theme.LocalAudraPalette
import kotlinx.coroutines.launch

/**
 * Compact, artwork-tinted YT Music Recap card placed directly on Home (and Offline Home).
 * Tapping opens the full interactive Audra Recap + shareable social card studio.
 */
@Composable
fun HomeRecapBannerCard(
    uiState: AudraUiState,
    onOpenRecap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAudraPalette.current
    val isLight = palette.isLight
    val summary = remember(uiState.historyEntries, uiState.playEvents, uiState.tracks) {
        val favIds = uiState.tracks.filter { it.isFavorite }.map { it.id }.toSet()
        RecapAnalytics.compute(
            period = RecapPeriod.ALL_TIME,
            historyEntries = uiState.historyEntries,
            playEvents = uiState.playEvents,
            favoriteTrackIds = favIds,
            allTracks = uiState.tracks
        )
    }

    val topTrack = summary.topSongs.firstOrNull()?.track
    val artAccent = topTrack?.artwork?.primaryColor ?: Color(0xFF34D399)
    val cardGradient = if (isLight) {
        Brush.horizontalGradient(
            colors = listOf(
                lerp(Color(0xFFFFFFFF), artAccent, 0.10f),
                Color(0xFFF6F7FA)
            )
        )
    } else {
        Brush.horizontalGradient(
            colors = listOf(
                lerp(palette.surfaceBg, artAccent, 0.24f),
                palette.surfaceBg
            )
        )
    }
    val topThumbs = remember(summary.topSongs) { summary.topSongs.take(3).map { it.track } }
    val accentTint = if (isLight) lerp(artAccent, Color(0xFF111114), 0.35f) else lerp(artAccent, Color.White, 0.42f)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(cardGradient)
            .border(0.8.dp, palette.borderColor, RoundedCornerShape(20.dp))
            .clickable(onClick = onOpenRecap)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        // Overlapping mini album stack (or Recap emblem when brand-new)
        if (topThumbs.isNotEmpty()) {
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier
                    .width(if (topThumbs.size >= 3) 72.dp else if (topThumbs.size == 2) 60.dp else 48.dp)
                    .height(50.dp)
            ) {
                topThumbs.asReversed().forEachIndexed { revIdx, track ->
                    val actualIdx = topThumbs.lastIndex - revIdx
                    AudraArtwork(
                        spec = track.artwork,
                        modifier = Modifier
                            .offset(x = (actualIdx * 12).dp)
                            .size(46.dp)
                            .border(1.5.dp, palette.baseBg, RoundedCornerShape(10.dp)),
                        cornerRadius = 10.dp,
                        showGlassRim = false
                    )
                }
            }
        } else {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(accentTint.copy(alpha = 0.16f))
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = accentTint,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(13.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = accentTint,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = "YOUR AUDRA RECAP",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.9.sp
                    ),
                    color = accentTint
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = if (!summary.isEmpty) {
                    "${summary.formattedTime} · ${summary.totalPlays} plays"
                } else {
                    "Your listening stats & top music"
                },
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.5.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = AudraTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (summary.topArtists.isNotEmpty() && topTrack != null) {
                    "#1 ${summary.topArtists.first().name} · ${topTrack.title}"
                } else {
                    "Top songs, artists & shareable card"
                },
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = AudraTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(palette.chipBg)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "Open Audra Recap",
                tint = AudraTextPrimary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun RecapScreen(
    uiState: AudraUiState,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onPlayTrack: (Track, List<Track>, String) -> Unit,
    onOpenArtist: (String, String?) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val palette = LocalAudraPalette.current
    val isLight = palette.isLight
    val surfaceBg = palette.surfaceBg
    val chipBg = palette.chipBg
    val primaryBtnBg = if (isLight) Color(0xFF111114) else Color.White
    val primaryBtnFg = if (isLight) Color.White else Color(0xFF0B0B0E)

    var selectedPeriod by remember { mutableStateOf(RecapPeriod.ALL_TIME) }
    var selectedCardTheme by remember { mutableStateOf(RecapCardTheme.ARTWORK_GLOW) }
    var isExporting by remember { mutableStateOf(false) }

    val favoriteIds = remember(uiState.tracks) {
        uiState.tracks.filter { it.isFavorite }.map { it.id }.toSet()
    }
    val summary = remember(selectedPeriod, uiState.historyEntries, uiState.playEvents, favoriteIds, uiState.tracks) {
        RecapAnalytics.compute(
            period = selectedPeriod,
            historyEntries = uiState.historyEntries,
            playEvents = uiState.playEvents,
            favoriteTrackIds = favoriteIds,
            allTracks = uiState.tracks
        )
    }

    val userName = uiState.settings.ytAccount?.name?.substringBefore(" ")?.takeIf { it.isNotBlank() }
    val heroAccent = summary.topSongs.firstOrNull()?.track?.artwork?.primaryColor ?: Color(0xFF34D399)

    fun triggerShare() {
        if (isExporting || summary.isEmpty) return
        scope.launch {
            isExporting = true
            val ok = RecapAnalytics.shareRecapCard(context, summary, selectedCardTheme, userName)
            isExporting = false
            if (!ok) onShowMessage("Could not open share sheet")
        }
    }

    fun triggerSave() {
        if (isExporting || summary.isEmpty) return
        scope.launch {
            isExporting = true
            val ok = RecapAnalytics.saveRecapCardToGallery(context, summary, selectedCardTheme, userName)
            isExporting = false
            onShowMessage(if (ok) "Saved Recap card to Gallery (Pictures/Audra)" else "Could not save Recap card")
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.baseBg)
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 10.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // 1. Header Bar (Back + Title + Quick Share Pill)
        item(key = "recap_top_bar") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                AudraBackButton(onClick = onBack)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Your Recap",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 23.sp,
                            letterSpacing = (-0.4).sp
                        ),
                        color = AudraTextPrimary
                    )
                    Text(
                        text = "Stats, top music & shareable social card",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = AudraTextSecondary
                    )
                }
                if (!summary.isEmpty) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(primaryBtnBg)
                            .clickable(enabled = !isExporting, onClick = ::triggerShare)
                            .padding(horizontal = 13.dp, vertical = 8.dp)
                    ) {
                        if (isExporting) {
                            CircularProgressIndicator(
                                color = primaryBtnFg,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(14.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Share Recap",
                                tint = primaryBtnFg,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Text(
                            text = "Share",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = primaryBtnFg
                        )
                    }
                }
            }
        }

        // 2. Time Range Pill Switcher (This Week | This Month | All Time)
        item(key = "recap_period_tabs") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
            ) {
                RecapPeriod.entries.forEach { period ->
                    val selected = period == selectedPeriod
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .clip(CircleShape)
                            .background(if (selected) primaryBtnBg else chipBg)
                            .border(
                                width = if (selected) 0.dp else 0.65.dp,
                                color = if (selected) Color.Transparent else palette.borderColor,
                                shape = CircleShape
                            )
                            .clickable { selectedPeriod = period }
                    ) {
                        Text(
                            text = period.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 13.sp
                            ),
                            color = if (selected) primaryBtnFg else AudraTextPrimary
                        )
                    }
                }
            }
        }

        if (summary.isEmpty) {
            item(key = "recap_empty") {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 32.dp, vertical = 56.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(chipBg)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = AudraTextSecondary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Text(
                        text = "No plays recorded for ${selectedPeriod.label.lowercase()} yet",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = AudraTextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Play your favorite local or streaming tracks and Audra will build your personalized Recap, top artist charts, and shareable card.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AudraTextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            // 3. Hero Persona & Listening Numbers Card
            item(key = "recap_hero_stats") {
                val heroBg = if (isLight) {
                    Brush.linearGradient(listOf(lerp(Color.White, heroAccent, 0.14f), Color(0xFFF3F4F8)))
                } else {
                    Brush.linearGradient(listOf(lerp(Color(0xFF14151C), heroAccent, 0.34f), Color(0xFF0C0D12)))
                }
                val accentText = if (isLight) lerp(heroAccent, Color(0xFF111114), 0.35f) else lerp(heroAccent, Color.White, 0.45f)

                Column(
                    modifier = Modifier
                        .padding(horizontal = 18.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(heroBg)
                        .border(0.85.dp, palette.borderColor, RoundedCornerShape(24.dp))
                        .padding(20.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = accentText,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = summary.period.badgeText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.1.sp,
                                fontSize = 10.5.sp
                            ),
                            color = accentText
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = summary.listenerPersona,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 27.sp,
                            letterSpacing = (-0.5).sp
                        ),
                        color = AudraTextPrimary
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = summary.personaTagline,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp),
                        color = AudraTextSecondary
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    // Primary 3-column stat row
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        RecapMetricTile(
                            value = summary.formattedTime,
                            label = "Listened",
                            modifier = Modifier.weight(1f)
                        )
                        RecapMetricTile(
                            value = "${summary.totalPlays}",
                            label = "Total plays",
                            modifier = Modifier.weight(1f)
                        )
                        RecapMetricTile(
                            value = "${summary.uniqueSongs}",
                            label = "Songs",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Secondary 3-column vibe row
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        RecapMetricTile(
                            value = "${summary.uniqueArtists}",
                            label = "Artists",
                            modifier = Modifier.weight(1f)
                        )
                        RecapMetricTile(
                            value = "${summary.favoriteCount}",
                            label = "Liked",
                            modifier = Modifier.weight(1f)
                        )
                        RecapMetricTile(
                            value = "${summary.streakDays}d",
                            label = "Streak",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (isLight) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.08f))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NightsStay,
                            contentDescription = null,
                            tint = accentText,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Peak vibe: ${summary.peakTimeLabel}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = AudraTextPrimary
                        )
                    }
                }
            }

            // 4. #1 Top Artist Spotlight
            summary.topArtists.firstOrNull()?.let { topArtist ->
                item(key = "recap_top_artist_spotlight") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(horizontal = 18.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(surfaceBg)
                            .border(0.75.dp, palette.borderColor, RoundedCornerShape(20.dp))
                            .clickable { onOpenArtist(topArtist.name, topArtist.artwork.imageUri) }
                            .padding(16.dp)
                    ) {
                        AudraArtwork(
                            spec = topArtist.artwork,
                            modifier = Modifier.size(68.dp),
                            shape = CircleShape
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "YOUR #1 ARTIST",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.9.sp
                                ),
                                color = AudraTextSecondary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = topArtist.name,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 20.sp
                                ),
                                color = AudraTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${topArtist.playCount} plays · ${topArtist.minutesListened} min · Top: ${topArtist.topSongTitle}",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = AudraTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Open artist",
                            tint = AudraTextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // 5. Top Songs Leaderboard (Playable as Recap Playlist!)
            if (summary.topSongs.isNotEmpty()) {
                item(key = "recap_top_songs_hdr") {
                    val recapPlaylist = remember(summary.topSongs) { summary.topSongs.map { it.track } }
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp)
                    ) {
                        Column {
                            Text(
                                text = "MOST PLAYED",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.9.sp
                                ),
                                color = AudraTextSecondary
                            )
                            Text(
                                text = "Top songs",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 20.sp
                                ),
                                color = AudraTextPrimary
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(primaryBtnBg)
                                .clickable {
                                    onPlayTrack(recapPlaylist.first(), recapPlaylist, "${selectedPeriod.label} Recap")
                                }
                                .padding(horizontal = 13.dp, vertical = 7.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = primaryBtnFg,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Play all",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = primaryBtnFg
                            )
                        }
                    }
                }

                item(key = "recap_top_songs_list") {
                    val recapPlaylist = remember(summary.topSongs) { summary.topSongs.map { it.track } }
                    Column(
                        modifier = Modifier
                            .padding(horizontal = 18.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(surfaceBg)
                            .border(0.75.dp, palette.borderColor, RoundedCornerShape(20.dp))
                    ) {
                        summary.topSongs.forEachIndexed { idx, stat ->
                            val isActive = uiState.hasActiveTrack && uiState.currentTrack.id == stat.track.id
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onPlayTrack(stat.track, recapPlaylist, "${selectedPeriod.label} Recap")
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = if (idx == 0) AudraTextPrimary else AudraTextSecondary,
                                    modifier = Modifier.width(24.dp)
                                )
                                Box(modifier = Modifier.size(46.dp)) {
                                    AudraArtwork(
                                        spec = stat.track.artwork,
                                        modifier = Modifier.size(46.dp),
                                        cornerRadius = 9.dp
                                    )
                                    if (isActive) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .matchParentSize()
                                                .clip(RoundedCornerShape(9.dp))
                                                .background(Color.Black.copy(alpha = 0.45f))
                                        ) {
                                            AnimatedEqualizerBars(isPlaying = uiState.isPlaying, color = Color.White)
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.width(11.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stat.track.title,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.sp
                                        ),
                                        color = AudraTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = stat.track.artist,
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                        color = AudraTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(chipBg)
                                        .padding(horizontal = 9.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "${stat.playCount}×",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = AudraTextPrimary
                                    )
                                }
                            }
                            if (idx < summary.topSongs.lastIndex) {
                                HorizontalDivider(
                                    color = palette.dividerColor,
                                    thickness = 0.6.dp,
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 6. Top Artists Breakdown
            if (summary.topArtists.isNotEmpty()) {
                item(key = "recap_top_artists_card") {
                    val maxPlays = summary.topArtists.first().playCount.coerceAtLeast(1)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(modifier = Modifier.padding(horizontal = 18.dp)) {
                            Text(
                                text = "ON REPEAT",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.9.sp
                                ),
                                color = AudraTextSecondary
                            )
                            Text(
                                text = "Top artists",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 20.sp
                                ),
                                color = AudraTextPrimary
                            )
                        }

                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .padding(horizontal = 18.dp)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(surfaceBg)
                                .border(0.75.dp, palette.borderColor, RoundedCornerShape(20.dp))
                                .padding(16.dp)
                        ) {
                            summary.topArtists.forEachIndexed { idx, artist ->
                                val ratio = (artist.playCount.toFloat() / maxPlays.toFloat()).coerceIn(0.12f, 1f)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onOpenArtist(artist.name, artist.artwork.imageUri) }
                                        .padding(vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "${idx + 1}",
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = FontWeight.ExtraBold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = if (idx == 0) AudraTextPrimary else AudraTextSecondary,
                                        modifier = Modifier.width(22.dp)
                                    )
                                    AudraArtwork(
                                        spec = artist.artwork,
                                        modifier = Modifier.size(44.dp),
                                        shape = CircleShape
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = artist.name,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = AudraTextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = "${artist.playCount} plays · ${artist.minutesListened}m",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                color = AudraTextSecondary
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(5.dp)
                                                .clip(CircleShape)
                                                .background(chipBg)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(ratio)
                                                    .height(5.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (idx == 0) primaryBtnBg
                                                        else AudraTextPrimary.copy(alpha = 0.45f)
                                                    )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 7. Audio DNA Card (Format & Source Breakdown + Top Albums)
            item(key = "recap_audio_dna") {
                val mix = summary.sourceMix
                val localColor = Color(0xFF34D399)
                val streamColor = Color(0xFF60A5FA)
                val dlColor = Color(0xFFFBBF24)

                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .padding(horizontal = 18.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(surfaceBg)
                        .border(0.75.dp, palette.borderColor, RoundedCornerShape(20.dp))
                        .padding(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = AudraTextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Your Audio DNA",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = AudraTextPrimary
                            )
                        }
                        if (mix.hiResPct > 0) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(dlColor.copy(alpha = 0.16f))
                                    .padding(horizontal = 9.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "${mix.hiResPct}% Hi-Res",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (isLight) Color(0xFFB45309) else dlColor
                                )
                            }
                        }
                    }

                    // Segmented progress bar
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape)
                    ) {
                        if (mix.streamingPct > 0) {
                            Box(
                                modifier = Modifier
                                    .weight(mix.streamingPct.toFloat())
                                    .fillMaxSize()
                                    .background(streamColor)
                            )
                        }
                        if (mix.localPct > 0) {
                            Box(
                                modifier = Modifier
                                    .weight(mix.localPct.toFloat())
                                    .fillMaxSize()
                                    .background(localColor)
                            )
                        }
                        if (mix.downloadedPct > 0) {
                            Box(
                                modifier = Modifier
                                    .weight(mix.downloadedPct.toFloat())
                                    .fillMaxSize()
                                    .background(dlColor)
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        DnaLegendDot("Streaming", "${mix.streamingPct}%", streamColor)
                        DnaLegendDot("Local Hi-Res", "${mix.localPct}%", localColor)
                        DnaLegendDot("Offline", "${mix.downloadedPct}%", dlColor)
                    }
                }
            }

            // 8. Shareable Social Card Studio (Live Preview + Theme Picker + Share / Save!)
            item(key = "recap_share_studio") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(modifier = Modifier.padding(horizontal = 18.dp)) {
                        Text(
                            text = "SHARE TO SOCIALS",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.9.sp
                            ),
                            color = AudraTextSecondary
                        )
                        Text(
                            text = "Your Recap Card",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp
                            ),
                            color = AudraTextPrimary
                        )
                    }

                    // Theme Swatch Pills
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(RecapCardTheme.entries) { theme ->
                            val selected = theme == selectedCardTheme
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .height(34.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) primaryBtnBg else chipBg)
                                    .border(
                                        width = if (selected) 0.dp else 0.65.dp,
                                        color = if (selected) Color.Transparent else palette.borderColor,
                                        shape = CircleShape
                                    )
                                    .clickable { selectedCardTheme = theme }
                                    .padding(horizontal = 14.dp)
                            ) {
                                Text(
                                    text = theme.label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) primaryBtnFg else AudraTextPrimary
                                )
                            }
                        }
                    }

                    // Live Card Visual Preview
                    RecapShareCardPreview(
                        summary = summary,
                        theme = selectedCardTheme,
                        userName = userName,
                        modifier = Modifier.padding(horizontal = 18.dp)
                    )

                    // Share + Save to Gallery Buttons
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1.25f)
                                .height(46.dp)
                                .clip(CircleShape)
                                .background(primaryBtnBg)
                                .clickable(enabled = !isExporting, onClick = ::triggerShare)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = null,
                                tint = primaryBtnFg,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(7.dp))
                            Text(
                                text = "Share to Socials",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = primaryBtnFg
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .clip(CircleShape)
                                .background(chipBg)
                                .border(0.75.dp, palette.borderColor, CircleShape)
                                .clickable(enabled = !isExporting, onClick = ::triggerSave)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                tint = AudraTextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Save PNG",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = AudraTextPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecapMetricTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalAudraPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (palette.isLight) Color.Black.copy(alpha = 0.045f) else Color.White.copy(alpha = 0.07f))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.ExtraBold,
                fontSize = 18.sp,
                fontFeatureSettings = "tnum"
            ),
            color = AudraTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = AudraTextSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun DnaLegendDot(
    label: String,
    pct: String,
    dotColor: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = "$label $pct",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.5.sp,
                fontFeatureSettings = "tnum"
            ),
            color = AudraTextSecondary
        )
    }
}

@Composable
private fun RecapShareCardPreview(
    summary: RecapSummary,
    theme: RecapCardTheme,
    userName: String?,
    modifier: Modifier = Modifier
) {
    val topArt = summary.topSongs.firstOrNull()?.track?.artwork
    val accent = topArt?.primaryColor ?: Color(0xFFFF3B6B)
    val isLightCard = theme == RecapCardTheme.MINIMAL_LIGHT

    val bgBrush = when (theme) {
        RecapCardTheme.OBSIDIAN -> Brush.linearGradient(listOf(Color(0xFF15161D), Color(0xFF0A0B0E)))
        RecapCardTheme.ARTWORK_GLOW -> Brush.linearGradient(
            listOf(lerp(Color(0xFF14141B), accent, 0.38f), Color(0xFF09090D))
        )
        RecapCardTheme.MINIMAL_LIGHT -> Brush.linearGradient(listOf(Color(0xFFFAFAFC), Color(0xFFEDEEF3)))
        RecapCardTheme.VINYL_GOLD -> Brush.linearGradient(listOf(Color(0xFF1F1A12), Color(0xFF0B0907)))
    }
    val fgPrimary = if (isLightCard) Color(0xFF111114) else Color.White
    val fgSecondary = if (isLightCard) Color(0xFF5A5B66) else Color(0xFFB2B4C0)
    val boxFill = if (isLightCard) Color.White else Color.White.copy(alpha = 0.08f)
    val boxBorder = when (theme) {
        RecapCardTheme.MINIMAL_LIGHT -> Color.Black.copy(alpha = 0.09f)
        RecapCardTheme.VINYL_GOLD -> Color(0xFFFBBF24).copy(alpha = 0.28f)
        else -> Color.White.copy(alpha = 0.14f)
    }
    val highlight = when (theme) {
        RecapCardTheme.VINYL_GOLD -> Color(0xFFFBBF24)
        RecapCardTheme.MINIMAL_LIGHT -> Color(0xFF111114)
        RecapCardTheme.ARTWORK_GLOW -> lerp(Color.White, accent, 0.42f)
        RecapCardTheme.OBSIDIAN -> Color(0xFF34D399)
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(bgBrush)
            .border(1.dp, boxBorder, RoundedCornerShape(22.dp))
            .padding(18.dp)
    ) {
        Column {
            Text(
                text = "AUDRA · ${summary.period.badgeText}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                    fontSize = 10.sp
                ),
                color = highlight
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = if (!userName.isNullOrBlank()) "${userName}'s Recap" else "My Listening Recap",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 20.sp
                ),
                color = fgPrimary
            )
            Text(
                text = "${summary.listenerPersona} · ${summary.peakTimeLabel}",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = fgSecondary
            )
        }

        // Cover + headline stats
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(boxFill)
                .border(0.75.dp, boxBorder, RoundedCornerShape(16.dp))
                .padding(12.dp)
        ) {
            if (topArt != null) {
                AudraArtwork(
                    spec = topArt,
                    modifier = Modifier.size(64.dp),
                    cornerRadius = 11.dp
                )
                Spacer(modifier = Modifier.width(14.dp))
            }
            Column {
                Text(
                    text = summary.formattedTime,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 22.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = fgPrimary
                )
                Text(
                    text = "${summary.totalPlays} plays · ${summary.uniqueSongs} songs · ${summary.uniqueArtists} artists",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = fgSecondary
                )
            }
        }

        // Compact Top 3 Songs & Top 3 Artists side-by-side preview
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(boxFill)
                    .border(0.7.dp, boxBorder, RoundedCornerShape(14.dp))
                    .padding(11.dp)
            ) {
                Text(
                    text = "TOP SONGS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp,
                        letterSpacing = 0.8.sp
                    ),
                    color = highlight
                )
                summary.topSongs.take(5).forEachIndexed { idx, s ->
                    Text(
                        text = "${idx + 1}. ${s.track.title}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = fgPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(boxFill)
                    .border(0.7.dp, boxBorder, RoundedCornerShape(14.dp))
                    .padding(11.dp)
            ) {
                Text(
                    text = "TOP ARTISTS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp,
                        letterSpacing = 0.8.sp
                    ),
                    color = highlight
                )
                summary.topArtists.take(5).forEachIndexed { idx, a ->
                    Text(
                        text = "${idx + 1}. ${a.name}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = fgPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Audra Music Player",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.5.sp),
                color = fgSecondary
            )
            Text(
                text = "audra-player.vercel.app",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                color = fgSecondary.copy(alpha = 0.78f)
            )
        }
    }
}
