package com.example.sona.playback

import androidx.media3.common.Player

val SUPPORTED_PLAYBACK_SPEEDS: List<Float> = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
val SLEEP_TIMER_PRESET_MINUTES: List<Int> = listOf(15, 30, 45, 60)

fun normalizePlaybackSpeed(speed: Float): Float {
    if (!speed.isFinite()) return 1.0f
    return speed.coerceIn(0.5f, 2.5f)
}

fun formatPlaybackSpeed(speed: Float): String {
    val normalized = normalizePlaybackSpeed(speed)
    return when {
        normalized == 1.0f -> "1x"
        normalized == 2.0f -> "2x"
        (normalized * 10f) % 1f == 0f -> "${normalized}x"
        else -> String.format(java.util.Locale.US, "%.2fx", normalized)
    }
}

internal class SleepTimerTracker(
    private val elapsedRealtimeMs: () -> Long,
) {
    private var deadlineElapsedMs: Long? = null
    var endOfTrackArmed: Boolean = false
        private set

    fun startCountdown(durationMs: Long) {
        if (durationMs <= 0L) {
            cancel()
            return
        }
        endOfTrackArmed = false
        deadlineElapsedMs = elapsedRealtimeMs() + durationMs
    }

    fun startEndOfTrack() {
        deadlineElapsedMs = null
        endOfTrackArmed = true
    }

    fun cancel() {
        deadlineElapsedMs = null
        endOfTrackArmed = false
    }

    fun remainingMs(): Long? {
        val deadline = deadlineElapsedMs ?: return null
        return (deadline - elapsedRealtimeMs()).coerceAtLeast(0L)
    }

    fun consumeExpiredCountdown(): Boolean {
        val deadline = deadlineElapsedMs ?: return false
        if (elapsedRealtimeMs() < deadline) return false
        deadlineElapsedMs = null
        return true
    }

    fun shouldPauseOnTransition(reason: Int): Boolean {
        if (!endOfTrackArmed) return false
        val naturalEnd = reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO ||
            reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT
        if (!naturalEnd) return false
        endOfTrackArmed = false
        return true
    }

    fun shouldPauseOnEndedState(playbackState: Int): Boolean {
        if (!endOfTrackArmed || playbackState != Player.STATE_ENDED) return false
        endOfTrackArmed = false
        return true
    }
}
