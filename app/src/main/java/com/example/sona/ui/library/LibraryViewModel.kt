package com.example.sona.ui.library

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.sona.data.repository.PlaylistRepository
import com.example.sona.data.repository.SongRepository
import com.example.sona.domain.model.Playlist
import com.example.sona.domain.model.Song
import com.example.sona.lyrics.LyricsRepository
import com.example.sona.storage.AppMusicStorage
import com.example.sona.storage.MediaStoreScanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LibraryViewModel(
    private val songRepository: SongRepository,
    private val playlistRepository: PlaylistRepository,
    private val appMusicStorage: AppMusicStorage,
    private val mediaStoreScanner: MediaStoreScanner,
    private val lyricsRepository: LyricsRepository? = null,
) : ViewModel() {
    private val importState = MutableStateFlow(ImportState())
    private val selectedFilter = MutableStateFlow(LibraryFilter.ALL)
    private val selectedSortOrder = MutableStateFlow(LibrarySortOrder.DATE_ADDED)
    private val selectedView = MutableStateFlow(LibraryView.SONGS)
    private val searchQuery = MutableStateFlow("")
    private val editFormState = MutableStateFlow<EditFormState?>(null)
    private val trackActionsSong = MutableStateFlow<Song?>(null)
    private val deleteConfirmationSong = MutableStateFlow<Song?>(null)
    private val selectedGroupKey = MutableStateFlow<LibraryGroupKey?>(null)
    private val filterAndSort = combine(
        selectedFilter,
        selectedSortOrder,
        ::Pair,
    )
    private val libraryControls = combine(
        filterAndSort,
        selectedView,
        searchQuery,
        editFormState,
        selectedGroupKey,
    ) { (filter, sortOrder), view, query, editForm, groupKey ->
        LibraryControlState(
            filter = filter,
            sortOrder = sortOrder,
            view = view,
            query = query,
            editForm = editForm,
            groupKey = groupKey,
        )
    }
    private val libraryActions = combine(
        trackActionsSong,
        deleteConfirmationSong,
    ) { actionSong, deleteSong ->
        LibraryActionState(
            actionSong = actionSong,
            deleteSong = deleteSong,
        )
    }

    private val libraryContent = combine(
        songRepository.songs,
        filterAndSort,
        selectedView,
        searchQuery,
        selectedGroupKey,
    ) { songs, (filter, sortOrder), view, query, groupKey ->
        val filteredBase = filterSongsForLibrary(songs, filter)
        val sortedSongs = if (filter == LibraryFilter.ALL || filter == LibraryFilter.FAVORITES) {
            sortSongsForLibrary(filteredBase, sortOrder)
        } else {
            filteredBase
        }
        val filteredSongs = searchSongsForLibrary(
            songs = sortedSongs,
            query = query,
        )
        val artistGroups = if (view == LibraryView.ARTISTS) {
            artistGroupsForLibrary(filteredSongs)
        } else {
            emptyList()
        }
        val albumGroups = if (view == LibraryView.ALBUMS) {
            albumGroupsForLibrary(filteredSongs)
        } else {
            emptyList()
        }
        val selectedGroup = groupKey
            ?.takeIf { it.view == view }
            ?.let { key ->
                val groups = when (key.view) {
                    LibraryView.ARTISTS -> artistGroups
                    LibraryView.ALBUMS -> albumGroups
                    LibraryView.SONGS -> emptyList()
                }
                groups.firstOrNull { group -> group.identity == key.identity }
            }
            ?.let { group -> SelectedLibraryGroup(view = view, group = group) }
        LibraryContentState(
            allSongs = songs,
            filteredSongs = filteredSongs,
            artistGroups = artistGroups,
            albumGroups = albumGroups,
            selectedGroup = selectedGroup,
        )
    }

    val uiState = combine(
        libraryContent,
        playlistRepository.playlists,
        importState,
        libraryControls,
        libraryActions,
    ) { content, playlists, importState, controls, actions ->
        val songs = content.allSongs
        val currentActionSong = actions.actionSong?.let { selected ->
            songs.firstOrNull { it.id == selected.id } ?: selected
        }
        val currentDeleteSong = actions.deleteSong?.let { selected ->
            songs.firstOrNull { it.id == selected.id }
        }

        LibraryUiState(
            songs = content.filteredSongs,
            artistGroups = content.artistGroups,
            albumGroups = content.albumGroups,
            librarySongCount = songs.size,
            selectedFilter = controls.filter,
            selectedSortOrder = controls.sortOrder,
            selectedView = controls.view,
            searchQuery = controls.query,
            isImporting = importState.isImporting,
            statusMessage = importState.statusMessage,
            errorMessage = importState.errorMessage,
            selectedGroup = content.selectedGroup,
            editState = controls.editForm?.toTrackEditState(songs),
            trackActionsState = currentActionSong?.let { song ->
                TrackActionsState(song = song, playlists = playlists)
            },
            deleteConfirmationSong = currentDeleteSong,
        )
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LibraryUiState(),
    )

    fun importAudio(uri: Uri) {
        viewModelScope.launch {
            importState.update { it.copy(isImporting = true, statusMessage = null, errorMessage = null) }

            runCatching {
                val song = appMusicStorage.importAudio(uri)
                songRepository.addSong(song)
            }.onFailure { error ->
                importState.update {
                    it.copy(
                        isImporting = false,
                        errorMessage = error.message ?: "Import failed.",
                    )
                }
            }.onSuccess {
                importState.update { it.copy(isImporting = false) }
            }
        }
    }

    fun scanDeviceMusic() {
        if (importState.value.isImporting) return
        viewModelScope.launch {
            importState.update { it.copy(isImporting = true, statusMessage = null, errorMessage = null) }

            runCatching {
                val discovered = mediaStoreScanner.scanAudio()
                var addedCount = 0
                for (song in discovered) {
                    val alreadyPresent = songRepository.getSongByUri(song.uri) != null
                    songRepository.addSong(song)
                    if (!alreadyPresent) addedCount++
                }
                discovered.size to addedCount
            }.onFailure { error ->
                importState.update {
                    it.copy(
                        isImporting = false,
                        errorMessage = error.message ?: "Device scan failed.",
                    )
                }
            }.onSuccess { (foundCount, addedCount) ->
                val message = when {
                    foundCount == 0 -> "No audio files found on device."
                    addedCount == 0 -> "Scanned $foundCount songs; library is up to date."
                    addedCount == 1 -> "Added 1 new song from device."
                    else -> "Added $addedCount new songs from device."
                }
                importState.update {
                    it.copy(
                        isImporting = false,
                        statusMessage = message,
                    )
                }
            }
        }
    }

    fun reportScanPermissionDenied() {
        importState.update {
            it.copy(errorMessage = "Audio permission is needed to scan device music.")
        }
    }

    fun clearStatusMessage() {
        importState.update { it.copy(statusMessage = null) }
    }

    fun clearError() {
        importState.update { it.copy(errorMessage = null) }
    }

    fun setFilter(filter: LibraryFilter) {
        selectedFilter.value = filter
        selectedGroupKey.value = null
    }

    fun setSortOrder(sortOrder: LibrarySortOrder) {
        selectedSortOrder.value = sortOrder
    }

    fun setView(view: LibraryView) {
        selectedView.value = view
        selectedGroupKey.value = null
    }

    fun setSearchQuery(query: String) {
        searchQuery.value = query
        selectedGroupKey.value = null
    }

    fun selectGroup(view: LibraryView, group: LibraryGroup) {
        if (view == LibraryView.SONGS) return
        selectedGroupKey.value = LibraryGroupKey(
            view = view,
            identity = group.identity,
        )
    }

    fun clearSelectedGroup() {
        selectedGroupKey.value = null
    }

    fun toggleFavorite(song: Song) {
        viewModelScope.launch {
            songRepository.setFavorite(song.id, !song.isFavorite)
        }
    }

    fun startEditing(song: Song) {
        trackActionsSong.value = null
        editFormState.value = EditFormState(
            song = song,
            title = song.title,
            artist = song.artist,
            album = song.album.orEmpty(),
        )
    }

    fun updateEditTitle(title: String) {
        editFormState.update { editForm ->
            editForm?.copy(title = title)
        }
    }

    fun updateEditArtist(artist: String) {
        editFormState.update { editForm ->
            editForm?.copy(artist = artist)
        }
    }

    fun updateEditAlbum(album: String) {
        editFormState.update { editForm ->
            editForm?.copy(album = album)
        }
    }

    fun dismissEditor() {
        editFormState.value = null
    }

    fun showTrackActions(song: Song) {
        trackActionsSong.value = song
    }

    fun dismissTrackActions() {
        trackActionsSong.value = null
    }

    fun renameFromTrackActions(song: Song) {
        trackActionsSong.value = null
        startEditing(song)
    }

    fun requestDeleteFromTrackActions(song: Song) {
        trackActionsSong.value = null
        deleteConfirmationSong.value = song
    }

    fun dismissDeleteConfirmation() {
        deleteConfirmationSong.value = null
    }

    fun confirmDeleteTrack() {
        val song = deleteConfirmationSong.value ?: return
        deleteConfirmationSong.value = null
        trackActionsSong.value = null
        editFormState.value = null

        viewModelScope.launch {
            songRepository.deleteSong(song)
            appMusicStorage.deleteStoredAudio(song)
            lyricsRepository?.clearLyrics(song.id)
        }
    }

    fun addTrackActionSongToPlaylist(playlist: Playlist) {
        val song = trackActionsSong.value ?: return
        viewModelScope.launch {
            playlistRepository.addSongToPlaylist(playlist.id, song.id)
            trackActionsSong.value = null
        }
    }

    fun saveEditedTrack() {
        val editForm = editFormState.value ?: return
        val title = editForm.title.trim()
        val artist = editForm.artist.trim()
        if (title.isBlank() || artist.isBlank()) return
        val album = editForm.album.trim().ifBlank { null }

        viewModelScope.launch {
            songRepository.updateSong(
                editForm.song.copy(
                    title = title,
                    artist = artist,
                    album = album,
                ),
            )
            editFormState.value = null
        }
    }
}

private data class ImportState(
    val isImporting: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
)

private data class LibraryControlState(
    val filter: LibraryFilter,
    val sortOrder: LibrarySortOrder,
    val view: LibraryView,
    val query: String,
    val editForm: EditFormState?,
    val groupKey: LibraryGroupKey?,
)

private data class LibraryActionState(
    val actionSong: Song?,
    val deleteSong: Song?,
)

private data class LibraryContentState(
    val allSongs: List<Song>,
    val filteredSongs: List<Song>,
    val artistGroups: List<LibraryGroup>,
    val albumGroups: List<LibraryGroup>,
    val selectedGroup: SelectedLibraryGroup?,
)

private data class LibraryGroupKey(
    val view: LibraryView,
    val identity: String,
)

private data class EditFormState(
    val song: Song,
    val title: String,
    val artist: String,
    val album: String = "",
) {
    fun toTrackEditState(songs: List<Song>): TrackEditState {
        val artistQuery = artist.trim()
        val suggestions = songs
            .asSequence()
            .map { it.artist.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
            .filter { suggestion ->
                suggestion.equals(artistQuery, ignoreCase = true).not() &&
                    (artistQuery.isBlank() || suggestion.contains(artistQuery, ignoreCase = true))
            }
            .sorted()
            .take(6)
            .toList()

        return TrackEditState(
            song = song,
            title = title,
            artist = artist,
            album = album,
            artistSuggestions = suggestions,
        )
    }
}

class LibraryViewModelFactory(
    private val songRepository: SongRepository,
    private val playlistRepository: PlaylistRepository,
    private val appMusicStorage: AppMusicStorage,
    private val mediaStoreScanner: MediaStoreScanner,
    private val lyricsRepository: LyricsRepository? = null,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(LibraryViewModel::class.java)) {
            return LibraryViewModel(
                songRepository,
                playlistRepository,
                appMusicStorage,
                mediaStoreScanner,
                lyricsRepository,
            ) as T
        }
        error("Unknown ViewModel class ${modelClass.name}")
    }
}
