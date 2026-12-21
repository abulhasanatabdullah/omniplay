package com.abdullah.omniplay.ui

import com.abdullah.omniplay.testVideo
import org.junit.Assert.assertEquals
import org.junit.Test

class SortAndFilterTest {

    private val a = testVideo(1, title = "alpha.mp4", durationMs = 30_000, sizeBytes = 300, dateAddedSec = 100)
    private val b = testVideo(2, title = "Bravo.mp4", durationMs = 90_000, sizeBytes = 100, dateAddedSec = 300)
    private val c = testVideo(3, title = "charlie.mkv", durationMs = 60_000, sizeBytes = 200, dateAddedSec = 200)
    private val all = listOf(a, b, c)

    private fun ids(order: VideoSortOrder, query: String = "") =
        sortAndFilterVideos(all, query, order).map { it.id }

    @Test
    fun dateAddedIsNewestFirst() = assertEquals(listOf(2L, 3L, 1L), ids(VideoSortOrder.DATE_ADDED))

    @Test
    fun sizeIsLargestFirst() = assertEquals(listOf(1L, 3L, 2L), ids(VideoSortOrder.SIZE))

    @Test
    fun durationIsLongestFirst() = assertEquals(listOf(2L, 3L, 1L), ids(VideoSortOrder.DURATION))

    @Test
    fun nameIsAlphabeticalIgnoringCase() = assertEquals(listOf(1L, 2L, 3L), ids(VideoSortOrder.NAME))

    @Test
    fun blankQueryKeepsEverything() {
        assertEquals(3, ids(VideoSortOrder.NAME, "").size)
        assertEquals(3, ids(VideoSortOrder.NAME, "   ").size)
    }

    @Test
    fun queryMatchesTitleIgnoringCase() {
        assertEquals(listOf(2L), ids(VideoSortOrder.NAME, "BRAVO"))
        assertEquals(listOf(3L), ids(VideoSortOrder.NAME, "mkv"))
    }

    @Test
    fun queryIsTrimmed() = assertEquals(listOf(1L), ids(VideoSortOrder.NAME, "  alpha  "))

    @Test
    fun queryMatchesAnywhereInTheTitle() = assertEquals(listOf(1L, 2L), ids(VideoSortOrder.NAME, "mp4"))

    @Test
    fun noMatchGivesEmptyList() = assertEquals(emptyList<Long>(), ids(VideoSortOrder.NAME, "zzz"))

    @Test
    fun tiesKeepTheirOriginalOrder() {
        val x = testVideo(10, sizeBytes = 500)
        val y = testVideo(11, sizeBytes = 500)
        val z = testVideo(12, sizeBytes = 500)
        val result = sortAndFilterVideos(listOf(x, y, z), "", VideoSortOrder.SIZE).map { it.id }
        assertEquals(listOf(10L, 11L, 12L), result)
    }

    @Test
    fun bengaliTitlesAreFound() {
        val bn = testVideo(20, title = "বাংলা ছবি.mp4")
        assertEquals(listOf(20L), sortAndFilterVideos(listOf(a, bn), "ছবি", VideoSortOrder.NAME).map { it.id })
    }
}
