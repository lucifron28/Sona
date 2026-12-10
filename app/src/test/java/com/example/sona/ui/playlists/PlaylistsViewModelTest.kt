package com.example.sona.ui.playlists

import com.example.sona.data.dao.PlaylistDao
import com.example.sona.data.dao.SongDao
import com.example.sona.data.entities.PlaylistEntity
import com.example.sona.data.entities.PlaylistSongCrossRef
import com.example.sona.data.entities.SongEntity
import com.example.sona.data.repository.PlaylistRepository
import com.example.sona.data.repository.SongRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlaylistsViewModelTest {
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun createRenameMoveAndDeletePlaylist_updatesUiState() = runTest(testDispatcher) {
        val songDao = InMemorySongDao(
            listOf(
                SongEntity(
                    id = 1L,
                    title = "Track One",
                    artist = "Artist",
                    durationMs = 120_000L,
                    uri = "file:///music/1.m4a",
                    dateAdded = 10L,
                    sourceType = "LOCAL_FILE",
                    playCount = 3,
                    isFavorite = true,
                ),
                SongEntity(
                    id = 2L,
                    title = "Track Two",
                    artist = "Artist",
                    durationMs = 120_000L,
                    uri = "file:///music/2.m4a",
                    dateAdded = 20L,
                    sourceType = "LOCAL_FILE",
                    playCount = 0,
                    isFavorite = false,
                ),
            ),
        )
        val playlistDao = InMemoryPlaylistDao(songDao)
        var clock = 100L
        val viewModel = PlaylistsViewModel(
            playlistRepository = PlaylistRepository(playlistDao, now = { ++clock }),
            songRepository = SongRepository(songDao),
        )

        val collector = launch { viewModel.uiState.collect() }
        advanceUntilIdle()

        val mostPlayed = viewModel.uiState.value.smartPlaylists.first {
            it.kind == SmartPlaylistKind.MOST_PLAYED
        }
        assertEquals(listOf(1L), mostPlayed.songs.map { it.id })

        viewModel.setNewPlaylistName("Workout")
        viewModel.createPlaylist()
        advanceUntilIdle()

        val created = requireNotNull(viewModel.uiState.value.selectedPlaylist)
        assertEquals("Workout", created.name)

        viewModel.addSong(viewModel.uiState.value.availableSongs.first { it.id == 1L })
        viewModel.addSong(viewModel.uiState.value.availableSongs.first { it.id == 2L })
        advanceUntilIdle()
        assertEquals(listOf(1L, 2L), viewModel.uiState.value.playlistSongs.map { it.id })

        viewModel.moveSong(fromIndex = 0, toIndex = 1)
        advanceUntilIdle()
        assertEquals(listOf(2L, 1L), viewModel.uiState.value.playlistSongs.map { it.id })

        viewModel.startRenamingPlaylist(created)
        viewModel.updateRenameDraft("Cardio Mix")
        viewModel.confirmRenamePlaylist()
        advanceUntilIdle()
        assertEquals("Cardio Mix", viewModel.uiState.value.selectedPlaylist?.name)

        viewModel.requestDeletePlaylist(created)
        viewModel.confirmDeletePlaylist()
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.selectedPlaylist)
        assertEquals(0, viewModel.uiState.value.playlists.size)

        collector.cancel()
    }

    private class InMemorySongDao(initial: List<SongEntity>) : SongDao {
        private val songs = initial.toMutableList()
        private val flow = MutableStateFlow(songs.toList())

        override fun observeSongs(): Flow<List<SongEntity>> = flow
        override suspend fun getSong(id: Long) = songs.firstOrNull { it.id == id }
        override suspend fun getSongByUri(uri: String) = songs.firstOrNull { it.uri == uri }
        override suspend fun getSongs(ids: List<Long>) = songs.filter { it.id in ids }
        override suspend fun insertSong(song: SongEntity): Long = -1L
        override suspend fun updateSong(song: SongEntity) = Unit
        override suspend fun deleteSong(song: SongEntity) = Unit
        override suspend fun setFavorite(id: Long, isFavorite: Boolean) = Unit
        override suspend fun recordPlayed(id: Long, playedAt: Long) = Unit
    }

    private class InMemoryPlaylistDao(
        private val songDao: InMemorySongDao,
    ) : PlaylistDao {
        private var nextId = 1L
        private val playlists = mutableListOf<PlaylistEntity>()
        private val crossRefs = mutableListOf<PlaylistSongCrossRef>()
        private val playlistsFlow = MutableStateFlow<List<PlaylistEntity>>(emptyList())
        private val refsFlow = MutableStateFlow<List<PlaylistSongCrossRef>>(emptyList())

        override fun observePlaylists(): Flow<List<PlaylistEntity>> =
            playlistsFlow.map { it.sortedByDescending(PlaylistEntity::updatedAt) }

        override fun observePlaylistSongs(playlistId: Long): Flow<List<SongEntity>> =
            refsFlow.map { refs ->
                refs.filter { it.playlistId == playlistId }
                    .sortedBy { it.position }
                    .mapNotNull { songDao.getSong(it.songId) }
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
