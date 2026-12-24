package com.audra.music.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CropSquare
import androidx.compose.material.icons.rounded.DiscFull
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SettingsInputComponent
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.audra.music.data.model.AppAccentStyle
import com.audra.music.data.model.AppFontStyle
import com.audra.music.data.model.AppThemeSurface
import com.audra.music.data.model.ArtworkCornerStyle
import com.audra.music.data.model.AudioFormatInfo
import com.audra.music.data.model.KeepScreenOnMode
import com.audra.music.data.model.MiniPlayerStyle
import com.audra.music.data.model.NavBarStyle
import com.audra.music.data.model.NowPlayingBgStyle
import com.audra.music.data.model.PlayerVisualStyle
import com.audra.music.data.model.ProgressBarStyle
import com.audra.music.data.model.QualityTier
import com.audra.music.data.model.SettingsState
import com.audra.music.data.model.VinylDeckFinish
import com.audra.music.ui.components.AudraArtwork
import com.audra.music.ui.components.MinimalAudioScrubber
import com.audra.music.ui.components.QualityBadge
import com.audra.music.ui.components.RetroCassettePlayer
import com.audra.music.ui.components.SpinningCdDiscPlayer
import com.audra.music.ui.components.VinylTurntablePlayer
import com.audra.music.ui.components.WaveformPulsePlayer
import com.audra.music.ui.components.WavyAudioScrubber
import com.audra.music.ui.state.AudraUiState
import com.audra.music.ui.theme.LocalAudraPalette
import com.audra.music.ui.theme.audraFontFamilyFor

@Composable
fun AppearanceScreen(
    uiState: AudraUiState,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onOpenCustomizeHome: () -> Unit = {},
    onUpdateSettings: ((SettingsState) -> SettingsState) -> Unit
) {
    val settings = uiState.settings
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

    var previewPlaying by remember { mutableStateOf(true) }

    val previewArtwork = uiState.currentTrack.artwork
    val previewTitle = uiState.currentTrack.title.ifBlank { "Midnight Vinyl" }
    val previewArtist = uiState.currentTrack.artist.ifBlank { "Audra Studio Preview" }
    val previewFormat = if (uiState.hasActiveTrack) {
        uiState.currentTrack.format
    } else {
        AudioFormatInfo(
            codec = "OPUS",
            bitDepth = null,
            sampleRateHz = 48000,
            bitrateKbps = 160,
            qualityTier = QualityTier.HIGH_RES_STREAM,
            bitPerfectEligible = false
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.baseBg)
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 8.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Header
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(cardBg)
                        .border(0.8.dp, palette.borderColor, CircleShape)
                        .clickable(onClick = onBack)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Back",
                        tint = textPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Appearance",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 34.sp,
                        letterSpacing = (-0.6).sp
                    ),
                    color = textPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Theme, fonts, screen behavior, player styles & layout",
                    style = MaterialTheme.typography.bodySmall,
                    color = textSecondary
                )
            }
        }

        // 1. THEME (FIRST — System, Light, Dark, AMOLED)
        item {
            AppearanceSection(label = "THEME") {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(12.dp)
                ) {
                    AppThemeSurface.entries.chunked(2).forEach { pair ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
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
                                    ThemeModeSwatch(
                                        mode = mode,
                                        selected = selected,
                                        modifier = Modifier.size(22.dp)
                                    )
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
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = selectedTileContent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 1b. HOME SCREEN LAYOUT (Customize Home sections, order & presets)
        item {
            val shownCount = settings.homeSectionOrder.count { it !in settings.homeHiddenSections }
            val totalCount = settings.homeSectionOrder.size
            AppearanceSection(label = "HOME SCREEN") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenCustomizeHome)
                        .padding(horizontal = 14.dp, vertical = 14.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(innerTileBg)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = textPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Customize Home",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp
                            ),
                            color = textPrimary
                        )
                        Text(
                            text = "$shownCount of $totalCount sections · Reorder, toggle & presets",
                            style = MaterialTheme.typography.bodySmall,
                            color = textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Open Customize Home",
                        tint = textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // 2. FONT DROPDOWN (Aa + Font Name (Platform Style), each rendered in its own typeface!)
        item {
            var fontMenuExpanded by remember { mutableStateOf(false) }
            val activeFont = settings.appFontStyle
            val activeFontFamily = remember(activeFont) { audraFontFamilyFor(activeFont) }
            val chevronRotation by animateFloatAsState(
                targetValue = if (fontMenuExpanded) 180f else 0f,
                animationSpec = tween(200),
                label = "fontDropdownChevron"
            )

            AppearanceSection(label = "FONT") {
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
                        Text(
                            text = activeFont.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = if (fontMenuExpanded) "Collapse fonts" else "Expand fonts",
                        tint = textSecondary,
                        modifier = Modifier
                            .size(22.dp)
                            .rotate(chevronRotation)
                    )
                }

                AnimatedVisibility(
                    visible = fontMenuExpanded,
                    enter = fadeIn(tween(180)) + expandVertically(tween(220)),
                    exit = fadeOut(tween(140)) + shrinkVertically(tween(180))
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(color = dividerColor, thickness = 0.7.dp)
                        AppFontStyle.entries.forEachIndexed { index, font ->
                            val selected = settings.appFontStyle == font
                            val sampleFamily = remember(font) { audraFontFamilyFor(font) }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (selected) innerTileBg.copy(alpha = 0.65f) else Color.Transparent)
                                    .clickable {
                                        onUpdateSettings { it.copy(appFontStyle = font) }
                                        fontMenuExpanded = false
                                    }
                                    .padding(horizontal = 16.dp, vertical = 13.dp)
                            ) {
                                Text(
                                    text = "Aa",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = sampleFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp
                                    ),
                                    color = if (selected) textPrimary else textSecondary,
                                    modifier = Modifier.width(34.dp)
                                )
                                Text(
                                    text = font.dropdownDisplayName,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontFamily = sampleFamily,
                                        fontSize = 14.5.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                    ),
                                    color = if (selected) textPrimary else textPrimary.copy(alpha = 0.86f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (selected) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected",
                                        tint = textPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            if (index < AppFontStyle.entries.lastIndex) {
                                HorizontalDivider(
                                    color = dividerColor,
                                    thickness = 0.6.dp,
                                    modifier = Modifier.padding(start = 50.dp, end = 16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. KEEP SCREEN ON (Off (Default), Now Playing, Always)
        item {
            AppearanceSection(label = "KEEP SCREEN ON") {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(12.dp)
                ) {
                    SegmentedSelectorRow(
                        items = KeepScreenOnMode.entries,
                        selectedItem = settings.keepScreenOnMode,
                        labelOf = { it.label },
                        onSelect = { mode -> onUpdateSettings { it.copy(keepScreenOnMode = mode) } }
                    )
                    Text(
                        text = if (settings.keepScreenOnMode == KeepScreenOnMode.OFF) {
                            "Off (Default) · ${settings.keepScreenOnMode.subtitle}"
                        } else {
                            "${settings.keepScreenOnMode.label} · ${settings.keepScreenOnMode.subtitle}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = textSecondary,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
        }

        // Live Interactive Now Playing Preview Card (follows Light, Dark, and AMOLED themes)
        item {
            val previewSurface = if (isLight) Color(0xFFFFFFFF) else Color(0xFF15151C)
            val previewBase = if (isLight) Color(0xFFF6F6F9) else Color(0xFF0B0B0F)
            val previewOnBg = if (isLight) Color(0xFF111114) else Color.White
            val previewChipBg = if (isLight) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.14f)
            val previewTrackInactive = if (isLight) Color.Black.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.22f)
            val previewBgMod = if (isLight) {
                when (settings.nowPlayingBgStyle) {
                    NowPlayingBgStyle.PURE_DARK -> Modifier.background(previewSurface)
                    NowPlayingBgStyle.SUBTLE_TINT -> Modifier.background(
                        Brush.verticalGradient(
                            colors = listOf(
                                palette.secondaryGlow.copy(alpha = 0.12f),
                                previewSurface
                            )
                        )
                    )
                    NowPlayingBgStyle.SPOTLIGHT -> Modifier
                        .background(previewBase)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    accent.copy(alpha = 0.16f),
                                    palette.secondaryGlow.copy(alpha = 0.07f),
                                    Color.Transparent
                                )
                            )
                        )
                    NowPlayingBgStyle.AMBIENT_WASH -> Modifier.background(
                        Brush.verticalGradient(
                            colors = listOf(
                                palette.secondaryGlow.copy(alpha = 0.22f),
                                accent.copy(alpha = 0.09f),
                                previewSurface
                            )
                        )
                    )
                }
            } else {
                when (settings.nowPlayingBgStyle) {
                    NowPlayingBgStyle.PURE_DARK -> Modifier.background(previewSurface)
                    NowPlayingBgStyle.SUBTLE_TINT -> Modifier.background(
                        Brush.verticalGradient(
                            colors = listOf(
                                palette.secondaryGlow.copy(alpha = 0.30f),
                                previewSurface
                            )
                        )
                    )
                    NowPlayingBgStyle.SPOTLIGHT -> Modifier
                        .background(previewBase)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    accent.copy(alpha = 0.42f),
                                    palette.secondaryGlow.copy(alpha = 0.16f),
                                    Color.Transparent
                                )
                            )
                        )
                    NowPlayingBgStyle.AMBIENT_WASH -> Modifier.background(
                        Brush.verticalGradient(
                            colors = listOf(
                                palette.secondaryGlow.copy(alpha = 0.58f),
                                accent.copy(alpha = 0.22f),
                                previewSurface
                            )
                        )
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .then(previewBgMod)
                    .padding(18.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "LIVE PREVIEW · ${settings.playerVisualStyle.label.uppercase()}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.8.sp
                            ),
                            color = previewOnBg.copy(alpha = 0.68f)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(previewChipBg)
                                .clickable { previewPlaying = !previewPlaying }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = if (previewPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (previewPlaying) "Pause preview" else "Play preview",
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

                    Spacer(modifier = Modifier.height(14.dp))

                    val previewProgress = if (uiState.hasActiveTrack) uiState.progress else 0.42f
                    when (settings.playerVisualStyle) {
                        PlayerVisualStyle.VINYL -> {
                            VinylTurntablePlayer(
                                artwork = previewArtwork,
                                isPlaying = previewPlaying,
                                progress = previewProgress,
                                tonearmMotionEnabled = settings.vinylTonearmMotion,
                                deckFinish = settings.vinylDeckFinish,
                                modifier = Modifier.size(196.dp)
                            )
                        }

                        PlayerVisualStyle.CD_DISC -> {
                            SpinningCdDiscPlayer(
                                artwork = previewArtwork,
                                isPlaying = previewPlaying,
                                trackTitle = previewTitle,
                                trackArtist = previewArtist,
                                progress = previewProgress,
                                tonearmMotionEnabled = settings.vinylTonearmMotion,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(228.dp)
                            )
                        }

                        PlayerVisualStyle.CASSETTE -> {
                            RetroCassettePlayer(
                                artwork = previewArtwork,
                                isPlaying = previewPlaying,
                                progress = previewProgress,
                                accentColor = accent,
                                modifier = Modifier.size(width = 236.dp, height = 160.dp)
                            )
                        }

                        PlayerVisualStyle.WAVEFORM -> {
                            WaveformPulsePlayer(
                                artwork = previewArtwork,
                                isPlaying = previewPlaying,
                                accentColor = accent,
                                allowPreviewDemo = true,
                                modifier = Modifier.size(214.dp)
                            )
                        }

                        PlayerVisualStyle.POSTER -> {
                            AudraArtwork(
                                spec = previewArtwork,
                                cornerRadius = 8.dp,
                                showGlassRim = false,
                                modifier = Modifier.size(188.dp)
                            )
                        }

                        PlayerVisualStyle.CLASSIC -> {
                            AudraArtwork(
                                spec = previewArtwork,
                                cornerRadius = settings.artworkCornerStyle.radiusDp.dp,
                                modifier = Modifier.size(184.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    if (settings.showInlineLyricsInPlayer) {
                        val previewLyric = uiState.currentLyricText ?: "Live synced lyrics appear right here"
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(bottom = 5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lyrics,
                                contentDescription = null,
                                tint = previewOnBg.copy(alpha = 0.56f),
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = previewLyric,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontStyle = FontStyle.Italic,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = previewOnBg.copy(alpha = 0.76f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Text(
                        text = previewTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = previewOnBg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = previewArtist,
                        style = MaterialTheme.typography.bodySmall,
                        color = previewOnBg.copy(alpha = 0.65f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (settings.showBitrateBadges) {
                        Spacer(modifier = Modifier.height(8.dp))
                        QualityBadge(format = previewFormat, compact = false)
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    when (settings.progressBarStyle) {
                        ProgressBarStyle.WAVY -> WavyAudioScrubber(
                            progress = previewProgress,
                            isPlaying = previewPlaying,
                            activeColor = previewOnBg,
                            inactiveColor = previewTrackInactive,
                            onSeek = {}
                        )
                        ProgressBarStyle.MINIMAL -> MinimalAudioScrubber(
                            progress = previewProgress,
                            activeColor = previewOnBg,
                            inactiveColor = previewTrackInactive,
                            onSeek = {}
                        )
                        ProgressBarStyle.SMOOTH -> Slider(
                            value = previewProgress,
                            onValueChange = {},
                            colors = SliderDefaults.colors(
                                thumbColor = previewOnBg,
                                activeTrackColor = previewOnBg,
                                inactiveTrackColor = previewTrackInactive
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // 4. Now Playing Visualizer Style
        item {
            AppearanceSection(label = "NOW PLAYING STYLE") {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(12.dp)
                ) {
                    PlayerVisualStyle.entries.chunked(2).forEach { pair ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            pair.forEach { style ->
                                val selected = settings.playerVisualStyle == style
                                val styleIcon: ImageVector = when (style) {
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
                                        .background(if (selected) selectedTileBg else innerTileBg)
                                        .clickable {
                                            onUpdateSettings { it.copy(playerVisualStyle = style) }
                                        }
                                        .padding(12.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(
                                            imageVector = styleIcon,
                                            contentDescription = null,
                                            tint = if (selected) selectedTileContent else textPrimary.copy(alpha = 0.78f),
                                            modifier = Modifier.size(21.dp)
                                        )
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = selectedTileContent,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = style.label,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (selected) selectedTileContent else textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = style.subtitle,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Normal),
                                        color = if (selected) selectedTileContent.copy(alpha = 0.70f) else textSecondary,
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

        // 4b. Vinyl Turntable Deck Finish (shown whenever Vinyl Turntable is active)
        if (settings.playerVisualStyle == PlayerVisualStyle.VINYL) {
            item {
                AppearanceSection(label = "VINYL DECK FINISH") {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        VinylDeckFinish.entries.chunked(2).forEach { pair ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                pair.forEach { finish ->
                                    val selected = settings.vinylDeckFinish == finish
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(finish.midColor)
                                            .border(
                                                width = if (selected) 1.5.dp else 0.8.dp,
                                                color = if (selected) finish.metalAccent else Color.White.copy(alpha = 0.14f),
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                            .clickable {
                                                onUpdateSettings { it.copy(vinylDeckFinish = finish) }
                                            }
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
                                            if (selected) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    tint = finish.metalAccent,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = finish.label,
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            ),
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

        // 5. Player Backdrop & Seek Bar Style
        item {
            AppearanceSection(label = "PLAYER BACKDROP & SEEK BAR") {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(12.dp)
                ) {
                    Text(
                        text = "Now Playing Background",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = textPrimary.copy(alpha = 0.85f),
                        modifier = Modifier.padding(start = 4.dp)
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                    .padding(horizontal = 13.dp, vertical = 8.dp)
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

                    HorizontalDivider(color = dividerColor, thickness = 0.7.dp)

                    Text(
                        text = "Seek Bar Style",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = textPrimary.copy(alpha = 0.85f),
                        modifier = Modifier.padding(start = 4.dp)
                    )
                    SegmentedSelectorRow(
                        items = ProgressBarStyle.entries,
                        selectedItem = settings.progressBarStyle,
                        labelOf = { it.label },
                        onSelect = { style -> onUpdateSettings { it.copy(progressBarStyle = style) } }
                    )
                }
            }
        }

        // 6. Accent Color Swatches
        item {
            AppearanceSection(label = "ACCENT COLOR") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(AppAccentStyle.entries) { style ->
                        val selected = settings.appAccentStyle == style
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onUpdateSettings {
                                        it.copy(
                                            appAccentStyle = style,
                                            dynamicArtworkTheme = style == AppAccentStyle.DYNAMIC
                                        )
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
                                        if (style.swatchColor != null) {
                                            Brush.linearGradient(listOf(style.swatchColor, style.swatchColor))
                                        } else {
                                            Brush.sweepGradient(
                                                listOf(
                                                    Color(0xFFFF3B6B),
                                                    Color(0xFFF59E0B),
                                                    Color(0xFF1DB954),
                                                    Color(0xFF38BDF8),
                                                    Color(0xFFA855F7),
                                                    Color(0xFFFF3B6B)
                                                )
                                            )
                                        }
                                    )
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) textPrimary else palette.borderColor,
                                        shape = CircleShape
                                    )
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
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

        // 7. Navigation Bar & MiniPlayer Styles
        item {
            AppearanceSection(label = "NAVIGATION BAR & MINIPLAYER") {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(12.dp)
                ) {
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

                    HorizontalDivider(color = dividerColor, thickness = 0.7.dp)

                    Text(
                        text = "MiniPlayer Bar Style",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = textPrimary.copy(alpha = 0.85f),
                        modifier = Modifier.padding(start = 4.dp)
                    )
                    SegmentedSelectorRow(
                        items = MiniPlayerStyle.entries,
                        selectedItem = settings.miniPlayerStyle,
                        labelOf = { it.label },
                        onSelect = { style -> onUpdateSettings { it.copy(miniPlayerStyle = style) } }
                    )

                    HorizontalDivider(color = dividerColor, thickness = 0.7.dp)

                    Text(
                        text = "Classic Artwork Corners",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = textPrimary.copy(alpha = 0.85f),
                        modifier = Modifier.padding(start = 4.dp)
                    )
                    SegmentedSelectorRow(
                        items = ArtworkCornerStyle.entries,
                        selectedItem = settings.artworkCornerStyle,
                        labelOf = { it.label },
                        onSelect = { corner -> onUpdateSettings { it.copy(artworkCornerStyle = corner) } }
                    )
                }
            }
        }

        // 8. Audio Badges & Motion Toggles
        item {
            AppearanceSection(label = "BADGES & VISUAL DETAILS") {
                AppearanceSwitchRow(
                    icon = Icons.Rounded.Lyrics,
                    title = "Current Lyrics in Player",
                    subtitle = "Show the live synced lyric line above the song title in Now Playing",
                    checked = settings.showInlineLyricsInPlayer,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(showInlineLyricsInPlayer = v) } }
                )

                HorizontalDivider(
                    color = dividerColor,
                    thickness = 0.7.dp,
                    modifier = Modifier.padding(start = 52.dp)
                )

                AppearanceSwitchRow(
                    icon = Icons.Rounded.GraphicEq,
                    title = "Show Hi-Fi · OPUS 160 KBPS Badge",
                    subtitle = "Display or hide audio quality & bitrate pills across the app",
                    checked = settings.showBitrateBadges,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(showBitrateBadges = v) } }
                )

                HorizontalDivider(
                    color = dividerColor,
                    thickness = 0.7.dp,
                    modifier = Modifier.padding(start = 52.dp)
                )

                AppearanceSwitchRow(
                    icon = Icons.Rounded.Tag,
                    title = "Show Source Pill in Player",
                    subtitle = "Show YOUTUBE MUSIC / LOCAL HI-RES label at the top of Now Playing",
                    checked = settings.showSourcePillInPlayer,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(showSourcePillInPlayer = v) } }
                )

                HorizontalDivider(
                    color = dividerColor,
                    thickness = 0.7.dp,
                    modifier = Modifier.padding(start = 52.dp)
                )

                AppearanceSwitchRow(
                    icon = Icons.Rounded.RadioButtonChecked,
                    title = "Moving Vinyl Tonearm",
                    subtitle = "Tonearm drops onto vinyl on Play and tracks song progress",
                    checked = settings.vinylTonearmMotion,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(vinylTonearmMotion = v) } }
                )
            }
        }

        // Reset Appearance to Defaults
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
                        onUpdateSettings {
                            it.copy(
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
                                dynamicArtworkTheme = true,
                                artworkCornerStyle = ArtworkCornerStyle.ROUNDED,
                                nowPlayingAmbientGlow = true,
                                vinylTonearmMotion = true,
                                showBitrateBadges = true
                            )
                        }
                    }
                    .padding(vertical = 13.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = null,
                    tint = textSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Reset Appearance to Defaults",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = textPrimary.copy(alpha = 0.88f)
                )
            }
        }
    }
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
                // Split circle: left Light, right Dark
                drawArc(
                    color = Color(0xFFF5F5F7),
                    startAngle = 90f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = Offset.Zero,
                    size = Size(size.width, size.height)
                )
                drawArc(
                    color = Color(0xFF16161B),
                    startAngle = -90f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = Offset.Zero,
                    size = Size(size.width, size.height)
                )
            }
            AppThemeSurface.LIGHT -> drawCircle(color = Color(0xFFF8F8FA), radius = r)
            AppThemeSurface.DARK -> drawCircle(color = Color(0xFF23232A), radius = r)
            AppThemeSurface.AMOLED -> drawCircle(color = Color(0xFF000000), radius = r)
        }
        drawCircle(
            color = ringColor.copy(alpha = 0.55f),
            radius = r - 1f,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5f)
        )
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
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = if (selected) activeText else palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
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
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.9.sp,
                fontSize = 11.5.sp
            ),
            color = palette.textSecondary,
            modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(palette.surfaceBg)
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
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.textPrimary.copy(alpha = 0.85f),
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.5.sp
                ),
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = palette.textSecondary
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        AudraIosSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
