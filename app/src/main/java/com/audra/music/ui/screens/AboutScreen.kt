package com.audra.music.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.audra.music.BuildConfig
import com.audra.music.R
import com.audra.music.data.AudraAppInfo
import com.audra.music.data.update.AppUpdateState
import com.audra.music.data.update.AppUpdateStatus
import com.audra.music.ui.theme.LocalAudraPalette
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private val AboutBg: Color
    @Composable get() = LocalAudraPalette.current.baseBg
private val AboutCardBg: Color
    @Composable get() = LocalAudraPalette.current.surfaceBg
private val AboutDivider: Color
    @Composable get() = LocalAudraPalette.current.dividerColor
private val AboutTextPrimary: Color
    @Composable get() = LocalAudraPalette.current.textPrimary
private val AboutLabelGray: Color
    @Composable get() = LocalAudraPalette.current.textSecondary
private val KofiCoral = Color(0xFFFF5E5B)
private val GcashBlue = Color(0xFF007DFE)

@Composable
fun AboutScreen(
    bottomContentPadding: Dp,
    appUpdate: AppUpdateState = AppUpdateState(),
    onBack: () -> Unit,
    onOpenPatchNotes: () -> Unit = {},
    onCheckForUpdates: () -> Unit = {},
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showDeveloperSocialsDialog by remember { mutableStateOf(false) }
    var showCoffeeDialog by remember { mutableStateOf(false) }
    var showGcashQrDialog by remember { mutableStateOf(false) }

    fun openUrl(url: String) {
        val launched = runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
            true
        }.getOrDefault(false)
        if (!launched) {
            onShowMessage("Could not open link")
        }
    }

    fun copyText(label: String, value: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText(label, value))
        onShowMessage("Copied $label")
    }

    fun openSupportEmail(subject: String) {
        val deviceInfo = "${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE})"
        val body = "\n\n---\nAudra v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})\nDevice: $deviceInfo"
        val mailtoUri = Uri.parse(
            "mailto:${AudraAppInfo.SUPPORT_EMAIL}" +
                "?subject=${Uri.encode(subject)}" +
                "&body=${Uri.encode(body)}"
        )
        val launched = runCatching {
            context.startActivity(
                Intent(Intent.ACTION_SENDTO, mailtoUri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
            true
        }.getOrDefault(false)
        if (!launched) {
            copyText("support email", AudraAppInfo.SUPPORT_EMAIL)
        }
    }

    if (showDeveloperSocialsDialog) {
        DeveloperSocialsDialog(
            onDismiss = { showDeveloperSocialsDialog = false },
            onOpenFacebook = {
                showDeveloperSocialsDialog = false
                openUrl(AudraAppInfo.FACEBOOK_URL)
            },
            onOpenInstagram = {
                showDeveloperSocialsDialog = false
                openUrl(AudraAppInfo.INSTAGRAM_URL)
            },
            onOpenGitHub = {
                showDeveloperSocialsDialog = false
                openUrl(AudraAppInfo.GITHUB_PROFILE_URL)
            }
        )
    }

    if (showCoffeeDialog) {
        AboutCoffeeSupportDialog(
            onDismiss = { showCoffeeDialog = false },
            onOpenKofi = {
                showCoffeeDialog = false
                openUrl(AudraAppInfo.KO_FI_URL)
            },
            onOpenGcashQr = {
                showCoffeeDialog = false
                showGcashQrDialog = true
            },
            onCopyGcashNumber = {
                copyText("GCash number (${AudraAppInfo.GCASH_NUMBER})", AudraAppInfo.GCASH_NUMBER)
            }
        )
    }

    if (showGcashQrDialog) {
        GcashQrDonateDialog(
            onDismiss = { showGcashQrDialog = false },
            onSaveQr = {
                scope.launch {
                    val saved = saveGcashQrToGallery(context)
                    onShowMessage(
                        if (saved) "Saved GCash QR to Gallery (Pictures/Audra)"
                        else "Could not save QR code"
                    )
                }
            },
            onCopyNumber = {
                copyText("GCash number (${AudraAppInfo.GCASH_NUMBER})", AudraAppInfo.GCASH_NUMBER)
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AboutBg)
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 8.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Back Button + Header
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(AboutCardBg)
                        .border(0.8.dp, LocalAudraPalette.current.borderColor, CircleShape)
                        .clickable(onClick = onBack)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Back",
                        tint = AboutTextPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "About",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 34.sp,
                        letterSpacing = (-0.6).sp
                    ),
                    color = AboutTextPrimary
                )
            }
        }

        // Hero App Identity Card
        item {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(AboutCardBg)
                    .padding(horizontal = 20.dp, vertical = 24.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.audra_logo),
                    contentDescription = AudraAppInfo.APP_NAME,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(18.dp))
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = AudraAppInfo.APP_NAME,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = AboutTextPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(LocalAudraPalette.current.elevatedBg)
                        .clickable(onClick = onOpenPatchNotes)
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) · What's New",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = AboutTextPrimary.copy(alpha = 0.88f)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Local Hi-Res Audio & YouTube Music Player",
                    style = MaterialTheme.typography.bodySmall,
                    color = AboutLabelGray,
                    textAlign = TextAlign.Center
                )
            }
        }

        // Creator Card
        item {
            AboutCardSection(sectionLabel = "DEVELOPER") {
                AboutActionRow(
                    icon = Icons.Rounded.PersonOutline,
                    title = AudraAppInfo.DEVELOPER_NAME,
                    subtitle = "Creator & Lead Developer · Follow socials",
                    onClick = { showDeveloperSocialsDialog = true }
                )
            }
        }

        // Links & Support Card
        item {
            val updateSubtitle = when (appUpdate.status) {
                AppUpdateStatus.CHECKING -> "Checking for updates…"
                AppUpdateStatus.AVAILABLE -> "v${appUpdate.info?.latestVersion.orEmpty()} available • Tap to update"
                AppUpdateStatus.DOWNLOADING -> {
                    val pct = (appUpdate.progress * 100f).roundToInt().coerceIn(0, 100)
                    "Downloading v${appUpdate.info?.latestVersion.orEmpty()} ($pct%) • Tap to view"
                }
                AppUpdateStatus.VERIFYING -> "Verifying update…"
                AppUpdateStatus.READY_TO_INSTALL -> "v${appUpdate.info?.latestVersion.orEmpty()} ready • Tap to install"
                AppUpdateStatus.ERROR -> "Update failed • Tap to retry"
                AppUpdateStatus.IDLE -> "Current: v${BuildConfig.VERSION_NAME} • Tap to check"
            }
            val updateIconTint = when (appUpdate.status) {
                AppUpdateStatus.READY_TO_INSTALL -> Color(0xFF34C759)
                AppUpdateStatus.AVAILABLE, AppUpdateStatus.DOWNLOADING -> AboutTextPrimary
                else -> AboutTextPrimary.copy(alpha = 0.85f)
            }

            AboutCardSection(sectionLabel = "LINKS & SUPPORT") {
                AboutActionRow(
                    icon = Icons.Rounded.SystemUpdate,
                    iconTint = updateIconTint,
                    title = "Check for Updates",
                    subtitle = updateSubtitle,
                    onClick = onCheckForUpdates
                )

                AboutDividerLine()

                AboutActionRow(
                    icon = Icons.Rounded.NewReleases,
                    iconTint = AboutTextPrimary.copy(alpha = 0.85f),
                    title = "What's New",
                    subtitle = "See what changed in v${BuildConfig.VERSION_NAME}",
                    onClick = onOpenPatchNotes
                )

                AboutDividerLine()

                AboutActionRow(
                    icon = Icons.Rounded.Code,
                    title = "GitHub",
                    subtitle = AudraAppInfo.GITHUB_REPO_DISPLAY,
                    onClick = { openUrl(AudraAppInfo.GITHUB_REPO_URL) }
                )

                AboutDividerLine()

                AboutActionRow(
                    icon = Icons.Rounded.LocalCafe,
                    iconTint = KofiCoral,
                    title = "Support me (Pambili ng kape ☕)",
                    subtitle = "Ko-fi or GCash QR — support Audra",
                    onClick = { showCoffeeDialog = true }
                )

                AboutDividerLine()

                AboutActionRow(
                    icon = Icons.Rounded.Email,
                    title = "Support Email",
                    subtitle = AudraAppInfo.SUPPORT_EMAIL,
                    onClick = { openSupportEmail("Audra v${BuildConfig.VERSION_NAME} Support") }
                )
            }
        }

        // Footer
        item {
            Text(
                text = "Made with ♥ by ${AudraAppInfo.DEVELOPER_NAME}",
                style = MaterialTheme.typography.bodySmall,
                color = AboutLabelGray.copy(alpha = 0.78f),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 8.dp)
            )
        }
    }
}

@Composable
private fun AboutCardSection(
    sectionLabel: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Text(
            text = sectionLabel,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.9.sp,
                fontSize = 11.5.sp
            ),
            color = AboutLabelGray,
            modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(AboutCardBg)
        ) {
            content()
        }
    }
}

@Composable
private fun AboutDividerLine() {
    HorizontalDivider(
        color = AboutDivider,
        thickness = 0.7.dp,
        modifier = Modifier.padding(start = 52.dp)
    )
}

@Composable
private fun AboutActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    iconTint: Color = AboutTextPrimary.copy(alpha = 0.88f),
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.5.sp
                ),
                color = AboutTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = AboutLabelGray,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = AboutLabelGray,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun DeveloperSocialsDialog(
    onDismiss: () -> Unit,
    onOpenFacebook: () -> Unit,
    onOpenInstagram: () -> Unit,
    onOpenGitHub: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF141417))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = AudraAppInfo.DEVELOPER_NAME,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp
                    ),
                    color = Color.White
                )
                Text(
                    text = "Creator of Audra · Follow & connect",
                    style = MaterialTheme.typography.bodySmall,
                    color = AboutLabelGray
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF1C1C20))
            ) {
                DeveloperSocialRow(
                    title = "Facebook",
                    subtitle = AudraAppInfo.FACEBOOK_DISPLAY,
                    onClick = onOpenFacebook,
                    iconContent = {
                        FacebookGlyph(modifier = Modifier.size(22.dp))
                    }
                )

                HorizontalDivider(
                    color = AboutDivider,
                    thickness = 0.6.dp,
                    modifier = Modifier.padding(start = 52.dp)
                )

                DeveloperSocialRow(
                    title = "Instagram",
                    subtitle = AudraAppInfo.INSTAGRAM_DISPLAY,
                    onClick = onOpenInstagram,
                    iconContent = {
                        InstagramGlyph(modifier = Modifier.size(22.dp))
                    }
                )

                HorizontalDivider(
                    color = AboutDivider,
                    thickness = 0.6.dp,
                    modifier = Modifier.padding(start = 52.dp)
                )

                DeveloperSocialRow(
                    title = "GitHub",
                    subtitle = AudraAppInfo.GITHUB_PROFILE_DISPLAY,
                    onClick = onOpenGitHub,
                    iconContent = {
                        Icon(
                            imageVector = Icons.Rounded.Code,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.90f),
                            modifier = Modifier.size(21.dp)
                        )
                    }
                )
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF232328))
                    .clickable(onClick = onDismiss)
            ) {
                Text(
                    text = "Close",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun DeveloperSocialRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    iconContent: @Composable () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(24.dp)
        ) {
            iconContent()
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp
                ),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                color = AboutLabelGray,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
            contentDescription = null,
            tint = AboutLabelGray,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun FacebookGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val r = size.minDimension / 2f
        drawCircle(
            color = Color(0xFF1877F2),
            radius = r
        )
        val cx = size.width * 0.54f
        val top = size.height * 0.24f
        val bottom = size.height * 0.88f
        val strokeW = size.minDimension * 0.14f
        val path = Path().apply {
            moveTo(cx, bottom)
            lineTo(cx, size.height * 0.42f)
            quadraticTo(cx, top, size.width * 0.69f, top)
        }
        drawPath(
            path = path,
            color = Color.White,
            style = Stroke(width = strokeW, cap = StrokeCap.Round)
        )
        drawLine(
            color = Color.White,
            start = Offset(size.width * 0.39f, size.height * 0.55f),
            end = Offset(size.width * 0.67f, size.height * 0.55f),
            strokeWidth = strokeW,
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun InstagramGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val inset = size.minDimension * 0.08f
        val boxSize = size.minDimension - inset * 2f
        val strokeW = size.minDimension * 0.095f
        val corner = boxSize * 0.28f
        drawRoundRect(
            color = Color(0xFFE1306C),
            topLeft = Offset(inset, inset),
            size = Size(boxSize, boxSize),
            cornerRadius = CornerRadius(corner, corner),
            style = Stroke(width = strokeW)
        )
        drawCircle(
            color = Color(0xFFE1306C),
            radius = boxSize * 0.23f,
            center = Offset(size.width / 2f, size.height / 2f),
            style = Stroke(width = strokeW)
        )
        drawCircle(
            color = Color(0xFFE1306C),
            radius = boxSize * 0.065f,
            center = Offset(inset + boxSize * 0.76f, inset + boxSize * 0.24f)
        )
    }
}

@Composable
private fun AboutCoffeeSupportDialog(
    onDismiss: () -> Unit,
    onOpenKofi: () -> Unit,
    onOpenGcashQr: () -> Unit,
    onCopyGcashNumber: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF16161A),
        titleContentColor = Color.White,
        textContentColor = Color(0xFFB5B5BC),
        icon = {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(KofiCoral.copy(alpha = 0.16f))
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocalCafe,
                    contentDescription = null,
                    tint = KofiCoral,
                    modifier = Modifier.size(26.dp)
                )
            }
        },
        title = {
            Text(
                text = "Pambili ng kape ☕",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Audra is free and ad-free, built with love by ${AudraAppInfo.DEVELOPER_NAME}. Treating me to a cup of coffee helps keep updates and new features coming!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFB5B5BC)
                )

                // Ko-fi primary button
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(KofiCoral)
                        .clickable(onClick = onOpenKofi)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalCafe,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Buy me a coffee on Ko-fi",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(15.dp)
                    )
                }

                // GCash QR button
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(GcashBlue)
                        .clickable(onClick = onOpenGcashQr)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QrCode2,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Donate via GCash QR",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }

                // Quick Copy GCash Number
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                        .clickable(onClick = onCopyGcashNumber)
                        .padding(horizontal = 14.dp, vertical = 11.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        tint = Color(0xFF60A5FA),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Copy GCash: ${AudraAppInfo.GCASH_NUMBER}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = AboutLabelGray)
            }
        }
    )
}

@Composable
private fun GcashQrDonateDialog(
    onDismiss: () -> Unit,
    onSaveQr: () -> Unit,
    onCopyNumber: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF14161D))
                .border(0.85.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(24.dp))
                .verticalScroll(rememberScrollState())
                .padding(18.dp)
        ) {
            Text(
                text = "GCash QR · Pambili ng kape ☕",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Scan or save the QR code, then upload it in GCash → Scan QR",
                style = MaterialTheme.typography.bodySmall,
                color = AboutLabelGray,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(14.dp))

            // High-resolution GCash QR Image
            Image(
                painter = painterResource(id = R.drawable.gcash_qr),
                contentDescription = "GCash QR Code for ${AudraAppInfo.GCASH_ACCOUNT_NAME}",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 390.dp)
                    .clip(RoundedCornerShape(18.dp))
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Save QR to Gallery button
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(GcashBlue)
                    .clickable(onClick = onSaveQr)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Save QR Code to Gallery",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Copy Mobile Number button
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(0.75.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                    .clickable(onClick = onCopyNumber)
                    .padding(horizontal = 16.dp, vertical = 11.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = null,
                    tint = Color(0xFF60A5FA),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Copy Number: ${AudraAppInfo.GCASH_NUMBER}",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            TextButton(onClick = onDismiss) {
                Text("Close", color = AboutLabelGray)
            }
        }
    }
}

private suspend fun saveGcashQrToGallery(context: Context): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        val bitmap = BitmapFactory.decodeResource(context.resources, R.drawable.gcash_qr)
            ?: return@runCatching false
        val fileName = "Audra_GCash_QR_${System.currentTimeMillis()}.png"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Audra")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@runCatching false
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            } ?: return@runCatching false
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            bitmap.recycle()
            true
        } else {
            @Suppress("DEPRECATION")
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                "Audra"
            ).apply { mkdirs() }
            val dest = File(dir, fileName)
            FileOutputStream(dest).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            bitmap.recycle()
            MediaScannerConnection.scanFile(context, arrayOf(dest.absolutePath), arrayOf("image/png"), null)
            true
        }
    }.getOrDefault(false)
}
