package com.example.sona.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.sona.data.settings.SettingsRepository
import com.example.sona.data.settings.ThemePreference
import com.example.sona.downloader.UrlImportManager
import com.example.sona.playback.EqualizerCapabilityRegistry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val urlImportManager: UrlImportManager,
) : ViewModel() {
    private val downloaderUpdateState = MutableStateFlow(DownloaderUpdateState())

    val uiState = combine(
        settingsRepository.themePreference,
        settingsRepository.crossfadeSeconds,
        settingsRepository.equalizerConfig,
        EqualizerCapabilityRegistry.capabilities,
        downloaderUpdateState,
    ) { themePreference, crossfadeSeconds, equalizerConfig, capabilities, updateState ->
        SettingsUiState(
            selectedTheme = themePreference,
            crossfadeSeconds = crossfadeSeconds,
            equalizerConfig = equalizerConfig,
            equalizerCapabilities = capabilities,
            isUpdatingDownloader = updateState.isUpdating,
            downloaderMessage = updateState.message,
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

    fun updateDownloader() {
        if (downloaderUpdateState.value.isUpdating) return
        downloaderUpdateState.value = DownloaderUpdateState(isUpdating = true)

        viewModelScope.launch {
            val message = try {
                urlImportManager.updateDownloader()
            } catch (error: kotlinx.coroutines.CancellationException) {
                throw error
            } catch (error: Exception) {
                error.message ?: "Downloader update failed."
            }
            downloaderUpdateState.value = DownloaderUpdateState(message = message)
        }
    }
}

private data class DownloaderUpdateState(
    val isUpdating: Boolean = false,
    val message: String? = null,
)

class SettingsViewModelFactory(
    private val settingsRepository: SettingsRepository,
    private val urlImportManager: UrlImportManager,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SettingsViewModel::class.java)) {
            return SettingsViewModel(settingsRepository, urlImportManager) as T
        }
        error("Unknown ViewModel class ${modelClass.name}")
    }
}
