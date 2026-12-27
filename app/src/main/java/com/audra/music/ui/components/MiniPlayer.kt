package com.audra.music.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.audra.music.data.model.MiniPlayerStyle
import com.audra.music.data.model.Track
import com.audra.music.ui.theme.AudraTextPrimary
import com.audra.music.ui.theme.AudraTextSecondary
import com.audra.music.ui.theme.LocalAudraLayout
import kotlin.math.abs

@Composable
fun FloatingMiniPlayer(
    track: Track,
    isPlaying: Boolean,
    isResolvingStream: Boolean,
    progress: Float,
    bitPerfectActive: Boolean,
    remoteDeviceName: String? = null,
    showQualityBadge: Boolean = true,
    style: MiniPlayerStyle = MiniPlayerStyle.COLORED_GLASS,
    swipeGesturesEnabled: Boolean = true,
    hapticFeedbackEnabled: Boolean = true,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    modifier: Modifier = Modifier
) {
    val layout = LocalAudraLayout.current
    val haptic = LocalHapticFeedback.current
    fun triggerHaptic() {
        if (hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
    val compact = layout.isCompactWidth
    val artSize = if (compact) 42.dp else 46.dp
    val navBtnSize = if (compact) 32.dp else 36.dp
    val playBtnSize = if (compact) 36.dp else 38.dp
    val skipIconSize = if (compact) 21.dp else 23.dp
    val showBadge = showQualityBadge && layout.screenWidthDp >= 375.dp
    val shapeCorner = when (style) {
        MiniPlayerStyle.COMPACT_PILL -> 32.dp
        MiniPlayerStyle.DARK_MINIMAL -> 16.dp
        MiniPlayerStyle.COLORED_GLASS -> 20.dp
    }

    val tintPrimary by animateColorAsState(
        targetValue = track.artwork.primaryColor,
        animationSpec = tween(550),
        label = "miniPrimary"
    )
    val tintSecondary by animateColorAsState(
        targetValue = track.artwork.secondaryColor,
        animationSpec = tween(550),
        label = "miniSecondary"
    )

    var dragX by remember { mutableFloatStateOf(0f) }
    var dragY by remember { mutableFloatStateOf(0f) }
    val animatedOffsetX by animateFloatAsState(
        targetValue = dragX.coerceIn(-90f, 90f),
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "miniDragX"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .graphicsLayer { translationX = animatedOffsetX * 0.45f }
            .shadow(
                elevation = 20.dp,
                shape = RoundedCornerShape(shapeCorner),
                ambientColor = if (style == MiniPlayerStyle.DARK_MINIMAL) Color.Black else tintPrimary.copy(alpha = 0.4f),
                spotColor = if (style == MiniPlayerStyle.DARK_MINIMAL) Color.Black else tintPrimary.copy(alpha = 0.45f)
            )
            .clip(RoundedCornerShape(shapeCorner))
            .background(
                if (style == MiniPlayerStyle.DARK_MINIMAL) {
                    Brush.horizontalGradient(
                        colors = listOf(Color(0xF516171C), Color(0xF5121318))
                    )
                } else {
                    Brush.horizontalGradient(
                        colors = listOf(
                            tintSecondary.copy(alpha = 0.85f),
                            Color(0xFF151823).copy(alpha = 0.94f),
                            tintPrimary.copy(alpha = 0.45f)
                        )
                    )
                }
            )
            .border(
                width = 0.85.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (style == MiniPlayerStyle.DARK_MINIMAL) 0.14f else 0.28f),
                        Color.White.copy(alpha = 0.08f)
                    )
                ),
                shape = RoundedCornerShape(shapeCorner)
            )
            .pointerInput(track.id, swipeGesturesEnabled) {
                if (!swipeGesturesEnabled) return@pointerInput
                detectDragGestures(
                    onDragStart = {
                        dragX = 0f
                        dragY = 0f
                    },
                    onDrag = { _, dragAmount ->
                        dragX += dragAmount.x
                        dragY += dragAmount.y
                    },
                    onDragEnd = {
                        when {
                            dragY < -44f && abs(dragY) > abs(dragX) -> {
                                triggerHaptic()
                                onExpand()
                            }
                            dragX < -68f && abs(dragX) > abs(dragY) -> {
                                triggerHaptic()
                                onNext()
                            }
                            dragX > 68f && abs(dragX) > abs(dragY) -> {
                                triggerHaptic()
                                onPrevious()
                            }
                        }
                        dragX = 0f
                        dragY = 0f
                    },
                    onDragCancel = {
                        dragX = 0f
                        dragY = 0f
                    }
                )
            }
            .clickable(onClick = onExpand)
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (compact) 8.dp else 10.dp, vertical = 9.dp)
            ) {
                AudraArtwork(
                    spec = track.artwork,
                    modifier = Modifier.size(artSize),
                    cornerRadius = if (style == MiniPlayerStyle.COMPACT_PILL) 22.dp else 11.dp
                )

                Spacer(modifier = Modifier.width(if (compact) 9.dp else 11.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (!remoteDeviceName.isNullOrBlank()) "Listening on $remoteDeviceName" else track.artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (!remoteDeviceName.isNullOrBlank()) Color(0xFF34D399) else Color.White.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (showBadge && remoteDeviceName.isNullOrBlank()) {
                            Spacer(modifier = Modifier.width(6.dp))
                            QualityBadge(format = track.format, compact = true)
                        }
                    }
                }

                Spacer(modifier = Modifier.width(4.dp))

                IconButton(
                    onClick = {
                        triggerHaptic()
                        onPrevious()
                    },
                    modifier = Modifier.size(navBtnSize)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Previous track",
                        tint = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.size(skipIconSize)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(playBtnSize)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                        .clickable {
                            triggerHaptic()
                            onTogglePlayPause()
                        }
                ) {
                    if (isResolvingStream) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                IconButton(
                    onClick = {
                        triggerHaptic()
                        onNext()
                    },
                    modifier = Modifier.size(navBtnSize)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next track",
                        tint = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.size(skipIconSize)
                    )
                }
            }

            // Bottom progress hairline
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(Color.White.copy(alpha = 0.10f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .height(2.5.dp)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    tintPrimary,
                                    if (bitPerfectActive) Color(0xFF47D7FF) else track.artwork.accentColor
                                )
                            )
                        )
                )
            }
        }
    }
}
