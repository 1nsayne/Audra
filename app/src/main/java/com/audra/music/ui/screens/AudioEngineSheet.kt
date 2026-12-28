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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.audra.music.data.model.AudioEngineState
import com.audra.music.data.model.Track
import com.audra.music.data.repository.SampleCatalog
import com.audra.music.ui.theme.AudraTextTertiary
import com.audra.music.ui.theme.LocalAudraPalette
import kotlin.math.abs
import kotlin.math.roundToInt

private val EqSheetBg: Color
    @Composable get() = when {
        LocalAudraPalette.current.isLight -> Color(0xFFF4F4F6)
        LocalAudraPalette.current.amoledPureBlack -> Color(0xFF0A0A0C)
        else -> Color(0xFF121216)
    }
private val EqCardBg: Color
    @Composable get() = LocalAudraPalette.current.surfaceBg
private val EqPillOffBg: Color
    @Composable get() = LocalAudraPalette.current.chipBg
private val EqPillOnBg: Color
    @Composable get() = if (LocalAudraPalette.current.isLight) Color(0xFF111114) else Color.White
private val EqPillOnText: Color
    @Composable get() = if (LocalAudraPalette.current.isLight) Color.White else Color.Black
private val EqPillOffText: Color
    @Composable get() = if (LocalAudraPalette.current.isLight) Color(0xFF52525B) else Color(0xFFB4B4BA)
private val EqDivider: Color
    @Composable get() = LocalAudraPalette.current.dividerColor
private val EqTextPrimary: Color
    @Composable get() = LocalAudraPalette.current.textPrimary
private val EqTextMuted: Color
    @Composable get() = LocalAudraPalette.current.textSecondary
private val EqTextSubtle: Color
    @Composable get() = AudraTextTertiary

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
        containerColor = EqSheetBg,
        contentColor = EqTextPrimary,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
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
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Equalizer",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp
                    ),
                    color = EqTextPrimary
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (engine.eqEnabled && isNonFlat) {
                        Text(
                            text = "Reset",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = EqTextMuted,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onSelectPreset("Flat") }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                    AudraIosSwitch(
                        checked = engine.eqEnabled,
                        onCheckedChange = onToggleEq
                    )
                }
            }

            // Preset pills
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(end = 4.dp)
            ) {
                items(SampleCatalog.eqPresets, key = { it.name }) { preset ->
                    val selected = engine.eqEnabled && engine.activePreset == preset.name
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .height(34.dp)
                            .clip(CircleShape)
                            .background(if (selected) EqPillOnBg else EqPillOffBg)
                            .clickable { onSelectPreset(preset.name) }
                            .padding(horizontal = 15.dp)
                    ) {
                        Text(
                            text = preset.name,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (selected) EqPillOnText else EqPillOffText
                        )
                    }
                }
            }

            // Simple tone sliders (Bass, Vocals, Treble)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(EqCardBg)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .alpha(if (engine.eqEnabled) 1f else 0.45f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SimpleToneRow(
                    label = "Bass",
                    valueDb = if (engine.eqEnabled) bassAvg else 0f,
                    onValueChange = { target -> adjustBandGroup(0..2, bassAvg, target) }
                )
                SimpleToneRow(
                    label = "Vocals",
                    valueDb = if (engine.eqEnabled) vocalsAvg else 0f,
                    onValueChange = { target -> adjustBandGroup(3..6, vocalsAvg, target) }
                )
                SimpleToneRow(
                    label = "Treble",
                    valueDb = if (engine.eqEnabled) trebleAvg else 0f,
                    onValueChange = { target -> adjustBandGroup(7..9, trebleAvg, target) }
                )
            }

            // Everyday playback toggles
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(EqCardBg)
            ) {
                SimpleToggleRow(
                    title = "Normalize volume",
                    subtitle = if (engine.bitPerfectEnabled) {
                        "Paused while Bit-Perfect / Direct Mode is active"
                    } else {
                        "Match volume across local files (.mp3, .flac, .wav) and streams"
                    },
                    checked = engine.loudnessNormalization,
                    onCheckedChange = onToggleLoudness
                )
                HorizontalDivider(
                    color = EqDivider,
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                SimpleToggleRow(
                    title = "Gapless playback",
                    subtitle = "No silence between album tracks",
                    checked = engine.gaplessPlayback,
                    onCheckedChange = onToggleGapless
                )
                HorizontalDivider(
                    color = EqDivider,
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Crossfade",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = EqTextPrimary
                        )
                        Text(
                            text = if (engine.crossfadeSeconds == 0) "Off" else "${engine.crossfadeSeconds}s",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = if (engine.crossfadeSeconds > 0) EqTextPrimary else EqTextMuted
                        )
                    }
                    MinimalHorizontalSlider(
                        value = engine.crossfadeSeconds.toFloat(),
                        valueRange = 0f..12f,
                        centerZero = false,
                        onValueChange = { onCrossfadeChange(it.roundToInt()) }
                    )
                }
            }

            // Simple Advanced toggle button
            val chevronAngle by animateFloatAsState(
                targetValue = if (showAdvanced) 180f else 0f,
                animationSpec = tween(200),
                label = "eqAdvancedChevron"
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(EqCardBg)
                    .clickable { showAdvanced = !showAdvanced }
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Text(
                    text = "Advanced",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = EqTextPrimary
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (showAdvanced) "Hide" else "10-band, DSP & output",
                        style = MaterialTheme.typography.bodySmall,
                        color = EqTextMuted
                    )
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = if (showAdvanced) "Hide advanced" else "Show advanced",
                        tint = EqTextMuted,
                        modifier = Modifier
                            .size(20.dp)
                            .rotate(chevronAngle)
                    )
                }
            }

            // Expandable Advanced controls
            AnimatedVisibility(
                visible = showAdvanced,
                enter = expandVertically(animationSpec = tween(240)) + fadeIn(animationSpec = tween(180)),
                exit = shrinkVertically(animationSpec = tween(200)) + fadeOut(animationSpec = tween(140))
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // 10-Band EQ & Preamp
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(EqCardBg)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "10-Band Equalizer",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = EqTextPrimary
                            )
                            Text(
                                text = "Flat",
                                style = MaterialTheme.typography.labelMedium,
                                color = EqTextMuted,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onSelectPreset("Flat") }
                                    .padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(176.dp)
                        ) {
                            safeBands.forEachIndexed { idx, valueDb ->
                                EqBandFader(
                                    freqLabel = SampleCatalog.eqFrequencies[idx],
                                    valueDb = valueDb,
                                    enabled = engine.eqEnabled,
                                    onValueChange = { onUpdateBand(idx, it) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        HorizontalDivider(color = EqDivider, thickness = 0.5.dp)

                        // Preamp slider
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Preamp",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = EqTextPrimary
                                )
                                Text(
                                    text = "${if (engine.preampDb >= 0.05f) "+" else ""}${"%.1f".format(engine.preampDb)} dB",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                    color = EqTextMuted
                                )
                            }
                            MinimalHorizontalSlider(
                                value = engine.preampDb,
                                valueRange = -12f..6f,
                                centerZero = true,
                                onValueChange = onUpdatePreamp
                            )
                        }
                    }

                    // Advanced DSP switches
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(EqCardBg)
                    ) {
                        SimpleToggleRow(
                            title = "Peak limiter",
                            subtitle = "Prevent clipping when boosting bands",
                            checked = engine.peakLimiterEnabled,
                            onCheckedChange = onToggleLimiter
                        )
                        HorizontalDivider(
                            color = EqDivider,
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        SimpleToggleRow(
                            title = "Automix",
                            subtitle = "Beat-matched transitions (Beta)",
                            checked = engine.automixEnabled,
                            onCheckedChange = onToggleAutomix
                        )
                        HorizontalDivider(
                            color = EqDivider,
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        SimpleToggleRow(
                            title = "Bit-perfect / Direct mode",
                            subtitle = if (engine.activeOutputDevice.supportsBitPerfect) {
                                val codecSuffix = engine.activeOutputDevice.codecSpecLabel?.let { " ($it)" } ?: ""
                                "Bypass EQ & DSP for pure native Hi-Res PCM to ${engine.activeOutputDevice.name}$codecSuffix (volume-safe)"
                            } else {
                                "Available on USB-C DAC or Hi-Res Bluetooth (LHDCv5 / LDAC / aptX)"
                            },
                            checked = engine.bitPerfectEnabled,
                            enabled = engine.activeOutputDevice.supportsBitPerfect,
                            onCheckedChange = onToggleBitPerfect
                        )
                    }

                    // Clean audio info readout
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(EqCardBg)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "SIGNAL INFO",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 0.8.sp
                            ),
                            color = EqTextSubtle
                        )
                        SignalInfoRow(
                            label = "Source",
                            value = engine.liveCodecDetail
                                ?: "${track.source.label} • ${track.format.compactSpec}"
                        )
                        SignalInfoRow(
                            label = "Engine",
                            value = engine.liveMixerSummary
                                ?: if (engine.bitPerfectEnabled) "Direct PCM (Bypass DSP)"
                                else if (engine.dspHardwareAttached) "Float32 DSP (Active)"
                                else "Float32 PCM"
                        )
                        SignalInfoRow(
                            label = "Output",
                            value = engine.activeOutputDevice.codecSpecLabel?.let {
                                "${engine.activeOutputDevice.name} • $it"
                            } ?: "${engine.activeOutputDevice.name} • ${engine.activeOutputDevice.maxSampleRateLabel}"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SimpleToneRow(
    label: String,
    valueDb: Float,
    onValueChange: (Float) -> Unit
) {
    val rounded = valueDb.roundToInt()
    val display = when {
        rounded > 0 -> "+$rounded dB"
        rounded < 0 -> "$rounded dB"
        else -> "0 dB"
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = EqTextPrimary
            )
            Text(
                text = display,
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = if (rounded != 0) EqTextPrimary else EqTextMuted
            )
        }
        MinimalHorizontalSlider(
            value = valueDb.coerceIn(-12f, 12f),
            valueRange = -12f..12f,
            centerZero = true,
            onValueChange = onValueChange
        )
    }
}

@Composable
private fun MinimalHorizontalSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    centerZero: Boolean,
    onValueChange: (Float) -> Unit
) {
    val min = valueRange.start
    val max = valueRange.endInclusive
    val span = (max - min).coerceAtLeast(0.001f)
    val clamped = value.coerceIn(min, max)
    val fraction = ((clamped - min) / span).coerceIn(0f, 1f)
    val zeroFraction = ((0f - min) / span).coerceIn(0f, 1f)

    val latestOnChange by rememberUpdatedState(onValueChange)
    val sliderActive = EqTextPrimary
    val sliderRail = sliderActive.copy(alpha = 0.14f)
    val sliderTick = sliderActive.copy(alpha = 0.28f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(32.dp)
            .pointerInput(min, max) {
                detectTapGestures { offset ->
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    val f = (offset.x / w).coerceIn(0f, 1f)
                    latestOnChange(min + f * span)
                }
            }
            .pointerInput(min, max) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    val f = (change.position.x / w).coerceIn(0f, 1f)
                    latestOnChange(min + f * span)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val thumbRadius = 7.5.dp.toPx()
            val trackHeight = 3.5.dp.toPx()
            val startX = thumbRadius
            val endX = (size.width - thumbRadius).coerceAtLeast(startX + 1f)
            val usableW = endX - startX
            val centerY = size.height / 2f

            // Background rail
            drawLine(
                color = sliderRail,
                start = Offset(startX, centerY),
                end = Offset(endX, centerY),
                strokeWidth = trackHeight,
                cap = StrokeCap.Round
            )

            // Center 0 dB tick mark for bipolar sliders
            if (centerZero) {
                val zeroX = startX + zeroFraction * usableW
                drawLine(
                    color = sliderTick,
                    start = Offset(zeroX, centerY - 5.dp.toPx()),
                    end = Offset(zeroX, centerY + 5.dp.toPx()),
                    strokeWidth = 1.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Active fill
            val thumbX = startX + fraction * usableW
            val fillStartX = if (centerZero) startX + zeroFraction * usableW else startX
            drawLine(
                color = sliderActive,
                start = Offset(fillStartX, centerY),
                end = Offset(thumbX, centerY),
                strokeWidth = trackHeight,
                cap = StrokeCap.Round
            )

            // Crisp round thumb
            drawCircle(
                color = sliderActive,
                radius = thumbRadius,
                center = Offset(thumbX, centerY)
            )
        }
    }
}

@Composable
private fun EqBandFader(
    freqLabel: String,
    valueDb: Float,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val clamped = valueDb.coerceIn(-12f, 12f)
    val fraction = ((clamped + 12f) / 24f).coerceIn(0f, 1f)
    val latestOnChange by rememberUpdatedState(onValueChange)
    val latestValue by rememberUpdatedState(clamped)
    val faderActive = EqTextPrimary
    val faderRail = faderActive.copy(alpha = 0.14f)
    val faderNotch = faderActive.copy(alpha = 0.25f)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.alpha(if (enabled) 1f else 0.4f)
    ) {
        Text(
            text = "${if (clamped.roundToInt() > 0) "+" else ""}${clamped.roundToInt()}",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.5.sp,
                fontFeatureSettings = "tnum"
            ),
            color = if (clamped.roundToInt() != 0) EqTextPrimary else EqTextMuted
        )
        Spacer(modifier = Modifier.height(6.dp))

        Box(
            modifier = Modifier
                .width(28.dp)
                .weight(1f)
                .pointerInput(enabled) {
                    detectTapGestures { offset ->
                        if (!enabled) return@detectTapGestures
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        val f = 1f - (offset.y / h).coerceIn(0f, 1f)
                        val target = f * 24f - 12f
                        // Tap near center snaps cleanly to 0 dB
                        latestOnChange(if (abs(target) < 1.2f && abs(latestValue) > 1.2f) 0f else target)
                    }
                }
                .pointerInput(enabled) {
                    detectVerticalDragGestures { change, _ ->
                        if (!enabled) return@detectVerticalDragGestures
                        change.consume()
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        val y = change.position.y.coerceIn(0f, h)
                        val f = 1f - (y / h)
                        latestOnChange(f * 24f - 12f)
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val thumbRadius = 5.5.dp.toPx()
                val trackW = 3.dp.toPx()
                val topY = thumbRadius
                val bottomY = (size.height - thumbRadius).coerceAtLeast(topY + 1f)
                val usableH = bottomY - topY
                val centerX = size.width / 2f
                val zeroY = topY + usableH * 0.5f
                val thumbY = topY + (1f - fraction) * usableH

                // Background rail
                drawLine(
                    color = faderRail,
                    start = Offset(centerX, topY),
                    end = Offset(centerX, bottomY),
                    strokeWidth = trackW,
                    cap = StrokeCap.Round
                )

                // Center 0 dB notch
                drawLine(
                    color = faderNotch,
                    start = Offset(centerX - 5.dp.toPx(), zeroY),
                    end = Offset(centerX + 5.dp.toPx(), zeroY),
                    strokeWidth = 1.dp.toPx()
                )

                // Center-outward active fill
                drawLine(
                    color = faderActive,
                    start = Offset(centerX, zeroY),
                    end = Offset(centerX, thumbY),
                    strokeWidth = trackW,
                    cap = StrokeCap.Round
                )

                // Crisp circular fader thumb
                drawCircle(
                    color = faderActive,
                    radius = thumbRadius,
                    center = Offset(centerX, thumbY)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = freqLabel,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
            color = EqTextMuted
        )
    }
}

@Composable
private fun SimpleToggleRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 13.dp)
            .alpha(if (enabled) 1f else 0.48f)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = EqTextPrimary
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = EqTextMuted
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        AudraIosSwitch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun SignalInfoRow(
    label: String,
    value: String
) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = EqTextMuted
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum"
            ),
            color = EqTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
