package com.audra.music.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.audra.music.data.history.RecapAnalytics
import com.audra.music.data.history.RecapCardKind
import com.audra.music.data.history.RecapCardTheme
import com.audra.music.data.history.RecapPeriod
import com.audra.music.data.history.RecapSummary
import com.audra.music.data.model.Track
import com.audra.music.ui.components.AudraArtwork
import com.audra.music.ui.state.AudraUiState
import com.audra.music.ui.theme.AudraTextPrimary
import com.audra.music.ui.theme.AudraTextSecondary
import com.audra.music.ui.theme.LocalAudraPalette
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Ultra-slim single-row Recap banner placed on Home only on Fridays (Weekly),
 * the last 2 days of each month (Monthly), and 1 week before New Year (Yearly / Overall).
 */
@Composable
fun HomeRecapBannerCard(
    label: String,
    onOpenRecap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAudraPalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.surfaceBg)
            .border(0.75.dp, palette.borderColor, RoundedCornerShape(14.dp))
            .clickable(onClick = onOpenRecap)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = null,
            tint = AudraTextPrimary,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp
            ),
            color = AudraTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = "Open Recap",
            tint = AudraTextSecondary,
            modifier = Modifier.size(20.dp)
        )
    }
}

/**
 * Full-screen edge-to-edge Spotify Wrapped 2024–inspired Audra Recap.
 * Each slide has its own vivid artistic generative canvas (stepped pixel diamonds,
 * glowing 3D kinetic ribbons, slanted bold color blocks, rainbow sweep) and exports
 * directly as a matching 1080×1920 PNG via Share or Save.
 */
@Composable
fun RecapScreen(
    uiState: AudraUiState,
    initialPeriod: RecapPeriod = RecapPeriod.ALL_TIME,
    onBack: () -> Unit,
    onPlayTrack: (Track, List<Track>, String) -> Unit,
    onOpenArtist: (String, String?) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var isExporting by remember { mutableStateOf(false) }

    val favoriteIds = remember(uiState.tracks) {
        uiState.tracks.filter { it.isFavorite }.map { it.id }.toSet()
    }
    val summary = remember(initialPeriod, uiState.historyEntries, uiState.playEvents, favoriteIds, uiState.tracks) {
        RecapAnalytics.compute(
            period = initialPeriod,
            historyEntries = uiState.historyEntries,
            playEvents = uiState.playEvents,
            favoriteTrackIds = favoriteIds,
            allTracks = uiState.tracks
        )
    }

    val cards = remember(summary) {
        buildList {
            add(RecapCardKind.TIME_LISTENED)
            if (summary.topSongs.isNotEmpty()) add(RecapCardKind.TOP_SONG)
            if (summary.topSongs.size >= 2) add(RecapCardKind.TOP_SONGS)
            if (summary.topArtists.isNotEmpty()) add(RecapCardKind.TOP_ARTIST)
            if (summary.topArtists.size >= 2) add(RecapCardKind.TOP_ARTISTS)
            add(RecapCardKind.VIBE)
            add(RecapCardKind.SUMMARY)
        }
    }

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { cards.size })
    val activeCard = cards.getOrElse(pagerState.currentPage) { RecapCardKind.TIME_LISTENED }
    val userName = uiState.settings.ytAccount?.name?.substringBefore(" ")?.takeIf { it.isNotBlank() }

    val motion = rememberInfiniteTransition(label = "wrappedRibbonWave")
    val wavePhase by motion.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wrappedPhase"
    )

    fun shareCurrentSlide() {
        if (isExporting || summary.isEmpty) return
        scope.launch {
            isExporting = true
            val ok = RecapAnalytics.shareStoryCard(context, summary, activeCard, RecapCardTheme.ARTWORK_GLOW, userName)
            isExporting = false
            if (!ok) onShowMessage("Could not open share sheet")
        }
    }

    fun saveCurrentSlide() {
        if (isExporting || summary.isEmpty) return
        scope.launch {
            isExporting = true
            val ok = RecapAnalytics.saveStoryCardToGallery(context, summary, activeCard, RecapCardTheme.ARTWORK_GLOW, userName)
            isExporting = false
            onShowMessage(if (ok) "Saved ${activeCard.label} photo to Gallery" else "Could not save photo")
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF050507))
    ) {
        if (summary.isEmpty) {
            // Artistic Empty State
            WrappedKineticRibbonCanvas(wavePhase = wavePhase, modifier = Modifier.fillMaxSize())
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(34.dp)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "No listening history yet",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Play your favorite tracks and come back to swipe through your colorful Audra Recap story cards.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.78f),
                    textAlign = TextAlign.Center
                )
            }
        } else {
            // ── Full-Bleed Edge-to-Edge Swipeable Wrapped Story Slides ──
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                WrappedArtisticSlide(
                    summary = summary,
                    cardKind = cards[page],
                    userName = userName,
                    wavePhase = wavePhase,
                    onPlayTopSongs = {
                        val list = summary.topSongs.map { it.track }
                        if (list.isNotEmpty()) {
                            onPlayTrack(list.first(), list, "Audra Recap")
                        }
                    },
                    onOpenArtist = onOpenArtist
                )
            }
        }

        // ── Top Floating Story Progress Bars + Period Switcher + Close ──
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.58f), Color.Transparent)
                    )
                )
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            if (!summary.isEmpty) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    cards.indices.forEach { idx ->
                        val activeOrDone = idx <= pagerState.currentPage
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(3.2.dp)
                                .clip(CircleShape)
                                .background(
                                    if (activeOrDone) Color.White
                                    else Color.White.copy(alpha = 0.32f)
                                )
                                .clickable {
                                    scope.launch { pagerState.animateScrollToPage(idx) }
                                }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "AUDRA RECAP",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.4.sp,
                        fontSize = 11.sp
                    ),
                    color = Color.White
                )

                Spacer(modifier = Modifier.weight(1f))

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.42f))
                        .border(0.7.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                        .clickable(onClick = onBack)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close Recap",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // ── Bottom Floating Share & Save Action Bar (Exact Spotify Wrapped Style) ──
        if (!summary.isEmpty) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.62f))
                        )
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1.35f)
                        .height(48.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable(enabled = !isExporting, onClick = ::shareCurrentSlide)
                ) {
                    if (isExporting) {
                        CircularProgressIndicator(
                            color = Color.Black,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Share this story",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.5.sp
                        ),
                        color = Color.Black
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(0.95f)
                        .height(48.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .border(1.dp, Color.White.copy(alpha = 0.34f), CircleShape)
                        .clickable(enabled = !isExporting, onClick = ::saveCurrentSlide)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Save",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        ),
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun WrappedArtisticSlide(
    summary: RecapSummary,
    cardKind: RecapCardKind,
    userName: String?,
    wavePhase: Float,
    onPlayTopSongs: () -> Unit,
    onOpenArtist: (String, String?) -> Unit
) {
    val leadTrack = summary.topSongs.firstOrNull()?.track
    val topArtist = summary.topArtists.firstOrNull()

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. Vivid Generative Artistic Background per Slide
        when (cardKind) {
            RecapCardKind.TIME_LISTENED -> {
                WrappedKineticRibbonCanvas(wavePhase = wavePhase, modifier = Modifier.fillMaxSize())
            }
            RecapCardKind.TOP_SONG -> {
                WrappedPixelDiamondCanvas(
                    centerColor = Color(0xFFFFE600),
                    mosaicColors = listOf(
                        Color(0xFF80ED99),
                        Color(0xFF00E5FF),
                        Color(0xFF2563EB),
                        Color(0xFF1D1B84),
                        Color(0xFF05050A)
                    ),
                    modifier = Modifier.fillMaxSize()
                )
            }
            RecapCardKind.TOP_SONGS -> {
                WrappedSlantedPosterCanvas(
                    posterColor = Color(0xFFF9E600),
                    mosaicColors = listOf(Color(0xFF00E5FF), Color(0xFF2563EB), Color(0xFF80ED99), Color(0xFF06070B)),
                    slantDownLeft = false,
                    modifier = Modifier.fillMaxSize()
                )
            }
            RecapCardKind.TOP_ARTIST -> {
                WrappedPixelDiamondCanvas(
                    centerColor = Color(0xFFFF3300),
                    mosaicColors = listOf(
                        Color(0xFF80FF00),
                        Color(0xFF00D66C),
                        Color(0xFF007F5F),
                        Color(0xFF081C15),
                        Color(0xFF050507)
                    ),
                    modifier = Modifier.fillMaxSize()
                )
            }
            RecapCardKind.TOP_ARTISTS -> {
                WrappedSlantedPosterCanvas(
                    posterColor = Color(0xFF2CC3FF),
                    mosaicColors = listOf(Color(0xFFFF006E), Color(0xFFFF2E63), Color(0xFFFF6B00), Color(0xFF1A002B)),
                    slantDownLeft = true,
                    modifier = Modifier.fillMaxSize()
                )
            }
            RecapCardKind.VIBE -> {
                WrappedRainbowSweepCanvas(wavePhase = wavePhase, modifier = Modifier.fillMaxSize())
            }
            RecapCardKind.SUMMARY -> {
                WrappedFinalRibbonCanvas(wavePhase = wavePhase, modifier = Modifier.fillMaxSize())
            }
        }

        // 2. Bold Editorial Foreground Content (Zero Gray Clutter Boxes!)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(top = 68.dp, bottom = 86.dp, start = 26.dp, end = 26.dp)
        ) {
            when (cardKind) {
                RecapCardKind.TIME_LISTENED -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (!userName.isNullOrBlank()) "Hi $userName" else "Your Audra Recap",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.5.sp
                            ),
                            color = Color(0xFFFF4D6D)
                        )
                        Text(
                            text = "You listened for",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 29.sp,
                                letterSpacing = (-0.5).sp
                            ),
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = summary.formattedTime,
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontWeight = FontWeight.Black,
                                fontSize = 54.sp,
                                letterSpacing = (-1.6).sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = Color(0xFFFFD60A),
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${summary.totalPlays} plays · ${summary.uniqueSongs} songs · ${summary.uniqueArtists} artists",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = Color.White.copy(alpha = 0.88f),
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "${summary.streakDays}-day streak · ${summary.peakTimeLabel}",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFF00F5D4),
                            textAlign = TextAlign.Center
                        )
                    }
                }

                RecapCardKind.TOP_SONG -> {
                    val topSong = summary.topSongs.firstOrNull()
                    if (topSong != null) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AudraArtwork(
                                spec = topSong.track.artwork,
                                modifier = Modifier
                                    .size(214.dp)
                                    .shadow(24.dp, RoundedCornerShape(14.dp)),
                                cornerRadius = 14.dp,
                                showGlassRim = false
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "YOUR #1 SONG WAS",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.6.sp
                                ),
                                color = Color(0xFF111114)
                            )
                            Text(
                                text = topSong.track.title,
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    fontWeight = FontWeight.Black,
                                    fontSize = 31.sp,
                                    letterSpacing = (-0.7).sp
                                ),
                                color = Color(0xFF0A0A0D),
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = topSong.track.artist,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFF23232A),
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Played ${topSong.playCount} times · ${topSong.minutesListened} min",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = Color(0xFF1D4ED8)
                                )
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF0B0B0E))
                                        .clickable(onClick = onPlayTopSongs)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Play top songs",
                                        tint = Color(0xFFFFE600),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                RecapCardKind.TOP_SONGS -> {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "My Top Songs",
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontWeight = FontWeight.Black,
                                fontSize = 32.sp,
                                letterSpacing = (-0.8).sp
                            ),
                            color = Color(0xFF0A0A0D)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        summary.topSongs.take(5).forEachIndexed { idx, stat ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(onClick = onPlayTopSongs)
                                    .padding(vertical = 3.dp)
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontWeight = FontWeight.Black,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = Color(0xFF0A0A0D),
                                    modifier = Modifier.width(28.dp)
                                )
                                AudraArtwork(
                                    spec = stat.track.artwork,
                                    modifier = Modifier.size(50.dp),
                                    cornerRadius = 8.dp,
                                    showGlassRim = false
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stat.track.title,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 15.5.sp
                                        ),
                                        color = Color(0xFF0A0A0D),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = stat.track.artist,
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                        color = Color(0xFF2B2B33),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "${stat.playCount}×",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.Black,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = Color(0xFF0A0A0D)
                                )
                            }
                        }
                    }
                }

                RecapCardKind.TOP_ARTIST -> {
                    if (topArtist != null) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.clickable {
                                onOpenArtist(topArtist.name, topArtist.artwork.imageUri)
                            }
                        ) {
                            AudraArtwork(
                                spec = topArtist.artwork,
                                modifier = Modifier
                                    .size(214.dp)
                                    .shadow(24.dp, CircleShape),
                                shape = CircleShape,
                                showGlassRim = false
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "YOUR #1 ARTIST WAS",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.6.sp
                                ),
                                color = Color(0xFF0B0B0E)
                            )
                            Text(
                                text = topArtist.name,
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontWeight = FontWeight.Black,
                                    fontSize = 36.sp,
                                    letterSpacing = (-0.8).sp
                                ),
                                color = Color.White,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${topArtist.playCount} plays · ${topArtist.minutesListened} minutes",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = Color(0xFF0B0B0E)
                            )
                            Text(
                                text = "Top track: ${topArtist.topSongTitle}",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFFFFF3B0),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                RecapCardKind.TOP_ARTISTS -> {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "My Top Artists",
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontWeight = FontWeight.Black,
                                fontSize = 32.sp,
                                letterSpacing = (-0.8).sp
                            ),
                            color = Color(0xFF0A0A0D)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        summary.topArtists.take(5).forEachIndexed { idx, artist ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onOpenArtist(artist.name, artist.artwork.imageUri) }
                                    .padding(vertical = 3.dp)
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontWeight = FontWeight.Black,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = Color(0xFF0A0A0D),
                                    modifier = Modifier.width(28.dp)
                                )
                                AudraArtwork(
                                    spec = artist.artwork,
                                    modifier = Modifier.size(50.dp),
                                    shape = CircleShape,
                                    showGlassRim = false
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = artist.name,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 15.5.sp
                                        ),
                                        color = Color(0xFF0A0A0D),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Top: ${artist.topSongTitle}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                        color = Color(0xFF0A2E4D),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "${artist.playCount} plays",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = Color(0xFF0A0A0D)
                                )
                            }
                        }
                    }
                }

                RecapCardKind.VIBE -> {
                    val mix = summary.sourceMix
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "YOUR LISTENING VIBE",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.8.sp
                            ),
                            color = Color(0xFFFFD60A)
                        )
                        Text(
                            text = summary.listenerPersona,
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontWeight = FontWeight.Black,
                                fontSize = 38.sp,
                                letterSpacing = (-0.9).sp
                            ),
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = summary.personaTagline,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            color = Color.White.copy(alpha = 0.88f),
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "${summary.peakTimeLabel}  ·  ${mix.hiResPct}% Hi-Res",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = Color(0xFF00F5D4)
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            WrappedColorPill("Stream ${mix.streamingPct}%", Color(0xFF3A86FF))
                            WrappedColorPill("Local ${mix.localPct}%", Color(0xFF00D66C))
                            WrappedColorPill("Offline ${mix.downloadedPct}%", Color(0xFFFFBE0B))
                        }
                    }
                }

                RecapCardKind.SUMMARY -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (leadTrack != null) {
                            AudraArtwork(
                                spec = leadTrack.artwork,
                                modifier = Modifier
                                    .size(164.dp)
                                    .shadow(24.dp, RoundedCornerShape(16.dp)),
                                cornerRadius = 16.dp,
                                showGlassRim = false
                            )
                        }

                        // Exact Spotify Wrapped Final Card 2-Column Top Artists | Top Songs
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "Top Artists",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = Color(0xFFFFD60A)
                                )
                                summary.topArtists.take(5).forEachIndexed { idx, a ->
                                    Text(
                                        text = "${idx + 1}  ${a.name}",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        ),
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Column(
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "Top Songs",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = Color(0xFF00F5D4)
                                )
                                summary.topSongs.take(5).forEachIndexed { idx, s ->
                                    Text(
                                        text = "${idx + 1}  ${s.track.title}",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        ),
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        // Bottom 2-Column Big Stat Callout
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Time Listened",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color(0xFFFF4D6D)
                                )
                                Text(
                                    text = summary.formattedTime,
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontWeight = FontWeight.Black,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = Color.White,
                                    maxLines = 1
                                )
                                Text(
                                    text = "${summary.totalPlays} plays",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.72f)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Top Vibe",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color(0xFF00F5D4)
                                )
                                Text(
                                    text = summary.listenerPersona,
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.Black,
                                        fontSize = 20.sp
                                    ),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = summary.peakTimeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.72f),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WrappedColorPill(text: String, bg: Color) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .padding(horizontal = 11.dp, vertical = 5.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.ExtraBold,
                fontSize = 11.sp,
                fontFeatureSettings = "tnum"
            ),
            color = Color(0xFF060608)
        )
    }
}

/** Stepped 3D glowing magenta/crimson/orange kinetic prism ribbons on deep black. */
@Composable
private fun WrappedKineticRibbonCanvas(wavePhase: Float, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.background(Color(0xFF050507))) {
        val w = size.width
        val h = size.height
        val topPalette = listOf(Color(0xFF4A004E), Color(0xFFB5179E), Color(0xFFFF006E), Color(0xFFFF4D6D), Color(0xFFFF8500))
        val botPalette = listOf(Color(0xFFFF8500), Color(0xFFFF006E), Color(0xFFB5179E), Color(0xFF7209B7), Color(0xFF240046))
        val drift = sin(wavePhase) * 14f

        for (i in 0 until 12) {
            val f = i / 11f
            val col = topPalette[(f * (topPalette.size - 1)).roundToInt().coerceIn(0, topPalette.lastIndex)]
            val yBase = h * 0.02f + i * (h * 0.018f) + drift * (0.4f + f)
            val path = Path().apply {
                moveTo(-24f, yBase)
                lineTo(w * 0.54f - i * 8f, yBase + h * 0.135f)
                lineTo(w + 24f, yBase - h * 0.015f)
                lineTo(w + 24f, yBase + h * 0.022f)
                lineTo(w * 0.54f - i * 8f, yBase + h * 0.172f)
                lineTo(-24f, yBase + h * 0.036f)
                close()
            }
            drawPath(path, col)
        }
        for (i in 0 until 12) {
            val f = i / 11f
            val col = botPalette[(f * (botPalette.size - 1)).roundToInt().coerceIn(0, botPalette.lastIndex)]
            val yBase = h * 0.78f + i * (h * 0.018f) - drift * (0.4f + f)
            val path = Path().apply {
                moveTo(-24f, yBase + h * 0.09f)
                lineTo(w * 0.44f + i * 7f, yBase - h * 0.055f)
                lineTo(w + 24f, yBase + h * 0.105f)
                lineTo(w + 24f, yBase + h * 0.14f)
                lineTo(w * 0.44f + i * 7f, yBase - h * 0.02f)
                lineTo(-24f, yBase + h * 0.125f)
                close()
            }
            drawPath(path, col)
        }
    }
}

/** Iconic Spotify Wrapped 2024 stepped pixel-diamond mosaic frame around a bold color block. */
@Composable
private fun WrappedPixelDiamondCanvas(
    centerColor: Color,
    mosaicColors: List<Color>,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.background(centerColor)) {
        val cols = 15
        val cell = size.width / cols
        val rows = (size.height / cell).toInt() + 1
        val cx = cols / 2f
        val cy = rows / 2f
        val maxDist = cols * 0.64f
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val dx = abs((c + 0.5f) - cx)
                val dy = abs((r + 0.5f) - cy) * 0.56f
                val d = dx + dy
                if (d > maxDist) {
                    val band = ((d - maxDist) / 0.85f).toInt().coerceIn(0, mosaicColors.lastIndex)
                    drawRect(
                        color = mosaicColors[band],
                        topLeft = Offset(c * cell, r * cell),
                        size = Size(cell + 1f, cell + 1f)
                    )
                }
            }
        }
    }
}

/** Bold slanted color-block poster (Acid Yellow or Electric Cyan) over vibrant mosaic/ribbon edges. */
@Composable
private fun WrappedSlantedPosterCanvas(
    posterColor: Color,
    mosaicColors: List<Color>,
    slantDownLeft: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.background(Color(0xFF06070B))) {
        val cols = 14
        val cell = size.width / cols
        val rows = (size.height / cell).toInt() + 1
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val edge = minOf(r, rows - 1 - r)
                if (edge <= 5) {
                    val idx = (edge + (c % 2)).coerceIn(0, mosaicColors.lastIndex)
                    drawRect(
                        color = mosaicColors[idx],
                        topLeft = Offset(c * cell, r * cell),
                        size = Size(cell + 1f, cell + 1f)
                    )
                }
            }
        }
        val w = size.width
        val h = size.height
        val path = Path().apply {
            if (!slantDownLeft) {
                moveTo(0f, h * 0.14f)
                lineTo(w, h * 0.10f)
                lineTo(w, h * 0.875f)
                lineTo(0f, h * 0.83f)
            } else {
                moveTo(0f, h * 0.12f)
                lineTo(w, h * 0.165f)
                lineTo(w, h * 0.84f)
                lineTo(0f, h * 0.885f)
            }
            close()
        }
        drawPath(path, posterColor)
    }
}

/** Sweeping iridescent rainbow 3D curved kinetic ribbons over deep obsidian black. */
@Composable
private fun WrappedRainbowSweepCanvas(wavePhase: Float, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.background(Color(0xFF060608))) {
        val w = size.width
        val h = size.height
        val colors = listOf(
            Color(0xFFFF006E),
            Color(0xFFFF4D00),
            Color(0xFFFFD60A),
            Color(0xFF00F5D4),
            Color(0xFF3A86FF),
            Color(0xFF8338EC)
        )
        val sway = sin(wavePhase) * 18f
        for (i in 0 until 16) {
            val t = i / 15f
            val col = colors[(t * (colors.size - 1)).roundToInt().coerceIn(0, colors.lastIndex)]
            val path = Path().apply {
                moveTo(w * 0.94f - i * 12f, h * 0.08f + i * 8f)
                cubicTo(
                    w * 0.04f + i * 6f + sway, h * 0.30f + i * 10f,
                    w * 0.08f + i * 13f - sway, h * 0.66f - i * 8f,
                    w * 0.88f - i * 9f, h * 0.90f - i * 6f
                )
            }
            drawPath(
                path = path,
                color = col.copy(alpha = (0.92f - i * 0.025f).coerceIn(0.45f, 0.92f)),
                style = Stroke(width = (32f - i * 0.9f).coerceAtLeast(10f), cap = StrokeCap.Round)
            )
        }
        drawRect(
            brush = Brush.verticalGradient(
                0f to Color.Transparent,
                0.28f to Color(0xC8060608),
                0.72f to Color(0xC8060608),
                1f to Color.Transparent,
                startY = h * 0.22f,
                endY = h * 0.80f
            ),
            topLeft = Offset(0f, h * 0.22f),
            size = Size(w, h * 0.58f)
        )
    }
}

/** Final Spotify Wrapped Summary poster backdrop: glowing magenta & electric-cyan diagonal folded ribbons. */
@Composable
private fun WrappedFinalRibbonCanvas(wavePhase: Float, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.background(Color(0xFF060608))) {
        val w = size.width
        val h = size.height
        val drift = sin(wavePhase) * 10f
        val magBands = listOf(Color(0xFF560BAD), Color(0xFFB5179E), Color(0xFFFF006E), Color(0xFFFF5E5B))
        for (i in 0 until 8) {
            val col = magBands[(i * magBands.size / 8).coerceIn(0, magBands.lastIndex)]
            val yOff = h * 0.11f + i * (h * 0.015f) + drift * 0.6f
            val path = Path().apply {
                moveTo(-20f, yOff + h * 0.11f)
                lineTo(w + 20f, yOff - h * 0.06f)
                lineTo(w + 20f, yOff - h * 0.035f)
                lineTo(-20f, yOff + h * 0.135f)
                close()
            }
            drawPath(path, col)
        }
        val cyanBands = listOf(Color(0xFF3A0CA3), Color(0xFF4361EE), Color(0xFF00BBF9), Color(0xFF00F5D4))
        for (i in 0 until 6) {
            val col = cyanBands[(i * cyanBands.size / 6).coerceIn(0, cyanBands.lastIndex)]
            val yOff = h * 0.78f + i * (h * 0.014f) - drift * 0.6f
            val path = Path().apply {
                moveTo(-20f, yOff - h * 0.02f)
                lineTo(w + 20f, yOff + h * 0.10f)
                lineTo(w + 20f, yOff + h * 0.125f)
                lineTo(-20f, yOff + h * 0.005f)
                close()
            }
            drawPath(path, col)
        }
    }
}
