package com.example.sona.playback

import androidx.media3.common.Player
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackControlsSupportTest {
    @Test
    fun normalizeAndFormatPlaybackSpeed_handlesPresetsAndBounds() {
        assertEquals("1x", formatPlaybackSpeed(1.0f))
        assertEquals("0.75x", formatPlaybackSpeed(0.75f))
        assertEquals("1.25x", formatPlaybackSpeed(1.25f))
        assertEquals("1.5x", formatPlaybackSpeed(1.5f))
        assertEquals("2x", formatPlaybackSpeed(2.0f))
        assertEquals(0.5f, normalizePlaybackSpeed(0.1f))
        assertEquals(2.5f, normalizePlaybackSpeed(4.0f))
        assertEquals(1.0f, normalizePlaybackSpeed(Float.NaN))
    }

    @Test
    fun sleepTimerTracker_countdownCountsDownAndExpiresOnce() {
        var clockMs = 1_000L
        val tracker = SleepTimerTracker { clockMs }

        tracker.startCountdown(60_000L)
        assertEquals(60_000L, tracker.remainingMs())
        assertFalse(tracker.consumeExpiredCountdown())

        clockMs = 31_000L
        assertEquals(30_000L, tracker.remainingMs())
        assertFalse(tracker.consumeExpiredCountdown())

        clockMs = 61_000L
        assertTrue(tracker.consumeExpiredCountdown())
        assertNull(tracker.remainingMs())
        assertFalse(tracker.consumeExpiredCountdown())
    }

    @Test
    fun sleepTimerTracker_endOfTrackOnlyTriggersOnNaturalTrackCompletion() {
        val tracker = SleepTimerTracker { 0L }

        tracker.startEndOfTrack()
        assertTrue(tracker.endOfTrackArmed)
        assertFalse(tracker.shouldPauseOnTransition(Player.MEDIA_ITEM_TRANSITION_REASON_SEEK))
        assertTrue(tracker.endOfTrackArmed)

        assertTrue(tracker.shouldPauseOnTransition(Player.MEDIA_ITEM_TRANSITION_REASON_AUTO))
        assertFalse(tracker.endOfTrackArmed)

        tracker.startEndOfTrack()
        assertTrue(tracker.shouldPauseOnTransition(Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT))
        assertFalse(tracker.endOfTrackArmed)

        tracker.startEndOfTrack()
        assertTrue(tracker.shouldPauseOnEndedState(Player.STATE_ENDED))
        assertFalse(tracker.endOfTrackArmed)
    }
}
