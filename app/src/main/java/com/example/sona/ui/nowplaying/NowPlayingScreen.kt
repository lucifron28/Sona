package com.example.sona.ui.nowplaying

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.sona.core.utils.formatDuration
import com.example.sona.domain.model.Song
import com.example.sona.lyrics.LyricsRepository
import com.example.sona.playback.PlaybackRepeatMode
import com.example.sona.playback.PlaybackState
import com.example.sona.playback.SLEEP_TIMER_PRESET_MINUTES
import com.example.sona.playback.SUPPORTED_PLAYBACK_SPEEDS
import com.example.sona.playback.formatPlaybackSpeed
import com.example.sona.ui.components.SongArtwork
import kotlin.math.roundToInt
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

@Composable
private fun ExpandableQueuePanel(
    queue: List<Song>,
    currentSongId: Long,
    queueIndex: Int,
    onQueueSongClick: (Song) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onRemoveQueueSong: (Song) -> Unit,
    onClearQueue: () -> Unit,
    onSaveQueueClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (queue.isEmpty()) return

    var expanded by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val queueListState = rememberLazyListState()
    val rowHeightPx = with(density) { QueueRowHeight.toPx() }
    val queuePanelMaxHeightPx = with(density) { QueuePanelMaxHeight.toPx() }
    var reorderDrag by remember { mutableStateOf<QueueReorderDrag?>(null) }

    LaunchedEffect(queue.size) {
        if (queue.isEmpty()) expanded = false
    }
    LaunchedEffect(queue) {
        reorderDrag = reorderDrag?.takeIf { drag ->
            queue.any { song -> song.id == drag.songId }
        }
    }

    Column(modifier = modifier.padding(top = 8.dp)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded },
            color = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            shape = MaterialTheme.shapes.small,
            tonalElevation = 4.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                    contentDescription = null,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Queue",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = queueSummary(queueIndex = queueIndex, queueSize = queue.size),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                IconButton(onClick = onSaveQueueClick) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.PlaylistAdd,
                        contentDescription = "Save queue as playlist",
                    )
                }
                IconButton(onClick = onClearQueue) {
                    Icon(
                        imageVector = Icons.Filled.ClearAll,
                        contentDescription = "Clear queue",
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Collapse queue" else "Expand queue",
                )
            }
        }

        AnimatedVisibility(visible = expanded) {
            LazyColumn(
                state = queueListState,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .heightIn(max = QueuePanelMaxHeight)
                    .wrapContentHeight()
                    .clip(MaterialTheme.shapes.small)
                    .clipToBounds(),
            ) {
                val targetIndex = reorderDrag?.targetIndex(
                    queueSize = queue.size,
                    rowHeightPx = rowHeightPx,
                )
                val scrollOffsetPx = queueListState.firstVisibleItemIndex * rowHeightPx +
                    queueListState.firstVisibleItemScrollOffset

                itemsIndexed(
                    items = queue,
                    key = { _, song -> song.id },
                ) { index, song ->
                    Column {
                        DraggableQueueRow(
                            index = index,
                            song = song,
                            isCurrent = song.id == currentSongId,
                            isReorderActive = reorderDrag?.songId == song.id,
                            reorderOffsetY = queueRowReorderOffsetY(
                                index = index,
                                songId = song.id,
                                drag = reorderDrag,
                                targetIndex = targetIndex,
                                rowHeightPx = rowHeightPx,
                            ),
                            queueSize = queue.size,
                            onClick = { onQueueSongClick(song) },
                            onMoveUp = { onMoveQueueItem(index, index - 1) },
                            onMoveDown = { onMoveQueueItem(index, index + 1) },
                            onReorderStart = {
                                reorderDrag = QueueReorderDrag(
                                    songId = song.id,
                                    fromIndex = index,
                                    offsetY = 0f,
                                )
                            },
                            onReorderDrag = { dragAmount ->
                                reorderDrag = (reorderDrag ?: QueueReorderDrag(
                                    songId = song.id,
                                    fromIndex = index,
                                    offsetY = 0f,
                                )).let { drag ->
                                    if (drag.songId != song.id) {
                                        QueueReorderDrag(
                                            songId = song.id,
                                            fromIndex = index,
                                            offsetY = 0f,
                                        )
                                    } else {
                                        val visibleHeightPx = (queue.size * rowHeightPx)
                                            .coerceAtMost(queuePanelMaxHeightPx)
                                        val rowTopPx = drag.fromIndex * rowHeightPx
                                        val minQueueOffsetY = -drag.fromIndex * rowHeightPx
                                        val maxQueueOffsetY =
                                            (queue.lastIndex - drag.fromIndex) * rowHeightPx
                                        val minVisibleOffsetY = scrollOffsetPx - rowTopPx
                                        val maxVisibleOffsetY = scrollOffsetPx +
                                            visibleHeightPx -
                                            rowTopPx -
                                            rowHeightPx
                                        val minOffsetY = maxOf(minQueueOffsetY, minVisibleOffsetY)
                                        val maxOffsetY = minOf(maxQueueOffsetY, maxVisibleOffsetY)

                                        drag.copy(
                                            offsetY = (drag.offsetY + dragAmount)
                                                .coerceIn(minOffsetY, maxOffsetY),
                                        )
                                    }
                                }
                            },
                            onReorderEnd = {
                                val drag = reorderDrag
                                val finalTargetIndex = drag?.targetIndex(
                                    queueSize = queue.size,
                                    rowHeightPx = rowHeightPx,
                                )
                                reorderDrag = null

                                if (
                                    drag != null &&
                                    finalTargetIndex != null &&
                                    finalTargetIndex != drag.fromIndex
                                ) {
                                    onMoveQueueItem(drag.fromIndex, finalTargetIndex)
                                }
                            },
                            onReorderCancel = {
                                reorderDrag = null
                            },
                            onRemove = { onRemoveQueueSong(song) },
                        )
                        if (index < queue.lastIndex) HorizontalDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun DraggableQueueRow(
    index: Int,
    song: Song,
    isCurrent: Boolean,
    isReorderActive: Boolean,
    reorderOffsetY: Float,
    queueSize: Int,
    onClick: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onReorderStart: () -> Unit,
    onReorderDrag: (Float) -> Unit,
    onReorderEnd: () -> Unit,
    onReorderCancel: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
)
{
    var swipeOffsetX by remember(song.id) { mutableStateOf(0f) }
    var actionsExpanded by remember(song.id) { mutableStateOf(false) }
    val revealTrash = swipeOffsetX > TrashRevealDistancePx
    val animatedReorderOffsetY by animateFloatAsState(
        targetValue = reorderOffsetY,
        label = "Queue row reorder offset",
    )
    val displayedReorderOffsetY = if (isReorderActive) {
        reorderOffsetY
    } else {
        animatedReorderOffsetY
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .zIndex(if (isReorderActive) 1f else 0f),
    ) {
        val density = LocalDensity.current
        val removeThresholdPx = with(density) { maxWidth.toPx() * 0.34f }
        val maxSwipeOffsetPx = with(density) { maxWidth.toPx() * 0.48f }

        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    color = if (revealTrash) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        Color.Transparent
                    },
                ),
        ) {
            if (revealTrash) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = null,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(horizontal = 24.dp),
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }

        ListItem(
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = swipeOffsetX.roundToInt(),
                        y = displayedReorderOffsetY.roundToInt(),
                    )
                }
                .pointerInput(index, queueSize, song.id) {
                    detectHorizontalDragGestures(
                        onDragStart = {
                            onReorderCancel()
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            swipeOffsetX = (swipeOffsetX + dragAmount)
                                .coerceIn(0f, maxSwipeOffsetPx)
                        },
                        onDragEnd = {
                            val shouldRemove = swipeOffsetX >= removeThresholdPx
                            swipeOffsetX = 0f

                            if (shouldRemove) {
                                onRemove()
                            }
                        },
                        onDragCancel = {
                            swipeOffsetX = 0f
                        },
                    )
                }
                .clickable(onClick = onClick),
            leadingContent = {
                Text(
                    text = "${index + 1}",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isCurrent) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            },
            headlineContent = {
                Text(
                    text = song.title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = if (isCurrent) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
            },
            supportingContent = {
                Text(
                    text = if (isCurrent) {
                        "Now playing - ${song.artist}"
                    } else {
                        song.artist
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            trailingContent = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = formatDuration(song.durationMs),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    IconButton(onClick = onRemove) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = "Remove ${song.title} from queue",
                        )
                    }
                    Box {
                        IconButton(onClick = { actionsExpanded = true }) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = "Queue actions for ${song.title}",
                            )
                        }
                        DropdownMenu(
                            expanded = actionsExpanded,
                            onDismissRequest = { actionsExpanded = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text(text = "Move up") },
                                leadingIcon = {
                                    Icon(Icons.Filled.KeyboardArrowUp, contentDescription = null)
                                },
                                enabled = index > 0,
                                onClick = {
                                    actionsExpanded = false
                                    onMoveUp()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(text = "Move down") },
                                leadingIcon = {
                                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null)
                                },
                                enabled = index < queueSize - 1,
                                onClick = {
                                    actionsExpanded = false
                                    onMoveDown()
                                },
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(MaterialTheme.shapes.extraSmall)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .pointerInput(index, queueSize, song.id) {
                                detectVerticalDragGestures(
                                    onDragStart = {
                                        swipeOffsetX = 0f
                                        onReorderStart()
                                    },
                                    onVerticalDrag = { change, dragAmount ->
                                        change.consume()
                                        onReorderDrag(dragAmount)
                                    },
                                    onDragEnd = {
                                        onReorderEnd()
                                    },
                                    onDragCancel = {
                                        onReorderCancel()
                                    },
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DragHandle,
                            contentDescription = "Drag to reorder ${song.title}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
        )
    }
}

private data class QueueRemovalUndo(
    val song: Song,
    val index: Int,
)


private data class QueueReorderDrag(
    val songId: Long,
    val fromIndex: Int,
    val offsetY: Float,
) {
    fun targetIndex(
        queueSize: Int,
        rowHeightPx: Float,
    ): Int = (fromIndex + (offsetY / rowHeightPx).roundToInt())
        .coerceIn(0, queueSize - 1)
}

private fun queueRowReorderOffsetY(
    index: Int,
    songId: Long,
    drag: QueueReorderDrag?,
    targetIndex: Int?,
    rowHeightPx: Float,
): Float {
    if (drag == null || targetIndex == null) return 0f
    if (songId == drag.songId) return drag.offsetY

    return when {
        drag.fromIndex < targetIndex && index in (drag.fromIndex + 1)..targetIndex -> -rowHeightPx
        drag.fromIndex > targetIndex && index in targetIndex until drag.fromIndex -> rowHeightPx
        else -> 0f
    }
}

private fun queueSummary(
    queueIndex: Int,
    queueSize: Int,
): String = if (queueIndex >= 0) {
    "${queueIndex + 1} of $queueSize"
} else {
    "$queueSize tracks"
}

private val QueueRowHeight = 72.dp
private val QueuePanelMaxHeight = 360.dp
private const val TrashRevealDistancePx = 12f
