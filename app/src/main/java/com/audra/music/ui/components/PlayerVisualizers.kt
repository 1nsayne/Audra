package com.audra.music.ui.components

import android.os.SystemClock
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
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.audra.music.data.model.ArtworkSpec
import com.audra.music.data.model.PlayerParticleEffect
import com.audra.music.data.model.TonearmColorStyle
import com.audra.music.data.model.TonearmStyle
import com.audra.music.data.model.VinylDeckFinish
import com.audra.music.player.AudraEngineBridge
import com.audra.music.player.AudraSpectrumAudioProcessor
import com.audra.music.ui.theme.LocalAudraPalette
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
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
    tonearmStyle: TonearmStyle = TonearmStyle.REALISTIC,
    tonearmColor: TonearmColorStyle = TonearmColorStyle.SILVER,
    accentColor: Color = Color(0xFFFF3B6B),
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
    val armLight = tonearmColor.lightMetal ?: lerp(accentColor, Color.White, 0.35f)
    val armDark = tonearmColor.darkMetal ?: lerp(accentColor, Color(0xFF101218), 0.45f)
    val armHousing = tonearmColor.housingColor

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

            if (tonearmStyle != TonearmStyle.NONE) {
                val pivot = Offset(w * 0.885f, h * 0.145f)

                if (tonearmStyle == TonearmStyle.REALISTIC) {
                    // Machined recessed circular gimbal well + Braun/Technics matte housing block
                    drawCircle(
                        color = Color.Black.copy(alpha = 0.42f),
                        radius = w * 0.095f,
                        center = pivot
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF282B33), Color(0xFF12141A)),
                            center = Offset(pivot.x - w * 0.02f, pivot.y - w * 0.02f),
                            radius = w * 0.092f
                        ),
                        radius = w * 0.082f,
                        center = pivot
                    )
                    drawCircle(
                        color = armLight.copy(alpha = 0.28f),
                        radius = w * 0.082f,
                        center = pivot,
                        style = Stroke(width = 1.2f)
                    )
                    // Anti-skate dial beside gimbal
                    val dialCenter = Offset(w * 0.942f, h * 0.258f)
                    drawCircle(color = armHousing, radius = w * 0.024f, center = dialCenter)
                    drawCircle(color = armLight.copy(alpha = 0.55f), radius = w * 0.015f, center = dialCenter, style = Stroke(width = 1.2f))
                } else if (tonearmStyle == TonearmStyle.CLASSIC) {
                    // Classic top-right anodized base plate
                    val plateLeft = w * 0.805f
                    drawRoundRect(
                        color = armHousing,
                        topLeft = Offset(plateLeft, 0f),
                        size = Size(w * 0.195f, h * 0.255f),
                        cornerRadius = CornerRadius(8f, 8f)
                    )
                } else {
                    // Minimal circular pivot stud
                    drawCircle(color = armHousing, radius = w * 0.044f, center = pivot)
                    drawCircle(color = armLight.copy(alpha = 0.32f), radius = w * 0.044f, center = pivot, style = Stroke(width = 1.2f))
                }

                // Tonearm rest cradle post
                if (tonearmStyle != TonearmStyle.MINIMAL) {
                    val restX = w * 0.916f
                    val restY = h * 0.485f
                    drawCircle(color = armHousing, radius = w * 0.018f, center = Offset(restX, restY))
                    drawCircle(color = armDark, radius = w * 0.011f, center = Offset(restX, restY))
                }

                rotate(degrees = armAngle, pivot = pivot) {
                    val armLen = h * 0.505f
                    val armEnd = Offset(pivot.x, pivot.y + armLen)

                    // Soft shadow cast onto vinyl grooves
                    drawLine(
                        color = Color.Black.copy(alpha = if (tonearmStyle == TonearmStyle.MINIMAL) 0.28f else 0.44f),
                        start = Offset(pivot.x - w * 0.012f, pivot.y + h * 0.015f),
                        end = Offset(armEnd.x - w * 0.016f, armEnd.y + h * 0.020f),
                        strokeWidth = if (tonearmStyle == TonearmStyle.MINIMAL) w * 0.014f else w * 0.026f,
                        cap = StrokeCap.Round
                    )

                    when (tonearmStyle) {
                        TonearmStyle.REALISTIC -> {
                            // Rear counterweight balance cylinder with tracking-force dial rings
                            drawLine(
                                color = armDark,
                                start = Offset(pivot.x, pivot.y - h * 0.105f),
                                end = pivot,
                                strokeWidth = w * 0.022f,
                                cap = StrokeCap.Round
                            )
                            drawRoundRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(Color(0xFF101116), armHousing, Color(0xFF2D303A), armHousing),
                                    startX = pivot.x - w * 0.044f,
                                    endX = pivot.x + w * 0.044f
                                ),
                                topLeft = Offset(pivot.x - w * 0.044f, pivot.y - h * 0.115f),
                                size = Size(w * 0.088f, h * 0.068f),
                                cornerRadius = CornerRadius(5f, 5f)
                            )
                            drawLine(
                                color = armLight.copy(alpha = 0.65f),
                                start = Offset(pivot.x - w * 0.040f, pivot.y - h * 0.062f),
                                end = Offset(pivot.x + w * 0.040f, pivot.y - h * 0.062f),
                                strokeWidth = 1.6f
                            )

                            // Square machined matte gimbal block housing (Braun/Technics studio look!)
                            drawRoundRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(Color(0xFF2E313B), armHousing, Color(0xFF0A0B0E)),
                                    start = Offset(pivot.x - w * 0.056f, pivot.y - h * 0.048f),
                                    end = Offset(pivot.x + w * 0.056f, pivot.y + h * 0.048f)
                                ),
                                topLeft = Offset(pivot.x - w * 0.056f, pivot.y - h * 0.048f),
                                size = Size(w * 0.112f, h * 0.096f),
                                cornerRadius = CornerRadius(7f, 7f)
                            )
                            // Brushed tubular arm wand with center specular ridge
                            drawLine(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(armDark, armLight, Color.White.copy(alpha = 0.85f), armDark),
                                    startX = pivot.x - w * 0.015f,
                                    endX = pivot.x + w * 0.015f
                                ),
                                start = Offset(pivot.x, pivot.y + h * 0.042f),
                                end = armEnd,
                                strokeWidth = w * 0.025f,
                                cap = StrokeCap.Butt
                            )
                            // Gimbal top hex screw & horizontal bridge pin
                            drawCircle(color = armLight, radius = w * 0.018f, center = pivot)
                            drawCircle(color = armHousing, radius = w * 0.008f, center = pivot)

                            // Angled matte headshell cartridge + curved finger lift + stylus tip
                            rotate(degrees = 19f, pivot = armEnd) {
                                val hsW = w * 0.066f
                                val hsH = h * 0.118f
                                drawRoundRect(
                                    color = Color.Black.copy(alpha = 0.48f),
                                    topLeft = Offset(armEnd.x - hsW / 2 - 2f, armEnd.y - hsH * 0.12f + 4f),
                                    size = Size(hsW, hsH),
                                    cornerRadius = CornerRadius(6f, 6f)
                                )
                                drawRoundRect(
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(Color(0xFF2A2D36), armHousing, Color(0xFF0D0E12)),
                                        startX = armEnd.x - hsW / 2,
                                        endX = armEnd.x + hsW / 2
                                    ),
                                    topLeft = Offset(armEnd.x - hsW / 2, armEnd.y - hsH * 0.12f),
                                    size = Size(hsW, hsH),
                                    cornerRadius = CornerRadius(6f, 6f)
                                )
                                // Metallic bayonet collar where wand locks into headshell
                                drawRoundRect(
                                    color = armLight,
                                    topLeft = Offset(armEnd.x - hsW * 0.36f, armEnd.y - hsH * 0.18f),
                                    size = Size(hsW * 0.72f, hsH * 0.16f),
                                    cornerRadius = CornerRadius(3f, 3f)
                                )
                                // Finger lift lever
                                val liftPath = Path().apply {
                                    moveTo(armEnd.x + hsW * 0.45f, armEnd.y + hsH * 0.34f)
                                    lineTo(armEnd.x + hsW * 0.94f, armEnd.y + hsH * 0.18f)
                                }
                                drawPath(
                                    path = liftPath,
                                    color = armLight,
                                    style = Stroke(width = w * 0.009f, cap = StrokeCap.Round)
                                )
                                // Cartridge stylus needle
                                drawLine(
                                    color = armLight,
                                    start = Offset(armEnd.x, armEnd.y + hsH * 0.85f),
                                    end = Offset(armEnd.x, armEnd.y + hsH * 1.12f),
                                    strokeWidth = w * 0.011f,
                                    cap = StrokeCap.Round
                                )
                            }
                        }

                        TonearmStyle.CLASSIC -> {
                            // Rear balance shaft + cylindrical counterweight
                            drawLine(
                                color = armLight.copy(alpha = 0.85f),
                                start = Offset(pivot.x, pivot.y - h * 0.105f),
                                end = pivot,
                                strokeWidth = w * 0.018f,
                                cap = StrokeCap.Round
                            )
                            drawRoundRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(armDark, armLight, armDark),
                                    startX = pivot.x - w * 0.032f,
                                    endX = pivot.x + w * 0.032f
                                ),
                                topLeft = Offset(pivot.x - w * 0.032f, pivot.y - h * 0.125f),
                                size = Size(w * 0.064f, h * 0.064f),
                                cornerRadius = CornerRadius(6f, 6f)
                            )
                            drawLine(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(armDark, armLight, armDark),
                                    startX = pivot.x - w * 0.012f,
                                    endX = pivot.x + w * 0.012f
                                ),
                                start = pivot,
                                end = armEnd,
                                strokeWidth = w * 0.020f,
                                cap = StrokeCap.Round
                            )
                            drawCircle(color = armHousing, radius = w * 0.044f, center = pivot)
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(armLight, armDark),
                                    center = Offset(pivot.x - w * 0.01f, pivot.y - w * 0.01f),
                                    radius = w * 0.040f
                                ),
                                radius = w * 0.030f,
                                center = pivot
                            )
                            drawCircle(color = armHousing, radius = w * 0.011f, center = pivot)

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
                                        colors = listOf(armLight, armDark),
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
                                    color = armLight,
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

                        TonearmStyle.MINIMAL -> {
                            // Ultra-sleek precision hairline tonearm
                            drawLine(
                                color = armLight,
                                start = Offset(pivot.x, pivot.y - h * 0.045f),
                                end = armEnd,
                                strokeWidth = w * 0.012f,
                                cap = StrokeCap.Round
                            )
                            drawCircle(color = armLight, radius = w * 0.022f, center = pivot)
                            drawCircle(color = armHousing, radius = w * 0.009f, center = pivot)
                            rotate(degrees = 14f, pivot = armEnd) {
                                val hsW = w * 0.036f
                                val hsH = h * 0.078f
                                drawRoundRect(
                                    color = armHousing,
                                    topLeft = Offset(armEnd.x - hsW / 2, armEnd.y - hsH * 0.15f),
                                    size = Size(hsW, hsH),
                                    cornerRadius = CornerRadius(5f, 5f)
                                )
                                drawCircle(
                                    color = armLight,
                                    radius = w * 0.011f,
                                    center = Offset(armEnd.x, armEnd.y + hsH * 0.72f)
                                )
                            }
                        }

                        TonearmStyle.NONE -> Unit
                    }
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
    tonearmStyle: TonearmStyle = TonearmStyle.CLASSIC,
    tonearmColor: TonearmColorStyle = TonearmColorStyle.GOLD,
    accentColor: Color = Color(0xFFFF3B6B),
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

                // Layer 3: Customizable Tonearm (Realistic / Classic / Minimal / Hidden) with color finish
                if (tonearmStyle != TonearmStyle.NONE) {
                    val pivot = Offset(cx + discR * 0.86f, h * 0.135f)
                    val armLen = discR * 1.24f
                    val pivotBaseR = discR * 0.138f
                    val armLight = tonearmColor.lightMetal ?: lerp(accentColor, Color.White, 0.32f)
                    val armMid = lerp(armLight, tonearmColor.darkMetal ?: accentColor, 0.38f)
                    val armDark = tonearmColor.darkMetal ?: lerp(accentColor, Color(0xFF101218), 0.48f)
                    val armHousing = tonearmColor.housingColor

                    // Soft shadow beneath pivot housing
                    drawCircle(
                        color = Color.Black.copy(alpha = 0.42f),
                        radius = pivotBaseR * 1.12f,
                        center = Offset(pivot.x + 2.dp.toPx(), pivot.y + 4.dp.toPx())
                    )
                    if (tonearmStyle == TonearmStyle.REALISTIC) {
                        drawRoundRect(
                            brush = Brush.linearGradient(
                                colors = listOf(Color(0xFF2D3038), armHousing, Color(0xFF0A0B0E)),
                                start = Offset(pivot.x - pivotBaseR, pivot.y - pivotBaseR),
                                end = Offset(pivot.x + pivotBaseR, pivot.y + pivotBaseR)
                            ),
                            topLeft = Offset(pivot.x - pivotBaseR * 0.95f, pivot.y - pivotBaseR * 0.95f),
                            size = Size(pivotBaseR * 1.9f, pivotBaseR * 1.9f),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )
                    } else {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFF2B2D33), armHousing),
                                center = Offset(pivot.x - pivotBaseR * 0.25f, pivot.y - pivotBaseR * 0.25f),
                                radius = pivotBaseR * 1.2f
                            ),
                            radius = if (tonearmStyle == TonearmStyle.MINIMAL) pivotBaseR * 0.72f else pivotBaseR,
                            center = pivot
                        )
                    }

                    rotate(degrees = armAngle, pivot = pivot) {
                        val armEnd = Offset(pivot.x, pivot.y + armLen)
                        val tailEnd = Offset(pivot.x, pivot.y - discR * 0.24f)

                        drawLine(
                            color = Color.Black.copy(alpha = 0.30f),
                            start = Offset(pivot.x - 3.dp.toPx(), pivot.y + 5.dp.toPx()),
                            end = Offset(armEnd.x - 4.dp.toPx(), armEnd.y + 6.dp.toPx()),
                            strokeWidth = if (tonearmStyle == TonearmStyle.MINIMAL) discR * 0.036f else discR * 0.068f,
                            cap = StrokeCap.Round
                        )

                        if (tonearmStyle != TonearmStyle.MINIMAL) {
                            drawLine(
                                color = armHousing,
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
                        }

                        drawLine(
                            brush = Brush.horizontalGradient(
                                colors = listOf(armDark, armLight, armMid),
                                startX = pivot.x - discR * 0.04f,
                                endX = pivot.x + discR * 0.04f
                            ),
                            start = pivot,
                            end = armEnd,
                            strokeWidth = if (tonearmStyle == TonearmStyle.MINIMAL) discR * 0.034f else discR * 0.058f,
                            cap = StrokeCap.Round
                        )

                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(armLight, armMid, armDark),
                                center = Offset(pivot.x - pivotBaseR * 0.15f, pivot.y - pivotBaseR * 0.15f),
                                radius = pivotBaseR * 0.55f
                            ),
                            radius = if (tonearmStyle == TonearmStyle.MINIMAL) pivotBaseR * 0.34f else pivotBaseR * 0.44f,
                            center = pivot
                        )

                        rotate(degrees = if (tonearmStyle == TonearmStyle.REALISTIC) 14f else 6f, pivot = armEnd) {
                            val hsW = if (tonearmStyle == TonearmStyle.MINIMAL) discR * 0.075f else discR * 0.105f
                            val hsH = if (tonearmStyle == TonearmStyle.MINIMAL) discR * 0.145f else discR * 0.195f
                            drawRoundRect(
                                color = Color.Black.copy(alpha = 0.38f),
                                topLeft = Offset(armEnd.x - hsW / 2f - 2.dp.toPx(), armEnd.y - hsH * 0.25f + 4.dp.toPx()),
                                size = Size(hsW, hsH),
                                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                            )
                            drawRoundRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(Color(0xFF282A30), armHousing),
                                    startX = armEnd.x - hsW / 2f,
                                    endX = armEnd.x + hsW / 2f
                                ),
                                topLeft = Offset(armEnd.x - hsW / 2f, armEnd.y - hsH * 0.25f),
                                size = Size(hsW, hsH),
                                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                            )
                            drawRoundRect(
                                color = armMid,
                                topLeft = Offset(armEnd.x - hsW * 0.34f, armEnd.y - hsH * 0.28f),
                                size = Size(hsW * 0.68f, hsH * 0.18f),
                                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                            )
                            if (tonearmStyle == TonearmStyle.REALISTIC) {
                                val liftPath = Path().apply {
                                    moveTo(armEnd.x + hsW * 0.45f, armEnd.y + hsH * 0.28f)
                                    lineTo(armEnd.x + hsW * 0.92f, armEnd.y + hsH * 0.14f)
                                }
                                drawPath(
                                    path = liftPath,
                                    color = armLight,
                                    style = Stroke(width = discR * 0.018f, cap = StrokeCap.Round)
                                )
                            }
                            drawLine(
                                color = armLight,
                                start = Offset(armEnd.x, armEnd.y + hsH * 0.72f),
                                end = Offset(armEnd.x, armEnd.y + hsH * 0.92f),
                                strokeWidth = discR * 0.022f,
                                cap = StrokeCap.Round
                            )
                        }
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
 * Real-Time Audio-Reactive Visualizer synced directly to the playing song's PCM/FFT audio stream:
 * - 64 symmetrical precision frequency bars (32 logarithmic FFT bands mirrored left & right:
 *   sub-bass & kick anchored cleanly at bottom, vocals across mids, hi-hats shimmering at top)
 * - Gravity-driven pro-audio peak-hold dots floating above each frequency bar
 * - Fluid continuous inner audio contour ribbon + reactive kick shockwave ring
 * - Subtle beat-reactive scale pulse on the circular album cover
 * - Adapts seamlessly to Light, Dark, and AMOLED themes with zero extra permissions.
 */
@Composable
fun WaveformPulsePlayer(
    artwork: ArtworkSpec,
    isPlaying: Boolean,
    accentColor: Color,
    allowPreviewDemo: Boolean = false,
    modifier: Modifier = Modifier
) {
    val bandCount = AudraSpectrumAudioProcessor.BAND_COUNT
    val isLight = LocalAudraPalette.current.isLight

    // Preallocated buffers for zero-GC 60fps audio-reactive ballistics
    val rawBands = remember { FloatArray(bandCount) }
    val displayBands = remember { FloatArray(bandCount) }
    val peakHolds = remember { FloatArray(bandCount) }
    val peakHoldTimers = remember { FloatArray(bandCount) }

    var frameTick by remember { mutableIntStateOf(0) }
    var bassEnvelope by remember { mutableFloatStateOf(0f) }
    var highEnvelope by remember { mutableFloatStateOf(0f) }
    var kickScale by remember { mutableFloatStateOf(0f) }
    var rippleProgress by remember { mutableFloatStateOf(1f) }
    var rippleAlpha by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isPlaying, allowPreviewDemo) {
        var lastNs = 0L
        var demoTime = 0f

        while (true) {
            var keepRunning = isPlaying
            withFrameNanos { ns ->
                val dt = if (lastNs == 0L) 0.016f else ((ns - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastNs = ns

                var targetBass = 0f
                var targetHigh = 0f
                var targetPunch = 0f

                if (isPlaying) {
                    val nowMs = SystemClock.elapsedRealtime()
                    val live = AudraEngineBridge.readSpectrumAt(nowMs, rawBands)
                    if (live.hasLiveAudio) {
                        targetBass = live.bass
                        targetHigh = live.high
                        targetPunch = live.beatPunch
                    } else if (allowPreviewDemo) {
                        // Gentle realistic preview groove ONLY inside Appearance preview when paused
                        demoTime += dt
                        val beatPhase = (demoTime * 2.05f) % 1f
                        val kickEnv = exp(-beatPhase * 7.5f)
                        val snarePhase = ((demoTime * 2.05f) + 0.5f) % 1f
                        val snareEnv = exp(-snarePhase * 11f) * 0.72f
                        for (b in 0 until bandCount) {
                            val norm = b / (bandCount - 1).toFloat()
                            val bassPart = (1f - norm * 2.2f).coerceIn(0f, 1f) * kickEnv * 0.92f
                            val midPart = (1f - kotlin.math.abs(norm - 0.42f) * 2.6f).coerceIn(0f, 1f) *
                                (0.28f + 0.36f * sin(demoTime * 5.2f + b * 0.45f) * 0.5f + snareEnv * 0.55f)
                            val highPart = ((norm - 0.55f) * 2.2f).coerceIn(0f, 1f) *
                                (0.18f + 0.32f * kotlin.math.abs(sin(demoTime * 8.4f - b * 0.7f)))
                            rawBands[b] = (bassPart + midPart + highPart).coerceIn(0f, 1f)
                        }
                        targetBass = kickEnv * 0.85f
                        targetHigh = 0.35f + snareEnv * 0.35f
                        targetPunch = kickEnv * 0.88f
                    } else {
                        rawBands.fill(0f)
                    }
                } else {
                    rawBands.fill(0f)
                }

                // Fast snappy attack + silky musical decay for every frequency band
                val attackRate = (1f - exp(-dt * 28f)).coerceIn(0.05f, 1f)
                val decayRate = (1f - exp(-dt * 9.5f)).coerceIn(0.02f, 1f)
                var maxActiveEnergy = 0f

                for (b in 0 until bandCount) {
                    val target = rawBands[b]
                    val current = displayBands[b]
                    val next = if (target > current) {
                        current + (target - current) * attackRate
                    } else {
                        current + (target - current) * decayRate
                    }
                    displayBands[b] = if (next < 0.002f) 0f else next
                    if (displayBands[b] > maxActiveEnergy) maxActiveEnergy = displayBands[b]

                    // Pro-audio peak-hold gravity caps
                    if (displayBands[b] >= peakHolds[b]) {
                        peakHolds[b] = displayBands[b]
                        peakHoldTimers[b] = 0.20f
                    } else {
                        if (peakHoldTimers[b] > 0f) {
                            peakHoldTimers[b] -= dt
                        } else {
                            peakHolds[b] = (peakHolds[b] - dt * 0.62f).coerceAtLeast(displayBands[b])
                        }
                    }
                    if (peakHolds[b] > maxActiveEnergy) maxActiveEnergy = peakHolds[b]
                }

                // Bass aura, cover punch & transient shockwave ring
                val envRate = (1f - exp(-dt * 14f)).coerceIn(0.04f, 1f)
                bassEnvelope += (targetBass - bassEnvelope) * envRate
                highEnvelope += (targetHigh - highEnvelope) * envRate

                val punchRate = if (targetPunch > kickScale) {
                    (1f - exp(-dt * 34f)).coerceIn(0.08f, 1f)
                } else {
                    (1f - exp(-dt * 11f)).coerceIn(0.03f, 1f)
                }
                kickScale += (targetPunch - kickScale) * punchRate
                if (kickScale < 0.002f) kickScale = 0f

                if (isPlaying && targetPunch > 0.52f && rippleAlpha < 0.18f) {
                    rippleProgress = 0f
                    rippleAlpha = (0.34f + targetPunch * 0.28f).coerceAtMost(0.62f)
                }
                if (rippleAlpha > 0.004f) {
                    rippleProgress = (rippleProgress + dt * 1.65f).coerceAtMost(1f)
                    rippleAlpha = ((1f - rippleProgress) * (1f - rippleProgress) * 0.55f).coerceAtLeast(0f)
                } else {
                    rippleAlpha = 0f
                }

                if (!isPlaying && maxActiveEnergy <= 0.003f && kickScale <= 0.003f && rippleAlpha <= 0.004f) {
                    keepRunning = false
                } else if (!isPlaying) {
                    keepRunning = true
                }

                frameTick++
            }
            if (!keepRunning) break
        }
    }

    // Harmonized reactive colors adapted for both Dark/AMOLED and Light themes
    val bassTone = if (isLight) {
        lerp(artwork.primaryColor, Color(0xFF141418), 0.35f)
    } else {
        lerp(artwork.primaryColor, accentColor, 0.25f)
    }
    val midTone = if (isLight) {
        lerp(accentColor, Color(0xFF1F1F26), 0.28f)
    } else {
        lerp(accentColor, artwork.accentColor, 0.55f)
    }
    val tipTone = if (isLight) Color(0xFF141418) else Color.White

    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = modifier
    ) {
        val stageMin = minOf(maxWidth, maxHeight)
        val artSize = stageMin * 0.575f

        Canvas(modifier = Modifier.fillMaxSize()) {
            // Read frameTick so Compose invalidates cleanly at 60fps
            @Suppress("UNUSED_VARIABLE")
            val tick = frameTick

            val cx = size.width / 2f
            val cy = size.height / 2f
            val minDim = size.minDimension
            val coverR = minDim * 0.2875f
            val barBaseR = minDim * 0.315f
            val maxBarLen = minDim * 0.162f
            val stubLen = (minDim * 0.011f).coerceIn(2f, 5f)
            val barStroke = (minDim * 0.0105f).coerceIn(2.6f, 5.2f)
            val peakDotR = (barStroke * 0.44f).coerceIn(1.4f, 2.5f)

            // 1. Soft Bass-Reactive Ambient Halo
            val haloAlpha = (if (isLight) 0.14f else 0.30f) * (0.28f + bassEnvelope * 0.72f)
            val haloR = minDim * (0.43f + kickScale * 0.07f)
            if (haloAlpha > 0.01f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            bassTone.copy(alpha = haloAlpha),
                            midTone.copy(alpha = haloAlpha * 0.35f),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = haloR
                    ),
                    radius = haloR,
                    center = Offset(cx, cy)
                )
            }

            // 2. Crisp Beat Shockwave Ring on real kick transients
            if (rippleAlpha > 0.008f) {
                val waveR = coverR + (minDim * 0.20f) * rippleProgress
                drawCircle(
                    color = midTone.copy(alpha = rippleAlpha * (if (isLight) 0.7f else 1f)),
                    radius = waveR,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.4.dp.toPx())
                )
            }

            // 3. Subtle precision baseline guide track around the circular cover
            drawCircle(
                color = if (isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.10f),
                radius = barBaseR - 1.5.dp.toPx(),
                center = Offset(cx, cy),
                style = Stroke(width = 1.dp.toPx())
            )

            // 4. First pass: build & draw fluid liquid-audio contour ribbon behind the bars
            val totalBars = bandCount * 2
            val contourPath = Path()
            val halfStepRad = PI / bandCount

            for (slot in 0 until totalBars) {
                val isRightHalf = slot < bandCount
                val bandIdx = if (isRightHalf) slot else (totalBars - 1 - slot)
                val vCenter = displayBands[bandIdx]
                val vPrev = displayBands[(bandIdx - 1).coerceAtLeast(0)]
                val vNext = displayBands[(bandIdx + 1).coerceAtMost(bandCount - 1)]
                val smoothVal = (vCenter * 0.72f + (vPrev + vNext) * 0.14f).coerceIn(0f, 1f)
                val angleRad = if (isRightHalf) {
                    (PI * 0.5) - (bandIdx + 0.5) * halfStepRad
                } else {
                    (PI * 0.5) + (bandIdx + 0.5) * halfStepRad
                }
                val ribbonR = barBaseR + (stubLen + maxBarLen * smoothVal) * 0.58f
                val rx = cx + ribbonR * cos(angleRad).toFloat()
                val ry = cy + ribbonR * sin(angleRad).toFloat()
                if (slot == 0) contourPath.moveTo(rx, ry) else contourPath.lineTo(rx, ry)
            }
            contourPath.close()
            drawPath(
                path = contourPath,
                color = midTone.copy(alpha = (if (isLight) 0.07f else 0.11f) + bassEnvelope * 0.09f)
            )
            drawPath(
                path = contourPath,
                color = midTone.copy(alpha = (if (isLight) 0.18f else 0.26f) + highEnvelope * 0.22f),
                style = Stroke(width = 1.dp.toPx())
            )

            // 5. Second pass: 64 crisp symmetrical spectrum bars + gravity peak-hold dots on top
            for (slot in 0 until totalBars) {
                val isRightHalf = slot < bandCount
                val bandIdx = if (isRightHalf) slot else (totalBars - 1 - slot)
                val normBand = bandIdx / (bandCount - 1).toFloat()

                val vCenter = displayBands[bandIdx]
                val vPrev = displayBands[(bandIdx - 1).coerceAtLeast(0)]
                val vNext = displayBands[(bandIdx + 1).coerceAtMost(bandCount - 1)]
                val smoothVal = (vCenter * 0.72f + (vPrev + vNext) * 0.14f).coerceIn(0f, 1f)
                val peakVal = peakHolds[bandIdx].coerceIn(0f, 1f)

                val angleRad = if (isRightHalf) {
                    (PI * 0.5) - (bandIdx + 0.5) * halfStepRad
                } else {
                    (PI * 0.5) + (bandIdx + 0.5) * halfStepRad
                }
                val cosA = cos(angleRad).toFloat()
                val sinA = sin(angleRad).toFloat()

                val barLen = stubLen + maxBarLen * smoothVal

                // Dynamic color gradient across frequency spectrum (bass -> vocals -> bright highs)
                val baseBarColor = lerp(bassTone, midTone, normBand)
                val barColor = lerp(baseBarColor, tipTone, (smoothVal * 0.42f + normBand * 0.18f).coerceIn(0f, 0.72f))
                val barAlpha = (if (isLight) 0.44f else 0.36f) + smoothVal * (if (isLight) 0.56f else 0.64f)

                val sx = cx + barBaseR * cosA
                val sy = cy + barBaseR * sinA
                val ex = cx + (barBaseR + barLen) * cosA
                val ey = cy + (barBaseR + barLen) * sinA

                drawLine(
                    color = barColor.copy(alpha = barAlpha),
                    start = Offset(sx, sy),
                    end = Offset(ex, ey),
                    strokeWidth = barStroke,
                    cap = StrokeCap.Round
                )

                // Floating pro-audio peak-hold dot above active bands
                if (peakVal > 0.08f) {
                    val peakR = barBaseR + stubLen + maxBarLen * peakVal + 4.dp.toPx()
                    val px = cx + peakR * cosA
                    val py = cy + peakR * sinA
                    drawCircle(
                        color = tipTone.copy(alpha = (0.38f + peakVal * 0.58f).coerceIn(0f, 0.96f)),
                        radius = peakDotR,
                        center = Offset(px, py)
                    )
                }
            }
        }

        // Beat-Reactive Circular Album Cover Centerpiece
        val reactiveScale = 1f + kickScale * 0.052f
        val rimColor = if (isLight) {
            Color.Black.copy(alpha = 0.10f + bassEnvelope * 0.14f)
        } else {
            Color.White.copy(alpha = 0.22f + bassEnvelope * 0.36f)
        }
        AudraArtwork(
            spec = artwork,
            shape = CircleShape,
            modifier = Modifier
                .size(artSize)
                .graphicsLayer {
                    scaleX = reactiveScale
                    scaleY = reactiveScale
                }
                .shadow(
                    elevation = if (isLight) 16.dp else 26.dp,
                    shape = CircleShape,
                    spotColor = if (isLight) Color.Black.copy(alpha = 0.22f) else bassTone.copy(alpha = 0.65f)
                )
                .border(1.5.dp, rimColor, CircleShape)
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

/**
 * Studio SoundCloud-Style Interactive Audio Waveform Seek Bar:
 * 52 vertical rounded bars forming a musical silhouette unique to each track;
 * played bars glow in [activeColor], unplayed bars sit cleanly in [inactiveColor].
 */
@Composable
fun WaveformAudioScrubber(
    progress: Float,
    isPlaying: Boolean,
    trackSeed: String,
    activeColor: Color = Color.White,
    inactiveColor: Color = Color.White.copy(alpha = 0.24f),
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val barCount = 52
    val barHeights = remember(trackSeed) {
        val seedBase = trackSeed.hashCode()
        FloatArray(barCount) { idx ->
            val h = abs(sin((idx * 12.9898 + seedBase * 0.017) * 1.7) * 43758.5453)
            val frac = (h - h.toLong()).toFloat()
            val edgeEnvelope = sin(((idx + 1).toFloat() / (barCount + 1).toFloat()) * PI).toFloat()
                .coerceIn(0.28f, 1f)
            val musicalWave = 0.45f + 0.55f * abs(sin(idx * 0.42f + (seedBase % 17))).toFloat()
            ((0.18f + frac * 0.82f) * (0.55f + 0.45f * musicalWave) * edgeEnvelope).coerceIn(0.14f, 1f)
        }
    }

    var pulsePhase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        var lastNs = 0L
        while (true) {
            withFrameNanos { ns ->
                if (lastNs != 0L) {
                    val dt = ((ns - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    pulsePhase = (pulsePhase + dt * 6.5f) % (2f * PI.toFloat())
                }
                lastNs = ns
            }
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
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
            val h = size.height
            val cy = h / 2f
            val pad = 4.dp.toPx()
            val usableW = (w - pad * 2f).coerceAtLeast(1f)
            val step = usableW / barCount
            val barW = (step * 0.56f).coerceIn(2.dp.toPx(), 4.dp.toPx())
            val clamped = progress.coerceIn(0f, 1f)
            val playheadIdx = (clamped * barCount).toInt().coerceIn(0, barCount - 1)

            for (i in 0 until barCount) {
                val x = pad + (i + 0.5f) * step
                val played = i <= playheadIdx && clamped > 0.002f
                val isNearHead = isPlaying && abs(i - playheadIdx) <= 2
                val liveBoost = if (isNearHead) {
                    1f + 0.16f * sin(pulsePhase + i * 0.9f)
                } else 1f
                val halfH = ((h * 0.44f) * barHeights[i] * liveBoost).coerceIn(3.dp.toPx(), h * 0.46f)
                drawLine(
                    color = if (played) activeColor else inactiveColor,
                    start = Offset(x, cy - halfH),
                    end = Offset(x, cy + halfH),
                    strokeWidth = barW,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

/**
 * Editorial Accent Ring-Dot Seek Bar (clean thin line + hollow jewel ring thumb).
 */
@Composable
fun RingDotAudioScrubber(
    progress: Float,
    activeColor: Color = Color.White,
    inactiveColor: Color = Color.White.copy(alpha = 0.22f),
    thumbCenterColor: Color = Color(0xFF0E0E12),
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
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
            val pad = 10.dp.toPx()
            val trackW = (w - pad * 2f).coerceAtLeast(1f)
            val thumbX = pad + trackW * progress.coerceIn(0f, 1f)
            val strokePx = 3.dp.toPx()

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
            val ringR = 7.5.dp.toPx()
            drawCircle(
                color = thumbCenterColor,
                radius = ringR,
                center = Offset(thumbX, cy)
            )
            drawCircle(
                color = activeColor,
                radius = ringR,
                center = Offset(thumbX, cy),
                style = Stroke(width = 2.6.dp.toPx())
            )
        }
    }
}

/**
 * Circular Spinning Vinyl / Disc Artwork (Editorial Minimalist Disc with organic wave accent
 * & smooth inertia spin when playing).
 */
@Composable
fun CircularVinylArtworkPlayer(
    artwork: ArtworkSpec,
    isPlaying: Boolean,
    rotatingEnabled: Boolean = true,
    accentColor: Color = Color.White,
    modifier: Modifier = Modifier
) {
    val spinDeg = rememberInertiaSpinAngle(
        isPlaying = isPlaying && rotatingEnabled,
        targetDegPerSec = 28f
    )
    val isLight = LocalAudraPalette.current.isLight
    var wavePhase by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        var lastNs = 0L
        while (true) {
            withFrameNanos { ns ->
                if (lastNs != 0L) {
                    val dt = ((ns - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    wavePhase = (wavePhase + dt * 2.8f) % (2f * PI.toFloat())
                }
                lastNs = ns
            }
        }
    }

    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = modifier
    ) {
        val discSize = minOf(maxWidth, maxHeight) * 0.88f

        // Subtle organic soundwave contour flowing horizontally behind the circular vinyl
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cy = h * 0.50f
            val waveColor = if (isLight) Color.Black.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.34f)
            val path = Path()
            val steps = 64
            for (i in 0..steps) {
                val frac = i / steps.toFloat()
                val x = frac * w
                // Amplitude peaks gracefully outside the disc rim
                val distFromCenter = abs(frac - 0.5f) * 2f
                val env = (distFromCenter * 1.15f).coerceIn(0.12f, 1f)
                val amp = h * 0.24f * env * (if (isPlaying) 1f else 0.35f)
                val y = cy + sin(frac * 18f + wavePhase) * cos(frac * 7f - wavePhase * 0.6f) * amp
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = waveColor,
                style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        // Translucent frosted vinyl outer rim + spinning circular album artwork + crisp center hole
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(discSize)
                .shadow(
                    elevation = if (isPlaying) 28.dp else 14.dp,
                    shape = CircleShape,
                    spotColor = accentColor.copy(alpha = 0.55f)
                )
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isLight) 0.35f else 0.18f),
                            Color.White.copy(alpha = if (isLight) 0.14f else 0.08f)
                        )
                    )
                )
                .border(
                    width = 1.5.dp,
                    color = if (isLight) Color.Black.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.26f),
                    shape = CircleShape
                )
        ) {
            AudraArtwork(
                spec = artwork,
                shape = CircleShape,
                showGlassRim = false,
                modifier = Modifier
                    .fillMaxSize(0.92f)
                    .graphicsLayer { rotationZ = spinDeg }
            )
            // Center translucent vinyl spindle ring
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val r = size.minDimension * 0.075f
                drawCircle(
                    color = if (isLight) Color(0xFFF4F4F6) else Color(0xFF0C0D11),
                    radius = r,
                    center = c
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.45f),
                    radius = r * 1.18f,
                    center = c,
                    style = Stroke(width = 1.2.dp.toPx())
                )
            }
        }
    }
}

/**
 * Lightweight 60fps Ambient Particle Overlay for Now Playing (Sparkles, Embers, Cosmic, Petals).
 * Gently reacts to audio bass energy while playing and coasts smoothly when paused.
 */
@Composable
fun NowPlayingParticleOverlay(
    effect: PlayerParticleEffect,
    isPlaying: Boolean,
    accentColor: Color,
    secondaryColor: Color,
    modifier: Modifier = Modifier
) {
    if (effect == PlayerParticleEffect.NONE) return

    val count = 28
    val seeds = remember(effect) {
        FloatArray(count * 4) { idx ->
            val v = abs(sin((idx + 1) * 78.233 + effect.ordinal * 19.7) * 43758.5453)
            (v - v.toLong()).toFloat()
        }
    }
    var elapsed by remember { mutableFloatStateOf(0f) }
    var audioEnergy by remember { mutableFloatStateOf(0f) }
    val spectrumBuf = remember { FloatArray(AudraSpectrumAudioProcessor.BAND_COUNT) }

    LaunchedEffect(effect, isPlaying) {
        var lastNs = 0L
        while (true) {
            withFrameNanos { ns ->
                if (lastNs != 0L) {
                    val dt = ((ns - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    val speedMul = if (isPlaying) 1f + audioEnergy * 0.65f else 0.28f
                    elapsed = (elapsed + dt * speedMul) % 600f
                    if (isPlaying) {
                        val live = AudraEngineBridge.readSpectrumAt(SystemClock.elapsedRealtime(), spectrumBuf)
                        val target = if (live.hasLiveAudio) live.bass else 0.25f
                        audioEnergy += (target - audioEnergy) * (dt * 8f).coerceAtMost(1f)
                    } else {
                        audioEnergy *= 0.92f
                    }
                }
                lastNs = ns
            }
        }
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val t = elapsed
        for (i in 0 until count) {
            val sx = seeds[i * 4]
            val sy = seeds[i * 4 + 1]
            val sizeSeed = seeds[i * 4 + 2]
            val phaseSeed = seeds[i * 4 + 3]

            when (effect) {
                PlayerParticleEffect.EMBERS -> {
                    val yFrac = (1f - ((sy + t * (0.08f + sizeSeed * 0.11f)) % 1f))
                    val xFrac = (sx + sin(t * (1.2f + phaseSeed) + i) * 0.06f).coerceIn(0f, 1f)
                    val r = (2.5f + sizeSeed * 4.5f).dp.toPx() * (1f + audioEnergy * 0.35f)
                    val alpha = (sin(yFrac * PI).toFloat() * (0.45f + 0.45f * sin(t * 4f + i))).coerceIn(0f, 0.92f)
                    val col = if (i % 3 == 0) Color(0xFFFFD166) else if (i % 2 == 0) Color(0xFFFF6B35) else Color(0xFFFF2A54)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(col.copy(alpha = alpha), Color.Transparent),
                            center = Offset(xFrac * w, yFrac * h),
                            radius = r * 2.4f
                        ),
                        radius = r * 2.4f,
                        center = Offset(xFrac * w, yFrac * h)
                    )
                    drawCircle(color = Color.White.copy(alpha = alpha * 0.7f), radius = r * 0.45f, center = Offset(xFrac * w, yFrac * h))
                }

                PlayerParticleEffect.COSMIC -> {
                    val angle = phaseSeed * 2f * PI.toFloat() + t * (0.08f + sizeSeed * 0.10f)
                    val orbitR = (0.18f + sx * 0.42f) * minOf(w, h)
                    val px = w * 0.5f + cos(angle) * orbitR
                    val py = h * 0.42f + sin(angle) * orbitR * 0.85f
                    val twinkle = (0.30f + 0.70f * abs(sin(t * (1.8f + phaseSeed * 2.5f) + i))).coerceIn(0f, 1f)
                    val r = (1.6f + sizeSeed * 3.0f).dp.toPx() * (0.85f + twinkle * 0.35f + audioEnergy * 0.25f)
                    val col = if (i % 3 == 0) Color(0xFF7DD3FC) else if (i % 3 == 1) Color(0xFFC4B5FD) else Color.White
                    drawCircle(color = col.copy(alpha = twinkle * 0.85f), radius = r, center = Offset(px, py))
                    if (sizeSeed > 0.65f) {
                        val arm = r * 2.8f
                        drawLine(col.copy(alpha = twinkle * 0.45f), Offset(px - arm, py), Offset(px + arm, py), strokeWidth = 1.2f)
                        drawLine(col.copy(alpha = twinkle * 0.45f), Offset(px, py - arm), Offset(px, py + arm), strokeWidth = 1.2f)
                    }
                }

                PlayerParticleEffect.SPARKLES -> {
                    val yFrac = (sy - t * (0.03f + sizeSeed * 0.04f) + 100f) % 1f
                    val xFrac = (sx + sin(t * 0.9f + phaseSeed * 6f) * 0.04f).coerceIn(0f, 1f)
                    val shimmer = (0.25f + 0.75f * abs(sin(t * 2.4f + i * 1.3f))).coerceIn(0f, 1f)
                    val r = (2f + sizeSeed * 3.8f).dp.toPx() * (1f + audioEnergy * 0.3f)
                    val col = if (i % 2 == 0) accentColor else lerp(secondaryColor, Color.White, 0.5f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(col.copy(alpha = shimmer * 0.75f), Color.Transparent),
                            center = Offset(xFrac * w, yFrac * h),
                            radius = r * 2.5f
                        ),
                        radius = r * 2.5f,
                        center = Offset(xFrac * w, yFrac * h)
                    )
                    drawCircle(color = Color.White.copy(alpha = shimmer * 0.85f), radius = r * 0.4f, center = Offset(xFrac * w, yFrac * h))
                }

                PlayerParticleEffect.PETALS -> {
                    val yFrac = ((sy + t * (0.045f + sizeSeed * 0.055f)) % 1f)
                    val xFrac = (sx + sin(t * 1.1f + i) * 0.08f).coerceIn(0f, 1f)
                    val px = xFrac * w
                    val py = yFrac * h
                    val wing = (4.5f + sizeSeed * 6.5f).dp.toPx()
                    val flap = 0.55f + 0.45f * abs(sin(t * (3.2f + phaseSeed * 2f) + i))
                    val alpha = (sin(yFrac * PI).toFloat() * 0.72f).coerceIn(0f, 0.78f)
                    val col = if (i % 2 == 0) Color(0xFFE0F2FE) else lerp(accentColor, Color.White, 0.62f)
                    rotate(degrees = sin(t + i) * 28f, pivot = Offset(px, py)) {
                        drawOval(
                            color = col.copy(alpha = alpha),
                            topLeft = Offset(px - wing * flap, py - wing * 0.55f),
                            size = Size(wing * flap, wing * 1.1f)
                        )
                        drawOval(
                            color = col.copy(alpha = alpha * 0.88f),
                            topLeft = Offset(px, py - wing * 0.55f),
                            size = Size(wing * flap, wing * 1.1f)
                        )
                    }
                }

                PlayerParticleEffect.NONE -> Unit
            }
        }
    }
}

/**
 * Live Music-Reactive Ambient Background Canvas:
 * Drives soft breathing color nebulae in sync with real-time PCM/FFT bass & high energy.
 */
@Composable
fun MusicReactiveBackdropCanvas(
    primaryColor: Color,
    secondaryColor: Color,
    baseColor: Color,
    isPlaying: Boolean,
    isLight: Boolean,
    modifier: Modifier = Modifier
) {
    var phase by remember { mutableFloatStateOf(0f) }
    var bass by remember { mutableFloatStateOf(0.25f) }
    var highs by remember { mutableFloatStateOf(0.20f) }
    val buf = remember { FloatArray(AudraSpectrumAudioProcessor.BAND_COUNT) }

    LaunchedEffect(isPlaying) {
        var lastNs = 0L
        while (true) {
            withFrameNanos { ns ->
                if (lastNs != 0L) {
                    val dt = ((ns - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    phase = (phase + dt * (if (isPlaying) 0.9f else 0.25f)) % (2f * PI.toFloat())
                    val targetBass: Float
                    val targetHigh: Float
                    if (isPlaying) {
                        val live = AudraEngineBridge.readSpectrumAt(SystemClock.elapsedRealtime(), buf)
                        if (live.hasLiveAudio) {
                            targetBass = live.bass
                            targetHigh = live.high
                        } else {
                            targetBass = 0.32f + 0.22f * abs(sin(phase * 2.2f))
                            targetHigh = 0.25f + 0.18f * abs(cos(phase * 3.1f))
                        }
                    } else {
                        targetBass = 0.12f
                        targetHigh = 0.10f
                    }
                    val rate = (dt * 9f).coerceAtMost(1f)
                    bass += (targetBass - bass) * rate
                    highs += (targetHigh - highs) * rate
                }
                lastNs = ns
            }
        }
    }

    Canvas(modifier = modifier.background(baseColor)) {
        val w = size.width
        val h = size.height
        val alphaScale = if (isLight) 0.28f else 0.62f

        val c1 = Offset(
            w * (0.30f + 0.14f * cos(phase)),
            h * (0.24f + 0.08f * sin(phase * 1.2f))
        )
        val r1 = maxOf(w, h) * (0.58f + bass * 0.22f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(primaryColor.copy(alpha = (0.35f + bass * 0.45f) * alphaScale), Color.Transparent),
                center = c1,
                radius = r1
            ),
            radius = r1,
            center = c1
        )

        val c2 = Offset(
            w * (0.72f + 0.12f * sin(phase * 0.8f)),
            h * (0.48f + 0.10f * cos(phase))
        )
        val r2 = maxOf(w, h) * (0.52f + highs * 0.20f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(secondaryColor.copy(alpha = (0.32f + highs * 0.40f) * alphaScale), Color.Transparent),
                center = c2,
                radius = r2
            ),
            radius = r2,
            center = c2
        )
    }
}
