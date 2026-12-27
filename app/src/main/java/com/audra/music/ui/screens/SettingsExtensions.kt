package com.audra.music.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CropSquare
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import coil3.compose.AsyncImage
import com.audra.music.data.model.AudraCloudAccountInfo
import com.audra.music.data.model.AutomixPerformanceMode
import com.audra.music.data.model.DownloadNetworkPolicy
import com.audra.music.data.model.ExtendedSettings
import com.audra.music.data.model.LibraryFastScrollMode
import com.audra.music.data.model.LocalMusicLayoutMode
import com.audra.music.data.model.PlaybackTimeStyle
import com.audra.music.data.model.ReplayGainMode
import com.audra.music.data.model.SettingsState
import com.audra.music.ui.components.AudraBackButton
import com.audra.music.ui.state.AudraUiState
import com.audra.music.ui.theme.AudraStrings
import com.audra.music.ui.theme.LocalAudraPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.min
import kotlin.math.roundToInt

enum class SettingsSubPage(val title: String) {
    LOSSLESS("Lossless Audio"),
    DOWNLOADS("Downloads"),
    PLAYBACK("Playback"),
    CONTENT("Content Preferences"),
    PERFORMANCE("Performance"),
    LOCAL_MUSIC("Local Music"),
    STORAGE("Storage"),
    YOUR_DATA("Your data"),
    MISC("Miscellaneous"),
    DIAGNOSTICS("Diagnostics"),
    LANGUAGE("Language")
}

private const val MAX_AVATAR_INPUT_BYTES = 5L * 1024L * 1024L // 5 MB raw input limit
private const val TARGET_AVATAR_BYTES = 65 * 1024             // <= 65 KB compressed (server cap 100 KB)
private const val AVATAR_DIM_PX = 256
private val AVATAR_SWATCHES = listOf("#1ED760", "#38BDF8", "#A78BFA", "#FB7185", "#F59E0B", "#2DD4BF")

private suspend fun compressUriToAvatarJpeg(context: Context, uri: Uri): Pair<ByteArray?, String?> =
    withContext(Dispatchers.IO) {
        runCatching {
            // Check raw input file size <= 5 MB
            val fileSize = context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getLong(0) else -1L
            } ?: -1L
            if (fileSize > MAX_AVATAR_INPUT_BYTES) {
                val mb = String.format(java.util.Locale.US, "%.1f", fileSize / (1024.0 * 1024.0))
                return@withContext null to "Photo is $mb MB — max upload limit is 5 MB."
            }

            // Decode bounds first to prevent OOM on huge camera photos
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
            val origW = boundsOpts.outWidth
            val origH = boundsOpts.outHeight
            if (origW <= 0 || origH <= 0) return@withContext null to "Could not read selected image."

            var sample = 1
            while ((origW / (sample * 2)) >= AVATAR_DIM_PX && (origH / (sample * 2)) >= AVATAR_DIM_PX) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return@withContext null to "Could not decode selected image."

            // Center-crop square and scale to 256x256
            val side = min(decoded.width, decoded.height)
            val x = ((decoded.width - side) / 2).coerceAtLeast(0)
            val y = ((decoded.height - side) / 2).coerceAtLeast(0)
            val cropped = Bitmap.createBitmap(decoded, x, y, side, side)
            if (cropped !== decoded) decoded.recycle()
            val scaled = Bitmap.createScaledBitmap(cropped, AVATAR_DIM_PX, AVATAR_DIM_PX, true)
            if (scaled !== cropped) cropped.recycle()

            // Iteratively compress JPEG until <= 65 KB (free-tier friendly!)
            val qualities = intArrayOf(84, 74, 64, 52, 40)
            var resultBytes = ByteArray(0)
            for (q in qualities) {
                val baos = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, q, baos)
                resultBytes = baos.toByteArray()
                if (resultBytes.size <= TARGET_AVATAR_BYTES) break
            }
            scaled.recycle()

            if (resultBytes.size > 90 * 1024) {
                return@withContext null to "Image could not be compressed under 90 KB. Try a simpler photo."
            }
            resultBytes to null
        }.getOrElse { e ->
            null to (e.message ?: "Failed to process image.")
        }
    }

@Composable
fun EditProfileDialog(
    account: AudraCloudAccountInfo,
    onDismiss: () -> Unit,
    onSave: (
        displayName: String,
        avatarColor: String,
        newAvatarJpeg: ByteArray?,
        removePhoto: Boolean,
        onDone: (Boolean, String?) -> Unit
    ) -> Unit
) {
    val context = LocalContext.current
    val palette = LocalAudraPalette.current
    val scope = rememberCoroutineScope()
    val accentGreen = palette.primaryGlow

    var displayName by remember(account.userId) { mutableStateOf(account.displayName) }
    var avatarColor by remember(account.userId) { mutableStateOf(account.avatarColor.ifBlank { "#1ED760" }) }
    var previewBytes by remember(account.userId) { mutableStateOf<ByteArray?>(null) }
    var previewUrl by remember(account.userId) { mutableStateOf(account.avatarUrl) }
    var removePhoto by remember(account.userId) { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        errorMsg = null
        scope.launch {
            val (bytes, err) = compressUriToAvatarJpeg(context, uri)
            if (bytes != null) {
                previewBytes = bytes
                previewUrl = null
                removePhoto = false
            } else {
                errorMsg = err ?: "Could not process photo."
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        containerColor = palette.surfaceBg,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        shape = RoundedCornerShape(24.dp),
        title = {
            Column {
                Text("Edit profile", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Text(
                    "Syncs live across Phone & Windows PC",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                // Avatar preview
                val badgeBg = runCatching {
                    Color(android.graphics.Color.parseColor(avatarColor))
                }.getOrDefault(accentGreen)

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(badgeBg)
                        .border(1.5.dp, palette.borderColor, CircleShape)
                        .clickable(enabled = !busy) {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                ) {
                    when {
                        previewBytes != null -> {
                            AsyncImage(
                                model = previewBytes,
                                contentDescription = "Profile photo preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        !previewUrl.isNullOrBlank() && !removePhoto -> {
                            AsyncImage(
                                model = previewUrl,
                                contentDescription = account.displayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        else -> {
                            Text(
                                text = displayName.trim().ifBlank { account.displayName }.take(1).uppercase(),
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Black),
                                color = Color.Black
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(palette.chipBg)
                            .border(0.75.dp, palette.borderColor, CircleShape)
                            .clickable(enabled = !busy) {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CameraAlt,
                            contentDescription = null,
                            tint = palette.textPrimary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Upload photo",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                    }

                    if (previewBytes != null || (!previewUrl.isNullOrBlank() && !removePhoto)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0xFFEF4444).copy(alpha = 0.14f))
                                .clickable(enabled = !busy) {
                                    previewBytes = null
                                    previewUrl = null
                                    removePhoto = true
                                }
                                .padding(horizontal = 11.dp, vertical = 7.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                tint = Color(0xFFF87171),
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Remove",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = Color(0xFFF87171)
                            )
                        }
                    }
                }

                Text(
                    text = if (previewBytes != null) {
                        "Compressed to 256×256 • ${(previewBytes!!.size / 1024).coerceAtLeast(1)} KB (ready)"
                    } else {
                        "Max 5 MB • Auto-compressed to 256×256 (≤ 65 KB)"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (previewBytes != null) accentGreen else palette.textSecondary
                )

                if (!errorMsg.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFEF4444).copy(alpha = 0.14f))
                            .border(0.75.dp, Color(0xFFEF4444).copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = errorMsg!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFF87171)
                        )
                    }
                }

                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it.take(40) },
                    label = { Text("Display name (${displayName.length}/40)") },
                    singleLine = true,
                    enabled = !busy,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary,
                        focusedBorderColor = accentGreen,
                        unfocusedBorderColor = palette.borderColor,
                        focusedLabelColor = accentGreen,
                        unfocusedLabelColor = palette.textSecondary
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                // Avatar badge color swatches
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    AVATAR_SWATCHES.forEach { hex ->
                        val col = Color(android.graphics.Color.parseColor(hex))
                        val picked = avatarColor.equals(hex, ignoreCase = true)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(col)
                                .border(
                                    width = if (picked) 2.5.dp else 0.dp,
                                    color = if (picked) palette.textPrimary else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable(enabled = !busy) { avatarColor = hex }
                        ) {
                            if (picked) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = Color.Black,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (!busy && displayName.trim().isNotEmpty()) accentGreen else palette.chipBg)
                    .clickable(enabled = !busy && displayName.trim().isNotEmpty()) {
                        busy = true
                        errorMsg = null
                        onSave(displayName.trim(), avatarColor, previewBytes, removePhoto) { ok, err ->
                            busy = false
                            if (ok) onDismiss() else errorMsg = err ?: "Could not update profile."
                        }
                    }
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                if (busy) {
                    CircularProgressIndicator(
                        color = Color.Black,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Text(
                        text = "Save changes",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (displayName.trim().isNotEmpty()) Color.Black else palette.textSecondary
                    )
                }
            }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onDismiss) {
                Text("Cancel", color = palette.textSecondary)
            }
        }
    )
}

@Composable
fun SettingsSubPageHost(
    page: SettingsSubPage,
    uiState: AudraUiState,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onUpdateSettings: ((SettingsState) -> SettingsState) -> Unit,
    onToggleBitPerfect: (Boolean) -> Unit,
    onToggleGapless: (Boolean) -> Unit,
    onToggleLoudness: (Boolean) -> Unit,
    onSetCrossfadeSeconds: (Int) -> Unit,
    onOpenAudioEngine: () -> Unit,
    onOpenDownloadNetwork: () -> Unit,
    onOpenDownloadsQueue: () -> Unit,
    onRescanLocal: () -> Unit,
    onClearSongCache: () -> Unit,
    onClearImageCache: () -> Unit,
    onOpenRecap: () -> Unit,
    onExportDataJson: () -> String,
    onImportDataJson: (String) -> Unit,
    onResetListeningStats: () -> Unit,
    onBuildDiagnosticLog: () -> String,
    onShowToast: (String) -> Unit,
    onConnectPcLossless: (String, String, (Boolean, String) -> Unit) -> Unit = { _, _, _ -> },
    onDisconnectPcLossless: () -> Unit = {},
    onSignInJellyfin: (String, String, String, (Boolean, String) -> Unit) -> Unit = { _, _, _, _ -> },
    onSignOutJellyfin: () -> Unit = {},
    onStartTidalOAuth: (String) -> Unit = {},
    onSignOutTidal: () -> Unit = {},
    onTestSubsonicServer: (String, String, String, (Boolean, String) -> Unit) -> Unit = { _, _, _, _ -> },
    onDisconnectSubsonicServer: () -> Unit = {},
    onPlayLosslessRadio: (Int) -> Unit = {}
) {
    val context = LocalContext.current
    val palette = LocalAudraPalette.current
    val haptic = LocalHapticFeedback.current
    val settings = uiState.settings
    val ext = settings.extended
    val engine = uiState.audioEngine
    val scope = rememberCoroutineScope()

    var showResetStatsConfirm by remember { mutableStateOf(false) }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch(Dispatchers.IO) {
            runCatching {
                val payload = onExportDataJson()
                context.contentResolver.openOutputStream(uri)?.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            }.onSuccess {
                withContext(Dispatchers.Main) { onShowToast("Exported Audra data backup!") }
            }.onFailure {
                withContext(Dispatchers.Main) { onShowToast("Could not export backup file") }
            }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch(Dispatchers.IO) {
            val content = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            withContext(Dispatchers.Main) {
                if (!content.isNullOrBlank()) onImportDataJson(content)
                else onShowToast("Could not read backup file")
            }
        }
    }

    fun updateExt(block: (ExtendedSettings) -> ExtendedSettings) {
        onUpdateSettings { it.copy(extended = block(it.extended)) }
    }

    if (showResetStatsConfirm) {
        AlertDialog(
            onDismissRequest = { showResetStatsConfirm = false },
            containerColor = palette.surfaceBg,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = { Text("Reset listening stats?", fontWeight = FontWeight.Bold) },
            text = { Text("This clears all Replay / Recap listening history stored on this phone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetStatsConfirm = false
                        onResetListeningStats()
                    }
                ) {
                    Text("Reset", color = Color(0xFFF87171), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetStatsConfirm = false }) {
                    Text("Cancel", color = palette.textPrimary)
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.baseBg)
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 8.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 18.dp)) {
                AudraBackButton(onClick = onBack)
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = page.title,
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.6).sp
                    ),
                    color = palette.textPrimary
                )
            }
        }

        when (page) {
            SettingsSubPage.LOSSLESS -> {
                item {
                    SubCard(sectionLabel = "WHERE LOSSLESS COMES FROM (PRIORITY ORDER)") {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = "Audra checks your connected lossless sources in order and streams/downloads the first true FLAC match. No shared passwords or third-party relays — only your own accounts & legal FLAC sources.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                            val chainText = buildList {
                                add("1. Local Hi-Res")
                                if (ext.pcLosslessEnabled && ext.pcLosslessUrl.isNotBlank()) add("2. PC Wi-Fi FLAC")
                                if (ext.jellyfinEnabled && ext.jellyfinAccessToken.isNotBlank()) add("Jellyfin FLAC")
                                if (ext.subsonicEnabled && ext.subsonicServerUrl.isNotBlank()) add("Navidrome FLAC")
                                if (ext.losslessInternetArchiveEnabled) add("Archive FLAC")
                                add(if (ext.lossyFallbackEnabled) "Fallback: YouTube OPUS 160k" else "Strict: Wait for lossless")
                            }.joinToString("  →  ")
                            Text(
                                text = chainText,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.primaryGlow
                            )
                        }
                        SubDivider()
                        SubSwitchRow(
                            icon = Icons.Rounded.GraphicEq,
                            title = "Lossless audio mode",
                            subtitle = "Prioritize true 16-bit/24-bit FLAC from your connected accounts & local files",
                            checked = ext.losslessAudioEnabled,
                            onCheckedChange = { enabled ->
                                onUpdateSettings {
                                    it.copy(
                                        wifiStreamingQuality = if (enabled) com.audra.music.data.model.StreamQualityPreset.LOSSLESS else it.wifiStreamingQuality,
                                        extended = it.extended.copy(
                                            losslessAudioEnabled = enabled,
                                            downloadQuality = if (enabled) "Lossless" else it.extended.downloadQuality
                                        )
                                    )
                                }
                            }
                        )
                        SubDivider()
                        SubSwitchRow(
                            icon = Icons.Rounded.Tune,
                            title = "Lossy fallback",
                            subtitle = if (ext.lossyFallbackEnabled) {
                                "On · If no lossless source has the song, stream & download OPUS 160k / AAC from YouTube instead"
                            } else {
                                "Off · Downloads wait for a true FLAC source and pause as \"Waiting for lossless\""
                            },
                            checked = ext.lossyFallbackEnabled,
                            onCheckedChange = { v -> updateExt { it.copy(lossyFallbackEnabled = v) } }
                        )
                        SubDivider()
                        SubSwitchRow(
                            icon = Icons.Rounded.Download,
                            title = "OPUS 160k max fallback downloads",
                            subtitle = if (ext.losslessPreferOpusDownloads) {
                                "On · Fallback YouTube downloads use OPUS 160k (48 kHz) instead of AAC 129k"
                            } else {
                                "Off · Fallback YouTube downloads use universal .m4a (AAC 129k)"
                            },
                            checked = ext.losslessPreferOpusDownloads,
                            enabled = ext.losslessAudioEnabled && ext.lossyFallbackEnabled,
                            onCheckedChange = { v -> updateExt { it.copy(losslessPreferOpusDownloads = v) } }
                        )
                        SubDivider()
                        val dlQualities = listOf("Lossless", "High", "Normal")
                        SubSegmentedBlock(
                            icon = Icons.Rounded.FileDownload,
                            title = "Download quality",
                            subtitle = when (ext.downloadQuality) {
                                "Lossless" -> "True FLAC (connected lossless sources) · OPUS 160k fallback"
                                "High" -> "Up to 256 kbps (.m4a universal compatibility)"
                                else -> "128 kbps (.m4a space-saving)"
                            },
                            options = dlQualities,
                            selected = ext.downloadQuality,
                            onSelect = { q -> updateExt { it.copy(downloadQuality = q) } }
                        )
                    }
                }

                // 1. Audra Desktop PC Wi-Fi Lossless Server
                item {
                    var pcUrl by remember(ext.pcLosslessUrl) { mutableStateOf(ext.pcLosslessUrl) }
                    var pcPin by remember(ext.pcLosslessToken) { mutableStateOf(ext.pcLosslessToken) }
                    var pcBusy by remember { mutableStateOf(false) }
                    var pcMsg by remember { mutableStateOf<String?>(null) }
                    var pcOk by remember { mutableStateOf(false) }
                    val isPcConnected = ext.pcLosslessEnabled && ext.pcLosslessUrl.isNotBlank()

                    SubCard(sectionLabel = "1. AUDRA DESKTOP WI-FI LOSSLESS (PC ↔ PHONE)") {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = if (isPcConnected) {
                                    "Connected to ${ext.pcLosslessServerName.ifBlank { ext.pcLosslessUrl }} · Streaming raw bit-exact FLAC from your PC over Wi-Fi."
                                } else {
                                    "Turn on \"Share PC Lossless Library over Wi-Fi\" in Audra Desktop Settings, then paste your PC URL & 6-digit PIN here."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isPcConnected) Color(0xFF34D399) else palette.textSecondary
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedTextField(
                                    value = pcUrl,
                                    onValueChange = { pcUrl = it },
                                    label = { Text("PC URL (http://192.168.x.x:45330)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1.6f),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = palette.textPrimary,
                                        unfocusedTextColor = palette.textPrimary,
                                        focusedBorderColor = palette.primaryGlow,
                                        unfocusedBorderColor = palette.borderColor,
                                        focusedLabelColor = palette.primaryGlow,
                                        unfocusedLabelColor = palette.textSecondary
                                    )
                                )
                                OutlinedTextField(
                                    value = pcPin,
                                    onValueChange = { pcPin = it },
                                    label = { Text("PIN") },
                                    singleLine = true,
                                    modifier = Modifier.weight(0.8f),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = palette.textPrimary,
                                        unfocusedTextColor = palette.textPrimary,
                                        focusedBorderColor = palette.primaryGlow,
                                        unfocusedBorderColor = palette.borderColor,
                                        focusedLabelColor = palette.primaryGlow,
                                        unfocusedLabelColor = palette.textSecondary
                                    )
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = pcMsg ?: if (isPcConnected) "Bit-exact FLAC active" else "Zero cloud cost · Same Wi-Fi / Tailscale",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = when {
                                        pcMsg != null && pcOk -> Color(0xFF34D399)
                                        pcMsg != null && !pcOk -> Color(0xFFF87171)
                                        else -> palette.textSecondary
                                    },
                                    modifier = Modifier.weight(1f),
                                    maxLines = 2
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (isPcConnected) {
                                        TextButton(onClick = onDisconnectPcLossless) {
                                            Text("Disconnect", color = Color(0xFFF87171), fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(palette.primaryGlow)
                                            .clickable(enabled = !pcBusy) {
                                                pcBusy = true
                                                pcMsg = "Connecting to PC…"
                                                onConnectPcLossless(pcUrl, pcPin) { ok, msg ->
                                                    pcBusy = false
                                                    pcOk = ok
                                                    pcMsg = msg
                                                    onShowToast(msg)
                                                }
                                            }
                                            .padding(horizontal = 16.dp, vertical = 9.dp)
                                    ) {
                                        Text(
                                            text = if (pcBusy) "Checking…" else "Connect PC",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = Color.Black
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. Jellyfin Account (Token-Only Auth — password sent ONCE, never stored!)
                item {
                    var jfUrl by remember(ext.jellyfinServerUrl) { mutableStateOf(ext.jellyfinServerUrl) }
                    var jfUser by remember(ext.jellyfinUserName) { mutableStateOf(ext.jellyfinUserName) }
                    var jfPass by remember { mutableStateOf("") }
                    var jfBusy by remember { mutableStateOf(false) }
                    var jfMsg by remember { mutableStateOf<String?>(null) }
                    var jfOk by remember { mutableStateOf(false) }
                    val isJfConnected = ext.jellyfinEnabled && ext.jellyfinAccessToken.isNotBlank()

                    SubCard(sectionLabel = "2. YOUR JELLYFIN ACCOUNT (TOKEN ONLY)") {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = if (isJfConnected) {
                                    "Signed in as ${ext.jellyfinUserName.ifBlank { "Jellyfin User" }} on ${ext.jellyfinServerUrl} · Token stored (password never saved)."
                                } else {
                                    "Your password is sent once to your Jellyfin server to mint an official AccessToken. Audra stores the token, not your password."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isJfConnected) Color(0xFF34D399) else palette.textSecondary
                            )
                            if (!isJfConnected) {
                                OutlinedTextField(
                                    value = jfUrl,
                                    onValueChange = { jfUrl = it },
                                    label = { Text("Jellyfin Server URL (https://jellyfin.example.com)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = palette.textPrimary,
                                        unfocusedTextColor = palette.textPrimary,
                                        focusedBorderColor = palette.primaryGlow,
                                        unfocusedBorderColor = palette.borderColor,
                                        focusedLabelColor = palette.primaryGlow,
                                        unfocusedLabelColor = palette.textSecondary
                                    )
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedTextField(
                                        value = jfUser,
                                        onValueChange = { jfUser = it },
                                        label = { Text("Username") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedTextColor = palette.textPrimary,
                                            unfocusedTextColor = palette.textPrimary,
                                            focusedBorderColor = palette.primaryGlow,
                                            unfocusedBorderColor = palette.borderColor,
                                            focusedLabelColor = palette.primaryGlow,
                                            unfocusedLabelColor = palette.textSecondary
                                        )
                                    )
                                    OutlinedTextField(
                                        value = jfPass,
                                        onValueChange = { jfPass = it },
                                        label = { Text("Password (not saved)") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedTextColor = palette.textPrimary,
                                            unfocusedTextColor = palette.textPrimary,
                                            focusedBorderColor = palette.primaryGlow,
                                            unfocusedBorderColor = palette.borderColor,
                                            focusedLabelColor = palette.primaryGlow,
                                            unfocusedLabelColor = palette.textSecondary
                                        )
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = jfMsg ?: if (isJfConnected) "Bit-exact raw FLAC active" else "Streams static=true raw FLAC",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = when {
                                        jfMsg != null && jfOk -> Color(0xFF34D399)
                                        jfMsg != null && !jfOk -> Color(0xFFF87171)
                                        else -> palette.textSecondary
                                    },
                                    modifier = Modifier.weight(1f),
                                    maxLines = 2
                                )
                                if (isJfConnected) {
                                    TextButton(onClick = onSignOutJellyfin) {
                                        Text("Sign out", color = Color(0xFFF87171), fontWeight = FontWeight.Bold)
                                    }
                                } else {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(palette.primaryGlow)
                                            .clickable(enabled = !jfBusy) {
                                                jfBusy = true
                                                jfMsg = "Signing in & minting token…"
                                                onSignInJellyfin(jfUrl, jfUser, jfPass) { ok, msg ->
                                                    jfBusy = false
                                                    jfOk = ok
                                                    jfMsg = msg
                                                    if (ok) jfPass = ""
                                                    onShowToast(msg)
                                                }
                                            }
                                            .padding(horizontal = 16.dp, vertical = 9.dp)
                                    ) {
                                        Text(
                                            text = if (jfBusy) "Signing in…" else "Connect Jellyfin",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = Color.Black
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Official TIDAL Account (OAuth 2.1 PKCE — browser sign-in, token only!)
                item {
                    var tidalClientIdInput by remember(ext.tidalClientId) { mutableStateOf(ext.tidalClientId) }
                    val isTidalConnected = ext.tidalAccessToken.isNotBlank()

                    SubCard(sectionLabel = "3. YOUR TIDAL ACCOUNT (OFFICIAL OAUTH 2.1)") {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = if (isTidalConnected) {
                                    "Connected as ${ext.tidalUserName.ifBlank { "TIDAL Member" }} via official OAuth 2.1 PKCE (token stored, no password)."
                                } else {
                                    "Connect your existing TIDAL account in your browser using your free TIDAL Developer Client ID (redirect URI: audra://tidal-callback)."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isTidalConnected) Color(0xFF34D399) else palette.textSecondary
                            )
                            if (!isTidalConnected) {
                                OutlinedTextField(
                                    value = tidalClientIdInput,
                                    onValueChange = { tidalClientIdInput = it },
                                    label = { Text("TIDAL Developer Client ID (developer.tidal.com)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = palette.textPrimary,
                                        unfocusedTextColor = palette.textPrimary,
                                        focusedBorderColor = palette.primaryGlow,
                                        unfocusedBorderColor = palette.borderColor,
                                        focusedLabelColor = palette.primaryGlow,
                                        unfocusedLabelColor = palette.textSecondary
                                    )
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (isTidalConnected) "Official TIDAL OAuth linked" else "Opens login.tidal.com securely",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isTidalConnected) {
                                    TextButton(onClick = onSignOutTidal) {
                                        Text("Disconnect", color = Color(0xFFF87171), fontWeight = FontWeight.Bold)
                                    }
                                } else {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(palette.primaryGlow)
                                            .clickable { onStartTidalOAuth(tidalClientIdInput) }
                                            .padding(horizontal = 16.dp, vertical = 9.dp)
                                    ) {
                                        Text(
                                            text = "Connect TIDAL",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = Color.Black
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Navidrome / OpenSubsonic Account
                item {
                    var serverUrl by remember(ext.subsonicServerUrl) { mutableStateOf(ext.subsonicServerUrl) }
                    var username by remember(ext.subsonicUsername) { mutableStateOf(ext.subsonicUsername) }
                    var password by remember(ext.subsonicPassword) { mutableStateOf(ext.subsonicPassword) }
                    var testing by remember { mutableStateOf(false) }
                    var statusText by remember { mutableStateOf<String?>(null) }
                    var statusOk by remember { mutableStateOf(false) }
                    val isSubConnected = ext.subsonicEnabled && ext.subsonicServerUrl.isNotBlank()

                    SubCard(sectionLabel = "4. YOUR NAVIDROME / OPENSUBSONIC ACCOUNT") {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            OutlinedTextField(
                                value = serverUrl,
                                onValueChange = { serverUrl = it },
                                label = { Text("Server URL (e.g. http://192.168.1.5:4533)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = palette.textPrimary,
                                    unfocusedTextColor = palette.textPrimary,
                                    focusedBorderColor = palette.primaryGlow,
                                    unfocusedBorderColor = palette.borderColor,
                                    focusedLabelColor = palette.primaryGlow,
                                    unfocusedLabelColor = palette.textSecondary
                                )
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedTextField(
                                    value = username,
                                    onValueChange = { username = it },
                                    label = { Text("Username") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = palette.textPrimary,
                                        unfocusedTextColor = palette.textPrimary,
                                        focusedBorderColor = palette.primaryGlow,
                                        unfocusedBorderColor = palette.borderColor,
                                        focusedLabelColor = palette.primaryGlow,
                                        unfocusedLabelColor = palette.textSecondary
                                    )
                                )
                                OutlinedTextField(
                                    value = password,
                                    onValueChange = { password = it },
                                    label = { Text("Password") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = palette.textPrimary,
                                        unfocusedTextColor = palette.textPrimary,
                                        focusedBorderColor = palette.primaryGlow,
                                        unfocusedBorderColor = palette.borderColor,
                                        focusedLabelColor = palette.primaryGlow,
                                        unfocusedLabelColor = palette.textSecondary
                                    )
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = statusText ?: if (isSubConnected) {
                                        "Connected · ${ext.subsonicServerUrl}"
                                    } else {
                                        "Streams raw bit-exact FLAC (format=raw)"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = when {
                                        statusText != null && statusOk -> Color(0xFF34D399)
                                        statusText != null && !statusOk -> Color(0xFFF87171)
                                        isSubConnected -> Color(0xFF34D399)
                                        else -> palette.textSecondary
                                    },
                                    modifier = Modifier.weight(1f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (isSubConnected) {
                                        TextButton(onClick = onDisconnectSubsonicServer) {
                                            Text("Sign out", color = Color(0xFFF87171), fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(palette.primaryGlow)
                                            .clickable(enabled = !testing) {
                                                testing = true
                                                statusText = "Testing connection…"
                                                onTestSubsonicServer(serverUrl, username, password) { ok, msg ->
                                                    testing = false
                                                    statusOk = ok
                                                    statusText = msg
                                                    onShowToast(msg)
                                                }
                                            }
                                            .padding(horizontal = 16.dp, vertical = 9.dp)
                                    ) {
                                        Text(
                                            text = if (testing) "Testing…" else "Connect",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = Color.Black
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. Free Legal Lossless Catalog (Internet Archive + Radio Paradise FLAC)
                item {
                    SubCard(sectionLabel = "5. FREE LEGAL LOSSLESS SOURCES (FLAC)") {
                        SubSwitchRow(
                            icon = Icons.Rounded.MusicNote,
                            title = "Internet Archive FLAC in Search",
                            subtitle = "Include free legal 16-bit & 24-bit FLAC recordings in search for lossless streaming & .flac downloads",
                            checked = ext.losslessInternetArchiveEnabled,
                            enabled = ext.losslessAudioEnabled,
                            onCheckedChange = { v -> updateExt { it.copy(losslessInternetArchiveEnabled = v) } }
                        )
                        SubDivider()
                        SubNavRow(
                            icon = Icons.Rounded.Headphones,
                            title = "Radio Paradise — Main Mix",
                            subtitle = "Live free 16-bit / 44.1 kHz CD-quality FLAC stream",
                            trailing = "Play FLAC",
                            onClick = { onPlayLosslessRadio(0) }
                        )
                        SubDivider()
                        SubNavRow(
                            icon = Icons.Rounded.Headphones,
                            title = "Radio Paradise — Mellow Mix",
                            subtitle = "Warm acoustic 16-bit / 44.1 kHz FLAC live stream",
                            trailing = "Play FLAC",
                            onClick = { onPlayLosslessRadio(1) }
                        )
                    }
                }
            }

            SettingsSubPage.DOWNLOADS -> {
                item {
                    SubCard(sectionLabel = "QUALITY & NETWORK") {
                        val qualities = listOf("Lossless", "High", "Normal")
                        SubSegmentedBlock(
                            icon = Icons.Rounded.Download,
                            title = "Download quality",
                            subtitle = when (ext.downloadQuality) {
                                "Lossless" -> "True FLAC (lossless sources) · Max OPUS 160k / 256k (YouTube)"
                                "High" -> "~8 MB per track · crisp 256 kbps (.m4a universal)"
                                else -> "~4 MB per track · space-saving 128 kbps (.m4a)"
                            },
                            options = qualities,
                            selected = ext.downloadQuality,
                            onSelect = { q -> updateExt { it.copy(downloadQuality = q) } }
                        )
                        SubDivider()
                        SubSwitchRow(
                            icon = Icons.Rounded.GraphicEq,
                            title = "OPUS 160k max quality downloads",
                            subtitle = "Use 48 kHz OPUS 160k (instead of 129k AAC) when Download quality is set to Lossless",
                            checked = ext.losslessPreferOpusDownloads,
                            onCheckedChange = { v -> updateExt { it.copy(losslessPreferOpusDownloads = v) } }
                        )
                        SubDivider()
                        SubNavRow(
                            icon = Icons.Rounded.Wifi,
                            title = "Download network",
                            subtitle = settings.downloadNetworkPolicy.subtitle,
                            trailing = settings.downloadNetworkPolicy.label,
                            onClick = onOpenDownloadNetwork
                        )
                        SubDivider()
                        SubNavRow(
                            icon = Icons.Rounded.FolderOpen,
                            title = "Save to",
                            subtitle = "Saved cleanly in Music/Audra (${uiState.downloadedTracks.size} offline songs)",
                            trailing = "Music/Audra",
                            onClick = onOpenDownloadsQueue
                        )
                    }
                }
                item {
                    SubCard(sectionLabel = "FILE ORGANIZATION & AUTOMATION") {
                        val fileTemplates = listOf(
                            "{artist} - {title}",
                            "{albumartist}/{album}/{artist} - {title}"
                        )
                        SubSegmentedBlock(
                            icon = Icons.Rounded.FolderOpen,
                            title = "File and folder template",
                            subtitle = if (ext.fileFolderTemplate == fileTemplates[0]) {
                                "Music/Audra/${ext.fileFolderTemplate}"
                            } else {
                                "Music/Audra/${ext.fileFolderTemplate}"
                            },
                            options = listOf("Music/Audra", "Album folders"),
                            selected = if (ext.fileFolderTemplate == fileTemplates[1]) "Album folders" else "Music/Audra",
                            onSelect = { choice ->
                                updateExt {
                                    it.copy(fileFolderTemplate = if (choice == "Album folders") fileTemplates[1] else fileTemplates[0])
                                }
                            }
                        )
                        SubDivider()
                        val plTemplates = listOf(
                            "{artist} - {title}",
                            "Playlists/{playlist}/{tracknumber} - {artist} - {title}"
                        )
                        SubSegmentedBlock(
                            icon = Icons.Rounded.PlaylistPlay,
                            title = "Playlist template",
                            subtitle = "Music/Audra/${ext.playlistTemplate}",
                            options = listOf("Music/Audra", "Playlist folders"),
                            selected = if (ext.playlistTemplate == plTemplates[1]) "Playlist folders" else "Music/Audra",
                            onSelect = { choice ->
                                updateExt {
                                    it.copy(playlistTemplate = if (choice == "Playlist folders") plTemplates[1] else plTemplates[0])
                                }
                            }
                        )
                        SubDivider()
                        SubSwitchRow(
                            icon = Icons.Rounded.Refresh,
                            title = "Keep playlists updated",
                            subtitle = "Automatically downloads songs newly added to your downloaded playlists",
                            checked = ext.keepPlaylistsUpdated,
                            onCheckedChange = { v -> updateExt { it.copy(keepPlaylistsUpdated = v) } }
                        )
                        SubDivider()
                        SubSwitchRow(
                            icon = Icons.Rounded.AutoAwesome,
                            title = "Download liked songs",
                            subtitle = "Automatically downloads songs you like from now on",
                            checked = ext.downloadLikedSongs,
                            onCheckedChange = { v -> updateExt { it.copy(downloadLikedSongs = v) } }
                        )
                    }
                }
            }

            SettingsSubPage.PLAYBACK -> {
                item {
                    SubCard(sectionLabel = "AUDIO ENGINE & LOUDNESS") {
                        SubSwitchRow(
                            icon = Icons.Rounded.Usb,
                            title = "Bit-Perfect Output",
                            subtitle = if (engine.activeOutputDevice.supportsBitPerfect) {
                                "High-Precision Audio • ${engine.activeOutputDevice.name}"
                            } else {
                                "Connect a USB-C DAC or Hi-Res Bluetooth (LHDCv5 / LDAC)"
                            },
                            checked = engine.bitPerfectEnabled,
                            enabled = engine.activeOutputDevice.supportsBitPerfect,
                            onCheckedChange = onToggleBitPerfect
                        )
                        SubDivider()
                        SubSwitchRow(
                            icon = Icons.Rounded.SkipNext,
                            title = "Gapless playback",
                            subtitle = "Zero silence between continuous album tracks",
                            checked = engine.gaplessPlayback,
                            onCheckedChange = onToggleGapless
                        )
                        SubDivider()
                        SubSwitchRow(
                            icon = Icons.Rounded.GraphicEq,
                            title = "Loudness normalization",
                            subtitle = "Levels every track to the same loudness",
                            checked = engine.loudnessNormalization,
                            onCheckedChange = onToggleLoudness
                        )
                        SubDivider()
                        SubSegmentedBlock(
                            icon = Icons.Rounded.GraphicEq,
                            title = "ReplayGain",
                            subtitle = "Normalize local files using embedded ReplayGain tags. Automatically bypassed during Bit-Perfect playback.",
                            options = ReplayGainMode.entries.map { it.label },
                            selected = ext.replayGainMode.label,
                            onSelect = { lbl ->
                                val mode = ReplayGainMode.entries.find { it.label == lbl } ?: ReplayGainMode.OFF
                                updateExt { it.copy(replayGainMode = mode) }
                            }
                        )
                        SubDivider()
                        SubSwitchRow(
                            icon = Icons.Rounded.Headphones,
                            title = "Spatial audio",
                            subtitle = "Hardware virtualizer widening stereo tracks (bypassed in Bit-Perfect)",
                            checked = ext.spatialAudio,
                            onCheckedChange = { v -> updateExt { it.copy(spatialAudio = v) } }
                        )
                        SubDivider()
                        SubNavRow(
                            icon = Icons.Rounded.Equalizer,
                            title = "Equalizer",
                            subtitle = "Tone, 10-band DSP EQ, presets & balance",
                            trailing = engine.activePreset,
                            onClick = onOpenAudioEngine
                        )
                    }
                }
                item {
                    SubCard(sectionLabel = "TRANSITIONS & QUEUE BEHAVIOR") {
                        SubSwitchRow(
                            icon = Icons.Rounded.Shuffle,
                            title = "Play resets shuffle",
                            subtitle = "Off: keeps shuffle as left. On: Play on an album or playlist turns shuffle off so it plays in order.",
                            checked = ext.playResetsShuffle,
                            onCheckedChange = { v -> updateExt { it.copy(playResetsShuffle = v) } }
                        )
                        SubDivider()
                        SubSwitchRow(
                            icon = Icons.Rounded.QueueMusic,
                            title = "Continue to next album",
                            subtitle = "When an album finishes, automatically play the next album before Autoplay",
                            checked = ext.continueToNextAlbum,
                            onCheckedChange = { v -> updateExt { it.copy(continueToNextAlbum = v) } }
                        )
                        SubDivider()
                        SubSliderRow(
                            icon = Icons.Rounded.GraphicEq,
                            title = "Crossfade",
                            subtitle = "Smoothly blends one track into the next",
                            valueLabel = if (engine.crossfadeSeconds == 0) "Off" else "${engine.crossfadeSeconds}s",
                            value = engine.crossfadeSeconds.toFloat(),
                            valueRange = 0f..12f,
                            steps = 11,
                            onValueChange = { onSetCrossfadeSeconds(it.roundToInt()) }
                        )
                        SubDivider()
                        SubSliderRow(
                            icon = Icons.Rounded.Timer,
                            title = "Fade on play, pause & skip",
                            subtitle = "Smoothly ramps volume when starting, pausing, or skipping tracks",
                            valueLabel = if (ext.fadeOnPlayPauseMs == 0) "Off" else "${ext.fadeOnPlayPauseMs}ms",
                            value = ext.fadeOnPlayPauseMs.toFloat(),
                            valueRange = 0f..1000f,
                            steps = 9,
                            onValueChange = { v -> updateExt { it.copy(fadeOnPlayPauseMs = (v / 100f).roundToInt() * 100) } }
                        )
                        SubDivider()
                        SubSwitchRow(
                            icon = Icons.Rounded.AutoAwesome,
                            title = "Automix [BETA]",
                            subtitle = "Times and blends track transitions automatically",
                            checked = ext.automixEnabled,
                            onCheckedChange = { v -> updateExt { it.copy(automixEnabled = v) } }
                        )
                        SubDivider()
                        SubSwitchRow(
                            icon = Icons.Rounded.SkipNext,
                            title = "Skip silence",
                            subtitle = "ExoPlayer trims silent gaps longer than a second",
                            checked = ext.skipSilence,
                            onCheckedChange = { v -> updateExt { it.copy(skipSilence = v) } }
                        )
                        SubDivider()
                        SubSwitchRow(
                            icon = Icons.Rounded.Bedtime,
                            title = "Fade out before pausing",
                            subtitle = "Gradually lowers volume over the final 30 seconds of Sleep Timer",
                            checked = ext.fadeOutBeforePausing,
                            onCheckedChange = { v -> updateExt { it.copy(fadeOutBeforePausing = v) } }
                        )
                    }
                }
            }

            SettingsSubPage.CONTENT -> {
                item {
                    SubCard(sectionLabel = "MUSIC & VIDEO PREFERENCES") {
                        SubSwitchRow(
                            icon = Icons.Rounded.MusicNote,
                            title = "Prefer music-only version",
                            subtitle = "Prioritizes official audio songs in Search & Radio (Off includes YouTube videos alongside songs)",
                            checked = ext.preferMusicOnly,
                            onCheckedChange = { v -> updateExt { it.copy(preferMusicOnly = v) } }
                        )
                        SubDivider()
                        SubSwitchRow(
                            icon = Icons.Rounded.VideocamOff,
                            title = "Hide videos from Home",
                            subtitle = "Hides video-only items on Home while keeping them in Search and Artists",
                            checked = ext.hideVideosFromHome,
                            onCheckedChange = { v -> updateExt { it.copy(hideVideosFromHome = v) } }
                        )
                        SubDivider()
                        SubSwitchRow(
                            icon = Icons.Rounded.CropSquare,
                            title = "Square video thumbnails",
                            subtitle = "Show music videos as 1:1 square artwork everywhere",
                            checked = ext.squareVideoThumbnails,
                            onCheckedChange = { v -> updateExt { it.copy(squareVideoThumbnails = v) } }
                        )
                    }
                }
            }

            SettingsSubPage.PERFORMANCE -> {
                item {
                    SubCard(sectionLabel = "DISPLAY & RENDERING") {
                        SubSwitchRow(
                            icon = Icons.Rounded.Speed,
                            title = "High performance mode",
                            subtitle = "Requests up to 120 Hz display refresh rate and enables full animations & blur",
                            checked = ext.highPerformanceMode,
                            onCheckedChange = { v ->
                                onUpdateSettings {
                                    it.copy(
                                        smoothAlbumTransitions = if (v) true else it.smoothAlbumTransitions,
                                        animatedPlayButton = if (v) true else it.animatedPlayButton,
                                        pageTransitionsEnabled = if (v) true else it.pageTransitionsEnabled,
                                        extended = it.extended.copy(
                                            highPerformanceMode = v,
                                            reduceAnimation = if (v) false else it.extended.reduceAnimation,
                                            reduceDynamicBlur = if (v) false else it.extended.reduceDynamicBlur
                                        )
                                    )
                                }
                            }
                        )
                    }
                }
            }

            SettingsSubPage.LOCAL_MUSIC -> {
                item {
                    SubCard(sectionLabel = "SCANNING & FILTERS") {
                        SubNavRow(
                            icon = Icons.Rounded.FolderOpen,
                            title = "Rescan local music library",
                            subtitle = if (uiState.localTrackCount > 0) {
                                "${uiState.localTrackCount} local audio tracks found • Tap to rescan"
                            } else {
                                "Scan device folders for FLAC, WAV, MP3 & AAC files"
                            },
                            trailing = if (uiState.isScanningLocal) "Scanning…" else "Rescan",
                            onClick = onRescanLocal
                        )
                        SubDivider()
                        SubSegmentedBlock(
                            icon = Icons.Rounded.ViewList,
                            title = "Library category layout",
                            subtitle = "Display Library categories as pill cards (Menu) or underline tabs",
                            options = LocalMusicLayoutMode.entries.map { it.label },
                            selected = ext.localMusicLayout.label,
                            onSelect = { lbl ->
                                val m = LocalMusicLayoutMode.entries.find { it.label == lbl } ?: LocalMusicLayoutMode.MENU
                                updateExt { it.copy(localMusicLayout = m) }
                            }
                        )
                        SubDivider()
                        SubSwitchRow(
                            icon = Icons.Rounded.FilterList,
                            title = "Filter non-music audio",
                            subtitle = "Hides ringtones, notifications, call recordings, WhatsApp voice notes & alarms",
                            checked = ext.filterNonMusicAudio,
                            onCheckedChange = { v -> updateExt { it.copy(filterNonMusicAudio = v) } }
                        )
                        SubDivider()
                        SubSliderRow(
                            icon = Icons.Rounded.Schedule,
                            title = "Ignore short audio",
                            subtitle = if (ext.ignoreShortAudioSec == 0) "Include all durations" else "Shorter than ${ext.ignoreShortAudioSec}s",
                            valueLabel = if (ext.ignoreShortAudioSec == 0) "Off" else "${ext.ignoreShortAudioSec}s",
                            value = ext.ignoreShortAudioSec.toFloat(),
                            valueRange = 0f..60f,
                            steps = 11,
                            onValueChange = { v -> updateExt { it.copy(ignoreShortAudioSec = (v / 5f).roundToInt() * 5) } }
                        )
                        SubDivider()
                        SubSwitchRow(
                            icon = Icons.Rounded.FolderOff,
                            title = "Skip .nomedia folders",
                            subtitle = "Ignore folders containing a .nomedia file during scans",
                            checked = ext.skipNomediaFolders,
                            onCheckedChange = { v -> updateExt { it.copy(skipNomediaFolders = v) } }
                        )
                    }
                }
            }

            SettingsSubPage.STORAGE -> {
                item {
                    SubCard(sectionLabel = "AUDIO & ARTWORK CACHES") {
                        SubSwitchRow(
                            icon = Icons.Rounded.FolderOpen,
                            title = "Show cached songs folder",
                            subtitle = "Adds a Cached songs shortcut in Library → Folders (${uiState.prefetchedVideoIds.size} cached)",
                            checked = ext.showCachedSongsFolder,
                            onCheckedChange = { v -> updateExt { it.copy(showCachedSongsFolder = v) } }
                        )
                        SubDivider()
                        SubSliderRow(
                            icon = Icons.Rounded.Storage,
                            title = "Song cache limit",
                            subtitle = "Keeps streamed audio on disk for instant seeking and replays",
                            valueLabel = if (ext.songCacheLimitMb >= 1024) {
                                String.format(java.util.Locale.US, "%.1f GB", ext.songCacheLimitMb / 1024f)
                            } else "${ext.songCacheLimitMb} MB",
                            value = ext.songCacheLimitMb.toFloat(),
                            valueRange = 128f..2048f,
                            steps = 14,
                            onValueChange = { v -> updateExt { it.copy(songCacheLimitMb = (v / 128f).roundToInt() * 128) } }
                        )
                        SubDivider()
                        SubNavRow(
                            icon = Icons.Rounded.DeleteOutline,
                            title = "Clear song cache",
                            subtitle = "Frees space used by cached audio streams",
                            trailing = "Clear",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onClearSongCache()
                            }
                        )
                        SubDivider()
                        SubNavRow(
                            icon = Icons.Rounded.DeleteOutline,
                            title = "Clear image cache",
                            subtitle = "Frees space used by cached album artwork",
                            trailing = "Clear",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onClearImageCache()
                            }
                        )
                    }
                }
            }

            SettingsSubPage.YOUR_DATA -> {
                item {
                    val likedCount = remember(uiState.tracks) { uiState.tracks.count { it.isFavorite } }
                    val topGenres = remember(uiState.history, uiState.tracks, ext.workOutGenres) {
                        if (!ext.workOutGenres) emptyList()
                        else AudraStrings.inferGenres(uiState.history.ifEmpty { uiState.tracks.filter { it.isFavorite } })
                    }
                    SubCard(sectionLabel = "LISTENING SNAPSHOT") {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            listOf(
                                "Liked" to "$likedCount",
                                "Playlists" to "${uiState.customPlaylists.size}",
                                "Played" to "${uiState.history.size}"
                            ).forEach { (lbl, num) ->
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(palette.elevatedBg)
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = num,
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black),
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = lbl,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary
                                    )
                                }
                            }
                        }
                        if (topGenres.isNotEmpty()) {
                            SubDivider()
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                Text(
                                    text = "TOP GENRES (AUTO-DETECTED)",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 0.7.sp
                                    ),
                                    color = palette.textSecondary
                                )
                                topGenres.forEach { (genre, pct) ->
                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Row(
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = genre,
                                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = palette.textPrimary
                                            )
                                            Text(
                                                text = "$pct%",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.textSecondary
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(5.dp)
                                                .clip(CircleShape)
                                                .background(palette.elevatedBg)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(fraction = (pct / 100f).coerceIn(0.08f, 1f))
                                                    .height(5.dp)
                                                    .clip(CircleShape)
                                                    .background(palette.primaryGlow)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                item {
                    SubCard(sectionLabel = "BACKUP & RECAP") {
                        SubNavRow(
                            icon = Icons.Rounded.GraphicEq,
                            title = "Audra Recap / Replay",
                            subtitle = "Your top songs, artists, albums and shareable story cards",
                            trailing = "Open",
                            onClick = onOpenRecap
                        )
                        SubDivider()
                        SubSwitchRow(
                            icon = Icons.Rounded.AutoAwesome,
                            title = "Work out genres",
                            subtitle = "Categorizes your top artists into genres in Listening Snapshot",
                            checked = ext.workOutGenres,
                            onCheckedChange = { v -> updateExt { it.copy(workOutGenres = v) } }
                        )
                        SubDivider()
                        SubNavRow(
                            icon = Icons.Rounded.FileUpload,
                            title = "Export data",
                            subtitle = "Settings, EQ, likes, playlists and listening history as JSON",
                            trailing = "JSON",
                            onClick = { exportJsonLauncher.launch("audra-backup.json") }
                        )
                        SubDivider()
                        SubNavRow(
                            icon = Icons.Rounded.FileDownload,
                            title = "Import data",
                            subtitle = "Restores settings, EQ, likes, playlists & history from JSON",
                            trailing = "Import",
                            onClick = { importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }
                        )
                        SubDivider()
                        SubNavRow(
                            icon = Icons.Rounded.RestartAlt,
                            title = "Reset listening stats",
                            subtitle = "Clears all Replay / Recap stats locally & in Audra Cloud",
                            trailing = "Reset",
                            onClick = { showResetStatsConfirm = true }
                        )
                    }
                }
            }

            SettingsSubPage.MISC -> {
                item {
                    SubCard(sectionLabel = "QUEUE & PLAYER BEHAVIOR") {
                        SubSwitchRow(
                            icon = Icons.Rounded.Repeat,
                            title = "Don't repeat songs in current session",
                            subtitle = "AutoPlay won't suggest a song already played this session",
                            checked = ext.dontRepeatInSession,
                            onCheckedChange = { v -> updateExt { it.copy(dontRepeatInSession = v) } }
                        )
                        SubDivider()
                        SubSwitchRow(
                            icon = Icons.Rounded.PowerSettingsNew,
                            title = "Stop music on close from recents",
                            subtitle = "Stops playback immediately when Audra is swiped away from recent apps",
                            checked = ext.stopMusicOnCloseFromRecents,
                            onCheckedChange = { v -> updateExt { it.copy(stopMusicOnCloseFromRecents = v) } }
                        )
                        SubDivider()
                        SubSwitchRow(
                            icon = Icons.Rounded.Fullscreen,
                            title = "Hide status bar in player",
                            subtitle = "Hides clock, battery & notifications while Now Playing is expanded",
                            checked = ext.hideStatusBarInPlayer,
                            onCheckedChange = { v -> updateExt { it.copy(hideStatusBarInPlayer = v) } }
                        )
                        SubDivider()
                        SubSwitchRow(
                            icon = Icons.Rounded.History,
                            title = "Show queue history",
                            subtitle = "Shows up to 25 previously played songs above Now Playing in the queue",
                            checked = ext.showQueueHistory,
                            onCheckedChange = { v -> updateExt { it.copy(showQueueHistory = v) } }
                        )
                        SubDivider()
                        SubSwitchRow(
                            icon = Icons.Rounded.VisibilityOff,
                            title = "Hide Song Status",
                            subtitle = "Hides the source pill at the top of Now Playing",
                            checked = ext.hideSongStatus,
                            onCheckedChange = { v ->
                                onUpdateSettings {
                                    it.copy(
                                        showSourcePillInPlayer = !v,
                                        extended = it.extended.copy(hideSongStatus = v)
                                    )
                                }
                            }
                        )
                        SubDivider()
                        SubSwitchRow(
                            icon = Icons.Rounded.Schedule,
                            title = "Show total duration",
                            subtitle = "Shows full track length instead of remaining countdown",
                            checked = settings.playbackTimeStyle != PlaybackTimeStyle.ELAPSED_REMAINING,
                            onCheckedChange = { showTotal ->
                                onUpdateSettings {
                                    it.copy(
                                        playbackTimeStyle = if (showTotal) PlaybackTimeStyle.ELAPSED_TOTAL else PlaybackTimeStyle.ELAPSED_REMAINING
                                    )
                                }
                            }
                        )
                        SubDivider()
                        SubSwitchRow(
                            icon = Icons.Rounded.GraphicEq,
                            title = "Show stats for nerds",
                            subtitle = "Codec, bitrate and sample rate badge on player & lists",
                            checked = settings.showBitrateBadges,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(showBitrateBadges = v) } }
                        )
                    }
                }
            }

            SettingsSubPage.DIAGNOSTICS -> {
                item {
                    SubCard(sectionLabel = "TROUBLESHOOTING") {
                        SubNavRow(
                            icon = Icons.Rounded.Memory,
                            title = "Export diagnostic log",
                            subtitle = "Share a privacy-safe report of audio path, version & sync status (no tokens)",
                            trailing = "Share",
                            onClick = {
                                runCatching {
                                    val report = onBuildDiagnosticLog()
                                    val dir = File(context.cacheDir, "diagnostics").apply { mkdirs() }
                                    val logFile = File(dir, "audra-diagnostics.txt").apply { writeText(report) }
                                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", logFile)
                                    val share = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "Audra Diagnostic Log")
                                        putExtra(Intent.EXTRA_TEXT, report)
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(share, "Export diagnostic log"))
                                }.onFailure {
                                    val shareText = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "Audra Diagnostic Log")
                                        putExtra(Intent.EXTRA_TEXT, onBuildDiagnosticLog())
                                    }
                                    runCatching { context.startActivity(Intent.createChooser(shareText, "Export diagnostic log")) }
                                        .onFailure { onShowToast("Could not open share sheet") }
                                }
                            }
                        )
                    }
                }
            }

            SettingsSubPage.LANGUAGE -> {
                item {
                    val languages = listOf("English", "Filipino", "Español", "日本語", "한국어")
                    SubCard(sectionLabel = "APP LANGUAGE") {
                        languages.forEachIndexed { idx, lang ->
                            val selected = ext.appLanguage == lang
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        updateExt { it.copy(appLanguage = lang) }
                                        onShowToast("Language set to $lang")
                                    }
                                    .padding(horizontal = 16.dp, vertical = 15.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Language,
                                    contentDescription = null,
                                    tint = if (selected) palette.primaryGlow else palette.textPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Text(
                                    text = lang,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    color = palette.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected",
                                        tint = palette.primaryGlow,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            if (idx < languages.lastIndex) SubDivider()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SubCard(
    sectionLabel: String? = null,
    content: @Composable () -> Unit
) {
    val palette = LocalAudraPalette.current
    Column(modifier = Modifier.padding(horizontal = 18.dp)) {
        if (!sectionLabel.isNullOrBlank()) {
            Text(
                text = sectionLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp
                ),
                color = palette.textSecondary,
                modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(palette.surfaceBg)
                .border(0.75.dp, palette.borderColor, RoundedCornerShape(20.dp))
        ) {
            content()
        }
    }
}

@Composable
private fun SubDivider() {
    HorizontalDivider(
        color = LocalAudraPalette.current.dividerColor,
        thickness = 0.6.dp,
        modifier = Modifier.padding(start = 52.dp, end = 16.dp)
    )
}

@Composable
private fun SubNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    trailing: String? = null,
    onClick: () -> Unit
) {
    val palette = LocalAudraPalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Icon(icon, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        }
        if (!trailing.isNullOrBlank()) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = trailing,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
                maxLines = 1
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = palette.textSecondary,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun SubSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalAudraPalette.current
    val haptic = LocalHapticFeedback.current

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCheckedChange(!checked)
            }
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (enabled) palette.textPrimary else palette.textSecondary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                color = if (enabled) palette.textPrimary else palette.textSecondary
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        AudraIosSwitch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun SubSegmentedBlock(
    icon: ImageVector,
    title: String,
    subtitle: String,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit
) {
    val palette = LocalAudraPalette.current
    val haptic = LocalHapticFeedback.current
    val activeBg = if (palette.isLight) Color(0xFF111114) else Color.White
    val activeFg = if (palette.isLight) Color.White else Color.Black

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(icon, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.padding(top = 2.dp).size(22.dp))
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium), color = palette.textPrimary)
                Spacer(modifier = Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .clip(CircleShape)
                .background(palette.elevatedBg)
                .padding(3.dp)
        ) {
            options.forEach { opt ->
                val isSel = opt == selected
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(if (isSel) activeBg else Color.Transparent)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(opt)
                        }
                ) {
                    Text(
                        text = opt,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (isSel) activeFg else palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun SubSliderRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    onValueChange: (Float) -> Unit
) {
    val palette = LocalAudraPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium), color = palette.textPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = palette.primaryGlow
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = palette.primaryGlow,
                activeTrackColor = palette.primaryGlow,
                inactiveTrackColor = palette.dividerColor
            ),
            modifier = Modifier.padding(start = 32.dp)
        )
    }
}
