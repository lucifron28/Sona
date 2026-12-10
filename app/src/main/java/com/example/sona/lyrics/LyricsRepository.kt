package com.example.sona.lyrics

import android.content.Context
import android.net.Uri
import com.example.sona.domain.model.Song
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class LyricsRepository(
    private val context: Context,
) {
    suspend fun loadRawLyrics(song: Song): String? = withContext(Dispatchers.IO) {
        val savedFile = lyricsFile(song.id)
        if (savedFile.exists()) {
            return@withContext runCatching { savedFile.readText() }.getOrNull()
        }

        val sidecarFile = findSidecarLrc(song.uri)
        if (sidecarFile != null && sidecarFile.exists()) {
            return@withContext runCatching { sidecarFile.readText() }.getOrNull()
        }

        null
    }

    suspend fun saveLyrics(songId: Long, rawText: String): ParsedLyrics = withContext(Dispatchers.IO) {
        val trimmed = rawText.trim()
        val target = lyricsFile(songId)
        if (trimmed.isEmpty()) {
            target.delete()
            ParsedLyrics(emptyList(), isSynced = false)
        } else {
            target.parentFile?.mkdirs()
            target.writeText(trimmed)
            parseLyrics(trimmed)
        }
    }

    suspend fun importLyricsFile(songId: Long, uri: Uri): ParsedLyrics = withContext(Dispatchers.IO) {
        val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use {
            it.readText()
        } ?: error("Unable to read selected lyrics file.")
        saveLyrics(songId, content)
    }

    suspend fun clearLyrics(songId: Long) = withContext(Dispatchers.IO) {
        lyricsFile(songId).delete()
    }

    private fun lyricsFile(songId: Long): File =
        File(File(context.filesDir, "lyrics"), "$songId.lrc")

    private fun findSidecarLrc(songUri: String): File? = runCatching {
        val parsed = Uri.parse(songUri)
        if (parsed.scheme != "file") return null
        val path = parsed.path ?: return null
        val audioFile = File(path)
        val parent = audioFile.parentFile ?: return null
        File(parent, "${audioFile.nameWithoutExtension}.lrc")
    }.getOrNull()
}
