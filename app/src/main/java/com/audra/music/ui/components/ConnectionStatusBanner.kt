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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import com.audra.music.ui.theme.LocalAudraPalette

@Composable
fun ConnectionStatusBanner(
    networkStatus: NetworkStatus,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLight = LocalAudraPalette.current.isLight
    val targetBg = if (isLight) {
        when (networkStatus.state) {
            NetworkConnectionState.OFFLINE -> Color(0xF8FFF1F2)
            NetworkConnectionState.SLOW -> Color(0xF8FFFBEB)
            NetworkConnectionState.CONNECTED -> Color(0xF8F0FDF4)
        }
    } else {
        when (networkStatus.state) {
            NetworkConnectionState.OFFLINE -> Color(0xF21D1014)
            NetworkConnectionState.SLOW -> Color(0xF21E180D)
            NetworkConnectionState.CONNECTED -> Color(0xF20D1F16)
        }
    }
    val targetBorder = when (networkStatus.state) {
        NetworkConnectionState.OFFLINE -> Color(0xFFEF4444).copy(alpha = if (isLight) 0.35f else 0.50f)
        NetworkConnectionState.SLOW -> Color(0xFFF59E0B).copy(alpha = if (isLight) 0.40f else 0.52f)
        NetworkConnectionState.CONNECTED -> Color(0xFF22C55E).copy(alpha = if (isLight) 0.38f else 0.52f)
    }
    val targetAccent = if (isLight) {
        when (networkStatus.state) {
            NetworkConnectionState.OFFLINE -> Color(0xFFDC2626)
            NetworkConnectionState.SLOW -> Color(0xFFD97706)
            NetworkConnectionState.CONNECTED -> Color(0xFF16A34A)
        }
    } else {
        when (networkStatus.state) {
            NetworkConnectionState.OFFLINE -> Color(0xFFFF6B7A)
            NetworkConnectionState.SLOW -> Color(0xFFFFCA66)
            NetworkConnectionState.CONNECTED -> Color(0xFF4ADE80)
        }
    }
    val labelFg = if (isLight) Color(0xFF111114) else Color.White

    val containerBg by animateColorAsState(targetValue = targetBg, animationSpec = tween(260), label = "netBg")
    val borderColor by animateColorAsState(targetValue = targetBorder, animationSpec = tween(260), label = "netBorder")
    val accentColor by animateColorAsState(targetValue = targetAccent, animationSpec = tween(260), label = "netAccent")

    val icon = when (networkStatus.state) {
        NetworkConnectionState.OFFLINE -> Icons.Rounded.WifiOff
        NetworkConnectionState.SLOW -> Icons.Rounded.NetworkCheck
        NetworkConnectionState.CONNECTED -> Icons.Rounded.Wifi
    }

    val label = when (networkStatus.state) {
        NetworkConnectionState.OFFLINE -> "No connection"
        NetworkConnectionState.SLOW -> "Slow connection"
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
        modifier = modifier.padding(horizontal = 16.dp)
    ) {
        val canDismiss = networkStatus.state != NetworkConnectionState.CONNECTED
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .shadow(
                    elevation = if (isLight) 8.dp else 14.dp,
                    shape = CircleShape,
                    ambientColor = Color.Black.copy(alpha = if (isLight) 0.16f else 0.7f),
                    spotColor = Color.Black.copy(alpha = if (isLight) 0.16f else 0.7f)
                )
                .clip(CircleShape)
                .background(containerBg)
                .border(1.dp, borderColor, CircleShape)
                .then(if (canDismiss) Modifier.clickable(onClick = onDismiss) else Modifier)
                .padding(start = 14.dp, end = if (canDismiss) 8.dp else 14.dp, top = 7.dp, bottom = 7.dp)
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
                color = labelFg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (canDismiss) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Dismiss",
                        tint = labelFg.copy(alpha = 0.65f),
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}
