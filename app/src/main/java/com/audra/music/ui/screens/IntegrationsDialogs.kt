package com.audra.music.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.audra.music.ui.theme.AudraAccentCyan
import com.audra.music.ui.theme.AudraAccentViolet
import com.audra.music.ui.theme.AudraAccentYtRed
import com.audra.music.ui.theme.AudraGlassBorder
import com.audra.music.ui.theme.AudraSurfaceElevated
import com.audra.music.ui.theme.AudraTextPrimary
import com.audra.music.ui.theme.AudraTextSecondary
import com.audra.music.ui.theme.AudraTextTertiary

@Composable
fun LastFmConnectDialog(
    connectedUsername: String?,
    onDismiss: () -> Unit,
    onConnect: (username: String, password: String, apiKey: String, apiSecret: String) -> Unit,
    onDisconnect: () -> Unit
) {
    var username by remember(connectedUsername) { mutableStateOf(connectedUsername.orEmpty()) }
    var password by remember { mutableStateOf("") }
    var apiKey by remember { mutableStateOf("") }
    var apiSecret by remember { mutableStateOf("") }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = AudraTextPrimary,
        unfocusedBorderColor = AudraGlassBorder,
        focusedTextColor = AudraTextPrimary,
        unfocusedTextColor = AudraTextPrimary,
        focusedLabelColor = AudraTextPrimary,
        unfocusedLabelColor = AudraTextSecondary
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AudraSurfaceElevated,
        titleContentColor = AudraTextPrimary,
        textContentColor = AudraTextSecondary,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Last.fm Scrobbling", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (connectedUsername != null) {
                        "Connected as $connectedUsername. Your password is never stored—only the Last.fm session key."
                    } else {
                        "Sign in with your Last.fm credentials and personal API Key (from last.fm/api/account/create). Offline listens queue automatically."
                    },
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Last.fm Username") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password (used once for session)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("Last.fm API Key") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = apiSecret,
                    onValueChange = { apiSecret = it },
                    label = { Text("Shared Secret") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val ready = username.isNotBlank() && password.isNotBlank() && apiKey.isNotBlank() && apiSecret.isNotBlank()
            TextButton(
                enabled = ready,
                onClick = { onConnect(username, password, apiKey, apiSecret) }
            ) {
                Text(
                    "Connect",
                    color = if (ready) AudraTextPrimary else AudraTextTertiary,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            if (connectedUsername != null) {
                TextButton(onClick = onDisconnect) {
                    Text("Disconnect", color = AudraAccentYtRed)
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = AudraTextSecondary)
                }
            }
        }
    )
}

@Composable
fun ListenBrainzConnectDialog(
    connectedUsername: String?,
    onDismiss: () -> Unit,
    onConnect: (token: String) -> Unit,
    onDisconnect: () -> Unit
) {
    var token by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AudraSurfaceElevated,
        titleContentColor = AudraTextPrimary,
        textContentColor = AudraTextSecondary,
        shape = RoundedCornerShape(24.dp),
        title = { Text("ListenBrainz Scrobbling", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (connectedUsername != null) {
                        "Connected as $connectedUsername. Paste a new User Token to update, or disconnect below."
                    } else {
                        "Paste your ListenBrainz User Token from listenbrainz.org/settings/. Offline listens automatically queue and sync later."
                    },
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it },
                    label = { Text("ListenBrainz User Token") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AudraTextPrimary,
                        unfocusedBorderColor = AudraGlassBorder,
                        focusedTextColor = AudraTextPrimary,
                        unfocusedTextColor = AudraTextPrimary,
                        focusedLabelColor = AudraTextPrimary,
                        unfocusedLabelColor = AudraTextSecondary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val ready = token.trim().isNotEmpty()
            TextButton(
                enabled = ready,
                onClick = { onConnect(token.trim()) }
            ) {
                Text(
                    "Verify & Save",
                    color = if (ready) AudraTextPrimary else AudraTextTertiary,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            if (connectedUsername != null) {
                TextButton(onClick = onDisconnect) {
                    Text("Disconnect", color = AudraAccentYtRed)
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = AudraTextSecondary)
                }
            }
        }
    )
}

@Composable
fun DiscordRpcConnectDialog(
    isConfigured: Boolean,
    statusText: String,
    onDismiss: () -> Unit,
    onConnect: (token: String) -> Unit,
    onDisconnect: () -> Unit
) {
    var token by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AudraSurfaceElevated,
        titleContentColor = AudraTextPrimary,
        textContentColor = AudraTextSecondary,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Discord Rich Presence", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Shows \"Listening to Audra\" with song title, artist, audio format (e.g. FLAC 24-bit/192kHz), and live timestamps on your Discord profile.\nStatus: $statusText",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it },
                    label = { Text("Discord Token (stored on-device)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AudraTextPrimary,
                        unfocusedBorderColor = AudraGlassBorder,
                        focusedTextColor = AudraTextPrimary,
                        unfocusedTextColor = AudraTextPrimary,
                        focusedLabelColor = AudraTextPrimary,
                        unfocusedLabelColor = AudraTextSecondary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val ready = token.trim().isNotEmpty()
            TextButton(
                enabled = ready,
                onClick = { onConnect(token.trim()) }
            ) {
                Text(
                    "Connect",
                    color = if (ready) AudraTextPrimary else AudraTextTertiary,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            if (isConfigured) {
                TextButton(onClick = onDisconnect) {
                    Text("Disconnect", color = AudraAccentYtRed)
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = AudraTextSecondary)
                }
            }
        }
    )
}
