package com.example.sona.ui.settings

import com.example.sona.data.settings.ThemePreference
import com.example.sona.playback.EqualizerCapabilities
import com.example.sona.playback.EqualizerConfig

data class SettingsUiState(
    val selectedTheme: ThemePreference = ThemePreference.SYSTEM,
    val crossfadeSeconds: Int = 0,
    val equalizerConfig: EqualizerConfig = EqualizerConfig(),
    val equalizerCapabilities: EqualizerCapabilities = EqualizerCapabilities(),
    val isUpdatingDownloader: Boolean = false,
    val downloaderMessage: String? = null,
    val isProcessingBackup: Boolean = false,
    val backupMessage: String? = null,
    val songCount: Int = 0,
    val playlistCount: Int = 0,
)
