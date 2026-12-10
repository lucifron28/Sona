package com.example.sona.storage

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.example.sona.domain.model.Song
import com.example.sona.domain.model.SourceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MediaStoreScanner(
    private val context: Context,
    private val now: () -> Long = { System.currentTimeMillis() },
) {
    suspend fun scanAudio(): List<Song> = withContext(Dispatchers.IO) {
        val songs = mutableListOf<Song>()
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.IS_MUSIC,
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= ?"
        val selectionArgs = arrayOf(MIN_MEDIA_STORE_DURATION_MS.toString())
        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"

        context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            selectionArgs,
            sortOrder,
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val dateAddedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val isMusicCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.IS_MUSIC)

            while (cursor.moveToNext()) {
                val isMusic = cursor.getInt(isMusicCol)
                val durationMs = cursor.getLong(durationCol)
                if (!isEligibleMediaStoreAudio(isMusic = isMusic, durationMs = durationMs)) {
                    continue
                }

                val mediaId = cursor.getLong(idCol)
                val contentUri = ContentUris.withAppendedId(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    mediaId,
                ).toString()
                val albumId = cursor.getLong(albumIdCol)
                val artworkUri = if (albumId > 0L) {
                    ContentUris.withAppendedId(ALBUM_ART_CONTENT_URI, albumId).toString()
                } else {
                    null
                }
                val dateAddedSec = cursor.getLong(dateAddedCol)
                val dateAddedMs = if (dateAddedSec > 0L) dateAddedSec * 1_000L else now()

                songs += buildMediaStoreSong(
                    title = cursor.getString(titleCol),
                    artist = cursor.getString(artistCol),
                    album = cursor.getString(albumCol),
                    durationMs = durationMs,
                    uri = contentUri,
                    artworkUri = artworkUri,
                    dateAddedMs = dateAddedMs,
                )
            }
        }
        songs
    }

    private companion object {
        val ALBUM_ART_CONTENT_URI: Uri = Uri.parse("content://media/external/audio/albumart")
    }
}

internal const val MIN_MEDIA_STORE_DURATION_MS = 5_000L

internal fun isEligibleMediaStoreAudio(isMusic: Int, durationMs: Long): Boolean =
    isMusic != 0 && durationMs >= MIN_MEDIA_STORE_DURATION_MS

internal fun buildMediaStoreSong(
    title: String?,
    artist: String?,
    album: String?,
    durationMs: Long,
    uri: String,
    artworkUri: String?,
    dateAddedMs: Long,
): Song {
    val cleanTitle = title?.trim()?.takeIf { it.isNotBlank() } ?: "Unknown title"
    val rawArtist = artist?.trim()?.takeIf {
        it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true)
    } ?: "Unknown artist"
    val cleanAlbum = album?.trim()?.takeIf {
        it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true)
    }

    return Song(
        title = cleanTitle,
        artist = rawArtist,
        album = cleanAlbum,
        durationMs = durationMs.coerceAtLeast(0L),
        uri = uri,
        artworkUri = artworkUri,
        dateAdded = dateAddedMs,
        sourceType = SourceType.LOCAL_FILE,
    )
}
