package com.abdullah.omniplay.ui

import com.abdullah.omniplay.testVideo
import org.junit.Assert.assertEquals
import org.junit.Test

class VideoFilterTest {

    private val short = testVideo(1, durationMs = 60_000L)
    private val long = testVideo(2, durationMs = 20 * 60_000L)

    private fun ids(filter: VideoFilter, started: Set<Long> = emptySet()) =
        filterVideos(listOf(short, long), filter, started).map { it.id }

    @Test
    fun all_keepsEverything() = assertEquals(listOf(1L, 2L), ids(VideoFilter.ALL, setOf(1L)))

    @Test
    fun unwatched_dropsStarted() = assertEquals(listOf(2L), ids(VideoFilter.UNWATCHED, setOf(1L)))

    @Test
    fun long_isTwentyMinutesOrMore() = assertEquals(listOf(2L), ids(VideoFilter.LONG))

    @Test
    fun hd_keeps1080p() = assertEquals(listOf(1L, 2L), ids(VideoFilter.HD))
}
