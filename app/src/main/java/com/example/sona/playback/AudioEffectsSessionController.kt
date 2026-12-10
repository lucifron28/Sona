package com.example.sona.playback

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import androidx.media3.common.C
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object EqualizerCapabilityRegistry {
    private val _capabilities = MutableStateFlow(EqualizerCapabilities())
    val capabilities: StateFlow<EqualizerCapabilities> = _capabilities.asStateFlow()

    internal fun update(capabilities: EqualizerCapabilities) {
        _capabilities.value = capabilities
    }
}

internal class AudioEffectsSessionController {
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var attachedSessionId: Int = C.AUDIO_SESSION_ID_UNSET
    private var latestConfig: EqualizerConfig = EqualizerConfig()

    fun attachToSession(audioSessionId: Int) {
        if (audioSessionId == C.AUDIO_SESSION_ID_UNSET || audioSessionId == 0) return
        if (attachedSessionId == audioSessionId && equalizer != null) {
            applyConfig(latestConfig)
            return
        }

        release()
        attachedSessionId = audioSessionId
        runCatching {
            equalizer = Equalizer(0, audioSessionId)
        }
        runCatching {
            bassBoost = BassBoost(0, audioSessionId)
        }
        publishCapabilities()
        applyConfig(latestConfig)
    }

    fun applyConfig(config: EqualizerConfig) {
        latestConfig = config
        val eq = equalizer
        if (eq != null) {
            runCatching {
                eq.enabled = config.enabled
                val bandCount = eq.numberOfBands.toInt().coerceAtLeast(0)
                val range = eq.bandLevelRange
                val minMb = range[0].toInt()
                val maxMb = range[1].toInt()

                if (config.presetIndex in 0 until eq.numberOfPresets.toInt()) {
                    eq.usePreset(config.presetIndex.toShort())
                } else if (config.bandLevelsMb.isNotEmpty()) {
                    for (band in 0 until minOf(bandCount, config.bandLevelsMb.size)) {
                        val level = config.bandLevelsMb[band].coerceIn(minMb, maxMb).toShort()
                        eq.setBandLevel(band.toShort(), level)
                    }
                }
            }
            publishCapabilities()
        }

        val bass = bassBoost
        if (bass != null) {
            runCatching {
                bass.enabled = config.enabled && config.bassBoostStrength > 0
                if (bass.strengthSupported) {
                    bass.setStrength(config.bassBoostStrength.coerceIn(0, 1000).toShort())
                }
            }
        }
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        equalizer = null
        bassBoost = null
        attachedSessionId = C.AUDIO_SESSION_ID_UNSET
    }

    private fun publishCapabilities() {
        val eq = equalizer ?: return
        runCatching {
            val range = eq.bandLevelRange
            val minMb = range[0].toInt()
            val maxMb = range[1].toInt()
            val presets = (0 until eq.numberOfPresets.toInt()).map { index ->
                eq.getPresetName(index.toShort())
            }
            val bands = (0 until eq.numberOfBands.toInt()).map { index ->
                EqualizerBandInfo(
                    index = index,
                    centerFreqHz = eq.getCenterFreq(index.toShort()) / 1000,
                    levelMb = eq.getBandLevel(index.toShort()).toInt(),
                )
            }
            EqualizerCapabilityRegistry.update(
                EqualizerCapabilities(
                    minLevelMb = minMb,
                    maxLevelMb = maxMb,
                    presets = presets,
                    bands = bands,
                ),
            )
        }
    }
}
