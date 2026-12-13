package com.audra.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.audra.music.data.model.DetectedAudioDevice
import com.audra.music.data.model.OutputDeviceKind
import com.audra.music.data.model.Track
import com.audra.music.ui.components.AnimatedEqualizerBars
import com.audra.music.ui.components.AudraArtwork
import com.audra.music.ui.components.AudraFilterChip
import com.audra.music.ui.components.QualityBadge
import com.audra.music.ui.state.AudraUiState
import com.audra.music.ui.theme.AudraAccentCyan
import com.audra.music.ui.theme.AudraGlassBorder
import com.audra.music.ui.theme.AudraSurface
import com.audra.music.ui.theme.AudraSurfaceElevated
import com.audra.music.ui.theme.AudraTextPrimary
import com.audra.music.ui.theme.AudraTextSecondary
import com.audra.music.ui.theme.AudraTextTertiary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueBottomSheet(
    uiState: AudraUiState,
    onDismiss: () -> Unit,
    onPlayTrack: (Track) -> Unit,
    onRemoveFromQueue: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Up Next, 1 = History

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = AudraSurface,
        contentColor = AudraTextPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Playing Queue",
                    style = MaterialTheme.typography.headlineSmall,
                    color = AudraTextPrimary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AudraFilterChip(
                        label = "Up Next (${uiState.queue.size})",
                        selected = selectedTab == 0,
                        accentColor = uiState.currentTrack.artwork.primaryColor,
                        onClick = { selectedTab = 0 }
                    )
                    AudraFilterChip(
                        label = "History",
                        selected = selectedTab == 1,
                        accentColor = uiState.currentTrack.artwork.primaryColor,
                        onClick = { selectedTab = 1 }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            val displayed = if (selectedTab == 0) uiState.queue else uiState.history

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp)
            ) {
                items(displayed, key = { "${selectedTab}_${it.id}" }) { track ->
                    val isCurrent = track.id == uiState.currentTrack.id && selectedTab == 0
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (isCurrent) track.artwork.primaryColor.copy(alpha = 0.16f)
                                else AudraSurfaceElevated.copy(alpha = 0.6f)
                            )
                            .clickable { onPlayTrack(track) }
                            .padding(horizontal = 10.dp, vertical = 9.dp)
                    ) {
                        Box(modifier = Modifier.size(46.dp)) {
                            AudraArtwork(
                                spec = track.artwork,
                                modifier = Modifier.size(46.dp),
                                cornerRadius = 10.dp
                            )
                            if (isCurrent) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .matchParentSize()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.Black.copy(alpha = 0.45f))
                                ) {
                                    AnimatedEqualizerBars(isPlaying = uiState.isPlaying, color = Color.White)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isCurrent) track.artwork.accentColor else AudraTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = track.artist,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AudraTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                QualityBadge(format = track.format, compact = true)
                            }
                        }

                        if (selectedTab == 0 && !isCurrent) {
                            IconButton(
                                onClick = { onRemoveFromQueue(track.id) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remove",
                                    tint = AudraTextTertiary,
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OutputAndTimerSheet(
    detectedDevices: List<DetectedAudioDevice>,
    activeDevice: DetectedAudioDevice,
    sleepTimerMinutes: Int?,
    onDismiss: () -> Unit,
    onSelectOutput: (DetectedAudioDevice) -> Unit,
    onSetSleepTimer: (Int?) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val timers = listOf(null, 15, 30, 45, 60)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = AudraSurface,
        contentColor = AudraTextPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column {
                Text(
                    text = "Detected Audio Outputs",
                    style = MaterialTheme.typography.headlineSmall,
                    color = AudraTextPrimary
                )
                Text(
                    text = "Live hardware detected by Android AudioManager",
                    style = MaterialTheme.typography.bodySmall,
                    color = AudraTextSecondary
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                detectedDevices.forEach { device ->
                    val selected = device.id == activeDevice.id && device.name == activeDevice.name
                    val icon = when (device.kind) {
                        OutputDeviceKind.USB_DAC -> Icons.Rounded.Usb
                        OutputDeviceKind.BLUETOOTH -> Icons.Rounded.BluetoothAudio
                        OutputDeviceKind.WIRED_HEADSET -> Icons.Rounded.Headphones
                        OutputDeviceKind.SPEAKER -> Icons.Rounded.Speaker
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (selected) AudraAccentCyan.copy(alpha = 0.14f)
                                else AudraSurfaceElevated
                            )
                            .border(
                                width = 0.85.dp,
                                color = if (selected) AudraAccentCyan else AudraGlassBorder,
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clickable { onSelectOutput(device) }
                            .padding(14.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selected) AudraAccentCyan.copy(alpha = 0.2f)
                                    else Color.White.copy(alpha = 0.08f)
                                )
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (selected) AudraAccentCyan else AudraTextPrimary
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(device.name, style = MaterialTheme.typography.titleMedium, color = AudraTextPrimary)
                            Text(
                                "${device.detail} • ${device.maxSampleRateLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = AudraTextSecondary
                            )
                        }
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Selected",
                                tint = AudraAccentCyan
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Timer,
                    contentDescription = null,
                    tint = AudraTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Sleep Timer",
                    style = MaterialTheme.typography.titleMedium,
                    color = AudraTextPrimary
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                timers.forEach { mins ->
                    AudraFilterChip(
                        label = if (mins == null) "Off" else "${mins}m",
                        selected = sleepTimerMinutes == mins,
                        accentColor = AudraAccentCyan,
                        onClick = { onSetSleepTimer(mins) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
