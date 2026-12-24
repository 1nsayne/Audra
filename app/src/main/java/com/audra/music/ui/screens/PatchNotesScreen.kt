package com.audra.music.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.audra.music.BuildConfig
import com.audra.music.data.AudraPatchNotes
import com.audra.music.data.PatchChangeItem
import com.audra.music.data.PatchChangeType
import com.audra.music.ui.theme.LocalAudraPalette

private val NotesCardBg = Color(0xFF161618)
private val NotesPillBg = Color(0xFF1F1F23)
private val NotesDivider = Color(0xFF242428)
private val NotesMutedText = Color(0xFF8E8E93)
private val NotesBodyText = Color(0xFFB5B5BC)

@Composable
fun PatchNotesScreen(
    bottomContentPadding: Dp,
    onBack: () -> Unit
) {
    val palette = LocalAudraPalette.current
    val releases = remember { AudraPatchNotes.releases }
    var selectedVersion by remember {
        mutableStateOf(releases.firstOrNull()?.version ?: BuildConfig.VERSION_NAME)
    }

    val activeRelease = remember(selectedVersion, releases) {
        releases.find { it.version == selectedVersion } ?: releases.first()
    }

    val groupedChanges = remember(activeRelease) {
        PatchChangeType.entries.mapNotNull { type ->
            val items = activeRelease.changes.filter { it.type == type }
            if (items.isEmpty()) null else type to items
        }
    }
    val selectedPillBg = if (palette.isLight) Color(0xFF111114) else Color.White
    val selectedPillText = if (palette.isLight) Color.White else Color.Black

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.baseBg)
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 8.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Minimal Header
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(palette.surfaceBg)
                        .clickable(onClick = onBack)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Back",
                        tint = palette.textPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "What's New",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 32.sp,
                        letterSpacing = (-0.6).sp
                    ),
                    color = palette.textPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                val codenameSuffix = BuildConfig.VERSION_CODENAME.takeIf { it.isNotBlank() }?.let { " \"$it\"" }.orEmpty()
                val channelLabel = BuildConfig.VERSION_CHANNEL.replaceFirstChar { it.uppercaseChar() }
                Text(
                    text = "v${BuildConfig.VERSION_NAME}$codenameSuffix · $channelLabel · ${BuildConfig.VERSION_DATE_DISPLAY}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            }
        }

        // Clean Version Switcher (only shown when multiple live releases exist)
        if (releases.size > 1) {
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(releases, key = { it.version }) { release ->
                        val selected = release.version == activeRelease.version
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (selected) selectedPillBg else palette.chipBg)
                                .clickable { selectedVersion = release.version }
                                .padding(horizontal = 16.dp, vertical = 9.dp)
                        ) {
                            Text(
                                text = "v${release.version}",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (selected) selectedPillText else palette.textSecondary
                            )
                        }
                    }
                }
            }
        }

        // Release Overview Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(palette.surfaceBg)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (activeRelease.isLatest) {
                            "Version ${activeRelease.version} · Current"
                        } else {
                            "Version ${activeRelease.version}"
                        },
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = palette.textPrimary
                    )
                    Text(
                        text = activeRelease.date,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }

                Text(
                    text = activeRelease.summary,
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                    color = palette.textSecondary
                )
            }
        }

        // Clean Grouped Sections
        groupedChanges.forEach { (type, itemsInGroup) ->
            item(key = "section_${activeRelease.version}_${type.name}") {
                NotesSectionCard(
                    title = type.sectionTitle,
                    items = itemsInGroup
                )
            }
        }
    }
}

@Composable
private fun NotesSectionCard(
    title: String,
    items: List<PatchChangeItem>
) {
    val palette = LocalAudraPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp
            ),
            color = palette.textSecondary,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(palette.surfaceBg)
        ) {
            items.forEachIndexed { index, item ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        ),
                        color = palette.textPrimary
                    )
                    Text(
                        text = item.details,
                        style = MaterialTheme.typography.bodySmall.copy(
                            lineHeight = 19.sp,
                            fontSize = 13.sp
                        ),
                        color = palette.textSecondary
                    )
                }

                if (index < items.lastIndex) {
                    HorizontalDivider(
                        color = palette.dividerColor,
                        thickness = 0.6.dp,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
        }
    }
}
