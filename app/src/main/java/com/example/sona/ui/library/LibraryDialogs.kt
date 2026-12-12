package com.example.sona.ui.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.sona.domain.model.Playlist
import com.example.sona.domain.model.Song

@Composable
@OptIn(ExperimentalMaterial3Api::class)
internal fun TrackActionsSheet(
    actionsState: TrackActionsState,
    onPlayNext: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onRename: (Song) -> Unit,
    onDelete: (Song) -> Unit,
    onAddToPlaylist: (Playlist) -> Unit,
    onToggleFavorite: (Song) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = actionsState.song.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = actionsState.song.artist,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            ActionSheetRow(
                icon = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.PlaylistPlay,
                        contentDescription = null,
                    )
                },
                label = "Play next",
                onClick = { onPlayNext(actionsState.song) },
            )
            ActionSheetRow(
                icon = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                        contentDescription = null,
                    )
                },
                label = "Add to queue",
                onClick = { onAddToQueue(actionsState.song) },
            )
            ActionSheetRow(
                icon = {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = null,
                    )
                },
                label = "Rename",
                onClick = { onRename(actionsState.song) },
            )
            ActionSheetRow(
                icon = {
                    Icon(
                        imageVector = if (actionsState.song.isFavorite) {
                            Icons.Filled.Favorite
                        } else {
                            Icons.Filled.FavoriteBorder
                        },
                        contentDescription = null,
                    )
                },
                label = if (actionsState.song.isFavorite) {
                    "Remove favorite"
                } else {
                    "Add favorite"
                },
                onClick = { onToggleFavorite(actionsState.song) },
            )
            ActionSheetRow(
                icon = {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                    )
                },
                label = "Delete from library",
                onClick = { onDelete(actionsState.song) },
                textColor = MaterialTheme.colorScheme.error,
            )

            Text(
                text = "Add to playlist",
                modifier = Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.titleSmall,
            )
            if (actionsState.playlists.isEmpty()) {
                Text(
                    text = "No playlists yet",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                actionsState.playlists.forEach { playlist ->
                    ActionSheetRow(
                        icon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.PlaylistAdd,
                                contentDescription = null,
                            )
                        },
                        label = playlist.name,
                        onClick = { onAddToPlaylist(playlist) },
                    )
                }
            }
        }
    }
}

@Composable
internal fun ActionSheetRow(
    icon: @Composable () -> Unit,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    textColor: Color? = null,
) {
    ListItem(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        leadingContent = icon,
        headlineContent = {
            Text(
                text = label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = textColor ?: MaterialTheme.colorScheme.onSurface,
            )
        },
    )
}

@Composable
internal fun DeleteTrackDialog(
    song: Song,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Delete track?") },
        text = {
            Text(
                text = "Remove \"${song.title}\" from your library and playlists. Sona's stored audio copy will also be deleted.",
            )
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
internal fun TrackEditDialog(
    editState: TrackEditState,
    onTitleChange: (String) -> Unit,
    onArtistChange: (String) -> Unit,
    onAlbumChange: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Edit track") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = editState.title,
                    onValueChange = onTitleChange,
                    label = { Text(text = "Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = editState.artist,
                    onValueChange = onArtistChange,
                    label = { Text(text = "Artist") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = editState.album,
                    onValueChange = onAlbumChange,
                    label = { Text(text = "Album") },
                    placeholder = { Text(text = "Optional") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (editState.artistSuggestions.isNotEmpty()) {
                    Text(
                        text = "Existing artists",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        editState.artistSuggestions.forEach { artist ->
                            FilterChip(
                                selected = false,
                                onClick = { onArtistChange(artist) },
                                label = { Text(text = artist) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onSave,
                enabled = editState.title.isNotBlank() && editState.artist.isNotBlank(),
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
