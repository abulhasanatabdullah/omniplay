package com.abdullah.omniplay.data

import com.abdullah.omniplay.testSong
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SongGroupsTest {

    private fun ids(songs: List<Song>) = songs.map { it.id }

    @Test
    fun albumsAreGroupedByIdAndSortedByNameWithUnknownLast() {
        val albums = albumsOf(
            listOf(
                testSong(1, album = null, albumId = 7),
                testSong(2, album = "Zebra", albumId = 1),
                testSong(3, album = "Apple", albumId = 2),
                testSong(4, album = "Apple", albumId = 3),
                testSong(5, album = null, albumId = 8),
            ),
        )

        assertEquals(listOf("Apple", "Apple", "Zebra", null), albums.map { it.name })
        assertEquals(listOf(1L, 5L), ids(albums.last().songs))
        assertEquals(albums.size, albums.map { it.key }.distinct().size)
    }

    @Test
    fun albumTracksFollowDiscAndTrackThenTitleWithUnnumberedLast() {
        val album = albumsOf(
            listOf(
                testSong(1, title = "a", album = "A", track = 0),
                testSong(2, title = "b", album = "A", track = 2001),
                testSong(3, title = "d", album = "A", track = 1002),
                testSong(4, title = "c", album = "A", track = 1002),
            ),
        ).single()

        assertEquals(listOf(4L, 3L, 2L, 1L), ids(album.songs))
    }

    @Test
    fun albumHasAnArtistOnlyWhenAllShareIt() {
        fun artistOf(vararg artists: String?) = albumsOf(
            artists.mapIndexed { i, artist -> testSong(i + 1L, artist = artist, album = "A") },
        ).single().artist

        assertEquals("Lalon", artistOf("Lalon", "lalon"))
        assertNull(artistOf("Lalon", "Hason"))
        assertNull(artistOf("Lalon", null))
        assertNull(artistOf(null, null))
    }

    @Test
    fun albumYearIsTheLargestKnownOne() {
        val albums = albumsOf(
            listOf(
                testSong(1, album = "A", albumId = 1, year = 0),
                testSong(2, album = "A", albumId = 1, year = 1999),
                testSong(3, album = "A", albumId = 1, year = 2004),
                testSong(4, album = "B", albumId = 2, year = 0),
            ),
        )

        assertEquals(listOf(2004, 0), albums.map { it.year })
    }

    @Test
    fun artistsIgnoreCaseAndUnknownComesLast() {
        val artists = artistsOf(
            listOf(
                testSong(1, title = "x", artist = null),
                testSong(2, title = "b", artist = "Zed"),
                testSong(3, title = "c", artist = "Abba"),
                testSong(4, title = "a", artist = "ABBA"),
                // A real artist by this name is not the unknown group.
                testSong(5, title = "y", artist = "unknown"),
            ),
        )

        assertEquals(listOf("Abba", "unknown", "Zed", null), artists.map { it.name })
        assertEquals(listOf(4L, 3L), ids(artists.first().songs))
        assertEquals(artists.size, artists.map { it.key }.distinct().size)
    }

    @Test
    fun foldersAreGroupedByKeyNotByName() {
        val folders = songFoldersOf(
            listOf(
                testSong(1, title = "b", folderKey = "1", folderName = "Music"),
                testSong(2, title = "a", folderKey = "1", folderName = "Music"),
                testSong(3, folderKey = "2", folderName = "Music"),
                testSong(4, folderKey = "3", folderName = "Downloads"),
            ),
        )

        assertEquals(listOf("Downloads", "Music", "Music"), folders.map { it.name })
        assertEquals(listOf("3", "1", "2"), folders.map { it.key })
        assertEquals(listOf(2L, 1L), ids(folders[1].songs))
    }

    @Test
    fun noSongsMakeNoGroups() {
        assertEquals(emptyList<SongGroup>(), albumsOf(emptyList()))
        assertEquals(emptyList<SongGroup>(), artistsOf(emptyList()))
        assertEquals(emptyList<SongGroup>(), songFoldersOf(emptyList()))
    }

    private val unsorted = listOf(
        testSong(1, title = "cherry", artist = null, dateAddedSec = 30, durationMs = 100),
        testSong(2, title = "banana", artist = "Zed", dateAddedSec = 10, durationMs = 300),
        testSong(3, title = "date", artist = "Abba", dateAddedSec = 20, durationMs = 200),
        testSong(4, title = "apple", artist = "Zed", dateAddedSec = 20, durationMs = 200),
        testSong(5, title = "apricot", artist = null, dateAddedSec = 5, durationMs = 50),
    )

    @Test
    fun sortsByTitle() {
        assertEquals(listOf(4L, 5L, 2L, 1L, 3L), ids(sortSongs(unsorted, SongSort.TITLE)))
    }

    @Test
    fun sortsByArtistWithUnknownLastAndTiesByTitle() {
        assertEquals(listOf(3L, 4L, 2L, 5L, 1L), ids(sortSongs(unsorted, SongSort.ARTIST)))
    }

    @Test
    fun sortsNewestFirst() {
        assertEquals(listOf(1L, 4L, 3L, 2L, 5L), ids(sortSongs(unsorted, SongSort.DATE_ADDED)))
    }

    @Test
    fun sortsLongestFirst() {
        assertEquals(listOf(2L, 4L, 3L, 1L, 5L), ids(sortSongs(unsorted, SongSort.DURATION)))
    }

    @Test
    fun searchMatchesTitleArtistOrAlbumIgnoringCaseAndSpaces() {
        val songs = listOf(
            testSong(1, title = "River Song"),
            testSong(2, artist = "The Rivers"),
            testSong(3, album = "Upriver"),
            testSong(4, title = "Hill", artist = "Stone", album = "Rock"),
        )

        assertEquals(listOf(1L, 2L, 3L), ids(searchSongs(songs, "  rIVer ")))
        assertEquals(emptyList<Long>(), ids(searchSongs(songs, "ocean")))
        assertEquals(listOf(1L, 2L, 3L, 4L), ids(searchSongs(songs, "   ")))
    }
}
