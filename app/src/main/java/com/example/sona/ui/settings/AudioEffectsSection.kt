package com.example.sona.ui.settings

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.sona.playback.CROSSFADE_OPTIONS_SECONDS
import com.example.sona.playback.EqualizerCapabilities
import com.example.sona.playback.EqualizerConfig
import com.example.sona.playback.formatCenterFrequency

@Composable
internal fun AudioEffectsSection(
    crossfadeSeconds: Int,
    equalizerConfig: EqualizerConfig,
    equalizerCapabilities: EqualizerCapabilities,
    onCrossfadeSelected: (Int) -> Unit,
    onEqualizerEnabledChange: (Boolean) -> Unit,
    onEqualizerPresetSelected: (Int) -> Unit,
    onEqualizerBandChange: (Int, Int) -> Unit,
    onBassBoostChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "Playback & audio",
            modifier = Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = "Crossfade",
            style = MaterialTheme.typography.bodyLarge,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CROSSFADE_OPTIONS_SECONDS.forEach { seconds ->
                FilterChip(
                    selected = crossfadeSeconds == seconds,
                    onClick = { onCrossfadeSelected(seconds) },
                    label = {
                        Text(text = if (seconds == 0) "Gapless" else "${seconds}s")
                    },
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Equalizer",
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    text = "Applies when playback starts on this device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = equalizerConfig.enabled,
                onCheckedChange = onEqualizerEnabledChange,
            )
        }

        if (equalizerConfig.enabled) {
            if (equalizerCapabilities.presets.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    equalizerCapabilities.presets.forEachIndexed { index, name ->
                        FilterChip(
                            selected = equalizerConfig.presetIndex == index,
                            onClick = { onEqualizerPresetSelected(index) },
                            label = { Text(text = name) },
                        )
                    }
                }
            }

            val minMb = equalizerCapabilities.minLevelMb.toFloat()
            val maxMb = equalizerCapabilities.maxLevelMb.toFloat()
                .coerceAtLeast(minMb + 1f)
            equalizerCapabilities.bands.forEach { band ->
                val activeLevel = if (
                    equalizerConfig.presetIndex < 0 &&
                    band.index in equalizerConfig.bandLevelsMb.indices
                ) {
                    equalizerConfig.bandLevelsMb[band.index]
                } else {
                    band.levelMb
                }
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = formatCenterFrequency(band.centerFreqHz),
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Text(
                            text = "${activeLevel / 100} dB",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Slider(
                        value = activeLevel.toFloat().coerceIn(minMb, maxMb),
                        onValueChange = { onEqualizerBandChange(band.index, it.toInt()) },
                        valueRange = minMb..maxMb,
                    )
                }
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Bass boost",
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Text(
                        text = "${equalizerConfig.bassBoostStrength / 10}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Slider(
                    value = equalizerConfig.bassBoostStrength.toFloat().coerceIn(0f, 1000f),
                    onValueChange = { onBassBoostChange(it.toInt()) },
                    valueRange = 0f..1000f,
                )
            }
        }
    }
}
