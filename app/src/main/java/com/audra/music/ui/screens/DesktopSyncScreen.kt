package com.audra.music.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.audra.music.data.integrations.CloudAuthOutcome
import com.audra.music.ui.components.AudraBackButton
import com.audra.music.ui.state.AudraUiState
import com.audra.music.ui.theme.LocalAudraPalette

private val SUGGESTED_TASTE_ARTISTS = listOf(
    "Ben&Ben",
    "Cup of Joe",
    "Hev Abi",
    "IV OF SPADES",
    "Arthur Nery",
    "Bruno Mars",
    "Taylor Swift",
    "The Weeknd",
    "SZA",
    "LANY"
)

/**
 * Spotify-style Audra Account & Live Devices screen.
 * Log in with email & password to automatically sync Likes, Playlists & History
 * and enable instant Spotify Connect–style playback switching with Audra Desktop.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DesktopSyncScreen(
    uiState: AudraUiState,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onCloudSignIn: (email: String, password: String, onResult: (CloudAuthOutcome) -> Unit) -> Unit,
    onCloudSignInGoogle: (onLaunchBrowser: (String) -> Unit, onError: (String) -> Unit) -> Unit,
    onCloudSignUp: (
        email: String,
        password: String,
        displayName: String,
        favoriteArtists: List<String>,
        onResult: (CloudAuthOutcome) -> Unit
    ) -> Unit,
    onCloudSignOut: () -> Unit,
    onSyncLibraryNow: () -> Unit,
    onTransferToDevice: (String) -> Unit,
    onPullToPhone: () -> Unit,
    onSetRemoteVolume: (Int) -> Unit
) {
    val palette = LocalAudraPalette.current
    val context = LocalContext.current
    val connect = uiState.audraConnect
    val account = uiState.settings.audraCloudAccount
    val accentGreen = Color(0xFF1ED760)

    var isSignUpMode by remember { mutableStateOf(false) }
    var displayName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var selectedArtists by remember { mutableStateOf<List<String>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var infoMsg by remember { mutableStateOf<String?>(null) }
    var remoteVolSlider by remember(connect.remoteVolume) { mutableFloatStateOf(connect.remoteVolume.toFloat()) }

    val favoriteCount = remember(uiState.tracks) {
        uiState.tracks.count { it.isFavorite && !it.youtubeVideoId.isNullOrBlank() }
    }
    val playlistCount = uiState.customPlaylists.size
    val onlinePc = connect.devices.firstOrNull()

    fun parseHexColor(hex: String): Color = runCatching {
        Color(android.graphics.Color.parseColor(hex))
    }.getOrDefault(accentGreen)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.baseBg)
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 8.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        item {
            Column(modifier = Modifier.padding(horizontal = 18.dp)) {
                AudraBackButton(onClick = onBack)
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = if (account != null) "Audra Account & Devices" else "Sign in to Audra",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp
                    ),
                    color = palette.textPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (account != null) {
                        "Your Likes, Playlists, History, and live Phone ↔ PC playback stay synced automatically."
                    } else {
                        "Use the same email & password on Audra Android and Audra Desktop — no QR codes needed."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        }

        if (account == null) {
            // Spotify-Style Clean Email + Password Log In / Sign Up Card
            item {
                Column(
                    modifier = Modifier
                        .padding(horizontal = 18.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(palette.surfaceBg)
                        .border(0.75.dp, palette.borderColor, RoundedCornerShape(22.dp))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Continue with Google (real system browser PKCE OAuth)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White)
                            .clickable(enabled = !busy) {
                                errorMsg = null
                                infoMsg = null
                                busy = true
                                onCloudSignInGoogle(
                                    { authUrl ->
                                        busy = false
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse(authUrl)).apply {
                                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                }
                                            )
                                        }.onFailure {
                                            errorMsg = "Could not open browser for Google Sign-In."
                                        }
                                    },
                                    { err ->
                                        busy = false
                                        errorMsg = err
                                    }
                                )
                            }
                            .padding(horizontal = 16.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFF3F4F6))
                        ) {
                            Text(
                                text = "G",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Black),
                                color = Color(0xFF4285F4)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Continue with Google",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.Black
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(0.75.dp)
                                .background(palette.borderColor)
                        )
                        Text(
                            text = "OR",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = palette.textSecondary
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(0.75.dp)
                                .background(palette.borderColor)
                        )
                    }

                    // Pill Mode Switcher (Log in | Sign up)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(50))
                            .background(palette.elevatedBg)
                            .padding(4.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .clip(RoundedCornerShape(50))
                                .background(if (!isSignUpMode) palette.textPrimary else Color.Transparent)
                                .clickable {
                                    isSignUpMode = false
                                    errorMsg = null
                                }
                        ) {
                            Text(
                                text = "Log in",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (!isSignUpMode) palette.baseBg else palette.textSecondary
                            )
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .clip(RoundedCornerShape(50))
                                .background(if (isSignUpMode) palette.textPrimary else Color.Transparent)
                                .clickable {
                                    isSignUpMode = true
                                    errorMsg = null
                                    infoMsg = null
                                }
                        ) {
                            Text(
                                text = "Sign up",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (isSignUpMode) palette.baseBg else palette.textSecondary
                            )
                        }
                    }

                    if (!errorMsg.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFEF4444).copy(alpha = 0.14f))
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = Color(0xFFF87171),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = errorMsg!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFFCA5A5)
                            )
                        }
                    }

                    if (!infoMsg.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(accentGreen.copy(alpha = 0.14f))
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = accentGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = infoMsg!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textPrimary
                            )
                        }
                    }

                    if (isSignUpMode) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Display name",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textSecondary
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(palette.elevatedBg)
                                    .border(0.75.dp, palette.borderColor, RoundedCornerShape(14.dp))
                                    .padding(horizontal = 14.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Box(modifier = Modifier.weight(1f)) {
                                    if (displayName.isEmpty()) {
                                        Text(
                                            text = "Your name",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.textSecondary.copy(alpha = 0.65f)
                                        )
                                    }
                                    BasicTextField(
                                        value = displayName,
                                        onValueChange = { displayName = it.take(40) },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary),
                                        cursorBrush = SolidColor(accentGreen),
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }

                    // Email Field
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Email address",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textSecondary
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.elevatedBg)
                                .border(0.75.dp, palette.borderColor, RoundedCornerShape(14.dp))
                                .padding(horizontal = 14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Email,
                                contentDescription = null,
                                tint = palette.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Box(modifier = Modifier.weight(1f)) {
                                if (email.isEmpty()) {
                                    Text(
                                        text = "name@example.com",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.textSecondary.copy(alpha = 0.65f)
                                    )
                                }
                                BasicTextField(
                                    value = email,
                                    onValueChange = { email = it.trim().take(120) },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary),
                                    cursorBrush = SolidColor(accentGreen),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Email,
                                        imeAction = ImeAction.Next
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    // Password Field
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Password",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textSecondary
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.elevatedBg)
                                .border(0.75.dp, palette.borderColor, RoundedCornerShape(14.dp))
                                .padding(horizontal = 14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = palette.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Box(modifier = Modifier.weight(1f)) {
                                if (password.isEmpty()) {
                                    Text(
                                        text = if (isSignUpMode) "At least 6 characters" else "Enter your password",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.textSecondary.copy(alpha = 0.65f)
                                    )
                                }
                                BasicTextField(
                                    value = password,
                                    onValueChange = { password = it.take(72) },
                                    singleLine = true,
                                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary),
                                    cursorBrush = SolidColor(accentGreen),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Password,
                                        imeAction = ImeAction.Done
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Icon(
                                imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Toggle password visibility",
                                tint = palette.textSecondary,
                                modifier = Modifier
                                    .size(20.dp)
                                    .clickable { showPassword = !showPassword }
                            )
                        }
                    }

                    if (isSignUpMode) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Pick artists for your mixes (optional)",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textSecondary
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                verticalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                SUGGESTED_TASTE_ARTISTS.forEach { artist ->
                                    val picked = artist in selectedArtists
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(if (picked) palette.textPrimary else palette.elevatedBg)
                                            .clickable {
                                                selectedArtists = if (picked) {
                                                    selectedArtists - artist
                                                } else {
                                                    (selectedArtists + artist).take(6)
                                                }
                                            }
                                            .padding(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = artist,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (picked) palette.baseBg else palette.textPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    // Primary Submit Pill
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (busy) accentGreen.copy(alpha = 0.6f) else accentGreen)
                            .clickable(enabled = !busy) {
                                errorMsg = null
                                infoMsg = null
                                if (!email.contains("@")) {
                                    errorMsg = "Enter a valid email address."
                                    return@clickable
                                }
                                if (password.length < 6) {
                                    errorMsg = "Password must be at least 6 characters."
                                    return@clickable
                                }
                                busy = true
                                if (isSignUpMode) {
                                    onCloudSignUp(email, password, displayName, selectedArtists) { res ->
                                        busy = false
                                        if (res.ok) {
                                            if (res.needsEmailConfirm) {
                                                infoMsg = res.message ?: "Account created! Confirm your email, then log in."
                                                isSignUpMode = false
                                            } else {
                                                password = ""
                                            }
                                        } else {
                                            errorMsg = res.error ?: "Could not create account."
                                        }
                                    }
                                } else {
                                    onCloudSignIn(email, password) { res ->
                                        busy = false
                                        if (res.ok) {
                                            password = ""
                                        } else {
                                            errorMsg = res.error ?: "Incorrect email or password."
                                        }
                                    }
                                }
                            }
                    ) {
                        if (busy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = Color.Black
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            text = when {
                                busy && isSignUpMode -> "Creating account…"
                                busy -> "Signing in…"
                                isSignUpMode -> "Create account"
                                else -> "Log in"
                            },
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = Color.Black
                        )
                    }
                }
            }
        } else {
            // 1. Signed-In Audra Cloud Account Card
            item {
                Column(
                    modifier = Modifier
                        .padding(horizontal = 18.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(palette.surfaceBg)
                        .border(0.75.dp, accentGreen.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(parseHexColor(account.avatarColor))
                        ) {
                            Text(
                                text = account.displayName.take(1).uppercase(),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black),
                                color = Color.Black
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = account.displayName,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = account.email,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CloudDone,
                                    contentDescription = null,
                                    tint = if (connect.relayConnected) accentGreen else palette.textSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (connect.relayConnected) {
                                        "Audra Cloud Live • $favoriteCount likes · $playlistCount playlists"
                                    } else {
                                        "Connecting to Audra Cloud…"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (connect.relayConnected) accentGreen else palette.textSecondary
                                )
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(50))
                                .background(palette.elevatedBg)
                                .clickable(onClick = onSyncLibraryNow)
                                .padding(horizontal = 12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Sync,
                                contentDescription = null,
                                tint = accentGreen,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Sync Library Now",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = palette.textPrimary
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .height(42.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xFFEF4444).copy(alpha = 0.14f))
                                .clickable(onClick = onCloudSignOut)
                                .padding(horizontal = 16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = null,
                                tint = Color(0xFFEF4444),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Sign out",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFFEF4444)
                            )
                        }
                    }
                }
            }

            // 2. Spotify Connect–Style Live Devices & Sound Switcher
            item {
                val playingOnPc = connect.isControllingRemote
                Column(
                    modifier = Modifier
                        .padding(horizontal = 18.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(palette.surfaceBg)
                        .border(0.75.dp, palette.borderColor, RoundedCornerShape(22.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Live Devices & Sound Output",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary
                    )

                    if (onlinePc != null) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            // This Phone
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (!playingOnPc) accentGreen.copy(alpha = 0.16f) else palette.elevatedBg
                                    )
                                    .border(
                                        width = if (!playingOnPc) 1.dp else 0.75.dp,
                                        color = if (!playingOnPc) accentGreen else palette.borderColor,
                                        shape = RoundedCornerShape(16.dp)
                                    )
                                    .clickable { if (playingOnPc) onPullToPhone() }
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Smartphone,
                                    contentDescription = null,
                                    tint = if (!playingOnPc) accentGreen else palette.textSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "This Phone",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = if (!playingOnPc) "Active output" else "Tap to switch here",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (!playingOnPc) accentGreen else palette.textSecondary
                                )
                            }

                            // Online Windows PC
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (playingOnPc) accentGreen.copy(alpha = 0.16f) else palette.elevatedBg
                                    )
                                    .border(
                                        width = if (playingOnPc) 1.dp else 0.75.dp,
                                        color = if (playingOnPc) accentGreen else palette.borderColor,
                                        shape = RoundedCornerShape(16.dp)
                                    )
                                    .clickable { if (!playingOnPc) onTransferToDevice(onlinePc.deviceId) }
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Computer,
                                    contentDescription = null,
                                    tint = if (playingOnPc) accentGreen else palette.textSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = onlinePc.name,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (playingOnPc) "Active output" else "Tap to play on PC",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (playingOnPc) accentGreen else palette.textSecondary
                                )
                            }
                        }

                        if (playingOnPc) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "${onlinePc.name} Volume",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary
                                    )
                                    Text(
                                        text = "${remoteVolSlider.toInt()}%",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = FontFamily.Monospace
                                        ),
                                        color = accentGreen
                                    )
                                }
                                Slider(
                                    value = remoteVolSlider,
                                    onValueChange = {
                                        remoteVolSlider = it
                                        onSetRemoteVolume(it.toInt())
                                    },
                                    valueRange = 0f..100f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = accentGreen,
                                        activeTrackColor = accentGreen,
                                        inactiveTrackColor = palette.elevatedBg
                                    )
                                )
                            }
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.elevatedBg)
                                .padding(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Computer,
                                contentDescription = null,
                                tint = palette.textSecondary,
                                modifier = Modifier.size(22.dp)
                            )
                            Column {
                                Text(
                                    text = "No Windows PC online yet",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "Open Audra Desktop and log in as ${account.email} — it will connect automatically.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
