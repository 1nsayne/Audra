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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.audra.music.ui.theme.AudraGlassBorder
import com.audra.music.ui.theme.AudraSurfaceElevated
import com.audra.music.ui.theme.AudraTextPrimary
import com.audra.music.ui.theme.AudraTextSecondary
import com.audra.music.ui.theme.AudraTextTertiary

private val SpotifyGreen = Color(0xFF1DB954)

@Composable
fun SpotifyImportPlaylistDialog(
    onDismiss: () -> Unit,
    onImportLink: (String) -> Unit
) {
    var link by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AudraSurfaceElevated,
        titleContentColor = AudraTextPrimary,
        textContentColor = AudraTextSecondary,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Import Spotify Playlist", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Paste any public Spotify playlist or album link (e.g. https://open.spotify.com/playlist/...). Audra loads all tracks and plays them via YouTube Music.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = link,
                    onValueChange = { link = it },
                    label = { Text("Spotify playlist or album URL") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SpotifyGreen,
                        unfocusedBorderColor = AudraGlassBorder,
                        focusedTextColor = AudraTextPrimary,
                        unfocusedTextColor = AudraTextPrimary,
                        focusedLabelColor = SpotifyGreen,
                        unfocusedLabelColor = AudraTextSecondary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val ready = link.trim().isNotEmpty()
            TextButton(
                enabled = ready,
                onClick = { onImportLink(link.trim()) }
            ) {
                Text(
                    "Import",
                    color = if (ready) SpotifyGreen else AudraTextTertiary,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = AudraTextSecondary)
            }
        }
    )
}
