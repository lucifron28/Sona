package com.example.sona.ui.nowplaying

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.sona.core.utils.formatDuration
import com.example.sona.domain.model.Song
import com.example.sona.lyrics.LyricsRepository
import com.example.sona.playback.PlaybackRepeatMode
import com.example.sona.playback.PlaybackState
import com.example.sona.playback.SLEEP_TIMER_PRESET_MINUTES
import com.example.sona.playback.SUPPORTED_PLAYBACK_SPEEDS
import com.example.sona.playback.formatPlaybackSpeed
import com.example.sona.ui.components.SongArtwork
import kotlinx.coroutines.launch

@Composable
fun NowPlayingScreen(
    contentPadding: PaddingValues,
    playbackState: PlaybackState,
    onPlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeatMode: () -> Unit,
    onSetPlaybackSpeed: (Float) -> Unit,
    onSetSleepTimerMinutes: (Int) -> Unit,
    onSetSleepAfterCurrentTrack: () -> Unit,
    onCancelSleepTimer: () -> Unit,
    onQueueSongClick: (Song) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onRemoveQueueSong: (Song) -> Unit,
    onUndoQueueRemoval: (Song, Int) -> Unit,
    onClearQueue: () -> Unit = {},
    onSaveQueueAsPlaylist: (String, List<Song>) -> Unit = { _, _ -> },
    isFavorite: Boolean = false,
    onToggleFavorite: (Song) -> Unit = {},
    lyricsRepository: LyricsRepository? = null,
    modifier: Modifier = Modifier,
) {
    val queueSnackbarHostState = remember { SnackbarHostState() }
    var pendingQueueRemoval by remember { mutableStateOf<QueueRemovalUndo?>(null) }
    var showSaveQueueDialog by remember { mutableStateOf(false) }
    var saveQueueName by remember { mutableStateOf("Queue") }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(pendingQueueRemoval) {
        pendingQueueRemoval?.let { removal ->
            if (
                queueSnackbarHostState.showSnackbar(
                    message = "Removed from queue",
                    actionLabel = "Undo",
                    withDismissAction = true,
                ) == SnackbarResult.ActionPerformed
            ) {
                onUndoQueueRemoval(removal.song, removal.index)
            }
            pendingQueueRemoval = null
        }
    }

    if (playbackState.currentSong == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(contentPadding),
        ) {
            EmptyNowPlaying(
                contentPadding = PaddingValues(),
                modifier = Modifier,
            )
            SnackbarHost(
                hostState = queueSnackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(12.dp),
            )
        }
        return
    }

    val currentSong = playbackState.currentSong
    val durationMs = playbackState.durationMs.coerceAtLeast(0L)
    val positionMs = playbackState.positionMs
        .coerceAtLeast(0L)
        .coerceAtMost(durationMs.takeIf { it > 0L } ?: Long.MAX_VALUE)


    val removeQueueSongWithUndo: (Song) -> Unit = { song ->
        val queueItemIndex = playbackState.queue.indexOfFirst { it.id == song.id }
        if (queueItemIndex >= 0) {
            pendingQueueRemoval = QueueRemovalUndo(song, queueItemIndex)
            onRemoveQueueSong(song)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(contentPadding),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SongArtwork(
                artworkUri = currentSong.artworkUri,
                isPlaying = playbackState.isPlaying,
                modifier = Modifier
                    .fillMaxWidth(0.72f)
                    .aspectRatio(1f)
                    .padding(top = 8.dp),
                spinLogoWithVinyl = true,
            )
            Text(
                text = currentSong.title,
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Text(
                text = currentSong.artist,
                modifier = Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            QueueLabel(
                queueIndex = playbackState.queueIndex,
                queueSize = playbackState.queueSize,
                modifier = Modifier.padding(top = 8.dp),
            )

            PlaybackProgress(
                positionMs = positionMs,
                durationMs = durationMs,
                onSeek = onSeek,
            )

            PlaybackModeControls(
                isShuffleEnabled = playbackState.isShuffleEnabled,
                repeatMode = playbackState.repeatMode,
                playbackSpeed = playbackState.playbackSpeed,
                sleepTimerRemainingMs = playbackState.sleepTimerRemainingMs,
                sleepAfterCurrentTrack = playbackState.sleepAfterCurrentTrack,
                isFavorite = isFavorite,
                onToggleFavorite = { onToggleFavorite(currentSong) },
                onToggleShuffle = onToggleShuffle,
                onCycleRepeatMode = onCycleRepeatMode,
                onSetPlaybackSpeed = onSetPlaybackSpeed,
                onSetSleepTimerMinutes = onSetSleepTimerMinutes,
                onSetSleepAfterCurrentTrack = onSetSleepAfterCurrentTrack,
                onCancelSleepTimer = onCancelSleepTimer,
            )

            PlaybackControls(
                isPlaying = playbackState.isPlaying,
                onPlayPause = onPlayPause,
                onSkipNext = onSkipNext,
                onSkipPrevious = onSkipPrevious,
            )

            ExpandableLyricsPanel(
                song = currentSong,
                positionMs = positionMs,
                lyricsRepository = lyricsRepository,
                onSeek = onSeek,
                modifier = Modifier.fillMaxWidth(),
            )

            ExpandableQueuePanel(
                queue = playbackState.queue,
                currentSongId = currentSong.id,
                queueIndex = playbackState.queueIndex,
                onQueueSongClick = onQueueSongClick,
                onMoveQueueItem = onMoveQueueItem,
                onRemoveQueueSong = removeQueueSongWithUndo,
                onClearQueue = onClearQueue,
                onSaveQueueClick = {
                    saveQueueName = "Queue"
                    showSaveQueueDialog = true
                },
                modifier = Modifier.fillMaxWidth(),
            )

            playbackState.errorMessage?.let { errorMessage ->
                Text(
                    text = errorMessage,
                    modifier = Modifier.padding(top = 24.dp),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
            }
        }
        SnackbarHost(
            hostState = queueSnackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(12.dp),
        )
    }

    if (showSaveQueueDialog) {
        AlertDialog(
            onDismissRequest = { showSaveQueueDialog = false },
            title = { Text(text = "Save queue as playlist") },
            text = {
                OutlinedTextField(
                    value = saveQueueName,
                    onValueChange = { saveQueueName = it },
                    label = { Text(text = "Playlist name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = saveQueueName.trim()
                        if (trimmed.isNotEmpty()) {
                            onSaveQueueAsPlaylist(trimmed, playbackState.queue)
                            showSaveQueueDialog = false
                            coroutineScope.launch {
                                queueSnackbarHostState.showSnackbar("Saved queue to \"$trimmed\"")
                            }
                        }
                    },
                    enabled = saveQueueName.isNotBlank(),
                ) {
                    Text(text = "Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveQueueDialog = false }) {
                    Text(text = "Cancel")
                }
            },
        )
    }
}

@Composable
private fun EmptyNowPlaying(
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = "Nothing playing",
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "Choose a song from Library.",
                modifier = Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun QueueLabel(
    queueIndex: Int,
    queueSize: Int,
    modifier: Modifier = Modifier,
) {
    if (queueIndex < 0 || queueSize <= 0) return

    Text(
        text = "${queueIndex + 1} of $queueSize",
        modifier = modifier,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun PlaybackProgress(
    positionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sliderMax = durationMs.takeIf { it > 0L } ?: 1L

    Column(modifier = modifier.fillMaxWidth()) {
        Slider(
            value = positionMs.toFloat().coerceIn(0f, sliderMax.toFloat()),
            onValueChange = { onSeek(it.toLong()) },
            valueRange = 0f..sliderMax.toFloat(),
            enabled = durationMs > 0L,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = formatDuration(positionMs),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = formatDuration(durationMs),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PlaybackModeControls(
    isShuffleEnabled: Boolean,
    repeatMode: PlaybackRepeatMode,
    playbackSpeed: Float,
    sleepTimerRemainingMs: Long?,
    sleepAfterCurrentTrack: Boolean,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeatMode: () -> Unit,
    onSetPlaybackSpeed: (Float) -> Unit,
    onSetSleepTimerMinutes: (Int) -> Unit,
    onSetSleepAfterCurrentTrack: () -> Unit,
    onCancelSleepTimer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var speedMenuExpanded by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    val sleepTimerActive = sleepTimerRemainingMs != null || sleepAfterCurrentTrack

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onToggleShuffle) {
                Icon(
                    imageVector = Icons.Filled.Shuffle,
                    contentDescription = if (isShuffleEnabled) {
                        "Disable shuffle"
                    } else {
                        "Enable shuffle"
                    },
                    tint = if (isShuffleEnabled) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            IconButton(onClick = onCycleRepeatMode) {
                Icon(
                    imageVector = when (repeatMode) {
                        PlaybackRepeatMode.ONE -> Icons.Filled.RepeatOne
                        PlaybackRepeatMode.OFF,
                        PlaybackRepeatMode.ALL,
                        -> Icons.Filled.Repeat
                    },
                    contentDescription = when (repeatMode) {
                        PlaybackRepeatMode.OFF -> "Repeat off"
                        PlaybackRepeatMode.ALL -> "Repeat all"
                        PlaybackRepeatMode.ONE -> "Repeat one"
                    },
                    tint = if (repeatMode == PlaybackRepeatMode.OFF) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                )
            }
            Box {
                TextButton(onClick = { speedMenuExpanded = true }) {
                    Text(
                        text = formatPlaybackSpeed(playbackSpeed),
                        color = if (playbackSpeed == 1.0f) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                    )
                }
                DropdownMenu(
                    expanded = speedMenuExpanded,
                    onDismissRequest = { speedMenuExpanded = false },
                ) {
                    SUPPORTED_PLAYBACK_SPEEDS.forEach { speed ->
                        DropdownMenuItem(
                            text = { Text(formatPlaybackSpeed(speed)) },
                            onClick = {
                                speedMenuExpanded = false
                                onSetPlaybackSpeed(speed)
                            },
                        )
                    }
                }
            }
            IconButton(onClick = { showSleepTimerDialog = true }) {
                Icon(
                    imageVector = Icons.Filled.Bedtime,
                    contentDescription = "Sleep timer",
                    tint = if (sleepTimerActive) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (isFavorite) {
                        Icons.Filled.Favorite
                    } else {
                        Icons.Filled.FavoriteBorder
                    },
                    contentDescription = if (isFavorite) {
                        "Remove favorite"
                    } else {
                        "Add favorite"
                    },
                    tint = if (isFavorite) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }

        if (sleepTimerActive) {
            val statusText = when {
                sleepAfterCurrentTrack -> "Sleep timer: end of track"
                sleepTimerRemainingMs != null -> "Sleep timer: ${formatDuration(sleepTimerRemainingMs)}"
                else -> ""
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clickable { showSleepTimerDialog = true },
            )
        }
    }

    if (showSleepTimerDialog) {
        SleepTimerDialog(
            sleepTimerActive = sleepTimerActive,
            onSelectMinutes = { minutes ->
                showSleepTimerDialog = false
                onSetSleepTimerMinutes(minutes)
            },
            onSelectEndOfTrack = {
                showSleepTimerDialog = false
                onSetSleepAfterCurrentTrack()
            },
            onTurnOff = {
                showSleepTimerDialog = false
                onCancelSleepTimer()
            },
            onDismiss = { showSleepTimerDialog = false },
        )
    }
}

@Composable
private fun SleepTimerDialog(
    sleepTimerActive: Boolean,
    onSelectMinutes: (Int) -> Unit,
    onSelectEndOfTrack: () -> Unit,
    onTurnOff: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Sleep timer") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SLEEP_TIMER_PRESET_MINUTES.forEach { minutes ->
                    ListItem(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectMinutes(minutes) },
                        headlineContent = { Text(text = "$minutes minutes") },
                    )
                }
                ListItem(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onSelectEndOfTrack),
                    headlineContent = { Text(text = "End of current track") },
                )
                if (sleepTimerActive) {
                    ListItem(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onTurnOff),
                        headlineContent = {
                            Text(
                                text = "Turn off timer",
                                color = MaterialTheme.colorScheme.error,
                            )
                        },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "Close")
            }
        },
    )
}

@Composable
private fun PlaybackControls(
    isPlaying: Boolean,
    onPlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onSkipPrevious) {
            Icon(
                imageVector = Icons.Filled.SkipPrevious,
                contentDescription = "Previous",
            )
        }
        FilledIconButton(
            onClick = onPlayPause,
            modifier = Modifier.size(64.dp),
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
                modifier = Modifier.size(36.dp),
            )
        }
        IconButton(onClick = onSkipNext) {
            Icon(
                imageVector = Icons.Filled.SkipNext,
                contentDescription = "Next",
            )
        }
    }
}

private data class QueueRemovalUndo(
    val song: Song,
    val index: Int,
)
