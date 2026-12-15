package com.audra.music.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.audra.music.R
import com.audra.music.ui.theme.LocalAudraPalette
import kotlin.math.PI
import kotlin.math.sin

/**
 * Clean, calm animated brand launch screen shown while Audra hydrates saved
 * preferences, queue, library, and initial music recommendations.
 * Adapts seamlessly to System, Light, Dark, and AMOLED themes.
 */
@Composable
fun AudraLaunchOverlay(
    statusText: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalAudraPalette.current
    val isLight = palette.isLight

    val bgColor by animateColorAsState(
        targetValue = palette.baseBg,
        animationSpec = tween(220),
        label = "launchBg"
    )
    val fgColor by animateColorAsState(
        targetValue = palette.textPrimary,
        animationSpec = tween(220),
        label = "launchFg"
    )
    val mutedColor by animateColorAsState(
        targetValue = palette.textSecondary,
        animationSpec = tween(220),
        label = "launchMuted"
    )

    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }

    val entranceScale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.84f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "launchEntranceScale"
    )
    val entranceAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(320, easing = FastOutSlowInEasing),
        label = "launchEntranceAlpha"
    )

    val infinite = rememberInfiniteTransition(label = "launchMotion")
    val pulseScale by infinite.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.032f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "logoPulse"
    )
    val ripplePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ripplePhase"
    )
    val wavePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(1050, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
            .statusBarsPadding()
            .navigationBarsPadding()
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) {}
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .graphicsLayer {
                    alpha = entranceAlpha
                    scaleX = entranceScale
                    scaleY = entranceScale
                }
                .padding(horizontal = 32.dp)
        ) {
            // Logo stage with soft concentric soundwave ripples
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(164.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val minR = 52.dp.toPx()
                    val maxR = size.minDimension * 0.5f
                    val ringOffsets = floatArrayOf(0f, 0.5f)
                    for (offset in ringOffsets) {
                        val t = (ripplePhase + offset) % 1f
                        val radius = minR + (maxR - minR) * t
                        val alpha = (1f - t) * (1f - t) * (if (isLight) 0.18f else 0.22f)
                        drawCircle(
                            color = fgColor.copy(alpha = alpha),
                            radius = radius,
                            style = Stroke(width = 1.5.dp.toPx())
                        )
                    }
                }

                Image(
                    painter = painterResource(id = R.drawable.audra_logo),
                    contentDescription = "Audra",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(104.dp)
                        .graphicsLayer {
                            scaleX = pulseScale
                            scaleY = pulseScale
                        }
                        .shadow(
                            elevation = if (isLight) 16.dp else 24.dp,
                            shape = RoundedCornerShape(28.dp),
                            ambientColor = Color.Black.copy(alpha = if (isLight) 0.16f else 0.55f),
                            spotColor = Color.Black.copy(alpha = if (isLight) 0.20f else 0.65f)
                        )
                        .clip(RoundedCornerShape(28.dp))
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "Audra",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 28.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.7).sp
                ),
                color = fgColor
            )

            Spacer(modifier = Modifier.height(22.dp))

            // Smooth 5-bar monochrome soundwave loader echoing the Audra emblem
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.height(22.dp)
            ) {
                val baseWeights = floatArrayOf(0.55f, 0.85f, 1.0f, 0.85f, 0.55f)
                baseWeights.forEachIndexed { idx, weight ->
                    val osc = (sin(wavePhase + idx * 0.85f) + 1f) * 0.5f
                    val barHeightDp = (6f + (15f * weight) * (0.28f + 0.72f * osc)).dp
                    Box(
                        modifier = Modifier
                            .width(3.2.dp)
                            .height(barHeightDp)
                            .clip(RoundedCornerShape(50))
                            .background(fgColor.copy(alpha = 0.38f + 0.54f * osc))
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            AnimatedContent(
                targetState = statusText,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                label = "launchStatus"
            ) { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = mutedColor
                )
            }
        }
    }
}
