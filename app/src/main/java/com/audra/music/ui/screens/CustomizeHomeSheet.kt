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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.audra.music.data.model.HomeLayoutPreset
import com.audra.music.data.model.HomeSectionId
import com.audra.music.data.model.SettingsState
import com.audra.music.ui.theme.AudraTextPrimary
import com.audra.music.ui.theme.AudraTextSecondary
import com.audra.music.ui.theme.LocalAudraPalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomizeHomeSheet(
    settings: SettingsState,
    onDismiss: () -> Unit,
    onToggleSection: (HomeSectionId) -> Unit,
    onMoveSection: (HomeSectionId, Int) -> Unit,
    onSetShowMoodPills: (Boolean) -> Unit,
    onApplyPreset: (HomeLayoutPreset) -> Unit,
    onReset: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val palette = LocalAudraPalette.current
    val isLight = palette.isLight
    val sheetBg = when {
        isLight -> Color(0xFFF4F4F6)
        palette.amoledPureBlack -> Color(0xFF0B0B0E)
        else -> Color(0xFF131318)
    }
    val cardBg = palette.surfaceBg
    val chipBg = palette.chipBg
    val primaryPillBg = if (isLight) Color(0xFF111114) else Color.White
    val primaryPillFg = if (isLight) Color.White else Color(0xFF0B0B0E)

    val orderedSections = settings.homeSectionOrder
    val hiddenSections = settings.homeHiddenSections
    val visibleCount = orderedSections.count { it !in hiddenSections }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = sheetBg,
        contentColor = AudraTextPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Customize Home",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.3).sp
                        ),
                        color = AudraTextPrimary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "$visibleCount of ${orderedSections.size} sections shown · Tap switches or arrows to arrange",
                        style = MaterialTheme.typography.bodySmall,
                        color = AudraTextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(chipBg)
                        .border(0.65.dp, palette.borderColor, CircleShape)
                        .clickable(onClick = onReset)
                        .padding(horizontal = 11.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = "Reset Home layout",
                        tint = AudraTextPrimary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Reset",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = AudraTextPrimary
                    )
                }
            }

            // Quick 1-Tap Layout Presets
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "QUICK PRESETS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.9.sp
                    ),
                    color = AudraTextSecondary,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(HomeLayoutPreset.entries) { preset ->
                        val isMatch = settings.homeSectionOrder == preset.order &&
                            settings.homeHiddenSections == preset.hidden &&
                            settings.showHomeMoodPills == preset.showMoodPills
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .height(36.dp)
                                .clip(CircleShape)
                                .background(if (isMatch) primaryPillBg else cardBg)
                                .border(
                                    width = if (isMatch) 0.dp else 0.7.dp,
                                    color = if (isMatch) Color.Transparent else palette.borderColor,
                                    shape = CircleShape
                                )
                                .clickable { onApplyPreset(preset) }
                                .padding(horizontal = 15.dp)
                        ) {
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (isMatch) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 13.sp
                                ),
                                color = if (isMatch) primaryPillFg else AudraTextPrimary
                            )
                        }
                    }
                }
            }

            // Top Filter & Mood Pills Switch
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(cardBg)
                    .border(0.7.dp, palette.borderColor, RoundedCornerShape(18.dp))
                    .clickable { onSetShowMoodPills(!settings.showHomeMoodPills) }
                    .padding(horizontal = 15.dp, vertical = 12.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(chipBg)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = AudraTextPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Top Filter & Mood Pills",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = AudraTextPrimary
                    )
                    Text(
                        text = "All, Music, Playlists, Local & live mood chips",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = AudraTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = settings.showHomeMoodPills,
                    onCheckedChange = onSetShowMoodPills,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = primaryPillFg,
                        checkedTrackColor = primaryPillBg,
                        uncheckedThumbColor = AudraTextSecondary,
                        uncheckedTrackColor = chipBg
                    )
                )
            }

            // Ordered Home Sections List
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "HOME SECTIONS & ORDER",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.9.sp
                    ),
                    color = AudraTextSecondary,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )

                Column(
                    modifier = Modifier
                        .padding(horizontal = 20.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(cardBg)
                        .border(0.7.dp, palette.borderColor, RoundedCornerShape(20.dp))
                ) {
                    orderedSections.forEachIndexed { idx, section ->
                        val isEnabled = section !in hiddenSections
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleSection(section) }
                                .padding(start = 14.dp, end = 10.dp, top = 11.dp, bottom = 11.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(chipBg)
                                    .alpha(if (isEnabled) 1f else 0.45f)
                            ) {
                                Icon(
                                    imageVector = sectionIcon(section),
                                    contentDescription = null,
                                    tint = AudraTextPrimary,
                                    modifier = Modifier.size(19.dp)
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
                                        fontSize = 14.sp
                                    ),
                                    color = AudraTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = section.subtitle,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                                    color = AudraTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            // Up / Down reorder arrows (simple, zero gesture ambiguity)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onMoveSection(section, -1) },
                                    enabled = idx > 0,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowUp,
                                        contentDescription = "Move up",
                                        tint = if (idx > 0) AudraTextPrimary else AudraTextSecondary.copy(alpha = 0.25f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onMoveSection(section, 1) },
                                    enabled = idx < orderedSections.lastIndex,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = "Move down",
                                        tint = if (idx < orderedSections.lastIndex) AudraTextPrimary else AudraTextSecondary.copy(alpha = 0.25f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(2.dp))

                            Switch(
                                checked = isEnabled,
                                onCheckedChange = { onToggleSection(section) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = primaryPillFg,
                                    checkedTrackColor = primaryPillBg,
                                    uncheckedThumbColor = AudraTextSecondary,
                                    uncheckedTrackColor = chipBg
                                )
                            )
                        }
                        if (idx < orderedSections.lastIndex) {
                            HorizontalDivider(
                                color = palette.dividerColor,
                                thickness = 0.6.dp,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            )
                        }
                    }
                }
            }

            // Done Button
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(CircleShape)
                    .background(primaryPillBg)
                    .clickable(onClick = onDismiss)
            ) {
                Text(
                    text = "Done",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp
                    ),
                    color = primaryPillFg
                )
            }
        }
    }
}

private fun sectionIcon(section: HomeSectionId): ImageVector = when (section) {
    HomeSectionId.RECAP_CARD -> Icons.Rounded.AutoAwesome
    HomeSectionId.SHORTCUT_GRID -> Icons.Rounded.GridView
    HomeSectionId.LISTEN_AGAIN -> Icons.Rounded.History
    HomeSectionId.QUICK_PICKS -> Icons.Rounded.Bolt
    HomeSectionId.YOUR_LIBRARY -> Icons.Rounded.LibraryMusic
    HomeSectionId.TOP_CHARTS -> Icons.AutoMirrored.Rounded.TrendingUp
    HomeSectionId.NEW_RELEASES -> Icons.Rounded.NewReleases
}
