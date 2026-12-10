package com.example.sona.data.repository

import com.example.sona.data.dao.PlaylistDao
import com.example.sona.data.entities.PlaylistEntity
import com.example.sona.data.entities.PlaylistSongCrossRef
import com.example.sona.data.entities.SongEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaylistRepositoryTest {
    @Test
    fun renamePlaylist_updatesTrimmedNameAndIgnoresBlank() = runBlocking {
        var nowMs = 100L
        val dao = FakePlaylistDao()
        val repository = PlaylistRepository(dao, now = { nowMs })

        val id = repository.createPlaylist("Roadtrip")
        nowMs = 200L
        repository.renamePlaylist(id, "  Chill Vibes  ")
        repository.renamePlaylist(id, "   ")

        val playlists = repository.playlists.first()
        assertEquals(1, playlists.size)
        assertEquals("Chill Vibes", playlists.first().name)
        assertEquals(200L, playlists.first().updatedAt)
    }

    @Test
    fun reorderPlaylistSongs_persistsOrderedPositions() = runBlocking {
        var nowMs = 100L
        val dao = FakePlaylistDao()
        val repository = PlaylistRepository(dao, now = { nowMs })

        val playlistId = repository.createPlaylist("Mix")
        repository.addSongToPlaylist(playlistId, 10L)
        repository.addSongToPlaylist(playlistId, 20L)
        repository.addSongToPlaylist(playlistId, 30L)

        nowMs = 300L
        repository.reorderPlaylistSongs(playlistId, listOf(30L, 10L, 20L))

        val orderedIds = repository.observePlaylistSongs(playlistId).first().map { it.id }
        assertEquals(listOf(30L, 10L, 20L), orderedIds)
    }

    private class FakePlaylistDao : PlaylistDao {
        private var nextId = 1L
        private val playlists = mutableListOf<PlaylistEntity>()
        private val crossRefs = mutableListOf<PlaylistSongCrossRef>()
        private val playlistsFlow = MutableStateFlow<List<PlaylistEntity>>(emptyList())
        private val refsFlow = MutableStateFlow<List<PlaylistSongCrossRef>>(emptyList())

        override fun observePlaylists(): Flow<List<PlaylistEntity>> =
            playlistsFlow.map { list -> list.sortedByDescending { it.updatedAt } }

        override fun observePlaylistSongs(playlistId: Long): Flow<List<SongEntity>> =
            refsFlow.map { refs ->
                refs.filter { it.playlistId == playlistId }
                    .sortedBy { it.position }
                    .map { ref ->
                        SongEntity(
                            id = ref.songId,
                            title = "Song ${ref.songId}",
                            artist = "Artist",
                            durationMs = 1000L,
                            uri = "file:///music/${ref.songId}.m4a",
                            dateAdded = 0L,
                            sourceType = "LOCAL_FILE",
                        )
                    }
            }

        override suspend fun insertPlaylist(playlist: PlaylistEntity): Long {
            val stored = playlist.copy(id = nextId++)
            playlists += stored
            playlistsFlow.value = playlists.toList()
            return stored.id
        }

        override suspend fun deletePlaylist(playlistId: Long) {
            playlists.removeAll { it.id == playlistId }
            crossRefs.removeAll { it.playlistId == playlistId }
            playlistsFlow.value = playlists.toList()
            refsFlow.value = crossRefs.toList()
        }

        override suspend fun insertPlaylistSong(crossRef: PlaylistSongCrossRef) {
            crossRefs.removeAll { it.playlistId == crossRef.playlistId && it.songId == crossRef.songId }
            crossRefs += crossRef
            refsFlow.value = crossRefs.toList()
        }

        override suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long) {
            crossRefs.removeAll { it.playlistId == playlistId && it.songId == songId }
            refsFlow.value = crossRefs.toList()
        }

        override suspend fun maxPosition(playlistId: Long): Int =
            crossRefs.filter { it.playlistId == playlistId }.maxOfOrNull { it.position } ?: -1

        override suspend fun touchPlaylist(playlistId: Long, updatedAt: Long) {
            val index = playlists.indexOfFirst { it.id == playlistId }
            if (index >= 0) {
                playlists[index] = playlists[index].copy(updatedAt = updatedAt)
                playlistsFlow.value = playlists.toList()
            }
        }

        override suspend fun renamePlaylist(playlistId: Long, name: String, updatedAt: Long) {
            val index = playlists.indexOfFirst { it.id == playlistId }
            if (index >= 0) {
                playlists[index] = playlists[index].copy(name = name, updatedAt = updatedAt)
                playlistsFlow.value = playlists.toList()
            }
        }

        override suspend fun updateSongPosition(playlistId: Long, songId: Long, position: Int) {
            val index = crossRefs.indexOfFirst { it.playlistId == playlistId && it.songId == songId }
            if (index >= 0) {
                crossRefs[index] = crossRefs[index].copy(position = position)
                refsFlow.value = crossRefs.toList()
            }
        }
    }
}
