package com.audra.music.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.CropSquare
import androidx.compose.material.icons.rounded.DiscFull
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MotionPhotosOn
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SettingsInputComponent
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.audra.music.data.model.AppAccentStyle
import com.audra.music.data.model.AppFontStyle
import com.audra.music.data.model.AppThemeSurface
import com.audra.music.data.model.ArtworkCornerStyle
import com.audra.music.data.model.AudioFormatInfo
import com.audra.music.data.model.HomeLayoutPreset
import com.audra.music.data.model.HomeSectionId
import com.audra.music.data.model.KeepScreenOnMode
import com.audra.music.data.model.LyricsAlignment
import com.audra.music.data.model.LyricsHighlightStyle
import com.audra.music.data.model.LyricsTextSize
import com.audra.music.data.model.MiniPlayerStyle
import com.audra.music.data.model.NavBarStyle
import com.audra.music.data.model.NowPlayingBgStyle
import com.audra.music.data.model.PlayButtonStyle
import com.audra.music.data.model.PlaybackTimeStyle
import com.audra.music.data.model.PlayerLayoutMode
import com.audra.music.data.model.PlayerParticleEffect
import com.audra.music.data.model.PlayerVisualStyle
import com.audra.music.data.model.ProgressBarStyle
import com.audra.music.data.model.QualityTier
import com.audra.music.data.model.SettingsState
import com.audra.music.data.model.TonearmColorStyle
import com.audra.music.data.model.TonearmStyle
import com.audra.music.data.model.UiDensity
import com.audra.music.data.model.VinylDeckFinish
import com.audra.music.ui.components.AudraArtwork
import com.audra.music.ui.components.AudraBackButton
import com.audra.music.ui.components.CircularVinylArtworkPlayer
import com.audra.music.ui.components.FloatingMiniPlayer
import com.audra.music.ui.components.MinimalAudioScrubber
import com.audra.music.ui.components.MusicReactiveBackdropCanvas
import com.audra.music.ui.components.NowPlayingParticleOverlay
import com.audra.music.ui.components.QualityBadge
import com.audra.music.ui.components.RetroCassettePlayer
import com.audra.music.ui.components.RingDotAudioScrubber
import com.audra.music.ui.components.SpinningCdDiscPlayer
import com.audra.music.ui.components.VinylTurntablePlayer
import com.audra.music.ui.components.WaveformAudioScrubber
import com.audra.music.ui.components.WaveformPulsePlayer
import com.audra.music.ui.components.WavyAudioScrubber
import com.audra.music.ui.state.AudraUiState
import com.audra.music.ui.theme.LocalAudraPalette
import com.audra.music.ui.theme.audraFontFamilyFor
import org.json.JSONObject
import java.util.Locale

enum class PersonalizeCategory(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val searchKeywords: List<String>
) {
    APPEARANCE(
        title = "Theme & Style",
        subtitle = "Themes, colors, backgrounds, fonts & density",
        icon = Icons.Outlined.Palette,
        searchKeywords = listOf("theme", "amoled", "dark", "light", "system", "accent", "color", "picker", "dynamic", "font", "serif", "mono", "density", "compact", "spacious", "background", "blurred", "reactive", "gradient", "solid")
    ),
    NOW_PLAYING(
        title = "Now Playing",
        subtitle = "Album art, player layout, seek bar & time",
        icon = Icons.Outlined.Album,
        searchKeywords = listOf("now playing", "player", "layout", "minimal", "classic", "modern", "artwork", "circular", "square", "rounded", "seek", "bar", "waveform", "wavy", "ring", "playback", "time", "remaining", "percent", "play button", "squircle", "glow", "badge")
    ),
    VISUALIZER(
        title = "Visualizer",
        subtitle = "Vinyl, tonearm, spectrum & particles",
        icon = Icons.Outlined.GraphicEq,
        searchKeywords = listOf("visualizer", "vinyl", "turntable", "tonearm", "realistic", "arm", "cd", "disc", "cassette", "spectrum", "particles", "embers", "cosmic", "sparkles", "petals", "deck", "walnut", "silver", "gold", "copper")
    ),
    AUDIO(
        title = "Audio",
        subtitle = "Equalizer, bass, normalization & hi-res",
        icon = Icons.Outlined.Equalizer,
        searchKeywords = listOf("audio", "equalizer", "eq", "bass", "vocal", "normalize", "loudness", "bit-perfect", "gapless", "dsp")
    ),
    LYRICS(
        title = "Lyrics",
        subtitle = "LRCLIB, typography, highlighting & scrolling",
        icon = Icons.Outlined.Subtitles,
        searchKeywords = listOf("lyrics", "lrclib", "synced", "highlight", "scroll", "auto-scroll", "timestamp", "text size", "alignment", "centered")
    ),
    HOME_SCREEN(
        title = "Home Screen",
        subtitle = "Sections, presets & bottom navigation",
        icon = Icons.Outlined.GridView,
        searchKeywords = listOf("home", "sections", "reorder", "hide", "quick picks", "listen again", "recap", "navigation", "nav bar", "dock", "grid")
    ),
    ANIMATIONS(
        title = "Animations & Gestures",
        subtitle = "Transitions, haptics, swipes & screen awake",
        icon = Icons.Outlined.Bolt,
        searchKeywords = listOf("animation", "gesture", "swipe", "pull down", "haptic", "vibration", "transition", "rotating", "keep screen on", "awake")
    ),
    MINI_PLAYER(
        title = "Mini-player & Notifications",
        subtitle = "Mini bar style, lock screen & media controls",
        icon = Icons.Outlined.Smartphone,
        searchKeywords = listOf("mini", "mini-player", "miniplayer", "notification", "lock screen", "widget", "capsule", "pill")
    ),
    ADVANCED(
        title = "Advanced",
        subtitle = "Studio presets, export & import themes",
        icon = Icons.Outlined.Tune,
        searchKeywords = listOf("advanced", "preset", "presets", "import", "export", "json", "braun", "cosmic", "soundwave", "editorial", "reset")
    )
}

@Composable
fun AppearanceScreen(
    uiState: AudraUiState,
    bottomContentPadding: Dp,
    initialCategory: PersonalizeCategory? = null,
    onBack: () -> Unit,
    onToggleHomeSection: (HomeSectionId) -> Unit = {},
    onMoveHomeSection: (HomeSectionId, Int) -> Unit = { _, _ -> },
    onSetShowHomeMoodPills: (Boolean) -> Unit = {},
    onApplyHomePreset: (HomeLayoutPreset) -> Unit = {},
    onResetHomeLayout: () -> Unit = {},
    onOpenAudioEngine: () -> Unit = {},
    onToggleBitPerfect: (Boolean) -> Unit = {},
    onToggleGapless: (Boolean) -> Unit = {},
    onToggleLoudness: (Boolean) -> Unit = {},
    onShowMessage: (String) -> Unit = {},
    onUpdateSettings: ((SettingsState) -> SettingsState) -> Unit
) {
    val context = LocalContext.current
    val settings = uiState.settings
    val engine = uiState.audioEngine
    val palette = LocalAudraPalette.current
    val isLight = palette.isLight
    val accent = palette.primaryGlow
    val textPrimary = palette.textPrimary
    val textSecondary = palette.textSecondary
    val cardBg = palette.surfaceBg
    val innerTileBg = palette.elevatedBg
    val dividerColor = palette.dividerColor
    val selectedTileBg = if (isLight) Color(0xFF111114) else Color.White
    val selectedTileContent = if (isLight) Color.White else Color.Black

    var activeCategory by remember(initialCategory) { mutableStateOf(initialCategory) }
    var previewPlaying by remember { mutableStateOf(true) }
    var compactPreview by remember { mutableStateOf(true) }
    var showCustomColorDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = activeCategory != null && initialCategory == null) {
        activeCategory = null
    }

    AnimatedContent(
        targetState = activeCategory,
        transitionSpec = {
            fadeIn(tween(180)) togetherWith fadeOut(tween(130))
        },
        label = "personalizeHubRouter"
    ) { page ->
        if (page == null) {
            // ═══════════════════════ 9-ROW PERSONALIZATION HUB ═══════════════════════
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.baseBg)
                    .statusBarsPadding(),
                contentPadding = PaddingValues(top = 8.dp, bottom = bottomContentPadding),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp)
                    ) {
                        AudraBackButton(onClick = onBack)
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Personalize",
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 32.sp,
                                letterSpacing = (-0.6).sp
                            ),
                            color = textPrimary
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Themes, player, tonearm, lyrics, gestures & presets",
                            style = MaterialTheme.typography.bodySmall,
                            color = textSecondary
                        )
                    }
                }

                // Exact Minimalist 9-Row Bordered Category Hub
                item {
                    val hubContainerBg = if (isLight) palette.surfaceBg else if (palette.amoledPureBlack) Color(0xFF060608) else palette.surfaceBg
                    val hubBorder = if (isLight) palette.borderColor else Color.White.copy(alpha = 0.12f)
                    val hubDivider = if (isLight) dividerColor else Color.White.copy(alpha = 0.08f)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(hubContainerBg)
                            .border(0.75.dp, hubBorder, RoundedCornerShape(20.dp))
                    ) {
                        PersonalizeCategory.entries.forEachIndexed { index, cat ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { activeCategory = cat }
                                    .padding(horizontal = 18.dp, vertical = 17.dp)
                            ) {
                                Icon(
                                    imageVector = cat.icon,
                                    contentDescription = null,
                                    tint = textPrimary.copy(alpha = 0.90f),
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(18.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = cat.title,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.5.sp
                                        ),
                                        color = textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = cat.subtitle,
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                                        color = textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = "Open ${cat.title}",
                                    tint = textSecondary.copy(alpha = 0.72f),
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            if (index < PersonalizeCategory.entries.lastIndex) {
                                HorizontalDivider(
                                    color = hubDivider,
                                    thickness = 0.7.dp
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // ═══════════════════════ SUB-PAGE CONTENT ═══════════════════════
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.baseBg)
                    .statusBarsPadding(),
                contentPadding = PaddingValues(top = 8.dp, bottom = bottomContentPadding),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Sub-Page Header (unified 18dp margin, AudraBackButton, 32sp bold title)
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp)
                    ) {
                        AudraBackButton(
                            onClick = {
                                if (initialCategory != null) onBack()
                                else activeCategory = null
                            }
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = page.title,
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 32.sp,
                                letterSpacing = (-0.6).sp
                            ),
                            color = textPrimary
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = page.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = textSecondary
                        )
                    }
                }

                // Show Live Interactive Preview on visual pages (Compact by default so controls stay visible!)
                if (page == PersonalizeCategory.APPEARANCE || page == PersonalizeCategory.NOW_PLAYING || page == PersonalizeCategory.VISUALIZER) {
                    item {
                        LivePlayerPreviewCard(
                            uiState = uiState,
                            previewPlaying = previewPlaying,
                            compact = compactPreview,
                            onTogglePreviewPlaying = { previewPlaying = !previewPlaying },
                            onToggleCompact = { compactPreview = !compactPreview }
                        )
                    }
                }

                when (page) {
                    // ────────── 1. APPEARANCE (Themes, colors, backgrounds, fonts, density) ──────────
                    PersonalizeCategory.APPEARANCE -> {
                        item {
                            AppearanceSection(label = "APP THEME") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(12.dp)) {
                                    AppThemeSurface.entries.chunked(2).forEach { pair ->
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                            pair.forEach { mode ->
                                                val selected = settings.appThemeSurface == mode
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .background(if (selected) selectedTileBg else innerTileBg)
                                                        .clickable {
                                                            onUpdateSettings {
                                                                it.copy(
                                                                    appThemeSurface = mode,
                                                                    amoledPureBlack = mode == AppThemeSurface.AMOLED
                                                                )
                                                            }
                                                        }
                                                        .padding(horizontal = 12.dp, vertical = 12.dp)
                                                ) {
                                                    ThemeModeSwatch(mode = mode, selected = selected, modifier = Modifier.size(22.dp))
                                                    Spacer(modifier = Modifier.width(10.dp))
                                                    Text(
                                                        text = mode.label,
                                                        style = MaterialTheme.typography.labelLarge.copy(
                                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                        ),
                                                        color = if (selected) selectedTileContent else textPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    if (selected) {
                                                        Icon(Icons.Rounded.Check, null, tint = selectedTileContent, modifier = Modifier.size(16.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            AppearanceSection(label = "ACCENT COLOR & DYNAMIC THEME") {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(AppAccentStyle.entries) { style ->
                                        val selected = settings.appAccentStyle == style
                                        val resolved = style.resolveColor(settings.customAccentArgb)
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable {
                                                    if (style == AppAccentStyle.CUSTOM) {
                                                        showCustomColorDialog = true
                                                    } else {
                                                        onUpdateSettings {
                                                            it.copy(
                                                                appAccentStyle = style,
                                                                dynamicArtworkTheme = style == AppAccentStyle.DYNAMIC
                                                            )
                                                        }
                                                    }
                                                }
                                                .padding(horizontal = 4.dp, vertical = 2.dp)
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .size(42.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        when {
                                                            style == AppAccentStyle.DYNAMIC -> Brush.sweepGradient(
                                                                listOf(
                                                                    Color(0xFFFF3B6B), Color(0xFFF59E0B), Color(0xFF1DB954),
                                                                    Color(0xFF38BDF8), Color(0xFFA855F7), Color(0xFFFF3B6B)
                                                                )
                                                            )
                                                            resolved != null -> Brush.linearGradient(listOf(resolved, resolved))
                                                            else -> Brush.linearGradient(listOf(accent, accent))
                                                        }
                                                    )
                                                    .border(
                                                        width = if (selected) 2.5.dp else 1.dp,
                                                        color = if (selected) textPrimary else palette.borderColor,
                                                        shape = CircleShape
                                                    )
                                            ) {
                                                when {
                                                    style == AppAccentStyle.CUSTOM && !selected -> Icon(
                                                        Icons.Rounded.ColorLens, "Custom color", tint = Color.White, modifier = Modifier.size(20.dp)
                                                    )
                                                    selected -> Icon(
                                                        Icons.Rounded.Check, null,
                                                        tint = if (style == AppAccentStyle.WHITE) Color.Black else Color.White,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = style.label,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                color = if (selected) textPrimary else textSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            AppearanceSection(label = "PLAYER BACKGROUND") {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(NowPlayingBgStyle.entries) { bgStyle ->
                                        val selected = settings.nowPlayingBgStyle == bgStyle
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(if (selected) selectedTileBg else innerTileBg)
                                                .clickable {
                                                    onUpdateSettings {
                                                        it.copy(
                                                            nowPlayingBgStyle = bgStyle,
                                                            nowPlayingAmbientGlow = bgStyle != NowPlayingBgStyle.PURE_DARK
                                                        )
                                                    }
                                                }
                                                .padding(horizontal = 14.dp, vertical = 8.dp)
                                        ) {
                                            Text(
                                                text = bgStyle.label,
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                color = if (selected) selectedTileContent else textSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            var fontMenuExpanded by remember { mutableStateOf(false) }
                            val activeFont = settings.appFontStyle
                            val activeFontFamily = remember(activeFont) { audraFontFamilyFor(activeFont) }
                            val chevronRotation by animateFloatAsState(
                                targetValue = if (fontMenuExpanded) 180f else 0f,
                                animationSpec = tween(200),
                                label = "fontChevron"
                            )
                            AppearanceSection(label = "APP FONT & DENSITY") {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { fontMenuExpanded = !fontMenuExpanded }
                                        .padding(horizontal = 16.dp, vertical = 14.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(innerTileBg)
                                    ) {
                                        Text(
                                            text = "Aa",
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontFamily = activeFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 17.sp
                                            ),
                                            color = textPrimary
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = activeFont.dropdownDisplayName,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = activeFontFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 15.sp
                                            ),
                                            color = textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(activeFont.subtitle, style = MaterialTheme.typography.bodySmall, color = textSecondary)
                                    }
                                    Icon(
                                        Icons.Rounded.KeyboardArrowDown, null, tint = textSecondary,
                                        modifier = Modifier.size(22.dp).rotate(chevronRotation)
                                    )
                                }
                                AnimatedVisibility(
                                    visible = fontMenuExpanded,
                                    enter = fadeIn(tween(180)) + expandVertically(tween(220)),
                                    exit = fadeOut(tween(140)) + shrinkVertically(tween(180))
                                ) {
                                    Column {
                                        HorizontalDivider(color = dividerColor, thickness = 0.7.dp)
                                        AppFontStyle.entries.forEachIndexed { idx, font ->
                                            val sel = settings.appFontStyle == font
                                            val fam = remember(font) { audraFontFamilyFor(font) }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(if (sel) innerTileBg.copy(alpha = 0.65f) else Color.Transparent)
                                                    .clickable {
                                                        onUpdateSettings { it.copy(appFontStyle = font) }
                                                        fontMenuExpanded = false
                                                    }
                                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                                            ) {
                                                Text(
                                                    text = "Aa",
                                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = fam, fontWeight = FontWeight.Bold),
                                                    color = if (sel) textPrimary else textSecondary,
                                                    modifier = Modifier.width(34.dp)
                                                )
                                                Text(
                                                    text = font.dropdownDisplayName,
                                                    style = MaterialTheme.typography.bodyLarge.copy(
                                                        fontFamily = fam,
                                                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal
                                                    ),
                                                    color = textPrimary,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                if (sel) Icon(Icons.Rounded.Check, null, tint = textPrimary, modifier = Modifier.size(18.dp))
                                            }
                                            if (idx < AppFontStyle.entries.lastIndex) {
                                                HorizontalDivider(color = dividerColor, thickness = 0.6.dp, modifier = Modifier.padding(start = 50.dp, end = 16.dp))
                                            }
                                        }
                                    }
                                }
                                HorizontalDivider(color = dividerColor, thickness = 0.7.dp)
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "UI Density",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = textPrimary.copy(alpha = 0.85f),
                                        modifier = Modifier.padding(start = 4.dp)
                                    )
                                    SegmentedSelectorRow(
                                        items = UiDensity.entries,
                                        selectedItem = settings.uiDensity,
                                        labelOf = { it.label },
                                        onSelect = { d -> onUpdateSettings { it.copy(uiDensity = d) } }
                                    )
                                }
                            }
                        }
                    }

                    // ────────── 2. NOW PLAYING (Album art, player layout, seek bar, time, buttons) ──────────
                    PersonalizeCategory.NOW_PLAYING -> {
                        item {
                            AppearanceSection(label = "PLAYER LAYOUT & ARTWORK") {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "Player Layout",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = textPrimary.copy(alpha = 0.85f),
                                        modifier = Modifier.padding(start = 4.dp)
                                    )
                                    SegmentedSelectorRow(
                                        items = PlayerLayoutMode.entries,
                                        selectedItem = settings.playerLayoutMode,
                                        labelOf = { it.label },
                                        onSelect = { mode -> onUpdateSettings { it.copy(playerLayoutMode = mode) } }
                                    )
                                    Text(
                                        text = settings.playerLayoutMode.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = textSecondary,
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    )

                                    HorizontalDivider(color = dividerColor, thickness = 0.7.dp)

                                    Text(
                                        text = "Album Artwork Shape",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = textPrimary.copy(alpha = 0.85f),
                                        modifier = Modifier.padding(start = 4.dp)
                                    )
                                    SegmentedSelectorRow(
                                        items = ArtworkCornerStyle.entries,
                                        selectedItem = settings.artworkCornerStyle,
                                        labelOf = { it.label },
                                        onSelect = { corner ->
                                            onUpdateSettings {
                                                it.copy(
                                                    artworkCornerStyle = corner,
                                                    playerVisualStyle = if (corner == ArtworkCornerStyle.CIRCULAR && it.playerVisualStyle == PlayerVisualStyle.POSTER) {
                                                        PlayerVisualStyle.CLASSIC
                                                    } else it.playerVisualStyle
                                                )
                                            }
                                        }
                                    )
                                }
                            }
                        }

                        item {
                            AppearanceSection(label = "SEEK BAR, TIME & CONTROLS") {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "Seek Bar Style",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = textPrimary.copy(alpha = 0.85f),
                                        modifier = Modifier.padding(start = 4.dp)
                                    )
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(ProgressBarStyle.entries) { style ->
                                            val sel = settings.progressBarStyle == style
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(if (sel) selectedTileBg else innerTileBg)
                                                    .clickable { onUpdateSettings { it.copy(progressBarStyle = style) } }
                                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                                            ) {
                                                Text(
                                                    text = style.label,
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium),
                                                    color = if (sel) selectedTileContent else textSecondary
                                                )
                                            }
                                        }
                                    }

                                    HorizontalDivider(color = dividerColor, thickness = 0.7.dp)

                                    Text(
                                        text = "Playback Time Style",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = textPrimary.copy(alpha = 0.85f),
                                        modifier = Modifier.padding(start = 4.dp)
                                    )
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(PlaybackTimeStyle.entries) { timeStyle ->
                                            val sel = settings.playbackTimeStyle == timeStyle
                                            Column(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(if (sel) selectedTileBg else innerTileBg)
                                                    .clickable { onUpdateSettings { it.copy(playbackTimeStyle = timeStyle) } }
                                                    .padding(horizontal = 13.dp, vertical = 9.dp)
                                            ) {
                                                Text(
                                                    text = timeStyle.label,
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (sel) FontWeight.Bold else FontWeight.SemiBold),
                                                    color = if (sel) selectedTileContent else textPrimary
                                                )
                                                Text(
                                                    text = timeStyle.previewSample,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                    color = if (sel) selectedTileContent.copy(alpha = 0.72f) else textSecondary
                                                )
                                            }
                                        }
                                    }

                                    HorizontalDivider(color = dividerColor, thickness = 0.7.dp)

                                    Text(
                                        text = "Play / Pause Button Style",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = textPrimary.copy(alpha = 0.85f),
                                        modifier = Modifier.padding(start = 4.dp)
                                    )
                                    SegmentedSelectorRow(
                                        items = PlayButtonStyle.entries,
                                        selectedItem = settings.playButtonStyle,
                                        labelOf = { it.label },
                                        onSelect = { style -> onUpdateSettings { it.copy(playButtonStyle = style) } }
                                    )
                                }
                            }
                        }

                        item {
                            AppearanceSection(label = "BADGES & DISPLAY") {
                                AppearanceSwitchRow(
                                    icon = Icons.Rounded.GraphicEq,
                                    title = "Show Hi-Fi Quality Badge",
                                    subtitle = "Display audio codec, sample rate & bitrate pills",
                                    checked = settings.showBitrateBadges,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(showBitrateBadges = v) } }
                                )
                                HorizontalDivider(color = dividerColor, thickness = 0.7.dp, modifier = Modifier.padding(start = 52.dp))
                                AppearanceSwitchRow(
                                    icon = Icons.Rounded.Tag,
                                    title = "Show Source Pill in Player",
                                    subtitle = "Show YOUTUBE MUSIC / LOCAL HI-RES label at the top",
                                    checked = settings.showSourcePillInPlayer,
                                    onCheckedChange = { v ->
                                        onUpdateSettings {
                                            it.copy(
                                                showSourcePillInPlayer = v,
                                                extended = it.extended.copy(hideSongStatus = !v)
                                            )
                                        }
                                    }
                                )
                                HorizontalDivider(color = dividerColor, thickness = 0.7.dp, modifier = Modifier.padding(start = 52.dp))
                                AppearanceSwitchRow(
                                    icon = Icons.Rounded.AutoAwesome,
                                    title = "Reduce Dynamic Blur",
                                    subtitle = "Replaces heavy blurred artwork backdrops with clean gradients",
                                    checked = settings.extended.reduceDynamicBlur,
                                    onCheckedChange = { v ->
                                        onUpdateSettings { it.copy(extended = it.extended.copy(reduceDynamicBlur = v)) }
                                    }
                                )
                                HorizontalDivider(color = dividerColor, thickness = 0.7.dp, modifier = Modifier.padding(start = 52.dp))
                                AppearanceSwitchRow(
                                    icon = Icons.Rounded.AutoAwesome,
                                    title = "Disable Blend Effects",
                                    subtitle = "Turns off ambient artwork washes and particle layers",
                                    checked = settings.extended.disableBlendEffects,
                                    onCheckedChange = { v ->
                                        onUpdateSettings { it.copy(extended = it.extended.copy(disableBlendEffects = v)) }
                                    }
                                )
                            }
                        }
                    }

                    // ────────── 3. VISUALIZER (Waveforms, spectrum, vinyl, tonearm, particles) ──────────
                    PersonalizeCategory.VISUALIZER -> {
                        item {
                            AppearanceSection(label = "VISUALIZER STYLE") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(12.dp)) {
                                    PlayerVisualStyle.entries.chunked(2).forEach { pair ->
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                            pair.forEach { style ->
                                                val sel = settings.playerVisualStyle == style
                                                val icon: ImageVector = when (style) {
                                                    PlayerVisualStyle.CLASSIC -> Icons.Rounded.CropSquare
                                                    PlayerVisualStyle.VINYL -> Icons.Rounded.Album
                                                    PlayerVisualStyle.CD_DISC -> Icons.Rounded.DiscFull
                                                    PlayerVisualStyle.CASSETTE -> Icons.Rounded.SettingsInputComponent
                                                    PlayerVisualStyle.WAVEFORM -> Icons.Rounded.GraphicEq
                                                    PlayerVisualStyle.POSTER -> Icons.Rounded.Fullscreen
                                                }
                                                Column(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .background(if (sel) selectedTileBg else innerTileBg)
                                                        .clickable { onUpdateSettings { it.copy(playerVisualStyle = style) } }
                                                        .padding(12.dp)
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Icon(icon, null, tint = if (sel) selectedTileContent else textPrimary.copy(alpha = 0.78f), modifier = Modifier.size(20.dp))
                                                        if (sel) Icon(Icons.Rounded.Check, null, tint = selectedTileContent, modifier = Modifier.size(16.dp))
                                                    }
                                                    Spacer(modifier = Modifier.height(8.dp))
                                                    Text(
                                                        text = style.label,
                                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                        color = if (sel) selectedTileContent else textPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = style.subtitle,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (sel) selectedTileContent.copy(alpha = 0.70f) else textSecondary,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (settings.playerVisualStyle == PlayerVisualStyle.VINYL || settings.playerVisualStyle == PlayerVisualStyle.CD_DISC) {
                            item {
                                AppearanceSection(label = "TONEARM STYLE & COLOR") {
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(12.dp)) {
                                        Text(
                                            text = "Tonearm Type",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = textPrimary.copy(alpha = 0.85f),
                                            modifier = Modifier.padding(start = 4.dp)
                                        )
                                        SegmentedSelectorRow(
                                            items = TonearmStyle.entries,
                                            selectedItem = settings.tonearmStyle,
                                            labelOf = { it.label },
                                            onSelect = { arm -> onUpdateSettings { it.copy(tonearmStyle = arm) } }
                                        )
                                        Text(
                                            text = settings.tonearmStyle.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = textSecondary,
                                            modifier = Modifier.padding(horizontal = 4.dp)
                                        )

                                        if (settings.tonearmStyle != TonearmStyle.NONE) {
                                            HorizontalDivider(color = dividerColor, thickness = 0.7.dp)
                                            Text(
                                                text = "Tonearm Color",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                color = textPrimary.copy(alpha = 0.85f),
                                                modifier = Modifier.padding(start = 4.dp)
                                            )
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                items(TonearmColorStyle.entries) { col ->
                                                    val sel = settings.tonearmColor == col
                                                    val swatch = col.lightMetal ?: accent
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                                                        modifier = Modifier
                                                            .clip(CircleShape)
                                                            .background(if (sel) selectedTileBg else innerTileBg)
                                                            .clickable { onUpdateSettings { it.copy(tonearmColor = col) } }
                                                            .padding(horizontal = 12.dp, vertical = 8.dp)
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(14.dp)
                                                                .clip(CircleShape)
                                                                .background(swatch)
                                                                .border(0.8.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                                                        )
                                                        Text(
                                                            text = col.label,
                                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium),
                                                            color = if (sel) selectedTileContent else textPrimary
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (settings.playerVisualStyle == PlayerVisualStyle.VINYL) {
                            item {
                                AppearanceSection(label = "VINYL DECK FINISH") {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(12.dp)) {
                                        VinylDeckFinish.entries.chunked(2).forEach { pair ->
                                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                                pair.forEach { finish ->
                                                    val sel = settings.vinylDeckFinish == finish
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .clip(RoundedCornerShape(14.dp))
                                                            .background(finish.midColor)
                                                            .border(
                                                                width = if (sel) 1.5.dp else 0.8.dp,
                                                                color = if (sel) finish.metalAccent else Color.White.copy(alpha = 0.14f),
                                                                shape = RoundedCornerShape(14.dp)
                                                            )
                                                            .clickable { onUpdateSettings { it.copy(vinylDeckFinish = finish) } }
                                                            .padding(horizontal = 12.dp, vertical = 12.dp)
                                                    ) {
                                                        Box(
                                                            contentAlignment = Alignment.Center,
                                                            modifier = Modifier
                                                                .size(22.dp)
                                                                .clip(CircleShape)
                                                                .background(finish.topColor)
                                                                .border(1.5.dp, finish.metalAccent, CircleShape)
                                                        ) {
                                                            if (sel) Icon(Icons.Rounded.Check, null, tint = finish.metalAccent, modifier = Modifier.size(13.dp))
                                                        }
                                                        Spacer(modifier = Modifier.width(10.dp))
                                                        Text(
                                                            text = finish.label,
                                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium),
                                                            color = Color.White,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            AppearanceSection(label = "PARTICLE EFFECTS & MOTION") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "Ambient Particles",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = textPrimary.copy(alpha = 0.85f),
                                        modifier = Modifier.padding(start = 4.dp)
                                    )
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(PlayerParticleEffect.entries) { eff ->
                                            val sel = settings.particleEffect == eff
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(if (sel) selectedTileBg else innerTileBg)
                                                    .clickable { onUpdateSettings { it.copy(particleEffect = eff) } }
                                                    .padding(horizontal = 13.dp, vertical = 8.dp)
                                            ) {
                                                if (eff != PlayerParticleEffect.NONE) {
                                                    Icon(Icons.Rounded.AutoAwesome, null, tint = if (sel) selectedTileContent else accent, modifier = Modifier.size(14.dp))
                                                }
                                                Text(
                                                    text = eff.label,
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium),
                                                    color = if (sel) selectedTileContent else textSecondary
                                                )
                                            }
                                        }
                                    }
                                }
                                HorizontalDivider(color = dividerColor, thickness = 0.7.dp)
                                AppearanceSwitchRow(
                                    icon = Icons.Rounded.RadioButtonChecked,
                                    title = "Moving Vinyl Tonearm",
                                    subtitle = "Tonearm drops onto vinyl on Play and tracks song progress",
                                    checked = settings.vinylTonearmMotion,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(vinylTonearmMotion = v) } }
                                )
                                HorizontalDivider(color = dividerColor, thickness = 0.7.dp, modifier = Modifier.padding(start = 52.dp))
                                AppearanceSwitchRow(
                                    icon = Icons.Rounded.MotionPhotosOn,
                                    title = "Rotating Circular Artwork",
                                    subtitle = "Spin circular album disc with smooth motor inertia",
                                    checked = settings.rotatingCircularArt,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(rotatingCircularArt = v) } }
                                )
                            }
                        }
                    }

                    // ────────── 4. AUDIO (Equalizer, bass, normalization, playback) ──────────
                    PersonalizeCategory.AUDIO -> {
                        item {
                            AppearanceSection(label = "SOUND & EQUALIZER") {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(onClick = onOpenAudioEngine)
                                        .padding(horizontal = 16.dp, vertical = 15.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(innerTileBg)
                                    ) {
                                        Icon(Icons.Rounded.Equalizer, null, tint = accent, modifier = Modifier.size(22.dp))
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "10-Band DSP & Equalizer",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
                                            color = textPrimary
                                        )
                                        Text(
                                            text = if (engine.bitPerfectEnabled) "Bit-Perfect active · DSP bypassed"
                                            else if (!engine.eqEnabled) "Equalizer Off · Tap to tune bass, vocals & presets"
                                            else "Active preset: ${engine.activePreset} · ${engine.activeOutputDevice.name}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = textSecondary, modifier = Modifier.size(20.dp))
                                }
                            }
                        }

                        item {
                            AppearanceSection(label = "PLAYBACK PROCESSING") {
                                AppearanceSwitchRow(
                                    icon = Icons.Rounded.GraphicEq,
                                    title = "Normalize Volume",
                                    subtitle = if (engine.bitPerfectEnabled) "Paused while Bit-Perfect Mode is active"
                                    else "Keep local files and streams at a balanced volume",
                                    checked = engine.loudnessNormalization,
                                    onCheckedChange = onToggleLoudness
                                )
                                HorizontalDivider(color = dividerColor, thickness = 0.7.dp, modifier = Modifier.padding(start = 52.dp))
                                AppearanceSwitchRow(
                                    icon = Icons.Rounded.AutoAwesome,
                                    title = "Gapless Playback",
                                    subtitle = "Seamless transitions between continuous album tracks",
                                    checked = engine.gaplessPlayback,
                                    onCheckedChange = onToggleGapless
                                )
                                HorizontalDivider(color = dividerColor, thickness = 0.7.dp, modifier = Modifier.padding(start = 52.dp))
                                AppearanceSwitchRow(
                                    icon = Icons.Rounded.Usb,
                                    title = "Bit-Perfect / Direct Mode",
                                    subtitle = if (engine.activeOutputDevice.supportsBitPerfect) "Direct Hi-Res PCM to ${engine.activeOutputDevice.name}"
                                    else "Requires USB-C DAC or Hi-Res Bluetooth (LHDCv5 / LDAC)",
                                    checked = engine.bitPerfectEnabled,
                                    onCheckedChange = { v ->
                                        if (engine.activeOutputDevice.supportsBitPerfect || !v) onToggleBitPerfect(v)
                                        else onShowMessage("Connect a USB-C DAC or Hi-Res Bluetooth device first")
                                    }
                                )
                            }
                        }
                    }

                    // ────────── 5. LYRICS (Typography, highlighting, scrolling) ──────────
                    PersonalizeCategory.LYRICS -> {
                        item {
                            // Live Synced Lyrics Preview Card
                            val align = if (settings.lyricsAlignment == LyricsAlignment.CENTER) TextAlign.Center else TextAlign.Start
                            val hAlign = if (settings.lyricsAlignment == LyricsAlignment.CENTER) Alignment.CenterHorizontally else Alignment.Start
                            val activeColor = when (settings.lyricsHighlightStyle) {
                                LyricsHighlightStyle.ACCENT_GLOW -> accent
                                else -> textPrimary
                            }
                            val activePillBg = if (settings.lyricsHighlightStyle == LyricsHighlightStyle.PILL) {
                                if (isLight) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.11f)
                            } else Color.Transparent

                            Column(
                                horizontalAlignment = hAlign,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(cardBg)
                                    .border(0.75.dp, palette.borderColor, RoundedCornerShape(22.dp))
                                    .padding(20.dp)
                            ) {
                                Text(
                                    text = "LIVE LYRICS PREVIEW",
                                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.9.sp),
                                    color = textSecondary
                                )
                                Text(
                                    text = "Midnight city lights are fading slow",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = (settings.lyricsTextSize.inactiveSp * 0.84f).sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = textPrimary.copy(alpha = 0.36f),
                                    textAlign = align,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Column(
                                    horizontalAlignment = hAlign,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(activePillBg)
                                        .padding(
                                            vertical = if (settings.lyricsHighlightStyle == LyricsHighlightStyle.PILL) 8.dp else 2.dp,
                                            horizontal = if (settings.lyricsHighlightStyle == LyricsHighlightStyle.PILL) 10.dp else 0.dp
                                        )
                                ) {
                                    Text(
                                        text = "Every frequency comes alive tonight",
                                        style = MaterialTheme.typography.headlineSmall.copy(
                                            fontSize = (settings.lyricsTextSize.activeSp * 0.86f).sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = activeColor,
                                        textAlign = align,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    if (settings.lyricsShowTimestamps) {
                                        Text(
                                            text = "1:24",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            color = accent.copy(alpha = 0.85f),
                                            modifier = Modifier.padding(top = 3.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "Lost inside the rhythm of the sound",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = (settings.lyricsTextSize.inactiveSp * 0.84f).sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = textPrimary.copy(alpha = 0.56f),
                                    textAlign = align,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        item {
                            AppearanceSection(label = "TYPOGRAPHY & HIGHLIGHTING") {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "Text Size",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = textPrimary.copy(alpha = 0.85f),
                                        modifier = Modifier.padding(start = 4.dp)
                                    )
                                    SegmentedSelectorRow(
                                        items = LyricsTextSize.entries,
                                        selectedItem = settings.lyricsTextSize,
                                        labelOf = { it.label },
                                        onSelect = { s -> onUpdateSettings { it.copy(lyricsTextSize = s) } }
                                    )

                                    HorizontalDivider(color = dividerColor, thickness = 0.7.dp)

                                    Text(
                                        text = "Alignment",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = textPrimary.copy(alpha = 0.85f),
                                        modifier = Modifier.padding(start = 4.dp)
                                    )
                                    SegmentedSelectorRow(
                                        items = LyricsAlignment.entries,
                                        selectedItem = settings.lyricsAlignment,
                                        labelOf = { it.label },
                                        onSelect = { a -> onUpdateSettings { it.copy(lyricsAlignment = a) } }
                                    )

                                    HorizontalDivider(color = dividerColor, thickness = 0.7.dp)

                                    Text(
                                        text = "Active Line Highlight",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = textPrimary.copy(alpha = 0.85f),
                                        modifier = Modifier.padding(start = 4.dp)
                                    )
                                    SegmentedSelectorRow(
                                        items = LyricsHighlightStyle.entries,
                                        selectedItem = settings.lyricsHighlightStyle,
                                        labelOf = { it.label },
                                        onSelect = { h -> onUpdateSettings { it.copy(lyricsHighlightStyle = h) } }
                                    )
                                }
                            }
                        }

                        item {
                            AppearanceSection(label = "SYNCING, SCROLLING & DISPLAY") {
                                AppearanceSwitchRow(
                                    icon = Icons.Rounded.AutoAwesome,
                                    title = "LRCLIB Synced Lyrics",
                                    subtitle = "Auto-fetch time-synced lyrics & cache offline",
                                    checked = settings.lrclibSyncedLyrics,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(lrclibSyncedLyrics = v) } }
                                )
                                HorizontalDivider(color = dividerColor, thickness = 0.7.dp, modifier = Modifier.padding(start = 52.dp))
                                AppearanceSwitchRow(
                                    icon = Icons.Rounded.Lyrics,
                                    title = "Current Lyric in Now Playing",
                                    subtitle = "Show the live synced line above the song title",
                                    checked = settings.showInlineLyricsInPlayer,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(showInlineLyricsInPlayer = v) } }
                                )
                                HorizontalDivider(color = dividerColor, thickness = 0.7.dp, modifier = Modifier.padding(start = 52.dp))
                                AppearanceSwitchRow(
                                    icon = Icons.Rounded.Animation,
                                    title = "Auto-Scroll Synced Lyrics",
                                    subtitle = "Automatically follow the active line as the song plays",
                                    checked = settings.lyricsAutoScroll,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(lyricsAutoScroll = v) } }
                                )
                                HorizontalDivider(color = dividerColor, thickness = 0.7.dp, modifier = Modifier.padding(start = 52.dp))
                                AppearanceSwitchRow(
                                    icon = Icons.Rounded.Schedule,
                                    title = "Show Line Timestamps",
                                    subtitle = "Display the timestamp under the active lyric line",
                                    checked = settings.lyricsShowTimestamps,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(lyricsShowTimestamps = v) } }
                                )
                                HorizontalDivider(color = dividerColor, thickness = 0.7.dp, modifier = Modifier.padding(start = 52.dp))
                                AppearanceSwitchRow(
                                    icon = Icons.Rounded.AutoAwesome,
                                    title = "Blur Unfocused Lyrics",
                                    subtitle = "Softly blurs inactive lyric lines so the active line stands out",
                                    checked = settings.extended.blurUnfocusedLyrics,
                                    onCheckedChange = { v ->
                                        onUpdateSettings { it.copy(extended = it.extended.copy(blurUnfocusedLyrics = v)) }
                                    }
                                )
                                HorizontalDivider(color = dividerColor, thickness = 0.7.dp, modifier = Modifier.padding(start = 52.dp))
                                AppearanceSwitchRow(
                                    icon = Icons.Rounded.Translate,
                                    title = "Auto-Romanize Lyrics",
                                    subtitle = "Shows offline Latin pronunciation under Korean, Japanese & Cyrillic lines",
                                    checked = settings.extended.autoRomanizeLyrics,
                                    onCheckedChange = { v ->
                                        onUpdateSettings { it.copy(extended = it.extended.copy(autoRomanizeLyrics = v)) }
                                    }
                                )
                            }
                        }
                    }

                    // ────────── 6. HOME SCREEN (Inline Presets, Sections, Order & Navigation) ──────────
                    PersonalizeCategory.HOME_SCREEN -> {
                        item {
                            AppearanceSection(label = "QUICK PRESETS") {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(12.dp)
                                ) {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(HomeLayoutPreset.entries) { preset ->
                                            val isMatch = settings.homeSectionOrder == preset.order &&
                                                settings.homeHiddenSections == preset.hidden &&
                                                settings.showHomeMoodPills == preset.showMoodPills
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .height(36.dp)
                                                    .clip(CircleShape)
                                                    .background(if (isMatch) selectedTileBg else innerTileBg)
                                                    .clickable { onApplyHomePreset(preset) }
                                                    .padding(horizontal = 15.dp)
                                            ) {
                                                Text(
                                                    text = preset.label,
                                                    style = MaterialTheme.typography.labelLarge.copy(
                                                        fontWeight = if (isMatch) FontWeight.Bold else FontWeight.Medium,
                                                        fontSize = 13.sp
                                                    ),
                                                    color = if (isMatch) selectedTileContent else textPrimary
                                                )
                                            }
                                        }
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 4.dp)
                                    ) {
                                        val shownCount = settings.homeSectionOrder.count { it !in settings.homeHiddenSections }
                                        Text(
                                            text = "$shownCount of ${settings.homeSectionOrder.size} sections shown",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = textSecondary
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(innerTileBg)
                                                .clickable(onClick = onResetHomeLayout)
                                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.RestartAlt,
                                                contentDescription = "Reset Home layout",
                                                tint = textPrimary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "Reset",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = textPrimary
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            val orderedSections = settings.homeSectionOrder
                            val hiddenSections = settings.homeHiddenSections
                            AppearanceSection(label = "HOME SECTIONS & ORDER") {
                                AppearanceSwitchRow(
                                    icon = Icons.Rounded.Tune,
                                    title = "Top Filter & Mood Pills",
                                    subtitle = "All, Music, Playlists, Local & live mood chips",
                                    checked = settings.showHomeMoodPills,
                                    onCheckedChange = onSetShowHomeMoodPills
                                )
                                HorizontalDivider(color = dividerColor, thickness = 0.7.dp)

                                orderedSections.forEachIndexed { idx, section ->
                                    val isEnabled = section !in hiddenSections
                                    val iconVec: ImageVector = when (section) {
                                        HomeSectionId.RECAP_CARD -> Icons.Rounded.AutoAwesome
                                        HomeSectionId.SHORTCUT_GRID -> Icons.Rounded.GridView
                                        HomeSectionId.LISTEN_AGAIN -> Icons.Rounded.History
                                        HomeSectionId.QUICK_PICKS -> Icons.Rounded.Bolt
                                        HomeSectionId.YOUR_LIBRARY -> Icons.Rounded.LibraryMusic
                                        HomeSectionId.TOP_CHARTS -> Icons.AutoMirrored.Rounded.TrendingUp
                                        HomeSectionId.NEW_RELEASES -> Icons.Rounded.NewReleases
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onToggleHomeSection(section) }
                                            .padding(start = 14.dp, end = 12.dp, top = 11.dp, bottom = 11.dp)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(innerTileBg)
                                                .alpha(if (isEnabled) 1f else 0.45f)
                                        ) {
                                            Icon(
                                                imageVector = iconVec,
                                                contentDescription = null,
                                                tint = textPrimary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(11.dp))
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .alpha(if (isEnabled) 1f else 0.48f)
                                        ) {
                                            Text(
                                                text = section.title,
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 14.5.sp
                                                ),
                                                color = textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = section.subtitle,
                                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                                                color = textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = { onMoveHomeSection(section, -1) },
                                                enabled = idx > 0,
                                                modifier = Modifier.size(30.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.KeyboardArrowUp,
                                                    contentDescription = "Move up",
                                                    tint = if (idx > 0) textPrimary else textSecondary.copy(alpha = 0.25f),
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = { onMoveHomeSection(section, 1) },
                                                enabled = idx < orderedSections.lastIndex,
                                                modifier = Modifier.size(30.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                                    contentDescription = "Move down",
                                                    tint = if (idx < orderedSections.lastIndex) textPrimary else textSecondary.copy(alpha = 0.25f),
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(4.dp))
                                        AudraIosSwitch(
                                            checked = isEnabled,
                                            onCheckedChange = { onToggleHomeSection(section) }
                                        )
                                    }
                                    if (idx < orderedSections.lastIndex) {
                                        HorizontalDivider(
                                            color = dividerColor,
                                            thickness = 0.6.dp,
                                            modifier = Modifier.padding(start = 58.dp, end = 14.dp)
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            AppearanceSection(label = "NAVIGATION BAR") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "Bottom Navigation Style",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = textPrimary.copy(alpha = 0.85f),
                                        modifier = Modifier.padding(start = 4.dp)
                                    )
                                    SegmentedSelectorRow(
                                        items = NavBarStyle.entries,
                                        selectedItem = settings.navBarStyle,
                                        labelOf = { it.label },
                                        onSelect = { style -> onUpdateSettings { it.copy(navBarStyle = style) } }
                                    )
                                }
                            }
                        }
                    }

                    // ────────── 7. ANIMATIONS & GESTURES ──────────
                    PersonalizeCategory.ANIMATIONS -> {
                        item {
                            AppearanceSection(label = "ANIMATIONS") {
                                AppearanceSwitchRow(
                                    icon = Icons.Rounded.Animation,
                                    title = "Smooth Album Transitions",
                                    subtitle = "Animated crossfade & gentle scale when skipping songs",
                                    checked = settings.smoothAlbumTransitions,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(smoothAlbumTransitions = v) } }
                                )
                                HorizontalDivider(color = dividerColor, thickness = 0.7.dp, modifier = Modifier.padding(start = 52.dp))
                                AppearanceSwitchRow(
                                    icon = Icons.Rounded.TouchApp,
                                    title = "Animated Play / Pause Button",
                                    subtitle = "Spring bounce & smooth icon morph on Play and Pause",
                                    checked = settings.animatedPlayButton,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(animatedPlayButton = v) } }
                                )
                                HorizontalDivider(color = dividerColor, thickness = 0.7.dp, modifier = Modifier.padding(start = 52.dp))
                                AppearanceSwitchRow(
                                    icon = Icons.Rounded.AutoAwesome,
                                    title = "Page Transition Animations",
                                    subtitle = "Smooth slide & fade transitions between screens",
                                    checked = settings.pageTransitionsEnabled,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(pageTransitionsEnabled = v) } }
                                )
                                HorizontalDivider(color = dividerColor, thickness = 0.7.dp, modifier = Modifier.padding(start = 52.dp))
                                AppearanceSwitchRow(
                                    icon = Icons.Rounded.MotionPhotosOn,
                                    title = "Rotating Vinyl & Circular Art",
                                    subtitle = "Spin artwork & vinyl records with smooth inertia",
                                    checked = settings.rotatingCircularArt,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(rotatingCircularArt = v) } }
                                )
                            }
                        }

                        item {
                            AppearanceSection(label = "GESTURES & FEEDBACK") {
                                AppearanceSwitchRow(
                                    icon = Icons.Rounded.Vibration,
                                    title = "Button Haptic Feedback",
                                    subtitle = "Tactile vibration ticks on transport buttons & gestures",
                                    checked = settings.hapticFeedbackEnabled,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(hapticFeedbackEnabled = v) } }
                                )
                                HorizontalDivider(color = dividerColor, thickness = 0.7.dp, modifier = Modifier.padding(start = 52.dp))
                                AppearanceSwitchRow(
                                    icon = Icons.Rounded.Swipe,
                                    title = "Swipe & Pull-Down Gestures",
                                    subtitle = "Swipe artwork to skip & pull down to minimize player",
                                    checked = settings.swipeGesturesEnabled,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(swipeGesturesEnabled = v) } }
                                )
                                HorizontalDivider(color = dividerColor, thickness = 0.7.dp)
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "Keep Screen On",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = textPrimary.copy(alpha = 0.85f),
                                        modifier = Modifier.padding(start = 4.dp)
                                    )
                                    SegmentedSelectorRow(
                                        items = KeepScreenOnMode.entries,
                                        selectedItem = settings.keepScreenOnMode,
                                        labelOf = { it.label },
                                        onSelect = { m -> onUpdateSettings { it.copy(keepScreenOnMode = m) } }
                                    )
                                }
                            }
                        }
                    }

                    // ────────── 8. MINI-PLAYER & NOTIFICATIONS ──────────
                    PersonalizeCategory.MINI_PLAYER -> {
                        item {
                            Box(modifier = Modifier.padding(horizontal = 4.dp)) {
                                FloatingMiniPlayer(
                                    track = uiState.currentTrack,
                                    isPlaying = previewPlaying,
                                    isResolvingStream = false,
                                    progress = if (uiState.hasActiveTrack) uiState.progress else 0.44f,
                                    bitPerfectActive = engine.bitPerfectEnabled,
                                    showQualityBadge = settings.showBitrateBadges,
                                    style = settings.miniPlayerStyle,
                                    swipeGesturesEnabled = false,
                                    hapticFeedbackEnabled = settings.hapticFeedbackEnabled,
                                    onExpand = {},
                                    onTogglePlayPause = { previewPlaying = !previewPlaying },
                                    onNext = {},
                                    onPrevious = {}
                                )
                            }
                        }

                        item {
                            AppearanceSection(label = "MINI-PLAYER STYLE") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(12.dp)) {
                                    SegmentedSelectorRow(
                                        items = MiniPlayerStyle.entries,
                                        selectedItem = settings.miniPlayerStyle,
                                        labelOf = { it.label },
                                        onSelect = { style -> onUpdateSettings { it.copy(miniPlayerStyle = style) } }
                                    )
                                    Text(
                                        text = settings.miniPlayerStyle.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = textSecondary,
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    )
                                }
                                HorizontalDivider(color = dividerColor, thickness = 0.7.dp)
                                AppearanceSwitchRow(
                                    icon = Icons.Rounded.Swipe,
                                    title = "Mini-Player Swipe Gestures",
                                    subtitle = "Swipe up to expand · Swipe left or right to change track",
                                    checked = settings.swipeGesturesEnabled,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(swipeGesturesEnabled = v) } }
                                )
                                HorizontalDivider(color = dividerColor, thickness = 0.7.dp, modifier = Modifier.padding(start = 52.dp))
                                AppearanceSwitchRow(
                                    icon = Icons.Rounded.GraphicEq,
                                    title = "Show Quality Pill on Mini-Player",
                                    subtitle = "Display codec badge beside artist name on wide screens",
                                    checked = settings.showBitrateBadges,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(showBitrateBadges = v) } }
                                )
                            }
                        }

                        item {
                            AppearanceSection(label = "LOCK SCREEN & MEDIA NOTIFICATIONS") {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            runCatching {
                                                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                }
                                                context.startActivity(intent)
                                            }.onFailure {
                                                onShowMessage("Open Android Settings → Apps → Audra → Notifications")
                                            }
                                        }
                                        .padding(horizontal = 16.dp, vertical = 15.dp)
                                ) {
                                    Icon(Icons.Rounded.NotificationsActive, null, tint = textPrimary.copy(alpha = 0.85f), modifier = Modifier.size(22.dp))
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "System Media Notification",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium, fontSize = 15.sp),
                                            color = textPrimary
                                        )
                                        Text(
                                            text = "Manage lock screen player, notification channel & artwork",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = textSecondary
                                        )
                                    }
                                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = textSecondary, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }

                    // ────────── 9. ADVANCED (1-Tap Presets, Export / Import Theme JSON, Reset) ──────────
                    PersonalizeCategory.ADVANCED -> {
                        item {
                            AppearanceSection(label = "1-TAP STUDIO PRESETS") {
                                val presets = remember { buildStudioPresets() }
                                presets.forEachIndexed { idx, preset ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                onUpdateSettings { preset.apply(it) }
                                                onShowMessage("Applied \"${preset.name}\" preset")
                                            }
                                            .padding(horizontal = 16.dp, vertical = 14.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(Brush.linearGradient(listOf(preset.swatchA, preset.swatchB)))
                                                .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                                        )
                                        Spacer(modifier = Modifier.width(14.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = preset.name,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
                                                color = textPrimary
                                            )
                                            Text(
                                                text = preset.description,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = "Apply",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = accent
                                        )
                                    }
                                    if (idx < presets.lastIndex) {
                                        HorizontalDivider(color = dividerColor, thickness = 0.7.dp, modifier = Modifier.padding(start = 64.dp))
                                    }
                                }
                            }
                        }

                        item {
                            AppearanceSection(label = "EXPORT & IMPORT THEME") {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            val exported = serializeThemePreset(settings)
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cm.setPrimaryClip(ClipData.newPlainText("Audra Theme Preset", exported))
                                            onShowMessage("Copied theme preset to clipboard")
                                        }
                                        .padding(horizontal = 16.dp, vertical = 14.dp)
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, null, tint = textPrimary.copy(alpha = 0.85f), modifier = Modifier.size(22.dp))
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Export Current Theme", style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp), color = textPrimary)
                                        Text("Copy your complete theme & player setup as shareable JSON", style = MaterialTheme.typography.bodySmall, color = textSecondary)
                                    }
                                }
                                HorizontalDivider(color = dividerColor, thickness = 0.7.dp, modifier = Modifier.padding(start = 52.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { showImportDialog = true }
                                        .padding(horizontal = 16.dp, vertical = 14.dp)
                                ) {
                                    Icon(Icons.Rounded.ContentPaste, null, tint = textPrimary.copy(alpha = 0.85f), modifier = Modifier.size(22.dp))
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Import Theme Preset", style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp), color = textPrimary)
                                        Text("Paste an AUDRA_THEME code to apply a saved configuration", style = MaterialTheme.typography.bodySmall, color = textSecondary)
                                    }
                                }
                            }
                        }

                        item {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(cardBg)
                                    .clickable {
                                        onUpdateSettings { resetAppearanceDefaults(it) }
                                        onShowMessage("Appearance reset to defaults")
                                    }
                                    .padding(vertical = 14.dp)
                            ) {
                                Icon(Icons.Rounded.RestartAlt, null, tint = textSecondary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Reset All Customization to Defaults",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = textPrimary.copy(alpha = 0.88f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCustomColorDialog) {
        CustomAccentColorPickerDialog(
            initialArgb = settings.customAccentArgb,
            onDismiss = { showCustomColorDialog = false },
            onSelectColor = { chosenArgb ->
                onUpdateSettings {
                    it.copy(
                        appAccentStyle = AppAccentStyle.CUSTOM,
                        customAccentArgb = chosenArgb,
                        dynamicArtworkTheme = false
                    )
                }
                showCustomColorDialog = false
            }
        )
    }

    if (showImportDialog) {
        ImportThemePresetDialog(
            onDismiss = { showImportDialog = false },
            onImport = { raw ->
                val applied = applySerializedThemePreset(settings, raw)
                if (applied != null) {
                    onUpdateSettings { applied }
                    onShowMessage("Theme preset imported!")
                    showImportDialog = false
                } else {
                    onShowMessage("Invalid AUDRA_THEME code")
                }
            }
        )
    }
}

@Composable
private fun LivePlayerPreviewCard(
    uiState: AudraUiState,
    previewPlaying: Boolean,
    compact: Boolean = true,
    onTogglePreviewPlaying: () -> Unit,
    onToggleCompact: () -> Unit = {}
) {
    val settings = uiState.settings
    val palette = LocalAudraPalette.current
    val isLight = palette.isLight
    val accent = palette.primaryGlow
    val previewArtwork = uiState.currentTrack.artwork
    val previewTitle = uiState.currentTrack.title.ifBlank { "Midnight Vinyl" }
    val previewArtist = uiState.currentTrack.artist.ifBlank { "Audra Studio Preview" }
    val previewFormat = if (uiState.hasActiveTrack) {
        uiState.currentTrack.format
    } else {
        AudioFormatInfo("FLAC", 24, 96000, 2400, QualityTier.HI_RES_LOSSLESS, true)
    }

    val previewSurface = if (isLight) Color(0xFFFFFFFF) else Color(0xFF15151C)
    val previewBase = if (isLight) Color(0xFFF6F6F9) else Color(0xFF0B0B0F)
    val previewOnBg = if (isLight) Color(0xFF111114) else Color.White
    val previewChipBg = if (isLight) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.14f)
    val previewTrackInactive = if (isLight) Color.Black.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.22f)
    val bgStyle = settings.nowPlayingBgStyle
    val previewBgMod = if (bgStyle == NowPlayingBgStyle.BLURRED_ART || bgStyle == NowPlayingBgStyle.MUSIC_REACTIVE) {
        Modifier.background(previewBase)
    } else if (isLight) {
        when (bgStyle) {
            NowPlayingBgStyle.PURE_DARK -> Modifier.background(previewSurface)
            NowPlayingBgStyle.SUBTLE_TINT -> Modifier.background(Brush.verticalGradient(listOf(palette.secondaryGlow.copy(alpha = 0.12f), previewSurface)))
            NowPlayingBgStyle.SPOTLIGHT -> Modifier.background(previewBase).background(Brush.radialGradient(listOf(accent.copy(alpha = 0.18f), Color.Transparent)))
            else -> Modifier.background(Brush.verticalGradient(listOf(palette.secondaryGlow.copy(alpha = 0.22f), accent.copy(alpha = 0.09f), previewSurface)))
        }
    } else {
        when (bgStyle) {
            NowPlayingBgStyle.PURE_DARK -> Modifier.background(previewSurface)
            NowPlayingBgStyle.SUBTLE_TINT -> Modifier.background(Brush.verticalGradient(listOf(palette.secondaryGlow.copy(alpha = 0.30f), previewSurface)))
            NowPlayingBgStyle.SPOTLIGHT -> Modifier.background(previewBase).background(Brush.radialGradient(listOf(accent.copy(alpha = 0.42f), Color.Transparent)))
            else -> Modifier.background(Brush.verticalGradient(listOf(palette.secondaryGlow.copy(alpha = 0.58f), accent.copy(alpha = 0.22f), previewSurface)))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .clip(RoundedCornerShape(20.dp))
            .then(previewBgMod)
            .border(0.75.dp, palette.borderColor, RoundedCornerShape(20.dp))
    ) {
        if (bgStyle == NowPlayingBgStyle.BLURRED_ART) {
            if (!previewArtwork.imageUri.isNullOrBlank()) {
                AsyncImage(
                    model = previewArtwork.imageUri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .matchParentSize()
                        .then(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(40.dp) else Modifier.alpha(0.32f))
                )
            }
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            if (isLight) listOf(Color.White.copy(alpha = 0.62f), previewSurface.copy(alpha = 0.88f))
                            else listOf(Color.Black.copy(alpha = 0.46f), previewBase.copy(alpha = 0.84f))
                        )
                    )
            )
        } else if (bgStyle == NowPlayingBgStyle.MUSIC_REACTIVE) {
            MusicReactiveBackdropCanvas(
                primaryColor = accent,
                secondaryColor = palette.secondaryGlow,
                baseColor = previewBase,
                isPlaying = previewPlaying,
                isLight = isLight,
                modifier = Modifier.matchParentSize()
            )
        }

        if (settings.particleEffect != PlayerParticleEffect.NONE) {
            NowPlayingParticleOverlay(
                effect = settings.particleEffect,
                isPlaying = previewPlaying,
                accentColor = accent,
                secondaryColor = palette.secondaryGlow,
                modifier = Modifier.matchParentSize()
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth().padding(if (compact) 14.dp else 16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "${settings.playerLayoutMode.label.uppercase()} · ${settings.playerVisualStyle.label.uppercase()}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp),
                    color = previewOnBg.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(previewChipBg)
                            .clickable(onClick = onToggleCompact)
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = if (compact) "Expand" else "Compact",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = previewOnBg
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(previewChipBg)
                            .clickable(onClick = onTogglePreviewPlaying)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            imageVector = if (previewPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = previewOnBg,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (previewPlaying) "Playing" else "Paused",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = previewOnBg
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(if (compact) 10.dp else 12.dp))

            val previewProgress = if (uiState.hasActiveTrack) uiState.progress else 0.42f
            val stageSide = if (compact) 134.dp else 188.dp
            when (settings.playerVisualStyle) {
                PlayerVisualStyle.VINYL -> VinylTurntablePlayer(
                    artwork = previewArtwork,
                    isPlaying = previewPlaying,
                    progress = previewProgress,
                    tonearmMotionEnabled = settings.vinylTonearmMotion,
                    deckFinish = settings.vinylDeckFinish,
                    tonearmStyle = settings.tonearmStyle,
                    tonearmColor = settings.tonearmColor,
                    accentColor = accent,
                    modifier = Modifier.size(stageSide)
                )
                PlayerVisualStyle.CD_DISC -> SpinningCdDiscPlayer(
                    artwork = previewArtwork,
                    isPlaying = previewPlaying,
                    trackTitle = previewTitle,
                    trackArtist = previewArtist,
                    progress = previewProgress,
                    tonearmMotionEnabled = settings.vinylTonearmMotion,
                    tonearmStyle = settings.tonearmStyle,
                    tonearmColor = settings.tonearmColor,
                    accentColor = accent,
                    modifier = Modifier.fillMaxWidth().height(if (compact) 144.dp else 210.dp)
                )
                PlayerVisualStyle.CASSETTE -> RetroCassettePlayer(
                    artwork = previewArtwork,
                    isPlaying = previewPlaying,
                    progress = previewProgress,
                    accentColor = accent,
                    modifier = Modifier.size(width = if (compact) 184.dp else 228.dp, height = if (compact) 122.dp else 150.dp)
                )
                PlayerVisualStyle.WAVEFORM -> WaveformPulsePlayer(
                    artwork = previewArtwork,
                    isPlaying = previewPlaying,
                    accentColor = accent,
                    allowPreviewDemo = true,
                    modifier = Modifier.size(if (compact) 146.dp else 198.dp)
                )
                PlayerVisualStyle.POSTER -> AudraArtwork(
                    spec = previewArtwork,
                    cornerRadius = 8.dp,
                    showGlassRim = false,
                    modifier = Modifier.size(if (compact) 126.dp else 176.dp)
                )
                PlayerVisualStyle.CLASSIC -> {
                    if (settings.artworkCornerStyle == ArtworkCornerStyle.CIRCULAR) {
                        CircularVinylArtworkPlayer(
                            artwork = previewArtwork,
                            isPlaying = previewPlaying,
                            rotatingEnabled = settings.rotatingCircularArt,
                            accentColor = accent,
                            modifier = Modifier.size(if (compact) 138.dp else 190.dp)
                        )
                    } else {
                        AudraArtwork(
                            spec = previewArtwork,
                            cornerRadius = settings.artworkCornerStyle.radiusDp.dp,
                            modifier = Modifier.size(if (compact) 126.dp else 176.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(if (compact) 8.dp else 10.dp))

            if (!compact && settings.showInlineLyricsInPlayer) {
                val previewLyric = uiState.currentLyricText ?: "Live synced lyrics appear right here"
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(bottom = 3.dp)
                ) {
                    Icon(Icons.Rounded.Lyrics, null, tint = previewOnBg.copy(alpha = 0.56f), modifier = Modifier.size(12.dp))
                    Text(
                        text = previewLyric,
                        style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic, fontWeight = FontWeight.Medium),
                        color = previewOnBg.copy(alpha = 0.76f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    horizontalAlignment = if (compact) Alignment.Start else Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(previewTitle, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontSize = 14.5.sp), color = previewOnBg, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(previewArtist, style = MaterialTheme.typography.bodySmall, color = previewOnBg.copy(alpha = 0.65f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (compact) {
                    val miniPlayShape = if (settings.playButtonStyle == PlayButtonStyle.SQUIRCLE) RoundedCornerShape(12.dp) else CircleShape
                    val miniPlayBg = if (settings.playButtonStyle == PlayButtonStyle.GLOW) accent else previewOnBg
                    val miniPlayFg = if (settings.playButtonStyle == PlayButtonStyle.GLOW) Color.White else if (isLight) Color.White else Color.Black
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(miniPlayShape)
                            .background(miniPlayBg)
                            .clickable(onClick = onTogglePreviewPlaying)
                    ) {
                        Icon(
                            imageVector = if (previewPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = miniPlayFg,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (!compact && settings.showBitrateBadges && settings.playerLayoutMode != PlayerLayoutMode.MINIMAL) {
                Spacer(modifier = Modifier.height(5.dp))
                QualityBadge(format = previewFormat, compact = true)
            }

            Spacer(modifier = Modifier.height(4.dp))

            val scrubberActive = if (settings.progressBarStyle == ProgressBarStyle.RING_DOT) accent else previewOnBg
            when (settings.progressBarStyle) {
                ProgressBarStyle.WAVY -> WavyAudioScrubber(previewProgress, previewPlaying, scrubberActive, previewTrackInactive, onSeek = {})
                ProgressBarStyle.WAVEFORM -> WaveformAudioScrubber(previewProgress, previewPlaying, previewTitle, scrubberActive, previewTrackInactive, onSeek = {})
                ProgressBarStyle.RING_DOT -> RingDotAudioScrubber(previewProgress, scrubberActive, previewTrackInactive, previewBase, onSeek = {})
                ProgressBarStyle.MINIMAL -> MinimalAudioScrubber(previewProgress, scrubberActive, previewTrackInactive, onSeek = {})
                ProgressBarStyle.SMOOTH -> Slider(
                    value = previewProgress,
                    onValueChange = {},
                    colors = SliderDefaults.colors(thumbColor = scrubberActive, activeTrackColor = scrubberActive, inactiveTrackColor = previewTrackInactive),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            when (settings.playbackTimeStyle) {
                PlaybackTimeStyle.ELAPSED_TOTAL -> Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                    Text("1:34", style = MaterialTheme.typography.labelSmall, color = previewOnBg.copy(alpha = 0.62f))
                    Text("3:45", style = MaterialTheme.typography.labelSmall, color = previewOnBg.copy(alpha = 0.62f))
                }
                PlaybackTimeStyle.ELAPSED_REMAINING -> Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                    Text("1:34", style = MaterialTheme.typography.labelSmall, color = previewOnBg.copy(alpha = 0.62f))
                    Text("-2:11", style = MaterialTheme.typography.labelSmall, color = previewOnBg.copy(alpha = 0.62f))
                }
                PlaybackTimeStyle.CENTER_PILL -> Text(
                    text = "1:34  /  3:45",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = previewOnBg.copy(alpha = 0.85f),
                    modifier = Modifier.clip(CircleShape).background(previewChipBg).padding(horizontal = 10.dp, vertical = 3.dp)
                )
                PlaybackTimeStyle.PERCENTAGE -> Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                    Text("1:34 · 42%", style = MaterialTheme.typography.labelSmall, color = previewOnBg.copy(alpha = 0.62f))
                    Text("3:45", style = MaterialTheme.typography.labelSmall, color = previewOnBg.copy(alpha = 0.62f))
                }
                PlaybackTimeStyle.HIDDEN -> Unit
            }

            if (!compact) {
                Spacer(modifier = Modifier.height(6.dp))
                val miniPlayShape = if (settings.playButtonStyle == PlayButtonStyle.SQUIRCLE) RoundedCornerShape(14.dp) else CircleShape
                val miniPlayBg = if (settings.playButtonStyle == PlayButtonStyle.GLOW) accent else previewOnBg
                val miniPlayFg = if (settings.playButtonStyle == PlayButtonStyle.GLOW) Color.White else if (isLight) Color.White else Color.Black
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(miniPlayShape)
                        .background(miniPlayBg)
                        .clickable(onClick = onTogglePreviewPlaying)
                ) {
                    Icon(
                        imageVector = if (previewPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = miniPlayFg,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

private data class StudioThemePreset(
    val name: String,
    val description: String,
    val swatchA: Color,
    val swatchB: Color,
    val apply: (SettingsState) -> SettingsState
)

private fun buildStudioPresets(): List<StudioThemePreset> = listOf(
    StudioThemePreset(
        name = "Braun Turntable",
        description = "Walnut vinyl · Realistic silver arm · Minimal zen",
        swatchA = Color(0xFF4A2E1B),
        swatchB = Color(0xFFE6E9F0),
        apply = {
            it.copy(
                appThemeSurface = AppThemeSurface.DARK,
                amoledPureBlack = false,
                playerVisualStyle = PlayerVisualStyle.VINYL,
                vinylDeckFinish = VinylDeckFinish.WALNUT_WOOD,
                tonearmStyle = TonearmStyle.REALISTIC,
                tonearmColor = TonearmColorStyle.SILVER,
                playerLayoutMode = PlayerLayoutMode.MINIMAL,
                nowPlayingBgStyle = NowPlayingBgStyle.SUBTLE_TINT,
                progressBarStyle = ProgressBarStyle.MINIMAL,
                playbackTimeStyle = PlaybackTimeStyle.ELAPSED_REMAINING,
                playButtonStyle = PlayButtonStyle.CIRCLE,
                particleEffect = PlayerParticleEffect.NONE,
                appFontStyle = AppFontStyle.APPLE_MUSIC
            )
        }
    ),
    StudioThemePreset(
        name = "Cosmic Vinyl",
        description = "AMOLED · Spinning disc · Cosmic particles · Reactive bg",
        swatchA = Color(0xFF38BDF8),
        swatchB = Color(0xFFA855F7),
        apply = {
            it.copy(
                appThemeSurface = AppThemeSurface.AMOLED,
                amoledPureBlack = true,
                playerVisualStyle = PlayerVisualStyle.CLASSIC,
                artworkCornerStyle = ArtworkCornerStyle.CIRCULAR,
                rotatingCircularArt = true,
                playerLayoutMode = PlayerLayoutMode.MODERN,
                nowPlayingBgStyle = NowPlayingBgStyle.MUSIC_REACTIVE,
                progressBarStyle = ProgressBarStyle.WAVY,
                playbackTimeStyle = PlaybackTimeStyle.CENTER_PILL,
                playButtonStyle = PlayButtonStyle.GLOW,
                particleEffect = PlayerParticleEffect.COSMIC
            )
        }
    ),
    StudioThemePreset(
        name = "SoundWave Pro",
        description = "Dark · Live spectrum · 52-bar waveform · Squircle controls",
        swatchA = Color(0xFF1DB954),
        swatchB = Color(0xFF14161D),
        apply = {
            it.copy(
                appThemeSurface = AppThemeSurface.DARK,
                amoledPureBlack = false,
                playerVisualStyle = PlayerVisualStyle.WAVEFORM,
                playerLayoutMode = PlayerLayoutMode.MODERN,
                nowPlayingBgStyle = NowPlayingBgStyle.BLURRED_ART,
                progressBarStyle = ProgressBarStyle.WAVEFORM,
                playbackTimeStyle = PlaybackTimeStyle.PERCENTAGE,
                playButtonStyle = PlayButtonStyle.SQUIRCLE,
                particleEffect = PlayerParticleEffect.NONE,
                appFontStyle = AppFontStyle.STUDIO_MONO
            )
        }
    ),
    StudioThemePreset(
        name = "Editorial Light",
        description = "Light theme · Editorial serif · Circular disc · Ring seek",
        swatchA = Color(0xFFF5F5F7),
        swatchB = Color(0xFFF59E0B),
        apply = {
            it.copy(
                appThemeSurface = AppThemeSurface.LIGHT,
                amoledPureBlack = false,
                appAccentStyle = AppAccentStyle.AMBER,
                dynamicArtworkTheme = false,
                appFontStyle = AppFontStyle.EDITORIAL_SERIF,
                playerVisualStyle = PlayerVisualStyle.CLASSIC,
                artworkCornerStyle = ArtworkCornerStyle.CIRCULAR,
                playerLayoutMode = PlayerLayoutMode.MINIMAL,
                nowPlayingBgStyle = NowPlayingBgStyle.PURE_DARK,
                progressBarStyle = ProgressBarStyle.RING_DOT,
                playbackTimeStyle = PlaybackTimeStyle.ELAPSED_TOTAL,
                playButtonStyle = PlayButtonStyle.GLOW,
                particleEffect = PlayerParticleEffect.NONE
            )
        }
    ),
    StudioThemePreset(
        name = "Ember Night",
        description = "AMOLED · Frosted CD disc · Warm gold arm · Embers",
        swatchA = Color(0xFFFF4D00),
        swatchB = Color(0xFFF3D27E),
        apply = {
            it.copy(
                appThemeSurface = AppThemeSurface.AMOLED,
                amoledPureBlack = true,
                playerVisualStyle = PlayerVisualStyle.CD_DISC,
                tonearmStyle = TonearmStyle.CLASSIC,
                tonearmColor = TonearmColorStyle.GOLD,
                playerLayoutMode = PlayerLayoutMode.CLASSIC,
                nowPlayingBgStyle = NowPlayingBgStyle.AMBIENT_WASH,
                progressBarStyle = ProgressBarStyle.SMOOTH,
                playbackTimeStyle = PlaybackTimeStyle.ELAPSED_TOTAL,
                playButtonStyle = PlayButtonStyle.CIRCLE,
                particleEffect = PlayerParticleEffect.EMBERS
            )
        }
    )
)

private fun resetAppearanceDefaults(it: SettingsState): SettingsState = it.copy(
    playerVisualStyle = PlayerVisualStyle.CLASSIC,
    vinylDeckFinish = VinylDeckFinish.SILVER_STUDIO,
    navBarStyle = NavBarStyle.FLOATING_GLASS,
    miniPlayerStyle = MiniPlayerStyle.COLORED_GLASS,
    progressBarStyle = ProgressBarStyle.SMOOTH,
    nowPlayingBgStyle = NowPlayingBgStyle.AMBIENT_WASH,
    showSourcePillInPlayer = true,
    showInlineLyricsInPlayer = true,
    appThemeSurface = AppThemeSurface.AMOLED,
    appFontStyle = AppFontStyle.SYSTEM,
    keepScreenOnMode = KeepScreenOnMode.OFF,
    amoledPureBlack = true,
    appAccentStyle = AppAccentStyle.DYNAMIC,
    customAccentArgb = 0xFFFF3B6BL,
    dynamicArtworkTheme = true,
    artworkCornerStyle = ArtworkCornerStyle.ROUNDED,
    uiDensity = UiDensity.COMFORTABLE,
    playerLayoutMode = PlayerLayoutMode.CLASSIC,
    tonearmStyle = TonearmStyle.REALISTIC,
    tonearmColor = TonearmColorStyle.SILVER,
    playbackTimeStyle = PlaybackTimeStyle.ELAPSED_TOTAL,
    playButtonStyle = PlayButtonStyle.CIRCLE,
    particleEffect = PlayerParticleEffect.NONE,
    smoothAlbumTransitions = true,
    animatedPlayButton = true,
    rotatingCircularArt = true,
    hapticFeedbackEnabled = true,
    swipeGesturesEnabled = true,
    pageTransitionsEnabled = true,
    lyricsTextSize = LyricsTextSize.MEDIUM,
    lyricsAlignment = LyricsAlignment.LEFT,
    lyricsHighlightStyle = LyricsHighlightStyle.BRIGHT,
    lyricsAutoScroll = true,
    lyricsShowTimestamps = true,
    nowPlayingAmbientGlow = true,
    vinylTonearmMotion = true,
    showBitrateBadges = true
)

private fun serializeThemePreset(s: SettingsState): String {
    val obj = JSONObject().apply {
        put("theme", s.appThemeSurface.name)
        put("accent", s.appAccentStyle.name)
        put("customArgb", s.customAccentArgb)
        put("font", s.appFontStyle.name)
        put("density", s.uiDensity.name)
        put("layout", s.playerLayoutMode.name)
        put("visual", s.playerVisualStyle.name)
        put("deck", s.vinylDeckFinish.name)
        put("armStyle", s.tonearmStyle.name)
        put("armColor", s.tonearmColor.name)
        put("artShape", s.artworkCornerStyle.name)
        put("bg", s.nowPlayingBgStyle.name)
        put("particles", s.particleEffect.name)
        put("seekBar", s.progressBarStyle.name)
        put("timeStyle", s.playbackTimeStyle.name)
        put("playBtn", s.playButtonStyle.name)
        put("navBar", s.navBarStyle.name)
        put("mini", s.miniPlayerStyle.name)
        put("lyrSize", s.lyricsTextSize.name)
        put("lyrAlign", s.lyricsAlignment.name)
        put("lyrHi", s.lyricsHighlightStyle.name)
    }
    return "AUDRA_THEME:$obj"
}

private fun applySerializedThemePreset(base: SettingsState, raw: String): SettingsState? {
    val trimmed = raw.trim()
    val jsonStr = if (trimmed.startsWith("AUDRA_THEME:")) {
        trimmed.removePrefix("AUDRA_THEME:").trim()
    } else trimmed
    return runCatching {
        val o = JSONObject(jsonStr)
        val theme = AppThemeSurface.fromSaved(o.optString("theme", base.appThemeSurface.name))
        val accent = runCatching { AppAccentStyle.valueOf(o.optString("accent")) }.getOrDefault(base.appAccentStyle)
        base.copy(
            appThemeSurface = theme,
            amoledPureBlack = theme == AppThemeSurface.AMOLED,
            appAccentStyle = accent,
            dynamicArtworkTheme = accent == AppAccentStyle.DYNAMIC,
            customAccentArgb = o.optLong("customArgb", base.customAccentArgb),
            appFontStyle = AppFontStyle.fromSaved(o.optString("font", base.appFontStyle.name)),
            uiDensity = UiDensity.fromSaved(o.optString("density", base.uiDensity.name)),
            playerLayoutMode = PlayerLayoutMode.fromSaved(o.optString("layout", base.playerLayoutMode.name)),
            playerVisualStyle = runCatching { PlayerVisualStyle.valueOf(o.optString("visual")) }.getOrDefault(base.playerVisualStyle),
            vinylDeckFinish = runCatching { VinylDeckFinish.valueOf(o.optString("deck")) }.getOrDefault(base.vinylDeckFinish),
            tonearmStyle = TonearmStyle.fromSaved(o.optString("armStyle", base.tonearmStyle.name)),
            tonearmColor = TonearmColorStyle.fromSaved(o.optString("armColor", base.tonearmColor.name)),
            artworkCornerStyle = ArtworkCornerStyle.fromSaved(o.optString("artShape", base.artworkCornerStyle.name)),
            nowPlayingBgStyle = NowPlayingBgStyle.fromSaved(o.optString("bg", base.nowPlayingBgStyle.name)),
            particleEffect = PlayerParticleEffect.fromSaved(o.optString("particles", base.particleEffect.name)),
            progressBarStyle = ProgressBarStyle.fromSaved(o.optString("seekBar", base.progressBarStyle.name)),
            playbackTimeStyle = PlaybackTimeStyle.fromSaved(o.optString("timeStyle", base.playbackTimeStyle.name)),
            playButtonStyle = PlayButtonStyle.fromSaved(o.optString("playBtn", base.playButtonStyle.name)),
            navBarStyle = runCatching { NavBarStyle.valueOf(o.optString("navBar")) }.getOrDefault(base.navBarStyle),
            miniPlayerStyle = runCatching { MiniPlayerStyle.valueOf(o.optString("mini")) }.getOrDefault(base.miniPlayerStyle),
            lyricsTextSize = LyricsTextSize.fromSaved(o.optString("lyrSize", base.lyricsTextSize.name)),
            lyricsAlignment = LyricsAlignment.fromSaved(o.optString("lyrAlign", base.lyricsAlignment.name)),
            lyricsHighlightStyle = LyricsHighlightStyle.fromSaved(o.optString("lyrHi", base.lyricsHighlightStyle.name))
        )
    }.getOrNull()
}

@Composable
private fun ImportThemePresetDialog(
    onDismiss: () -> Unit,
    onImport: (String) -> Unit
) {
    val context = LocalContext.current
    val palette = LocalAudraPalette.current
    var text by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceBg,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = { Text("Import Theme Preset", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Paste an AUDRA_THEME code exported from another Audra device.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text("AUDRA_THEME:{...}", maxLines = 1) },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val clip = cm.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
                        if (clip.isNotBlank()) text = clip
                    }
                ) {
                    Icon(Icons.Rounded.ContentPaste, null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Paste from clipboard")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onImport(text) }) {
                Text("Apply", fontWeight = FontWeight.Bold, color = palette.primaryGlow)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = palette.textSecondary)
            }
        }
    )
}

@Composable
private fun CustomAccentColorPickerDialog(
    initialArgb: Long,
    onDismiss: () -> Unit,
    onSelectColor: (Long) -> Unit
) {
    val palette = LocalAudraPalette.current
    val initialHsv = remember(initialArgb) {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(initialArgb.toInt(), hsv)
        hsv
    }
    var hue by remember { mutableFloatStateOf(initialHsv[0]) }
    var sat by remember { mutableFloatStateOf(initialHsv[1].coerceIn(0.25f, 1f)) }
    var bri by remember { mutableFloatStateOf(initialHsv[2].coerceIn(0.35f, 1f)) }

    val activeColorInt = android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, bri))
    val activeColor = Color(activeColorInt)
    val hexText = String.format(Locale.US, "#%06X", activeColorInt and 0xFFFFFF)

    val quickSwatches = remember {
        listOf(0xFFFF3B6BL, 0xFFFF5E3AL, 0xFFF59E0BL, 0xFF1DB954L, 0xFF06B6D4L, 0xFF3B82F6L, 0xFF8B5CF6L, 0xFFEC4899L)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceBg,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Custom Accent Color", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(hexText, style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"), color = palette.textSecondary)
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(activeColor)
                            .border(1.5.dp, palette.textPrimary.copy(alpha = 0.5f), CircleShape)
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    quickSwatches.forEach { argb ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(argb.toInt()))
                                .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                                .clickable {
                                    val hsv = FloatArray(3)
                                    android.graphics.Color.colorToHSV(argb.toInt(), hsv)
                                    hue = hsv[0]
                                    sat = hsv[1].coerceIn(0.25f, 1f)
                                    bri = hsv[2].coerceIn(0.35f, 1f)
                                }
                        )
                    }
                }
                Column {
                    Text("Hue", style = MaterialTheme.typography.labelMedium, color = palette.textPrimary)
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color(0xFFFF0000), Color(0xFFFFFF00), Color(0xFF00FF00),
                                        Color(0xFF00FFFF), Color(0xFF0000FF), Color(0xFFFF00FF), Color(0xFFFF0000)
                                    )
                                )
                            )
                    )
                    Slider(value = hue, onValueChange = { hue = it }, valueRange = 0f..360f, colors = SliderDefaults.colors(thumbColor = activeColor, activeTrackColor = activeColor))
                }
                Column {
                    Text("Vibrance", style = MaterialTheme.typography.labelMedium, color = palette.textPrimary)
                    Slider(value = sat, onValueChange = { sat = it }, valueRange = 0.20f..1f, colors = SliderDefaults.colors(thumbColor = activeColor, activeTrackColor = activeColor))
                }
                Column {
                    Text("Brightness", style = MaterialTheme.typography.labelMedium, color = palette.textPrimary)
                    Slider(value = bri, onValueChange = { bri = it }, valueRange = 0.35f..1f, colors = SliderDefaults.colors(thumbColor = activeColor, activeTrackColor = activeColor))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSelectColor(activeColor.toArgb().toLong() and 0xFFFFFFFFL) }) {
                Text("Apply", fontWeight = FontWeight.Bold, color = activeColor)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = palette.textSecondary)
            }
        }
    )
}

@Composable
private fun ThemeModeSwatch(
    mode: AppThemeSurface,
    selected: Boolean,
    modifier: Modifier = Modifier
) {
    val ringColor = if (selected) Color(0xFF8E8E93) else Color(0xFF6E6E76)
    Canvas(modifier = modifier.clip(CircleShape)) {
        val r = size.minDimension / 2f
        when (mode) {
            AppThemeSurface.SYSTEM -> {
                drawArc(Color(0xFFF5F5F7), 90f, 180f, true, Offset.Zero, Size(size.width, size.height))
                drawArc(Color(0xFF16161B), -90f, 180f, true, Offset.Zero, Size(size.width, size.height))
            }
            AppThemeSurface.LIGHT -> drawCircle(Color(0xFFF8F8FA), radius = r)
            AppThemeSurface.DARK -> drawCircle(Color(0xFF23232A), radius = r)
            AppThemeSurface.AMOLED -> drawCircle(Color(0xFF000000), radius = r)
        }
        drawCircle(ringColor.copy(alpha = 0.55f), radius = r - 1f, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5f))
    }
}

@Composable
private fun <T> SegmentedSelectorRow(
    items: List<T>,
    selectedItem: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit
) {
    val palette = LocalAudraPalette.current
    val activeBg = if (palette.isLight) Color(0xFF111114) else Color.White
    val activeText = if (palette.isLight) Color.White else Color.Black

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(palette.elevatedBg)
            .padding(3.dp)
    ) {
        items.forEach { item ->
            val selected = item == selectedItem
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(19.dp))
                    .background(if (selected) activeBg else Color.Transparent)
                    .clickable { onSelect(item) }
                    .padding(vertical = 9.dp, horizontal = 4.dp)
            ) {
                Text(
                    text = labelOf(item),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium),
                    color = if (selected) activeText else palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun AppearanceSection(
    label: String,
    content: @Composable () -> Unit
) {
    val palette = LocalAudraPalette.current
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.85.sp, fontSize = 11.sp),
            color = palette.textSecondary,
            modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(palette.surfaceBg)
                .border(0.75.dp, palette.borderColor, RoundedCornerShape(20.dp))
        ) {
            content()
        }
    }
}

@Composable
private fun AppearanceSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalAudraPalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Icon(icon, null, tint = palette.textPrimary.copy(alpha = 0.85f), modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium, fontSize = 15.5.sp), color = palette.textPrimary)
            Spacer(modifier = Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = palette.textSecondary)
        }
        Spacer(modifier = Modifier.width(12.dp))
        AudraIosSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
