package com.audra.music.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.audra.music.data.model.ArtworkSpec
import com.audra.music.data.model.ArtworkStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renders gallery-grade procedural artwork based on [ArtworkSpec] when no external
 * album art Uri is attached. In Phase 2, Coil AsyncImage wraps this as fallback/placeholder.
 */
@Composable
fun AudraArtwork(
    spec: ArtworkSpec,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp,
    shape: Shape = RoundedCornerShape(cornerRadius),
    showGlassRim: Boolean = true
) {
    Box(
        modifier = modifier
            .clip(shape)
            .then(
                if (showGlassRim) {
                    Modifier.border(
                        width = 0.75.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.28f),
                                Color.White.copy(alpha = 0.05f),
                                spec.accentColor.copy(alpha = 0.22f)
                            )
                        ),
                        shape = shape
                    )
                } else Modifier
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val minDim = minOf(w, h)

            // Rich diagonal base gradient
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        spec.secondaryColor,
                        spec.primaryColor.copy(alpha = 0.85f),
                        Color(0xFF0A0C14)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(w, h)
                )
            )

            // Ambient radial glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        spec.accentColor.copy(alpha = 0.55f),
                        spec.primaryColor.copy(alpha = 0.22f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.28f, h * 0.26f),
                    radius = minDim * 0.78f
                ),
                radius = minDim * 0.78f,
                center = Offset(w * 0.28f, h * 0.26f)
            )

            when (spec.style) {
                ArtworkStyle.ORBITAL_RINGS -> {
                    val center = Offset(w * 0.54f, h * 0.54f)
                    for (i in 1..5) {
                        val r = minDim * (0.14f + i * 0.095f)
                        drawCircle(
                            color = Color.White.copy(alpha = 0.08f + (5 - i) * 0.04f),
                            radius = r,
                            center = center,
                            style = Stroke(width = (minDim * 0.008f).coerceAtLeast(1.2f))
                        )
                    }
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(spec.accentColor, spec.primaryColor),
                            center = center,
                            radius = minDim * 0.17f
                        ),
                        radius = minDim * 0.15f,
                        center = center
                    )
                }

                ArtworkStyle.PRISM_WAVE -> {
                    for (layer in 0..3) {
                        val path = Path()
                        val yBase = h * (0.36f + layer * 0.14f)
                        path.moveTo(0f, yBase)
                        val steps = 28
                        for (s in 0..steps) {
                            val t = s.toFloat() / steps
                            val x = t * w
                            val y = yBase + sin((t * 2.2f + layer * 0.55f) * PI).toFloat() * (minDim * 0.09f)
                            path.lineTo(x, y)
                        }
                        drawPath(
                            path = path,
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.15f),
                                    spec.accentColor.copy(alpha = 0.75f - layer * 0.12f),
                                    Color.White.copy(alpha = 0.2f)
                                )
                            ),
                            style = Stroke(
                                width = (minDim * (0.025f - layer * 0.004f)).coerceAtLeast(1.5f),
                                cap = StrokeCap.Round
                            )
                        )
                    }
                }

                ArtworkStyle.VINYL_GROOVE -> {
                    val center = Offset(w * 0.5f, h * 0.5f)
                    drawCircle(
                        color = Color(0xFF0E0D12).copy(alpha = 0.78f),
                        radius = minDim * 0.42f,
                        center = center
                    )
                    for (g in 1..6) {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.09f),
                            radius = minDim * (0.16f + g * 0.042f),
                            center = center,
                            style = Stroke(width = 1.1f)
                        )
                    }
                    drawCircle(
                        brush = Brush.linearGradient(listOf(spec.accentColor, spec.primaryColor)),
                        radius = minDim * 0.15f,
                        center = center
                    )
                    drawCircle(
                        color = Color(0xFF0D0E14),
                        radius = minDim * 0.035f,
                        center = center
                    )
                }

                ArtworkStyle.AURORA_MESH -> {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(spec.accentColor.copy(alpha = 0.65f), Color.Transparent),
                            center = Offset(w * 0.78f, h * 0.3f),
                            radius = minDim * 0.55f
                        ),
                        radius = minDim * 0.55f,
                        center = Offset(w * 0.78f, h * 0.3f)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(spec.primaryColor.copy(alpha = 0.6f), Color.Transparent),
                            center = Offset(w * 0.25f, h * 0.78f),
                            radius = minDim * 0.6f
                        ),
                        radius = minDim * 0.6f,
                        center = Offset(w * 0.25f, h * 0.78f)
                    )
                    // Soundbar skyline
                    val barCount = 11
                    val barW = w / (barCount * 2.2f)
                    val heights = listOf(0.18f, 0.34f, 0.52f, 0.28f, 0.68f, 0.82f, 0.58f, 0.42f, 0.62f, 0.30f, 0.20f)
                    heights.forEachIndexed { idx, frac ->
                        val x = w * 0.15f + idx * (barW * 1.65f)
                        val barH = minDim * 0.42f * frac
                        drawLine(
                            color = Color.White.copy(alpha = 0.78f),
                            start = Offset(x, h * 0.5f - barH / 2f),
                            end = Offset(x, h * 0.5f + barH / 2f),
                            strokeWidth = barW.coerceAtLeast(2f),
                            cap = StrokeCap.Round
                        )
                    }
                }

                ArtworkStyle.MINIMAL_GRID -> {
                    val cols = 5
                    val cellW = w / cols
                    val cellH = h / cols
                    for (i in 1 until cols) {
                        drawLine(
                            color = Color.White.copy(alpha = 0.09f),
                            start = Offset(i * cellW, 0f),
                            end = Offset(i * cellW, h),
                            strokeWidth = 1f
                        )
                        drawLine(
                            color = Color.White.copy(alpha = 0.09f),
                            start = Offset(0f, i * cellH),
                            end = Offset(w, i * cellH),
                            strokeWidth = 1f
                        )
                    }
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(spec.accentColor.copy(alpha = 0.85f), spec.primaryColor.copy(alpha = 0.35f))
                        ),
                        topLeft = Offset(w * 0.24f, h * 0.24f),
                        size = Size(w * 0.52f, h * 0.52f),
                        style = Stroke(width = (minDim * 0.03f).coerceAtLeast(2f))
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.85f),
                        radius = minDim * 0.075f,
                        center = Offset(w * 0.5f, h * 0.5f)
                    )
                }

                ArtworkStyle.SONIC_SOLAR -> {
                    val center = Offset(w * 0.5f, h * 0.5f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                spec.accentColor,
                                spec.primaryColor,
                                Color.Transparent
                            ),
                            center = center,
                            radius = minDim * 0.44f
                        ),
                        radius = minDim * 0.44f,
                        center = center
                    )
                    val rays = 16
                    for (i in 0 until rays) {
                        val angle = (i * 2.0 * PI / rays)
                        val rInner = minDim * 0.20f
                        val rOuter = minDim * (if (i % 2 == 0) 0.42f else 0.32f)
                        drawLine(
                            color = Color.White.copy(alpha = 0.45f),
                            start = Offset(
                                center.x + (cos(angle) * rInner).toFloat(),
                                center.y + (sin(angle) * rInner).toFloat()
                            ),
                            end = Offset(
                                center.x + (cos(angle) * rOuter).toFloat(),
                                center.y + (sin(angle) * rOuter).toFloat()
                            ),
                            strokeWidth = (minDim * 0.012f).coerceAtLeast(1.4f),
                            cap = StrokeCap.Round
                        )
                    }
                }
            }

            // Subtle top-left glass specular highlight
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.16f),
                        Color.Transparent
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(w * 0.65f, h * 0.65f)
                )
            )
        }

        if (!spec.imageUri.isNullOrBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(spec.imageUri)
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
