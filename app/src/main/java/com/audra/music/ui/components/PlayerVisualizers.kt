package com.audra.music.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.audra.music.data.model.ArtworkSpec
import com.audra.music.data.model.VinylDeckFinish
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Smooth frame-driven continuous spin angle with real motor spin-up & coast-down inertia.
 * Never resets to 0° when pausing—stops naturally right where the record/reel is.
 */
@Composable
private fun rememberInertiaSpinAngle(
    isPlaying: Boolean,
    targetDegPerSec: Float = 44f
): Float {
    var angle by remember { mutableFloatStateOf(0f) }
    var velocity by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isPlaying, targetDegPerSec) {
        var lastFrameNs = 0L
        while (true) {
            withFrameNanos { frameNs ->
                if (lastFrameNs != 0L) {
                    val dt = ((frameNs - lastFrameNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    val targetVel = if (isPlaying) targetDegPerSec else 0f
                    val accel = if (isPlaying) 95f else 110f
                    velocity = when {
                        velocity < targetVel -> (velocity + accel * dt).coerceAtMost(targetVel)
                        velocity > targetVel -> (velocity - accel * dt).coerceAtLeast(targetVel)
                        else -> velocity
                    }
                    if (velocity > 0.05f) {
                        angle = (angle + velocity * dt) % 360f
                    }
                }
                lastFrameNs = frameNs
            }
            if (!isPlaying && velocity <= 0.05f) break
        }
    }
    return angle
}

/**
 * Realistic Audiophile Vinyl Turntable Record Player with selectable deck finishes:
 * Studio Silver, Stealth Black, Vintage Walnut Wood, and Obsidian Gold.
 */
@Composable
fun VinylTurntablePlayer(
    artwork: ArtworkSpec,
    isPlaying: Boolean,
    progress: Float,
    tonearmMotionEnabled: Boolean = true,
    deckFinish: VinylDeckFinish = VinylDeckFinish.SILVER_STUDIO,
    modifier: Modifier = Modifier
) {
    val spinDeg = rememberInertiaSpinAngle(isPlaying = isPlaying, targetDegPerSec = 44f)

    val targetArmAngle = when {
        !tonearmMotionEnabled -> 16f
        !isPlaying -> -5f
        else -> 11f + (progress.coerceIn(0f, 1f) * 16.5f)
    }
    val armAngle by animateFloatAsState(
        targetValue = targetArmAngle,
        animationSpec = spring(
            dampingRatio = 0.74f,
            stiffness = Spring.StiffnessLow
        ),
        label = "tonearmAngle"
    )

    val metalLight = deckFinish.metalAccent
    val metalDark = if (deckFinish == VinylDeckFinish.GOLD_EDITION) Color(0xFF8A6A28) else Color(0xFF7B808E)

    BoxWithConstraints(
        modifier = modifier
            .shadow(28.dp, RoundedCornerShape(24.dp), spotColor = Color.Black.copy(alpha = 0.75f))
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        deckFinish.topColor,
                        deckFinish.midColor,
                        deckFinish.topColor
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        metalLight.copy(alpha = 0.34f),
                        Color.White.copy(alpha = 0.06f)
                    )
                ),
                shape = RoundedCornerShape(24.dp)
            )
    ) {
        val deckW = maxWidth
        val deckH = maxHeight
        val labelDiameter = deckW * 0.34f
        val vinylCenterX = deckW * 0.455f
        val vinylCenterY = deckH * 0.50f

        // Layer 1: Turntable plinth, brushed lower deck, strobe platter, spinning vinyl grooves & sheen
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.455f
            val cy = h * 0.50f
            val platterRadius = w * 0.422f
            val vinylRadius = w * 0.402f

            // Subtle horizontal woodgrain stripes on Walnut finish
            if (deckFinish == VinylDeckFinish.WALNUT_WOOD) {
                for (i in 0..16) {
                    val y = h * (i / 17f)
                    drawLine(
                        color = Color.Black.copy(alpha = if (i % 3 == 0) 0.16f else 0.08f),
                        start = Offset(0f, y),
                        end = Offset(w, y + 6f),
                        strokeWidth = 2.2f
                    )
                }
            }

            // Lower front control fascia
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(deckFinish.fasciaTop, deckFinish.fasciaBottom),
                    startY = h * 0.76f,
                    endY = h
                ),
                topLeft = Offset(0f, h * 0.76f),
                size = Size(w, h * 0.24f)
            )
            drawLine(
                color = metalLight.copy(alpha = 0.18f),
                start = Offset(0f, h * 0.76f),
                end = Offset(w, h * 0.76f),
                strokeWidth = 1.2f
            )

            // Bottom-left cue/power lever + live status LED
            val leverX = w * 0.068f
            drawLine(
                color = metalDark,
                start = Offset(leverX, h * 0.855f),
                end = Offset(leverX, h * 0.945f),
                strokeWidth = w * 0.015f,
                cap = StrokeCap.Round
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(metalLight, metalDark),
                    center = Offset(leverX - w * 0.005f, h * 0.848f),
                    radius = w * 0.028f
                ),
                radius = w * 0.024f,
                center = Offset(leverX, h * 0.852f)
            )
            drawCircle(
                color = if (isPlaying) Color(0xFF34D399) else Color(0xFFF59E0B),
                radius = w * 0.009f,
                center = Offset(w * 0.125f, h * 0.925f)
            )

            // Right-edge pitch fader track + metallic slider cap
            val faderX = w * 0.946f
            drawLine(
                color = Color(0xFF101216),
                start = Offset(faderX, h * 0.61f),
                end = Offset(faderX, h * 0.81f),
                strokeWidth = w * 0.014f,
                cap = StrokeCap.Round
            )
            val sliderY = h * (0.71f - if (isPlaying) 0.025f else 0f)
            drawRoundRect(
                color = metalLight,
                topLeft = Offset(faderX - w * 0.016f, sliderY - h * 0.012f),
                size = Size(w * 0.032f, h * 0.024f),
                cornerRadius = CornerRadius(3f, 3f)
            )

            // Bottom-right twin metallic rotary knobs (33 / 45 RPM)
            listOf(w * 0.805f, w * 0.910f).forEach { knobX ->
                val knobY = h * 0.905f
                val knobR = w * 0.034f
                drawCircle(
                    color = Color.Black.copy(alpha = 0.45f),
                    radius = knobR + 2f,
                    center = Offset(knobX, knobY + 2f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(metalLight, metalDark),
                        center = Offset(knobX - knobR * 0.3f, knobY - knobR * 0.3f),
                        radius = knobR * 1.4f
                    ),
                    radius = knobR,
                    center = Offset(knobX, knobY)
                )
                drawCircle(
                    color = Color(0xFF23262E),
                    radius = knobR,
                    center = Offset(knobX, knobY),
                    style = Stroke(width = 1.4f)
                )
            }

            // Platter drop shadow + machined metallic platter bezel
            drawCircle(
                color = Color.Black.copy(alpha = 0.55f),
                radius = platterRadius + w * 0.012f,
                center = Offset(cx, cy + h * 0.012f)
            )
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(metalLight.copy(alpha = 0.72f), Color(0xFF22252D), metalDark),
                    start = Offset(cx - platterRadius, cy - platterRadius),
                    end = Offset(cx + platterRadius, cy + platterRadius)
                ),
                radius = platterRadius,
                center = Offset(cx, cy)
            )

            // Strobe dots around platter rim
            rotate(degrees = spinDeg, pivot = Offset(cx, cy)) {
                val dotCount = 36
                val dotRingR = platterRadius - w * 0.009f
                for (i in 0 until dotCount) {
                    val rad = (i * (360.0 / dotCount)) * PI / 180.0
                    val dx = cx + (dotRingR * cos(rad)).toFloat()
                    val dy = cy + (dotRingR * sin(rad)).toFloat()
                    drawCircle(
                        color = metalLight.copy(alpha = 0.38f),
                        radius = w * 0.0038f,
                        center = Offset(dx, dy)
                    )
                }
            }

            // Deep black 12-inch vinyl disc
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF1A1B20),
                        Color(0xFF0B0C0F),
                        Color(0xFF15161B),
                        Color(0xFF0A0A0D)
                    ),
                    center = Offset(cx, cy),
                    radius = vinylRadius
                ),
                radius = vinylRadius,
                center = Offset(cx, cy)
            )

            // Concentric vinyl micro-grooves
            val innerGrooveR = w * 0.190f
            val outerGrooveR = vinylRadius - w * 0.016f
            val grooveSteps = 22
            for (i in 0..grooveSteps) {
                val frac = i / grooveSteps.toFloat()
                val r = innerGrooveR + (outerGrooveR - innerGrooveR) * frac
                val alpha = if (i % 5 == 0) 0.14f else 0.065f
                drawCircle(
                    color = Color.White.copy(alpha = alpha),
                    radius = r,
                    center = Offset(cx, cy),
                    style = Stroke(width = if (i % 5 == 0) 1.3f else 0.85f)
                )
            }

            // World-space glossy anisotropic vinyl sheen wedges
            val sheenBrush = Brush.sweepGradient(
                0.00f to Color.Transparent,
                0.08f to Color.White.copy(alpha = 0.13f),
                0.15f to Color.White.copy(alpha = 0.04f),
                0.24f to Color.Transparent,
                0.50f to Color.Transparent,
                0.58f to Color.White.copy(alpha = 0.14f),
                0.65f to Color.White.copy(alpha = 0.04f),
                0.74f to Color.Transparent,
                1.00f to Color.Transparent,
                center = Offset(cx, cy)
            )
            drawCircle(
                brush = sheenBrush,
                radius = vinylRadius - w * 0.006f,
                center = Offset(cx, cy)
            )

            drawCircle(
                color = Color.White.copy(alpha = 0.12f),
                radius = vinylRadius,
                center = Offset(cx, cy),
                style = Stroke(width = 1.2f)
            )
        }

        // Layer 2: Rotating circular Album Cover inside the Vinyl Center Label!
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .offset(
                    x = vinylCenterX - labelDiameter / 2,
                    y = vinylCenterY - labelDiameter / 2
                )
                .size(labelDiameter)
                .graphicsLayer { rotationZ = spinDeg }
                .clip(CircleShape)
                .border(1.5.dp, metalLight.copy(alpha = 0.30f), CircleShape)
        ) {
            AudraArtwork(
                spec = artwork,
                shape = CircleShape,
                showGlassRim = false,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Layer 3: Center metallic spindle & top-right moving metallic Tonearm + Stylus!
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.455f
            val cy = h * 0.50f

            // Dead-center metallic spindle pin
            drawCircle(color = Color(0xFF14151A), radius = w * 0.032f, center = Offset(cx, cy))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(metalLight, metalDark),
                    center = Offset(cx - w * 0.005f, cy - w * 0.005f),
                    radius = w * 0.025f
                ),
                radius = w * 0.020f,
                center = Offset(cx, cy)
            )
            drawCircle(color = Color(0xFF101116), radius = w * 0.007f, center = Offset(cx, cy))

            // Top-right anodized tonearm base plate
            val plateLeft = w * 0.805f
            drawRoundRect(
                color = Color(0xFF0E1014),
                topLeft = Offset(plateLeft, 0f),
                size = Size(w * 0.195f, h * 0.255f),
                cornerRadius = CornerRadius(8f, 8f)
            )

            val pivot = Offset(w * 0.885f, h * 0.145f)

            // Tonearm rest cradle post
            val restX = w * 0.916f
            val restY = h * 0.485f
            drawCircle(color = Color(0xFF181A20), radius = w * 0.018f, center = Offset(restX, restY))
            drawCircle(color = metalDark, radius = w * 0.011f, center = Offset(restX, restY))

            rotate(degrees = armAngle, pivot = pivot) {
                val armLen = h * 0.505f
                val armEnd = Offset(pivot.x, pivot.y + armLen)

                // Soft shadow underneath tonearm
                drawLine(
                    color = Color.Black.copy(alpha = 0.42f),
                    start = Offset(pivot.x - w * 0.012f, pivot.y + h * 0.015f),
                    end = Offset(armEnd.x - w * 0.014f, armEnd.y + h * 0.018f),
                    strokeWidth = w * 0.024f,
                    cap = StrokeCap.Round
                )

                // Rear balance shaft + cylindrical counterweight
                drawLine(
                    color = metalLight.copy(alpha = 0.85f),
                    start = Offset(pivot.x, pivot.y - h * 0.105f),
                    end = pivot,
                    strokeWidth = w * 0.018f,
                    cap = StrokeCap.Round
                )
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(metalDark, metalLight, metalDark),
                        startX = pivot.x - w * 0.032f,
                        endX = pivot.x + w * 0.032f
                    ),
                    topLeft = Offset(pivot.x - w * 0.032f, pivot.y - h * 0.125f),
                    size = Size(w * 0.064f, h * 0.064f),
                    cornerRadius = CornerRadius(6f, 6f)
                )

                // Main metallic tonearm wand
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(metalDark, metalLight, metalDark),
                        startX = pivot.x - w * 0.012f,
                        endX = pivot.x + w * 0.012f
                    ),
                    start = pivot,
                    end = armEnd,
                    strokeWidth = w * 0.020f,
                    cap = StrokeCap.Round
                )

                // Gimbal bearing collar
                drawCircle(color = Color(0xFF2B2F3A), radius = w * 0.044f, center = pivot)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(metalLight, metalDark),
                        center = Offset(pivot.x - w * 0.01f, pivot.y - w * 0.01f),
                        radius = w * 0.040f
                    ),
                    radius = w * 0.030f,
                    center = pivot
                )
                drawCircle(color = Color(0xFF1F222A), radius = w * 0.011f, center = pivot)

                // Angled headshell + finger lift + stylus tip
                rotate(degrees = 20f, pivot = armEnd) {
                    val hsW = w * 0.064f
                    val hsH = h * 0.105f
                    drawRoundRect(
                        color = Color.Black.copy(alpha = 0.45f),
                        topLeft = Offset(armEnd.x - hsW / 2 - 2f, armEnd.y - hsH * 0.15f + 3f),
                        size = Size(hsW, hsH),
                        cornerRadius = CornerRadius(7f, 7f)
                    )
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(metalLight, metalDark),
                            start = Offset(armEnd.x - hsW / 2, armEnd.y),
                            end = Offset(armEnd.x + hsW / 2, armEnd.y + hsH)
                        ),
                        topLeft = Offset(armEnd.x - hsW / 2, armEnd.y - hsH * 0.15f),
                        size = Size(hsW, hsH),
                        cornerRadius = CornerRadius(7f, 7f)
                    )
                    val liftPath = Path().apply {
                        moveTo(armEnd.x + hsW * 0.45f, armEnd.y + hsH * 0.32f)
                        lineTo(armEnd.x + hsW * 0.88f, armEnd.y + hsH * 0.18f)
                    }
                    drawPath(
                        path = liftPath,
                        color = metalLight,
                        style = Stroke(width = w * 0.008f, cap = StrokeCap.Round)
                    )
                    drawLine(
                        color = Color(0xFFE5E7EB),
                        start = Offset(armEnd.x, armEnd.y + hsH * 0.82f),
                        end = Offset(armEnd.x, armEnd.y + hsH * 1.12f),
                        strokeWidth = w * 0.011f,
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

/**
 * Translucent Frosted Glass Disc & Album Sleeve Visualizer (CD / SACD Disc):
 * Square album jacket on the left, semi-transparent grooved frosted disc sliding halfway out
 * over the right side of the cover (letting the artwork softly shine through), matte-black
 * spinning center label with curved track & artist typography, and a minimal black-and-gold
 * straight tonearm that drops onto the grooves on Play and tracks song progress.
 */
@Composable
fun SpinningCdDiscPlayer(
    artwork: ArtworkSpec,
    isPlaying: Boolean,
    trackTitle: String = "",
    trackArtist: String = "",
    progress: Float = 0.35f,
    tonearmMotionEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val spinDeg = rememberInertiaSpinAngle(isPlaying = isPlaying, targetDegPerSec = 42f)

    val targetArmAngle = when {
        !tonearmMotionEnabled -> 12.5f
        !isPlaying -> -6f
        else -> 8f + (progress.coerceIn(0f, 1f) * 9f)
    }
    val armAngle by animateFloatAsState(
        targetValue = targetArmAngle,
        animationSpec = spring(
            dampingRatio = 0.74f,
            stiffness = Spring.StiffnessLow
        ),
        label = "cdGoldTonearmAngle"
    )

    val labelRingText = remember(trackTitle, trackArtist) {
        val cleanTitle = trackTitle.trim().ifBlank { "AUDRA" }.take(22).uppercase()
        val cleanArtist = trackArtist.trim().ifBlank { "AUDRA AUDIO" }.take(20).uppercase()
        "$cleanTitle   ✦   $cleanArtist"
    }
    val labelTextPaint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(235, 245, 245, 247)
            typeface = android.graphics.Typeface.create(
                android.graphics.Typeface.SANS_SERIF,
                android.graphics.Typeface.BOLD
            )
            letterSpacing = 0.22f
            textAlign = android.graphics.Paint.Align.CENTER
        }
    }
    val labelTextPath = remember { android.graphics.Path() }

    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = modifier
    ) {
        val aspect = 1.18f
        val stageH = minOf(maxHeight, maxWidth / aspect)
        val stageW = stageH * aspect
        val sleeveSize = stageH * 0.90f
        val sleeveLeft = stageW * 0.005f
        val sleeveTop = stageH * 0.07f

        Box(
            modifier = Modifier.size(width = stageW, height = stageH)
        ) {
            // Layer 1: Square printed album sleeve on the left
            Box(
                modifier = Modifier
                    .offset(x = sleeveLeft, y = sleeveTop)
                    .size(sleeveSize)
                    .shadow(
                        elevation = 22.dp,
                        shape = RoundedCornerShape(7.dp),
                        spotColor = Color.Black.copy(alpha = 0.72f),
                        ambientColor = Color.Black.copy(alpha = 0.55f)
                    )
                    .clip(RoundedCornerShape(7.dp))
                    .background(Color(0xFF17181C))
            ) {
                AudraArtwork(
                    spec = artwork,
                    cornerRadius = 7.dp,
                    showGlassRim = false,
                    modifier = Modifier.fillMaxSize()
                )
                // Subtle printed sleeve edge sheen
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .border(
                            width = 0.75.dp,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.24f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.28f)
                                )
                            ),
                            shape = RoundedCornerShape(7.dp)
                        )
                )
            }

            // Layer 2 & 3: Translucent frosted grooved disc + spinning black label + brushed-gold tonearm
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val sleevePx = h * 0.90f
                val sleeveLeftPx = w * 0.005f
                val sleeveTopPx = h * 0.07f

                val discR = sleevePx * 0.485f
                val cx = sleeveLeftPx + sleevePx * 0.78f
                val cy = sleeveTopPx + sleevePx * 0.50f
                val discCenter = Offset(cx, cy)

                // Soft realistic drop shadow cast by the disc onto the album cover & background
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to Color.Black.copy(alpha = 0.36f),
                        0.82f to Color.Black.copy(alpha = 0.24f),
                        0.95f to Color.Black.copy(alpha = 0.08f),
                        1.0f to Color.Transparent,
                        center = Offset(cx + discR * 0.04f, cy + discR * 0.06f),
                        radius = discR * 1.07f
                    ),
                    radius = discR * 1.07f,
                    center = Offset(cx + discR * 0.04f, cy + discR * 0.06f)
                )

                // Translucent frosted clear glass / polycarbonate body (cover art visibly shows through!)
                drawCircle(
                    brush = Brush.radialGradient(
                        0.00f to Color(0x66D8DCE4),
                        0.50f to Color(0x78DCE1E8),
                        0.82f to Color(0x88C8CED8),
                        0.94f to Color(0x9AE4E8EF),
                        1.00f to Color(0xB8F2F4F8),
                        center = discCenter,
                        radius = discR
                    ),
                    radius = discR,
                    center = discCenter
                )

                // Diagonal pearlescent light refraction cones across the clear frosted disc
                drawCircle(
                    brush = Brush.sweepGradient(
                        0.00f to Color.White.copy(alpha = 0.05f),
                        0.12f to Color.White.copy(alpha = 0.34f),
                        0.22f to Color.White.copy(alpha = 0.06f),
                        0.38f to Color.Black.copy(alpha = 0.12f),
                        0.52f to Color.White.copy(alpha = 0.04f),
                        0.64f to Color.White.copy(alpha = 0.30f),
                        0.76f to Color.White.copy(alpha = 0.05f),
                        0.90f to Color.Black.copy(alpha = 0.10f),
                        1.00f to Color.White.copy(alpha = 0.05f),
                        center = discCenter
                    ),
                    radius = discR * 0.99f,
                    center = discCenter
                )

                // Spinning fine concentric grooves & lead-in / track-band highlights
                rotate(degrees = spinDeg, pivot = discCenter) {
                    val grooveStart = discR * 0.535f
                    val grooveEnd = discR * 0.962f
                    val grooveCount = 34
                    for (i in 0..grooveCount) {
                        val frac = i / grooveCount.toFloat()
                        val r = grooveStart + frac * (grooveEnd - grooveStart)
                        val isBandGap = i == 9 || i == 21 || i == grooveCount - 1
                        drawCircle(
                            color = when {
                                isBandGap -> Color.White.copy(alpha = 0.24f)
                                i % 2 == 0 -> Color.Black.copy(alpha = 0.13f)
                                else -> Color.White.copy(alpha = 0.14f)
                            },
                            radius = r,
                            center = discCenter,
                            style = Stroke(width = if (isBandGap) 1.5f else 0.95f)
                        )
                    }

                    // Subtle rotating specular glint along the frosted edge so spin is perceptible
                    drawArc(
                        brush = Brush.sweepGradient(
                            0.0f to Color.Transparent,
                            0.08f to Color.White.copy(alpha = 0.28f),
                            0.16f to Color.Transparent,
                            0.50f to Color.Transparent,
                            0.58f to Color.White.copy(alpha = 0.24f),
                            0.66f to Color.Transparent,
                            1.0f to Color.Transparent,
                            center = discCenter
                        ),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(cx - discR * 0.76f, cy - discR * 0.76f),
                        size = Size(discR * 1.52f, discR * 1.52f),
                        style = Stroke(width = discR * 0.40f)
                    )
                }

                // Crisp outer glass bevel highlight & inner edge definition
                drawCircle(
                    color = Color.White.copy(alpha = 0.62f),
                    radius = discR * 0.992f,
                    center = discCenter,
                    style = Stroke(width = 1.6.dp.toPx())
                )
                drawCircle(
                    color = Color.Black.copy(alpha = 0.16f),
                    radius = discR * 0.968f,
                    center = discCenter,
                    style = Stroke(width = 0.9.dp.toPx())
                )

                // Matte black center record label
                val labelR = discR * 0.495f
                drawCircle(
                    color = Color.Black.copy(alpha = 0.30f),
                    radius = labelR * 1.035f,
                    center = discCenter
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to Color(0xFF202228),
                        0.68f to Color(0xFF141519),
                        1.0f to Color(0xFF0C0D10),
                        center = Offset(cx - labelR * 0.16f, cy - labelR * 0.16f),
                        radius = labelR * 1.2f
                    ),
                    radius = labelR,
                    center = discCenter
                )

                // Delicate white outer & subtle inner pressing rings on the black label
                drawCircle(
                    color = Color.White.copy(alpha = 0.68f),
                    radius = labelR * 0.955f,
                    center = discCenter,
                    style = Stroke(width = 1.1.dp.toPx())
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.10f),
                    radius = labelR * 0.44f,
                    center = discCenter,
                    style = Stroke(width = 0.9.dp.toPx())
                )

                // Spinning curved track title & artist typography inside the matte-black label
                rotate(degrees = spinDeg, pivot = discCenter) {
                    val textR = labelR * 0.70f
                    val baseSize = (labelR * 0.215f).coerceIn(9.dp.toPx(), 16.dp.toPx())
                    labelTextPaint.textSize = baseSize
                    val maxArcLen = (2.0 * PI * textR * 0.84).toFloat()
                    val measured = labelTextPaint.measureText(labelRingText).coerceAtLeast(1f)
                    if (measured > maxArcLen) {
                        labelTextPaint.textSize = (baseSize * (maxArcLen / measured)).coerceAtLeast(7.dp.toPx())
                    }

                    labelTextPath.reset()
                    labelTextPath.addCircle(cx, cy, textR, android.graphics.Path.Direction.CW)
                    val verticalOffset = labelTextPaint.textSize * 0.34f
                    drawIntoCanvas { canvas ->
                        canvas.nativeCanvas.drawTextOnPath(
                            labelRingText,
                            labelTextPath,
                            0f,
                            verticalOffset,
                            labelTextPaint
                        )
                    }
                }

                // Crisp center spindle hole & silver bevel collar
                drawCircle(
                    color = Color(0xFF2B2D34),
                    radius = labelR * 0.145f,
                    center = discCenter
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFEAECEF), Color(0xFF9EA4B0)),
                        center = Offset(cx - labelR * 0.02f, cy - labelR * 0.02f),
                        radius = labelR * 0.11f
                    ),
                    radius = labelR * 0.095f,
                    center = discCenter
                )
                drawCircle(
                    color = Color(0xFF0E0F12),
                    radius = labelR * 0.042f,
                    center = discCenter
                )

                // Layer 3: Minimal Matte-Black & Brushed Warm-Gold Straight Tonearm (top-right)
                val pivot = Offset(cx + discR * 0.86f, h * 0.135f)
                val armLen = discR * 1.24f
                val pivotBaseR = discR * 0.138f
                val goldLight = Color(0xFFF3D27E)
                val goldMid = Color(0xFFD6A33E)
                val goldDark = Color(0xFF966B1F)

                // Soft shadow beneath circular black tonearm base
                drawCircle(
                    color = Color.Black.copy(alpha = 0.42f),
                    radius = pivotBaseR * 1.12f,
                    center = Offset(pivot.x + 2.dp.toPx(), pivot.y + 4.dp.toPx())
                )
                // Matte black circular pivot housing
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF2B2D33), Color(0xFF101114)),
                        center = Offset(pivot.x - pivotBaseR * 0.25f, pivot.y - pivotBaseR * 0.25f),
                        radius = pivotBaseR * 1.2f
                    ),
                    radius = pivotBaseR,
                    center = pivot
                )

                rotate(degrees = armAngle, pivot = pivot) {
                    val armEnd = Offset(pivot.x, pivot.y + armLen)
                    val tailEnd = Offset(pivot.x, pivot.y - discR * 0.24f)

                    // Soft drop shadow cast by gold tonearm & black cartridge onto the frosted disc
                    drawLine(
                        color = Color.Black.copy(alpha = 0.30f),
                        start = Offset(pivot.x - 3.dp.toPx(), pivot.y + 5.dp.toPx()),
                        end = Offset(armEnd.x - 4.dp.toPx(), armEnd.y + 6.dp.toPx()),
                        strokeWidth = discR * 0.068f,
                        cap = StrokeCap.Round
                    )

                    // Short matte-black counterweight stub behind pivot
                    drawLine(
                        color = Color(0xFF17181C),
                        start = tailEnd,
                        end = pivot,
                        strokeWidth = discR * 0.088f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color.White.copy(alpha = 0.14f),
                        start = Offset(tailEnd.x - 1.dp.toPx(), tailEnd.y + 2.dp.toPx()),
                        end = Offset(pivot.x - 1.dp.toPx(), pivot.y),
                        strokeWidth = 1.dp.toPx(),
                        cap = StrokeCap.Round
                    )

                    // Brushed warm-gold straight tonearm wand
                    drawLine(
                        brush = Brush.horizontalGradient(
                            colors = listOf(goldDark, goldLight, goldMid),
                            startX = pivot.x - discR * 0.04f,
                            endX = pivot.x + discR * 0.04f
                        ),
                        start = pivot,
                        end = armEnd,
                        strokeWidth = discR * 0.058f,
                        cap = StrokeCap.Round
                    )

                    // Brushed gold pivot gimbal cap on top of black base
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(goldLight, goldMid, goldDark),
                            center = Offset(pivot.x - pivotBaseR * 0.15f, pivot.y - pivotBaseR * 0.15f),
                            radius = pivotBaseR * 0.55f
                        ),
                        radius = pivotBaseR * 0.44f,
                        center = pivot
                    )

                    // Compact matte-black rectangular cartridge headshell + gold stylus pin
                    rotate(degrees = 6f, pivot = armEnd) {
                        val hsW = discR * 0.105f
                        val hsH = discR * 0.195f
                        // Cartridge shadow
                        drawRoundRect(
                            color = Color.Black.copy(alpha = 0.38f),
                            topLeft = Offset(armEnd.x - hsW / 2f - 2.dp.toPx(), armEnd.y - hsH * 0.25f + 4.dp.toPx()),
                            size = Size(hsW, hsH),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                        // Matte-black cartridge body
                        drawRoundRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color(0xFF282A30), Color(0xFF101114)),
                                startX = armEnd.x - hsW / 2f,
                                endX = armEnd.x + hsW / 2f
                            ),
                            topLeft = Offset(armEnd.x - hsW / 2f, armEnd.y - hsH * 0.25f),
                            size = Size(hsW, hsH),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                        // Gold mounting collar at top of headshell
                        drawRoundRect(
                            color = goldMid,
                            topLeft = Offset(armEnd.x - hsW * 0.34f, armEnd.y - hsH * 0.28f),
                            size = Size(hsW * 0.68f, hsH * 0.18f),
                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                        )
                        // Tiny gold stylus needle tip protruding from cartridge front
                        drawLine(
                            color = goldLight,
                            start = Offset(armEnd.x, armEnd.y + hsH * 0.72f),
                            end = Offset(armEnd.x, armEnd.y + hsH * 0.90f),
                            strokeWidth = discR * 0.022f,
                            cap = StrokeCap.Round
                        )
                    }
                }
            }
        }
    }
}

/**
 * Retro Audiophile Cassette Deck Visualizer:
 * Smoked translucent shell, album art sticker window, dual spinning spoked tape reels
 * whose magnetic tape spools gradually wind from left reel to right reel as the song plays!
 */
@Composable
fun RetroCassettePlayer(
    artwork: ArtworkSpec,
    isPlaying: Boolean,
    progress: Float,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val reelDeg = rememberInertiaSpinAngle(isPlaying = isPlaying, targetDegPerSec = 95f)
    val clampedProgress = progress.coerceIn(0f, 1f)

    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = modifier
    ) {
        val shellW = maxWidth
        val shellH = (maxWidth * 0.66f).coerceAtMost(maxHeight)

        Box(
            modifier = Modifier
                .size(width = shellW, height = shellH)
                .shadow(26.dp, RoundedCornerShape(20.dp), spotColor = Color.Black.copy(alpha = 0.8f))
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF23252E), Color(0xFF14161D), Color(0xFF1C1E26))
                    )
                )
                .border(1.2.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(20.dp))
        ) {
            // Album Art Sticker Backing Strip (upper 68% of cassette face)
            Box(
                modifier = Modifier
                    .offset(x = shellW * 0.075f, y = shellH * 0.09f)
                    .size(width = shellW * 0.85f, height = shellH * 0.56f)
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            ) {
                AudraArtwork(
                    spec = artwork,
                    cornerRadius = 12.dp,
                    showGlassRim = false,
                    modifier = Modifier.fillMaxSize()
                )
                // Subtle dark vignette over album label so the center tape window pops cleanly
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.20f),
                                    Color.Black.copy(alpha = 0.45f),
                                    Color.Black.copy(alpha = 0.65f)
                                )
                            )
                        )
                )
            }

            // Cassette hardware overlay: corner screws, central smoked window, dual spinning spools, magnetic head bay
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                // 4 corner Philips screws
                val screwOffsets = listOf(
                    Offset(w * 0.055f, h * 0.085f),
                    Offset(w * 0.945f, h * 0.085f),
                    Offset(w * 0.055f, h * 0.915f),
                    Offset(w * 0.945f, h * 0.915f)
                )
                screwOffsets.forEach { s ->
                    drawCircle(color = Color(0xFF0C0D11), radius = w * 0.017f, center = s)
                    drawCircle(color = Color(0xFF7B8190), radius = w * 0.012f, center = s)
                    drawLine(
                        color = Color(0xFF23252E),
                        start = Offset(s.x - w * 0.007f, s.y),
                        end = Offset(s.x + w * 0.007f, s.y),
                        strokeWidth = 1.4f
                    )
                }

                // Center smoked transparent tape window
                val winLeft = w * 0.16f
                val winTop = h * 0.25f
                val winW = w * 0.68f
                val winH = h * 0.34f
                drawRoundRect(
                    color = Color(0xEB0E1015),
                    topLeft = Offset(winLeft, winTop),
                    size = Size(winW, winH),
                    cornerRadius = CornerRadius(h * 0.17f, h * 0.17f)
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.24f),
                    topLeft = Offset(winLeft, winTop),
                    size = Size(winW, winH),
                    cornerRadius = CornerRadius(h * 0.17f, h * 0.17f),
                    style = Stroke(width = 1.4f)
                )

                // Left & Right Magnetic Tape Spools (left shrinks & right grows with progress!)
                val reelY = winTop + winH / 2f
                val leftReelCenter = Offset(w * 0.31f, reelY)
                val rightReelCenter = Offset(w * 0.69f, reelY)
                val hubR = winH * 0.33f
                val leftTapeR = hubR + (winH * 0.16f) * (1f - clampedProgress * 0.72f)
                val rightTapeR = hubR + (winH * 0.16f) * (0.28f + clampedProgress * 0.72f)

                // Brown-black magnetic tape wound around both spools
                drawCircle(color = Color(0xFF2C1F1A), radius = leftTapeR, center = leftReelCenter)
                drawCircle(color = Color(0xFF2C1F1A), radius = rightTapeR, center = rightReelCenter)
                drawCircle(color = Color(0xFF4A352C), radius = leftTapeR, center = leftReelCenter, style = Stroke(width = 1.5f))
                drawCircle(color = Color(0xFF4A352C), radius = rightTapeR, center = rightReelCenter, style = Stroke(width = 1.5f))

                // Window tick marks in middle between reels
                for (i in 0..4) {
                    val tx = w * (0.43f + i * 0.035f)
                    drawLine(
                        color = Color.White.copy(alpha = 0.24f),
                        start = Offset(tx, winTop + winH * 0.24f),
                        end = Offset(tx, winTop + winH * 0.40f),
                        strokeWidth = 1.2f
                    )
                }

                // Dual Spinning White 6-Spoke Tape Hubs
                listOf(leftReelCenter, rightReelCenter).forEach { center ->
                    drawCircle(color = Color(0xFFE5E7EB), radius = hubR, center = center, style = Stroke(width = w * 0.014f))
                    drawCircle(color = Color(0xFF111319), radius = hubR * 0.85f, center = center)
                    rotate(degrees = reelDeg, pivot = center) {
                        for (i in 0 until 6) {
                            val rad = (i * 60.0) * PI / 180.0
                            val sx = center.x + (hubR * 0.36f * cos(rad)).toFloat()
                            val sy = center.y + (hubR * 0.36f * sin(rad)).toFloat()
                            val ex = center.x + (hubR * 0.88f * cos(rad)).toFloat()
                            val ey = center.y + (hubR * 0.88f * sin(rad)).toFloat()
                            drawLine(
                                color = Color(0xFFF3F4F6),
                                start = Offset(sx, sy),
                                end = Offset(ex, ey),
                                strokeWidth = w * 0.015f,
                                cap = StrokeCap.Round
                            )
                        }
                    }
                    drawCircle(color = Color(0xFF0A0B0F), radius = hubR * 0.32f, center = center)
                }

                // Bottom trapezoidal tape head bay
                val bayPath = Path().apply {
                    moveTo(w * 0.20f, h)
                    lineTo(w * 0.26f, h * 0.72f)
                    lineTo(w * 0.74f, h * 0.72f)
                    lineTo(w * 0.80f, h)
                    close()
                }
                drawPath(path = bayPath, color = Color(0xFF101217))
                drawPath(path = bayPath, color = Color.White.copy(alpha = 0.14f), style = Stroke(width = 1.2f))

                // Guide pins & capstan holes inside bottom bay
                drawCircle(color = Color(0xFF2B2F3A), radius = w * 0.022f, center = Offset(w * 0.34f, h * 0.87f))
                drawCircle(color = Color(0xFF2B2F3A), radius = w * 0.022f, center = Offset(w * 0.66f, h * 0.87f))
                drawCircle(color = accentColor.copy(alpha = if (isPlaying) 0.9f else 0.35f), radius = w * 0.011f, center = Offset(w * 0.50f, h * 0.86f))
            }
        }
    }
}

/**
 * Circular Album Art + Live 40-Bar Radial Audiophile Spectrum Pulse Ring.
 */
@Composable
fun WaveformPulsePlayer(
    artwork: ArtworkSpec,
    isPlaying: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    var phase by remember { mutableFloatStateOf(0f) }
    val energy by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.15f,
        animationSpec = tween(380),
        label = "pulseEnergy"
    )

    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        var lastNs = 0L
        while (true) {
            withFrameNanos { ns ->
                if (lastNs != 0L) {
                    val dt = ((ns - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    phase = (phase + dt * 4.4f) % (2f * PI.toFloat() * 12f)
                }
                lastNs = ns
            }
        }
    }

    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = modifier
    ) {
        val artSize = minOf(maxWidth, maxHeight) * 0.66f

        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val baseR = size.minDimension * 0.355f
            val maxBarLen = size.minDimension * 0.125f

            // Soft ambient halo glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.28f * energy),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = size.minDimension * 0.50f
                ),
                radius = size.minDimension * 0.50f,
                center = Offset(cx, cy)
            )

            // 40 radial spectrum bars pulsing smoothly around the cover
            val bars = 40
            for (i in 0 until bars) {
                val angleRad = (i * (360.0 / bars)) * PI / 180.0
                val wave1 = sin(phase * 1.4f + i * 0.48f)
                val wave2 = cos(phase * 2.1f - i * 0.85f)
                val wave3 = sin(phase * 0.9f + i * 0.22f)
                val norm = ((wave1 * 0.45f + wave2 * 0.35f + wave3 * 0.20f) + 1f) * 0.5f
                val barLen = (size.minDimension * 0.016f) + maxBarLen * norm * energy

                val sx = cx + (baseR * cos(angleRad)).toFloat()
                val sy = cy + (baseR * sin(angleRad)).toFloat()
                val ex = cx + ((baseR + barLen) * cos(angleRad)).toFloat()
                val ey = cy + ((baseR + barLen) * sin(angleRad)).toFloat()

                drawLine(
                    color = accentColor.copy(alpha = 0.35f + 0.65f * norm * energy),
                    start = Offset(sx, sy),
                    end = Offset(ex, ey),
                    strokeWidth = (size.minDimension * 0.016f).coerceIn(3f, 8f),
                    cap = StrokeCap.Round
                )
            }
        }

        AudraArtwork(
            spec = artwork,
            shape = CircleShape,
            modifier = Modifier
                .size(artSize)
                .shadow(24.dp, CircleShape, spotColor = accentColor.copy(alpha = 0.55f))
                .border(2.dp, accentColor.copy(alpha = 0.45f), CircleShape)
        )
    }
}

/**
 * Pixel / Android 16–style Animated Wavy Seek Bar:
 * Played portion smoothly ripples like a live sine wave while playing and flattens when paused.
 */
@Composable
fun WavyAudioScrubber(
    progress: Float,
    isPlaying: Boolean,
    activeColor: Color = Color.White,
    inactiveColor: Color = Color.White.copy(alpha = 0.22f),
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var wavePhase by remember { mutableFloatStateOf(0f) }
    val waveAmp by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = tween(320),
        label = "wavyAmp"
    )

    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        var lastNs = 0L
        while (true) {
            withFrameNanos { ns ->
                if (lastNs != 0L) {
                    val dt = ((ns - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    wavePhase = (wavePhase + dt * 5.2f) % (2f * PI.toFloat())
                }
                lastNs = ns
            }
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    onSeek(frac)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val frac = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                    onSeek(frac)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val cy = size.height / 2f
            val pad = 8.dp.toPx()
            val trackW = (w - pad * 2f).coerceAtLeast(1f)
            val thumbX = pad + trackW * progress.coerceIn(0f, 1f)
            val strokePx = 3.2.dp.toPx()

            // Unplayed straight track
            if (thumbX < w - pad) {
                drawLine(
                    color = inactiveColor,
                    start = Offset(thumbX, cy),
                    end = Offset(w - pad, cy),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round
                )
            }

            // Played animated sine-wave path
            val playedLen = (thumbX - pad).coerceAtLeast(0f)
            if (playedLen > 1f) {
                val maxAmpPx = 4.2.dp.toPx() * waveAmp
                val wavelengthPx = 24.dp.toPx()
                val path = Path()
                val step = 3f
                var x = 0f
                var first = true
                while (x <= playedLen) {
                    // Taper wave cleanly to 0 right at the thumb and left anchor
                    val edgeFade = ((playedLen - x) / 14f).coerceIn(0f, 1f) * (x / 10f).coerceIn(0f, 1f)
                    val y = cy + sin((x / wavelengthPx) * 2f * PI.toFloat() - wavePhase) * maxAmpPx * edgeFade
                    if (first) {
                        path.moveTo(pad + x, y)
                        first = false
                    } else {
                        path.lineTo(pad + x, y)
                    }
                    x += step
                }
                path.lineTo(thumbX, cy)
                drawPath(
                    path = path,
                    color = activeColor,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }

            // Sculpted thumb pill
            drawCircle(
                color = activeColor,
                radius = 6.5.dp.toPx(),
                center = Offset(thumbX, cy)
            )
        }
    }
}

/**
 * Ultra-Thin Minimalist Hairline Seek Bar.
 */
@Composable
fun MinimalAudioScrubber(
    progress: Float,
    activeColor: Color = Color.White,
    inactiveColor: Color = Color.White.copy(alpha = 0.22f),
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .height(32.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    onSeek(frac)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val frac = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                    onSeek(frac)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val cy = size.height / 2f
            val pad = 6.dp.toPx()
            val trackW = (w - pad * 2f).coerceAtLeast(1f)
            val thumbX = pad + trackW * progress.coerceIn(0f, 1f)
            val strokePx = 2.6.dp.toPx()

            drawLine(
                color = inactiveColor,
                start = Offset(pad, cy),
                end = Offset(w - pad, cy),
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )
            drawLine(
                color = activeColor,
                start = Offset(pad, cy),
                end = Offset(thumbX, cy),
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )
            drawCircle(
                color = activeColor,
                radius = 4.5.dp.toPx(),
                center = Offset(thumbX, cy)
            )
        }
    }
}
