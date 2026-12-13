package com.audra.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.audra.music.data.model.AudioEngineState
import com.audra.music.data.model.Track
import com.audra.music.data.repository.SampleCatalog
import com.audra.music.ui.components.AudraFilterChip
import com.audra.music.ui.theme.AudraAccentCyan
import com.audra.music.ui.theme.AudraAccentEmerald
import com.audra.music.ui.theme.AudraAccentGold
import com.audra.music.ui.theme.AudraAccentViolet
import com.audra.music.ui.theme.AudraGlassBorder
import com.audra.music.ui.theme.AudraSurface
import com.audra.music.ui.theme.AudraSurfaceElevated
import com.audra.music.ui.theme.AudraTextPrimary
import com.audra.music.ui.theme.AudraTextSecondary
import com.audra.music.ui.theme.AudraTextTertiary
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioEngineBottomSheet(
    track: Track,
    engine: AudioEngineState,
    onDismiss: () -> Unit,
    onToggleBitPerfect: (Boolean) -> Unit,
    onToggleEq: (Boolean) -> Unit,
    onSelectPreset: (String) -> Unit,
    onUpdateBand: (Int, Float) -> Unit,
    onUpdatePreamp: (Float) -> Unit,
    onToggleLimiter: (Boolean) -> Unit,
    onToggleLoudness: (Boolean) -> Unit,
    onToggleGapless: (Boolean) -> Unit,
    onToggleAutomix: (Boolean) -> Unit,
    onCrossfadeChange: (Int) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Text(
                        text = "Audra Audio Engine",
                        style = MaterialTheme.typography.headlineSmall,
                        color = AudraTextPrimary
                    )
                    Text(
                        text = "Live signal path, bit-perfect routing & 10-band DSP",
                        style = MaterialTheme.typography.bodySmall,
                        color = AudraTextSecondary
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (engine.bitPerfectEnabled) AudraAccentCyan.copy(alpha = 0.16f)
                            else AudraAccentViolet.copy(alpha = 0.16f)
                        )
                        .border(
                            0.75.dp,
                            if (engine.bitPerfectEnabled) AudraAccentCyan else AudraAccentViolet,
                            CircleShape
                        )
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = if (engine.bitPerfectEnabled) "BIT-PERFECT" else "FLOAT32 DSP",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (engine.bitPerfectEnabled) AudraAccentCyan else AudraAccentViolet
                    )
                }
            }

            // Live Signal-Flow Diagram (Inspired by BitChord/ReChord)
            SignalPathCard(track = track, engine = engine)

            // Master Bit-Perfect USB DAC Switch
            EngineToggleCard(
                title = "Bit-Perfect Direct Output",
                subtitle = if (engine.activeOutputDevice.supportsBitPerfect) {
                    "Bypasses EQ & DSP for pure PCM to ${engine.activeOutputDevice.name}"
                } else {
                    "Connect a USB-C DAC to unlock bit-perfect bypass (Current: ${engine.activeOutputDevice.name})"
                },
                checked = engine.bitPerfectEnabled,
                accentColor = AudraAccentCyan,
                enabled = engine.activeOutputDevice.supportsBitPerfect,
                onCheckedChange = onToggleBitPerfect
            )

            // 10-Band Graphic Equalizer Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(AudraSurfaceElevated)
                    .border(0.75.dp, AudraGlassBorder, RoundedCornerShape(20.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Text(
                            text = "10-Band Float32 Equalizer",
                            style = MaterialTheme.typography.titleMedium,
                            color = AudraTextPrimary
                        )
                        Text(
                            text = if (engine.eqEnabled) "Preset: ${engine.activePreset}" else "Bypassed (Bit-Perfect or Off)",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (engine.eqEnabled) AudraAccentViolet else AudraTextSecondary
                        )
                    }
                    Switch(
                        checked = engine.eqEnabled,
                        onCheckedChange = onToggleEq,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = AudraAccentViolet
                        )
                    )
                }

                // Preset Chips
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(end = 4.dp)
                ) {
                    items(SampleCatalog.eqPresets) { preset ->
                        AudraFilterChip(
                            label = preset.name,
                            selected = engine.eqEnabled && engine.activePreset == preset.name,
                            accentColor = AudraAccentViolet,
                            onClick = { onSelectPreset(preset.name) }
                        )
                    }
                }

                // 10 Vertical Interactive EQ Bars
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                        .padding(top = 4.dp)
                ) {
                    engine.eqBandsDb.forEachIndexed { idx, valueDb ->
                        EqBandSlider(
                            freqLabel = SampleCatalog.eqFrequencies[idx],
                            valueDb = valueDb,
                            enabled = engine.eqEnabled,
                            onValueChange = { onUpdateBand(idx, it) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Preamp Gain
                Column {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Preamp Gain", style = MaterialTheme.typography.labelLarge, color = AudraTextSecondary)
                        Text(
                            text = "${if (engine.preampDb >= 0) "+" else ""}${"%.1f".format(engine.preampDb)} dB",
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            color = AudraTextPrimary
                        )
                    }
                    Slider(
                        value = engine.preampDb,
                        onValueChange = onUpdatePreamp,
                        valueRange = -12f..6f,
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = AudraAccentViolet,
                            inactiveTrackColor = Color.White.copy(alpha = 0.12f)
                        )
                    )
                }
            }

            // Playback & DSP Controls
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(AudraSurfaceElevated)
                    .border(0.75.dp, AudraGlassBorder, RoundedCornerShape(20.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Dynamics & Transitions",
                    style = MaterialTheme.typography.titleMedium,
                    color = AudraTextPrimary
                )

                InlineEngineToggle(
                    title = "Peak Limiter (Anti-Clip)",
                    subtitle = "Prevents digital clipping when boosting EQ bands",
                    checked = engine.peakLimiterEnabled,
                    onCheckedChange = onToggleLimiter
                )
                InlineEngineToggle(
                    title = "Loudness Normalization",
                    subtitle = "Matches perceived loudness across Local & YT Music",
                    checked = engine.loudnessNormalization,
                    onCheckedChange = onToggleLoudness
                )
                InlineEngineToggle(
                    title = "Gapless Playback",
                    subtitle = "Zero silence between continuous album tracks",
                    checked = engine.gaplessPlayback,
                    onCheckedChange = onToggleGapless
                )
                InlineEngineToggle(
                    title = "Smart Automix (Beta)",
                    subtitle = "Beat-matched harmonic transitions between songs",
                    checked = engine.automixEnabled,
                    onCheckedChange = onToggleAutomix
                )

                Column {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Crossfade", style = MaterialTheme.typography.titleSmall, color = AudraTextPrimary)
                        Text(
                            text = if (engine.crossfadeSeconds == 0) "Off" else "${engine.crossfadeSeconds}s",
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            color = AudraAccentCyan
                        )
                    }
                    Slider(
                        value = engine.crossfadeSeconds.toFloat(),
                        onValueChange = { onCrossfadeChange(it.roundToInt()) },
                        valueRange = 0f..12f,
                        steps = 11,
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = AudraAccentCyan,
                            inactiveTrackColor = Color.White.copy(alpha = 0.12f)
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun SignalPathCard(
    track: Track,
    engine: AudioEngineState
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF141B29), Color(0xFF0E111B))
                )
            )
            .border(0.85.dp, AudraAccentCyan.copy(alpha = 0.3f), RoundedCornerShape(20.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "LIVE SIGNAL PIPELINE",
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.1.sp),
            color = AudraAccentCyan
        )

        PipelineNode(
            icon = Icons.Rounded.MusicNote,
            title = "Source • ${track.source.label}",
            detail = engine.liveCodecDetail ?: "${track.format.compactSpec} (${track.format.bitrateKbps} kbps)",
            accent = AudraAccentGold
        )
        PipelineConnector()
        PipelineNode(
            icon = Icons.Rounded.Memory,
            title = "Audio Pipeline",
            detail = if (engine.bitPerfectEnabled) "Direct PCM Pass-Through (Zero Resampling)"
            else "Media3 ExoPlayer • Float32 PCM Bus",
            accent = AudraAccentEmerald
        )
        PipelineConnector()
        PipelineNode(
            icon = Icons.Rounded.Equalizer,
            title = if (engine.dspHardwareAttached) "Hardware DSP • Active" else "DSP & Equalizer",
            detail = when {
                engine.bitPerfectEnabled -> "Bypassed for Bit-Perfect Purity"
                engine.eqEnabled -> "10-Band EQ (${engine.activePreset}) + ${if (engine.peakLimiterEnabled) "Peak Limiter" else "No Limiter"}"
                else -> "Flat Pass-Through"
            },
            accent = if (engine.bitPerfectEnabled) AudraTextTertiary else AudraAccentViolet
        )
        PipelineConnector()
        PipelineNode(
            icon = Icons.Rounded.Usb,
            title = "Output • ${engine.activeOutputDevice.name}",
            detail = "${engine.activeOutputDevice.detail} (${engine.activeOutputDevice.maxSampleRateLabel})",
            accent = AudraAccentCyan
        )
    }
}

@Composable
private fun PipelineNode(
    icon: ImageVector,
    title: String,
    detail: String,
    accent: Color
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accent.copy(alpha = 0.15f))
                .border(0.75.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = AudraTextPrimary)
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = AudraTextSecondary
            )
        }
    }
}

@Composable
private fun PipelineConnector() {
    Box(
        modifier = Modifier
            .padding(start = 11.dp)
            .height(14.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.ArrowDownward,
            contentDescription = null,
            tint = AudraAccentCyan.copy(alpha = 0.6f),
            modifier = Modifier.size(12.dp)
        )
    }
}

@Composable
private fun EqBandSlider(
    freqLabel: String,
    valueDb: Float,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val normalized = ((valueDb + 12f) / 24f).coerceIn(0f, 1f)
    val activeColor = if (enabled) AudraAccentViolet else AudraTextTertiary

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Text(
            text = "${if (valueDb > 0.05f) "+" else ""}${valueDb.roundToInt()}",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.sp,
                fontFeatureSettings = "tnum"
            ),
            color = if (enabled) AudraTextPrimary else AudraTextTertiary
        )
        Spacer(modifier = Modifier.height(6.dp))

        // Custom Vertical Drag Track
        Box(
            contentAlignment = Alignment.BottomCenter,
            modifier = Modifier
                .width(24.dp)
                .weight(1f)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.06f))
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    detectVerticalDragGestures { change, _ ->
                        change.consume()
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        val y = change.position.y.coerceIn(0f, h)
                        val frac = 1f - (y / h)
                        onValueChange(frac * 24f - 12f)
                    }
                }
                .clickable(enabled = enabled) {
                    // Quick reset tap toward 0 dB or boost
                    val next = if (valueDb > 1f) 0f else 3f
                    onValueChange(next)
                }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.38f)
                    .fillMaxHeight(normalized.coerceAtLeast(0.06f))
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(AudraAccentCyan.copy(alpha = if (enabled) 1f else 0.35f), activeColor)
                        )
                    )
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = freqLabel,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = AudraTextSecondary
        )
    }
}

@Composable
private fun EngineToggleCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    accentColor: Color,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(AudraSurfaceElevated)
            .border(
                0.8.dp,
                if (checked) accentColor.copy(alpha = 0.45f) else AudraGlassBorder,
                RoundedCornerShape(18.dp)
            )
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = AudraTextPrimary)
            Spacer(modifier = Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = AudraTextSecondary)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = accentColor
            )
        )
    }
}

@Composable
private fun InlineEngineToggle(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = AudraTextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = AudraTextSecondary)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = AudraAccentCyan
            )
        )
    }
}
