package com.example.sona.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Update
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.sona.data.settings.ThemePreference

@Composable
fun SettingsScreen(
    contentPadding: PaddingValues,
    uiState: SettingsUiState,
    onThemeSelected: (ThemePreference) -> Unit,
    onCrossfadeSelected: (Int) -> Unit,
    onEqualizerEnabledChange: (Boolean) -> Unit,
    onEqualizerPresetSelected: (Int) -> Unit,
    onEqualizerBandChange: (Int, Int) -> Unit,
    onBassBoostChange: (Int) -> Unit,
    onUpdateDownloader: () -> Unit,
    onExportBackup: (Uri) -> Unit,
    onImportBackup: (Uri) -> Unit,
    onShowOnboarding: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val versionName = remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "0.3.0"
    }
    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        uri?.let(onExportBackup)
    }
    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        uri?.let(onImportBackup)
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Settings",
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            text = "Theme",
            modifier = Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(
            modifier = Modifier.selectableGroup(),
        ) {
            ThemePreference.entries.forEach { themePreference ->
                ThemeOptionRow(
                    themePreference = themePreference,
                    selected = themePreference == uiState.selectedTheme,
                    onSelected = { onThemeSelected(themePreference) },
                )
            }
        }

        AudioEffectsSection(
            crossfadeSeconds = uiState.crossfadeSeconds,
            equalizerConfig = uiState.equalizerConfig,
            equalizerCapabilities = uiState.equalizerCapabilities,
            onCrossfadeSelected = onCrossfadeSelected,
            onEqualizerEnabledChange = onEqualizerEnabledChange,
            onEqualizerPresetSelected = onEqualizerPresetSelected,
            onEqualizerBandChange = onEqualizerBandChange,
            onBassBoostChange = onBassBoostChange,
        )

        Text(
            text = "Download support",
            modifier = Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = "Update the audio downloader when a supported site stops working.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(
            onClick = onUpdateDownloader,
            enabled = !uiState.isUpdatingDownloader,
        ) {
            Icon(imageVector = Icons.Filled.Update, contentDescription = null)
            Text(
                text = if (uiState.isUpdatingDownloader) "Updating…" else "Update downloader",
                modifier = Modifier.padding(start = 8.dp),
            )
        }
        uiState.downloaderMessage?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Text(
            text = "Backup & restore",
            modifier = Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = "Export or restore your library metadata and playlists as JSON.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = { exportBackupLauncher.launch("sona-backup.json") },
                enabled = !uiState.isProcessingBackup,
            ) {
                Text(text = if (uiState.isProcessingBackup) "Working…" else "Export JSON")
            }
            Spacer(modifier = Modifier.width(4.dp))
            OutlinedButton(
                onClick = { importBackupLauncher.launch(arrayOf("application/json", "text/*")) },
                enabled = !uiState.isProcessingBackup,
            ) {
                Text(text = "Restore JSON")
            }
        }
        uiState.backupMessage?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Text(
            text = "Help",
            modifier = Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(onClick = onShowOnboarding) {
            Text(text = "Show welcome guide")
        }

        Text(
            text = "About",
            modifier = Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = "Sona v$versionName",
            style = MaterialTheme.typography.bodyLarge,
        )
        val songLabel = if (uiState.songCount == 1) "1 song" else "${uiState.songCount} songs"
        val playlistLabel = if (uiState.playlistCount == 1) {
            "1 playlist"
        } else {
            "${uiState.playlistCount} playlists"
        }
        Text(
            text = "$songLabel · $playlistLabel",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ThemeOptionRow(
    themePreference: ThemePreference,
    selected: Boolean,
    onSelected: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .selectable(
                selected = selected,
                onClick = onSelected,
                role = Role.RadioButton,
            )
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
        )
        Text(
            text = themePreference.label,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}
