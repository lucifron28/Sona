package com.example.sona.ui.playlists

import com.example.sona.domain.model.Playlist
import com.example.sona.domain.model.Song
import com.example.sona.ui.library.LibraryFilter

enum class SmartPlaylistKind(
    val title: String,
    val filter: LibraryFilter,
) {
    MOST_PLAYED("Most played", LibraryFilter.MOST_PLAYED),
    RECENTLY_ADDED("Recently added", LibraryFilter.RECENTLY_ADDED),
    RECENTLY_PLAYED("Recently played", LibraryFilter.RECENT),
    FAVORITES("Favorites", LibraryFilter.FAVORITES),
}

data class SmartPlaylist(
    val kind: SmartPlaylistKind,
    val songs: List<Song>,
)

data class PlaylistsUiState(
    val smartPlaylists: List<SmartPlaylist> = emptyList(),
    val selectedSmartPlaylist: SmartPlaylist? = null,
    val playlists: List<Playlist> = emptyList(),
    val selectedPlaylist: Playlist? = null,
    val playlistSongs: List<Song> = emptyList(),
    val availableSongs: List<Song> = emptyList(),
    val newPlaylistName: String = "",
    val renamePlaylist: Playlist? = null,
    val renameDraft: String = "",
    val deleteConfirmationPlaylist: Playlist? = null,
)
