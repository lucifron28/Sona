package com.example.sona.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

@Composable
fun OnboardingDialog(
    onScanDeviceMusic: () -> Unit,
    onGetStarted: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onGetStarted,
        title = { Text(text = "Welcome to Sona") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Local-first music player for Android. Here is how to get started:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OnboardingStepRow(
                    icon = Icons.Filled.LibraryMusic,
                    title = "Scan or import audio",
                    description = "Scan music stored on your device or pick individual audio files.",
                )
                OnboardingStepRow(
                    icon = Icons.Filled.Download,
                    title = "Import from URLs",
                    description = "Paste an authorized YouTube URL in Downloads or share links to Sona.",
                )
                OnboardingStepRow(
                    icon = Icons.AutoMirrored.Filled.QueueMusic,
                    title = "Organize and listen",
                    description = "Build playlists, reorder your queue, adjust speed, or set a sleep timer.",
                )
            }
        },
        confirmButton = {
            Button(onClick = onScanDeviceMusic) {
                Text(text = "Scan device")
            }
        },
        dismissButton = {
            TextButton(onClick = onGetStarted) {
                Text(text = "Get started")
            }
        },
    )
}

@Composable
private fun OnboardingStepRow(
    icon: ImageVector,
    title: String,
    description: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
