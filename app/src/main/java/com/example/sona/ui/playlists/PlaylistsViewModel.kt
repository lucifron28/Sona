package com.example.sona.ui.playlists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.sona.data.repository.PlaylistRepository
import com.example.sona.data.repository.SongRepository
import com.example.sona.domain.model.Playlist
import com.example.sona.domain.model.Song
import com.example.sona.playback.moveItem
import com.example.sona.ui.library.filterSongsForLibrary
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class PlaylistsViewModel(
    private val playlistRepository: PlaylistRepository,
    songRepository: SongRepository,
) : ViewModel() {
    private val selectedPlaylistId = MutableStateFlow<Long?>(null)
    private val selectedSmartPlaylistKind = MutableStateFlow<SmartPlaylistKind?>(null)
    private val newPlaylistName = MutableStateFlow("")
    private val dialogState = MutableStateFlow(PlaylistDialogState())

    private val playlistSongs = selectedPlaylistId.flatMapLatest { playlistId ->
        if (playlistId == null) {
            flowOf(emptyList())
        } else {
            playlistRepository.observePlaylistSongs(playlistId)
        }
    }

    private val editorControls = combine(
        selectedPlaylistId,
        selectedSmartPlaylistKind,
        newPlaylistName,
        dialogState,
    ) { selectedId, smartKind, name, dialogs ->
        PlaylistEditorControls(
            selectedPlaylistId = selectedId,
            selectedSmartPlaylistKind = smartKind,
            newPlaylistName = name,
            dialogs = dialogs,
        )
    }

    val uiState = combine(
        playlistRepository.playlists,
        songRepository.songs,
        playlistSongs,
        editorControls,
    ) { playlists, songs, playlistSongs, controls ->
        val smartPlaylists = SmartPlaylistKind.entries.map { kind ->
            SmartPlaylist(
                kind = kind,
                songs = filterSongsForLibrary(songs, kind.filter),
            )
        }
        val selectedSmartPlaylist = controls.selectedSmartPlaylistKind?.let { kind ->
            smartPlaylists.firstOrNull { it.kind == kind }
        }
        val selectedPlaylist = playlists.firstOrNull { it.id == controls.selectedPlaylistId }
        val playlistSongIds = playlistSongs.mapTo(mutableSetOf()) { it.id }

        PlaylistsUiState(
            smartPlaylists = smartPlaylists,
            selectedSmartPlaylist = selectedSmartPlaylist,
            playlists = playlists,
            selectedPlaylist = selectedPlaylist,
            playlistSongs = playlistSongs,
            availableSongs = songs.filterNot { it.id in playlistSongIds },
            newPlaylistName = controls.newPlaylistName,
            renamePlaylist = controls.dialogs.renamePlaylist?.let { target ->
                playlists.firstOrNull { it.id == target.id } ?: target
            },
            renameDraft = controls.dialogs.renameDraft,
            deleteConfirmationPlaylist = controls.dialogs.deletePlaylist?.let { target ->
                playlists.firstOrNull { it.id == target.id }
            },
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PlaylistsUiState(),
    )

    fun setNewPlaylistName(name: String) {
        newPlaylistName.value = name
    }

    fun createPlaylist() {
        val name = newPlaylistName.value.trim()
        if (name.isBlank()) return

        viewModelScope.launch {
            val playlistId = playlistRepository.createPlaylist(name)
            selectedPlaylistId.value = playlistId
            newPlaylistName.value = ""
        }
    }

    fun selectPlaylist(playlist: Playlist) {
        selectedSmartPlaylistKind.value = null
        selectedPlaylistId.value = playlist.id
    }

    fun selectSmartPlaylist(smartPlaylist: SmartPlaylist) {
        selectedPlaylistId.value = null
        selectedSmartPlaylistKind.value = smartPlaylist.kind
    }

    fun clearSelectedPlaylist() {
        selectedPlaylistId.value = null
        selectedSmartPlaylistKind.value = null
    }

    fun startRenamingPlaylist(playlist: Playlist) {
        dialogState.update {
            it.copy(
                renamePlaylist = playlist,
                renameDraft = playlist.name,
                deletePlaylist = null,
            )
        }
    }

    fun updateRenameDraft(name: String) {
        dialogState.update { it.copy(renameDraft = name) }
    }

    fun dismissRenamePlaylist() {
        dialogState.update { it.copy(renamePlaylist = null, renameDraft = "") }
    }

    fun confirmRenamePlaylist() {
        val state = dialogState.value
        val playlist = state.renamePlaylist ?: return
        val trimmed = state.renameDraft.trim()
        if (trimmed.isBlank()) return

        dialogState.update { it.copy(renamePlaylist = null, renameDraft = "") }
        viewModelScope.launch {
            playlistRepository.renamePlaylist(playlist.id, trimmed)
        }
    }

    fun requestDeletePlaylist(playlist: Playlist) {
        dialogState.update {
            it.copy(
                deletePlaylist = playlist,
                renamePlaylist = null,
            )
        }
    }

    fun dismissDeletePlaylist() {
        dialogState.update { it.copy(deletePlaylist = null) }
    }

    fun confirmDeletePlaylist() {
        val playlist = dialogState.value.deletePlaylist ?: return
        dialogState.update { it.copy(deletePlaylist = null) }
        if (selectedPlaylistId.value == playlist.id) {
            selectedPlaylistId.value = null
        }

        viewModelScope.launch {
            playlistRepository.deletePlaylist(playlist.id)
        }
    }

    fun addSong(song: Song) {
        val playlistId = selectedPlaylistId.value ?: return
        viewModelScope.launch {
            playlistRepository.addSongToPlaylist(playlistId, song.id)
        }
    }

    fun removeSong(song: Song) {
        val playlistId = selectedPlaylistId.value ?: return
        viewModelScope.launch {
            playlistRepository.removeSongFromPlaylist(playlistId, song.id)
        }
    }

    fun moveSong(fromIndex: Int, toIndex: Int) {
        val playlistId = selectedPlaylistId.value ?: return
        val currentSongs = uiState.value.playlistSongs
        val reordered = currentSongs.moveItem(fromIndex, toIndex)
        if (reordered === currentSongs) return

        viewModelScope.launch {
            playlistRepository.reorderPlaylistSongs(playlistId, reordered.map(Song::id))
        }
    }
}

private data class PlaylistDialogState(
    val renamePlaylist: Playlist? = null,
    val renameDraft: String = "",
    val deletePlaylist: Playlist? = null,
)

private data class PlaylistEditorControls(
    val selectedPlaylistId: Long?,
    val selectedSmartPlaylistKind: SmartPlaylistKind?,
    val newPlaylistName: String,
    val dialogs: PlaylistDialogState,
)

class PlaylistsViewModelFactory(
    private val playlistRepository: PlaylistRepository,
    private val songRepository: SongRepository,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(PlaylistsViewModel::class.java)) {
            return PlaylistsViewModel(playlistRepository, songRepository) as T
        }
        error("Unknown ViewModel class ${modelClass.name}")
    }
}
