package com.example.sona.playback

val CROSSFADE_OPTIONS_SECONDS: List<Int> = listOf(0, 2, 4, 6, 8)

internal fun computeCrossfadeVolume(
    positionMs: Long,
    durationMs: Long,
    crossfadeSeconds: Int,
    fadeInProgress: Float,
    hasNextItem: Boolean,
): Float {
    val fadeDurationMs = crossfadeSeconds.coerceAtLeast(0) * 1_000L
    if (fadeDurationMs <= 0L) return 1.0f

    val fadeInVolume = if (fadeInProgress in 0f..1f) {
        MIN_FADE_VOLUME + (1.0f - MIN_FADE_VOLUME) * fadeInProgress
    } else {
        1.0f
    }

    val fadeOutVolume = if (
        hasNextItem &&
        durationMs > fadeDurationMs * 2 &&
        positionMs >= durationMs - fadeDurationMs
    ) {
        val remainingMs = (durationMs - positionMs).coerceIn(0L, fadeDurationMs)
        val fraction = remainingMs.toFloat() / fadeDurationMs.toFloat()
        MIN_FADE_VOLUME + (1.0f - MIN_FADE_VOLUME) * fraction
    } else {
        1.0f
    }

    return minOf(fadeInVolume, fadeOutVolume).coerceIn(MIN_FADE_VOLUME, 1.0f)
}

private const val MIN_FADE_VOLUME = 0.15f
