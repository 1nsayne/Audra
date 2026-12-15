package com.audra.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Speed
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.audra.music.BuildConfig
import com.audra.music.data.AudraPatchNotes
import com.audra.music.data.PatchChangeItem
import com.audra.music.data.PatchChangeType
import com.audra.music.ui.theme.LocalAudraPalette

private val PatchCardBg = Color(0xFF15161B)
private val PatchDivider = Color(0xFF252730)
private val PatchSubtle = Color(0xFF9397A4)
private val PatchGold = Color(0xFFC89B3C) // Iconic League of Legends gold accent

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PatchNotesScreen(
    bottomContentPadding: Dp,
    onBack: () -> Unit
) {
    val palette = LocalAudraPalette.current
    val releases = AudraPatchNotes.releases
    var selectedVersion by remember { mutableStateOf(releases.firstOrNull()?.version ?: BuildConfig.VERSION_NAME) }
    var selectedFilter by remember { mutableStateOf<PatchChangeType?>(null) } // null = All

    val activePatch = remember(selectedVersion) {
        releases.find { it.version == selectedVersion } ?: releases.first()
    }

    val visibleChanges = remember(activePatch, selectedFilter) {
        if (selectedFilter == null) activePatch.changes
        else activePatch.changes.filter { it.type == selectedFilter }
    }

    val groupedChanges = remember(visibleChanges) {
        PatchChangeType.entries.mapNotNull { type ->
            val items = visibleChanges.filter { it.type == type }
            if (items.isEmpty()) null else type to items
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.baseBg)
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 8.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header + Back Button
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
                    text = "Patch Notes",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 34.sp,
                        letterSpacing = (-0.6).sp
                    ),
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Installed: v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.bodySmall,
                    color = PatchSubtle
                )
            }
        }

        // Version Selector Strip (Patch 1.1.5, Patch 1.0.0, ...)
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(releases, key = { it.version }) { release ->
                    val selected = release.version == activePatch.version
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (selected) PatchGold.copy(alpha = 0.22f)
                                else Color(0xFF1A1C22)
                            )
                            .border(
                                width = if (selected) 1.2.dp else 0.75.dp,
                                color = if (selected) PatchGold else Color.White.copy(alpha = 0.12f),
                                shape = CircleShape
                            )
                            .clickable {
                                selectedVersion = release.version
                                selectedFilter = null
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        if (release.isLatest) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF22C55E))
                            )
                        }
                        Text(
                            text = "Patch ${release.version}",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) Color.White else PatchSubtle
                        )
                    }
                }
            }
        }

        // League-Style Patch Hero Highlights Banner
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF1B1E28),
                                Color(0xFF14161D),
                                Color(0xFF1E1914)
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                PatchGold.copy(alpha = 0.65f),
                                Color.White.copy(alpha = 0.10f),
                                PatchGold.copy(alpha = 0.25f)
                            )
                        ),
                        shape = RoundedCornerShape(22.dp)
                    )
                    .padding(18.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(PatchGold.copy(alpha = 0.20f))
                            .border(0.75.dp, PatchGold.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "PATCH ${activePatch.version}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.9.sp
                            ),
                            color = Color(0xFFF3D27A)
                        )
                    }
                    if (activePatch.isLatest) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF22C55E).copy(alpha = 0.18f))
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "LATEST",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.7.sp
                                ),
                                color = Color(0xFF4ADE80)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = activePatch.date,
                        style = MaterialTheme.typography.labelSmall,
                        color = PatchSubtle
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = activePatch.codename,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp
                    ),
                    color = Color.White
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Patch Highlights Quote Block
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black.copy(alpha = 0.28f))
                        .padding(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(52.dp)
                            .clip(CircleShape)
                            .background(PatchGold)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = activePatch.highlights,
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                        color = Color(0xFFD0D4DF)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Quick Category Summary Chips
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PatchChangeType.entries.forEach { type ->
                        val count = activePatch.changes.count { it.type == type }
                        if (count > 0) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(type.color.copy(alpha = 0.14f))
                                    .padding(horizontal = 9.dp, vertical = 4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(type.color)
                                )
                                Text(
                                    text = "$count ${type.filterLabel}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = type.color
                                )
                            }
                        }
                    }
                }
            }
        }

        // Category Filter Pills
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "filter_all") {
                    PatchFilterPill(
                        label = "All (${activePatch.changes.size})",
                        selected = selectedFilter == null,
                        tint = Color.White,
                        onClick = { selectedFilter = null }
                    )
                }
                items(PatchChangeType.entries, key = { it.name }) { type ->
                    val count = activePatch.changes.count { it.type == type }
                    if (count > 0) {
                        PatchFilterPill(
                            label = "${type.filterLabel} ($count)",
                            selected = selectedFilter == type,
                            tint = type.color,
                            onClick = {
                                selectedFilter = if (selectedFilter == type) null else type
                            }
                        )
                    }
                }
            }
        }

        // Grouped Patch Sections
        groupedChanges.forEach { (type, itemsInGroup) ->
            item(key = "section_${activePatch.version}_${type.name}") {
                PatchCategorySectionCard(
                    type = type,
                    items = itemsInGroup
                )
            }
        }
    }
}

@Composable
private fun PatchFilterPill(
    label: String,
    selected: Boolean,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) tint.copy(alpha = 0.20f) else Color(0xFF191B21))
            .border(
                width = if (selected) 1.dp else 0.75.dp,
                color = if (selected) tint.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.10f),
                shape = CircleShape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) tint else PatchSubtle
        )
    }
}

@Composable
private fun PatchCategorySectionCard(
    type: PatchChangeType,
    items: List<PatchChangeItem>
) {
    val sectionTitle = when (type) {
        PatchChangeType.NEW -> "NEW FEATURES"
        PatchChangeType.IMPROVED -> "PERFORMANCE & BUFFS"
        PatchChangeType.UI_FIX -> "UI / UX FIXES"
        PatchChangeType.BUGFIX -> "BUGFIXES"
        PatchChangeType.SECURITY -> "SECURITY HARDENING"
    }
    val sectionIcon: ImageVector = when (type) {
        PatchChangeType.NEW -> Icons.Rounded.NewReleases
        PatchChangeType.IMPROVED -> Icons.Rounded.Speed
        PatchChangeType.UI_FIX -> Icons.Rounded.Brush
        PatchChangeType.BUGFIX -> Icons.Rounded.BugReport
        PatchChangeType.SECURITY -> Icons.Rounded.Security
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        // Section Header with colored accent bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(3.5.dp)
                    .height(16.dp)
                    .clip(CircleShape)
                    .background(type.color)
            )
            Icon(
                imageVector = sectionIcon,
                contentDescription = null,
                tint = type.color,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = sectionTitle,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.0.sp
                ),
                color = Color.White
            )
        }

        // Grouped Entries Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(PatchCardBg)
                .border(0.75.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
        ) {
            items.forEachIndexed { idx, entry ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(type.color.copy(alpha = 0.18f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = type.badge,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 10.sp,
                                    letterSpacing = 0.6.sp
                                ),
                                color = type.color
                            )
                        }
                        Text(
                            text = entry.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = entry.details,
                        style = MaterialTheme.typography.bodySmall.copy(
                            lineHeight = 19.sp,
                            fontSize = 13.sp
                        ),
                        color = Color(0xFFB5B9C6)
                    )
                }
                if (idx < items.lastIndex) {
                    HorizontalDivider(
                        color = PatchDivider,
                        thickness = 0.7.dp,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
        }
    }
}
