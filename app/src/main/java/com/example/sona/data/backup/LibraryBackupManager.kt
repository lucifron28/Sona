package com.example.sona.data.backup

import android.content.Context
import android.net.Uri
import com.example.sona.data.repository.PlaylistRepository
import com.example.sona.data.repository.SongRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

data class BackupOperationSummary(
    val songCount: Int,
    val playlistCount: Int,
)

class LibraryBackupManager(
    private val context: Context,
    private val songRepository: SongRepository,
    private val playlistRepository: PlaylistRepository,
    private val now: () -> Long = { System.currentTimeMillis() },
) {
    suspend fun exportToUri(uri: Uri): BackupOperationSummary = withContext(Dispatchers.IO) {
        val songs = songRepository.songs.first()
        val playlists = playlistRepository.playlists.first()
        val playlistsWithSongs = playlists.map { playlist ->
            playlist to playlistRepository.observePlaylistSongs(playlist.id).first()
        }
        val backup = buildBackupData(
            songs = songs,
            playlistsWithSongs = playlistsWithSongs,
            exportedAt = now(),
        )
        val json = LibraryBackupCodec.encode(backup)
        context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { writer ->
            writer.write(json)
        } ?: error("Unable to open destination file for backup.")

        BackupOperationSummary(
            songCount = songs.size,
            playlistCount = playlists.size,
        )
    }

    suspend fun importFromUri(uri: Uri): BackupOperationSummary = withContext(Dispatchers.IO) {
        val rawJson = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use {
            it.readText()
        } ?: error("Unable to open selected backup file.")
        val backup = LibraryBackupCodec.decode(rawJson)

        val uriToSongId = mutableMapOf<String, Long>()
        var songsRestored = 0
        for (record in backup.songs) {
            val existing = songRepository.getSongByUri(record.uri)
            val songId = if (existing != null) {
                val updated = existing.copy(
                    title = record.title.ifBlank { existing.title },
                    artist = record.artist.ifBlank { existing.artist },
                    album = record.album ?: existing.album,
                    isFavorite = existing.isFavorite || record.isFavorite,
                    playCount = maxOf(existing.playCount, record.playCount),
                    lastPlayedAt = listOfNotNull(existing.lastPlayedAt, record.lastPlayedAt)
                        .maxOrNull(),
                )
                if (updated != existing) songRepository.updateSong(updated)
                existing.id
            } else {
                songRepository.addSong(record.toDomainSong())
            }
            if (songId > 0L) {
                uriToSongId[record.uri] = songId
                songsRestored++
            }
        }

        val existingPlaylists = playlistRepository.playlists.first().associateBy {
            it.name.lowercase()
        }
        var playlistsRestored = 0
        for (record in backup.playlists) {
            val existingPlaylist = existingPlaylists[record.name.lowercase()]
            val playlistId = existingPlaylist?.id ?: playlistRepository.createPlaylist(record.name)
            record.songUris.forEach { songUri ->
                val resolvedId = uriToSongId[songUri] ?: songRepository.getSongByUri(songUri)?.id
                if (resolvedId != null && resolvedId > 0L) {
                    playlistRepository.addSongToPlaylist(playlistId, resolvedId)
                }
            }
            playlistsRestored++
        }

        BackupOperationSummary(
            songCount = songsRestored,
            playlistCount = playlistsRestored,
        )
    }
}
