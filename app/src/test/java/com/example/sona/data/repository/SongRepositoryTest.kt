package com.example.sona.data.repository

import com.example.sona.data.dao.SongDao
import com.example.sona.data.entities.SongEntity
import com.example.sona.domain.model.Song
import com.example.sona.domain.model.SourceType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SongRepositoryTest {
    @Test
    fun addSong_insertsNewSongAndReturnsGeneratedId() = runBlocking {
        val dao = FakeSongDao()
        val repository = SongRepository(dao)

        val insertedId = repository.addSong(
            Song(
                title = "Track A",
                artist = "Artist A",
                durationMs = 180_000L,
                uri = "file:///music/a.m4a",
                dateAdded = 100L,
                sourceType = SourceType.LOCAL_FILE,
            ),
        )

        assertEquals(1L, insertedId)
        assertEquals("Track A", repository.getSong(1L)?.title)
    }

    @Test
    fun addSong_onDuplicateUriPreservesExistingRowAndUserState() = runBlocking {
        val dao = FakeSongDao()
        val repository = SongRepository(dao)

        val originalId = repository.addSong(
            Song(
                title = "Custom Title",
                artist = "Custom Artist",
                album = null,
                durationMs = 0L,
                uri = "file:///music/shared.m4a",
                artworkUri = null,
                dateAdded = 100L,
                sourceType = SourceType.IMPORTED_URL,
                sourceUrl = null,
                playCount = 7,
                lastPlayedAt = 500L,
                isFavorite = true,
            ),
        )

        val returnedId = repository.addSong(
            Song(
                title = "Reimported Title",
                artist = "Reimported Artist",
                album = "Recovered Album",
                durationMs = 210_000L,
                uri = "file:///music/shared.m4a",
                artworkUri = "file:///artwork/cover.img",
                dateAdded = 999L,
                sourceType = SourceType.IMPORTED_URL,
                sourceUrl = "https://example.org/watch?v=1",
                playCount = 0,
                lastPlayedAt = null,
                isFavorite = false,
            ),
        )

        val stored = repository.getSong(originalId)
        assertEquals(originalId, returnedId)
        assertEquals(0, dao.deleteCalls)
        assertEquals("Custom Title", stored?.title)
        assertEquals("Custom Artist", stored?.artist)
        assertEquals(100L, stored?.dateAdded)
        assertEquals(7, stored?.playCount)
        assertEquals(500L, stored?.lastPlayedAt)
        assertTrue(stored?.isFavorite == true)
        assertEquals("Recovered Album", stored?.album)
        assertEquals("file:///artwork/cover.img", stored?.artworkUri)
        assertEquals(210_000L, stored?.durationMs)
        assertEquals("https://example.org/watch?v=1", stored?.sourceUrl)
    }

    private class FakeSongDao : SongDao {
        private var nextId = 1L
        private val songs = mutableListOf<SongEntity>()
        private val state = MutableStateFlow<List<SongEntity>>(emptyList())
        var deleteCalls = 0
            private set

        override fun observeSongs(): Flow<List<SongEntity>> =
            state.map { list -> list.sortedByDescending { it.dateAdded } }

        override suspend fun getSong(id: Long): SongEntity? =
            songs.firstOrNull { it.id == id }

        override suspend fun getSongByUri(uri: String): SongEntity? =
            songs.firstOrNull { it.uri == uri }

        override suspend fun getSongs(ids: List<Long>): List<SongEntity> {
            val idSet = ids.toSet()
            return songs.filter { it.id in idSet }
        }

        override suspend fun insertSong(song: SongEntity): Long {
            if (songs.any { it.uri == song.uri }) return -1L
            val stored = song.copy(id = nextId++)
            songs += stored
            state.value = songs.toList()
            return stored.id
        }

        override suspend fun updateSong(song: SongEntity) {
            val index = songs.indexOfFirst { it.id == song.id }
            if (index >= 0) {
                songs[index] = song
                state.value = songs.toList()
            }
        }

        override suspend fun deleteSong(song: SongEntity) {
            deleteCalls++
            songs.removeAll { it.id == song.id }
            state.value = songs.toList()
        }

        override suspend fun setFavorite(id: Long, isFavorite: Boolean) {
            val index = songs.indexOfFirst { it.id == id }
            if (index >= 0) {
                songs[index] = songs[index].copy(isFavorite = isFavorite)
                state.value = songs.toList()
            }
        }

        override suspend fun recordPlayed(id: Long, playedAt: Long) {
            val index = songs.indexOfFirst { it.id == id }
            if (index >= 0) {
                val current = songs[index]
                songs[index] = current.copy(
                    playCount = current.playCount + 1,
                    lastPlayedAt = playedAt,
                )
                state.value = songs.toList()
            }
        }
    }
}
