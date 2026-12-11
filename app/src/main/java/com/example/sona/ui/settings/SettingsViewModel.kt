package com.example.sona.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.sona.data.backup.LibraryBackupManager
import com.example.sona.data.repository.PlaylistRepository
import com.example.sona.data.repository.SongRepository
import com.example.sona.data.settings.SettingsRepository
import com.example.sona.data.settings.ThemePreference
import com.example.sona.downloader.UrlImportManager
import com.example.sona.playback.EqualizerCapabilityRegistry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val urlImportManager: UrlImportManager,
    private val libraryBackupManager: LibraryBackupManager? = null,
    songRepository: SongRepository? = null,
    playlistRepository: PlaylistRepository? = null,
) : ViewModel() {
    private val actionStatusState = MutableStateFlow(SettingsActionState())
    private val libraryCounts = combine(
        songRepository?.songs?.map { it.size } ?: flowOf(0),
        playlistRepository?.playlists?.map { it.size } ?: flowOf(0),
        ::Pair,
    )
    private val statusAndCounts = combine(
        actionStatusState,
        libraryCounts,
        ::Pair,
    )

    val uiState = combine(
        settingsRepository.themePreference,
        settingsRepository.crossfadeSeconds,
        settingsRepository.equalizerConfig,
        EqualizerCapabilityRegistry.capabilities,
        statusAndCounts,
    ) { themePreference, crossfadeSeconds, equalizerConfig, capabilities, (actionState, counts) ->
        SettingsUiState(
            selectedTheme = themePreference,
            crossfadeSeconds = crossfadeSeconds,
            equalizerConfig = equalizerConfig,
            equalizerCapabilities = capabilities,
            isUpdatingDownloader = actionState.isUpdatingDownloader,
            downloaderMessage = actionState.downloaderMessage,
            isProcessingBackup = actionState.isProcessingBackup,
            backupMessage = actionState.backupMessage,
            songCount = counts.first,
            playlistCount = counts.second,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(),
    )

    fun setThemePreference(themePreference: ThemePreference) {
        viewModelScope.launch {
            settingsRepository.setThemePreference(themePreference)
        }
    }

    fun setCrossfadeSeconds(seconds: Int) {
        viewModelScope.launch {
            settingsRepository.setCrossfadeSeconds(seconds)
        }
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setEqualizerEnabled(enabled)
        }
    }

    fun selectEqualizerPreset(presetIndex: Int) {
        viewModelScope.launch {
            settingsRepository.setEqualizerPreset(presetIndex)
        }
    }

    fun setEqualizerBandLevel(bandIndex: Int, levelMb: Int) {
        val currentState = uiState.value
        val bandCount = currentState.equalizerCapabilities.bands.size
        if (bandIndex !in 0 until bandCount) return

        val baseLevels = if (currentState.equalizerConfig.bandLevelsMb.size == bandCount) {
            currentState.equalizerConfig.bandLevelsMb
        } else {
            currentState.equalizerCapabilities.bands.map { it.levelMb }
        }.toMutableList()
        baseLevels[bandIndex] = levelMb

        viewModelScope.launch {
            settingsRepository.setEqualizerBandLevels(baseLevels)
        }
    }

    fun setBassBoostStrength(strength: Int) {
        viewModelScope.launch {
            settingsRepository.setBassBoostStrength(strength)
        }
    }

    fun showOnboarding() {
        viewModelScope.launch {
            settingsRepository.setOnboardingCompleted(false)
        }
    }

    fun exportBackup(uri: Uri) {
        val manager = libraryBackupManager ?: return
        if (actionStatusState.value.isProcessingBackup) return
        actionStatusState.update { it.copy(isProcessingBackup = true, backupMessage = null) }

        viewModelScope.launch {
            val message = try {
                val summary = manager.exportToUri(uri)
                "Exported ${summary.songCount} songs and ${summary.playlistCount} playlists."
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                error.message ?: "Backup export failed."
            }
            actionStatusState.update {
                it.copy(isProcessingBackup = false, backupMessage = message)
            }
        }
    }

    fun importBackup(uri: Uri) {
        val manager = libraryBackupManager ?: return
        if (actionStatusState.value.isProcessingBackup) return
        actionStatusState.update { it.copy(isProcessingBackup = true, backupMessage = null) }

        viewModelScope.launch {
            val message = try {
                val summary = manager.importFromUri(uri)
                "Restored ${summary.songCount} songs and ${summary.playlistCount} playlists."
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                error.message ?: "Backup restore failed."
            }
            actionStatusState.update {
                it.copy(isProcessingBackup = false, backupMessage = message)
            }
        }
    }

    fun updateDownloader() {
        if (actionStatusState.value.isUpdatingDownloader) return
        actionStatusState.update {
            it.copy(isUpdatingDownloader = true, downloaderMessage = null)
        }

        viewModelScope.launch {
            val message = try {
                urlImportManager.updateDownloader()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                error.message ?: "Downloader update failed."
            }
            actionStatusState.update {
                it.copy(isUpdatingDownloader = false, downloaderMessage = message)
            }
        }
    }
}

private data class SettingsActionState(
    val isUpdatingDownloader: Boolean = false,
    val downloaderMessage: String? = null,
    val isProcessingBackup: Boolean = false,
    val backupMessage: String? = null,
)

class SettingsViewModelFactory(
    private val settingsRepository: SettingsRepository,
    private val urlImportManager: UrlImportManager,
    private val libraryBackupManager: LibraryBackupManager? = null,
    private val songRepository: SongRepository? = null,
    private val playlistRepository: PlaylistRepository? = null,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SettingsViewModel::class.java)) {
            return SettingsViewModel(
                settingsRepository = settingsRepository,
                urlImportManager = urlImportManager,
                libraryBackupManager = libraryBackupManager,
                songRepository = songRepository,
                playlistRepository = playlistRepository,
            ) as T
        }
        error("Unknown ViewModel class ${modelClass.name}")
    }
}
