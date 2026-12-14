package com.audra.music.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.PersonOutline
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.audra.music.BuildConfig
import com.audra.music.R
import com.audra.music.data.AudraAppInfo

private val AboutBg = Color(0xFF000000)
private val AboutCardBg = Color(0xFF161618)
private val AboutDivider = Color(0xFF26262A)
private val AboutLabelGray = Color(0xFF8E8E93)

@Composable
fun AboutScreen(
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var showCoffeeDialog by remember { mutableStateOf(false) }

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

    if (showCoffeeDialog) {
        AboutCoffeeSupportDialog(
            onDismiss = { showCoffeeDialog = false },
            onOpenBuyMeACoffee = {
                showCoffeeDialog = false
                openUrl(AudraAppInfo.BUY_ME_A_COFFEE_URL)
            },
            onCopyGcash = { number ->
                copyText("GCash number", number)
            },
            onContactEmail = {
                showCoffeeDialog = false
                openSupportEmail("Audra — Pambili ng Kape Support")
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
                        .background(Color(0xFF141416))
                        .border(0.8.dp, Color(0xFF28282C), CircleShape)
                        .clickable(onClick = onBack)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Back",
                        tint = Color.White,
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
                    color = Color.White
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
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.09f))
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White.copy(alpha = 0.88f)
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
                    subtitle = "Creator & Lead Developer",
                    onClick = { openUrl(AudraAppInfo.GITHUB_PROFILE_URL) }
                )
            }
        }

        // Links & Support Card
        item {
            AboutCardSection(sectionLabel = "LINKS & SUPPORT") {
                AboutActionRow(
                    icon = Icons.Rounded.Code,
                    title = "GitHub",
                    subtitle = AudraAppInfo.GITHUB_REPO_DISPLAY,
                    onClick = { openUrl(AudraAppInfo.GITHUB_REPO_URL) }
                )

                AboutDividerLine()

                AboutActionRow(
                    icon = Icons.Rounded.LocalCafe,
                    iconTint = Color(0xFFFFDD00),
                    title = "Support me (Pambili ng kape ☕)",
                    subtitle = "Buy me a coffee to support Audra",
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
    iconTint: Color = Color.White.copy(alpha = 0.88f),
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
                color = Color.White,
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
private fun AboutCoffeeSupportDialog(
    onDismiss: () -> Unit,
    onOpenBuyMeACoffee: () -> Unit,
    onCopyGcash: (String) -> Unit,
    onContactEmail: () -> Unit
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
                    .background(Color(0xFFFFDD00).copy(alpha = 0.16f))
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocalCafe,
                    contentDescription = null,
                    tint = Color(0xFFFFDD00),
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
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Audra is free and ad-free, built with love by ${AudraAppInfo.DEVELOPER_NAME}. If you enjoy using Audra, treating me to a cup of coffee helps keep updates and new features coming!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFB5B5BC)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFFFFDD00))
                        .clickable(onClick = onOpenBuyMeACoffee)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalCafe,
                        contentDescription = null,
                        tint = Color.Black,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Buy me a coffee",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.Black
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        tint = Color.Black.copy(alpha = 0.75f),
                        modifier = Modifier.size(15.dp)
                    )
                }

                if (AudraAppInfo.GCASH_NUMBER.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF007DFE).copy(alpha = 0.18f))
                            .border(0.85.dp, Color(0xFF007DFE).copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                            .clickable { onCopyGcash(AudraAppInfo.GCASH_NUMBER) }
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
                            text = "Copy GCash (${AudraAppInfo.GCASH_NUMBER})",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.07f))
                        .clickable(onClick = onContactEmail)
                        .padding(horizontal = 14.dp, vertical = 11.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Email,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Email for GCash / Maya",
                        style = MaterialTheme.typography.labelLarge,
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
