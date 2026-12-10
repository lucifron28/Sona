package com.example.sona.ui.playlists

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RemoveCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.sona.domain.model.Playlist
import com.example.sona.domain.model.Song

@Composable
fun PlaylistsScreen(
    contentPadding: PaddingValues,
    uiState: PlaylistsUiState,
    onNameChange: (String) -> Unit,
    onCreatePlaylist: () -> Unit,
    onSelectPlaylist: (Playlist) -> Unit,
    onSelectSmartPlaylist: (SmartPlaylist) -> Unit,
    onBackToPlaylists: () -> Unit,
    onRenamePlaylist: (Playlist) -> Unit,
    onRenameDraftChange: (String) -> Unit,
    onConfirmRenamePlaylist: () -> Unit,
    onDismissRenamePlaylist: () -> Unit,
    onRequestDeletePlaylist: (Playlist) -> Unit,
    onConfirmDeletePlaylist: () -> Unit,
    onDismissDeletePlaylist: () -> Unit,
    onAddSong: (Song) -> Unit,
    onRemoveSong: (Song) -> Unit,
    onMoveSong: (Int, Int) -> Unit,
    onPlaySongs: (List<Song>) -> Unit,
    onPlaySongInList: (Song, List<Song>) -> Unit,
    modifier: Modifier = Modifier,
) {
    when {
        uiState.selectedSmartPlaylist != null -> {
            SmartPlaylistDetail(
                contentPadding = contentPadding,
                smartPlaylist = uiState.selectedSmartPlaylist,
                onBack = onBackToPlaylists,
                onPlayAll = { onPlaySongs(uiState.selectedSmartPlaylist.songs) },
                onSongClick = { song ->
                    onPlaySongInList(song, uiState.selectedSmartPlaylist.songs)
                },
                modifier = modifier,
            )
        }
        uiState.selectedPlaylist != null -> {
            PlaylistDetail(
                contentPadding = contentPadding,
                uiState = uiState,
                onBack = onBackToPlaylists,
                onRenamePlaylist = { onRenamePlaylist(uiState.selectedPlaylist) },
                onDeletePlaylist = { onRequestDeletePlaylist(uiState.selectedPlaylist) },
                onAddSong = onAddSong,
                onRemoveSong = onRemoveSong,
                onMoveSong = onMoveSong,
                onPlaySongs = onPlaySongs,
                modifier = modifier,
            )
        }
        else -> {
            PlaylistList(
                contentPadding = contentPadding,
                uiState = uiState,
                onNameChange = onNameChange,
                onCreatePlaylist = onCreatePlaylist,
                onSelectPlaylist = onSelectPlaylist,
                onSelectSmartPlaylist = onSelectSmartPlaylist,
                onPlaySongs = onPlaySongs,
                onRenamePlaylist = onRenamePlaylist,
                onDeletePlaylist = onRequestDeletePlaylist,
                modifier = modifier,
            )
        }
    }

    uiState.renamePlaylist?.let {
        RenamePlaylistDialog(
            nameDraft = uiState.renameDraft,
            onNameChange = onRenameDraftChange,
            onConfirm = onConfirmRenamePlaylist,
            onDismiss = onDismissRenamePlaylist,
        )
    }

    uiState.deleteConfirmationPlaylist?.let { playlist ->
        DeletePlaylistDialog(
            playlist = playlist,
            onConfirm = onConfirmDeletePlaylist,
            onDismiss = onDismissDeletePlaylist,
        )
    }
}

@Composable
private fun PlaylistList(
    contentPadding: PaddingValues,
    uiState: PlaylistsUiState,
    onNameChange: (String) -> Unit,
    onCreatePlaylist: () -> Unit,
    onSelectPlaylist: (Playlist) -> Unit,
    onSelectSmartPlaylist: (SmartPlaylist) -> Unit,
    onPlaySongs: (List<Song>) -> Unit,
    onRenamePlaylist: (Playlist) -> Unit,
    onDeletePlaylist: (Playlist) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Playlists",
            style = MaterialTheme.typography.titleLarge,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = uiState.newPlaylistName,
                onValueChange = onNameChange,
                modifier = Modifier.weight(1f),
                label = { Text(text = "New playlist") },
                singleLine = true,
            )
            Button(onClick = onCreatePlaylist) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = null,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = "Create")
            }
        }

        LazyColumn(modifier = Modifier.weight(1f)) {
            if (uiState.smartPlaylists.isNotEmpty()) {
                item(key = "smart_header") {
                    Text(
                        text = "Smart playlists",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 4.dp, bottom = 4.dp),
                    )
                }
                items(
                    items = uiState.smartPlaylists,
                    key = { smart -> "smart_${smart.kind.name}" },
                ) { smartPlaylist ->
                    val countLabel = if (smartPlaylist.songs.size == 1) {
                        "1 song"
                    } else {
                        "${smartPlaylist.songs.size} songs"
                    }
                    ListItem(
                        modifier = Modifier.clickable { onSelectSmartPlaylist(smartPlaylist) },
                        headlineContent = {
                            Text(
                                text = smartPlaylist.kind.title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        supportingContent = {
                            Text(text = countLabel)
                        },
                        trailingContent = {
                            IconButton(
                                onClick = { onPlaySongs(smartPlaylist.songs) },
                                enabled = smartPlaylist.songs.isNotEmpty(),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = "Play ${smartPlaylist.kind.title}",
                                )
                            }
                        },
                    )
                    HorizontalDivider()
                }
            }

            item(key = "your_playlists_header") {
                Text(
                    text = "Your playlists",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                )
            }

            if (uiState.playlists.isEmpty()) {
                item(key = "empty_playlists") {
                    Text(
                        text = "Create a playlist to group songs from your library.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            } else {
                items(
                    items = uiState.playlists,
                    key = { playlist -> playlist.id },
                ) { playlist ->
                    var menuExpanded by remember(playlist.id) { mutableStateOf(false) }
                    ListItem(
                        modifier = Modifier.clickable { onSelectPlaylist(playlist) },
                        headlineContent = {
                            Text(
                                text = playlist.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        supportingContent = {
                            Text(text = "Tap to edit")
                        },
                        trailingContent = {
                            androidx.compose.foundation.layout.Box {
                                IconButton(onClick = { menuExpanded = true }) {
                                    Icon(
                                        imageVector = Icons.Filled.MoreVert,
                                        contentDescription = "More actions for ${playlist.name}",
                                    )
                                }
                                DropdownMenu(
                                    expanded = menuExpanded,
                                    onDismissRequest = { menuExpanded = false },
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Rename") },
                                        leadingIcon = {
                                            Icon(Icons.Filled.Edit, contentDescription = null)
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            onRenamePlaylist(playlist)
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "Delete",
                                                color = MaterialTheme.colorScheme.error,
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Filled.Delete,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error,
                                            )
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            onDeletePlaylist(playlist)
                                        },
                                    )
                                }
                            }
                        },
                    )
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun SmartPlaylistDetail(
    contentPadding: PaddingValues,
    smartPlaylist: SmartPlaylist,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onSongClick: (Song) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                )
            }
            Text(
                text = smartPlaylist.kind.title,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            IconButton(
                onClick = onPlayAll,
                enabled = smartPlaylist.songs.isNotEmpty(),
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = "Play ${smartPlaylist.kind.title}",
                )
            }
        }

        if (smartPlaylist.songs.isEmpty()) {
            Text(
                text = "No songs match this smart playlist yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            LazyColumn(modifier = Modifier.weight(1f)) {
                items(
                    items = smartPlaylist.songs,
                    key = { song -> song.id },
                ) { song ->
                    ListItem(
                        modifier = Modifier.clickable { onSongClick(song) },
                        headlineContent = {
                            Text(
                                text = song.title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        supportingContent = {
                            Text(
                                text = song.artist,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun PlaylistDetail(
    contentPadding: PaddingValues,
    uiState: PlaylistsUiState,
    onBack: () -> Unit,
    onRenamePlaylist: () -> Unit,
    onDeletePlaylist: () -> Unit,
    onAddSong: (Song) -> Unit,
    onRemoveSong: (Song) -> Unit,
    onMoveSong: (Int, Int) -> Unit,
    onPlaySongs: (List<Song>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedPlaylist = uiState.selectedPlaylist ?: return
    var headerMenuExpanded by remember(selectedPlaylist.id) { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                )
            }
            Text(
                text = selectedPlaylist.name,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            IconButton(
                onClick = { onPlaySongs(uiState.playlistSongs) },
                enabled = uiState.playlistSongs.isNotEmpty(),
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = "Play playlist",
                )
            }
            androidx.compose.foundation.layout.Box {
                IconButton(onClick = { headerMenuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = "Playlist options",
                    )
                }
                DropdownMenu(
                    expanded = headerMenuExpanded,
                    onDismissRequest = { headerMenuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text("Rename playlist") },
                        leadingIcon = {
                            Icon(Icons.Filled.Edit, contentDescription = null)
                        },
                        onClick = {
                            headerMenuExpanded = false
                            onRenamePlaylist()
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "Delete playlist",
                                color = MaterialTheme.colorScheme.error,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                            )
                        },
                        onClick = {
                            headerMenuExpanded = false
                            onDeletePlaylist()
                        },
                    )
                }
            }
        }

        Text(
            text = "In this playlist",
            style = MaterialTheme.typography.titleMedium,
        )
        if (uiState.playlistSongs.isEmpty()) {
            Text(
                text = "Add songs from your library below.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            PlaylistSongList(
                songs = uiState.playlistSongs,
                modifier = Modifier.weight(1f),
                onMoveUp = { index -> onMoveSong(index, index - 1) },
                onMoveDown = { index -> onMoveSong(index, index + 1) },
                onRemoveSong = onRemoveSong,
            )
        }

        Text(
            text = "Add from library",
            style = MaterialTheme.typography.titleMedium,
        )
        if (uiState.availableSongs.isEmpty()) {
            Text(
                text = "Every library song is already in this playlist.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            SongList(
                songs = uiState.availableSongs,
                modifier = Modifier.weight(1f),
                actionIcon = Icons.Filled.Add,
                actionContentDescription = "Add to playlist",
                onAction = onAddSong,
            )
        }
    }
}

@Composable
private fun PlaylistSongList(
    songs: List<Song>,
    onMoveUp: (Int) -> Unit,
    onMoveDown: (Int) -> Unit,
    onRemoveSong: (Song) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier = modifier.fillMaxWidth()) {
        itemsIndexed(
            items = songs,
            key = { _, song -> song.id },
        ) { index, song ->
            ListItem(
                headlineContent = {
                    Text(
                        text = song.title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                supportingContent = {
                    Text(
                        text = song.artist,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                trailingContent = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { onMoveUp(index) },
                            enabled = index > 0,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.KeyboardArrowUp,
                                contentDescription = "Move ${song.title} up",
                            )
                        }
                        IconButton(
                            onClick = { onMoveDown(index) },
                            enabled = index < songs.lastIndex,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.KeyboardArrowDown,
                                contentDescription = "Move ${song.title} down",
                            )
                        }
                        IconButton(onClick = { onRemoveSong(song) }) {
                            Icon(
                                imageVector = Icons.Filled.RemoveCircle,
                                contentDescription = "Remove from playlist",
                            )
                        }
                    }
                },
            )
            HorizontalDivider()
        }
    }
}

@Composable
private fun RenamePlaylistDialog(
    nameDraft: String,
    onNameChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Rename playlist") },
        text = {
            OutlinedTextField(
                value = nameDraft,
                onValueChange = onNameChange,
                label = { Text(text = "Playlist name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                enabled = nameDraft.isNotBlank(),
            ) {
                Text(text = "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "Cancel")
            }
        },
    )
}

@Composable
private fun DeletePlaylistDialog(
    playlist: Playlist,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Delete playlist?") },
        text = {
            Text(text = "Delete \"${playlist.name}\"? Songs in your library won't be deleted.")
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = "Delete",
                    color = MaterialTheme.colorScheme.error,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "Cancel")
            }
        },
    )
}

@Composable
private fun SongList(
    songs: List<Song>,
    actionIcon: ImageVector,
    actionContentDescription: String,
    onAction: (Song) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier = modifier.fillMaxWidth()) {
        items(
            items = songs,
            key = { song -> song.id },
        ) { song ->
            ListItem(
                headlineContent = {
                    Text(
                        text = song.title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                supportingContent = {
                    Text(
                        text = song.artist,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                trailingContent = {
                    IconButton(
                        onClick = { onAction(song) },
                    ) {
                        Icon(
                            imageVector = actionIcon,
                            contentDescription = actionContentDescription,
                        )
                    }
                },
            )
            HorizontalDivider()
        }
    }
}
