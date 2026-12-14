package com.audra.music.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.audra.music.data.network.NetworkConnectionState
import com.audra.music.data.network.NetworkStatus

@Composable
fun ConnectionStatusBanner(
    networkStatus: NetworkStatus,
    offlineReadyQueueCount: Int,
    isResolvingStream: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val targetBg = when (networkStatus.state) {
        NetworkConnectionState.OFFLINE -> Color(0xF21D1014)
        NetworkConnectionState.SLOW -> Color(0xF21E180D)
        NetworkConnectionState.CONNECTED -> Color(0xF20D1F16)
    }
    val targetBorder = when (networkStatus.state) {
        NetworkConnectionState.OFFLINE -> Color(0xFFFF5C6C).copy(alpha = 0.50f)
        NetworkConnectionState.SLOW -> Color(0xFFFFB74D).copy(alpha = 0.52f)
        NetworkConnectionState.CONNECTED -> Color(0xFF4ADE80).copy(alpha = 0.52f)
    }
    val targetAccent = when (networkStatus.state) {
        NetworkConnectionState.OFFLINE -> Color(0xFFFF6B7A)
        NetworkConnectionState.SLOW -> Color(0xFFFFCA66)
        NetworkConnectionState.CONNECTED -> Color(0xFF4ADE80)
    }

    val containerBg by animateColorAsState(targetValue = targetBg, animationSpec = tween(260), label = "netBg")
    val borderColor by animateColorAsState(targetValue = targetBorder, animationSpec = tween(260), label = "netBorder")
    val accentColor by animateColorAsState(targetValue = targetAccent, animationSpec = tween(260), label = "netAccent")

    val icon = when (networkStatus.state) {
        NetworkConnectionState.OFFLINE -> Icons.Rounded.WifiOff
        NetworkConnectionState.SLOW -> Icons.Rounded.NetworkCheck
        NetworkConnectionState.CONNECTED -> Icons.Rounded.Wifi
    }

    val label = when (networkStatus.state) {
        NetworkConnectionState.OFFLINE -> {
            if (offlineReadyQueueCount > 0) {
                val noun = if (offlineReadyQueueCount == 1) "song" else "songs"
                "No connection · $offlineReadyQueueCount $noun ready offline"
            } else {
                "No connection"
            }
        }

        NetworkConnectionState.SLOW -> {
            if (isResolvingStream) "Slow connection · Buffering…" else "Slow connection"
        }

        NetworkConnectionState.CONNECTED -> "Connected"
    }

    AnimatedVisibility(
        visible = networkStatus.showBanner,
        enter = slideInVertically(
            initialOffsetY = { -it - 24 },
            animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium)
        ) + fadeIn(tween(180)),
        exit = slideOutVertically(
            targetOffsetY = { -it - 24 },
            animationSpec = tween(220)
        ) + fadeOut(tween(160)),
        modifier = modifier
            .statusBarsPadding()
            .padding(top = 8.dp, start = 16.dp, end = 16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .shadow(14.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
                .clip(CircleShape)
                .background(containerBg)
                .border(1.dp, borderColor, CircleShape)
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accentColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.5.sp,
                    letterSpacing = 0.1.sp
                ),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (networkStatus.state != NetworkConnectionState.CONNECTED) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss",
                    tint = Color.White.copy(alpha = 0.65f),
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss)
                )
            }
        }
    }
}
