package com.example.sona.ui.library

import com.example.sona.domain.model.Song
import org.junit.Assert.assertEquals
import org.junit.Test

class LibrarySongFiltersTest {
    @Test
    fun filterSongsForLibrary_returnsAllSongs() {
        val songs = listOf(
            song(id = 1L, title = "One"),
            song(id = 2L, title = "Two", isFavorite = true),
        )

        assertEquals(songs, filterSongsForLibrary(songs, LibraryFilter.ALL))
    }

    @Test
    fun filterSongsForLibrary_returnsOnlyFavorites() {
        val songs = listOf(
            song(id = 1L, title = "One"),
            song(id = 2L, title = "Two", isFavorite = true),
        )

        val filtered = filterSongsForLibrary(songs, LibraryFilter.FAVORITES)

        assertEquals(listOf(songs[1]), filtered)
    }

    @Test
    fun filterSongsForLibrary_returnsRecentlyPlayedNewestFirst() {
        val older = song(id = 1L, title = "Older", lastPlayedAt = 10L)
        val neverPlayed = song(id = 2L, title = "Never")
        val newer = song(id = 3L, title = "Newer", lastPlayedAt = 20L)

        val filtered = filterSongsForLibrary(
            songs = listOf(older, neverPlayed, newer),
            filter = LibraryFilter.RECENT,
        )

        assertEquals(listOf(newer, older), filtered)
    }

    @Test
    fun filterSongsForLibrary_returnsMostPlayedSortedByCountThenLastPlayed() {
        val unplayed = song(id = 1L, title = "Unplayed", playCount = 0)
        val playedTwiceOlder = song(id = 2L, title = "Twice Old", playCount = 2, lastPlayedAt = 10L)
        val playedTwiceNewer = song(id = 3L, title = "Twice New", playCount = 2, lastPlayedAt = 30L)
        val playedFive = song(id = 4L, title = "Top", playCount = 5, lastPlayedAt = 5L)

        val filtered = filterSongsForLibrary(
            songs = listOf(unplayed, playedTwiceOlder, playedTwiceNewer, playedFive),
            filter = LibraryFilter.MOST_PLAYED,
        )

        assertEquals(listOf(playedFive, playedTwiceNewer, playedTwiceOlder), filtered)
    }

    @Test
    fun filterSongsForLibrary_returnsRecentlyAddedNewestFirst() {
        val oldest = song(id = 1L, title = "Oldest", dateAdded = 10L)
        val newest = song(id = 2L, title = "Newest", dateAdded = 30L)
        val middle = song(id = 3L, title = "Middle", dateAdded = 20L)

        val filtered = filterSongsForLibrary(
            songs = listOf(oldest, newest, middle),
            filter = LibraryFilter.RECENTLY_ADDED,
        )

        assertEquals(listOf(newest, middle, oldest), filtered)
    }

    @Test
    fun sortSongsForLibrary_ordersSongsBySelectedSortOrder() {
        val alpha = song(
            id = 1L,
            title = "Alpha",
            artist = "Zed",
            durationMs = 120_000L,
            dateAdded = 10L,
            playCount = 1,
        )
        val beta = song(
            id = 2L,
            title = "beta",
            artist = "Amy",
            durationMs = 240_000L,
            dateAdded = 30L,
            playCount = 5,
        )
        val gamma = song(
            id = 3L,
            title = "Gamma",
            artist = "Mid",
            durationMs = 180_000L,
            dateAdded = 20L,
            playCount = 3,
        )
        val songs = listOf(alpha, beta, gamma)

        assertEquals(listOf(beta, gamma, alpha), sortSongsForLibrary(songs, LibrarySortOrder.DATE_ADDED))
        assertEquals(listOf(alpha, beta, gamma), sortSongsForLibrary(songs, LibrarySortOrder.TITLE))
        assertEquals(listOf(beta, gamma, alpha), sortSongsForLibrary(songs, LibrarySortOrder.ARTIST))
        assertEquals(listOf(beta, gamma, alpha), sortSongsForLibrary(songs, LibrarySortOrder.DURATION))
        assertEquals(listOf(beta, gamma, alpha), sortSongsForLibrary(songs, LibrarySortOrder.MOST_PLAYED))
    }

    @Test
    fun searchSongsForLibrary_matchesTitleArtistAndAlbum() {
        val titleMatch = song(id = 1L, title = "Night Lights", artist = "A", album = "One")
        val artistMatch = song(id = 2L, title = "Two", artist = "Night Circuits", album = "Two")
        val albumMatch = song(id = 3L, title = "Three", artist = "B", album = "Night Drive")
        val miss = song(id = 4L, title = "Morning", artist = "C", album = "Sun")

        assertEquals(
            listOf(titleMatch, artistMatch, albumMatch),
            searchSongsForLibrary(
                songs = listOf(titleMatch, artistMatch, albumMatch, miss),
                query = "night",
            ),
        )
    }

    @Test
    fun artistGroupsForLibrary_groupsSongsByArtist() {
        val first = song(id = 1L, title = "B", artist = "Ron", album = "Blue")
        val second = song(id = 2L, title = "A", artist = "Ron", album = "Red")
        val other = song(id = 3L, title = "C", artist = "Sona", album = "Red")

        val groups = artistGroupsForLibrary(listOf(first, second, other))

        assertEquals(listOf("Ron", "Sona"), groups.map { it.name })
        assertEquals(listOf(second, first), groups.first().songs)
        assertEquals("2 songs - 2 albums", groups.first().subtitle)
    }

    @Test
    fun albumGroupsForLibrary_usesUnknownAlbumFallback() {
        val unknown = song(id = 1L, title = "One", artist = "Ron", album = null)

        val groups = albumGroupsForLibrary(listOf(unknown))

        assertEquals("Unknown album", groups.single().name)
        assertEquals("Ron - 1 song", groups.single().subtitle)
    }

    @Test
    fun albumGroupsForLibrary_keepsSameTitleAlbumsByDifferentArtistsDistinct() {
        val first = song(id = 1L, title = "One", artist = "Ron", album = "Blue")
        val second = song(id = 2L, title = "Two", artist = "Sona", album = "Blue")

        val groups = albumGroupsForLibrary(listOf(first, second))

        assertEquals(2, groups.size)
        assertEquals(listOf("Ron - 1 song", "Sona - 1 song"), groups.map { it.subtitle })
        assertEquals(2, groups.map { it.identity }.distinct().size)
        assertEquals(listOf(first, second), groups.map { it.songs.single() })
    }

    private fun song(
        id: Long,
        title: String,
        artist: String = "Artist",
        album: String? = null,
        durationMs: Long = 60_000L,
        dateAdded: Long = id,
        playCount: Int = 0,
        isFavorite: Boolean = false,
        lastPlayedAt: Long? = null,
    ): Song = Song(
        id = id,
        title = title,
        artist = artist,
        album = album,
        durationMs = durationMs,
        uri = "file:///music/$id.mp3",
        dateAdded = dateAdded,
        playCount = playCount,
        isFavorite = isFavorite,
        lastPlayedAt = lastPlayedAt,
    )
}
