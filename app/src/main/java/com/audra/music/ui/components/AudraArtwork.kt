package com.audra.music.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.audra.music.data.model.ArtworkSpec
import com.audra.music.ui.theme.LocalAudraPalette

private val ShimmerDarkBase = Color(0xFF0E0F12)
private val ShimmerDarkHighlight = Color(0xFF1F2128)
private val ShimmerLightBase = Color(0xFFE4E4EA)
private val ShimmerLightHighlight = Color(0xFFF3F3F7)
private val ArtworkMatteBlack = Color(0xFF121318)
private val ArtworkMatteDeep = Color(0xFF0A0B0E)
private val ArtworkLightTop = Color(0xFFE8E8EE)
private val ArtworkLightBottom = Color(0xFFDCDCE4)

/**
 * Smooth theme-adaptive shimmer block used while song icons, album covers, playlists,
 * and remote feeds are loading.
 */
@Composable
fun AudraShimmerBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(10.dp)
) {
    val isLight = LocalAudraPalette.current.isLight
    val base = if (isLight) ShimmerLightBase else ShimmerDarkBase
    val highlight = if (isLight) ShimmerLightHighlight else ShimmerDarkHighlight
    val transition = rememberInfiniteTransition(label = "audraShimmer")
    val shift by transition.animateFloat(
        initialValue = -300f,
        targetValue = 700f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1150, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerOffset"
    )
    val brush = Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = Offset(shift, shift * 0.4f),
        end = Offset(shift + 280f, shift * 0.4f + 220f)
    )
    Box(
        modifier = modifier
            .clip(shape)
            .background(brush)
    )
}

/**
 * Renders album/playlist/song artwork with a theme-adaptive shimmer while loading
 * and a clean matte placeholder tile if no image is available or loading fails.
 */
@Composable
fun AudraArtwork(
    spec: ArtworkSpec,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp,
    shape: Shape = RoundedCornerShape(cornerRadius),
    showGlassRim: Boolean = true
) {
    val isLight = LocalAudraPalette.current.isLight
    val hasUri = !spec.imageUri.isNullOrBlank()
    var imageState by remember(spec.imageUri) {
        mutableStateOf<AsyncImagePainter.State>(AsyncImagePainter.State.Empty)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = if (isLight) {
                        listOf(ArtworkLightTop, ArtworkLightBottom)
                    } else {
                        listOf(ArtworkMatteBlack, ArtworkMatteDeep)
                    }
                )
            )
            .then(
                if (showGlassRim) {
                    Modifier.border(
                        width = 0.75.dp,
                        color = if (isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.12f),
                        shape = shape
                    )
                } else Modifier
            )
    ) {
        if (hasUri) {
            if (imageState is AsyncImagePainter.State.Empty || imageState is AsyncImagePainter.State.Loading) {
                AudraShimmerBox(
                    modifier = Modifier.fillMaxSize(),
                    shape = shape
                )
            } else if (imageState is AsyncImagePainter.State.Error) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = if (isLight) Color.Black.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.24f),
                    modifier = Modifier.fillMaxSize(0.42f)
                )
            }

            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(spec.imageUri)
                    .crossfade(180)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                onState = { imageState = it },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = if (isLight) Color.Black.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.24f),
                modifier = Modifier.fillMaxSize(0.42f)
            )
        }
    }
}

@Composable
fun AudraTrackRowSkeleton(
    modifier: Modifier = Modifier,
    artSize: Dp = 50.dp
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
    ) {
        AudraShimmerBox(
            modifier = Modifier.size(artSize),
            shape = RoundedCornerShape(8.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(
            verticalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier.weight(1f)
        ) {
            AudraShimmerBox(
                modifier = Modifier
                    .fillMaxWidth(0.68f)
                    .height(14.dp),
                shape = RoundedCornerShape(5.dp)
            )
            AudraShimmerBox(
                modifier = Modifier
                    .fillMaxWidth(0.44f)
                    .height(11.dp),
                shape = RoundedCornerShape(5.dp)
            )
        }
    }
}

@Composable
fun AudraSquareCardSkeleton(
    modifier: Modifier = Modifier,
    cardSize: Dp = 152.dp
) {
    Column(modifier = modifier.width(cardSize)) {
        AudraShimmerBox(
            modifier = Modifier.size(cardSize),
            shape = RoundedCornerShape(10.dp)
        )
        Spacer(modifier = Modifier.height(8.dp))
        AudraShimmerBox(
            modifier = Modifier
                .fillMaxWidth(0.82f)
                .height(13.dp),
            shape = RoundedCornerShape(5.dp)
        )
        Spacer(modifier = Modifier.height(6.dp))
        AudraShimmerBox(
            modifier = Modifier
                .fillMaxWidth(0.56f)
                .height(11.dp),
            shape = RoundedCornerShape(5.dp)
        )
    }
}

@Composable
fun AudraShelfSkeletonRow(
    cardSize: Dp = 152.dp,
    count: Int = 4,
    horizontalPadding: Dp = 18.dp
) {
    Column {
        AudraShimmerBox(
            modifier = Modifier
                .padding(horizontal = horizontalPadding)
                .width(156.dp)
                .height(19.dp),
            shape = RoundedCornerShape(6.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = horizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            userScrollEnabled = false
        ) {
            items(count) {
                AudraSquareCardSkeleton(cardSize = cardSize)
            }
        }
    }
}
