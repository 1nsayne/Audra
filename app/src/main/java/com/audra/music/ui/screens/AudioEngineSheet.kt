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
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Nightlife
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.audra.music.data.model.AudioEngineState
import com.audra.music.data.model.EqPreset
import com.audra.music.data.model.Track
import com.audra.music.data.repository.SampleCatalog
import com.audra.music.ui.theme.AudraAccentCyan
import com.audra.music.ui.theme.AudraAccentEmerald
import com.audra.music.ui.theme.AudraAccentGold
import com.audra.music.ui.theme.AudraAccentViolet
import com.audra.music.ui.theme.AudraGlassBorder
import com.audra.music.ui.theme.AudraGlassBorderSubtle
import com.audra.music.ui.theme.AudraTextPrimary
import com.audra.music.ui.theme.AudraTextSecondary
import com.audra.music.ui.theme.AudraTextTertiary
import com.audra.music.ui.theme.LocalAudraPalette
import kotlin.math.abs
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
    onUpdateBands: (List<Float>) -> Unit = { bands ->
        bands.forEachIndexed { idx, value -> onUpdateBand(idx, value) }
    },
    onUpdatePreamp: (Float) -> Unit,
    onToggleLimiter: (Boolean) -> Unit,
    onToggleLoudness: (Boolean) -> Unit,
    onToggleGapless: (Boolean) -> Unit,
    onToggleAutomix: (Boolean) -> Unit,
    onCrossfadeChange: (Int) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val palette = LocalAudraPalette.current
    val accent = palette.primaryGlow
    var showAdvanced by rememberSaveable { mutableStateOf(false) }

    val safeBands = if (engine.eqBandsDb.size == 10) engine.eqBandsDb else List(10) { 0f }
    val bassAvg = (safeBands[0] + safeBands[1] + safeBands[2]) / 3f
    val vocalsAvg = (safeBands[3] + safeBands[4] + safeBands[5] + safeBands[6]) / 4f
    val trebleAvg = (safeBands[7] + safeBands[8] + safeBands[9]) / 3f
    val isNonFlat = safeBands.any { abs(it) > 0.15f }

    fun adjustBandGroup(indices: IntRange, currentAvg: Float, targetDb: Float) {
        val delta = targetDb - currentAvg
        val updated = safeBands.toMutableList()
        for (i in indices) {
            updated[i] = (updated[i] + delta).coerceIn(-12f, 12f)
        }
        onUpdateBands(updated)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surfaceBg,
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Clean Everyday Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (engine.eqEnabled || engine.bitPerfectEnabled) accent.copy(alpha = 0.16f)
                                else Color.White.copy(alpha = 0.06f)
                            )
                            .border(
                                0.75.dp,
                                if (engine.eqEnabled || engine.bitPerfectEnabled) accent.copy(alpha = 0.4f)
                                else AudraGlassBorder,
                                RoundedCornerShape(14.dp)
                            )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = if (engine.bitPerfectEnabled) AudraAccentCyan
                            else if (engine.eqEnabled) accent
                            else AudraTextSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sound & Equalizer",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = AudraTextPrimary
                        )
                        val statusText = when {
                            engine.bitPerfectEnabled -> "Bit-Perfect • ${engine.activeOutputDevice.name}"
                            engine.eqEnabled -> "${engine.activePreset} • ${engine.activeOutputDevice.name}"
                            else -> "Equalizer Off • ${engine.activeOutputDevice.name}"
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (engine.bitPerfectEnabled) AudraAccentCyan
                            else if (engine.eqEnabled) accent
                            else AudraTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = engine.eqEnabled,
                    onCheckedChange = onToggleEq,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = accent,
                        uncheckedThumbColor = AudraTextSecondary,
                        uncheckedTrackColor = Color.White.copy(alpha = 0.10f)
                    )
                )
            }

            // 2. Visual Sound Curve Preview
            SoundCurvePreviewCard(
                bandsDb = safeBands,
                eqEnabled = engine.eqEnabled,
                bitPerfectEnabled = engine.bitPerfectEnabled,
                activePreset = engine.activePreset,
                canReset = engine.eqEnabled && isNonFlat,
                accentColor = accent,
                surfaceColor = palette.elevatedBg,
                onResetFlat = { onSelectPreset("Flat") }
            )

            // 3. 1-Tap Sound Profiles (Friendly Preset Cards)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Sound Profiles",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = AudraTextPrimary
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(end = 4.dp)
                ) {
                    items(SampleCatalog.eqPresets, key = { it.name }) { preset ->
                        SoundProfileCard(
                            preset = preset,
                            selected = engine.eqEnabled && engine.activePreset == preset.name,
                            accentColor = accent,
                            surfaceColor = palette.elevatedBg,
                            onClick = { onSelectPreset(preset.name) }
                        )
                    }
                }
            }

            // 4. Simple 3-Slider Tone Controls (Bass, Vocals, Treble)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(palette.elevatedBg)
                    .border(0.75.dp, AudraGlassBorder, RoundedCornerShape(20.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Text(
                            text = "Quick Tone",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = AudraTextPrimary
                        )
                        Text(
                            text = "Simple sliders for everyday listening",
                            style = MaterialTheme.typography.bodySmall,
                            color = AudraTextSecondary
                        )
                    }
                    if (engine.eqEnabled && isNonFlat) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.08f))
                                .clickable { onSelectPreset("Flat") }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Reset tone",
                                tint = AudraTextSecondary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Reset",
                                style = MaterialTheme.typography.labelSmall,
                                color = AudraTextPrimary
                            )
                        }
                    }
                }

                ToneSliderRow(
                    title = "Bass",
                    subtitle = "Punch & depth",
                    valueDb = if (engine.eqEnabled) bassAvg else 0f,
                    accentColor = accent,
                    onValueChange = { target -> adjustBandGroup(0..2, bassAvg, target) }
                )
                ToneSliderRow(
                    title = "Vocals",
                    subtitle = "Clarity & voices",
                    valueDb = if (engine.eqEnabled) vocalsAvg else 0f,
                    accentColor = accent,
                    onValueChange = { target -> adjustBandGroup(3..6, vocalsAvg, target) }
                )
                ToneSliderRow(
                    title = "Treble",
                    subtitle = "Sparkle & crisp detail",
                    valueDb = if (engine.eqEnabled) trebleAvg else 0f,
                    accentColor = accent,
                    onValueChange = { target -> adjustBandGroup(7..9, trebleAvg, target) }
                )
            }

            // 5. Everyday Listening Comfort Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(palette.elevatedBg)
                    .border(0.75.dp, AudraGlassBorder, RoundedCornerShape(20.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Listening Comfort",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = AudraTextPrimary
                )

                InlineEngineToggle(
                    title = "Volume Leveling",
                    subtitle = "Keeps quiet and loud tracks at an even volume",
                    checked = engine.loudnessNormalization,
                    accentColor = accent,
                    onCheckedChange = onToggleLoudness
                )

                HorizontalDivider(color = AudraGlassBorderSubtle, thickness = 0.6.dp)

                InlineEngineToggle(
                    title = "Gapless Playback",
                    subtitle = "No pause between continuous album tracks",
                    checked = engine.gaplessPlayback,
                    accentColor = accent,
                    onCheckedChange = onToggleGapless
                )

                HorizontalDivider(color = AudraGlassBorderSubtle, thickness = 0.6.dp)

                Column {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Crossfade",
                                style = MaterialTheme.typography.titleSmall,
                                color = AudraTextPrimary
                            )
                            Text(
                                text = "Smoothly blend one song into the next",
                                style = MaterialTheme.typography.bodySmall,
                                color = AudraTextSecondary
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (engine.crossfadeSeconds > 0) accent.copy(alpha = 0.16f)
                                    else Color.White.copy(alpha = 0.06f)
                                )
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (engine.crossfadeSeconds == 0) "Off" else "${engine.crossfadeSeconds}s",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (engine.crossfadeSeconds > 0) accent else AudraTextSecondary
                            )
                        }
                    }
                    Slider(
                        value = engine.crossfadeSeconds.toFloat(),
                        onValueChange = { onCrossfadeChange(it.roundToInt()) },
                        valueRange = 0f..12f,
                        steps = 11,
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = accent,
                            inactiveTrackColor = Color.White.copy(alpha = 0.12f)
                        )
                    )
                }
            }

            // 6. Prominent Advanced Toggle Button
            val chevronAngle by animateFloatAsState(
                targetValue = if (showAdvanced) 180f else 0f,
                animationSpec = tween(220),
                label = "advancedChevron"
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        if (showAdvanced) accent.copy(alpha = 0.14f)
                        else palette.elevatedBg
                    )
                    .border(
                        0.85.dp,
                        if (showAdvanced) accent.copy(alpha = 0.5f) else AudraGlassBorder,
                        RoundedCornerShape(18.dp)
                    )
                    .clickable { showAdvanced = !showAdvanced }
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(
                            if (showAdvanced) accent.copy(alpha = 0.22f)
                            else Color.White.copy(alpha = 0.07f)
                        )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = if (showAdvanced) accent else AudraTextPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Advanced",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = AudraTextPrimary
                        )
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.08f))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (showAdvanced) "OPEN" else "PRO DSP",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    letterSpacing = 0.6.sp
                                ),
                                color = if (showAdvanced) accent else AudraTextSecondary
                            )
                        }
                    }
                    Text(
                        text = if (showAdvanced) {
                            "Tap to hide 10-band EQ, preamp, DAC & signal path"
                        } else {
                            "10-band EQ, preamp gain, limiter, USB DAC & signal path"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = AudraTextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = if (showAdvanced) "Hide advanced" else "Show advanced",
                    tint = if (showAdvanced) accent else AudraTextSecondary,
                    modifier = Modifier
                        .size(22.dp)
                        .rotate(chevronAngle)
                )
            }

            // 7. Expandable Pro / Audiophile Section
            AnimatedVisibility(
                visible = showAdvanced,
                enter = expandVertically(animationSpec = tween(260)) + fadeIn(animationSpec = tween(220)),
                exit = shrinkVertically(animationSpec = tween(220)) + fadeOut(animationSpec = tween(160))
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // 7A. 10-Band Precision Equalizer & Preamp
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(palette.elevatedBg)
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
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = AudraTextPrimary
                                )
                                Text(
                                    text = "Drag any band vertically (-12 to +12 dB)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AudraTextSecondary
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .clickable { onSelectPreset("Flat") }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = "Flatten",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AudraTextPrimary
                                )
                            }
                        }

                        // 10 Interactive Vertical EQ Sliders
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .padding(top = 4.dp)
                        ) {
                            safeBands.forEachIndexed { idx, valueDb ->
                                EqBandSlider(
                                    freqLabel = SampleCatalog.eqFrequencies[idx],
                                    valueDb = valueDb,
                                    enabled = engine.eqEnabled,
                                    accentColor = accent,
                                    onValueChange = { onUpdateBand(idx, it) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        HorizontalDivider(color = AudraGlassBorderSubtle, thickness = 0.6.dp)

                        // Preamp Gain
                        Column {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column {
                                    Text(
                                        text = "Preamp Gain",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = AudraTextPrimary
                                    )
                                    Text(
                                        text = "Lower slightly if heavy bass boosts clip",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AudraTextSecondary
                                    )
                                }
                                Text(
                                    text = "${if (engine.preampDb >= 0) "+" else ""}${"%.1f".format(engine.preampDb)} dB",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = accent
                                )
                            }
                            Slider(
                                value = engine.preampDb,
                                onValueChange = onUpdatePreamp,
                                valueRange = -12f..6f,
                                colors = SliderDefaults.colors(
                                    thumbColor = Color.White,
                                    activeTrackColor = accent,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.12f)
                                )
                            )
                        }
                    }

                    // 7B. Pro DSP & Mixing Controls
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(palette.elevatedBg)
                            .border(0.75.dp, AudraGlassBorder, RoundedCornerShape(20.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Pro DSP & Routing",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = AudraTextPrimary
                        )

                        InlineEngineToggle(
                            title = "Peak Limiter (Anti-Clip)",
                            subtitle = "Prevents digital clipping when boosting EQ bands",
                            checked = engine.peakLimiterEnabled,
                            accentColor = AudraAccentCyan,
                            onCheckedChange = onToggleLimiter
                        )

                        HorizontalDivider(color = AudraGlassBorderSubtle, thickness = 0.6.dp)

                        InlineEngineToggle(
                            title = "Smart Automix (Beta)",
                            subtitle = "Beat-matched harmonic transitions between songs",
                            checked = engine.automixEnabled,
                            accentColor = AudraAccentCyan,
                            onCheckedChange = onToggleAutomix
                        )
                    }

                    // 7C. Bit-Perfect USB DAC Switch
                    EngineToggleCard(
                        title = "Bit-Perfect Direct Output",
                        subtitle = if (engine.activeOutputDevice.supportsBitPerfect) {
                            "Bypasses EQ & DSP for pure PCM to ${engine.activeOutputDevice.name}"
                        } else {
                            "Connect a USB-C DAC to unlock bit-perfect bypass (Current: ${engine.activeOutputDevice.name})"
                        },
                        checked = engine.bitPerfectEnabled,
                        accentColor = AudraAccentCyan,
                        surfaceColor = palette.elevatedBg,
                        enabled = engine.activeOutputDevice.supportsBitPerfect,
                        onCheckedChange = onToggleBitPerfect
                    )

                    // 7D. Live Signal-Flow Diagram
                    SignalPathCard(track = track, engine = engine)
                }
            }
        }
    }
}

@Composable
private fun SoundCurvePreviewCard(
    bandsDb: List<Float>,
    eqEnabled: Boolean,
    bitPerfectEnabled: Boolean,
    activePreset: String,
    canReset: Boolean,
    accentColor: Color,
    surfaceColor: Color,
    onResetFlat: () -> Unit
) {
    val activeBands = if (eqEnabled && !bitPerfectEnabled) bandsDb else List(10) { 0f }
    val lineColor = when {
        bitPerfectEnabled -> AudraAccentCyan
        eqEnabled -> accentColor
        else -> AudraTextTertiary
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(surfaceColor)
            .border(0.75.dp, AudraGlassBorder, RoundedCornerShape(20.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = when {
                    bitPerfectEnabled -> "Bit-Perfect Pass-Through"
                    eqEnabled -> "Active Curve • $activePreset"
                    else -> "Equalizer Off"
                },
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (eqEnabled || bitPerfectEnabled) AudraTextPrimary else AudraTextSecondary
            )
            if (canReset) {
                Text(
                    text = "Reset",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = accentColor,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onResetFlat)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(82.dp)
        ) {
            val w = size.width
            val h = size.height
            val padY = 10.dp.toPx()
            val usableH = (h - padY * 2f).coerceAtLeast(1f)
            val centerY = h / 2f

            // Subtle 0 dB center reference dashed guide
            drawLine(
                color = Color.White.copy(alpha = 0.14f),
                start = Offset(0f, centerY),
                end = Offset(w, centerY),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            )

            val stepX = w / (activeBands.size - 1).coerceAtLeast(1)
            val points = activeBands.mapIndexed { idx, db ->
                val norm = ((db + 12f) / 24f).coerceIn(0f, 1f)
                Offset(
                    x = idx * stepX,
                    y = padY + (1f - norm) * usableH
                )
            }

            if (points.size >= 2) {
                val strokePath = Path().apply {
                    moveTo(points.first().x, points.first().y)
                    for (i in 0 until points.lastIndex) {
                        val p0 = points[i]
                        val p1 = points[i + 1]
                        val midX = (p0.x + p1.x) / 2f
                        cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                    }
                }

                val fillPath = Path().apply {
                    addPath(strokePath)
                    lineTo(points.last().x, h)
                    lineTo(points.first().x, h)
                    close()
                }

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            lineColor.copy(alpha = if (eqEnabled) 0.28f else 0.08f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = h
                    )
                )

                drawPath(
                    path = strokePath,
                    color = lineColor,
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                )

                // Key anchor dots at Bass, Vocals, Treble peaks
                listOf(1, 5, 8).forEach { idx ->
                    val pt = points[idx]
                    drawCircle(
                        color = lineColor.copy(alpha = 0.3f),
                        radius = 6.dp.toPx(),
                        center = pt
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 3.dp.toPx(),
                        center = pt
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Bass", style = MaterialTheme.typography.labelSmall, color = AudraTextTertiary)
            Text("Vocals", style = MaterialTheme.typography.labelSmall, color = AudraTextTertiary)
            Text("Treble", style = MaterialTheme.typography.labelSmall, color = AudraTextTertiary)
        }
    }
}

private data class PresetVisualMeta(
    val tagline: String,
    val icon: ImageVector
)

private fun presetMetaFor(name: String): PresetVisualMeta = when (name) {
    "Flat" -> PresetVisualMeta("Original sound", Icons.Rounded.Equalizer)
    "Audiophile" -> PresetVisualMeta("Balanced & clear", Icons.Rounded.AutoAwesome)
    "Deep Sub" -> PresetVisualMeta("Punchy extra bass", Icons.Rounded.Speaker)
    "Vocal Air" -> PresetVisualMeta("Crisp clear voices", Icons.Rounded.Mic)
    "Rock & Band" -> PresetVisualMeta("Live guitar punch", Icons.Rounded.MusicNote)
    "Pop & Club" -> PresetVisualMeta("Bright & lively", Icons.Rounded.Nightlife)
    "Late Night" -> PresetVisualMeta("Warm low volume", Icons.Rounded.Bedtime)
    "Studio Ref" -> PresetVisualMeta("Natural clarity", Icons.Rounded.Headphones)
    else -> PresetVisualMeta("Custom profile", Icons.Rounded.Tune)
}

@Composable
private fun SoundProfileCard(
    preset: EqPreset,
    selected: Boolean,
    accentColor: Color,
    surfaceColor: Color,
    onClick: () -> Unit
) {
    val meta = presetMetaFor(preset.name)
    Column(
        modifier = Modifier
            .width(134.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) accentColor.copy(alpha = 0.16f) else surfaceColor)
            .border(
                width = if (selected) 1.25.dp else 0.75.dp,
                color = if (selected) accentColor else AudraGlassBorder,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(
                        if (selected) accentColor.copy(alpha = 0.22f)
                        else Color.White.copy(alpha = 0.07f)
                    )
            ) {
                Icon(
                    imageVector = meta.icon,
                    contentDescription = null,
                    tint = if (selected) accentColor else AudraTextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Selected",
                    tint = accentColor,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = preset.name,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = AudraTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = meta.tagline,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) AudraTextPrimary.copy(alpha = 0.82f) else AudraTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ToneSliderRow(
    title: String,
    subtitle: String,
    valueDb: Float,
    accentColor: Color,
    onValueChange: (Float) -> Unit
) {
    val rounded = valueDb.roundToInt()
    val badgeText = when {
        rounded > 0 -> "+$rounded dB"
        rounded < 0 -> "$rounded dB"
        else -> "0 dB"
    }
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = AudraTextPrimary
                )
                Text(
                    text = "• $subtitle",
                    style = MaterialTheme.typography.bodySmall,
                    color = AudraTextSecondary
                )
            }
            Text(
                text = badgeText,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (rounded != 0) accentColor else AudraTextSecondary
            )
        }
        Slider(
            value = valueDb.coerceIn(-12f, 12f),
            onValueChange = onValueChange,
            valueRange = -12f..12f,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = accentColor,
                inactiveTrackColor = Color.White.copy(alpha = 0.12f)
            )
        )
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
    accentColor: Color,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val normalized = ((valueDb + 12f) / 24f).coerceIn(0f, 1f)
    val activeColor = if (enabled) accentColor else AudraTextTertiary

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

        // Vertical Drag Track with center 0 dB marker
        Box(
            contentAlignment = Alignment.BottomCenter,
            modifier = Modifier
                .width(26.dp)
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
                    val next = if (abs(valueDb) > 0.5f) 0f else 3f
                    onValueChange(next)
                }
        ) {
            // Subtle 0 dB center guide
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth(0.7f)
                    .height(1.dp)
                    .background(Color.White.copy(alpha = 0.18f))
            )
            // Filled bar
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.42f)
                    .fillMaxHeight(normalized.coerceAtLeast(0.06f))
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                AudraAccentCyan.copy(alpha = if (enabled) 1f else 0.35f),
                                activeColor
                            )
                        )
                    )
            )
            // Tactile thumb indicator dot at top of filled bar
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 4.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val y = size.height * (1f - normalized)
                    drawCircle(
                        color = if (enabled) Color.White else AudraTextTertiary,
                        radius = 4.5.dp.toPx(),
                        center = Offset(size.width / 2f, y)
                    )
                }
            }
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
    surfaceColor: Color,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(surfaceColor)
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
    accentColor: Color = AudraAccentCyan,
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
                checkedTrackColor = accentColor
            )
        )
    }
}
