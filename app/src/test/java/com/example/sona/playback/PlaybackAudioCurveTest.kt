package com.example.sona.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackAudioCurveTest {
    @Test
    fun computeCrossfadeVolume_returnsFullVolumeWhenDisabled() {
        assertEquals(
            1.0f,
            computeCrossfadeVolume(
                positionMs = 179_000L,
                durationMs = 180_000L,
                crossfadeSeconds = 0,
                fadeInProgress = 0.2f,
                hasNextItem = true,
            ),
            0.001f,
        )
    }

    @Test
    fun computeCrossfadeVolume_fadesOutNearTrackEndAndFadesInAtStart() {
        val startFade = computeCrossfadeVolume(
            positionMs = 0L,
            durationMs = 180_000L,
            crossfadeSeconds = 4,
            fadeInProgress = 0.0f,
            hasNextItem = true,
        )
        assertEquals(0.15f, startFade, 0.001f)

        val middle = computeCrossfadeVolume(
            positionMs = 90_000L,
            durationMs = 180_000L,
            crossfadeSeconds = 4,
            fadeInProgress = 1.0f,
            hasNextItem = true,
        )
        assertEquals(1.0f, middle, 0.001f)

        val tailHalfway = computeCrossfadeVolume(
            positionMs = 178_000L,
            durationMs = 180_000L,
            crossfadeSeconds = 4,
            fadeInProgress = 1.0f,
            hasNextItem = true,
        )
        assertTrue(tailHalfway in 0.50f..0.65f)
    }

    @Test
    fun bandLevelCodec_roundTripsIntegerBands() {
        val encoded = encodeBandLevels(listOf(-300, 0, 450, 150))
        assertEquals("-300,0,450,150", encoded)
        assertEquals(listOf(-300, 0, 450, 150), decodeBandLevels(encoded))
        assertEquals("3.6 kHz", formatCenterFrequency(3600))
        assertEquals("230 Hz", formatCenterFrequency(230))
    }
}
