package com.example.sona.data.backup

import com.example.sona.domain.model.Playlist
import com.example.sona.domain.model.Song
import com.example.sona.domain.model.SourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class LibraryBackupCodecTest {
    @Test
    fun encodeAndDecode_roundTripsSongsAndPlaylistsWithEscapes() {
        val songs = listOf(
            Song(
                id = 1L,
                title = "Quote \"Night\"\nLine",
                artist = "Ron & Sona",
                album = "Midnight\\Drive",
                durationMs = 185_000L,
                uri = "file:///music/1.m4a",
                dateAdded = 100L,
                sourceType = SourceType.IMPORTED_URL,
                sourceUrl = "https://youtube.com/watch?v=abc",
                playCount = 4,
                lastPlayedAt = 250L,
                isFavorite = true,
            ),
            Song(
                id = 2L,
                title = "Plain",
                artist = "Artist",
                album = null,
                durationMs = 90_000L,
                uri = "content://media/external/audio/media/42",
                dateAdded = 200L,
                sourceType = SourceType.LOCAL_FILE,
                sourceUrl = null,
                playCount = 0,
                lastPlayedAt = null,
                isFavorite = false,
            ),
        )
        val playlist = Playlist(id = 9L, name = "Road \"Trip\"", createdAt = 10L, updatedAt = 20L)
        val backup = buildBackupData(
            songs = songs,
            playlistsWithSongs = listOf(playlist to listOf(songs[1], songs[0])),
            exportedAt = 999L,
        )

        val json = LibraryBackupCodec.encode(backup)
        val decoded = LibraryBackupCodec.decode(json)

        assertEquals(backup, decoded)
    }

    @Test
    fun decode_rejectsUnsupportedVersionOrMalformedJson() {
        assertThrows(IllegalArgumentException::class.java) {
            LibraryBackupCodec.decode("""{"version": 99, "exportedAt": 0, "songs": [], "playlists": []}""")
        }
        assertThrows(IllegalStateException::class.java) {
            LibraryBackupCodec.decode("{not-json")
        }
    }
}
