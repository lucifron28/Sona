package com.example.sona.playback

import com.example.sona.domain.model.Playlist
import com.example.sona.domain.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SonaMediaLibraryTreeTest {
    private val songs = listOf(
        Song(
            id = 1L,
            title = "Midnight",
            artist = "Ron",
            album = "Blue",
            durationMs = 180_000L,
            uri = "file:///music/1.m4a",
            dateAdded = 10L,
            isFavorite = true,
        ),
        Song(
            id = 2L,
            title = "Sunrise",
            artist = "Sona",
            album = "Blue",
            durationMs = 200_000L,
            uri = "file:///music/2.m4a",
            dateAdded = 20L,
            isFavorite = false,
        ),
    )
    private val playlists = listOf(
        Playlist(id = 7L, name = "Focus", createdAt = 1L, updatedAt = 2L),
    )

    @Test
    fun childrenFor_buildsRootCategoriesAndDrillDownFolders() {
        val rootChildren = SonaMediaLibraryTree.childrenFor(
            parentId = SonaMediaLibraryTree.ROOT_ID,
            songs = songs,
            playlists = playlists,
        ) { emptyList() }
        assertEquals(
            listOf(
                SonaMediaLibraryTree.SONGS_ID,
                SonaMediaLibraryTree.FAVORITES_ID,
                SonaMediaLibraryTree.PLAYLISTS_ID,
                SonaMediaLibraryTree.ARTISTS_ID,
                SonaMediaLibraryTree.ALBUMS_ID,
            ),
            rootChildren.map { it.mediaId },
        )

        val favorites = SonaMediaLibraryTree.childrenFor(
            parentId = SonaMediaLibraryTree.FAVORITES_ID,
            songs = songs,
            playlists = playlists,
        ) { emptyList() }
        assertEquals(listOf("1"), favorites.map { it.mediaId })
        assertTrue(favorites.single().isPlayable)

        val playlistNodes = SonaMediaLibraryTree.childrenFor(
            parentId = SonaMediaLibraryTree.PLAYLISTS_ID,
            songs = songs,
            playlists = playlists,
        ) { emptyList() }
        assertEquals(listOf("sona:playlist:7"), playlistNodes.map { it.mediaId })

        val playlistTracks = SonaMediaLibraryTree.childrenFor(
            parentId = "sona:playlist:7",
            songs = songs,
            playlists = playlists,
        ) { listOf(songs[1]) }
        assertEquals(listOf("2"), playlistTracks.map { it.mediaId })
    }

    @Test
    fun searchAndPaginate_returnsMatchingSongsInRequestedPage() {
        val matches = SonaMediaLibraryTree.searchSongs(songs, "blue")
        assertEquals(listOf("1", "2"), matches.map { it.mediaId })

        val page0 = SonaMediaLibraryTree.paginate(matches, page = 0, pageSize = 1)
        val page1 = SonaMediaLibraryTree.paginate(matches, page = 1, pageSize = 1)
        val page2 = SonaMediaLibraryTree.paginate(matches, page = 2, pageSize = 1)

        assertEquals(listOf("1"), page0.map { it.mediaId })
        assertEquals(listOf("2"), page1.map { it.mediaId })
        assertTrue(page2.isEmpty())
    }
}
