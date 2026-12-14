package com.audra.music.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.audra.music.data.model.ArtworkSpec
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Smooth frame-driven continuous spin angle with real turntable motor spin-up & coast-down inertia.
 * Never resets to 0° when pausing—stops naturally right where the record is.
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
 * Realistic Audiophile Vinyl Turntable Record Player:
 * - Brushed dark-silver turntable deck with speed knobs, cue lever & pitch slider
 * - Spinning 12-inch vinyl record with concentric grooves & anisotropic specular sheen
 * - Track's album cover spinning inside the circular vinyl center label + metallic spindle hole
 * - Pivoting brushed-aluminum tonearm + headshell + stylus that drops onto the vinyl when playing,
 *   tracks inward with song progress, and swings back to the rest dock when paused.
 */
@Composable
fun VinylTurntablePlayer(
    artwork: ArtworkSpec,
    isPlaying: Boolean,
    progress: Float,
    tonearmMotionEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val spinDeg = rememberInertiaSpinAngle(isPlaying = isPlaying, targetDegPerSec = 44f)

    val targetArmAngle = when {
        !tonearmMotionEnabled -> 16f
        !isPlaying -> -5f // Lifted off the vinyl onto the right-side tonearm rest
        else -> 11f + (progress.coerceIn(0f, 1f) * 16.5f) // Tracks outer groove -> inner run-out groove
    }
    val armAngle by animateFloatAsState(
        targetValue = targetArmAngle,
        animationSpec = spring(
            dampingRatio = 0.74f,
            stiffness = Spring.StiffnessLow
        ),
        label = "tonearmAngle"
    )

    BoxWithConstraints(
        modifier = modifier
            .shadow(28.dp, RoundedCornerShape(24.dp), spotColor = Color.Black.copy(alpha = 0.75f))
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF2B2E36),
                        Color(0xFF1F2229),
                        Color(0xFF282B33)
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.22f),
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

            // Lower brushed aluminum front control fascia (matches turntable deck aesthetics)
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF3A3E48),
                        Color(0xFF2D3038)
                    ),
                    startY = h * 0.76f,
                    endY = h
                ),
                topLeft = Offset(0f, h * 0.76f),
                size = Size(w, h * 0.24f)
            )
            drawLine(
                color = Color.White.copy(alpha = 0.14f),
                start = Offset(0f, h * 0.76f),
                end = Offset(w, h * 0.76f),
                strokeWidth = 1.2f
            )

            // Bottom-left cue/power lever + live status LED
            val leverX = w * 0.068f
            drawLine(
                color = Color(0xFF7B808E),
                start = Offset(leverX, h * 0.855f),
                end = Offset(leverX, h * 0.945f),
                strokeWidth = w * 0.015f,
                cap = StrokeCap.Round
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFD5D9E2), Color(0xFF838998)),
                    center = Offset(leverX - w * 0.005f, h * 0.848f),
                    radius = w * 0.028f
                ),
                radius = w * 0.024f,
                center = Offset(leverX, h * 0.852f)
            )
            // Tiny glowing motor indicator LED
            drawCircle(
                color = if (isPlaying) Color(0xFF34D399) else Color(0xFFF59E0B),
                radius = w * 0.009f,
                center = Offset(w * 0.125f, h * 0.925f)
            )

            // Right-edge pitch fader track + metallic slider cap
            val faderX = w * 0.946f
            drawLine(
                color = Color(0xFF14161B),
                start = Offset(faderX, h * 0.61f),
                end = Offset(faderX, h * 0.81f),
                strokeWidth = w * 0.014f,
                cap = StrokeCap.Round
            )
            val sliderY = h * (0.71f - if (isPlaying) 0.025f else 0f)
            drawRoundRect(
                color = Color(0xFFC4C9D4),
                topLeft = Offset(faderX - w * 0.016f, sliderY - h * 0.012f),
                size = Size(w * 0.032f, h * 0.024f),
                cornerRadius = CornerRadius(3f, 3f)
            )

            // Bottom-right twin aluminum rotary knobs (33 / 45 RPM)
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
                        colors = listOf(Color(0xFFD9DDE6), Color(0xFF888E9C)),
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
                    colors = listOf(Color(0xFF6B707D), Color(0xFF262932), Color(0xFF545966)),
                    start = Offset(cx - platterRadius, cy - platterRadius),
                    end = Offset(cx + platterRadius, cy + platterRadius)
                ),
                radius = platterRadius,
                center = Offset(cx, cy)
            )

            // Strobe dots around platter rim (spin with the platter!)
            rotate(degrees = spinDeg, pivot = Offset(cx, cy)) {
                val dotCount = 36
                val dotRingR = platterRadius - w * 0.009f
                for (i in 0 until dotCount) {
                    val rad = (i * (360.0 / dotCount)) * PI / 180.0
                    val dx = cx + (dotRingR * cos(rad)).toFloat()
                    val dy = cy + (dotRingR * sin(rad)).toFloat()
                    drawCircle(
                        color = Color.White.copy(alpha = 0.28f),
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

            // World-space anisotropic specular sheen wedges (realistic glossy vinyl light reflection)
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

            // Subtle vinyl outer rim bevel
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
                .border(1.5.dp, Color.White.copy(alpha = 0.22f), CircleShape)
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

            // Dead-center metallic turntable spindle pin
            drawCircle(
                color = Color(0xFF14151A),
                radius = w * 0.032f,
                center = Offset(cx, cy)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFF3F4F6), Color(0xFF8C92A0)),
                    center = Offset(cx - w * 0.005f, cy - w * 0.005f),
                    radius = w * 0.025f
                ),
                radius = w * 0.020f,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = Color(0xFF101116),
                radius = w * 0.007f,
                center = Offset(cx, cy)
            )

            // Top-right anodized black tonearm base plate
            val plateLeft = w * 0.805f
            val plateW = w * 0.195f
            val plateH = h * 0.255f
            drawRoundRect(
                color = Color(0xFF0E1014),
                topLeft = Offset(plateLeft, 0f),
                size = Size(plateW, plateH),
                cornerRadius = CornerRadius(8f, 8f)
            )

            val pivot = Offset(w * 0.885f, h * 0.145f)

            // Tonearm rest cradle post (where arm sits when paused)
            val restX = w * 0.916f
            val restY = h * 0.485f
            drawCircle(
                color = Color(0xFF181A20),
                radius = w * 0.018f,
                center = Offset(restX, restY)
            )
            drawCircle(
                color = Color(0xFF6B7080),
                radius = w * 0.011f,
                center = Offset(restX, restY)
            )

            // Pivoting metallic tonearm assembly
            rotate(degrees = armAngle, pivot = pivot) {
                val armLen = h * 0.505f
                val armEnd = Offset(pivot.x, pivot.y + armLen)

                // Soft 3D cast shadow underneath the tonearm
                drawLine(
                    color = Color.Black.copy(alpha = 0.42f),
                    start = Offset(pivot.x - w * 0.012f, pivot.y + h * 0.015f),
                    end = Offset(armEnd.x - w * 0.014f, armEnd.y + h * 0.018f),
                    strokeWidth = w * 0.024f,
                    cap = StrokeCap.Round
                )

                // Rear balance shaft + cylindrical metallic counterweight behind pivot
                drawLine(
                    color = Color(0xFF9EA4B2),
                    start = Offset(pivot.x, pivot.y - h * 0.105f),
                    end = pivot,
                    strokeWidth = w * 0.018f,
                    cap = StrokeCap.Round
                )
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color(0xFF7B8190), Color(0xFFE2E6EF), Color(0xFF8C92A1)),
                        startX = pivot.x - w * 0.032f,
                        endX = pivot.x + w * 0.032f
                    ),
                    topLeft = Offset(pivot.x - w * 0.032f, pivot.y - h * 0.125f),
                    size = Size(w * 0.064f, h * 0.064f),
                    cornerRadius = CornerRadius(6f, 6f)
                )

                // Brushed aluminum main tonearm wand
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color(0xFF9DA3B2), Color(0xFFF1F3F8), Color(0xFF7A808F)),
                        startX = pivot.x - w * 0.012f,
                        endX = pivot.x + w * 0.012f
                    ),
                    start = pivot,
                    end = armEnd,
                    strokeWidth = w * 0.020f,
                    cap = StrokeCap.Round
                )

                // Gimbal bearing collar at the pivot
                drawCircle(
                    color = Color(0xFF2B2F3A),
                    radius = w * 0.044f,
                    center = pivot
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFE5E8F0), Color(0xFF7A808E)),
                        center = Offset(pivot.x - w * 0.01f, pivot.y - w * 0.01f),
                        radius = w * 0.040f
                    ),
                    radius = w * 0.030f,
                    center = pivot
                )
                drawCircle(
                    color = Color(0xFF1F222A),
                    radius = w * 0.011f,
                    center = pivot
                )

                // Angled cartridge headshell + finger lift + stylus tip at the end of the arm
                rotate(degrees = 20f, pivot = armEnd) {
                    // Headshell body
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
                            colors = listOf(Color(0xFFD5DAE4), Color(0xFF7A808F)),
                            start = Offset(armEnd.x - hsW / 2, armEnd.y),
                            end = Offset(armEnd.x + hsW / 2, armEnd.y + hsH)
                        ),
                        topLeft = Offset(armEnd.x - hsW / 2, armEnd.y - hsH * 0.15f),
                        size = Size(hsW, hsH),
                        cornerRadius = CornerRadius(7f, 7f)
                    )
                    // Finger lift wire on headshell side
                    val liftPath = Path().apply {
                        moveTo(armEnd.x + hsW * 0.45f, armEnd.y + hsH * 0.32f)
                        lineTo(armEnd.x + hsW * 0.88f, armEnd.y + hsH * 0.18f)
                    }
                    drawPath(
                        path = liftPath,
                        color = Color(0xFFD9DDE6),
                        style = Stroke(width = w * 0.008f, cap = StrokeCap.Round)
                    )
                    // Stylus needle tip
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
 * Spinning Holographic CD / SACD Disc Visualizer:
 * - Full-face circular album art spinning with smooth inertia
 * - Subtle rainbow polycarbonate iridescence sheen
 * - Authentic clear inner clamping ring & chrome center spindle hole
 */
@Composable
fun SpinningCdDiscPlayer(
    artwork: ArtworkSpec,
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    val spinDeg = rememberInertiaSpinAngle(isPlaying = isPlaying, targetDegPerSec = 52f)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .shadow(28.dp, CircleShape, spotColor = Color.Black.copy(alpha = 0.72f))
            .clip(CircleShape)
            .background(Color(0xFF14161D))
            .border(1.5.dp, Color.White.copy(alpha = 0.25f), CircleShape)
    ) {
        // Spinning printed CD face
        AudraArtwork(
            spec = artwork,
            shape = CircleShape,
            showGlassRim = false,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { rotationZ = spinDeg }
        )

        // Holographic sheen & center polycarbonate hub ring
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            // Subtle holographic specular sweep
            drawCircle(
                brush = Brush.sweepGradient(
                    0.00f to Color.Transparent,
                    0.10f to Color(0x28A7F3D0),
                    0.16f to Color(0x32FFFFFF),
                    0.22f to Color(0x2493C5FD),
                    0.30f to Color.Transparent,
                    0.55f to Color.Transparent,
                    0.64f to Color(0x26F9A8D4),
                    0.70f to Color(0x32FFFFFF),
                    0.76f to Color(0x24FDE68A),
                    0.84f to Color.Transparent,
                    1.00f to Color.Transparent,
                    center = center
                ),
                radius = r,
                center = center
            )

            // Translucent silver clamping hub ring
            drawCircle(
                color = Color(0xCC181A22),
                radius = r * 0.30f,
                center = center
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.38f),
                radius = r * 0.30f,
                center = center,
                style = Stroke(width = 1.6f)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.22f),
                radius = r * 0.22f,
                center = center,
                style = Stroke(width = 1.2f)
            )
            // Center spindle cutout
            drawCircle(
                color = Color(0xFF090A0E),
                radius = r * 0.135f,
                center = center
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.28f),
                radius = r * 0.135f,
                center = center,
                style = Stroke(width = 1.4f)
            )
        }
    }
}
