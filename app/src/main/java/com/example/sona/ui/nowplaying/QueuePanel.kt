package com.example.sona.ui.nowplaying

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.sona.core.utils.formatDuration
import com.example.sona.domain.model.Song
import kotlin.math.roundToInt

@Composable
internal fun ExpandableQueuePanel(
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
internal fun DraggableQueueRow(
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
) {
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

internal data class QueueReorderDrag(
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

internal fun queueRowReorderOffsetY(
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

internal fun queueSummary(
    queueIndex: Int,
    queueSize: Int,
): String = if (queueIndex >= 0) {
    "${queueIndex + 1} of $queueSize"
} else {
    "$queueSize tracks"
}

internal val QueueRowHeight = 72.dp
internal val QueuePanelMaxHeight = 360.dp
internal const val TrashRevealDistancePx = 12f
