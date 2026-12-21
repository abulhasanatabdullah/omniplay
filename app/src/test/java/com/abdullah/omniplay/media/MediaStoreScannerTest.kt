package com.abdullah.omniplay.media

import com.abdullah.omniplay.testVideo
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaStoreScannerTest {

    // --- foldersOf -------------------------------------------------------------------------

    @Test
    fun emptyListGivesNoFolders() = assertTrue(MediaStoreScanner.foldersOf(emptyList()).isEmpty())

    @Test
    fun videosAreGroupedByFolderKeyWithCounts() {
        val videos = listOf(
            testVideo(1, folderKey = "a", folderName = "Alpha", dateAddedSec = 10),
            testVideo(2, folderKey = "b", folderName = "Beta", dateAddedSec = 20),
            testVideo(3, folderKey = "a", folderName = "Alpha", dateAddedSec = 30),
        )
        val folders = MediaStoreScanner.foldersOf(videos).associateBy { it.key }
        assertEquals(2, folders.size)
        assertEquals(2, folders.getValue("a").count)
        assertEquals(1, folders.getValue("b").count)
        assertEquals("Alpha", folders.getValue("a").name)
    }

    @Test
    fun coverIsTheNewestVideoOfTheFolder() {
        val old = testVideo(1, folderKey = "a", dateAddedSec = 10)
        val new = testVideo(2, folderKey = "a", dateAddedSec = 99)
        val mid = testVideo(3, folderKey = "a", dateAddedSec = 50)
        val folder = MediaStoreScanner.foldersOf(listOf(old, new, mid)).single()
        assertEquals(2L, folder.cover?.id)
        assertEquals(99L, folder.newestDateSec)
    }

    @Test
    fun foldersAreOrderedNewestFirst() {
        val videos = listOf(
            testVideo(1, folderKey = "old", dateAddedSec = 10),
            testVideo(2, folderKey = "new", dateAddedSec = 90),
            testVideo(3, folderKey = "mid", dateAddedSec = 50),
        )
        assertEquals(listOf("new", "mid", "old"), MediaStoreScanner.foldersOf(videos).map { it.key })
    }

    @Test
    fun folderNameComesFromTheFirstVideo() {
        val videos = listOf(
            testVideo(1, folderKey = "a", folderName = "First", dateAddedSec = 10),
            testVideo(2, folderKey = "a", folderName = "Second", dateAddedSec = 20),
        )
        assertEquals("First", MediaStoreScanner.foldersOf(videos).single().name)
    }

    // --- folderOfPath (API 26-28 path parsing) ---------------------------------------------

    private fun expectedKey(path: String) = File(path).absolutePath

    @Test
    fun parentFolderIsKeyAndName() {
        val (key, name) = MediaStoreScanner.folderOfPath("/storage/emulated/0/Movies/clip.mp4")
        assertEquals(expectedKey("/storage/emulated/0/Movies"), key)
        assertEquals("Movies", name)
    }

    @Test
    fun emptyPathIsUnknown() {
        assertEquals("unknown" to "Unknown", MediaStoreScanner.folderOfPath(""))
    }

    @Test
    fun fileDirectlyUnderRootHasRootAsParent() {
        val (key, name) = MediaStoreScanner.folderOfPath("/clip.mp4")
        assertEquals(expectedKey("/"), key)
        // A root directory has no name of its own.
        assertEquals("", name)
    }

    @Test
    fun bareFileNameWithNoParentIsUnknown() {
        assertEquals("unknown" to "Unknown", MediaStoreScanner.folderOfPath("clip.mp4"))
    }

    @Test
    fun spacesInFolderNamesAreKept() {
        val (key, name) = MediaStoreScanner.folderOfPath("/storage/emulated/0/My Videos/a b.mp4")
        assertEquals(expectedKey("/storage/emulated/0/My Videos"), key)
        assertEquals("My Videos", name)
    }

    @Test
    fun bengaliFolderNamesAreKept() {
        val (key, name) = MediaStoreScanner.folderOfPath("/storage/emulated/0/Movies/বাংলা ছবি/পর্ব ১.mp4")
        assertEquals(expectedKey("/storage/emulated/0/Movies/বাংলা ছবি"), key)
        assertEquals("বাংলা ছবি", name)
    }

    @Test
    fun trailingSlashInThePathStillGivesTheParent() {
        val (_, name) = MediaStoreScanner.folderOfPath("/storage/emulated/0/Movies/clip.mp4/")
        // File() normalises the trailing slash, so the file is still clip.mp4 inside Movies.
        assertEquals("Movies", name)
    }

    @Test
    fun differentFoldersWithTheSameNameGetDifferentKeys() {
        val a = MediaStoreScanner.folderOfPath("/storage/emulated/0/Download/x.mp4")
        val b = MediaStoreScanner.folderOfPath("/storage/1234-5678/Download/x.mp4")
        assertEquals(a.second, b.second)
        assertTrue(a.first != b.first)
    }
}
