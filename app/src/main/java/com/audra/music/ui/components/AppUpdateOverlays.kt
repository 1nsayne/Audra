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
import androidx.compose.ui.platform.LocalUriHandler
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
import com.audra.music.ui.theme.LocalAudraPalette
import kotlin.math.roundToInt

private val UpdateDialogBg: Color
    @Composable get() = if (LocalAudraPalette.current.isLight) Color(0xFFFFFFFF) else Color(0xFF141417)
private val UpdateCardBg: Color
    @Composable get() = if (LocalAudraPalette.current.isLight) Color(0xFFF4F4F6) else Color(0xFF1C1C20)
private val UpdateSecondaryBtnBg: Color
    @Composable get() = LocalAudraPalette.current.chipBg
private val UpdatePrimaryText: Color
    @Composable get() = LocalAudraPalette.current.textPrimary
private val UpdateBodyText: Color
    @Composable get() = if (LocalAudraPalette.current.isLight) Color(0xFF27272A) else Color(0xFFE4E4E9)
private val UpdateMutedText: Color
    @Composable get() = LocalAudraPalette.current.textSecondary
private val UpdateDetailText: Color
    @Composable get() = if (LocalAudraPalette.current.isLight) Color(0xFF52525B) else Color(0xFFA8A8B2)
private val UpdatePrimaryBtnBg: Color
    @Composable get() = if (LocalAudraPalette.current.isLight) Color(0xFF111114) else Color.White
private val UpdatePrimaryBtnFg: Color
    @Composable get() = if (LocalAudraPalette.current.isLight) Color.White else Color.Black
private val UpdateReadyGreen = Color(0xFF34C759)

@Composable
fun AppUpdateDialog(
    state: AppUpdateState,
    onStartDownload: () -> Unit,
    onRetryUpdate: () -> Unit,
    onMinimize: () -> Unit,
    onCancelDownload: () -> Unit,
    onInstallNow: () -> Unit,
    onDismissLater: () -> Unit
) {
    val info = state.info ?: return
    if (!state.isDialogVisible) return

    val uriHandler = LocalUriHandler.current
    val isBusy = state.status == AppUpdateStatus.DOWNLOADING ||
        state.status == AppUpdateStatus.VERIFYING ||
        state.status == AppUpdateStatus.INSTALLING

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
                            AppUpdateStatus.INSTALLING -> "Installing update"
                            AppUpdateStatus.ERROR -> "Update couldn't finish"
                            else -> "Update available"
                        },
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        ),
                        color = UpdatePrimaryText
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
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(UpdateSecondaryBtnBg)
                            .clickable(onClick = onMinimize)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Minimize",
                            tint = UpdatePrimaryText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                } else {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = UpdatePrimaryText.copy(alpha = 0.85f),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            // Simple, User-Friendly & Smoothly Scrollable What's New Card
            val whatsNewScrollState = rememberScrollState()
            val scrollThumbColor = UpdatePrimaryText.copy(alpha = 0.24f)
            val cardSurface = UpdateCardBg
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 110.dp, max = 300.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(cardSurface)
                    .drawWithContent {
                        drawContent()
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
                                color = scrollThumbColor,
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
                        color = UpdateBodyText
                    )

                    if (info.whatsNewItems.isNotEmpty()) {
                        HorizontalDivider(
                            color = LocalAudraPalette.current.dividerColor,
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
                                        color = UpdatePrimaryText
                                    )
                                    if (entry.detail.isNotBlank()) {
                                        Text(
                                            text = entry.detail,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                lineHeight = 18.sp,
                                                fontSize = 12.5.sp
                                            ),
                                            color = UpdateDetailText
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
                                    colors = listOf(Color.Transparent, cardSurface)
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
                                color = UpdatePrimaryText
                            )
                        }
                        if (state.totalBytes > 0L) {
                            LinearProgressIndicator(
                                progress = { state.progress.coerceIn(0f, 1f) },
                                color = UpdatePrimaryText,
                                trackColor = UpdatePrimaryText.copy(alpha = 0.14f),
                                strokeCap = StrokeCap.Round,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(CircleShape)
                            )
                        } else {
                            LinearProgressIndicator(
                                color = UpdatePrimaryText,
                                trackColor = UpdatePrimaryText.copy(alpha = 0.14f),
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
                            color = UpdatePrimaryText,
                            trackColor = UpdatePrimaryText.copy(alpha = 0.14f),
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
                            color = UpdatePrimaryText
                        )
                    }
                }

                AppUpdateStatus.INSTALLING -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Preparing Android installer… Tap Update when prompted.",
                            style = MaterialTheme.typography.bodySmall,
                            color = UpdateMutedText
                        )
                        LinearProgressIndicator(
                            color = UpdatePrimaryText,
                            trackColor = UpdatePrimaryText.copy(alpha = 0.14f),
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(CircleShape)
                        )
                    }
                }

                AppUpdateStatus.ERROR -> {
                    val errorBg = if (LocalAudraPalette.current.isLight) Color(0xFFFEF2F2) else Color(0xFF2B1719)
                    val errorFg = if (LocalAudraPalette.current.isLight) Color(0xFFB91C1C) else Color(0xFFFFA5A5)
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(errorBg)
                            .padding(horizontal = 13.dp, vertical = 11.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = Color(0xFFEF4444),
                            modifier = Modifier
                                .padding(top = 1.dp)
                                .size(18.dp)
                        )
                        Text(
                            text = state.errorMessage ?: "Update failed. Please try again.",
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                            color = errorFg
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
                                .background(UpdatePrimaryBtnBg)
                                .clickable(onClick = onMinimize)
                        ) {
                            Text(
                                text = "Minimize",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = UpdatePrimaryBtnFg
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
                                color = UpdatePrimaryText
                            )
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1.4f)
                                .height(44.dp)
                                .clip(CircleShape)
                                .background(UpdatePrimaryBtnBg)
                                .clickable(onClick = onInstallNow)
                        ) {
                            Text(
                                text = "Install now",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = UpdatePrimaryBtnFg
                            )
                        }
                    }
                }

                AppUpdateStatus.INSTALLING -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .clip(CircleShape)
                            .background(UpdateSecondaryBtnBg)
                            .clickable(onClick = onMinimize)
                    ) {
                        Text(
                            text = "Minimize",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                            color = UpdatePrimaryText
                        )
                    }
                }

                AppUpdateStatus.ERROR -> {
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
                                .background(UpdatePrimaryBtnBg)
                                .clickable {
                                    if (state.isSignatureConflict) {
                                        runCatching { uriHandler.openUri(info.releaseHtmlUrl) }
                                    } else {
                                        onRetryUpdate()
                                    }
                                }
                        ) {
                            Text(
                                text = if (state.isSignatureConflict) "Download APK" else "Try again",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = UpdatePrimaryBtnFg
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
                                .background(UpdatePrimaryBtnBg)
                                .clickable(onClick = onStartDownload)
                        ) {
                            Text(
                                text = "Update now",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = UpdatePrimaryBtnFg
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
            AppUpdateStatus.INSTALLING,
            AppUpdateStatus.ERROR
        )

    val isLight = LocalAudraPalette.current.isLight
    val pillBg = if (isLight) Color(0xF8FFFFFF) else Color(0xF01C1C21)
    val pillFg = UpdatePrimaryText
    AnimatedVisibility(
        visible = showPill,
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
        modifier = modifier.padding(horizontal = 16.dp)
    ) {
        if (info != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .shadow(
                        elevation = if (isLight) 8.dp else 14.dp,
                        shape = CircleShape,
                        spotColor = Color.Black.copy(alpha = if (isLight) 0.16f else 0.65f)
                    )
                    .clip(CircleShape)
                    .background(pillBg)
                    .clickable(onClick = onExpandOrInstall)
                    .padding(horizontal = 14.dp, vertical = 9.dp)
            ) {
                when (state.status) {
                    AppUpdateStatus.DOWNLOADING -> {
                        if (state.totalBytes > 0L) {
                            CircularProgressIndicator(
                                progress = { state.progress.coerceIn(0f, 1f) },
                                color = pillFg,
                                trackColor = pillFg.copy(alpha = 0.18f),
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            CircularProgressIndicator(
                                color = pillFg,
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
                            color = pillFg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    AppUpdateStatus.VERIFYING -> {
                        CircularProgressIndicator(
                            color = pillFg,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Verifying v${info.latestVersion}…",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = pillFg,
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
                            color = pillFg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    AppUpdateStatus.INSTALLING -> {
                        CircularProgressIndicator(
                            color = pillFg,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Installing v${info.latestVersion}…",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = pillFg,
                            maxLines = 1
                        )
                    }

                    AppUpdateStatus.ERROR -> {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = Color(0xFFEF4444),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Update failed • Tap to retry",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = pillFg,
                            maxLines = 1
                        )
                    }

                    else -> Unit
                }
            }
        }
    }
}
