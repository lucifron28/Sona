package com.example.sona.ui.nowplaying

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.sona.domain.model.Song
import com.example.sona.lyrics.LyricsRepository
import com.example.sona.lyrics.ParsedLyrics
import com.example.sona.lyrics.activeLyricLineIndex
import com.example.sona.lyrics.parseLyrics
import kotlinx.coroutines.launch

@Composable
internal fun ExpandableLyricsPanel(
    song: Song,
    positionMs: Long,
    lyricsRepository: LyricsRepository?,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (lyricsRepository == null) return

    var expanded by remember(song.id) { mutableStateOf(false) }
    var rawLyrics by remember(song.id) { mutableStateOf<String?>(null) }
    var parsedLyrics by remember(song.id) { mutableStateOf<ParsedLyrics?>(null) }
    var showEditDialog by remember(song.id) { mutableStateOf(false) }
    var draftLyrics by remember(song.id) { mutableStateOf("") }
    var loadError by remember(song.id) { mutableStateOf<String?>(null) }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(song.id) {
        val loaded = lyricsRepository.loadRawLyrics(song)
        rawLyrics = loaded
        parsedLyrics = loaded?.let(::parseLyrics)
    }

    val lrcPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                runCatching {
                    lyricsRepository.importLyricsFile(song.id, uri)
                }.onSuccess { parsed ->
                    val loaded = lyricsRepository.loadRawLyrics(song)
                    rawLyrics = loaded
                    parsedLyrics = parsed
                    loadError = null
                    expanded = true
                }.onFailure { error ->
                    loadError = error.message ?: "Unable to load lyrics file."
                }
            }
        }
    }

    Column(modifier = modifier.padding(top = 4.dp)) {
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
                    imageVector = Icons.Filled.Lyrics,
                    contentDescription = null,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Lyrics",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    val lyricsSummary = when {
                        parsedLyrics == null || parsedLyrics?.lines.isNullOrEmpty() -> "No lyrics added"
                        parsedLyrics?.isSynced == true -> "Synced LRC (${parsedLyrics?.lines?.size} lines)"
                        else -> "${parsedLyrics?.lines?.size} lines"
                    }
                    Text(
                        text = lyricsSummary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                IconButton(onClick = { lrcPickerLauncher.launch(arrayOf("*/*")) }) {
                    Icon(
                        imageVector = Icons.Filled.UploadFile,
                        contentDescription = "Import .lrc lyrics",
                    )
                }
                IconButton(
                    onClick = {
                        draftLyrics = rawLyrics.orEmpty()
                        showEditDialog = true
                    },
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Edit lyrics",
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Collapse lyrics" else "Expand lyrics",
                )
            }
        }

        AnimatedVisibility(visible = expanded) {
            val currentLyrics = parsedLyrics
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .heightIn(max = 240.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                loadError?.let { message ->
                    Text(
                        text = message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (currentLyrics == null || currentLyrics.lines.isEmpty()) {
                    Text(
                        text = "Import an .lrc file or tap edit to paste lyrics.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    val activeIndex = activeLyricLineIndex(currentLyrics, positionMs)
                    currentLyrics.lines.forEachIndexed { index, line ->
                        val isActive = index == activeIndex
                        Text(
                            text = line.text,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isActive) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .let { base ->
                                    val timestamp = line.timestampMs
                                    if (timestamp != null) {
                                        base.clickable { onSeek(timestamp) }
                                    } else {
                                        base
                                    }
                                }
                                .padding(vertical = 2.dp),
                        )
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text(text = "Edit lyrics") },
            text = {
                OutlinedTextField(
                    value = draftLyrics,
                    onValueChange = { draftLyrics = it },
                    label = { Text(text = "Plain text or [mm:ss.xx] LRC") },
                    minLines = 5,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showEditDialog = false
                        coroutineScope.launch {
                            val saved = lyricsRepository.saveLyrics(song.id, draftLyrics)
                            rawLyrics = draftLyrics.trim().takeIf { it.isNotEmpty() }
                            parsedLyrics = saved.takeIf { it.lines.isNotEmpty() }
                            loadError = null
                            expanded = true
                        }
                    },
                ) {
                    Text(text = "Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text(text = "Cancel")
                }
            },
        )
    }
}
