package com.example.sona.playback

import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.example.sona.domain.model.Playlist
import com.example.sona.domain.model.Song
import com.example.sona.ui.library.LibraryFilter
import com.example.sona.ui.library.albumGroupsForLibrary
import com.example.sona.ui.library.artistGroupsForLibrary
import com.example.sona.ui.library.filterSongsForLibrary
import com.example.sona.ui.library.searchSongsForLibrary

internal enum class SonaMediaNodeKind {
    ROOT,
    FOLDER_LIST,
    ARTIST,
    ALBUM,
    PLAYLIST,
    SONG,
}

internal data class SonaMediaNode(
    val mediaId: String,
    val title: String,
    val subtitle: String? = null,
    val isBrowsable: Boolean,
    val isPlayable: Boolean,
    val kind: SonaMediaNodeKind,
    val song: Song? = null,
)

internal object SonaMediaLibraryTree {
    const val ROOT_ID = "sona:root"
    const val SONGS_ID = "sona:songs"
    const val FAVORITES_ID = "sona:favorites"
    const val PLAYLISTS_ID = "sona:playlists"
    const val ARTISTS_ID = "sona:artists"
    const val ALBUMS_ID = "sona:albums"

    private const val ARTIST_PREFIX = "sona:artist:"
    private const val ALBUM_PREFIX = "sona:album:"
    private const val PLAYLIST_PREFIX = "sona:playlist:"

    fun rootNode(): SonaMediaNode = SonaMediaNode(
        mediaId = ROOT_ID,
        title = "Sona",
        isBrowsable = true,
        isPlayable = false,
        kind = SonaMediaNodeKind.ROOT,
    )

    fun childrenFor(
        parentId: String,
        songs: List<Song>,
        playlists: List<Playlist>,
        playlistSongsProvider: (Long) -> List<Song>,
    ): List<SonaMediaNode> = when {
        parentId == ROOT_ID -> listOf(
            folderNode(SONGS_ID, "All songs", "${songs.size} tracks"),
            folderNode(FAVORITES_ID, "Favorites"),
            folderNode(PLAYLISTS_ID, "Playlists", "${playlists.size} playlists"),
            folderNode(ARTISTS_ID, "Artists"),
            folderNode(ALBUMS_ID, "Albums"),
        )
        parentId == SONGS_ID -> songs.map { it.toMediaNode() }
        parentId == FAVORITES_ID -> filterSongsForLibrary(songs, LibraryFilter.FAVORITES)
            .map { it.toMediaNode() }
        parentId == PLAYLISTS_ID -> playlists.map { playlist ->
            SonaMediaNode(
                mediaId = "$PLAYLIST_PREFIX${playlist.id}",
                title = playlist.name,
                isBrowsable = true,
                isPlayable = false,
                kind = SonaMediaNodeKind.PLAYLIST,
            )
        }
        parentId == ARTISTS_ID -> artistGroupsForLibrary(songs).map { group ->
            SonaMediaNode(
                mediaId = "$ARTIST_PREFIX${group.identity}",
                title = group.name,
                subtitle = group.subtitle,
                isBrowsable = true,
                isPlayable = false,
                kind = SonaMediaNodeKind.ARTIST,
            )
        }
        parentId == ALBUMS_ID -> albumGroupsForLibrary(songs).map { group ->
            SonaMediaNode(
                mediaId = "$ALBUM_PREFIX${group.identity}",
                title = group.name,
                subtitle = group.subtitle,
                isBrowsable = true,
                isPlayable = false,
                kind = SonaMediaNodeKind.ALBUM,
            )
        }
        parentId.startsWith(PLAYLIST_PREFIX) -> {
            val playlistId = parentId.removePrefix(PLAYLIST_PREFIX).toLongOrNull()
            if (playlistId == null) emptyList() else playlistSongsProvider(playlistId).map { it.toMediaNode() }
        }
        parentId.startsWith(ARTIST_PREFIX) -> {
            val identity = parentId.removePrefix(ARTIST_PREFIX)
            artistGroupsForLibrary(songs)
                .firstOrNull { it.identity == identity }
                ?.songs
                .orEmpty()
                .map { it.toMediaNode() }
        }
        parentId.startsWith(ALBUM_PREFIX) -> {
            val identity = parentId.removePrefix(ALBUM_PREFIX)
            albumGroupsForLibrary(songs)
                .firstOrNull { it.identity == identity }
                ?.songs
                .orEmpty()
                .map { it.toMediaNode() }
        }
        else -> emptyList()
    }

    fun searchSongs(songs: List<Song>, query: String): List<SonaMediaNode> =
        searchSongsForLibrary(songs, query).map { it.toMediaNode() }

    fun paginate(nodes: List<SonaMediaNode>, page: Int, pageSize: Int): List<SonaMediaNode> {
        if (page < 0 || pageSize <= 0 || nodes.isEmpty()) return emptyList()
        val fromIndex = page * pageSize
        if (fromIndex >= nodes.size) return emptyList()
        val toIndex = (fromIndex + pageSize).coerceAtMost(nodes.size)
        return nodes.subList(fromIndex, toIndex)
    }

    fun findNode(
        mediaId: String,
        songs: List<Song>,
        playlists: List<Playlist>,
    ): SonaMediaNode? {
        if (mediaId == ROOT_ID) return rootNode()
        childrenFor(ROOT_ID, songs, playlists) { emptyList() }
            .firstOrNull { it.mediaId == mediaId }
            ?.let { return it }

        if (mediaId.startsWith(PLAYLIST_PREFIX)) {
            val playlistId = mediaId.removePrefix(PLAYLIST_PREFIX).toLongOrNull() ?: return null
            val playlist = playlists.firstOrNull { it.id == playlistId } ?: return null
            return SonaMediaNode(
                mediaId = mediaId,
                title = playlist.name,
                isBrowsable = true,
                isPlayable = false,
                kind = SonaMediaNodeKind.PLAYLIST,
            )
        }
        if (mediaId.startsWith(ARTIST_PREFIX)) {
            val identity = mediaId.removePrefix(ARTIST_PREFIX)
            return artistGroupsForLibrary(songs)
                .firstOrNull { it.identity == identity }
                ?.let { group ->
                    SonaMediaNode(
                        mediaId = mediaId,
                        title = group.name,
                        subtitle = group.subtitle,
                        isBrowsable = true,
                        isPlayable = false,
                        kind = SonaMediaNodeKind.ARTIST,
                    )
                }
        }
        if (mediaId.startsWith(ALBUM_PREFIX)) {
            val identity = mediaId.removePrefix(ALBUM_PREFIX)
            return albumGroupsForLibrary(songs)
                .firstOrNull { it.identity == identity }
                ?.let { group ->
                    SonaMediaNode(
                        mediaId = mediaId,
                        title = group.name,
                        subtitle = group.subtitle,
                        isBrowsable = true,
                        isPlayable = false,
                        kind = SonaMediaNodeKind.ALBUM,
                    )
                }
        }

        val songId = mediaId.toLongOrNull() ?: return null
        return songs.firstOrNull { it.id == songId }?.toMediaNode()
    }

    private fun folderNode(mediaId: String, title: String, subtitle: String? = null) = SonaMediaNode(
        mediaId = mediaId,
        title = title,
        subtitle = subtitle,
        isBrowsable = true,
        isPlayable = false,
        kind = SonaMediaNodeKind.FOLDER_LIST,
    )

    private fun Song.toMediaNode() = SonaMediaNode(
        mediaId = id.toString(),
        title = title,
        subtitle = artist,
        isBrowsable = false,
        isPlayable = true,
        kind = SonaMediaNodeKind.SONG,
        song = this,
    )
}

internal fun SonaMediaNode.toMediaItem(): MediaItem {
    song?.let { return it.toBrowseablePlayableMediaItem() }

    val mediaType = when (kind) {
        SonaMediaNodeKind.ROOT -> MediaMetadata.MEDIA_TYPE_FOLDER_MIXED
        SonaMediaNodeKind.FOLDER_LIST -> MediaMetadata.MEDIA_TYPE_FOLDER_MIXED
        SonaMediaNodeKind.ARTIST -> MediaMetadata.MEDIA_TYPE_ARTIST
        SonaMediaNodeKind.ALBUM -> MediaMetadata.MEDIA_TYPE_ALBUM
        SonaMediaNodeKind.PLAYLIST -> MediaMetadata.MEDIA_TYPE_PLAYLIST
        SonaMediaNodeKind.SONG -> MediaMetadata.MEDIA_TYPE_MUSIC
    }
    val metadata = MediaMetadata.Builder()
        .setTitle(title)
        .setSubtitle(subtitle)
        .setIsBrowsable(isBrowsable)
        .setIsPlayable(isPlayable)
        .setMediaType(mediaType)
        .build()

    return MediaItem.Builder()
        .setMediaId(mediaId)
        .setMediaMetadata(metadata)
        .build()
}

internal fun Song.toBrowseablePlayableMediaItem(): MediaItem {
    val metadataBuilder = MediaMetadata.Builder()
        .setTitle(title)
        .setArtist(artist)
        .setAlbumTitle(album)
        .setIsBrowsable(false)
        .setIsPlayable(true)
        .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)

    artworkUri?.let { metadataBuilder.setArtworkUri(Uri.parse(it)) }

    return MediaItem.Builder()
        .setMediaId(id.toString())
        .setUri(Uri.parse(uri))
        .setMediaMetadata(metadataBuilder.build())
        .build()
}
