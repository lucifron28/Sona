package com.example.sona.storage

import com.example.sona.domain.model.SourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaStoreScannerTest {
    @Test
    fun isEligibleMediaStoreAudio_requiresMusicFlagAndMinimumDuration() {
        assertFalse(isEligibleMediaStoreAudio(isMusic = 0, durationMs = 60_000L))
        assertFalse(isEligibleMediaStoreAudio(isMusic = 1, durationMs = 1_500L))
        assertTrue(isEligibleMediaStoreAudio(isMusic = 1, durationMs = 5_000L))
    }

    @Test
    fun buildMediaStoreSong_normalizesUnknownPlaceholders() {
        val song = buildMediaStoreSong(
            title = "  Night Drive ",
            artist = "<unknown>",
            album = "  ",
            durationMs = 195_000L,
            uri = "content://media/external/audio/media/42",
            artworkUri = "content://media/external/audio/albumart/9",
            dateAddedMs = 123_000L,
        )

        assertEquals("Night Drive", song.title)
        assertEquals("Unknown artist", song.artist)
        assertNull(song.album)
        assertEquals(195_000L, song.durationMs)
        assertEquals("content://media/external/audio/media/42", song.uri)
        assertEquals("content://media/external/audio/albumart/9", song.artworkUri)
        assertEquals(123_000L, song.dateAdded)
        assertEquals(SourceType.LOCAL_FILE, song.sourceType)
    }
}
