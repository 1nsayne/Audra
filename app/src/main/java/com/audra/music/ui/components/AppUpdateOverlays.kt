package com.audra.music.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.audra.music.BuildConfig
import com.audra.music.data.update.AppUpdateManager
import com.audra.music.data.update.AppUpdateState
import com.audra.music.data.update.AppUpdateStatus
import kotlin.math.roundToInt

private val UpdateDialogBg = Color(0xFF141417)
private val UpdateCardBg = Color(0xFF1C1C20)
private val UpdateSecondaryBtnBg = Color(0xFF25252A)
private val UpdateMutedText = Color(0xFF9A9AA2)
private val UpdateReadyGreen = Color(0xFF34C759)

@Composable
fun AppUpdateDialog(
    state: AppUpdateState,
    onStartDownload: () -> Unit,
    onMinimize: () -> Unit,
    onCancelDownload: () -> Unit,
    onInstallNow: () -> Unit,
    onDismissLater: () -> Unit
) {
    val info = state.info ?: return
    if (!state.isDialogVisible) return

    val isBusy = state.status == AppUpdateStatus.DOWNLOADING || state.status == AppUpdateStatus.VERIFYING

    Dialog(
        onDismissRequest = {
            if (isBusy || state.status == AppUpdateStatus.READY_TO_INSTALL) onMinimize()
            else onDismissLater()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(UpdateDialogBg)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when (state.status) {
                            AppUpdateStatus.DOWNLOADING -> "Downloading update"
                            AppUpdateStatus.VERIFYING -> "Verifying update"
                            AppUpdateStatus.READY_TO_INSTALL -> "Ready to install"
                            else -> "Update available"
                        },
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        ),
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    val sizeText = AppUpdateManager.formatMegabytes(info.apkSizeBytes)
                    val metaLine = buildString {
                        append("v${BuildConfig.VERSION_NAME} → v${info.latestVersion}")
                        if (sizeText.isNotBlank()) append(" • $sizeText")
                    }
                    Text(
                        text = metaLine,
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = UpdateMutedText
                    )
                }

                if (isBusy || state.status == AppUpdateStatus.READY_TO_INSTALL) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(UpdateSecondaryBtnBg)
                            .clickable(onClick = onMinimize)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Minimize",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                } else {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            // Simple, User-Friendly & Smoothly Scrollable What's New Card
            val whatsNewScrollState = rememberScrollState()
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 110.dp, max = 300.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(UpdateCardBg)
                    .drawWithContent {
                        drawContent()
                        // Subtle native right-edge scrollbar thumb when content overflows
                        val maxScroll = whatsNewScrollState.maxValue
                        if (maxScroll > 0) {
                            val totalContentHeight = size.height + maxScroll
                            val thumbHeight = ((size.height / totalContentHeight) * size.height)
                                .coerceIn(28.dp.toPx(), size.height * 0.65f)
                            val scrollFraction = (whatsNewScrollState.value.toFloat() / maxScroll.toFloat()).coerceIn(0f, 1f)
                            val paddingV = 10.dp.toPx()
                            val availableTrack = (size.height - paddingV * 2f - thumbHeight).coerceAtLeast(0f)
                            val thumbTop = paddingV + availableTrack * scrollFraction
                            val thumbWidth = 2.5.dp.toPx()
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.24f),
                                topLeft = Offset(size.width - thumbWidth - 5.dp.toPx(), thumbTop),
                                size = Size(thumbWidth, thumbHeight),
                                cornerRadius = CornerRadius(thumbWidth, thumbWidth)
                            )
                        }
                    }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(whatsNewScrollState)
                        .padding(start = 15.dp, end = 17.dp, top = 14.dp, bottom = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "What's new",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        ),
                        color = UpdateMutedText
                    )

                    Text(
                        text = info.summaryHeadline,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Normal,
                            lineHeight = 20.sp
                        ),
                        color = Color(0xFFE4E4E9)
                    )

                    if (info.whatsNewItems.isNotEmpty()) {
                        HorizontalDivider(
                            color = Color.White.copy(alpha = 0.07f),
                            thickness = 0.6.dp
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                            info.whatsNewItems.forEach { entry ->
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = entry.title,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.5.sp,
                                            lineHeight = 18.sp
                                        ),
                                        color = Color.White
                                    )
                                    if (entry.detail.isNotBlank()) {
                                        Text(
                                            text = entry.detail,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                lineHeight = 18.sp,
                                                fontSize = 12.5.sp
                                            ),
                                            color = Color(0xFFA8A8B2)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Soft bottom fade hint when more items are below the fold
                if (whatsNewScrollState.canScrollForward) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(26.dp)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, UpdateCardBg)
                                )
                            )
                    )
                }
            }

            // Live Progress / Status Section
            when (state.status) {
                AppUpdateStatus.DOWNLOADING -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val pct = (state.progress * 100f).roundToInt().coerceIn(0, 100)
                        val dlText = AppUpdateManager.formatMegabytes(state.downloadedBytes)
                        val totalText = AppUpdateManager.formatMegabytes(state.totalBytes.takeIf { it > 0L } ?: info.apkSizeBytes)
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (dlText.isNotBlank() && totalText.isNotBlank()) "$dlText / $totalText" else "Downloading…",
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = UpdateMutedText
                            )
                            Text(
                                text = "$pct%",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = Color.White
                            )
                        }
                        if (state.totalBytes > 0L) {
                            LinearProgressIndicator(
                                progress = { state.progress.coerceIn(0f, 1f) },
                                color = Color.White,
                                trackColor = Color.White.copy(alpha = 0.14f),
                                strokeCap = StrokeCap.Round,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(CircleShape)
                            )
                        } else {
                            LinearProgressIndicator(
                                color = Color.White,
                                trackColor = Color.White.copy(alpha = 0.14f),
                                strokeCap = StrokeCap.Round,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(CircleShape)
                            )
                        }
                    }
                }

                AppUpdateStatus.VERIFYING -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Verifying package integrity…",
                            style = MaterialTheme.typography.bodySmall,
                            color = UpdateMutedText
                        )
                        LinearProgressIndicator(
                            color = Color.White,
                            trackColor = Color.White.copy(alpha = 0.14f),
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(CircleShape)
                        )
                    }
                }

                AppUpdateStatus.READY_TO_INSTALL -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = UpdateReadyGreen,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Update verified and ready to install.",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = Color.White
                        )
                    }
                }

                AppUpdateStatus.ERROR -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = Color(0xFFFF6B6B),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = state.errorMessage ?: "Download failed. Please try again.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFFF8E8E)
                        )
                    }
                }

                else -> Unit
            }

            // Action Buttons
            when (state.status) {
                AppUpdateStatus.DOWNLOADING, AppUpdateStatus.VERIFYING -> {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(CircleShape)
                                .background(UpdateSecondaryBtnBg)
                                .clickable(onClick = onCancelDownload)
                        ) {
                            Text(
                                text = "Cancel",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                                color = UpdateMutedText
                            )
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1.4f)
                                .height(44.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .clickable(onClick = onMinimize)
                        ) {
                            Text(
                                text = "Minimize",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.Black
                            )
                        }
                    }
                }

                AppUpdateStatus.READY_TO_INSTALL -> {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(CircleShape)
                                .background(UpdateSecondaryBtnBg)
                                .clickable(onClick = onMinimize)
                        ) {
                            Text(
                                text = "Minimize",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                                color = Color.White
                            )
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1.4f)
                                .height(44.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .clickable(onClick = onInstallNow)
                        ) {
                            Text(
                                text = "Install now",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.Black
                            )
                        }
                    }
                }

                else -> {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(CircleShape)
                                .background(UpdateSecondaryBtnBg)
                                .clickable(onClick = onDismissLater)
                        ) {
                            Text(
                                text = "Later",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                                color = UpdateMutedText
                            )
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1.4f)
                                .height(44.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .clickable(onClick = onStartDownload)
                        ) {
                            Text(
                                text = if (state.status == AppUpdateStatus.ERROR) "Try again" else "Update now",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.Black
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Compact floating pill shown near the top while an update downloads in the background
 * or waits for the user to tap and install — letting them keep listening & browsing freely.
 */
@Composable
fun MinimizedUpdatePill(
    state: AppUpdateState,
    onExpandOrInstall: () -> Unit,
    modifier: Modifier = Modifier
) {
    val info = state.info
    val showPill = info != null &&
        state.isMinimized &&
        !state.isDialogVisible &&
        state.status in setOf(
            AppUpdateStatus.DOWNLOADING,
            AppUpdateStatus.VERIFYING,
            AppUpdateStatus.READY_TO_INSTALL,
            AppUpdateStatus.ERROR
        )

    AnimatedVisibility(
        visible = showPill,
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
        modifier = modifier
            .statusBarsPadding()
            .padding(top = 8.dp, start = 16.dp, end = 16.dp)
    ) {
        if (info != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .shadow(14.dp, CircleShape, spotColor = Color.Black.copy(alpha = 0.65f))
                    .clip(CircleShape)
                    .background(Color(0xF01C1C21))
                    .clickable(onClick = onExpandOrInstall)
                    .padding(horizontal = 14.dp, vertical = 9.dp)
            ) {
                when (state.status) {
                    AppUpdateStatus.DOWNLOADING -> {
                        if (state.totalBytes > 0L) {
                            CircularProgressIndicator(
                                progress = { state.progress.coerceIn(0f, 1f) },
                                color = Color.White,
                                trackColor = Color.White.copy(alpha = 0.18f),
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        val pct = (state.progress * 100f).roundToInt().coerceIn(0, 100)
                        Text(
                            text = "Updating to v${info.latestVersion} • $pct%",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    AppUpdateStatus.VERIFYING -> {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Verifying v${info.latestVersion}…",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            maxLines = 1
                        )
                    }

                    AppUpdateStatus.READY_TO_INSTALL -> {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = UpdateReadyGreen,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "v${info.latestVersion} ready • Tap to install",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    AppUpdateStatus.ERROR -> {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = Color(0xFFFF6B6B),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Update failed • Tap to retry",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            maxLines = 1
                        )
                    }

                    else -> Unit
                }
            }
        }
    }
}
