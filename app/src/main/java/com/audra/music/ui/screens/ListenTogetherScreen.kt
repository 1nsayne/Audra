package com.audra.music.ui.screens

import android.content.Intent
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
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.audra.music.data.model.ListenTogetherState
import com.audra.music.ui.components.AudraBackButton
import com.audra.music.ui.theme.AudraAccentEmerald
import com.audra.music.ui.theme.AudraAccentYtRed
import com.audra.music.ui.theme.LocalAudraPalette

private val LtBg: Color
    @Composable get() = LocalAudraPalette.current.baseBg
private val LtCardBg: Color
    @Composable get() = LocalAudraPalette.current.surfaceBg
private val LtChipBg: Color
    @Composable get() = LocalAudraPalette.current.chipBg
private val LtBorder: Color
    @Composable get() = LocalAudraPalette.current.borderColor
private val LtTextPrimary: Color
    @Composable get() = LocalAudraPalette.current.textPrimary
private val LtGray: Color
    @Composable get() = LocalAudraPalette.current.textSecondary

@Composable
fun ListenTogetherScreen(
    state: ListenTogetherState,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onCreateRoom: () -> Unit,
    onJoinRoom: (String) -> Unit,
    onLeaveRoom: () -> Unit,
    onCopiedNotice: (String) -> Unit
) {
    val palette = LocalAudraPalette.current
    val primaryBtnBg = if (palette.isLight) Color(0xFF111114) else Color.White
    val primaryBtnFg = if (palette.isLight) Color.White else Color.Black
    val liveGreen = if (palette.isLight) Color(0xFF137A37) else AudraAccentEmerald
    var joinCode by remember { mutableStateOf("") }
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(LtBg)
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 10.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Header
        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                AudraBackButton(onClick = onBack)

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Listen together",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.6).sp
                    ),
                    color = LtTextPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Share a room code and play the same music, in time.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LtGray
                )
            }
        }

        if (state.isActive) {
            // Active Room Status Card
            item {
                Column(
                    modifier = Modifier
                        .padding(horizontal = 18.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(LtCardBg)
                        .border(0.85.dp, liveGreen.copy(alpha = 0.4f), RoundedCornerShape(22.dp))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(liveGreen)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (state.isHost) "HOSTING LIVE" else "SYNCED LISTENER",
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.9.sp),
                                color = liveGreen
                            )
                        }
                        Text(
                            text = "${state.peers.size} in room",
                            style = MaterialTheme.typography.bodySmall,
                            color = LtGray
                        )
                    }

                    // Big Shareable Room Code
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(LtChipBg)
                            .padding(vertical = 18.dp)
                    ) {
                        Text(
                            text = "ROOM CODE",
                            style = MaterialTheme.typography.labelSmall,
                            color = LtGray
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = state.roomCode.chunked(3).joinToString("-"),
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 3.sp
                            ),
                            color = LtTextPrimary
                        )
                    }

                    // Copy & Share buttons
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(primaryBtnBg)
                                .clickable {
                                    clipboard.setText(AnnotatedString(state.roomCode))
                                    onCopiedNotice("Copied room code ${state.roomCode}")
                                }
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = primaryBtnFg, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy code", style = MaterialTheme.typography.labelLarge, color = primaryBtnFg)
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(LtChipBg)
                                .border(0.75.dp, LtBorder, RoundedCornerShape(13.dp))
                                .clickable {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            "Join my Audra Listen Together room! Open Audra → Settings → Listen together and enter code: ${state.roomCode}"
                                        )
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Share Audra room code"))
                                }
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, tint = LtTextPrimary, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share", style = MaterialTheme.typography.labelLarge, color = LtTextPrimary)
                        }
                    }

                    // Live status & synced track
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = LtTextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = state.statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = LtTextPrimary
                        )
                    }

                    // Leave button
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(AudraAccentYtRed.copy(alpha = 0.14f))
                            .border(0.75.dp, AudraAccentYtRed.copy(alpha = 0.35f), RoundedCornerShape(13.dp))
                            .clickable(onClick = onLeaveRoom)
                    ) {
                        Text(
                            text = if (state.isHost) "End Session" else "Leave Room",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (palette.isLight) Color(0xFFDC2626) else AudraAccentYtRed
                        )
                    }
                }
            }
        } else {
            // Host a Room Card
            item {
                Column(
                    modifier = Modifier
                        .padding(horizontal = 18.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(LtCardBg)
                        .border(0.75.dp, LtBorder, RoundedCornerShape(20.dp))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Groups,
                            contentDescription = null,
                            tint = LtTextPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Host a room",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = LtTextPrimary
                            )
                            Text(
                                text = "Start playing any song and friends with your code stay synced in time.",
                                style = MaterialTheme.typography.bodySmall,
                                color = LtGray
                            )
                        }
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(primaryBtnBg)
                            .clickable(onClick = onCreateRoom)
                    ) {
                        Text(
                            text = "Create room",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = primaryBtnFg
                        )
                    }
                }
            }

            // Join a Room Card
            item {
                Column(
                    modifier = Modifier
                        .padding(horizontal = 18.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(LtCardBg)
                        .border(0.75.dp, LtBorder, RoundedCornerShape(20.dp))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Join with a code",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = LtTextPrimary
                    )
                    OutlinedTextField(
                        value = joinCode,
                        onValueChange = { joinCode = it.uppercase().take(8) },
                        label = { Text("Enter 6-character code (e.g. K7M4P9)") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = LtTextPrimary,
                            unfocusedBorderColor = LtBorder,
                            focusedTextColor = LtTextPrimary,
                            unfocusedTextColor = LtTextPrimary,
                            focusedLabelColor = LtTextPrimary,
                            unfocusedLabelColor = LtGray
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    val canJoin = joinCode.replace("-", "").trim().length >= 4
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (canJoin) primaryBtnBg else LtChipBg)
                            .clickable(enabled = canJoin) { onJoinRoom(joinCode) }
                    ) {
                        Text(
                            text = "Join room",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (canJoin) primaryBtnFg else LtGray
                        )
                    }
                }
            }
        }
    }
}
