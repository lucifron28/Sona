package com.example.sona.playback

data class EqualizerConfig(
    val enabled: Boolean = false,
    val presetIndex: Int = -1,
    val bandLevelsMb: List<Int> = emptyList(),
    val bassBoostStrength: Int = 0,
)

data class EqualizerBandInfo(
    val index: Int,
    val centerFreqHz: Int,
    val levelMb: Int,
)

data class EqualizerCapabilities(
    val minLevelMb: Int = -1500,
    val maxLevelMb: Int = 1500,
    val presets: List<String> = emptyList(),
    val bands: List<EqualizerBandInfo> = defaultBands(),
) {
    companion object {
        private fun defaultBands(): List<EqualizerBandInfo> = listOf(
            EqualizerBandInfo(0, 60, 0),
            EqualizerBandInfo(1, 230, 0),
            EqualizerBandInfo(2, 910, 0),
            EqualizerBandInfo(3, 3600, 0),
            EqualizerBandInfo(4, 14000, 0),
        )
    }
}

internal fun encodeBandLevels(levels: List<Int>): String =
    levels.joinToString(separator = ",")

internal fun decodeBandLevels(encoded: String?): List<Int> =
    encoded.orEmpty()
        .split(',')
        .mapNotNull { it.trim().toIntOrNull() }

internal fun formatCenterFrequency(hz: Int): String = when {
    hz >= 1000 && hz % 1000 == 0 -> "${hz / 1000} kHz"
    hz >= 1000 -> String.format(java.util.Locale.US, "%.1f kHz", hz / 1000f)
    else -> "$hz Hz"
}
