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
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CropSquare
import androidx.compose.material.icons.rounded.DiscFull
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.audra.music.data.model.AppAccentStyle
import com.audra.music.data.model.AppThemeSurface
import com.audra.music.data.model.ArtworkCornerStyle
import com.audra.music.data.model.PlayerVisualStyle
import com.audra.music.data.model.SettingsState
import com.audra.music.ui.components.AudraArtwork
import com.audra.music.ui.components.SpinningCdDiscPlayer
import com.audra.music.ui.components.VinylTurntablePlayer
import com.audra.music.ui.state.AudraUiState
import com.audra.music.ui.theme.LocalAudraPalette

private val AppCardBg = Color(0xFF161618)
private val AppDivider = Color(0xFF26262A)
private val AppLabelGray = Color(0xFF8E8E93)

@Composable
fun AppearanceScreen(
    uiState: AudraUiState,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onUpdateSettings: ((SettingsState) -> SettingsState) -> Unit
) {
    val settings = uiState.settings
    val palette = LocalAudraPalette.current
    val accent = palette.primaryGlow
    var previewPlaying by remember { mutableStateOf(true) }

    val previewArtwork = uiState.currentTrack.artwork
    val previewTitle = uiState.currentTrack.title.ifBlank { "Midnight Vinyl" }
    val previewArtist = uiState.currentTrack.artist.ifBlank { "Audra Studio Preview" }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(settings.appThemeSurface.baseColor)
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
                        .background(Color(0xFF141416))
                        .border(0.8.dp, Color(0xFF28282C), CircleShape)
                        .clickable(onClick = onBack)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Back",
                        tint = Color.White,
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
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Customize the player visualizer, theme surface, accent color & details",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppLabelGray
                )
            }
        }

        // Live Interactive Now Playing Preview Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        if (settings.nowPlayingAmbientGlow) {
                            Brush.verticalGradient(
                                colors = listOf(
                                    palette.secondaryGlow.copy(alpha = 0.55f),
                                    accent.copy(alpha = 0.22f),
                                    settings.appThemeSurface.surfaceColor
                                )
                            )
                        } else {
                            Brush.verticalGradient(
                                colors = listOf(
                                    settings.appThemeSurface.elevatedColor,
                                    settings.appThemeSurface.surfaceColor
                                )
                            )
                        }
                    )
                    .border(0.85.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(24.dp))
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
                            color = Color.White.copy(alpha = 0.72f)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                                .clickable { previewPlaying = !previewPlaying }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = if (previewPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (previewPlaying) "Pause preview" else "Play preview",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (previewPlaying) "Playing" else "Paused",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    when (settings.playerVisualStyle) {
                        PlayerVisualStyle.VINYL -> {
                            VinylTurntablePlayer(
                                artwork = previewArtwork,
                                isPlaying = previewPlaying,
                                progress = if (uiState.hasActiveTrack) uiState.progress else 0.32f,
                                tonearmMotionEnabled = settings.vinylTonearmMotion,
                                modifier = Modifier.size(196.dp)
                            )
                        }

                        PlayerVisualStyle.CD_DISC -> {
                            SpinningCdDiscPlayer(
                                artwork = previewArtwork,
                                isPlaying = previewPlaying,
                                modifier = Modifier.size(182.dp)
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

                    Text(
                        text = previewTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = previewArtist,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.68f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // 1. Music Player Visualizer Style (2x2 Grid)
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
                                    PlayerVisualStyle.POSTER -> Icons.Rounded.Fullscreen
                                }
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (selected) accent.copy(alpha = 0.16f)
                                            else Color.White.copy(alpha = 0.04f)
                                        )
                                        .border(
                                            width = if (selected) 1.4.dp else 0.75.dp,
                                            color = if (selected) accent else Color.White.copy(alpha = 0.10f),
                                            shape = RoundedCornerShape(14.dp)
                                        )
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
                                            tint = if (selected) accent else Color.White.copy(alpha = 0.78f),
                                            modifier = Modifier.size(22.dp)
                                        )
                                        if (selected) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .size(20.dp)
                                                    .clip(CircleShape)
                                                    .background(accent)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    tint = Color.Black,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = style.label,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = style.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AppLabelGray,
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

        // 2. App Theme Surface (Background Look)
        item {
            AppearanceSection(label = "APP THEME") {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(12.dp)
                ) {
                    AppThemeSurface.entries.chunked(2).forEach { pair ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            pair.forEach { surface ->
                                val selected = settings.appThemeSurface == surface
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(surface.surfaceColor)
                                        .border(
                                            width = if (selected) 1.5.dp else 0.8.dp,
                                            color = if (selected) accent else Color.White.copy(alpha = 0.14f),
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                        .clickable {
                                            onUpdateSettings {
                                                it.copy(
                                                    appThemeSurface = surface,
                                                    amoledPureBlack = surface == AppThemeSurface.AMOLED
                                                )
                                            }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 12.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(surface.baseColor)
                                            .border(1.2.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                                    ) {
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = accent,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = surface.label,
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

        // 3. Accent Color Swatches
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
                                        color = if (selected) Color.White else Color.White.copy(alpha = 0.22f),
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
                                color = if (selected) Color.White else AppLabelGray
                            )
                        }
                    }
                }
            }
        }

        // 4. Artwork Corner Style (applies to Classic Card player)
        item {
            AppearanceSection(label = "ARTWORK CORNERS") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color(0xFF232327))
                        .padding(3.dp)
                ) {
                    ArtworkCornerStyle.entries.forEach { corner ->
                        val selected = settings.artworkCornerStyle == corner
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(19.dp))
                                .background(if (selected) Color(0xFF6B6B72) else Color.Transparent)
                                .clickable {
                                    onUpdateSettings { it.copy(artworkCornerStyle = corner) }
                                }
                                .padding(vertical = 10.dp)
                        ) {
                            Text(
                                text = corner.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (selected) Color.White else AppLabelGray
                            )
                        }
                    }
                }
            }
        }

        // 5. Visual Effects & Badges
        item {
            AppearanceSection(label = "VISUAL EFFECTS & BADGES") {
                AppearanceSwitchRow(
                    icon = Icons.Rounded.AutoAwesome,
                    title = "Now Playing Ambient Glow",
                    subtitle = "Tint the player backdrop with album artwork colors",
                    checked = settings.nowPlayingAmbientGlow,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(nowPlayingAmbientGlow = v) } }
                )

                HorizontalDivider(
                    color = AppDivider,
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

                HorizontalDivider(
                    color = AppDivider,
                    thickness = 0.7.dp,
                    modifier = Modifier.padding(start = 52.dp)
                )

                AppearanceSwitchRow(
                    icon = Icons.Rounded.GraphicEq,
                    title = "Hi-Res Format Badges",
                    subtitle = "Show codec, bit-depth & sample rate pills on tracks",
                    checked = settings.showBitrateBadges,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(showBitrateBadges = v) } }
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
            color = AppLabelGray,
            modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(AppCardBg)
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
            tint = Color.White.copy(alpha = 0.88f),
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
                color = Color.White
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = AppLabelGray
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        AudraIosSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
